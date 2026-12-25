package com.moh.mawaqithome;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Gets the adhan ready ahead of its time, silently, the way an alarm clock does.
 * <ol>
 *   <li>One minute before the adhan an alarm wakes the CPU (never the screen) and loads the sound into a player.</li>
 *   <li>The player answers "ready"; if it does not by 10 s before the adhan, the built-in adhan is loaded instead.</li>
 *   <li>On the second of the prayer the ready player only has to start. It starts from here, so a screen that is still
 *       opening cannot delay it; the launcher takes the player over ({@link #take}) as soon as it is up.</li>
 * </ol>
 * Everything here runs on the main thread (alarm receivers, the launcher, player callbacks).
 */
final class AdhanPrep {
    static final long LEAD_MS = 60_000L;
    private static final long CHECK_MS = 10_000L, VOLUME_MS = 1_500L;
    /** "The last self-check said…" for the settings (mq_ keys are never synced). */
    static final String STATUS_KEY = "mq_ready";

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static AdhanPrep cur;
    /** The launcher is already playing an adhan: never start a second one over it. */
    static boolean launcherPlaying;

    private final Context app;
    private final int idx;
    private final long target;
    private final boolean test;
    private MediaPlayer mp;
    private boolean ready, builtIn, allowed, fireWhenReady;
    private long startedAt;
    private PowerManager.WakeLock cpu;

    private AdhanPrep(Context ctx, int idx, long target, boolean test) {
        this.app = ctx.getApplicationContext();
        this.idx = idx;
        this.target = target;
        this.test = test;
    }

    // ------------------------------------------------------------------ alarms

    /**
     * An alarm of the "alarm clock" kind: the one type Android never delays. Doze holds the others back (up to ~9 min
     * between two alarms of one app), and the 5-minutes-before alarm comes right before the adhan's own.
     */
    static void alarmClock(Context ctx, long at, PendingIntent pi) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        try {
            PendingIntent show = PendingIntent.getActivity(ctx, 23, new Intent(ctx, MainActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT);
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
        } catch (Exception e) {
            AppLog.error("ADHAN", "alarm clock refused, using an exact alarm", e);
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private static PendingIntent prepIntent(Context ctx, int idx, long target, boolean test) {
        Intent i = new Intent(ctx, Receiver.class).putExtra("idx", idx).putExtra("target", target).putExtra("test", test);
        return PendingIntent.getBroadcast(ctx, 11, i, PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Sets both alarms of one adhan: "get ready" a minute before, and the adhan itself (leadMs before its second). */
    static void setAlarms(Context ctx, int idx, long target, boolean test) {
        long now = System.currentTimeMillis();
        Intent i = new Intent(ctx, AdhanReceiver.class).putExtra("idx", idx).putExtra("target", target).putExtra("test", test);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 8, i, PendingIntent.FLAG_UPDATE_CURRENT);
        alarmClock(ctx, Math.max(now + 200L, target - WakeScheduler.leadMs(WakeScheduler.prefs(ctx))), pi);
        alarmClock(ctx, Math.max(now + 100L, target - LEAD_MS), prepIntent(ctx, idx, target, test));
    }

    static void cancelAlarms(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        PendingIntent a = PendingIntent.getBroadcast(ctx, 8, new Intent(ctx, AdhanReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent b = prepIntent(ctx, -1, 0L, false);
        am.cancel(a);
        am.cancel(b);
        a.cancel();
        b.cancel();
    }

    /** The silent "get ready" alarm. */
    public static class Receiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            AppLog.init(ctx);
            int idx = intent.getIntExtra("idx", -1);
            long target = intent.getLongExtra("target", 0L);
            if (idx < 0 || target < System.currentTimeMillis()) return;
            if (!intent.getBooleanExtra("test", false)
                    && !WakeScheduler.isPrayerTime(WakeScheduler.prefs(ctx), idx, target)) return;   // the mosque was changed
            KeepAlive.sync(ctx);                                       // the process stays until the adhan
            arm(ctx, idx, target, intent.getBooleanExtra("test", false));
        }
    }

    // ------------------------------------------------------------------ getting ready

    private static AdhanPrep arm(Context ctx, int idx, long target, boolean test) {
        if (cur != null && cur.idx == idx && cur.target == target && cur.test == test) return cur;
        cancel();
        cur = new AdhanPrep(ctx, idx, target, test);
        cur.begin();
        return cur;
    }

    /** The adhan alarm itself fired and this device will call it: the sound may start on its second. */
    static void allow(Context ctx, int idx, long target, boolean test) {
        arm(ctx, idx, target, test).allowed = true;
    }

    /** Drops whatever is prepared (or started here and not taken over). */
    static void cancel() {
        AdhanPrep p = cur;
        if (p == null) return;
        cur = null;
        p.release();
    }

    /**
     * The player for this adhan, for the launcher to go on with: ready, or already sounding since {@link #startedAt()}.
     * Null when there is none (the launcher then loads the sound itself).
     */
    static AdhanPrep take(int idx, boolean test) {
        AdhanPrep p = cur;
        if (p == null || !p.allowed || !p.ready || p.idx != idx || p.test != test) {
            cancel();
            return null;
        }
        cur = null;
        H.removeCallbacksAndMessages(null);
        p.unlock();
        return p;
    }

    MediaPlayer player() {
        return mp;
    }

    /** When the sound started, 0 = not yet. */
    long startedAt() {
        return startedAt;
    }

    private void begin() {
        long left = target - System.currentTimeMillis();
        try {
            PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
            cpu = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mawaqithome:adhanprep");
            cpu.setReferenceCounted(false);
            cpu.acquire(Math.max(0L, left) + 60_000L);
        } catch (Exception e) {
            AppLog.error("READY", "wake lock failed", e);
        }
        AppLog.info("READY", "getting ready for " + name() + ", " + left + " ms before the adhan");
        String u = soundFor(app, idx);
        load(u != null ? u : builtInAdhan(app, idx), u == null);
        if (left > CHECK_MS) H.postDelayed(this::check, left - CHECK_MS);
        H.postDelayed(this::volume, Math.max(0L, left - VOLUME_MS));
        H.postDelayed(this::fire, Math.max(0L, left));
    }

    private String name() {
        return (idx >= 0 && idx < 5 ? HaHook.NAMES[idx] : "?") + (test ? " (test)" : "");
    }

    private void load(final String u, final boolean own) {
        dropPlayer();
        ready = false;
        builtIn = own;
        try {
            final MediaPlayer m = new MediaPlayer();
            mp = m;
            m.setAudioStreamType(AudioManager.STREAM_MUSIC);
            m.setWakeMode(app, PowerManager.PARTIAL_WAKE_LOCK);
            if (u.startsWith("android.resource:") || u.startsWith("content:")) m.setDataSource(app, Uri.parse(u));
            else m.setDataSource(u);
            float v = volume(WakeScheduler.prefs(app), idx);
            m.setVolume(v, v);
            m.setOnPreparedListener(x -> {
                if (x != mp) return;
                ready = true;
                long left = target - System.currentTimeMillis();
                AppLog.info("READY", name() + ": ready, " + x.getDuration() / 1000 + " s of sound"
                        + (builtIn ? " (built-in)" : "") + ", " + left + " ms before the adhan");
                status("✓ جاهز قبل الأذان بـ " + Math.max(0L, left / 1000L) + " ث" + (builtIn ? " (الأذان المدمج)" : ""));
                if (fireWhenReady) fire();
            });
            m.setOnErrorListener((x, what, extra) -> {
                if (x == mp) failed("player error " + what + "/" + extra);
                return true;
            });
            m.setOnCompletionListener(x -> {
                if (x == mp) doneAlone();
            });
            m.prepareAsync();
        } catch (Exception e) {
            failed(String.valueOf(e));
        }
    }

    private void failed(String why) {
        if (startedAt > 0) {                                           // broke off while sounding with no launcher
            AppLog.error("READY", name() + ": sound broke off: " + why, null);
            doneAlone();
        } else if (!builtIn) {
            AppLog.info("READY", name() + ": chosen sound not usable (" + why + ") -> built-in adhan");
            load(builtInAdhan(app, idx), true);
        } else {
            AppLog.error("READY", name() + ": built-in adhan not usable: " + why, null);
            status("✗ لم يجهز الصوت");
            dropPlayer();
        }
    }

    /** The self-check: anything not ready by now is replaced while there is still time. */
    private void check() {
        if (ready) AppLog.info("READY", name() + ": self-check OK");
        else failed("not ready 10 s before the adhan");
    }

    private void status(String s) {
        if (test) s = "(تجربة) " + s;
        WakeScheduler.prefs(app).edit().putString(STATUS_KEY, (idx >= 0 && idx < 5 ? HaHook.NAMES[idx] : "") + " "
                + new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(target)) + "  " + s).apply();
    }

    // ------------------------------------------------------------------ the second of the adhan

    /** Same rules as the launcher: switched on, not called yet, the phone not silent. */
    private boolean mayPlay() {
        if (!allowed || launcherPlaying) return false;
        if (test) return true;
        SharedPreferences p = WakeScheduler.prefs(app);
        return p.getBoolean("adhan_on", false) && !playedKey(idx).equals(p.getString("adhan_last", ""))
                && MainActivity.soundMode(app) == 0;
    }

    private void volume() {
        if (mayPlay()) TvVolume.apply(app, TvVolume.forAdhan(WakeScheduler.prefs(app), idx), "adhan " + name());
    }

    private void fire() {
        if (cur != this || startedAt > 0) return;
        if (!mayPlay()) {
            // the launcher decides what to do with a silent phone; nothing may stay loaded
            H.postDelayed(() -> {
                if (cur == this) cancel();
            }, 30_000L);
            return;
        }
        if (!ready) {
            fireWhenReady = true;
            return;
        }
        try {
            mp.start();
            startedAt = System.currentTimeMillis();
            if (AdhanLink.active()) AdhanLink.hold(app, AdhanLink.ADHAN_MS, "adhan");
            AppLog.info("READY", name() + ": started " + (startedAt - target) + " ms after its second");
            if (!test) logMatch(app, idx, startedAt);
        } catch (Exception e) {
            AppLog.error("READY", "start failed", e);
            cancel();
        }
    }

    /** The sound ended here because the launcher never came to the front (no permission to open over other apps). */
    private void doneAlone() {
        AppLog.info("READY", name() + ": adhan ended without the launcher");
        if (!test) WakeScheduler.prefs(app).edit().putString("adhan_last", playedKey(idx)).apply();
        if (cur == this) cur = null;
        release();
        TvVolume.restore(app, "adhan end");
        AdhanLink.end(app, "adhan end");
        WakeUtil.resumeMedia(app);
    }

    private void unlock() {
        try {
            if (cpu != null && cpu.isHeld()) cpu.release();
        } catch (Exception ignored) {
        }
        cpu = null;
    }

    private void dropPlayer() {
        MediaPlayer m = mp;
        mp = null;
        try {
            if (m != null) m.release();
        } catch (Exception ignored) {
        }
    }

    private void release() {
        H.removeCallbacksAndMessages(null);
        dropPlayer();
        unlock();
    }

    // ------------------------------------------------------------------ shared with the launcher

    static String playedKey(int idx) {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date()) + "-" + idx;
    }

    static String soundKey(int idx) {
        return idx == 0 ? "adhan_fajr_url" : "adhan_p_" + idx;
    }

    /** The prayer's own sound (Friday, Fajr, per prayer), "" when it uses the main adhan. */
    static String ownSound(SharedPreferences p, int idx) {
        if (idx < 0 || idx > 4) return "";
        String pick = "";
        if (idx == 1 && Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) pick = p.getString("adhan_fri_url", "");
        return pick.isEmpty() ? p.getString(soundKey(idx), "") : pick;
    }

    private static String soundFor(Context c, int idx) {
        SharedPreferences p = WakeScheduler.prefs(c);
        String u = onDevice(c, ownSound(p, idx));
        return u != null ? u : onDevice(c, p.getString("adhan_url", ""));
    }

    /** Playable path / URI of a chosen sound, or null when it is not on the device. */
    static String onDevice(Context c, String u) {
        if (u == null || u.isEmpty()) return null;
        if (u.startsWith("android.resource:") || u.startsWith("content:")) return u;
        File f = u.startsWith("/") ? new File(u) : u.startsWith("http") ? cacheFile(c, u) : null;
        return f != null && f.exists() && f.length() > 1000 ? f.getAbsolutePath() : null;
    }

    static File cacheFile(Context c, String url) {
        String ext = url.toLowerCase(Locale.US).contains(".m4a") ? ".m4a" : ".mp3";
        return new File(new File(c.getFilesDir(), "audio/cache"), Integer.toHexString(url.hashCode()) + "_" + url.length() + ext);
    }

    /** Built-in adhan inside the APK (works with no network and no download): fajr gets its own. */
    static String builtInAdhan(Context c, int idx) {
        return "android.resource://" + c.getPackageName() + "/" + (idx == 0 ? R.raw.adhan_offline_fajr : R.raw.adhan_offline);
    }

    /** Adhan / du'a volume; the Fajr adhan can be quieter (share of the normal level). */
    static float volume(SharedPreferences p, int idx) {
        if (TvVolume.forAdhan(p, idx) > 0) return 1f;                  // the TV's own number sets the loudness
        float v = p.getInt("adhan_vol", 80) / 100f;
        if (idx == 0) v *= Math.max(10, Math.min(100, p.getInt("adhan_vol_fajr", 60))) / 100f;
        return v;
    }

    /** Match record for each adhan: the second the sound started vs the mosque's time for that prayer. */
    static void logMatch(Context ctx, int idx, long soundAt) {
        SharedPreferences p = WakeScheduler.prefs(ctx);
        int[] t = WakeScheduler.load(p);
        if (t == null || idx < 0 || idx > 4) return;
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, t[idx] / 60);
        c.set(Calendar.MINUTE, t[idx] % 60);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long d = soundAt - c.getTimeInMillis();
        String at = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date(soundAt));
        String hm = String.format(Locale.US, "%02d:%02d", t[idx] / 60, t[idx] % 60);
        String off = " (" + (d >= 0 ? "+" : "") + d + " ms)";
        p.edit().putString("mq_last_adhan", at + "  " + HaHook.NAMES[idx] + " " + hm + " " + off).apply();
        String msg = HaHook.NAMES[idx] + " sound at " + at + ", mosque time " + hm + off;
        if (Math.abs(d) <= 3000) AppLog.info("MATCH", "adhan " + msg);
        else AppLog.error("MATCH", "adhan off by more than 3 s: " + msg, null);
    }
}
