package com.moh.mawaqithome;

/**
 * TV sticks have about 2 GB of memory. The launcher stays alive behind other apps (it must raise the adhan), so there it
 * gives back what it does not need: otherwise Android closes apps one after the other, this one included.
 */
final class MemoryRule {
    private MemoryRule() {}

    static final long AWAY_MS = 60_000L;

    /**
     * Whether the mosque page may be unloaded; it is loaded again when the launcher comes back to the front.
     * The adhan does not need it: its times are stored, and are refreshed by downloading the page.
     *
     * @param awayMs how long another app has been in front, negative = the launcher is in front
     */
    static boolean releasePage(long awayMs, long totalMb, long freeMb) {
        return awayMs >= AWAY_MS && totalMb < 3000 && freeMb < totalMb * 35 / 100;
    }

    /** The voice of the device takes memory of its own (130 MB on Google TV): only around an adhan, or just used. */
    static boolean voiceNeeded(long now, long nextAdhan, long lastUse) {
        long wait = nextAdhan - now;
        return (nextAdhan > 0 && wait <= 120_000L && wait > -120_000L) || (lastUse > 0 && now - lastUse < 300_000L);
    }
}
