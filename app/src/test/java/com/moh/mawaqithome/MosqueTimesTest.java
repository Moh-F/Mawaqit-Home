package com.moh.mawaqithome;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Calendar;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

public class MosqueTimesTest {
    private static Calendar testDate() {
        Calendar date = Calendar.getInstance();
        date.set(2026, Calendar.DECEMBER, 19, 12, 0, 0);
        date.set(Calendar.MILLISECOND, 0);
        return date;
    }

    private static JSONArray calendarWithRow(String row) throws Exception {
        JSONArray months = new JSONArray();
        for (int i = 0; i < 12; i++) months.put(new JSONObject());
        months.getJSONObject(Calendar.DECEMBER).put("19", new JSONArray(row));
        return months;
    }

    @Test
    public void mosqueLinkFromPastedText() {
        String a = "https://mawaqit.net/ar/grande-mosquee-de-paris";
        String[] good = {a, a + "?x=1", a + "/", "mawaqit.net/ar/grande-mosquee-de-paris", "http://www.mawaqit.net/ar/m/grande-mosquee-de-paris#t",
                "https://mawaqit.net/ar/w/grande-mosquee-de-paris", "https://mawaqit.net/grande-mosquee-de-paris", "https://admin.mawaqit.net/ar/grande-mosquee-de-paris",
                "مسجدنا: https://mawaqit.net/AR/Grande-Mosquee-de-Paris  شكراً"};
        for (String s : good) org.junit.Assert.assertEquals(s, a, MosqueTimes.mosqueUrl(s));
        org.junit.Assert.assertEquals("https://mawaqit.net/fr/m-b", "https://mawaqit.net/fr/mosque-b", MosqueTimes.mosqueUrl("https://mawaqit.net/fr/mosque-b"));
        String[] bad = {null, "", "https://mawaqit.net/", "https://mawaqit.net/ar", "https://mawaqit.net/ar/backoffice/mosque",
                "https://notmawaqit.net/ar/mosque-b", "https://mawaqit.net.evil.com/ar/mosque-b", "https://example.com/ar/mosque-b"};
        for (String s : bad) org.junit.Assert.assertEquals(String.valueOf(s), "", MosqueTimes.mosqueUrl(s));
    }

    @Test
    public void parseHmRequiresACompleteValidTimeAndSupportsArabicDigits() {
        org.junit.Assert.assertEquals(330, MosqueTimes.parseHm("05:30"));
        org.junit.Assert.assertEquals(330, MosqueTimes.parseHm(" 5:30 "));
        org.junit.Assert.assertEquals(1290, MosqueTimes.parseHm("٢١:٣٠"));
        org.junit.Assert.assertEquals(1305, MosqueTimes.parseHm("۲۱:۴۵"));
        org.junit.Assert.assertEquals(-1, MosqueTimes.parseHm("05:30xyz"));
        org.junit.Assert.assertEquals(-1, MosqueTimes.parseHm("24:00"));
        org.junit.Assert.assertEquals(-1, MosqueTimes.parseHm("05:60"));
        org.junit.Assert.assertEquals(-1, MosqueTimes.parseHm("05.30"));
        org.junit.Assert.assertEquals(-1, MosqueTimes.parseHm("5:3"));
        org.junit.Assert.assertEquals(-1, MosqueTimes.parseHm(null));
    }

    @Test
    public void acceptsValidSixValueRowAndReturnsFivePrayerTimes() throws Exception {
        JSONArray calendar = calendarWithRow("[\"05:30\",\"07:10\",\"12:31\",\"14:20\",\"16:45\",\"18:05\"]");
        assertArrayEquals(new int[]{330, 751, 860, 1005, 1085},
                MosqueTimes.timesFromCalendar(calendar, testDate()));
    }

    @Test
    public void rejectsInvalidShuruqInSixValueRow() throws Exception {
        JSONArray calendar = calendarWithRow("[\"05:30\",\"25:10\",\"12:31\",\"14:20\",\"16:45\",\"18:05\"]");
        assertNull(MosqueTimes.timesFromCalendar(calendar, testDate()));
    }

    @Test
    public void rejectsShuruqOutOfChronologicalOrder() throws Exception {
        JSONArray calendar = calendarWithRow("[\"05:30\",\"04:50\",\"12:31\",\"14:20\",\"16:45\",\"18:05\"]");
        assertNull(MosqueTimes.timesFromCalendar(calendar, testDate()));
    }

    @Test
    public void rejectsInvalidPrayerTimeInSixValueRow() throws Exception {
        JSONArray calendar = calendarWithRow("[\"05:30\",\"07:10\",\"12:31\",\"14:20\",\"29:45\",\"18:05\"]");
        assertNull(MosqueTimes.timesFromCalendar(calendar, testDate()));
    }

    @Test
    public void acceptsValidFiveValueRowWithoutShuruq() throws Exception {
        JSONArray calendar = calendarWithRow("[\"05:30\",\"12:31\",\"14:20\",\"16:45\",\"18:05\"]");
        assertArrayEquals(new int[]{330, 751, 860, 1005, 1085},
                MosqueTimes.timesFromCalendar(calendar, testDate()));
    }

    @Test
    public void timesAreTakenOnlyFromTheConfiguredMosquePage() {
        String own = "https://mawaqit.net/ar/my-mosque";
        org.junit.Assert.assertTrue(MosqueTimes.samePage(own, "https://mawaqit.net/ar/m/my-mosque"));
        org.junit.Assert.assertTrue(MosqueTimes.samePage(own, "https://www.mawaqit.net/en/my-mosque/?x=1"));
        org.junit.Assert.assertFalse(MosqueTimes.samePage(own, "https://mawaqit.net/ar/other-mosque"));
        org.junit.Assert.assertFalse(MosqueTimes.samePage(own, "https://example.org/ar/my-mosque"));
        org.junit.Assert.assertFalse(MosqueTimes.samePage(own, "http://mawaqit.net/ar/my-mosque"));
        org.junit.Assert.assertFalse(MosqueTimes.samePage(own, "https://mawaqit.net/ar/"));
        org.junit.Assert.assertFalse(MosqueTimes.samePage(own, ""));
        org.junit.Assert.assertFalse(MosqueTimes.samePage("https://mawaqit.net/", "https://mawaqit.net/"));
    }
}
