package com.moh.mawaqithome;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Translation of the meanings under the ayah (same rules as tizen/js/translation.js).
 * The texts come from QuranEnc.com when they are needed and are shown under its terms: unchanged, with the name of the
 * translation, its version and the source on the screen, and always the latest version. They are never part of the app.
 * The list of a language names the current version (asked once a day); a surah kept from an older version is loaded
 * again. Without a network the kept surah is shown, and a surah that is not kept is simply read without it.
 * Every method that loads something blocks: call it on a background thread.
 */
final class QuranTr {
    static final String KEY = "q_tr", LANG = "q_tr_lang", NAME = "q_tr_name", SIZE = "q_tr_size";
    static final String[][] LANGS = {{"de", "Deutsch"}, {"en", "English"}, {"fr", "Français"}, {"es", "Español"}, {"it", "Italiano"},
            {"tr", "Türkçe"}, {"nl", "Nederlands"}, {"bs", "Bosanski"}, {"sq", "Shqip"}, {"id", "Bahasa Indonesia"}};
    private static final String API = "https://quranenc.com/api/v1/";
    private static final long DAY = 86_400_000L;

    static final class Info {
        String key, title, version;
        boolean rtl;
    }

    static final class Sura {
        int surah;
        String title, version;
        boolean rtl;
        /** By ayah, the first one at 0. */
        final List<String> text = new ArrayList<>();
        final List<Boolean> notes = new ArrayList<>();

        /** The line that names the translation; ayah 0 is the Bismillah before a surah. */
        String credit(int ayah) {
            boolean n = ayah > 0 && ayah <= notes.size() && notes.get(ayah - 1);
            return title + "  •  " + version + "  •  QuranEnc.com" + (n ? "  •  الحواشي على الموقع" : "");
        }

        String at(int ayah) {
            return ayah > 0 && ayah <= text.size() ? text.get(ayah - 1) : "";
        }
    }

    interface Net {
        String get(String url) throws IOException;
    }

    private final File dir;
    private final Net net;

    QuranTr(File dir, Net net) {
        this.dir = dir;
        this.net = net;
    }

    /** Answer of translations/list. */
    static List<Info> parseList(String body) throws JSONException {
        List<Info> l = new ArrayList<>();
        JSONArray a = new JSONObject(body).getJSONArray("translations");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            Info x = new Info();
            x.key = o.optString("key");
            x.title = o.optString("title");
            x.version = o.optString("version");
            x.rtl = "rtl".equals(o.optString("direction"));
            if (x.key.matches("[a-z0-9_]+") && !x.title.isEmpty()) l.add(x);
        }
        return l;
    }

    /** Answer of translation/sura; an error unless its ayahs are 1, 2, 3… of that surah. */
    static Sura parseSura(String body, int surah) throws JSONException {
        JSONArray a = new JSONObject(body).getJSONArray("result");
        Sura s = new Sura();
        s.surah = surah;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            if (o.getInt("sura") != surah || o.getInt("aya") != i + 1) throw new JSONException("ayah " + (i + 1) + " of surah " + surah + " is missing");
            s.text.add(o.getString("translation"));
            s.notes.add(!o.isNull("footnotes") && !o.optString("footnotes").isEmpty());
        }
        if (s.text.isEmpty()) throw new JSONException("surah " + surah + " is empty");
        return s;
    }

    /** The translations of a language: kept for a day, and the old list when the network is away. */
    List<Info> list(String lang, long now) throws IOException, JSONException {
        File f = new File(dir, "list." + lang);
        long age = now - f.lastModified();
        if (f.exists() && age >= 0 && age < DAY) return parseList(read(f));
        try {
            String body = net.get(API + "translations/list/" + lang);
            List<Info> l = parseList(body);
            write(f, body);
            f.setLastModified(now);
            return l;
        } catch (IOException | JSONException e) {
            if (!f.exists()) throw e;
            return parseList(read(f));
        }
    }

    /** The chosen translation of a surah. Files of another translation or another version are deleted. */
    Sura sura(String key, String lang, int surah, long now) throws IOException, JSONException {
        Info info = null;
        for (Info x : list(lang, now)) if (x.key.equals(key)) info = x;
        if (info == null) throw new IOException("translation " + key + " is not in the list");
        String mark = "sura." + key + "@" + info.version.replaceAll("[^0-9A-Za-z.]", "_") + "@";
        File f = new File(dir, mark + surah);
        Sura s;
        if (f.exists()) {
            s = parseSura(read(f), surah);
        } else {
            String body;
            try {
                body = net.get(API + "translation/sura/" + key + "/" + surah);
            } catch (IOException e) {                                 // a new version is out but cannot be loaded now
                Sura old = older(key, surah, info);
                if (old == null) throw e;
                return old;
            }
            s = parseSura(body, surah);
            write(f, body);
            File[] all = dir.listFiles();
            if (all != null) for (File x : all) {
                String n = x.getName();
                boolean same = n.startsWith("sura." + key + "@");
                if (n.startsWith("sura.") && (!same || n.endsWith("@" + surah) && !n.startsWith(mark))) x.delete();
            }
        }
        return named(s, info, info.version);
    }

    private Sura older(String key, int surah, Info info) throws IOException, JSONException {
        File[] all = dir.listFiles();
        if (all != null) for (File x : all) {
            String n = x.getName();
            if (n.startsWith("sura." + key + "@") && n.endsWith("@" + surah)) return named(parseSura(read(x), surah), info, n.split("@")[1]);
        }
        return null;
    }

    private static Sura named(Sura s, Info info, String version) {
        s.title = info.title;
        s.version = version;
        s.rtl = info.rtl;
        return s;
    }

    private static String read(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            return all(in);
        }
    }

    /** Written beside and renamed, so a file that exists is complete. */
    private void write(File f, String body) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("no folder " + dir);
        File t = new File(dir, "new." + f.getName());
        try (FileOutputStream o = new FileOutputStream(t)) {
            o.write(body.getBytes("UTF-8"));
        }
        if (!t.renameTo(f)) throw new IOException("cannot write " + f.getName());
    }

    private static String all(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return b.toString("UTF-8");
    }

    static String http(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("User-Agent", "MawaqitHome");
        c.setConnectTimeout(12000);
        c.setReadTimeout(20000);
        try (InputStream in = c.getInputStream()) {
            return all(in);
        } finally {
            c.disconnect();
        }
    }
}
