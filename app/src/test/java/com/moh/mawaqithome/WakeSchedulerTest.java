package com.moh.mawaqithome;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.content.SharedPreferences;

import org.junit.Test;

import java.lang.reflect.Proxy;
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

    @Test public void theMosqueOfAFirstInstallHasItsAdhan() {
        stored.put("mq_url", MainActivity.DEFAULT_URL);
        stored.put("mq_cal", calendar());
        assertNotNull(WakeScheduler.load(prefs));
    }

    @Test public void timesOfAnotherMosqueAreNeverUsed() {
        stored.put("mq_url", MainActivity.DEFAULT_URL);
        stored.put("mq_cal", calendar());
        stored.put("url_v2", "https://mawaqit.net/ar/another-mosque");
        assertNull(WakeScheduler.load(prefs));
    }
}
