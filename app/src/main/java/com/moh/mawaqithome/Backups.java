package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.List;

/**
 * The encrypted backup of this app: the backup code of the device, saving and opening. The file format and the storage
 * (BackupFile, BackupStore) are shared by all of Moh's apps, see docs/BACKUP-SYSTEM.md in App-Template.
 * The code has its own preferences file, so it can reach neither a backup nor the settings sync.
 */
final class Backups {
    static final String APP = "mawaqit-home";

    private Backups() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("backup", Context.MODE_PRIVATE);
    }

    /** "" until the user creates or enters one. */
    static String code(Context c) {
        return prefs(c).getString("code", "");
    }

    static boolean useCode(Context c, String typed) {
        String ok = BackupFile.parseCode(typed);
        if (ok == null) return false;
        prefs(c).edit().putString("code", ok).apply();
        return true;
    }

    static String text(Context c, JSONObject settings) throws Exception {
        return BackupFile.seal(APP, Updater.currentName(c), System.currentTimeMillis(),
                new JSONObject().put("settings", settings), code(c));
    }

    /** Returns the place of the file. */
    static String save(Context c, JSONObject settings) throws Exception {
        return BackupStore.save(c, APP, System.currentTimeMillis(), text(c, settings));
    }

    /** Whether [text] is an encrypted backup that belongs to another app. */
    static boolean otherApp(String text) throws BackupFile.BadFile {
        return !BackupFile.peek(text).app.equals(APP);
    }

    static JSONObject open(String text, String code) throws BackupFile.BadFile, BackupFile.BadCode {
        JSONObject o = BackupFile.open(text, code).optJSONObject("settings");
        if (o == null) throw new BackupFile.BadFile("no settings");
        return o;
    }

    static List<BackupStore.Entry> list(Context c) {
        return BackupStore.list(c, APP);
    }
}
