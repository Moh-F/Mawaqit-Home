package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class I18nTest {
    private static Map<String, String> en() {
        Map<String, String> m = new HashMap<>();
        m.put("أذان {0}", "{0} adhan");
        m.put("الفجر", "Fajr");
        m.put("surah|الفجر", "Al-Fajr");
        m.put("{0} من {1}", "{1}: {0}");
        return m;
    }

    @After public void arabicAgain() { I18n.load("ar", new HashMap<>()); }

    @Test public void arabicIsTheTextItself() {
        assertEquals("أذان الفجر", I18n.t("أذان {0}", "الفجر"));
        assertTrue(I18n.rtl());
    }

    @Test public void translatesAndFillsIn() {
        I18n.load("en", en());
        assertEquals("Fajr adhan", I18n.t("أذان {0}", I18n.t("الفجر")));
        assertEquals("Al-Fajr", I18n.ctx("surah", "الفجر"));
        assertEquals("3: 2", I18n.t("{0} من {1}", 2, 3));
        assertEquals("نص بلا ترجمة", I18n.t("نص بلا ترجمة"));
        assertFalse(I18n.rtl());
    }

    @Test public void argumentsAreNotReadAgain() {
        assertEquals("{1} من {0}", I18n.t("{0} من {1}", "{1}", "{0}"));
        assertEquals("{2}", I18n.t("{2}", "a"));
        assertEquals("null", I18n.t("{0}", (Object) null));
    }

    @Test public void listsChangeInPlace() {
        String[] names = I18n.table(new String[]{"الفجر", "x"});
        String[] surahs = I18n.table("surah", new String[]{"الفجر"});
        Object[][] mixed = I18n.table(new Object[][]{{"k", "الفجر", 3}});
        I18n.load("en", en());
        assertEquals("Fajr", names[0]);
        assertEquals("x", names[1]);
        assertEquals("Al-Fajr", surahs[0]);
        assertEquals("Fajr", mixed[0][1]);
        assertEquals(3, mixed[0][2]);
        I18n.load("ar", new HashMap<>());
        assertEquals("الفجر", names[0]);
        assertEquals("الفجر", mixed[0][1]);
    }

    @Test public void usedDevicesStayArabic() {
        assertEquals("ar", I18n.first(true, "de"));
        assertEquals("de", I18n.first(false, "de"));
        assertEquals("en", I18n.first(false, "fr"));
    }

    @Test public void mosquePageFollowsTheLanguage() {
        assertEquals("https://mawaqit.net/de/x", I18n.page("https://mawaqit.net/ar/x", "de"));
        assertEquals("https://mawaqit.net/fr/x", I18n.page("https://mawaqit.net/fr/x", "de"));
        assertEquals("", I18n.page("", "de"));
    }
}
