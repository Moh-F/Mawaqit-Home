package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;

/** The same cases as in tizen-test/core.test.js. */
public class RamadanTest {
    private static final int[] T = {300, 780, 960, 1140, 1230}, TOMORROW = {306, 780, 960, 1140, 1230};

    private static long at(int d, int h, int m) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2027, Calendar.FEBRUARY, d, h, m, 0);
        return c.getTimeInMillis();
    }

    @Test public void imsakThenIftar() {
        Ramadan r = Ramadan.of(T, null, 10, at(20, 3, 0));
        assertEquals(290, r.imsak);
        assertEquals(1140, r.iftar);
        assertFalse(r.iftarNext);
        assertEquals(at(20, 4, 50), r.at);
        r = Ramadan.of(T, null, 10, at(20, 4, 55));
        assertTrue(r.iftarNext);
        assertEquals(at(20, 19, 0), r.at);
    }

    @Test public void tomorrowsImsakNeedsTomorrowsTimes() {
        Ramadan r = Ramadan.of(T, TOMORROW, 10, at(20, 21, 0));
        assertFalse(r.iftarNext);
        assertEquals(at(21, 4, 56), r.at);
        assertEquals(0L, Ramadan.of(T, null, 10, at(20, 21, 0)).at);
    }

    @Test public void fromTheMaghribBeforeTheFirstToTheLastMaghrib() {
        long first = Hijri.next(9, 1, 0, at(1, 0, 0)), eid = Hijri.next(10, 1, 0, at(1, 0, 0));
        long h = 3_600_000L, eve = Khatma.dayAfter(first, -1), last = Khatma.dayAfter(eid, -1);
        assertFalse(Ramadan.on("auto", T, 0, eve + 18 * h));
        assertTrue(Ramadan.on("auto", T, 0, eve + 19 * h + h / 2));
        assertTrue(Ramadan.on("auto", T, 0, first + 12 * h));
        assertTrue(Ramadan.on("auto", T, 0, last + 12 * h));
        assertFalse(Ramadan.on("auto", T, 0, last + 19 * h + h / 2));
        assertTrue(Ramadan.on("on", null, 0, eve));
        assertFalse(Ramadan.on("off", T, 0, first + 12 * h));
    }
}
