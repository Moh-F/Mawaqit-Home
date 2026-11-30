package com.moh.mawaqithome;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/**
 * The device's own screensaver (Android "Daydream"): runs over any app when the TV box is idle, so the prayer page
 * shows even after leaving YouTube paused. Same three steps as inside the launcher: page → dimmed → black,
 * the page drifts a few pixels every minute against burn-in, and the box is put to sleep at the end.
 */
public class SaverDream extends DreamService {
    private final Handler h = new Handler(Looper.getMainLooper());
    private WebView web;
    private View dim;
    private FrameLayout box;
    private long start;
    private int shift;
    private boolean slept;
    private static final int[][] SHIFTS = {{0, 0}, {3, 2}, {-2, 3}, {-3, -2}, {2, -3}, {4, 0}, {0, 4}, {-4, 0}, {0, -4}};

    private SharedPreferences p() {
        return WakeScheduler.prefs(this);
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        AppLog.init(this);
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(true);
        box = new FrameLayout(this);
        box.setBackgroundColor(Color.BLACK);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(true);
        web.setWebViewClient(new WebViewClient());
        web.setBackgroundColor(Color.BLACK);
        box.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        dim = new View(this);
        dim.setBackgroundColor(Color.BLACK);
        dim.setAlpha(0f);
        box.addView(dim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(box);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        start = System.currentTimeMillis();
        slept = false;
        web.loadUrl(p().getString("url_v2", MainActivity.DEFAULT_URL));
        AppLog.info("DREAM", "device screensaver started");
        h.post(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            SharedPreferences p = p();
            long min = (System.currentTimeMillis() - start) / 60_000L;
            boolean prayer = WakeScheduler.inWindow(WakeScheduler.load(p));
            int dimAt = p.getInt("dr_dim", 10), blackAt = p.getInt("dr_black", 30), sleepAt = p.getInt("dr_sleep", 60);
            float a = 0f;
            if (!prayer && blackAt > 0 && min >= blackAt) a = 1f;
            else if (dimAt > 0 && min >= dimAt) a = Math.max(10, Math.min(90, p.getInt("dr_dim_level", 60))) / 100f;
            if (Math.abs(dim.getAlpha() - a) > 0.01f) dim.animate().alpha(a).setDuration(3000L).start();
            // burn-in protection: the page moves a few pixels every minute
            shift = (shift + 1) % SHIFTS.length;
            float d = getResources().getDisplayMetrics().density;
            web.setTranslationX(SHIFTS[shift][0] * d * 2);
            web.setTranslationY(SHIFTS[shift][1] * d * 2);
            if (!slept && !prayer && sleepAt > 0 && min >= sleepAt) {
                slept = true;
                if (!SleepUtil.sleep(SaverDream.this, "screensaver")) dim.setAlpha(1f);
            }
            h.postDelayed(this, 60_000L);
        }
    };

    @Override
    public void onDreamingStopped() {
        h.removeCallbacks(tick);
        AppLog.info("DREAM", "device screensaver stopped");
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        h.removeCallbacksAndMessages(null);
        if (web != null) {
            web.stopLoading();
            web.destroy();
            web = null;
        }
        super.onDetachedFromWindow();
    }
}
