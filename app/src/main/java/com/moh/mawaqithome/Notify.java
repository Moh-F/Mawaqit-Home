package com.moh.mawaqithome;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;

/**
 * Notifications of the app while it is not on screen: system notifications on phones and Fire TV, and a banner of our
 * own over the running app on TVs that allow drawing over other apps (Google TV drops notifications of normal apps).
 * {@link NotifyRule} decides the form.
 */
final class Notify {
    private Notify() {}

    static final int ID_PRAYER = 4410, ID_READING = 4411, ID_OCCASION = 4412, ID_UPDATE = 4413, ID_TEST = 4414;
    /** One switch per event (local to the device, never synced). */
    static final String BEFORE = "ntf_before", AT = "ntf_at", QURAN = "ntf_quran", AZKAR = "ntf_azkar",
            OCCASION = "ntf_occ", UPDATE = "ntf_upd";

    private static final String CH_PRAYER = "prayer", CH_INFO = "info";
    private static final long BANNER_MS = 15_000L;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static NoticeBar banner;
    private static final Runnable HIDE = () -> {
        if (banner != null) banner.hide();
    };

    static boolean on(Context c, String key) {
        return WakeScheduler.prefs(c).getBoolean(key, true);
    }

    /** False when the user (or Android 13+ at the first start) switched the app's notifications off. */
    static boolean allowed(Context c) {
        if (Build.VERSION.SDK_INT < 24) return true;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.areNotificationsEnabled();
    }

    /** The system's page for this app's notifications. */
    static boolean openSystemSettings(Context c) {
        Intent i = Build.VERSION.SDK_INT >= 26
                ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName())
                : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + c.getPackageName()));
        try {
            c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (Exception e) {
            AppLog.info("NOTIFY", "no notification settings screen on this device");
            return false;
        }
    }

    static Intent openApp(Context c) {
        return new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    private static boolean interactive(Context c) {
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    /**
     * Shows one notification in the form that fits now.
     *
     * @param countdownTo a time to count down to (0 = none)
     * @param ttlMs       it goes away by itself after this long (0 = stays; Android 8+)
     * @return true when something was shown
     */
    static boolean post(Context ctx, int id, String title, String text, Intent tap, long countdownTo, long ttlMs) {
        Context c = ctx.getApplicationContext();
        boolean circle = id == ID_PRAYER && countdownTo > 0 && MainActivity.circleOverApps(c);
        // a reading that did not start says nothing on the launcher itself, although its alarm opened it
        boolean front = MainActivity.inFront && id != ID_READING;
        int form = NotifyRule.form(Platform.isTv(c), interactive(c), front, circle, WakeUtil.canOverlay(c));
        AppLog.info("NOTIFY", "id " + id + " form " + form + " allowed " + allowed(c) + ": " + title);
        if (form == NotifyRule.NONE) return false;
        if (form == NotifyRule.BANNER) {
            H.post(() -> showBanner(c, title, text));
            return true;
        }
        return system(c, id, title, text, tap, countdownTo, ttlMs, form == NotifyRule.QUIET);
    }

    private static boolean system(Context c, int id, String title, String text, Intent tap, long countdownTo, long ttlMs,
                                  boolean quiet) {
        if (!allowed(c)) return false;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            boolean prayer = id == ID_PRAYER || id == ID_TEST;
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(CH_PRAYER, I18n.t("مواقيت الصلاة"), NotificationManager.IMPORTANCE_HIGH));
                nm.createNotificationChannel(new NotificationChannel(CH_INFO, I18n.t("القراءة والأذكار والمناسبات والتحديثات"),
                        NotificationManager.IMPORTANCE_DEFAULT));
                b = new Notification.Builder(c, prayer ? CH_PRAYER : CH_INFO);
                if (ttlMs > 0) b.setTimeoutAfter(ttlMs);
                // a group member that leaves the alert to its (missing) summary makes no sound and does not pop up
                if (quiet) b.setGroup("quiet").setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY);
            } else {
                b = new Notification.Builder(c).setPriority(quiet ? Notification.PRIORITY_LOW
                        : prayer ? Notification.PRIORITY_HIGH : Notification.PRIORITY_DEFAULT);
                if (!quiet) b.setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE);
            }
            b.setSmallIcon(R.drawable.ic_notify).setColor(0xFF1F8A5B).setContentTitle(title).setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setCategory(prayer ? Notification.CATEGORY_REMINDER : Notification.CATEGORY_STATUS)
                    .setContentIntent(PendingIntent.getActivity(c, id, tap, PendingIntent.FLAG_UPDATE_CURRENT));
            if (countdownTo > 0 && Build.VERSION.SDK_INT >= 24)
                b.setWhen(countdownTo).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true);
            nm.notify(id, b.build());
            return true;
        } catch (Exception e) {
            AppLog.error("NOTIFY", "post failed", e);
            return false;
        }
    }

    private static void showBanner(Context c, String title, String text) {
        try {
            if (banner == null) banner = new NoticeBar(c);
            banner.hideNow();                                      // a second one within 15 s replaces the first
            banner.show("🔔  " + title + (text.isEmpty() ? "" : "\n" + text));
            H.removeCallbacks(HIDE);
            H.postDelayed(HIDE, BANNER_MS);
        } catch (Exception e) {
            AppLog.error("NOTIFY", "banner failed", e);
        }
    }

    static void cancel(Context c, int id) {
        try {
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(id);
        } catch (Exception ignored) {
        }
    }
}
