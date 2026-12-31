package com.moh.mawaqithome;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;
import java.util.Locale;

/**
 * Home Assistant link: posts small JSON events to a webhook (prayer soon, adhan start/end, iqama, Quran…), so a Home
 * Assistant automation can turn the TV on, switch its HDMI input, mute other speakers, etc.
 */
public final class HaHook {
    private HaHook() {}

    static final String[] KEYS = {"fajr", "dhuhr", "asr", "maghrib", "isha"};
    static final String[] NAMES = {I18n.ar("الفجر"), I18n.ar("الظهر"), I18n.ar("العصر"), I18n.ar("المغرب"), I18n.ar("العشاء")};

    static boolean on(SharedPreferences p) {
        return p.getBoolean("ha_on", false) && p.getString("ha_url", "").startsWith("http");
    }

    /** Alexa route: a Virtual Smart Home "URL Routine Trigger" link, opened shortly before each prayer. */
    static boolean alexaOn(Context ctx, SharedPreferences p) {
        return p.getString("alexa_url", "").startsWith("http") && (Platform.tvMode(ctx) & 2) != 0;
    }

    /** HDMI-CEC route (Google TV / Android TV with working self-ADB): wake + "one touch play" switches the TV to us. */
    static boolean cecOn(Context ctx, SharedPreferences p) {
        return Platform.canCec(ctx) && (Platform.tvMode(ctx) & 1) != 0;
    }

    /** Seconds before the prayer; a Samsung TV woken from standby needs up to ~2 min to answer and open the app. */
    static long lead(SharedPreferences p) {
        int s = Math.max(10, Math.min(900, p.getInt(on(p) ? "ha_lead" : "alexa_lead", 60)));
        if (SamsungTv.on(p)) s = Math.max(s, 120);
        return s * 1000L;
    }

    static void fireCec(Context ctx, String why) {
        AppLog.info("CEC", "wake + one touch play (" + why + ")");
        WakeUtil.wakeScreen(ctx, 3 * 60_000L);
        WakeUtil.adbClaimInput(ctx);                                   // repeated: wins against another HDMI device
        WakeScheduler.prefs(ctx).edit().putString("cec_last", why + " • " + String.format(Locale.US, "%tR", Calendar.getInstance())).apply();
    }

    static void fireAlexa(final Context ctx, final String why) {
        final SharedPreferences p = WakeScheduler.prefs(ctx);
        if (!alexaOn(ctx, p)) return;
        final String url = p.getString("alexa_url", "");
        new Thread(() -> {
            int code = -1;
            for (int attempt = 1; attempt <= 3 && code != 200; attempt++) {      // the stick may just be waking up
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(10000);
                    c.setRequestProperty("User-Agent", "MawaqitHome");
                    code = c.getResponseCode();
                    c.disconnect();
                } catch (Exception e) {
                    AppLog.error("ALEXA", "attempt " + attempt + " failed", e);
                    try {
                        Thread.sleep(4000L);
                    } catch (InterruptedException ignored) {
                    }
                }
            }
            AppLog.info("ALEXA", "routine trigger (" + why + ") -> HTTP " + code);
            p.edit().putString("alexa_last", why + " • HTTP " + code + " • "
                    + String.format(Locale.US, "%tR", Calendar.getInstance())).apply();
        }).start();
    }

    static String deviceName(SharedPreferences p) {
        String n = p.getString("sync_name", "");
        return n.isEmpty() ? (Build.MANUFACTURER + " " + Build.MODEL).trim() : n;
    }

    /** Sends one event in the background. extra may be null. */
    static void send(final Context ctx, final String event, final int prayer, final JSONObject extra) {
        final SharedPreferences p = WakeScheduler.prefs(ctx);
        if (!on(p) || !p.getBoolean("ha_ev_" + event, true)) return;
        final String url = p.getString("ha_url", "");
        new Thread(() -> {
            try {
                JSONObject o = extra != null ? extra : new JSONObject();
                o.put("event", event);
                o.put("device", deviceName(p));
                o.put("ts", System.currentTimeMillis() / 1000L);
                if (prayer >= 0 && prayer < 5) {
                    o.put("prayer", KEYS[prayer]);
                    o.put("prayer_ar", NAMES[prayer]);
                    o.put("friday", prayer == 1 && Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY);
                }
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(6000);
                c.setReadTimeout(6000);
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] b = o.toString().getBytes("UTF-8");
                try (OutputStream os = c.getOutputStream()) {
                    os.write(b);
                }
                int code = c.getResponseCode();
                c.disconnect();
                AppLog.info("HA", event + " -> HTTP " + code);
                p.edit().putString("ha_last", event + " • HTTP " + code + " • "
                        + String.format(Locale.US, "%tR", Calendar.getInstance())).apply();
            } catch (Exception e) {
                AppLog.error("HA", "send " + event + " failed", e);
                p.edit().putString("ha_last", I18n.t("{0} • فشل: {1}", event, e.getClass().getSimpleName())).apply();
            }
        }).start();
    }

    /** Arms the "prayer_soon" alarm a little before the next prayer. */
    static void schedule(Context ctx) {
        try {
            SharedPreferences p = WakeScheduler.prefs(ctx);
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            Intent i = new Intent(ctx, Receiver.class);
            boolean ha = on(p) && p.getBoolean("ha_ev_prayer_soon", true);
            if (!ha && !alexaOn(ctx, p) && !cecOn(ctx, p) && !SamsungTv.on(p)) {
                am.cancel(PendingIntent.getBroadcast(ctx, 10, i, PendingIntent.FLAG_UPDATE_CURRENT));
                return;
            }
            long lead = lead(p);
            long now = System.currentTimeMillis(), best = Long.MAX_VALUE;
            int bi = -1;
            for (int d = 0; d <= 1; d++) {
                Calendar c = Calendar.getInstance();
                c.set(Calendar.HOUR_OF_DAY, 0);
                c.set(Calendar.MINUTE, 0);
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                c.add(Calendar.DAY_OF_YEAR, d);
                int[] t = WakeScheduler.loadFor(p, d);
                if (t == null) continue;
                for (int k = 0; k < 5; k++) {
                    long at = c.getTimeInMillis() + (long) t[k] * 60_000L;
                    if (at - lead > now + 1000L && at < best) {
                        best = at;
                        bi = k;
                    }
                }
            }
            if (bi < 0) {
                PendingIntent stale = PendingIntent.getBroadcast(ctx, 10, i, PendingIntent.FLAG_UPDATE_CURRENT);
                am.cancel(stale);
                stale.cancel();
                return;
            }
            i.putExtra("idx", bi);
            i.putExtra("at", best);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 10, i, PendingIntent.FLAG_UPDATE_CURRENT);
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best - lead, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, best - lead, pi);
        } catch (Exception e) {
            AppLog.error("HA", "schedule failed", e);
        }
    }

    /** Arms the "prayer soon" event for a given time (used by the 2-minute adhan test). */
    static void armFor(Context ctx, int idx, long prayerAt) {
        try {
            SharedPreferences p = WakeScheduler.prefs(ctx);
            if (!on(p) && !alexaOn(ctx, p) && !cecOn(ctx, p) && !SamsungTv.on(p)) return;
            long lead = lead(p);
            long fire = Math.max(System.currentTimeMillis() + 2000L, prayerAt - lead);
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            Intent i = new Intent(ctx, Receiver.class).putExtra("idx", idx).putExtra("at", prayerAt);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 10, i, PendingIntent.FLAG_UPDATE_CURRENT);
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fire, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, fire, pi);
            AppLog.info("HA", "test: TV wake event armed " + (fire - System.currentTimeMillis()) / 1000 + " s from now");
        } catch (Exception e) {
            AppLog.error("HA", "armFor failed", e);
        }
    }

    public static class Receiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            AppLog.init(ctx);
            int idx = intent.getIntExtra("idx", -1);
            long at = intent.getLongExtra("at", 0L);
            try {
                JSONObject x = new JSONObject();
                x.put("in_seconds", Math.max(0, (at - System.currentTimeMillis()) / 1000L));
                x.put("time", String.format(Locale.US, "%tR", at));
                send(ctx, "prayer_soon", idx, x);
                fireAlexa(ctx, "prayer " + idx);
                // Samsung TV app shows the adhan: wake the TV (CEC / WoL) and open the app on it, never grab the input
                if (SamsungTv.on(WakeScheduler.prefs(ctx))) SamsungTv.wakeAndOpen(ctx, "prayer " + idx);
                else if (cecOn(ctx, WakeScheduler.prefs(ctx))) fireCec(ctx, "prayer " + idx);
            } catch (Exception ignored) {
            }
            schedule(ctx);
        }
    }
}
