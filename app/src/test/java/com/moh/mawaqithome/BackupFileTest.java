package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONObject;
import org.junit.Test;

public class BackupFileTest {
    private static final String CODE = "ABCD-EFGH-JKLM-NPQR";

    private static JSONObject data() throws Exception {
        return new JSONObject().put("city", "Saarbrücken").put("name", "بيتي").put("on", true).put("n", 42);
    }

    @Test
    public void roundTrip() throws Exception {
        String f = BackupFile.seal("my-app", "1.2.3", 1_800_000_000_000L, data(), CODE);
        BackupFile.Header h = BackupFile.peek(f);
        assertEquals("my-app", h.app);
        assertEquals("1.2.3", h.version);
        assertEquals(1_800_000_000_000L, h.at);
        JSONObject o = BackupFile.open(f, "abcdefgh jklmnpqr");
        assertEquals("Saarbrücken", o.getString("city"));
        assertEquals("بيتي", o.getString("name"));
        assertTrue(o.getBoolean("on"));
        assertEquals(42, o.getInt("n"));
    }

    @Test
    public void nothingReadableInTheFile() throws Exception {
        String f = BackupFile.seal("my-app", "1", 1, new JSONObject().put("token", "very-secret"), CODE);
        assertFalse(f.contains("very-secret"));
        assertFalse(f.contains("token"));
        assertNotEquals(f, BackupFile.seal("my-app", "1", 1, new JSONObject().put("token", "very-secret"), CODE));
    }

    @Test
    public void wrongCodeAndChangedFilesAreRefused() throws Exception {
        String f = BackupFile.seal("my-app", "1", 1, data(), CODE);
        refused(f, "ABCD-EFGH-JKLM-NPQS");
        refused(f, "ABCD");
        refused(new JSONObject(f).put("app", "other-app").toString(), CODE);
        refused(new JSONObject(f).put("at", 2).toString(), CODE);
    }

    private static void refused(String f, String code) throws Exception {
        try {
            BackupFile.open(f, code);
            fail("opened");
        } catch (BackupFile.BadCode expected) {
        }
    }

    @Test
    public void otherFilesAreNoBackup() throws Exception {
        for (String s : new String[]{"", "hello", "{}", "{\"ui_accent\":2}", "{\"mohBackup\":2}", "[1]"})
            assertFalse(s, BackupFile.looksLikeBackup(s));
        String f = BackupFile.seal("my-app", "1", 1, data(), CODE);
        for (String broken : new String[]{f.substring(0, f.length() / 2), new JSONObject(f).put("data", "%%").toString(),
                new JSONObject(f).put("iter", 2_000_000_000).toString()}) {
            try {
                BackupFile.open(broken, CODE);
                fail("opened");
            } catch (BackupFile.BadFile expected) {
            }
        }
    }

    @Test
    public void codes() {
        String c = BackupFile.newCode();
        assertTrue(c, c.matches("([2-9A-HJ-NP-Z]{4}-){3}[2-9A-HJ-NP-Z]{4}"));
        assertEquals(c, BackupFile.parseCode(" " + c.toLowerCase(java.util.Locale.ROOT).replace("-", "") + " "));
        assertNotEquals(c, BackupFile.newCode());
        assertNull(BackupFile.parseCode("ABCD-EFGH-JKLM-NPQ"));
        assertNull(BackupFile.parseCode("ABCD-EFGH-JKLM-NPQ0"));
        assertNull(BackupFile.parseCode(null));
    }

    /** Written by an independent program (Python hashlib + cryptography): this file must open for ever. */
    @Test
    public void opensTheReferenceFile() throws Exception {
        assertEquals("بيتي", BackupFile.open(REFERENCE, CODE).getString("name"));
    }

    private static final String REFERENCE = "{\"mohBackup\":1,\"app\":\"reference\",\"version\":\"1.0.0\",\"at\":1798100000000,\"iter\":60000,\"salt\":\"AAECAwQFBgcICQoLDA0ODw==\",\"iv\":\"AAECAwQFBgcICQoL\",\"data\":\"S/CxC8K2+2fLbkLSTkS9wZE5+KdNU/KXZpwvn5wnHc0Efzg2\"}";
}
