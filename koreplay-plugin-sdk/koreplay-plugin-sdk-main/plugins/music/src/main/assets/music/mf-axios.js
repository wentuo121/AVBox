// mf-axios.js — axios-compatible HTTP client backed by a pluggable
// transport (in the app: the KpMusic native bridge; in tests: fetch).
// Implements the axios surface MusicFree plugins use: callable
// instance, verb helpers, create(), interceptors, defaults with
// common/method header buckets, params serialization, JSON/form
// bodies, axios-style errors.
(function (global) {
  'use strict';

  function isPlainObject(v) {
    return v !== null && typeof v === 'object' && Object.prototype.toString.call(v) === '[object Object]';
  }
  function forEach(obj, fn) {
    if (obj == null) return;
    if (Array.isArray(obj)) { for (var i = 0; i < obj.length; i++) fn(obj[i], i); }
    else { for (var k in obj) if (Object.prototype.hasOwnProperty.call(obj, k)) fn(obj[k], k); }
  }
  function mergeHeaders() {
    var out = {};
    for (var a = 0; a < arguments.length; a++) {
      (function (src) {
        if (!src) return;
        if (typeof src.forEach === 'function' && !isPlainObject(src) && !Array.isArray(src)) {
          // AxiosHeaders-like: use its toJSON when available
          if (typeof src.toJSON === 'function') src = src.toJSON();
        }
        forEach(src, function (v, k) {
          if (v === undefined) return;
          var lk = String(k).toLowerCase();
          // drop any earlier casing of the same header
          for (var ek in out) if (ek.toLowerCase() === lk && ek !== k) delete out[ek];
          out[k] = v;
        });
      })(arguments[a]);
    }
    return out;
  }
  function getHeader(headers, name) {
    if (!headers) return undefined;
    var ln = name.toLowerCase();
    for (var k in headers) if (k.toLowerCase() === ln) return headers[k];
    return undefined;
  }
  function setHeader(headers, name, value) {
    var ln = name.toLowerCase();
    for (var k in headers) if (k.toLowerCase() === ln && k !== name) delete headers[k];
    headers[name] = value;
  }
  function encodeParam(v) {
    return encodeURIComponent(v == null ? '' : String(v))
      .replace(/%3A/gi, ':').replace(/%24/g, '$').replace(/%2C/gi, ',')
      .replace(/%20/g, '+').replace(/%5B/gi, '[').replace(/%5D/gi, ']');
  }
  function buildQuery(params) {
    var parts = [];
    forEach(params, function (v, k) {
      if (v === null || v === undefined) return;
      if (Array.isArray(v)) {
        forEach(v, function (vv) { parts.push(encodeParam(k + '[]') + '=' + encodeParam(vv)); });
      } else {
        if (v instanceof Date) v = v.toISOString();
        else if (isPlainObject(v)) v = JSON.stringify(v);
        parts.push(encodeParam(k) + '=' + encodeParam(v));
      }
    });
    return parts.join('&');
  }
  function buildURL(url, params, paramsSerializer) {
    if (!params) return url;
    var qs = '';
    if (typeof paramsSerializer === 'function') qs = paramsSerializer(params);
    else if (typeof URLSearchParams !== 'undefined' && params instanceof URLSearchParams) qs = params.toString();
    else qs = buildQuery(params);
    if (!qs) return url;
    var hash = url.indexOf('#');
    if (hash >= 0) url = url.slice(0, hash);
    return url + (url.indexOf('?') >= 0 ? '&' : '?') + qs;
  }
  function isAbsoluteURL(url) { return /^([a-z][a-z\d+\-.]*:)?\/\//i.test(url); }
  function combineURLs(base, rel) {
    if (!rel) return base;
    return base.replace(/\/+$/, '') + '/' + rel.replace(/^\/+/, '');
  }
  function formEncode(obj) {
    var parts = [];
    forEach(obj, function (v, k) {
      if (v === undefined) return;
      if (Array.isArray(v)) forEach(v, function (vv) { parts.push(encodeParam(k) + '=' + encodeParam(vv)); });
      else parts.push(encodeParam(k) + '=' + encodeParam(v));
    });
    return parts.join('&');
  }

  function AxiosError(message, code, config, response) {
    var e = new Error(message);
    e.name = 'AxiosError';
    e.code = code;
    e.config = config;
    if (response) e.response = response;
    e.isAxiosError = true;
    e.toJSON = function () { return { message: e.message, name: e.name, code: e.code, status: response ? response.status : null }; };
    return e;
  }

  function InterceptorManager() { this.handlers = []; }
  InterceptorManager.prototype.use = function (fulfilled, rejected) {
    this.handlers.push({ fulfilled: fulfilled, rejected: rejected });
    return this.handlers.length - 1;
  };
  InterceptorManager.prototype.eject = function (id) { if (this.handlers[id]) this.handlers[id] = null; };

  function mergeConfig(defaults, config) {
    var out = {};
    var d = defaults || {};
    var keys = {};
    var k;
    for (k in d) keys[k] = 1;
    for (k in (config || {})) keys[k] = 1;
    for (k in keys) {
      if (k === 'headers') continue;
      out[k] = (config && config[k] !== undefined) ? config[k] : d[k];
    }
    // headers: defaults buckets (common + per-method) then plain, then config headers
    var method = String(out.method || 'get').toLowerCase();
    var dh = d.headers || {};
    out.headers = mergeHeaders(
      dh.common, dh[method],
      (function () { var plain = {}; forEach(dh, function (v, kk) { if (kk !== 'common' && !/^(get|post|put|delete|patch|head|options)$/.test(kk)) plain[kk] = v; }); return plain; })(),
      config ? config.headers : null
    );
    return out;
  }

  function createInstance(transport, defaults) {
    function instance(configOrUrl, config2) {
      var config = typeof configOrUrl === 'string'
        ? Object.assign({}, config2 || {}, { url: configOrUrl })
        : (configOrUrl || {});
      return instance.request(config);
    }
    instance.defaults = defaults || {};
    instance.interceptors = { request: new InterceptorManager(), response: new InterceptorManager() };

    instance.request = function (configOrUrl, config2) {
      var raw = typeof configOrUrl === 'string'
        ? Object.assign({}, config2 || {}, { url: configOrUrl })
        : (configOrUrl || {});
      var config = mergeConfig(instance.defaults, raw);
      config.method = String(config.method || 'get').toLowerCase();

      var chain = [{ fulfilled: dispatch, rejected: null }];
      instance.interceptors.request.handlers.forEach(function (h) { if (h) chain.unshift(h); });
      instance.interceptors.response.handlers.forEach(function (h) { if (h) chain.push(h); });
      var p = Promise.resolve(config);
      chain.forEach(function (link) { p = p.then(link.fulfilled || undefined, link.rejected || undefined); });
      return p;

      function dispatch(cfg) {
        var url = cfg.url || '';
        if (cfg.baseURL && !isAbsoluteURL(url)) url = combineURLs(cfg.baseURL, url);
        url = buildURL(url, cfg.params, cfg.paramsSerializer);
        var headers = mergeHeaders(cfg.headers);
        var data = cfg.data;
        var body = null;
        if (data !== undefined && data !== null) {
          if (typeof data === 'string') {
            body = data;
          } else if (typeof URLSearchParams !== 'undefined' && data instanceof URLSearchParams) {
            body = data.toString();
            if (!getHeader(headers, 'Content-Type')) setHeader(headers, 'Content-Type', 'application/x-www-form-urlencoded;charset=utf-8');
          } else if (isPlainObject(data) || Array.isArray(data)) {
            var ct = String(getHeader(headers, 'Content-Type') || '');
            if (ct.indexOf('x-www-form-urlencoded') >= 0) {
              body = formEncode(data);
            } else {
              body = JSON.stringify(data);
              if (!ct) setHeader(headers, 'Content-Type', 'application/json;charset=utf-8');
            }
          } else {
            body = String(data);
          }
        }
        var timeout = cfg.timeout != null ? cfg.timeout : 0;
        return Promise.resolve()
          .then(function () { return transport({ method: cfg.method.toUpperCase(), url: url, headers: headers, body: body, timeout: timeout }); })
          .then(function (res) {
            var status = res && typeof res.status === 'number' ? res.status : 0;
            var rawBody = res && res.body != null ? String(res.body) : '';
            if (status === 0) {
              throw AxiosError('Network Error', 'ERR_NETWORK', cfg, null);
            }
            var respData;
            var rt = cfg.responseType || '';
            if (rt === 'text') respData = rawBody;
            else if (rt === 'arraybuffer' || rt === 'blob' || rt === 'stream' || rt === 'document') {
              throw AxiosError('responseType ' + rt + ' is not supported by this client', 'ERR_NOT_SUPPORT', cfg, null);
            } else {
              var t = rawBody.trim();
              if (t && (t.charAt(0) === '{' || t.charAt(0) === '[')) {
                try { respData = JSON.parse(t); } catch (e) { respData = rawBody; }
              } else respData = rawBody;
            }
            var response = { data: respData, status: status, statusText: '', headers: (res && res.headers) || {}, config: cfg, request: null };
            var validate = cfg.validateStatus || function (s) { return s >= 200 && s < 300; };
            if (!validate(status)) {
              throw AxiosError('Request failed with status code ' + status, status >= 500 ? 'ERR_BAD_RESPONSE' : 'ERR_BAD_REQUEST', cfg, response);
            }
            return response;
          }, function (err) {
            if (err && err.isAxiosError) throw err;
            throw AxiosError(err && err.message ? err.message : 'Network Error', 'ERR_NETWORK', cfg, null);
          });
      }
    };

    ['get', 'delete', 'head', 'options'].forEach(function (m) {
      instance[m] = function (url, config) {
        return instance.request(Object.assign({}, config || {}, { method: m, url: url }));
      };
    });
    ['post', 'put', 'patch'].forEach(function (m) {
      instance[m] = function (url, data, config) {
        return instance.request(Object.assign({}, config || {}, { method: m, url: url, data: data }));
      };
    });
    instance.create = function (more) {
      var merged = mergeConfig(instance.defaults, more || {});
      merged.headers = mergeHeaders(instance.defaults.headers, more && more.headers);
      return createInstance(transport, merged);
    };
    instance.getUri = function (config) {
      var cfg = mergeConfig(instance.defaults, config || {});
      var url = cfg.url || '';
      if (cfg.baseURL && !isAbsoluteURL(url)) url = combineURLs(cfg.baseURL, url);
      return buildURL(url, cfg.params, cfg.paramsSerializer);
    };
    instance.all = function (promises) { return Promise.all(promises); };
    instance.spread = function (fn) { return function (arr) { return fn.apply(null, arr); }; };
    instance.isAxiosError = function (e) { return !!(e && e.isAxiosError); };
    instance.AxiosError = AxiosError;
    return instance;
  }

  var api = { createAxios: createInstance, AxiosError: AxiosError };
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  global.__mfCreateAxios = createInstance;
  global.__mfAxiosError = AxiosError;
})(typeof window !== 'undefined' ? window : globalThis);
