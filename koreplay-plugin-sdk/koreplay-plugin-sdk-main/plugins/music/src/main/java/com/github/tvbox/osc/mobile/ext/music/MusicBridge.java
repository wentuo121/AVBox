package com.github.tvbox.osc.mobile.ext.music;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * JSBridge — 暴露给前端音乐页面的原生能力。
 * 所有方法用 @JavascriptInterface 注解，JS 端通过 window.KpMusic.xxx() 调用。
 * 保持与原 APK MusicActivity.Bridge 相同的方法签名。
 */
public class MusicBridge {
    private final Context ctx;
    private final WebView wv;
    private final ExecutorService pool = Executors.newCachedThreadPool();

    public MusicBridge(Context context, WebView webView) {
        this.ctx = context.getApplicationContext();
        this.wv = webView;
    }

    // ===== 播放控制 =====

    @JavascriptInterface
    public void nPlay(String url, String title, String singer, String cover, String meta) {
        MusicService.playNew(ctx, url, title, singer, cover, meta);
    }

    @JavascriptInterface
    public void nSeekOnStart(int ms) {
        MusicService.startPosMs = Math.max(0, ms);
    }

    @JavascriptInterface
    public void nPause() { MusicService.pausePlayback(); }

    @JavascriptInterface
    public void nResume() { MusicService.resumePlayback(); }

    @JavascriptInterface
    public void nSeek(int ms) { MusicService.seekTo(ms); }

    @JavascriptInterface
    public void nStop() { MusicService.stopPlayback(); }

    @JavascriptInterface
    public void nFavState(int on) { MusicService.setFavState(on != 0); }

    @JavascriptInterface
    public String nFavPend() { return MusicService.consumeFavPend(ctx); }

    // ===== 宿主控制 =====

    @JavascriptInterface
    public void nToBackground() {
        try {
            wv.post(() -> {
                try {
                    ctx.startActivity(new Intent(ctx, Class.forName("com.github.tvbox.osc.mobile.MainActivity"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception e) {}
            });
        } catch (Exception e) {}
    }

    @JavascriptInterface
    public void nQuitApp() {
        try {
            wv.post(() -> {
                MusicService.stopPlayback();
                try { ctx.startActivity(new Intent(ctx, Class.forName("com.github.tvbox.osc.mobile.MainActivity"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)); } catch (Exception e) {}
            });
        } catch (Exception e) {}
    }

    // ===== 日志 & Equalizer =====

    @JavascriptInterface
    public void nLog(String msg) { MusicService.logFromPage(msg); }

    @JavascriptInterface
    public void nSetLogEnabled(boolean on) { MusicService.setLogEnabled(on); }

    @JavascriptInterface
    public String nEqGet() { return MusicService.eqGet(); }

    @JavascriptInterface
    public void nEqSet(String presetJson) { MusicService.eqApply(presetJson); }

    @JavascriptInterface
    public void nSetLoop(boolean on) { MusicService.setLooping(on); }

    @JavascriptInterface
    public String nState() { return MusicService.stateJson(); }

    @JavascriptInterface
    public void nSetQueueMeta(String meta) { MusicService.setQueueMeta(meta); }

    @JavascriptInterface
    public String nGetQueueMeta() { return MusicService.getQueueMeta(); }

    // ===== 持久化（SharedPreferences + 文件存储）=====

    @JavascriptInterface
    public void nSetUiPref(String key, String value) {
        try {
            ctx.getSharedPreferences("music_ui", 0)
                .edit()
                .putString(key, value)
                .commit();
        } catch (Exception e) {}
    }

    @JavascriptInterface
    public String nGetUiPref(String key) {
        try {
            return ctx.getSharedPreferences("music_ui", 0).getString(key, null);
        } catch (Exception e) { return null; }
    }

    @JavascriptInterface
    public void nStore(String key, String value) {
        try {
            File dir = new File(ctx.getFilesDir(), "mfstore");
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, key.replaceAll("[^a-zA-Z0-9_\\-]", "_"));
            FileOutputStream fos = new FileOutputStream(out);
            fos.write((value == null ? "" : value).getBytes("UTF-8"));
            fos.close();
        } catch (Exception e) {}
    }

    @JavascriptInterface
    public String nFetch(String key) {
        try {
            File f = new File(new File(ctx.getFilesDir(), "mfstore"),
                    key.replaceAll("[^a-zA-Z0-9_\\-]", "_"));
            if (!f.exists()) return "";
            FileInputStream fis = new FileInputStream(f);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) > 0) baos.write(buf, 0, n);
            fis.close();
            return baos.toString("UTF-8");
        } catch (Exception e) { return ""; }
    }

    @JavascriptInterface
    public void nDrop(String key) {
        try {
            new File(new File(ctx.getFilesDir(), "mfstore"),
                    key.replaceAll("[^a-zA-Z0-9_\\-]", "_")).delete();
        } catch (Exception e) {}
    }

    @JavascriptInterface
    public String getConfig() {
        return ctx.getSharedPreferences("music_cfg", 0)
            .getString("config", "{\"baseUrl\":\"\",\"sourceUrl\":\"\"}");
    }

    @JavascriptInterface
    public void setConfig(String json) {
        try {
            new JSONObject(json); // validate
            ctx.getSharedPreferences("music_cfg", 0).edit()
                .putString("config", json).apply();
        } catch (Exception e) {}
    }

    // ===== HTTP 请求（JS 端发起，宿主代为执行）=====

    @JavascriptInterface
    public void req(final int callbackId, final String url, final String optionsJson) {
        pool.execute(() -> {
            JSONObject result = new JSONObject();
            try {
                JSONObject opts;
                try { opts = new JSONObject(optionsJson == null ? "{}" : optionsJson); }
                catch (Exception e) { opts = new JSONObject(); }

                String method = opts.optString("method", "GET").toUpperCase();
                int timeout = Math.max(1, opts.optInt("timeout", 20)) * 1000;

                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setRequestMethod(method);
                conn.setConnectTimeout(timeout);
                conn.setReadTimeout(timeout);
                conn.setInstanceFollowRedirects(true);

                JSONObject headers = opts.optJSONObject("headers");
                if (headers != null) {
                    JSONArray names = headers.names();
                    if (names != null) {
                        boolean hasUA = false;
                        for (int i = 0; i < names.length(); i++) {
                            String name = names.getString(i);
                            conn.setRequestProperty(name, headers.optString(name, ""));
                            if ("User-Agent".equalsIgnoreCase(name)) hasUA = true;
                        }
                        if (!hasUA) {
                            conn.setRequestProperty("User-Agent",
                                "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36");
                        }
                    }
                }

                String body = opts.optString("body", "");
                if (!body.isEmpty() && !method.equals("GET") && !method.equals("HEAD")) {
                    conn.setDoOutput(true);
                    OutputStream os = conn.getOutputStream();
                    os.write(body.getBytes("UTF-8"));
                    os.close();
                }

                int code = conn.getResponseCode();
                InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                String respBody = "";
                String charset = "UTF-8";
                if (is != null) {
                    String contentType = conn.getContentType() == null ? "" : conn.getContentType();
                    for (String part : contentType.split(";")) {
                        String t = part.trim();
                        if (t.toLowerCase().startsWith("charset=")) {
                            charset = t.substring(8).trim();
                            break;
                        }
                    }
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = is.read(buf)) > 0) baos.write(buf, 0, n);
                    is.close();
                    boolean b64 = opts.optBoolean("b64", false);
                    respBody = b64
                        ? Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                        : baos.toString(charset);
                }

                result.put("ok", code >= 200 && code < 300);
                result.put("status", code);
                result.put("body", respBody);
                result.put("error", "");
            } catch (Exception e) {
                try {
                    result.put("ok", false);
                    result.put("status", 0);
                    result.put("body", "");
                    result.put("error", String.valueOf(e.getMessage()));
                } catch (Exception ignored) {}
            }

            final String json = result.toString();
            wv.post(() -> wv.evaluateJavascript(
                "window.__kpReqResolve&&window.__kpReqResolve(" + callbackId + "," + JSONObject.quote(json) + ")",
                null));
        });
    }
}
