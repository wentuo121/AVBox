# -*- coding: utf-8 -*-
# 影探4K：由 影探4k.js 移植到鱼壳 webhtv 站点注入使用的 Python Spider。
# 用法：把本文件放到手机 /sdcard/py/影探4K.py，站点配置 api 填 file:///sdcard/py/影探4K.py
import base64
import json
import os
import re
import time
import urllib.parse

import requests
from Crypto.Cipher import AES
from Crypto.Util.Padding import unpad

try:
    from base.spider import Spider
except ImportError:
    import sys
    sys.path.append('..')
    from base.spider import Spider

KEY = 'yingtan4k'
HOST = 'http://cms.lyyytv.cn'
CMS_KEY = 'wP5bvxoc3yv7FoBQENFZuAF0EUYr4LTy'

# 解析接口域名列表：服务商隔段时间换域名，按序尝试
# 2026-12-01 沙箱代理出口 IP 被 fys.lyyytv.cn WAF 封（返回"网站防火墙"HTML），
# 但手机运营商 IP 段应该不受影响。加 fys1/fys2 等同站子域作备援。
PARSE_APIS = (
    'http://fys.lyyytv.cn/api/index?appid=10001&videoUrl=',
    'http://fys1.lyyytv.cn/api/index?appid=10001&videoUrl=',
    'http://fys2.lyyytv.cn/api/index?appid=10001&videoUrl=',
    'http://jx.lyyytv.cn/api/index?appid=10001&videoUrl=',
)
# 轮询范围：parsesId 1~50；单源短超时（秒），坏源快速跳过
# 服务商持续换 pid：3→5/6→7/8→13/16，每次跳得更远，范围要够大
PARSE_IDS = tuple(range(1, 51))
PARSE_TIMEOUT = 5
HEADERS = {'User-Agent': 'okhttp/4.12.0'}
# 解析请求/回源头：对齐 JS 的 PH，避免 gzip 花屏
PARSE_HEADERS = {'User-Agent': 'okhttp/4.12.0', 'Accept-Encoding': 'identity'}

# baidu.con 前缀加密常量（对齐 yt4k.js）
DEC_PREFIX = 'https://baidu.con/'
# 解析结果缓存窗口（秒）：命中可用源并拿到播放地址后缓存 12 小时，
# 有效期内直接用缓存，过期后重新执行 1~12 轮询检测
PLAY_CACHE_TTL = 12 * 3600

PAGE_LIMIT = 20
FILTER_NAMES = {
    'class': '类型', 'area': '地区', 'lang': '语言', 'year': '年份',
    'letter': '字母', 'by': '排序', 'sort': '顺序',
}
HOME_CACHE_TTL = 6 * 3600

_BASE64_RE = re.compile(r'(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?')
_LDMAX_RE = re.compile(r'^https?://ldmax\.cooom/', re.I)
_MEDIA_RE = re.compile(r'\.(?:mp4|m3u8?|flv|avi|mkv|ts|mov|wmv|webm|m4v|mpd)$', re.I)
# HLS/DASH 直链：本身就能播，不需要走解析
_STREAM_RE = re.compile(r'\.(?:m3u8?|mpd)$', re.I)
# 4K 片源主机（ym4kjx 是主站，其余子域为历史/备用）
_4K_HOST_RE = re.compile(r'(?:^|\.)(?:ym4kjx|hd4kjx|sd4kjx|mm4kjx|mv4kjx|vk4kjx)\.lyyytv\.cn$', re.I)

_home_cache = {}
_play_cache = {}
# 上次可用的解析源编号：下次轮询优先先试，减少无效请求
_last_good_pid = None
# 上次可用的解析接口域名：下次轮询优先先试
_last_good_api_idx = 0
# 防火墙 HTML 标记（域名/IP 被 WAF 封时返回）
_WAF_KEYWORDS = ('网站防火墙', '您的IP归属地不受信任', '网站安全防护', 'Cloudflare', 'Incident ID')


def _cache_file_path():
    """解析缓存本地文件：与脚本同目录（手机上即 /sdcard/py/）"""
    try:
        return os.path.join(os.path.dirname(os.path.abspath(__file__)), '.yingtan4k_play_cache.json')
    except Exception:
        return ''


def load_play_cache():
    """启动时从本地文件恢复 12 小时解析缓存（脚本常被反复重载，光靠内存会丢）"""
    path = _cache_file_path()
    if not path:
        return
    try:
        with open(path, 'r', encoding='utf-8') as f:
            data = json.load(f)
        if isinstance(data, dict):
            for key, item in data.items():
                if isinstance(item, (list, tuple)) and len(item) >= 2:
                    pid = None
                    if len(item) >= 3 and isinstance(item[2], int):
                        pid = item[2]
                    _play_cache[text(key)] = (float(item[0]), text(item[1]), pid)
    except Exception:
        pass


def save_play_cache():
    """把内存里的解析缓存写回本地文件，失败静默（缓存只是加速，不影响播放）"""
    path = _cache_file_path()
    if not path:
        return
    try:
        data = {}
        for key, item in _play_cache.items():
            data[key] = [item[0], item[1], item[2]]
        with open(path, 'w', encoding='utf-8') as f:
            json.dump(data, f, ensure_ascii=False)
    except Exception:
        pass


def text(value):
    return '' if value is None else str(value).strip()


def page_of(value):
    m = re.match(r'\s*[+-]?\d+', '' if value is None else str(value))
    n = int(m.group(0)) if m else 0
    return max(1, n) if n else 1


def list_of(value):
    return value if isinstance(value, list) else []


def object_of(value):
    if isinstance(value, dict):
        return value
    if isinstance(value, str):
        try:
            parsed = json.loads(value)
        except Exception:
            return {}
        return parsed if isinstance(parsed, dict) else {}
    return {}


def get_json(url, headers=None, timeout=15):
    headers = HEADERS if headers is None else headers
    rsp = requests.get(url, headers=headers, timeout=timeout, allow_redirects=True)
    try:
        data = object_of(rsp.json())
    except Exception:
        data = {}
    if not data:
        raise Exception('影探4K：接口未返回有效 JSON')
    return data


def cms(path, params=None):
    params = params or {}
    query = urllib.parse.urlencode(params)
    data = get_json('%s/api.php/app/%s?%s' % (HOST, path, query))
    code = data.get('code')
    if code is not None:
        try:
            ok = int(code) in (1, 200)
        except (TypeError, ValueError):
            ok = False
        if not ok:
            raise Exception('影探4K：CMS 请求失败')
    return data


def decode_base64(value):
    clean = re.sub(r'\s+', '', text(value))
    if not clean or not _BASE64_RE.fullmatch(clean):
        return None
    try:
        return base64.b64decode(clean)
    except Exception:
        return None


def decrypt_lvdou(value):
    """对齐 JS decUrlOne：lvdou+ → 前16 key/后16 iv AES/CBC/PKCS7"""
    original = text(value)
    if not original.startswith('lvdou+'):
        return original
    if not CMS_KEY:
        return original
    try:
        encrypted = decode_base64(original[6:])
        if not encrypted:
            return original
        key = CMS_KEY[:16].encode('utf-8')
        iv = CMS_KEY[16:32].encode('utf-8') if len(CMS_KEY) >= 32 else key
        cipher = AES.new(key, AES.MODE_CBC, iv)
        plain = unpad(cipher.decrypt(encrypted), AES.block_size)
        result = plain.decode('utf-8', errors='replace').strip()
        if result.startswith('http'):
            return result
    except Exception:
        pass
    return original


def is_http_url(value):
    try:
        parsed = urllib.parse.urlparse(text(value))
        return parsed.scheme in ('http', 'https') and bool(parsed.netloc)
    except Exception:
        return False


def is_site_url(value):
    if not is_http_url(value):
        return False
    host = (urllib.parse.urlparse(text(value)).hostname or '').lower()
    return host == 'lyyytv.cn' or host.endswith('.lyyytv.cn')


def is_ldmax_url(value):
    return bool(_LDMAX_RE.match(text(value)))


def decrypt_ldmax(value, depth=0):
    """兼容老加密：ldmax.cooom 前缀"""
    if depth > 5:
        return ''
    url = text(value)
    decoded = decode_base64(url)
    if decoded:
        url = re.sub(r'\s+', '', decoded.decode('utf-8', errors='replace'))
    if not is_ldmax_url(url):
        return url
    path = _LDMAX_RE.sub('', url)
    if len(path) <= 16:
        return ''
    try:
        key = path[:16][::-1].encode('utf-8')
        encrypted = decode_base64(path[16:])
        if not encrypted or len(encrypted) % 16:
            return ''
        cipher = AES.new(key, AES.MODE_CBC, key)
        plain = bytearray(cipher.decrypt(encrypted))
        pad = plain[-1]
        if 0 < pad <= 16:
            del plain[-pad:]
        result = bytes(plain).decode('utf-8', errors='replace').strip()
        return decrypt_ldmax(result, depth + 1) if is_ldmax_url(result) else result
    except Exception:
        return ''


def find_url(value):
    """对齐 JS findUrl：从解析响应 JSON 中挑出 url/playUrl/link/data.url"""
    if not isinstance(value, dict):
        return ''
    for key in ('url', 'playUrl', 'link'):
        v = value.get(key)
        if v:
            return text(v)
    return find_url(value.get('data'))


def resolve_parse(body):
    """
    对齐 JS resolveParse：
      1) JSON 包裹 → 取出 url
      2) https://baidu.con/ 前缀 → 前16位 key=iv，余下 base64 密文 AES/CBC/PKCS7
      3) 明文 URL
    """
    body = text(body)
    if not body:
        return ''

    candidate = body
    if body.startswith('{'):
        try:
            parsed = json.loads(body)
            found = find_url(parsed)
            if found:
                candidate = found
        except Exception:
            pass

    if candidate.startswith(DEC_PREFIX):
        rest = candidate[len(DEC_PREFIX):]
        if len(rest) <= 16:
            return ''
        key = rest[:16].encode('utf-8')
        cipher_b64 = rest[16:]
        # 优先按 base64 密文解密
        try:
            encrypted = base64.b64decode(cipher_b64, validate=False)
            cipher = AES.new(key, AES.MODE_CBC, key)
            plain = unpad(cipher.decrypt(encrypted), AES.block_size)
            result = plain.decode('utf-8', errors='replace').strip()
            if result.startswith('http'):
                return result
        except Exception:
            pass
        # 兜底：密文本身是 raw bytes
        try:
            raw = cipher_b64.encode('latin-1', errors='ignore')
            if raw and len(raw) % 16 == 0:
                cipher = AES.new(key, AES.MODE_CBC, key)
                plain = unpad(cipher.decrypt(raw), AES.block_size)
                result = plain.decode('utf-8', errors='replace').strip()
                if result.startswith('http'):
                    return result
        except Exception:
            pass
        return ''

    return candidate


def _is_waf_blocked(body):
    """识别防火墙 HTML（不是有效 JSON）"""
    if not body or not body.lstrip().startswith('<'):
        return False
    lower = body.lower()
    return any(kw.lower() in lower for kw in _WAF_KEYWORDS)


def parse_url(raw):
    """
    把原始地址拼到解析基址后请求，解出真实 URL。
    多域名轮询 + 多 pid 轮询：
      1) 先试上次成功的域名 + 上次成功的 pid（最快命中）
      2) 域名按序切换，每个域名内 pid 1~50 轮询
      3) 某域名返回防火墙 HTML → 立即跳过该域名剩余 pid，换下一个
      4) 全域名全 pid 失败抛逐源原因异常
    """
    if not raw:
        return ''
    global _last_good_pid, _last_good_api_idx
    now = time.time()
    cached = _play_cache.get(raw)
    if cached and cached[0] > now and cached[1]:
        return cached[1]

    encoded = urllib.parse.quote(raw, safe="!'()*")

    # 域名顺序：上次好的排最前
    api_order = list(range(len(PARSE_APIS)))
    if 0 <= _last_good_api_idx < len(PARSE_APIS):
        api_order.remove(_last_good_api_idx)
        api_order.insert(0, _last_good_api_idx)

    # pid 顺序：上次好的排最前
    pid_order = list(PARSE_IDS)
    if _last_good_pid in pid_order:
        pid_order.remove(_last_good_pid)
        pid_order.insert(0, _last_good_pid)

    failures = []
    for api_idx in api_order:
        api_base = PARSE_APIS[api_idx]
        domain_label = api_base.split('/')[2]
        waf_hit = False
        for pid in pid_order:
            try:
                target = '%s%s&parsesId=%d' % (api_base, encoded, pid)
                rsp = requests.get(target, headers=PARSE_HEADERS, timeout=PARSE_TIMEOUT)
                body = rsp.text or ''
                # 防火墙命中：这个域名整体被封，跳过剩余 pid
                if _is_waf_blocked(body):
                    waf_hit = True
                    failures.append('%s:WAF防火墙拦截' % domain_label)
                    break
                if rsp.status_code == 200 and body:
                    resolved = resolve_parse(body)
                    if resolved and resolved.startswith('http'):
                        _last_good_pid = pid
                        _last_good_api_idx = api_idx
                        _play_cache[raw] = (now + PLAY_CACHE_TTL, resolved, pid)
                        save_play_cache()
                        print('影探4K：可用解析源 %s pid=%d（尝试 %d 个域名+pid%s）' % (
                            domain_label, pid, len(failures) + 1,
                            ('，此前失败：' + '; '.join(failures)) if failures else ''))
                        return resolved
                    failures.append('%s pid%d:响应无效(%s)' % (domain_label, pid, text(body)[:80]))
                else:
                    failures.append('%s pid%d:HTTP %s' % (domain_label, pid, rsp.status_code))
            except requests.exceptions.Timeout:
                failures.append('%s pid%d:Timeout' % (domain_label, pid))
            except requests.exceptions.ConnectionError:
                failures.append('%s pid%d:ConnectionError(域名不可达)' % (domain_label, pid))
                waf_hit = True
                break
            except Exception as e:
                failures.append('%s pid%d:%s: %s' % (domain_label, pid, e.__class__.__name__, e))
        # 这个域名 WAF 或不可达，换下一个；否则继续用同域名试下一个 pid（已在 pid_order 里）

    print('影探4K：全部解析源不可用（%d 个域名 × pid 1~50）→ %s' % (len(PARSE_APIS), '; '.join(failures)))
    raise Exception('影探4K：全部解析源不可用 → %s' % '; '.join(failures))


def is_media_url(url):
    if not is_http_url(url):
        return False
    return bool(_MEDIA_RE.search(urllib.parse.urlparse(text(url)).path))


def is_stream_url(url):
    """已经是 m3u8/mpd 的直链，播放器能直接拉，无需解析。"""
    if not is_http_url(url):
        return False
    return bool(_STREAM_RE.search(urllib.parse.urlparse(text(url)).path))


def is_4k_source(url):
    """4K 线路：ym4kjx 下的 mp4/mkv 直链（站点本身 404，要走 parsesId=6 换链）。"""
    if not is_http_url(url):
        return False
    host = (urllib.parse.urlparse(text(url)).hostname or '').lower()
    if host and _4K_HOST_RE.search(host):
        return True
    # 主机名变了也能认：非 HLS 的直链媒体文件一律当 4K 片源
    return is_media_url(url) and not is_stream_url(url)


def home(extend=''):
    cache_key = '%s_home_%s' % (KEY, text(extend))
    cached = _home_cache.get(cache_key)
    if cached and cached[0] > time.time():
        return cached[1]
    data = cms('nav', {'token': ''})
    classes = []
    filters = {}
    for item in list_of(data.get('list')):
        if not isinstance(item, dict):
            continue
        if item.get('type_id') is None or not text(item.get('type_name')):
            continue
        tid = text(item['type_id'])
        classes.append({'type_id': tid, 'type_name': text(item['type_name'])})
        ext = object_of(item.get('type_extend'))
        groups = []
        for key, name in FILTER_NAMES.items():
            values = [v for v in (text(x) for x in text(ext.get(key)).split(',')) if v]
            values = list(dict.fromkeys(values))
            if values:
                groups.append({
                    'key': key,
                    'name': name,
                    'init': '',
                    'value': [{'n': '全部', 'v': ''}] + [{'n': v, 'v': v} for v in values],
                })
        if groups:
            filters[tid] = groups
    result = {'class': classes, 'filters': filters}
    if classes:
        _home_cache[cache_key] = (time.time() + HOME_CACHE_TTL, result)
    return result


def home_vod():
    data = cms('index_video', {'token': ''})
    vlist = []
    for item in list_of(data.get('list')):
        if isinstance(item, dict):
            vlist.extend(list_of(item.get('vlist')))
    return {'list': vlist}


def paginated(data, requested_page):
    lst = list_of(data.get('list'))
    raw_page = data.get('page')
    page = page_of(raw_page if raw_page is not None else requested_page)
    try:
        limit = int(data.get('limit') or 0)
    except (TypeError, ValueError):
        limit = 0
    if limit <= 0:
        limit = PAGE_LIMIT
    try:
        raw_pagecount = int(data.get('pagecount') or 0)
    except (TypeError, ValueError):
        raw_pagecount = 0
    has_pagecount = raw_pagecount > 0
    pagecount = raw_pagecount if has_pagecount else page + (1 if len(lst) >= limit else 0)
    try:
        raw_total = data.get('total')
        has_total = raw_total is not None and int(raw_total) >= 0
    except (TypeError, ValueError):
        has_total = False
    if has_pagecount and has_total:
        total = int(data.get('total'))
    else:
        total = (page - 1) * limit + len(lst) + (1 if pagecount > page else 0)
    data['page'] = page
    data['pagecount'] = pagecount
    data['limit'] = limit
    data['total'] = total
    data['list'] = lst
    return data


def category(tid, pg, extend):
    page = page_of(pg)
    tid = text(tid)
    if not tid:
        return paginated({'list': []}, page)
    extend = extend if isinstance(extend, dict) else {}
    params = {'tid': tid, 'pg': str(page), 'limit': '18'}
    for key in FILTER_NAMES:
        value = text(extend.get(key))
        if value and value != 'all':
            params[key] = value
    return paginated(cms('video', params), page)


def playlist(value):
    parts = []
    for entry in text(value).split('#'):
        sep = entry.find('$')
        if sep <= 0 or not text(entry[sep + 1:]):
            continue
        parts.append('%s$%s' % (text(entry[:sep]), decrypt_lvdou(entry[sep + 1:])))
    return '#'.join(parts)


def detail(ids):
    if not isinstance(ids, (list, tuple)):
        ids = [ids]
    lst = []
    for vid in ids:
        vid = text(vid)
        if not vid:
            continue
        data = cms('video_detail', {'id': vid}).get('data')
        if not isinstance(data, dict):
            continue
        players = data.get('vod_url_with_player')
        vod = {k: v for k, v in data.items() if k != 'vod_url_with_player'}
        names = text(vod.get('vod_play_from')).split('$$$')
        if isinstance(players, list):
            sources = players
        else:
            sources = [
                {'name': names[i] if i < len(names) else '', 'url': u}
                for i, u in enumerate(text(vod.get('vod_play_url')).split('$$$'))
            ]
        froms = []
        urls = []
        for index, source in enumerate(sources):
            if not isinstance(source, dict):
                continue
            url = playlist(source.get('url'))
            if not url:
                continue
            name = text(source.get('name')) or text(source.get('code')) or '线路%d' % (index + 1)
            froms.append(re.sub(r'[$#]', ' ', name))
            urls.append(url)
        vod['vod_play_from'] = '$$$'.join(froms)
        vod['vod_play_url'] = '$$$'.join(urls)
        lst.append(vod)
    return {'list': lst}


def search(key, pg):
    wd = text(key)
    page = page_of(pg)
    if not wd:
        return paginated({'list': []}, page)
    data = cms('search', {'text': wd, 'pg': str(page)})
    lst = []
    for item in list_of(data.get('list')):
        if isinstance(item, dict):
            lst.append({k: v for k, v in item.items() if k != 'type'})
    data['list'] = lst
    return paginated(data, page)


def play(play_id):
    """
    按线路类型分流解析（2026-11-28 改为 parsesId 1~12 全源轮询 + 12 小时缓存）：
      - m3u8/mpd 直链 → 原样交给播放器，不解析。
      - 4K 直链 / 网页线路 → parsesId 1~12 依次轮询，自动检测可用解析源；
        结果缓存 12 小时，有效期内直接用缓存，过期重新轮询。
        全源失败时，媒体直链回退原地址播放，其余抛出带逐源原因的明确报错。
    """
    original = decrypt_lvdou(play_id)
    if not original:
        return {'parse': 0, 'url': '', 'header': dict(PARSE_HEADERS)}

    # 兼容老加密：ldmax 前缀先本地解密
    if is_ldmax_url(original):
        decrypted = decrypt_ldmax(original)
        if decrypted:
            original = decrypted

    # 解析结果缓存
    now = time.time()
    cached = _play_cache.get(original)
    if cached and cached[0] > now:
        return {'parse': 0, 'url': cached[1], 'header': dict(PARSE_HEADERS)}

    if is_stream_url(original):
        # m3u8/mpd 直链：本身能播，不解析，同样入 12 小时缓存
        resolved = original
        _play_cache[original] = (now + PLAY_CACHE_TTL, resolved, None)
        save_play_cache()
    else:
        # 网页线路 / 4K 换链统一走 parsesId 1~12 轮询（parse_url 内部先查 12 小时缓存）
        try:
            resolved = parse_url(original)
        except Exception as e:
            if is_media_url(original):
                # 全源失败但本身是媒体直链：回退原地址（兼容源站还活着的网络），也缓存 12 小时
                print('影探4K：全源解析失败，回退原直链播放 → %s' % e)
                resolved = original
                _play_cache[original] = (now + PLAY_CACHE_TTL, resolved, None)
                save_play_cache()
            else:
                # 非媒体地址全源解析失败：抛出带逐源原因的明确报错
                raise

    return {'parse': 0, 'url': resolved or '', 'header': dict(PARSE_HEADERS)}


load_play_cache()


class Spider(Spider):
    def getName(self):
        return '🎬 影探4K'

    def init(self, extend=''):
        self.extend = extend or ''

    def isVideoFormat(self, url):
        return is_media_url(url)

    def manualVideoCheck(self):
        return False

    def homeContent(self, filter):
        return home(self.extend)

    def homeVideoContent(self):
        return home_vod()

    def categoryContent(self, tid, pg, filter, extend):
        return category(tid, pg, extend)

    def detailContent(self, ids):
        return detail(ids)

    def searchContent(self, key, quick, pg='1'):
        return search(key, pg)

    def playerContent(self, flag, id, vipFlags):
        return play(id)

    def localProxy(self, param):
        return None

    def destroy(self):
        pass