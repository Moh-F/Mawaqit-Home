package com.moh.mawaqithome;

/**
 * When the launcher's own "no remote key" timer (saver → dim → black → sleep) may run. It only knows the keys pressed
 * inside the launcher, so with another app in front it must stand still: otherwise it switches the box off in the
 * middle of a film. There the device's own screensaver is in charge; it respects an app that keeps the screen on.
 */
final class IdleRule {
    private IdleRule() {}

    /**
     * @param inFront     the launcher is the app on screen
     * @param interactive the screen is on
     * @param wokeAt      when an alarm of ours woke the sleeping box (elapsed ms), 0 = the person switched it on
     * @param keysSeen    keys pressed in other apps are reported to us (TV with the Home-button service running)
     * @param lastKeyAt   the last such key (elapsed ms), 0 = none
     */
    static boolean counts(boolean inFront, boolean interactive, long wokeAt, boolean keysSeen, long lastKeyAt) {
        if (inFront || !interactive) return true;
        // Woken for the adhan, then back to the app that was open before, and no key since: nobody is watching.
        return wokeAt > 0L && keysSeen && lastKeyAt <= wokeAt;
    }
}
