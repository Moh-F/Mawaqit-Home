package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WideLayoutTest {

    /** Width, height above the strip: TV 720p/1080p/4K, phones on their side, small and large tablets, a 21:9 wall screen. */
    private static final int[][] SCREENS = {{1280, 580}, {1920, 890}, {3840, 1780}, {2340, 810}, {1280, 520}, {960, 440},
            {1280, 690}, {2560, 1390}, {1024, 640}, {2560, 960}, {3440, 1300}, {1100, 990}};

    private static WideLayout at(int[] sc, int pills, boolean left, boolean right) {
        return new WideLayout(sc[0], sc[1], Math.round(Math.min(sc[0] * 0.0175f, sc[1] * 0.035f)), pills, left, right);
    }

    @Test public void nothingOverlapsAndNothingLeavesTheScreen() {
        for (int[] sc : SCREENS) for (int pills : new int[]{0, sc[1] / 16}) {
            WideLayout g = at(sc, pills, true, true);
            // columns: side | middle | side
            assertTrue(g.leftL >= g.margin);
            assertTrue(g.leftL + g.sideW < g.midL);
            assertTrue(g.midL + g.midW < g.rightL);
            assertTrue(g.rightL + g.sideW <= sc[0] - g.margin + 1);
            // side columns: card, sunrise / Jumua, prayers
            assertTrue(g.top + g.cardH < g.factT);
            assertTrue(g.factT + g.factH < g.prayT);
            // middle: line of pills, name, clock, next prayer, prayers
            assertTrue(g.top + g.pillsH <= g.headT);
            assertTrue(g.headT + g.headH < g.clockT);
            assertTrue(g.clockT + g.clockH + g.nextH < g.prayT);
            assertTrue(g.prayT + g.prayH < sc[1]);
        }
    }

    @Test public void everyPartKeepsAReadableShare() {
        for (int[] sc : SCREENS) {
            WideLayout g = at(sc, sc[1] / 16, true, true);
            assertTrue(g.prayH >= sc[1] * 0.33f);
            assertTrue(g.clockH >= sc[1] * 0.2f);
            assertTrue(g.headH >= sc[1] * 0.08f);
            assertTrue(g.cardH >= sc[1] * 0.35f);
            assertTrue(g.midW > 2 * g.sideW);
        }
    }

    @Test public void sidesAreMirrored() {
        for (int[] sc : SCREENS) {
            WideLayout g = at(sc, 40, true, true);
            assertEquals(g.midL - (g.leftL + g.sideW), g.rightL - (g.midL + g.midW), 2);
            assertEquals(g.leftL, sc[0] - g.rightL - g.sideW, 1);
        }
    }

    @Test public void aHiddenCardChangesThePage() {
        WideLayout both = at(SCREENS[1], 48, true, true), none = at(SCREENS[1], 48, false, false);
        assertFalse(both.signature().equals(none.signature()));
        assertFalse(both.css().equals(none.css()));
    }

    @Test public void cssIsUsableInsideTheInjectedStyle() {
        for (int[] sc : SCREENS) {
            String css = at(sc, 40, true, false).css();
            assertFalse(css.contains("NaN"));
            assertFalse(css.contains(":-"));                       // no negative size or place
            assertFalse(css.contains("\n"));
            assertEquals(css.replaceAll("[^{]", "").length(), css.replaceAll("[^}]", "").length());
        }
    }
}
