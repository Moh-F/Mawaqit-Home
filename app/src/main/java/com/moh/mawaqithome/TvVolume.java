package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The TV's real volume as a number on its own scale (like the Tizen app: "15" on the TV's counter, not a %).
 * Two sources, tried in this order:
 * <ol>
 *   <li>Samsung TV in the same network (the address in stv_ip): UPnP RenderingControl on port 9197, GetVolume /
 *       SetVolume on the TV's 0-100 counter. Works while the TV is on, needs no pairing.</li>
 *   <li>This device's own media volume (phone, tablet, a screen with built-in speakers, or a stick whose HDMI volume
 *       follows the TV): the STREAM_MUSIC step, 0..max of this device. Not usable when the device reports a fixed
 *       volume (most HDMI sticks: the TV alone decides).</li>
 * </ol>
 * The level is set when the adhan / scheduled Quran starts and the previous level comes back afterwards.
 * Device-bound, never synced (keys tvvol_*): every TV / device has its own scale.
 */
final class TvVolume {
    static final String SAMSUNG = "samsung", DEVICE = "device";

    /** One reading: where it came from, the current level and the top of the scale. */
    static final class Level {
        final String src;
        final int cur, max;

        Level(String src, int cur, int max) {
            this.src = src;
            this.cur = cur;
            this.max = max;
        }

        String srcName() {
            return SAMSUNG.equals(src) ? I18n.t("تلفاز Samsung") : I18n.t("صوت هذا الجهاز");
        }
    }

    private static final ExecutorService RUN = Executors.newSingleThreadExecutor();
    private static final long SAVED_MAX_AGE = 3 * 3600_000L;
    private static volatile String controlUrl, controlIp;

    private TvVolume() {
    }

    /** Runs volume work in order on one background thread (set, then restore, never mixed). */
    static void bg(Runnable r) {
        RUN.execute(r);
    }

    // ------------------------------------------------------------------ reading / setting (background thread only)

    /** The current level, or null when neither the Samsung TV nor this device lets us read a real number. */
    static Level read(Context ctx) {
        SharedPreferences p = WakeScheduler.prefs(ctx);
        String ip = p.getString("stv_ip", "").trim();
        if (SamsungTv.validIp(ip)) {
            int v = samsungGet(ip);
            if (v >= 0) return new Level(SAMSUNG, v, 100);
        }
        return device(ctx);
    }

    /** Why there is no number (shown in the settings). */
    static String whyNot(Context ctx) {
        SharedPreferences p = WakeScheduler.prefs(ctx);
        boolean ip = SamsungTv.validIp(p.getString("stv_ip", "").trim());
        return I18n.t("{0}، وصوت هذا الجهاز ثابت عبر HDMI (التلفاز وحده يتحكم به).", ip ? I18n.t("تلفاز Samsung لم يرد (هل هو يعمل؟ وهل العنوان صحيح؟)") : I18n.t("لا يوجد عنوان تلفاز Samsung (إعدادات التلفاز ← Samsung)"));
    }

    private static Level device(Context ctx) {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null || am.isVolumeFixed()) return null;
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            if (max <= 0) return null;
            return new Level(DEVICE, am.getStreamVolume(AudioManager.STREAM_MUSIC), max);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean write(Context ctx, String src, int v) {
        if (SAMSUNG.equals(src)) {
            String ip = WakeScheduler.prefs(ctx).getString("stv_ip", "").trim();
            return SamsungTv.validIp(ip) && samsungSet(ip, Math.max(0, Math.min(100, v)));
        }
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null || am.isVolumeFixed()) return false;
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.max(0, Math.min(max, v)), 0);
            return am.getStreamVolume(AudioManager.STREAM_MUSIC) == Math.max(0, Math.min(max, v));
        } catch (Exception e) {
            AppLog.error("TVVOL", "device volume failed", e);
            return false;
        }
    }

    // ------------------------------------------------------------------ adhan / Quran

    /** The level wanted for this adhan (Fajr may have its own), 0 = leave the TV as it is. */
    static int forAdhan(SharedPreferences p, int idx) {
        int f = p.getInt("tvvol_fajr", 0);
        return idx == 0 && f > 0 ? f : p.getInt("tvvol_adhan", 0);
    }

    /** Sets the TV to {@code level} (remembering the level before, once) and retries while the TV wakes up. */
    static void apply(final Context ctx, final int level, final String why) {
        if (level <= 0) return;
        final Context app = ctx.getApplicationContext();
        bg(() -> {
            SharedPreferences p = WakeScheduler.prefs(app);
            for (int t = 0; t < 4; t++) {
                Level now = read(app);
                if (now != null) {
                    long at = p.getLong("tvvol_saved_at", 0L);
                    boolean have = p.getInt("tvvol_saved", -1) >= 0 && now.src.equals(p.getString("tvvol_saved_src", ""))
                            && System.currentTimeMillis() - at < SAVED_MAX_AGE;
                    if (!have) p.edit().putInt("tvvol_saved", now.cur).putString("tvvol_saved_src", now.src)
                            .putLong("tvvol_saved_at", System.currentTimeMillis()).apply();
                    int to = Math.min(level, now.max);
                    boolean ok = now.cur == to || write(app, now.src, to);
                    String line = why + ": " + now.cur + " -> " + to + " of " + now.max + " (" + now.src + ")"
                            + (ok ? "" : " FAILED");
                    p.edit().putString("tvvol_last", new java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.US)
                            .format(new java.util.Date()) + "  " + line).apply();
                    if (ok) AppLog.info("TVVOL", line);
                    else AppLog.error("TVVOL", line, null);
                    return;
                }
                sleep(3000);
            }
            AppLog.error("TVVOL", why + ": no TV volume to set (" + level + "): " + whyNot(app), null);
        });
    }

    /** Puts back the level from before the adhan / Quran (if we changed it). */
    static void restore(final Context ctx, final String why) {
        final Context app = ctx.getApplicationContext();
        bg(() -> {
            SharedPreferences p = WakeScheduler.prefs(app);
            int v = p.getInt("tvvol_saved", -1);
            String src = p.getString("tvvol_saved_src", "");
            if (v < 0) return;
            p.edit().remove("tvvol_saved").remove("tvvol_saved_src").remove("tvvol_saved_at").apply();
            boolean ok = false;
            for (int t = 0; t < 3 && !ok; t++) {
                ok = write(app, src, v);
                if (!ok) sleep(2000);
            }
            if (ok) AppLog.info("TVVOL", why + ": back to " + v + " (" + src + ")");
            else AppLog.error("TVVOL", why + ": could not put the volume back to " + v + " (" + src + ")", null);
        });
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    // ------------------------------------------------------------------ Samsung UPnP RenderingControl (port 9197)

    private static final String RC = "urn:schemas-upnp-org:service:RenderingControl:1";
    private static final Pattern CUR = Pattern.compile("<CurrentVolume>\\s*(\\d+)\\s*</CurrentVolume>");

    static int samsungGet(String ip) {
        String r = soap(ip, "GetVolume", "");
        if (r == null) return -1;
        Matcher m = CUR.matcher(r);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    static boolean samsungSet(String ip, int v) {
        String r = soap(ip, "SetVolume", "<DesiredVolume>" + v + "</DesiredVolume>");
        return r != null && r.contains("SetVolumeResponse");
    }

    private static String soap(String ip, String action, String extra) {
        String body = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
                + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body>"
                + "<u:" + action + " xmlns:u=\"" + RC + "\"><InstanceID>0</InstanceID><Channel>Master</Channel>" + extra
                + "</u:" + action + "></s:Body></s:Envelope>";
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(controlUrl(ip)).openConnection();
            c.setConnectTimeout(2500);
            c.setReadTimeout(3500);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
            c.setRequestProperty("SOAPACTION", "\"" + RC + "#" + action + "\"");
            byte[] b = body.getBytes("UTF-8");
            c.setFixedLengthStreamingMode(b.length);
            OutputStream o = c.getOutputStream();
            o.write(b);
            o.close();
            int code = c.getResponseCode();
            String r = readAll(code >= 400 ? c.getErrorStream() : c.getInputStream());
            c.disconnect();
            return code == 200 ? r : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** The RenderingControl address from the TV's description (/dmr), the usual one when it cannot be read. */
    private static String controlUrl(String ip) {
        if (ip.equals(controlIp) && controlUrl != null) return controlUrl;
        String url = "http://" + ip + ":9197/upnp/control/RenderingControl1";
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("http://" + ip + ":9197/dmr").openConnection();
            c.setConnectTimeout(2500);
            c.setReadTimeout(3500);
            String d = readAll(c.getInputStream());
            c.disconnect();
            int i = d.indexOf(RC);
            if (i >= 0) {
                Matcher m = Pattern.compile("<controlURL>\\s*([^<\\s]+)\\s*</controlURL>").matcher(d);
                if (m.find(i)) {
                    String u = m.group(1);
                    url = u.startsWith("http") ? u : "http://" + ip + ":9197" + (u.startsWith("/") ? "" : "/") + u;
                }
            }
            controlIp = ip;
            controlUrl = url;
        } catch (Exception ignored) {
            // TV off / no description: try the usual address, learn the real one next time
        }
        return url;
    }

    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        in.close();
        return b.toString("UTF-8");
    }
}
