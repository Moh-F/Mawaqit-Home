package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The same cases as tizen-test/translation.test.js, with a fake QuranEnc.com. */
public class QuranTrTest {
    private static final long DAY = 86_400_001L;
    @Rule public final TemporaryFolder tmp = new TemporaryFolder();
    private final List<String> asked = new ArrayList<>();
    private String version = "1.1.6";
    private boolean down, suraDown;
    private long now = 1_798_000_000_000L;
    private File dir;
    private QuranTr tr;

    private static JSONObject sura(int s, int count, String text) throws JSONException {
        JSONArray a = new JSONArray();
        for (int i = 1; i <= count; i++)
            a.put(new JSONObject().put("sura", "" + s).put("aya", "" + i).put("translation", text + i).put("footnotes", i == 2 ? "[1] note" : ""));
        return new JSONObject().put("result", a);
    }

    @Before public void start() {
        dir = new File(tmp.getRoot(), "tr");
        tr = new QuranTr(dir, url -> {
            asked.add(url.split("/v1/")[1]);
            if (down || suraDown && url.contains("/sura/")) throw new IOException("no network");
            try {
                if (url.contains("/list/")) return new JSONObject().put("translations", new JSONArray()
                        .put(new JSONObject().put("key", "german_x").put("title", "German - X").put("version", version).put("direction", "ltr"))
                        .put(new JSONObject().put("key", "german_y").put("title", "German - Y").put("version", "1.0"))).toString();
                return sura(Integer.parseInt(url.substring(url.lastIndexOf('/') + 1)), 3, "v" + version + " ").toString();
            } catch (JSONException e) {
                throw new IOException(e);
            }
        });
    }

    private QuranTr.Sura get(String key, int s) throws Exception {
        return tr.sura(key, "de", s, now);
    }

    @Test public void aSurahComesWithItsVersionAndIsKept() throws Exception {
        QuranTr.Sura s = get("german_x", 112);
        assertEquals("v1.1.6 3", s.at(3));
        assertEquals("", s.at(0) + s.at(4));
        assertEquals("German - X  •  1.1.6  •  QuranEnc.com", s.credit(1));
        assertTrue(s.credit(2).endsWith("الحواشي على الموقع"));
        asked.clear();
        assertEquals("v1.1.6 3", get("german_x", 112).at(3));
        assertTrue(asked.isEmpty());
    }

    @Test public void aNewVersionReplacesTheKeptText() throws Exception {
        get("german_x", 112);
        version = "1.2.0";
        now += DAY;
        suraDown = true;                                              // known, but not loaded yet: the old text with its old version
        assertEquals("1.1.6", get("german_x", 112).version);
        suraDown = false;
        assertEquals("v1.2.0 1", get("german_x", 112).at(1));
        assertEquals(2, dir.list().length);                           // the list and one surah
    }

    @Test public void withoutANetworkTheKeptSurahOnly() throws Exception {
        get("german_x", 112);
        down = true;
        now += DAY;
        assertEquals("1.1.6", get("german_x", 112).version);
        try {
            get("german_x", 113);
            fail();
        } catch (IOException expected) {
            assertEquals("no network", expected.getMessage());
        }
    }

    @Test public void anotherTranslationReplacesTheFiles() throws Exception {
        get("german_x", 112);
        get("german_x", 113);
        assertEquals(3, dir.list().length);
        get("german_y", 112);
        assertEquals(2, dir.list().length);
    }

    @Test public void missingOrShiftedAyahsAreNotShown() throws Exception {
        assertEquals(3, QuranTr.parseSura(sura(112, 3, "a").toString(), 112).text.size());
        JSONObject gap = sura(112, 3, "a");
        gap.getJSONArray("result").getJSONObject(1).put("aya", "3");
        for (String bad : new String[]{gap.toString(), sura(113, 3, "a").toString(), "{\"result\":[]}", "{}", "<html>"}) {
            try {
                QuranTr.parseSura(bad, 112);
                fail(bad);
            } catch (JSONException expected) {
                assertTrue(true);
            }
        }
    }
}
