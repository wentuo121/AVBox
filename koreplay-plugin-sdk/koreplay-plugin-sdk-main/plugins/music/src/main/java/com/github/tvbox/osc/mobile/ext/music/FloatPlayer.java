package com.github.tvbox.osc.mobile.ext.music;

import android.R;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.animation.RotateAnimation;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class FloatPlayer {
    private static Context ctx_static;
    public static void init(Context ctx) { ctx_static = ctx; }
    private static final String MAIN_ACTIVITY = "com.github.tvbox.osc.mobile.MainActivity"; // 宿主 Activity（占位引用）
    private static ImageView cover;
    private static View disc;
    private static Activity host;
    private static ImageView overlay;
    private static boolean inited = false;
    private static boolean dismissed = false;
    private static String shownCover = "";
    private static boolean shownPlaying = false;
    private static int marginR = -1;
    private static int marginB = -1;
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Runnable TICK = new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.FloatPlayer.1
        @Override // java.lang.Runnable
        public void run() {
            FloatPlayer.refresh();
            if (FloatPlayer.disc != null) {
                FloatPlayer.UI.postDelayed(this, 1000L);
            }
        }
    };

    public static void init(Application application) {
        if (inited || application == null) {
            return;
        }
        inited = true;
        application.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() { // from class: com.github.tvbox.osc.mobile.webhome.FloatPlayer.2
            @Override // android.app.Application.ActivityLifecycleCallbacks
            public void onActivityResumed(Activity activity) {
                try {
                    if (false) { // was: activity instanceof MusicActivity (plugin mode)
                        boolean unused = FloatPlayer.dismissed = false;
                        FloatPlayer.detach();
                        return;
                    }
                    if (FloatPlayer.MAIN_ACTIVITY.equals(activity.getClass().getName()) && !FloatPlayer.dismissed && MusicService.hasTrack) {
                        FloatPlayer.attach(activity);
                    }
                } catch (Throwable th) {
                }
            }

            @Override // android.app.Application.ActivityLifecycleCallbacks
            public void onActivityPaused(Activity activity) {
                if (activity == FloatPlayer.host) {
                    FloatPlayer.detach();
                }
            }

            @Override // android.app.Application.ActivityLifecycleCallbacks
            public void onActivityCreated(Activity activity, Bundle bundle) {
            }

            @Override // android.app.Application.ActivityLifecycleCallbacks
            public void onActivityStarted(Activity activity) {
            }

            @Override // android.app.Application.ActivityLifecycleCallbacks
            public void onActivityStopped(Activity activity) {
            }

            @Override // android.app.Application.ActivityLifecycleCallbacks
            public void onActivitySaveInstanceState(Activity activity, Bundle bundle) {
            }

            @Override // android.app.Application.ActivityLifecycleCallbacks
            public void onActivityDestroyed(Activity activity) {
                if (activity == FloatPlayer.host) {
                    FloatPlayer.detach();
                }
            }
        });
        MusicService.log("float: ready");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static int dp(Activity activity, float f) {
        return (int) ((f * activity.getResources().getDisplayMetrics().density) + 0.5f);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void attach(Activity activity) {
        if (disc == null || host != activity) {
            detach();
            int dp = dp(activity, 52.0f);
            FrameLayout frameLayout = new FrameLayout(activity);
            frameLayout.setElevation(dp(activity, 10.0f));
            ImageView imageView = new ImageView(activity);
            cover = imageView;
            imageView.setLayoutParams(new FrameLayout.LayoutParams(dp, dp));
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setColor(-14013404);
            gradientDrawable.setCornerRadius(dp / 2.0f);
            gradientDrawable.setStroke(dp(activity, 2.0f), 1728053247);
            cover.setBackground(gradientDrawable);
            cover.setClipToOutline(true);
            frameLayout.addView(cover);
            overlay = new ImageView(activity);
            int dp2 = dp(activity, 25.0f);
            overlay.setLayoutParams(new FrameLayout.LayoutParams(dp2, dp2, 17));
            GradientDrawable gradientDrawable2 = new GradientDrawable();
            gradientDrawable2.setColor(-1728053248);
            gradientDrawable2.setCornerRadius(dp2 / 2.0f);
            overlay.setBackground(gradientDrawable2);
            overlay.setImageResource(R.drawable.ic_media_play);
            overlay.setPadding(dp(activity, 5.0f), dp(activity, 5.0f), dp(activity, 5.0f), dp(activity, 5.0f));
            overlay.setVisibility(8);
            frameLayout.addView(overlay);
            FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(dp, dp, 8388693);
            if (marginR < 0) {
                marginR = dp(activity, 14.0f);
                marginB = dp(activity, 100.0f);
            }
            layoutParams.rightMargin = marginR;
            layoutParams.bottomMargin = marginB;
            frameLayout.setOnTouchListener(new AnonymousClass3(activity, layoutParams));
            ((ViewGroup) activity.getWindow().getDecorView()).addView(frameLayout, layoutParams);
            disc = frameLayout;
            host = activity;
            shownCover = "";
            shownPlaying = false;
            refresh();
            Handler handler = UI;
            Runnable runnable = TICK;
            handler.removeCallbacks(runnable);
            handler.postDelayed(runnable, 1000L);
        }
    }

    /* renamed from: com.github.tvbox.osc.mobile.webhome.FloatPlayer$3, reason: invalid class name */
    static class AnonymousClass3 implements View.OnTouchListener {
        float downX;
        float downY;
        boolean longFired;
        boolean moved;
        int startB;
        int startR;
        final /* synthetic */ Activity val$a;
        final /* synthetic */ FrameLayout.LayoutParams val$lp;
        long lastTapAt = 0;
        final Runnable pendingToggle = new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.FloatPlayer.3.1
            @Override // java.lang.Runnable
            public void run() {
                try {
                    if (FloatPlayer.shownPlaying) {
                        MusicService.pausePlayback();
                    } else {
                        MusicService.resumePlayback();
                    }
                    FloatPlayer.UI.postDelayed(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.FloatPlayer.3.1.1
                        @Override // java.lang.Runnable
                        public void run() {
                            FloatPlayer.refresh();
                        }
                    }, 200L);
                } catch (Throwable th) {
                }
            }
        };
        final Runnable longPress = new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.FloatPlayer.3.2
            @Override // java.lang.Runnable
            public void run() {
                AnonymousClass3.this.longFired = true;
                AnonymousClass3.this.lastTapAt = 0L;
                FloatPlayer.UI.removeCallbacks(AnonymousClass3.this.pendingToggle);
                try {
                    try {
                    Intent intent = new Intent(Intent.ACTION_MAIN);
                    intent.addCategory(Intent.CATEGORY_LAUNCHER);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    AnonymousClass3.this.val$a.startActivity(intent);
                } catch (Throwable th2) {}
                } catch (Throwable th) {
                }
            }
        };

        AnonymousClass3(Activity activity, FrameLayout.LayoutParams layoutParams) {
            this.val$a = activity;
            this.val$lp = layoutParams;
        }

        @Override // android.view.View.OnTouchListener
        public boolean onTouch(View view, MotionEvent motionEvent) {
            switch (motionEvent.getActionMasked()) {
                case 0:
                    this.downX = motionEvent.getRawX();
                    this.downY = motionEvent.getRawY();
                    this.startR = this.val$lp.rightMargin;
                    this.startB = this.val$lp.bottomMargin;
                    this.moved = false;
                    this.longFired = false;
                    FloatPlayer.UI.postDelayed(this.longPress, 500L);
                    return true;
                case 1:
                case 3:
                    FloatPlayer.UI.removeCallbacks(this.longPress);
                    int unused = FloatPlayer.marginR = this.val$lp.rightMargin;
                    int unused2 = FloatPlayer.marginB = this.val$lp.bottomMargin;
                    if (!this.moved && !this.longFired && motionEvent.getActionMasked() == 1) {
                        long uptimeMillis = SystemClock.uptimeMillis();
                        if (uptimeMillis - this.lastTapAt < 320) {
                            this.lastTapAt = 0L;
                            FloatPlayer.UI.removeCallbacks(this.pendingToggle);
                            boolean unused3 = FloatPlayer.dismissed = true;
                            FloatPlayer.detach();
                        } else {
                            this.lastTapAt = uptimeMillis;
                            FloatPlayer.UI.removeCallbacks(this.pendingToggle);
                            FloatPlayer.UI.postDelayed(this.pendingToggle, 320L);
                        }
                    }
                    return true;
                case 2:
                    int rawX = (int) (this.downX - motionEvent.getRawX());
                    int rawY = (int) (this.downY - motionEvent.getRawY());
                    if (Math.abs(rawX) + Math.abs(rawY) > FloatPlayer.dp(this.val$a, 5.0f)) {
                        this.moved = true;
                        FloatPlayer.UI.removeCallbacks(this.longPress);
                        FloatPlayer.UI.removeCallbacks(this.pendingToggle);
                        this.lastTapAt = 0L;
                    }
                    if (this.moved) {
                        this.val$lp.rightMargin = Math.max(0, Math.min(FloatPlayer.dp(this.val$a, 620.0f), this.startR + rawX));
                        this.val$lp.bottomMargin = Math.max(0, Math.min(FloatPlayer.dp(this.val$a, 820.0f), this.startB + rawY));
                        if (FloatPlayer.disc != null) {
                            FloatPlayer.disc.setLayoutParams(this.val$lp);
                        }
                    }
                    return true;
                default:
                    return false;
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void detach() {
        UI.removeCallbacks(TICK);
        View view = disc;
        if (view != null) {
            try {
                ViewGroup viewGroup = (ViewGroup) view.getParent();
                if (viewGroup != null) {
                    viewGroup.removeView(disc);
                }
            } catch (Throwable th) {
            }
        }
        disc = null;
        host = null;
        cover = null;
        overlay = null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void refresh() {
        if (disc == null) {
            return;
        }
        if (!MusicService.hasTrack) {
            detach();
            return;
        }
        try {
            boolean optBoolean = new JSONObject(MusicService.stateJson()).optBoolean("playing", false);
            final String str = MusicService.curCover;
            if (str != null && str.length() > 0 && !str.equals(shownCover)) {
                shownCover = str;
                IO.execute(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.FloatPlayer.4
                    @Override // java.lang.Runnable
                    public void run() {
                        try {
                            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str).openConnection();
                            httpURLConnection.setConnectTimeout(8000);
                            httpURLConnection.setReadTimeout(8000);
                            httpURLConnection.setRequestProperty("User-Agent", "Mozilla/5.0");
                            InputStream inputStream = httpURLConnection.getInputStream();
                            final Bitmap decodeStream = BitmapFactory.decodeStream(inputStream);
                            inputStream.close();
                            if (decodeStream != null) {
                                FloatPlayer.UI.post(new Runnable() { // from class: com.github.tvbox.osc.mobile.webhome.FloatPlayer.4.1
                                    @Override // java.lang.Runnable
                                    public void run() {
                                        if (FloatPlayer.cover != null && str.equals(FloatPlayer.shownCover)) {
                                            FloatPlayer.cover.setImageBitmap(decodeStream);
                                        }
                                    }
                                });
                            }
                        } catch (Throwable th) {
                        }
                    }
                });
            }
            if (optBoolean != shownPlaying) {
                shownPlaying = optBoolean;
                ImageView imageView = overlay;
                if (imageView != null) {
                    imageView.setVisibility(optBoolean ? 8 : 0);
                }
                ImageView imageView2 = cover;
                if (imageView2 != null) {
                    if (optBoolean) {
                        RotateAnimation rotateAnimation = new RotateAnimation(0.0f, 360.0f, 1, 0.5f, 1, 0.5f);
                        rotateAnimation.setDuration(12000L);
                        rotateAnimation.setRepeatCount(-1);
                        rotateAnimation.setInterpolator(new LinearInterpolator());
                        cover.startAnimation(rotateAnimation);
                        return;
                    }
                    imageView2.clearAnimation();
                }
            }
        } catch (Throwable th) {
        }
    }
}
