package com.moh.mawaqithome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class IdleRuleTest {
    @Test public void runsWhileTheLauncherIsOnScreen() {
        assertTrue(IdleRule.counts(true, true, 0L, true, 0L));
        assertTrue(IdleRule.counts(true, true, 0L, false, 0L));
    }

    @Test public void standsStillWhileAnotherAppIsInFront() {
        assertFalse(IdleRule.counts(false, true, 0L, true, 5_000L));
        assertFalse(IdleRule.counts(false, true, 0L, true, 0L));       // no key for hours: a film is still a film
        assertFalse(IdleRule.counts(false, true, 0L, false, 0L));
    }

    @Test public void screenOffDisturbsNobody() {
        assertTrue(IdleRule.counts(false, false, 0L, false, 0L));
    }

    @Test public void boxWokenForTheAdhanGoesBackToSleepUnlessSomeoneTakesTheRemote() {
        assertTrue(IdleRule.counts(false, true, 9_000L, true, 5_000L));
        assertFalse(IdleRule.counts(false, true, 9_000L, true, 9_500L));
        assertFalse(IdleRule.counts(false, true, 9_000L, false, 0L));  // keys unknown: never risk a running film
    }
}
