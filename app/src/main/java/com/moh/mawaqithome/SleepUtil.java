package com.moh.mawaqithome;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;

import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Puts the box (and over HDMI-CEC the TV) to sleep, by the best route this platform allows:
 * device admin → self-ADB "sleep" key (Google TV / Android TV) → an Alexa "Mawaqit Sleep" routine (Fire TV).
 */
final class SleepUtil {
    private SleepUtil() {}

    static String route(Context c) {
        if (admin(c)) return "admin";
        if (!AdbShell.blocked(c)) return "adb";
        if (alexaUrl(c).startsWith("http")) return "alexa";
        return "none";
    }

    static boolean admin(Context c) {
        try {
            DevicePolicyManager d = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
            return d != null && d.isAdminActive(new ComponentName(c, AdminReceiver.class));
        } catch (Exception e) {
            return false;
        }
    }

    private static String alexaUrl(Context c) {
        return WakeScheduler.prefs(c).getString("alexa_sleep_url", "");
    }

    private static void alexa(Context c) {
        final String url = alexaUrl(c);
        new Thread(() -> {
            try {
                HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
                h.setConnectTimeout(8000);
                h.setReadTimeout(10000);
                AppLog.info("SLEEP", "Alexa sleep routine -> HTTP " + h.getResponseCode());
                h.disconnect();
            } catch (Exception e) {
                AppLog.error("SLEEP", "Alexa sleep failed", e);
            }
        }).start();
    }

    /** Returns false when no route exists (the caller then keeps a black screen). */
    static boolean sleep(final Context c, String why) {
        if (WakeScheduler.scheduleNext(c) == 0L) {
            AppLog.info("SLEEP", "skipped (" + why + "): prayer times unknown, so no wake-up alarm");
            return false;
        }
        String r = route(c);
        AppLog.info("SLEEP", "going to sleep (" + why + ") via " + r);
        switch (r) {
            case "admin":
                try {
                    ((DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE)).lockNow();
                    return true;
                } catch (Exception e) {
                    AppLog.error("SLEEP", "lockNow failed", e);
                    return false;
                }
            case "adb":
                AdbShell.run(c, "input keyevent 223", (ok, out) -> {
                    if (ok) return;
                    AppLog.info("SLEEP", "adb failed: " + out);
                    if (alexaUrl(c).startsWith("http")) alexa(c);          // e.g. the bridge's helper is off
                });
                return true;
            case "alexa":
                alexa(c);
                return true;
            default:
                AppLog.info("SLEEP", "no route to sleep on this device; staying black");
                return false;
        }
    }
}
