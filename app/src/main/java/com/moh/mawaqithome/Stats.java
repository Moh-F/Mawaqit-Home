package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Usage statistics without personal data + remote control from the shared dashboard of all apps (Cloudflare, see the FA-IPTV
 * repository, folder dashboard/). Sends after start and every 12 h: random id and fingerprint (DeviceId), version, device type/model, Android
 * version, language, number of errors. Off with the setting "stats" (Maintenance → Links). The answer can carry a
 * message, a minimum version (update right away), feature switches or a block of this device.
 * Errors (message, stack trace, the last log lines before it, all passed through [Redact]) are sent to /v1/report a
 * minute after they happen, or with the next ping after a crash. Network errors are not reported.
 */
final class Stats {
    private Stats() {}

    static final String URL_BASE = "https://apps-dashboard.moh-online83.workers.dev";
    static final String APP = "mawaqit-home";

    /** What the dashboard asked for. */
    interface Cb { void done(String message, boolean warn, int minBuild, boolean blocked); }

    static boolean enabled(SharedPreferences p) { return p.getBoolean("stats", true); }

    /** Feature switches from the dashboard (unknown = on). */
    static volatile Map<String, Boolean> flags = Collections.emptyMap();

    static boolean flag(String name) {
        Boolean v = flags.get(name);
        return v == null || v;
    }

    private static volatile boolean reportPending;

    /** Errors are collected for a minute (one request for a burst of errors), then sent. */
    static void reportSoon(final Context ctx) {
        if (reportPending) return;
        reportPending = true;
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            try {
                Thread.sleep(60_000L);
            } catch (InterruptedException ignored) {
            }
            reportPending = false;
            sendReports(app);
        }, "stats-report").start();
    }

    private static JSONObject device(Context ctx, SharedPreferences p) throws Exception {
        return new JSONObject()
                .put("app", APP).put("id", DeviceId.id(ctx))
                .put("ver", Updater.currentName(ctx)).put("build", Updater.currentCode(ctx))
                .put("kind", Platform.isTv(ctx) ? "tv" : (ctx.getResources().getConfiguration().smallestScreenWidthDp >= 600 ? "tablet" : "phone"))
                .put("model", (Build.MANUFACTURER + " " + Build.MODEL).trim())
                .put("android", Build.VERSION.RELEASE);
    }

    /** POST body to path; the answer, or null when the server did not answer 200. */
    private static String post(String path, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(URL_BASE + path).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setDoOutput(true);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            OutputStream o = c.getOutputStream();
            o.write(body.toString().getBytes("UTF-8"));
            o.close();
            if (c.getResponseCode() != 200) return null;
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            return bo.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    /** Sends the error reports waiting on the device (blocking; kept until the dashboard accepted them). */
    static void sendReports(Context ctx) {
        SharedPreferences p = WakeScheduler.prefs(ctx);
        if (!enabled(p)) return;
        List<String> pending = AppLog.pendingReports();
        if (pending.isEmpty()) return;
        try {
            JSONArray arr = new JSONArray();
            for (String r : pending) {
                try { arr.put(new JSONObject(r)); } catch (Exception ignored) { }
            }
            if (post("/v1/report", device(ctx, p).put("reports", arr)) != null) AppLog.dropReports(pending);
        } catch (Exception e) {
            AppLog.info("STATS", "report failed: " + e.getMessage());
        }
    }

    private static JSONObject pingBody(Context ctx, SharedPreferences p) throws Exception {
        String[] fp = DeviceId.fingerprints(ctx);
        return device(ctx, p)                        // put(name, null) leaves the field out
                .put("fp", fp[0]).put("fp2", fp[1])
                .put("lang", Locale.getDefault().getLanguage())
                .put("errors", AppLog.errorCount);
    }

    static void pingAsync(final Context ctx, final Cb cb) {
        final SharedPreferences p = WakeScheduler.prefs(ctx);
        if (!enabled(p)) return;
        new Thread(() -> {
            try {
                String answer = post("/v1/ping", pingBody(ctx, p));
                if (answer != null && new JSONObject(answer).optBoolean("newId")) {   // the id of another device, from a backup
                    AppLog.info("STATS", "the id belongs to another device -> own id");
                    DeviceId.renew(ctx);
                    answer = post("/v1/ping", pingBody(ctx, p));
                }
                if (answer != null) {
                    AppLog.errorCount = 0;
                    JSONObject r = new JSONObject(answer);
                    DeviceId.saveCode(ctx, r.optString("code"));
                    Map<String, Boolean> f = new HashMap<>();
                    JSONObject fo = r.optJSONObject("flags");
                    if (fo != null) for (Iterator<String> it = fo.keys(); it.hasNext(); ) { String k = it.next(); f.put(k, fo.optBoolean(k, true)); }
                    flags = f;
                    String msg = null;
                    boolean warn = false;
                    JSONObject m = r.optJSONObject("message");
                    if (m != null) {
                        String mid = m.optString("id");
                        if (!mid.isEmpty() && !mid.equals(p.getString("stats_seen", ""))) {
                            msg = m.optString(I18n.lang());
                            if (msg.isEmpty() || "null".equals(msg)) msg = m.optString("ar");
                            if (msg.isEmpty() || "null".equals(msg)) msg = m.optString("en");
                            if (msg.isEmpty() || "null".equals(msg)) msg = m.optString("de");
                            if ("null".equals(msg) || msg.trim().isEmpty()) msg = null;
                            else p.edit().putString("stats_seen", mid).apply();
                            warn = "warn".equals(m.optString("level"));
                        }
                    }
                    if (cb != null) cb.done(msg, warn, r.optInt("minBuild"), r.optBoolean("blocked"));
                }
            } catch (Exception e) {
                AppLog.info("STATS", "ping failed: " + e.getMessage());
            }
            sendReports(ctx);
        }).start();
    }
}
