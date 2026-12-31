package com.moh.mawaqithome;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * A short text notice at the top centre of the screen ("سوف تبدأ قراءة سورة … بعد قليل",
 * "جارٍ العودة لآخر تطبيق مفتوح…"). With the "draw over other apps" permission it lives in its own
 * overlay window, so it also shows above another app (YouTube…); otherwise inside the launcher.
 */
final class NoticeBar {
    private final Context act;
    private final FrameLayout root;
    private final TextView tv;
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean inWm, wmFailed, shown;
    private CharSequence cur = "";

    /** For notifications while the launcher may not even run: only the overlay window, no launcher to fall back to. */
    NoticeBar(Context app) {
        this(app, null, Typeface.DEFAULT_BOLD);
    }

    NoticeBar(Context act, FrameLayout root, Typeface tf) {
        this.act = act;
        this.root = root;
        tv = new TextView(act);
        tv.setVisibility(View.GONE);
        tv.setGravity(Gravity.CENTER);
        tv.setTextDirection(View.TEXT_DIRECTION_RTL);
        tv.setTypeface(tf);
        tv.setTextColor(Color.WHITE);
        tv.setIncludeFontPadding(false);
        tv.setElevation(40f);
        tv.setClickable(false);
        tv.setMaxLines(2);
        style();
        if (root != null) root.addView(tv, frameLp());
    }

    private float unit() {
        android.util.DisplayMetrics dm = act.getResources().getDisplayMetrics();
        int w = dm.widthPixels;
        if (dm.heightPixels > w) return Math.max(0.6f, Math.min(4f, w / 560f));      // upright phone
        return Math.max(0.6f, Math.min(2.4f, w / 1280f));
    }

    private void style() {
        float u = unit();
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, 30f * u);
        int ph = Math.round(30 * u), pv = Math.round(14 * u);
        tv.setPadding(ph, pv, ph, pv);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(40f * u);
        g.setColor(0xE60B1E17);
        g.setStroke(Math.max(1, Math.round(2 * u)), 0xFFF4C95D);
        tv.setBackground(g);
    }

    private int top() { return Math.round(70 * unit()); }

    private FrameLayout.LayoutParams frameLp() {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = top();
        return lp;
    }

    private WindowManager.LayoutParams wmLp() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = top();
        return lp;
    }

    private void attach() {
        boolean want = WakeUtil.canOverlay(act) && !wmFailed;
        if (want == inWm) return;
        try {
            WindowManager wm = (WindowManager) act.getSystemService(Context.WINDOW_SERVICE);
            if (want) {
                if (tv.getParent() instanceof ViewGroup) ((ViewGroup) tv.getParent()).removeView(tv);
                wm.addView(tv, wmLp());
                inWm = true;
            } else {
                wm.removeView(tv);
                inWm = false;
                if (root != null) root.addView(tv, frameLp());
            }
        } catch (Exception e) {
            AppLog.error("NOTICE", "overlay attach failed", e);
            wmFailed = true;
            inWm = false;
            if (root != null && tv.getParent() == null) root.addView(tv, frameLp());
        }
    }

    boolean isShown() { return shown; }

    /** Shows (or updates) the notice. Repeated calls with the same text cost nothing. */
    void show(CharSequence text) {
        if (!shown) {
            style();                                 // the phone may have been turned since the last notice
            attach();
            if (!inWm && root == null) return;          // the permission was taken away meanwhile
            if (!inWm) tv.setLayoutParams(frameLp());
            shown = true;
            cur = text;
            tv.setText(text);
            tv.animate().cancel();
            tv.setAlpha(0f);
            tv.setVisibility(View.VISIBLE);
            if (!inWm) tv.bringToFront();
            tv.animate().alpha(1f).setDuration(300L).setListener(null).start();
            AppLog.info("NOTICE", "shown: " + text + " (overlay window: " + inWm + ")");
        } else if (!text.toString().equals(cur.toString())) {
            cur = text;
            tv.setText(text);
        }
    }

    void hide() {
        if (!shown) return;
        shown = false;
        tv.animate().cancel();
        Runnable gone = () -> {
            if (!shown) tv.setVisibility(View.GONE);
        };
        tv.animate().alpha(0f).setDuration(300L).withEndAction(gone).start();
        main.postDelayed(gone, 600L);                // the fade needs a running screen, this does not
    }

    /** Without the fade, so that the next text can be shown right away. */
    void hideNow() {
        shown = false;
        tv.animate().cancel();
        tv.setVisibility(View.GONE);
    }

    void destroy() {
        if (!inWm) return;
        try {
            ((WindowManager) act.getSystemService(Context.WINDOW_SERVICE)).removeView(tv);
        } catch (Exception ignored) {
        }
        inWm = false;
    }
}
