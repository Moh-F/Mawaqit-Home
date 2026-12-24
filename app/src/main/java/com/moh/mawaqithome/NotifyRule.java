package com.moh.mawaqithome;

/**
 * Which form a notification takes, so that one event is never announced twice.
 * The launcher itself already shows the circle before a prayer, the adhan screen and the reading notice.
 */
final class NotifyRule {
    private NotifyRule() {}

    /** Not at all / system notification / the same without sound and pop-up / our own banner over the other app. */
    static final int NONE = 0, SYSTEM = 1, QUIET = 2, BANNER = 3;

    /**
     * @param tv          a TV or TV box (never woken for a notification)
     * @param interactive the screen is on
     * @param inFront     the launcher is the app on screen
     * @param circle      the circle before the prayer already shows over the other app
     * @param overlay     the app may draw over other apps
     */
    static int form(boolean tv, boolean interactive, boolean inFront, boolean circle, boolean overlay) {
        if (!interactive) return tv ? NONE : SYSTEM;
        if (inFront) return NONE;
        if (tv) return circle ? NONE : overlay ? BANNER : SYSTEM;   // Google TV drops notifications of normal apps, Fire TV shows them
        return circle ? QUIET : SYSTEM;
    }

    static final long LATE_MS = 5 * 60_000L;

    /** The "before" notification of a prayer at 'target' is due now (and was not given yet). */
    static boolean beforeDue(long now, long target, long lead, long done) {
        return done != target && now >= target - lead && now < target;
    }

    /** The "it is time" notification is due now; an alarm that comes much too late says nothing. */
    static boolean atDue(long now, long target, long done) {
        return done != target && now >= target && now <= target + LATE_MS;
    }

    /** The next moment to wake up for one prayer, or Long.MAX_VALUE. */
    static long next(long now, long target, long lead, boolean before, boolean at) {
        if (before && target - lead > now) return target - lead;
        if ((before || at) && target > now) return target;          // also takes the "before" one away
        return Long.MAX_VALUE;
    }

    /** Whole minutes left, rounded up. */
    static int minutes(long rem) {
        return (int) Math.max(1L, (rem + 59_999L) / 60_000L);
    }
}
