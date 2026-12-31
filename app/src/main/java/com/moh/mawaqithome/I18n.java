package com.moh.mawaqithome;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The languages of the app: Arabic (main), German, English. The Arabic text in the code is the key:
 * {@code I18n.t("أذان {0}", name)}; assets/i18n/&lt;code&gt;.json holds the other languages, and a text missing there
 * stays Arabic. Lists of names are registered once with {@link #table} and change in place. "context|text" keys tell
 * apart equal words (the surah الفجر is not the prayer الفجر). Quran, adhkar and du'a texts are never translated:
 * {@link #ar} marks them, like everything else that must stay Arabic.
 * The setting "lang" belongs to this device and is never synced. tools/i18n/Check.java fails for a text that is not
 * wrapped or not translated.
 */
final class I18n {
    static final String KEY = "lang";
    static final String[] CODES = {"ar", "de", "en"};
    static final String[] NAMES = {ar("العربية"), "Deutsch", "English"};

    private static Context app;
    private static volatile String lang = "ar";
    private static volatile boolean ready;
    private static volatile long triedAt;
    private static volatile Map<String, String> dict = new HashMap<>();
    private static final List<Object[]> tables = new ArrayList<>();      // {the array, its Arabic copy, context}

    private I18n() { }

    // ---------------------------------------------------------------- start

    /** Before anything else in the process (App). While the device is still locked the settings cannot be read yet. */
    static void init(Context c) {
        app = c;
        ensure();
    }

    private static void ensure() {
        if (ready || app == null) return;
        synchronized (I18n.class) {
            long now = System.currentTimeMillis();
            if (ready || Math.abs(now - triedAt) < 500L) return;
            triedAt = now;
            try {
                SharedPreferences p = app.getSharedPreferences("cfg", Context.MODE_PRIVATE);
                String l = p.getString(KEY, "");
                if (l.isEmpty()) {
                    l = first(p.getInt("last_code", 0) != 0, Locale.getDefault().getLanguage());
                    p.edit().putString(KEY, l).apply();
                }
                use(l);
                ready = true;
            } catch (Throwable t) {                 // locked after a restart of the device: again at the next text
                android.util.Log.w("MawaqitHome", "language not read yet: " + t);
            }
        }
    }

    /** A device that already runs the app stays Arabic; a first install follows the device, else English. */
    static String first(boolean usedBefore, String device) {
        return usedBefore ? "ar" : known(device) ? device : "en";
    }

    static boolean known(String code) {
        for (String c : CODES) if (c.equals(code)) return true;
        return false;
    }

    /** Changes the language of all texts from now on; views on the screen have to be built again. */
    static void use(String code) {
        String l = known(code) ? code : "en";
        load(l, "ar".equals(l) ? new HashMap<>() : read(l));
    }

    static void load(String code, Map<String, String> texts) {
        synchronized (tables) {
            lang = code;
            dict = texts;
            for (Object[] t : tables) paint((Object[]) t[0], (Object[]) t[1], (String) t[2]);
        }
    }

    private static Map<String, String> read(String code) {
        Map<String, String> m = new HashMap<>(4096);
        try (InputStream in = app.getAssets().open("i18n/" + code + ".json")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            JSONObject o = new JSONObject(b.toString("UTF-8"));
            for (Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                m.put(k, o.getString(k));
            }
        } catch (Exception e) {
            AppLog.error("I18N", "cannot read " + code, e);
        }
        return m;
    }

    // ---------------------------------------------------------------- texts

    /** The text in the chosen language, with {0}, {1} … replaced by the arguments. */
    static String t(String s, Object... args) {
        ensure();
        String v = dict.get(s);
        return fill(v == null ? s : v, args);
    }

    /** Equal words with different meanings: ctx("surah", "الفجر") looks up "surah|الفجر". */
    static String ctx(String context, String s, Object... args) {
        ensure();
        String v = dict.get(context + "|" + s);
        return v == null ? t(s, args) : fill(v, args);
    }

    /** A text that stays Arabic in every language, or that is compared and not shown. */
    static String ar(String s) { return s; }

    private static String fill(String s, Object[] args) {
        if (args.length == 0) return s;
        StringBuilder o = new StringBuilder(s.length() + 32);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '{') {
                int j = i + 1, n = 0;
                while (j < s.length() && j < i + 3 && Character.isDigit(s.charAt(j))) n = n * 10 + s.charAt(j++) - '0';
                if (j > i + 1 && j < s.length() && s.charAt(j) == '}' && n < args.length) {
                    o.append(args[n]);
                    i = j;
                    continue;
                }
            }
            o.append(c);
        }
        return o.toString();
    }

    /** Registers the Arabic texts of a constant list, so that a change of language changes the list in place. */
    static <T> T[] table(T[] a) { return table(null, a); }

    static <T> T[] table(String context, T[] a) {
        ensure();
        synchronized (tables) {
            Object[] copy = copy(a);
            tables.add(new Object[]{a, copy, context});
            paint(a, copy, context);
        }
        return a;
    }

    private static Object[] copy(Object[] a) {
        Object[] c = new Object[a.length];
        for (int i = 0; i < a.length; i++) c[i] = a[i] instanceof Object[] ? copy((Object[]) a[i]) : a[i];
        return c;
    }

    private static void paint(Object[] a, Object[] from, String context) {
        for (int i = 0; i < a.length; i++) {
            if (from[i] instanceof Object[]) paint((Object[]) a[i], (Object[]) from[i], context);
            else if (from[i] instanceof String) {
                String s = (String) from[i], v = context == null ? null : dict.get(context + "|" + s);
                if (v == null) v = dict.get(s);
                a[i] = v == null ? s : v;
            }
        }
    }

    // ---------------------------------------------------------------- direction

    static String lang() {
        ensure();
        return lang;
    }

    static boolean rtl() { return "ar".equals(lang()); }

    /** Direction of a text of the app. */
    static int textDir() { return rtl() ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR; }

    static int layoutDir() { return rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR; }

    /** The side where a line begins. */
    static int start() { return rtl() ? Gravity.RIGHT : Gravity.LEFT; }

    /** For day names in dates; Arabic keeps the locale of the device, as before the languages came. */
    static java.util.Locale locale() { return rtl() ? java.util.Locale.getDefault() : new java.util.Locale(lang()); }

    /** A number in a sentence: ٢١ in Arabic, 21 in the other languages. */
    static String digits(int n) {
        String s = String.valueOf(n);
        if (!rtl()) return s;
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) b.append(c >= '0' && c <= '9' ? (char) (c - '0' + 0x0660) : c);
        return b.toString();
    }

    /** Between the names of a list. */
    static String comma() { return rtl() ? "، " : ", "; }

    /** Attributes for the html tag of the phone pages. */
    static String html() { return "dir=" + (rtl() ? "rtl" : "ltr") + " lang=" + lang(); }

    /** The mosque page in the language of the app; a page address in another language than Arabic was chosen on purpose. */
    static String page(String url) { return page(url, lang()); }

    static String page(String url, String lang) {
        String from = "https://mawaqit.net/ar/";
        return url != null && url.startsWith(from) ? "https://mawaqit.net/" + lang + "/" + url.substring(from.length()) : url;
    }
}
