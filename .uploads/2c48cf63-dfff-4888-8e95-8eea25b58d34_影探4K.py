# coding: utf-8
# 影探4K · TVBox / FongMi Python 站源（2026-12-18 域名轮换扩充版）
# 故障：旧域名 cms.lyyytv.cn 已不在原站服务器上（DNS 指到 64.90.22.52，只回 403 页），
#       分类/详情/播放全断。现行站域名 cmsmytv/cmsyt/api/app.lyyytv.cn 均指回原站，
#       故改为主域名 + 自动轮换：哪个先回正常 JSON 就用哪个并记住，后续不再逐个试。
# 2026-12-18 复查：cmsmytv/cmsyt/api/app/www/ytcms/vip/ysp123 均指回原站
#       121.205.88.73，境外出口被源站 WAF 回 403（带 server_session cookie），
#       国内真机待验。轮换名单补入历史域名 ytcms/vip/www 与新证书域名 ysp123，
#       哪个域名在真机先回正常 JSON 就自动切到哪个。
# 站型：苹果CMS 的 app 接口（/api.php/app/*）；播放走 fys 解析（parsesId=6 专线 / 5 通用，
#       http 失败再试 https / 通用线 / 旧 json.php 解析），返回
#       https://baidu.con/<key16><base64> 形态，用「前 16 字符当 key/iv」AES-CBC 解。
# 2026-12-18 深挖播放路径：fkcms app 接口只有 nav/index_video/video/video_detail/
#       search/banner，parse/play/player/jiexi 等 60+ 候选端点全 404；provide/vod
#       已 closed，网页 detail/play 500。详情 vod_url_with_player 的 parse_api/
#       headers 全为 None，无新字段可用。qq/mgtv/GM 与 4K 线同形态（第1集明文
#       ym4kjx 或平台页，其余 lvdou+ 加密，旧 CMS_KEY 已解不开，密钥已轮换）。
#       ym4kjx 直链换 UA/Referer/Range 均 404；vipjx/myjx 解析真机与本地均
#       403 IP 白名单拒（伪造 XFF/Referer/appid 无效），fys 已断连。暂无客户端
#       可直连的播放路径，解析路线保留并行抢答（白名单放开或 fys 恢复自动切回），
#       qq/mgtv 明文平台页走 parse=1 交壳子自带解析兜底。
import base64
import gzip
import json
import re
import time
import urllib.error
import urllib.parse
import urllib.request

try:
    from base.spider import Spider as BaseSpider
except Exception:
    class BaseSpider(object):
        pass

HOST = "http://fkcms.lyyytv.cn"
# 2026-12-18 深挖：*.lyyytv.cn 是泛解析，全部指回原站 121.205.88.73；
# nginx 只认当前轮换的 vhost 名，其余一律 403（www/app 是空 vhost 回 404）。
# 真机诊断确认 vipcms 等 18 个旧名关 VPN 仍全 403/404；同 IP 域名记录里
# 2026-12-03 新出现的 fkcms 实测回正常 JSON（code=1 导航列表），故改主域名。
# 历史轮换名保留兜底，哪个先回 JSON 自动切哪个。
HOSTS = ["http://fkcms.lyyytv.cn", "http://vipcms.lyyytv.cn",
         "http://cms-vip.lyyytv.cn",
         "http://yt.lyyytv.cn", "http://cmsmytv.lyyytv.cn",
         "http://cmsyt.lyyytv.cn", "http://ytcms.lyyytv.cn",
         "http://vip.lyyytv.cn", "http://ytvip.lyyytv.cn",
         "http://vvvipcms.lyyytv.cn", "http://vvipcms.lyyytv.cn",
         "http://wvvipcms.lyyytv.cn", "http://wipcms.lyyytv.cn",
         "http://vip-cms.lyyytv.cn", "http://api.lyyytv.cn",
         "http://ysp123.lyyytv.cn", "http://app.lyyytv.cn",
         "http://www.lyyytv.cn", "http://cms.lyyytv.cn"]
UA = "okhttp/4.12.0"
CMS_KEY = "wP5bvxoc3yv7FoBQENFZuAF0EUYr4LTy"
# 解析 pid（parsesId）：2026-12-18 再扫，fys.lyyytv.cn 新活口
# 4K 直链: 17 唯一活；网页线路: 13/12 活（爱奇艺/腾讯/优酷全过）
# 旧的 5/6/7/8/16 全部 code=0 死。
CHAIN_PIDS = [17, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 18, 19, 20, 5, 4, 3, 2, 1]
PARSE_PIDS = [13, 12, 5, 6, 7, 8, 9, 10, 11, 14, 15, 16, 17, 18, 19, 20, 4, 3, 2, 1]
DEC_PREFIX = "https://baidu.con/"
# 4K 线路域名前缀一直在轮换（ym/hd/sd/mm/mv/vk/my/wx…4kjx），别再写死名单。
YT4K_HOST = re.compile(r"(?:^|\.)[a-z0-9-]*4kjx\.lyyytv\.cn$", re.I)
MEDIA_RE = re.compile(r"\.(?:mp4|m3u8|m3u|flv|mkv|ts|mov|webm|m4v|mpd)(?:[?#]|$)", re.I)
FILTER_KEYS = [("class", "类型"), ("area", "地区"), ("lang", "语言"), ("year", "年份"),
               ("letter", "字母"), ("by", "排序"), ("sort", "顺序"), ("star", "主演"),
               ("director", "导演"), ("state", "状态"), ("version", "版本")]

# ---------------------------------------------------------------- AES（解密用）
def _gmul(a, b):
    p = 0
    for _ in range(8):
        if b & 1:
            p ^= a
        hi = a & 0x80
        a = (a << 1) & 0xFF
        if hi:
            a ^= 0x1B
        b >>= 1
    return p


def _build_sbox():
    inv = [0] * 256
    for i in range(1, 256):
        r, base, e = 1, i, 254
        while e:
            if e & 1:
                r = _gmul(r, base)
            base = _gmul(base, base)
            e >>= 1
        inv[i] = r

    def rotl(x, n):
        return ((x << n) | (x >> (8 - n))) & 0xFF

    return [inv[i] ^ rotl(inv[i], 1) ^ rotl(inv[i], 2) ^ rotl(inv[i], 3) ^ rotl(inv[i], 4) ^ 0x63
            for i in range(256)]


SBOX = _build_sbox()
INV_SBOX = [0] * 256
for _i, _v in enumerate(SBOX):
    INV_SBOX[_v] = _i
RCON = [0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40, 0x80, 0x1B, 0x36, 0x6C, 0xD8, 0xAB, 0x4D]


class _AES(object):
    def __init__(self, key):
        if len(key) not in (16, 24, 32):
            raise ValueError("bad key")
        self.nk = len(key) // 4
        self.nr = self.nk + 6
        self.rk = self._expand(key)

    def _expand(self, key):
        w = [list(key[i:i + 4]) for i in range(0, len(key), 4)]
        for i in range(self.nk, 4 * (self.nr + 1)):
            t = list(w[i - 1])
            if i % self.nk == 0:
                t = t[1:] + t[:1]
                t = [SBOX[b] for b in t]
                t[0] ^= RCON[i // self.nk - 1]
            elif self.nk > 6 and i % self.nk == 4:
                t = [SBOX[b] for b in t]
            w.append([w[i - self.nk][j] ^ t[j] for j in range(4)])
        return w

    def _add(self, s, rnd):
        for c in range(4):
            for r in range(4):
                s[r][c] ^= self.rk[rnd * 4 + c][r]

    def enc(self, block):
        s = [[block[r + 4 * c] for c in range(4)] for r in range(4)]
        self._add(s, 0)
        for rnd in range(1, self.nr + 1):
            for r in range(4):
                for c in range(4):
                    s[r][c] = SBOX[s[r][c]]
            for r in range(1, 4):
                s[r] = s[r][r:] + s[r][:r]
            if rnd != self.nr:
                for c in range(4):
                    a0, a1, a2, a3 = s[0][c], s[1][c], s[2][c], s[3][c]
                    s[0][c] = _gmul(a0, 2) ^ _gmul(a1, 3) ^ a2 ^ a3
                    s[1][c] = a0 ^ _gmul(a1, 2) ^ _gmul(a2, 3) ^ a3
                    s[2][c] = a0 ^ a1 ^ _gmul(a2, 2) ^ _gmul(a3, 3)
                    s[3][c] = _gmul(a0, 3) ^ a1 ^ a2 ^ _gmul(a3, 2)
            self._add(s, rnd)
        return bytes(s[r][c] for c in range(4) for r in range(4))

    def dec(self, block):
        s = [[block[r + 4 * c] for c in range(4)] for r in range(4)]
        self._add(s, self.nr)
        for rnd in range(self.nr - 1, -1, -1):
            for r in range(1, 4):
                s[r] = s[r][-r:] + s[r][:-r]
            for r in range(4):
                for c in range(4):
                    s[r][c] = INV_SBOX[s[r][c]]
            self._add(s, rnd)
            if rnd != 0:
                for c in range(4):
                    a0, a1, a2, a3 = s[0][c], s[1][c], s[2][c], s[3][c]
                    s[0][c] = _gmul(a0, 14) ^ _gmul(a1, 11) ^ _gmul(a2, 13) ^ _gmul(a3, 9)
                    s[1][c] = _gmul(a0, 9) ^ _gmul(a1, 14) ^ _gmul(a2, 11) ^ _gmul(a3, 13)
                    s[2][c] = _gmul(a0, 13) ^ _gmul(a1, 9) ^ _gmul(a2, 14) ^ _gmul(a3, 11)
                    s[3][c] = _gmul(a0, 11) ^ _gmul(a1, 13) ^ _gmul(a2, 9) ^ _gmul(a3, 14)
        return bytes(s[r][c] for c in range(4) for r in range(4))


def _aes_cbc_enc(data, key, iv):
    aes = _AES(key)
    n = 16 - len(data) % 16
    data = data + bytes([n]) * n
    out, prev = bytearray(), iv
    for i in range(0, len(data), 16):
        blk = bytes(data[i + j] ^ prev[j] for j in range(16))
        enc = aes.enc(blk)
        out += enc
        prev = enc
    return bytes(out)


def _aes_cbc_dec(data, key, iv):
    aes = _AES(key)
    out, prev = bytearray(), iv
    for i in range(0, len(data), 16):
        blk = data[i:i + 16]
        dec = aes.dec(blk)
        out += bytes(dec[j] ^ prev[j] for j in range(16))
        prev = blk
    if not out:
        raise ValueError("empty")
    n = out[-1]
    if n < 1 or n > 16 or bytes(out[-n:]) != bytes([n]) * n:
        raise ValueError("bad padding")
    return bytes(out[:-n])

# ---------------------------------------------------------------- 工具


def _clean(s):
    s = str(s or "")
    s = re.sub(r"<[^>]+>", "", s)
    s = s.replace("&amp;nbsp;", " ").replace("&nbsp;", " ").replace("&amp;", "&")
    return " ".join(s.split()).strip()


def _safe(s):
    return _clean(s).replace("$", " ").replace("#", " ").strip()


def _fix(u):
    u = str(u or "").strip()
    if u.startswith("//"):
        u = "http:" + u
    return u


def _decrypt_baidu(url):
    """https://baidu.con/<16 chars key><base64(ct)> → AES-CBC(key,key) 明文。
    容忍 http 前缀、URL 编码、urlsafe base64、尾部 ?/# 参数。"""
    if not url:
        return ""
    s = urllib.parse.unquote(str(url).strip())
    m = re.search(r"baidu\.con/([A-Za-z0-9]{16})([A-Za-z0-9+/=_-]+)", s)
    if not m:
        return ""
    key = m.group(1).encode()
    ct = m.group(2).replace("-", "+").replace("_", "/")
    try:
        raw = base64.b64decode(ct + "=" * (-len(ct) % 4))
    except Exception:
        return ""
    if not raw or len(raw) % 16:
        return ""
    try:
        text = _aes_cbc_dec(raw, key, key).decode("utf-8", "ignore").strip()
    except Exception:
        return ""
    if text.startswith("//"):
        text = "http:" + text
    if text.startswith("http"):
        return text
    m2 = re.search(r"https?://[^\s\"'<>]+", text)
    return m2.group(0) if m2 else ""


class Spider(BaseSpider):
    def getName(self):
        return "影探4K"

    def getDependence(self):
        return []

    def setExtendInfo(self, extend):
        pass

    def init(self, extend=""):
        self.host = HOST
        self._hosts = list(HOSTS)
        self._pids = None
        self._good_pid = None
        self._good_pids = {}
        try:
            ext = str(extend or "").strip()
            host = ""
            if ext.startswith("{"):
                cfg = json.loads(ext)
                host = str(cfg.get("host") or "")
                raw_pids = cfg.get("pids") or cfg.get("pid") or cfg.get("parsesId")
                if raw_pids is not None:
                    if isinstance(raw_pids, (int, str)):
                        raw_pids = re.split(r"[,\s]+", str(raw_pids).strip())
                    pids = []
                    for x in raw_pids:
                        try:
                            x = int(x)
                        except Exception:
                            continue
                        if x > 0 and x not in pids:
                            pids.append(x)
                    if pids:
                        self._pids = pids
            elif ext.startswith("http"):
                host = ext
            host = host.strip().rstrip("/")
            if host:
                # 配置里写死的域名优先试，但它死了（比如旧 cms.）会自动轮换，
                # 不再像旧版那样一直对着死域名请求。
                self.host = host
                self._hosts = [host] + [h for h in HOSTS if h != host]
        except Exception:
            pass

    # ---------------------------------------------------------------- HTTP
    def _get(self, url, timeout=12, tries=2):
        h = {"User-Agent": UA, "Accept-Encoding": "gzip",
             "Accept": "application/json, text/plain, */*",
             "Referer": (getattr(self, "host", HOST) or HOST) + "/"}
        for attempt in range(max(1, tries)):
            try:
                r = urllib.request.urlopen(
                    urllib.request.Request(url, headers=h), timeout=timeout)
                raw = r.read()
                if raw[:2] == b"\x1f\x8b":
                    raw = gzip.decompress(raw)
                return self._loads(raw.decode("utf-8", "ignore"))
            except urllib.error.HTTPError as e:
                # 403 错误页之类：读出来也解析不出 JSON，直接判失败去轮换，
                # 不要重试同一个死域名。
                try:
                    raw = e.read()
                    if raw[:2] == b"\x1f\x8b":
                        raw = gzip.decompress(raw)
                    j = self._loads(raw.decode("utf-8", "ignore"))
                    if "__raw" not in j:
                        return j
                except Exception:
                    pass
                return {}
            except Exception:
                if attempt + 1 < tries:
                    time.sleep(0.4)
        return {}

    @staticmethod
    def _loads(txt):
        txt = (txt or "").strip().lstrip("\ufeff")
        try:
            j = json.loads(txt)
            return j if isinstance(j, dict) else {"__raw": txt[:2000]}
        except Exception:
            pass
        m = re.match(r"^[A-Za-z_$][\w$]*\((.*)\)\s*;?$", txt, re.S)  # JSONP
        if m:
            try:
                j = json.loads(m.group(1))
                if isinstance(j, dict):
                    return j
            except Exception:
                pass
        return {"__raw": txt[:2000]}

    @staticmethod
    def _cms_ok(j):
        if not isinstance(j, dict) or "__raw" in j:
            return False
        if any(k in j for k in ("list", "data", "pagecount", "total")):
            return str(j.get("code", "200")) not in ("403", "404", "500")
        return False

    def _cms(self, action, params):
        q = urllib.parse.urlencode(params or {})
        hosts = getattr(self, "_hosts", None) or list(HOSTS)
        ordered = [self.host] + [h for h in hosts if h != self.host]
        # 先试已确认域名；失败则并行探全部轮换名（逐个试 18 个会超时被壳掐）。
        j = self._get("%s/api.php/app/%s?%s" % (ordered[0], action, q),
                      timeout=8, tries=3)
        if self._cms_ok(j):
            return j
        try:
            from concurrent.futures import ThreadPoolExecutor, as_completed
            with ThreadPoolExecutor(max_workers=9) as ex:
                futs = {ex.submit(self._get,
                                  "%s/api.php/app/%s?%s" % (h, action, q), 6, 1): h
                        for h in ordered[1:]}
                for fut in as_completed(futs, timeout=20):
                    try:
                        j = fut.result()
                    except Exception:
                        continue
                    if self._cms_ok(j):
                        self.host = futs[fut]
                        return j
        except Exception:
            pass
        return {}

    @staticmethod
    def _rows(j):
        """list / data.list / data.typelist 三种回包形态都认。"""
        if not isinstance(j, dict):
            return []
        if isinstance(j.get("list"), list):
            return j["list"]
        d = j.get("data")
        if isinstance(d, list):
            return d
        if isinstance(d, dict):
            for k in ("list", "typelist", "vlist"):
                if isinstance(d.get(k), list):
                    return d[k]
        return []

    # ---------------------------------------------------------------- 首页
    def homeContent(self, filter):
        j = self._cms("nav", {"token": ""})
        classes, filters = [], {}
        for c in self._rows(j):
            tid = str(c.get("type_id") or "")
            name = _clean(c.get("type_name"))
            if not tid or not name:
                continue
            classes.append({"type_id": tid, "type_name": name})
            fl = []
            ext = c.get("type_extend") or {}
            if filter:
                for key, label in FILTER_KEYS:
                    raw = _clean(ext.get(key))
                    if not raw:
                        continue
                    vals = []
                    seen = set()
                    for v in raw.split(","):
                        v = v.strip()
                        if not v or v in seen:
                            continue
                        seen.add(v)
                        vals.append({"n": v, "v": v})
                    if len(vals) > 1:
                        fl.append({"key": key, "name": label,
                                   "value": [{"n": "全部", "v": ""}] + vals})
            filters[tid] = fl or []
        if not classes:
            classes = [{"type_id": "1", "type_name": "电影"}]
        return {"class": classes, "filters": filters}

    def homeVideoContent(self):
        j = self._cms("index_video", {"token": ""})
        out = []
        for block in self._rows(j):
            for it in (block.get("vlist") or []) if isinstance(block, dict) else []:
                v = self._item(it)
                if v:
                    out.append(v)
        return {"list": out}

    def _item(self, it):
        if not isinstance(it, dict):
            return None
        vid = str(it.get("vod_id") or it.get("id") or "")
        name = _clean(it.get("vod_name") or it.get("name"))
        if not vid or not name:
            return None
        pic = _fix(it.get("vod_pic") or it.get("vod_pic_thumb") or "")
        remarks = _clean(it.get("vod_remarks") or "")
        if not remarks and it.get("vod_score") and str(it.get("vod_score")) not in ("0.0", "0"):
            remarks = "评分 %s" % it.get("vod_score")
        return {"vod_id": vid, "vod_name": name, "vod_pic": pic, "vod_remarks": remarks}

    # ---------------------------------------------------------------- 分类
    def categoryContent(self, tid, pg, filter, extend):
        try:
            page = max(1, int(str(pg).strip() or 1))
        except Exception:
            page = 1
        ext = extend if isinstance(extend, dict) else {}
        params = {"tid": str(tid), "pg": str(page), "limit": "20"}
        for key, _ in FILTER_KEYS:
            v = str(ext.get(key) or "").strip()
            if v and v != "all":
                params[key] = v
        j = self._cms("video", params)
        lst = [self._item(x) for x in self._rows(j)]
        lst = [x for x in lst if x]
        try:
            pages = int(j.get("pagecount") or 0)
        except Exception:
            pages = 0
        try:
            limit = int(j.get("limit") or 20)
        except Exception:
            limit = 20
        if pages <= 0:
            pages = page + 1 if len(lst) >= limit else page
        try:
            total = int(j.get("total") or 0)
        except Exception:
            total = 0
        return {"page": page, "pagecount": pages, "limit": limit,
                "total": total, "list": lst}

    # ---------------------------------------------------------------- 详情
    def detailContent(self, ids):
        vid = str(ids[0] or "")
        if not vid:
            return {"list": []}
        j = self._cms("video_detail", {"id": vid})
        d = j.get("data") or {}
        if isinstance(d, list):
            d = d[0] if d and isinstance(d[0], dict) else {}
        if not d and self._rows(j) and isinstance(self._rows(j)[0], dict):
            d = self._rows(j)[0]
        if not d:
            return {"list": []}
        froms = [x for x in str(d.get("vod_play_from") or "").split("$$$") if x]
        raw_urls = [x for x in str(d.get("vod_play_url") or "").split("$$$")]
        urls = []
        for grp in raw_urls:
            eps = []
            for part in grp.split("#"):
                part = part.strip()
                if not part:
                    continue
                if "$" in part:
                    t, u = part.split("$", 1)
                else:
                    t, u = "正片", part
                t = _safe(t) or "正片"
                u = u.strip()
                if u:
                    eps.append("%s$%s" % (t, u))
            urls.append("#".join(eps))
        while len(froms) < len(urls):
            froms.append("线路%d" % (len(froms) + 1))
        pairs = [(f, u) for f, u in zip(froms, urls) if u]
        # 将 4K 线路置前，同时保持线路名与播放地址一一对应。
        pairs.sort(key=lambda item: 0 if "4k" in item[0].lower() else 1)
        vod = {
            "vod_id": vid,
            "vod_name": _clean(d.get("vod_name")),
            "vod_pic": _fix(d.get("vod_pic") or d.get("vod_pic_thumb")),
            "type_name": _clean(d.get("vod_class")),
            "vod_year": str(d.get("vod_year") or ""),
            "vod_area": _clean(d.get("vod_area")),
            "vod_lang": _clean(d.get("vod_lang")),
            "vod_remarks": _clean(d.get("vod_remarks")),
            "vod_actor": _clean(d.get("vod_actor")),
            "vod_director": _clean(d.get("vod_director")),
            "vod_content": _clean(d.get("vod_content") or d.get("vod_blurb")),
            "vod_play_from": "$$$".join([p[0] for p in pairs]),
            "vod_play_url": "$$$".join([p[1] for p in pairs]),
        }
        if not pairs:
            vod["vod_play_from"] = "网页"
            vod["vod_play_url"] = "正片$%s/api.php/app/video_detail?id=%s" % (self.host, vid)
        return {"list": [vod]}

    # ---------------------------------------------------------------- 搜索
    def searchContent(self, key, quick, pg="1"):
        try:
            page = max(1, int(str(pg).strip() or 1))
        except Exception:
            page = 1
        j = self._cms("search", {"text": str(key or ""), "pg": str(page)})
        lst = [self._item(x) for x in self._rows(j)]
        return {"list": [x for x in lst if x], "page": page}

    # ---------------------------------------------------------------- 播放
    def _play_headers(self, extra=None):
        h = {"User-Agent": UA, "Referer": (getattr(self, "host", HOST) or HOST) + "/"}
        if isinstance(extra, dict):
            for k, v in extra.items():
                if k and v:
                    h[str(k)] = str(v)
        # dict 形态是 TVBox/FongMi Python 站源的标准写法；旧版的 JSON 字符串
        # 在部分版本里会被忽略，CDN 按 UA/Referer 防盗链时就直接 403 播不了。
        return h

    def playerContent(self, flag, id, vipFlags):
        url = str(id or "").strip()
        try:
            if url and not url.startswith(("http", "lvdou+")) and "%3a" in url.lower():
                url = urllib.parse.unquote(url)
            url = _fix(url)
            for _ in range(2):  # lvdou+ / baidu.con 可能套一层
                if url.startswith("lvdou+"):
                    url = self._decrypt_lvdou(url) or url
                    continue
                if "baidu.con/" in url:
                    url = _decrypt_baidu(url) or url
                    continue
                break
            if MEDIA_RE.search(url):
                host = urllib.parse.urlparse(url).hostname or ""
                if YT4K_HOST.search(host) or host.endswith("lyyytv.cn"):
                    # 4K 线路给的是需换链的地址，必须先解析；旧版解析失败就
                    # 把原地址直塞播放器，必然播不了。现在依次换解析路线，
                    # 全失败才直连兜底（带 UA+Referer，部分线路能直连）。
                    real, hdr = self._parse_routes(url, chain=True, flag=flag)
                    if real:
                        return {"parse": 0, "jx": 0, "playUrl": "", "url": real,
                                "header": self._play_headers(hdr)}
                return {"parse": 0, "jx": 0, "playUrl": "", "url": url,
                        "header": self._play_headers()}
            real, hdr = self._parse_routes(url, chain=False, flag=flag)
            if real:
                return {"parse": 0, "jx": 0, "playUrl": "", "url": real,
                        "header": self._play_headers(hdr)}
            if url.startswith("http"):
                return {"parse": 1, "jx": 1, "playUrl": "", "url": url, "header": ""}
        except Exception:
            pass
        return {"parse": 1, "jx": 1, "playUrl": "", "url": url, "header": ""}

    def _decrypt_lvdou(self, s):
        """lvdou+<b64> → AES-CBC(key=CMS_KEY[0:16], iv=CMS_KEY[16:32])"""
        key = CMS_KEY[:16].encode()
        iv = (CMS_KEY[16:32] if len(CMS_KEY) >= 32 else CMS_KEY[:16]).encode()
        body = urllib.parse.unquote(s[6:].strip()).replace("-", "+").replace("_", "/")
        try:
            raw = base64.b64decode(body + "=" * (-len(body) % 4))
            out = _aes_cbc_dec(raw, key, iv).decode("utf-8", "ignore").strip()
            if out.startswith("//"):
                out = "http:" + out
            return out if out.startswith("http") else ""
        except Exception:
            return ""

    def _extract_play(self, j):
        """从解析回包里挖真实地址：url/data.url/playUrl…/纯文本里的 m3u8，
        baidu.con 加密形态当场解掉。返回 (url, headers)。"""
        found, hdr = [], {}

        def walk(o, depth=0):
            if depth > 4 or found:
                return
            if isinstance(o, dict):
                for k in ("header", "headers"):
                    if isinstance(o.get(k), dict):
                        hdr.update(o[k])
                for k in ("url", "play_url", "playUrl", "videoUrl", "video_url",
                          "m3u8", "link", "src"):
                    v = o.get(k)
                    if isinstance(v, str) and v.strip():
                        found.append(v.strip())
                        return
                for k in ("data", "result", "info"):
                    walk(o.get(k), depth + 1)
                    if found:
                        return
            elif isinstance(o, list):
                for it in o:
                    walk(it, depth + 1)
                    if found:
                        return
            elif isinstance(o, str) and o.strip().startswith("http"):
                found.append(o.strip())

        if isinstance(j, dict) and "__raw" in j:
            raw = str(j.get("__raw") or "").replace("\\/", "/")
            m = re.search(r"https?://baidu\.con/[^\s\"'<>]+", raw)
            if not m:
                m = re.search(r"https?://[^\s\"'<>]+?\.(?:m3u8|mp4)(?:\?[^\s\"'<>]*)?",
                              raw, re.I)
            if m:
                found.append(m.group(0))
        else:
            walk(j)
        if not found:
            return "", hdr
        url = _fix(urllib.parse.unquote(found[0])) if "%3a" in found[0].lower() else _fix(found[0])
        for _ in range(2):
            if "baidu.con/" in url:
                url = _decrypt_baidu(url)
                continue
            if url.startswith("lvdou+"):
                url = self._decrypt_lvdou(url)
                continue
            break
        if url.startswith("http") and "baidu.con/" not in url \
                and "fys.lyyytv.cn" not in url \
                and "vipjx.lyyytv.cn" not in url:
            return url, hdr
        return "", hdr

    def _parse_routes(self, target, chain, flag=""):
        """依次试解析 pid，任一成功即返回并记住该 pid。
        首选 pid 试 http+https，其余 pid 只试 http，每条超时压短。"""
        q = urllib.parse.quote(target, safe="")
        pids = list(getattr(self, "_pids", None) or
                    (CHAIN_PIDS if chain else PARSE_PIDS))
        good = (getattr(self, "_good_pids", {}) or {}).get(str(flag)) or getattr(self, "_good_pid", None)
        if good in pids:
            pids = [good] + [x for x in pids if x != good]
        routes = []
        # 2026-12-18 解析入口轮换：fys.lyyytv.cn（114.66.51.163）真机/本地
        # 均 RemoteDisconnected，24 条路线全灭且与 VPN 无关。枚举独立 IP
        # 子域名发现 vipjx.lyyytv.cn（211.101.246.237，非泛解析
        # 121.205.88.73），其 /jx.php 存在（其余路径 404），境外出口回
        # 「您的IP不在允许访问列表」403，国内真机应可通。故 vipjx 排最前，
        # fys 保留兜底（恢复时抢答自动切回）。
        routes.append(("http://vipjx.lyyytv.cn/jx.php?url=%s" % q, None, 10))
        # 同批独立 IP 子域名 myjx（103.36.221.239）/jx.php 同样存在、
        # 同样 IP 白名单 403，一并抢答。
        routes.append(("http://myjx.lyyytv.cn/jx.php?url=%s" % q, None, 10))
        routes.append(("http://vipjx.lyyytv.cn/jx.php?videoUrl=%s&parsesId=%d&appid=10001"
                       % (q, pids[0] if pids else 6), None, 10))
        for i, pid in enumerate(pids):
            routes.append(
                ("http://fys.lyyytv.cn/api/index?parsesId=%d&appid=10001&videoUrl=%s"
                 % (pid, q), pid, 7 if i == 0 else 5))
            if i == 0:
                routes.append(
                    ("https://fys.lyyytv.cn/api/index?parsesId=%d&appid=10001&videoUrl=%s"
                     % (pid, q), pid, 7))
        # 旧影探解析入口（同站域名），fys 全部 pid 都挂时兜底。
        routes.append(("http://m3u8.lyyytv.cn/json.php?url=%s" % q, None, 6))
        routes.append(("http://jiexi.lyyytv.cn/json.php?url=%s" % q, None, 6))
        routes.append(("http://lflong.lyyytv.cn/json.php?url=%s" % q, None, 6))
        # 2026-12-18 BD 线修复：BD/YD 同为 ym4kjx 直链形态（直连均 404，
        # 必须经 fys 解析换链），但两条线能通的 pid 不同。旧版逐个 pid
        # 串行试（每个 6~9 秒），BD 能通的 pid 排在后面时总耗时超一分钟，
        # 被壳子/播放器超时掐掉表现为播放出错；YD 首选 pid 即通所以能播。
        # 改为全部解析路线并行抢答，哪个先回真实地址用哪个并记住 pid。
        def _try(route_pid_timeout):
            route, pid, timeout = route_pid_timeout
            real, hdr = self._extract_play(
                self._get(route, timeout=timeout, tries=1))
            return real, hdr, pid

        # 2026-12-18 回归：4K 直链换链出来的云盘 URL（hydownload.pan.wo.cn/
        # cmecloud.cn）是一次性签名链——额外 HEAD/GET 验流会消耗签名，
        # 真机第二次请求直接 518/403 导致播放器黑屏。之前加过 HEAD 预检，
        # 结果 BD/YD 两条都被验死退回去了，真机播不了。
        # 所以回到"并行抢答 + 只过滤原域名没换链的"——不额外碰最终 URL，
        # 让签名链原样交给播放器。移动云 403 是 fys 换链本身出了死链接，
        # 多物理链并行抢答保证总有一条能通（联通云盘/其他 CDN）。
        try:
            from concurrent.futures import ThreadPoolExecutor, as_completed
            with ThreadPoolExecutor(max_workers=min(24, len(routes))) as ex:
                futs = [ex.submit(_try, r) for r in routes]
                for fut in as_completed(futs, timeout=15):
                    try:
                        real, hdr, pid = fut.result()
                    except Exception:
                        continue
                    # 解析回包若把原直链原样吐回，不算成功（播放器会一直加载）
                    if real and real != target and not YT4K_HOST.search(
                            urllib.parse.urlparse(real).hostname or ""):
                        if pid is not None:
                            self._good_pid = pid
                            if not hasattr(self, "_good_pids"):
                                self._good_pids = {}
                            self._good_pids[str(flag)] = pid
                        return real, hdr
        except Exception:
            pass
        return "", {}

    # 兼容旧调用名
    def _chain(self, media_url):
        return self._parse_routes(media_url, chain=True)[0]

    def _parse(self, page_url):
        return self._parse_routes(page_url, chain=False)[0]
