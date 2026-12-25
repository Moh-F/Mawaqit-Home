package com.moh.mawaqithome;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;

/** The tabular Islamic calendar (civil). adj = the user's correction in days (setting "hijri_adj"). */
final class Hijri {
    private Hijri() { }

    /** {year, month 1-12, day} of the local date of this moment. */
    static int[] of(long ms, int adj) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return of(c, adj);
    }

    static int[] of(Calendar c, int adj) {
        Calendar d = (Calendar) c.clone();
        d.add(Calendar.DAY_OF_YEAR, adj);
        GregorianCalendar u0 = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        u0.clear();
        u0.set(d.get(Calendar.YEAR), d.get(Calendar.MONTH), d.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
        long epochDay = u0.getTimeInMillis() / 86_400_000L;
        long jd = epochDay + 2440588L;
        long l = jd - 1948440L + 10632L;
        long n = (l - 1) / 10631L;
        l = l - 10631L * n + 354L;
        long j = ((10985L - l) / 5316L) * ((50L * l) / 17719L) + (l / 5670L) * ((43L * l) / 15238L);
        l = l - ((30L - j) / 15L) * ((17719L * j) / 50L) - (j / 16L) * ((15238L * j) / 43L) + 29L;
        long m = (24L * l) / 709L;
        long dd = l - (709L * m) / 24L;
        long y = 30L * n + j - 30L;
        return new int[]{(int) y, (int) m, (int) dd};
    }

    /** Local midnight (millis) of a Hijri date. */
    static long millis(int y, int m, int d, int adj) {
        long jdn = d + (long) Math.ceil(29.5 * (m - 1)) + (y - 1) * 354L + (3L + 11L * y) / 30L + 1948440L - 1L;
        long epochDay = jdn - 2440588L;
        GregorianCalendar u = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        u.setTimeInMillis(epochDay * 86_400_000L);
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
        c.add(Calendar.DAY_OF_YEAR, -adj);
        return c.getTimeInMillis();
    }

    /** The next such day of a Hijri month strictly after now (local midnight, millis). */
    static long next(int month, int day, int adj, long now) {
        int y0 = of(now, adj)[0];
        for (int y = y0; y <= y0 + 2; y++) {
            long t = millis(y, month, day, adj);
            if (t > now) return t;
        }
        return now;
    }
}
