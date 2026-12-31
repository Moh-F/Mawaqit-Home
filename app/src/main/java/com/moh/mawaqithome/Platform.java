package com.moh.mawaqithome;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

/**
 * Which kind of device the launcher runs on. Some things only work on one platform (self-ADB / HDMI-CEC on Google TV,
 * Alexa on Fire TV, ringer modes on phones…), so defaults and menus follow the platform.
 */
final class Platform {
    private Platform() {}

    static final int PHONE = 0, FIRE_TV = 1, GOOGLE_TV = 2, ANDROID_TV = 3;
    private static int cached = -1;

    static synchronized int get(Context c) {
        if (cached >= 0) return cached;
        PackageManager pm = c.getPackageManager();
        boolean fire = pm.hasSystemFeature("amazon.hardware.fire_tv") || "Amazon".equalsIgnoreCase(Build.MANUFACTURER);
        int ui = c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_TYPE_MASK;
        boolean tv = fire || pm.hasSystemFeature("android.software.leanback")
                || ui == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION;
        if (fire) cached = FIRE_TV;
        else if (tv) cached = installed(pm, "com.google.android.apps.tv.launcherx") ? GOOGLE_TV : ANDROID_TV;
        else cached = PHONE;
        return cached;
    }

    static boolean isTv(Context c) {
        return get(c) != PHONE;
    }

    static String name(Context c) {
        switch (get(c)) {
            case FIRE_TV: return "Fire TV";
            case GOOGLE_TV: return "Google TV";
            case ANDROID_TV: return "Android TV";
            default: return I18n.t("جوال / تابلت");
        }
    }

    /** HDMI-CEC from the device itself needs a TV box with working self-ADB (Fire OS refuses it). */
    static boolean canCec(Context c) {
        return isTv(c) && get(c) != FIRE_TV && !AdbShell.blocked(c);
    }

    /** How this device wakes the TV and takes the input before a prayer: 0 none, 1 HDMI-CEC, 2 Alexa, 3 both. */
    static int tvMode(Context c) {
        int def = get(c) == FIRE_TV ? 2 : isTv(c) ? 1 : 0;
        return WakeScheduler.prefs(c).getInt("tv_mode", def);
    }

    private static boolean installed(PackageManager pm, String pkg) {
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
