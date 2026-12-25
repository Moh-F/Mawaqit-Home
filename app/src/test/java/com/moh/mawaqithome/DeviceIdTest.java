package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class DeviceIdTest {
    @Test public void hardwareFirstThenAndroid() {
        String[] both = DeviceId.choose("abcd", "1234"), onlyAndroid = DeviceId.choose(null, "1234"), none = DeviceId.choose(null, null);
        assertTrue(both[0].matches("[0-9a-f]{64}"));
        assertNotEquals(both[0], both[1]);
        assertEquals(both[1], onlyAndroid[0]);       // the same device is still found when Widevine is gone
        assertNull(onlyAndroid[1]);
        assertNull(none[0]);
        assertFalse(both[0].contains("abcd"));
    }

    /** Must never change: a different hash would be a different device for the dashboard. */
    @Test public void theHashIsFixed() {
        assertEquals("9a08f830622d6985a60e8742f7fce799bcd418c5403d2fa0e1864e8ecac20a4c", DeviceId.hash("wv:00ff"));
    }

    @Test public void onlyRealCodesAreKept() {
        assertTrue(DeviceId.validCode("MH-3B9C-2D7E"));
        assertFalse(DeviceId.validCode("null"));
        assertFalse(DeviceId.validCode(""));
        assertFalse(DeviceId.validCode(null));
    }

    @Test public void theOldIdDoesNotTravelWithABackup() throws Exception {
        JSONObject o = BackupRules.strip(new JSONObject().put("stats_id", "x").put("rows", 2)
                .put("profiles", new JSONObject().put("a", new JSONObject().put("stats_id", "x").put("rows", 3)).toString()));
        assertFalse(o.toString().contains("stats_id"));
    }
}
