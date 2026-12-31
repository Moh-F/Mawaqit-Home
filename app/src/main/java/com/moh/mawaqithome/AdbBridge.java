package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * ADB on a Fire Stick, whose adbd hangs up on the device's own address: the connection goes through {@link AdbLoop}.
 * All settings ("br_*") belong to one device and are never synced.
 */
final class AdbBridge {
    private AdbBridge() { }

    /** Only while the user is setting it up: the system may show its "Allow USB debugging?" window. */
    static volatile boolean mayAsk;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("cfg", Context.MODE_PRIVATE);
    }

    static boolean on(Context c) {
        return prefs(c).getBoolean("br_loop", false);
    }

    /** On, and the last connection worked: callers may choose ADB over their other routes. */
    static boolean ready(Context c) {
        return on(c) && prefs(c).getBoolean("br_ok", false);
    }

    /** 2.2.1 could also go through a second device; Moh had that way removed. Its pairing codes go too. */
    static void forgetHelper(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.contains("br_share") && !p.contains("br_share_code") && !p.contains("br_code")) return;
        p.edit().remove("br_share").remove("br_share_code").remove("br_use").remove("br_code").remove("br_host").apply();
    }

    private static final int OWN = 0, OWN_ALL = 1;                                // the ways; +10 = greeting like a computer
    private static final String[] NAMES = {"own way", "own way, all apps"};

    /** Blocking; called by {@link AdbShell} on its worker thread. Tries what worked last, then every other way. */
    static MiniAdb connect(Context c, MiniAdb.Keys keys) throws Exception {
        SharedPreferences p = prefs(c);
        List<Integer> ways = new ArrayList<>(Arrays.asList(OWN, OWN + 10, OWN_ALL, OWN_ALL + 10));
        Integer best = p.getInt("br_way", -1);
        if (ways.remove(best)) ways.add(0, best);
        Exception last = null;
        int dead = -1;                                                            // a way that did not even reach adbd
        for (int w : ways) {
            if (w % 10 == dead) continue;
            String name = NAMES[w % 10] + (w >= 10 ? ", like a computer" : "");
            try {
                MiniAdb a = way(c, w, name, keys);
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
        return e == null ? -1 : e instanceof MiniAdb.NotAllowed ? 2 : e instanceof MiniAdb.HungUp ? 1 : 0;
    }

    private static MiniAdb way(final Context c, int w, String name, MiniAdb.Keys keys) throws Exception {
        try {
            MiniAdb a = MiniAdb.over(AdbLoop.open(c, 5555, w % 10 == OWN_ALL), name, keys, mayAsk, w >= 10);
            a.onClose = () -> AdbLoop.end(c);
            return a;
        } catch (Exception e) {
            AdbLoop.end(c);
            throw e;
        }
    }

    /** Tries again quietly after a failure; never shows the system's window. */
    static void retry(Context c) {
        SharedPreferences p = prefs(c);
        if (!on(c) || !AdbShell.selfBlocked(c) || p.getBoolean("br_ok", false) || !p.getBoolean("br_paired", false)) return;
        AdbShell.run(c, "echo connected", null);
    }

    private static String explain(Exception e) {
        if (e instanceof MiniAdb.NotAllowed) return I18n.t("لم تتم الموافقة الدائمة على نافذة «Allow USB debugging?». أوقف الجسر وشغّله من جديد واختر "
                        + "«Always allow».");
        if (e instanceof MiniAdb.HungUp) return I18n.t("الفاير ستيك أغلق الاتصال قبل أن يعرض نافذة الموافقة. أطفئ «تصحيح ADB» 5 ثوانٍ، فعّله من "
                        + "جديد ثم أعد المحاولة. إذا بقي يرفض، أعد تشغيل الجهاز وكرّر ذلك.");
        if (String.valueOf(e.getMessage()).contains("VPN")) return I18n.t("لم يفتح الاتصال الداخلي. إذا كان على الجهاز برنامج VPN يعمل فأوقفه ثم أعد المحاولة.");
        return I18n.t("لم يصل رد من الجهاز. تأكد أن «تصحيح ADB» مفعّل في خيارات المطوّر ثم أعد المحاولة.");
    }
}
