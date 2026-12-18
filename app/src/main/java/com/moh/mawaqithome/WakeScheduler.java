package com.moh.mawaqithome;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Calendar;

/**
 * Prayer-time helpers shared by the activity and the receivers.
 * Times are stored in prefs ("prayers") as 5 comma-separated "minutes after midnight":
 * fajr, dhuhr, asr, maghrib, isha.
 */
public final class WakeScheduler {

    /** Wake the screen this many minutes BEFORE each adhan. */
    public static final int LEAD_MIN = 5;
    /** Keep the screen from dimming/blacking until this many minutes AFTER the adhan. */
    public static final int AFTER_MIN = 20;

    private WakeScheduler() {}

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("cfg", Context.MODE_PRIVATE);
    }

    /** Today's five prayer minutes (from the mosque's Mawaqit calendar), or null when not known. */
    public static int[] load(SharedPreferences p) {
        return loadFor(p, 0);
    }

    /**
     * The prayer minutes for today + dayOffset. Only a calendar bound to the exact configured mosque URL is valid.
     */
    public static int[] loadFor(SharedPreferences p, int dayOffset) {
        Calendar day = Calendar.getInstance();
        day.add(Calendar.DAY_OF_YEAR, dayOffset);
        String url = p.getString("url_v2", "");
        // Never accept an unbound calendar or the legacy per-day copy: it may belong to another mosque.
        if (url.isEmpty() || !MosqueTimes.hasFor(p, url)) return null;
        return MosqueTimes.forDate(p, day);
    }

    public static void save(SharedPreferences p, int[] t, String source) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(t[i]);
        }
        p.edit().putString("prayers", sb.toString()).putString("prayers_src", source)
                .putString("prayers_day", MosqueTimes.dayKey(Calendar.getInstance())).apply();
    }

    /** True around an adhan only when the matching dated Mawaqit row exists. */
    public static boolean inWindow(SharedPreferences p) {
        long now = System.currentTimeMillis();
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        for (int offset = -1; offset <= 1; offset++) {
            Calendar day = (Calendar) today.clone();
            day.add(Calendar.DAY_OF_YEAR, offset);
            int[] times = loadFor(p, offset);
            if (times == null) continue;
            for (int minute : times) {
                Calendar prayer = (Calendar) day.clone();
                prayer.add(Calendar.MINUTE, minute);
                long at = prayer.getTimeInMillis();
                if (now >= at - LEAD_MIN * 60_000L && now <= at + AFTER_MIN * 60_000L) return true;
            }
        }
        return false;
    }

    /** Night dimming requires yesterday's Isha, today's Fajr/Isha and tomorrow's Fajr as applicable. */
    public static boolean inNight(SharedPreferences p, int afterMinutes, int beforeMinutes) {
        long now = System.currentTimeMillis();
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        int[] current = loadFor(p, 0);
        if (current == null) return false;
        Calendar fajrLimit = (Calendar) today.clone();
        fajrLimit.add(Calendar.MINUTE, current[0] - Math.max(0, beforeMinutes));
        if (now < fajrLimit.getTimeInMillis()) {
            Calendar yesterday = (Calendar) today.clone();
            yesterday.add(Calendar.DAY_OF_YEAR, -1);
            int[] previous = loadFor(p, -1);
            if (previous == null) return false;
            Calendar ishaLimit = (Calendar) yesterday.clone();
            ishaLimit.add(Calendar.MINUTE, previous[4] + Math.max(0, afterMinutes));
            return now >= ishaLimit.getTimeInMillis() && now < fajrLimit.getTimeInMillis();
        }
        Calendar ishaLimit = (Calendar) today.clone();
        ishaLimit.add(Calendar.MINUTE, current[4] + Math.max(0, afterMinutes));
        Calendar tomorrow = (Calendar) today.clone();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        int[] next = loadFor(p, 1);
        if (next == null) return false;
        Calendar nextFajrLimit = (Calendar) tomorrow.clone();
        nextFajrLimit.add(Calendar.MINUTE, next[0] - Math.max(0, beforeMinutes));
        return now >= ishaLimit.getTimeInMillis() && now < nextFajrLimit.getTimeInMillis();
    }

    /**
     * Schedules one exact alarm for the next "adhan minus LEAD_MIN" (today or tomorrow, each from its own
     * calendar day of the mosque).
     * Returns the alarm time in ms, or 0 if prayer times are not known.
     */
    public static long scheduleNext(Context ctx) {
        scheduleAdhan(ctx);
        QuranSched.schedule(ctx);
        HaHook.schedule(ctx);
        SharedPreferences p = prefs(ctx);
        if (load(p) == null && loadFor(p, 1) == null) {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            Intent i = new Intent(ctx, WakeReceiver.class);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 7, i, PendingIntent.FLAG_UPDATE_CURRENT);
            am.cancel(pi);
            pi.cancel();
            p.edit().remove("next_wake").apply();
            return 0L;
        }

        long now = System.currentTimeMillis();
        long best = Long.MAX_VALUE;
        for (int d = 0; d <= 1; d++) {
            int[] t = loadFor(p, d);
            if (t == null) continue;
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            c.add(Calendar.DAY_OF_YEAR, d);
            for (int m : t) {
                long at = c.getTimeInMillis() + (long) (m - LEAD_MIN) * 60_000L;
                if (at > now + 3000L && at < best) best = at;
            }
        }
        if (best == Long.MAX_VALUE) {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            Intent i = new Intent(ctx, WakeReceiver.class);
            PendingIntent stale = PendingIntent.getBroadcast(ctx, 7, i, PendingIntent.FLAG_UPDATE_CURRENT);
            am.cancel(stale);
            stale.cancel();
            p.edit().remove("next_wake").apply();
            return 0L;
        }

        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(ctx, WakeReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 7, i, PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, best, pi);
            }
        } catch (Exception e) {
            return 0L;
        }
        p.edit().putLong("next_wake", best).apply();
        return best;
    }

    /** How long before the prayer minute the adhan alarm fires: the larger of "pause media" and "announce" seconds. */
    public static long leadMs(SharedPreferences p) {
        int pause = Math.max(0, Math.min(9, p.getInt("adhan_pause_secs", 6)));
        int ann = Math.max(0, Math.min(10, p.getInt("adhan_pre_secs", 3)));
        return Math.max(pause, ann) * 1000L;
    }

    /** One exact alarm at the next selected prayer minute (adhan). Re-armed after each firing. */
    public static void scheduleAdhan(Context ctx) {
        try {
            SharedPreferences p = prefs(ctx);
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            Intent i = new Intent(ctx, AdhanReceiver.class);
            if (!p.getBoolean("adhan_on", false)) {
                am.cancel(PendingIntent.getBroadcast(ctx, 8, i, PendingIntent.FLAG_UPDATE_CURRENT));
                return;
            }
            if (load(p) == null && loadFor(p, 1) == null) {
                PendingIntent stale = PendingIntent.getBroadcast(ctx, 8, i, PendingIntent.FLAG_UPDATE_CURRENT);
                am.cancel(stale);
                stale.cancel();
                p.edit().remove("next_adhan").remove("next_adhan_idx").apply();
                return;
            }
            int mask = p.getInt("adhan_mask", 31);
            long now = System.currentTimeMillis();
            long lead = leadMs(p);   // media pause + announcement before the adhan
            long best = Long.MAX_VALUE;
            int bi = -1;
            for (int d = 0; d <= 1; d++) {
                int[] t = loadFor(p, d);
                if (t == null) continue;
                Calendar c = Calendar.getInstance();
                c.set(Calendar.HOUR_OF_DAY, 0);
                c.set(Calendar.MINUTE, 0);
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                c.add(Calendar.DAY_OF_YEAR, d);
                for (int k = 0; k < 5; k++) {
                    if ((mask & (1 << k)) == 0) continue;
                    long at = c.getTimeInMillis() + (long) t[k] * 60_000L;
                    if (at - lead > now + 1000L && at < best) {
                        best = at;
                        bi = k;
                    }
                }
            }
            if (bi < 0) {
                PendingIntent stale = PendingIntent.getBroadcast(ctx, 8, i, PendingIntent.FLAG_UPDATE_CURRENT);
                am.cancel(stale);
                stale.cancel();
                p.edit().remove("next_adhan").remove("next_adhan_idx").apply();
                return;
            }
            i.putExtra("idx", bi);
            i.putExtra("target", best);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 8, i, PendingIntent.FLAG_UPDATE_CURRENT);
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best - lead, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, best - lead, pi);
            p.edit().putLong("next_adhan", best).putInt("next_adhan_idx", bi).apply();
        } catch (Exception e) {
            AppLog.error("ADHAN", "schedule failed", e);
        }
    }
}
