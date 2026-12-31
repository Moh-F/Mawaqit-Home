package com.moh.mawaqithome;

import android.content.Context;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asks the TV over HDMI-CEC whether it is on (&lt;Give Device Power Status&gt;), without switching its input.
 * An app may not use the HDMI-CEC API, but the shell user may (android.permission.HDMI_CEC), so {@link #query}
 * runs {@link #main} as the shell user through this device's own adb: app_process loads this class from our APK
 * and calls HdmiPlaybackClient.queryDisplayStatus by reflection. Printed: "CEC_POWER=n" where n is
 * 0 on, 1 standby, 2 turning on, 3 turning off, -1 no answer (from Android), -9 the query itself failed.
 */
public final class CecProbe {
    static final int ON = 0, STANDBY = 1, TO_ON = 2, TO_STANDBY = 3, UNKNOWN = -1, FAILED = -9;
    private static final Pattern OUT = Pattern.compile("CEC_POWER=(-?\\d+)");

    private CecProbe() { }

    /** Runs on a worker thread (blocks up to ~15 s). Returns one of the constants above. */
    static int query(Context ctx) {
        String apk = ctx.getApplicationInfo().sourceDir;
        String cmd = "CLASSPATH=" + apk + " app_process /system/bin " + CecProbe.class.getName();
        String[] r = null;
        int st = FAILED;
        for (int k = 0; k < 2 && st == FAILED; k++) {                // one retry: a dropped adb stream is not an answer
            r = AdbShell.runSync(ctx, cmd, 15_000L);
            Matcher m = OUT.matcher(r[1]);
            if (m.find()) st = Integer.parseInt(m.group(1));
        }
        AppLog.info("CEC", "TV power status: " + st + " (" + label(st) + ")"
                + (st == FAILED ? " — " + r[1].trim().replace('\n', ' ') : ""));
        return st;
    }

    static boolean isOn(int st) {
        return st == ON || st == TO_ON;
    }

    static boolean isOff(int st) {
        return st == STANDBY || st == TO_STANDBY;
    }

    static String label(int st) {
        switch (st) {
            case ON: return I18n.t("يعمل");
            case STANDBY: return I18n.t("استعداد (مطفأ)");
            case TO_ON: return I18n.t("يشتغل الآن");
            case TO_STANDBY: return I18n.t("ينطفئ الآن");
            case UNKNOWN: return I18n.t("لا يرد");
            default: return I18n.t("تعذّر الفحص");
        }
    }

    /** Entry point for app_process (shell user). */
    public static void main(String[] args) {
        int st = FAILED;
        String err = "";
        try {
            Object binder = Class.forName("android.os.ServiceManager")
                    .getMethod("getService", String.class).invoke(null, "hdmi_control");
            if (binder == null) throw new Exception("no hdmi_control service");
            Class<?> svcC = Class.forName("android.hardware.hdmi.IHdmiControlService");
            Object svc = Class.forName("android.hardware.hdmi.IHdmiControlService$Stub")
                    .getMethod("asInterface", android.os.IBinder.class).invoke(null, binder);
            Class<?> mgrC = Class.forName("android.hardware.hdmi.HdmiControlManager");
            java.lang.reflect.Constructor<?> k = mgrC.getDeclaredConstructor(svcC);
            k.setAccessible(true);
            Object mgr = k.newInstance(svc);
            Object pc = mgrC.getMethod("getPlaybackClient").invoke(mgr);
            if (pc == null) throw new Exception("not an HDMI playback device");
            Class<?> cbC = Class.forName("android.hardware.hdmi.HdmiPlaybackClient$DisplayStatusCallback");
            final int[] res = {FAILED};
            final CountDownLatch done = new CountDownLatch(1);
            Object cb = Proxy.newProxyInstance(CecProbe.class.getClassLoader(), new Class<?>[]{cbC}, (proxy, m, a) -> {
                switch (m.getName()) {
                    case "onComplete":
                        res[0] = (Integer) a[0];
                        done.countDown();
                        return null;
                    case "hashCode": return System.identityHashCode(proxy);
                    case "equals": return proxy == a[0];
                    case "toString": return "CecProbe";
                    default: return null;
                }
            });
            pc.getClass().getMethod("queryDisplayStatus", cbC).invoke(pc, cb);
            if (!done.await(10, TimeUnit.SECONDS)) throw new Exception("no callback in 10 s");
            st = res[0];
        } catch (Throwable t) {
            Throwable c = t instanceof InvocationTargetException && t.getCause() != null ? t.getCause() : t;
            err = c.getClass().getSimpleName() + ": " + c.getMessage();
        }
        System.out.println("CEC_POWER=" + st + (err.isEmpty() ? "" : " ERR " + err));
        System.out.flush();
        System.exit(0);
    }
}
