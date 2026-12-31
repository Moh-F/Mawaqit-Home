package com.moh.mawaqithome;

import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.Calendar;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Prayer times come ONLY from the mosque's own Mawaqit page: its full-year calendar ({@code confData.calendar},
 * the times the mosque itself entered). No calculated fallback (Aladhan etc.) is ever used, because a wrong adhan is
 * worse than none.
 *
 * Two traps found on 12-16:
 *  - {@code confData.times} can be weeks old: the "/m/" pages are served from Cloudflare's cache (age 26 days seen),
 *    so "today" is always taken from the calendar entry of the device's own date, never from {@code times}.
 *  - Desktop pages no longer contain {@code confData = {...}}: it is an XOR-obfuscated base64 blob in
 *    {@code <script id="screen-payload">} that the page's JS decodes into {@code window.confData}.
 *
 * The calendar is kept in prefs (mq_*), so the times stay exact (for the right date) while offline.
 */
final class MosqueTimes {

    /** The key in Mawaqit's page script (build/3109.*.js). If they change it, {@link #findKey} reads the new one. */
    static final String KEY = "k3Yq9vT2mW8xR4pL7nB1cZ6hJ0sD5fGa";
    /** The page counts as "online" while its last good read is younger than this. */
    static final long FRESH_MS = 3L * 60 * 60 * 1000;

    private MosqueTimes() {}

    // ------------------------------------------------------------------ parsing the page

    /** confData from a Mawaqit page's HTML (plain literal or the obfuscated payload), or null. */
    static JSONObject fromHtml(String html, String key) {
        if (html == null) return null;
        JSONObject o = literal(html);
        if (o != null) return o;
        String p = payload(html);
        return p == null ? null : decode(p, key);
    }

    static JSONObject literal(String html) {
        Matcher m = Pattern.compile("confData\\s*=\\s*\\{").matcher(html);
        if (!m.find()) return null;
        int i = html.indexOf('{', m.start());
        int depth = 0;
        boolean inStr = false, esc = false;
        char q = 0;
        for (int j = i; j < html.length(); j++) {
            char c = html.charAt(j);
            if (inStr) {
                if (esc) esc = false;
                else if (c == '\\') esc = true;
                else if (c == q) inStr = false;
                continue;
            }
            if (c == '"' || c == '\'') { inStr = true; q = c; }
            else if (c == '{') depth++;
            else if (c == '}' && --depth == 0) {
                try { return new JSONObject(html.substring(i, j + 1)); } catch (Exception e) { return null; }
            }
        }
        return null;
    }

    static String payload(String html) {
        Matcher m = Pattern.compile("id=[\"']screen-payload[\"'][^>]*>([^<]+)<").matcher(html);
        return m.find() ? m.group(1).trim() : null;
    }

    /** Same as the page: atob, 16-byte salt, then byte ^ salt[i % 16] ^ key[i % 32]. */
    static JSONObject decode(String b64, String key) {
        try {
            byte[] e = Base64.decode(b64, Base64.DEFAULT);
            if (e.length <= 16 || key == null || key.isEmpty()) return null;
            byte[] out = new byte[e.length - 16];
            for (int s = 16; s < e.length; s++) {
                int o = s - 16;
                out[o] = (byte) (e[s] ^ e[o % 16] ^ key.charAt(o % key.length()));
            }
            return new JSONObject(new String(out, Charset.forName("UTF-8")));
        } catch (Exception ex) {
            return null;
        }
    }

    /** Reads the decode key from the page's scripts (only needed if Mawaqit changes it). */
    static String findKey(String pageUrl, String html) {
        Matcher m = Pattern.compile("src=\"(/build/[^\"]+\\.js)\"").matcher(html);
        while (m.find()) {
            try {
                String js = get(new URL(new URL(pageUrl), m.group(1)).toString());
                if (!js.contains("screen-payload")) continue;
                Matcher k = Pattern.compile("\"([A-Za-z0-9]{32})\"").matcher(js);
                if (k.find()) return k.group(1);
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    /** Downloads the page and returns its confData (with calendar), or throws. Runs off the main thread. */
    static JSONObject fetch(SharedPreferences p, String pageUrl) throws IOException {
        String html = get(pageUrl);
        String key = p.getString("mq_key", KEY);
        JSONObject c = fromHtml(html, key);
        if ((c == null || !hasCalendar(c)) && payload(html) != null) {
            String k2 = findKey(pageUrl, html);
            if (k2 != null && !k2.equals(key)) {
                c = decode(payload(html), k2);
                if (c != null) p.edit().putString("mq_key", k2).apply();
            }
        }
        if (c == null) throw new IOException("no confData in page");
        if (!hasCalendar(c)) throw new IOException("page has no prayer calendar");
        return c;
    }

    static String get(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
            c.setRequestProperty("Cache-Control", "no-cache");
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private static final Pattern PAGE = Pattern.compile("(?:^|[^A-Za-z0-9_.\\-])(?:(?:www|admin)\\.)?mawaqit\\.net/(?:([a-z]{2})/)?(?:[mw]/)?"
            + "([a-z0-9][a-z0-9\\-]{2,})(?=$|[\\s?#/\"'<>,;)])", Pattern.CASE_INSENSITIVE);

    /**
     * The mosque's page in a text the user pasted (a link, or a shared message with one), or "". The mobile (/m/) and
     * widget (/w/) pages become the full page. Same rule as mosqueUrl in tizen/js/core.js.
     */
    static String mosqueUrl(String text) {
        Matcher m = PAGE.matcher(text == null ? "" : text);
        if (!m.find() || m.group(2).equalsIgnoreCase("backoffice")) return "";
        return "https://mawaqit.net/" + (m.group(1) == null ? "ar" : m.group(1)).toLowerCase(java.util.Locale.US)
                + "/" + m.group(2).toLowerCase(java.util.Locale.US);
    }

    static boolean hasCalendar(JSONObject c) {
        JSONArray cal = c.optJSONArray("calendar");
        return cal != null && cal.length() == 12;
    }

    // ------------------------------------------------------------------ storage

    /** Keeps the mosque's calendar (and iqama calendar) for this page URL. */
    static void store(SharedPreferences p, String pageUrl, JSONObject c, String via) {
        SharedPreferences.Editor e = p.edit();
        if (!pageUrl.equals(p.getString("mq_url", ""))) e.remove("mq_match").remove("mq_match_txt");   // new mosque: new check
        e.putString("mq_cal", c.optJSONArray("calendar").toString())
                .putString("mq_url", pageUrl)
                .putLong("mq_at", System.currentTimeMillis())
                .putString("mq_via", via);
        JSONArray iq = c.optJSONArray("iqamaCalendar");
        e.putString("mq_iq", iq != null ? iq.toString() : "");
        String name = c.optString("name", "");
        if (!name.isEmpty()) e.putString("mq_name", name);
        e.putString("mq_jumua", c.optString("jumua", ""));
        e.putInt("mq_imsak", Math.max(0, c.optInt("imsakNbMinBeforeFajr", 0)));
        e.apply();
    }

    /** True when the stored calendar belongs to this URL. */
    static boolean hasFor(SharedPreferences p, String pageUrl) {
        return pageUrl != null && pageUrl.equals(p.getString("mq_url", "")) && !p.getString("mq_cal", "").isEmpty();
    }

    static boolean fresh(SharedPreferences p, String pageUrl) {
        long at = p.getLong("mq_at", 0L);
        return hasFor(p, pageUrl) && System.currentTimeMillis() - at < FRESH_MS && at <= System.currentTimeMillis();
    }

    /** The five prayer minutes for a date from the stored calendar, or null. */
    static int[] forDate(SharedPreferences p, Calendar date) {
        String s = p.getString("mq_cal", "");
        if (s.isEmpty()) return null;
        try {
            return timesFromCalendar(new JSONArray(s), date);
        } catch (Exception e) {
            return null;
        }
    }

    /** calendar[month0]["day"] = [fajr, shuruq, dhuhr, asr, maghrib, isha] (or 5 without shuruq). */
    static int[] timesFromCalendar(JSONArray cal, Calendar date) {
        if (cal == null || cal.length() != 12) return null;
        JSONObject m = cal.optJSONObject(date.get(Calendar.MONTH));
        if (m == null) return null;
        JSONArray a = m.optJSONArray(String.valueOf(date.get(Calendar.DAY_OF_MONTH)));
        if (a == null) return null;
        // Validate every value in the source row, including shuruq when present.
        // Tizen applies the same rule: malformed or out-of-order rows are rejected consistently.
        int[] row = new int[a.length()];
        for (int i = 0; i < a.length(); i++) {
            row[i] = parseHm(a.optString(i, ""));
            if (row[i] < 0) return null;
            if (i > 0 && row[i] <= row[i - 1]) return null;
        }
        if (a.length() == 6) return new int[]{row[0], row[2], row[3], row[4], row[5]};
        if (a.length() == 5) return row;
        return null;
    }

    static int parseHm(String s) {
        if (s == null) return -1;
        StringBuilder normalized = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x0660 && c <= 0x0669) c = (char) ('0' + c - 0x0660);
            else if (c >= 0x06F0 && c <= 0x06F9) c = (char) ('0' + c - 0x06F0);
            normalized.append(c);
        }
        Matcher m = Pattern.compile("^\\s*(\\d{1,2}):(\\d{2})\\s*$").matcher(normalized);
        if (!m.matches()) return -1;
        int h = Integer.parseInt(m.group(1)), mi = Integer.parseInt(m.group(2));
        if (h > 23 || mi > 59) return -1;
        return h * 60 + mi;
    }

    /** Exact mosque-provided iqama minute for a dated prayer, or -1 when the mosque has no value. */
    static int iqamaMinute(SharedPreferences p, Calendar date, int prayerIndex, int adhanMinute) {
        if (prayerIndex < 0 || prayerIndex > 4) return -1;
        String raw = p.getString("mq_iq", "");
        if (raw.isEmpty()) return -1;
        try {
            JSONArray months = new JSONArray(raw);
            if (months.length() != 12) return -1;
            JSONObject month = months.optJSONObject(date.get(Calendar.MONTH));
            if (month == null) return -1;
            JSONArray row = month.optJSONArray(String.valueOf(date.get(Calendar.DAY_OF_MONTH)));
            if (row == null || row.length() <= prayerIndex) return -1;
            String value = row.optString(prayerIndex, "").trim();
            if (value.isEmpty() || "null".equals(value)) return -1;
            int fixed = parseHm(value);
            if (fixed >= 0) return fixed;
            if (value.startsWith("+")) value = value.substring(1);
            int after;
            try { after = Integer.parseInt(value); } catch (NumberFormatException e) { return -1; }
            if (after < 0 || after > 600) return -1;
            return adhanMinute + after; // may cross midnight; preserve the day offset
        } catch (Exception e) {
            return -1;
        }
    }

    /** "yyyyMMdd" of a date, to tag which day the stored "prayers" belong to. */
    static String dayKey(Calendar c) {
        return String.format(java.util.Locale.US, "%04d%02d%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }
}
