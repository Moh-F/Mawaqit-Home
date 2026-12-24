// Copyright (c) 2026 Moh-F. All rights reserved. Proprietary source-available license, see LICENSE.
package com.moh.mawaqithome;

import android.annotation.TargetApi;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds out at the start how the app ended before, for the endings the crash handler never sees: a freeze (ANR), a crash
 * in native code, or a kill by the system. Android 11+ keeps a list of them; each one becomes one error report for the
 * dashboard. Older versions (Fire OS 6) have no such list: nothing happens there.
 *
 * The same file is used in all Android apps, only the package line differs (it is Java because Mawaqit Home has no
 * Kotlin). Source: App-Template. Change it there first.
 *
 * Private data: of the system's files only stack frames are taken. Thread names, the device log and memory contents stay
 * on the device, and the app passes everything through its own Redact before it is stored.
 */
public final class ExitReports {
    private ExitReports() {}

    /** The app's own log and report queue. Called on a background thread. */
    public interface Out {
        /** the last log lines written before [time] (ms), or "" */
        String logBefore(long time);

        /** redact and queue this report; it is sent like any other error */
        void report(JSONObject report) throws JSONException;
    }

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final long DAY = 24 * 3_600_000L;
    private static final int MAX_PER_START = 5;
    private static final int MAX_FRAMES = 40;
    private static final int MAX_TRACE = 4_000_000;
    private static final String RESTART = "restart";

    /** Call once in Application.onCreate, after the log is ready. Returns at once. */
    public static void start(Context ctx, final String ver, final int build, final Out out) {
        if (Build.VERSION.SDK_INT < 30) return;
        final Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        Thread t = new Thread(() -> {
            try {
                check(app, ver, build, out);
            } catch (Throwable ignored) {
                // only a report about the past: it must never disturb the running app
            }
        }, "exit-reports");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    /** The app is about to end its own process on purpose: do not report that. */
    public static void expectRestart(Context ctx) {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            manager(ctx).setProcessStateSummary(RESTART.getBytes(UTF8));
        } catch (RuntimeException ignored) {
        }
    }

    private static ActivityManager manager(Context ctx) {
        return (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
    }

    @TargetApi(30)
    private static void check(Context ctx, String ver, int build, Out out) throws JSONException {
        ActivityManager am = manager(ctx);
        // the version that is running now; the system hands it back with the exit, also after an update
        am.setProcessStateSummary((ver + "|" + build).getBytes(UTF8));
        List<ApplicationExitInfo> all = am.getHistoricalProcessExitReasons(ctx.getPackageName(), 0, 0);

        // Compared by identity and not by time: the clock of a TV stick is often wrong just after the start.
        SharedPreferences p = ctx.getSharedPreferences("exit_reports", Context.MODE_PRIVATE);
        Set<String> seen = p.getStringSet("seen", null);
        Set<String> now = new HashSet<>();
        List<ApplicationExitInfo> fresh = new ArrayList<>();
        for (ApplicationExitInfo x : all) {
            String key = x.getTimestamp() + ":" + x.getPid() + ":" + x.getReason();
            now.add(key);
            if (seen != null && !seen.contains(key)) fresh.add(x);
        }
        if (now.equals(seen)) return;
        // saved first: should a report ever fail, it is lost instead of sent at every start
        p.edit().putStringSet("seen", now).commit();

        long lastKill = p.getLong("lastKill", 0);
        List<JSONObject> reports = new ArrayList<>();
        for (ApplicationExitInfo x : fresh) {                  // newest first
            if (reports.size() == MAX_PER_START) break;
            if (!ctx.getPackageName().equals(x.getProcessName())) continue;      // e.g. the renderer of a WebView
            byte[] state = x.getProcessStateSummary();
            String ran = state == null ? "" : new String(state, UTF8);
            if (ran.equals(RESTART)) continue;
            Ending e = classify(x.getReason(), x.getStatus(), x.getImportance(), x.getDescription(),
                    ActivityManager.isLowMemoryKillReportSupported());
            if (e == null) continue;
            if (e.level.equals("warn")) {
                // a device that is always short of memory: one report a day says enough
                if (Math.abs(x.getTimestamp() - lastKill) < DAY) continue;
                lastKill = x.getTimestamp();
                p.edit().putLong("lastKill", lastKill).apply();
            }
            String stack = "", more = "";
            if (x.getReason() == ApplicationExitInfo.REASON_ANR) {
                stack = frozenStack(new String(trace(x), UTF8));
            } else if (x.getReason() == ApplicationExitInfo.REASON_CRASH_NATIVE) {
                Tombstone t = Tombstone.parse(trace(x));
                if (!t.signal.isEmpty()) e = new Ending(e.level, e.tag, "Crash in native code: " + t.signal);
                stack = t.stack;
                if (!t.abort.isEmpty()) more = "abort message: " + t.abort + "\n";
            }
            String about = "reason " + x.getReason() + ", status " + x.getStatus() + ", importance " + x.getImportance()
                    + ", memory " + x.getRss() / 1024 + " MB; " + describe(x.getDescription()) + "\n" + more;
            int bar = ran.lastIndexOf('|');
            JSONObject r = new JSONObject()
                    .put("t", utc(x.getTimestamp())).put("l", e.level).put("tag", e.tag).put("m", e.message)
                    .put("ctx", about + out.logBefore(x.getTimestamp()));
            if (!stack.isEmpty()) r.put("st", stack);
            // the device may have been updated since: the report belongs to the version that ended
            r.put("ver", bar > 0 ? ran.substring(0, bar) : ver).put("build", bar > 0 ? number(ran.substring(bar + 1)) : build);
            reports.add(r);
        }
        Collections.reverse(reports);
        for (JSONObject r : reports) out.report(r);
    }

    @TargetApi(30)
    private static byte[] trace(ApplicationExitInfo x) {
        try (InputStream in = x.getTraceInputStream()) {
            if (in == null) return new byte[0];
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while (b.size() < MAX_TRACE && (n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toByteArray();
        } catch (IOException e) {
            return new byte[0];
        }
    }

    static String utc(long t) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(t));
    }

    private static int number(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ------------------------------------------------ rules (pure, see ExitReportsTest)

    static final class Ending {
        final String level, tag, message;

        Ending(String level, String tag, String message) {
            this.level = level;
            this.tag = tag;
            this.message = message;
        }
    }

    // values of ApplicationExitInfo.REASON_* and RunningAppProcessInfo.IMPORTANCE_*
    private static final int SIGNALED = 2, LOW_MEMORY = 3, CRASH_NATIVE = 5, ANR = 6, INIT_FAILURE = 7, EXCESSIVE = 9;
    private static final int FOREGROUND = 100, FOREGROUND_SERVICE = 125, VISIBLE = 200;

    /**
     * What is worth a report; null = normal (closed by the person, updated, a cached app that made room) or already
     * reported by the crash handler. The message has no details in it: the dashboard groups by it.
     */
    static Ending classify(int reason, int status, int importance, String description, boolean memoryKillsKnown) {
        String where = importance <= FOREGROUND ? "on screen" : importance <= FOREGROUND_SERVICE ? "while a service was running"
                : importance <= VISIBLE ? "while visible" : "in the background";
        switch (reason) {
            case ANR:
                return new Ending("error", "freeze", "App froze " + where + ": " + frozenBy(description));
            case CRASH_NATIVE:
                // Android 11 sometimes stores 0 instead of the signal
                return new Ending("fatal", "native-crash", "Crash in native code: "
                        + (status > 0 ? "signal " + status : "signal not named by the system"));
            case INIT_FAILURE:
                return new Ending("error", "start", "The app could not start");
            case EXCESSIVE:
                return new Ending("warn", "resources", "Closed by the system: used too much power or processor time " + where);
            case LOW_MEMORY:
                return importance > VISIBLE ? null : new Ending("warn", "memory", "Closed by the system: not enough memory, " + where);
            case SIGNALED:
                if (importance > VISIBLE) return null;
                // some devices cannot tell a memory kill from any other one
                return !memoryKillsKnown && status == 9
                        ? new Ending("warn", "memory", "Closed by the system, probably not enough memory, " + where)
                        : new Ending("warn", "killed", "Closed from outside with signal " + status + " " + where);
            default:
                return null;
        }
    }

    private static final Pattern ACTION = Pattern.compile("act=([\\w.]+)");
    private static final Pattern SERVICE = Pattern.compile("executing service [\\w.]+/([\\w.$]+)");

    static String frozenBy(String description) {
        String d = description == null ? "" : description;
        if (d.contains("Input dispatching timed out")) return "no answer to touch or remote control";
        Matcher s = SERVICE.matcher(d);
        if (s.find()) return "service " + s.group(1);
        if (d.contains("startForeground")) return "foreground service started too late";
        if (d.contains("Broadcast of")) {
            Matcher a = ACTION.matcher(d);
            return "broadcast" + (a.find() ? " " + a.group(1) : "");
        }
        return "cause not named by the system";
    }

    /** The system's own words, without the data an intent can carry. */
    static String describe(String description) {
        if (description == null) return "";
        String d = description.replaceAll("(dat|clip)=\\S+", "$1=<removed>").replace('\n', ' ');
        return d.length() > 300 ? d.substring(0, 300) : d;
    }

    private static final Pattern THREAD = Pattern.compile("^\"(.*)\" .*\\btid=(\\d+) (.*)$");
    private static final Pattern HELD_BY = Pattern.compile("held by thread (\\d+)");
    private static final Pattern NATIVE = Pattern.compile("native: #\\d+ pc [0-9a-f]+ +(\\S+)(?: \\((.*)\\))?.*");

    /**
     * From the thread list of a freeze: what the main thread was doing and, if it waited for a lock, the thread that held
     * it. Other threads are left out, and so are all thread names (network libraries put server names into them).
     */
    static String frozenStack(String trace) {
        Map<String, StringBuilder> threads = new HashMap<>();
        StringBuilder current = null;
        int lines = 0;
        String main = null;
        for (String raw : trace.split("\n")) {
            String line = raw.trim();
            Matcher t = THREAD.matcher(line);
            if (t.matches()) {
                current = new StringBuilder().append("thread ").append(t.group(2)).append(" (").append(t.group(3)).append(")\n");
                lines = 0;
                threads.put(t.group(2), current);
                if (main == null && t.group(1).equals("main")) main = t.group(2);
            } else if (line.isEmpty()) {
                current = null;
            } else if (current != null && lines < MAX_FRAMES) {
                Matcher n = NATIVE.matcher(line);
                if (n.matches()) line = "native: " + (n.group(2) == null ? "?" : n.group(2)) + " (" + fileName(n.group(1)) + ")";
                else if (!line.startsWith("at ") && !line.startsWith("- ")) continue;
                current.append("  ").append(line).append('\n');
                lines++;
            }
        }
        if (main == null) return "";
        String stack = "main " + threads.get(main);
        Matcher h = HELD_BY.matcher(stack);
        if (h.find() && !h.group(1).equals(main) && threads.containsKey(h.group(1))) stack += "lock held by " + threads.get(h.group(1));
        return stack;
    }

    /** Only the file: the folder of an installed app has a random part, which would split equal crashes. */
    static String fileName(String path) {
        return path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('!')) + 1);
    }

    /**
     * The few fields needed from a native crash file (Android 12+), a protocol buffer: AOSP system/core,
     * debuggerd/proto/tombstone.proto. Unknown or cut off data ends the reading, what was found until then is used.
     */
    static final class Tombstone {
        String signal = "", abort = "", stack = "";

        static Tombstone parse(byte[] data) {
            Tombstone t = new Tombstone();
            long tid = 0;
            Map<Long, byte[]> threads = new HashMap<>();
            for (Proto f = new Proto(data); f.next(); ) {
                if (f.field == 6) tid = f.number;
                else if (f.field == 10) t.signal = signal(f.bytes());
                else if (f.field == 14) t.abort = f.text(300);
                else if (f.field == 16) {
                    long key = 0;
                    byte[] thread = null;
                    for (Proto e = new Proto(f.bytes()); e.next(); ) {
                        if (e.field == 1) key = e.number;
                        else if (e.field == 2) thread = e.bytes();
                    }
                    if (thread != null) threads.put(key, thread);
                }
            }
            byte[] crashed = threads.get(tid);
            if (crashed != null) t.stack = frames(crashed);
            return t;
        }

        private static String signal(byte[] data) {
            String name = "", code = "";
            for (Proto f = new Proto(data); f.next(); ) {
                if (f.field == 2) name = f.text(20);
                else if (f.field == 4) code = f.text(30);
            }
            return code.isEmpty() ? name : name + " " + code;
        }

        private static String frames(byte[] thread) {
            StringBuilder b = new StringBuilder();
            int n = 0;
            for (Proto f = new Proto(thread); f.next() && n < MAX_FRAMES; ) {
                if (f.field != 4) continue;
                long pc = 0;
                String function = "", file = "";
                for (Proto g = new Proto(f.bytes()); g.next(); ) {
                    if (g.field == 1) pc = g.number;
                    else if (g.field == 4) function = g.text(200);
                    else if (g.field == 6) file = fileName(g.text(400));
                }
                b.append("at ").append(function.isEmpty() ? "?" : function).append(" (").append(file)
                        .append(" 0x").append(Long.toHexString(pc)).append(")\n");
                n++;
            }
            return b.toString();
        }
    }

    /** Minimal protocol buffer reader. */
    static final class Proto {
        private final byte[] data;
        private int pos, from, length;
        int field;
        long number;

        Proto(byte[] data) {
            this.data = data;
        }

        /** goes to the next field; false at the end or where the data makes no sense */
        boolean next() {
            if (pos >= data.length) return false;
            long key = varint();
            field = (int) (key >>> 3);
            number = 0;
            length = 0;
            long size;
            switch ((int) (key & 7)) {
                case 0: number = varint(); return pos <= data.length;
                case 1: size = 8; break;
                case 2: size = varint(); break;
                case 5: size = 4; break;
                default: return false;
            }
            if (size < 0 || size > data.length - pos) return false;
            from = pos;
            length = (int) size;
            pos += length;
            return true;
        }

        byte[] bytes() {
            return java.util.Arrays.copyOfRange(data, from, from + length);
        }

        String text(int max) {
            String s = new String(data, from, length, UTF8);
            return s.length() > max ? s.substring(0, max) : s;
        }

        private long varint() {
            long v = 0;
            for (int shift = 0; shift < 64; shift += 7) {
                if (pos >= data.length) { pos = data.length + 1; return 0; }
                byte b = data[pos++];
                v |= (long) (b & 0x7f) << shift;
                if (b >= 0) return v;
            }
            return v;
        }
    }
}
