package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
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

    /** A helper device is paired and in use. */
    static boolean helperOn(Context c) {
        SharedPreferences p = prefs(c);
        return p.getBoolean("br_use", false) && p.getString("br_code", "").length() == 8;
    }

    /** The way without a second device ({@link AdbLoop}) is in use. */
    static boolean loopOn(Context c) {
        return prefs(c).getBoolean("br_loop", false);
    }

    static boolean on(Context c) {
        return loopOn(c) || helperOn(c);
    }

    /** On, and the last connection worked: callers may choose ADB over their other routes. */
    static boolean ready(Context c) {
        return on(c) && prefs(c).getBoolean("br_ok", false);
    }

    private static final int OWN = 0, OWN_ALL = 1, HELPER = 2;                    // the ways; +10 = greeting like a computer
    private static final String[] NAMES = {"own way", "own way, all apps", "helper"};

    /** Blocking; called by {@link AdbShell} on its worker thread. Tries what worked last, then every other way. */
    static MiniAdb connect(Context c, MiniAdb.Keys keys) throws Exception {
        SharedPreferences p = prefs(c);
        List<Integer> ways = new ArrayList<>();
        int best = p.getInt("br_way", -1);
        if (loopOn(c)) ways.addAll(Arrays.asList(OWN, OWN + 10, OWN_ALL, OWN_ALL + 10));
        if (helperOn(c)) ways.addAll(Arrays.asList(HELPER, HELPER + 10));
        if (ways.remove((Integer) best)) ways.add(0, best);
        Exception last = null;
        int dead = -1;                                                            // a way that did not even reach adbd
        for (int w : ways) {
            if (w % 10 == dead) continue;
            String name = NAMES[w % 10] + (w >= 10 ? ", like a computer" : "");
            try {
                MiniAdb a = way(c, p, w, name, keys);
                p.edit().putInt("br_way", w).putBoolean("br_ok", true).putBoolean("br_paired", true).remove("br_err").apply();
                return a;
            } catch (Exception e) {
                AppLog.info("BRIDGE", name + ": no connection: " + e);
                if (!(e instanceof MiniAdb.HungUp)) dead = w % 10;
                if (rank(e) >= rank(last)) last = e;
                if (e instanceof MiniAdb.NotAllowed) break;                       // adbd answers: another way would not help
            }
        }
        p.edit().putBoolean("br_ok", false).putString("br_err", explain(last)).apply();
        throw last;
    }

    /** Which failure to show: the one that got furthest. */
    private static int rank(Exception e) {
        return e == null ? -1 : e instanceof MiniAdb.NotAllowed ? 3 : e instanceof MiniAdb.HungUp ? 2
                : e instanceof AdbRelay.Refused ? 1 : 0;
    }

    private static MiniAdb way(final Context c, SharedPreferences p, int w, String name, MiniAdb.Keys keys) throws Exception {
        if (w % 10 == HELPER) return MiniAdb.over(open(c, p), name, keys, mayAsk, w >= 10);
        try {
            MiniAdb a = MiniAdb.over(AdbLoop.open(c, 5555, w % 10 == OWN_ALL), name, keys, mayAsk, w >= 10);
            a.onClose = () -> AdbLoop.end(c);
            return a;
        } catch (Exception e) {
            AdbLoop.end(c);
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
        if (e instanceof MiniAdb.HungUp) return "الفاير ستيك أغلق الاتصال قبل أن يعرض نافذة الموافقة. أطفئ «تصحيح ADB»، أعد تشغيل الجهاز، فعّله من جديد ثم أعد المحاولة.";
        if (String.valueOf(e.getMessage()).contains("VPN")) return "لم يفتح الاتصال الداخلي. إذا كان على الجهاز برنامج VPN يعمل فأوقفه ثم أعد المحاولة.";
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
