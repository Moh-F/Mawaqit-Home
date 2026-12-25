package com.moh.mawaqithome;

import android.content.SharedPreferences;

/**
 * Where the screen goes when an event of ours ends: one setting per event, "after_<event>" (int, one of the modes)
 * plus "after_<event>_app" (package) for {@link #APP}. Both stay on this device: installed apps differ per device.
 * An event nobody chose for yet follows the older settings (adhan_return, ret_any_app, quran_after), so an update,
 * a restored backup or a sync from an older version behaves exactly as before.
 */
final class AfterEvent {
    private AfterEvent() {}

    /** Events. IQAMA = the iqama countdown + prayer, and the adhkar read after it. */
    static final String ADHAN = "adhan", IQAMA = "iqama", QURAN = "quran", AZKAR = "azkar", SLEEP = "sleep";

    /** Modes (stored): launcher page / last app if we paused its playback / last app in any case / a chosen app. */
    static final int HOME = 0, LAST_PLAYING = 1, LAST = 2, APP = 3;

    /** What {@link #target} answers. */
    static final int TO_HOME = 0, TO_LAST = 1, TO_APP = 2;

    static String key(String event) { return "after_" + event; }

    static String appKey(String event) { return "after_" + event + "_app"; }

    /** The event of an adhkar set ("z" of a schedule item). */
    static String ofAzkar(String z) {
        return "after".equals(z) ? IQAMA : "sleep".equals(z) ? SLEEP : AZKAR;
    }

    static int mode(SharedPreferences p, String event) {
        int m = p.getInt(key(event), -1);
        return m >= HOME && m <= APP ? m
                : legacy(event, p.getBoolean("adhan_return", true), p.getBoolean("ret_any_app", false), p.getInt("quran_after", 0));
    }

    /** The mode that does what the settings before this one did. */
    static int legacy(String event, boolean adhanReturn, boolean anyApp, int quranAfter) {
        boolean back = ADHAN.equals(event) || IQAMA.equals(event) ? adhanReturn : quranAfter == 1;
        return !back ? HOME : anyApp ? LAST : LAST_PLAYING;
    }

    /**
     * @param cameFromApp another app was on screen when the event started (not the launcher, not the system home)
     * @param wasPlaying  we paused its video / sound for the event
     * @param realApp     that app is still a real one to go back to
     * @param installed   the chosen app is on this device
     * @param test        started by hand to try or listen: the launcher stays, no chosen app is opened
     */
    static int target(int mode, boolean cameFromApp, boolean wasPlaying, boolean realApp, boolean installed, boolean test) {
        switch (mode) {
            case LAST_PLAYING:
                return cameFromApp && wasPlaying ? TO_LAST : TO_HOME;
            case LAST:
                return cameFromApp && (wasPlaying || realApp) ? TO_LAST : TO_HOME;
            case APP:
                return installed && !test ? TO_APP : TO_HOME;
            default:
                return TO_HOME;
        }
    }
}
