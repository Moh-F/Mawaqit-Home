package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

/**
 * Turns a Samsung Smart TV (Tizen, 2016+) on from standby before a prayer and opens Mawaqit Home on it.
 * A Tizen app cannot switch its own TV on, so an always-on Android device in the same home network does it:
 * HDMI-CEC from this device when it is plugged into the TV (Settings: "this device before the adhan" = HDMI-CEC) and/or
 * Wake-on-LAN (the TV must allow "Power On with Mobile" / network standby), then the TV's own REST API
 * (http://ip:8001/api/v2/) to launch the app. When the TV is already on (asked over HDMI-CEC, see {@link CecProbe},
 * or over the network), nothing happens: the TV app's own alarm brings it to the front at the adhan, and nobody's
 * film is interrupted or switched to this device.
 * Device-bound, never synced (keys stv_*).
 */
final class SamsungTv {
    /** Tizen app id of Mawaqit Home for Samsung TV (tizen/config.xml). */
    static final String APP_ID = "MwqtHomeTv.MawaqitHome";
    private static final java.util.regex.Pattern MAC = java.util.regex.Pattern.compile("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$");
    private static final java.util.regex.Pattern IP = java.util.regex.Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");

    private SamsungTv() { }

    static boolean on(SharedPreferences p) {
        return p.getBoolean("stv_on", false) && validIp(p.getString("stv_ip", ""));
    }

    /** Only private LAN addresses: this never knocks on the internet. */
    static boolean validIp(String ip) {
        java.util.regex.Matcher m = IP.matcher(ip == null ? "" : ip.trim());
        if (!m.matches()) return false;
        int a = Integer.parseInt(m.group(1)), b = Integer.parseInt(m.group(2));
        for (int i = 1; i <= 4; i++) if (Integer.parseInt(m.group(i)) > 255) return false;
        return a == 10 || (a == 172 && b >= 16 && b <= 31) || (a == 192 && b == 168);
    }

    static boolean validMac(String mac) {
        return mac != null && MAC.matcher(mac.trim()).matches();
    }

    /** Magic packet: 6 x 0xFF then the MAC 16 times. */
    static byte[] magicPacket(String mac) {
        String[] h = mac.trim().split("[:-]");
        byte[] m = new byte[6];
        for (int i = 0; i < 6; i++) m[i] = (byte) Integer.parseInt(h[i], 16);
        byte[] pkt = new byte[6 + 16 * 6];
        for (int i = 0; i < 6; i++) pkt[i] = (byte) 0xff;
        for (int r = 0; r < 16; r++) System.arraycopy(m, 0, pkt, 6 + r * 6, 6);
        return pkt;
    }

    /** The TV's device info, or null when it does not answer (off / deep standby / wrong address). */
    static JSONObject info(String ip) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("http://" + ip + ":8001/api/v2/").openConnection();
            c.setConnectTimeout(2500);
            c.setReadTimeout(3500);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            in.close();
            c.disconnect();
            return new JSONObject(b.toString("UTF-8"));
        } catch (Exception e) {
            return null;
        }
    }

    /** On = answers and is not in standby (2018+ models report PowerState; 2017 ones do not answer when off). */
    static boolean isOn(JSONObject info) {
        if (info == null) return false;
        JSONObject d = info.optJSONObject("device");
        return d == null || !"standby".equalsIgnoreCase(d.optString("PowerState", "on"));
    }

    /** Remembers the TV's MAC while it is on (needed to wake it later). */
    static void learnMac(SharedPreferences p, JSONObject info) {
        if (info == null) return;
        JSONObject d = info.optJSONObject("device");
        String mac = d == null ? "" : d.optString("wifiMac", "");
        if (validMac(mac) && !mac.equalsIgnoreCase(p.getString("stv_mac", ""))) {
            p.edit().putString("stv_mac", mac.toUpperCase(Locale.US)).apply();
            AppLog.info("STV", "TV MAC learned");
        }
    }

    static void sendWol(String ip, String mac) throws Exception {
        byte[] pkt = magicPacket(mac);
        DatagramSocket s = new DatagramSocket();
        try {
            s.setBroadcast(true);
            String bc = ip.substring(0, ip.lastIndexOf('.')) + ".255";
            for (String a : new String[]{"255.255.255.255", bc, ip})
                for (int port : new int[]{9, 7}) {
                    try {
                        s.send(new DatagramPacket(pkt, pkt.length, InetAddress.getByName(a), port));
                    } catch (Exception ignored) {
                    }
                }
        } finally {
            s.close();
        }
    }

    /** REST launch: POST /api/v2/applications/{id}. Returns the HTTP code, -1 when the TV does not answer. */
    static int launch(String ip) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("http://" + ip + ":8001/api/v2/applications/" + APP_ID).openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(3000);
            c.setReadTimeout(6000);
            c.setDoOutput(true);
            c.getOutputStream().write(new byte[0]);
            int code = c.getResponseCode();
            c.disconnect();
            return code;
        } catch (Exception e) {
            return -1;
        }
    }

    /**
     * Fallback launch through the TV's network remote (WebSocket ws://ip:8001, event ed.apps.launch), the way the
     * Samsung phone app opens apps. The TV may ask "Allow Mawaqit Home?" once. Returns "" on success, else the reason.
     */
    static String wsLaunch(String ip) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(ip, 8001), 3000);
            s.setSoTimeout(30_000);                                   // first time the TV waits for "Allow" on the remote
            OutputStream o = s.getOutputStream();
            InputStream in = s.getInputStream();
            byte[] k = new byte[16];
            new Random().nextBytes(k);
            String name = android.util.Base64.encodeToString("Mawaqit Home".getBytes("UTF-8"), android.util.Base64.NO_WRAP);
            o.write(("GET /api/v2/channels/samsung.remote.control?name=" + java.net.URLEncoder.encode(name, "UTF-8") + " HTTP/1.1\r\n"
                    + "Host: " + ip + ":8001\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                    + "Sec-WebSocket-Key: " + android.util.Base64.encodeToString(k, android.util.Base64.NO_WRAP) + "\r\n"
                    + "Sec-WebSocket-Version: 13\r\n\r\n").getBytes("UTF-8"));
            o.flush();
            String head = readHead(in);
            if (!head.startsWith("HTTP/1.1 101")) return "WS " + head.split("\r\n")[0];
            JSONObject first = new JSONObject(readText(in));
            String ev = first.optString("event");
            if (!"ms.channel.connect".equals(ev)) return "WS " + ev;
            JSONObject msg = new JSONObject().put("method", "ms.channel.emit").put("params", new JSONObject()
                    .put("event", "ed.apps.launch").put("to", "host")
                    .put("data", new JSONObject().put("appId", APP_ID).put("action_type", "DEEP_LINK")));
            writeText(o, msg.toString().getBytes("UTF-8"));
            Thread.sleep(800L);
            return "";
        } catch (Exception e) {
            return "WS " + e.getClass().getSimpleName();
        } finally {
            try {
                s.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static String readHead(InputStream in) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c, n = 0;
        while ((c = in.read()) >= 0 && b.size() < 8192) {
            b.write(c);
            n = (c == '\r' || c == '\n') ? n + 1 : 0;
            if (n == 4) break;
        }
        return b.toString("UTF-8");
    }

    private static int rd(InputStream in) throws Exception {
        int c = in.read();
        if (c < 0) throw new java.io.EOFException();
        return c;
    }

    /** One server frame (unmasked, not fragmented: the TV's short JSON messages). */
    private static String readText(InputStream in) throws Exception {
        rd(in);
        long len = rd(in) & 0x7f;
        if (len == 126) len = (rd(in) << 8) | rd(in);
        else if (len == 127) {
            len = 0;
            for (int i = 0; i < 8; i++) len = (len << 8) | rd(in);
        }
        if (len > 1 << 20) throw new Exception("frame too large");
        byte[] p = new byte[(int) len];
        for (int i = 0; i < p.length; i++) p[i] = (byte) rd(in);
        return new String(p, "UTF-8");
    }

    /** One masked client text frame (RFC 6455). */
    private static void writeText(OutputStream o, byte[] p) throws Exception {
        ByteArrayOutputStream f = new ByteArrayOutputStream();
        f.write(0x81);
        if (p.length < 126) f.write(0x80 | p.length);
        else {
            f.write(0x80 | 126);
            f.write(p.length >> 8);
            f.write(p.length & 0xff);
        }
        byte[] m = new byte[4];
        new Random().nextBytes(m);
        f.write(m);
        for (int i = 0; i < p.length; i++) f.write(p[i] ^ m[i & 3]);
        o.write(f.toByteArray());
        o.flush();
    }

    /**
     * Opens Mawaqit Home both ways (REST, then the network remote): on some models REST answers 200 but leaves an
     * HDMI input in front. Returns "✓ (REST 200, WS ✓)" style text; ✓ when at least one way was accepted.
     */
    static String openDetail(String ip) {
        int code = launch(ip);
        String ws = wsLaunch(ip);
        boolean ok = (code >= 200 && code <= 299) || ws.isEmpty();
        return (ok ? "✓" : "✗") + " (REST " + code + I18n.comma() + (ws.isEmpty() ? "WS ✓" : ws) + ")";
    }

    /** Any answer from the TV's address (a refused connection counts: the TV's network is up). Returns the port, or 0. */
    static int reachable(String ip) {
        for (int port : new int[]{8001, 8002, 9197, 7678, 26101}) {
            Socket s = new Socket();
            try {
                s.connect(new InetSocketAddress(ip, port), 1200);
                return port;
            } catch (java.net.ConnectException e) {
                String m = String.valueOf(e.getMessage());
                if (m.contains("ECONNREFUSED") || m.contains("refused")) return port;
            } catch (Exception ignored) {
            } finally {
                try {
                    s.close();
                } catch (Exception ignored) {
                }
            }
        }
        return 0;
    }

    /** What we know about the TV right now. */
    static final class State {
        boolean on;
        String how;
        JSONObject info;
        int cec = CecProbe.FAILED;
    }

    /**
     * Is the TV on? 1) HDMI-CEC power status when this device is plugged into the TV (asks the TV, switches nothing),
     * 2) the TV's network API (2017 models do not answer in standby, 2018+ report PowerState),
     * 3) any answer from the TV's address. Only when nothing says "on" is the TV treated as off.
     * Runs on a worker thread.
     */
    static State state(Context ctx, SharedPreferences p, String ip) {
        State s = new State();
        s.info = info(ip);
        learnMac(p, s.info);
        boolean cec = HaHook.cecOn(ctx, p);
        if (cec) s.cec = CecProbe.query(ctx);
        if (CecProbe.isOn(s.cec)) {
            s.on = true;
            s.how = "HDMI-CEC: " + CecProbe.label(s.cec);
        } else if (s.info != null && isOn(s.info)) {
            s.on = true;
            s.how = I18n.t("الشبكة: يعمل");
        } else if (CecProbe.isOff(s.cec)) {
            s.how = "HDMI-CEC: " + CecProbe.label(s.cec);
        } else if (s.info != null) {
            s.how = I18n.t("الشبكة: في وضع الاستعداد");
        } else {
            int port = reachable(ip);
            s.on = port > 0;
            s.how = (cec ? "HDMI-CEC: " + CecProbe.label(s.cec) + I18n.comma() : "")
                    + (s.on ? I18n.t("يرد على الشبكة (منفذ {0})", port) : I18n.t("لا يرد على الشبكة"));
        }
        return s;
    }

    /** Checks the TV now: on/off (HDMI-CEC and network) and the MAC (from the menu). Runs on a worker thread. */
    static String probe(Context ctx, SharedPreferences p) {
        String ip = p.getString("stv_ip", "").trim();
        if (!validIp(ip)) return I18n.t("عنوان غير صالح");
        State st = state(ctx, p, ip);
        JSONObject d = st.info == null ? null : st.info.optJSONObject("device");
        String name = d == null ? "" : d.optString("name", d.optString("modelName", ""));
        String r = (st.on ? I18n.t("✓ التلفاز يعمل") : I18n.t("التلفاز مطفأ")) + (name.isEmpty() ? "" : " — " + name) + " (" + st.how + ")";
        AppLog.info("STV", "probe " + ip + ": " + r);
        return r;
    }

    /**
     * Before a prayer (or from the test button): when the TV is already on, nothing happens (the TV app comes to the
     * front by itself at the adhan, and whatever is being watched on the TV is not switched to this device).
     * When it is off: wake it (HDMI-CEC "one touch play", repeated every 10 s until the TV reports "on" over CEC or
     * answers on the network; and/or Wake-on-LAN), then open Mawaqit Home on it.
     * The test button also opens the app when the TV is already on, so the launch can be checked by itself.
     */
    static void wakeAndOpen(final Context ctx, final String why) {
        final SharedPreferences p = WakeScheduler.prefs(ctx);
        if (!on(p)) return;
        final boolean test = why.startsWith("test");
        new Thread(() -> {
            String ip = p.getString("stv_ip", "").trim(), res;
            try {
                State st = state(ctx, p, ip);
                if (st.on) {
                    res = I18n.t("كان يعمل ({0}){1}", st.how, test ? I18n.t("، فتح التطبيق: {0}", openDetail(ip)) : I18n.t("، لا تشغيل ولا تبديل منفذ"));
                } else {
                    String mac = p.getString("stv_mac", "");
                    boolean cec = HaHook.cecOn(ctx, p), wol = validMac(mac);
                    if (!cec && !wol) {
                        res = I18n.t("مطفأ ({0})، MAC غير معروف ولا HDMI-CEC — افتح الإعداد مرة والتلفاز يعمل", st.how);
                    } else {
                        long t0 = System.currentTimeMillis(), end = t0 + 90_000L, nextCec = 0;
                        JSONObject up = null;
                        boolean cecUp = false;
                        while (System.currentTimeMillis() < end) {
                            long now = System.currentTimeMillis();
                            if (cec && now >= nextCec && now - t0 < 50_000L) {
                                WakeUtil.adbWake(ctx);
                                nextCec = now + 10_000L;
                            }
                            if (wol) sendWol(ip, mac);
                            Thread.sleep(3000L);
                            up = info(ip);
                            if (isOn(up)) break;
                            if (cec && CecProbe.isOn(CecProbe.query(ctx))) {
                                cecUp = true;
                                break;
                            }
                        }
                        long secs = (System.currentTimeMillis() - t0) / 1000;
                        if (cecUp) {                                      // awake: give its network a moment to answer
                            for (int k = 0; k < 10 && !isOn(up); k++) {
                                Thread.sleep(3000L);
                                up = info(ip);
                            }
                        }
                        learnMac(p, up);
                        if (!isOn(up)) {
                            res = cecUp
                                    ? I18n.t("استيقظ (HDMI-CEC) بعد {0} ث، لكن الشبكة لا ترد فلم يُفتح التطبيق من هنا (تطبيق التلفاز "
                        + "يظهر بنفسه عند الأذان)", secs)
                                    : I18n.t("مطفأ ({0})، لم يستيقظ خلال 90 ث{1}", st.how, cec ? " (HDMI-CEC" + (wol ? I18n.t(" + الشبكة)") : ")") : I18n.t(" (هل «Power On with Mobile» مفعّل؟)"));
                        } else {
                            AppLog.info("STV", why + ": TV awake after " + secs + " s");
                            Thread.sleep(6000L);                         // let the TV finish starting (and a CEC input switch land)
                            String r = openDetail(ip);
                            if (r.startsWith("✗")) {
                                Thread.sleep(5000L);
                                r = openDetail(ip);
                            }
                            if (r.startsWith("✓")) {                    // a late HDMI "active source" must not win
                                Thread.sleep(8000L);
                                openDetail(ip);
                                Thread.sleep(10_000L);
                                openDetail(ip);
                            }
                            res = I18n.t("كان مطفأ ({0})، استيقظ{1} بعد {2} ث، فتح التطبيق: {3}", st.how, cec ? " (HDMI-CEC)" : I18n.t(" (الشبكة)"), secs, r);
                        }
                    }
                }
            } catch (Exception e) {
                res = I18n.t("خطأ: {0}", e.getMessage());
                AppLog.error("STV", "wake failed", e);
            }
            AppLog.info("STV", why + " (" + ip + "): " + res);
            p.edit().putString("stv_last", why + " • " + res + " • " + String.format(Locale.US, "%tR", Calendar.getInstance())).apply();
        }, "samsung-wake").start();
    }
}
