package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PortraitLayoutTest {

    private static PortraitLayout s24(boolean moon, boolean cards) {
        return new PortraitLayout(1080, 2245, 3f, 2245 - 273, true, moon, cards, 25, 100);
    }

    @Test public void partsFollowEachOtherAndEndAboveTheStrip() {
        int[][] screens = {{1080, 2245, 30}, {720, 1280, 20}, {1600, 2560, 20}, {1440, 3120, 40}};
        for (int[] sc : screens) for (int cards = 0; cards < 2; cards++) {
            float d = sc[2] / 10f;
            int bottom = sc[1] - Math.round(91 * d);
            PortraitLayout g = new PortraitLayout(sc[0], sc[1], d, bottom, true, true, cards == 1, 45, 100);
            assertTrue(g.headT + g.headH <= g.clockT);
            assertTrue(g.clockT + g.clockH <= g.trioT);
            assertTrue(g.trioT + g.trioH <= g.prayT);
            assertTrue(g.prayT + g.prayH <= g.bandT);
            assertTrue(g.bandT + g.bandH <= bottom + g.gap);
            assertTrue(g.moonL + g.moonW + g.gap + g.sideW <= sc[0] - g.margin + 2);
        }
    }

    @Test public void prayersGetTheRoomOfHiddenCards() {
        assertTrue(s24(true, false).prayH > s24(true, true).prayH);
        assertEquals(0, s24(true, false).bandH);
        assertFalse(s24(true, true).signature().equals(s24(true, false).signature()));
        assertTrue(s24(false, true).sideW > s24(true, true).sideW);
    }

    @Test public void cardsShrinkTogetherToFit() {
        float[] s = PortraitLayout.fit(new int[]{500, 300}, new int[]{400, 800}, 600, 400, 20, 1.4f);
        assertTrue(500 * s[0] + 300 * s[1] + 20 <= 601f);
        assertTrue(800 * s[1] <= 400.5f);
        s = PortraitLayout.fit(new int[]{100}, new int[]{100}, 1000, 1000, 20, 1.4f);
        assertEquals(1.4f, s[0], 0.001f);
        assertEquals(0, PortraitLayout.fit(new int[0], new int[0], 100, 100, 20, 1f).length);
    }

    @Test public void cssIsUsableInsideTheInjectedStyle() {
        String css = s24(true, true).css();
        assertFalse(css.contains("NaN"));
        assertFalse(css.contains(","  + "vw"));
        assertEquals(css.replaceAll("[^{]", "").length(), css.replaceAll("[^}]", "").length());
    }
}
