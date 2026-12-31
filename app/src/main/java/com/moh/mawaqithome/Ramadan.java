package com.moh.mawaqithome;

import android.content.SharedPreferences;

import java.util.Calendar;

/**
 * Ramadan mode: Imsak on the Fajr card and Iftar on the Maghrib card of the mosque's page, and a countdown to the next
 * of the two. Same rules as ramadanNow / ramadanTimes in tizen/js/core.js (same tests), same settings (synced):
 * ram_mode auto | on (always, to preview) | off, ram_imsak = minutes before Fajr when the mosque gives none.
 * ram_cd (this device): the countdown shows although the countdown card is off.
 */
final class Ramadan {
    static final String[] MODES = {"auto", "on", "off"};

    /** Minutes of today, which of the two comes next, and when (0 = tomorrow's times are not known). */
    int imsak, iftar;
    boolean iftarNext;
    long at;

    private Ramadan() { }

    /** From the Maghrib before the 1st of Ramadan (the first suhoor) until the Maghrib of its last day (Eid night). */
    static boolean on(String mode, int[] times, int adj, long now) {
        if ("on".equals(mode)) return true;
        if ("off".equals(mode) || times == null) return false;
        long day = minuteOf(now) >= times[3] ? Khatma.dayAfter(now, 1) : now;
        return Hijri.of(day, adj)[1] == 9;
    }

    static Ramadan of(int[] times, int[] tomorrow, int lead, long now) {
        Ramadan r = new Ramadan();
        int m = minuteOf(now), im = times[0] - Math.max(0, lead);
        r.imsak = (im + 1440) % 1440;
        r.iftar = times[3];
        r.iftarNext = m >= im && m < times[3];
        if (r.iftarNext) r.at = atMinute(now, 0, times[3]);
        else if (m < im) r.at = atMinute(now, 0, im);
        else if (tomorrow != null) r.at = atMinute(now, 1, tomorrow[0] - Math.max(0, lead));
        return r;
    }

    /** Ramadan now, by the settings and the mosque's calendar, or null. */
    static Ramadan now(SharedPreferences p, long now) {
        String mode = p.getString("ram_mode", "auto");
        if ("off".equals(mode)) return null;
        int[] t = WakeScheduler.loadFor(p, 0);
        if (t == null || !on(mode, t, p.getInt("hijri_adj", 0), now)) return null;
        return of(t, WakeScheduler.loadFor(p, 1), lead(p), now);
    }

    /** Minutes from Imsak to Fajr: the mosque's own number, or the user's. */
    static int lead(SharedPreferences p) {
        int own = p.getInt("mq_imsak", 0);
        return own > 0 ? own : Math.max(0, Math.min(30, p.getInt("ram_imsak", 10)));
    }

    /**
     * The two labels on the page. They are drawn by CSS only, so the page's own texts (which the match check reads)
     * stay as they are. upright = the prayers are a list of rows.
     */
    String css(boolean upright) {
        String at = upright ? "top:0;left:68%;transform:translate(-50%,-50%);font-size:2.9vw" : "top:0;left:50%;transform:translate(-50%,-62%);font-size:1.75vw";
        return ".prayers>div:nth-child(1),.prayers>div:nth-child(4){position:relative!important;overflow:visible!important}"
                + ".prayers>div:nth-child(1)::before,.prayers>div:nth-child(4)::before{position:absolute;" + at
                + ";line-height:1.35;padding:.05em .7em;border-radius:1em;background:#f4c95d;color:#1b1405;font-weight:700;"
                + "white-space:nowrap;text-shadow:none;direction:rtl;z-index:3}"
                + ".prayers>div:nth-child(1)::before{content:'" + label("الإمساك", imsak) + "'}"
                + ".prayers>div:nth-child(4)::before{content:'" + label("الإفطار", iftar) + "'}";
    }

    private static String label(String name, int min) {
        return name + " \u2066" + hm(min) + "\u2069";
    }

    static String hm(int m) {
        return String.format(java.util.Locale.US, "%02d:%02d", m / 60, m % 60);
    }

    private static int minuteOf(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    private static long atMinute(long now, int days, int min) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(Khatma.dayAfter(now, days));
        c.add(Calendar.MINUTE, min);
        return c.getTimeInMillis();
    }
}
