package com.moh.mawaqithome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MemoryRuleTest {
    @Test public void pageGoesOnlyBehindAnotherAppOnASmallDevice() {
        assertTrue(MemoryRule.releasePage(60_000L, 1917, 453));      // Moh's Google TV stick with a player in front
        assertFalse(MemoryRule.releasePage(-1L, 1917, 100));         // in front
        assertFalse(MemoryRule.releasePage(30_000L, 1917, 100));     // only a short look at another app
        assertFalse(MemoryRule.releasePage(600_000L, 1917, 900));    // enough left
        assertFalse(MemoryRule.releasePage(600_000L, 7500, 453));    // phone
    }

    @Test public void voiceOnlyAroundTheAdhan() {
        long now = 1_800_000_000_000L;
        assertFalse(MemoryRule.voiceNeeded(now, 0L, 0L));
        assertFalse(MemoryRule.voiceNeeded(now, now + 3_600_000L, 0L));
        assertTrue(MemoryRule.voiceNeeded(now, now + 90_000L, 0L));
        assertTrue(MemoryRule.voiceNeeded(now, now + 3_600_000L, now - 60_000L));
        assertFalse(MemoryRule.voiceNeeded(now, now + 3_600_000L, now - 400_000L));
    }
}
