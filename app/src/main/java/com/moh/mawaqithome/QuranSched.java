package com.moh.mawaqithome;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Quran reading schedule. Items live in prefs "quran_items" as a JSON array:
 * {id, s: surah, a: from ayah (0 = start), b: to ayah (0 = end), r: reciter key ("" = default),
 *  t: "fix" | "pre" | "post", h: minutes after midnight (fix) or offset minutes (pre/post),
 *  p: prayer index 0..4 (pre/post), d: day mask (bit0 = Sunday ... bit6 = Saturday), on: boolean}
 */
public final class QuranSched {
    private QuranSched() {}

    public static JSONArray items(SharedPreferences p) {
        try {
            return new JSONArray(p.getString("quran_items", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /** Built-in adhkar sessions (morning / evening / sleep), as schedule items with "z" = the adhkar set key. */
    public static JSONArray azkarItems(SharedPreferences p) {
        JSONArray ar = new JSONArray();
        try {
            if (p.getBoolean("azk_m_on", true))
                ar.put(new JSONObject().put("id", 9000001L).put("z", "ms").put("zt", "أذكار الصباح").put("t", "post")
                        .put("p", 0).put("h", p.getInt("azk_m_off", 30)).put("d", 127).put("on", true));
            if (p.getBoolean("azk_e_on", true))
                ar.put(new JSONObject().put("id", 9000002L).put("z", "ms").put("zt", "أذكار المساء").put("t", "post")
                        .put("p", 2).put("h", p.getInt("azk_e_off", 30)).put("d", 127).put("on", true));
            if (p.getBoolean("azk_s_on", false))
                ar.put(new JSONObject().put("id", 9000003L).put("z", "sleep").put("zt", "أذكار النوم").put("t", "post")
                        .put("p", 4).put("h", p.getInt("azk_s_off", 120)).put("d", 127).put("on", true));
        } catch (Exception ignored) {
        }
        return ar;
    }

    /** Everything that starts by itself: the readings (when they are on), the adhkar and the khatma. */
    static JSONArray all(SharedPreferences p) {
        JSONArray ar = p.getBoolean("quran_on", true) ? items(p) : new JSONArray();
        for (JSONArray more : new JSONArray[]{azkarItems(p), Khatma.items(p)})
            for (int k = 0; k < more.length(); k++) ar.put(more.opt(k));
        return ar;
    }

    /** When the item starts on this day (local midnight), or -1: not on this day, or its time is not known. */
    static long timeOn(JSONObject o, Calendar day, int[] prayers) {
        if (o == null || !o.optBoolean("on", true)) return -1L;
        if ((o.optInt("d", 127) & (1 << (day.get(Calendar.DAY_OF_WEEK) - 1))) == 0) return -1L;     // bit 0 = Sunday
        if (day.getTimeInMillis() < o.optLong("from", 0L)) return -1L;
        int m = minutesOf(o, prayers);
        if (m < 0) return -1L;
        Calendar x = (Calendar) day.clone();
        x.add(Calendar.MINUTE, m);
        return x.getTimeInMillis();
    }

    private static Calendar dayFrom(long now, int days) {
        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(Khatma.dayAfter(now, days));
        return day;
    }

    /**
     * Items due in the same minute as this one, when one of them is a khatma reading: only one alarm is armed for that
     * minute, and a khatma reading and the others wait for each other.
     */
    static List<JSONObject> dueWith(SharedPreferences p, JSONObject o, long due) {
        List<JSONObject> r = new ArrayList<>();
        JSONArray ar = all(p);
        int[] pt = WakeScheduler.loadFor(p, Khatma.dayDiff(System.currentTimeMillis(), due));
        for (int k = 0; k < ar.length(); k++) {
            JSONObject x = ar.optJSONObject(k);
            if (x == null || x.optLong("id") == o.optLong("id") || x.has("kh") == o.has("kh")) continue;
            if (timeOn(x, dayFrom(due, 0), pt) == due) r.add(x);
        }
        return r;
    }

    public static JSONObject find(SharedPreferences p, long id) {
        for (JSONArray own : new JSONArray[]{azkarItems(p), Khatma.items(p)})
            for (int i = 0; i < own.length(); i++) {
                JSONObject o = own.optJSONObject(i);
                if (o != null && o.optLong("id") == id) return o;
            }
        JSONArray ar = items(p);
        for (int i = 0; i < ar.length(); i++) {
            JSONObject o = ar.optJSONObject(i);
            if (o != null && o.optLong("id") == id) return o;
        }
        return null;
    }

    /** Minutes after midnight at which the item fires on a normal day, or -1 if unknown. */
    public static int minutesOf(JSONObject o, int[] prayers) {
        String t = o.optString("t", "fix");
        if ("fix".equals(t)) return o.optInt("h", 0);
        if (prayers == null) return -1;
        int p = Math.max(0, Math.min(4, o.optInt("p", 0)));
        int off = o.optInt("h", 0);
        return prayers[p] + ("pre".equals(t) ? -off : off);
    }

    /** Seconds before a scheduled Quran / adhkar item that the app comes to the front (Moh: 1 s .. 10 min, default 20 s). */
    public static final String OPEN_KEY = "q_open_secs";
    public static final int OPEN_DEF = 20, OPEN_MIN = 1, OPEN_MAX = 600;

    public static long openLeadMs(SharedPreferences p) {
        return Math.max(OPEN_MIN, Math.min(OPEN_MAX, p.getInt(OPEN_KEY, OPEN_DEF))) * 1000L;
    }

    /** When the alarm for an item due at 'due' should fire: 'lead' before it, but never in the past. */
    static long alarmAt(long due, long lead, long now) {
        return Math.max(now + 1000L, due - lead);
    }

    /** The nearest enabled item starting within (now, now + window]: {start ms, id}, or null. Independent of the alarm. */
    public static long[] nextWithin(Context ctx, long now, long window) {
        try {
            SharedPreferences p = WakeScheduler.prefs(ctx);
            JSONArray ar = all(p);
            long best = Long.MAX_VALUE, bid = -1L;
            for (int d = 0; d <= 1; d++) {                                // today and tomorrow (a reading just after midnight)
                Calendar day = dayFrom(now, d);
                int[] pt = WakeScheduler.loadFor(p, d);
                for (int k = 0; k < ar.length(); k++) {
                    JSONObject o = ar.optJSONObject(k);
                    long at = timeOn(o, day, pt);
                    if (at > now && at - now <= window && at < best) {
                        best = at;
                        bid = o.optLong("id");
                    }
                }
            }
            return bid < 0 ? null : new long[]{best, bid};
        } catch (Exception e) {
            return null;
        }
    }

    /** Arms one exact alarm for the nearest enabled item (looks up to 8 days ahead). */
    public static void schedule(Context ctx) {
        schedule(ctx, WakeScheduler.prefs(ctx).getLong(FIRED_KEY, 0L));
    }

    /** Due time of the item whose alarm already fired (the app is waiting for it): never armed twice. */
    static final String FIRED_KEY = "next_quran_fired";

    /** Same, ignoring items due at or before 'after' (the one whose alarm just fired and is still waiting). */
    public static void schedule(Context ctx, long after) {
        try {
            SharedPreferences p = WakeScheduler.prefs(ctx);
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            Intent i = new Intent(ctx, QuranReceiver.class);
            JSONArray ar = all(p);
            long now = System.currentTimeMillis();
            long from = Math.max(now, after);
            long best = Long.MAX_VALUE, bid = -1L;
            for (int d = 0; d <= 8; d++) {
                Calendar day = dayFrom(now, d);
                int[] pt = WakeScheduler.loadFor(p, d);
                for (int k = 0; k < ar.length(); k++) {
                    JSONObject o = ar.optJSONObject(k);
                    long at = timeOn(o, day, pt);
                    if (at > from + 1000L && at < best) {
                        best = at;
                        bid = o.optLong("id");
                    }
                }
            }
            if (bid < 0) {
                am.cancel(PendingIntent.getBroadcast(ctx, 9, i, PendingIntent.FLAG_UPDATE_CURRENT));
                p.edit().remove("next_quran").apply();
                return;
            }
            i.putExtra("id", bid);
            i.putExtra("due", best);
            long fire = alarmAt(best, openLeadMs(p), now);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 9, i, PendingIntent.FLAG_UPDATE_CURRENT);
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fire, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, fire, pi);
            p.edit().putLong("next_quran", best).putLong("next_quran_id", bid).apply();
        } catch (Exception e) {
            AppLog.error("QURAN", "schedule failed", e);
        }
    }
}
