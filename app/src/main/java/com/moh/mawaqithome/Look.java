package com.moh.mawaqithome;

import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The one place for the look a new user gets: on the first start and after "reset the launcher". Every value may
 * depend on the kind of screen, and follows it live when the phone is turned.
 *
 * Nothing is written into the settings. {@link #wrap} answers for a key only while the user has not chosen a value
 * himself, so his own choice always wins, the menus show the value that is really used, and sync, backups and
 * profiles carry only real choices. Installations from before this look (no "look_v") keep the old defaults, which
 * are the ones written at each prefs.getInt(…, old).
 */
final class Look {
    private Look() {}

    /** Look of this installation: missing = the look from before version 2, 2 = this file. Local to the device, never synced. */
    static final String KEY = "look_v";
    static final int CURRENT = 2;

    static final int TV = 0, WIDE = 1, WIDE_LOW = 2, UP = 3, UP_LARGE = 4;

    interface Screen {
        int kind();
    }

    /** Which kind of screen: sizes in dp. WIDE_LOW = a phone lying on its side, where height is precious. */
    static int kind(boolean tv, float wDp, float hDp) {
        if (tv) return TV;
        if (hDp > wDp * 1.1f) return wDp >= 560 ? UP_LARGE : UP;
        return hDp < 480 ? WIDE_LOW : WIDE;
    }

    private static final Map<String, Object> ALL = new HashMap<>();
    private static final Map<String, Object> LOW = new HashMap<>(), ON_TV = new HashMap<>(), LARGE = new HashMap<>(),
            TALL = new HashMap<>(), FLAT = new HashMap<>();

    static {
        // one typeface for the page and the cards: the system fonts for Arabic differ from device to device
        ALL.put("font", 6);
        ALL.put("pg_sec", 45);                  // the clock's seconds are small: hours and minutes stand out
        // weather: each day is a column, its details under each other
        ALL.put("w_layout", 1);
        ALL.put("w_lines", 0);
        ALL.put("w_iconsz", 90);
        ALL.put("w_dsz", 110);
        ALL.put("w_feels", false);              // only today has it: the three columns would not be equal
        ALL.put("w_alpha", 60);
        ALL.put("moon_card", true);
        ALL.put("moon_card_a", 45);
        ALL.put("moon_card_r", 16);
        ALL.put("moon_label_pct", 130);
        ALL.put("cd_sep", true);
        ALL.put("cd_sep_len", 70);
        ALL.put("cd_alpha", 60);
        ALL.put("ram_cd", true);                // the grid has a place for the countdown to Iftar
        // the strip lies on the page's own picture, so it fits every mosque's colours
        ALL.put("strip_style", 1);
        ALL.put("strip_alpha", 60);
        ALL.put("strip_over", true);
        ON_TV.put("icon_style", 9);             // TV apps bring a wide banner
        LOW.put("w_hum", false);
        LOW.put("w_age", false);
        LOW.put("moon_label_details", false);
        FLAT.put("top_pct", 87);                // a tablet is close to the eyes: smaller icons, more room for the times
        // upright the weather lies under the prayers, wide and low: fewer lines, larger text
        TALL.put("w_hum", false);
        TALL.put("w_age", false);
        TALL.put("moon_label_pct", 190);        // the moon stands in a small box
        LARGE.putAll(TALL);
        LARGE.put("po_tile", 76);
    }

    /** The value of the new look for a key, null when the old default still holds. */
    static Object value(String key, int kind) {
        Map<String, Object> own = kind == TV ? ON_TV : kind == WIDE_LOW ? LOW : kind == UP_LARGE ? LARGE
                : kind == UP ? TALL : FLAT;
        Object v = own.get(key);
        return v != null ? v : ALL.get(key);
    }

    /** Settings that belong to the look: "best look for this screen" drops them, everything else stays. */
    static boolean isLookKey(String k) {
        for (String p : new String[]{"w_", "cd_f_", "moon_", "strip_", "tile_", "icon_", "pg_", "po_", "font"})
            if (k.startsWith(p)) return !KEEP.contains(k);
        return MORE.contains(k);
    }

    private static final Set<String> KEEP = new HashSet<>(Arrays.asList(
            "w_show", "w_hide_adhan", "moon_show", "strip_mode", "strip_hide", "strip_lift", "po_mode"));
    private static final Set<String> MORE = new HashSet<>(Arrays.asList(
            "cd_x", "cd_y", "cd_w", "cd_size", "cd_alpha", "cd_bg", "cd_border", "cd_border_col", "cd_radius", "cd_align",
            "cd_sep", "cd_sep_a", "cd_sep_col", "cd_sep_len", "cd_sep_th", "cd_lab_pct", "cd_lab_col", "cd_lab_bold",
            "cd_val_pct", "cd_val_col", "cd_val_bold", "rows", "fit", "top_pct", "page_vw", "zoom"));

    static boolean isNew(SharedPreferences p) { return p.getInt(KEY, 0) >= CURRENT; }

    static SharedPreferences wrap(SharedPreferences base, Screen screen) { return new Prefs(base, screen); }

    private static final class Prefs implements SharedPreferences {
        private final SharedPreferences base;
        private final Screen screen;

        Prefs(SharedPreferences base, Screen screen) {
            this.base = base;
            this.screen = screen;
        }

        private Object look(String key) {
            return isNew(base) && !base.contains(key) ? value(key, screen.kind()) : null;
        }

        @Override public int getInt(String key, int def) {
            Object v = look(key);
            return v instanceof Integer ? (Integer) v : base.getInt(key, def);
        }

        @Override public boolean getBoolean(String key, boolean def) {
            Object v = look(key);
            return v instanceof Boolean ? (Boolean) v : base.getBoolean(key, def);
        }

        @Override public Map<String, ?> getAll() { return base.getAll(); }
        @Override public String getString(String key, String def) { return base.getString(key, def); }
        @Override public Set<String> getStringSet(String key, Set<String> def) { return base.getStringSet(key, def); }
        @Override public long getLong(String key, long def) { return base.getLong(key, def); }
        @Override public float getFloat(String key, float def) { return base.getFloat(key, def); }
        @Override public boolean contains(String key) { return base.contains(key); }
        @Override public Editor edit() { return base.edit(); }

        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
            base.registerOnSharedPreferenceChangeListener(l);
        }

        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
            base.unregisterOnSharedPreferenceChangeListener(l);
        }
    }
}
