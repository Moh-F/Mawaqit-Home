package com.moh.mawaqithome;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Locale;

/**
 * The device's own screensaver (Android "Daydream"): runs over any app when the TV box is idle, so the prayer page
 * shows even after leaving YouTube paused. Same three steps as inside the launcher: page → dimmed → black,
 * the page drifts a few pixels every minute against burn-in, and the box is put to sleep at the end.
 *
 * WebView.pauseTimers() is process-wide: Android pauses the launcher when the screensaver starts, and the launcher's
 * onPause used to freeze the JavaScript of this page too, so it stayed on the mawaqit.net logo (its "#spinner", which
 * only a timer removes). While {@link #showing} is set the launcher leaves the timers alone. Until the page really
 * shows its times, a plain clock with today's prayer times covers it, so the logo is never on the screen.
 */
public class SaverDream extends DreamService {
    /** True while the screensaver is on the screen (main thread only): the launcher must not pause the JS timers. */
    static boolean showing;

    /** "1" when the page shows its times: the logo splash is gone and the prayer times are filled in. */
    private static final String JS_READY = "(function(){try{if(document.readyState!=='complete')return 0;"
            + "var s=document.querySelector('#spinner,.spinner');if(s&&s.offsetHeight>0)return 0;"
            + "var e=document.querySelectorAll('.prayers .time');"
            + "for(var i=0;i<e.length&&i<5;i++)if(!(e[i].textContent||'').trim())return 0;return 1;}catch(x){return 0;}})()";

    private final Handler h = new Handler(Looper.getMainLooper());
    private WebView web;
    private View dim;
    private FrameLayout box;
    private LinearLayout cover;
    private TextView coverClock;
    private boolean ready;
    private long start;
    private int shift;
    private boolean slept;
    private boolean loadOk, failed;
    private long loadAt;
    private String hbLast = "";
    private int hbSame;
    private static final int[][] SHIFTS = {{0, 0}, {3, 2}, {-2, 3}, {-3, -2}, {2, -3}, {4, 0}, {0, 4}, {-4, 0}, {0, -4}};

    private SharedPreferences p() {
        return WakeScheduler.prefs(this);
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        showing = true;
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
        // same page as the launcher shows: desktop user agent + wide viewport (with the phone agent mawaqit.net
        // can stay on its logo splash)
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setUserAgentString(MainActivity.desktopUserAgent(s.getUserAgentString()));
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView v, String u, android.graphics.Bitmap f) {
                loadOk = false;
                failed = false;
            }

            @Override
            public void onPageFinished(WebView v, String u) {
                if (failed) return;
                loadOk = true;
                hbLast = "";
                hbSame = 0;
                int vw = v.getWidth(), vh = v.getHeight();
                if (vh > vw * 1.1f && vw > 0) {              // upright phone: same prayer list as the launcher
                    float d = getResources().getDisplayMetrics().density;
                    String css = new PortraitLayout(vw, vh, d, vh - Math.round(40 * d), false, false, false, 25, p().getInt("po_text", 100)).css();
                    v.evaluateJavascript("(function(){var s=document.createElement('style');s.textContent="
                            + org.json.JSONObject.quote(css) + ";document.head.appendChild(s);})()", null);
                }
            }

            @android.annotation.TargetApi(23)
            @Override
            public void onReceivedError(WebView v, android.webkit.WebResourceRequest r,
                                        android.webkit.WebResourceError e) {
                if (r == null || !r.isForMainFrame()) return;
                failed = true;
                loadOk = false;
                AppLog.info("DREAM", "page load failed: " + (e == null ? "?" : e.getDescription()) + " -> retry in 20 s");
                h.removeCallbacks(reload);
                h.postDelayed(reload, 20_000L);
            }
        });
        web.setBackgroundColor(Color.BLACK);
        box.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        cover = buildCover();
        box.addView(cover, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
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
        load();
        AppLog.info("DREAM", "device screensaver started");
        h.post(tick);
    }

    /** The clock and today's prayer times (from the saved mosque calendar), shown until the page is ready. */
    private LinearLayout buildCover() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setBackgroundColor(Color.BLACK);
        coverClock = coverText(84, Color.WHITE);
        c.addView(coverClock);
        int[] t = WakeScheduler.load(p());
        if (t != null && t.length >= 5) {
            LinearLayout row = new LinearLayout(this);
            row.setLayoutDirection(I18n.layoutDir());
            row.setPadding(0, Math.round(24 * getResources().getDisplayMetrics().density), 0, 0);
            for (int i = 0; i < 5; i++) {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                TextView name = coverText(16, 0xFFF4C95D), time = coverText(24, Color.WHITE);
                name.setText(MainActivity.PRAYER_NAMES[i]);
                time.setText(String.format(Locale.US, "%02d:%02d", t[i] / 60 % 24, t[i] % 60));
                col.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                col.addView(time, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            c.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return c;
    }

    private TextView coverText(int dp, int color) {
        TextView v = new TextView(this);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, dp);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        v.setSingleLine(true);
        return v;
    }

    /** Every second until the page shows its times: keeps the cover's clock going, then uncovers the page. */
    private final Runnable readyTask = new Runnable() {
        @Override public void run() {
            if (web == null || ready) return;
            Calendar n = Calendar.getInstance();
            coverClock.setText(String.format(Locale.US, "%02d:%02d", n.get(Calendar.HOUR_OF_DAY), n.get(Calendar.MINUTE)));
            if (loadOk) web.evaluateJavascript(JS_READY, v -> {
                if (web == null || ready || !loadOk || !"1".equals(v)) return;
                ready = true;
                h.removeCallbacks(this);
                AppLog.info("DREAM", "page ready after " + (System.currentTimeMillis() - loadAt) + " ms");
                cover.animate().alpha(0f).setDuration(800L).start();
            });
            h.postDelayed(this, 1000L);
        }
    };

    private void load() {
        if (web == null) return;
        web.resumeTimers();                                   // process-wide; the launcher in the background had paused them
        ready = false;
        cover.animate().cancel();
        cover.setAlpha(1f);
        h.removeCallbacks(readyTask);
        h.post(readyTask);
        loadAt = System.currentTimeMillis();
        loadOk = false;
        failed = false;
        hbLast = "";
        hbSame = 0;
        if (WakeScheduler.mosqueChosen(p())) web.loadUrl(I18n.page(p().getString("url_v2", "")));      // else only the clock
    }

    private final Runnable reload = this::load;

    /**
     * The page must stay alive: not showing its times after 90 s, or its text (it holds the ticking clock) unchanged for
     * 3 minutes (stuck on the mawaqit.net logo splash) → load it again.
     */
    private void pageWatch() {
        if (web == null || !WakeScheduler.mosqueChosen(p())) return;
        if (!ready) {
            if (!failed && System.currentTimeMillis() - loadAt > 90_000L) {
                AppLog.info("DREAM", (loadOk ? "page still on its logo" : "page did not finish loading") + " -> reload");
                load();
            }
            return;
        }
        web.evaluateJavascript("(function(){try{return document.body.innerText.replace(/\\s+/g,' ').slice(0,4000);}"
                + "catch(e){return 'x';}})()", v -> {
            if (v == null) return;
            if (v.equals(hbLast)) hbSame++;
            else {
                hbSame = 0;
                hbLast = v;
            }
            if (hbSame >= 3) {
                AppLog.info("DREAM", "page frozen (text unchanged 3 min) -> reload");
                load();
            }
        });
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            SharedPreferences p = p();
            long min = (System.currentTimeMillis() - start) / 60_000L;
            boolean prayer = WakeScheduler.inWindow(p);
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
            cover.setTranslationX(SHIFTS[shift][0] * d * 2);
            cover.setTranslationY(SHIFTS[shift][1] * d * 2);
            pageWatch();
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
        showing = false;
        if (web != null) {
            web.stopLoading();
            if (!MainActivity.inFront) web.pauseTimers();         // as the launcher left them; its onResume starts them again
            web.destroy();
            web = null;
        }
        super.onDetachedFromWindow();
    }
}
