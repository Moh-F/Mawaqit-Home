package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NotifyRuleTest {
    private static final long MIN = 60_000L, T = 1_000 * MIN, LEAD = 10 * MIN;

    @Test public void launcherOnScreenSaysItItself() {
        assertEquals(NotifyRule.NONE, NotifyRule.form(false, true, true, false, true));
        assertEquals(NotifyRule.NONE, NotifyRule.form(true, true, true, false, false));
    }

    @Test public void phone() {
        assertEquals(NotifyRule.SYSTEM, NotifyRule.form(false, false, false, true, true));    // locked: the circle cannot be seen
        assertEquals(NotifyRule.SYSTEM, NotifyRule.form(false, true, false, false, true));
        assertEquals(NotifyRule.QUIET, NotifyRule.form(false, true, false, true, true));      // the circle is there already
    }

    @Test public void tvIsNeverWokenAndNeverTwice() {
        assertEquals(NotifyRule.NONE, NotifyRule.form(true, false, false, false, true));
        assertEquals(NotifyRule.NONE, NotifyRule.form(true, true, false, true, true));
        assertEquals(NotifyRule.BANNER, NotifyRule.form(true, true, false, false, true));
        assertEquals(NotifyRule.SYSTEM, NotifyRule.form(true, true, false, false, false));    // Fire TV without the permission
    }

    @Test public void eachOneOnceAndNeverMuchTooLate() {
        assertFalse(NotifyRule.beforeDue(T - LEAD - 1, T, LEAD, 0L));
        assertTrue(NotifyRule.beforeDue(T - LEAD, T, LEAD, 0L));
        assertFalse(NotifyRule.beforeDue(T - LEAD, T, LEAD, T));
        assertFalse(NotifyRule.beforeDue(T, T, LEAD, 0L));
        assertTrue(NotifyRule.atDue(T, T, 0L));
        assertFalse(NotifyRule.atDue(T, T, T));
        assertFalse(NotifyRule.atDue(T + 6 * MIN, T, 0L));
    }

    @Test public void nextAlarm() {
        assertEquals(T - LEAD, NotifyRule.next(T - 60 * MIN, T, LEAD, true, true));
        assertEquals(T, NotifyRule.next(T - LEAD, T, LEAD, true, true));
        assertEquals(T, NotifyRule.next(T - 60 * MIN, T, LEAD, false, true));
        assertEquals(Long.MAX_VALUE, NotifyRule.next(T - 60 * MIN, T, LEAD, false, false));
        assertEquals(Long.MAX_VALUE, NotifyRule.next(T, T, LEAD, true, true));
    }

    @Test public void minutesRoundUp() {
        assertEquals(10, NotifyRule.minutes(LEAD));
        assertEquals(10, NotifyRule.minutes(LEAD - 400L));
        assertEquals(1, NotifyRule.minutes(5_000L));
    }
}
