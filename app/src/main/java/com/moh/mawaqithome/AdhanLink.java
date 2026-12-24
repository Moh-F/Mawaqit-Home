package com.moh.mawaqithome;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.SystemClock;

/**
 * Tells the owner's other apps on this device (FA IPTV) that an adhan is on, so that they pause and go on afterwards.
 * Read-only and local: they ask here, nothing is sent to them, so no other app can fake an adhan. They check that this
 * package and its signing certificate are the real ones.
 *
 * <p>The answer is one row: {@code active} (0/1) and {@code left_ms}, the longest it can still take. A reader stops
 * waiting when that time is over, whatever happens to this app; changes are announced with a content notification.
 */
public class AdhanLink extends ContentProvider {
    static final Uri STATE = Uri.parse("content://com.moh.mawaqithome.adhan/state");
    /** Room for the launcher to open and start the sound; {@link #hold} makes it longer once it plays. */
    static final long OPEN_MS = 30_000L;
    /** The launcher ends every adhan after 10 minutes at the latest. */
    static final long ADHAN_MS = 11 * 60_000L;

    /** Elapsed time until which others stay paused, 0 = no adhan. Lives and dies with the process, like the sound. */
    private static volatile long until;

    /** An adhan (or the iqama after it) is on for at most this long from now. */
    static void hold(Context ctx, long ms, String why) {
        until = SystemClock.elapsedRealtime() + ms;
        AppLog.info("LINK", why + ": other apps pause, at most " + ms / 1000 + " s");
        changed(ctx);
    }

    static void end(Context ctx, String why) {
        if (until == 0L) return;
        until = 0L;
        AppLog.info("LINK", why + ": other apps may go on");
        changed(ctx);
    }

    static boolean active() {
        return left(until, SystemClock.elapsedRealtime()) > 0L;
    }

    static long left(long until, long now) {
        return Math.max(0L, until - now);
    }

    private static void changed(Context ctx) {
        try {
            ctx.getContentResolver().notifyChange(STATE, null);
        } catch (Exception e) {
            AppLog.error("LINK", "notify failed", e);
        }
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        long left = left(until, SystemClock.elapsedRealtime());
        MatrixCursor c = new MatrixCursor(new String[]{"active", "left_ms"}, 1);
        c.addRow(new Object[]{left > 0L ? 1 : 0, left});
        return c;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }
}
