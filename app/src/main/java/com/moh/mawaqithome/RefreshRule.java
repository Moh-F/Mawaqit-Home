package com.moh.mawaqithome;

/** When the page behind the launcher is loaded again without being asked. Pure, see RefreshRuleTest. */
final class RefreshRule {
    static final long AWAY_MS = 30 * 60_000L;

    private RefreshRule() { }

    /**
     * @param away how long another app was in front
     * @param age  how old the loaded page is (it may have been reloaded meanwhile)
     * @param near an adhan, iqama or reading is on or close
     */
    static boolean afterAway(long away, long age, boolean near, boolean on) {
        return on && !near && away >= AWAY_MS && age >= AWAY_MS;
    }
}
