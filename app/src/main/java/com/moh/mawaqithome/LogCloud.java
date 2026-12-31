package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Keeps a copy of the error log online (in the private sync repository on GitHub, folder logs/), so it can be read
 * from anywhere at any time, even when the launcher hangs or keeps crashing. Uploaded after start, every 15 minutes,
 * and right away when the app crashes. Read with the page docs/logs/ (GitHub Pages).
 */
final class LogCloud {
    private LogCloud() {}

    static final String PAGE_URL = "https://moh-f.github.io/Mawaqit-Home/logs/";
    private static volatile long lastUp;
    private static volatile boolean busy;

    static boolean ready(SharedPreferences p) {
        return p.getBoolean("log_cloud", true) && p.getString("sync_repo", "").matches("[\\w.-]+/[\\w.-]+")
                && !p.getString("sync_token", "").isEmpty();
    }

    /** Installs the crash hook: the log goes online before the process dies. */
    static void install(final Context ctx) {
        final Context app = ctx.getApplicationContext();
        AppLog.crashHook = () -> upload(app, "crash");
    }

    static String fileName(SharedPreferences p) {
        String n = HaHook.deviceName(p).replaceAll("[^A-Za-z0-9_-]+", "_");
        if (n.isEmpty()) n = "device";
        return "logs/" + n + ".txt";
    }

    static void uploadAsync(final Context ctx, final String reason, final Runnable done) {
        final SharedPreferences p = WakeScheduler.prefs(ctx);
        if (!ready(p) || busy) {
            if (done != null) done.run();
            return;
        }
        if (!"manual".equals(reason) && System.currentTimeMillis() - lastUp < 60_000L) {
            if (done != null) done.run();
            return;
        }
        new Thread(() -> {
            upload(ctx, reason);
            if (done != null) done.run();
        }, "logcloud").start();
    }

    /** Blocking upload (call off the main thread). */
    static synchronized boolean upload(Context ctx, String reason) {
        SharedPreferences p = WakeScheduler.prefs(ctx);
        if (!ready(p)) return false;
        busy = true;
        try {
            String repo = p.getString("sync_repo", ""), tok = p.getString("sync_token", "");
            String path = fileName(p);
            StringBuilder sb = new StringBuilder();
            sb.append("Mawaqit Home ").append(Updater.currentName(ctx)).append(" (").append(Updater.currentCode(ctx)).append(")\n");
            sb.append("Device: ").append(HaHook.deviceName(p)).append("  •  ").append(Build.MANUFACTURER).append(' ')
                    .append(Build.MODEL).append("  •  Android ").append(Build.VERSION.RELEASE).append(" (API ")
                    .append(Build.VERSION.SDK_INT).append(")\n");
            sb.append("Uploaded: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()))
                    .append("  •  reason: ").append(reason).append("\n\n");
            sb.append(tail(AppLog.file(), 300_000));
            byte[] content = sb.toString().getBytes("UTF-8");

            String api = "https://api.github.com/repos/" + repo + "/contents/" + path;
            String sha = null;
            HttpURLConnection g = open(api, "GET", tok);
            if (g.getResponseCode() == 200) sha = new JSONObject(read(g.getInputStream())).optString("sha", null);
            g.disconnect();

            JSONObject body = new JSONObject();
            body.put("message", "log " + reason);
            body.put("content", Base64.encodeToString(content, Base64.NO_WRAP));
            if (sha != null) body.put("sha", sha);
            HttpURLConnection c = open(api, "PUT", tok);
            c.setDoOutput(true);
            try (OutputStream os = c.getOutputStream()) {
                os.write(body.toString().getBytes("UTF-8"));
            }
            int code = c.getResponseCode();
            c.disconnect();
            lastUp = System.currentTimeMillis();
            p.edit().putString("log_cloud_last", new SimpleDateFormat("HH:mm", Locale.US).format(new Date()) + " • HTTP " + code).apply();
            if (!"crash".equals(reason)) AppLog.info("LOGCLOUD", "uploaded (" + reason + ") -> HTTP " + code);
            return code == 200 || code == 201;
        } catch (Throwable e) {
            p.edit().putString("log_cloud_last", I18n.t("فشل: {0}", e.getClass().getSimpleName())).apply();
            return false;
        } finally {
            busy = false;
        }
    }

    private static HttpURLConnection open(String url, String method, String tok) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(12000);
        c.setRequestMethod(method);
        c.setRequestProperty("Authorization", "Bearer " + tok);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        return c;
    }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    private static String tail(File f, int max) {
        if (f == null || !f.exists()) return "(no log yet)";
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
            long len = r.length(), start = Math.max(0, len - max);
            byte[] b = new byte[(int) (len - start)];
            r.seek(start);
            r.readFully(b);
            String s = new String(b, "UTF-8");
            if (start > 0) {
                int nl = s.indexOf('\n');
                if (nl > 0) s = s.substring(nl + 1);
            }
            return s;
        } catch (Exception e) {
            return "(log unreadable: " + e + ")";
        }
    }
}
