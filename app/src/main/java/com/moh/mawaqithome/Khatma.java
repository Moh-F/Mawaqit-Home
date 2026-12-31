package com.moh.mawaqithome;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/**
 * The khatma: the whole Quran, divided over a number of days. The rules are the same as in tizen/js/khatma.js (both
 * have the same tests). A place in the Quran is one number, 1 .. 6236 (Al-Fatiha 1 = 1). The Quran is divided by the
 * 604 pages of the Madinah mushaf, so every reading ends at the end of a page: remaining pages / remaining readings.
 * A missed reading is spread over the ones that are left.
 *
 * Settings (this device only, never synced): kh_on, kh_days, kh_start (local midnight), kh_ram (starts with Ramadan),
 * kh_times (JSON [{t, p, h}] like {@link QuranSched}), kh_catch, kh_r, kh_rep, kh_pos, kh_done, kh_last.
 */
final class Khatma {
    static final int LAST = 6236, PAGES = 604;
    /** About 30 hours for the whole Quran at a measured pace. */
    static final int MIN_PER_PAGE = 3;
    /** Schedule item ids of the readings: FIRST_ID + index in kh_times. */
    static final long FIRST_ID = 9000100L;
    static final int MAX_TIMES = 10;
    static final String DEF_TIMES = "[{\"t\":\"pre\",\"p\":1,\"h\":45},{\"t\":\"pre\",\"p\":3,\"h\":45},{\"t\":\"post\",\"p\":4,\"h\":60}]";

    static final int[] AYAHS = {
            7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135, 112, 78,
            118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53, 89, 59, 37, 35, 38,
            29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20,
            56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11,
            11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6
    };
    /** Ayahs on each page of the Madinah mushaf (Hafs), and the first ayah of each juz. */
    private static final int[] PAGE_AYAHS = {
            7, 5, 11, 8, 5, 8, 11, 9, 4, 8, 7, 7, 5, 5, 8, 4, 7, 7, 7, 8, 7, 4, 8, 10, 6, 7, 5, 5, 4, 6, 6, 8, 5, 4,
            5, 6, 3, 4, 8, 3, 4, 4, 3, 5, 5, 5, 7, 1, 4, 9, 6, 7, 7, 8, 8, 7, 9, 9, 7, 6, 8, 9, 8, 7, 6, 11, 8, 8, 5,
            4, 8, 8, 7, 6, 8, 6, 6, 5, 3, 5, 4, 3, 7, 4, 7, 7, 8, 6, 9, 5, 7, 5, 3, 7, 4, 8, 8, 6, 7, 6, 7, 7, 8, 8,
            5, 3, 3, 4, 4, 4, 6, 8, 5, 5, 4, 5, 7, 7, 6, 6, 6, 7, 6, 8, 5, 5, 7, 8, 10, 9, 8, 9, 8, 7, 9, 5, 8, 9, 4,
            7, 9, 8, 6, 7, 6, 5, 4, 5, 6, 8, 11, 11, 8, 7, 6, 8, 6, 10, 6, 8, 6, 8, 9, 16, 10, 7, 6, 6, 6, 4, 4, 7,
            8, 9, 8, 11, 8, 8, 9, 8, 7, 5, 7, 9, 8, 6, 6, 7, 7, 6, 5, 5, 4, 7, 7, 7, 7, 4, 7, 7, 7, 6, 7, 5, 6, 5, 7,
            6, 8, 6, 5, 8, 9, 11, 8, 9, 8, 10, 9, 9, 8, 7, 7, 9, 9, 8, 8, 9, 9, 10, 7, 9, 11, 9, 10, 10, 8, 8, 7, 6,
            9, 11, 6, 9, 8, 9, 8, 8, 5, 8, 5, 10, 6, 8, 6, 5, 8, 6, 9, 9, 10, 15, 16, 20, 19, 20, 15, 8, 12, 8, 8,
            12, 10, 8, 7, 8, 6, 9, 8, 8, 10, 7, 10, 10, 11, 11, 9, 8, 9, 11, 10, 8, 11, 11, 5, 7, 7, 11, 8, 8, 13, 9,
            14, 13, 11, 14, 13, 13, 13, 12, 19, 15, 25, 14, 13, 12, 11, 11, 15, 12, 10, 10, 14, 11, 9, 13, 15, 9, 9,
            11, 11, 5, 10, 8, 7, 8, 8, 9, 9, 8, 6, 17, 10, 15, 17, 15, 15, 15, 14, 10, 10, 7, 4, 5, 7, 10, 5, 3, 5,
            9, 9, 12, 11, 12, 12, 10, 19, 20, 21, 23, 28, 25, 23, 24, 23, 21, 13, 9, 13, 9, 11, 8, 13, 12, 10, 8, 8,
            7, 7, 8, 7, 9, 11, 7, 7, 10, 8, 9, 7, 8, 7, 7, 11, 11, 10, 9, 8, 9, 9, 10, 11, 8, 9, 6, 11, 9, 10, 6, 9,
            7, 8, 5, 8, 7, 4, 8, 11, 7, 7, 8, 9, 8, 9, 9, 8, 7, 12, 8, 6, 13, 15, 13, 14, 16, 13, 24, 27, 25, 26, 24,
            27, 29, 16, 10, 16, 19, 22, 10, 5, 11, 10, 9, 7, 9, 11, 7, 8, 9, 9, 8, 7, 9, 9, 8, 11, 8, 11, 9, 9, 9, 8,
            8, 10, 5, 7, 9, 13, 7, 12, 12, 11, 14, 13, 13, 16, 18, 21, 20, 13, 9, 10, 10, 9, 6, 8, 7, 11, 8, 10, 9,
            9, 6, 8, 5, 5, 7, 7, 15, 20, 16, 24, 21, 23, 17, 18, 26, 18, 24, 21, 22, 22, 24, 27, 27, 34, 26, 23, 8,
            7, 6, 5, 6, 5, 10, 4, 6, 7, 8, 5, 6, 7, 9, 8, 7, 7, 9, 9, 5, 7, 7, 5, 12, 14, 19, 27, 18, 26, 28, 29, 15,
            18, 13, 15, 19, 18, 30, 28, 26, 20, 25, 31, 30, 25, 31, 42, 29, 25, 28, 27, 22, 32, 30, 23, 27, 29, 26,
            27, 12, 18, 21, 17, 14, 14, 15
    };
    private static final int[] JUZ = {
            1, 149, 260, 386, 517, 641, 751, 900, 1042, 1201, 1328, 1479, 1649, 1803, 2030, 2215, 2484, 2674, 2876,
            3215, 3386, 3564, 3733, 4090, 4265, 4511, 4706, 5105, 5242, 5673
    };
    private static final int[] PAGE_START = new int[PAGES];

    static {
        int p = 1;
        for (int i = 0; i < PAGES; i++) {
            PAGE_START[i] = p;
            p += PAGE_AYAHS[i];
        }
    }

    private Khatma() { }

    // -------------------------------------------------------------- places

    private static int clamp(int v, int a, int b) {
        return Math.max(a, Math.min(b, v));
    }

    /** Number of the last entry of a rising list that is not after pos, counted from 1. */
    private static int rank(int[] list, int pos) {
        int lo = 0, hi = list.length - 1;
        while (lo < hi) {
            int m = (lo + hi + 1) >> 1;
            if (list[m] <= pos) lo = m;
            else hi = m - 1;
        }
        return lo + 1;
    }

    static int pageOf(int pos) {
        return rank(PAGE_START, clamp(pos, 1, LAST));
    }

    static int juzOf(int pos) {
        return rank(JUZ, clamp(pos, 1, LAST));
    }

    static int juzStart(int j) {
        return JUZ[clamp(j, 1, 30) - 1];
    }

    static int pageEnd(int page) {
        return page >= PAGES ? LAST : PAGE_START[page] - 1;
    }

    static int posOf(int s, int a) {
        int x = 0;
        s = clamp(s, 1, 114);
        for (int i = 0; i < s - 1; i++) x += AYAHS[i];
        return x + clamp(a, 1, AYAHS[s - 1]);
    }

    /** Place -> {surah, ayah}. */
    static int[] at(int pos) {
        int s = 1;
        pos = clamp(pos, 1, LAST);
        while (pos > AYAHS[s - 1]) {
            pos -= AYAHS[s - 1];
            s++;
        }
        return new int[]{s, pos};
    }

    /** The part of a reading (place pos .. to) that lies in one surah: {surah, from, to}. */
    static int[] part(int pos, int to) {
        int[] x = at(pos);
        int end = posOf(x[0], AYAHS[x[0] - 1]);
        return new int[]{x[0], x[1], x[1] + Math.min(to, end) - pos};
    }

    // -------------------------------------------------------------- the plan

    static long midnight(long ms) {
        return dayAfter(ms, 0);
    }

    static long dayAfter(long ms, int days) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_YEAR, days);
        return c.getTimeInMillis();
    }

    /** Whole days from one date to another (a day of 23 or 25 hours counts as one). */
    static int dayDiff(long from, long to) {
        return (int) Math.round((midnight(to) - midnight(from)) / 86_400_000.0);
    }

    private static int todayLeft(int[] mins, int min) {
        int n = 0;
        for (int m : mins) if (m < 0 || m >= min) n++;
        return n;
    }

    /**
     * Readings left in the plan, the one at minute 'min' of today included (at least 1).
     * mins = minute of the day of each reading (-1 = not known yet), days = the last day of the plan minus today.
     */
    static int readingsLeft(int[] mins, int min, int days) {
        return days < 0 ? 1 : Math.max(1, todayLeft(mins, min) + mins.length * days);
    }

    private static int ceilDiv(int a, int b) {
        return (a + b - 1) / b;
    }

    /** Pages per reading when nothing is missed. */
    static int usual(int perDay, int days) {
        return Math.max(1, ceilDiv(PAGES, Math.max(1, perDay * days)));
    }

    /**
     * Pages of the next reading. catchUp: what was missed is spread over the readings that are left, but never more
     * than twice the usual amount (after a long pause the khatma then ends later); else always the usual amount.
     */
    static int pagesNow(int pos, int left, boolean late, int base, boolean catchUp) {
        int rem = PAGES - pageOf(pos) + 1;
        if (!catchUp || late) return Math.min(rem, base);
        return Math.min(rem, Math.max(1, Math.min(base * 2, ceilDiv(rem, left))));
    }

    static final class Plan {
        /** Pages of the next reading, its last ayah, the day the khatma ends, and whether that is after the plan. */
        int pages, to;
        long end;
        boolean late;
    }

    static Plan plan(int pos, long start, int days, boolean catchUp, int[] mins, long now, int min) {
        long today = midnight(now), day = Math.max(today, start), lastDay = dayAfter(start, days - 1);
        int per = Math.max(1, mins.length), left = dayDiff(day, lastDay);
        if (day > today) {
            mins = new int[mins.length];
            java.util.Arrays.fill(mins, -1);
        }
        Plan r = new Plan();
        int n = readingsLeft(mins, min, left), first = todayLeft(mins, min);
        r.pages = pagesNow(pos, n, left < 0, usual(per, days), catchUp);
        int need = ceilDiv(PAGES - pageOf(pos) + 1, r.pages);
        long end = need <= first ? day : dayAfter(day, ceilDiv(need - first, per));
        // while it catches up the amounts shrink as they go: then it ends on its last day, or before
        r.late = end > lastDay && (left < 0 || !catchUp || need > n);
        r.end = r.late || !catchUp ? end : lastDay;
        r.to = pageEnd(Math.min(PAGES, pageOf(pos) + r.pages - 1));
        return r;
    }

    // -------------------------------------------------------------- settings

    static JSONArray times(SharedPreferences p) {
        try {
            return new JSONArray(p.getString("kh_times", DEF_TIMES));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static int pos(SharedPreferences p) {
        return clamp(p.getInt("kh_pos", 1), 1, LAST);
    }

    static int days(SharedPreferences p) {
        return clamp(p.getInt("kh_days", 30), 1, 1000);
    }

    /**
     * First day of the khatma. One that waits for Ramadan follows the Hijri date (and its correction) until Ramadan is
     * here; then the day is fixed.
     */
    static long start(SharedPreferences p, long now) {
        if (!p.getBoolean("kh_ram", false)) return p.getLong("kh_start", midnight(now));
        int adj = p.getInt("hijri_adj", 0);
        if (Hijri.of(now, adj)[1] != 9) return Hijri.next(9, 1, adj, now);
        long today = midnight(now);
        p.edit().putBoolean("kh_ram", false).putLong("kh_start", today).apply();
        return today;
    }

    /** The readings as schedule items ("kh": true, "from": not before this day), or none when it is off. */
    static JSONArray items(SharedPreferences p) {
        JSONArray out = new JSONArray();
        if (!p.getBoolean("kh_on", false)) return out;
        try {
            JSONArray t = times(p);
            long from = start(p, System.currentTimeMillis());
            for (int i = 0; i < t.length() && i < MAX_TIMES; i++) {
                JSONObject o = t.getJSONObject(i);
                out.put(new JSONObject().put("id", FIRST_ID + i).put("kh", true).put("from", from).put("t", o.optString("t", "fix"))
                        .put("p", o.optInt("p")).put("h", o.optInt("h")).put("d", 127).put("on", true));
            }
        } catch (Exception e) {
            AppLog.error("KHATMA", "times", e);
        }
        return out;
    }

    /** Minute of the day of each reading today (-1 = prayer times not known). */
    static int[] minutes(SharedPreferences p) {
        JSONArray t = times(p);
        int[] m = new int[Math.min(MAX_TIMES, t.length())], pt = WakeScheduler.loadFor(p, 0);
        for (int i = 0; i < m.length; i++) m[i] = QuranSched.minutesOf(t.optJSONObject(i), pt);
        return m;
    }

    /** The plan for the reading 'item' (one of {@link #items}), or for one started by hand now (null). */
    static Plan plan(SharedPreferences p, JSONObject item, long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        int[] m = minutes(p);
        int k = item == null ? -1 : (int) (item.optLong("id") - FIRST_ID);
        int min = k >= 0 && k < m.length && m[k] >= 0 ? m[k] : c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        return plan(pos(p), start(p, now), days(p), p.getBoolean("kh_catch", true), m, now, min);
    }

    /** The whole Quran was read: a new khatma from tomorrow, or it rests. */
    static void finished(SharedPreferences p, long now) {
        boolean again = p.getBoolean("kh_rep", false);
        p.edit().putInt("kh_pos", 1).putInt("kh_done", p.getInt("kh_done", 0) + 1).putLong("kh_last", now)
                .putBoolean("kh_on", again).putBoolean("kh_ram", false).putLong("kh_start", dayAfter(now, 1)).apply();
        AppLog.info("KHATMA", "finished" + (again ? ", a new one starts tomorrow" : ""));
    }
}
