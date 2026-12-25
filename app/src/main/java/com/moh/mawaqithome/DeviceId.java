package com.moh.mawaqithome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaDrm;
import android.os.Build;
import android.provider.Settings;

import java.security.MessageDigest;
import java.util.UUID;

/**
 * Who this device is for the shared dashboard. The dashboard gives every device one permanent code (MH-XXXX-XXXX), shown
 * in the status panel. So that the code is the same after the app was removed and installed again, the app also sends
 * two fingerprints: SHA-256 of the Widevine device id (stays after a reinstall, mostly also after a factory reset) and
 * of ANDROID_ID. Salted per app: they cannot be turned back into the ids nor compared with another app. This has nothing
 * to do with licences; the app is free.
 *
 * Kept in a file of its own: the settings are copied to other devices (backup, profiles) and cleared by "reset", and the
 * identity must neither travel nor get lost with them.
 */
final class DeviceId {
    private static final String FILE = "mh_device", ID = "id", CODE = "code", OLD = "stats_id";
    private static final String SALT = "mawaqit-home-lic-v1:";
    private static final UUID WIDEVINE = UUID.fromString("edef8ba9-79d6-4ace-a3c8-27dcd51d21ed");

    /** {first, second fingerprint}, null where the device has none; read once */
    private static String[] prints;

    private DeviceId() { }

    private static SharedPreferences file(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** The random id of this installation; the one from before this class is taken over. */
    static synchronized String id(Context ctx) {
        SharedPreferences f = file(ctx);
        String id = f.getString(ID, "");
        if (id.isEmpty()) {
            id = WakeScheduler.prefs(ctx).getString(OLD, "");
            if (id.isEmpty()) id = UUID.randomUUID().toString().replace("-", "");
            f.edit().putString(ID, id).apply();
        }
        return id;
    }

    /** The dashboard says this id came from another device with a backup: make an own one. */
    static synchronized void renew(Context ctx) {
        file(ctx).edit().putString(ID, UUID.randomUUID().toString().replace("-", "")).remove(CODE).apply();
    }

    /** The permanent code, or "" before the first contact with the dashboard. */
    static String code(Context ctx) {
        return file(ctx).getString(CODE, "");
    }

    static void saveCode(Context ctx, String code) {
        if (validCode(code) && !code.equals(code(ctx))) file(ctx).edit().putString(CODE, code).apply();
    }

    static boolean validCode(String code) {
        return code != null && code.matches("[A-Z]{1,4}-[0-9A-Z]{4}-[0-9A-Z]{4}");
    }

    static synchronized String[] fingerprints(Context ctx) {
        if (prints == null) prints = choose(widevine(), androidId(ctx));
        return prints;
    }

    /** Pure rule: the hardware id first, the id of the installation of Android second. */
    static String[] choose(String wv, String aid) {
        String a = aid == null ? null : hash("aid:" + aid);
        return wv == null ? new String[]{a, null} : new String[]{hash("wv:" + wv), a};
    }

    static String hash(String s) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest((SALT + s).getBytes("UTF-8")));
        } catch (Exception e) {
            return null;
        }
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format(java.util.Locale.US, "%02x", x));
        return s.toString();
    }

    @SuppressWarnings("deprecation")
    private static String widevine() {
        MediaDrm drm = null;
        try {
            drm = new MediaDrm(WIDEVINE);
            byte[] b = drm.getPropertyByteArray(MediaDrm.PROPERTY_DEVICE_UNIQUE_ID);
            return b == null || b.length == 0 ? null : hex(b);
        } catch (Throwable e) {                      // no Widevine, or its service is down
            return null;
        } finally {
            try {
                if (drm != null) {
                    if (Build.VERSION.SDK_INT >= 28) drm.close(); else drm.release();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    @SuppressLint("HardwareIds")
    private static String androidId(Context ctx) {
        try {
            String s = Settings.Secure.getString(ctx.getContentResolver(), Settings.Secure.ANDROID_ID);
            return s == null || s.trim().isEmpty() || "9774d56d682e549c".equals(s) ? null : s;   // an id many old ROMs share
        } catch (Throwable e) {
            return null;
        }
    }
}
