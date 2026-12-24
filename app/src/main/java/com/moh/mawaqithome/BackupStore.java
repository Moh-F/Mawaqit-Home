// Copyright (c) 2026 Moh-F. All rights reserved. Proprietary source-available license, see LICENSE.
package com.moh.mawaqithome;

import android.Manifest;
import android.annotation.TargetApi;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Where the backups live: the public folder Download/MohApps, which stays when the app is uninstalled.
 * Android 10+: MediaStore, no permission; a newly installed app does not see the files of its earlier installation there,
 * they come back through the file picker or the phone page. Older Android (and apps with the old storage rules): plain
 * files, needs the storage permission, and everything is found again after a new installation.
 *
 * Shared file: change it in App-Template, then run scripts/sync-backup.py.
 */
public final class BackupStore {
    private BackupStore() {}

    public static final String FOLDER = "MohApps";
    /** One file per day; older ones of the same app are removed. */
    private static final int KEEP = 7;

    public static final class Entry {
        public final String name;
        final Uri uri;
        final File file;

        Entry(String name, Uri uri, File file) {
            this.name = name;
            this.uri = uri;
            this.file = file;
        }
    }

    private static boolean media() {
        return Build.VERSION.SDK_INT >= 29 && !legacy();
    }

    @TargetApi(29)
    private static boolean legacy() {
        return Environment.isExternalStorageLegacy();
    }

    /** True while {@link Manifest.permission#WRITE_EXTERNAL_STORAGE} must be asked for first. */
    public static boolean needsPermission(Context ctx) {
        return !media() && Build.VERSION.SDK_INT >= 23
                && ctx.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED;
    }

    private static File dir() {
        return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER);
    }

    public static String fileName(String app, long at) {
        return app + "-backup-" + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(at)) + ".json";
    }

    /** Writes the backup of this day (replaces an earlier one of the same day). Returns the place to show to the user. */
    public static String save(Context ctx, String app, long at, String text) throws IOException {
        String name = fileName(app, at);
        byte[] data = text.getBytes("UTF-8");
        if (media()) saveMedia(ctx, name, data);
        else saveFile(name, data);
        List<Entry> all = list(ctx, app);
        for (int i = KEEP; i < all.size(); i++) delete(ctx, all.get(i));
        return Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER + "/" + name;
    }

    private static void saveFile(String name, byte[] data) throws IOException {
        File d = dir();
        if (!d.isDirectory() && !d.mkdirs()) throw new IOException("cannot create " + d);
        // a full disk or a power cut must not destroy the backup that is already there
        File tmp = new File(d, name + ".tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) {
            o.write(data);
            o.getFD().sync();
        }
        if (!tmp.renameTo(new File(d, name))) {
            tmp.delete();
            throw new IOException("cannot write " + name);
        }
    }

    @TargetApi(29)
    private static void saveMedia(Context ctx, String name, byte[] data) throws IOException {
        ContentResolver cr = ctx.getContentResolver();
        List<Entry> old = new ArrayList<>();
        for (Entry e : listMedia(ctx, "")) if (e.name.equals(name)) old.add(e);
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER);
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri u = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (u == null) throw new IOException("no storage");
        try {
            try (OutputStream o = cr.openOutputStream(u)) {
                if (o == null) throw new IOException("no storage");
                o.write(data);
            }
            for (Entry e : old) delete(ctx, e);
            v = new ContentValues();
            v.put(MediaStore.MediaColumns.IS_PENDING, 0);
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            cr.update(u, v, null, null);
        } catch (IOException | RuntimeException e) {
            cr.delete(u, null, null);
            throw e;
        }
    }

    /** The backups of [app] this installation can read, newest first. */
    public static List<Entry> list(Context ctx, String app) {
        List<Entry> out = new ArrayList<>();
        if (media()) {
            out = listMedia(ctx, app + "-backup-");
        } else if (!needsPermission(ctx)) {
            File[] fs = dir().listFiles();
            if (fs != null) for (File f : fs)
                if (f.getName().startsWith(app + "-backup-") && f.getName().endsWith(".json")) out.add(new Entry(f.getName(), null, f));
        }
        // the date is part of the name
        Collections.sort(out, (a, b) -> b.name.compareTo(a.name));
        return out;
    }

    @TargetApi(29)
    private static List<Entry> listMedia(Context ctx, String prefix) {
        List<Entry> out = new ArrayList<>();
        String[] cols = {MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME};
        try (Cursor c = ctx.getContentResolver().query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cols,
                MediaStore.MediaColumns.RELATIVE_PATH + "=?", new String[]{Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER + "/"}, null)) {
            while (c != null && c.moveToNext()) {
                String n = c.getString(1);
                if (n != null && n.startsWith(prefix))
                    out.add(new Entry(n, ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0)), null));
            }
        }
        return out;
    }

    private static void delete(Context ctx, Entry e) {
        try {
            boolean gone = e.file != null ? e.file.delete() : ctx.getContentResolver().delete(e.uri, null, null) > 0;
            if (!gone) Log.w("BackupStore", "not removed: " + e.name);
        } catch (RuntimeException x) {
            // a file of another installation: not ours to remove
            Log.w("BackupStore", "not removed: " + e.name, x);
        }
    }

    public static String read(Context ctx, Entry e) throws IOException {
        if (e.file == null) return read(ctx, e.uri);
        try (InputStream in = new FileInputStream(e.file)) {
            return text(in);
        }
    }

    /** A file chosen in the system file picker. */
    public static String read(Context ctx, Uri uri) throws IOException {
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("cannot open");
            return text(in);
        }
    }

    private static String text(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[16_384];
        int n;
        while ((n = in.read(buf)) > 0) {
            b.write(buf, 0, n);
            if (b.size() > BackupFile.MAX_BYTES) throw new IOException("too large");
        }
        return b.toString("UTF-8");
    }
}
