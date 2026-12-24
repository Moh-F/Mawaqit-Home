package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public class BackupRulesTest {
    private static JSONObject settings() throws Exception {
        return new JSONObject().put("sync_token", "SECRET-1").put("bg_pexels", "SECRET-2").put("bg_pixabay", "SECRET-3")
                .put("alexa_url", "https://x/SECRET-4").put("alexa_sleep_url", "https://x/SECRET-5")
                .put("ha_url", "https://x/SECRET-6").put("sync_repo", "a/b").put("url", "https://mawaqit.net/ar/x").put("rows", 2);
    }

    @Test public void noSecretInTheBackupAndTheRestStays() throws Exception {
        JSONObject o = BackupRules.strip(settings());
        assertFalse(o.toString().contains("SECRET"));
        assertEquals("https://mawaqit.net/ar/x", o.getString("url"));
        assertEquals("a/b", o.getString("sync_repo"));
        assertEquals(2, o.getInt("rows"));
    }

    @Test public void profilesSavedByOlderVersionsAreCleanedToo() throws Exception {
        JSONObject o = settings().put("profiles", new JSONObject().put("Ramadan", settings()).toString());
        BackupRules.strip(o);
        assertFalse(o.toString().contains("SECRET"));
        assertEquals(2, new JSONObject(o.getString("profiles")).getJSONObject("Ramadan").getInt("rows"));
    }

    @Test public void unreadableProfilesAreNotPassedOn() {
        assertEquals("{}", BackupRules.stripProfiles("sync_token SECRET"));
    }

    @Test public void normalSettingsAreNoSecrets() {
        assertTrue(BackupRules.secret("sync_token"));
        assertFalse(BackupRules.secret("url"));
        assertFalse(BackupRules.secret("sync_repo"));
    }
}
