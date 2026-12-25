package com.moh.mawaqithome;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.provider.Settings;

/**
 * Keeps the app's network working while it is in the background or the screen is off.
 *
 * Android cuts the network of background apps (Doze, app standby, Samsung "sleeping apps") and Wi-Fi may go to sleep
 * with the screen. A foreground service keeps the process in a state the system lets onto the network, and a Wi-Fi
 * lock keeps the radio awake, so prayer times, weather, sync and logs stay current and the page does not open with
 * "no internet". The adhan itself never waits for the network: it plays from files on the device.
 */
public class KeepAlive extends Service {
    private static final int NOTE_ID = 4402;
    private static final String CH = "keep";
    private WifiManager.WifiLock wifiLock;

    /** Starts or stops the service to match the setting ("bg_keep", on by default). */
    public static void sync(Context ctx) {
        Context c = ctx.getApplicationContext();
        Intent i = new Intent(c, KeepAlive.class);
        try {
            if (WakeScheduler.prefs(c).getBoolean("bg_keep", true)) {
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
                else c.startService(i);
            } else {
                c.stopService(i);
            }
        } catch (Exception e) {
            AppLog.error("KEEP", "start/stop failed", e);
        }
    }

    /** True when the system does not put this app to sleep for battery saving. */
    public static boolean batteryExempt(Context c) {
        if (Build.VERSION.SDK_INT < 23) return true;
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
        } catch (Exception e) {
            return true;
        }
    }

    /** Opens the system prompt "let the app always run in the background". Returns false if there is none. */
    public static boolean askBatteryExempt(Context c) {
        if (Build.VERSION.SDK_INT < 23) return false;
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    android.net.Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Exception e) {
            try {
                Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
                return true;
            } catch (Exception e2) {
                AppLog.info("KEEP", "no battery-optimisation screen on this device");
                return false;
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        AppLog.init(this);
        try {
            startForeground(NOTE_ID, note());
        } catch (Exception e) {
            AppLog.error("KEEP", "startForeground failed", e);
            stopSelf();
            return;
        }
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "MawaqitHome:net");
                wifiLock.setReferenceCounted(false);
                wifiLock.acquire();
            }
        } catch (Exception e) {
            AppLog.error("KEEP", "wifi lock failed", e);
        }
        AdbBridge.sync(this);
        AppLog.info("KEEP", "background network service on (battery exempt: " + batteryExempt(this) + ")");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        try {
            if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
        } catch (Exception ignored) {
        }
        AppLog.info("KEEP", "background network service off");
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private Notification note() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CH) == null) {
            NotificationChannel c = new NotificationChannel(CH, "تشغيل بالخلفية", NotificationManager.IMPORTANCE_MIN);
            c.setSound(null, null);
            c.setShowBadge(false);
            nm.createNotificationChannel(c);
        }
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 22, open, PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH)
                : new Notification.Builder(this);
        b.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Mawaqit Home")
                .setContentText("يعمل بالخلفية: الأذان في وقته والإنترنت متصل")
                .setContentIntent(pi)
                .setOngoing(true);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_MIN);
        return b.build();
    }
}
