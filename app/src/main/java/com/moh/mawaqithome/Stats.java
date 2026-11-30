package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.UUID;

/**
 * Anonymous usage statistics + remote control from the shared dashboard of all apps (Cloudflare, see the FA-IPTV
 * repository, folder dashboard/). Sends after start and every 12 h: random id, version, device type/model, Android
 * version, language. Nothing else. Off with the setting "stats" (Maintenance → Links). The answer can carry a message,
 * a minimum version (update right away) or a block of this device.
 */
final class Stats {
    private Stats() {}

    static final String URL_BASE = "https://apps-dashboard.moh-online83.workers.dev";
    static final String APP = "mawaqit-home";

    /** What the dashboard asked for. */
    interface Cb { void done(String message, boolean warn, int minBuild, boolean blocked); }

    static boolean enabled(SharedPreferences p) { return p.getBoolean("stats", true); }

    static String id(SharedPreferences p) {
        String id = p.getString("stats_id", "");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString().replace("-", "");
            p.edit().putString("stats_id", id).apply();
        }
        return id;
    }

    static void pingAsync(final Context ctx, final Cb cb) {
        final SharedPreferences p = WakeScheduler.prefs(ctx);
        if (!enabled(p)) return;
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                JSONObject b = new JSONObject()
                        .put("app", APP).put("id", id(p))
                        .put("ver", Updater.currentName(ctx)).put("build", Updater.currentCode(ctx))
                        .put("kind", Platform.isTv(ctx) ? "tv" : (ctx.getResources().getConfiguration().smallestScreenWidthDp >= 600 ? "tablet" : "phone"))
                        .put("model", (Build.MANUFACTURER + " " + Build.MODEL).trim())
                        .put("android", Build.VERSION.RELEASE)
                        .put("lang", Locale.getDefault().getLanguage());
                c = (HttpURLConnection) new URL(URL_BASE + "/v1/ping").openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setDoOutput(true);
                c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type", "application/json");
                OutputStream o = c.getOutputStream();
                o.write(b.toString().getBytes("UTF-8"));
                o.close();
                if (c.getResponseCode() != 200) return;
                InputStream in = c.getInputStream();
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                JSONObject r = new JSONObject(bo.toString("UTF-8"));
                String msg = null;
                boolean warn = false;
                JSONObject m = r.optJSONObject("message");
                if (m != null) {
                    String mid = m.optString("id");
                    if (!mid.isEmpty() && !mid.equals(p.getString("stats_seen", ""))) {
                        msg = m.optString("ar");
                        if (msg.isEmpty() || "null".equals(msg)) msg = m.optString("en");
                        if (msg.isEmpty() || "null".equals(msg)) msg = m.optString("de");
                        if ("null".equals(msg) || msg.trim().isEmpty()) msg = null;
                        else p.edit().putString("stats_seen", mid).apply();
                        warn = "warn".equals(m.optString("level"));
                    }
                }
                if (cb != null) cb.done(msg, warn, r.optInt("minBuild"), r.optBoolean("blocked"));
            } catch (Exception e) {
                AppLog.info("STATS", "ping failed: " + e.getMessage());
            } finally {
                if (c != null) c.disconnect();
            }
        }).start();
    }
}
