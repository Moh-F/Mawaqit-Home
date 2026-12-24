package com.moh.mawaqithome;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

public class WakeSchedulerTest {

    private final Map<String, Object> stored = new HashMap<>();
    private final SharedPreferences prefs = (SharedPreferences) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{SharedPreferences.class}, (p, m, a) -> stored.containsKey(a[0]) ? stored.get(a[0]) : a[1]);

    /** The same day in every month, so that the test holds on any date. */
    private static String calendar() {
        StringBuilder month = new StringBuilder("{");
        for (int d = 1; d <= 31; d++)
            month.append(d > 1 ? "," : "").append("\"").append(d).append("\":[\"06:31\",\"08:22\",\"12:33\",\"14:22\",\"16:40\",\"18:10\"]");
        month.append("}");
        StringBuilder all = new StringBuilder("[");
        for (int m = 0; m < 12; m++) all.append(m > 0 ? "," : "").append(month);
        return all.append("]").toString();
    }

    @Test public void noAdhanBeforeAMosqueIsChosen() {
        stored.put("mq_url", MainActivity.DEFAULT_URL);
        stored.put("mq_cal", calendar());
        assertNull(WakeScheduler.load(prefs));
        assertFalse(WakeScheduler.isPrayerTime(prefs, 1, todayAt(12, 33)));
    }

    @Test public void anAlarmSoundsOnlyOnAPrayerOfTheChosenMosque() {
        stored.put("mq_url", "https://mawaqit.net/ar/mine");
        stored.put("mq_cal", calendar());
        stored.put("url_v2", "https://mawaqit.net/ar/mine");
        assertNotNull(WakeScheduler.load(prefs));
        assertTrue(WakeScheduler.isPrayerTime(prefs, 1, todayAt(12, 33)));
        assertFalse("another prayer", WakeScheduler.isPrayerTime(prefs, 2, todayAt(12, 33)));
        assertFalse("a minute off", WakeScheduler.isPrayerTime(prefs, 1, todayAt(12, 34)));
        stored.put("url_v2", "https://mawaqit.net/ar/moved-to-another");
        assertFalse("alarm of the old mosque", WakeScheduler.isPrayerTime(prefs, 1, todayAt(12, 33)));
    }

    private static long todayAt(int h, int m) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis() + (h * 60 + m) * 60_000L;
    }

    @Test public void timesOfAnotherMosqueAreNeverUsed() {
        stored.put("mq_url", MainActivity.DEFAULT_URL);
        stored.put("mq_cal", calendar());
        stored.put("url_v2", "https://mawaqit.net/ar/another-mosque");
        assertNull(WakeScheduler.load(prefs));
    }
}
