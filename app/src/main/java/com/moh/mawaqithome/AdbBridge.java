package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.Enumeration;
import java.util.List;

/**
 * ADB bridge: a Fire Stick reaches its own adbd through Mawaqit Home on another device at home (see {@link AdbRelay}).
 * All settings ("br_*") belong to one device and are never synced; both codes are kept out of backups.
 */
final class AdbBridge {
    private AdbBridge() { }

    private static final long FIND_EVERY_MS = 10 * 60_000L;
    private static AdbRelay relay;
    private static String relayCode = "";
    private static long lastFind;
    /** Only while the user is pairing: the system may show its "Allow USB debugging?" window. */
    static volatile boolean mayAsk;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("cfg", Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------------ helper device

    static boolean sharing(Context c) {
        return prefs(c).getBoolean("br_share", false);
    }

    static String shareCode(Context c) {
        String s = prefs(c).getString("br_share_code", "");
        if (s.length() != 8) s = newShareCode(c);
        return s;
    }

    static String newShareCode(Context c) {
        String s = AdbRelay.newCode();
        prefs(c).edit().putString("br_share_code", s).apply();
        return s;
    }

    /** Starts or stops the relay to match the setting. */
    static synchronized void sync(Context c) {
        boolean on = sharing(c);
        String code = on ? shareCode(c) : "";
        if (relay != null && (!on || !code.equals(relayCode) || !relay.running())) {
            relay.stop();
            relay = null;
            AppLog.info("BRIDGE", "relay stopped");
        }
        if (!on || relay != null) return;
        AdbRelay r = new AdbRelay(code, 5555, false, s -> AppLog.info("BRIDGE", s));
        try {
            r.start(AdbRelay.PORT);
            relay = r;
            relayCode = code;
            AppLog.info("BRIDGE", "relay on, port " + AdbRelay.PORT);
        } catch (IOException e) {
            AppLog.info("BRIDGE", "relay could not start: " + e);
        }
    }

    static synchronized boolean relayRunning() {
        return relay != null && relay.running();
    }

    // -------------------------------------------------------------- Fire Stick

    /** The user paired this device and left the bridge on. */
    static boolean on(Context c) {
        SharedPreferences p = prefs(c);
        return p.getBoolean("br_use", false) && p.getString("br_code", "").length() == 8;
    }

    /** On, and the last connection worked: callers may choose ADB over their other routes. */
    static boolean ready(Context c) {
        return on(c) && prefs(c).getBoolean("br_ok", false);
    }

    /** Blocking; called by {@link AdbShell} on its worker thread. */
    static MiniAdb connect(Context c, MiniAdb.Keys keys) throws Exception {
        SharedPreferences p = prefs(c);
        try {
            MiniAdb a = MiniAdb.over(open(c, p), "bridge", keys, mayAsk);
            p.edit().putBoolean("br_ok", true).putBoolean("br_paired", true).remove("br_err").apply();
            return a;
        } catch (Exception e) {
            p.edit().putBoolean("br_ok", false).putString("br_err", explain(e)).apply();
            AppLog.info("BRIDGE", "no connection: " + e);
            throw e;
        }
    }

    private static Socket open(Context c, SharedPreferences p) throws IOException {
        String code = p.getString("br_code", ""), host = p.getString("br_host", "");
        IOException last = new IOException("no helper found");
        if (!host.isEmpty()) {
            try {
                return AdbRelay.open(host, AdbRelay.PORT, code);
            } catch (AdbRelay.Refused e) {
                if (!mayAsk || !"code".equals(e.reason)) throw e;
                last = e;                                          // pairing with another helper: search again
            } catch (IOException e) {
                last = e;                                          // off, asleep, or it has a new address
            }
        }
        long now = android.os.SystemClock.elapsedRealtime();
        if (!mayAsk && lastFind > 0 && now - lastFind < FIND_EVERY_MS) throw last;
        lastFind = now;
        List<String> found = AdbRelay.find(localIp(), AdbRelay.PORT);
        AppLog.info("BRIDGE", "helpers found: " + found.size());
        for (String h : found) {
            if (h.equals(host)) continue;
            try {
                Socket s = AdbRelay.open(h, AdbRelay.PORT, code);
                p.edit().putString("br_host", h).apply();
                return s;
            } catch (IOException e) {
                last = e;
            }
        }
        throw last;
    }

    /** Tries again quietly after a failure (helper was off or away); never shows the system's window. */
    static void retry(Context c) {
        SharedPreferences p = prefs(c);
        if (!on(c) || !AdbShell.selfBlocked(c) || p.getBoolean("br_ok", false) || !p.getBoolean("br_paired", false)) return;
        AdbShell.run(c, "echo connected", null);
    }

    static String explain(Exception e) {
        if (e instanceof AdbRelay.Refused) {
            switch (((AdbRelay.Refused) e).reason) {
                case "code": return "الرمز غير صحيح. اقرأه من جديد من الجهاز المساعد.";
                case "adb": return "«تصحيح ADB» مطفأ على هذا الجهاز. فعّله من خيارات المطوّر.";
                default: return "محاولات كثيرة برمز خاطئ. انتظر 10 دقائق ثم أعد المحاولة.";
            }
        }
        if (e instanceof MiniAdb.NotAllowed) return "لم تتم الموافقة الدائمة على نافذة «Allow USB debugging?». اضغط «ربط» من جديد واختر «Always allow».";
        if (e instanceof java.net.SocketTimeoutException && mayAsk) return "لم يصل رد. إذا ظهرت نافذة «Allow USB debugging?» فوافق عليها ثم أعد المحاولة.";
        return "لا يوجد جهاز مساعد متاح. تأكد أنه يعمل، وعلى نفس الشبكة، و«مساعدة الفاير ستيك» مفعّلة فيه.";
    }

    static String localIp() {
        try {
            Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            while (nis != null && nis.hasMoreElements()) {
                NetworkInterface n = nis.nextElement();
                if (n.isLoopback() || !n.isUp() || n.isPointToPoint()) continue;       // a VPN is not the home network
                Enumeration<InetAddress> as = n.getInetAddresses();
                while (as.hasMoreElements()) {
                    InetAddress a = as.nextElement();
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
