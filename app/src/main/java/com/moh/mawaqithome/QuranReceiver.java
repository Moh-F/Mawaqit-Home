package com.moh.mawaqithome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Fires {@link QuranSched#openLeadMs} before a scheduled Quran / adhkar item: brings the launcher to the front,
 * which then starts the reading at its exact time ("due").
 */
public class QuranReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        AppLog.init(ctx);
        long id = intent.getLongExtra("id", -1L);
        long now = System.currentTimeMillis();
        long due = intent.getLongExtra("due", now);
        AppLog.info("QURAN", "alarm fired for item " + id + ", reading in " + Math.max(0L, due - now) / 1000L + " s");
        WakeScheduler.prefs(ctx).edit().putLong(QuranSched.FIRED_KEY, due).apply();
        WakeUtil.wakeScreen(ctx, Math.max(0L, due - now) + 2 * 60_000L);
        try {
            Intent i = new Intent(ctx, MainActivity.class);
            i.putExtra("quran", id);
            i.putExtra("quran_at", now);
            i.putExtra("quran_due", due);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            org.json.JSONObject o = QuranSched.find(WakeScheduler.prefs(ctx), id);
            WakeUtil.bringToFront(ctx, i, o == null ? I18n.t("قراءة القرآن") : I18n.t("سوف تبدأ {0} بعد قليل", MainActivity.readingName(o)));
        } catch (Exception e) {
            AppLog.error("QURAN", "start failed", e);
        } finally {
            QuranSched.schedule(ctx, due);
        }
    }
}
