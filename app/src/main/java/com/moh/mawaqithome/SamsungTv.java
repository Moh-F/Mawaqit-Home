package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.Calendar;
import java.util.Locale;

/**
 * Turns a Samsung Smart TV (Tizen, 2016+) on from standby before a prayer and opens Mawaqit Home on it.
 * A Tizen app cannot switch its own TV on, so an always-on Android device in the same home network does it:
 * HDMI-CEC from this device when it is plugged into the TV (Settings: "this device before the adhan" = HDMI-CEC) and/or
 * Wake-on-LAN (the TV must allow "Power On with Mobile" / network standby), then the TV's own REST API
 * (http://ip:8001/api/v2/) to launch the app. When the TV is already on, nothing happens: the TV app's own
 * alarm brings it to the front at the adhan, and nobody's film is interrupted minutes early.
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

    /** Checks the address now: on/off and the MAC (from the menu). Runs on a worker thread. */
    static String probe(SharedPreferences p) {
        String ip = p.getString("stv_ip", "").trim();
        if (!validIp(ip)) return "عنوان غير صالح";
        JSONObject i = info(ip);
        if (i == null) return "لا يرد (مطفأ أو العنوان خطأ)";
        learnMac(p, i);
        JSONObject d = i.optJSONObject("device");
        String name = d == null ? "" : d.optString("name", d.optString("modelName", ""));
        return "✓ " + (name.isEmpty() ? "تلفاز Samsung" : name) + (isOn(i) ? " — يعمل" : " — في وضع الاستعداد");
    }

    /** Before a prayer (or from the test button): wake the TV if it is off, then open Mawaqit Home on it. */
    static void wakeAndOpen(final Context ctx, final String why) {
        final SharedPreferences p = WakeScheduler.prefs(ctx);
        if (!on(p)) return;
        new Thread(() -> {
            String ip = p.getString("stv_ip", "").trim(), res;
            try {
                JSONObject i = info(ip);
                learnMac(p, i);
                if (isOn(i)) {
                    res = "كان يعمل، لا شيء";
                } else {
                    String mac = p.getString("stv_mac", "");
                    boolean cec = HaHook.cecOn(ctx, p), wol = validMac(mac);
                    if (cec) WakeUtil.adbWake(ctx);                  // HDMI-CEC from this device (one press, no repeats)
                    if (!cec && !wol) {
                        res = "MAC غير معروف ولا HDMI-CEC — افتح الإعداد مرة والتلفاز يعمل";
                    } else {
                        long end = System.currentTimeMillis() + 60_000L;
                        JSONObject up = null;
                        while (System.currentTimeMillis() < end) {
                            if (wol) sendWol(ip, mac);
                            Thread.sleep(3000L);
                            up = info(ip);
                            if (isOn(up)) break;
                        }
                        learnMac(p, up);
                        if (!isOn(up)) {
                            res = "لم يستيقظ خلال 60 ث" + (cec ? " (HDMI-CEC" + (wol ? " + الشبكة)" : ")") : " (هل «Power On with Mobile» مفعّل؟)");
                        } else {
                            Thread.sleep(6000L);                         // let the TV finish starting (and CEC switch its input)
                            int code = launch(ip);
                            if (code < 200 || code > 299) {
                                Thread.sleep(5000L);
                                code = launch(ip);
                            }
                            Thread.sleep(8000L);                         // a late HDMI "active source" must not win
                            if (code >= 200 && code <= 299) launch(ip);
                            res = "استيقظ" + (cec ? " (HDMI-CEC)" : " (الشبكة)") + "، فتح التطبيق: " + (code >= 200 && code <= 299 ? "✓" : "HTTP " + code);
                        }
                    }
                }
            } catch (Exception e) {
                res = "خطأ: " + e.getMessage();
                AppLog.error("STV", "wake failed", e);
            }
            AppLog.info("STV", why + ": " + res);
            p.edit().putString("stv_last", why + " • " + res + " • " + String.format(Locale.US, "%tR", Calendar.getInstance())).apply();
        }, "samsung-wake").start();
    }
}
