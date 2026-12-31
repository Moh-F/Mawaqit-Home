package com.moh.mawaqithome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RefreshRuleTest {
    private static final long MIN = 60_000L;

    @Test public void refreshesAfterALongAbsence() {
        assertTrue(RefreshRule.afterAway(120 * MIN, 120 * MIN, false, true));
        assertFalse(RefreshRule.afterAway(10 * MIN, 120 * MIN, false, true));
    }

    @Test public void notWhenThePageIsNew() {
        assertFalse(RefreshRule.afterAway(120 * MIN, 5 * MIN, false, true));
    }

    @Test public void notAroundAnAdhanOrWhenSwitchedOff() {
        assertFalse(RefreshRule.afterAway(120 * MIN, 120 * MIN, true, true));
        assertFalse(RefreshRule.afterAway(120 * MIN, 120 * MIN, false, false));
    }
}
