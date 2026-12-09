package com.github.tvbox.osc.mobile.ext.music;

import android.R;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.audiofx.Equalizer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.webkit.WebView;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class MusicService extends Service {
    public static final String ACTION_FAV = "com.koreplay.music.FAV";
    public static final String ACTION_NEXT = "com.koreplay.music.NEXT";
    public static final String ACTION_PREV = "com.koreplay.music.PREV";
    public static final String ACTION_STOP = "com.koreplay.music.STOP";
    public static final String ACTION_TOGGLE = "com.koreplay.music.TOGGLE";
    private static final String CHANNEL = "music_playback";
    private static final int NOTIF_ID = 41;
    private static WebView heldPage;
    private static MusicService instance;
    private static WebView sink;
    private Bitmap coverBmp;
    private AudioFocusRequest focusReq;
    private MediaPlayer mp;
    private String proxyLoggedFor;
    private ServerSocket proxySocket;
    private volatile String proxyTarget;
    private MediaSession session;
    private Handler startHandler;
    private HandlerThread startThread;
    private Runnable ticker;
    private static String[] histTrack = null;
    public static String curUrl = "";
    public static String curTitle = "";
    public static String curSinger = "";
    public static String curCover = "";
    public static String curMeta = "";
    public static boolean curFav = false;
    public static boolean hasTrack = false;
    public static int startPosMs = 0;
    private static final ArrayList<String> LOG = new ArrayList<>();
    public static volatile boolean logEnabled = false;
    public static String queueMeta = "";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private int seekOnStartMs = 0;
    private String seekOnStartUrl = null;
    private int fadeGen = 0;
    private String coverBmpUrl = "";
    private boolean coverFetching = false;
    private boolean playing = false;
    private boolean completed = false;
    private boolean preparing = false;
    private boolean looping = false;
    private int tailLastPos = -1;
    private int tailStall = 0;
    private boolean preparedOnce = false;
    private boolean mpHealthy = false;
    private String startingUrl = null;
    private final ArrayList<String[]> window = new ArrayList<>();
    private String[] advanceTrack = null;
    private Handler ui = new Handler(Looper.getMainLooper());
    private int startSeq = 0;
    private int proxyPort = -1;
    private volatile boolean proxyRunning = false;
    private String startStep = "?";
    private volatile boolean playerReady = false;
    private boolean focusPaused = false;
    private Equalizer eq = null;
    private boolean eqEnabled = false;
    private short[] eqLevels = null;
    private boolean eqLoaded = false;
    private int[] eqFreqs = null;
    private short eqMin = -1500;
    private short eqMax = 1500;
    private String[] eqPresetNames = null;
    private short eqCurPreset = -1;
    private int eqPendingPreset = -1;

    static /* synthetic */ int access$1704(MusicService musicService) {
        int i = musicService.tailStall + 1;
        musicService.tailStall = i;
        return i;
    }

    private static void pushHistory() {
        String str;
        if (hasTrack && (str = curUrl) != null && str.length() > 0) {
            histTrack = new String[]{curUrl, curTitle, curSinger, curCover, curMeta};
        }
    }

    public static void setLogEnabled(boolean z) {
        logEnabled = z;
        if (!z) {
            ArrayList<String> arrayList = LOG;
            synchronized (arrayList) {
                arrayList.clear();
            }
        }
    }

    static void log(String str) {
        if (logEnabled) {
            String format = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
            ArrayList<String> arrayList = LOG;
            synchronized (arrayList) {
                arrayList.add(format + " " + str);
                while (true) {
                    ArrayList<String> arrayList2 = LOG;
                    if (arrayList2.size() > 24) {
                        arrayList2.remove(0);
                    }
                }
            }
        }
    }

    public static void logFromPage(String str) {
        log("page: " + str);
    }

    static String logText() {
        String join;
        ArrayList<String> arrayList = LOG;
        synchronized (arrayList) {
            join = TextUtils.join("\n", arrayList);
        }
        return join;
    }

    public static void registerSink(WebView webView) {
        sink = webView;
        pushState("state");
    }

    public static void unregisterSink(WebView webView) {
        if (sink == webView) {
            sink = null;
        }
    }

    public static void setQueueMeta(String str) {
        if (str == null) {
            str = "";
        }
        queueMeta = str;
    }

    public static String getQueueMeta() {
        return queueMeta;
    }

    public static void holdPage(WebView webView) {
        WebView webView2 = heldPage;
        if (webView2 == webView) {
            return;
        }
        if (webView2 != null) {
            try {
                webView2.destroy();
            } catch (Throwable th) {
            }
        }
        heldPage = webView;
        log("page held: background queue driver");
    }

    public static void dropHeldPage() {
        WebView webView = heldPage;
        if (webView == null) {
            return;
        }
        heldPage = null;
        if (sink == webView) {
            sink = null;
        }
        try {
            webView.destroy();
        } catch (Throwable th) {
        }
        log("page dropped");
    }

    public static void setWindow(final String str) {
        MusicService musicService = instance;
        if (musicService != null) {
            MAIN.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.1
                @Override // java.lang.Runnable
                public void run() {
                    MusicService.this.applyWindow(str);
                }
            });
        }
    }

    public static void setLooping(final boolean z) {
        MusicService musicService = instance;
        if (musicService != null) {
            MAIN.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.2
                @Override // java.lang.Runnable
                public void run() {
                    MusicService.this.applyLooping(z);
                }
            });
        }
    }

    public static void playNew(Context context, String str, String str2, String str3, String str4, String str5) {
        log("playNew: " + str2);
        pushHistory();
        if (str == null) {
            str = "";
        }
        curUrl = str;
        if (str2 == null) {
            str2 = "";
        }
        curTitle = str2;
        if (str3 == null) {
            str3 = "";
        }
        curSinger = str3;
        if (str4 == null) {
            str4 = "";
        }
        curCover = str4;
        if (str5 == null) {
            str5 = "";
        }
        curMeta = str5;
        hasTrack = true;
        Intent intent = new Intent(context, (Class<?>) MusicService.class);
        if (Build.VERSION.SDK_INT < 26) {
            context.startService(intent);
        } else {
            context.startForegroundService(intent);
        }
    }

    public static void pausePlayback() {
        MusicService musicService = instance;
        if (musicService != null) {
            MAIN.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.3
                @Override // java.lang.Runnable
                public void run() {
                    MusicService.this.doPause("bridge");
                }
            });
        }
    }

    public static void resumePlayback() {
        MusicService musicService = instance;
        if (musicService != null) {
            MAIN.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.4
                @Override // java.lang.Runnable
                public void run() {
                    MusicService.this.doResume();
                }
            });
        }
    }

    public static void seekTo(final int i) {
        MusicService musicService = instance;
        if (musicService != null) {
            MAIN.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.5
                @Override // java.lang.Runnable
                public void run() {
                    MusicService.this.doSeek(i);
                }
            });
        }
    }

    public static void stopPlayback() {
        queueMeta = "";
        MusicService musicService = instance;
        if (musicService != null) {
            MAIN.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.6
                @Override // java.lang.Runnable
                public void run() {
                    MusicService.dropHeldPage();
                    MusicService.this.doStop();
                    MusicService.this.stopForeground(true);
                    MusicService.this.stopSelf();
                }
            });
        }
    }

    public static String stateJson() {
        try {
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("has", hasTrack && instance != null);
            MusicService musicService = instance;
            if (musicService != null) {
                jSONObject.put("playing", musicService.playing);
                jSONObject.put("position", instance.posMs());
                jSONObject.put("duration", instance.durMs());
            } else {
                jSONObject.put("playing", false);
                jSONObject.put("position", 0);
                jSONObject.put("duration", 0);
            }
            jSONObject.put("title", curTitle);
            jSONObject.put("singer", curSinger);
            jSONObject.put("cover", curCover);
            jSONObject.put("meta", curMeta);
            jSONObject.put("log", logText());
            MusicService musicService2 = instance;
            if (musicService2 != null) {
                synchronized (musicService2.window) {
                    jSONObject.put("windowLeft", instance.window.size());
                }
            }
            return jSONObject.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void pushState(String str) {
        if (instance == null) {
            return;
        }
        try {
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("type", str);
            jSONObject.put("playing", instance.playing);
            jSONObject.put("position", instance.posMs());
            jSONObject.put("duration", instance.durMs());
            pushJson(jSONObject);
        } catch (Exception e) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void pushJson(JSONObject jSONObject) {
        if (sink == null) {
            return;
        }
        try {
            final String str = "window.__kpNative&&window.__kpNative(" + JSONObject.quote(jSONObject.toString()) + ")";
            final WebView webView = sink;
            webView.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.7
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        webView.evaluateJavascript(str, null);
                    } catch (Exception e) {
                    }
                }
            });
        } catch (Exception e) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyWindow(String str) {
        ArrayList arrayList = new ArrayList();
        try {
            if (str == null) {
                str = "[]";
            }
            JSONArray jSONArray = new JSONArray(str);
            for (int i = 0; i < jSONArray.length() && arrayList.size() < 4; i++) {
                JSONObject jSONObject = jSONArray.getJSONObject(i);
                String optString = jSONObject.optString("url", "");
                if (optString.length() != 0) {
                    arrayList.add(new String[]{optString, jSONObject.optString("title", ""), jSONObject.optString("singer", ""), jSONObject.optString("cover", ""), jSONObject.optString("meta", "")});
                }
            }
        } catch (Exception e) {
        }
        synchronized (this.window) {
            this.window.clear();
            this.window.addAll(arrayList);
        }
        log("window set: " + arrayList.size());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyLooping(boolean z) {
        this.looping = z;
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        try {
            logEnabled = "1".equals(getSharedPreferences("music_ui", 0).getString("logon", "0"));
        } catch (Exception e) {
        }
        try {
            FloatPlayer.init(getApplication());
        } catch (Throwable th) {
        }
        HandlerThread handlerThread = new HandlerThread("music-start");
        this.startThread = handlerThread;
        handlerThread.start();
        this.startHandler = new Handler(this.startThread.getLooper());
        instance = this;
        NotificationManager notificationManager = (NotificationManager) getSystemService("notification");
        if (Build.VERSION.SDK_INT >= 26 && notificationManager != null) {
            NotificationChannel notificationChannel = new NotificationChannel(CHANNEL, "音乐播放", 2);
            notificationChannel.setDescription("音乐后台播放控制");
            notificationManager.createNotificationChannel(notificationChannel);
        }
        try {
            MediaSession mediaSession = new MediaSession(this, "KoreplayMusic");
            this.session = mediaSession;
            mediaSession.setCallback(new MediaSession.Callback() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.8
                @Override // android.media.session.MediaSession.Callback
                public void onPlay() {
                    MusicService.resumePlayback();
                }

                @Override // android.media.session.MediaSession.Callback
                public void onPause() {
                    MusicService.pausePlayback();
                }

                @Override // android.media.session.MediaSession.Callback
                public void onSkipToNext() {
                    MusicService.this.startService(new Intent(MusicService.this, (Class<?>) MusicService.class).setAction(MusicService.ACTION_NEXT));
                }

                @Override // android.media.session.MediaSession.Callback
                public void onSkipToPrevious() {
                    MusicService.this.startService(new Intent(MusicService.this, (Class<?>) MusicService.class).setAction(MusicService.ACTION_PREV));
                }

                @Override // android.media.session.MediaSession.Callback
                public void onSeekTo(long j) {
                    MusicService.seekTo((int) j);
                }

                @Override // android.media.session.MediaSession.Callback
                public void onStop() {
                    MusicService.stopPlayback();
                }

                @Override // android.media.session.MediaSession.Callback
                public void onCustomAction(String str, Bundle bundle) {
                    if (MusicService.ACTION_FAV.equals(str)) {
                        MusicService.this.favFromNative();
                    }
                }
            }, this.ui);
            this.session.setFlags(3);
            this.session.setActive(true);
            updateMediaState();
        } catch (Exception e2) {
            log("session fail: " + e2.getClass().getSimpleName());
        }
        startForeground(NOTIF_ID, buildNotification());
        Runnable runnable = new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.9
            private int beats = 0;

            @Override // java.lang.Runnable
            public void run() {
                if (MusicService.this.playing) {
                    if (MusicService.sink != null) {
                        MusicService.pushState("tick");
                    }
                    try {
                        MusicService.this.updateNotification();
                    } catch (Exception e3) {
                    }
                    int i = this.beats + 1;
                    this.beats = i;
                    if (i % 10 == 0) {
                        MusicService.log("pos: " + MusicService.this.posMs() + "/" + MusicService.this.durMs());
                    }
                    if (!MusicService.this.looping || !MusicService.this.playerReady || MusicService.this.completed) {
                        MusicService.this.tailStall = 0;
                        MusicService.this.tailLastPos = -1;
                    } else {
                        int posMs = MusicService.this.posMs();
                        int durMs = MusicService.this.durMs();
                        if (durMs <= 0 || posMs <= 0 || durMs - posMs > 3000) {
                            MusicService.this.tailStall = 0;
                            MusicService.this.tailLastPos = -1;
                        } else if (posMs != MusicService.this.tailLastPos) {
                            MusicService.this.tailStall = 0;
                            MusicService.this.tailLastPos = posMs;
                        } else if (MusicService.access$1704(MusicService.this) >= 3) {
                            MusicService.this.tailStall = 0;
                            MusicService.this.tailLastPos = -1;
                            MusicService.log("tail stall at " + posMs + "/" + durMs + ": forcing track end");
                            MusicService.this.ui.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.9.1
                                @Override // java.lang.Runnable
                                public void run() {
                                    MusicService.this.handleTrackEnd();
                                }
                            });
                        }
                    }
                }
                MusicService.this.ui.postDelayed(this, 1000L);
            }
        };
        this.ticker = runnable;
        this.ui.postDelayed(runnable, 1000L);
    }

    @Override // android.app.Service
    public int onStartCommand(Intent intent, int i, int i2) {
        log("onStartCommand: " + (intent == null ? "null" : String.valueOf(intent.getAction())));
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            doStop();
            stopForeground(true);
            stopSelf();
            return 2;
        }
        if (intent != null && ACTION_TOGGLE.equals(intent.getAction())) {
            if (this.playing) {
                doPause("notif");
            } else {
                doResume();
            }
            return 2;
        }
        if (intent != null && ACTION_PREV.equals(intent.getAction())) {
            doPrev();
            return 2;
        }
        if (intent != null && ACTION_NEXT.equals(intent.getAction())) {
            doNext();
            return 2;
        }
        if (intent != null && ACTION_FAV.equals(intent.getAction())) {
            favFromNative();
            return 2;
        }
        this.advanceTrack = null;
        synchronized (this.window) {
            this.window.clear();
        }
        if (hasTrack) {
            startCurrent();
        }
        return 2;
    }

    @Override // android.app.Service
    public void onDestroy() {
        dropHeldPage();
        queueMeta = "";
        this.startSeq++;
        HandlerThread handlerThread = this.startThread;
        if (handlerThread != null) {
            try {
                handlerThread.quitSafely();
            } catch (Exception e) {
            }
        }
        Runnable runnable = this.ticker;
        if (runnable != null) {
            this.ui.removeCallbacks(runnable);
        }
        MediaSession mediaSession = this.session;
        if (mediaSession != null) {
            try {
                mediaSession.setActive(false);
                this.session.release();
            } catch (Exception e2) {
            }
            this.session = null;
        }
        releasePlayer();
        if (instance == this) {
            instance = null;
        }
        super.onDestroy();
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void ensurePlayer() {
        if (this.mp != null) {
            return;
        }
        MediaPlayer mediaPlayer = new MediaPlayer();
        this.mp = mediaPlayer;
        mediaPlayer.setAudioAttributes(new AudioAttributes.Builder().setUsage(1).setContentType(2).build());
        try {
            this.mp.setWakeMode(getApplicationContext(), 1);
        } catch (Exception e) {
        }
        this.mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.10
            @Override // android.media.MediaPlayer.OnPreparedListener
            public void onPrepared(MediaPlayer mediaPlayer2) {
                MusicService.this.handlePrepared();
            }
        });
        this.mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.11
            @Override // android.media.MediaPlayer.OnCompletionListener
            public void onCompletion(MediaPlayer mediaPlayer2) {
                MusicService.this.ui.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.11.1
                    @Override // java.lang.Runnable
                    public void run() {
                        MusicService.this.handleTrackEnd();
                    }
                });
            }
        });
        this.mp.setOnErrorListener(new MediaPlayer.OnErrorListener() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.12
            @Override // android.media.MediaPlayer.OnErrorListener
            public boolean onError(final MediaPlayer mediaPlayer2, int i, int i2) {
                MusicService.this.preparing = false;
                MusicService.this.playing = false;
                MusicService.this.playerReady = false;
                MusicService.this.mpHealthy = false;
                MusicService.log("error what=" + i + " extra=" + i2 + " preparedOnce=" + MusicService.this.preparedOnce);
                if (MusicService.this.preparedOnce) {
                    MusicService.this.ui.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.12.1
                        @Override // java.lang.Runnable
                        public void run() {
                            try {
                                mediaPlayer2.reset();
                            } catch (Exception e2) {
                            }
                            MusicService.this.handleTrackEnd();
                        }
                    });
                    return true;
                }
                try {
                    mediaPlayer2.reset();
                } catch (Exception e2) {
                }
                try {
                    MusicService.this.updateNotification();
                } catch (Exception e3) {
                }
                try {
                    JSONObject jSONObject = new JSONObject();
                    jSONObject.put("type", "error");
                    jSONObject.put("playing", false);
                    jSONObject.put("position", 0);
                    jSONObject.put("duration", 0);
                    jSONObject.put("what", i);
                    jSONObject.put("url", MusicService.curUrl);
                    jSONObject.put("extra", i2);
                    MusicService.pushJson(jSONObject);
                } catch (Exception e4) {
                }
                if (MusicService.sink == null) {
                    MusicService.this.stopForeground(true);
                    MusicService.this.stopSelf();
                }
                return true;
            }
        });
        attachEq();
    }

    private boolean advanceFromWindow() {
        String[] remove;
        synchronized (this.window) {
            remove = !this.window.isEmpty() ? this.window.remove(0) : null;
        }
        if (remove == null) {
            return false;
        }
        pushHistory();
        curUrl = remove[0];
        curTitle = remove[1];
        curSinger = remove[2];
        curCover = remove[3];
        curMeta = remove[4];
        hasTrack = true;
        this.advanceTrack = remove;
        log("advance -> " + curTitle);
        try {
            updateNotification();
        } catch (Exception e) {
        }
        startCurrent();
        return true;
    }

    private int favIcon(boolean z) {
        try {
            int identifier = getResources().getIdentifier(z ? "kp_fav_on" : "kp_fav_off", "drawable", getPackageName());
            if (identifier != 0) {
                return identifier;
            }
        } catch (Exception e) {
        }
        return z ? R.drawable.btn_star_big_on : R.drawable.btn_star_big_off;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void favFromNative() {
        if (sink == null) {
            try {
                getSharedPreferences("music_svc", 0).edit().putString("favPend", curMeta).apply();
            } catch (Exception e) {
            }
        } else {
            pushControl("fav");
        }
    }

    public static void setFavState(boolean z) {
        curFav = z;
        MusicService musicService = instance;
        if (musicService != null) {
            MAIN.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.13
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        MusicService.this.updateNotification();
                    } catch (Exception e) {
                    }
                }
            });
        }
    }

    public static String consumeFavPend(Context context) {
        try {
            SharedPreferences sharedPreferences = context.getSharedPreferences("music_svc", 0);
            String string = sharedPreferences.getString("favPend", "");
            if (string != null && string.length() > 0) {
                sharedPreferences.edit().remove("favPend").apply();
            }
            return string == null ? "" : string;
        } catch (Exception e) {
            return "";
        }
    }

    private void pushControl(String str) {
        try {
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("type", "control");
            jSONObject.put("action", str);
            pushJson(jSONObject);
        } catch (Exception e) {
        }
    }

    private void doNext() {
        log("notif next");
        if (advanceFromWindow() || sink == null) {
            return;
        }
        pushControl("next");
    }

    private void doPrev() {
        log("notif prev");
        if (sink != null) {
            pushControl("prev");
            return;
        }
        String[] strArr = histTrack;
        if (strArr != null) {
            histTrack = hasTrack ? new String[]{curUrl, curTitle, curSinger, curCover, curMeta} : null;
            curUrl = strArr[0];
            curTitle = strArr[1];
            curSinger = strArr[2];
            curCover = strArr[3];
            curMeta = strArr[4];
            hasTrack = true;
            this.advanceTrack = strArr;
            try {
                updateNotification();
            } catch (Exception e) {
            }
            startCurrent();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleTrackEnd() {
        int size;
        int posMs = posMs();
        int durMs = durMs();
        this.preparing = false;
        this.playing = false;
        this.completed = true;
        synchronized (this.window) {
            size = this.window.size();
        }
        log("track end pos=" + posMs + "/" + durMs + ", window=" + size);
        if (advanceFromWindow()) {
            return;
        }
        try {
            updateNotification();
        } catch (Exception e) {
        }
        pushState("ended");
        if (sink == null) {
            stopForeground(true);
            stopSelf();
        }
    }

    private void startCurrent() {
        String str = curUrl;
        if (str == null || str.length() == 0) {
            return;
        }
        int i = startPosMs;
        this.seekOnStartMs = i;
        this.seekOnStartUrl = i > 0 ? curUrl : null;
        startPosMs = 0;
        if (this.preparing && curUrl.equals(this.startingUrl)) {
            log("start coalesced: " + curTitle);
            return;
        }
        this.preparedOnce = false;
        log("start: " + curTitle + " | " + (curUrl.length() > 80 ? curUrl.substring(0, 80) : curUrl));
        this.startingUrl = curUrl;
        this.preparing = true;
        final int i2 = this.startSeq + 1;
        this.startSeq = i2;
        Handler handler = this.startHandler;
        if (handler != null) {
            handler.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.14
                @Override // java.lang.Runnable
                public void run() {
                    MusicService.this.runStart(i2);
                }
            });
        } else {
            runStart(i2);
        }
    }

    private void startFadeIn() {
        final int i = this.fadeGen + 1;
        this.fadeGen = i;
        final MediaPlayer mediaPlayer = this.mp;
        if (mediaPlayer == null) {
            return;
        }
        for (int i2 = 1; i2 <= 6; i2++) {
            final float f = i2 / 6.0f;
            this.ui.postDelayed(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.15
                @Override // java.lang.Runnable
                public void run() {
                    if (i != MusicService.this.fadeGen || MusicService.this.mp != mediaPlayer || !MusicService.this.playing) {
                        return;
                    }
                    try {
                        MediaPlayer mediaPlayer2 = mediaPlayer;
                        float f2 = f;
                        mediaPlayer2.setVolume(f2, f2);
                    } catch (Exception e) {
                    }
                }
            }, i2 * 50);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handlePrepared() {
        String str;
        if (this.preparedOnce) {
            return;
        }
        this.preparing = false;
        this.preparedOnce = true;
        this.playerReady = true;
        this.mpHealthy = true;
        this.startingUrl = null;
        log("prepared: " + curTitle);
        log("dur=" + durMs());
        this.completed = false;
        if (this.seekOnStartMs > 0 && this.mp != null && (str = curUrl) != null && str.equals(this.seekOnStartUrl)) {
            try {
                this.mp.seekTo(this.seekOnStartMs);
                log("seek-on-start: " + this.seekOnStartMs);
            } catch (Exception e) {
            }
        }
        this.seekOnStartMs = 0;
        this.seekOnStartUrl = null;
        try {
            this.mp.setVolume(0.0f, 0.0f);
        } catch (Exception e2) {
        }
        try {
            this.mp.start();
            log("started: " + curTitle);
        } catch (Exception e3) {
            log("start() threw: " + e3.getClass().getSimpleName() + ": " + e3.getMessage());
        }
        this.playing = true;
        startFadeIn();
        requestFocus();
        updateNotification();
        if (this.advanceTrack != null) {
            try {
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("type", "advanced");
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("url", this.advanceTrack[0]);
                jSONObject2.put("title", this.advanceTrack[1]);
                jSONObject2.put("singer", this.advanceTrack[2]);
                jSONObject2.put("cover", this.advanceTrack[3]);
                jSONObject2.put("meta", this.advanceTrack[4]);
                jSONObject.put("track", jSONObject2);
                pushJson(jSONObject);
            } catch (Exception e4) {
            }
            this.advanceTrack = null;
        }
        pushState("prepared");
    }

    private synchronized void ensureProxy() {
        if (this.proxyRunning) {
            return;
        }
        try {
            ServerSocket serverSocket = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
            this.proxySocket = serverSocket;
            this.proxyPort = serverSocket.getLocalPort();
            this.proxyRunning = true;
            new Thread(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.16
                @Override // java.lang.Runnable
                public void run() {
                    MusicService.this.proxyLoop();
                }
            }, "music-proxy").start();
            log("proxy up: " + this.proxyPort);
        } catch (Exception e) {
            log("proxy fail: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void proxyLoop() {
        while (this.proxyRunning) {
            try {
                final Socket accept = this.proxySocket.accept();
                new Thread(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.17
                    @Override // java.lang.Runnable
                    public void run() {
                        MusicService.this.serveProxy(accept);
                    }
                }).start();
            } catch (Exception e) {
                if (!this.proxyRunning) {
                    return;
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Removed duplicated region for block: B:110:0x032e  */
    /* JADX WARN: Removed duplicated region for block: B:113:0x0340 A[EDGE_INSN: B:113:0x0340->B:114:0x0340 BREAK  A[LOOP:2: B:82:0x0238->B:112:0x0238], SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:118:0x0342 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:155:0x033d A[SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:164:0x0228  */
    /* JADX WARN: Removed duplicated region for block: B:71:0x01fe  */
    /* JADX WARN: Removed duplicated region for block: B:83:0x023a  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public void serveProxy(java.net.Socket r30) {
        /*
            Method dump skipped, instructions count: 978
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.github.tvbox.osc.mobile.webhome.MusicService.serveProxy(java.net.Socket):void");
    }

    private HttpURLConnection openFollowing(String str, String str2) throws Exception {
        for (int i = 0; i < 6; i++) {
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str).openConnection();
            httpURLConnection.setInstanceFollowRedirects(false);
            httpURLConnection.setConnectTimeout(8000);
            httpURLConnection.setReadTimeout(60000);
            httpURLConnection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15; REDMI K80) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");
            if (str2 != null) {
                httpURLConnection.setRequestProperty("Range", str2);
            }
            int responseCode = httpURLConnection.getResponseCode();
            if (responseCode == 301 || responseCode == 302 || responseCode == 303 || responseCode == 307 || responseCode == 308) {
                String headerField = httpURLConnection.getHeaderField("Location");
                if (headerField == null || headerField.length() == 0) {
                    return httpURLConnection;
                }
                str = new URL(new URL(str), headerField).toString();
                try {
                    httpURLConnection.disconnect();
                } catch (Exception e) {
                }
            } else {
                return httpURLConnection;
            }
        }
        HttpURLConnection httpURLConnection2 = (HttpURLConnection) new URL(str).openConnection();
        httpURLConnection2.setConnectTimeout(8000);
        httpURLConnection2.setReadTimeout(60000);
        if (str2 != null) {
            httpURLConnection2.setRequestProperty("Range", str2);
        }
        return httpURLConnection2;
    }

    /* JADX WARN: Removed duplicated region for block: B:15:0x0043 A[Catch: Exception -> 0x00bf, TRY_LEAVE, TryCatch #0 {Exception -> 0x00bf, blocks: (B:3:0x0001, B:5:0x000b, B:15:0x0043, B:39:0x004c, B:17:0x004e, B:18:0x005a, B:20:0x0069, B:22:0x0070, B:24:0x0074, B:25:0x0093, B:28:0x00b1, B:27:0x00ac, B:36:0x00a6, B:42:0x0058, B:46:0x001e, B:33:0x009b), top: B:2:0x0001, inners: #4 }] */
    /* JADX WARN: Removed duplicated region for block: B:20:0x0069 A[Catch: Exception -> 0x00bf, TryCatch #0 {Exception -> 0x00bf, blocks: (B:3:0x0001, B:5:0x000b, B:15:0x0043, B:39:0x004c, B:17:0x004e, B:18:0x005a, B:20:0x0069, B:22:0x0070, B:24:0x0074, B:25:0x0093, B:28:0x00b1, B:27:0x00ac, B:36:0x00a6, B:42:0x0058, B:46:0x001e, B:33:0x009b), top: B:2:0x0001, inners: #4 }] */
    /* JADX WARN: Removed duplicated region for block: B:27:0x00ac A[Catch: Exception -> 0x00bf, TryCatch #0 {Exception -> 0x00bf, blocks: (B:3:0x0001, B:5:0x000b, B:15:0x0043, B:39:0x004c, B:17:0x004e, B:18:0x005a, B:20:0x0069, B:22:0x0070, B:24:0x0074, B:25:0x0093, B:28:0x00b1, B:27:0x00ac, B:36:0x00a6, B:42:0x0058, B:46:0x001e, B:33:0x009b), top: B:2:0x0001, inners: #4 }] */
    /* JADX WARN: Removed duplicated region for block: B:32:0x009b A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:42:0x0058 A[Catch: Exception -> 0x00bf, TryCatch #0 {Exception -> 0x00bf, blocks: (B:3:0x0001, B:5:0x000b, B:15:0x0043, B:39:0x004c, B:17:0x004e, B:18:0x005a, B:20:0x0069, B:22:0x0070, B:24:0x0074, B:25:0x0093, B:28:0x00b1, B:27:0x00ac, B:36:0x00a6, B:42:0x0058, B:46:0x001e, B:33:0x009b), top: B:2:0x0001, inners: #4 }] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    private java.lang.Exception attemptSync(boolean r7) {
        /*
            r6 = this;
            r0 = 0
            java.lang.String r1 = "release-old"
            r6.startStep = r1     // Catch: java.lang.Exception -> Lbf
            android.media.MediaPlayer r1 = r6.mp     // Catch: java.lang.Exception -> Lbf
            r2 = 1
            if (r1 == 0) goto L3f
            boolean r3 = r6.mpHealthy     // Catch: java.lang.Exception -> Lbf
            if (r3 == 0) goto L3f
            r1.reset()     // Catch: java.lang.Exception -> L1c
            java.lang.String r1 = "player reused: session kept"
            log(r1)     // Catch: java.lang.Exception -> L19
            r3 = 1
            goto L40
        L19:
            r1 = move-exception
            r3 = 1
            goto L1e
        L1c:
            r1 = move-exception
            r3 = 0
        L1e:
            java.lang.StringBuilder r4 = new java.lang.StringBuilder     // Catch: java.lang.Exception -> Lbf
            r4.<init>()     // Catch: java.lang.Exception -> Lbf
            java.lang.String r5 = "reuse reset fail: "
            java.lang.StringBuilder r4 = r4.append(r5)     // Catch: java.lang.Exception -> Lbf
            java.lang.Class r1 = r1.getClass()     // Catch: java.lang.Exception -> Lbf
            java.lang.String r1 = r1.getSimpleName()     // Catch: java.lang.Exception -> Lbf
            java.lang.StringBuilder r1 = r4.append(r1)     // Catch: java.lang.Exception -> Lbf
            java.lang.String r1 = r1.toString()     // Catch: java.lang.Exception -> Lbf
            log(r1)     // Catch: java.lang.Exception -> Lbf
            r6.mpHealthy = r0     // Catch: java.lang.Exception -> Lbf
            goto L40
        L3f:
            r3 = 0
        L40:
            r1 = 0
            if (r3 != 0) goto L58
            android.media.MediaPlayer r3 = r6.mp     // Catch: java.lang.Exception -> Lbf
            if (r3 == 0) goto L4e
            r3.release()     // Catch: java.lang.Exception -> L4b
            goto L4c
        L4b:
            r3 = move-exception
        L4c:
            r6.mp = r1     // Catch: java.lang.Exception -> Lbf
        L4e:
            java.lang.String r3 = "create"
            r6.startStep = r3     // Catch: java.lang.Exception -> Lbf
            r6.playerReady = r0     // Catch: java.lang.Exception -> Lbf
            r6.ensurePlayer()     // Catch: java.lang.Exception -> Lbf
            goto L5a
        L58:
            r6.playerReady = r0     // Catch: java.lang.Exception -> Lbf
        L5a:
            java.lang.String r3 = com.github.tvbox.osc.mobile.webhome.MusicService.curUrl     // Catch: java.lang.Exception -> Lbf
            r6.startingUrl = r3     // Catch: java.lang.Exception -> Lbf
            r6.completed = r0     // Catch: java.lang.Exception -> Lbf
            r6.preparing = r2     // Catch: java.lang.Exception -> Lbf
            java.lang.String r2 = "setDataSource"
            r6.startStep = r2     // Catch: java.lang.Exception -> Lbf
            if (r7 == 0) goto L93
            r6.ensureProxy()     // Catch: java.lang.Exception -> Lbf
            boolean r7 = r6.proxyRunning     // Catch: java.lang.Exception -> Lbf
            if (r7 == 0) goto L93
            int r7 = r6.proxyPort     // Catch: java.lang.Exception -> Lbf
            if (r7 <= 0) goto L93
            java.lang.String r7 = com.github.tvbox.osc.mobile.webhome.MusicService.curUrl     // Catch: java.lang.Exception -> Lbf
            r6.proxyTarget = r7     // Catch: java.lang.Exception -> Lbf
            java.lang.StringBuilder r7 = new java.lang.StringBuilder     // Catch: java.lang.Exception -> Lbf
            r7.<init>()     // Catch: java.lang.Exception -> Lbf
            java.lang.String r2 = "http://127.0.0.1:"
            java.lang.StringBuilder r7 = r7.append(r2)     // Catch: java.lang.Exception -> Lbf
            int r2 = r6.proxyPort     // Catch: java.lang.Exception -> Lbf
            java.lang.StringBuilder r7 = r7.append(r2)     // Catch: java.lang.Exception -> Lbf
            java.lang.String r2 = "/s"
            java.lang.StringBuilder r7 = r7.append(r2)     // Catch: java.lang.Exception -> Lbf
            java.lang.String r3 = r7.toString()     // Catch: java.lang.Exception -> Lbf
        L93:
            java.lang.String r7 = "content://"
            boolean r7 = r3.startsWith(r7)     // Catch: java.lang.Exception -> Lbf
            if (r7 == 0) goto Lac
            android.media.MediaPlayer r7 = r6.mp     // Catch: java.lang.Exception -> La5
            android.net.Uri r2 = android.net.Uri.parse(r3)     // Catch: java.lang.Exception -> La5
            r7.setDataSource(r6, r2)     // Catch: java.lang.Exception -> La5
        La4:
            goto Lb1
        La5:
            r7 = move-exception
            android.media.MediaPlayer r7 = r6.mp     // Catch: java.lang.Exception -> Lbf
            r7.setDataSource(r3)     // Catch: java.lang.Exception -> Lbf
            goto La4
        Lac:
            android.media.MediaPlayer r7 = r6.mp     // Catch: java.lang.Exception -> Lbf
            r7.setDataSource(r3)     // Catch: java.lang.Exception -> Lbf
        Lb1:
            java.lang.String r7 = "prepare"
            r6.startStep = r7     // Catch: java.lang.Exception -> Lbf
            android.media.MediaPlayer r7 = r6.mp     // Catch: java.lang.Exception -> Lbf
            r7.prepare()     // Catch: java.lang.Exception -> Lbf
            java.lang.String r7 = "prepared"
            r6.startStep = r7     // Catch: java.lang.Exception -> Lbf
            return r1
        Lbf:
            r7 = move-exception
            r6.preparing = r0
            r6.playing = r0
            r6.mpHealthy = r0
            return r7
        */
        throw new UnsupportedOperationException("Method not decompiled: com.github.tvbox.osc.mobile.webhome.MusicService.attemptSync(boolean):java.lang.Exception");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void runStart(int i) {
        if (i != this.startSeq) {
            log("start superseded");
            return;
        }
        String str = curUrl;
        Exception attemptSync = attemptSync(str == null || !str.startsWith("content://"));
        if (attemptSync != null) {
            log("proxy route failed (" + attemptSync.getClass().getSimpleName() + "), retry direct");
            try {
                MediaPlayer mediaPlayer = this.mp;
                if (mediaPlayer != null) {
                    mediaPlayer.release();
                }
            } catch (Exception e) {
            }
            this.mp = null;
            attemptSync = attemptSync(false);
        }
        if (i != this.startSeq) {
            MediaPlayer mediaPlayer2 = this.mp;
            if (mediaPlayer2 != null) {
                try {
                    mediaPlayer2.release();
                } catch (Exception e2) {
                }
                this.mp = null;
            }
            this.preparing = false;
            return;
        }
        if (attemptSync == null) {
            handlePrepared();
            return;
        }
        log("start fail @" + this.startStep + ": " + attemptSync.getClass().getSimpleName() + ": " + attemptSync.getMessage());
        String stackTraceString = Log.getStackTraceString(attemptSync);
        if (stackTraceString != null && stackTraceString.length() > 0) {
            String[] split = stackTraceString.split("\n");
            StringBuilder sb = new StringBuilder("stack:");
            for (int i2 = 0; i2 < split.length && i2 < 7; i2++) {
                sb.append("\n").append(split[i2].trim());
            }
            log(sb.toString());
        }
        this.preparing = false;
        this.playing = false;
        try {
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("type", "error");
            jSONObject.put("playing", false);
            jSONObject.put("position", 0);
            jSONObject.put("duration", 0);
            jSONObject.put("url", curUrl);
            jSONObject.put("msg", attemptSync.getClass().getSimpleName() + ": " + String.valueOf(attemptSync.getMessage()));
            pushJson(jSONObject);
        } catch (Exception e3) {
        }
    }

    private void doPause() {
        doPause("?");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void doPause(String str) {
        this.fadeGen++;
        log("doPause(" + str + ") playing=" + this.playing);
        MediaPlayer mediaPlayer = this.mp;
        if (mediaPlayer != null && this.playing) {
            try {
                mediaPlayer.pause();
            } catch (Exception e) {
            }
            this.playing = false;
            updateNotification();
            pushState("state");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void doResume() {
        log("doResume: mp=" + (this.mp == null ? "null" : "set") + " hasTrack=" + hasTrack + " preparing=" + this.preparing);
        MediaPlayer mediaPlayer = this.mp;
        if (mediaPlayer == null) {
            if (hasTrack) {
                startCurrent();
                return;
            }
            return;
        }
        if (this.preparing) {
            return;
        }
        try {
            if (this.completed) {
                mediaPlayer.seekTo(0);
                this.completed = false;
            }
            try {
                this.mp.setVolume(0.0f, 0.0f);
            } catch (Exception e) {
            }
            this.mp.start();
            this.playing = true;
            startFadeIn();
            log("doResume: started");
            requestFocus();
            updateNotification();
            pushState("state");
        } catch (Exception e2) {
            log("doResume: start threw " + e2.getClass().getSimpleName() + " -> reload");
            if (hasTrack) {
                startCurrent();
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void doSeek(int i) {
        MediaPlayer mediaPlayer = this.mp;
        if (mediaPlayer == null) {
            return;
        }
        try {
            mediaPlayer.seekTo(Math.max(0, i));
            this.completed = false;
            pushState("tick");
        } catch (Exception e) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void doStop() {
        this.startSeq++;
        this.fadeGen++;
        this.playing = false;
        releasePlayer();
        hasTrack = false;
        pushState("state");
    }

    private void releasePlayer() {
        this.playerReady = false;
        this.mpHealthy = false;
        releaseEq();
        MediaPlayer mediaPlayer = this.mp;
        if (mediaPlayer != null) {
            try {
                mediaPlayer.stop();
            } catch (Exception e) {
            }
            try {
                this.mp.release();
            } catch (Exception e2) {
            }
            this.mp = null;
        }
        this.playing = false;
    }

    public static String eqGet() {
        MusicService musicService = instance;
        return musicService == null ? "{\"ok\":false}" : musicService.eqBuildJson();
    }

    public static void eqApply(final String str) {
        MusicService musicService = instance;
        if (musicService != null) {
            MAIN.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.18
                @Override // java.lang.Runnable
                public void run() {
                    MusicService.this.eqApplyJson(str);
                }
            });
        }
    }

    private void eqLoadPrefs() {
        if (this.eqLoaded) {
            return;
        }
        this.eqLoaded = true;
        try {
            SharedPreferences sharedPreferences = getSharedPreferences("music_eq", 0);
            this.eqEnabled = sharedPreferences.getBoolean("enabled", false);
            String string = sharedPreferences.getString("levels", "");
            if (string != null && string.length() > 0) {
                String[] split = string.split(",");
                this.eqLevels = new short[split.length];
                for (int i = 0; i < split.length; i++) {
                    this.eqLevels[i] = (short) Integer.parseInt(split[i].trim());
                }
            }
        } catch (Exception e) {
        }
    }

    private void eqSavePrefs() {
        try {
            SharedPreferences sharedPreferences = getSharedPreferences("music_eq", 0);
            StringBuilder sb = new StringBuilder();
            if (this.eqLevels != null) {
                for (int i = 0; i < this.eqLevels.length; i++) {
                    if (i > 0) {
                        sb.append(',');
                    }
                    sb.append((int) this.eqLevels[i]);
                }
            }
            sharedPreferences.edit().putBoolean("enabled", this.eqEnabled).putString("levels", sb.toString()).apply();
        } catch (Exception e) {
        }
    }

    private void attachEq() {
        releaseEq();
        if (this.mp == null) {
            return;
        }
        try {
            eqLoadPrefs();
            short s = 0;
            Equalizer equalizer = new Equalizer(0, this.mp.getAudioSessionId());
            int numberOfBands = equalizer.getNumberOfBands();
            short[] bandLevelRange = equalizer.getBandLevelRange();
            this.eqMin = bandLevelRange[0];
            this.eqMax = bandLevelRange[1];
            this.eqFreqs = new int[numberOfBands];
            for (short s2 = 0; s2 < numberOfBands; s2 = (short) (s2 + 1)) {
                this.eqFreqs[s2] = equalizer.getCenterFreq(s2);
            }
            try {
                int numberOfPresets = equalizer.getNumberOfPresets();
                this.eqPresetNames = new String[numberOfPresets];
                for (short s3 = 0; s3 < numberOfPresets; s3 = (short) (s3 + 1)) {
                    this.eqPresetNames[s3] = equalizer.getPresetName(s3);
                }
            } catch (Exception e) {
                this.eqPresetNames = null;
            }
            int i = this.eqPendingPreset;
            if (i >= 0) {
                try {
                    equalizer.usePreset((short) i);
                    this.eqCurPreset = (short) this.eqPendingPreset;
                    this.eqLevels = new short[numberOfBands];
                    while (s < numberOfBands) {
                        this.eqLevels[s] = equalizer.getBandLevel(s);
                        s = (short) (s + 1);
                    }
                    this.eqEnabled = true;
                } catch (Exception e2) {
                }
                this.eqPendingPreset = -1;
            } else {
                short[] sArr = this.eqLevels;
                if (sArr == null || sArr.length != numberOfBands) {
                    this.eqLevels = new short[numberOfBands];
                    while (s < numberOfBands) {
                        this.eqLevels[s] = equalizer.getBandLevel(s);
                        s = (short) (s + 1);
                    }
                } else {
                    while (s < numberOfBands) {
                        try {
                            equalizer.setBandLevel(s, this.eqLevels[s]);
                        } catch (Exception e3) {
                        }
                        s = (short) (s + 1);
                    }
                }
            }
            equalizer.setEnabled(this.eqEnabled);
            this.eq = equalizer;
            log("eq attached: bands=" + numberOfBands + " enabled=" + this.eqEnabled);
        } catch (Exception e4) {
            log("eq unavailable: " + e4.getClass().getSimpleName());
            this.eq = null;
        }
    }

    private void releaseEq() {
        Equalizer equalizer = this.eq;
        if (equalizer != null) {
            try {
                equalizer.release();
            } catch (Exception e) {
            }
            this.eq = null;
        }
    }

    private String eqBuildJson() {
        int length;
        try {
            eqLoadPrefs();
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("ok", true);
            jSONObject.put("enabled", this.eqEnabled);
            jSONObject.put("preset", this.eqCurPreset);
            JSONArray jSONArray = new JSONArray();
            int[] iArr = this.eqFreqs;
            if (iArr != null) {
                length = iArr.length;
            } else {
                short[] sArr = this.eqLevels;
                length = sArr != null ? sArr.length : 5;
            }
            int i = 0;
            int i2 = 0;
            while (i2 < length) {
                JSONObject jSONObject2 = new JSONObject();
                int[] iArr2 = this.eqFreqs;
                jSONObject2.put("freq", iArr2 != null ? iArr2[i2] : 0);
                short[] sArr2 = this.eqLevels;
                jSONObject2.put("level", (int) ((sArr2 == null || i2 >= sArr2.length) ? (short) 0 : sArr2[i2]));
                jSONArray.put(jSONObject2);
                i2++;
            }
            jSONObject.put("bands", jSONArray);
            jSONObject.put("min", this.eqMin);
            jSONObject.put("max", this.eqMax);
            JSONArray jSONArray2 = new JSONArray();
            if (this.eqPresetNames != null) {
                while (true) {
                    String[] strArr = this.eqPresetNames;
                    if (i >= strArr.length) {
                        break;
                    }
                    jSONArray2.put(strArr[i]);
                    i++;
                }
            }
            jSONObject.put("presets", jSONArray2);
            return jSONObject.toString();
        } catch (Exception e) {
            return "{\"ok\":false}";
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void eqApplyJson(String str) {
        try {
            eqLoadPrefs();
            JSONObject jSONObject = new JSONObject(str);
            if (jSONObject.has("preset")) {
                int i = jSONObject.getInt("preset");
                Equalizer equalizer = this.eq;
                if (equalizer != null) {
                    short s = (short) i;
                    equalizer.usePreset(s);
                    this.eqCurPreset = s;
                    int numberOfBands = this.eq.getNumberOfBands();
                    short[] sArr = this.eqLevels;
                    if (sArr == null || sArr.length != numberOfBands) {
                        this.eqLevels = new short[numberOfBands];
                    }
                    for (short s2 = 0; s2 < numberOfBands; s2 = (short) (s2 + 1)) {
                        this.eqLevels[s2] = this.eq.getBandLevel(s2);
                    }
                    this.eqEnabled = true;
                    this.eq.setEnabled(true);
                } else {
                    this.eqPendingPreset = i;
                    this.eqEnabled = true;
                }
            }
            if (jSONObject.has("levels")) {
                JSONArray jSONArray = jSONObject.getJSONArray("levels");
                short[] sArr2 = this.eqLevels;
                if (sArr2 == null || sArr2.length != jSONArray.length()) {
                    this.eqLevels = new short[jSONArray.length()];
                }
                for (int i2 = 0; i2 < jSONArray.length(); i2++) {
                    this.eqLevels[i2] = (short) jSONArray.getInt(i2);
                    Equalizer equalizer2 = this.eq;
                    if (equalizer2 != null) {
                        try {
                            equalizer2.setBandLevel((short) i2, this.eqLevels[i2]);
                        } catch (Exception e) {
                        }
                    }
                }
                this.eqCurPreset = (short) -1;
            }
            if (jSONObject.has("enabled")) {
                boolean z = jSONObject.getBoolean("enabled");
                this.eqEnabled = z;
                Equalizer equalizer3 = this.eq;
                if (equalizer3 != null) {
                    try {
                        equalizer3.setEnabled(z);
                    } catch (Exception e2) {
                    }
                }
            }
            eqSavePrefs();
            log("eq applied: enabled=" + this.eqEnabled + " preset=" + ((int) this.eqCurPreset));
        } catch (Exception e3) {
            log("eq apply failed: " + e3.getClass().getSimpleName());
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int posMs() {
        if (this.mp == null || !this.playerReady) {
            return 0;
        }
        if (this.completed) {
            return durMs();
        }
        try {
            return this.mp.getCurrentPosition();
        } catch (Exception e) {
            return 0;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int durMs() {
        if (this.mp == null || !this.playerReady) {
            return 0;
        }
        try {
            int duration = this.mp.getDuration();
            if (duration > 0) {
                return duration;
            }
            return 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private void requestFocus() {
        try {
            AudioManager audioManager = (AudioManager) getSystemService("audio");
            if (audioManager != null && Build.VERSION.SDK_INT >= 26) {
                if (this.focusReq == null) {
                    this.focusReq = new AudioFocusRequest.Builder(1).setAudioAttributes(new AudioAttributes.Builder().setUsage(1).setContentType(2).build()).setOnAudioFocusChangeListener(new AudioManager.OnAudioFocusChangeListener() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.19
                        @Override // android.media.AudioManager.OnAudioFocusChangeListener
                        public void onAudioFocusChange(int i) {
                            MusicService.log("focus change: " + i);
                            if (i == -1 || i == -2) {
                                MusicService.this.focusPaused = true;
                                MusicService.this.doPause("focus");
                            } else if (i == 1 && MusicService.this.focusPaused) {
                                MusicService.this.focusPaused = false;
                                MusicService.log("focus regained -> auto resume");
                                MusicService.this.doResume();
                            }
                        }
                    }).build();
                }
                log("focus request -> " + audioManager.requestAudioFocus(this.focusReq));
            }
        } catch (Exception e) {
        }
    }

    private void updateMediaState() {
        int i;
        if (this.session == null) {
            return;
        }
        try {
            MediaMetadata.Builder putLong = new MediaMetadata.Builder().putString("android.media.metadata.TITLE", curTitle).putString("android.media.metadata.ARTIST", curSinger).putLong("android.media.metadata.DURATION", Math.max(0, durMs()));
            Bitmap bitmap = this.coverBmp;
            if (bitmap != null) {
                putLong.putBitmap("android.media.metadata.ALBUM_ART", bitmap);
            }
            this.session.setMetadata(putLong.build());
            if (this.playing) {
                i = 3;
            } else {
                i = hasTrack ? 2 : 1;
            }
            PlaybackState.Builder state = new PlaybackState.Builder().setActions(311L).setState(i, hasTrack ? Math.max(0, posMs()) : 0L, this.playing ? 1.0f : 0.0f);
            try {
                boolean z = curFav;
                state.addCustomAction(new PlaybackState.CustomAction.Builder(ACTION_FAV, z ? "已收藏" : "收藏", favIcon(z)).build());
            } catch (Exception e) {
            }
            this.session.setPlaybackState(state.build());
        } catch (Exception e2) {
        }
    }

    private void maybeFetchCover() {
        final String str = curCover;
        if (str == null || str.length() < 8 || !str.startsWith("http")) {
            if (this.coverBmp != null) {
                this.coverBmp = null;
                this.coverBmpUrl = "";
                return;
            }
            return;
        }
        if (str.equals(this.coverBmpUrl) || this.coverFetching) {
            return;
        }
        this.coverFetching = true;
        new Thread(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.20
            @Override // java.lang.Runnable
            public void run() {
                final Bitmap bitmap = null;
                try {
                    HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str).openConnection();
                    httpURLConnection.setConnectTimeout(8000);
                    httpURLConnection.setReadTimeout(8000);
                    httpURLConnection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android)");
                    InputStream inputStream = httpURLConnection.getInputStream();
                    bitmap = BitmapFactory.decodeStream(inputStream);
                    inputStream.close();
                    if (bitmap != null && (bitmap.getWidth() > 512 || bitmap.getHeight() > 512)) {
                        float max = 512.0f / Math.max(bitmap.getWidth(), bitmap.getHeight());
                        bitmap = Bitmap.createScaledBitmap(bitmap, Math.max(1, (int) (bitmap.getWidth() * max)), Math.max(1, (int) (bitmap.getHeight() * max)), true);
                    }
                } catch (Exception e) {
                }
                MusicService.this.ui.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.MusicService.20.1
                    @Override // java.lang.Runnable
                    public void run() {
                        MusicService.this.coverFetching = false;
                        if (bitmap != null && str.equals(MusicService.curCover)) {
                            MusicService.this.coverBmp = bitmap;
                            MusicService.this.coverBmpUrl = str;
                            try {
                                MusicService.this.updateNotification();
                                return;
                            } catch (Exception e2) {
                                return;
                            }
                        }
                        if (bitmap == null) {
                            MusicService.this.coverBmpUrl = str;
                        }
                    }
                });
            }
        }, "music-cover").start();
    }

    private Notification buildNotification() {
        Notification.Builder builder;
        Intent intent = new Intent(this, (Class<?>) MusicActivity.class);
        intent.addFlags(805306368);
        PendingIntent activity = PendingIntent.getActivity(this, 0, intent, 201326592);
        Intent intent2 = new Intent(this, (Class<?>) MusicService.class);
        intent2.setAction(ACTION_TOGGLE);
        PendingIntent service = PendingIntent.getService(this, 1, intent2, 201326592);
        Intent intent3 = new Intent(this, (Class<?>) MusicService.class);
        intent3.setAction(ACTION_PREV);
        PendingIntent service2 = PendingIntent.getService(this, 3, intent3, 201326592);
        Intent intent4 = new Intent(this, (Class<?>) MusicService.class);
        intent4.setAction(ACTION_NEXT);
        PendingIntent service3 = PendingIntent.getService(this, 4, intent4, 201326592);
        Intent intent5 = new Intent(this, (Class<?>) MusicService.class);
        intent5.setAction(ACTION_FAV);
        PendingIntent service4 = PendingIntent.getService(this, 6, intent5, 201326592);
        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(this, CHANNEL);
        } else {
            builder = new Notification.Builder(this);
        }
        Notification.Builder contentText = builder.setContentTitle(curTitle.length() > 0 ? curTitle : "音乐").setContentText(curSinger);
        boolean z = this.playing;
        int i = R.drawable.ic_media_pause;
        Notification.Builder addAction = contentText.setSmallIcon(z ? R.drawable.ic_media_pause : R.drawable.ic_media_play).setContentIntent(activity).setVisibility(1).setOngoing(this.playing).setShowWhen(false).addAction(R.drawable.ic_media_previous, "上一曲", service2);
        boolean z2 = this.playing;
        if (!z2) {
            i = R.drawable.ic_media_play;
        }
        addAction.addAction(i, z2 ? "暂停" : "播放", service).addAction(R.drawable.ic_media_next, "下一曲", service3).addAction(favIcon(curFav), curFav ? "已收藏" : "收藏", service4);
        Bitmap bitmap = this.coverBmp;
        if (bitmap != null) {
            builder.setLargeIcon(bitmap);
        }
        if (this.session != null) {
            builder.setStyle(new Notification.MediaStyle().setMediaSession(this.session.getSessionToken()).setShowActionsInCompactView(0, 1, 2));
        }
        return builder.build();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateNotification() {
        maybeFetchCover();
        updateMediaState();
        NotificationManager notificationManager = (NotificationManager) getSystemService("notification");
        if (notificationManager != null) {
            notificationManager.notify(NOTIF_ID, buildNotification());
        }
    }
}
