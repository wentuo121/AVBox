package com.github.tvbox.osc.mobile.webhome;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import com.github.tvbox.osc.mobile.webhome.Qmc;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONArray;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class MusicActivity extends Activity {
    static final int REQ_AUDIO_PERM = 7743;
    private static final int REQ_FILE = 43;
    private static byte[] encPageBytes;
    private static byte[] encSdkBytes;
    static volatile MusicActivity sLive;
    private boolean backBusy = false;
    private Bridge bridge;
    private ValueCallback<Uri[]> fileCallback;
    private WebView webView;

    public static class Bridge {
        static volatile boolean sPendingScan;
        private final Context ctx;
        private final WebView wv;
        private final ExecutorService pool = Executors.newCachedThreadPool();
        private final Map<String, DlTask> dlTasks = new ConcurrentHashMap();

        public Bridge(Context context, WebView webView) {
            this.ctx = context.getApplicationContext();
            this.wv = webView;
        }

        @JavascriptInterface
        public void nPlay(String str, String str2, String str3, String str4, String str5) {
            MusicService.playNew(this.ctx, str, str2, str3, str4, str5);
        }

        @JavascriptInterface
        public void nSeekOnStart(int i) {
            MusicService.startPosMs = Math.max(0, i);
        }

        @JavascriptInterface
        public void nPause() {
            MusicService.pausePlayback();
        }

        @JavascriptInterface
        public void nResume() {
            MusicService.resumePlayback();
        }

        @JavascriptInterface
        public void nSeek(int i) {
            MusicService.seekTo(i);
        }

        @JavascriptInterface
        public void nStop() {
            MusicService.stopPlayback();
        }

        @JavascriptInterface
        public void nFavState(int i) {
            MusicService.setFavState(i != 0);
        }

        @JavascriptInterface
        public String nFavPend() {
            return MusicService.consumeFavPend(this.ctx);
        }

        @JavascriptInterface
        public void nToBackground() {
            try {
                this.wv.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.1
                    @Override // java.lang.Runnable
                    public void run() {
                        try {
                            Context context = Bridge.this.wv.getContext();
                            if (context instanceof MusicActivity) {
                                MusicActivity musicActivity = (MusicActivity) context;
                                try {
                                    musicActivity.getSharedPreferences("music_cfg", 0).edit().putLong("suppressUntil", System.currentTimeMillis() + 5000).apply();
                                } catch (Exception e) {
                                }
                                musicActivity.moveTaskToBack(true);
                            }
                        } catch (Exception e2) {
                        }
                    }
                });
            } catch (Exception e) {
            }
        }

        @JavascriptInterface
        public void nQuitApp() {
            try {
                this.wv.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.2
                    @Override // java.lang.Runnable
                    public void run() {
                        try {
                            Context context = Bridge.this.wv.getContext();
                            if (context instanceof MusicActivity) {
                                MusicActivity musicActivity = (MusicActivity) context;
                                try {
                                    musicActivity.getSharedPreferences("music_cfg", 0).edit().putLong("suppressUntil", System.currentTimeMillis() + 5000).apply();
                                } catch (Exception e) {
                                }
                                try {
                                    musicActivity.stopService(new Intent(musicActivity, (Class<?>) MusicService.class));
                                } catch (Exception e2) {
                                }
                                musicActivity.finish();
                            }
                        } catch (Exception e3) {
                        }
                    }
                });
            } catch (Exception e) {
            }
        }

        @JavascriptInterface
        public void nApplyBars() {
            try {
                this.wv.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.3
                    @Override // java.lang.Runnable
                    public void run() {
                        try {
                            Context context = Bridge.this.wv.getContext();
                            if (context instanceof MusicActivity) {
                                ((MusicActivity) context).applySystemBars();
                            }
                        } catch (Exception e) {
                        }
                    }
                });
            } catch (Exception e) {
            }
        }

        @JavascriptInterface
        public void nLog(String str) {
            MusicService.logFromPage(str);
        }

        @JavascriptInterface
        public void nSetLogEnabled(boolean z) {
            MusicService.setLogEnabled(z);
        }

        @JavascriptInterface
        public String nEqGet() {
            return MusicService.eqGet();
        }

        @JavascriptInterface
        public void nEqSet(String str) {
            MusicService.eqApply(str);
        }

        @JavascriptInterface
        public void nSetWindow(String str) {
            MusicService.setWindow(str);
        }

        @JavascriptInterface
        public void nSetLoop(boolean z) {
            MusicService.setLooping(z);
        }

        @JavascriptInterface
        public String nState() {
            return MusicService.stateJson();
        }

        @JavascriptInterface
        public void nSetQueueMeta(String str) {
            MusicService.setQueueMeta(str);
        }

        @JavascriptInterface
        public String nGetQueueMeta() {
            return MusicService.getQueueMeta();
        }

        @JavascriptInterface
        public void nSetUiPref(String str, String str2) {
            try {
                SharedPreferences sharedPreferences = this.ctx.getSharedPreferences("music_ui", 0);
                if (str2 == null) {
                    sharedPreferences.edit().remove(str).commit();
                } else {
                    sharedPreferences.edit().putString(str, str2).commit();
                }
            } catch (Exception e) {
            }
        }

        @JavascriptInterface
        public String nGetUiPref(String str) {
            try {
                return this.ctx.getSharedPreferences("music_ui", 0).getString(str, null);
            } catch (Exception e) {
                return null;
            }
        }

        @JavascriptInterface
        public void nStore(String str, String str2) {
            try {
                File file = new File(this.ctx.getFilesDir(), "mfstore");
                if (!file.exists()) {
                    file.mkdirs();
                }
                FileOutputStream fileOutputStream = new FileOutputStream(new File(file, str.replaceAll("[^a-zA-Z0-9_\\-]", "_")));
                if (str2 == null) {
                    str2 = "";
                }
                fileOutputStream.write(str2.getBytes("UTF-8"));
                fileOutputStream.close();
            } catch (Exception e) {
            }
        }

        @JavascriptInterface
        public String nFetch(String str) {
            try {
                File file = new File(new File(this.ctx.getFilesDir(), "mfstore"), str.replaceAll("[^a-zA-Z0-9_\\-]", "_"));
                if (!file.exists()) {
                    return "";
                }
                FileInputStream fileInputStream = new FileInputStream(file);
                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                byte[] bArr = new byte[8192];
                while (true) {
                    int read = fileInputStream.read(bArr);
                    if (read <= 0) {
                        fileInputStream.close();
                        return byteArrayOutputStream.toString("UTF-8");
                    }
                    byteArrayOutputStream.write(bArr, 0, read);
                }
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public void nDrop(String str) {
            try {
                new File(new File(this.ctx.getFilesDir(), "mfstore"), str.replaceAll("[^a-zA-Z0-9_\\-]", "_")).delete();
            } catch (Exception e) {
            }
        }

        @JavascriptInterface
        public String getConfig() {
            return this.ctx.getSharedPreferences("music_cfg", 0).getString("config", "{\"baseUrl\":\"\",\"sourceUrl\":\"\"}");
        }

        @JavascriptInterface
        public void setConfig(String str) {
            try {
                new JSONObject(str);
                this.ctx.getSharedPreferences("music_cfg", 0).edit().putString("config", str).apply();
            } catch (Exception e) {
            }
        }

        @JavascriptInterface
        public void req(final int i, final String str, final String str2) {
            this.pool.execute(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.4
                @Override // java.lang.Runnable
                public void run() {
                    boolean z;
                    String str3;
                    JSONArray names;
                    JSONObject jSONObject = new JSONObject();
                    try {
                        String str4 = str2;
                        if (str4 == null) {
                            str4 = "{}";
                        }
                        JSONObject jSONObject2 = new JSONObject(str4);
                        String upperCase = jSONObject2.optString("method", "GET").toUpperCase();
                        int optInt = jSONObject2.optInt("timeout", 20) * 1000;
                        HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str).openConnection();
                        httpURLConnection.setRequestMethod(upperCase);
                        httpURLConnection.setConnectTimeout(optInt);
                        httpURLConnection.setReadTimeout(optInt);
                        httpURLConnection.setInstanceFollowRedirects(true);
                        JSONObject optJSONObject = jSONObject2.optJSONObject("headers");
                        if (optJSONObject != null && (names = optJSONObject.names()) != null) {
                            int i2 = 0;
                            z = false;
                            while (i2 < names.length()) {
                                String string = names.getString(i2);
                                JSONArray jSONArray = names;
                                httpURLConnection.setRequestProperty(string, optJSONObject.optString(string, ""));
                                if (string.equalsIgnoreCase("User-Agent")) {
                                    z = true;
                                }
                                i2++;
                                names = jSONArray;
                            }
                        } else {
                            z = false;
                        }
                        if (!z) {
                            httpURLConnection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36");
                        }
                        String optString = jSONObject2.optString("body", "");
                        String str5 = "UTF-8";
                        if (!optString.isEmpty() && !upperCase.equals("GET") && !upperCase.equals("HEAD")) {
                            httpURLConnection.setDoOutput(true);
                            OutputStream outputStream = httpURLConnection.getOutputStream();
                            outputStream.write(optString.getBytes("UTF-8"));
                            outputStream.close();
                        }
                        int responseCode = httpURLConnection.getResponseCode();
                        InputStream errorStream = responseCode >= 400 ? httpURLConnection.getErrorStream() : httpURLConnection.getInputStream();
                        if (errorStream == null) {
                            str3 = "";
                        } else {
                            String[] split = (httpURLConnection.getContentType() == null ? "" : httpURLConnection.getContentType()).split(";");
                            int length = split.length;
                            int i3 = 0;
                            while (i3 < length) {
                                String trim = split[i3].trim();
                                String[] strArr = split;
                                if (trim.toLowerCase().startsWith("charset=")) {
                                    str5 = trim.substring(8).trim();
                                }
                                i3++;
                                split = strArr;
                            }
                            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                            byte[] bArr = new byte[65536];
                            while (true) {
                                int read = errorStream.read(bArr);
                                if (read <= 0) {
                                    break;
                                } else {
                                    byteArrayOutputStream.write(bArr, 0, read);
                                }
                            }
                            errorStream.close();
                            if (jSONObject2.optBoolean("b64", false)) {
                                str3 = Base64.encodeToString(byteArrayOutputStream.toByteArray(), 2);
                            } else {
                                str3 = byteArrayOutputStream.toString(str5);
                            }
                        }
                        jSONObject.put("ok", responseCode >= 200 && responseCode < 300);
                        jSONObject.put("status", responseCode);
                        jSONObject.put("body", str3);
                        jSONObject.put("error", "");
                    } catch (Exception e) {
                        try {
                            jSONObject.put("ok", false);
                            jSONObject.put("status", 0);
                            jSONObject.put("body", "");
                            jSONObject.put("error", String.valueOf(e));
                        } catch (Exception e2) {
                        }
                    }
                    final String jSONObject3 = jSONObject.toString();
                    Bridge.this.wv.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.4.1
                        @Override // java.lang.Runnable
                        public void run() {
                            Bridge.this.wv.evaluateJavascript("window.__kpReqResolve&&window.__kpReqResolve(" + i + "," + JSONObject.quote(jSONObject3) + ")", null);
                        }
                    });
                }
            });
        }

        private static class DlTask {
            volatile boolean cancelReq;
            JSONObject cfg;
            volatile HttpURLConnection conn;
            volatile long doneBytes;
            volatile boolean pauseReq;
            volatile boolean running;
            volatile long totalBytes;

            private DlTask() {
            }
        }

        private static class DlPause extends Exception {
            private DlPause() {
            }
        }

        private static class DlCancel extends Exception {
            private DlCancel() {
            }
        }

        /* JADX INFO: Access modifiers changed from: private */
        public File dlPartFile(String str) {
            File file = new File(this.ctx.getFilesDir(), "dlparts");
            if (!file.exists()) {
                file.mkdirs();
            }
            String replaceAll = str == null ? "x" : str.replaceAll("[^a-zA-Z0-9_-]", "");
            return new File(file, (replaceAll.length() != 0 ? replaceAll : "x") + ".part");
        }

        private void dlProgress(final String str, String str2, long j, long j2, String str3, String str4, String str5) {
            final JSONObject jSONObject = new JSONObject();
            try {
                jSONObject.put("state", str2);
                jSONObject.put("pct", j2 > 0 ? (int) ((100 * j) / j2) : 0);
                jSONObject.put("done", j);
                jSONObject.put("total", j2);
                if (str3 == null) {
                    str3 = "";
                }
                jSONObject.put("path", str3);
                if (str4 == null) {
                    str4 = "";
                }
                jSONObject.put("uri", str4);
                if (str5 == null) {
                    str5 = "";
                }
                jSONObject.put("error", str5);
            } catch (Exception e) {
            }
            this.wv.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.5
                @Override // java.lang.Runnable
                public void run() {
                    Bridge.this.wv.evaluateJavascript("window.__kpDlProgress&&window.__kpDlProgress(" + JSONObject.quote(str) + "," + JSONObject.quote(jSONObject.toString()) + ")", null);
                }
            });
        }

        @JavascriptInterface
        public boolean nDlExists(String str) {
            if (str == null || str.length() == 0) {
                return true;
            }
            try {
                ParcelFileDescriptor openFileDescriptor = this.ctx.getContentResolver().openFileDescriptor(Uri.parse(str), "r");
                if (openFileDescriptor == null) {
                    return false;
                }
                try {
                    openFileDescriptor.close();
                } catch (Exception e) {
                }
                return true;
            } catch (Exception e2) {
                return false;
            }
        }

        @JavascriptInterface
        public void nDlScan() {
            if (Build.VERSION.SDK_INT >= 33 && this.ctx.checkSelfPermission("android.permission.READ_MEDIA_AUDIO") != 0) {
                sPendingScan = true;
                final MusicActivity musicActivity = MusicActivity.sLive;
                if (musicActivity != null) {
                    musicActivity.runOnUiThread(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.6
                        @Override // java.lang.Runnable
                        public void run() {
                            try {
                                musicActivity.requestPermissions(new String[]{"android.permission.READ_MEDIA_AUDIO"}, MusicActivity.REQ_AUDIO_PERM);
                            } catch (Exception e) {
                            }
                        }
                    });
                }
            }
            this.pool.execute(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.7
                /* JADX WARN: Removed duplicated region for block: B:51:0x020a A[Catch: Exception -> 0x02d3, LOOP:1: B:51:0x020a->B:75:0x020a, LOOP_START, PHI: r2 r3 r16 r27 r28
                  0x020a: PHI (r2v3 java.lang.String) = (r2v0 java.lang.String), (r2v4 java.lang.String) binds: [B:50:0x0208, B:75:0x020a] A[DONT_GENERATE, DONT_INLINE]
                  0x020a: PHI (r3v2 java.lang.String) = (r3v0 java.lang.String), (r3v3 java.lang.String) binds: [B:50:0x0208, B:75:0x020a] A[DONT_GENERATE, DONT_INLINE]
                  0x020a: PHI (r16v1 java.lang.String) = (r16v0 java.lang.String), (r16v2 java.lang.String) binds: [B:50:0x0208, B:75:0x020a] A[DONT_GENERATE, DONT_INLINE]
                  0x020a: PHI (r27v6 java.lang.String) = (r27v5 java.lang.String), (r27v7 java.lang.String) binds: [B:50:0x0208, B:75:0x020a] A[DONT_GENERATE, DONT_INLINE]
                  0x020a: PHI (r28v4 java.lang.String) = (r28v3 java.lang.String), (r28v5 java.lang.String) binds: [B:50:0x0208, B:75:0x020a] A[DONT_GENERATE, DONT_INLINE], TryCatch #5 {Exception -> 0x02d3, blocks: (B:49:0x01d6, B:51:0x020a, B:53:0x0210, B:56:0x021e, B:59:0x022c, B:62:0x0244, B:64:0x0252, B:66:0x025a, B:68:0x0262, B:70:0x026a, B:73:0x0273, B:86:0x0228, B:87:0x021a, B:89:0x02cf), top: B:48:0x01d6 }] */
                @Override // java.lang.Runnable
                /*
                    Code decompiled incorrectly, please refer to instructions dump.
                    To view partially-correct add '--show-bad-code' argument
                */
                public void run() {
                    /*
                        Method dump skipped, instructions count: 744
                        To view this dump add '--comments-level debug' option
                    */
                    throw new UnsupportedOperationException("Method not decompiled: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.AnonymousClass7.run():void");
                }
            });
        }

        /* JADX INFO: Access modifiers changed from: private */
        public static String dlScanFolder(String str) {
            if (str == null || !str.startsWith("Download/yoyomusic/")) {
                return "";
            }
            String substring = str.substring("Download/yoyomusic/".length());
            int indexOf = substring.indexOf(47);
            return indexOf >= 0 ? substring.substring(0, indexOf) : substring;
        }

        @JavascriptInterface
        public void nDownload(final String str, final String str2) {
            this.pool.execute(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.8
                @Override // java.lang.Runnable
                public void run() {
                    DlTask dlTask = (DlTask) Bridge.this.dlTasks.get(str);
                    if (dlTask == null) {
                        dlTask = new DlTask();
                        Bridge.this.dlTasks.put(str, dlTask);
                    }
                    synchronized (dlTask) {
                        if (dlTask.running) {
                            return;
                        }
                        try {
                            String str3 = str2;
                            if (str3 == null) {
                                str3 = "{}";
                            }
                            dlTask.cfg = new JSONObject(str3);
                        } catch (Exception e) {
                            dlTask.cfg = new JSONObject();
                        }
                        dlTask.pauseReq = false;
                        dlTask.cancelReq = false;
                        dlTask.running = true;
                        Bridge.this.runDownload(str, dlTask);
                    }
                }
            });
        }

        @JavascriptInterface
        public void nDlPause(String str) {
            DlTask dlTask = this.dlTasks.get(str);
            if (dlTask == null) {
                return;
            }
            dlTask.pauseReq = true;
            HttpURLConnection httpURLConnection = dlTask.conn;
            if (httpURLConnection != null) {
                httpURLConnection.disconnect();
            }
        }

        @JavascriptInterface
        public void nDlDelete(final String str, final String str2) {
            DlTask dlTask = this.dlTasks.get(str);
            if (dlTask != null) {
                dlTask.cancelReq = true;
                HttpURLConnection httpURLConnection = dlTask.conn;
                if (httpURLConnection != null) {
                    httpURLConnection.disconnect();
                }
            }
            this.pool.execute(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.9
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        File dlPartFile = Bridge.this.dlPartFile(str);
                        if (dlPartFile.exists()) {
                            dlPartFile.delete();
                        }
                    } catch (Exception e) {
                    }
                    String str3 = str2;
                    if (str3 != null && str3.length() > 0) {
                        try {
                            if (str2.startsWith("content://")) {
                                Bridge.this.ctx.getContentResolver().delete(Uri.parse(str2), null, null);
                            } else {
                                File file = new File(str2);
                                if (file.exists()) {
                                    file.delete();
                                }
                            }
                        } catch (Exception e2) {
                        }
                    }
                }
            });
        }

        /* JADX INFO: Access modifiers changed from: private */
        /* JADX WARN: Code restructure failed: missing block: B:163:0x017d, code lost:
        
            r8.close();
         */
        /* JADX WARN: Code restructure failed: missing block: B:166:0x0180, code lost:
        
            r15.close();
         */
        /* JADX WARN: Code restructure failed: missing block: B:169:0x0187, code lost:
        
            if (r23.totalBytes <= 0) goto L88;
         */
        /* JADX WARN: Code restructure failed: missing block: B:171:0x018f, code lost:
        
            if (r23.doneBytes < r23.totalBytes) goto L86;
         */
        /* JADX WARN: Code restructure failed: missing block: B:174:0x0199, code lost:
        
            throw new java.lang.Exception("网络中断，可继续下载");
         */
        /* JADX WARN: Code restructure failed: missing block: B:177:0x019e, code lost:
        
            finishDownload(r22, r23, r14);
         */
        /* JADX WARN: Code restructure failed: missing block: B:178:0x01a1, code lost:
        
            r23.running = false;
            r23.conn = null;
         */
        /* JADX WARN: Code restructure failed: missing block: B:179:?, code lost:
        
            return;
         */
        /* JADX WARN: Code restructure failed: missing block: B:181:0x01bd, code lost:
        
            r11 = r21;
            r2 = r22;
         */
        /* JADX WARN: Code restructure failed: missing block: B:182:0x0321, code lost:
        
            r15 = r12;
            r16 = r15;
            r11 = r11;
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:185:0x02ef, code lost:
        
            r14 = r12;
            r15 = r14;
            r12 = r12;
            r14 = r14;
         */
        /* JADX WARN: Code restructure failed: missing block: B:186:0x01ae, code lost:
        
            r0 = e;
         */
        /* JADX WARN: Code restructure failed: missing block: B:187:0x01af, code lost:
        
            r11 = r21;
            r2 = r22;
         */
        /* JADX WARN: Code restructure failed: missing block: B:188:0x0275, code lost:
        
            r15 = r12;
            r16 = r15;
            r11 = r11;
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:189:0x01a9, code lost:
        
            r0 = th;
         */
        /* JADX WARN: Code restructure failed: missing block: B:191:0x0260, code lost:
        
            r1 = r0;
            r10 = r12;
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:192:0x026e, code lost:
        
            r16 = r10;
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:195:0x01d7, code lost:
        
            r11 = r21;
            r2 = r22;
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:196:0x0236, code lost:
        
            r16 = r12;
            r11 = r11;
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:198:0x01d0, code lost:
        
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:199:0x022f, code lost:
        
            r14 = r12;
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:200:0x01c8, code lost:
        
            r0 = e;
         */
        /* JADX WARN: Code restructure failed: missing block: B:201:0x01c9, code lost:
        
            r11 = r21;
            r2 = r22;
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:202:0x0227, code lost:
        
            r16 = r12;
            r11 = r11;
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:203:0x01c3, code lost:
        
            r0 = th;
         */
        /* JADX WARN: Code restructure failed: missing block: B:204:0x01c4, code lost:
        
            r12 = r12;
         */
        /* JADX WARN: Code restructure failed: missing block: B:205:0x021e, code lost:
        
            r1 = r0;
            r16 = r12;
            r12 = r12;
         */
        /* JADX WARN: Multi-variable type inference failed */
        /* JADX WARN: Removed duplicated region for block: B:102:? A[SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:103:0x0360 A[EXC_TOP_SPLITTER, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:31:0x02a0 A[Catch: all -> 0x02e9, TryCatch #8 {all -> 0x02e9, blocks: (B:29:0x0278, B:52:0x027c, B:54:0x0282, B:56:0x0287, B:31:0x02a0, B:33:0x02a4, B:46:0x02b8, B:49:0x02cf, B:50:0x02ca, B:61:0x0324, B:63:0x032a, B:65:0x032f), top: B:3:0x000e }] */
        /* JADX WARN: Removed duplicated region for block: B:37:0x02e4 A[Catch: Exception -> 0x0316, TRY_ENTER, TRY_LEAVE, TryCatch #29 {Exception -> 0x0316, blocks: (B:37:0x02e4, B:83:0x0312, B:69:0x0355), top: B:2:0x000e }] */
        /* JADX WARN: Removed duplicated region for block: B:41:? A[RETURN, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:42:0x02dd A[EXC_TOP_SPLITTER, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:51:0x027c A[EXC_TOP_SPLITTER, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:63:0x032a A[Catch: all -> 0x02e9, Exception -> 0x032e, TRY_LEAVE, TryCatch #1 {Exception -> 0x032e, blocks: (B:61:0x0324, B:63:0x032a), top: B:60:0x0324 }] */
        /* JADX WARN: Removed duplicated region for block: B:69:0x0355 A[Catch: Exception -> 0x0316, TRY_ENTER, TRY_LEAVE, TryCatch #29 {Exception -> 0x0316, blocks: (B:37:0x02e4, B:83:0x0312, B:69:0x0355), top: B:2:0x000e }] */
        /* JADX WARN: Removed duplicated region for block: B:70:? A[RETURN, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:71:0x034e A[EXC_TOP_SPLITTER, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:83:0x0312 A[Catch: Exception -> 0x0316, TRY_ENTER, TRY_LEAVE, TryCatch #29 {Exception -> 0x0316, blocks: (B:37:0x02e4, B:83:0x0312, B:69:0x0355), top: B:2:0x000e }] */
        /* JADX WARN: Removed duplicated region for block: B:84:? A[RETURN, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:85:0x030b A[EXC_TOP_SPLITTER, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:96:0x0367 A[EXC_TOP_SPLITTER, SYNTHETIC] */
        /* JADX WARN: Type inference failed for: r11v0, types: [com.github.tvbox.osc.mobile.webhome.MusicActivity$Bridge] */
        /* JADX WARN: Type inference failed for: r11v1 */
        /* JADX WARN: Type inference failed for: r11v19 */
        /* JADX WARN: Type inference failed for: r11v2 */
        /* JADX WARN: Type inference failed for: r11v21 */
        /* JADX WARN: Type inference failed for: r12v0, types: [java.lang.String] */
        /* JADX WARN: Type inference failed for: r12v14 */
        /* JADX WARN: Type inference failed for: r12v2 */
        /* JADX WARN: Type inference failed for: r12v3 */
        /* JADX WARN: Type inference failed for: r12v37, types: [com.github.tvbox.osc.mobile.webhome.MusicActivity$1] */
        /* JADX WARN: Type inference failed for: r12v4 */
        /* JADX WARN: Type inference failed for: r12v6 */
        /* JADX WARN: Type inference failed for: r12v7 */
        /* JADX WARN: Type inference failed for: r12v8 */
        /* JADX WARN: Type inference failed for: r14v2, types: [java.io.OutputStream] */
        /* JADX WARN: Type inference failed for: r14v3 */
        /* JADX WARN: Type inference failed for: r14v4 */
        /* JADX WARN: Type inference failed for: r14v5 */
        /* JADX WARN: Type inference failed for: r14v6 */
        /* JADX WARN: Type inference failed for: r14v7 */
        /* JADX WARN: Type inference failed for: r16v0 */
        /* JADX WARN: Type inference failed for: r16v1 */
        /* JADX WARN: Type inference failed for: r16v10 */
        /* JADX WARN: Type inference failed for: r16v11 */
        /* JADX WARN: Type inference failed for: r16v13 */
        /* JADX WARN: Type inference failed for: r16v14 */
        /* JADX WARN: Type inference failed for: r16v15 */
        /* JADX WARN: Type inference failed for: r16v16 */
        /* JADX WARN: Type inference failed for: r16v17 */
        /* JADX WARN: Type inference failed for: r16v18 */
        /* JADX WARN: Type inference failed for: r16v19 */
        /* JADX WARN: Type inference failed for: r16v2 */
        /* JADX WARN: Type inference failed for: r16v20 */
        /* JADX WARN: Type inference failed for: r16v21 */
        /* JADX WARN: Type inference failed for: r16v3, types: [java.io.OutputStream] */
        /* JADX WARN: Type inference failed for: r16v6, types: [java.io.OutputStream] */
        /* JADX WARN: Type inference failed for: r16v7, types: [java.io.OutputStream] */
        /* JADX WARN: Type inference failed for: r16v9 */
        /*
            Code decompiled incorrectly, please refer to instructions dump.
            To view partially-correct add '--show-bad-code' argument
        */
        public void runDownload(java.lang.String r22, com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.DlTask r23) {
            /*
                Method dump skipped, instructions count: 877
                To view this dump add '--comments-level debug' option
            */
            throw new UnsupportedOperationException("Method not decompiled: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.runDownload(java.lang.String, com.github.tvbox.osc.mobile.webhome.MusicActivity$Bridge$DlTask):void");
        }

        /* JADX WARN: Removed duplicated region for block: B:16:0x00ef A[Catch: all -> 0x00cb, TRY_ENTER, TRY_LEAVE, TryCatch #5 {all -> 0x00cb, blocks: (B:93:0x0080, B:97:0x008e, B:99:0x0098, B:101:0x009d, B:16:0x00ef, B:21:0x0100, B:106:0x00a9, B:108:0x00ad, B:110:0x00b4), top: B:92:0x0080 }] */
        /* JADX WARN: Removed duplicated region for block: B:21:0x0100 A[Catch: all -> 0x00cb, TRY_ENTER, TRY_LEAVE, TryCatch #5 {all -> 0x00cb, blocks: (B:93:0x0080, B:97:0x008e, B:99:0x0098, B:101:0x009d, B:16:0x00ef, B:21:0x0100, B:106:0x00a9, B:108:0x00ad, B:110:0x00b4), top: B:92:0x0080 }] */
        /* JADX WARN: Removed duplicated region for block: B:27:0x0177  */
        /* JADX WARN: Removed duplicated region for block: B:39:0x01ef A[EXC_TOP_SPLITTER, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:43:0x01e8 A[EXC_TOP_SPLITTER, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:59:0x0220 A[EXC_TOP_SPLITTER, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:63:0x0219 A[EXC_TOP_SPLITTER, SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:67:0x0182 A[Catch: all -> 0x01fb, TRY_ENTER, TRY_LEAVE, TryCatch #11 {all -> 0x01fb, blocks: (B:25:0x0171, B:28:0x0198, B:67:0x0182, B:70:0x018b, B:90:0x0164), top: B:89:0x0164 }] */
        /* JADX WARN: Removed duplicated region for block: B:80:0x0137  */
        /* JADX WARN: Removed duplicated region for block: B:84:0x016a  */
        /* JADX WARN: Removed duplicated region for block: B:88:0x0150  */
        /* JADX WARN: Unreachable blocks removed: 1, instructions: 1 */
        /*
            Code decompiled incorrectly, please refer to instructions dump.
            To view partially-correct add '--show-bad-code' argument
        */
        private void finishDownload(java.lang.String r24, com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.DlTask r25, java.io.File r26) throws java.lang.Exception {
            /*
                Method dump skipped, instructions count: 555
                To view this dump add '--comments-level debug' option
            */
            throw new UnsupportedOperationException("Method not decompiled: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.finishDownload(java.lang.String, com.github.tvbox.osc.mobile.webhome.MusicActivity$Bridge$DlTask, java.io.File):void");
        }

        private byte[] dlHead(File file, int i) throws Exception {
            FileInputStream fileInputStream = new FileInputStream(file);
            byte[] bArr = new byte[i];
            int i2 = 0;
            while (i2 < i) {
                int read = fileInputStream.read(bArr, i2, i - i2);
                if (read <= 0) {
                    break;
                }
                i2 += read;
            }
            fileInputStream.close();
            if (i2 < i) {
                byte[] bArr2 = new byte[i2];
                System.arraycopy(bArr, 0, bArr2, 0, i2);
                return bArr2;
            }
            return bArr;
        }

        private void dlDecryptFile(File file, File file2, Qmc.Cipher cipher) throws Exception {
            FileInputStream fileInputStream = new FileInputStream(file);
            FileOutputStream fileOutputStream = new FileOutputStream(file2);
            byte[] bArr = new byte[65536];
            long j = 0;
            while (true) {
                int read = fileInputStream.read(bArr);
                if (read > 0) {
                    byte[] bArr2 = new byte[read];
                    System.arraycopy(bArr, 0, bArr2, 0, read);
                    fileOutputStream.write(cipher.decrypt(bArr2, read, j), 0, read);
                    j += read;
                } else {
                    fileInputStream.close();
                    fileOutputStream.close();
                    return;
                }
            }
        }

        private int dlReadFully(InputStream inputStream, byte[] bArr) throws Exception {
            int read;
            int i = 0;
            while (i < bArr.length && (read = inputStream.read(bArr, i, bArr.length - i)) > 0) {
                i += read;
            }
            return i;
        }

        private void dlCopyTail(InputStream inputStream, OutputStream outputStream) throws Exception {
            byte[] bArr = new byte[65536];
            while (true) {
                int read = inputStream.read(bArr);
                if (read <= 0) {
                    return;
                } else {
                    outputStream.write(bArr, 0, read);
                }
            }
        }

        private byte[] dlMp3Frames(String str, String str2, String str3, String str4, byte[] bArr, String str5) throws Exception {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            if (str != null && str.length() > 0) {
                byteArrayOutputStream.write(dlFrameText("TIT2", str));
            }
            if (str2 != null && str2.length() > 0) {
                byteArrayOutputStream.write(dlFrameText("TPE1", str2));
            }
            if (str3 != null && str3.length() > 0) {
                byteArrayOutputStream.write(dlFrameText("TALB", str3));
            }
            if (str4 != null && str4.length() > 0) {
                ByteArrayOutputStream byteArrayOutputStream2 = new ByteArrayOutputStream();
                byteArrayOutputStream2.write(1);
                byteArrayOutputStream2.write(101);
                byteArrayOutputStream2.write(110);
                byteArrayOutputStream2.write(103);
                byteArrayOutputStream2.write(255);
                byteArrayOutputStream2.write(254);
                byteArrayOutputStream2.write(0);
                byteArrayOutputStream2.write(0);
                byteArrayOutputStream2.write(str4.getBytes("UTF-16LE"));
                byteArrayOutputStream.write(dlFrame("USLT", byteArrayOutputStream2.toByteArray()));
            }
            if (bArr != null) {
                ByteArrayOutputStream byteArrayOutputStream3 = new ByteArrayOutputStream();
                byteArrayOutputStream3.write(0);
                if (str5 == null) {
                    str5 = "image/jpeg";
                }
                byteArrayOutputStream3.write(str5.getBytes("US-ASCII"));
                byteArrayOutputStream3.write(0);
                byteArrayOutputStream3.write(3);
                byteArrayOutputStream3.write(0);
                byteArrayOutputStream3.write(bArr);
                byteArrayOutputStream.write(dlFrame("APIC", byteArrayOutputStream3.toByteArray()));
            }
            return byteArrayOutputStream.toByteArray();
        }

        /* JADX WARN: Removed duplicated region for block: B:14:0x00b7 A[Catch: Exception -> 0x00d3, TRY_LEAVE, TryCatch #1 {Exception -> 0x00d3, blocks: (B:31:0x0031, B:33:0x0035, B:35:0x0039, B:37:0x003e, B:40:0x0066, B:11:0x0073, B:14:0x00b7), top: B:30:0x0031 }] */
        /*
            Code decompiled incorrectly, please refer to instructions dump.
            To view partially-correct add '--show-bad-code' argument
        */
        private boolean dlTagMp3File(java.io.File r18, java.io.File r19, java.lang.String r20, java.lang.String r21, java.lang.String r22, java.lang.String r23, byte[] r24, java.lang.String r25) {
            /*
                Method dump skipped, instructions count: 218
                To view this dump add '--comments-level debug' option
            */
            throw new UnsupportedOperationException("Method not decompiled: com.github.tvbox.osc.mobile.webhome.MusicActivity.Bridge.dlTagMp3File(java.io.File, java.io.File, java.lang.String, java.lang.String, java.lang.String, java.lang.String, byte[], java.lang.String):boolean");
        }

        /* JADX WARN: Type inference failed for: r7v0 */
        /* JADX WARN: Type inference failed for: r7v1, types: [boolean] */
        /* JADX WARN: Type inference failed for: r7v16 */
        private boolean dlTagFlacFile(File file, File file2, String str, String str2, String str3, String str4, byte[] bArr, String str5) {
            ?? r7 = 0;
            try {
                FileInputStream fileInputStream = new FileInputStream(file);
                int i = 4;
                byte[] bArr2 = new byte[4];
                if (dlReadFully(fileInputStream, bArr2) >= 4 && bArr2[0] == 102) {
                    char c = 1;
                    if (bArr2[1] == 76 && bArr2[2] == 97 && bArr2[3] == 67) {
                        ArrayList arrayList = new ArrayList();
                        ArrayList arrayList2 = new ArrayList();
                        byte[] bArr3 = null;
                        byte[] bArr4 = null;
                        byte[] bArr5 = null;
                        boolean z = false;
                        while (!z) {
                            byte[] bArr6 = new byte[i];
                            if (dlReadFully(fileInputStream, bArr6) < i) {
                                fileInputStream.close();
                                return r7;
                            }
                            int i2 = bArr6[r7] & 255;
                            boolean z2 = (i2 & 128) != 0;
                            int i3 = i2 & 127;
                            int i4 = ((bArr6[c] & 255) << 16) | ((bArr6[2] & 255) << 8) | (bArr6[3] & 255);
                            if (i4 >= 0 && i4 <= 67108864) {
                                byte[] bArr7 = new byte[i4];
                                if (dlReadFully(fileInputStream, bArr7) < i4) {
                                    fileInputStream.close();
                                    return false;
                                }
                                if (i3 == 0) {
                                    bArr4 = bArr7;
                                } else if (i3 == 4) {
                                    bArr3 = bArr7;
                                } else if (i3 == 6) {
                                    bArr5 = bArr7;
                                } else {
                                    arrayList2.add(Integer.valueOf(i3));
                                    arrayList.add(bArr7);
                                }
                                z = z2;
                                r7 = 0;
                                i = 4;
                                c = 1;
                            }
                            fileInputStream.close();
                            return false;
                        }
                        if (bArr4 == null) {
                            fileInputStream.close();
                            return false;
                        }
                        ArrayList arrayList3 = new ArrayList();
                        if (str != null && str.length() > 0) {
                            arrayList3.add("TITLE=" + str);
                        }
                        if (str2 != null && str2.length() > 0) {
                            arrayList3.add("ARTIST=" + str2);
                        }
                        if (str3 != null && str3.length() > 0) {
                            arrayList3.add("ALBUM=" + str3);
                        }
                        if (str4 != null && str4.length() > 0) {
                            arrayList3.add("LYRICS=" + str4);
                        }
                        if (arrayList3.size() > 0) {
                            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                            byte[] bytes = "yoyo".getBytes("UTF-8");
                            dlLe32(byteArrayOutputStream, bytes.length);
                            byteArrayOutputStream.write(bytes);
                            dlLe32(byteArrayOutputStream, arrayList3.size());
                            Iterator it = arrayList3.iterator();
                            while (it.hasNext()) {
                                byte[] bytes2 = ((String) it.next()).getBytes("UTF-8");
                                dlLe32(byteArrayOutputStream, bytes2.length);
                                byteArrayOutputStream.write(bytes2);
                            }
                            bArr3 = byteArrayOutputStream.toByteArray();
                        }
                        byte[] bArr8 = bArr3;
                        if (bArr != null) {
                            ByteArrayOutputStream byteArrayOutputStream2 = new ByteArrayOutputStream();
                            byte[] bytes3 = (str5 == null ? "image/jpeg" : str5).getBytes("US-ASCII");
                            dlBe32(byteArrayOutputStream2, 3);
                            dlBe32(byteArrayOutputStream2, bytes3.length);
                            byteArrayOutputStream2.write(bytes3);
                            dlBe32(byteArrayOutputStream2, 0);
                            dlBe32(byteArrayOutputStream2, 0);
                            dlBe32(byteArrayOutputStream2, 0);
                            dlBe32(byteArrayOutputStream2, 0);
                            dlBe32(byteArrayOutputStream2, 0);
                            dlBe32(byteArrayOutputStream2, bArr.length);
                            byteArrayOutputStream2.write(bArr);
                            bArr5 = byteArrayOutputStream2.toByteArray();
                        }
                        byte[] bArr9 = bArr5;
                        ArrayList arrayList4 = new ArrayList();
                        ArrayList arrayList5 = new ArrayList();
                        arrayList5.add(0);
                        arrayList4.add(bArr4);
                        if (bArr8 != null) {
                            arrayList5.add(4);
                            arrayList4.add(bArr8);
                        }
                        if (bArr9 != null) {
                            arrayList5.add(6);
                            arrayList4.add(bArr9);
                        }
                        for (int i5 = 0; i5 < arrayList.size(); i5++) {
                            arrayList5.add((Integer) arrayList2.get(i5));
                            arrayList4.add((byte[]) arrayList.get(i5));
                        }
                        FileOutputStream fileOutputStream = new FileOutputStream(file2);
                        fileOutputStream.write(102);
                        fileOutputStream.write(76);
                        fileOutputStream.write(97);
                        fileOutputStream.write(67);
                        int i6 = 0;
                        while (i6 < arrayList4.size()) {
                            byte[] bArr10 = (byte[]) arrayList4.get(i6);
                            fileOutputStream.write((i6 == arrayList4.size() - 1 ? 128 : 0) | (((Integer) arrayList5.get(i6)).intValue() & 127));
                            fileOutputStream.write((bArr10.length >>> 16) & 255);
                            fileOutputStream.write((bArr10.length >>> 8) & 255);
                            fileOutputStream.write(bArr10.length & 255);
                            fileOutputStream.write(bArr10);
                            i6++;
                        }
                        dlCopyTail(fileInputStream, fileOutputStream);
                        fileInputStream.close();
                        fileOutputStream.close();
                        return true;
                    }
                }
                fileInputStream.close();
                return false;
            } catch (Exception e) {
                return false;
            }
        }

        private String[] dlSaveFile(String str, String str2, String str3, File file) throws Exception {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues contentValues = new ContentValues();
                contentValues.put("_display_name", str);
                contentValues.put("mime_type", str2);
                contentValues.put("relative_path", Environment.DIRECTORY_DOWNLOADS + "/" + str3);
                Uri insert = this.ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues);
                if (insert == null) {
                    throw new Exception("mediastore insert failed");
                }
                OutputStream openOutputStream = this.ctx.getContentResolver().openOutputStream(insert);
                if (openOutputStream == null) {
                    throw new Exception("mediastore open failed");
                }
                FileInputStream fileInputStream = new FileInputStream(file);
                dlCopyTail(fileInputStream, openOutputStream);
                fileInputStream.close();
                openOutputStream.close();
                return new String[]{Environment.DIRECTORY_DOWNLOADS + "/" + str3 + "/" + str, insert.toString()};
            }
            File file2 = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), str3);
            if (!file2.exists() && !file2.mkdirs()) {
                throw new Exception("mkdir failed");
            }
            File file3 = new File(file2, str);
            FileOutputStream fileOutputStream = new FileOutputStream(file3);
            FileInputStream fileInputStream2 = new FileInputStream(file);
            dlCopyTail(fileInputStream2, fileOutputStream);
            fileInputStream2.close();
            fileOutputStream.close();
            return new String[]{file3.getAbsolutePath(), file3.getAbsolutePath()};
        }

        private String dlSanitize(String str) {
            if (str == null) {
                return "music";
            }
            String trim = str.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
            if (trim.length() > 80) {
                trim = trim.substring(0, 80).trim();
            }
            return trim.length() == 0 ? "music" : trim;
        }

        private byte[] dlFetch(String str, int i) throws Exception {
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str).openConnection();
            httpURLConnection.setRequestMethod("GET");
            httpURLConnection.setConnectTimeout(20000);
            httpURLConnection.setReadTimeout(60000);
            httpURLConnection.setInstanceFollowRedirects(true);
            httpURLConnection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36");
            int responseCode = httpURLConnection.getResponseCode();
            InputStream errorStream = responseCode >= 400 ? httpURLConnection.getErrorStream() : httpURLConnection.getInputStream();
            if (errorStream == null) {
                throw new Exception("http " + responseCode);
            }
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[65536];
            do {
                int read = errorStream.read(bArr);
                if (read > 0) {
                    byteArrayOutputStream.write(bArr, 0, read);
                } else {
                    errorStream.close();
                    if (responseCode >= 400) {
                        throw new Exception("http " + responseCode);
                    }
                    return byteArrayOutputStream.toByteArray();
                }
            } while (byteArrayOutputStream.size() <= i);
            errorStream.close();
            throw new Exception("file too large");
        }

        private String dlDetect(byte[] bArr) {
            if (bArr.length > 4 && bArr[0] == 102 && bArr[1] == 76 && bArr[2] == 97 && bArr[3] == 67) {
                return "flac";
            }
            if (bArr.length > 3 && bArr[0] == 73 && bArr[1] == 68 && bArr[2] == 51) {
                return "mp3";
            }
            if (bArr.length > 2 && (bArr[0] & 255) == 255 && (bArr[1] & 224) == 224) {
                return "mp3";
            }
            if (bArr.length > 8 && bArr[4] == 102 && bArr[5] == 116 && bArr[6] == 121 && bArr[7] == 112) {
                return "m4a";
            }
            if (bArr.length > 4 && bArr[0] == 79 && bArr[1] == 103 && bArr[2] == 103 && bArr[3] == 83) {
                return "ogg";
            }
            return null;
        }

        private byte[] dlFrameText(String str, String str2) throws Exception {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byteArrayOutputStream.write(1);
            byteArrayOutputStream.write(255);
            byteArrayOutputStream.write(254);
            byteArrayOutputStream.write(str2.getBytes("UTF-16LE"));
            return dlFrame(str, byteArrayOutputStream.toByteArray());
        }

        private byte[] dlFrame(String str, byte[] bArr) throws Exception {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byteArrayOutputStream.write(str.getBytes("US-ASCII"));
            byteArrayOutputStream.write((bArr.length >>> 24) & 255);
            byteArrayOutputStream.write((bArr.length >>> 16) & 255);
            byteArrayOutputStream.write((bArr.length >>> 8) & 255);
            byteArrayOutputStream.write(bArr.length & 255);
            byteArrayOutputStream.write(0);
            byteArrayOutputStream.write(0);
            byteArrayOutputStream.write(bArr);
            return byteArrayOutputStream.toByteArray();
        }

        private void dlLe32(ByteArrayOutputStream byteArrayOutputStream, int i) {
            byteArrayOutputStream.write(i & 255);
            byteArrayOutputStream.write((i >>> 8) & 255);
            byteArrayOutputStream.write((i >>> 16) & 255);
            byteArrayOutputStream.write((i >>> 24) & 255);
        }

        private void dlBe32(ByteArrayOutputStream byteArrayOutputStream, int i) {
            byteArrayOutputStream.write((i >>> 24) & 255);
            byteArrayOutputStream.write((i >>> 16) & 255);
            byteArrayOutputStream.write((i >>> 8) & 255);
            byteArrayOutputStream.write(i & 255);
        }
    }

    public void applySystemBars() {
        boolean z;
        boolean z2;
        try {
            Window window = getWindow();
            try {
                z = "1".equals(getSharedPreferences("music_ui", 0).getString("statusbar", null));
            } catch (Exception e) {
                z = false;
            }
            if (Build.VERSION.SDK_INT >= 28) {
                WindowManager.LayoutParams attributes = window.getAttributes();
                attributes.layoutInDisplayCutoutMode = 1;
                window.setAttributes(attributes);
            }
            if (Build.VERSION.SDK_INT < 30) {
                if (z) {
                    window.getDecorView().setSystemUiVisibility(4866);
                    return;
                } else {
                    window.getDecorView().setSystemUiVisibility(5894);
                    return;
                }
            }
            WindowInsetsController insetsController = window.getInsetsController();
            if (z) {
                window.setDecorFitsSystemWindows(true);
                if (insetsController != null) {
                    try {
                        z2 = "dark".equals(getSharedPreferences("music_ui", 0).getString("theme", null));
                    } catch (Exception e2) {
                        z2 = false;
                    }
                    insetsController.setSystemBarsAppearance(z2 ? 0 : 8, 8);
                    insetsController.show(WindowInsets.Type.statusBars());
                }
            } else {
                window.setDecorFitsSystemWindows(false);
                if (insetsController != null) {
                    insetsController.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                    insetsController.setSystemBarsBehavior(2);
                }
            }
        } catch (Throwable th) {
        }
    }

    @Override // android.app.Activity
    public void onRequestPermissionsResult(int i, String[] strArr, int[] iArr) {
        Bridge bridge;
        super.onRequestPermissionsResult(i, strArr, iArr);
        if (i == REQ_AUDIO_PERM && Bridge.sPendingScan) {
            Bridge.sPendingScan = false;
            if (iArr.length > 0 && iArr[0] == 0 && (bridge = this.bridge) != null) {
                bridge.nDlScan();
            }
        }
    }

    @Override // android.app.Activity, android.view.Window.Callback
    public void onWindowFocusChanged(boolean z) {
        super.onWindowFocusChanged(z);
        if (z) {
            applySystemBars();
        }
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        MusicService.dropHeldPage();
        Window window = getWindow();
        int i = -789010;
        try {
            if ("dark".equals(getSharedPreferences("music_ui", 0).getString("theme", null))) {
                i = -15855860;
            }
        } catch (Exception e) {
        }
        window.setBackgroundDrawable(new ColorDrawable(i));
        window.addFlags(Integer.MIN_VALUE);
        window.setStatusBarColor(0);
        window.setNavigationBarColor(0);
        window.getDecorView().setSystemUiVisibility(1792);
        applySystemBars();
        WebView webView = new WebView(this);
        this.webView = webView;
        webView.setBackgroundColor(i);
        setContentView(webView, new ViewGroup.LayoutParams(-1, -1));
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(2);
        webView.clearCache(true);
        settings.setMixedContentMode(0);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        sLive = this;
        Bridge bridge = new Bridge(this, webView);
        this.bridge = bridge;
        webView.addJavascriptInterface(bridge, "KpMusic");
        MusicService.registerSink(webView);
        webView.setWebChromeClient(new WebChromeClient() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.1
            @Override // android.webkit.WebChromeClient
            public boolean onShowFileChooser(WebView webView2, ValueCallback<Uri[]> valueCallback, WebChromeClient.FileChooserParams fileChooserParams) {
                if (MusicActivity.this.fileCallback != null) {
                    MusicActivity.this.fileCallback.onReceiveValue(null);
                }
                MusicActivity.this.fileCallback = valueCallback;
                Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
                intent.addCategory("android.intent.category.OPENABLE");
                intent.setType("*/*");
                try {
                    MusicActivity.this.startActivityForResult(intent, MusicActivity.REQ_FILE);
                    return true;
                } catch (Exception e2) {
                    MusicActivity.this.fileCallback = null;
                    valueCallback.onReceiveValue(null);
                    return true;
                }
            }
        });
        webView.setWebViewClient(new WebViewClient() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.2
            @Override // android.webkit.WebViewClient
            public WebResourceResponse shouldInterceptRequest(WebView webView2, WebResourceRequest webResourceRequest) {
                byte[] musicSdk;
                try {
                    String uri = webResourceRequest.getUrl().toString();
                    if (uri.contains("/android_asset/music/index.html")) {
                        byte[] musicPage = MusicActivity.this.musicPage();
                        if (musicPage != null) {
                            return new WebResourceResponse("text/html", "UTF-8", new ByteArrayInputStream(musicPage));
                        }
                    } else if (uri.contains("/android_asset/music/sdk.js") && (musicSdk = MusicActivity.this.musicSdk()) != null) {
                        return new WebResourceResponse("text/javascript", "UTF-8", new ByteArrayInputStream(musicSdk));
                    }
                } catch (Exception e2) {
                }
                return super.shouldInterceptRequest(webView2, webResourceRequest);
            }
        });
        String stringExtra = getIntent() != null ? getIntent().getStringExtra("route") : null;
        String str = "file:///android_asset/music/index.html";
        if (stringExtra != null && stringExtra.contains("search")) {
            str = "file:///android_asset/music/index.html#search";
        }
        webView.loadUrl(str);
    }

    private byte[] musicAssetDec(String str) {
        try {
            InputStream open = getAssets().open(str);
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[16384];
            while (true) {
                int read = open.read(bArr);
                if (read <= 0) {
                    open.close();
                    byte[] byteArray = byteArrayOutputStream.toByteArray();
                    byte[] bArr2 = new byte[12];
                    System.arraycopy(byteArray, 0, bArr2, 0, 12);
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(getPackageManager().getPackageInfo(getPackageName(), 64).signatures[0].toByteArray());
                    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                    cipher.init(2, new SecretKeySpec(digest, "AES"), new GCMParameterSpec(128, bArr2));
                    return cipher.doFinal(byteArray, 12, byteArray.length - 12);
                }
                byteArrayOutputStream.write(bArr, 0, read);
            }
        } catch (Exception e) {
            return null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public synchronized byte[] musicPage() {
        if (encPageBytes == null) {
            encPageBytes = musicAssetDec("music/index.html.enc");
        }
        return encPageBytes;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public synchronized byte[] musicSdk() {
        if (encSdkBytes == null) {
            encSdkBytes = musicAssetDec("music/sdk.js.enc");
        }
        return encSdkBytes;
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        if (this.backBusy) {
            return;
        }
        this.backBusy = true;
        try {
            WebView webView = this.webView;
            if (webView == null) {
                this.backBusy = false;
                exitMusic();
            } else {
                webView.evaluateJavascript("(function(){try{return !!(window.__musicBack&&window.__musicBack());}catch(e){return false}})()", new ValueCallback<String>() { // from class: com.github.tvbox.osc.mobile.webhome.MusicActivity.3
                    @Override // android.webkit.ValueCallback
                    public void onReceiveValue(String str) {
                        MusicActivity.this.backBusy = false;
                        if (!"true".equals(str)) {
                            MusicActivity.this.exitMusic();
                        }
                    }
                });
            }
        } catch (Exception e) {
            this.backBusy = false;
            exitMusic();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void exitMusic() {
        try {
            getSharedPreferences("music_cfg", 0).edit().putLong("suppressUntil", System.currentTimeMillis() + 5000).apply();
        } catch (Exception e) {
        }
        finish();
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        super.onActivityResult(i, i2, intent);
        if (i != REQ_FILE) {
            return;
        }
        ValueCallback<Uri[]> valueCallback = this.fileCallback;
        Uri[] uriArr = null;
        this.fileCallback = null;
        if (valueCallback == null) {
            return;
        }
        if (i2 == -1 && intent != null) {
            if (intent.getClipData() != null) {
                ClipData clipData = intent.getClipData();
                uriArr = new Uri[clipData.getItemCount()];
                for (int i3 = 0; i3 < clipData.getItemCount(); i3++) {
                    uriArr[i3] = clipData.getItemAt(i3).getUri();
                }
            } else if (intent.getData() != null) {
                uriArr = new Uri[]{intent.getData()};
            }
        }
        valueCallback.onReceiveValue(uriArr);
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        if (this.webView != null) {
            if (MusicService.hasTrack) {
                try {
                    ViewGroup viewGroup = (ViewGroup) this.webView.getParent();
                    if (viewGroup != null) {
                        viewGroup.removeView(this.webView);
                    }
                } catch (Exception e) {
                }
                MusicService.holdPage(this.webView);
            } else {
                MusicService.unregisterSink(this.webView);
                try {
                    this.webView.destroy();
                } catch (Exception e2) {
                }
            }
            this.webView = null;
        }
        super.onDestroy();
    }
}
