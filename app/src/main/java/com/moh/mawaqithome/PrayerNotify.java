package com.moh.mawaqithome;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Calendar;

/**
 * The two notifications of a prayer: "the Asr in 10 minutes" (same minutes and prayers as the circle: pre_min, pre_mask)
 * and "it is time for the Asr". The second one is only for prayers this device does not call the adhan for.
 */
public class PrayerNotify extends BroadcastReceiver {
    private static final String BEFORE_DONE = "ntf_before_done", AT_DONE = "ntf_at_done";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        AppLog.init(ctx);
        TimeCfg.apply(ctx);
        run(ctx);
        schedule(ctx);
    }

    private static long leadMs(SharedPreferences p) {
        return Math.max(1, Math.min(120, p.getInt("pre_min", 10))) * 60_000L;
    }

    private static long target(int day, int minute) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_YEAR, day);
        c.set(Calendar.HOUR_OF_DAY, minute / 60);
        c.set(Calendar.MINUTE, minute % 60);
        return c.getTimeInMillis();
    }

    /** This device calls the adhan of prayer k aloud, so its screen and sound are the notification. */
    private static boolean calls(Context ctx, SharedPreferences p, int k) {
        return p.getBoolean("adhan_on", false) && (p.getInt("adhan_mask", 31) & (1 << k)) != 0 && MainActivity.soundMode(ctx) == 0;
    }

    /** Arms one alarm for the next notification moment. */
    static void schedule(Context ctx) {
        try {
            SharedPreferences p = WakeScheduler.prefs(ctx);
            boolean before = Notify.on(ctx, Notify.BEFORE), at = Notify.on(ctx, Notify.AT);
            int mask = p.getInt("pre_mask", 31);
            long now = System.currentTimeMillis(), lead = leadMs(p), best = Long.MAX_VALUE;
            boolean exactSecond = false;
            for (int d = 0; d <= 2; d++) {
                int[] t = WakeScheduler.loadFor(p, d);
                if (t == null) continue;
                for (int k = 0; k < 5; k++) {
                    if ((mask & (1 << k)) == 0) continue;
                    long target = target(d, t[k]);
                    long x = NotifyRule.next(now, target, lead, before, at);
                    if (x < best) {
                        best = x;
                        exactSecond = x == target && at && !calls(ctx, p, k);
                    }
                }
            }
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 12, new Intent(ctx, PrayerNotify.class), PendingIntent.FLAG_UPDATE_CURRENT);
            am.cancel(pi);
            if (best == Long.MAX_VALUE) return;
            // "it is time" must not wait for Doze (up to 9 minutes between two alarms of an app)
            if (exactSecond) AdhanPrep.alarmClock(ctx, best, pi);
            else if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, best, pi);
        } catch (Exception e) {
            AppLog.error("NOTIFY", "schedule failed", e);
        }
    }

    /** Gives what is due now. Also called by the wake alarm, which Doze may let through first. */
    static void run(Context ctx) {
        try {
            SharedPreferences p = WakeScheduler.prefs(ctx);
            long now = System.currentTimeMillis(), lead = leadMs(p);
            int mask = p.getInt("pre_mask", 31);
            for (int d = 0; d <= 1; d++) {
                int[] t = WakeScheduler.loadFor(p, d);
                if (t == null) continue;
                for (int k = 0; k < 5; k++) {
                    if ((mask & (1 << k)) == 0) continue;
                    long target = target(d, t[k]);
                    String name = name(k, target);
                    if (NotifyRule.atDue(now, target, p.getLong(AT_DONE, 0L))) {
                        p.edit().putLong(AT_DONE, target).apply();
                        Notify.cancel(ctx, Notify.ID_PRAYER);
                        if (Notify.on(ctx, Notify.AT) && !calls(ctx, p, k))
                            Notify.post(ctx, Notify.ID_PRAYER, I18n.t("حان وقت صلاة {0}", name), TimeCfg.time(p, target),
                                    Notify.openApp(ctx), 0L, 20 * 60_000L);
                    } else if (Notify.on(ctx, Notify.BEFORE) && NotifyRule.beforeDue(now, target, lead, p.getLong(BEFORE_DONE, 0L))) {
                        p.edit().putLong(BEFORE_DONE, target).apply();
                        Notify.post(ctx, Notify.ID_PRAYER, I18n.t("صلاة {0} بعد {1}", name, minutes(NotifyRule.minutes(target - now))),
                                I18n.t("الأذان الساعة {0}", TimeCfg.time(p, target)), Notify.openApp(ctx), target, target - now + 30_000L);
                    }
                }
            }
        } catch (Exception e) {
            AppLog.error("NOTIFY", "prayer notification failed", e);
        }
    }

    private static String name(int k, long target) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(target);
        return k == 1 && c.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY ? I18n.t("الجمعة") : MainActivity.PRAYER_NAMES[k];
    }

    static String minutes(int m) {
        return m == 1 ? I18n.t("دقيقة") : m == 2 ? I18n.t("دقيقتين") : m <= 10 ? I18n.t("{0} دقائق", m) : I18n.t("{0} دقيقة", m);
    }
}
