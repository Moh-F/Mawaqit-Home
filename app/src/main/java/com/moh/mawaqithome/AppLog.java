package com.moh.mawaqithome;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Tiny file logger. The log lives next to the backup file so it can be pulled with adb:
 * /sdcard/Android/data/com.moh.mawaqithome/files/launcher.log
 * Crashes are written to it too.
 */
public final class AppLog {
    private static final long MAX_BYTES = 256 * 1024;
    private static File file;

    private AppLog() {}

    /** Runs (with a short time limit) when the app crashes, before the process dies: puts the log online. */
    static volatile Runnable crashHook;

    /** Called after an error report was queued for the dashboard (Stats sends it soon). */
    static volatile Runnable errorHook;

    /** Errors since the last statistics ping. */
    static volatile int errorCount;

    private static final int CONTEXT_LINES = 15;
    private static final int MAX_PENDING = 20;
    /** last log lines (context for error reports) */
    private static final ArrayDeque<String> RING = new ArrayDeque<>();

    public static synchronized void init(Context c) {
        if (file != null) return;
        File dir = c.getExternalFilesDir(null);
        if (dir == null) dir = c.getFilesDir();
        file = new File(dir, "launcher.log");

        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread t, Throwable ex) {
                error("CRASH", "thread " + t.getName(), ex);
                Runnable h = crashHook;
                if (h != null) {
                    try {
                        Thread up = new Thread(h, "crashupload");
                        up.start();
                        up.join(5000);
                    } catch (Throwable ignored) {
                    }
                }
                if (prev != null) prev.uncaughtException(t, ex);
            }
        });
        info("APP", "---- start ----");
        Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        ExitReports.start(app, Updater.currentName(app), Updater.currentCode(app), exits(app));
    }

    public static synchronized File file() {
        return file;
    }

    public static synchronized void info(String tag, String msg) {
        try {
            android.util.Log.i("MawaqitHome", tag + ": " + msg);          // also in logcat, for adb diagnostics
        } catch (Throwable ignored) {
        }
        if (file == null) {
            ring(tag + ": " + msg);
            return;
        }
        try {
            if (file.length() > MAX_BYTES) {
                File old = new File(file.getParentFile(), "launcher.log.1");
                //noinspection ResultOfMethodCallIgnored
                old.delete();
                //noinspection ResultOfMethodCallIgnored
                file.renameTo(old);
            }
            String line = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())
                    + " " + tag + ": " + msg + "\n";
            ring(line);
            FileOutputStream out = new FileOutputStream(file, true);
            out.write(line.getBytes("UTF-8"));
            out.close();
        } catch (Exception ignored) {
            // logging must never crash the app
        }
    }

    private static void ring(String line) {
        String first = line.split("\n", 2)[0];
        if (first.length() > 300) first = first.substring(0, 300);
        RING.addLast(first);
        while (RING.size() > 200) RING.removeFirst();
    }

    public static void error(String tag, String msg, Throwable t) {
        StringWriter sw = new StringWriter();
        if (t != null) t.printStackTrace(new PrintWriter(sw));
        String ctx;
        synchronized (AppLog.class) {
            List<String> l = new ArrayList<>(RING);
            ctx = android.text.TextUtils.join("\n", l.subList(Math.max(0, l.size() - CONTEXT_LINES), l.size()));
        }
        info(tag, msg + (t != null ? "\n" + sw : ""));
        // network problems (offline, timeouts) are normal for a TV launcher: only in the local log, not reported
        if (t instanceof java.io.IOException || (t != null && t.getCause() instanceof java.io.IOException)) return;
        errorCount++;
        queueReport("CRASH".equals(tag) ? "fatal" : "error", tag, msg + (t != null ? ": " + t : ""), t != null ? sw.toString() : null, ctx);
        Runnable h = errorHook;
        if (h != null && !"CRASH".equals(tag)) {
            try { h.run(); } catch (Throwable ignored) { }
        }
    }

    // ------------------------------------------------ error reports waiting for the dashboard (survive a crash)
    private static synchronized File pendingFile() {
        return file == null ? null : new File(file.getParentFile(), "pending.jsonl");
    }

    private static synchronized void queueReport(String level, String tag, String msg, String stack, String ctx) {
        File f = pendingFile();
        if (f == null) return;
        try {
            SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            utc.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            JSONObject o = new JSONObject()
                    .put("t", utc.format(new Date()))
                    .put("l", level).put("tag", tag).put("m", Redact.text(msg));
            if (stack != null) o.put("st", Redact.text(stack.length() > 12000 ? stack.substring(0, 12000) : stack));
            if (ctx != null && !ctx.isEmpty()) o.put("ctx", Redact.text(ctx));
            addPending(o);
        } catch (Exception ignored) {
        }
    }

    /** What ExitReports found out about the end of an earlier run. */
    static ExitReports.Out exits(final Context ctx) {
        return new ExitReports.Out() {
            @Override public String logBefore(long time) {
                // local time, like the lines of the log
                String at = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(time));
                List<String> last = new ArrayList<>();
                synchronized (AppLog.class) {
                    if (file == null) return "";
                    for (String l : readLines(file)) {
                        // lines without a time (stack traces) are left out
                        if (l.length() > 19 && l.charAt(4) == '-' && l.charAt(13) == ':' && l.substring(0, 19).compareTo(at) <= 0) {
                            last.add(l.length() > 300 ? l.substring(0, 300) : l);
                        }
                    }
                }
                return android.text.TextUtils.join("\n", last.subList(Math.max(0, last.size() - CONTEXT_LINES), last.size()));
            }

            @Override public void report(JSONObject r) throws org.json.JSONException {
                for (String k : new String[]{"ctx", "st"}) if (r.has(k)) r.put(k, Redact.text(r.getString(k)));
                info("EXIT", "previous run " + r.getString("t") + ": " + r.getString("m"));
                if (!"warn".equals(r.getString("l"))) errorCount++;
                addPending(r);
                Stats.reportSoon(ctx);
            }
        };
    }

    private static synchronized void addPending(JSONObject o) {
        File f = pendingFile();
        if (f == null) return;
        List<String> lines = readLines(f);
        lines.add(o.toString());
        writeLines(f, lines.subList(Math.max(0, lines.size() - MAX_PENDING), lines.size()));
    }

    /** Error reports not yet sent (oldest first, at most 20). */
    static synchronized List<String> pendingReports() {
        File f = pendingFile();
        return f == null ? new ArrayList<String>() : readLines(f);
    }

    /** Removes the sent reports after the dashboard accepted them (new ones written meanwhile stay). */
    static synchronized void dropReports(List<String> sent) {
        File f = pendingFile();
        if (f == null || !f.exists()) return;
        List<String> rest = readLines(f);
        rest.removeAll(sent);
        if (rest.isEmpty()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        } else writeLines(f, rest);
    }

    private static List<String> readLines(File f) {
        List<String> out = new ArrayList<>();
        if (!f.exists()) return out;
        try {
            FileInputStream in = new FileInputStream(f);
            byte[] data = new byte[(int) f.length()];
            int n = 0, r;
            while (n < data.length && (r = in.read(data, n, data.length - n)) > 0) n += r;
            in.close();
            for (String l : new String(data, 0, n, "UTF-8").split("\n")) if (!l.trim().isEmpty()) out.add(l);
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void writeLines(File f, List<String> lines) {
        try {
            FileOutputStream out = new FileOutputStream(f, false);
            out.write((android.text.TextUtils.join("\n", lines) + "\n").getBytes("UTF-8"));
            out.close();
        } catch (Exception ignored) {
        }
    }

    public static synchronized String tail(int maxLines) {
        if (file == null || !file.exists()) return "(السجل فارغ)";
        try {
            FileInputStream in = new FileInputStream(file);
            byte[] data = new byte[(int) file.length()];
            int n = 0, r;
            while (n < data.length && (r = in.read(data, n, data.length - n)) > 0) n += r;
            in.close();
            String[] lines = new String(data, 0, n, "UTF-8").split("\n");
            List<String> out = new ArrayList<>();
            for (int i = Math.max(0, lines.length - maxLines); i < lines.length; i++) out.add(lines[i]);
            return android.text.TextUtils.join("\n", out);
        } catch (Exception e) {
            return "(تعذّرت قراءة السجل)";
        }
    }

    /** Whole log (previous file first) for sharing. */
    public static synchronized String all() {
        if (file == null) return "";
        StringBuilder sb = new StringBuilder();
        File old = new File(file.getParentFile(), "launcher.log.1");
        for (File f : new File[]{old, file}) {
            if (!f.exists()) continue;
            try {
                FileInputStream in = new FileInputStream(f);
                byte[] data = new byte[(int) f.length()];
                int n = 0, r;
                while (n < data.length && (r = in.read(data, n, data.length - n)) > 0) n += r;
                in.close();
                sb.append(new String(data, 0, n, "UTF-8"));
            } catch (Exception ignored) {
            }
        }
        return sb.toString();
    }

    public static synchronized void clear() {
        if (file != null) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
        info("APP", "log cleared");
    }
}
