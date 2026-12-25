package com.moh.mawaqithome;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.util.Calendar;

/** The same cases as tizen-test/khatma.test.js, and what only Android has. */
public class KhatmaTest {

    private static long at(int d, int min) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2027, Calendar.FEBRUARY, d, min / 60, min % 60, 0);
        return c.getTimeInMillis();
    }

    private static long day(int d) { return at(d, 0); }

    @Test public void placesPagesAndJuzOfTheMadinahMushaf() {
        assertEquals(Khatma.LAST, Khatma.posOf(114, 6));
        for (int i = 1; i <= Khatma.LAST; i++) {
            int[] x = Khatma.at(i);
            assertEquals(i, Khatma.posOf(x[0], x[1]));
        }
        int[][] known = {{1, 1, 1}, {2, 1, 2}, {2, 142, 22}, {3, 1, 50}, {4, 1, 77}, {18, 1, 293}, {36, 1, 440}, {67, 1, 562},
                {78, 1, 582}, {112, 1, 604}};
        for (int[] k : known) assertEquals(k[2], Khatma.pageOf(Khatma.posOf(k[0], k[1])));
        assertEquals(Khatma.LAST, Khatma.pageEnd(604));
        assertArrayEquals(new int[]{1, 7}, Khatma.at(Khatma.pageEnd(1)));
        assertArrayEquals(new int[]{2, 142}, Khatma.at(Khatma.juzStart(2)));
        assertArrayEquals(new int[]{78, 1}, Khatma.at(Khatma.juzStart(30)));
        assertEquals(14, Khatma.juzOf(Khatma.juzStart(15) - 1));
    }

    private interface Skip { boolean at(int day, int reading); }

    /** Runs a khatma to its end: {days, pages of the longest reading, index of the last reading}. */
    private static int[] run(int days, int[] mins, boolean catchUp, Skip skip) {
        int pos = 1, most = 0;
        for (int d = 0; d < days * 4; d++)
            for (int k = 0; k < mins.length; k++) {
                if (skip != null && skip.at(d, k)) continue;
                Khatma.Plan p = Khatma.plan(pos, day(1), days, catchUp, mins, at(1 + d, mins[k]), mins[k]);
                assertTrue(p.to >= pos);
                most = Math.max(most, p.pages);
                pos = p.to + 1;
                if (pos > Khatma.LAST) return new int[]{d + 1, most, k};
            }
        return null;
    }

    @Test public void withoutAMissItEndsOnItsLastDay() {
        int[][] mins = {{700, 950, 1150}, {300, 800, 900, 1000, 1200}, {720}, {600, 1200}, {60}, {1200}};
        int[] days = {30, 29, 30, 7, 3, 365};
        for (int i = 0; i < days.length; i++) {
            int[] r = run(days[i], mins[i], true, null);
            assertNotNull(r);
            assertEquals(days[i], r[0]);
            assertEquals(mins[i].length - 1, r[2]);
            assertEquals((int) Math.ceil(604.0 / (days[i] * mins[i].length)), r[1]);
        }
    }

    @Test public void missedReadingsAreSpreadOverTheRest() {
        int[] r = run(30, new int[]{700, 950, 1150}, true, (d, k) -> d >= 5 && d < 10);
        assertEquals(30, r[0]);
        assertTrue(r[1] <= 14 && r[1] > 7);
        r = run(30, new int[]{700}, true, (d, k) -> d < 25);                    // the device was off for 25 days
        assertTrue(r[0] > 30 && r[1] <= 42);
    }

    @Test public void fixedAmountMovesTheEnd() {
        int[] r = run(30, new int[]{700}, false, (d, k) -> d < 5);
        assertEquals(21, r[1]);
        assertEquals(34, r[0]);
    }

    @Test public void theMenuShowsTheEnd() {
        Khatma.Plan p = Khatma.plan(1, day(8), 29, true, new int[]{700, 1150}, at(1, 1300), 1300);
        assertEquals(11, p.pages);
        assertEquals(day(36), p.end);
        assertFalse(p.late);
        p = Khatma.plan(1, day(1), 10, true, new int[]{700}, at(20, 700), 700);
        assertEquals(61, p.pages);
        assertEquals(day(29), p.end);
        assertTrue(p.late);
        p = Khatma.plan(Khatma.posOf(112, 2), day(1), 10, true, new int[]{700}, at(3, 100), 100);
        assertEquals(1, p.pages);
        assertEquals(Khatma.LAST, p.to);
    }

    @Test public void aReadingOverSeveralSurahs() {
        int to = Khatma.posOf(2, 5);
        assertArrayEquals(new int[]{1, 3, 7}, Khatma.part(Khatma.posOf(1, 3), to));
        assertArrayEquals(new int[]{2, 1, 5}, Khatma.part(Khatma.posOf(2, 1), to));
    }

    @Test public void readingsStartOnTheFirstDayAndNotBefore() throws Exception {
        JSONObject o = new JSONObject().put("kh", true).put("from", day(8)).put("t", "pre").put("p", 1).put("h", 45);
        int[] prayers = {391, 753, 862, 1000, 1090};
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(day(7));
        assertEquals(-1L, QuranSched.timeOn(o, c, prayers));
        c.setTimeInMillis(day(8));
        assertEquals(at(8, 708), QuranSched.timeOn(o, c, prayers));
        assertEquals("times not known", -1L, QuranSched.timeOn(o, c, null));
    }

    @Test public void hijriDates() {
        assertArrayEquals(new int[]{1448, 9, 1}, Hijri.of(Hijri.millis(1448, 9, 1, 0), 0));
        long ram = Hijri.next(9, 1, 0, day(1));
        assertEquals(9, Hijri.of(ram, 0)[1]);
        assertEquals(1, Hijri.of(ram, 0)[2]);
        assertTrue(ram >= day(6) && ram <= day(10));                             // expected about 8 Feb 2027
        assertEquals("corrected by a day", Khatma.dayAfter(ram, -1), Hijri.next(9, 1, 1, day(1)));
    }
}
