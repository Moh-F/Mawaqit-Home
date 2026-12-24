package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

public class LookTest {

    private final Map<String, Object> stored = new HashMap<>();
    private int kind = Look.TV;

    /** The settings of the phone, read from {@link #stored}. */
    private SharedPreferences prefs() {
        SharedPreferences base = (SharedPreferences) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{SharedPreferences.class}, (p, m, a) -> {
                    if (m.getName().equals("contains")) return stored.containsKey(a[0]);
                    if (m.getName().equals("getAll")) return stored;
                    return stored.containsKey(a[0]) ? stored.get(a[0]) : a[1];
                });
        return Look.wrap(base, () -> kind);
    }

    @Test public void everyScreenHasItsKind() {
        assertEquals(Look.TV, Look.kind(true, 960, 540));
        assertEquals(Look.UP, Look.kind(false, 384, 832));
        assertEquals(Look.UP, Look.kind(false, 360, 640));
        assertEquals(Look.WIDE_LOW, Look.kind(false, 832, 384));
        assertEquals(Look.UP_LARGE, Look.kind(false, 600, 960));
        assertEquals(Look.UP_LARGE, Look.kind(false, 690, 829));       // unfolded
        assertEquals(Look.WIDE, Look.kind(false, 960, 600));
        assertEquals(Look.WIDE, Look.kind(false, 1280, 800));
    }

    @Test public void anOldInstallationKeepsItsLook() {
        SharedPreferences p = prefs();
        for (kind = Look.TV; kind <= Look.UP_LARGE; kind++) {
            assertEquals(0, p.getInt("w_layout", 0));
            assertEquals(3, p.getInt("font", 3));
            assertTrue(p.getBoolean("w_hum", true));
        }
    }

    @Test public void aNewInstallationGetsTheLookOfItsScreen() {
        stored.put(Look.KEY, Look.CURRENT);
        SharedPreferences p = prefs();
        for (kind = Look.TV; kind <= Look.UP_LARGE; kind++) assertEquals(1, p.getInt("w_layout", 0));      // the tall card everywhere
        kind = Look.TV;
        assertTrue(p.getBoolean("w_hum", true));
        assertEquals(9, p.getInt("icon_style", 0));
        kind = Look.WIDE_LOW;                                          // turned: the values follow at once
        assertFalse(p.getBoolean("w_hum", true));
        assertEquals(0, p.getInt("icon_style", 0));
        assertEquals(7, p.getInt("not_part_of_the_look", 7));
    }

    @Test public void theUsersOwnValueWins() {
        stored.put(Look.KEY, Look.CURRENT);
        stored.put("w_layout", 0);
        stored.put("w_hum", true);
        SharedPreferences p = prefs();
        kind = Look.UP;
        assertEquals(0, p.getInt("w_layout", 5));
        assertTrue(p.getBoolean("w_hum", false));
        assertFalse(p.contains("font"));                               // a default is never taken for a choice
    }

    @Test public void onlyTheLookIsReplaced() {
        for (String k : new String[]{"w_layout", "w_x", "font", "strip_style", "po_tile", "top_pct", "cd_x", "moon_size"})
            assertTrue(k, Look.isLookKey(k));
        for (String k : new String[]{"url_v2", "w_show", "w_hide_adhan", "strip_hide", "cd_show", "cd_ramadan", "moon_show", "po_mode",
                "adhan_vol", "q_open_secs", "favs", Look.KEY})
            assertFalse(k, Look.isLookKey(k));
        assertNull(Look.value("url_v2", Look.TV));
    }
}
