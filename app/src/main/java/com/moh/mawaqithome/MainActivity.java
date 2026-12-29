package com.moh.mawaqithome;

import android.annotation.TargetApi;
import android.content.res.ColorStateList;
import android.graphics.drawable.LayerDrawable;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ListView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Enumeration;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.app.Activity;
import android.app.Dialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.webkit.ValueCallback;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Mawaqit Home launcher.
 *
 * The live Mawaqit page fills the top part of the screen; a strip of app tiles (1-3 rows)
 * sits underneath; a floating category menu slides in from the left or right edge. After a
 * while without remote activity the tiles slide away and the page grows to the full screen
 * (screen saver), then the screen dims, goes black, and can put the device to sleep.
 */
public class MainActivity extends Activity {

    // ---------------------------------------------------------------- Config

    static final String DEFAULT_URL =
            "https://mawaqit.net/ar/byty-saarbrucken-66115-germany";

    private static final double DEFAULT_LAT = 49.2402;
    private static final double DEFAULT_LON = 6.9969;
    private static final String DEFAULT_CITY = "Saarbrücken";

    private static final long RELOAD_EVERY_MS = 3L * 60 * 60 * 1000;
    private static final long RETRY_AFTER_ERROR_MS = 20_000L;
    private static final long WEATHER_EVERY_MS = 10L * 60 * 1000;
    private static final long WEATHER_RETRY_MS = 2L * 60 * 1000;
    private static final long PRAYER_EVERY_MS = 60L * 60 * 1000;
    private static final long PRAYER_RETRY_MS = 10L * 60 * 1000;
    private static final long PIXEL_SHIFT_EVERY_MS = 60_000L;
    private static final long UPDATE_EVERY_MS = 6L * 60 * 60 * 1000;
    private static final long BUBBLE_MS = 1800L;

    // Tab kinds. The tab list is: favorites, TV, mobile, all, <custom categories>, settings
    private static final int K_FAV = 0, K_TV = 1, K_MOBILE = 2, K_ALL = 3, K_CUSTOM = 4, K_SYS = 5;

    private static final String[] STAGE_NAMES = {
            "إخفاء الأيقونات وتكبير الصفحة", "تعتيم الشاشة", "شاشة سوداء", "نوم الجهاز (يطفئ التلفزيون)"
    };
    private static final int[] STAGE_DEFAULTS = {10, 15, 20, 0};
    private static final int[] MINUTE_OPTIONS = {0, 1, 2, 3, 4, 5, 6, 8, 10, 12, 15, 20, 25, 30,
            40, 45, 60, 90, 120};
    private static final int[] TOP_PCT_OPTIONS = {70, 75, 78, 80, 82, 85, 88, 90};
    private static final float DIM_ALPHA = 0.65f;

    private static final int[][] SHIFTS = {
            {0, 0}, {3, 0}, {3, 3}, {0, 3}, {-3, 3}, {-3, 0}, {-3, -3}, {0, -3}, {3, -3}
    };

    private static final String MOVE_HINT = "↔ وضع التحريك: يمين/يسار للتحريك • OK للتثبيت";
    private static final String APP_DETAILS_ACTION = "android.settings.APPLICATION_DETAILS_SETTINGS";
    static final String[] PRAYER_NAMES = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
    private static final String[] MONTHS = {"كانون الثاني", "شباط", "آذار", "نيسان", "أيار",
            "حزيران", "تموز", "آب", "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول"};
    private static final String[] CAT_ICONS = {"📁", "📡", "🎬", "🛠", "🎮", "📚", "🎵", "⭐",
            "🏠", "🌐", "📺", "🔧"};

    /** The mosque's full-year calendar from the page (never confData.times: it can be a weeks-old cached copy). */
    private static final String JS_TIMES =
            "(function(){try{var c=(typeof confData!=='undefined')?confData:window.confData;"
                    + "if(!c||!c.calendar||c.calendar.length!==12)return null;"
                    + "return JSON.stringify({calendar:c.calendar,iqamaCalendar:c.iqamaCalendar||null,"
                    + "name:c.name||'',jumua:c.jumua||'',imsakNbMinBeforeFajr:c.imsakNbMinBeforeFajr||0});}catch(e){return null;}})()";

    /** The five times the mosque page itself shows (".prayers .time"), for the match check. */
    private static final String JS_PAGE_TIMES =
            "(function(){try{var r=[],e=document.querySelectorAll('.prayers .time');"
                    + "for(var i=0;i<e.length&&r.length<5;i++)r.push((e[i].innerText||e[i].textContent||'').trim());"
                    + "return r.length===5?JSON.stringify(r):null;}catch(x){return null;}})()";

    private static class Shortcut {
        final String icon, label;
        final String[] actions;

        Shortcut(String icon, String label, String... actions) {
            this.icon = icon;
            this.label = label;
            this.actions = actions;
        }
    }

    // "#..." entries are handled inside the launcher itself.
    private static final Shortcut[] SHORTCUTS = {
            new Shortcut("🕌", "إعدادات Mawaqit Home", "#settings"),
            new Shortcut("⚙️", "إعدادات الجهاز", "android.settings.SETTINGS"),
            new Shortcut("📶", "الشبكة / Wi-Fi", "android.settings.WIFI_SETTINGS",
                    "android.settings.WIRELESS_SETTINGS"),
            new Shortcut("🖥", "الشاشة", "android.settings.DISPLAY_SETTINGS",
                    "android.settings.SETTINGS"),
            new Shortcut("🔊", "الصوت", "android.settings.SOUND_SETTINGS",
                    "android.settings.SETTINGS"),
            new Shortcut("🔵", "البلوتوث والأجهزة", "android.settings.BLUETOOTH_SETTINGS",
                    "android.settings.SETTINGS"),
            new Shortcut("📦", "إدارة التطبيقات", "android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS",
                    "android.settings.APPLICATION_SETTINGS", "android.settings.SETTINGS"),
            new Shortcut("🗄", "التخزين", "android.settings.INTERNAL_STORAGE_SETTINGS",
                    "android.settings.SETTINGS"),
            new Shortcut("🛠", "خيارات المطوّر", "android.settings.APPLICATION_DEVELOPMENT_SETTINGS",
                    "android.settings.SETTINGS"),
            new Shortcut("⏰", "فحص أوقات الصلاة والإيقاظ", "#prayer"),
            new Shortcut("👁", "التطبيقات المخفية", "#hidden"),
            new Shortcut("📤", "نسخ احتياطي للإعدادات", "#backup"),
            new Shortcut("📥", "استعادة الإعدادات", "#restore"),
            new Shortcut("🔄", "تحديث الصفحة", "#reload")
    };

    // ---------------------------------------------------------------- State

    private static class AppEntry {
        final String pkg, cls, label;
        final Drawable icon;
        final boolean tv;
        Drawable banner;                 // TV banner (only loaded for the rectangular styles)

        AppEntry(String pkg, String cls, String label, Drawable icon, boolean tv) {
            this.pkg = pkg;
            this.cls = cls;
            this.label = label;
            this.icon = icon;
            this.tv = tv;
        }
    }

    private static class Tab {
        String id, name, icon;
        int kind;
        Cat cat;   // for K_CUSTOM
    }

    private static class Cat {
        String id, name, icon;
        final List<String> pkgs = new ArrayList<>();
    }

    private static class Day {
        String icon = "☁️", date = "";
        long max, min, hum = -1, rain = -1, wind = -1, uv = -1;
    }

    private static class WeatherData {
        final Day[] days = new Day[3];
        long curTemp, curHum, curFeels = -999, curWind = -1;
        String curIcon = "☁️";
        int phase = 0;            // 0 day, 1 dusk/dawn, 2 night
        int code = -1;            // WMO weather code of the current conditions
    }

    private interface Pick {
        void on(int index);
    }

    private interface TextCb {
        void on(String text);
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean destroyed = false;

    private FrameLayout root, shiftLayer;
    private WebView webView;
    private TextView devLabel;               // small "current device" pill, top centre
    private String url;

    // weather card
    private LinearLayout weatherCard;
    private TextView weatherCity, weatherAge;
    private final TextView[] wDay = new TextView[3], wIcon = new TextView[3],
            wTemp = new TextView[3], wSub = new TextView[3];
    private final LinearLayout[] wFlds = new LinearLayout[3];
    private final TextView[][] wFld = new TextView[3][5];
    private final int[] wFldW = new int[5];
    private View wSep;
    private boolean wMove = false;
    private LinearLayout daysBox;
    private final LinearLayout[] dayView = new LinearLayout[3];
    private static final Map<String, Integer> lastPos = new HashMap<>();   // survives a rebuild of the screen
    private ServerSocket logSrv;
    private WeatherData weather;
    private long weatherAt = 0L;
    private boolean weatherFailed = false;

    // bottom strip
    private LinearLayout strip, topRow, badge, grid;
    private TextView badgeIcon, nameLabel;
    private HorizontalScrollView rowScroll;
    private View hair;
    private final List<View> tiles = new ArrayList<>();

    // floating category menu
    private class CapScroll extends ScrollView {
        int maxH = 0;

        CapScroll(Context c) { super(c); }

        @Override protected void onMeasure(int w, int h) {
            if (maxH > 0) h = MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST);
            super.onMeasure(w, h);
        }
    }

    private CapScroll railScroll;
    private LinearLayout railList;
    private final List<TextView> railItems = new ArrayList<>();
    private boolean railOpen = false;

    private TextView bubble;
    private boolean bubbleSticky = false;
    private View overlay;

    private final List<AppEntry> entries = new ArrayList<>();
    private final Map<String, AppEntry> byPkg = new HashMap<>();
    private final List<String> favs = new ArrayList<>();
    private final List<String> order = new ArrayList<>();
    private final List<String> hidden = new ArrayList<>();
    private final List<Cat> cats = new ArrayList<>();
    private final List<Tab> tabs = new ArrayList<>();
    private String lastSig = "";
    private int currentTab = 0;

    // geometry (computed in onSized)
    private int sizeW = 0, sizeH = 0, topH = 0, stripH = 0, tilePx = 0, iconPx = 0, railW = 0;
    private int rows = 1;
    private float pageRatio = 0.82f;
    private boolean fillMode = false;
    private boolean railRight = false;

    private boolean moveMode = false;
    private String movePkg = null;

    private static boolean splashDone = false;      // shown once per process start
    private FrameLayout splash;
    private TextView splashPct;
    private android.widget.ProgressBar splashBar;
    private int splashShown = 0;
    private boolean pageMain = true;                // false while the adhan / iqama screen is up
    private int stage = 0;                 // 0 normal, 1 page full-screen, 2 dimmed, 3 black
    private boolean sleepTried = false;
    private long lastInput = SystemClock.elapsedRealtime();
    private int shiftIdx = 0;
    private int lastDay = -1;
    private boolean resumeSaverPending = false;

    // health
    /** The launcher is resumed (main thread only); read by {@link SaverDream} before it pauses the shared JS timers. */
    static boolean inFront;
    /** The launcher exists, on screen or behind another app. */
    private static boolean alive;
    private boolean pageOk = false, errorThisLoad = false, resumed = false;
    /** Until this time (elapsedRealtime) no "no internet" notice: Wi-Fi needs a few seconds after standby. */
    private long netGraceUntil = 0L;
    private boolean timesMissing = false;    // no mosque times for today (already reported once)
    private boolean mqFailed = false;        // the last read of the mosque page failed
    private TextView timesBadge;             // "● أونلاين" / red "تعذر جلب أوقات الصلاة…"
    private boolean timesBadgeGreen = false; // only the green pill fades with the screen stages
    private boolean bubbleNet = false;                 // the bubble shows a network notice
    private static final long NET_GRACE_MS = 45_000L;
    private long pageLoadedAt = 0L;
    private String wdLast = "";
    private int wdSame = 0;
    private boolean wdPending = false;
    private long wdRecoverAt = 0L;
    private int pageColor = 0xFF0E3B2C;

    // updates
    private Updater.Info pendingInfo;
    private File readyApk;
    private boolean updBusy = false;

    private SharedPreferences prefs;
    private AudioManager audio;

    // ---------------------------------------------------------------- Tasks

    private final Runnable retryTask = new Runnable() {
        @Override public void run() { webView.loadUrl(url); }
    };

    private final Runnable reloadTask = new Runnable() {
        @Override public void run() {
            AppLog.info("PAGE", "scheduled reload");
            webView.reload();
            handler.postDelayed(this, RELOAD_EVERY_MS);
        }
    };

    private final Runnable weatherTask = new Runnable() {
        @Override public void run() { fetchWeather(); }
    };

    private final Runnable prayerTask = new Runnable() {
        @Override public void run() { extractPrayerTimes(); }
    };

    private final Runnable hideBubbleTask = new Runnable() {
        @Override public void run() { hideBubble(); }
    };

    private final Runnable railCloseTask = new Runnable() {
        @Override public void run() { closeRail(true); }
    };

    private final Runnable updateTask = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            handler.postDelayed(this, UPDATE_EVERY_MS);
            if (prefs.getInt("upd_mode", 1) != 0) checkUpdate(false);
        }
    };

    private static final String JS_HB =
            "(function(){try{return document.body.innerText.replace(/\\s+/g,' ').slice(0,4000);}"
                    + "catch(e){return 'x';}})()";

    /** Every 90 s: if the page text (it contains the ticking seconds) stops changing, reload. */
    private final Runnable watchdogTask = new Runnable() {
        @Override public void run() {
            handler.postDelayed(this, 90_000L);
            if (!prefs.getBoolean("watchdog", true) || !pageOk || !resumed) {
                wdSame = 0;
                return;
            }
            wdPending = true;
            webView.evaluateJavascript(JS_HB, v -> {
                wdPending = false;
                if (v == null) return;
                if (v.equals(wdLast)) wdSame++;
                else {
                    wdSame = 0;
                    wdLast = v;
                }
                if (wdSame >= 3) recoverPage("page content frozen");
            });
            handler.postDelayed(() -> {
                if (wdPending) {
                    wdPending = false;
                    recoverPage("page not responding");
                }
            }, 20_000L);
        }
    };

    private final Runnable pageColorTask = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            handler.postDelayed(this, 5L * 60 * 1000);
            samplePageColor();
        }
    };

    private final BroadcastReceiver netRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!online()) {
                netNoticeSoon();
                return;
            }
            handler.removeCallbacks(netNoticeTask);
            if (bubbleNet) hideBubble();
            prefetchSounds();
            if (!pageOk || weatherFailed) {
                AppLog.info("NET", "back online -> refreshing");
                if (!pageOk) webView.loadUrl(url);
                if (weatherFailed) fetchWeather();
            }
        }
    };

    private final Runnable tickTask = new Runnable() {
        @Override public void run() {
            updateWeatherAge();
            int d = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
            if (lastDay != -1 && d != lastDay) {
                AppLog.info("PRAYER", "day changed -> re-reading prayer times");
                extractPrayerTimes();
                fetchWeather();
            }
            if (d != lastDay) autoBackup();
            lastDay = d;
            updateTimesBadge();
            maybeShowNotice();
            handler.postDelayed(this, 30_000L);
        }
    };

    private void applyOverscan() {
        int sw = shiftLayer.getWidth(), sh = shiftLayer.getHeight();
        if (sw < 100 || sh < 100) return;
        int mx = 0, my = 0;
        for (int[] sft : SHIFTS) { mx = Math.max(mx, Math.abs(dp(sft[0]))); my = Math.max(my, Math.abs(dp(sft[1]))); }
        shiftLayer.setPivotX(sw / 2f);
        shiftLayer.setPivotY(sh / 2f);
        shiftLayer.setScaleX(1f + 2f * (mx + dp(1)) / sw);     // overscan: shifting never exposes the root colour
        shiftLayer.setScaleY(1f + 2f * (my + dp(1)) / sh);
    }

    private final Runnable shiftTask = new Runnable() {
        @Override public void run() {
            boolean on = prefs.getBoolean("px_shift", true);
            shiftIdx = on ? (shiftIdx + 1) % SHIFTS.length : 0;
            applyOverscan();
            shiftLayer.setTranslationX(dp(SHIFTS[shiftIdx][0]));
            shiftLayer.setTranslationY(dp(SHIFTS[shiftIdx][1]));
            handler.postDelayed(this, PIXEL_SHIFT_EVERY_MS);
        }
    };

    private boolean idlePaused;

    /** False while the person is in another app: the launcher's timers stand still (see {@link IdleRule}). */
    private boolean idleCounts(boolean interactive) {
        long now = SystemClock.elapsedRealtime();
        if (!interactive && now - WakeUtil.wokeAt > 30_000L) WakeUtil.wokeAt = 0L;      // off again: that wake is over
        boolean counts = IdleRule.counts(resumed, interactive, WakeUtil.wokeAt,
                HomeWatch.connected && isTvDevice(this), HomeWatch.lastKeyAt);
        if (counts == idlePaused) {
            idlePaused = !counts;
            AppLog.info("IDLE", counts ? "sleep timer runs again" : "another app in front ("
                    + (HomeWatch.connected ? HomeWatch.lastForeign : "?") + ") -> sleep timer stands still");
        }
        return counts;
    }

    private final Runnable idleTask = new Runnable() {
        @Override public void run() {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            boolean interactive = pm == null || pm.isInteractive();
            if (!idleCounts(interactive)) {               // no saver, no sleep, no update install over another app
                handler.postDelayed(this, 10_000L);
                return;
            }
            if (openDialogs > 0) lastInput = SystemClock.elapsedRealtime();   // a menu is in use
            long idleMs = SystemClock.elapsedRealtime() - lastInput;
            int t1 = stageMinutes(0), t2 = stageMinutes(1), t3 = stageMinutes(2), t4 = stageMinutes(3);
            int target = 0;
            if (t3 > 0 && idleMs >= t3 * 60_000L) target = 3;
            else if (t2 > 0 && idleMs >= t2 * 60_000L) target = 2;
            else if (t1 > 0 && idleMs >= t1 * 60_000L) target = 1;

            boolean prayerNow = WakeScheduler.inWindow(prefs);
            if (prayerNow && target > 1) target = 1;
            if (quranRunning && target > 2) target = 2;     // reading on screen: dim at most, never black
            if (target != stage && sizeH > 0) applyStage(target, true);

            // a downloaded update is installed only while nobody is watching the launcher
            if (readyApk != null && stage >= 1 && !prayerNow && !updBusy) installUpdate(true);

            // never put the device to sleep in the middle of a Quran reading / athkar (it cut the sound after ~35 min)
            if (interactive && t4 > 0 && idleMs >= t4 * 60_000L && !prayerNow && !sleepTried && !quranRunning && !adhanRunning)
                sleepDevice();
            handler.postDelayed(this, 10_000L);
        }
    };

    // ------------------------------------------------------------ Lifecycle

    /** True on Fire TV / Android TV / Google TV class devices. */
    private static boolean isTvDevice(Context c) {
        try {
            int t = c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_TYPE_MASK;
            PackageManager pm = c.getPackageManager();
            return t == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
                    || pm.hasSystemFeature("android.software.leanback")
                    || pm.hasSystemFeature("amazon.hardware.fire_tv");
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Every TV gets the same layout: the interface is laid out as if the screen were 960 dp wide (exactly what a
     * 1080p Fire Stick shows), whatever the density the device reports (Google TV usually reports 1.33 / 1.5).
     * Phones and tablets keep their own density. Switchable in Settings > Sound, motion and look.
     */
    @Override
    protected void attachBaseContext(Context base) {
        try {
            if (isTvDevice(base) && base.getSharedPreferences("cfg", MODE_PRIVATE).getBoolean("norm_ui", true)) {
                android.util.DisplayMetrics dm = base.getResources().getDisplayMetrics();
                int w = Math.max(dm.widthPixels, dm.heightPixels);
                if (w >= 1000) {
                    android.content.res.Configuration cfg = new android.content.res.Configuration(
                            base.getResources().getConfiguration());
                    cfg.densityDpi = Math.round(160f * w / 960f);
                    super.attachBaseContext(base.createConfigurationContext(cfg));
                    return;
                }
            }
        } catch (Exception ignored) {
        }
        super.attachBaseContext(base);
        try {                                        // wall screens that are no TV box: the density of a phone would make everything tiny
            SharedPreferences p = base.getSharedPreferences("cfg", MODE_PRIVATE);
            android.util.DisplayMetrics dm = base.getResources().getDisplayMetrics();
            int small = Math.min(dm.widthPixels, dm.heightPixels);
            if (!isTvDevice(base) && small / dm.density >= 900f && p.getBoolean("norm_ui", true)
                    && (Look.isNew(p) || p.getInt("last_code", 0) == 0)) {
                android.content.res.Configuration c = new android.content.res.Configuration();
                c.densityDpi = Math.round(160f * small / 540f);
                applyOverrideConfiguration(c);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        applyOrientation(getSharedPreferences("cfg", MODE_PRIVATE));      // before the first layout: no turn at start
        super.onCreate(savedInstanceState);
        AppLog.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        prefs = Look.wrap(getSharedPreferences("cfg", MODE_PRIVATE), this::lookKind);
        if (prefs.getInt("last_code", 0) == 0 && !prefs.contains(Look.KEY))          // first start: the best look for this screen
            prefs.edit().putInt(Look.KEY, Look.CURRENT).apply();
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        TimeCfg.apply(this);
        resolveUrl(getIntent());
        loadLists();
        rows = Math.max(1, Math.min(3, prefs.getInt("rows", 1)));
        railRight = prefs.getInt("rail_side", 0) == 1;
        checkVersionChange();

        loadFonts();
        root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF05100C, 0xFF0B2A20}));

        shiftLayer = new FrameLayout(this);
        shiftLayer.setClipChildren(false);
        root.addView(shiftLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        webView.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) {
                setSplash(25 + p * 75 / 100);
            }

            @Override public boolean onConsoleMessage(android.webkit.ConsoleMessage cm) {
                String m = cm.message();
                if (m != null && m.startsWith("MHVID")) {
                    AppLog.info("VIDEO", m);
                    if (m.startsWith("MHVID playing")) videoErrors = 0;
                    else if (m.startsWith("MHVID error") && ++videoErrors <= 4 && bgVideo()) {
                        handler.postDelayed(() -> bgFetch(false), 4000L);     // try another clip
                    }
                }
                return true;
            }
        });
        webView.setFocusable(false);
        webView.setFocusableInTouchMode(false);
        configureWebView();
        shiftLayer.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        webView.loadUrl(url);                      // start the network as early as possible
        buildWeatherCard();
        buildCdCard();
        buildMoonCard();
        LogCloud.install(this);
        final Context statsCtx = getApplicationContext();
        AppLog.errorHook = () -> Stats.reportSoon(statsCtx);   // error details to the shared dashboard
        AdbBridge.forgetHelper(this);
        handler.postDelayed(logCloudTick, 25_000L);
        handler.postDelayed(() -> azPrefetch(false), 90_000L);
        buildPreBadge();
        notice = new NoticeBar(this, root, tf(true));
        alive = true;
        initTts();
        sync = new RemoteSync(this, prefs, syncHost);
        if (RemoteSync.configured(prefs)) sync.start();
        buildStrip();
        buildBubble();
        buildRail();
        buildDevLabel();
        buildTimesBadge();

        overlay = new View(this);
        overlay.setBackgroundColor(Color.BLACK);
        overlay.setAlpha(0f);
        overlay.setFocusable(false);
        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (!splashDone) buildSplash();
        else handler.postDelayed(this::askMosque, 2500L);            // after a full reset
        setContentView(root);
        applySounds(root);
        applyFont(root);
        getWindow().getDecorView().setSoundEffectsEnabled(prefs.getBoolean("sounds", true));
        hideSystemUi();

        reloadApps();
        buildTabs();
        String savedId = prefs.getString("tab_id", "");
        currentTab = tabIndexById(savedId);
        if (currentTab < 0) currentTab = favs.isEmpty() ? tabIndexByKind(K_ALL) : 0;

        // Came back after a background update while the screen saver was running
        Intent in = getIntent();
        if (in != null && in.getBooleanExtra("resume_saver", false)) {
            resumeSaverPending = true;
            lastInput = SystemClock.elapsedRealtime() - in.getLongExtra("idle_ms", 0L);
            stage = 1;
        }

        root.getViewTreeObserver().addOnGlobalLayoutListener(
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override public void onGlobalLayout() {
                        int w = root.getWidth(), h = root.getHeight();
                        if (w > 0 && h > 0 && (w != sizeW || h != sizeH)) {
                            sizeW = w;
                            sizeH = h;
                            onSized(w, h);
                        }
                    }
                });

        setSplash(25);
        handler.postDelayed(reloadTask, RELOAD_EVERY_MS);
        handler.postDelayed(pageStateTask, 4000L);
        handler.post(weatherTask);
        handler.post(tickTask);
        handler.postDelayed(idleTask, 10_000L);
        handler.postDelayed(shiftTask, PIXEL_SHIFT_EVERY_MS);
        handler.postDelayed(updateTask, 20_000L);
        handler.postDelayed(bgTask, 15_000L);
        handler.postDelayed(watchdogTask, 120_000L);
        handler.postDelayed(statsTask, 25_000L);
        try {
            registerReceiver(netRx, new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
        } catch (Exception e) {
            AppLog.error("NET", "register failed", e);
        }
        startNetGrace();
        if (!online()) netNoticeSoon();
        WakeScheduler.scheduleNext(this);
        KeepAlive.sync(this);
        handler.postDelayed(this::prefetchSounds, 30_000L);
        handler.postDelayed(this::maybeAskBatteryExempt, 45_000L);
        if (sReopen != null) {                       // a settings change rebuilt the screen: back to the same menu
            final String back = sReopen;
            sReopen = null;
            handler.postDelayed(() -> {
                if (!isFinishing() && topDlg == null) openScreen(back);
            }, 600L);
        }
        AppLog.info("APP", "created v" + Updater.currentName(this) + " url=" + url);

        if (getIntent().getBooleanExtra("wake", false)) doWake();
        handler.postDelayed(() -> handleAdhanIntent(getIntent()), 1500L);
    }

    /** Shared dashboard of all apps: anonymous statistics, message / forced update / block from the developer. */
    private final Runnable statsTask = new Runnable() {
        @Override public void run() {
            Stats.pingAsync(MainActivity.this, (msg, warn, minBuild, blocked) -> runOnUiThread(() -> {
                if (isFinishing()) return;
                if (blocked) {
                    dialog("⛔ Mawaqit Home").setMessage("تم حظر هذا الجهاز من قبل المطوّر.\n" + deviceCode())
                            .setPositiveButton("حسناً", null).show();
                } else if (msg != null) {
                    dialog(warn ? "⚠ رسالة من المطوّر" : "رسالة من المطوّر").setMessage(msg).setPositiveButton("حسناً", null).show();
                }
                if (minBuild > Updater.currentCode(MainActivity.this)) checkUpdate(false);
            }));
            handler.postDelayed(this, 12 * 3_600_000L);
        }
    };

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String old = url;
        resolveUrl(intent);
        if (!url.equals(old)) webView.loadUrl(url);
        if (intent.getBooleanExtra("wake", false)) doWake();
        boolean homeKey = intent.getBooleanExtra("from_home", false)
                || (intent.getCategories() != null && intent.getCategories().contains(Intent.CATEGORY_HOME));
        if (homeKey && quranRunning && !adhanRunning
                && SystemClock.elapsedRealtime() - qStartAt > 5_000L) {    // Home during Quran / athkar: end it
            AppLog.info("QURAN", "Home pressed -> ending the reading");
            stopQuran(false);
        }
        if (homeKey && !adhanRunning && !quranRunning) {                // Home button: show the main page
            intent.removeExtra("from_home");
            if (railOpen) closeRail(false);
            if (sizeH > 0) applyStage(0, false);
            showStripNow();
        }
        handleAdhanIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        inFront = true;
        webView.onResume();
        webView.resumeTimers();
        resumeNativeVideo();
        updateDevLabel();                     // the user may have renamed the device in its settings
        if (resumeSaverPending) {
            resumeSaverPending = false;       // keep the saver running after an update restart
        } else {
            lastInput = SystemClock.elapsedRealtime();
            sleepTried = false;
            if (sizeH > 0) applyStage(0, false);
        }
        if (reloadApps() && tilePx > 0) {
            buildTabs();
            showTab(currentTab, -1);
        }
        if (root.findFocus() == null) focusFirst();
        hideSystemUi();
        if (prefs.getBoolean("boot_guard", true) && !AdbShell.selfBlocked(this)
                && System.currentTimeMillis() - prefs.getLong("home_try_at", 0L) > 6L * 3600_000L && !isDefaultHome())
            handler.postDelayed(() -> forceLauncher(false), 6000L);
        long hc = prefs.getLong("home_conflict_at", 0L);
        if (hc > prefs.getLong("home_conflict_shown", 0L)) {
            prefs.edit().putLong("home_conflict_shown", hc).apply();
            final String who = prefs.getString("home_conflict", "");
            handler.postDelayed(() -> showBubble("⚠ تطبيق آخر يفرض نفسه كواجهة رئيسية: " + who
                    + " — عطّله أو أوقف خيار «Home override» فيه، وإلا يتبادل الظهور مع Mawaqit Home", 60_000L), 3000L);
        }
        if (prefs.getBoolean("home_watch", true) && !HomeWatch.enabled(this)) {
            if (!HomeWatch.enableSelf(this) && !AdbShell.blocked(this)
                    && System.currentTimeMillis() - prefs.getLong("hw_try_at", 0L) > 6L * 3600_000L)
                handler.postDelayed(() -> enableHomeWatch(false), 8000L);
        }
        startNetGrace();                                         // back from standby / the background: Wi-Fi may still be joining
        if (!pageOk && online()) {                               // back from the background with the network up again
            handler.removeCallbacks(retryTask);
            handler.postDelayed(retryTask, 800L);
        }
        KeepAlive.sync(this);
        long ts = prefs.getLong("prayers_ts", 0L);
        if (System.currentTimeMillis() - ts > 30L * 60 * 1000) {
            handler.removeCallbacks(prayerTask);
            handler.postDelayed(prayerTask, 4000L);
        }
    }

    @Override
    protected void onPause() {
        resumed = false;
        inFront = false;
        try {
            pauseNativeVideo();
        } catch (Exception ignored) {
        }
        webView.onPause();
        if (!SaverDream.showing) webView.pauseTimers();      // process-wide: would freeze the screensaver's page too
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        alive = false;
        if (adhanRunning) AdhanPrep.launcherPlaying = false;
        try {
            unregisterReceiver(netRx);
        } catch (Exception ignored) {
        }
        handler.removeCallbacksAndMessages(null);
        stopNativeVideo();
        stopLinkServer();
        shiftLayer.removeView(webView);
        webView.destroy();
        AppLog.info("APP", "destroyed");
        if (quranPlayer != null) quranPlayer.stop();
        if (sync != null) sync.stop();
        try {
            if (tts != null) tts.shutdown();
        } catch (Exception ignored) {
        }
        if (notice != null) notice.destroy();
        if (preInWm) {
            try {
                ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(preBadge);
            } catch (Exception ignored) {
            }
            preInWm = false;
        }
        phoneSrv.stop();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // Home screen: Back does nothing.
        if (!isTvDevice(this) && quranRunning) stopQuran(true);       // phones: the back gesture ends the reading
    }

    private boolean swallowTouch;

    /** Phones have no remote keys: a touch does what the first key press does (wake the screen, bring the strip back). */
    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) {
            lastInput = SystemClock.elapsedRealtime();
            swallowTouch = false;
            if (nightView != null && nightView.getAlpha() > 0.02f && !quranRunning && !adhanRunning) {
                nightLiftUntil = SystemClock.elapsedRealtime() + Math.max(1, prefs.getInt("nd_lift", 2)) * 60_000L;
                nightView.animate().cancel();
                nightView.animate().alpha(0f).setDuration(ms(400L)).start();
                swallowTouch = true;
            } else if (stage > 0) {
                applyStage(0, true);
                swallowTouch = true;
            } else if (stripHidden && !adhanRunning && !quranRunning && annView == null) {
                showStripNow();
                swallowTouch = true;
            } else scheduleStripHide();
        }
        if (swallowTouch) {
            if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) swallowTouch = false;
            return true;
        }
        return super.dispatchTouchEvent(e);
    }

    private static final String JS_STATE = "(function(){function vis(e){if(!e)return false;var r=e.getBoundingClientRect();"
            + "var c=getComputedStyle(e);return r.width>0&&r.height>0&&c.visibility!=='hidden'&&c.display!=='none';}"
            + "var cover='';function shown(e){if(!vis(e))return false;"
            + "for(var n=e;n&&n.nodeType===1;n=n.parentElement){if(parseFloat(getComputedStyle(n).opacity)<0.2)return false;}"
            + "var r=e.getBoundingClientRect(),pts=[[.5,.5],[.25,.3],[.75,.7],[.5,.15]],hid=0;"
            + "for(var i=0;i<pts.length;i++){var t=document.elementFromPoint(r.left+r.width*pts[i][0],r.top+r.height*pts[i][1]);"
            + "if(t&&!e.contains(t)&&!t.contains(e)){hid++;cover=String(t.className||t.id||t.tagName).slice(0,40);}}"
            + "return hid<2;}"
            + "var p=document.querySelector('.prayers');"
            + "function iq(){var all=document.querySelectorAll('body *');for(var i=0;i<all.length;i++){var e=all[i];"
            + "if(e.children.length>0)continue;var t=(e.textContent||'').trim();if(!t||t.length>60)continue;"
            + "if(/(الإقامة|الاقامة|إقامة|اقامة|iqama|iqamah|الأذان|الآذان|الاذان|أذان|اذان|adhan|athan|azan)/i.test(t)&&vis(e)){var f=parseFloat(getComputedStyle(e).fontSize)||0;"
            + "if(f>=(innerHeight>innerWidth?innerWidth*.07:36))return true;}}return false;}"
            + "if(!shown(p))return '0:'+cover;return iq()?'2':'1';})()";

    private final Runnable pageStateTask = new Runnable() {
        @Override public void run() {
            handler.postDelayed(this, 2000L);
            if (!pageOk || stage != 0) return;
            webView.evaluateJavascript(JS_STATE, v -> {
                boolean main = v == null || v.startsWith("\"1");
                if (main != pageMain) {
                    pageMain = main;
                    AppLog.info("PAGE", main ? "main screen (prayer times visible)"
                            : "prayer times hidden/covered (adhan, iqama, athkar, hadith…) state=" + v);
                    applyWeatherVis(true);
                }
            });
        }
    };

    /** Cards (weather, countdowns, moon) step aside while the adhan / iqama is on screen. */
    private boolean cardsVisible() {
        if (!prefs.getBoolean("w_hide_adhan", true)) return true;
        return pageMain && !adhanRunning && iqView == null && annView == null;
    }

    private void applyWeatherVis(boolean animate) {
        applyCdVis(animate);
        if (weatherCard == null || !prefs.getBoolean("w_show", true)) return;
        boolean visible = cardsVisible();
        int pcl = prefs.getInt("sv_clear", 0);
        float full = (stage >= 1 && stage <= 2 && pcl > 0) ? 1f - pcl / 100f : 1f;
        weatherCard.animate().alpha(visible ? full : 0f).setDuration(animate ? ms(600L) : 0L).start();
    }

    private void doWake() {
        AppLog.info("WAKE", "woken by the pre-adhan alarm");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        sleepTried = false;
        lastInput = SystemClock.elapsedRealtime();
        if (sizeH > 0) applyStage(0, false);
        WakeScheduler.scheduleNext(this);
    }

    /** Remembers the running version; after an update it queues a "updated" notice. */
    private void checkVersionChange() {
        int now = Updater.currentCode(this);
        int last = prefs.getInt("last_code", 0);
        if (last != 0 && last != now) {
            String n = "✓ تم تحديث التطبيق إلى الإصدار " + Updater.currentName(this);
            prefs.edit().putString("notice", n).apply();
            AppLog.info("UPDATE", "updated " + last + " -> " + now);
        }
        prefs.edit().putInt("last_code", now).apply();
    }

    private void maybeShowNotice() {
        if (stage != 0 || bubbleSticky) return;
        String n = prefs.getString("notice", "");
        if (n != null && !n.isEmpty() && sizeH > 0) {
            prefs.edit().remove("notice").apply();
            showBubble(n, 9000L);
        }
    }

    // ------------------------------------------------------------------ URL

    private void buildSplash() {
        splash = new FrameLayout(this);
        splash.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF05100C, 0xFF0B2A20}));
        splash.setClickable(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        android.widget.ImageView logo = new android.widget.ImageView(this);
        logo.setImageResource(R.drawable.banner);
        logo.setAdjustViewBounds(true);
        col.addView(logo, new LinearLayout.LayoutParams(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView nm = text(22, true);
        nm.setText("Mawaqit Home");
        nm.setGravity(Gravity.CENTER);
        nm.setPadding(0, dp(14), 0, dp(14));
        col.addView(nm, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        splashBar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        splashBar.setMax(100);
        splashBar.getProgressDrawable().setColorFilter(0xFFF4C95D, android.graphics.PorterDuff.Mode.SRC_IN);
        col.addView(splashBar, new LinearLayout.LayoutParams(dp(300), dp(8)));
        splashPct = text(16, true);
        splashPct.setGravity(Gravity.CENTER);
        splashPct.setTextColor(0xFFF4C95D);
        splashPct.setPadding(0, dp(10), 0, 0);
        col.addView(splashPct, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        splash.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        root.addView(splash, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setSplash(5);
        handler.postDelayed(this::hideSplash, 30_000L);      // never block the screen for good
    }

    private void setSplash(int pct) {
        if (splash == null) return;
        pct = Math.max(splashShown, Math.min(100, pct));
        splashShown = pct;
        splashBar.setProgress(pct);
        splashPct.setText(pct + "%");
    }

    private void hideSplash() {
        if (splash == null) return;
        final View sp = splash;
        splash = null;
        splashDone = true;
        sp.animate().alpha(0f).setDuration(450).withEndAction(() -> root.removeView(sp)).start();
        handler.postDelayed(this::askMosque, 1500L);
    }

    private void resolveUrl(Intent intent) {
        String extra = intent != null ? intent.getStringExtra("url") : null;
        if (extra != null && extra.startsWith("https://")) {
            prefs.edit().putString("url_v2", extra).apply();
        }
        url = prefs.getString("url_v2", DEFAULT_URL);
    }

    // -------------------------------------------------------------- WebView

    private void configureWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(!WakeScheduler.mosqueChosen(prefs));   // no sound of the sample page
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(desktopUserAgent(s.getUserAgentString()));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String target) {
                return false;
            }

            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view,
                                                                              android.webkit.WebResourceRequest r) {
                String p = r.getUrl().getPath();
                if (p != null && p.startsWith("/__mhbg/bg_")) {
                    try {
                        File bf = Backgrounds.file(MainActivity.this,
                                p.endsWith("1.jpg") ? 1 : 0);
                        if (bf.exists()) {
                            android.webkit.WebResourceResponse resp = new android.webkit.WebResourceResponse(
                                    "image/jpeg", null, new java.io.FileInputStream(bf));
                            java.util.Map<String, String> hd = new HashMap<>();
                            hd.put("Cache-Control", "no-store");
                            resp.setResponseHeaders(hd);
                            return resp;
                        }
                    } catch (Exception e) {
                        AppLog.info("BG", "serve failed: " + e);
                    }
                }
                if (p != null && p.startsWith("/__mhfont/") && p.endsWith(".ttf")) {
                    try {
                        String name = p.substring("/__mhfont/".length());
                        if (name.contains("/") || name.contains("..")) return null;
                        android.webkit.WebResourceResponse resp = new android.webkit.WebResourceResponse(
                                "font/ttf", null, getAssets().open("fonts/" + name));
                        java.util.Map<String, String> hd = new HashMap<>();
                        hd.put("Access-Control-Allow-Origin", "*");
                        resp.setResponseHeaders(hd);
                        return resp;
                    } catch (Exception e) {
                        AppLog.info("FONT", "page font not found: " + p);
                    }
                }
                return null;
            }

            @Override
            public void onPageStarted(WebView view, String u, Bitmap favicon) {
                errorThisLoad = false;
                setSplash(30);
            }

            @Override
            public void onPageFinished(WebView view, String finishedUrl) {
                if (errorThisLoad) return;          // Android also calls this after a failed load
                pageOk = true;
                setSplash(100);
                handler.postDelayed(MainActivity.this::hideSplash, 500L);
                pageLoadedAt = System.currentTimeMillis();
                wdSame = 0;
                wdLast = "";
                handler.removeCallbacks(retryTask);
                handler.removeCallbacks(pageColorTask);
                handler.postDelayed(pageColorTask, 6000L);
                if (bubbleSticky) hideBubble();
                handler.removeCallbacks(prayerTask);
                handler.postDelayed(prayerTask, 5000L);
                applyPageCss();
                handler.postDelayed(MainActivity.this::applyPageCss, 2500L);
            }

            @TargetApi(23)
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame()) pageFailed(String.valueOf(error.getDescription()));
            }

            @SuppressWarnings("deprecation")
            @Override
            public void onReceivedError(WebView view, int errorCode,
                                        String description, String failingUrl) {
                if (failingUrl != null && failingUrl.equals(url)) pageFailed(description);
            }
        });
    }

    private void startNetGrace() {
        netGraceUntil = SystemClock.elapsedRealtime() + NET_GRACE_MS;
    }

    /** The network notice appears only if the problem is still there after the grace period. */
    private void netNoticeSoon() {
        handler.removeCallbacks(netNoticeTask);
        long wait = Math.max(netGraceUntil - SystemClock.elapsedRealtime(), 15_000L);
        handler.postDelayed(netNoticeTask, wait);
    }

    private final Runnable netNoticeTask = () -> {
        if (destroyed) return;
        if (online() && pageOk) {
            if (bubbleNet) hideBubble();
            return;
        }
        if (!online() || !pageOk) showNetNotice();
    };

    private void showNetNotice() {
        if (adhanRunning || annView != null) return;                  // the adhan plays from the device: no network notice over it
        boolean on = online();
        if (on && pageOk) return;
        showBubble(on ? "⚠ تعذّر تحميل الصفحة… إعادة المحاولة"
                : "⚠ لا يوجد اتصال بالإنترنت — بانتظار الشبكة…", 0L);
        bubbleNet = true;
    }

    private void pageFailed(String why) {
        AppLog.info("PAGE", "load failed: " + why);
        errorThisLoad = true;
        pageOk = false;
        updateTimesBadge();
        boolean grace = SystemClock.elapsedRealtime() < netGraceUntil;
        if (!online() || grace) netNoticeSoon();                      // just woken up: give Wi-Fi / DNS time first
        else showNetNotice();
        handler.removeCallbacks(retryTask);
        handler.postDelayed(retryTask, grace ? 5_000L : RETRY_AFTER_ERROR_MS);
    }

    static String desktopUserAgent(String ua) {
        if (ua == null) ua = "";
        String chrome = "120.0.0.0";
        java.util.regex.Matcher m =
                java.util.regex.Pattern.compile("Chrome/([\\d.]+)").matcher(ua);
        if (m.find()) chrome = m.group(1);
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                + "Chrome/" + chrome + " Safari/537.36";
    }

    // ------------------------------------------------------- Network helpers

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toString("UTF-8");
    }

    private static String httpGet(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "MawaqitHome/2.1");
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            return readAll(c.getInputStream());
        } finally {
            c.disconnect();
        }
    }

    // ------------------------------------------------------------- Location

    private boolean manualLocation() {
        return "manual".equals(prefs.getString("loc_mode", "auto"));
    }

    private String currentCity() {
        String c = manualLocation() ? prefs.getString("city", "") : prefs.getString("ip_city", "");
        return c == null || c.isEmpty() ? DEFAULT_CITY : c;
    }

    private double[] resolveLocation() {
        try {
            if (manualLocation()) {
                return new double[]{Double.parseDouble(prefs.getString("lat", "")),
                        Double.parseDouble(prefs.getString("lon", ""))};
            }
            long age = System.currentTimeMillis() - prefs.getLong("ip_ts", 0L);
            if (!prefs.contains("ip_lat") || !prefs.getBoolean("ip_fix", false) || age > 12L * 60 * 60 * 1000) ipLookup();
            if (prefs.contains("ip_lat")) {
                return new double[]{Double.parseDouble(prefs.getString("ip_lat", "")),
                        Double.parseDouble(prefs.getString("ip_lon", ""))};
            }
        } catch (Exception e) {
            AppLog.error("LOC", "resolve failed", e);
        }
        return new double[]{DEFAULT_LAT, DEFAULT_LON};
    }

    /** IP services return ASCII ("Saarbrucken"); the geocoder gives the real spelling (ü ä ö ß). */
    private String properName(String name, double lat, double lon) {
        if (name == null || name.isEmpty()) return name;
        try {
            String u = "https://geocoding-api.open-meteo.com/v1/search?name="
                    + URLEncoder.encode(name, "UTF-8") + "&count=10&language=de&format=json";
            JSONArray r = new JSONObject(httpGet(u)).optJSONArray("results");
            double best = 1e9;
            String bn = name;
            for (int i = 0; r != null && i < r.length(); i++) {
                JSONObject o = r.getJSONObject(i);
                double d = Math.abs(o.getDouble("latitude") - lat) + Math.abs(o.getDouble("longitude") - lon);
                if (d < best) {
                    best = d;
                    bn = o.optString("name", name);
                }
            }
            if (best < 0.5) return bn;
        } catch (Exception e) {
            AppLog.info("LOC", "name lookup failed: " + e);
        }
        return name;
    }

    private void ipLookup() {
        String[] urls = {"https://ipwho.is/?fields=success,latitude,longitude,city",
                "https://ipapi.co/json/"};
        for (String u : urls) {
            try {
                JSONObject j = new JSONObject(httpGet(u));
                if (j.has("success") && !j.optBoolean("success", true)) continue;
                double lat = j.getDouble("latitude"), lon = j.getDouble("longitude");
                String city = properName(j.optString("city", ""), lat, lon);
                prefs.edit().putString("ip_lat", Double.toString(lat))
                        .putString("ip_lon", Double.toString(lon))
                        .putString("ip_city", city).putBoolean("ip_fix", true)
                        .putLong("ip_ts", System.currentTimeMillis()).apply();
                AppLog.info("LOC", "IP location: " + city + " " + lat + "," + lon);
                return;
            } catch (Exception e) {
                AppLog.info("LOC", "IP lookup failed (" + u + "): " + e);
            }
        }
    }

    // -------------------------------------------------------------- Weather

    private static String weatherIcon(int c, boolean day) {
        if (!day) {
            if (c == 0 || c == 1) return "🌙";
            if (c == 2) return "☁️";
        }
        return weatherIcon(c);
    }

    private static String weatherIcon(int c) {
        if (c == 0) return "☀️";
        if (c == 1) return "🌤";
        if (c == 2) return "⛅";
        if (c == 3) return "☁️";
        if (c == 45 || c == 48) return "🌫";
        if (c >= 51 && c <= 57) return "🌦";
        if (c >= 61 && c <= 67) return "🌧";
        if (c >= 71 && c <= 77) return "❄️";
        if (c >= 80 && c <= 82) return "🌦";
        if (c == 85 || c == 86) return "🌨";
        if (c >= 95) return "⛈";
        return "☁️";
    }

    private void fetchWeather() {
        handler.removeCallbacks(weatherTask);
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final WeatherData wd = loadWeather();
                    handler.post(new Runnable() {
                        @Override public void run() {
                            if (destroyed) return;
                            weather = wd;
                            weatherAt = System.currentTimeMillis();
                            weatherFailed = false;
                            updateWeatherUi();
                        }
                    });
                    if (!destroyed) handler.postDelayed(weatherTask, WEATHER_EVERY_MS);
                } catch (Exception e) {
                    AppLog.error("WEATHER", "fetch failed", e);
                    handler.post(new Runnable() {
                        @Override public void run() {
                            weatherFailed = true;
                            updateWeatherAge();
                        }
                    });
                    if (!destroyed) handler.postDelayed(weatherTask, WEATHER_RETRY_MS);
                }
            }
        }, "weather").start();
    }

    private WeatherData loadWeather() throws Exception {
        double[] loc = resolveLocation();
        String head = "https://api.open-meteo.com/v1/forecast?latitude=" + loc[0]
                + "&longitude=" + loc[1]
                + "&current=temperature_2m,relative_humidity_2m,weather_code";
        String tail = "&timezone=auto&forecast_days=3";
        String curX = ",apparent_temperature,wind_speed_10m,is_day";
        String basic = "weather_code,temperature_2m_max,temperature_2m_min";
        String body;
        try {
            body = httpGet(head + curX + "&daily=" + basic + ",relative_humidity_2m_mean,"
                    + "precipitation_probability_max,wind_speed_10m_max,uv_index_max,sunrise,sunset" + tail);
        } catch (IOException e) {
            try {
                body = httpGet(head + "&daily=" + basic + ",relative_humidity_2m_mean,"
                        + "precipitation_probability_max" + tail);
            } catch (IOException e2) {
                body = httpGet(head + "&daily=" + basic + tail);     // fall back to the basic fields
            }
        }
        JSONObject j = new JSONObject(body);
        WeatherData wd = new WeatherData();

        JSONObject cur = j.getJSONObject("current");
        wd.curTemp = Math.round(cur.getDouble("temperature_2m"));
        wd.curHum = Math.round(cur.getDouble("relative_humidity_2m"));
        boolean isDay = !cur.has("is_day") || cur.optInt("is_day", 1) == 1;
        wd.curIcon = weatherIcon(cur.getInt("weather_code"), isDay);
        wd.code = cur.getInt("weather_code");
        wd.phase = isDay ? 0 : 2;
        if (cur.has("apparent_temperature") && !cur.isNull("apparent_temperature"))
            wd.curFeels = Math.round(cur.getDouble("apparent_temperature"));
        if (cur.has("wind_speed_10m") && !cur.isNull("wind_speed_10m"))
            wd.curWind = Math.round(cur.getDouble("wind_speed_10m"));

        JSONObject d = j.getJSONObject("daily");
        JSONArray wc = d.getJSONArray("weather_code");
        JSONArray mx = d.getJSONArray("temperature_2m_max");
        JSONArray mn = d.getJSONArray("temperature_2m_min");
        JSONArray hm = d.optJSONArray("relative_humidity_2m_mean");
        JSONArray rn = d.optJSONArray("precipitation_probability_max");
        JSONArray tm = d.optJSONArray("time");
        JSONArray wn = d.optJSONArray("wind_speed_10m_max");
        JSONArray uvA = d.optJSONArray("uv_index_max");
        try {                                   // dusk/dawn = within 50 min of sunrise/sunset
            String now = cur.optString("time", "");
            JSONArray sr = d.optJSONArray("sunrise"), ss = d.optJSONArray("sunset");
            if (now.length() >= 16 && sr != null && ss != null) {
                int n = hm(now), r = hm(sr.getString(0)), t = hm(ss.getString(0));
                if (Math.abs(n - r) <= 50 || Math.abs(n - t) <= 50) wd.phase = 1;
                else wd.phase = n >= r && n < t ? 0 : 2;
            }
        } catch (Exception ignored) {
        }
        for (int i = 0; i < 3; i++) {
            Day day = new Day();
            day.icon = weatherIcon(wc.getInt(i));
            day.max = Math.round(mx.getDouble(i));
            day.min = Math.round(mn.getDouble(i));
            day.hum = (hm != null && !hm.isNull(i)) ? Math.round(hm.getDouble(i)) : -1;
            day.rain = (rn != null && !rn.isNull(i)) ? Math.round(rn.getDouble(i)) : -1;
            day.wind = (wn != null && !wn.isNull(i)) ? Math.round(wn.getDouble(i)) : -1;
            day.uv = (uvA != null && !uvA.isNull(i)) ? Math.round(uvA.getDouble(i)) : -1;
            if (tm != null) {
                String[] p = tm.getString(i).split("-");       // 2026-11-19
                if (p.length == 3) {
                    day.date = String.format(Locale.US, "%02d/%02d",
                            Integer.parseInt(p[2]), Integer.parseInt(p[1]));   // day/month
                }
            }
            wd.days[i] = day;
        }
        return wd;
    }

    private static int hm(String iso) {        // "2026-11-21T07:47" -> minutes of day
        return Integer.parseInt(iso.substring(11, 13)) * 60 + Integer.parseInt(iso.substring(14, 16));
    }

    private float unit() {
        int w = sizeW > 0 ? sizeW : getResources().getDisplayMetrics().widthPixels;
        if (portrait()) return Math.max(0.6f, Math.min(4f, w / 480f));   // a narrow screen seen from close by
        return Math.max(0.6f, Math.min(2.4f, w / 1280f));
    }

    /** Weather-card pixel size: scales with the screen width and the "card size" setting. */
    /** Fine control: value saved in half-dp steps (can be negative). Falls back to the automatic value when not set. */
    private int fine(String k, int auto) {
        return prefs.contains(k) ? Math.round(prefs.getInt(k, 0) * getResources().getDisplayMetrics().density / 2f) : auto;
    }

    private int fineSteps(int px) {
        return Math.round(px * 2f / getResources().getDisplayMetrics().density);
    }

    private int gCity() { return fine("w_f_cgap", tgt(3)); }

    /** Size (px-scaled) of the detail line: humidity, rain, wind… with their icons. */
    private float dsz() { return 10f * Math.max(50, Math.min(250, prefs.getInt("w_dsz", 100))) / 100f; }

    private int gDayIcon() { return fine("w_f_dayicon", tgt(prefs.getInt("w_gap", 2))); }

    private int gIconTemp() { return fine("w_f_icontemp", tgt(prefs.getInt("w_gap", 2))); }

    private int gSub() { return fine("w_f_sub", tgt(prefs.getInt("w_gap", 2))); }

    private int gCol() { return fine("w_f_col", tgt(prefs.getInt("w_colgap", 2))); }

    private int gRow() { return fine("w_f_row", tgt(prefs.getInt("w_rowgap", 1))); }

    private int gDate() { return fine("w_f_date", 0); }

    // temperature colour scale: cold blue → icy cyan → mild white → warm yellow → orange → hot red
    private static final int[] HEAT_T = {-15, -5, 0, 8, 15, 21, 27, 33, 39};
    private static final int[] HEAT_C = {0xFF5B6CFF, 0xFF5FA8FF, 0xFF8FD8FF, 0xFFCFF0FF, 0xFFF4F7EC, 0xFFFFE680,
            0xFFFFB347, 0xFFFF6B4A, 0xFFFF3B5C};

    private static int heatColor(int t) {
        if (t <= HEAT_T[0]) return HEAT_C[0];
        for (int i = 1; i < HEAT_T.length; i++)
            if (t <= HEAT_T[i]) return blend(HEAT_C[i - 1], HEAT_C[i], (t - HEAT_T[i - 1]) / (float) (HEAT_T[i] - HEAT_T[i - 1]));
        return HEAT_C[HEAT_C.length - 1];
    }

    /** Colours every temperature in the text by its value (off, or a fixed colour chosen → plain text). */
    private CharSequence heat(String txt) {
        if (txt == null || !prefs.getBoolean("w_heat", true) || prefs.getInt("w_temp_col", 0) > 0) return txt;
        android.text.SpannableString sp = new android.text.SpannableString(txt);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("-?\\d+°").matcher(txt);
        while (m.find()) {
            try {
                int t = Integer.parseInt(txt.substring(m.start(), m.end() - 1));
                sp.setSpan(new android.text.style.ForegroundColorSpan(heatColor(t)), m.start(), m.end(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } catch (Exception ignored) {
            }
        }
        return sp;
    }

    private float wp(String k) {
        return Math.max(30, Math.min(300, prefs.getInt(k, 100))) / 100f;
    }

    private static final String[] WX_COL_NAMES = {"تلقائي", "ذهبي", "أبيض", "أخضر فاتح", "أزرق فاتح", "برتقالي", "وردي", "رمادي", "لون الواجهة"};
    private static final String[] WX_BG_NAMES = {"تلقائي (حسب الوقت)", "أسود", "أخضر داكن", "أزرق داكن", "بنفسجي داكن", "رمادي داكن"};

    /** Colour chosen for a weather element, or the built-in colour when left on automatic. */
    private int wcol(String key, int auto) {
        int i = prefs.getInt(key, 0);
        if (i <= 0 || i > CD_COLS.length) return auto;
        return CD_COLS[i - 1] == 0 ? acc() : CD_COLS[i - 1];
    }

    private int gLine() { return fine("w_f_line", tgt(0)); }

    private int gIn() { return fine("w_f_in", tgt(prefs.getInt("w_inrow", 1))); }

    private int padL() { return fine("w_f_padl", wpad()); }

    private int padR() { return fine("w_f_padr", wpad()); }

    private int padT() { return fine("w_f_padt", wpad() * 3 / 5); }

    private int padB() { return fine("w_f_padb", wpad() / 2); }

    private int wpad() {
        return tgt(prefs.getInt("w_pad", 5));
    }

    /** A gap, shrunk by the "tighten" setting (0-100%). */
    private int tgt(float v) {
        return Math.round(wsc(v) * (100 - Math.max(0, Math.min(100, prefs.getInt("w_tight", 40)))) / 100f);
    }

    /** Negative margin that trims the font's own leading above/below a line. */
    private int lead(TextView t) {
        return -Math.round(t.getTextSize() * 0.14f * Math.max(0, Math.min(100, prefs.getInt("w_tight", 40))) / 100f);
    }

    private int wsc(float v) {
        return Math.round(v * unit() * prefs.getInt("w_size", 100) / 100f);
    }

    private void setPx(TextView t, float size) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, wsc(size) * Math.max(60, Math.min(200, prefs.getInt("font_pct", 100)))
                / 100f * Math.max(50, Math.min(250, prefs.getInt("w_font", 100))) / 100f);
    }

    private void buildWeatherCard() {
        weatherCard = new LinearLayout(this);
        weatherCard.setOrientation(LinearLayout.VERTICAL);
        weatherCard.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        weatherCity = text(12, true);
        weatherCity.setTextColor(0xFFF4C95D);
        weatherCity.setTextDirection(View.TEXT_DIRECTION_RTL);
        weatherCity.setGravity(Gravity.CENTER);
        weatherCity.setSingleLine(true);
        weatherCity.setEllipsize(null);
        weatherCard.addView(weatherCity, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        wSep = new View(this);
        wSep.setBackgroundColor(0x22FFFFFF);
        weatherCard.addView(wSep, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1));

        daysBox = new LinearLayout(this);
        weatherCard.addView(daysBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int i = 0; i < 3; i++) {
            LinearLayout row = new LinearLayout(this);
            dayView[i] = row;
            row.setOrientation(LinearLayout.VERTICAL);
            LinearLayout main = new LinearLayout(this);
            main.setOrientation(LinearLayout.HORIZONTAL);

            wDay[i] = text(12, true);
            wDay[i].setTextDirection(View.TEXT_DIRECTION_RTL);
            wIcon[i] = text(26, false);
            wIcon[i].setGravity(Gravity.CENTER);
            wIcon[i].setText("—");
            wTemp[i] = text(15, true);
            wTemp[i].setGravity(Gravity.CENTER);
            wTemp[i].setText("--°");
            wSub[i] = text(10, false);
            wSub[i].setTextColor(0xE6FFFFFF);
            wSub[i].setTextDirection(View.TEXT_DIRECTION_RTL);
            wSub[i].setText("💧 —");

            main.addView(wDay[i]);
            main.addView(wIcon[i]);
            main.addView(wTemp[i]);
            row.addView(main, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(wSub[i], new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            wFlds[i] = new LinearLayout(this);
            wFlds[i].setOrientation(LinearLayout.HORIZONTAL);
            wFlds[i].setVisibility(View.GONE);
            for (int k = 0; k < 5; k++) {
                wFld[i][k] = text(10, false);
                wFld[i][k].setTextColor(0xE6FFFFFF);
                wFld[i][k].setGravity(Gravity.CENTER);
                wFld[i][k].setSingleLine(true);
                wFld[i][k].setIncludeFontPadding(false);
                wFlds[i].addView(wFld[i][k], new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            row.addView(wFlds[i], new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            daysBox.addView(row);
        }

        weatherAge = text(10, false);
        weatherAge.setTextColor(0x99FFFFFF);
        weatherAge.setTextDirection(View.TEXT_DIRECTION_RTL);
        weatherAge.setGravity(Gravity.CENTER);
        weatherAge.setText("جارٍ التحميل…");
        weatherCard.addView(weatherAge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        shiftLayer.addView(weatherCard, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.LEFT));
        layoutWeather();
        applyWeatherStyle();
        updateWeatherHeader();
    }

    /** Sizes every part of the card from the screen width, so it stays a small tidy rectangle. */
    private void layoutWeather() {
        updateWeatherHeader();
        weatherCard.setPadding(padL(), padT(), padR(), padB());
        weatherCity.setTextColor(wcol("w_city_col", 0xFFF4C95D));
        weatherAge.setTextColor(wcol("w_age_col", 0x99FFFFFF));
        weatherCity.setTypeface(prefs.getBoolean("w_city_bold", true) ? tf(true) : tf(false));
        setPx(weatherCity, 12 * wp("w_city_pct"));
        setPx(weatherAge, 10 * wp("w_age_pct"));
        LinearLayout.LayoutParams cl0 = (LinearLayout.LayoutParams) weatherCity.getLayoutParams();
        cl0.topMargin = cl0.bottomMargin = lead(weatherCity);
        weatherCity.setLayoutParams(cl0);
        LinearLayout.LayoutParams al0 = (LinearLayout.LayoutParams) weatherAge.getLayoutParams();
        al0.topMargin = al0.bottomMargin = lead(weatherAge);
        weatherAge.setLayoutParams(al0);
        LinearLayout.LayoutParams sp = (LinearLayout.LayoutParams) wSep.getLayoutParams();
        sp.height = Math.max(1, wsc(Math.max(1, prefs.getInt("w_sep_th", 1))));
        wSep.setBackgroundColor(prefs.getInt("w_sep_col", 0) > 0
                ? withAlpha(wcol("w_sep_col", 0x22FFFFFF), Math.max(5, Math.min(100, prefs.getInt("w_sep_a", 60))) * 255 / 100)
                : 0x22FFFFFF);
        sp.topMargin = fine("w_f_head1", tgt(5));
        sp.bottomMargin = fine("w_f_head2", tgt(3));
        wSep.setLayoutParams(sp);
        final boolean cols = prefs.getInt("w_layout", 0) == 1;
        final boolean oneLine = !cols && prefs.getInt("w_lines", 1) == 1;
        final int gap = gSub();
        wHead = 0;
        if (prefs.getBoolean("w_city", true))
            wHead = Math.max(wHead, (int) Math.ceil(Layout.getDesiredWidth(weatherCity.getText(), weatherCity.getPaint())));
        if (prefs.getBoolean("w_age", true))
            wHead = Math.max(wHead, (int) Math.ceil(Layout.getDesiredWidth(weatherAge.getText(), weatherAge.getPaint())));
        {                                              // measure real text so columns hug their content
            int dW = 0, iW = 0, tW = 0, subW = 0;
            for (int i = 0; i < 3; i++) {
                setPx(wDay[i], 12 * wp("w_day_pct"));
                setPx(wTemp[i], 15 * wp("w_temp_pct"));
                setPx(wSub[i], dsz());
                setPx(wIcon[i], 26 * prefs.getInt("w_iconsz", 100) / 100f);
                if (i >= Math.max(1, Math.min(3, prefs.getInt("w_days", 3)))) continue;
                dW = Math.max(dW, (int) Math.ceil(Layout.getDesiredWidth(wDay[i].getText(), wDay[i].getPaint())));
                iW = Math.max(iW, (int) Math.ceil(Layout.getDesiredWidth(wIcon[i].getText(), wIcon[i].getPaint())));
                tW = Math.max(tW, (int) Math.ceil(Layout.getDesiredWidth(wTemp[i].getText(), wTemp[i].getPaint())));
                if (wSub[i].getVisibility() != View.GONE) subW = Math.max(subW, Math.min(wsc(230),
                        (int) Math.ceil(Layout.getDesiredWidth(wSub[i].getText(), wSub[i].getPaint()))));
            }
            if (oneLine || cols) {                           // every detail gets its own aligned column / own line
                int tot = 0, shown = 0, widest = 0;
                for (int k = 0; k < 5; k++) {
                    int mw = 0;
                    for (int i = 0; i < 3 && i < Math.max(1, Math.min(3, prefs.getInt("w_days", 3))); i++) {
                        setPx(wFld[i][k], dsz());
                        if (wFld[i][k].getText().length() > 0) mw = Math.max(mw, (int) Math.ceil(
                                Layout.getDesiredWidth(wFld[i][k].getText(), wFld[i][k].getPaint())) + 3);
                    }
                    wFldW[k] = mw;
                    widest = Math.max(widest, mw);
                    if (mw > 0) {
                        tot += mw;
                        shown++;
                    }
                }
                subW = cols ? widest : tot + Math.max(0, shown - 1) * gSub();
            }
            wRowSub = subW;
            wRowDay = dW > 0 ? dW + 3 : wsc(80);
            wRowIcon = iW > 0 ? iW + 3 : wsc(34);
            wRowTemp = tW > 0 ? tW + 3 : wsc(80);
            wColW = Math.max(Math.max(wRowDay, wRowIcon), Math.max(wRowTemp, subW + 3));
        }
        final int nd = Math.max(1, Math.min(3, prefs.getInt("w_days", 3)));
        weatherCity.setVisibility(prefs.getBoolean("w_city", true) ? View.VISIBLE : View.GONE);
        weatherAge.setVisibility(prefs.getBoolean("w_age", true) ? View.VISIBLE : View.GONE);
        wSep.setVisibility(prefs.getBoolean("w_city", true) && prefs.getBoolean("w_line", true)
                ? View.VISIBLE : View.GONE);
        weatherCard.setLayoutDirection(prefs.getInt("w_flip", 0) == 1
                ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        daysBox.setOrientation(cols ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        for (int i = 0; i < 3; i++) {
            LinearLayout row = dayView[i];
            LinearLayout main = (LinearLayout) row.getChildAt(0);
            row.setVisibility(i < nd ? View.VISIBLE : View.GONE);
            row.setOrientation(oneLine ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            row.setBaselineAligned(false);
            row.setGravity(cols ? Gravity.CENTER_HORIZONTAL : (oneLine ? Gravity.CENTER_VERTICAL : Gravity.LEFT));
            int vp = gRow();
            final int cg = gCol();
            final int ir = gIn();
            row.setPadding(cols ? cg / 2 : 0, vp, cols ? cg - cg / 2 : 0, vp);
            final boolean share = cols && Look.isNew(prefs) && !moved("w");       // equal parts of the card's width
            row.setLayoutParams(cols ? new LinearLayout.LayoutParams(wColW + cg,
                    ViewGroup.LayoutParams.WRAP_CONTENT, share ? 1f : 0f) : new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            main.setOrientation(cols ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            main.setLayoutParams(new LinearLayout.LayoutParams(oneLine ? ViewGroup.LayoutParams.WRAP_CONTENT      // else the details get no room
                    : ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            main.setBaselineAligned(true);                 // day, icon and temperature share one baseline
            main.setGravity(cols ? Gravity.CENTER_HORIZONTAL : Gravity.NO_GRAVITY);
            setPx(wDay[i], 12 * wp("w_day_pct"));
            setPx(wIcon[i], 26 * prefs.getInt("w_iconsz", 100) / 100f);
            setPx(wTemp[i], 15 * wp("w_temp_pct"));
            wDay[i].setTextColor(wcol("w_day_col", Color.WHITE));
            wTemp[i].setTextColor(wcol("w_temp_col", Color.WHITE));
            wDay[i].setTypeface(prefs.getBoolean("w_day_bold", true) ? tf(true) : tf(false));
            wTemp[i].setTypeface(prefs.getBoolean("w_temp_bold", true) ? tf(true) : tf(false));
            wDay[i].setLineSpacing(cols && prefs.contains("w_f_date") ? gDate() : 0f, 1f);
            wSub[i].setTextColor(wcol("w_det_col", 0xE6FFFFFF));
            for (int k = 0; k < 5; k++) wFld[i][k].setTextColor(wcol("w_det_col", 0xE6FFFFFF));
            setPx(wSub[i], dsz());
            int al = prefs.getInt("w_align", 0);            // 0 right, 1 centre, 2 left (day text)
            wDay[i].setGravity(cols ? Gravity.CENTER : (al == 1 ? Gravity.CENTER
                    : al == 2 ? Gravity.LEFT : Gravity.RIGHT));
            wTemp[i].setGravity(Gravity.CENTER);
            wDay[i].setIncludeFontPadding(false);
            wIcon[i].setIncludeFontPadding(false);
            wTemp[i].setIncludeFontPadding(false);
            wSub[i].setIncludeFontPadding(false);
            wDay[i].setSingleLine(false);                    // name and date on two lines in column mode
            wDay[i].setMaxLines(cols ? 2 : 1);
            wDay[i].setEllipsize(null);
            wSub[i].setSingleLine(false);
            wSub[i].setMaxLines(oneLine ? 1 : 3);
            wSub[i].setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams dl = cols ? new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    : mlp(wRowDay, 0, gDayIcon());
            LinearLayout.LayoutParams il = cols ? new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    : mlp(wRowIcon, 0, gIconTemp());
            LinearLayout.LayoutParams tl = cols ? new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(wRowTemp, ViewGroup.LayoutParams.WRAP_CONTENT);
            dl.topMargin = dl.bottomMargin = lead(wDay[i]);
            il.topMargin = il.bottomMargin = lead(wIcon[i]);
            tl.topMargin = tl.bottomMargin = lead(wTemp[i]);
            if (cols) {
                il.topMargin += ir;
                tl.topMargin += ir;
            }
            wDay[i].setLayoutParams(dl);
            wIcon[i].setLayoutParams(il);
            wTemp[i].setLayoutParams(tl);
            LinearLayout.LayoutParams sl2 = oneLine ? new LinearLayout.LayoutParams(
                    Math.max(1, wRowSub), ViewGroup.LayoutParams.WRAP_CONTENT) : new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (oneLine) sl2.leftMargin = sl2.rightMargin = gap;
            sl2.topMargin = oneLine ? 0 : ir;
            sl2.bottomMargin = lead(wSub[i]);
            wSub[i].setLayoutParams(sl2);
            wFlds[i].setVisibility(oneLine || cols ? View.VISIBLE : View.GONE);
            if (cols) {                                      // one TextView per detail: exact, adjustable line gaps
                wSub[i].setVisibility(View.GONE);
                wFlds[i].setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                fl.topMargin = ir;
                wFlds[i].setLayoutParams(fl);
                boolean firstShown = true;
                for (int k = 0; k < 5; k++) {
                    boolean has = wFld[i][k].getText().length() > 0;
                    setPx(wFld[i][k], dsz());
                    wFld[i][k].setVisibility(has ? View.VISIBLE : View.GONE);
                    LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    kp.topMargin = (has && !firstShown ? gLine() : 0) + lead(wFld[i][k]);
                    kp.bottomMargin = lead(wFld[i][k]);
                    if (has) firstShown = false;
                    wFld[i][k].setLayoutParams(kp);
                }
            } else if (oneLine) {
                wSub[i].setVisibility(View.GONE);
                wFlds[i].setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                fl.leftMargin = fl.rightMargin = gap;
                wFlds[i].setLayoutParams(fl);
                boolean firstShown = true;
                for (int k = 0; k < 5; k++) {
                    wFld[i][k].setVisibility(wFldW[k] > 0 ? View.VISIBLE : View.GONE);
                    LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(Math.max(1, wFldW[k]),
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (wFldW[k] > 0 && !firstShown) kp.leftMargin = gSub();
                    if (wFldW[k] > 0) firstShown = false;
                    wFld[i][k].setLayoutParams(kp);
                }
            }
        }
        FrameLayout.LayoutParams clp = (FrameLayout.LayoutParams) weatherCard.getLayoutParams();
        clp.width = weatherCardWidth();
        clp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        clp.gravity = Gravity.TOP | Gravity.LEFT;
        clp.setMargins(0, 0, 0, 0);
        weatherCard.setLayoutParams(clp);
        applyWeatherStyle();
        positionWeather();
    }

    /** Fixed width = padding + day column + icon + temperature column (never depends on text). */
    private int weatherCardWidth() {
        int nd = Math.max(1, Math.min(3, prefs.getInt("w_days", 3)));
        if (prefs.getInt("w_layout", 0) == 1) return padL() + padR() + nd * (wColW + gCol()) + 2;
        int mainW = (wRowDay > 0 ? wRowDay : wsc(80)) + (wRowIcon > 0 ? wRowIcon : wsc(34))
                + (wRowTemp > 0 ? wRowTemp : wsc(80)) + gDayIcon() + gIconTemp();
        boolean one = prefs.getInt("w_lines", 1) == 1;
        int body = one ? mainW + (wRowSub > 0 ? wRowSub + 2 * gSub() + 4 : 0)
                : Math.max(mainW, wRowSub + 4);
        return padL() + padR() + Math.max(body, wHead + 4) + 2;
    }

    private int wRowDay, wRowIcon, wRowTemp, wRowSub, wHead, wColW;

    private LinearLayout.LayoutParams mlp(int w, int l, int r) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(l, 0, r, 0);
        return p;
    }

    /**
     * Places the card using the saved position (0-100% of the free space on each axis).
     * Uses translation, so the position can never be lost to layout-parameter quirks.
     */
    private void positionWeather() {
        if (sizeW <= 0 || weatherCard == null) return;
        if (portrait()) {
            placePortraitCards();
            return;
        }
        if (wideGrid() && !moved("w")) {
            positionCd();
            return;
        }
        int cw = weatherCardWidth();
        freeCard(weatherCard, cw);
        weatherCard.measure(View.MeasureSpec.makeMeasureSpec(cw, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(sizeH, View.MeasureSpec.AT_MOST));
        int ch = weatherCard.getMeasuredHeight();
        int inset = wsc(14);
        int region = topH > 0 ? topH : sizeH;
        int availW = Math.max(0, sizeW - cw - 2 * inset);
        int availH = Math.max(0, region - ch - 2 * inset);
        float tx = inset + availW * prefs.getInt("w_x", 100) / 100f;
        float ty = inset + availH * prefs.getInt("w_y", 0) / 100f;
        weatherCard.setTranslationX(tx);
        weatherCard.setTranslationY(ty);
        AppLog.info("WEATHER", "card " + cw + "x" + ch + " at " + Math.round(tx) + "," + Math.round(ty)
                + " (screen " + sizeW + "x" + sizeH + ")");
        positionCd();
    }

    private void applyWeatherStyle() {
        int a = Math.max(0, Math.min(100, prefs.getInt("w_alpha", 55)));
        int c0 = paletteColors()[0], c1 = paletteColors()[1];
        if (prefs.getBoolean("w_tod", true) && weather != null) {
            if (weather.phase == 0) { c0 = 0xFF2B7BB9; c1 = 0xFF6DB6E6; }
            else if (weather.phase == 1) { c0 = 0xFF6E4A8E; c1 = 0xFFE8955A; }
            else { c0 = 0xFF0B1B3F; c1 = 0xFF1B2F63; }
        }
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{((a * 255 / 100) << 24) | (c0 & 0xFFFFFF),
                        ((a * 255 / 100) << 24) | (c1 & 0xFFFFFF)});
        int bi = prefs.getInt("w_bg", 0);
        if (bi > 0 && bi <= CD_BGS.length - 1) {
            int sc = CD_BGS[bi];
            bg.setColors(new int[]{((a * 255 / 100) << 24) | (sc & 0xFFFFFF), ((a * 255 / 100) << 24) | (sc & 0xFFFFFF)});
        }
        int bw = prefs.getInt("w_border", 1);
        if (bw > 0) bg.setStroke(Math.max(1, dp(bw)), prefs.getInt("w_border_col", 0) > 0
                ? withAlpha(wcol("w_border_col", 0xFFF4C95D), a * 90 / 100 * 255 / 100)
                : argb(a * 90 / 100, 0xF4, 0xC9, 0x5D));
        bg.setCornerRadius(wsc(prefs.getInt("w_radius", 16)));
        weatherCard.setBackground(bg);
        weatherCard.setVisibility(prefs.getBoolean("w_show", true) ? View.VISIBLE : View.GONE);
    }

    private static int argb(int a, int r, int g, int b) {
        return (Math.max(0, Math.min(255, a)) << 24) | (r << 16) | (g << 8) | b;
    }

    private void updateWeatherHeader() {
        boolean two = prefs.getInt("w_city_lines", 1) == 2;
        final int gp = gCity();
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(
                "📍 " + (manualLocation() ? "الموقع:" : "مدينتك الحالية:"));
        if (two) {
            sb.append("\n");
            weatherCity.setLineSpacing(gp, 1f);
        } else {
            weatherCity.setLineSpacing(0f, 1f);
            final int w = Math.max(0, gp);
            int st = sb.length();
            sb.append(" ");
            sb.setSpan(new android.text.style.ReplacementSpan() {
                @Override
                public int getSize(android.graphics.Paint p, CharSequence t, int a, int b, android.graphics.Paint.FontMetricsInt fm) {
                    return w;
                }

                @Override
                public void draw(Canvas c, CharSequence t, int a, int b, float x, int top, int y, int bt, android.graphics.Paint p) {
                }
            }, st, st + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        sb.append(currentCity());
        weatherCity.setText(sb);
        weatherCity.setSingleLine(false);
        weatherCity.setMaxLines(two ? 2 : 1);
        weatherCity.setEllipsize(null);
        int ca = prefs.getInt("w_city_align", 1);              // 0 right, 1 centre, 2 left
        int g = ca == 0 ? Gravity.RIGHT : ca == 2 ? Gravity.LEFT : Gravity.CENTER_HORIZONTAL;
        weatherCity.setGravity(g);
        weatherAge.setGravity(g);
    }

    /** "اليوم: 11/19" - the date is lighter and a little smaller. */
    private CharSequence dayLabel(String name, String date) {
        boolean colsMode = prefs.getInt("w_layout", 0) == 1;
        String full = date.isEmpty() ? name : name + (colsMode ? "\n" : ": ") + date;
        SpannableString sp = new SpannableString(full);
        if (!date.isEmpty()) {
            int st = name.length() + (colsMode ? 1 : 2);
            sp.setSpan(new ForegroundColorSpan(wcol("w_date_col", 0xCCFFFFFF)), st, full.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (!colsMode && prefs.contains("w_f_date")) {
                final int gw = Math.max(0, gDate());
                sp.setSpan(new android.text.style.ReplacementSpan() {
                    @Override public int getSize(android.graphics.Paint p, CharSequence t, int a, int b,
                                                 android.graphics.Paint.FontMetricsInt fm) { return gw; }
                    @Override public void draw(Canvas c, CharSequence t, int a, int b, float x, int top, int y, int bt,
                                               android.graphics.Paint p) { }
                }, name.length() + 1, name.length() + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            sp.setSpan(new AbsoluteSizeSpan(wsc(11 * wp("w_date_pct"))), st, full.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sp;
    }

    private void updateWeatherUi() {
        if (weather == null) return;
        updateWeatherHeader();
        applyWeatherStyle();
        String[] names = {"اليوم", "غداً", "بعد غد"};
        String sep = prefs.getInt("w_layout", 0) == 1 ? "\n" : "  ";
        boolean fh = prefs.getBoolean("w_hum", true), fr = prefs.getBoolean("w_rain", true),
                fw = prefs.getBoolean("w_wind", false), ff = prefs.getBoolean("w_feels", true),
                fu = prefs.getBoolean("w_uv", false);
        for (int i = 0; i < 3; i++) {
            Day d = weather.days[i];
            wDay[i].setText(dayLabel(names[i], d.date));
            StringBuilder sb = new StringBuilder();
            long hum = i == 0 ? weather.curHum : d.hum, wind = i == 0 && weather.curWind >= 0
                    ? weather.curWind : d.wind;
            if (fh) sb.append("💧 ").append(hum >= 0 ? hum + "%" : "—");
            if (fr && d.rain >= 0) sb.append(sb.length() > 0 ? sep : "").append("🌧 ").append(d.rain).append("%");
            if (fw && wind >= 0) sb.append(sb.length() > 0 ? sep : "").append("💨 ").append(wind).append(" km/h");
            if (fu && d.uv >= 0) sb.append(sb.length() > 0 ? sep : "").append("☀ UV ").append(d.uv);
            if (ff && i == 0 && weather.curFeels > -900)
                sb.append(sb.length() > 0 ? sep : "").append("🌡 يُحسّ ").append(weather.curFeels).append("°");
            wSub[i].setText(sb);
            wSub[i].setVisibility(sb.length() == 0 || (prefs.getInt("w_layout", 0) != 1
                    && prefs.getInt("w_lines", 1) == 1) ? View.GONE : View.VISIBLE);
            String[] ft = {fh ? "💧 " + (hum >= 0 ? hum + "%" : "—") : "", fr && d.rain >= 0 ? "🌧 " + d.rain + "%" : "",
                    fw && wind >= 0 ? "💨 " + wind + " km/h" : "", fu && d.uv >= 0 ? "☀ UV " + d.uv : "",
                    ff && i == 0 && weather.curFeels > -900 ? "🌡 يُحسّ " + weather.curFeels + "°" : ""};
            for (int k = 0; k < 5; k++) wFld[i][k].setText(ft[k]);
            if (i == 0) {
                wIcon[i].setText(weather.curIcon);
                wTemp[i].setText(heat(weather.curTemp + "°"));
            } else {
                wIcon[i].setText(d.icon);
                wTemp[i].setText(heat(d.max + "°/" + d.min + "°"));
            }
            wFld[i][4].setText(heat(ft[4]));
        }
        layoutWeather();
        updateWeatherAge();
        positionWeather();
    }

    private void updateWeatherAge() {
        if (weatherAt == 0L) {
            weatherAge.setText(weatherFailed ? "⚠ تعذّر التحميل" : "جارٍ التحميل…");
            return;
        }
        long min = (System.currentTimeMillis() - weatherAt) / 60000L;
        String s = min < 1 ? "آخر تحديث: الآن" : "آخر تحديث: منذ " + min + " د";
        if (weatherFailed) s += "  ⚠";
        weatherAge.setText(s);
    }

    private void startWeatherMove() {
        wMove = true;
        if (railOpen) closeRail(false);
        showBubble("↕↔ حرّك بطاقة الطقس بالأسهم • OK للتثبيت", 0L);
    }

    private void endWeatherMove() {
        wMove = false;
        hideBubble();
        toast("تم حفظ موضع البطاقة");
    }

    private void adjustWeather(int dx, int dy) {
        int x = Math.max(0, Math.min(100, prefs.getInt("w_x", 100) + dx));
        int y = Math.max(0, Math.min(100, prefs.getInt("w_y", 0) + dy));
        prefs.edit().putInt("w_x", x).putInt("w_y", y).apply();
        positionWeather();
    }

    // --------------------------------------------------------- Prayer times

    /**
     * Prayer times come only from the mosque's Mawaqit page (its calendar): first from the page shown in the WebView,
     * else by downloading the same page. If both fail, the last calendar of this page is kept (still the mosque's
     * own times for today's date); if there is none, there are no times and the screen says so. Never a calculated
     * fallback.
     */
    private void extractPrayerTimes() {
        if (destroyed) return;
        handler.removeCallbacks(prayerTask);
        handler.postDelayed(prayerTask, PRAYER_EVERY_MS);
        if (!WakeScheduler.mosqueChosen(prefs)) {                        // the page behind is only a sample: its times are not read
            applyMosqueTimes("—");
            return;
        }
        webView.evaluateJavascript(JS_TIMES, new ValueCallback<String>() {
            @Override public void onReceiveValue(String v) {
                JSONObject c = parseConfFromPage(v);
                if (c != null) {
                    MosqueTimes.store(prefs, url, c, "page");
                    mqFailed = false;
                    applyMosqueTimes("صفحة المسجد (Mawaqit)");
                    handler.postDelayed(MainActivity.this::checkPageMatch, 3000L);
                } else {
                    AppLog.info("PRAYER", "calendar not in the shown page -> downloading the mosque page");
                    downloadMosqueTimes();
                }
            }
        });
    }

    /**
     * Match check: the times the mosque page shows must equal the times the adhan uses (each prayer: today's or,
     * after it passed, tomorrow's calendar entry). A mismatch shows a red message and is reported once.
     */
    private void checkPageMatch() {
        if (destroyed || webView == null) return;
        webView.evaluateJavascript(JS_PAGE_TIMES, v -> {
            String[] shown = parsePageTimes(v);
            if (shown == null) return;                                   // page not drawn (yet): no verdict
            int[] t0 = WakeScheduler.loadFor(prefs, 0), t1 = WakeScheduler.loadFor(prefs, 1);
            if (t0 == null) return;
            StringBuilder diff = new StringBuilder();
            for (int i = 0; i < 5; i++) {
                int m = parseClock(shown[i]);
                boolean ok = sameClock(m, t0[i]) || (t1 != null && sameClock(m, t1[i]));
                if (!ok) diff.append(PRAYER_NAMES[i]).append(": الصفحة ").append(shown[i])
                        .append(" / التطبيق ").append(hm(t0[i])).append("  ");
            }
            boolean ok = diff.length() == 0;
            String was = prefs.getString("mq_match", "");
            prefs.edit().putString("mq_match", ok ? "ok" : "bad").putString("mq_match_txt", diff.toString().trim())
                    .putLong("mq_match_at", System.currentTimeMillis()).apply();
            String line = "page " + TextUtils.join(" ", shown) + " | app " + hm(t0[0]) + " " + hm(t0[1]) + " "
                    + hm(t0[2]) + " " + hm(t0[3]) + " " + hm(t0[4]);
            if (ok) AppLog.info("MATCH", "OK " + line);
            else if (!"bad".equals(was)) AppLog.error("MATCH", "page and app times differ: " + line, null);
            else AppLog.info("MATCH", "still different: " + line);
            updateTimesBadge();
        });
    }

    /** Equal, or equal on a 12-hour page that shows no AM/PM ("2:18" for 14:18). */
    private static boolean sameClock(int page, int app) {
        return page == app || (page < 13 * 60 && (page + 12 * 60) % (24 * 60) == app);
    }

    private static String[] parsePageTimes(String v) {
        try {
            if (v == null || v.equals("null")) return null;
            Object o = new JSONTokener(v).nextValue();
            if (!(o instanceof String)) return null;
            JSONArray a = new JSONArray((String) o);
            if (a.length() != 5) return null;
            String[] r = new String[5];
            for (int i = 0; i < 5; i++) {
                r[i] = a.getString(i).replaceAll("\\s+", " ").trim();
                if (parseClock(r[i]) < 0) return null;
            }
            return r;
        } catch (Exception e) {
            return null;
        }
    }

    /** "14:18", "2:18 PM" or "02:18 م" -> minutes after midnight, or -1. */
    static int parseClock(String s) {
        int m = MosqueTimes.parseHm(s);
        if (m < 0) return -1;
        String l = s.toLowerCase(Locale.US);
        boolean pm = l.contains("pm") || s.contains("م");
        boolean am = l.contains("am") || s.contains("ص");
        if (pm && m < 12 * 60) m += 12 * 60;
        if (am && m >= 12 * 60) m -= 12 * 60;
        return m;
    }

    private static JSONObject parseConfFromPage(String v) {
        try {
            if (v == null || v.equals("null")) return null;
            Object o = new JSONTokener(v).nextValue();
            if (!(o instanceof String)) return null;
            JSONObject c = new JSONObject((String) o);
            return MosqueTimes.hasCalendar(c) ? c : null;
        } catch (Exception e) {
            return null;
        }
    }

    private void downloadMosqueTimes() {
        final String u = url;
        new Thread(new Runnable() {
            @Override public void run() {
                JSONObject c = null;
                try {
                    c = MosqueTimes.fetch(prefs, u);
                } catch (Exception e) {
                    AppLog.info("PRAYER", "mosque page download failed: " + e);
                }
                final JSONObject fc = c;
                handler.post(new Runnable() {
                    @Override public void run() {
                        if (destroyed) return;
                        if (fc != null) {
                            MosqueTimes.store(prefs, u, fc, "download");
                            mqFailed = false;
                            applyMosqueTimes("صفحة المسجد (Mawaqit، تنزيل)");
                            handler.postDelayed(MainActivity.this::checkPageMatch, 3000L);
                        } else {
                            mqFailed = true;
                            applyMosqueTimes("أوقات المسجد المحفوظة (بدون اتصال)");
                            handler.removeCallbacks(prayerTask);
                            handler.postDelayed(prayerTask, PRAYER_RETRY_MS);
                        }
                    }
                });
            }
        }, "mosque-times").start();
    }

    /** Today's times from the stored mosque calendar; none -> no adhan and a clear message. */
    private void applyMosqueTimes(String source) {
        boolean chosen = WakeScheduler.mosqueChosen(prefs);
        int[] t = chosen && MosqueTimes.hasFor(prefs, url) ? MosqueTimes.forDate(prefs, Calendar.getInstance()) : null;
        if (t != null) {
            timesMissing = false;
            setPrayerTimes(t, source);
        } else {
            prefs.edit().remove("prayers").remove("prayers_day").putString("prayers_src", "—").apply();
            WakeScheduler.scheduleNext(this);
            String msg = chosen ? "no prayer times from the mosque page (" + url + "): no adhan until it loads"
                    : "no mosque chosen yet: no times and no adhan";
            if (!timesMissing && chosen) AppLog.error("PRAYER", msg, null);
            else AppLog.info("PRAYER", msg);
            timesMissing = true;
        }
        updateTimesBadge();
        ramUpdate(true);                                                // the times are here (or gone): not only at the next minute
    }

    private static int parseHm(String s) {
        if (s == null) return -1;
        java.util.regex.Matcher m =
                java.util.regex.Pattern.compile("^\\s*(\\d{1,2}):(\\d{2})").matcher(s);
        if (!m.find()) return -1;
        int h = Integer.parseInt(m.group(1)), mi = Integer.parseInt(m.group(2));
        if (h > 23 || mi > 59) return -1;
        return h * 60 + mi;
    }

    private void setPrayerTimes(int[] t, String source) {
        WakeScheduler.save(prefs, t, source);
        prefs.edit().putLong("prayers_ts", System.currentTimeMillis()).apply();
        long next = WakeScheduler.scheduleNext(this);
        AppLog.info("PRAYER", source + ": " + hm(t[0]) + " " + hm(t[1]) + " " + hm(t[2]) + " "
                + hm(t[3]) + " " + hm(t[4]) + " | next wake alarm=" + next);
    }

    private static String hm(int m) {
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60);
    }

    private void showPrayerDiagnostics() {
        int[] t = WakeScheduler.load(prefs);
        StringBuilder sb = new StringBuilder();
        if (t == null) {
            sb.append("تعذّر جلب أوقات الصلاة الصحيحة من صفحة المسجد.\nالأذان لا يُرفع إلا بأوقات المسجد نفسه، فتأكد من الإنترنت ورابط الصفحة ثم اضغط «تحديث الصفحة».");
        } else {
            sb.append("المصدر: ").append(prefs.getString("prayers_src", "—")).append("\n");
            String mq = prefs.getString("mq_name", "");
            if (!mq.isEmpty()) sb.append("المسجد: ").append(mq).append("\n");
            long mqAt = prefs.getLong("mq_at", 0L);
            if (mqAt > 0) sb.append("آخر قراءة ناجحة لصفحة المسجد: ").append(TimeCfg.dateTime(prefs, mqAt))
                    .append(MosqueTimes.fresh(prefs, url) ? "  ● أونلاين" : "  (محفوظة)").append("\n");
            String mt = prefs.getString("mq_match", "");
            if (!mt.isEmpty()) sb.append("مطابقة الصفحة: ").append("ok".equals(mt) ? "✓ مطابقة"
                    : "✗ " + prefs.getString("mq_match_txt", "")).append("  (")
                    .append(TimeCfg.dateTime(prefs, prefs.getLong("mq_match_at", 0L))).append(")\n");
            String la = prefs.getString("mq_last_adhan", "");
            if (!la.isEmpty()) sb.append("آخر أذان: ").append(la).append("\n");
            long ts = prefs.getLong("prayers_ts", 0L);
            if (ts > 0) {
                sb.append("آخر قراءة: ").append(TimeCfg.dateTime(prefs, ts))
                        .append("  (تتجدد كل ساعة)\n");
            }
            sb.append("\n");
            for (int i = 0; i < 5; i++) {
                sb.append(PRAYER_NAMES[i]).append("  ").append(TimeCfg.hm(prefs, t[i])).append("\n");
            }
            long nw = prefs.getLong("next_wake", 0L);
            sb.append("\nالإيقاظ القادم: ");
            if (nw > 0) {
                sb.append(TimeCfg.dateTime(prefs, nw));
            } else {
                sb.append("غير مجدول");
            }
            sb.append("  (").append(WakeScheduler.LEAD_MIN).append(" د قبل الأذان)");
        }
        dialog("أوقات الصلاة والإيقاظ").setMessage(sb.toString())
                .setPositiveButton("حسناً", null).show();
    }

    // ------------------------------------------------- Sleep / admin / ADB

    private boolean adminActive() {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
            return dpm != null && dpm.isAdminActive(new ComponentName(this, AdminReceiver.class));
        } catch (Exception e) {
            return false;
        }
    }

    private void sleepDevice() {
        sleepTried = true;
        if (SleepUtil.sleep(this, "launcher idle")) return;
        if (sizeH > 0 && stage < 3) applyStage(3, true);                // no way to sleep here: stay black
    }

    @SuppressWarnings("unused")
    private void sleepDeviceOld() {
        if (WakeScheduler.scheduleNext(this) == 0L) {
            AppLog.info("SLEEP", "skipped: prayer times unknown, so no wake-up alarm");
            return;
        }
        if (adminActive()) {
            try {
                AppLog.info("SLEEP", "going to sleep (device admin lockNow)");
                ((DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE)).lockNow();
                return;
            } catch (Exception e) {
                AppLog.error("SLEEP", "lockNow failed", e);
            }
        }
        if (AdbShell.blocked(this)) {
            AppLog.info("SLEEP", "no ADB and no device-admin permission: cannot sleep");
            return;
        }
        AppLog.info("SLEEP", "going to sleep (adb keyevent 223)");
        AdbShell.run(this, "input keyevent 223", new AdbShell.Callback() {
            @Override public void done(boolean ok, String output) {
                if (!ok) AppLog.info("SLEEP", "adb failed: " + output);
            }
        });
    }

    // ---- background pictures / short videos from the internet

    private boolean bgBusy;
    private int videoErrors;
    private long bgRetryAt;

    private File bgFile() {
        return Backgrounds.file(this, prefs.getInt("bg_slot", 0));
    }

    private boolean bgVideo() {
        return prefs.getInt("bg_type", 0) == 1;
    }

    private int bgSources() {
        return prefs.getInt("bg_src", 0);
    }

    private int bgVSrc() {
        return prefs.getInt("bg_vsrc", 0);
    }

    private boolean bgEnabled() {
        return bgVideo() ? bgVSrc() != 0 : bgSources() != 0;
    }

    private final Runnable bgTask = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            handler.postDelayed(this, 20_000L);
            if (!bgEnabled() || bgBusy || !online() || System.currentTimeMillis() < bgRetryAt) return;
            if (bgDue() || smartChanged()) bgFetch(false);
        }
    };

    // ---- smart background: theme chosen from prayer window / Friday / weather / time of day / season
    private String bgPendingKey = "";

    private boolean smartOn() {
        return prefs.getInt("bg_sm", 0) != 0;
    }

    /** {key, image query, video query} or null when nothing special applies. */
    private String[] smartTheme() {
        int m = prefs.getInt("bg_sm", 0);
        if (m == 0) return null;
        java.util.Random r = new java.util.Random();
        java.util.Calendar c = java.util.Calendar.getInstance();
        int now = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
        if ((m & 8) != 0) {
            int[] t = WakeScheduler.load(prefs);
            if (t != null) for (int pm : t)
                if (now >= pm - 15 && now <= pm + 3) {
                    String[] iq = {"mosque interior", "mihrab", "mosque prayer hall", "minaret mosque sky"};
                    return new String[]{"prayer", iq[r.nextInt(iq.length)], "mosque"};
                }
        }
        if ((m & 4) != 0 && c.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.FRIDAY) {
            boolean mk = r.nextBoolean();
            return new String[]{"friday", mk ? "Kaaba Mecca" : "Masjid al-Nabawi Medina",
                    mk ? "kaaba mecca" : "medina mosque"};
        }
        WeatherData w = weather;
        if ((m & 2) != 0 && w != null) {
            int cd = w.code;
            if (cd == 71 || cd == 73 || cd == 75 || cd == 77 || cd == 85 || cd == 86)
                return new String[]{"snow", "snow winter landscape", "snow falling"};
            if ((cd >= 51 && cd <= 67) || (cd >= 80 && cd <= 82))
                return new String[]{"rain", "rain drops nature", "rain"};
            if (cd >= 95) return new String[]{"storm", "thunderstorm lightning", "thunderstorm"};
            if (cd == 45 || cd == 48) return new String[]{"fog", "fog mist landscape", "fog"};
            if (w.curTemp >= 32) return new String[]{"hot", "summer sun desert heat", "summer sun"};
            if (w.curTemp <= 0) return new String[]{"frost", "frost winter landscape", "winter landscape"};
        }
        if ((m & 1) != 0) {
            int ph = w != null ? w.phase : (now >= 360 && now < 1080 ? 0 : 2);
            int mo = c.get(java.util.Calendar.MONTH);                    // 0..11
            String season = mo == 11 || mo <= 1 ? "winter" : mo <= 4 ? "spring" : mo <= 7 ? "summer" : "autumn";
            if (ph == 2) {
                String[] iq = {"night sky stars", "city night lights", "moon night sky"};
                return new String[]{"night", iq[r.nextInt(iq.length)], "night sky stars"};
            }
            if (ph == 1) return new String[]{"dusk", "sunset sky", "sunset"};
            String iq = season.equals("winter") ? "winter landscape sunny" : season.equals("spring")
                    ? "spring blossom nature" : season.equals("summer") ? "summer meadow blue sky" : "autumn forest";
            String vq = season.equals("winter") ? "winter landscape" : season.equals("spring") ? "spring flowers"
                    : season.equals("summer") ? "summer beach" : "autumn forest";
            return new String[]{"day-" + season, iq, vq};
        }
        return null;
    }

    private boolean smartChanged() {
        if (!smartOn()) return false;
        long last = prefs.getLong("bg_last", 0);
        if (System.currentTimeMillis() - last < 3 * 60_000L) return false;
        String[] t = smartTheme();
        String key = t == null ? "" : t[0];
        return !key.equals(prefs.getString("bg_smartkey", ""));
    }

    private static final int[] BG_UNIT_MIN = {1, 60, 1440};
    private static final String[] BG_UNIT_NAMES = {"دقائق", "ساعات", "أيام"};

    private int bgMinutes() {
        if (!prefs.contains("bg_every")) return prefs.getInt("bg_min", 360);
        return Math.max(1, prefs.getInt("bg_every", 6)) * BG_UNIT_MIN[Math.max(0, Math.min(2, prefs.getInt("bg_unit", 1)))];
    }

    private String bgEveryText() {
        if (prefs.getInt("bg_mode", 0) == 1) return "يومياً الساعة " + prefs.getInt("bg_hour", 4) + ":00";
        int unit = Math.max(0, Math.min(2, prefs.getInt("bg_unit", 1)));
        if (!prefs.contains("bg_every")) return "كل " + (bgMinutes() / 60) + " ساعة";
        return "كل " + prefs.getInt("bg_every", 6) + " " + BG_UNIT_NAMES[unit];
    }

    private boolean bgDue() {
        long now = System.currentTimeMillis(), last = prefs.getLong("bg_last", 0);
        boolean have = bgVideo() ? !prefs.getString("bg_vurl", "").isEmpty() : bgFile().exists();
        if (!have || last == 0) return true;
        if (prefs.getInt("bg_mode", 0) == 0) return now - last >= bgMinutes() * 60_000L;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(java.util.Calendar.HOUR_OF_DAY, Math.max(0, Math.min(23, prefs.getInt("bg_hour", 4))));
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        return now >= c.getTimeInMillis() && last < c.getTimeInMillis();
    }

    private void bgDone(boolean manual, boolean ok, String credit, String err) {
        runOnUiThread(() -> {
            bgBusy = false;
            if (destroyed) return;
            if (ok) {
                prefs.edit().putLong("bg_last", System.currentTimeMillis())
                        .putString("bg_smartkey", bgPendingKey)
                        .putString("bg_credit", credit == null ? "" : credit).apply();
                AppLog.info("BG", "new " + (bgVideo() ? "video" : "picture") + ": " + credit);
                applyPageCss();
                if (manual) toast("تم تغيير الخلفية ✓");
            } else {
                bgRetryAt = System.currentTimeMillis() + 2 * 60_000L;
                AppLog.info("BG", "failed: " + err);
                if (manual) toast("تعذّر التحميل: " + err);
            }
        });
    }

    private void bgFetch(final boolean manual) {
        if (bgBusy) return;
        bgBusy = true;
        if (manual) toast("جارٍ تحميل خلفية جديدة…");
        Backgrounds.quality = prefs.getInt("bg_q", 0);
        String[] th = smartOn() ? smartTheme() : null;
        Backgrounds.smartQ = th == null ? null : th[1];
        bgPendingKey = th == null ? "" : th[0];
        if (th != null) AppLog.info("BG", "smart theme " + th[0] + " → " + (bgVideo() ? th[2] : th[1]));
        if (bgVideo()) {
            Backgrounds.fetchVideo(bgVSrc(), prefs.getString("bg_vlinks", ""), prefs.getString("bg_pexels", ""),
                    prefs.getString("bg_pixabay", ""), th != null ? th[2] : prefs.getString("bg_topic", "nature landscape"), (ok, url, credit, err) -> {
                        if (ok) prefs.edit().putString("bg_vurl", url).apply();
                        bgDone(manual, ok, credit, err);
                    });
        } else {
            Backgrounds.fetch(this, bgSources(), prefs.getString("bg_links", ""),
                    prefs.getString("bg_pixabay", ""), prefs.getString("bg_pexels", ""),
                    1 - prefs.getInt("bg_slot", 0), (ok, credit, err) -> {
                        if (ok) prefs.edit().putInt("bg_slot", 1 - prefs.getInt("bg_slot", 0)).apply();
                        bgDone(manual, ok, credit, err);
                    });
        }
    }

    private static final String[] TOPIC_NAMES = {"طبيعة ومناظر", "غيوم وسماء", "بحر وماء", "غابات وجبال",
            "مدن ليلاً", "نجوم وفضاء", "صحراء", "شلالات وأنهار", "🔥 مدفأة ونار", "🕌 إسلامي متنوع", "🕌 مساجد",
            "🕋 الكعبة ومكة", "🕌 المدينة المنورة", "🌙 رمضان والهلال"};
    private static final String[] TOPIC_Q = {"nature landscape", "clouds sky timelapse", "ocean sea waves",
            "forest mountains", "city night", "stars night sky milky way", "desert dunes", "waterfall river",
            "fireplace fire", "islamic mix", "mosque", "kaaba mecca", "medina mosque", "ramadan crescent moon"};

    private void showBgSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final boolean vid = bgVideo();
        l.add("🎞  نوع الخلفية:  " + (vid ? "فيديو قصير متحرك" : "صور ثابتة"));
        a.add(() -> choice("نوع الخلفية", new String[]{"صور ثابتة (Bing / ويكيميديا / روابطي)",
                "فيديو قصير متحرك (ويكيميديا / Pexels / روابطي)"}, vid ? 1 : 0, i -> {
            prefs.edit().putInt("bg_type", i).apply();
            applyPageCss();
            showBgSettings();
        }, this::showBgSettings));
        if (!vid) {
            final int src = bgSources();
            StringBuilder sn = new StringBuilder();
            if ((src & Backgrounds.BING) != 0) sn.append("Bing ");
            if ((src & Backgrounds.WIKI) != 0) sn.append("ويكيميديا ");
            if ((src & Backgrounds.OWN) != 0) sn.append("روابطي ");
            if ((src & Backgrounds.ISLAMIC) != 0) sn.append("إسلامية(ويكيميديا) ");
            if ((src & Backgrounds.PIX_IS) != 0) sn.append("إسلامية(Pixabay) ");
            if ((src & Backgrounds.PEX_IS) != 0) sn.append("إسلامية(Pexels) ");
            l.add("🌐  المصادر:  " + (src == 0 ? "متوقفة (خلفية Mawaqit الأصلية)" : sn.toString().trim()));
            a.add(() -> {
                final int[] bits = {1, 2, 8, 16, 32, 4};
                final boolean[] on = new boolean[bits.length];
                for (int i = 0; i < bits.length; i++) on[i] = (src & bits[i]) != 0;
                dialog("مصادر الصور (اختر واحداً أو أكثر)")
                        .setMultiChoiceItems(new String[]{"Bing — صورة اليوم (مناظر عالمية)",
                                "Wikimedia Commons — مناظر مميزة", "🕌 إسلامية — Wikimedia (مساجد، كعبة، عمارة، زخارف)",
                                "🕌 إسلامية — Pixabay (يحتاج المفتاح)", "🕌 إسلامية — Pexels (يحتاج المفتاح)",
                                "روابطي الخاصة"}, on, null)
                        .setPositiveButton("حفظ", (d, w) -> {
                            int v = 0;
                            for (int i = 0; i < bits.length; i++) if (on[i]) v |= bits[i];
                            prefs.edit().putInt("bg_src", v).apply();
                            if (v == 0) applyPageCss();
                            else if (!bgFile().exists()) bgFetch(true);
                            showBgSettings();
                        })
                        .setNegativeButton("إلغاء", (d, w) -> showBgSettings()).show();
            });
            final String links = prefs.getString("bg_links", "");
            l.add("🔗  روابطي الخاصة:  " + Backgrounds.links(links).size() + " رابط  — أضفها من الجوال");
            a.add(this::showLinkInput);
        } else {
            final int vs = bgVSrc();
            StringBuilder sn = new StringBuilder();
            if ((vs & Backgrounds.V_WIKI) != 0) sn.append("ويكيميديا ");
            if ((vs & Backgrounds.V_PEXELS) != 0) sn.append("Pexels ");
            if ((vs & Backgrounds.V_PIXABAY) != 0) sn.append("Pixabay ");
            if ((vs & Backgrounds.V_OWN) != 0) sn.append("روابطي ");
            l.add("🌐  مصادر الفيديو:  " + (vs == 0 ? "متوقفة" : sn.toString().trim()));
            a.add(() -> {
                final boolean[] on = {(vs & 1) != 0, (vs & 2) != 0, (vs & 8) != 0, (vs & 4) != 0};
                dialog("مصادر الفيديو (اختر واحداً أو أكثر)")
                        .setMultiChoiceItems(new String[]{"Wikimedia Commons — بلا مفتاح",
                                "Pexels — مجاني (يحتاج مفتاح API مجاني)", "Pixabay — مجاني (يحتاج مفتاح API مجاني)",
                                "روابطي الخاصة (mp4 / webm)"}, on, null)
                        .setPositiveButton("حفظ", (d, w) -> {
                            int v = (on[0] ? 1 : 0) | (on[1] ? 2 : 0) | (on[2] ? 8 : 0) | (on[3] ? 4 : 0);
                            prefs.edit().putInt("bg_vsrc", v).apply();
                            if (v == 0) applyPageCss();
                            else if (prefs.getString("bg_vurl", "").isEmpty()) bgFetch(true);
                            showBgSettings();
                        })
                        .setNegativeButton("إلغاء", (d, w) -> showBgSettings()).show();
            });
            final String key = prefs.getString("bg_pexels", "");
            l.add("🔑  مفتاح Pexels:  " + (key.length() > 8 ? "محفوظ ✓" : "غير مُدخل (من pexels.com/api مجاناً)"));
            a.add(() -> promptText("مفتاح Pexels API", "الصق المفتاح هنا", key, v -> {
                prefs.edit().putString("bg_pexels", v).apply();
                showBgSettings();
            }));
            final String pk = prefs.getString("bg_pixabay", "");
            l.add("🔑  مفتاح Pixabay:  " + (pk.length() > 8 ? "محفوظ ✓" : "غير مُدخل (من pixabay.com/api/docs مجاناً)"));
            a.add(() -> promptText("مفتاح Pixabay API", "الصق المفتاح هنا", pk, v -> {
                prefs.edit().putString("bg_pixabay", v).apply();
                showBgSettings();
            }));
            final String vl = prefs.getString("bg_vlinks", "");
            l.add("🔗  روابط فيديو خاصة:  " + Backgrounds.links(vl).size() + " رابط  — أضفها من الجوال");
            a.add(this::showLinkInput);
            String tq = prefs.getString("bg_topic", "nature landscape");
            int ti = Math.max(0, Arrays.asList(TOPIC_Q).indexOf(tq));
            l.add("🎬  موضوع الفيديو:  " + TOPIC_NAMES[ti]);
            a.add(() -> choice("موضوع الفيديو", TOPIC_NAMES, ti, i -> {
                prefs.edit().putString("bg_topic", TOPIC_Q[i]).apply();
                showBgSettings();
            }, this::showBgSettings));
        }
        final boolean daily = prefs.getInt("bg_mode", 0) == 1;
        l.add("⏱  طريقة التغيير:  " + bgEveryText());
        a.add(() -> choice("متى تتغير الخلفية؟", new String[]{"كل مدة محددة (دقائق / ساعات / أيام)",
                "يومياً في ساعة محددة"}, daily ? 1 : 0, i -> {
            prefs.edit().putInt("bg_mode", i).apply();
            if (i == 0) {
                choice("وحدة المدة", BG_UNIT_NAMES, prefs.getInt("bg_unit", 1), u -> {
                    prefs.edit().putInt("bg_unit", u).apply();
                    numberDialog("عدد " + BG_UNIT_NAMES[u] + " بين كل تغيير وآخر", "bg_every",
                            u == 0 ? 10 : u == 1 ? 6 : 1, 1, u == 0 ? 120 : u == 1 ? 72 : 30, "", null, null,
                            this::showBgSettings, this::showBgSettings);
                }, this::showBgSettings);
            } else {
                numberDialog("ساعة التغيير اليومي (0–23)", "bg_hour", 4, 0, 23, "", null, null,
                        this::showBgSettings, this::showBgSettings);
            }
        }, this::showBgSettings));
        if (vid) {
            l.add("📺  طريقة عرض الفيديو:  " + (prefs.getInt("bg_vmode", 2) == 2 ? "أصلي (مشغّل النظام)" : prefs.getInt("bg_vmode", 2) == 1 ? "لوحة رسم" : "مباشر"));
            a.add(() -> choice("طريقة عرض الفيديو", new String[]{"مباشر داخل الصفحة",
                    "لوحة رسم داخل الصفحة", "أصلي — مشغّل فيديو النظام (الأفضل)"}, prefs.getInt("bg_vmode", 2), i -> {
                prefs.edit().putInt("bg_vmode", i).apply();
                applyPageCss();
                showBgSettings();
            }, this::showBgSettings));
        }
 l.add("✨  جودة الصور/الفيديو:  " + new String[]{"عادية", "عالية (1080p / 1920)", "قصوى (صور 2560)"}[prefs.getInt("bg_q", 0) % 3]);
        a.add(() -> choice("جودة الصور والفيديو", new String[]{"عادية (أخف وأسرع)", "عالية — 1080p / عرض 1920",
                "قصوى — صور 2560 (الفيديو يبقى 1080p)"}, prefs.getInt("bg_q", 0), i -> {
            prefs.edit().putInt("bg_q", i).apply();
            bgFetch(true);
            showBgSettings();
        }, this::showBgSettings));
        final int sm = prefs.getInt("bg_sm", 0);
        l.add("🧠  خلفية ذكية:  " + (sm == 0 ? "متوقفة" : "مفعّلة (" + Integer.bitCount(sm) + " قواعد)"));
        a.add(() -> {
            final int[] bits = {1, 2, 4, 8};
            final boolean[] on = new boolean[4];
            for (int i = 0; i < 4; i++) on[i] = (sm & bits[i]) != 0;
            dialog("الخلفية الذكية — تختار الموضوع تلقائياً")
                    .setMultiChoiceItems(new String[]{"حسب الوقت: نهار / غروب / ليل + الفصل",
                            "حسب الطقس: ثلج / مطر / عاصفة / ضباب / حرّ / صقيع",
                            "يوم الجمعة: مكة والمدينة",
                            "قبل الصلاة: مساجد وأجواء الأذان"}, on, null)
                    .setPositiveButton("حفظ", (d, w) -> {
                        int v = 0;
                        for (int i = 0; i < 4; i++) if (on[i]) v |= bits[i];
                        prefs.edit().putInt("bg_sm", v).putString("bg_smartkey", "").apply();
                        if (v != 0) bgFetch(true);
                        showBgSettings();
                    })
                    .setNegativeButton("إلغاء", (d, w) -> showBgSettings()).show();
        });
        if (vid) {
            l.add("🔊  صوت الفيديو:  " + (prefs.getInt("bg_vol", 0) == 0 ? "صامت" : prefs.getInt("bg_vol", 0) + "%"));
            a.add(() -> numberDialog("صوت الفيديو (خفيف = 5–15%)", "bg_vol", 0, 0, 100, "%", "صامت", () -> {
                float v = prefs.getInt("bg_vol", 0) / 100f;
                for (int i = 0; i < 2; i++) try {
                    if (vmp[i] != null) vmp[i].setVolume(v, v);
                } catch (Exception ignored) {
                }
            }, this::showBgSettings, this::showBgSettings));
            l.add("🌊  حركة هادئة مستمرة (تقريب بطيء):  " + (prefs.getBoolean("bg_drift", true) ? "نعم" : "لا"));
            a.add(() -> {
                prefs.edit().putBoolean("bg_drift", !prefs.getBoolean("bg_drift", true)).apply();
                applyNativeVideo();
                showBgSettings();
            });
        }
        l.add("🎞  مدة الانتقال الناعم بين الخلفيات:  " + prefs.getInt("bg_fade", 2) + " ث");
        a.add(() -> numberDialog("مدة الانتقال الناعم (ثوانٍ، 0 = فوري)", "bg_fade", 2, 0, 10, " ث", "فوري", null,
                this::applyPageCss, this::showBgSettings));
        l.add("🌑  تعتيم الخلفية (لتبقى الأوقات واضحة):  " + prefs.getInt("bg_dim", 35) + "%");
        a.add(() -> numberDialog("تعتيم الخلفية", "bg_dim", 35, 0, 85, "%", null, this::applyPageCss,
                this::showBgSettings, this::showBgSettings));
        l.add("🔄  تغيير الخلفية الآن");
        a.add(() -> {
            if (!bgEnabled()) toast("اختر مصدراً أولاً");
            else bgFetch(true);
            showBgSettings();
        });
        String cr = prefs.getString("bg_credit", "");
        l.add("©  المصدر الحالي:  " + (cr.isEmpty() ? "—" : cr));
        a.add(this::showBgSettings);
        menu("الخلفية من الإنترنت (صور / فيديو)", l, a, this::backToGroup);
    }

    private void showAdminDialog() {
        final boolean on = adminActive();
        Intent probe = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
        if (!on && probe.resolveActivity(getPackageManager()) == null) {
            dialog("«مدير الجهاز» غير متاح").setMessage("نظام هذا الجهاز (Fire OS) يحجب شاشة تفعيل «مدير الجهاز» "
                    + "بالكامل، فلا يمكن استعمالها للنوم هنا. تبقى الشاشة السوداء مع التعتيم الكامل، "
                    + "ويعمل النوم الحقيقي فقط عند توفر ADB الذاتي.")
                    .setPositiveButton("حسناً", null).show();
            return;
        }
        dialog("صلاحية «مدير الجهاز» (نوم الجهاز)")
                .setMessage("تسمح للانشر بقفل الجهاز/إطفاء الشاشة بعد التعتيم الكامل بدون ADB. "
                        + "الحالة الحالية: " + (on ? "مفعّلة ✓" : "غير مفعّلة")
                        + "\n\nعند التفعيل ستظهر نافذة من أندرويد، وافق عليها. وإن لم تناسبك ألغها من هنا.")
                .setPositiveButton(on ? "إلغاء الصلاحية" : "تفعيل", (d, w) -> {
                    try {
                        ComponentName cn = new ComponentName(this, AdminReceiver.class);
                        if (on) {
                            ((DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE)).removeActiveAdmin(cn);
                            toast("أُلغيت الصلاحية");
                        } else {
                            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, cn);
                            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                    "لقفل الشاشة بعد التعتيم الكامل");
                            startActivity(i);
                        }
                    } catch (Exception e) {
                        AppLog.error("ADMIN", "request failed", e);
                        toast("هذا الجهاز لا يدعم هذه الصلاحية");
                    }
                })
                .setNegativeButton("إغلاق", null).show();
    }

    // ------------------------------------------------------------- Updates

    private void checkUpdate(final boolean manual) {
        final String repo = prefs.getString("upd_repo", Updater.DEFAULT_REPO);
        Updater.check(this, repo, new Updater.CheckCb() {
            @Override public void done(Updater.Info info, String err) {
                if (destroyed) return;
                prefs.edit().putLong("upd_checked", System.currentTimeMillis()).apply();
                if (info == null) {
                    if (manual) dialog("تعذّر فحص التحديث").setMessage(err)
                            .setPositiveButton("حسناً", null).show();
                    return;
                }
                if (info.code <= Updater.currentCode(MainActivity.this)) {
                    pendingInfo = null;
                    if (manual) toast("أنت على آخر إصدار ✓ (" + Updater.currentName(MainActivity.this) + ")");
                    return;
                }
                pendingInfo = info;
                AppLog.info("UPDATE", "available: " + info.name + " code " + info.code);
                int mode = prefs.getInt("upd_mode", 1);
                if (manual) {
                    askInstall();
                } else {
                    if (mode == 2) downloadUpdate(false);
                    // tell the user: a dialog once per app start (when nothing else is open), else a bubble
                    if (!updShown && openDialogs == 0 && stage == 0 && resumed) {
                        updShown = true;
                        askInstall();
                    } else if (prefs.getInt("upd_notified", 0) != info.code) {
                        prefs.edit().putInt("upd_notified", info.code).apply();
                        if (!resumed && Notify.on(MainActivity.this, Notify.UPDATE) && Notify.post(MainActivity.this,
                                Notify.ID_UPDATE, "تحديث متاح لـ Mawaqit Home", info.name, Notify.openApp(MainActivity.this)
                                        .putExtra("ntf_update", true).putExtra("ntf_time", System.currentTimeMillis()), 0L, 0L)) return;
                        showBubble("⬆ تحديث متاح: " + info.name + " — ⚙ ← إعدادات Mawaqit Home ← التحديثات",
                                12000L);
                    }
                }
            }
        });
    }

    private boolean updShown;

    private void askInstall() {
        if (pendingInfo == null) return;
        dialog("تحديث متاح").setMessage("الإصدار الجديد: " + pendingInfo.name
                + "\nإصدارك الحالي: " + Updater.currentName(this)
                + "\n\nسيُنزَّل ويُثبَّت فوق النسخة الحالية وتبقى كل إعداداتك.")
                .setPositiveButton("تحديث الآن", (d, w) -> {
                    pendingReturn = null;                       // do not step back into the settings menu
                    handler.post(() -> {
                        if (topDlg != null) topDlg.dismiss();
                    });
                    downloadUpdate(true);
                })
                .setNegativeButton("لاحقاً", null).show();
    }

    /** interactive = the user asked: show progress, then install right away. */
    private void downloadUpdate(final boolean interactive) {
        if (pendingInfo == null || updBusy) return;
        if (readyApk != null && readyApk.exists()) {
            if (interactive) installUpdate(false);
            return;
        }
        updBusy = true;
        if (interactive) showBubble("⬇ جارٍ تنزيل التحديث…", 0L);
        Updater.download(this, pendingInfo, new Updater.DownloadCb() {
            @Override public void progress(int pct) {
                if (interactive && !destroyed) bubble.setText("⬇ جارٍ تنزيل التحديث… " + pct + "%");
            }

            @Override public void done(File apk, String err) {
                updBusy = false;
                if (destroyed) return;
                if (apk == null) {
                    if (interactive) {
                        hideBubble();
                        dialog("فشل التنزيل").setMessage(err).setPositiveButton("حسناً", null).show();
                    }
                    return;
                }
                readyApk = apk;
                AppLog.info("UPDATE", "downloaded " + apk.length() + " bytes");
                if (interactive) installUpdate(false);
                // otherwise the idle task installs it while the screen saver is on
            }
        });
    }

    private void installUpdate(boolean background) {
        if (readyApk == null || updBusy) return;
        updBusy = true;
        long idle = background ? SystemClock.elapsedRealtime() - lastInput : 0L;
        if (!background) showBubble("⚙ جارٍ تثبيت التحديث… سيعاد تشغيل التطبيق", 0L);
        final File apkF = readyApk;
        Updater.install(this, readyApk, idle, new AdbShell.Callback() {
            @Override public void done(boolean ok, String output) {
                // Reached only when the install did not replace the app (failure)
                updBusy = false;
                readyApk = null;
                hideBubble();
                AppLog.info("UPDATE", "install result ok=" + ok + " " + output);
                if (ok) return;
                if (background) return;
                // No ADB on this device (phone / new Google TV): use the system installer instead.
                showBubble("⚙ فتح مثبّت أندرويد… وافق على التحديث", 8000L);
                Updater.installViaSession(MainActivity.this, apkF, () -> dialog("تعذّر تثبيت التحديث")
                        .setMessage("لم ينجح التثبيت. اسمح لـ Mawaqit Home بتثبيت التطبيقات من "
                                + "إعدادات أندرويد (تثبيت تطبيقات غير معروفة) ثم أعد المحاولة.\n\n" + output)
                        .setPositiveButton("حسناً", null).show());
            }
        });
    }

    // ---------------------------------------------------------------- Views

    // ---- fonts, text scale, accent colour

    static final String[] FONT_NAMES = {"الخط الافتراضي للنظام", "Tajawal — عصري واضح", "Almarai — حديث مريح",
            "Amiri — نسخ كلاسيكي", "Scheherazade — خط المصحف", "Lalezar — عناوين عريضة",
            "Cairo — عصري أنيق", "Noto Naskh — نسخ مريح", "Noto Kufi — كوفي حديث", "Reem Kufi — كوفي هندسي",
            "El Messiri — فخم", "Aref Ruqaa — رقعة", "Mada — بسيط نظيف", "Changa — جريء", "Markazi — كتابي"};
    private static final String[][] FONT_FILES = {null, {"Tajawal-Regular", "Tajawal-Bold"},
            {"Almarai-Regular", "Almarai-Bold"}, {"Amiri-Regular", "Amiri-Bold"},
            {"ScheherazadeNew-Regular", "ScheherazadeNew-Bold"}, {"Lalezar-Regular", "Lalezar-Regular"},
            {"Cairo-Regular", "Cairo-Bold"}, {"NotoNaskhArabic-Regular", "NotoNaskhArabic-Bold"},
            {"NotoKufiArabic-Regular", "NotoKufiArabic-Bold"}, {"ReemKufi-Regular", "ReemKufi-Bold"},
            {"ElMessiri-Regular", "ElMessiri-Bold"}, {"ArefRuqaa-Regular", "ArefRuqaa-Bold"},
            {"Mada-Regular", "Mada-Bold"}, {"Changa-Regular", "Changa-Bold"},
            {"MarkaziText-Regular", "MarkaziText-Bold"}};
    static final String[] ACC_NAMES = {"ذهبي", "أبيض", "أخضر", "أزرق", "وردي", "برتقالي", "سماوي"};
    private static final int[] ACC = {0xFFF4C95D, 0xFFFFFFFF, 0xFF7BE0A0, 0xFF6AB7FF, 0xFFFF8FC0,
            0xFFFFA14A, 0xFF5FE3E3};
    private Typeface tfReg = Typeface.DEFAULT, tfBold = Typeface.DEFAULT_BOLD;

    private void loadFonts() {
        int f = prefs.getInt("font", 0);
        if (f <= 0 || f >= FONT_FILES.length) return;
        try {
            tfReg = Typeface.createFromAsset(getAssets(), "fonts/" + FONT_FILES[f][0] + ".ttf");
            tfBold = Typeface.createFromAsset(getAssets(), "fonts/" + FONT_FILES[f][1] + ".ttf");
        } catch (Throwable t) {
            AppLog.error("FONT", "load failed", t);
        }
    }

    private Typeface tf(boolean bold) { return bold ? tfBold : tfReg; }

    /** Text size scaled by the user's font-size setting. */
    private int fs(int v) {
        return Math.round(dp(v) * Math.max(60, Math.min(200, prefs.getInt("font_pct", 100))) / 100f);
    }

    private int acc() { return ACC[Math.max(0, Math.min(ACC.length - 1, prefs.getInt("ui_accent", 0)))]; }

    private static int withAlpha(int c, int a) { return (a << 24) | (c & 0xFFFFFF); }

    /** Applies the chosen font to every text view below v (monospace blocks keep their font). */
    private void applyFont(View v) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            Typeface cur = t.getTypeface();
            if (cur != Typeface.MONOSPACE) t.setTypeface(tf(cur != null && cur.isBold()));
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) applyFont(g.getChildAt(i));
        }
    }

    private TextView text(int size, boolean bold) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(size));
        t.setShadowLayer(dp(2), 0f, dp(1), 0xFF000000);
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        t.setSingleLine(true);
        t.setTypeface(tf(bold));
        return t;
    }

    /** One timing for every slide/fade in the app, adjustable in Settings. */
    private long ms(long base) {
        return Math.round(base * prefs.getInt("anim_pct", 100) / 100f);
    }

    private void buildStrip() {
        strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.VERTICAL);
        strip.setClipChildren(false);

        hair = new View(this);
        hair.setBackgroundColor(0x44F4C95D);
        strip.addView(hair, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));

        topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setClipChildren(false);

        badge = new LinearLayout(this);
        badge.setOrientation(LinearLayout.VERTICAL);
        badge.setGravity(Gravity.CENTER);
        badgeIcon = text(22, false);
        badgeIcon.setGravity(Gravity.CENTER);
        TextView chevron = text(18, true);
        chevron.setTextColor(0xFFF4C95D);
        chevron.setText(railRight ? "›" : "‹");
        chevron.setGravity(Gravity.CENTER);
        badge.addView(badgeIcon);
        badge.addView(chevron);
        badge.setClickable(true);
        badge.setOnClickListener(v -> openRail());

        rowScroll = new HorizontalScrollView(this) {
            @Override protected int computeScrollDeltaToGetChildRectOnScreen(android.graphics.Rect r) {
                return 0;                                  // we scroll smoothly ourselves (applyTileFocus)
            }
        };
        rowScroll.setHorizontalScrollBarEnabled(false);
        rowScroll.setHorizontalFadingEdgeEnabled(false);
        rowScroll.setFocusable(false);
        rowScroll.setClipChildren(false);
        rowScroll.setClipToPadding(false);
        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setGravity(Gravity.CENTER_VERTICAL);
        grid.setClipChildren(false);
        rowScroll.addView(grid, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (railRight) {
            topRow.addView(rowScroll, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            topRow.addView(badge);
        } else {
            topRow.addView(badge);
            topRow.addView(rowScroll, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        strip.addView(topRow);

        nameLabel = text(13, false);
        nameLabel.setGravity(Gravity.CENTER);
        nameLabel.setTextDirection(View.TEXT_DIRECTION_RTL);
        nameLabel.setEllipsize(TextUtils.TruncateAt.END);
        strip.addView(nameLabel);

        shiftLayer.addView(strip, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(110), Gravity.BOTTOM));
        applyStripStyle();
    }

    private static final String[] STRIP_STYLES = {"داكن", "شفاف", "متدرج أخضر (مثل الصفحة)",
            "يتبع لون الصفحة تلقائياً"};

    static final String[] PAL_NAMES = {"أخضر زمردي", "أزرق ليلي", "بنفسجي", "ذهبي بنّي", "رمادي فحمي",
            "أحمر عنابي", "تركوازي", "وردي", "برتقالي", "أسود نقي", "أزرق سماوي", "زيتي", "لون مخصص…"};
    static final int[] PAL_TOP = {0xFF14503C, 0xFF16396B, 0xFF4A2A78, 0xFF6B4A14, 0xFF3A4048, 0xFF6E1E2E, 0xFF0F6B6B, 0xFF8A2F5C, 0xFF9A4A10, 0xFF1A1A1A, 0xFF1E6FA8, 0xFF4A5A1C};
    static final int[] PAL_BOT = {0xFF04140E, 0xFF050E22, 0xFF150A26, 0xFF1E1404, 0xFF0C0E10, 0xFF1E050C, 0xFF03181A, 0xFF220A18, 0xFF241002, 0xFF000000, 0xFF06182A, 0xFF121804};

    private int[] paletteColors() {
        int c = prefs.getInt("strip_col", 0);
        if (c >= PAL_TOP.length) {
            try {
                int t = Color.parseColor(prefs.getString("strip_hex", "#103A2C"));
                int r = (t >> 16) & 255, g = (t >> 8) & 255, b = t & 255;
                return new int[]{0xFF000000 | t, 0xFF000000 | ((r * 30 / 100) << 16) | ((g * 30 / 100) << 8)
                        | (b * 30 / 100)};
            } catch (Exception e) {
                c = 0;
            }
        }
        return new int[]{PAL_TOP[c], PAL_BOT[c]};
    }

    private void applyStripStyle() {
        int style = prefs.getInt("strip_style", 2);
        int a = Math.max(0, Math.min(100, prefs.getInt("strip_alpha", 92))) * 255 / 100;
        int top, bot;
        if (style == 0) {
            top = argb(a, 7, 13, 11);
            bot = top;
        } else if (style == 1) {
            top = argb(a * 6 / 10, 0, 0, 0);
            bot = argb(a * 8 / 10, 0, 0, 0);
        } else if (style == 3) {
            int r = (pageColor >> 16) & 255, g = (pageColor >> 8) & 255, b = pageColor & 255;
            top = argb(a, r, g, b);
            bot = argb(a, r * 55 / 100, g * 55 / 100, b * 55 / 100);
        } else {
            int[] pc = paletteColors();
            top = (a << 24) | (pc[0] & 0xFFFFFF);
            bot = (a << 24) | (pc[1] & 0xFFFFFF);
        }
        if (style == 1 && Look.isNew(prefs)) {           // no frame: the picture just gets darker towards the edge of the screen
            strip.setBackground(stripLift() > 0 ? null : new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0, bot}));
            hair.setVisibility(View.INVISIBLE);
            strip.setElevation(0f);
            return;
        }
        hair.setVisibility(View.VISIBLE);
        // 3D: rounded top corners, gold rim, a glossy highlight layer and a raised edge
        GradientDrawable body = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, bot});
        float rd = dp(22);
        body.setCornerRadii(new float[]{rd, rd, rd, rd, 0, 0, 0, 0});
        GradientDrawable gloss = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{argb(a * 30 / 255, 255, 255, 255), 0x00FFFFFF});
        gloss.setCornerRadii(new float[]{rd, rd, rd, rd, 0, 0, 0, 0});
        GradientDrawable rim = new GradientDrawable();
        rim.setColor(Color.TRANSPARENT);
        rim.setCornerRadii(new float[]{rd, rd, rd, rd, 0, 0, 0, 0});
        rim.setStroke(Math.max(1, dp(1)), argb(a * 130 / 255, 0xF4, 0xC9, 0x5D));
        LayerDrawable ld = new LayerDrawable(new android.graphics.drawable.Drawable[]{body, gloss, rim});
        ld.setLayerInset(1, 0, 0, 0, dp(70));
        if (style == 1) ld = new LayerDrawable(new android.graphics.drawable.Drawable[]{body, rim});
        strip.setBackground(ld);
        if (Build.VERSION.SDK_INT >= 21) strip.setElevation(dp(10));
    }

    /** Style 3: reads the colour of the page's bottom edge so the strip matches the page. */
    private void samplePageColor() {
        if (prefs.getInt("strip_style", 2) != 3 || webView.getWidth() <= 0
                || webView.getHeight() <= 0) return;
        try {
            Bitmap bmp = Bitmap.createBitmap(64, 36, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bmp);
            cv.scale(64f / webView.getWidth(), 36f / webView.getHeight());
            webView.draw(cv);
            long r = 0, g = 0, b = 0;
            int n = 0;
            for (int y = 28; y < 36; y++) {
                for (int x = 0; x < 64; x++) {
                    int c = bmp.getPixel(x, y);
                    if (Color.alpha(c) < 200) continue;
                    r += Color.red(c);
                    g += Color.green(c);
                    b += Color.blue(c);
                    n++;
                }
            }
            bmp.recycle();
            if (n > 100) {
                int rr = (int) (r / n), gg = (int) (g / n), bb = (int) (b / n);
                if (rr + gg + bb > 30) {
                    pageColor = 0xFF000000 | (rr << 16) | (gg << 8) | bb;
                    applyStripStyle();
                    AppLog.info("STRIP", "page colour " + Integer.toHexString(pageColor));
                }
            }
        } catch (Throwable t) {
            AppLog.info("STRIP", "colour sampling failed: " + t);
        }
    }

    private void recoverPage(String why) {
        long now = SystemClock.elapsedRealtime();
        if (now - wdRecoverAt < 10L * 60 * 1000) return;
        wdRecoverAt = now;
        wdSame = 0;
        wdLast = "";
        AppLog.info("WATCHDOG", why + " -> reloading the page");
        webView.reload();
    }

    private boolean online() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (Build.VERSION.SDK_INT >= 23) {
                android.net.Network n = cm.getActiveNetwork();
                android.net.NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
                return nc != null && nc.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
            }
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return true;
        }
    }

    private void buildBubble() {
        bubble = text(18, true);
        bubble.setTextColor(0xFFF4C95D);
        bubble.setTextDirection(View.TEXT_DIRECTION_RTL);
        bubble.setGravity(Gravity.CENTER);
        bubble.setPadding(dp(22), dp(10), dp(22), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE60B3D2E);
        bg.setStroke(dp(1), 0x66F4C95D);
        bg.setCornerRadius(dp(40));
        bubble.setBackground(bg);
        bubble.setAlpha(0f);
        shiftLayer.addView(bubble, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
    }

    private void showBubble(String s, long autoHideMs) {
        bubbleNet = false;
        bubble.setText(s);
        handler.removeCallbacks(hideBubbleTask);
        bubble.animate().cancel();
        bubble.setTranslationY(dp(14));
        bubble.animate().alpha(1f).translationY(0f).setDuration(ms(240))
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        bubbleSticky = autoHideMs <= 0;
        if (autoHideMs > 0) handler.postDelayed(hideBubbleTask, autoHideMs);
    }

    private void hideBubble() {
        bubbleSticky = false;
        bubbleNet = false;
        bubble.animate().alpha(0f).translationY(dp(10)).setDuration(ms(300)).start();
    }

    // ------------------------------------------------ Floating category menu

    private void buildRail() {
        railScroll = new CapScroll(this);
        railScroll.setVerticalScrollBarEnabled(false);
        railScroll.setFocusable(false);
        railScroll.setClipChildren(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF2071410);
        bg.setStroke(dp(1), 0x44F4C95D);
        bg.setCornerRadius(dp(26));
        railScroll.setBackground(bg);
        railScroll.setElevation(dp(12));

        railList = new LinearLayout(this);
        railList.setOrientation(LinearLayout.VERTICAL);
        railList.setPadding(dp(14), dp(18), dp(14), dp(14));
        railScroll.addView(railList, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        railScroll.setAlpha(0f);
        railScroll.setVisibility(View.INVISIBLE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(260),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                (railRight ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP);
        lp.setMargins(dp(16), dp(16), dp(16), dp(120));
        shiftLayer.addView(railScroll, lp);
    }

    private void rebuildRailItems() {
        railList.removeAllViews();
        railItems.clear();
        TextView title = text(15, true);
        title.setTextColor(0xFFF4C95D);
        title.setText("🕌  Mawaqit Home");
        title.setPadding(dp(10), 0, 0, dp(12));
        railList.addView(title);

        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            Tab tb = tabs.get(i);
            TextView t = text(19, false);
            t.setText(tb.icon + "   " + tb.name);
            t.setTextDirection(View.TEXT_DIRECTION_RTL);
            t.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            t.setPadding(dp(14), 0, dp(14), 0);
            t.setFocusable(true);
            t.setClickable(true);
            t.setBackground(focusBackground());
            t.setOnFocusChangeListener((v, hasFocus) -> {
                if (!hasFocus) return;
                tick();
                if (currentTab != idx) {
                    showTab(idx, -1);
                    showBubble(tabs.get(idx).icon + "  " + tabs.get(idx).name, BUBBLE_MS);
                }
            });
            t.setOnClickListener(v -> {
                if (currentTab != idx) showTab(idx, -1);
                closeRail(true);
            });
            railItems.add(t);
            railList.addView(t, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        }
        railW = computeRailW();
        FrameLayout.LayoutParams rlp = (FrameLayout.LayoutParams) railScroll.getLayoutParams();
        if (rlp != null && rlp.width != railW) {
            rlp.width = railW;
            railScroll.setLayoutParams(rlp);
            railScroll.setTranslationX(railOpen ? 0f : railHidden());
        }
    }

    /** Width that fits the longest category name, so nothing is cut off. */
    private int computeRailW() {
        int sw = sizeW > 0 ? sizeW : getResources().getDisplayMetrics().widthPixels;
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(tf(true));
        p.setTextSize(fs(19));
        float mx = p.measureText("🕌  Mawaqit Home");
        for (Tab tb : tabs) mx = Math.max(mx, p.measureText(tb.icon + "   " + tb.name));
        int need = Math.round(mx) + dp(14 * 2 + 14 * 2 + 12);
        return Math.max(dp(200), Math.min(Math.round(sw * (portrait() ? 0.75f : 0.5f)), need));
    }

    private float railHidden() {
        return (railRight ? 1 : -1) * (railW + dp(30));
    }

    private void openRail() {
        if (railOpen || stage > 0 || moveMode) return;
        railOpen = true;
        railScroll.setVisibility(View.VISIBLE);
        railScroll.animate().translationX(0f).alpha(1f).setDuration(ms(280))
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        if (currentTab >= 0 && currentTab < railItems.size()) railItems.get(currentTab).requestFocus();
        scheduleRailClose();
    }

    private void closeRail(boolean refocus) {
        if (!railOpen) return;
        railOpen = false;
        handler.removeCallbacks(railCloseTask);
        railScroll.animate().translationX(railHidden()).alpha(0f).setDuration(ms(240))
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .withEndAction(() -> {
                    if (!railOpen) railScroll.setVisibility(View.INVISIBLE);
                }).start();
        if (refocus) focusFirst();
    }

    private void scheduleRailClose() {
        handler.removeCallbacks(railCloseTask);
        handler.postDelayed(railCloseTask, prefs.getInt("rail_secs", 6) * 1000L);
    }

    // ---------------------------------------------------------- Responsive

    // ---- upright phones: detected from the screen itself, see PortraitLayout

    /** Which way the app is shown: 0 automatic (TV wide; phones and tablets as they are held), 1 wide, 2 upright. */
    private static final String[] ORIENT_NAMES = {"تلقائي (حسب الشاشة ومسكة الجهاز)", "عرضي دائماً", "طولي دائماً"};

    private void applyOrientation(SharedPreferences p) {
        if (isTvDevice(this)) {
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            return;
        }
        int m = p.getInt("po_mode", 0);
        setRequestedOrientation(m == 1 ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : m == 2 ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER);        // follows the rotation lock too
    }

    private int lookKind() {
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        return Look.kind(isTvDevice(this), (sizeW > 0 ? sizeW : m.widthPixels) / m.density,
                (sizeH > 0 ? sizeH : m.heightPixels) / m.density);
    }

    /** Wide screen in the new look: page and cards share the grid of WideLayout. */
    private boolean wideGrid() {
        return sizeW > 0 && topH > 0 && !portrait() && fillMode && Look.isNew(prefs);
    }

    private boolean pillsShown() { return prefs.getBoolean("dev_name", true) || prefs.getBoolean("times_badge", true); }

    /** A card that the user moved himself leaves the grid. */
    private boolean moved(String card) { return prefs.contains(card + "_x") || prefs.contains(card + "_y"); }

    private boolean inGrid(View v, String card) { return v != null && v.getVisibility() == View.VISIBLE && !moved(card); }

    private int wideMargin() { return Math.round(Math.min(sizeW * 0.0175f, topH * 0.035f)); }

    private WideLayout wideGeom() {
        return new WideLayout(sizeW, topH - stripLift(), wideMargin(), pillsShown() ? dp(24) : 0,
                inGrid(cdCard, "cd") || inGrid(moonCard, "moon"), inGrid(weatherCard, "w"));
    }

    private void placeWideCards() {
        if (weatherCard == null || cdCard == null || moonCard == null) return;
        WideLayout g = wideGeom();
        if (inGrid(weatherCard, "w")) fillWeather(g.rightL, g.top, g.sideW, g.cardH);
        boolean cd = inGrid(cdCard, "cd"), moon = inGrid(moonCard, "moon");
        int cdH = !cd ? 0 : moon ? Math.round((g.cardH - g.gap) * 0.7f) : g.cardH;
        if (cd) fillCard(cdCard, g.leftL, g.top, g.sideW, cdH, prefs.getInt("cd_size", 100));
        if (moon) fillCard(moonCard, g.leftL, g.top + cdH + (cd ? g.gap : 0), g.sideW, g.cardH - cdH - (cd ? g.gap : 0),
                prefs.getInt("moon_size", 100));
        placePills(!timesBadgeGreen);
        if (!g.signature().equals(poSig)) {
            poSig = g.signature();
            if (pageOk) applyPageCss();
        }
    }

    /** Gives a card exactly this box: its content is scaled to fit, the card itself fills the box. */
    private void fillCard(View v, float x, float y, int bw, int bh, int pct) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
        v.setMinimumHeight(0);
        v.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        // the measured size already holds the user's size setting: take it out for the fit, then let it act on the content
        float s = Math.min(bw / (float) Math.max(1, v.getMeasuredWidth()), bh / (float) Math.max(1, v.getMeasuredHeight()));
        if (pct < 100) s *= pct / 100f;
        lp.width = Math.round(bw / s);
        lp.height = Math.round(bh / s);
        v.setLayoutParams(lp);
        String rad = v == weatherCard ? "w_radius" : v == cdCard ? "cd_radius" : "moon_card_r";
        if (!prefs.contains(rad) && v.getBackground() instanceof GradientDrawable)      // the same corners as the page's boxes
            ((GradientDrawable) v.getBackground()).setCornerRadius((portrait() ? dp(14) : wideMargin() * 0.9f) / s);
        putCard(v, x, y, s);
    }

    /** A card outside the grid: its own size again. */
    private void freeCard(View v, int width) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        lp.width = width;
        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        v.setLayoutParams(lp);
        v.setScaleX(1f);
        v.setScaleY(1f);
    }

    private void fillWeather(float x, float y, int bw, int bh) {
        weatherCard.setGravity(Gravity.CENTER_VERTICAL);
        fillCard(weatherCard, x, y, bw, bh, prefs.getInt("w_size", 100));
    }

    private boolean portrait() { return sizeW > 0 && sizeH > sizeW * 1.1f; }

    private Boolean wasPortrait;                    // layout of the last pass; null = nothing laid out yet
    private String poSig = "";
    private int webZoom = -1;

    private PortraitLayout portraitGeom() {
        return new PortraitLayout(sizeW, sizeH, getResources().getDisplayMetrics().density,
                sizeH - stripH - stripLift(),
                prefs.getBoolean("dev_name", true) || prefs.getBoolean("times_badge", true),
                prefs.getBoolean("moon_show", true),
                prefs.getBoolean("w_show", true) || prefs.getBoolean("cd_show", false) || ramCard(),
                prefs.getInt("po_cards", 25), prefs.getInt("po_text", 100));
    }

    /** Upright: moon between sunrise and Jumua, countdown and weather side by side under the prayers. */
    private void placePortraitCards() {
        if (weatherCard == null || cdCard == null || moonCard == null) return;
        PortraitLayout g = portraitGeom();
        final boolean fill = Look.isNew(prefs);
        int maxW = View.MeasureSpec.makeMeasureSpec(sizeW, View.MeasureSpec.AT_MOST);
        int maxH = View.MeasureSpec.makeMeasureSpec(sizeH, View.MeasureSpec.AT_MOST);
        if (fill && moonCard.getVisibility() == View.VISIBLE) {
            fillCard(moonCard, g.moonL, g.trioT, g.moonW, g.trioH, prefs.getInt("moon_size", 100));
        } else if (moonCard.getVisibility() == View.VISIBLE) {
            moonCard.measure(maxW, maxH);
            int mw = Math.max(1, moonCard.getMeasuredWidth()), mh = Math.max(1, moonCard.getMeasuredHeight());
            float s = Math.min(g.moonW / (float) mw, g.trioH / (float) mh);
            putCard(moonCard, g.moonL + (g.moonW - mw * s) / 2f, g.trioT + (g.trioH - mh * s) / 2f, s);
        }
        if (fill) {                                   // the cards share the full width, in line with the prayers
            boolean cd = cdCard.getVisibility() == View.VISIBLE, wx = weatherCard.getVisibility() == View.VISIBLE;
            int inner = g.w - 2 * g.margin, half = (inner - g.gap) / 2;
            if (cd) fillCard(cdCard, g.margin, g.bandT, wx ? half : inner, g.bandH, prefs.getInt("cd_size", 100));
            if (wx) fillWeather(cd ? g.margin + half + g.gap : g.margin, g.bandT, cd ? half : inner, g.bandH);
            if (!g.signature().equals(poSig)) {
                poSig = g.signature();
                if (pageOk) applyPageCss();
            }
            return;
        }
        List<View> cards = new ArrayList<>();
        if (cdCard.getVisibility() == View.VISIBLE) cards.add(cdCard);
        if (weatherCard.getVisibility() == View.VISIBLE) cards.add(weatherCard);
        int n = cards.size();
        int[] cw = new int[n], ch = new int[n];
        for (int i = 0; i < n; i++) {
            View v = cards.get(i);
            v.measure(v == weatherCard ? View.MeasureSpec.makeMeasureSpec(weatherCardWidth(), View.MeasureSpec.EXACTLY) : maxW, maxH);
            cw[i] = v.getMeasuredWidth();
            ch[i] = v.getMeasuredHeight();
        }
        int availW = g.w - 2 * g.margin;
        float[] s = PortraitLayout.fit(cw, ch, availW, g.bandH, g.gap, 1.4f);
        float used = 0f;
        for (int i = 0; i < n; i++) used += cw[i] * s[i];
        float space = n == 0 ? 0f : (availW - used) / (n + 1), x = g.margin + space;
        for (int i = 0; i < n; i++) {
            putCard(cards.get(i), x, g.bandT + (g.bandH - ch[i] * s[i]) / 2f, s[i]);
            x += cw[i] * s[i] + space;
        }
        if (!g.signature().equals(poSig)) {          // a card was switched on/off: the page gives or takes the room
            poSig = g.signature();
            if (pageOk) applyPageCss();
        }
    }

    private static void putCard(View v, float x, float y, float scale) {
        v.setPivotX(0f);
        v.setPivotY(0f);
        v.setScaleX(scale);
        v.setScaleY(scale);
        v.setTranslationX(x);
        v.setTranslationY(y);
    }

    /** Settings changed only for the upright layout: lay everything out again. */
    private void relayout() {
        if (sizeW > 0) onSized(sizeW, sizeH);
    }

    /** The screen was turned (or is upright at the start): everything that is sized once is sized again. */
    private void afterTurn(boolean up) {
        if (!up && !wideGrid()) for (View v : new View[]{weatherCard, cdCard, moonCard}) {
            v.setScaleX(1f);
            v.setScaleY(1f);
        }
        WebSettings ws = webView.getSettings();
        if (webZoom < 0) webZoom = ws.getTextZoom();
        ws.setTextZoom(up ? 100 : webZoom);          // the list is sized to the screen: the system font size must not break it
        bubble.setSingleLine(!up);
        bubble.setMaxLines(up ? 5 : 1);
        bubble.setMaxWidth(up ? sizeW - dp(32) : Integer.MAX_VALUE);
        moonUpdate(true);
        cdRefreshNow();
        if (Look.isNew(prefs)) updateWeatherUi();    // upright shows fewer details in larger text
        preStyle();
        updateTimesBadge();
        if (duaView != null) duaView.setMaxWidth(Math.round(cardSpace() * 0.85f) - 2 * dp(26));
        fitEventBar(adhanBar);
        fitEventBar(duaBar);
        if (quranRunning) quranLookLive.run();
        if (pageOk) applyPageCss();
        root.post(() -> {
            showTab(currentTab, -1);                 // the strip has its new width now
            if (topDlg != null && topDlg.dock >= 0 && topDlg.panel != null) {
                placeDocked(topDlg);
                dockMain(topDlg.dock, topDlg.dockSize);
            }
        });
    }

    private void showPortraitSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showPortraitSettings;
        final int m = Math.max(0, Math.min(2, prefs.getInt("po_mode", 0)));
        l.add("🔄  شكل الشاشة:  " + ORIENT_NAMES[m]);
        a.add(() -> choice("شكل الشاشة", ORIENT_NAMES, m, i -> {
            prefs.edit().putInt("po_mode", i).apply();
            applyOrientation(prefs);
            showPortraitSettings();
        }, back));
        l.add("🔠  حجم خط الأوقات بالشكل الطولي:  " + prefs.getInt("po_text", 100) + "%");
        a.add(() -> numberDialog("حجم خط الأوقات (طولي)", "po_text", 100, 60, 130, "%", null, this::relayout, back, back));
        l.add("🌦  مساحة بطاقات الطقس والعدّاد:  " + prefs.getInt("po_cards", 25) + "%");
        a.add(() -> numberDialog("مساحة البطاقات تحت الصلوات (طولي)", "po_cards", 25, 10, 45, "%", null, this::relayout, back, back));
        l.add("☰  صفوف أيقونات التطبيقات:  " + Math.max(1, Math.min(3, prefs.getInt("po_rows", 1))));
        a.add(() -> choice("صفوف الأيقونات (طولي)", new String[]{"صف واحد", "صفان", "ثلاثة صفوف"},
                Math.max(1, Math.min(3, prefs.getInt("po_rows", 1))) - 1, i -> {
                    prefs.edit().putInt("po_rows", i + 1).apply();
                    relayout();
                    showPortraitSettings();
                }, back));
        l.add("🔲  حجم الأيقونات:  " + prefs.getInt("po_tile", 60) + " dp");
        a.add(() -> numberDialog("حجم أيقونات الشريط (طولي)", "po_tile", 60, 40, 100, " dp", null, this::relayout, back, back));
        menu("📱 الشكل الطولي (الجوال)", l, a, this::showGroupScreen);
    }

    private void onSized(int w, int h) {
        final boolean up = portrait();
        final boolean turned = wasPortrait == null ? up : wasPortrait != up;
        wasPortrait = up;
        rows = Math.max(1, Math.min(3, prefs.getInt(up ? "po_rows" : "rows", 1)));
        pageRatio = prefs.getInt("top_pct", 82) / 100f;
        fillMode = prefs.getInt("fit", 1) == 1;
        int hp = prefs.getInt("strip_hp", 0);                  // 0 = automatic (from the page area)
        stripH = hp > 0 ? Math.round(h * hp / 100f) : h - Math.round(h * pageRatio);
        int labelH = dp(22);
        if (up) {                                    // the strip is as tall as its icons; no name line without a remote
            labelH = dp(4);
            stripH = rows * dp(Math.max(40, Math.min(100, prefs.getInt("po_tile", 60)))) + (rows - 1) * tileGap() + labelH + dp(9);
            fillMode = true;
        } else if (Look.isNew(prefs) && !isTvDevice(this)) {
            stripH -= labelH - dp(4);                // no name line without a remote
            labelH = dp(4);
        }
        topH = h - stripH;
        pageRatio = topH / (float) h;
        layoutWeather();
        applyOverscan();

        FrameLayout.LayoutParams wl = (FrameLayout.LayoutParams) webView.getLayoutParams();
        applyRootBg();
        if (fillMode) {
            wl.height = up || prefs.getBoolean("strip_over", false) ? ViewGroup.LayoutParams.MATCH_PARENT : topH;
            webView.setScaleX(1f);
            webView.setScaleY(1f);
        } else {
            wl.height = ViewGroup.LayoutParams.MATCH_PARENT;
            webView.setPivotX(w / 2f);
            webView.setPivotY(0f);
        }
        webView.setLayoutParams(wl);

        int avail = stripH - labelH - dp(9);
        float scale = up ? 1f : prefs.getInt("tile_pct", 100) / 100f;
        int perRow = (avail - (rows - 1) * tileGap()) / rows;
        float base = perRow * 0.96f;
        tilePx = Math.max(dp(34), Math.min(perRow, Math.round(base * scale)));
        iconPx = Math.round(tilePx * Math.max(50, Math.min(100, prefs.getInt("icon_fill", 84))) / 100f);

        FrameLayout.LayoutParams sl = (FrameLayout.LayoutParams) strip.getLayoutParams();
        sl.height = stripH;
        sl.width = up ? w : Math.round(w * Math.max(30, Math.min(100, prefs.getInt("strip_wp", 100))) / 100f);
        sl.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        sl.bottomMargin = stripLift();
        strip.setLayoutParams(sl);

        topRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(dp(40), avail + dp(8))));
        badge.setLayoutParams(new LinearLayout.LayoutParams(
                Math.max(dp(52), Math.round(Math.min(tilePx, dp(100)) * 0.8f)),
                ViewGroup.LayoutParams.MATCH_PARENT));
        nameLabel.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, labelH));

        railW = computeRailW();
        FrameLayout.LayoutParams rl = (FrameLayout.LayoutParams) railScroll.getLayoutParams();
        rl.width = railW;
        rl.gravity = (railRight ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP;
        rl.setMargins(dp(16), dp(16), dp(16), stripH + stripLift() + dp(14));
        railScroll.maxH = Math.max(dp(160), h - stripH - stripLift() - dp(34));
        railScroll.setLayoutParams(rl);
        railScroll.setTranslationX(railOpen ? 0f : railHidden());

        FrameLayout.LayoutParams bu = (FrameLayout.LayoutParams) bubble.getLayoutParams();
        bu.bottomMargin = stripH + stripLift() + dp(14);
        bubble.setLayoutParams(bu);

        AppLog.info("LAYOUT", "screen " + w + "x" + h + " page=" + topH + " strip=" + stripH
                + " tile=" + tilePx + " rows=" + rows + " mode=" + (up ? "portrait" : fillMode ? "fill" : "scale"));

        rebuildRailItems();
        showTab(currentTab, -1);
        applyStage(stage, false);
        if (turned) afterTurn(up);
        if (root.findFocus() == null) focusFirst();
        maybeShowNotice();
    }

    // ------------------------------------------------------------ Current device label

    /** A tiny, quiet pill at the top centre with the device's name (or make + model). No timers, no work after it is set. */
    private void buildDevLabel() {
        devLabel = text(12, false);
        devLabel.setGravity(Gravity.CENTER);
        devLabel.setTextColor(0xDDFFFFFF);
        devLabel.setShadowLayer(0f, 0f, 0f, 0);
        devLabel.setEllipsize(TextUtils.TruncateAt.END);
        devLabel.setMaxWidth(dp(280));
        devLabel.setPadding(dp(10), dp(2), dp(10), dp(3));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(0x59000000);
        bg.setStroke(Math.max(1, dp(1)), 0x33F4C95D);
        devLabel.setBackground(bg);
        devLabel.setFocusable(false);
        devLabel.setClickable(false);
        devLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = dp(6);
        shiftLayer.addView(devLabel, lp);
        updateDevLabel();
    }

    private void updateDevLabel() {
        if (devLabel == null) return;
        boolean on = prefs.getBoolean("dev_name", true);
        if (on) devLabel.setText((isTvDevice(this) ? "📺  " : "📱  ") + deviceName(this));
        devLabel.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void applyDevLabelVis(boolean animate) {
        if (devLabel == null) return;
        devLabel.animate().alpha(stage == 0 ? 1f : 0f).setDuration(animate ? ms(600L) : 0L).start();
        if (timesBadge != null && timesBadgeGreen)
            timesBadge.animate().alpha(stage == 0 ? 1f : 0f).setDuration(animate ? ms(600L) : 0L).start();
    }

    // ------------------------------------------------------------ Prayer-times status pill

    /** Top-left pill: green dot "أونلاين" when the mosque page was read fresh, red message when there are no times. */
    private void buildTimesBadge() {
        timesBadge = text(12, false);
        timesBadge.setGravity(Gravity.CENTER);
        timesBadge.setTextColor(0xEEFFFFFF);
        timesBadge.setShadowLayer(0f, 0f, 0f, 0);
        timesBadge.setPadding(dp(10), dp(2), dp(10), dp(3));
        timesBadge.setFocusable(false);
        timesBadge.setClickable(false);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = dp(6);
        shiftLayer.addView(timesBadge, lp);
        updateTimesBadge();
    }

    private void updateTimesBadge() {
        if (timesBadge == null) return;
        boolean have = WakeScheduler.load(prefs) != null;
        boolean fresh = have && !mqFailed && online() && MosqueTimes.fresh(prefs, url);
        boolean mismatch = have && "bad".equals(prefs.getString("mq_match", ""));
        String text;
        int dot, bgc;
        if (!WakeScheduler.mosqueChosen(prefs)) {
            text = "🕌 اختر مسجدك لتظهر أوقات الصلاة ويُرفع الأذان: ⚙ الإعدادات ← المسجد والوقت ← رابط صفحة المسجد";
            dot = 0;
            bgc = 0xE68A5200;
        } else if (!have && !mqFailed) {                    // first start: nothing went wrong, the page is still being read
            text = "⏳ جارٍ قراءة الأوقات…";
            dot = 0xFFF4C95D;
            bgc = 0x59000000;
        } else if (!have) {
            text = "⚠ تعذّر جلب أوقات الصلاة الصحيحة من صفحة المسجد — لن يُرفع الأذان حتى تُقرأ";
            dot = 0;
            bgc = 0xCCB3261E;
        } else if (mismatch) {
            text = "⚠ أوقات التطبيق لا تطابق صفحة المسجد — " + prefs.getString("mq_match_txt", "");
            dot = 0;
            bgc = 0xCCB3261E;
        } else if (fresh) {
            text = "● أونلاين";
            dot = 0xFF34D058;
            bgc = 0x59000000;
        } else {
            text = "⚠ تعذّر جلب الأوقات من صفحة المسجد — الأذان بأوقات المسجد المحفوظة لليوم";
            dot = 0;
            bgc = 0xCCB3261E;
        }
        boolean alert = dot == 0;                   // red: always shown, whatever the setting, until it is fixed
        timesBadgeGreen = !alert;
        SpannableString sp = new SpannableString(text);
        if (dot != 0) sp.setSpan(new ForegroundColorSpan(dot), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        timesBadge.setText(sp);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(bgc);
        timesBadge.setBackground(bg);
        boolean show = alert || prefs.getBoolean("times_badge", true);
        timesBadge.setVisibility(show ? View.VISIBLE : View.GONE);
        ViewGroup.LayoutParams lp = timesBadge.getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams) {            // under the device-name pill when that is shown
            int top = dp(prefs.getBoolean("dev_name", true) ? 30 : 6);
            if (((FrameLayout.LayoutParams) lp).topMargin != top) {
                ((FrameLayout.LayoutParams) lp).topMargin = top;
                timesBadge.setLayoutParams(lp);
            }
        }
        timesBadge.setMaxWidth(dp(alert ? 900 : 280));
        placePills(alert);
        if (alert) timesBadge.setAlpha(1f);
        if (!WakeScheduler.mosqueChosen(prefs) && (portrait() || wideGrid())) {      // in the free place of the mosque's name: large
            timesBadge.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.min(sizeW, sizeH) * (portrait() ? 0.042f : 0.03f));
        }
    }

    /** Wide grid: both on one line over the mosque's name; a red message takes the whole line. */
    private void placePillsWide(boolean alert) {
        WideLayout g = wideGeom();
        timesBadge.setTag(Boolean.TRUE);
        boolean both = prefs.getBoolean("dev_name", true) && timesBadge.getVisibility() == View.VISIBLE && !alert;
        FrameLayout.LayoutParams bl = (FrameLayout.LayoutParams) timesBadge.getLayoutParams();
        bl.gravity = Gravity.TOP | (both ? Gravity.RIGHT : Gravity.CENTER_HORIZONTAL);
        bl.leftMargin = 0;
        bl.rightMargin = both ? g.w - g.midL - g.midW : 0;
        bl.topMargin = g.top;
        timesBadge.setSingleLine(!alert);
        if (alert) timesBadge.setMaxLines(3);
        timesBadge.setMaxWidth(alert ? g.midW : g.midW / 2);
        timesBadge.setLayoutParams(bl);
        FrameLayout.LayoutParams dl = (FrameLayout.LayoutParams) devLabel.getLayoutParams();
        dl.gravity = Gravity.TOP | (both ? Gravity.LEFT : Gravity.CENTER_HORIZONTAL);
        dl.leftMargin = both ? g.midL : 0;
        dl.rightMargin = 0;
        dl.topMargin = g.top;
        devLabel.setMaxWidth(g.midW / 2);
        devLabel.setLayoutParams(dl);
        devLabel.setVisibility(alert || !prefs.getBoolean("dev_name", true) ? View.GONE : View.VISIBLE);
    }

    /** Upright there is no room for two centred lines: name left, "online" right, a red message wraps under them. */
    private void placePills(boolean alert) {
        boolean up = portrait();
        if (!up && wideGrid()) {
            placePillsWide(alert);
            return;
        }
        if (!up && (wasPortrait == null || !(timesBadge.getTag() instanceof Boolean))) return;    // wide from the start
        timesBadge.setTag(Boolean.TRUE);
        FrameLayout.LayoutParams bl = (FrameLayout.LayoutParams) timesBadge.getLayoutParams();
        bl.gravity = Gravity.TOP | (up && !alert ? Gravity.RIGHT : Gravity.CENTER_HORIZONTAL);
        bl.leftMargin = bl.rightMargin = up ? dp(12) : 0;
        final boolean inPlace = up && Look.isNew(prefs);      // the message takes the line of the device name, not the mosque's
        if (up) bl.topMargin = dp(alert && !inPlace ? 32 : inPlace && alert ? 3 : 6);
        timesBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, inPlace && alert ? 9.5f : 12f);
        if (inPlace) devLabel.setVisibility(alert || !prefs.getBoolean("dev_name", true) ? View.GONE : View.VISIBLE);
        timesBadge.setSingleLine(!(up && alert));
        if (up && alert) {
            timesBadge.setMaxLines(4);
            timesBadge.setMaxWidth(sizeW - dp(24));
        }
        if (up && !alert) timesBadge.setMaxWidth(Math.round(sizeW * 0.42f));     // beside the device name, never on it
        timesBadge.setLayoutParams(bl);
        FrameLayout.LayoutParams dl = (FrameLayout.LayoutParams) devLabel.getLayoutParams();
        dl.gravity = Gravity.TOP | (up ? Gravity.LEFT : Gravity.CENTER_HORIZONTAL);
        dl.leftMargin = dl.rightMargin = up ? dp(12) : 0;
        devLabel.setMaxWidth(up ? Math.round(sizeW * 0.48f) : dp(280));
        devLabel.setLayoutParams(dl);
    }

    /** The name the owner gave the device (Fire TV / Android settings), else make + model, e.g. "Amazon AFTMM". */
    static String deviceName(Context c) {
        String n = null;
        try {
            if (Build.VERSION.SDK_INT >= 25)
                n = android.provider.Settings.Global.getString(c.getContentResolver(), android.provider.Settings.Global.DEVICE_NAME);
        } catch (Exception ignored) {
        }
        if (n == null || n.trim().isEmpty()) {
            try {
                n = android.provider.Settings.Secure.getString(c.getContentResolver(), "bluetooth_name");
            } catch (Exception ignored) {
            }
        }
        if (n != null && !n.trim().isEmpty()) return n.trim();
        String make = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
        String model = Build.MODEL == null ? "" : Build.MODEL.trim();
        if (!make.isEmpty()) make = Character.toUpperCase(make.charAt(0)) + make.substring(1);
        if (model.toLowerCase(java.util.Locale.ROOT).startsWith(make.toLowerCase(java.util.Locale.ROOT))) return model;
        return (make + " " + model).trim();
    }

    // ------------------------------------------------------------ Strip/tabs

    private void loadCats() {
        cats.clear();
        try {
            JSONArray a = new JSONArray(prefs.getString("cats", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Cat c = new Cat();
                c.id = o.getString("id");
                c.name = o.getString("name");
                c.icon = o.optString("icon", "📁");
                JSONArray p = o.optJSONArray("pkgs");
                if (p != null) for (int k = 0; k < p.length(); k++) c.pkgs.add(p.getString(k));
                cats.add(c);
            }
        } catch (Exception e) {
            AppLog.error("CATS", "load failed", e);
        }
    }

    private void saveCats() {
        try {
            JSONArray a = new JSONArray();
            for (Cat c : cats) {
                JSONObject o = new JSONObject();
                o.put("id", c.id);
                o.put("name", c.name);
                o.put("icon", c.icon);
                o.put("pkgs", new JSONArray(c.pkgs));
                a.put(o);
            }
            prefs.edit().putString("cats", a.toString()).apply();
        } catch (Exception e) {
            AppLog.error("CATS", "save failed", e);
        }
    }

    private Tab mkTab(String id, String name, String icon, int kind, Cat cat) {
        Tab t = new Tab();
        t.id = id;
        t.name = name;
        t.icon = icon;
        t.kind = kind;
        t.cat = cat;
        return t;
    }

    private void buildTabs() {
        tabs.clear();
        tabs.add(mkTab("fav", "المفضلة", "★", K_FAV, null));
        tabs.add(mkTab("tv", "تطبيقات التلفزيون", "📺", K_TV, null));
        tabs.add(mkTab("mobile", "تطبيقات الجوال", "📱", K_MOBILE, null));
        tabs.add(mkTab("all", "كل التطبيقات", "🗂", K_ALL, null));
        for (Cat c : cats) tabs.add(mkTab(c.id, c.name, c.icon, K_CUSTOM, c));
        tabs.add(mkTab("sys", "الإعدادات", "⚙️", K_SYS, null));
    }

    private int tabIndexById(String id) {
        for (int i = 0; i < tabs.size(); i++) if (tabs.get(i).id.equals(id)) return i;
        return -1;
    }

    private int tabIndexByKind(int kind) {
        for (int i = 0; i < tabs.size(); i++) if (tabs.get(i).kind == kind) return i;
        return 0;
    }

    private ScrollView stripV;

    /** Horizontal strip (scrolls sideways) or wrapped lines (scrolls up/down, one line after the other). */
    private void attachGrid(boolean wrap) {
        ViewGroup cur = (ViewGroup) grid.getParent();
        if (wrap) {
            if (stripV != null && cur == stripV) return;
            if (cur != null) cur.removeView(grid);
            rowScroll.removeAllViews();
            if (stripV == null) {
                stripV = new ScrollView(this);
                stripV.setVerticalScrollBarEnabled(false);
                stripV.setClipChildren(false);
            }
            stripV.removeAllViews();
            stripV.addView(grid, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            rowScroll.setFillViewport(true);
            rowScroll.addView(stripV, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            if (cur == rowScroll) return;
            if (cur != null) cur.removeView(grid);
            rowScroll.removeAllViews();
            rowScroll.setFillViewport(false);
            rowScroll.addView(grid, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    private void showTab(int tabIdx, int focusIndex) {
        if (tilePx <= 0) return;
        if (tabIdx < 0 || tabIdx >= tabs.size()) tabIdx = tabIndexByKind(K_ALL);
        currentTab = tabIdx;
        Tab tab = tabs.get(tabIdx);
        prefs.edit().putString("tab_id", tab.id).apply();
        badgeIcon.setText(tab.icon);

        for (int i = 0; i < railItems.size(); i++) {
            boolean sel = i == tabIdx;
            railItems.get(i).setTextColor(sel ? 0xFFF4C95D : Color.WHITE);
            railItems.get(i).setTypeface(tf(sel));
        }

        grid.removeAllViews();
        tiles.clear();
        rowScroll.scrollTo(0, 0);
        nameLabel.setText("");
        final boolean wrapMode = prefs.getInt("strip_mode", 0) == 1;
        attachGrid(wrapMode);
        int total = tab.kind == K_SYS ? SHORTCUTS.length : listFor(tab).size();
        int availW = Math.max(dp(200), rowScroll.getWidth() > 0 ? rowScroll.getWidth()
                : Math.round(sizeW * Math.max(30, Math.min(100, prefs.getInt("strip_wp", 100))) / 100f) - dp(70));
        int perLine = Math.max(1, availW / (tileW() + tileGap()));
        final int lineCount = wrapMode ? Math.max(1, (total + perLine - 1) / perLine) : rows;

        List<LinearLayout> lines = new ArrayList<>();
        for (int r = 0; r < lineCount; r++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setClipChildren(false);
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                    wrapMode ? ViewGroup.LayoutParams.MATCH_PARENT : ViewGroup.LayoutParams.WRAP_CONTENT, tilePx);
            if (r < rows - 1 || wrapMode) glp.bottomMargin = tileGap();
            grid.addView(line, glp);
            lines.add(line);
        }

        int n = 0;
        if (tab.kind == K_SYS) {
            for (Shortcut s : SHORTCUTS) {
                View v = buildShortcutTile(s, s.actions[0].equals("#settings") && pendingInfo != null);
                lines.get(wrapMode ? n / perLine : n % rows).addView(v);
                tiles.add(v);
                n++;
            }
        } else {
            List<AppEntry> list = listFor(tab);
            for (AppEntry a : list) {
                View v = buildTile(a, tab.kind != K_FAV && favs.contains(a.pkg));
                lines.get(wrapMode ? n / perLine : n % rows).addView(v);
                tiles.add(v);
                n++;
            }
            if (list.isEmpty()) {
                TextView hint = text(15, false);
                hint.setTextDirection(View.TEXT_DIRECTION_RTL);
                hint.setPadding(dp(14), 0, dp(14), 0);
                hint.setGravity(Gravity.CENTER_VERTICAL);
                hint.setText(tab.kind == K_FAV
                        ? "لا توجد مفضلة بعد. اضغط مطولاً على OK فوق أي تطبيق واختر «إضافة إلى المفضلة» ★"
                        : tab.kind == K_CUSTOM
                        ? "التصنيف فارغ. اضغط مطولاً على OK فوق أي تطبيق واختر «التصنيفات»، أو من ⚙ ← الشريط والتصنيفات"
                        : "لا توجد تطبيقات هنا");
                lines.get(0).addView(hint);
            }
        }

        applySounds(grid);
        applyFont(grid);
        if (focusIndex >= 0 && !tiles.isEmpty()) {
            tiles.get(Math.min(focusIndex, tiles.size() - 1)).requestFocus();
        }
    }

    private List<AppEntry> listFor(Tab tab) {
        List<AppEntry> out = new ArrayList<>();
        if (tab.kind == K_FAV) {
            for (String p : favs) {
                AppEntry a = byPkg.get(p);
                if (a != null && !hidden.contains(p)) out.add(a);
            }
            return out;
        }
        if (tab.kind == K_CUSTOM) {
            for (String p : tab.cat.pkgs) {
                AppEntry a = byPkg.get(p);
                if (a != null && !hidden.contains(p)) out.add(a);
            }
            return out;
        }
        for (AppEntry a : entries) {
            if (hidden.contains(a.pkg)) continue;
            if (tab.kind == K_ALL || (tab.kind == K_TV && a.tv) || (tab.kind == K_MOBILE && !a.tv)) {
                out.add(a);
            }
        }
        return out;
    }

    private Tab tab() {
        return tabs.get(Math.max(0, Math.min(tabs.size() - 1, currentTab)));
    }

    private int indexOfPkg(List<AppEntry> list, String pkg) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).pkg.equals(pkg)) return i;
        return -1;
    }

    private void applyTileFocus(View v, boolean has) {
        float s = has ? prefs.getInt("zoom", 114) / 100f : 1f;
        v.animate().cancel();
        v.animate().scaleX(s).scaleY(s).translationY(has ? -dp(5) : 0f)
                .setDuration(has ? ms(260) : ms(200))
                .setInterpolator(has ? new android.view.animation.OvershootInterpolator(1.4f)
                        : new DecelerateInterpolator(1.5f)).start();
        v.setTranslationZ(has ? dp(8) : 0f);
        if (has && rowScroll != null) {                      // glide the strip so the focused tile is centred
            View line = (View) v.getParent();
            int target = line.getLeft() + v.getLeft() + v.getWidth() / 2 - rowScroll.getWidth() / 2;
            smoothScrollTo(Math.max(0, target));
        }
    }

    private android.animation.ValueAnimator scrollAnim;

    private void smoothScrollTo(int x) {
        if (scrollAnim != null) scrollAnim.cancel();
        int from = rowScroll.getScrollX();
        if (from == x) return;
        scrollAnim = android.animation.ValueAnimator.ofInt(from, x);
        scrollAnim.setDuration(ms(300));
        scrollAnim.setInterpolator(new DecelerateInterpolator(1.8f));
        scrollAnim.addUpdateListener(an -> rowScroll.scrollTo((Integer) an.getAnimatedValue(), 0));
        scrollAnim.start();
    }

    private View buildTile(final AppEntry a, boolean showStar) {
        FrameLayout f = new FrameLayout(this);
        f.setFocusable(true);
        f.setClickable(true);
        f.setLongClickable(true);
        boolean moving = moveMode && a.pkg.equals(movePkg);
        f.setBackground(moving ? moveBackground() : focusBackground());

        ImageView iv = new ImageView(this);
        boolean ban = rectIcons() && a.banner != null;
        iv.setImageDrawable(ban ? a.banner : a.icon);
        iv.setScaleType(ban ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        styleIcon(iv, ban);
        f.addView(iv, new FrameLayout.LayoutParams(rectIcons() ? Math.round(iconPx * 1.6f) : iconPx, iconPx,
                Gravity.CENTER));

        if (showStar) {
            TextView star = text(12, false);
            star.setText("★");
            star.setTextColor(0xFFFFD54F);
            f.addView(star, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.RIGHT));
        }

        f.setOnClickListener(v -> {
            clickSound();
            launch(a);
        });
        f.setOnLongClickListener(v -> {
            showAppMenu(a);
            return true;
        });
        f.setOnFocusChangeListener((v, hasFocus) -> {
            applyTileFocus(v, hasFocus);
            if (hasFocus) {
                nameLabel.setText(moveMode ? MOVE_HINT : a.label);
                tick();
            }
        });
        f.setLayoutParams(tileLp());
        return f;
    }

    static final String[] ICON_STYLES = {"الأصلية كما هي", "مربع بزوايا مدورة", "دائرة", "مجسّمة (ظل وتدرج)",
            "مسطحة (لون واحد)", "زجاجية شفافة", "تملأ الإطار (مدورة)", "تملأ الإطار (دائرة)", "مربع حاد",
            "▭ مستطيلة (بانر التطبيق إن وُجد)", "▭ مستطيلة مجسّمة"};

    private boolean rectIcons() {
        return prefs.getInt("icon_style", 0) >= 9 && !portrait();     // phone apps have no banners: square tiles
    }

    private int tileGap() {
        return dp(prefs.getInt("tile_gap", 5));
    }

    private LinearLayout.LayoutParams tileLp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(tileW(), tilePx);
        p.setMargins(tileGap() / 2, 0, tileGap() - tileGap() / 2, 0);
        return p;
    }

    private int tileW() {
        return rectIcons() ? Math.round(tilePx * 1.6f) : tilePx;
    }

    /** Draws the app icon on a plate whose shape/finish follows the "icon style" setting. */
    private void styleIcon(ImageView iv, boolean hasBanner) {
        int stp = prefs.getInt("icon_style", 0);
        if (stp >= 9 && !rectIcons()) stp = stp == 9 ? 1 : 3;
        final int st = stp;
        if (st == 0) return;
        final boolean circle = st == 2 || st == 7;
        final float r = circle ? iconPx / 2f : st == 8 ? dp(2) : iconPx * (st >= 9 ? 0.16f : 0.22f);
        int pad = (st == 6 || st == 7 || (st == 9 && hasBanner)) ? 0
                : Math.round(iconPx * (circle ? 0.10f : st >= 9 ? 0.08f : 0.06f));
        iv.setPadding(pad, pad, pad, pad);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(r);
        int[] pc = paletteColors();
        if (st == 3 || st == 10) {
            g.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
            g.setColors(new int[]{0xFF3A4A44, 0xFF121C18});
            g.setStroke(Math.max(1, dp(1)), withAlpha(acc(), 0x99));
            iv.setElevation(dp(6));
        } else if (st == 4 || st == 8 || st == 9) {
            g.setColor(0xFF22302A);
        } else if (st == 5) {
            g.setColor(0x33FFFFFF);
            g.setStroke(Math.max(1, dp(1)), 0x88FFFFFF);
        } else if (st == 1 || st == 2) {
            g.setColor(0x55000000);
        } else {
            g.setColor(Color.TRANSPARENT);
        }
        iv.setBackground(g);
        final float rr = r;
        iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), rr);
            }
        });
        iv.setClipToOutline(true);
    }

    private View buildShortcutTile(final Shortcut s, boolean dot) {
        FrameLayout f = new FrameLayout(this);
        f.setFocusable(true);
        f.setClickable(true);
        f.setBackground(focusBackground());

        TextView ic = text(Math.max(18, Math.round(tilePx / (float) dp(1) * 0.42f)), false);
        ic.setText(s.icon);
        ic.setGravity(Gravity.CENTER);
        f.addView(ic, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (dot) {          // an update is waiting
            TextView d = text(12, true);
            d.setText("⬆");
            d.setTextColor(0xFF7CFF9B);
            f.addView(d, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.RIGHT));
        }

        f.setOnClickListener(v -> {
            clickSound();
            runShortcut(s);
        });
        f.setOnFocusChangeListener((v, hasFocus) -> {
            applyTileFocus(v, hasFocus);
            if (hasFocus) {
                nameLabel.setText(s.label);
                tick();
            }
        });
        f.setLayoutParams(tileLp());
        return f;
    }

    private Drawable focusBackground() {
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(0x33FFFFFF);
        focused.setStroke(dp(2), 0xFFF4C95D);
        focused.setCornerRadius(dp(12));

        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, focused);
        if (prefs.getBoolean("tile_plate", true)) {
            GradientDrawable plate = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x2EFFFFFF, 0x0DFFFFFF});
            plate.setCornerRadius(dp(12));
            plate.setStroke(Math.max(1, dp(1)), 0x22FFFFFF);
            sl.addState(new int[]{}, plate);
        } else {
            sl.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
        }
        return sl;
    }

    private Drawable moveBackground() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(0x55FFD54F);
        d.setStroke(dp(3), 0xFFFFD54F);
        d.setCornerRadius(dp(12));
        return d;
    }

    /** Is the focused tile the first (left) or last (right) one in its row? */
    private boolean atEdge(boolean left) {
        View f = root.findFocus();
        if (tiles.isEmpty() || f == null || !(f.getParent() instanceof LinearLayout)) return true;
        LinearLayout line = (LinearLayout) f.getParent();
        int i = line.indexOfChild(f);
        return left ? i <= 0 : i >= line.getChildCount() - 1;
    }

    private void focusFirst() {
        if (!tiles.isEmpty()) tiles.get(0).requestFocus();
    }

    // --------------------------------------------------------------- Sounds

    private void tick() {
        if (audio != null && stage == 0 && prefs.getBoolean("sounds", true)) {
            audio.playSoundEffect(AudioManager.FX_FOCUS_NAVIGATION_RIGHT, 0.5f);
        }
    }

    private void clickSound() {
        if (audio != null && stage == 0 && prefs.getBoolean("sounds", true)) {
            audio.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.7f);
        }
    }

    // -------------------------------------------------------------- Actions

    private void launch(AppEntry a) {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.setClassName(a.pkg, a.cls);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(i);
        } catch (Exception e) {
            AppLog.error("LAUNCH", a.pkg, e);
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    /** Our own dialog: no AlertDialog internals, so width, padding and alignment are fully ours. */
    private class Dlg extends Dialog {
        ListView listView;
        View focusFirst;
        Runnable backAction;
        int dock = -1;                                  // -1 floating, else DOCK_RIGHT / DOCK_LEFT / DOCK_BOTTOM
        int dockSize;                                   // panel width (side) or height (bottom), px
        View panel;                                     // docked: its content, re-sized when the phone is turned

        @Override public void onBackPressed() {
            dismiss();                                  // Back = one step back (the "رجوع" button), not out of the menus
            if (backAction != null) backAction.run();
        }

        Dlg() {
            super(MainActivity.this, R.style.LauncherDialog);
        }

        ListView getListView() { return listView; }

        @Override public boolean dispatchKeyEvent(KeyEvent e) {
            lastInput = dlgInputAt = SystemClock.elapsedRealtime();
            return super.dispatchKeyEvent(e);
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            lastInput = dlgInputAt = SystemClock.elapsedRealtime();
            return super.dispatchTouchEvent(e);
        }

        @Override protected void onStart() {
            super.onStart();
            openDialogs++;
            if (dock >= 0) {
                dockedOpen++;
                handler.removeCallbacks(undockTask);
                dockMain(dock, dockSize);
            }
        }

        @Override protected void onStop() {
            super.onStop();
            openDialogs = Math.max(0, openDialogs - 1);
            lastInput = SystemClock.elapsedRealtime();
            if (dock >= 0) {
                dockedOpen = Math.max(0, dockedOpen - 1);
                handler.removeCallbacks(undockTask);
                handler.postDelayed(undockTask, 250L);  // the next menu usually opens within this: no bounce
            }
        }
    }

    // ---- settings side panel: the menu sits beside the screen, which shrinks so every change is seen live

    private static final int DOCK_RIGHT = 0, DOCK_LEFT = 1, DOCK_BOTTOM = 2;
    private int dockedOpen = 0;
    private long dlgInputAt;
    private final Runnable undockTask = () -> {
        if (dockedOpen == 0) dockMain(-1, 0);
    };

    /** Where menus go: -1 = floating window (the old style), else a docked side panel. */
    private int dockSide() {
        int m = prefs.getInt("ui_panel", 0);           // 0 side panel right, 1 side panel left, 2 floating
        if (m >= 2 || root == null || root.getWidth() <= 0) return -1;
        if (root.getHeight() > root.getWidth()) return DOCK_BOTTOM;   // phone held upright
        return m == 1 ? DOCK_LEFT : DOCK_RIGHT;
    }

    private int dockSizeFor(int side) {
        int w = root.getWidth(), h = root.getHeight();
        if (side == DOCK_BOTTOM) return Math.round(h * 0.56f);
        return Math.max(Math.min(dp(340), Math.round(w * 0.5f)), Math.min(Math.round(w * 0.34f), Math.round(w * 0.48f)));
    }

    /** Shrinks the whole screen into the space beside the panel (side < 0 = full size again). */
    private void dockMain(int side, int size) {
        if (root == null) return;
        int w = root.getWidth(), h = root.getHeight();
        if (w <= 0 || h <= 0) return;
        float s = 1f;
        if (side == DOCK_BOTTOM) {
            s = Math.max(0.2f, (h - size) / (float) h);
            root.setPivotX(w / 2f);
            root.setPivotY(0f);
        } else if (side >= 0) {
            s = Math.max(0.2f, (w - size) / (float) w);
            root.setPivotX(side == DOCK_RIGHT ? 0f : w);
            root.setPivotY(h / 2f);
        }
        getWindow().getDecorView().setBackgroundColor(Color.BLACK);
        root.animate().cancel();
        if (Math.abs(root.getScaleX() - s) < 0.001f) return;
        root.animate().scaleX(s).scaleY(s).setDuration(prefs.getInt("anim_pct", 100) * 220L / 100L)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    /** Puts a docked menu at its edge for the screen as it is now (also after the phone was turned). */
    private void placeDocked(Dlg d) {
        d.dock = Math.max(0, dockSide());
        d.dockSize = dockSizeFor(d.dock);
        int pw = d.dock == DOCK_BOTTOM ? ViewGroup.LayoutParams.MATCH_PARENT : d.dockSize;
        int ph = d.dock == DOCK_BOTTOM ? d.dockSize : ViewGroup.LayoutParams.MATCH_PARENT;
        ViewGroup.LayoutParams cl = d.panel.getLayoutParams();
        if (cl != null) {
            cl.width = pw;
            cl.height = ph;
            d.panel.setLayoutParams(cl);
        }
        Window w = d.getWindow();
        if (w == null) return;
        w.setLayout(pw, ph);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.gravity = d.dock == DOCK_BOTTOM ? Gravity.BOTTOM | Gravity.FILL_HORIZONTAL
                : (d.dock == DOCK_RIGHT ? Gravity.RIGHT : Gravity.LEFT) | Gravity.FILL_VERTICAL;
        lp.x = 0;
        lp.y = 0;
        lp.windowAnimations = 0;
        w.setAttributes(lp);
    }

    private int openDialogs = 0;

    /** Caps its height so long lists/messages scroll instead of leaving the screen. */
    private class CapFrame extends FrameLayout {
        final int maxH;

        CapFrame(int maxH) {
            super(MainActivity.this);
            this.maxH = maxH;
        }

        @Override protected void onMeasure(int w, int h) {
            if (maxH <= 0) super.onMeasure(w, h);       // docked panel: the panel height decides
            else super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST));
        }
    }

    private class DlgBuilder {
        final String title;
        CharSequence msg;
        View view;
        BaseAdapter adapter;
        DialogInterface.OnClickListener itemL;
        final String[] btnText = new String[3];
        final DialogInterface.OnClickListener[] btnL = new DialogInterface.OnClickListener[3];
        boolean multi;
        boolean[] checked;
        DialogInterface.OnMultiChoiceClickListener multiL;
        String[] multiNames;

        boolean centerTitle;

        DlgBuilder(String t) { title = t; }

        DlgBuilder centered() { centerTitle = true; return this; }

        DlgBuilder setMessage(CharSequence m) { msg = m; return this; }

        DlgBuilder setView(View v) { view = v; return this; }

        DlgBuilder setAdapter(BaseAdapter a, DialogInterface.OnClickListener l) {
            adapter = a;
            itemL = l;
            return this;
        }

        DlgBuilder setItems(String[] items, DialogInterface.OnClickListener l) {
            return setAdapter(new MenuAdapter(items, -1), l);
        }

        DlgBuilder setMultiChoiceItems(String[] names, boolean[] on,
                                       DialogInterface.OnMultiChoiceClickListener l) {
            multi = true;
            multiNames = names;
            checked = on;
            multiL = l;
            return this;
        }

        DlgBuilder setPositiveButton(CharSequence t, DialogInterface.OnClickListener l) {
            btnText[2] = t.toString();
            btnL[2] = l;
            return this;
        }

        DlgBuilder setNegativeButton(CharSequence t, DialogInterface.OnClickListener l) {
            btnText[0] = t.toString();
            btnL[0] = l;
            return this;
        }

        DlgBuilder setNeutralButton(CharSequence t, DialogInterface.OnClickListener l) {
            btnText[1] = t.toString();
            btnL[1] = l;
            return this;
        }

        Dlg show() {
            Dlg d = create();
            d.show();
            return d;
        }

        Dlg create() {
            final Dlg d = new Dlg();
            d.backAction = () -> {
                if (btnL[0] != null) {
                    btnL[0].onClick(d, DialogInterface.BUTTON_NEGATIVE);
                    handler.post(() -> {
                        if (topDlg == null && pendingReturn != null) returnPending();
                    });
                } else returnPending();
            };
            topDlg = d;
            d.setOnDismissListener(x -> {
                if (topDlg == d) topDlg = null;
            });
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            final android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            final int dock = dockSide();
            d.dock = dock;
            d.dockSize = dock >= 0 ? dockSizeFor(dock) : 0;
            int pct = Math.max(30, Math.min(100, prefs.getInt("ui_alpha", 92)));
            if (dock >= 0) pct = Math.max(pct, 94);          // nothing behind the panel to see through to
            LinearLayout root = new LinearLayout(MainActivity.this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(argb(pct * 255 / 100, 0x0B, 0x1E, 0x17));
            if (dock < 0) bg.setCornerRadius(dp(22));
            else {
                float r = dp(22);
                bg.setCornerRadii(dock == DOCK_RIGHT ? new float[]{r, r, 0, 0, 0, 0, r, r}
                        : dock == DOCK_LEFT ? new float[]{0, 0, r, r, r, r, 0, 0}
                        : new float[]{r, r, r, r, 0, 0, 0, 0});
            }
            bg.setStroke(dp(1), withAlpha(acc(), Math.min(255, pct * 255 / 100)));
            root.setBackground(bg);
            root.setPadding(dp(10), dp(6), dp(10), dp(14));
            root.setClipChildren(false);
            root.setClipToPadding(false);

            TextView tt = new TextView(MainActivity.this);
            tt.setText(title);
            tt.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(21));
            tt.setTypeface(tf(true));
            tt.setTextColor(acc());
            tt.setTextDirection(View.TEXT_DIRECTION_RTL);
            tt.setGravity((centerTitle ? Gravity.CENTER_HORIZONTAL : Gravity.RIGHT) | Gravity.CENTER_VERTICAL);
            tt.setPadding(dp(16), dp(14), dp(16), dp(10));
            root.addView(tt, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            int maxH = dock >= 0 ? 0 : Math.max(dp(160), Math.round(dm.heightPixels * 0.92f) - dp(150));
            CapFrame body = new CapFrame(maxH);
            if (adapter != null || multi) {
                final BaseAdapter ad;
                if (multi) {
                    ad = new BaseAdapter() {
                        @Override public int getCount() { return multiNames.length; }
                        @Override public Object getItem(int i) { return multiNames[i]; }
                        @Override public long getItemId(int i) { return i; }
                        @Override public View getView(int p, View cv, ViewGroup par) {
                            TextView t = cv instanceof TextView ? (TextView) cv : newMenuRow();
                            t.setText(rowText((checked[p] ? "☑  " : "☐  ") + multiNames[p]));
                            return t;
                        }
                    };
                } else {
                    ad = adapter;
                }
                final ListView lv = new ListView(MainActivity.this);
                lv.setAdapter(ad);
                lv.setSelector(new ColorDrawable(Color.TRANSPARENT));
                lv.setDivider(new ColorDrawable(Color.TRANSPARENT));
                lv.setDividerHeight(dp(3));
                lv.setPadding(dp(4), dp(4), dp(4), dp(4));
                lv.setClipToPadding(false);
                lv.setVerticalScrollBarEnabled(false);
                lv.setOnItemClickListener((p, v, pos, id) -> {
                    if (multi) {
                        checked[pos] = !checked[pos];
                        ((BaseAdapter) lv.getAdapter()).notifyDataSetChanged();
                        if (multiL != null) multiL.onClick(d, pos, checked[pos]);
                    } else {
                        d.dismiss();
                        if (itemL != null) itemL.onClick(d, pos);
                    }
                });
                d.listView = lv;
                body.addView(lv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            } else if (view != null) {
                View vv = view;
                if (!(vv instanceof ScrollView) && !(vv instanceof android.widget.AbsListView)) {
                    ScrollView vs = new ScrollView(MainActivity.this);      // small phone screens: content scrolls, never clips
                    vs.setVerticalScrollBarEnabled(false);
                    vs.setFillViewport(false);
                    vs.addView(vv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
                    vv = vs;
                }
                body.addView(vv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, dock >= 0 ? Gravity.CENTER_VERTICAL : Gravity.TOP));
            } else if (msg != null) {
                ScrollView sv = new ScrollView(MainActivity.this);
                sv.setFocusable(true);
                TextView mt = new TextView(MainActivity.this);
                mt.setText(msg);
                mt.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(16));
                mt.setTextColor(Color.WHITE);
                mt.setLineSpacing(0f, 1.15f);
                mt.setTextDirection(View.TEXT_DIRECTION_RTL);
                mt.setGravity(Gravity.RIGHT);
                mt.setPadding(dp(16), dp(4), dp(16), dp(8));
                sv.addView(mt, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                body.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            root.addView(body, dock >= 0 ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                    : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            row.setGravity(Gravity.CENTER);
            boolean any = false;
            View firstBtn = null;
            for (int i = 0; i < 3; i++) {                  // left to right: cancel, neutral, OK
                if (btnText[i] == null) continue;
                any = true;
                final int which = i;
                TextView bt = new TextView(MainActivity.this);
                bt.setText(btnText[i]);
                bt.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(16));
                bt.setTypeface(tf(true));
                bt.setTextColor(i == 2 ? acc() : Color.WHITE);
                bt.setGravity(Gravity.CENTER);
                bt.setSingleLine(false);
                bt.setMinHeight(dp(46));
                bt.setPadding(dp(10), dp(6), dp(10), dp(6));
                bt.setFocusable(true);
                bt.setClickable(true);
                GradientDrawable on = new GradientDrawable();
                on.setColor(withAlpha(acc(), 0x33));
                on.setStroke(dp(2), acc());
                on.setCornerRadius(dp(12));
                GradientDrawable off = new GradientDrawable();
                off.setColor(0x22FFFFFF);
                off.setCornerRadius(dp(12));
                StateListDrawable sl = new StateListDrawable();
                sl.addState(new int[]{android.R.attr.state_focused}, on);
                sl.addState(new int[]{android.R.attr.state_pressed}, on);
                sl.addState(new int[]{}, off);
                bt.setBackground(sl);
                bt.setOnClickListener(v -> {
                    d.dismiss();
                    if (btnL[which] != null) btnL[which].onClick(d, which == 2 ? DialogInterface.BUTTON_POSITIVE
                            : which == 1 ? DialogInterface.BUTTON_NEUTRAL : DialogInterface.BUTTON_NEGATIVE);
                    else returnPending();
                    if (btnL[which] != null) handler.post(() -> {
                        if (topDlg == null && pendingReturn != null) returnPending();   // button that opened nothing: step back
                    });
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(5), dp(8), dp(5), dp(4));
                row.addView(bt, lp);
                if (i == 2 || firstBtn == null) firstBtn = bt;
            }
            if (!any) {                                    // plain close button
                TextView bt = new TextView(MainActivity.this);
                bt.setText("إغلاق");
                bt.setTextColor(Color.WHITE);
                bt.setGravity(Gravity.CENTER);
                bt.setMinHeight(dp(46));
                bt.setFocusable(true);
                bt.setOnClickListener(v -> {
                    d.dismiss();
                    returnPending();
                });
                row.addView(bt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                firstBtn = bt;
            }
            d.focusFirst = firstBtn;
            root.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            int maxW = portrait() ? dm.widthPixels - dp(24)
                    : Math.min(dm.widthPixels - dp(40), Math.round(dm.widthPixels * 0.80f));
            int width = Math.min(maxW, Math.max(dp(380), Math.round(dm.widthPixels * 0.40f)));
            android.graphics.Paint mp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            mp.setTypeface(tf(true));
            mp.setTextSize(fs(21));
            int need = Math.round(mp.measureText(title)) + dp(60);
            if (adapter instanceof MenuAdapter) {
                mp.setTextSize(fs(17));
                for (String lb : ((MenuAdapter) adapter).labels) {
                    for (String part : rowText(lb).toString().split("\n")) {
                        need = Math.max(need, Math.round(mp.measureText(part)) + dp(18 * 2 + 8 * 2 + 20 + 12));
                    }
                }
            } else if (multi) {
                mp.setTextSize(fs(17));
                for (String lb : multiNames) {
                    need = Math.max(need, Math.round(mp.measureText(lb)) + dp(100));
                }
            }
            width = Math.min(maxW, Math.max(width, need));
            if (dock >= 0) {
                d.panel = root;
                d.setContentView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
                final Window w = d.getWindow();
                if (w != null) {
                    w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                    w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                    w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_FULLSCREEN);
                    w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                }
                placeDocked(d);
                if (w != null) w.getDecorView().setPadding(0, 0, 0, 0);
                return finishCreate(d, w);
            }
            d.setContentView(root, new ViewGroup.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT));
            final Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                if (pct < 90) w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                else w.setDimAmount(0.45f);
                w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
                WindowManager.LayoutParams lp = w.getAttributes();
                int side = prefs.getInt("ui_side", 0);       // 0 left, 1 centre, 2 right
                lp.gravity = (side == 0 ? Gravity.LEFT : side == 2 ? Gravity.RIGHT
                        : Gravity.CENTER_HORIZONTAL) | Gravity.CENTER_VERTICAL;
                lp.x = side == 1 ? 0 : dp(portrait() ? 12 : 28);
                lp.y = 0;
                w.setAttributes(lp);
            }
            return finishCreate(d, w);
        }

        private Dlg finishCreate(final Dlg d, final Window w) {
            d.setOnShowListener(x -> {
                if (w != null) { applySounds(w.getDecorView()); applyFont(w.getDecorView()); }
                if (d.listView != null) d.listView.requestFocus();
                else if (d.focusFirst != null) d.focusFirst.requestFocus();
            });
            return d;
        }
    }

    private DlgBuilder dialog(String title) {
        return new DlgBuilder(title);
    }

    /** Recursively applies the "sounds" setting (the framework plays focus sounds from the decor). */
    private void applySounds(View v) {
        boolean on = prefs.getBoolean("sounds", true);
        v.setSoundEffectsEnabled(on);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) applySounds(g.getChildAt(i));
        }
    }

    private class MenuAdapter extends BaseAdapter {
        final String[] labels;
        int sel;

        MenuAdapter(String[] l, int s) {
            labels = l;
            sel = s;
        }

        @Override public int getCount() { return labels.length; }

        @Override public Object getItem(int i) { return labels[i]; }

        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int pos, View cv, ViewGroup parent) {
            TextView t = cv instanceof TextView ? (TextView) cv : newMenuRow();
            t.setText(rowText(labels[pos]));
            t.setTypeface(tf(false));
            return t;
        }
    }

    /** "Name:  value" rows show as two lines: the name, and under it the current value, smaller and quieter. */
    private CharSequence rowText(String s) {
        int i = s == null ? -1 : s.lastIndexOf(":  ");
        if (i <= 0 || s.substring(i + 3).trim().isEmpty()) return s;
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder(s.substring(0, i).trim());
        b.append('\n');
        int st = b.length();
        b.append(s.substring(i + 3).trim());
        b.setSpan(new android.text.style.RelativeSizeSpan(0.82f), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new ForegroundColorSpan(0xFFA8C4B8), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return b;
    }

    private TextView newMenuRow() {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(17));
        t.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_selected}, {}},
                new int[]{acc(), 0xFFFFFFFF}));
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        t.setPadding(dp(18), dp(11), dp(18), dp(11));
        t.setMinHeight(dp(50));
        GradientDrawable on = new GradientDrawable();
        on.setColor(withAlpha(acc(), 0x33));
        on.setStroke(dp(2), acc());
        on.setCornerRadius(dp(12));
        StateListDrawable sl = new StateListDrawable();
        sl.setEnterFadeDuration(150);
        sl.setExitFadeDuration(220);
        sl.addState(new int[]{android.R.attr.state_selected}, on);
        sl.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
        t.setBackground(sl);
        t.setSoundEffectsEnabled(prefs.getBoolean("sounds", true));
        return t;
    }

    /** Menu/choice list that remembers the last highlighted row and shows it clearly. */
    private Runnable pendingReturn;
    private long pendingAt;
    private Dlg topDlg;

    /** Where "Back / Cancel / Close" of a dialog opened from a menu goes: back to that menu, one step. */
    private void returnPending() {
        Runnable r = pendingReturn;
        pendingReturn = null;
        if (r != null && android.os.SystemClock.elapsedRealtime() - pendingAt < 180_000L) r.run();
    }

    private void listDialog(final String title, final String[] labels, int initial,
                            final Pick pick, final Runnable back) {
        final MenuAdapter ad = new MenuAdapter(labels, initial);
        DlgBuilder b = dialog(title).setAdapter(ad, (d, which) -> {
            lastPos.put(title, which);
            final int w = which;
            pendingReturn = () -> listDialog(title, labels, w, pick, back);
            pendingAt = android.os.SystemClock.elapsedRealtime();
            pick.on(which);
        });
        if (back != null) b.setNegativeButton("رجوع", (d, w) -> {
            pendingReturn = null;
            back.run();
        });
        else b.setNegativeButton("إغلاق", (d, w) -> pendingReturn = null);
        final Dlg d = b.create();
        d.show();
        final ListView lv = d.getListView();
        lv.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                lastPos.put(title, pos);   // no adapter refresh here: it re-laid the list and ate a DOWN press
            }

            @Override public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        final int start = Math.max(0, Math.min(labels.length - 1, initial));
        lv.requestFocus();
        lv.post(() -> lv.setSelection(start));
    }

    /** Shows a menu again after a delay (test results) without stacking it on a copy that is still open. */
    private void reopenMenu(Runnable show) {
        Dlg d = topDlg;
        if (d != null && d.isShowing()) d.dismiss();
        pendingReturn = null;
        show.run();
    }

    private void menu(String title, List<String> labels, final List<Runnable> acts,
                      final Runnable back) {
        Integer lp = lastPos.get(title);
        listDialog(title, labels.toArray(new String[0]), lp == null ? 0 : lp,
                i -> acts.get(i).run(), back);
    }

    /** Single-choice list; the current value is marked with a check. */
    private void choice(String title, String[] labels, int selected, final Pick p,
                        final Runnable back) {
        String[] l = new String[labels.length];
        for (int i = 0; i < l.length; i++) l[i] = (i == selected ? "✓  " : "") + labels[i];
        Integer lp = lastPos.get(title);
        listDialog(title, l, selected >= 0 ? selected : (lp == null ? 0 : lp), p, back);
    }

    /** Smooth numeric stepper: arrows change by 1 (hold to speed up), changes preview live. */
    private String tvVolLabel(String key, String zero) {
        int v = prefs.getInt(key, 0);
        return v > 0 ? String.valueOf(v) : zero;
    }

    /**
     * Reads the TV's real volume (Samsung TV over the network, or this device's own volume steps) and lets the user
     * pick a number on that scale, like the Tizen app. 0 = leave the TV as it is.
     */
    private void tvVolumeDialog(final String title, final String key, final String zero, final Runnable back) {
        toast("جاري قراءة صوت التلفاز…");
        TvVolume.bg(() -> {
            final TvVolume.Level lv = TvVolume.read(this);
            final String why = lv == null ? TvVolume.whyNot(this) : null;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (lv == null) {
                    dialog("صوت التلفاز").setMessage("تعذّرت قراءة رقم صوت التلفاز الآن:\n" + why
                            + "\n\nيبقى صوت الأذان بالنسبة المئوية.")
                            .setPositiveButton("حسناً", (d, w) -> back.run()).show();
                    return;
                }
                AppLog.info("TVVOL", "read " + lv.cur + " of " + lv.max + " (" + lv.src + ")");
                numberDialog(title + " — الآن " + lv.cur + " من " + lv.max + " • " + lv.srcName(), key, 0, 0, lv.max,
                        "", zero, null, back, back);
            });
        });
    }

    private void numberDialog(String title, final String key, final int def, final int min,
                              final int max, final String unit, final String zero,
                              final Runnable live, final Runnable done, final Runnable back) {
        final int orig = prefs.getInt(key, def);
        final int[] val = {Math.max(min, Math.min(max, orig))};
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(20), dp(10), dp(20), dp(6));
        final TextView tv = text(44, true);
        tv.setTextColor(acc());
        tv.setGravity(Gravity.CENTER);
        TextView hint = text(13, false);
        hint.setTextDirection(View.TEXT_DIRECTION_RTL);
        hint.setSingleLine(false);
        hint.setGravity(Gravity.CENTER);
        hint.setText("▲ ▶ زيادة  •  ▼ ◀ نقصان  •  الضغط المطوّل يسرّع  •  OK حفظ");
        final Runnable refresh = () -> {
            tv.setText(val[0] == 0 && zero != null ? zero : val[0] + unit);
            prefs.edit().putInt(key, val[0]).apply();
            if (live != null) live.run();
        };
        refresh.run();
        box.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(hint, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setGravity(Gravity.CENTER);
        btns.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        int[] deltas = {-10, -1, 1, 10};
        for (final int dl : deltas) {
            TextView b = text(16, true);
            b.setText(dl > 0 ? "+" + dl : String.valueOf(dl));
            b.setGravity(Gravity.CENTER);
            GradientDrawable bb = new GradientDrawable();
            bb.setColor(0x26FFFFFF);
            bb.setCornerRadius(dp(10));
            b.setBackground(bb);
            b.setClickable(true);                     // touch only; D-pad uses the arrows
            b.setOnClickListener(v -> {
                val[0] = Math.max(min, Math.min(max, val[0] + dl));
                refresh.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(56), dp(38));
            lp.setMargins(dp(5), dp(10), dp(5), dp(4));
            btns.addView(b, lp);
        }
        box.addView(btns);

        final Runnable restore = () -> {
            prefs.edit().putInt(key, orig).apply();
            if (live != null) live.run();
            if (back != null) back.run();
        };
        final Dlg d = dialog(title).setView(box)
                .setPositiveButton("حفظ", (dd, w) -> {
                    if (done != null) done.run();
                })
                .setNegativeButton("إلغاء", (dd, w) -> restore.run())
                .create();
        d.setOnCancelListener(x -> restore.run());
        d.setOnKeyListener((dd, code, ev) -> {
            boolean arrow = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN
                    || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT;
            if (!arrow) return false;
            if (ev.getAction() != KeyEvent.ACTION_DOWN) return true;
            int rc = ev.getRepeatCount();
            int step = rc > 25 ? 5 : rc > 8 ? 2 : 1;
            boolean up = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_RIGHT;
            val[0] = Math.max(min, Math.min(max, val[0] + (up ? step : -step)));
            refresh.run();
            tick();
            return true;
        });
        d.show();
    }

    /** Scrollable info dialog: Arabic text (RTL) plus an optional LTR block (paths, logs). */
    /** One unbroken line: shrinks the text until it fits the dialog width. */
    private void fitOneLine(TextView t, String text, float startPx) {
        int avail = Math.min(getResources().getDisplayMetrics().widthPixels * 7 / 10, dp(620)) - dp(60);
        float px = startPx;
        t.setSingleLine(true);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        while (px > dp(8) && t.getPaint().measureText(text) > avail) {
            px -= 1f;
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        }
    }

    private Dlg showInfo(String title, String rtl, String ltr, String posLabel,
                                 final Runnable pos, String neuLabel, final Runnable neu,
                                 String negLabel, final Runnable negAct) {
        ScrollView sv = new ScrollView(this);
        sv.setFocusable(true);                        // so the D-pad can scroll long text
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(8), dp(22), dp(8));
        if (rtl != null && !rtl.isEmpty()) {
            TextView a = new TextView(this);
            a.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(16));
            a.setTextColor(Color.WHITE);
            a.setTextDirection(View.TEXT_DIRECTION_RTL);
            a.setGravity(Gravity.RIGHT);
            a.setLineSpacing(0f, 1.15f);
            a.setText(rtl);
            box.addView(a, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (ltr != null && !ltr.isEmpty()) {
            TextView b = new TextView(this);
            b.setTextColor(0xFFCFE3DA);
            b.setTypeface(Typeface.DEFAULT);
            b.setTextDirection(View.TEXT_DIRECTION_LTR);
            b.setGravity(Gravity.CENTER);
            b.setIncludeFontPadding(true);
            b.setPadding(0, 0, 0, dp(8));
            b.setText(ltr);
            fitOneLine(b, ltr, fs(14));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(10);
            box.addView(b, lp);
        }
        sv.addView(box);
        DlgBuilder b = dialog(title).setView(sv);
        b.setPositiveButton(posLabel == null ? "حسناً" : posLabel, (d, w) -> {
            if (pos != null) pos.run();
        });
        if (neuLabel != null) b.setNeutralButton(neuLabel, (d, w) -> {
            if (neu != null) neu.run();
        });
        if (negLabel != null) b.setNegativeButton(negLabel, (d, w) -> {
            if (negAct != null) negAct.run();
        });
        Dlg d = b.create();
        d.show();
        return d;
    }

    private void runShortcut(Shortcut s) {
        String first = s.actions[0];
        if (first.startsWith("#")) {
            if (first.equals("#settings")) showLauncherSettings();
            else if (first.equals("#prayer")) showPrayerDiagnostics();
            else if (first.equals("#hidden")) showHiddenDialog();
            else if (first.equals("#backup")) backupSettings();
            else if (first.equals("#restore")) restoreSettings();
            else if (first.equals("#reload")) {
                webView.reload();
                toast("جارٍ تحديث الصفحة…");
            }
            return;
        }
        launchSetting(s, 0);
    }

    private void launchSetting(final Shortcut s, int from) {
        for (int i = from; i < s.actions.length; i++) {
            try {
                Intent in = new Intent(s.actions[i]);
                in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(in);
                return;
            } catch (Exception e) {
                AppLog.info("SETTINGS", s.actions[i] + " refused: " + e);
            }
        }
        AdbShell.run(this, "am start -a " + s.actions[0], new AdbShell.Callback() {
            @Override public void done(boolean ok, String output) {
                if (!ok) toast("غير متاح (جرّب ⚙ ← إعدادات Mawaqit Home ← اتصال ADB الذاتي)");
            }
        });
    }

    private void showAppMenu(final AppEntry a) {
        final boolean fav = favs.contains(a.pkg);
        final List<String> items = new ArrayList<>();
        final List<Runnable> acts = new ArrayList<>();
        items.add("↔ تحريك");
        acts.add(() -> startMove(a));
        items.add(fav ? "★ حذف من المفضلة" : "☆ إضافة إلى المفضلة");
        acts.add(() -> toggleFavorite(a));
        items.add("📂 التصنيفات…");
        acts.add(() -> {
            if (cats.isEmpty()) {
                toast("لا توجد تصنيفات مخصصة بعد: ⚙ ← الشريط والتصنيفات");
            } else {
                chooseAppCategories(a);
            }
        });
        items.add("🙈 إخفاء من اللانشر");
        acts.add(() -> hideApp(a));
        items.add("ℹ معلومات التطبيق");
        acts.add(() -> openPackageScreen(APP_DETAILS_ACTION, a.pkg));
        items.add("🗑 إلغاء التثبيت");
        acts.add(() -> openPackageScreen(Intent.ACTION_DELETE, a.pkg));
        dialog(a.label).setItems(items.toArray(new String[0]), (d, which) -> acts.get(which).run())
                .show();
    }

    private void chooseAppCategories(final AppEntry a) {
        String[] names = new String[cats.size()];
        final boolean[] on = new boolean[cats.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = cats.get(i).icon + "  " + cats.get(i).name;
            on[i] = cats.get(i).pkgs.contains(a.pkg);
        }
        dialog("تصنيفات: " + a.label)
                .setMultiChoiceItems(names, on, (d, which, checked) -> on[which] = checked)
                .setPositiveButton("حفظ", (d, w) -> {
                    for (int i = 0; i < on.length; i++) {
                        Cat c = cats.get(i);
                        c.pkgs.remove(a.pkg);
                        if (on[i]) c.pkgs.add(a.pkg);
                    }
                    saveCats();
                    showTab(currentTab, -1);
                })
                .setNegativeButton("إلغاء", null).show();
    }

    private void openPackageScreen(String action, String pkg) {
        try {
            Intent i = new Intent(action, Uri.parse("package:" + pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            toast("غير متاح على هذا الجهاز");
        }
    }

    // --------------------------------------------------- Launcher settings

    private int stageMinutes(int i) {
        return prefs.getInt("t" + (i + 1), STAGE_DEFAULTS[i]);
    }

    private void setStageMinutes(int i, int v) {
        int[] t = new int[4];
        for (int j = 0; j < 4; j++) t[j] = stageMinutes(j);
        t[i] = v;
        int prev = 0;
        for (int j = 0; j < 4; j++) {
            if (t[j] > 0) {
                if (t[j] <= prev) t[j] = prev + 1;
                prev = t[j];
            }
        }
        SharedPreferences.Editor ed = prefs.edit();
        for (int j = 0; j < 4; j++) ed.putInt("t" + (j + 1), t[j]);
        ed.apply();
        lastInput = SystemClock.elapsedRealtime();
    }

    private static String minLabel(int m) {
        return m == 0 ? "متوقف" : m + " د";
    }

    private static String onOff(boolean b) {
        return b ? "تشغيل" : "إيقاف";
    }

    private static int indexOf(int[] arr, int v, int def) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == v) return i;
        return def;
    }

    private void showLauncherSettings() {
        lastGroup = null;
        curScreen = "top";
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("🕌  الأذان:  " + onOff(prefs.getBoolean("adhan_on", false)) + "  •  الصوت، التنبيه، الدعاء، ما بعده");
        a.add(this::showAdhanSettings);
        l.add("🕋  الإقامة:  " + onOff(prefs.getBoolean("iq_on", false)) + "  •  العدّاد ومدّة الصلاة");
        a.add(this::showIqamaSettings);
        l.add("📖  القرآن الكريم:  الاستماع، القراءة المجدولة، القارئ، المظهر");
        a.add(this::showQuranSettings);
        l.add("📿  الأذكار:  الصباح، المساء، النوم، بعد الصلاة");
        a.add(this::showAzkarSettings);
        l.add("🕒  المسجد والوقت:  رابط المسجد، الساعة، المنطقة الزمنية");
        a.add(this::showGroupMosque);
        l.add("🗓  المناسبات والعدّادات:  رمضان، العيد، الأيام البيض، أحداثي");
        a.add(this::showGroupEvents);
        l.add("🖥  الشاشة والمظهر:  الطقس، القمر، الخلفية، الخط والألوان");
        a.add(this::showGroupScreen);
        l.add("☰  شريط التطبيقات:  الأيقونات، الشريط، قائمة التصنيفات");
        a.add(this::showStripHome);
        l.add("🌙  التعتيم وحماية الشاشة:  الليل، شاشة التوقف، إطفاء الجهاز");
        a.add(this::showGroupSleep);
        l.add("📺  التلفاز والجهاز:  الشاشة الرئيسية، الإقلاع، Home Assistant، ADB");
        a.add(this::showGroupSystem);
        l.add("☁  المزامنة والنسخ الاحتياطي:  " + (RemoteSync.configured(prefs) ? "المزامنة تعمل" : "المزامنة متوقفة"));
        a.add(this::showGroupSync);
        l.add("🛠  الصيانة والتحديثات:  " + (pendingInfo != null ? "⬆ تحديث متاح  •  " : "")
                + "الحالة، السجل، الإصدار " + Updater.currentName(this));
        a.add(this::showGroupMaint);
        menu("إعدادات Mawaqit Home", l, a, null);
    }

    /** The settings screen that was open, so a change that rebuilds the screen (font, rows…) comes back to it. */
    private String curScreen;
    private static String sReopen;

    @Override public void recreate() {
        if (curScreen != null && SystemClock.elapsedRealtime() - dlgInputAt < 8000L) sReopen = curScreen;
        super.recreate();
    }

    private void openScreen(String id) {
        switch (id) {
            case "adhan": showAdhanSettings(); break;
            case "iqama": showIqamaSettings(); break;
            case "quran": showQuranSettings(); break;
            case "azkar": showAzkarSettings(); break;
            case "mosque": showGroupMosque(); break;
            case "events": showGroupEvents(); break;
            case "screen": showGroupScreen(); break;
            case "look": lastGroup = this::showGroupScreen; showMotionSettings(); break;
            case "strip": showStripHome(); break;
            case "strip0": case "strip1": case "strip2":
                lastGroup = this::showStripHome;
                stripPart = id.charAt(5) - '0';
                showStripSettings();
                break;
            case "sleep": showGroupSleep(); break;
            case "system": showGroupSystem(); break;
            case "sync": showGroupSync(); break;
            case "maint": showGroupMaint(); break;
            default: showLauncherSettings();
        }
    }

    // ---- make this app the real Home screen

    private boolean isDefaultHome() {
        try {
            Intent h = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo r = getPackageManager().resolveActivity(h, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return r != null && r.activityInfo != null && getPackageName().equals(r.activityInfo.packageName);
        } catch (Exception e) {
            return false;
        }
    }

    /** Makes Mawaqit Home the default Home app: through self-ADB when it works, else by opening the system chooser. */
    private void forceLauncher(final boolean manual) {
        if (isDefaultHome()) {
            if (manual) toast("اللانشر هو الشاشة الرئيسية ✓");
            return;
        }
        prefs.edit().putLong("home_try_at", System.currentTimeMillis()).apply();
        final String comp = getPackageName() + "/" + MainActivity.class.getName();
        if (!AdbShell.blocked(this)) {
            AppLog.info("HOME", "setting the default home app through ADB");
            AdbShell.run(this, "cmd package set-home-activity " + comp + "; cmd role add-role-holder android.app.role.HOME "
                    + getPackageName() + " 0", (ok, out) -> {
                boolean now = isDefaultHome();
                AppLog.info("HOME", "result: " + now + " " + out);
                if (manual) toast(now ? "تم: اللانشر هو الشاشة الرئيسية ✓" : "لم ينجح بالأمر — اختر Mawaqit Home من النافذة التالية");
                if (!now && manual) openHomeChooser();
            });
            return;
        }
        if (manual) openHomeChooser();
        else AppLog.info("HOME", "not the default home app and ADB is not available here");
    }

    /** Switches the Home-button service on: by itself (WRITE_SECURE_SETTINGS), through self-ADB, or with help. */
    private void enableHomeWatch(final boolean manual) {
        if (HomeWatch.enabled(this) || HomeWatch.enableSelf(this)) {
            if (manual) toast("زر Home يفتح Mawaqit Home ✓");
            return;
        }
        prefs.edit().putLong("hw_try_at", System.currentTimeMillis()).apply();
        if (!AdbShell.blocked(this)) {
            AdbShell.run(this, "pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS; "
                    + "settings put secure enabled_accessibility_services " + HomeWatch.enableValue(this)
                    + "; settings put secure accessibility_enabled 1", (ok, out) -> {
                boolean on = HomeWatch.enabled(this);
                AppLog.info("HOMEWATCH", "adb enable -> " + on);
                if (manual) {
                    if (on) toast("تم ✓ زر Home يفتح Mawaqit Home");
                    else showHomeWatchHelp();
                }
            });
            return;
        }
        if (manual) showHomeWatchHelp();
    }

    private void showHomeWatchHelp() {
        String pkg = getPackageName();
        showInfo("تفعيل زر Home",
                "على Fire TV لا يمكن تفعيلها من الجهاز نفسه. نفّذ مرة واحدة من الكمبيوتر (نفس الشبكة، تصحيح ADB مفعّل) هذين الأمرين، "
                        + "وبعدها يفعّلها التطبيق بنفسه دائماً حتى بعد التحديث وإعادة التشغيل:",
                "adb connect IP-الجهاز\nadb shell pm grant " + pkg + " android.permission.WRITE_SECURE_SETTINGS\n"
                        + "adb shell settings put secure enabled_accessibility_services " + pkg + "/" + HomeWatch.class.getName()
                        + "\nadb shell settings put secure accessibility_enabled 1",
                "فتح إعدادات إمكانية الوصول", () -> {
                    try {
                        startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    } catch (Exception e) {
                        toast("غير متاحة على هذا الجهاز");
                    }
                }, "حسناً", null, null, null);
    }

    private void openSystemHome() {
        HomeWatch.suspend(this, 3 * 60_000L);
        try {
            Intent h = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            for (android.content.pm.ResolveInfo r : getPackageManager().queryIntentActivities(h, 0)) {
                String p = r.activityInfo.packageName;
                if (p.equals(getPackageName()) || p.equals("com.android.settings")) continue;
                startActivity(new Intent(h).setClassName(p, r.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                toast("واجهة الجهاز الأصلية — يعود Mawaqit Home تلقائياً بعد 3 دقائق");
                return;
            }
        } catch (Exception e) {
            AppLog.error("HOME", "open system home failed", e);
        }
        toast("لم أجد واجهة الجهاز الأصلية");
    }

    private void openHomeChooser() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));
            return;
        } catch (Exception ignored) {
        }
        try {
            Intent h = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(Intent.createChooser(h, "اختر Mawaqit Home واضغط «دائماً»"));
            return;
        } catch (Exception ignored) {
        }
        showInfo("اجعل اللانشر الرئيسي", "جهازك لا يعرض شاشة اختيار الشاشة الرئيسية. من الكمبيوتر بأمر ADB:",
                "adb shell cmd package set-home-activity " + getPackageName() + "/" + MainActivity.class.getName(),
                "حسناً", null, null, null, null, null);
    }

    // ---- settings: grouped menus

    private Runnable lastGroup;

    private void backToGroup() {
        if (lastGroup != null) lastGroup.run();
        else showLauncherSettings();
    }

    /** A top-level tab: its sub-pages come back to it, and so does a change that rebuilds the screen. */
    private void openTab(String id, Runnable self) {
        lastGroup = self;
        curScreen = id;
    }

    private void showGroupMosque() {
        openTab("mosque", this::showGroupMosque);
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        String u = url == null ? "" : url.replaceFirst("^https://(www\\.)?", "");
        l.add("🔗  رابط صفحة المسجد (mawaqit):  " + (u.length() > 42 ? u.substring(0, 41) + "…" : u));
        a.add(this::promptUrl);
        l.add("🕒  الوقت والتاريخ والمنطقة الزمنية");
        a.add(this::showTimeSettings);
        l.add("🟢  حالة أوقات الصلاة بأعلى الشاشة (أونلاين):  " + onOff(prefs.getBoolean("times_badge", true)));
        a.add(() -> {
            prefs.edit().putBoolean("times_badge", !prefs.getBoolean("times_badge", true)).apply();
            updateTimesBadge();
            showGroupMosque();
        });
        menu("🕒 المسجد والوقت", l, a, this::showLauncherSettings);
    }

    // ---- where to go when an adhan / reading ends (AfterEvent)

    private static final String[] AFTER_MODES = {"الصفحة الرئيسية للانشر", "آخر تطبيق، فقط إذا كان يشغّل فيديو أو صوتاً",
            "آخر تطبيق مفتوح، حتى بدون تشغيل", "تطبيق معيّن…"};

    private String afterLabel(String ev) {
        int m = AfterEvent.mode(prefs, ev);
        if (m != AfterEvent.APP) return AFTER_MODES[m];
        AppEntry e = byPkg.get(prefs.getString(AfterEvent.appKey(ev), ""));
        return e == null ? "التطبيق المختار غير مثبّت (الصفحة الرئيسية)" : "فتح " + e.label;
    }

    /** The one row of an event ("after the adhan: …"); it goes into that event's own settings page. */
    private void afterRow(List<String> l, List<Runnable> a, String name, String ev, Runnable back) {
        l.add("↩  " + name + ":  " + afterLabel(ev));
        a.add(() -> chooseAfter(name, ev, back));
    }

    private void chooseAfter(final String name, final String ev, final Runnable back) {
        choice(name, AFTER_MODES, AfterEvent.mode(prefs, ev), i -> {
            if (i == AfterEvent.APP) {
                chooseAfterApp(name, ev, back);
                return;
            }
            prefs.edit().putInt(AfterEvent.key(ev), i).apply();
            back.run();
        }, back);
    }

    private void chooseAfterApp(final String name, final String ev, final Runnable back) {
        final List<AppEntry> all = new ArrayList<>(entries);
        if (all.isEmpty()) {
            toast("لا توجد تطبيقات مثبّتة");
            back.run();
            return;
        }
        Collections.sort(all, (x, y) -> x.label.compareToIgnoreCase(y.label));
        String cur = AfterEvent.mode(prefs, ev) == AfterEvent.APP ? prefs.getString(AfterEvent.appKey(ev), "") : "";
        String[] names = new String[all.size()];
        for (int i = 0; i < names.length; i++) names[i] = all.get(i).label;
        choice(name + " — اختر التطبيق", names, indexOfPkg(all, cur), i -> {
            prefs.edit().putInt(AfterEvent.key(ev), AfterEvent.APP).putString(AfterEvent.appKey(ev), all.get(i).pkg).apply();
            back.run();
        }, () -> chooseAfter(name, ev, back));
    }

    private void showGroupEvents() {
        openTab("events", this::showGroupEvents);
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("🗓  المناسبات الهجرية والتذكير (عرفة، عاشوراء، الأيام البيض…)");
        a.add(this::showOccSettings);
        l.add("⏳  العدّادات (رمضان، العيد، الفجر والمغرب، أحداثي):  " + onOff(prefs.getBoolean("cd_show", false)));
        a.add(this::showCountdownSettings);
        l.add("🌙  وضع رمضان (الإمساك والإفطار):  " + RAM_MODES[ramMode()] + (Ramadan.now(prefs, System.currentTimeMillis()) != null
                ? "  •  مفعّل الآن" : ""));
        a.add(this::showRamadan);
        menu("🗓 المناسبات والعدّادات", l, a, this::showLauncherSettings);
    }

    private static final String[] RAM_MODES = {"تلقائي في رمضان", "ظاهر دائماً (معاينة)", "متوقف"};

    private int ramMode() {
        return Math.max(0, Arrays.asList(Ramadan.MODES).indexOf(prefs.getString("ram_mode", "auto")));
    }

    /** Ramadan: Imsak and Iftar on the page, countdown to Iftar / Imsak. */
    private void showRamadan() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showRamadan;
        final Runnable changed = () -> {
            ramUpdate(true);
            cdRefreshNow();
        };
        l.add("🌙  وضع رمضان:  " + RAM_MODES[ramMode()]);
        a.add(() -> choice("وضع رمضان (من مغرب آخر يوم في شعبان إلى مغرب آخر يوم في رمضان)", RAM_MODES, ramMode(), i -> {
            prefs.edit().putString("ram_mode", Ramadan.MODES[i]).apply();
            changed.run();
            back.run();
        }, back));
        l.add("⏳  العدّ للإفطار والإمساك، حتى لو كانت بطاقة العدّادات متوقفة:  " + onOff(prefs.getBoolean("ram_cd", false)));
        a.add(() -> {
            prefs.edit().putBoolean("ram_cd", !prefs.getBoolean("ram_cd", false)).apply();
            changed.run();
            back.run();
        });
        int own = prefs.getInt("mq_imsak", 0);
        l.add("⏱  الإمساك قبل الفجر بـ:  " + (own > 0 ? own + " د (يحدّده المسجد)" : prefs.getInt("ram_imsak", 10) + " د (المسجد لا يحدّده)"));
        a.add(() -> {
            if (own > 0) {
                toast("المسجد يحدّد الإمساك في صفحته، فيُستخدم رقمه");
                back.run();
            } else numberDialog("الإمساك قبل الفجر بكم دقيقة؟", "ram_imsak", 10, 0, 30, " د", "مع الفجر", changed, back, back);
        });
        int[] t = WakeScheduler.loadFor(prefs, 0);
        if (t != null) {
            Ramadan r = Ramadan.of(t, null, Ramadan.lead(prefs), System.currentTimeMillis());
            l.add("ℹ  اليوم:  الإمساك " + Ramadan.hm(r.imsak) + "   •   الإفطار " + Ramadan.hm(r.iftar));
            a.add(back);
        }
        menu("🌙 وضع رمضان", l, a, this::showGroupEvents);
    }

    private void showGroupScreen() {
        lastGroup = this::showGroupScreen;
        curScreen = "screen";
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("🌦  بطاقة الطقس:  " + onOff(prefs.getBoolean("w_show", true)));
        a.add(this::showWeatherSettings);
        l.add("🌙  القمر حسب طوره:  " + onOff(prefs.getBoolean("moon_show", true)));
        a.add(this::showMoonSettings);
        l.add("🖼  صور الخلفية من الإنترنت:  " + (bgEnabled() ? "تعمل" : "متوقفة"));
        a.add(this::showBgSettings);
        l.add("⏱  حجم ثواني الساعة:  " + prefs.getInt("pg_sec", 100) + "% من الساعة والدقائق");
        a.add(() -> numberDialog("حجم الثواني (100 = بحجم الساعة والدقائق)", "pg_sec", 100, 30, 100, "%", null,
                this::applyPageCss, this::showGroupScreen, this::showGroupScreen));
        l.add("🎯  تحريك عناصر صفحة المواقيت");
        a.add(this::showPageElements);
        l.add("📛  اسم الجهاز بأعلى الشاشة:  " + onOff(prefs.getBoolean("dev_name", true)));
        a.add(() -> {
            prefs.edit().putBoolean("dev_name", !prefs.getBoolean("dev_name", true)).apply();
            updateDevLabel();
            updateTimesBadge();
            showGroupScreen();
        });
        l.add("✨  أفضل شكل لهذه الشاشة");
        a.add(this::showBestLook);
        if (!isTvDevice(this)) {
            l.add("📱  الشكل الطولي / العرضي:  " + ORIENT_NAMES[Math.max(0, Math.min(2, prefs.getInt("po_mode", 0)))]);
            a.add(this::showPortraitSettings);
        }
        l.add("🎨  الخط والألوان والأصوات وقائمة الإعدادات");
        a.add(this::showMotionSettings);
        menu("🖥 الشاشة والمظهر", l, a, this::showLauncherSettings);
    }

    private void showGroupSleep() {
        lastGroup = this::showGroupSleep;
        curScreen = "sleep";
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("🌒  التعتيم الليلي بين العشاء والفجر:  " + onOff(prefs.getBoolean("nd_on", true)));
        a.add(this::showNightSettings);
        l.add("💤  حماية الشاشة وشاشة التوقف وإطفاء الجهاز");
        a.add(this::showSaverSettings);
        l.add("🖥  تحريك الشاشة قليلاً (يحمي من الاحتراق):  " + onOff(prefs.getBoolean("px_shift", true)));
        a.add(() -> {
            prefs.edit().putBoolean("px_shift", !prefs.getBoolean("px_shift", true)).apply();
            showGroupSleep();
        });
        menu("🌙 التعتيم وحماية الشاشة", l, a, this::showLauncherSettings);
    }

    private void showGroupSystem() {
        lastGroup = this::showGroupSystem;
        curScreen = "system";
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("🏠  Mawaqit Home هو الشاشة الرئيسية:  " + (isDefaultHome() ? "مفعّل ✓" : "غير مفعّل ✗ — اضغط للتفعيل"));
        a.add(() -> {
            forceLauncher(true);
            handler.postDelayed(this::showGroupSystem, 1500L);
        });
        l.add("⌂  زر Home في جهاز التحكم يفتح Mawaqit Home:  " + (!prefs.getBoolean("home_watch", true) ? "متوقف"
                : HomeWatch.enabled(this) ? "يعمل ✓" : "غير مفعّل ✗ — اضغط للتفعيل"));
        a.add(() -> {
            if (!HomeWatch.enabled(this) && prefs.getBoolean("home_watch", true)) {
                enableHomeWatch(true);
                handler.postDelayed(this::showGroupSystem, 1500L);
            } else {
                prefs.edit().putBoolean("home_watch", !prefs.getBoolean("home_watch", true)).apply();
                showGroupSystem();
            }
        });
        l.add("🚀  التشغيل عند إقلاع الجهاز:  " + onOff(prefs.getBoolean("boot", true)));
        a.add(() -> {
            prefs.edit().putBoolean("boot", !prefs.getBoolean("boot", true)).apply();
            showGroupSystem();
        });
        l.add("🛡  بعد الإقلاع: إعادته للواجهة وتثبيته رئيسياً:  " + onOff(prefs.getBoolean("boot_guard", true)));
        a.add(() -> {
            prefs.edit().putBoolean("boot_guard", !prefs.getBoolean("boot_guard", true)).apply();
            showGroupSystem();
        });
        l.add("🏡  Home Assistant:  " + onOff(HaHook.on(prefs)));
        a.add(this::showHaSettings);
        l.add("🔌  اتصال ADB الذاتي:  " + (AdbShell.selfBlocked(this) ? "محظور" : "متاح"));
        a.add(this::showAdbDialog);
        if (Platform.get(this) == Platform.FIRE_TV || AdbShell.selfBlocked(this) || AdbBridge.on(this)) {
            l.add("🌉  جسر ADB:  " + bridgeState());
            a.add(this::showBridge);
        }
        l.add("🔒  مدير الجهاز (لإطفاء الشاشة):  " + (adminActive() ? "مفعّل" : "غير مفعّل"));
        a.add(this::showAdminDialog);
        l.add("⚙  فتح إعدادات الجهاز (أندرويد / Fire TV)");
        a.add(() -> {
            HomeWatch.suspend(this, 5 * 60_000L);
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) {
                toast("تعذّر فتح الإعدادات");
            }
        });
        l.add("🏠  فتح واجهة الجهاز الأصلية (3 دقائق)");
        a.add(this::openSystemHome);
        l.add("ℹ  هذا الجهاز:  " + Platform.name(this) + "  •  HDMI-CEC " + (Platform.canCec(this) ? "متاح" : "غير متاح"));
        a.add(this::showGroupSystem);
        menu("📺 التلفاز والجهاز", l, a, this::showLauncherSettings);
    }

    private void showGroupSync() {
        lastGroup = this::showGroupSync;
        curScreen = "sync";
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("☁  المزامنة والتحكم عن بعد (GitHub):  " + onOff(RemoteSync.configured(prefs)));
        a.add(this::showSyncSettings);
        l.add("💾  النسخ الاحتياطي وملفات التعريف (رمضان وغيره)");
        a.add(this::showBackupMenu);
        menu("☁ المزامنة والنسخ الاحتياطي", l, a, this::showLauncherSettings);
    }

    private void showGroupMaint() {
        lastGroup = this::showGroupMaint;
        curScreen = "maint";
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("📊  لوحة الحالة (كود الجهاز، الإنترنت، الصفحة، الأوقات)");
        a.add(this::showStatus);
        l.add("🔄  التحديثات:  " + (pendingInfo != null ? "⬆ " + pendingInfo.name + " متاح" : Updater.currentName(this)));
        a.add(this::showUpdateSettings);
        l.add("🔗  العناوين ورموز QR (الأخطاء أونلاين، التحكم عن بعد، السجل)");
        a.add(this::showLinks);
        l.add("📋  سجل الأخطاء ومشاركته");
        a.add(this::showLogDialog);
        l.add("🔒  مراقب تجمّد الصفحة (يعيد التحميل تلقائياً):  " + onOff(prefs.getBoolean("watchdog", true)));
        a.add(() -> {
            prefs.edit().putBoolean("watchdog", !prefs.getBoolean("watchdog", true)).apply();
            showGroupMaint();
        });
        l.add("🔁  إعادة تشغيل التطبيق");
        a.add(this::restartApp);
        l.add("↩  إعادة ضبط اللانشر");
        a.add(this::showReset);
        l.add("ℹ  حول التطبيق:  الإصدار " + Updater.currentName(this));
        a.add(this::showAbout);
        menu("🛠 الصيانة والتحديثات", l, a, this::showLauncherSettings);
    }

    private void restartApp() {
        AppLog.info("APP", "restart requested");
        try {
            Intent i = new Intent(this, MainActivity.class).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(this, 77, i,
                    android.app.PendingIntent.FLAG_CANCEL_CURRENT);
            ((android.app.AlarmManager) getSystemService(ALARM_SERVICE)).set(
                    android.app.AlarmManager.RTC, System.currentTimeMillis() + 800, pi);
        } catch (Throwable t) {
            AppLog.error("APP", "restart alarm failed", t);
        }
        finishAffinity();
        handler.postDelayed(() -> android.os.Process.killProcess(android.os.Process.myPid()), 300L);
    }

    private String statusText() {
        long now = System.currentTimeMillis();
        StringBuilder sb = new StringBuilder();
        sb.append("🌐 الإنترنت: ").append(online() ? "متصل ✓" : "غير متصل ✗").append("\n");
        sb.append("📄 الصفحة: ").append(pageOk ? "تعمل ✓" : "لم تُحمَّل ✗");
        if (pageLoadedAt > 0) sb.append("\n      آخر تحميل: ").append(TimeCfg.dateTime(prefs, pageLoadedAt));
        sb.append("\n");
        long ts = prefs.getLong("prayers_ts", 0L);
        sb.append("🕌 أوقات الصلاة: ");
        if (ts > 0) {
            sb.append(prefs.getString("prayers_src", "—")).append("\n      آخر قراءة: ")
                    .append(TimeCfg.dateTime(prefs, ts));
        } else sb.append("لم تُقرأ بعد");
        sb.append("\n");
        long nw = prefs.getLong("next_wake", 0L);
        sb.append("⏰ الإيقاظ القادم: ").append(nw > 0 ? TimeCfg.dateTime(prefs, nw) : "غير مجدول").append("\n");
        sb.append("🌦 الطقس: ");
        if (weatherAt > 0) {
            sb.append(currentCity()).append("\n      آخر تحديث: ").append(TimeCfg.dateTime(prefs, weatherAt));
        } else sb.append(weatherFailed ? "فشل التحميل ✗" : "جارٍ التحميل…");
        sb.append("\n");
        int as = prefs.getInt("adb_state", 0);
        sb.append("🔌 ADB الذاتي: ").append(as == 0 ? "لم يُجرَّب بعد" : as == 1 ? "يعمل ✓" : "غير متصل ✗").append("\n");
        sb.append("🔖 كود الجهاز: ").append(deviceCode()).append('\n');
        sb.append("🔄 الإصدار: ").append(Updater.currentName(this));
        if (pendingInfo != null) sb.append("   ⬆ متاح: ").append(pendingInfo.name);
        sb.append("\n");
        sb.append("🕒 الآن: ").append(TimeCfg.dateTime(prefs, now)).append("\n      ")
                .append(TimeCfg.zoneId()).append(TimeCfg.dst() ? " — توقيت صيفي" : " — توقيت شتوي").append("\n");
        if (Updater.skewAt > 0) {
            double sec = Math.abs(Updater.skewMs) / 1000.0;
            sb.append("⏱ ساعة الجهاز مقابل الإنترنت: ")
                    .append(sec < 2 ? "مضبوطة ✓" : String.format(Locale.US, "%.0f ث %s", sec,
                            Updater.skewMs > 0 ? "متأخرة" : "متقدمة")).append("\n");
        }
        File f = AppLog.file();
        sb.append("📋 السجل: ").append(f != null ? (f.length() / 1024) + " KB" : "—");
        return sb.toString();
    }

    /** The permanent code of this device (DeviceId), left to right inside Arabic text. */
    private String deviceCode() {
        String c = DeviceId.code(this);
        return c.isEmpty() ? "يظهر بعد أول اتصال بالإنترنت" : "\u2066" + c + "\u2069";
    }

    private void showStatus() {
        showInfo("لوحة الحالة", statusText(), null, "حسناً", null, "تحديث", this::showStatus,
                null, null);
    }

    private void showReset() {
        showInfo("إعادة ضبط اللانشر",
                "• إعادة الإعدادات: يعيد المظهر والأوقات وكل الخيارات إلى الأصل، ويحتفظ بالمفضلة "
                        + "والتصنيفات والتطبيقات المخفية والرابط. الشكل يصبح مثل أول تثبيت: مرتّباً حسب مقاس هذه الشاشة.\n\n"
                        + "• إعادة كاملة: يمسح كل شيء (عدا اتصال ADB).",
                null, "إعادة الإعدادات", () -> doReset(false), "إعادة كاملة", () -> doReset(true),
                "إلغاء", null);
    }

    private void doReset(boolean full) {
        java.util.Set<String> soft = new java.util.HashSet<>(Arrays.asList(
                "favs", "order", "hidden", "cats", "url_v2"));
        java.util.Set<String> always = new java.util.HashSet<>(Arrays.asList(
                "last_code", "adb_state", "adb_ts"));
        Map<String, Object> keep = new HashMap<>();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            if (always.contains(e.getKey()) || e.getKey().startsWith("br_") || (!full && soft.contains(e.getKey()))) {
                keep.put(e.getKey(), e.getValue());
            }
        }
        SharedPreferences.Editor ed = prefs.edit();
        ed.clear();
        ed.putInt(Look.KEY, Look.CURRENT);               // the same start as a first install
        for (Map.Entry<String, Object> e : keep.entrySet()) {
            Object v = e.getValue();
            if (v instanceof String) ed.putString(e.getKey(), (String) v);
            else if (v instanceof Integer) ed.putInt(e.getKey(), (Integer) v);
            else if (v instanceof Long) ed.putLong(e.getKey(), (Long) v);
            else if (v instanceof Boolean) ed.putBoolean(e.getKey(), (Boolean) v);
        }
        ed.apply();
        lastPos.clear();
        AppLog.info("SETTINGS", "reset " + (full ? "full" : "settings"));
        toast("تمت إعادة الضبط");
        recreate();
    }

    // ---- time

    private static final String[] TZ_IDS = {"", "Europe/Berlin", "Europe/London", "Europe/Paris",
            "Europe/Istanbul", "Asia/Riyadh", "Asia/Dubai", "Asia/Amman", "Asia/Damascus",
            "Asia/Baghdad", "Africa/Cairo", "Africa/Casablanca", "America/New_York", "UTC"};
    private static final String[] TZ_NAMES = {"تلقائي (حسب ساعة الجهاز)", "ألمانيا — برلين",
            "بريطانيا — لندن", "فرنسا — باريس", "تركيا — إسطنبول", "السعودية — الرياض",
            "الإمارات — دبي", "الأردن — عمّان", "سوريا — دمشق", "العراق — بغداد", "مصر — القاهرة",
            "المغرب — الدار البيضاء", "أمريكا — نيويورك", "UTC", "كتابة معرّف يدوياً…"};

    private void showTimeSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final boolean h24 = prefs.getBoolean("h24", true);
        l.add("🕒  نظام الساعة:  " + (h24 ? "24 ساعة" : "12 ساعة"));
        a.add(() -> choice("نظام الساعة", new String[]{"24 ساعة", "12 ساعة (ص / م)"}, h24 ? 0 : 1,
                i -> {
                    prefs.edit().putBoolean("h24", i == 0).apply();
                    showTimeSettings();
                }, this::showTimeSettings));
        String tz = prefs.getString("tz", "");
        l.add("🌍  المنطقة الزمنية:  " + (tz.isEmpty() ? "تلقائي — " + TimeCfg.zoneId() : tz));
        a.add(() -> {
            int cur = Arrays.asList(TZ_IDS).indexOf(prefs.getString("tz", ""));
            choice("المنطقة الزمنية (تؤثر على كل الأوقات وعلى منبّه الأذان)", TZ_NAMES, cur,
                    i -> {
                        if (i < TZ_IDS.length) applyTz(TZ_IDS[i]);
                        else promptText("معرّف المنطقة", "Europe/Berlin", "", v -> {
                            if (TimeCfg.valid(v)) applyTz(v);
                            else {
                                toast("معرّف غير معروف");
                                showTimeSettings();
                            }
                        });
                    }, this::showTimeSettings);
        });
        l.add("☀  التوقيت الصيفي:  تلقائي — حالياً " + (TimeCfg.dst() ? "صيفي" : "شتوي"));
        a.add(this::showTimeSettings);
        l.add("📅  الآن:  " + TimeCfg.dateTime(prefs, System.currentTimeMillis()));
        a.add(this::showTimeSettings);
        if (Updater.skewAt > 0) {
            double sec = Math.abs(Updater.skewMs) / 1000.0;
            l.add("⏱  ساعة الجهاز مقابل الإنترنت:  " + (sec < 2 ? "مضبوطة ✓"
                    : String.format(Locale.US, "%.0f ث %s", sec, Updater.skewMs > 0 ? "متأخرة" : "متقدمة")));
            a.add(this::showTimeSettings);
        }
        menu("الوقت والتاريخ", l, a, this::backToGroup);
    }

    private void applyTz(String id) {
        prefs.edit().putString("tz", id).apply();
        TimeCfg.apply(this);
        WakeScheduler.scheduleNext(this);
        lastDay = -1;
        AppLog.info("TIME", "time zone -> " + (id.isEmpty() ? "device (" + TimeCfg.zoneId() + ")" : id));
        showTimeSettings();
    }

    private void aboutRow(LinearLayout box, String title, String value, boolean ltr) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(13));
        t.setTextColor(acc());
        t.setTypeface(tf(true));
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(12), 0, dp(2));
        box.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(ltr ? 13 : 16));
        v.setTextColor(Color.WHITE);
        v.setTextDirection(ltr ? View.TEXT_DIRECTION_LTR : View.TEXT_DIRECTION_RTL);
        v.setGravity(Gravity.CENTER);
        v.setLineSpacing(0f, 1.1f);
        box.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void showAbout() {
        ScrollView sv = new ScrollView(this);
        sv.setFocusable(true);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(16), dp(4), dp(16), dp(8));
        aboutRow(box, "الإصدار", Updater.currentName(this) + "   (build " + Updater.currentCode(this) + ")", false);
        aboutRow(box, "حقوق النشر", "© Moh-F — جميع الحقوق محفوظة", false);
        aboutRow(box, "بيانات الطقس", "Open-Meteo.com (CC BY 4.0)", false);
        aboutRow(box, "أوقات الصلاة", "صفحة المسجد على Mawaqit فقط (بدون أي مصدر بديل)", false);
        aboutRow(box, "الخطوط", "Tajawal · Almarai · Amiri · Scheherazade · Lalezar (OFL)", false);
        aboutRow(box, "الصفحة", url, true);
        aboutRow(box, "ملف السجل", AppLog.file() != null ? AppLog.file().getAbsolutePath() : "—", true);
        sv.addView(box);
        dialog("Mawaqit Home").centered().setView(sv).setPositiveButton("حسناً", null).show();
    }

    private TextView addressView(String addr) {
        TextView a = new TextView(this);
        a.setTextColor(acc());
        a.setTypeface(Typeface.DEFAULT_BOLD);
        a.setTextDirection(View.TEXT_DIRECTION_LTR);
        a.setGravity(Gravity.CENTER);
        a.setIncludeFontPadding(true);
        a.setText(addr);
        fitOneLine(a, addr, fs(15));
        a.setPadding(0, dp(6), 0, dp(10));
        return a;
    }

    private ImageView qrView(String data) {
        ImageView qr = new ImageView(this);
        try {
            com.google.zxing.common.BitMatrix m = new com.google.zxing.qrcode.QRCodeWriter().encode(data,
                    com.google.zxing.BarcodeFormat.QR_CODE, 400, 400);
            Bitmap bm = Bitmap.createBitmap(400, 400, Bitmap.Config.RGB_565);
            for (int x = 0; x < 400; x++)
                for (int y = 0; y < 400; y++) bm.setPixel(x, y, m.get(x, y) ? Color.BLACK : Color.WHITE);
            qr.setImageBitmap(bm);
        } catch (Exception e) {
            AppLog.error("QR", "qr failed", e);
        }
        return qr;
    }

    private final PhoneServer phoneSrv = new PhoneServer();

    private static String newToken() {
        return Long.toString(Math.abs(new java.security.SecureRandom().nextLong()), 36).substring(0, 6);
    }

    /** Dialog with a QR code + address (own line) for a phone/laptop on the same network. */
    private Dlg qrDialog(String title, String msg, String addr, String okLabel, final Runnable onClose) {
        return qrDialog(title, msg, addr, okLabel, onClose, "إلغاء", onClose);
    }

    private Dlg qrDialog(String title, String msg, String addr, String okLabel, final Runnable onOk,
                         String noLabel, final Runnable onNo) {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(8), 0, dp(8), dp(4));
        box.addView(addressView(addr));                         // the address first: always visible
        box.addView(qrView(addr), new LinearLayout.LayoutParams(dp(170), dp(170)));
        TextView t = text(12, false);
        t.setSingleLine(false);
        t.setText(msg);
        t.setGravity(Gravity.CENTER);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        box.addView(t);
        sv.addView(box);
        DlgBuilder b = dialog(title).setView(sv);
        b.setPositiveButton(okLabel, (d, w) -> {
            phoneSrv.stop();
            if (onOk != null) onOk.run();
        });
        b.setNegativeButton(noLabel, (d, w) -> {
            phoneSrv.stop();
            if (onNo != null) onNo.run();
        });
        Dlg d = b.create();
        d.show();
        return d;
    }

    /** Type text on a phone/laptop instead of the remote: QR code -> small web form -> text arrives here. */
    private void phoneInput(final String title, final String initial, final TextCb cb) {
        final String ip = localIp();
        if (ip == null) {
            toast("لا توجد شبكة محلية — أدخل النص يدوياً");
            return;
        }
        final String token = newToken();
        final String addr = "http://" + ip + ":8767/" + token;
        final Dlg[] dh = new Dlg[1];
        boolean ok = phoneSrv.start(8767, (m, path, body) -> {
            if (!path.startsWith("/" + token)) return new PhoneServer.Resp(404, "text/plain", new byte[0]);
            if (m.equals("POST")) {
                String txt = "";
                try {
                    for (String kv : new String(body, "UTF-8").split("&"))
                        if (kv.startsWith("t=")) txt = urlDecode(kv.substring(2));
                } catch (Exception ignored) {
                }
                final String ft = txt.trim();
                runOnUiThread(() -> {
                    phoneSrv.stop();
                    try {
                        if (dh[0] != null) dh[0].dismiss();
                    } catch (Exception ignored) {
                    }
                    cb.on(ft);
                });
                return PhoneServer.Resp.html("<h2>✓ وصل النص إلى الشاشة</h2>");
            }
            return PhoneServer.Resp.html("<h2>" + esc(title) + "</h2><form method=post action='/" + token + "'>"
                    + "<textarea name=t rows=6 style='width:100%;direction:ltr;font-size:18px'>" + esc(initial)
                    + "</textarea><p><button style='font-size:22px;padding:12px 28px'>💾 إرسال إلى الشاشة</button></p></form>");
        });
        if (!ok) {
            toast("تعذّر تشغيل الخادم");
            return;
        }
        handler.postDelayed(phoneSrv::stop, 10L * 60 * 1000);
        dh[0] = qrDialog(title, "امسح الرمز بالجوال (نفس الواي فاي) أو افتح العنوان، اكتب النص ثم اضغط «إرسال».",
                addr, "إغلاق", null);
    }

    /** Screen capture of the launcher, shared through a QR code to a phone / laptop. */
    private void shareScreenshot() {
        shareScreenshot(900L);
    }

    /** delay: time to let the person open the menu they want captured (menus are included in the picture). */
    private void shareScreenshot(long delayMs) {
        final String ip = localIp();
        if (ip == null) {
            toast("لا توجد شبكة محلية");
            return;
        }
        toast(delayMs > 2000 ? "افتح القائمة المطلوبة — سيُلتقط المشهد بعد " + (delayMs / 1000) + " ثوانٍ"
                : "سيُلتقط المشهد بعد لحظة…");
        handler.postDelayed(() -> {
            try {
                int w = root.getWidth(), h = root.getHeight();
                Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(bm);
                cv.drawColor(Color.BLACK);
                String info = "";
                // 1) our own background underneath (the WebView cannot be drawn with its pictures/videos)
                if (videoBox != null && videoBox.getVisibility() == View.VISIBLE && vcur >= 0
                        && vtv[vcur] != null && vtv[vcur].isAvailable()) {
                    Bitmap vb = vtv[vcur].getBitmap();
                    if (vb != null) {
                        cv.drawBitmap(vb, (w - vb.getWidth()) / 2f, (h - vb.getHeight()) / 2f, null);
                        info += " video";
                    }
                } else if (bgEnabled() && !bgVideo() && bgFile().exists()) {
                    android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                    o.inSampleSize = 2;
                    Bitmap img = android.graphics.BitmapFactory.decodeFile(bgFile().getAbsolutePath(), o);
                    if (img != null) {
                        float sc = Math.max(w / (float) img.getWidth(), h / (float) img.getHeight());
                        cv.save();
                        cv.translate((w - img.getWidth() * sc) / 2f, (h - img.getHeight() * sc) / 2f);
                        cv.scale(sc, sc);
                        cv.drawBitmap(img, 0, 0, null);
                        cv.restore();
                        cv.drawColor(Color.argb(Math.round(2.55f * Math.max(0, Math.min(85, prefs.getInt("bg_dim", 35)))), 0, 0, 0));
                        img.recycle();
                        info += " image";
                    }
                }
                // 2) the launcher itself (the WebView is drawn separately so a solid page colour can be detected)
                Bitmap wb = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas wc = new Canvas(wb);
                android.graphics.drawable.Drawable bgd = root.getBackground();
                root.setBackground(null);
                root.draw(wc);
                root.setBackground(bgd);
                int opaque = 0, n = 0;
                for (int y = 20; y < h; y += Math.max(1, h / 12))
                    for (int x = 20; x < w; x += Math.max(1, w / 16)) {
                        n++;
                        if ((wb.getPixel(x, y) >>> 24) > 250) opaque++;
                    }
                AppLog.info("SHOT", "bg layers:" + info + "; launcher layer opaque samples " + opaque + "/" + n);
                cv.drawBitmap(wb, 0, 0, null);
                wb.recycle();
                // 3) the open menu / dialog, if any
                Dlg td = topDlg;
                if (td != null && td.isShowing() && td.getWindow() != null) {
                    View dv = td.getWindow().getDecorView();
                    int[] loc = new int[2];
                    int[] rl = new int[2];
                    dv.getLocationOnScreen(loc);
                    root.getLocationOnScreen(rl);
                    cv.save();
                    cv.translate(loc[0] - rl[0], loc[1] - rl[1]);
                    dv.draw(cv);
                    cv.restore();
                }
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                bm.compress(Bitmap.CompressFormat.JPEG, 92, bo);
                bm.recycle();
                final byte[] jpg = bo.toByteArray();
                final String token = newToken();
                final String addr = "http://" + ip + ":8767/" + token;
                boolean ok = phoneSrv.start(8767, (m, path, body) -> {
                    if (!path.startsWith("/" + token)) return new PhoneServer.Resp(404, "text/plain", new byte[0]);
                    if (path.endsWith(".jpg")) return new PhoneServer.Resp(200, "image/jpeg", jpg);
                    return PhoneServer.Resp.html("<h2>لقطة الشاشة</h2><img src='/" + token
                            + "/screen.jpg' style='width:100%'><p><a download='mawaqit-screen.jpg' href='/" + token
                            + "/screen.jpg' style='font-size:22px'>⬇ تنزيل الصورة</a></p>");
                });
                if (!ok) {
                    toast("تعذّر تشغيل الخادم");
                    return;
                }
                handler.postDelayed(phoneSrv::stop, 10L * 60 * 1000);
                pendingReturn = null;
                qrDialog("لقطة الشاشة", "امسح الرمز بالجوال أو الكمبيوتر (نفس الواي فاي) لعرض الصورة وتنزيلها. "
                        + "ينتهي الرابط بعد 10 دقائق.", addr, "تم", null);
            } catch (Throwable e) {
                AppLog.error("SHOT", "screenshot failed", e);
                toast("تعذّر التقاط الصورة");
            }
        }, delayMs);
    }

    private void promptText(String title, String hint, String initial, final TextCb onOk) {
        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        et.setHint(hint);
        if (initial.startsWith("http") || hint.startsWith("http") || hint.contains("/")) {
            et.setTextDirection(View.TEXT_DIRECTION_LTR);
            et.setGravity(Gravity.LEFT);
        }
        et.setText(initial);
        et.setSelection(et.getText().length());
        final String pTitle = title;
        dialog(title).setView(et)
                .setPositiveButton("حفظ", (d, w) -> onOk.on(et.getText().toString().trim()))
                .setNeutralButton("📱 من الجوال", (d, w) -> phoneInput(pTitle, et.getText().toString(), onOk))
                .setNegativeButton("إلغاء", null).show();
    }

    // ------------------------------------------------------------------ Countdown card

    private static final String[] HIJRI_MONTHS = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};

    private LinearLayout cdCard;
    private final List<TextView> cdLab = new ArrayList<>(), cdVal = new ArrayList<>();
    private String cdKeys = "";

    private int csc(float v) {
        return Math.round(v * unit() * prefs.getInt("cd_size", 100) / 100f);
    }

    private static final String[] CD_COL_NAMES = {"ذهبي", "أبيض", "أخضر فاتح", "أزرق فاتح", "برتقالي", "وردي", "رمادي", "لون الواجهة"};
    private static final int[] CD_COLS = {0xFFF4C95D, 0xFFFFFFFF, 0xFF7BE0A4, 0xFF8FD3FF, 0xFFFFB066, 0xFFFF8FA3, 0xFFBDBDBD, 0};
    private static final String[] CD_BG_NAMES = {"حسب لون الواجهة (متدرّج)", "أسود", "أخضر داكن", "أزرق داكن", "بنفسجي داكن", "رمادي داكن"};
    private static final int[] CD_BGS = {0, 0xFF000000, 0xFF0B2A1C, 0xFF0B1B3F, 0xFF241238, 0xFF222222};

    private int cdCol(String key, int def) {
        int i = Math.max(0, Math.min(CD_COLS.length - 1, prefs.getInt(key, def)));
        return CD_COLS[i] == 0 ? acc() : CD_COLS[i];
    }

    private float cdPct(String key) {
        return Math.max(30, Math.min(300, prefs.getInt(key, 100))) / 100f;
    }

    /** Label = small icon + gap + text; icon size and gap are adjustable, the icon can be hidden. */
    private CharSequence cdLabel(String raw) {
        int sp = raw.indexOf(' ');
        if (sp <= 0 || sp > 4) return raw;
        String icon = raw.substring(0, sp), txt = raw.substring(sp + 1);
        if (!prefs.getBoolean("cd_icon_show", true)) return txt;
        final int gapPx = fine("cd_f_icg", csc(4));
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(icon);
        sb.setSpan(new android.text.style.RelativeSizeSpan(cdPct("cd_icon_pct")), 0, icon.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int st = sb.length();
        sb.append(" ");
        sb.setSpan(new android.text.style.ReplacementSpan() {
            @Override public int getSize(android.graphics.Paint pp, CharSequence t, int a, int b,
                                         android.graphics.Paint.FontMetricsInt fm) { return Math.max(0, gapPx); }
            @Override public void draw(Canvas c, CharSequence t, int a, int b, float x, int top, int y, int bt,
                                       android.graphics.Paint pp) { }
        }, st, st + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(txt);
        return sb;
    }

    /** Every digit gets the same cell width, so counting seconds never makes the text jiggle. */
    private static CharSequence tabDigits(CharSequence src) {
        StringBuilder wrapped = new StringBuilder();
        boolean inRun = false;
        for (int i = 0; i < src.length(); i++) {                    // digit runs are forced left-to-right: "59" stays "59"
            char ch = src.charAt(i);
            boolean dg = ch >= '0' && ch <= '9';
            if (dg && !inRun) wrapped.append('\u202A');
            if (!dg && inRun) wrapped.append('\u202C');
            inRun = dg;
            wrapped.append(ch);
        }
        if (inRun) wrapped.append('\u202C');
        android.text.SpannableString sp = new android.text.SpannableString(wrapped);
        for (int i = 0; i < sp.length(); i++) {
            char c = sp.charAt(i);
            if (c >= '0' && c <= '9') {
                sp.setSpan(new android.text.style.ReplacementSpan() {
                    @Override public int getSize(android.graphics.Paint p, CharSequence t, int a, int b,
                                                 android.graphics.Paint.FontMetricsInt fm) {
                        if (fm != null) {
                            android.graphics.Paint.FontMetricsInt pf = p.getFontMetricsInt();
                            fm.ascent = pf.ascent; fm.descent = pf.descent; fm.top = pf.top; fm.bottom = pf.bottom;
                        }
                        return Math.round(cell(p));
                    }

                    @Override public void draw(Canvas cv, CharSequence t, int a, int b, float x, int top, int y, int bt,
                                               android.graphics.Paint p) {
                        float w = p.measureText(t, a, b);
                        cv.drawText(t, a, b, x + (cell(p) - w) / 2f, y, p);
                    }

                    private float cell(android.graphics.Paint p) {
                        float m = 0f;
                        for (char d = '0'; d <= '9'; d++) m = Math.max(m, p.measureText(String.valueOf(d)));
                        return m;
                    }
                }, i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return sp;
    }

    private int cdRowW() {
        if (cdAlone) return csc(130f * Math.max(1f, Math.min(200, prefs.getInt("font_pct", 100)) / 100f * cdPct("cd_lab_pct")));
        return csc(230f * Math.max(40, Math.min(300, prefs.getInt("cd_w", 100))) / 100f);
    }

    private int cdAlignGravity() {
        int al = prefs.getInt("cd_align", 1);
        return al == 0 ? Gravity.RIGHT : al == 2 ? Gravity.LEFT : Gravity.CENTER_HORIZONTAL;
    }

    private int[] gregToHijri(Calendar c, int adjDays) { return Hijri.of(c, adjDays); }

    private long hijriToMillis(int y, int m, int d, int adjDays) { return Hijri.millis(y, m, d, adjDays); }

    private String hijriToday() {
        int[] h = gregToHijri(Calendar.getInstance(), prefs.getInt("hijri_adj", 0));
        return h[2] + " " + HIJRI_MONTHS[Math.max(1, Math.min(12, h[1])) - 1] + " " + h[0] + " هـ";
    }

    /** Next 1st/10th of a Hijri month strictly in the future (millis). */
    private long nextHijri(int month, int day) {
        return Hijri.next(month, day, prefs.getInt("hijri_adj", 0), System.currentTimeMillis());
    }

    private String remaining(long target, boolean full) {
        Calendar now = Calendar.getInstance(), tgt = Calendar.getInstance();
        tgt.setTimeInMillis(target);
        if (!tgt.after(now)) return "—";
        int months = 0;
        Calendar t = (Calendar) now.clone();
        while (months < 24) {
            Calendar t2 = (Calendar) t.clone();
            t2.add(Calendar.MONTH, 1);
            if (t2.after(tgt)) break;
            t = t2;
            months++;
        }
        long ms = tgt.getTimeInMillis() - t.getTimeInMillis();
        long days = ms / 86_400_000L, hrs = ms / 3_600_000L % 24, mins = ms / 60_000L % 60, secs = ms / 1000L % 60;
        if (!full) return pad2(days * 24 + hrs) + " ساعة  " + pad2(mins) + " دقيقة";
        return (months > 0 ? months + " شهر  " : "") + days + " يوم\n" + pad2(hrs) + " ساعة  " + pad2(mins) + " دقيقة  "
                + pad2(secs) + " ثانية";
    }

    /** Two digits always ("07"), so a count never changes its width while it runs. */
    private static String pad2(long v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    private long nextPrayer(int idx) {
        if (idx < 0 || idx > 4) return 0L;
        long now = System.currentTimeMillis();
        Calendar firstDay = Calendar.getInstance();
        firstDay.set(Calendar.HOUR_OF_DAY, 0);
        firstDay.set(Calendar.MINUTE, 0);
        firstDay.set(Calendar.SECOND, 0);
        firstDay.set(Calendar.MILLISECOND, 0);
        // Search dated mosque rows, not a copied time from today, for up to eight days.
        for (int offset = 0; offset <= 8; offset++) {
            int[] times = WakeScheduler.loadFor(prefs, offset);
            if (times == null) continue;
            Calendar target = (Calendar) firstDay.clone();
            target.add(Calendar.DAY_OF_YEAR, offset);
            target.add(Calendar.MINUTE, times[idx]);
            long at = target.getTimeInMillis();
            if (at > now) return at;
        }
        return 0L;
    }

    /** Ramadan mode right now (null = it is not on), looked up once a minute and after a change. */
    private Ramadan ram;
    private String ramKey = "";
    private long ramMinute = -1L;

    /** The countdown to Iftar / Imsak shows although the countdown card is off. */
    private boolean ramCard() { return ram != null && prefs.getBoolean("ram_cd", false); }

    private void ramUpdate(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now / 60_000L == ramMinute) return;
        ramMinute = now / 60_000L;
        ram = Ramadan.now(prefs, now);
        String key = ram == null ? "" : ram.imsak + "/" + ram.iftar;
        if (key.equals(ramKey)) return;
        ramKey = key;
        AppLog.info("RAMADAN", ram == null ? "mode off" : "mode on, imsak " + Ramadan.hm(ram.imsak) + ", iftar " + Ramadan.hm(ram.iftar));
        if (pageOk) applyPageCss();
    }

    private String[] ramRow() {
        return new String[]{ram.iftarNext ? "iftar" : "imsak", ram.iftarNext ? "🌙 باقي على الإفطار" : "🌙 باقي على الإمساك",
                remaining(ram.at, false), "0"};
    }

    /** {key, label, value, full?"1":"0"} for every row that should be shown now. */
    private List<String[]> cdRows() {
        List<String[]> r = new ArrayList<>();
        int adj = prefs.getInt("hijri_adj", 0);
        int hm = gregToHijri(Calendar.getInstance(), adj)[1];
        if (ram != null && ram.at > 0) r.add(ramRow());
        if (prefs.getBoolean("cd_ramadan", true) && hm != 9)
            r.add(new String[]{"ram", "🌙 باقي على رمضان", remaining(nextHijri(9, 1), true), "1"});
        if (prefs.getBoolean("cd_fitr", true))
            r.add(new String[]{"fitr", "🎉 باقي على عيد الفطر", remaining(nextHijri(10, 1), true), "1"});
        if (prefs.getBoolean("cd_adha", true))
            r.add(new String[]{"adha", "🐑 باقي على عيد الأضحى", remaining(nextHijri(12, 10), true), "1"});
        boolean showPray = ram == null && (!prefs.getBoolean("cd_pray_ramadan", true) || hm == 9);
        if (showPray && prefs.getBoolean("cd_fajr", true) && nextPrayer(0) > 0)
            r.add(new String[]{"fajr", "🌅 باقي للفجر", remaining(nextPrayer(0), false), "0"});
        if (showPray && prefs.getBoolean("cd_maghrib", true) && nextPrayer(3) > 0)
            r.add(new String[]{"mag", "🌇 باقي للمغرب", remaining(nextPrayer(3), false), "0"});
        occRows(r);
        try {
            JSONArray ev = new JSONArray(prefs.getString("cd_events", "[]"));
            for (int i = 0; i < ev.length(); i++) {
                JSONObject o = ev.getJSONObject(i);
                if (o.optLong("ts") > System.currentTimeMillis() && o.optBoolean("on", true))
                    r.add(new String[]{"ev" + o.optLong("id"), "⏳ " + o.optString("t"), remaining(o.optLong("ts"), true), "1"});
            }
        } catch (Exception ignored) {
        }
        return r;
    }

    private void buildCdCard() {
        cdCard = new LinearLayout(this);
        cdCard.setOrientation(LinearLayout.VERTICAL);
        cdCard.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        cdCard.setVisibility(View.GONE);
        shiftLayer.addView(cdCard, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT));
        handler.post(cdTick);
    }

    private final Runnable cdTick = new Runnable() {
        @Override
        public void run() {
            if (destroyed) return;
            try {
                cdUpdate();
            } catch (Exception e) {
                AppLog.error("COUNTDOWN", "update failed", e);
            }
            try {
                syncAfterIdle();                                          // settings from another device, once idle
                nightUpdate();
                occRemind();
            } catch (Exception e) {
                AppLog.error("NIGHT", "update failed", e);
            }
            try {
                moonUpdate(false);
            } catch (Exception e) {
                AppLog.error("MOON", "update failed", e);
            }
            try {
                preUpdate();
            } catch (Exception e) {
                AppLog.error("PRE", "update failed", e);
            }
            try {
                quranNoticeUpdate();
            } catch (Exception e) {
                AppLog.error("NOTICE", "update failed", e);
            }
            handler.postDelayed(this, 1000L);
        }
    };

    /** The card holds only the countdown to Iftar or Imsak: large "05:48", to be read from across the room. */
    private boolean cdAlone;

    private static String hoursLeft(long at) {
        return hm((int) Math.max(0L, (at - System.currentTimeMillis() + 59_999L) / 60_000L));
    }

    private void cdUpdate() {
        if (cdCard == null) return;
        ramUpdate(false);
        List<String[]> rows = prefs.getBoolean("cd_show", false) ? cdRows() : new ArrayList<String[]>();
        cdAlone = rows.isEmpty() && ramCard() && ram.at > 0;
        if (cdAlone) rows.add(new String[]{"alone", ramRow()[1], hoursLeft(ram.at), "0"});
        if (rows.isEmpty()) {
            boolean was = cdCard.getVisibility() == View.VISIBLE;
            cdCard.setVisibility(View.GONE);
            cdKeys = "";
            if (was) positionCd();                                    // the others take its room
            return;
        }
        StringBuilder keys = new StringBuilder();
        for (String[] r : rows) keys.append(r[0]).append(',');
        boolean rebuilt = false;
        if (!keys.toString().equals(cdKeys) || cdLab.size() != rows.size()) {
            cdKeys = keys.toString();
            cdCard.removeAllViews();
            cdLab.clear();
            cdVal.clear();
            cdCard.setPadding(fine("cd_f_pl", csc(10)), fine("cd_f_pt", csc(8)),
                    fine("cd_f_pr", csc(10)), fine("cd_f_pb", csc(8)));
            cdCard.setGravity(cdAlignGravity() | Gravity.CENTER_VERTICAL);
            final boolean sep = prefs.getBoolean("cd_sep", false);
            for (String[] r : rows) {
                if (sep && !cdLab.isEmpty()) {
                    View line = new View(this);
                    int a = Math.max(0, Math.min(100, prefs.getInt("cd_sep_a", 60)));
                    line.setBackgroundColor(withAlpha(cdCol("cd_sep_col", 0), a * 255 / 100));
                    int th = Math.max(1, Math.round(Math.max(1, prefs.getInt("cd_sep_th", 1)) * getResources().getDisplayMetrics().density / 2f));
                    int lw = Math.round(cdRowW() * Math.max(10, Math.min(100, prefs.getInt("cd_sep_len", 100))) / 100f);
                    LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(lw, th);
                    sl.topMargin = fine("cd_f_sep1", csc(3));
                    sl.bottomMargin = fine("cd_f_sep2", csc(3));
                    sl.gravity = Gravity.CENTER_HORIZONTAL;
                    cdCard.addView(line, sl);
                }
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setGravity(cdAlignGravity());
                TextView lab = text(11, true);
                lab.setTextColor(cdCol("cd_lab_col", 0));
                lab.setSingleLine(true);
                lab.setIncludeFontPadding(false);
                lab.setTextDirection(View.TEXT_DIRECTION_RTL);
                lab.setGravity(cdAlignGravity());
                lab.setTypeface(prefs.getBoolean("cd_lab_bold", true) ? tf(true) : tf(false));
                TextView val = text(15, true);
                val.setTextColor(cdCol("cd_val_col", 1));
                val.setSingleLine(false);
                val.setIncludeFontPadding(false);
                val.setMaxLines("1".equals(r[3]) ? 2 : 1);
                val.setTextDirection(View.TEXT_DIRECTION_RTL);
                val.setGravity(cdAlignGravity());
                val.setTypeface(prefs.getBoolean("cd_val_bold", true) ? tf(true) : tf(false));
                val.setLineSpacing(fine("cd_f_vls", 0), 1f);
                cdScaleFonts(lab, val);
                lab.setText(cdLabel(r[1]));
                row.addView(lab, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                vp.topMargin = fine("cd_f_lv", csc(2));
                row.addView(val, vp);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(cdRowW(),
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.topMargin = cdLab.isEmpty() || sep ? 0 : fine("cd_f_rows", csc(6));
                rp.gravity = cdAlignGravity();
                cdCard.addView(row, rp);
                cdLab.add(lab);
                cdVal.add(val);
            }
            applyCdStyle();
            rebuilt = true;
        }
        for (int i = 0; i < rows.size() && i < cdVal.size(); i++) {
            cdVal.get(i).setText(tabDigits(rows.get(i)[2]));
        }
        cdCard.setVisibility(View.VISIBLE);
        if (rebuilt) {
            positionCd();
            applyCdVis(false);
        }
    }

    private void cdScaleFonts(TextView lab, TextView val) {
        float k = Math.max(60, Math.min(200, prefs.getInt("font_pct", 100))) / 100f;
        lab.setTextSize(TypedValue.COMPLEX_UNIT_PX, csc(11) * k * cdPct("cd_lab_pct"));
        val.setTextSize(TypedValue.COMPLEX_UNIT_PX, csc(cdAlone ? 32 : 15) * k * cdPct("cd_val_pct"));
    }

    private void applyCdStyle() {
        if (cdCard == null) return;
        int a = Math.max(0, Math.min(100, prefs.getInt("cd_alpha", 55)));
        int c0 = paletteColors()[0], c1 = paletteColors()[1];
        int bi = Math.max(0, Math.min(CD_BGS.length - 1, prefs.getInt("cd_bg", 0)));
        if (CD_BGS[bi] != 0) { c0 = CD_BGS[bi]; c1 = CD_BGS[bi]; }
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{((a * 255 / 100) << 24) | (c0 & 0xFFFFFF), ((a * 255 / 100) << 24) | (c1 & 0xFFFFFF)});
        int bw = prefs.getInt("cd_border", 1);
        if (bw > 0) bg.setStroke(Math.max(1, dp(bw)), withAlpha(cdCol("cd_border_col", 0), a * 90 / 100 * 255 / 100));
        bg.setCornerRadius(csc(prefs.getInt("cd_radius", 16)));
        cdCard.setBackground(bg);
    }

    private void positionCd() {
        if (portrait()) {
            placePortraitCards();
            return;
        }
        positionMoon();
        if (cdCard == null || sizeW <= 0 || (wideGrid() && !moved("cd"))) return;
        freeCard(cdCard, ViewGroup.LayoutParams.WRAP_CONTENT);
        cdCard.measure(View.MeasureSpec.makeMeasureSpec(sizeW, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(sizeH, View.MeasureSpec.AT_MOST));
        int cw = cdCard.getMeasuredWidth(), ch = cdCard.getMeasuredHeight();
        int mL = fine("cd_f_ml", wsc(14)), mR = fine("cd_f_mr", wsc(14)), mT = fine("cd_f_mt", wsc(14)), mB = fine("cd_f_mb", wsc(14));
        int region = topH > 0 ? topH : sizeH;
        float tx = mL + Math.max(0, sizeW - cw - mL - mR) * prefs.getInt("cd_x", 0) / 100f;
        float ty = mT + Math.max(0, region - ch - mT - mB) * prefs.getInt("cd_y", 0) / 100f;
        cdCard.setTranslationX(tx);
        cdCard.setTranslationY(ty);
    }

    private void applyCdVis(boolean animate) {
        applyMoonVis(animate);
        if (cdCard == null) return;
        boolean visible = cardsVisible();
        int pcl = prefs.getInt("sv_clear", 0);
        float full = (stage >= 1 && stage <= 2 && pcl > 0) ? 1f - pcl / 100f : 1f;
        cdCard.animate().alpha(visible ? full : 0f).setDuration(animate ? ms(600L) : 0L).start();
    }

    private void cdRefreshNow() {
        cdKeys = "";
        cdUpdate();
        positionCd();
    }

    private void showCountdownSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showCountdownSettings;
        final String[][] tg = {{"cd_show", "⏳  بطاقة العدّادات", "0"}, {"cd_ramadan", "🌙  العدّاد لرمضان", "1"},
                {"cd_fitr", "🎉  العدّاد لعيد الفطر", "1"}, {"cd_adha", "🐑  العدّاد لعيد الأضحى", "1"},
                {"cd_fajr", "🌅  العدّاد للفجر (السحور)", "1"}, {"cd_maghrib", "🌇  العدّاد للمغرب (الإفطار)", "1"},
                {"cd_pray_ramadan", "🕌  عدّادا الفجر والمغرب في رمضان فقط", "1"}};
        for (final String[] t : tg) {
            l.add(t[1] + ":  " + onOff(prefs.getBoolean(t[0], "1".equals(t[2]))));
            a.add(() -> {
                prefs.edit().putBoolean(t[0], !prefs.getBoolean(t[0], "1".equals(t[2]))).apply();
                cdRefreshNow();
                showCountdownSettings();
            });
        }
        l.add("📅  التاريخ الهجري اليوم:  " + hijriToday() + "   (تصحيح: " + prefs.getInt("hijri_adj", 0) + " يوم)");
        a.add(() -> choice("تصحيح التاريخ الهجري (إن اختلف عن إعلان بلدك)",
                new String[]{"−2 يوم", "−1 يوم", "بلا تصحيح", "+1 يوم", "+2 يوم"}, prefs.getInt("hijri_adj", 0) + 2, i -> {
                    prefs.edit().putInt("hijri_adj", i - 2).apply();
                    cdRefreshNow();
                    showCountdownSettings();
                }, back));
        l.add("➕  إضافة حدث (عنوان وتاريخ)");
        a.add(() -> promptText("عنوان الحدث", "مثال: سفر، عيد ميلاد", "", title -> promptText(
                "تاريخ ووقت الحدث بالصيغة: 2026-12-31 20:00", "2026-12-31 20:00", "", v -> {
                    try {
                        java.util.Date d = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).parse(v.trim());
                        JSONArray ev = new JSONArray(prefs.getString("cd_events", "[]"));
                        ev.put(new JSONObject().put("id", System.currentTimeMillis()).put("t", title.trim())
                                .put("ts", d.getTime()).put("on", true));
                        prefs.edit().putString("cd_events", ev.toString()).apply();
                        cdRefreshNow();
                    } catch (Exception e) {
                        toast("الصيغة غير صحيحة — اكتب مثل 2026-12-31 20:00");
                    }
                    showCountdownSettings();
                })));
        try {
            final JSONArray ev = new JSONArray(prefs.getString("cd_events", "[]"));
            for (int i = 0; i < ev.length(); i++) {
                final JSONObject o = ev.getJSONObject(i);
                final int idx = i;
                l.add("🗑  " + o.optString("t") + "  —  " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",
                        java.util.Locale.US).format(new java.util.Date(o.optLong("ts"))) + "  (اضغط للحذف)");
                a.add(() -> {
                    try {
                        JSONArray out = new JSONArray();
                        for (int k = 0; k < ev.length(); k++) if (k != idx) out.put(ev.get(k));
                        prefs.edit().putString("cd_events", out.toString()).apply();
                    } catch (Exception ignored) {
                    }
                    cdRefreshNow();
                    showCountdownSettings();
                });
            }
        } catch (Exception ignored) {
        }
        l.add("↔  الإزاحة الأفقية:  " + prefs.getInt("cd_x", 0) + "%");
        a.add(() -> numberDialog("الإزاحة الأفقية (0 = يسار، 100 = يمين)", "cd_x", 0, 0, 100, "%", null,
                this::positionCd, back, back));
        l.add("↕  الإزاحة الرأسية:  " + prefs.getInt("cd_y", 0) + "%");
        a.add(() -> numberDialog("الإزاحة الرأسية (0 = أعلى، 100 = أسفل)", "cd_y", 0, 0, 100, "%", null,
                this::positionCd, back, back));
        l.add("🔲  حجم البطاقة:  " + prefs.getInt("cd_size", 100) + "%");
        a.add(() -> numberDialog("حجم بطاقة العدّادات", "cd_size", 100, 40, 220, "%", null, this::cdRefreshNow, back, back));
        l.add("🔆  شفافية البطاقة:  " + prefs.getInt("cd_alpha", 55) + "%");
        a.add(() -> numberDialog("شفافية البطاقة", "cd_alpha", 55, 0, 100, "%", null, this::applyCdStyle, back, back));
        l.add("🎨  الخطوط والألوان والمحاذاة");
        a.add(this::showCdFonts);
        l.add("🔣  الرموز (الأيقونات)");
        a.add(this::showCdIcons);
        l.add("➖  الخط الفاصل بين العدّادات");
        a.add(this::showCdSep);
        l.add("↔  المسافات والهوامش (داخلي وخارجي)");
        a.add(this::showCdSpacing);
        l.add("🖼  الإطار والخلفية والعرض");
        a.add(this::showCdFrame);
        l.add("↺  إعادة كل ضبط المظهر إلى التلقائي");
        a.add(() -> {
            SharedPreferences.Editor ed = prefs.edit();
            for (String k : new ArrayList<>(prefs.getAll().keySet()))
                if (k.startsWith("cd_f_") || k.equals("cd_lab_pct") || k.equals("cd_val_pct") || k.equals("cd_lab_col")
                        || k.equals("cd_val_col") || k.equals("cd_lab_bold") || k.equals("cd_val_bold") || k.equals("cd_align")
                        || k.startsWith("cd_icon") || k.startsWith("cd_sep") || k.equals("cd_w") || k.equals("cd_radius")
                        || k.equals("cd_border") || k.equals("cd_border_col") || k.equals("cd_bg")) ed.remove(k);
            ed.apply();
            cdRefreshNow();
            applyCdStyle();
            showCountdownSettings();
        });
        menu("⏳ العدّادات", l, a, this::backToGroup);
    }

    // --- countdown appearance: small generic helpers

    private Runnable styleLive;

    private void runStyleLive() {
        if (styleLive != null) styleLive.run();
        else {
            cdRefreshNow();
            applyCdStyle();
        }
    }

    private void cdNum(List<String> l, List<Runnable> a, String label, final String key, final int def, final int min,
                       final int max, final String unit, final Runnable back, final boolean fineKey) {
        l.add(label + ":  " + (prefs.contains(key) ? prefs.getInt(key, def) + unit : (fineKey ? "تلقائي (" + def + ")" : def + unit)));
        a.add(() -> numberDialog(label, key, def, min, max, unit, null, this::runStyleLive, back, back));
    }

    private void cdColor(List<String> l, List<Runnable> a, String label, final String key, final int def,
                         final String[] names, final Runnable back) {
        int cur = Math.max(0, Math.min(names.length - 1, prefs.getInt(key, def)));
        l.add(label + ":  " + names[cur]);
        a.add(() -> choice(label, names, Math.max(0, Math.min(names.length - 1, prefs.getInt(key, def))), i -> {
            prefs.edit().putInt(key, i).apply();
            runStyleLive();
            back.run();
        }, back));
    }

    private void cdToggle(List<String> l, List<Runnable> a, String label, final String key, final boolean def, final Runnable back) {
        l.add(label + ":  " + onOff(prefs.getBoolean(key, def)));
        a.add(() -> {
            prefs.edit().putBoolean(key, !prefs.getBoolean(key, def)).apply();
            runStyleLive();
            back.run();
        });
    }

    private void showCdFonts() {
        styleLive = null;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showCdFonts;
        cdNum(l, a, "حجم خط العنوان (باقي على…)", "cd_lab_pct", 100, 40, 300, "%", back, false);
        cdNum(l, a, "حجم خط الأرقام (المدّة)", "cd_val_pct", 100, 40, 300, "%", back, false);
        cdColor(l, a, "لون العنوان", "cd_lab_col", 0, CD_COL_NAMES, back);
        cdColor(l, a, "لون الأرقام", "cd_val_col", 1, CD_COL_NAMES, back);
        cdToggle(l, a, "خط العنوان عريض", "cd_lab_bold", true, back);
        cdToggle(l, a, "خط الأرقام عريض", "cd_val_bold", true, back);
        l.add("↔  محاذاة النص:  " + new String[]{"يمين", "وسط", "يسار"}[Math.max(0, Math.min(2, prefs.getInt("cd_align", 1)))]);
        a.add(() -> choice("محاذاة النص", new String[]{"يمين", "وسط", "يسار"}, prefs.getInt("cd_align", 1), i -> {
            prefs.edit().putInt("cd_align", i).apply();
            cdRefreshNow();
            back.run();
        }, back));
        menu("🎨 الخطوط والألوان", l, a, this::showCountdownSettings);
    }

    private void showCdIcons() {
        styleLive = null;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showCdIcons;
        cdToggle(l, a, "إظهار الرموز (🌙 🎉 🐑 …)", "cd_icon_show", true, back);
        cdNum(l, a, "حجم الرمز نسبةً للنص", "cd_icon_pct", 100, 40, 300, "%", back, false);
        cdNum(l, a, "المسافة بين الرمز والنص", "cd_f_icg", fineSteps(csc(4)), -20, 80, "", back, true);
        menu("🔣 الرموز", l, a, this::showCountdownSettings);
    }

    private void showCdSep() {
        styleLive = null;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showCdSep;
        cdToggle(l, a, "إظهار خط بين العدّادات", "cd_sep", false, back);
        cdNum(l, a, "سماكة الخط", "cd_sep_th", 1, 1, 16, "", back, false);
        cdNum(l, a, "طول الخط (من عرض العدّاد)", "cd_sep_len", 100, 10, 100, "%", back, false);
        cdNum(l, a, "شفافية الخط", "cd_sep_a", 60, 5, 100, "%", back, false);
        cdColor(l, a, "لون الخط", "cd_sep_col", 0, CD_COL_NAMES, back);
        cdNum(l, a, "المسافة فوق الخط", "cd_f_sep1", fineSteps(csc(3)), -20, 120, "", back, true);
        cdNum(l, a, "المسافة تحت الخط", "cd_f_sep2", fineSteps(csc(3)), -20, 120, "", back, true);
        menu("➖ الخط الفاصل", l, a, this::showCountdownSettings);
    }

    private void showCdSpacing() {
        styleLive = null;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showCdSpacing;
        l.add("— هامش داخلي (بين الحدّ والنص) —");
        a.add(back);
        cdNum(l, a, "داخلي: أعلى", "cd_f_pt", fineSteps(csc(8)), -20, 150, "", back, true);
        cdNum(l, a, "داخلي: أسفل", "cd_f_pb", fineSteps(csc(8)), -20, 150, "", back, true);
        cdNum(l, a, "داخلي: يسار", "cd_f_pl", fineSteps(csc(10)), -20, 150, "", back, true);
        cdNum(l, a, "داخلي: يمين", "cd_f_pr", fineSteps(csc(10)), -20, 150, "", back, true);
        l.add("— هامش خارجي (بين البطاقة وحافة الشاشة) —");
        a.add(back);
        cdNum(l, a, "خارجي: أعلى", "cd_f_mt", fineSteps(wsc(14)), 0, 300, "", back, true);
        cdNum(l, a, "خارجي: أسفل", "cd_f_mb", fineSteps(wsc(14)), 0, 300, "", back, true);
        cdNum(l, a, "خارجي: يسار", "cd_f_ml", fineSteps(wsc(14)), 0, 300, "", back, true);
        cdNum(l, a, "خارجي: يمين", "cd_f_mr", fineSteps(wsc(14)), 0, 300, "", back, true);
        l.add("— بين العناصر —");
        a.add(back);
        cdNum(l, a, "بين العنوان والأرقام", "cd_f_lv", fineSteps(csc(2)), -30, 100, "", back, true);
        cdNum(l, a, "بين سطري الأرقام (الأيام ↔ الساعات)", "cd_f_vls", 0, -30, 100, "", back, true);
        cdNum(l, a, "بين العدّادات (عند عدم وجود خط)", "cd_f_rows", fineSteps(csc(6)), -20, 150, "", back, true);
        menu("↔ المسافات والهوامش", l, a, this::showCountdownSettings);
    }

    private void showCdFrame() {
        styleLive = null;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showCdFrame;
        cdNum(l, a, "عرض البطاقة", "cd_w", 100, 40, 300, "%", back, false);
        cdNum(l, a, "استدارة الزوايا", "cd_radius", 16, 0, 60, "", back, false);
        cdNum(l, a, "سماكة الإطار (0 = بدون)", "cd_border", 1, 0, 10, "", back, false);
        cdColor(l, a, "لون الإطار", "cd_border_col", 0, CD_COL_NAMES, back);
        cdColor(l, a, "لون الخلفية", "cd_bg", 0, CD_BG_NAMES, back);
        menu("🖼 الإطار والخلفية", l, a, this::showCountdownSettings);
    }

    // ------------------------------------------------------------------ Silent / vibrate / do-not-disturb

    /** 0 = play normally, 1 = vibrate only, 2 = stay silent. TVs always play. */
    private int soundMode() {
        return soundMode(this);
    }

    static int soundMode(Context c) {
        if (!WakeScheduler.prefs(c).getBoolean("respect_ringer", true) || isTvDevice(c)) return 0;
        try {
            android.media.AudioManager am = (android.media.AudioManager) c.getSystemService(AUDIO_SERVICE);
            int rm = am.getRingerMode();
            boolean dnd = false;
            if (Build.VERSION.SDK_INT >= 23) {
                android.app.NotificationManager nm = (android.app.NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
                int f = nm.getCurrentInterruptionFilter();
                dnd = f != android.app.NotificationManager.INTERRUPTION_FILTER_ALL
                        && f != android.app.NotificationManager.INTERRUPTION_FILTER_UNKNOWN;
            }
            if (rm == android.media.AudioManager.RINGER_MODE_SILENT || dnd) return 2;
            if (rm == android.media.AudioManager.RINGER_MODE_VIBRATE) return 1;
        } catch (Exception e) {
            AppLog.error("SOUND", "ringer check failed", e);
        }
        return 0;
    }

    private void vibrateAlert() {
        try {
            android.os.Vibrator v = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) v.vibrate(new long[]{0, 700, 300, 700, 300, 700}, -1);
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------------ Moon (real phase, drawn on a lunar texture)

    private static final double SYNODIC = 29.530588853;
    private LinearLayout moonCard;
    private MoonView moonView;
    private TextView moonLabel;
    private Bitmap moonTex, moonImg;
    private String moonKey = "";

    /** Moon age in days since the last new moon (mean lunation; accurate to within about half a day). */
    private static double moonAge(long ms) {
        double jd = ms / 86400000.0 + 2440587.5;
        double d = (jd - 2451550.1) % SYNODIC;
        return d < 0 ? d + SYNODIC : d;
    }

    private static String moonPhaseName(double age) {
        if (age < 1.0 || age >= 28.5) return "محاق";
        if (age < 6.4) return "هلال متزايد";
        if (age < 8.4) return "تربيع أول";
        if (age < 13.8) return "أحدب متزايد";
        if (age < 15.8) return "بدر";
        if (age < 21.1) return "أحدب متناقص";
        if (age < 23.1) return "تربيع ثانٍ";
        return "هلال متناقص";
    }

    private static final String[] MOON_TINTS = {"طبيعي", "ذهبي دافئ", "فضي بارد", "أبيض ناصع", "عنبري (قرب الأفق)"};
    private static final float[][] MOON_TINT_RGB = {{1f, 1f, 1f}, {1.04f, 0.9f, 0.62f}, {0.9f, 0.96f, 1.06f},
            {1.08f, 1.08f, 1.08f}, {1.06f, 0.78f, 0.5f}};

    private final class MoonView extends View {
        final android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG
                | android.graphics.Paint.FILTER_BITMAP_FLAG);
        int disk;
        float lit;

        MoonView() {
            super(MainActivity.this);
        }

        int pad() {
            return Math.round(disk * 0.5f * Math.max(0, Math.min(200, prefs.getInt("moon_glow_size", 60))) / 100f);
        }

        @Override protected void onDraw(Canvas c) {
            if (moonImg == null) return;
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = disk / 2f;
            int g = Math.max(0, Math.min(100, prefs.getInt("moon_glow", 45)));
            if (g > 0 && pad() > 0) {
                int gc = wcol("moon_glow_col", 0xFFFFF4D6);
                int a0 = Math.round(g * 2.55f * (0.25f + 0.75f * lit));
                pt.setShader(new android.graphics.RadialGradient(cx, cy, r + pad(),
                        new int[]{withAlpha(gc, a0), withAlpha(gc, a0 / 3), withAlpha(gc, 0)},
                        new float[]{r / (r + pad()), (r + pad() * 0.35f) / (r + pad()), 1f}, android.graphics.Shader.TileMode.CLAMP));
                c.drawCircle(cx, cy, r + pad(), pt);
                pt.setShader(null);
            }
            c.drawBitmap(moonImg, cx - r, cy - r, pt);
        }
    }

    private int moonDisk() {
        return Math.max(dp(16), Math.round(unit() * 90f * Math.max(20, Math.min(400, prefs.getInt("moon_size", 100))) / 100f));
    }

    private void buildMoonCard() {
        moonCard = new LinearLayout(this);
        moonCard.setOrientation(LinearLayout.VERTICAL);
        moonCard.setGravity(Gravity.CENTER);
        moonCard.setVisibility(View.GONE);
        moonView = new MoonView();
        moonCard.addView(moonView);
        moonLabel = new TextView(this);
        moonLabel.setGravity(Gravity.CENTER);
        moonLabel.setTextDirection(View.TEXT_DIRECTION_RTL);
        moonLabel.setIncludeFontPadding(false);
        moonCard.addView(moonLabel);
        shiftLayer.addView(moonCard, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT));
        moonUpdate(true);
    }

    /** Renders the lit part of the textured disk like a sphere lit by the sun; the dark part keeps a faint earthshine. */
    private Bitmap renderMoon(int d, double phi, double rotDeg) {
        if (moonTex == null) {
            moonTex = android.graphics.BitmapFactory.decodeResource(getResources(), R.drawable.moon_tex);
            if (moonTex == null) return null;
        }
        Bitmap src = Bitmap.createScaledBitmap(moonTex, d, d, true);
        int[] px = new int[d * d];
        src.getPixels(px, 0, d, 0, 0, d, d);
        if (src != moonTex) src.recycle();
        float[] tint = MOON_TINT_RGB[Math.max(0, Math.min(MOON_TINT_RGB.length - 1, prefs.getInt("moon_tint", 0)))];
        float br = Math.max(20, Math.min(200, prefs.getInt("moon_bright", 100))) / 100f;
        float earth = Math.max(0, Math.min(60, prefs.getInt("moon_earth", 10))) / 100f;
        double sx = Math.sin(phi), sz = -Math.cos(phi), rot = Math.toRadians(rotDeg);
        double cr = Math.cos(rot), sr = Math.sin(rot);
        float half = d / 2f;
        for (int j = 0; j < d; j++) {
            for (int i = 0; i < d; i++) {
                double X = (i + 0.5 - half) / half, Y = -(j + 0.5 - half) / half;
                double r2 = X * X + Y * Y;
                int k = j * d + i;
                if (r2 > 1.0) {
                    px[k] = 0;
                    continue;
                }
                double Z = Math.sqrt(1 - r2);
                double Xr = X * cr + Y * sr;                      // the lit side can be tilted (crescent "boat" angle)
                double nd = Xr * sx + Z * sz;
                double lam = Math.max(0, nd), soft = Math.max(0, Math.min(1, (nd + 0.03) / 0.21));
                double I = 0.35 * lam + 0.65 * Math.pow(soft, 1.5);
                double f = (earth + (1 - earth) * I) * br;
                int c = px[k];
                int rr = (int) Math.min(255, ((c >> 16) & 255) * f * tint[0]);
                int gg = (int) Math.min(255, ((c >> 8) & 255) * f * tint[1]);
                int bb = (int) Math.min(255, (c & 255) * f * tint[2]);
                double edge = (1 - Math.sqrt(r2)) * half;          // one-pixel soft rim
                int al = edge >= 1 ? 255 : (int) Math.max(0, edge * 255);
                px[k] = (al << 24) | (rr << 16) | (gg << 8) | bb;
            }
        }
        return Bitmap.createBitmap(px, d, d, Bitmap.Config.ARGB_8888);
    }

    private void moonUpdate(boolean force) {
        if (moonCard == null) return;
        boolean on = prefs.getBoolean("moon_show", true);
        moonCard.setVisibility(on ? View.VISIBLE : View.GONE);
        if (!on) return;
        long now = System.currentTimeMillis();
        double age = moonAge(now);
        double phi = 2 * Math.PI * age / SYNODIC;
        int d = moonDisk();
        String key = d + "|" + Math.round(phi * 400) + "|" + prefs.getInt("moon_tint", 0) + "|" + prefs.getInt("moon_bright", 100)
                + "|" + prefs.getInt("moon_earth", 10) + "|" + prefs.getInt("moon_rot", 0);
        if (force || !key.equals(moonKey)) {
            moonKey = key;
            Bitmap b = renderMoon(d, phi, prefs.getInt("moon_rot", 0));
            if (b != null) {
                if (moonImg != null) moonImg.recycle();
                moonImg = b;
            }
            moonView.disk = d;
            moonView.lit = (float) ((1 - Math.cos(phi)) / 2);
            int box = d + 2 * moonView.pad();
            LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(box, box);
            moonView.setLayoutParams(vp);
            moonView.invalidate();
            styleMoonCard();
        }
        if (prefs.getBoolean("moon_label", true)) {
            int pct = (int) Math.round(100 * (1 - Math.cos(phi)) / 2);
            String t = moonPhaseName(age);
            if (prefs.getBoolean("moon_label_details", true) && !portrait())    // no room for it upright
                t += "\nعمره " + arDigits((int) Math.floor(age)) + " يوماً  •  مضاء " + arDigits(pct) + "٪";
            moonLabel.setText(t);
            moonLabel.setVisibility(View.VISIBLE);
        } else moonLabel.setVisibility(View.GONE);
        if (force) positionMoon();
    }

    private void styleMoonCard() {
        moonLabel.setTypeface(tf(true));
        moonLabel.setTextColor(wcol("moon_label_col", 0xFFF4E9C8));
        moonLabel.setTextSize(TypedValue.COMPLEX_UNIT_PX, unit() * 11f * Math.max(40, Math.min(300, prefs.getInt("moon_label_pct", 100))) / 100f);
        moonLabel.setLineSpacing(fine("moon_f_lls", 0), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = fine("moon_f_gap", -moonView.pad() + Math.round(unit() * 4));
        moonLabel.setLayoutParams(lp);
        if (prefs.getBoolean("moon_card", false)) {
            int a = Math.max(0, Math.min(100, prefs.getInt("moon_card_a", 45)));
            GradientDrawable g = new GradientDrawable();
            g.setColor(withAlpha(0xFF06120D, a * 255 / 100));
            g.setCornerRadius(dp(prefs.getInt("moon_card_r", 18)));
            g.setStroke(Math.max(1, dp(1)), withAlpha(0xFFF4C95D, a * 200 / 100));
            moonCard.setBackground(g);
        } else moonCard.setBackground(null);
        int pin = fine("moon_f_pad", Math.round(unit() * 6));
        moonCard.setPadding(pin, pin, pin, pin);
    }

    private void positionMoon() {
        if (portrait()) {
            placePortraitCards();
            return;
        }
        if (wideGrid()) placeWideCards();
        if (moonCard == null || sizeW <= 0 || moonCard.getVisibility() != View.VISIBLE || (wideGrid() && !moved("moon"))) return;
        freeCard(moonCard, ViewGroup.LayoutParams.WRAP_CONTENT);
        moonCard.measure(View.MeasureSpec.makeMeasureSpec(sizeW, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(sizeH, View.MeasureSpec.AT_MOST));
        int cw = moonCard.getMeasuredWidth(), ch = moonCard.getMeasuredHeight();
        int mL = fine("moon_f_ml", wsc(10)), mR = fine("moon_f_mr", wsc(10)), mT = fine("moon_f_mt", wsc(10)), mB = fine("moon_f_mb", wsc(10));
        int region = topH > 0 ? topH : sizeH;
        moonCard.setTranslationX(mL + Math.max(0, sizeW - cw - mL - mR) * prefs.getInt("moon_x", 3) / 100f);
        moonCard.setTranslationY(mT + Math.max(0, region - ch - mT - mB) * prefs.getInt("moon_y", 60) / 100f);
    }

    private void applyMoonVis(boolean animate) {
        if (moonCard == null) return;
        boolean visible = cardsVisible();
        int pcl = prefs.getInt("sv_clear", 0);
        float full = (stage >= 1 && stage <= 2 && pcl > 0) ? 1f - pcl / 100f : 1f;
        full *= Math.max(10, Math.min(100, prefs.getInt("moon_alpha", 100))) / 100f;
        moonCard.animate().alpha(visible ? full : 0f).setDuration(animate ? ms(600L) : 0L).start();
    }

    private final Runnable moonLive = () -> {
        moonUpdate(true);
        styleMoonCard();
        positionMoon();
        applyMoonVis(false);
    };

    private void showMoonSettings() {
        styleLive = moonLive;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showMoonSettings;
        double age = moonAge(System.currentTimeMillis());
        l.add("ℹ  الآن: " + moonPhaseName(age) + " — عمره " + arDigits((int) Math.floor(age)) + " يوماً");
        a.add(back);
        cdToggle(l, a, "إظهار القمر", "moon_show", true, back);
        l.add("— الموقع والحجم —");
        a.add(back);
        cdNum(l, a, "الإزاحة الأفقية", "moon_x", 3, 0, 100, "%", back, false);
        cdNum(l, a, "الإزاحة الرأسية", "moon_y", 60, 0, 100, "%", back, false);
        cdNum(l, a, "الحجم", "moon_size", 100, 20, 400, "%", back, false);
        cdNum(l, a, "ميل الهلال (درجة)", "moon_rot", 0, -90, 90, "°", back, false);
        cdNum(l, a, "الشفافية العامة", "moon_alpha", 100, 10, 100, "%", back, false);
        l.add("— اللون والإضاءة —");
        a.add(back);
        l.add("🎨  لون القمر:  " + MOON_TINTS[Math.max(0, Math.min(MOON_TINTS.length - 1, prefs.getInt("moon_tint", 0)))]);
        a.add(() -> choice("لون القمر", MOON_TINTS, prefs.getInt("moon_tint", 0), i -> {
            prefs.edit().putInt("moon_tint", i).apply();
            runStyleLive();
            back.run();
        }, back));
        cdNum(l, a, "السطوع", "moon_bright", 100, 20, 200, "%", back, false);
        cdNum(l, a, "ظهور الجزء المظلم (ضوء الأرض)", "moon_earth", 10, 0, 60, "%", back, false);
        cdNum(l, a, "قوة الهالة المضيئة", "moon_glow", 45, 0, 100, "%", back, false);
        cdNum(l, a, "حجم الهالة", "moon_glow_size", 60, 0, 200, "%", back, false);
        cdColor(l, a, "لون الهالة", "moon_glow_col", 0, WX_COL_NAMES, back);
        l.add("— النص تحت القمر —");
        a.add(back);
        cdToggle(l, a, "إظهار اسم الطور", "moon_label", true, back);
        cdToggle(l, a, "إظهار العمر ونسبة الإضاءة", "moon_label_details", true, back);
        cdNum(l, a, "حجم الخط", "moon_label_pct", 100, 40, 300, "%", back, false);
        cdColor(l, a, "لون النص", "moon_label_col", 0, WX_COL_NAMES, back);
        cdNum(l, a, "المسافة بين القمر والنص (سالب = أقرب)", "moon_f_gap", fineSteps(-moonView.pad() + Math.round(unit() * 4)), -300, 200, "", back, true);
        cdNum(l, a, "المسافة بين سطري النص", "moon_f_lls", 0, -30, 60, "", back, true);
        l.add("— الإطار والهوامش —");
        a.add(back);
        cdToggle(l, a, "بطاقة خلف القمر", "moon_card", false, back);
        cdNum(l, a, "شفافية البطاقة", "moon_card_a", 45, 0, 100, "%", back, false);
        cdNum(l, a, "استدارة الزوايا", "moon_card_r", 18, 0, 60, "", back, false);
        cdNum(l, a, "هامش داخلي", "moon_f_pad", fineSteps(Math.round(unit() * 6)), 0, 150, "", back, true);
        cdNum(l, a, "خارجي: يسار", "moon_f_ml", fineSteps(wsc(10)), 0, 400, "", back, true);
        cdNum(l, a, "خارجي: يمين", "moon_f_mr", fineSteps(wsc(10)), 0, 400, "", back, true);
        cdNum(l, a, "خارجي: أعلى", "moon_f_mt", fineSteps(wsc(10)), 0, 400, "", back, true);
        cdNum(l, a, "خارجي: أسفل", "moon_f_mb", fineSteps(wsc(10)), 0, 400, "", back, true);
        menu("🌙 القمر", l, a, this::backToGroup);
    }

    // ------------------------------------------------------------------ Text notices (before a scheduled reading, on return)

    private NoticeBar notice;
    private long qNoteAt, qNoteId = -1L, retNoteUntil;

    /**
     * Lead time of a scheduled reading = how long "سوف تبدأ قراءة سورة … بعد قليل" shows before it. One setting with
     * "open the app before a scheduled reading" (q_open_secs, 1..600 s, default 20).
     */
    private int quranNoticeSecs() { return Math.max(1, Math.min(600, prefs.getInt("q_open_secs", 20))); }

    private CharSequence quranNoticeText(JSONObject o, long rem) {
        String what = "سوف تبدأ " + readingName(o);
        long sec = Math.max(0L, (rem + 999L) / 1000L);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(what + " بعد قليل   ");
        int t0 = sb.length();
        sb.append("\u202A").append(tabDigits(String.format(java.util.Locale.US, "%d:%02d", sec / 60, sec % 60))).append("\u202C");
        sb.setSpan(new android.text.style.ForegroundColorSpan(0xFFF4C95D), t0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    /** "قراءة سورة الكهف" / "أذكار الصباح". */
    static String readingName(JSONObject o) {
        return o.has("z") ? o.optString("zt", "الأذكار") : o.has("kh") ? "قراءة ورد الختمة"
                : "قراءة سورة " + SURAHS[Math.max(1, Math.min(114, o.optInt("s", 1))) - 1];
    }

    /** A scheduled reading that stays silent because the phone is: say so, and a tap plays it. */
    private void notifyMissedReading(JSONObject o, String key) {
        if (!Notify.on(this, key)) return;
        Notify.post(this, Notify.ID_READING, "حان موعد " + readingName(o), "لم تبدأ وحدها لأن الجوال على الصامت. اضغط للاستماع.",
                Notify.openApp(this).putExtra("ntf_listen", o.optLong("id")).putExtra("ntf_time", System.currentTimeMillis()),
                0L, 3 * 3_600_000L);
    }

    /** The launcher runs behind another app and its circle before the prayer shows over that app. */
    static boolean circleOverApps(Context c) {
        return alive && WakeScheduler.prefs(c).getBoolean("pre_on", true) && WakeUtil.canOverlay(c);
    }

    /** What a tap on a notification asks for. */
    private void openFromNotification(Intent in) {
        long at = in.getLongExtra("ntf_time", 0L);
        if (at == 0L) return;
        in.removeExtra("ntf_time");
        if (at == prefs.getLong("ntf_tapped", 0L)) return;             // the same intent again after a restart of the app
        prefs.edit().putLong("ntf_tapped", at).apply();
        if (in.getBooleanExtra("ntf_update", false)) {
            handler.postDelayed(() -> {
                if (pendingInfo != null) askInstall();
                else checkUpdate(true);
            }, 800L);
            return;
        }
        final JSONObject o = QuranSched.find(prefs, in.getLongExtra("ntf_listen", -1L));
        if (o != null) handler.postDelayed(() -> startQuran(o, true), 800L);
    }

    /** Runs every second: the notice from (start - lead) until the reading starts (or 60 s after its time). */
    private void quranNoticeUpdate() {
        if (notice == null) return;
        long now = System.currentTimeMillis();
        if (retNoteUntil > 0) {                                      // "returning to the last app" has the screen
            if (now < retNoteUntil) return;
            retNoteUntil = 0;
            notice.hide();
        }
        long lead = quranNoticeSecs() * 1000L;
        if (qNoteAt <= now) {                                        // (the alarm may re-arm next_quran early: own lookup)
            long[] nx = QuranSched.nextWithin(this, now, lead);
            if (nx != null) {
                qNoteAt = nx[0];
                qNoteId = nx[1];
            }
        }
        JSONObject o = qNoteAt > 0 ? QuranSched.find(prefs, qNoteId) : null;
        boolean show = o != null && !quranRunning && !adhanRunning && now < qNoteAt + 60_000L
                && o.optBoolean("on", true) && (o.has("z") || o.has("kh") || prefs.getBoolean("quran_on", true)) && soundMode() == 0;
        if (!show) {
            if (qNoteAt > 0 && (quranRunning || now >= qNoteAt + 60_000L)) qNoteAt = 0;
            if (notice.isShown()) notice.hide();
            return;
        }
        notice.show(quranNoticeText(o, qNoteAt - now));
    }

    /** "جارٍ العودة لآخر تطبيق مفتوح…" at the end of an adhan / reading; returns the delay before leaving the launcher. */
    private long returnNotice(int to, AppEntry app) {
        if (notice == null || !prefs.getBoolean("ret_notice", true)) return 0L;
        boolean leave = to != AfterEvent.TO_HOME;
        qNoteAt = 0;
        retNoteUntil = System.currentTimeMillis() + (leave ? 3500L : 2500L);
        notice.show(to == AfterEvent.TO_APP ? "جارٍ فتح «" + app.label + "»…"
                : leave ? "جارٍ العودة لآخر تطبيق مفتوح…" : "جارٍ العودة للشاشة الرئيسية…");
        return leave ? 1500L : 0L;
    }

    // ------------------------------------------------------------------ Pre-prayer badge

    private TextView preBadge;
    private boolean preShown;
    private long preDemoStart;

    private void buildPreBadge() {
        preBadge = new TextView(this);
        preBadge.setVisibility(View.GONE);
        preBadge.setGravity(Gravity.CENTER);
        preBadge.setTextDirection(View.TEXT_DIRECTION_RTL);
        preBadge.setTypeface(tf(true));
        preBadge.setTextColor(Color.WHITE);
        preBadge.setIncludeFontPadding(false);
        preBadge.setElevation(dp(30));
        preBadge.setClickable(false);
        root.addView(preBadge, new FrameLayout.LayoutParams(10, 10));
        preStyle();
    }

    private boolean preInWm, preOvFailed;

    private WindowManager.LayoutParams preWmLp() {
        int corner = Math.max(0, Math.min(3, prefs.getInt("pre_corner", 1)));
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(preW(), preH(),
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                android.graphics.PixelFormat.TRANSLUCENT);
        lp.gravity = (corner < 2 ? Gravity.TOP : Gravity.BOTTOM) | (corner % 2 == 0 ? Gravity.LEFT : Gravity.RIGHT);
        lp.x = preMX();
        lp.y = preMY();
        return lp;
    }

    /** With the "draw over other apps" permission the badge lives in its own window, so it shows above other apps too. */
    private void preAttach() {
        if (preBadge == null) return;
        boolean want = WakeUtil.canOverlay(this) && !preOvFailed;
        try {
            WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            if (want && !preInWm) {
                if (preBadge.getParent() instanceof ViewGroup) ((ViewGroup) preBadge.getParent()).removeView(preBadge);
                wm.addView(preBadge, preWmLp());
                preInWm = true;
                AppLog.info("PRE", "badge moved to an overlay window");
            } else if (!want && preInWm) {
                wm.removeView(preBadge);
                preInWm = false;
                root.addView(preBadge, new FrameLayout.LayoutParams(10, 10));
            }
        } catch (Exception e) {
            AppLog.error("PRE", "overlay attach failed", e);
            preOvFailed = true;                                   // do not retry every second
            preInWm = false;
            if (preBadge.getParent() == null) root.addView(preBadge, new FrameLayout.LayoutParams(10, 10));
        }
    }

    private int preShape() { return Math.max(0, Math.min(2, prefs.getInt("pre_shape", 0))); }   // 0 pill, 1 rectangle, 2 circle

    private boolean preOneLine() { return preShape() != 2 && prefs.getInt("pre_lines", 0) == 1; }

    private int preW() {
        if (preShape() == 2) return preDiameter();
        return Math.round(preDiameter() * (preOneLine() ? 2.5f : 1.8f) * wp("pre_w_pct"));
    }

    private int preH() {
        if (preShape() == 2) return preDiameter();
        return Math.round(preDiameter() * (preOneLine() ? 0.5f : 0.78f) * wp("pre_h_pct"));
    }

    private int preMX() { return fine("pre_f_mx", Math.round(unit() * Math.max(0, prefs.getInt("pre_mg", 14)))); }

    private int preMY() { return fine("pre_f_my", Math.round(unit() * Math.max(0, prefs.getInt("pre_mg", 14)))); }

    private int preDiameter() {
        return Math.round(unit() * 78f * Math.max(50, Math.min(250, prefs.getInt("pre_size", 100))) / 100f);
    }

    private void preStyle() {
        if (preBadge == null) return;
        int d = preDiameter();
        int al = Math.max(10, Math.min(100, prefs.getInt("pre_alpha", 72)));
        GradientDrawable g = new GradientDrawable();
        if (preShape() == 2) g.setShape(GradientDrawable.OVAL);
        else {
            g.setShape(GradientDrawable.RECTANGLE);
            g.setCornerRadius(prefs.contains("pre_radius") ? dp(prefs.getInt("pre_radius", 20))
                    : preShape() == 0 ? preH() / 2f : preH() * 0.2f);
        }
        int bgi = prefs.getInt("pre_bg", 0);
        int bgc = bgi > 0 && bgi < CD_BGS.length ? CD_BGS[bgi] : 0xFF0B1E17;
        g.setColor(((al * 255 / 100) << 24) | (bgc & 0xFFFFFF));
        int bw = prefs.contains("pre_border") ? Math.round(prefs.getInt("pre_border", 1) * getResources().getDisplayMetrics().density / 2f)
                : Math.round(d / 40f);
        if (bw > 0 || !prefs.contains("pre_border"))
            g.setStroke(Math.max(1, bw), withAlpha(wcol("pre_border_col", 0xFFF4C95D), Math.min(255, al * 255 / 100 + 40)));
        preBadge.setBackground(g);
        preBadge.setPadding(fine("pre_f_pl", 0), fine("pre_f_pt", 0), fine("pre_f_pr", 0), fine("pre_f_pb", 0));
        preBadge.setLineSpacing(fine("pre_f_gap", 0), 1f);
        preAttach();
        if (preInWm) {
            try {
                ((WindowManager) getSystemService(WINDOW_SERVICE)).updateViewLayout(preBadge, preWmLp());
            } catch (Exception ignored) {
            }
            return;
        }
        int corner = Math.max(0, Math.min(3, prefs.getInt("pre_corner", 1)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(preW(), preH(),
                (corner < 2 ? Gravity.TOP : Gravity.BOTTOM) | (corner % 2 == 0 ? Gravity.LEFT : Gravity.RIGHT));
        lp.setMargins(preMX(), preMY(), preMX(), preMY());
        preBadge.setLayoutParams(lp);
    }

    private void preUpdate() {
        if (preBadge == null) return;
        if ((WakeUtil.canOverlay(this) && !preOvFailed) != preInWm) preStyle();
        long now = System.currentTimeMillis();
        boolean demo = preDemoStart > 0 && now - preDemoStart < 20_000L;
        boolean ok = (prefs.getBoolean("pre_on", true) || demo) && !adhanRunning && !quranRunning && annView == null
                && iqView == null;
        // new look: every place on the launcher is taken and the page itself counts down to the next prayer, so the
        // badge stays for the other apps, unless the user switched it on himself
        if (!demo && resumed && pageOk && Look.isNew(prefs) && !prefs.contains("pre_on")) ok = false;
        long best = Long.MAX_VALUE;
        int bi = -1;
        if (ok && demo) {
            bi = 1;
            best = now + 590_000L - (now - preDemoStart);
        } else if (ok) {
            int mask = prefs.getInt("pre_mask", 31);
            for (int k = 0; k < 5; k++) {
                if ((mask & (1 << k)) == 0) continue;
                long t = nextPrayer(k);
                if (t > 0 && t < best) {
                    best = t;
                    bi = k;
                }
            }
        }
        long rem = best - now;
        long lead = Math.max(0, Math.min(10, prefs.getInt("adhan_pre_secs", 3))) * 1000L;
        boolean show = ok && bi >= 0 && rem > (demo ? 0 : lead)
                && rem <= (demo ? 600_000L : Math.max(1, Math.min(120, prefs.getInt("pre_min", 10))) * 60_000L);
        if (show) {
            long sec = (rem + 999L) / 1000L;
            String tm = prefs.getBoolean("pre_secs", true)
                    ? String.format(java.util.Locale.US, "%02d:%02d", sec / 60, sec % 60)
                    : ((sec + 59) / 60) + " د";
            String nm = PRAYER_NAMES[bi];
            if (bi == 1 && Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) nm = "الجمعة";
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
            float d = preDiameter();
            boolean circ = preShape() == 2, one = preOneLine();
            boolean showAfter = prefs.getBoolean("pre_after_show", true);
            int cName = wcol("pre_name_col", 0xFFF4C95D), cAfter = wcol("pre_after_col", 0xCCFFFFFF), cTime = wcol("pre_time_col", Color.WHITE);
            int a0 = sb.length();
            sb.append(nm);
            sb.setSpan(new android.text.style.ForegroundColorSpan(cName), a0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.AbsoluteSizeSpan(Math.round(d * (one ? 0.3f : circ ? 0.20f : 0.19f) * wp("pre_name_pct"))),
                    a0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (one || (!circ && showAfter)) {
                int g0 = sb.length();
                sb.append(" ");
                final int gw = Math.max(0, fine("pre_f_wgap", Math.round(unit() * 6f)));
                sb.setSpan(new android.text.style.ReplacementSpan() {
                    @Override public int getSize(android.graphics.Paint p, CharSequence t, int a, int b,
                                                 android.graphics.Paint.FontMetricsInt fm) { return gw; }
                    @Override public void draw(Canvas c, CharSequence t, int a, int b, float x, int top, int y, int bt,
                                               android.graphics.Paint p) { }
                }, g0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (circ) sb.append("\n");
            if (showAfter) {
                int a1 = sb.length();
                sb.append(circ ? "بعد\n" : "بعد");
                sb.setSpan(new android.text.style.AbsoluteSizeSpan(Math.round(d * (one ? 0.24f : circ ? 0.12f : 0.15f) * wp("pre_after_pct"))),
                        a1, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new android.text.style.ForegroundColorSpan(cAfter), a1, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                if (one) {
                    int g1 = sb.length();
                    sb.append(" ");
                    final int gw2 = Math.max(0, fine("pre_f_wgap", Math.round(unit() * 6f)));
                    sb.setSpan(new android.text.style.ReplacementSpan() {
                        @Override public int getSize(android.graphics.Paint p, CharSequence t, int a, int b,
                                                     android.graphics.Paint.FontMetricsInt fm) { return gw2; }
                        @Override public void draw(Canvas c, CharSequence t, int a, int b, float x, int top, int y, int bt,
                                                   android.graphics.Paint p) { }
                    }, g1, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            if (!circ && !one) sb.append("\n");
            int a2 = sb.length();
            sb.append("\u202A").append(tabDigits(tm)).append("\u202C");
            sb.setSpan(new android.text.style.AbsoluteSizeSpan(Math.round(d * (one ? 0.3f : prefs.getBoolean("pre_secs", true) ? 0.21f : 0.19f)
                    * wp("pre_time_pct"))), a2, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.ForegroundColorSpan(cTime), a2, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            preBadge.setTypeface(prefs.getBoolean("pre_time_bold", true) ? tf(true) : tf(false));
            preBadge.setText(sb);
        }
        if (show != preShown) AppLog.info("PRE", (show ? "badge shown" : "badge hidden") + " (overlay window: " + preInWm
                + ", prayer " + bi + ", remaining " + (rem / 1000) + " s)");
        if (show && !preShown) {
            preShown = true;
            preStyle();
            preBadge.setAlpha(0f);
            preBadge.setVisibility(View.VISIBLE);
            if (!preInWm) preBadge.bringToFront();
            preBadge.animate().alpha(1f).setDuration(500L).setListener(null).start();
        } else if (!show && preShown) {
            preShown = false;
            preBadge.animate().alpha(0f).setDuration(400L).withEndAction(() -> {
                if (!preShown) preBadge.setVisibility(View.GONE);
            }).start();
        }
    }

    private void askOverlayPermission() {
        if (WakeUtil.canOverlay(this)) {
            toast("الصلاحية مفعّلة");
            showBackgroundSettings();
            return;
        }
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:" + getPackageName())));
            toast("فعّل «السماح بالظهور فوق التطبيقات» لـ Mawaqit Home ثم ارجع");
        } catch (Exception e) {
            showInfo("تفعيل الصلاحية بالأمر", "جهازك لا يعرض شاشة هذه الصلاحية. فعّلها من الكمبيوتر بهذا الأمر:",
                    "adb shell appops set " + getPackageName() + " SYSTEM_ALERT_WINDOW allow", "حسناً", null,
                    null, null, null, null);
        }
    }

    private final Runnable preLive = () -> {
        preStyle();
        preDemoStart = System.currentTimeMillis();
        preUpdate();
    };

    private void showPreStyle() {
        styleLive = preLive;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showPreStyle;
        l.add("— الشكل والتخطيط —");
        a.add(back);
        l.add("☰  عدد الأسطر:  " + (prefs.getInt("pre_lines", 0) == 1 ? "سطر واحد (الاسم + العدّاد)" : "سطران (الاسم / العدّاد)"));
        a.add(() -> choice("عدد الأسطر (للكبسولة والمستطيل)", new String[]{"سطران: الاسم في سطر والعدّاد في سطر", "سطر واحد: الاسم والعدّاد معاً"},
                prefs.getInt("pre_lines", 0), i -> {
                    prefs.edit().putInt("pre_lines", i).apply();
                    runStyleLive();
                    back.run();
                }, back));
        cdNum(l, a, "العرض", "pre_w_pct", 100, 40, 300, "%", back, false);
        cdNum(l, a, "الارتفاع", "pre_h_pct", 100, 40, 300, "%", back, false);
        cdNum(l, a, "استدارة الزوايا (للمستطيل)", "pre_radius", 8, 0, 80, "", back, true);
        l.add("— الاسم (الظهر…) —");
        a.add(back);
        cdNum(l, a, "حجم خط الاسم", "pre_name_pct", 100, 40, 300, "%", back, false);
        cdColor(l, a, "لون الاسم", "pre_name_col", 0, WX_COL_NAMES, back);
        l.add("— كلمة «بعد» —");
        a.add(back);
        cdToggle(l, a, "إظهار كلمة «بعد»", "pre_after_show", true, back);
        cdNum(l, a, "حجم خط «بعد»", "pre_after_pct", 100, 40, 300, "%", back, false);
        cdColor(l, a, "لون «بعد»", "pre_after_col", 0, WX_COL_NAMES, back);
        l.add("— العدّاد —");
        a.add(back);
        cdNum(l, a, "حجم خط العدّاد", "pre_time_pct", 100, 40, 300, "%", back, false);
        cdColor(l, a, "لون العدّاد", "pre_time_col", 0, WX_COL_NAMES, back);
        cdToggle(l, a, "العدّاد والاسم بخط عريض", "pre_time_bold", true, back);
        l.add("— الإطار والخلفية —");
        a.add(back);
        cdColor(l, a, "لون الخلفية", "pre_bg", 0, WX_BG_NAMES, back);
        cdNum(l, a, "سماكة الإطار (0 = بدون)", "pre_border", 2, 0, 20, "", back, true);
        cdColor(l, a, "لون الإطار", "pre_border_col", 0, WX_COL_NAMES, back);
        l.add("— المسافات والهوامش —");
        a.add(back);
        cdNum(l, a, "داخلي: أعلى", "pre_f_pt", 0, -20, 100, "", back, true);
        cdNum(l, a, "داخلي: أسفل", "pre_f_pb", 0, -20, 100, "", back, true);
        cdNum(l, a, "داخلي: يسار", "pre_f_pl", 0, -20, 100, "", back, true);
        cdNum(l, a, "داخلي: يمين", "pre_f_pr", 0, -20, 100, "", back, true);
        cdNum(l, a, "بين سطر الاسم وسطر العدّاد", "pre_f_gap", 0, -30, 100, "", back, true);
        cdNum(l, a, "بين الاسم و«بعد» والعدّاد (سطر واحد)", "pre_f_wgap", fineSteps(Math.round(unit() * 6f)), 0, 100, "", back, true);
        cdNum(l, a, "خارجي: البعد الأفقي عن الحافة", "pre_f_mx", fineSteps(Math.round(unit() * 14f)), 0, 400, "", back, true);
        cdNum(l, a, "خارجي: البعد الرأسي عن الحافة", "pre_f_my", fineSteps(Math.round(unit() * 14f)), 0, 400, "", back, true);
        menu("🎨 مظهر تنبيه الصلاة", l, a, this::showPreSettings);
    }

    /** One switch of the notifications: each lives with its own subject. */
    private void notifyRow(List<String> l, List<Runnable> a, String name, String key, Runnable back) {
        l.add(name + ":  " + onOff(Notify.on(this, key)));
        a.add(() -> {
            prefs.edit().putBoolean(key, !Notify.on(this, key)).apply();
            PrayerNotify.schedule(this);
            back.run();
        });
    }

    private void showPreSettings() {
        styleLive = null;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showPreSettings;
        final Runnable live = () -> {
            preStyle();
            preDemoStart = System.currentTimeMillis();
            preUpdate();
        };
        l.add("🔔  تنبيه قبل الصلاة:  " + onOff(prefs.getBoolean("pre_on", true)));
        a.add(() -> {
            prefs.edit().putBoolean("pre_on", !prefs.getBoolean("pre_on", true)).apply();
            showPreSettings();
        });
        l.add("⏱  يظهر قبل الصلاة بـ:  " + prefs.getInt("pre_min", 10) + " دقيقة");
        a.add(() -> numberDialog("التنبيه قبل الصلاة بكم دقيقة", "pre_min", 10, 1, 120, " د", null, null, () -> {
            PrayerNotify.schedule(this);
            showPreSettings();
        }, back));
        notifyRow(l, a, "🔔  إشعار قبل الصلاة (والتطبيق غير ظاهر)", Notify.BEFORE, back);
        notifyRow(l, a, "🕌  إشعار «حان وقت الصلاة» (إن كان الأذان لا يُرفع على هذا الجهاز)", Notify.AT, back);
        l.add("🕒  إعلان «سيُرفع الآن أذان…» قبل الأذان بـ:  " + (prefs.getInt("adhan_pre_secs", 3) == 0 ? "معطّل"
                : prefs.getInt("adhan_pre_secs", 3) + " ثوانٍ"));
        a.add(() -> numberDialog("مدّة الإعلان قبل الأذان (0 = بدون إعلان)", "adhan_pre_secs", 3, 0, 10, " ث", "معطّل", null,
                () -> {
                    WakeScheduler.scheduleAdhan(this);
                    showPreSettings();
                }, back));
        l.add("⬭  الشكل:  " + new String[]{"كبسولة (دائري متطاول)", "مستطيل", "دائرة"}[Math.max(0, Math.min(2, prefs.getInt("pre_shape", 0)))]);
        a.add(() -> choice("شكل التنبيه", new String[]{"كبسولة (دائري متطاول)", "مستطيل بزوايا مدوّرة", "دائرة"},
                prefs.getInt("pre_shape", 0), i -> {
                    prefs.edit().putInt("pre_shape", i).apply();
                    live.run();
                    showPreSettings();
                }, back));
        l.add("🎨  مظهر التنبيه بالتفصيل (ألوان، أحجام، سطر/سطرين، هوامش…)");
        a.add(this::showPreStyle);
        l.add("⏸  إيقاف الفيديو/الصوت قبل الأذان بـ:  " + (prefs.getInt("adhan_pause_secs", 6) == 0 ? "معطّل" : prefs.getInt("adhan_pause_secs", 6) + " ثوانٍ"));
        a.add(() -> numberDialog("إيقاف ما يعمل (يوتيوب، موسيقى…) قبل الأذان بكم ثانية (0 = لا يُوقف)", "adhan_pause_secs", 6, 0, 9, " ث",
                "معطّل", null, () -> {
                    WakeScheduler.scheduleAdhan(this);
                    showPreSettings();
                }, back));
        l.add("🔈  نطق إعلان «سيُرفع الآن أذان…» بالصوت:  " + onOff(prefs.getBoolean("pre_speak", true)));
        a.add(() -> {
            prefs.edit().putBoolean("pre_speak", !prefs.getBoolean("pre_speak", true)).apply();
            showPreSettings();
        });
        l.add("📍  الزاوية:  " + new String[]{"أعلى يسار", "أعلى يمين", "أسفل يسار", "أسفل يمين"}[Math.max(0, Math.min(3, prefs.getInt("pre_corner", 1)))]);
        a.add(() -> choice("زاوية الدائرة", new String[]{"أعلى يسار", "أعلى يمين", "أسفل يسار", "أسفل يمين"},
                prefs.getInt("pre_corner", 1), i -> {
                    prefs.edit().putInt("pre_corner", i).apply();
                    live.run();
                    showPreSettings();
                }, back));
        l.add("🔲  الحجم:  " + prefs.getInt("pre_size", 100) + "%");
        a.add(() -> numberDialog("حجم الدائرة", "pre_size", 100, 50, 250, "%", null, live, back, back));
        l.add("🔆  الشفافية:  " + prefs.getInt("pre_alpha", 72) + "%");
        a.add(() -> numberDialog("شفافية الدائرة (أقل = أنعم)", "pre_alpha", 72, 10, 100, "%", null, live, back, back));
        l.add("↔  البعد عن الحافة:  " + prefs.getInt("pre_mg", 14));
        a.add(() -> numberDialog("البعد عن حافة الشاشة", "pre_mg", 14, 0, 100, "", null, live, back, back));
        l.add("⏲  إظهار الثواني:  " + onOff(prefs.getBoolean("pre_secs", true)));
        a.add(() -> {
            prefs.edit().putBoolean("pre_secs", !prefs.getBoolean("pre_secs", true)).apply();
            showPreSettings();
        });
        l.add("📿  الصلوات المشمولة:  " + maskNames(prefs.getInt("pre_mask", 31)));
        a.add(() -> {
            final int cur = prefs.getInt("pre_mask", 31);
            final boolean[] on = new boolean[5];
            for (int k = 0; k < 5; k++) on[k] = (cur & (1 << k)) != 0;
            dialog("الصلوات المشمولة بالتنبيه").setMultiChoiceItems(PRAYER_NAMES, on, (d, w, c) -> on[w] = c)
                    .setPositiveButton("حفظ", (d, w) -> {
                        int m = 0;
                        for (int k = 0; k < 5; k++) if (on[k]) m |= 1 << k;
                        prefs.edit().putInt("pre_mask", m).apply();
                        PrayerNotify.schedule(this);
                        showPreSettings();
                    }).setNegativeButton("إلغاء", (d, w) -> showPreSettings()).show();
        });
        l.add("▶  معاينة الدائرة (20 ثانية)");
        a.add(() -> {
            live.run();
            toast("انظر إلى الزاوية");
        });
        menu("🔔 قبل الأذان", l, a, this::showAdhanSettings);
    }

    // ------------------------------------------------------------------ Remote control & sync (GitHub)

    private RemoteSync sync;
    private boolean syncRecreatePending;
    private static final String PANEL_URL = "https://moh-f.github.io/Mawaqit-Home/remote/";

    private final RemoteSync.Host syncHost = new RemoteSync.Host() {
        @Override
        public JSONObject snapshot() throws Exception {
            return syncSnapshot();
        }

        @Override
        public void apply(JSONObject s) throws Exception {
            syncApply(s);
        }

        @Override
        public void command(JSONObject c) {
            runRemoteCommand(c);
        }
    };

    private boolean syncExcluded(String k) {
        if (k.startsWith("sync_") || k.startsWith("adb_") || k.startsWith("ip_") || k.startsWith("next_")
                || k.startsWith("upd_") || k.startsWith("pg_") || k.startsWith("tv_mode") || k.startsWith("alexa_")
                || k.startsWith("cec_") || k.startsWith("stv_") || k.startsWith("br_") || k.startsWith("tvvol_") || k.startsWith("ntf_") || k.startsWith("po_") || k.startsWith("home_") || k.startsWith("hw_") || k.startsWith("log_cloud")
                || k.startsWith("media_") || k.startsWith("mq_") || k.startsWith("occ_shown_") || k.startsWith("q_now_") || k.startsWith("kh_") || k.equals("ram_cd") || k.startsWith("ha_last")
                || k.equals("boot_guard") || k.startsWith("after_") || k.equals("strip_lift") || k.equals("ui_panel")
                || k.equals(Look.KEY)) return true;
        switch (k) {
            case "adhan_last": case "quran_last": case "bg_last": case "bg_slot": case "bg_smartkey": case "bg_credit":
            case "last_code": case "notice": case "prayers": case "prayers_src": case "prayers_ts": case "prayers_day": case "profiles":
            case "tab_id": case "boot": case "watchdog": case "px_shift": case "bg_keep": case "bg_battery_asked":
            case "q_open_secs":
                return true;
            default:
        }
        if (!prefs.getBoolean("sync_screen", false)) {
            switch (k) {
                case "font_pct": case "w_size": case "w_font": case "cd_size": case "icon_fill": case "page_vw":
                case "norm_ui": case "rows": case "fit": case "cd_w":
                    return true;
                default:
            }
        }
        return false;
    }

    private String libPrefix() {
        return new File(getFilesDir(), "audio/lib").getAbsolutePath() + "/";
    }

    /** Settings to share: no device-bound keys, local sound files written as portable "lib://name" paths. */
    private JSONObject syncSnapshot() throws Exception {
        JSONObject src = settingsJson(true), out = new JSONObject();
        Iterator<String> it = src.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (syncExcluded(k) || ownLook(k)) continue;
            Object v = src.get(k);
            if (v instanceof String) {
                String sv = ((String) v).replace(libPrefix(), "lib://");
                if (sv.contains(getFilesDir().getAbsolutePath())) continue;        // a private file of this device
                v = sv;
            }
            out.put(k, v);
        }
        if (prefs.contains("look_undo")) {
            JSONObject shared = new JSONObject(prefs.getString("look_undo", "{}")).optJSONObject("s");
            it = shared == null ? new JSONObject().keys() : shared.keys();
            while (it.hasNext()) {
                String k = it.next();
                if (!syncExcluded(k)) out.put(k, shared.get(k));
            }
        }
        return out;
    }

    private void syncApply(JSONObject s) throws Exception {
        SharedPreferences.Editor ed = prefs.edit();
        if (prefs.contains("look_undo")) {              // keep what the others share up to date for the way back
            JSONObject u = new JSONObject(prefs.getString("look_undo", "{}")), old = u.optJSONObject("s"), now = new JSONObject();
            Iterator<String> i = old == null ? new JSONObject().keys() : old.keys();
            while (i.hasNext()) {
                String k = i.next();
                if (syncExcluded(k)) now.put(k, old.get(k));
            }
            i = s.keys();
            while (i.hasNext()) {
                String k = i.next();
                if (Look.isLookKey(k) && !syncExcluded(k)) now.put(k, s.get(k));
            }
            ed.putString("look_undo", u.put("s", now).toString());
        }
        for (String k : new ArrayList<>(prefs.getAll().keySet()))
            if (!ownLook(k) && !syncExcluded(k) && !s.has(k) && !skipKey(k) && !profileExcluded(k)) ed.remove(k);
        ed.apply();
        JSONObject in = new JSONObject();
        Iterator<String> it = s.keys();
        java.util.regex.Pattern lib = java.util.regex.Pattern.compile("lib://([A-Za-z0-9._-]+)");
        while (it.hasNext()) {
            String k = it.next();
            if (syncExcluded(k) || ownLook(k)) continue;
            Object v = s.get(k);
            if (v instanceof String) {
                String sv = (String) v;
                java.util.regex.Matcher m = lib.matcher(sv);
                while (m.find()) fetchLibIfMissing(m.group(1));
                v = sv.replace("lib://", libPrefix());
            }
            in.put(k, v);
        }
        applyJson(in, false);
        WakeScheduler.scheduleNext(this);
        if (adhanRunning || quranRunning || topDlg != null || openDialogs > 0) syncRecreatePending = true;
        else handler.post(this::recreate);
    }

    private void fetchLibIfMissing(String fileName) {
        File f = new File(libPrefix(), fileName);
        if (f.exists() && f.length() > 1000) return;
        for (String[] c : ADHAN_CATALOG)
            if (c[0].replaceAll("[^A-Za-z0-9._-]", "_").equals(fileName)) {
                downloadLibrarySound(c[0], "https://raw.githubusercontent.com/Moh-F/Mawaqit-Home/main/audio/adhan/" + c[0], p -> { });
                return;
            }
        for (String[] c : DUA_CATALOG)
            if (c[0].replaceAll("[^A-Za-z0-9._-]", "_").equals(fileName)) {
                downloadLibrarySound(c[0], "https://raw.githubusercontent.com/Moh-F/Mawaqit-Home/main/audio/dua/" + c[0], p -> { });
                return;
            }
    }

    private void runRemoteCommand(JSONObject c) {
        try {
            String t = c.optString("t");
            String arg = c.optString("arg", "");
            AppLog.info("SYNC", "running command " + t + " " + arg);
            switch (t) {
                case "adhan_test":
                    startAdhan(arg.isEmpty() ? -1 : Integer.parseInt(arg), true);
                    break;
                case "quran_play": {
                    JSONObject o = null;
                    if (arg.matches("\\d{1,3}") && Integer.parseInt(arg) <= 114)
                        o = newQuranItem(Integer.parseInt(arg), 0, 0, "fix", 0, 0, 127);
                    else if (arg.matches("\\d{6,}")) o = QuranSched.find(prefs, Long.parseLong(arg));
                    if (o != null) startQuran(o, true);
                    break;
                }
                case "stop":
                    if (quranRunning) stopQuran(false);
                    if (adhanRunning) endAdhan();
                    break;
                case "reload":
                    if (webView != null) webView.reload();
                    break;
                case "msg":
                    showBubble("📩 " + arg, 20000L);
                    break;
                case "wake":
                    doWake();
                    break;
                case "set": {
                    String k = c.optString("k");
                    if (k.isEmpty() || syncExcluded(k) || skipKey(k)) break;
                    Object v = c.get("v");
                    JSONObject one = new JSONObject().put(k, v);
                    applyJson(one, false);
                    WakeScheduler.scheduleNext(this);
                    if (adhanRunning || quranRunning || topDlg != null || openDialogs > 0) syncRecreatePending = true;
                    else recreate();
                    break;
                }
                default:
            }
        } catch (Exception e) {
            AppLog.error("SYNC", "command failed", e);
        }
    }

    private void syncAfterIdle() {
        if (syncRecreatePending && !adhanRunning && !quranRunning && topDlg == null && openDialogs <= 0
                && iqView == null && SystemClock.elapsedRealtime() - lastInput > 20_000L) {
            syncRecreatePending = false;
            recreate();
        }
    }

    private void showSyncSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showSyncSettings;
        l.add("☁  المزامنة والتحكم عن بعد:  " + onOff(prefs.getBoolean("sync_on", false)));
        a.add(() -> {
            prefs.edit().putBoolean("sync_on", !prefs.getBoolean("sync_on", false)).apply();
            if (RemoteSync.configured(prefs)) sync.start();
            else sync.stop();
            showSyncSettings();
        });
        l.add("📦  المستودع الخاص:  " + (prefs.getString("sync_repo", "").isEmpty() ? "غير محدد" : prefs.getString("sync_repo", "")));
        a.add(() -> promptText("مستودع المزامنة (owner/repo)", "Moh-F/mawaqit-sync", prefs.getString("sync_repo", ""), v -> {
            if (v.trim().matches("[\\w.-]+/[\\w.-]+")) prefs.edit().putString("sync_repo", v.trim()).apply();
            else toast("الصيغة: owner/repo");
            showSyncSettings();
        }));
        l.add("🔑  مفتاح الوصول (Token):  " + (prefs.getString("sync_token", "").isEmpty() ? "غير محدد" : "●●●●●●  محفوظ"));
        a.add(() -> promptText("مفتاح GitHub (Fine-grained، صلاحية Contents: Read and write على هذا المستودع فقط)", "github_pat_…", "",
                v -> {
                    if (!v.trim().isEmpty()) prefs.edit().putString("sync_token", v.trim()).apply();
                    showSyncSettings();
                }));
        l.add("🏷  اسم هذا الجهاز:  " + (prefs.getString("sync_name", "").isEmpty() ? "تلقائي" : prefs.getString("sync_name", "")));
        a.add(() -> promptText("اسم هذا الجهاز (يظهر في صفحة التحكم)", "Fire Stick الصالون", prefs.getString("sync_name", ""), v -> {
            prefs.edit().putString("sync_name", v.trim()).apply();
            showSyncSettings();
        }));
        l.add("⇅  الاتجاه:  " + (prefs.getInt("sync_mode", 1) == 1 ? "ثنائي (أرسل تغييراتي وأستقبل غيرها)" : "استقبال فقط (يتبع الأجهزة الأخرى)"));
        a.add(() -> choice("اتجاه المزامنة", new String[]{"استقبال فقط — هذا الجهاز يتبع ولا يرسل", "ثنائي — أرسل تغييراتي وأستقبل غيرها"},
                prefs.getInt("sync_mode", 1), i -> {
                    prefs.edit().putInt("sync_mode", i).apply();
                    showSyncSettings();
                }, back));
        l.add("📐  مزامنة مقاسات الشاشة (الخطوط، أحجام البطاقات…):  " + onOff(prefs.getBoolean("sync_screen", false)));
        a.add(() -> {
            prefs.edit().putBoolean("sync_screen", !prefs.getBoolean("sync_screen", false)).apply();
            showSyncSettings();
        });
        l.add("🔄  مزامنة الآن");
        a.add(() -> {
            sync.syncNow();
            toast("جارٍ المزامنة…");
            handler.postDelayed(this::showSyncSettings, 3500L);
        });
        l.add("⬆  اجعل إعداداتي هذه هي الأساس للأجهزة الأخرى");
        a.add(() -> {
            prefs.edit().putString("sync_hash", "").putLong("sync_pushed", 0L).apply();
            sync.syncNow();
            toast("سيُرسَل بعد لحظات");
        });
        l.add("ℹ  الحالة:  " + (sync == null ? "—" : sync.status));
        a.add(this::showSyncSettings);
        l.add("📖  طريقة الإعداد خطوة بخطوة");
        a.add(() -> dialog("إعداد المزامنة والتحكم عن بعد").setMessage(
                "1) في GitHub أنشئ مستودعاً جديداً «خاصاً» (Private) باسم مثل mawaqit-sync مع ملف README.\n\n"
                        + "2) Settings ← Developer settings ← Fine-grained tokens ← Generate: اختر هذا المستودع فقط، "
                        + "وصلاحية Contents = Read and write. انسخ المفتاح.\n\n"
                        + "3) هنا: ادخل اسم المستودع والمفتاح (من الجوال بالـ QR)، فعّل المزامنة. كرّر على كل جهاز بنفس المفتاح.\n\n"
                        + "4) للتحكم من أي مكان افتح:\n" + PANEL_URL + "\nوأدخل المستودع والمفتاح مرة واحدة على جوالك.\n\n"
                        + "كل جهاز يفحص التغييرات كل دقيقة تقريباً. لا تشارك المفتاح مع أحد.")
                .setPositiveButton("حسناً", (d, w) -> showSyncSettings()).show());
        menu("☁ المزامنة والتحكم عن بعد", l, a, this::backToGroup);
    }

    // ------------------------------------------------------------------ Adhkar (Hisn al-Muslim: text + audio)

    private JSONArray azSets, azItems;
    private int azIdx, azRep, azReps;
    private boolean azkarMode, azPaused, azReady;
    private String azTitle = "";
    private android.media.MediaPlayer azMp;
    private static volatile boolean azDownloading;

    private JSONObject azSet(String key) {
        try {
            if (azSets == null) {
                java.io.InputStream in = getAssets().open("azkar.json");
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) bo.write(b, 0, n);
                in.close();
                azSets = new JSONArray(bo.toString("UTF-8"));
            }
            for (int i = 0; i < azSets.length(); i++)
                if (key.equals(azSets.getJSONObject(i).optString("k"))) return azSets.getJSONObject(i);
        } catch (Exception e) {
            AppLog.error("AZKAR", "data failed", e);
        }
        return null;
    }

    private File azDir() {
        return new File(getFilesDir(), "audio/azkar");
    }

    private String azSrc(String f) {
        File l = new File(azDir(), f);
        if (l.length() > 1000) return l.getAbsolutePath();
        return "https://raw.githubusercontent.com/Moh-F/Mawaqit-Home/main/audio/azkar/" + f;
    }

    /** Downloads the adhkar audio of the enabled sets once, so they also play without internet. */
    private void azPrefetch(final boolean manual) {
        if (azDownloading) return;
        final List<String> sets = new ArrayList<>();
        if (prefs.getBoolean("azk_m_on", true) || prefs.getBoolean("azk_e_on", true) || manual) sets.add("ms");
        if (prefs.getBoolean("azk_s_on", false) || manual) sets.add("sleep");
        if (prefs.getBoolean("iq_azk", false) || manual) sets.add("after");
        final List<String> files = new ArrayList<>();
        for (String k : sets) {
            JSONObject st = azSet(k);
            JSONArray it = st == null ? null : st.optJSONArray("items");
            for (int i = 0; it != null && i < it.length(); i++) {
                String f = it.optJSONObject(i).optString("f");
                if (new File(azDir(), f).length() < 1000) files.add(f);
            }
        }
        if (files.isEmpty()) {
            if (manual) toast("كل ملفات الأذكار محمّلة ✓");
            return;
        }
        azDownloading = true;
        if (manual) toast("جارٍ تحميل " + files.size() + " ملفاً للأذكار…");
        new Thread(() -> {
            int ok = 0;
            azDir().mkdirs();
            for (String f : files) {
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(
                            "https://raw.githubusercontent.com/Moh-F/Mawaqit-Home/main/audio/azkar/" + f).openConnection();
                    c.setConnectTimeout(10000);
                    c.setReadTimeout(20000);
                    File tmp = new File(azDir(), f + ".part");
                    try (java.io.InputStream in = c.getInputStream(); java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) {
                        byte[] b = new byte[16384];
                        int n;
                        while ((n = in.read(b)) > 0) out.write(b, 0, n);
                    }
                    if (tmp.length() > 1000 && tmp.renameTo(new File(azDir(), f))) ok++;
                    else tmp.delete();
                } catch (Exception e) {
                    AppLog.error("AZKAR", "download " + f, e);
                }
            }
            azDownloading = false;
            final int fOk = ok;
            AppLog.info("AZKAR", "downloaded " + ok + "/" + files.size());
            if (manual) runOnUiThread(() -> toast("تم تحميل " + fOk + " من " + files.size()));
        }).start();
    }

    private String azMeta() {
        return "📚 حصن المسلم  •  " + arDigits(azItems == null ? 0 : azItems.length()) + " ذكراً  •  🎙 حمد الدريهم";
    }

    private void startAzkar(final JSONObject o, final boolean test) {
        if (quranRunning) {
            if (!test && qKhatma) startLater(o);
            return;
        }
        if (adhanRunning) {
            if (quranRetry++ < 40) handler.postDelayed(() -> startAzkar(o, test), 20_000L);
            return;
        }
        quranRetry = 0;
        if (!test && soundMode() != 0) {
            AppLog.info("AZKAR", "not played: phone is silent / vibrate / do-not-disturb");
            notifyMissedReading(o, Notify.AZKAR);
            return;
        }
        if (!test) {
            String key = o.optLong("id") + "@" + System.currentTimeMillis() / (10 * 60_000L);
            if (key.equals(prefs.getString("quran_last", ""))) return;
            prefs.edit().putString("quran_last", key).apply();
        }
        JSONObject set = azSet(o.optString("z", "ms"));
        azItems = set == null ? null : set.optJSONArray("items");
        if (azItems == null || azItems.length() == 0) {
            toast("تعذّر تحميل نصوص الأذكار");
            return;
        }
        azTitle = o.optString("zt", set.optString("title"));
        quranRunning = true;
        azkarMode = true;
        qNoteAt = 0;
        if (notice != null && retNoteUntil == 0) notice.hide();
        azPaused = false;
        quranReturn = fromApp(test);
        qAfterTest = test;
        qAfter = AfterEvent.ofAzkar(o.optString("z", "ms"));
        qStartAt = qStallAt = SystemClock.elapsedRealtime();
        qStallKey = "";
        AppLog.info("AZKAR", "start " + azTitle + " (" + azItems.length() + ")");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        lastInput = SystemClock.elapsedRealtime();
        sleepTried = false;
        pendingReturn = null;
        try {
            if (topDlg != null) topDlg.dismiss();
        } catch (Exception ignored) {
        }
        if (railOpen) closeRail(false);
        if (sizeH > 0) applyStage(0, false);
        pauseNativeVideo();
        buildQuranView(azTitle);
        qMeta.setText(azMeta());
        qBism = true;
        try {
            HaHook.send(this, "azkar_start", -1, new JSONObject().put("title", azTitle));
        } catch (Exception ignored) {
        }
        azIdx = 0;
        azPlay();
    }

    private void azPlay() {
        if (!quranRunning || !azkarMode) return;
        if (azIdx >= azItems.length()) {
            if (qInfo != null) qInfo.setText("تقبّل الله ✓");
            if (qBar != null) {
                qBar.frac = 1f;
                qBar.invalidate();
            }
            handler.postDelayed(() -> {
                if (azkarMode) stopQuran(true);
            }, 3000L);
            return;
        }
        JSONObject it = azItems.optJSONObject(azIdx);
        String txt = it.optString("t").replace("((", "").replace("))", "").replaceAll("\\s+", " ").trim();
        azReps = Math.max(1, Math.min(it.optInt("c", 1), Math.max(1, prefs.getInt("azk_rep", 3))));
        azRep = 1;
        qAyahText = txt;
        setAyahWords(txt);
        paintAyah(-1);
        fitAyah();
        azAudio(azSrc(it.optString("f")));
        handler.removeCallbacks(qTick);
        handler.post(qTick);
    }

    private void azAudio(final String u) {
        azRelease();
        azReady = false;
        try {
            azMp = new android.media.MediaPlayer();
            azMp.setAudioStreamType(android.media.AudioManager.STREAM_MUSIC);
            azMp.setDataSource(u);
            azMp.setOnPreparedListener(m -> {
                azReady = true;
                if (!azPaused) m.start();
            });
            azMp.setOnCompletionListener(m -> azDone());
            azMp.setOnErrorListener((m, w, x) -> {
                AppLog.info("AZKAR", "audio error " + w + "/" + x + " " + u);
                handler.postDelayed(this::azNext, 4000L);              // text stays a moment, then the next one
                return true;
            });
            azMp.prepareAsync();
        } catch (Exception e) {
            AppLog.error("AZKAR", "audio failed", e);
            handler.postDelayed(this::azNext, 4000L);
        }
    }

    private void azDone() {
        if (!azkarMode) return;
        if (azRep < azReps) {
            azRep++;
            qWordShown = -2;
            paintAyah(-1);
            try {
                azMp.seekTo(0);
                azMp.start();
                return;
            } catch (Exception ignored) {
            }
        }
        handler.postDelayed(this::azNext, Math.max(0, prefs.getInt("azk_gap", 1)) * 1000L + 300L);
    }

    private void azNext() {
        if (!azkarMode) return;
        azIdx++;
        azPlay();
    }

    private void azRelease() {
        if (azMp != null) {
            try {
                azMp.release();
            } catch (Exception ignored) {
            }
            azMp = null;
        }
        azReady = false;
    }

    private void azProgress() {
        int pos = 0, dur = 0;
        try {
            if (azMp != null && azReady) {
                pos = azMp.getCurrentPosition();
                dur = azMp.getDuration();
            }
        } catch (Exception ignored) {
        }
        int n = azItems.length();
        float f = dur > 0 ? Math.min(1f, (float) pos / dur) : 0f;
        if (qBar != null) {
            qBar.frac = (azIdx + (azRep - 1 + f) / azReps) / Math.max(1, n);
            qBar.lStart = (n - azIdx) + "";
            qBar.lEnd = azIdx + "/" + n;
            qBar.invalidate();
        }
        if (qInfo != null && prefs.getBoolean("q_times", true) && azIdx < n) {
            int c = azItems.optJSONObject(azIdx).optInt("c", 1);
            qInfo.setText(tabDigits("الذكر " + (azIdx + 1) + " من " + n
                    + (c > 1 ? "     🔁 " + azRep + " من " + azReps + (c > azReps ? "  (يُقال " + c + " مرة)" : "") : "")
                    + "     ⏱ " + hms(pos) + " / " + (dur > 0 ? hms(dur) : "--:--")));
        }
        trackWords(pos, dur);
    }

    private void showAzkarSettings() {
        openTab("azkar", this::showAzkarSettings);
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showAzkarSettings;
        final Runnable resched = () -> {
            QuranSched.schedule(this);
            azPrefetch(false);
            showAzkarSettings();
        };
        l.add("🌅  أذكار الصباح:  " + (prefs.getBoolean("azk_m_on", true) ? "بعد الفجر بـ " + prefs.getInt("azk_m_off", 30) + " د" : "معطّلة"));
        a.add(() -> {
            prefs.edit().putBoolean("azk_m_on", !prefs.getBoolean("azk_m_on", true)).apply();
            resched.run();
        });
        l.add("    ⏱ موعد أذكار الصباح بعد أذان الفجر");
        a.add(() -> numberDialog("أذكار الصباح بعد أذان الفجر بـ", "azk_m_off", 30, 0, 300, " د", null, null, resched, back));
        l.add("🌇  أذكار المساء:  " + (prefs.getBoolean("azk_e_on", true) ? "بعد العصر بـ " + prefs.getInt("azk_e_off", 30) + " د" : "معطّلة"));
        a.add(() -> {
            prefs.edit().putBoolean("azk_e_on", !prefs.getBoolean("azk_e_on", true)).apply();
            resched.run();
        });
        l.add("    ⏱ موعد أذكار المساء بعد أذان العصر");
        a.add(() -> numberDialog("أذكار المساء بعد أذان العصر بـ", "azk_e_off", 30, 0, 300, " د", null, null, resched, back));
        l.add("🛏  أذكار النوم:  " + (prefs.getBoolean("azk_s_on", false) ? "بعد العشاء بـ " + prefs.getInt("azk_s_off", 120) + " د" : "معطّلة"));
        a.add(() -> {
            prefs.edit().putBoolean("azk_s_on", !prefs.getBoolean("azk_s_on", false)).apply();
            resched.run();
        });
        l.add("    ⏱ موعد أذكار النوم بعد أذان العشاء");
        a.add(() -> numberDialog("أذكار النوم بعد أذان العشاء بـ", "azk_s_off", 120, 0, 400, " د", null, null, resched, back));
        l.add("📿  الأذكار بعد الصلاة تلقائياً (نص + صوت، بعد عدّاد الإقامة):  " + onOff(prefs.getBoolean("iq_azk", false)));
        a.add(() -> {
            prefs.edit().putBoolean("iq_azk", !prefs.getBoolean("iq_azk", false)).apply();
            if (prefs.getBoolean("iq_azk", false)) azPrefetch(false);
            showAzkarSettings();
        });
        if (!isTvDevice(this)) notifyRow(l, a, "🔔  إشعار إذا لم تبدأ الأذكار لأن الجوال صامت", Notify.AZKAR, back);
        l.add("🔁  تكرار الصوت حسب العدد، حتى:  " + prefs.getInt("azk_rep", 3) + " مرات");
        a.add(() -> numberDialog("أقصى عدد لتكرار صوت الذكر (العدد الكامل يظهر مكتوباً)", "azk_rep", 3, 1, 100, "", null, null, back, back));
        l.add("⏸  استراحة بين الأذكار:  " + prefs.getInt("azk_gap", 1) + " ث");
        a.add(() -> numberDialog("استراحة بين ذكر وآخر", "azk_gap", 1, 0, 15, " ث", null, null, back, back));
        afterRow(l, a, "بعد أذكار الصباح والمساء", AfterEvent.AZKAR, back);
        afterRow(l, a, "بعد أذكار النوم", AfterEvent.SLEEP, back);
        l.add("▶  تجربة الآن: أذكار الصباح والمساء");
        a.add(() -> {
            try {
                startAzkar(new JSONObject().put("id", 1L).put("z", "ms").put("zt", "أذكار الصباح والمساء"), true);
            } catch (Exception ignored) {
            }
        });
        l.add("▶  تجربة الآن: أذكار النوم");
        a.add(() -> {
            try {
                startAzkar(new JSONObject().put("id", 1L).put("z", "sleep").put("zt", "أذكار النوم"), true);
            } catch (Exception ignored) {
            }
        });
        l.add("▶  تجربة الآن: الأذكار بعد الصلاة");
        a.add(() -> {
            try {
                startAzkar(new JSONObject().put("id", 1L).put("z", "after").put("zt", "الأذكار بعد السلام من الصلاة"), true);
            } catch (Exception ignored) {
            }
        });
        l.add("⬇  تحميل كل ملفات الأذكار للعمل بدون إنترنت");
        a.add(() -> azPrefetch(true));
        l.add("🎨  مظهر الصفحة (نفس صفحة القرآن: التلوين، شريط التقدم…)");
        a.add(this::showQuranLook);
        l.add("ℹ  النصوص والأصوات: حصن المسلم — Islamic Pro Azkar API (MIT)");
        a.add(back);
        menu("📿 الأذكار", l, a, this::showLauncherSettings);
    }

    // ------------------------------------------------------------------ Home Assistant

    private void showAlexaSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = () -> {
            HaHook.schedule(this);
            showAlexaSettings();
        };
        final String[] modes = {"لا شيء — يؤذن فقط إذا كان التلفاز على منفذه",
                "HDMI-CEC من الجهاز نفسه" + (Platform.canCec(this) ? "" : "  (غير متاح على " + Platform.name(this) + ")"),
                "Alexa (رابط Virtual Smart Home)", "الاثنان معاً (HDMI-CEC + Alexa)"};
        l.add("📺  هذا الجهاز (" + Platform.name(this) + ") قبل الأذان:  " + modes[Platform.tvMode(this)].split("  \\(")[0]);
        a.add(() -> choice("كيف يشغّل هذا الجهاز التلفاز ويأخذ المنفذ قبل الأذان؟ (لهذا الجهاز فقط، لا يُزامَن)", modes,
                Platform.tvMode(this), i -> {
                    if ((i & 1) != 0 && !Platform.canCec(this)) {
                        toast("HDMI-CEC غير متاح على هذا الجهاز — اختر Alexa");
                        back.run();
                        return;
                    }
                    prefs.edit().putInt("tv_mode", i).putInt("tv_mode_set", 1).apply();
                    back.run();
                }, back));
        l.add("📺  تجربة HDMI-CEC بعد 20 ثانية (بدّل التلفاز لمنفذ آخر أو أطفئه الآن)");
        a.add(() -> {
            toast("بعد 20 ثانية… بدّل التلفاز لمنفذ آخر أو أطفئه الآن");
            handler.postDelayed(() -> HaHook.fireCec(this, "test"), 20_000L);
        });
        l.add("ℹ  آخر HDMI-CEC:  " + prefs.getString("cec_last", "—"));
        a.add(this::showAlexaSettings);

        String u = prefs.getString("alexa_url", "");
        l.add("🔗  رابط Virtual Smart Home:  " + (u.isEmpty() ? "غير محدد — اضغط وأدخله من الجوال" : u.substring(0, Math.min(60, u.length())) + "…"));
        a.add(() -> promptText("رابط URL Routine Trigger (من virtualsmarthome.xyz)", "https://www.virtualsmarthome.xyz/url_routine_trigger/…",
                prefs.getString("alexa_url", ""), v -> {
                    prefs.edit().putString("alexa_url", v.trim()).apply();
                    back.run();
                }));
        l.add("⏰  قبل الصلاة بـ:  " + prefs.getInt("alexa_lead", 60) + " ث");
        a.add(() -> numberDialog("يُشغَّل الروتين قبل الصلاة بكم ثانية (وقت لتشغيل التلفاز)", "alexa_lead", 60, 20, 600, " ث", null, null, back, back));
        l.add("📨  تجربة الآن (يفتح الرابط فوراً)");
        a.add(() -> {
            HaHook.fireAlexa(this, "test");
            toast("أُرسل — راقب التلفاز. النتيجة في السطر التالي بعد لحظات");
            handler.postDelayed(() -> reopenMenu(this::showAlexaSettings), 4000L);
        });
        l.add("ℹ  آخر تشغيل:  " + prefs.getString("alexa_last", "—"));
        a.add(this::showAlexaSettings);
        // Samsung Smart TV (Tizen) in the same network: Wake-on-LAN + open Mawaqit Home on it
        l.add("📺  الأذان على تطبيق تلفاز Samsung: تشغيل التلفاز ثم فتح Mawaqit Home عليه (لا يحوّل لهذا الجهاز):  " + onOff(prefs.getBoolean("stv_on", false)));
        a.add(() -> {
            prefs.edit().putBoolean("stv_on", !prefs.getBoolean("stv_on", false)).apply();
            back.run();
        });
        String sip = prefs.getString("stv_ip", "");
        l.add("🌐  عنوان تلفاز Samsung:  " + (sip.isEmpty() ? "غير محدد" : sip) + "   •   MAC: "
                + (SamsungTv.validMac(prefs.getString("stv_mac", "")) ? prefs.getString("stv_mac", "") : "يُعرف تلقائياً والتلفاز يعمل"));
        a.add(() -> promptText("عنوان IP لتلفاز Samsung (من إعدادات الشبكة في التلفاز)", "192.168.178.24", sip, v -> {
            prefs.edit().putString("stv_ip", v.trim()).apply();
            new Thread(() -> {
                String r = SamsungTv.probe(this, prefs);
                handler.post(() -> {
                    toast(r);
                    back.run();
                });
            }).start();
        }));
        l.add("🔑  إدخال MAC يدوياً (إذا لم يُعرف تلقائياً)");
        a.add(() -> promptText("MAC التلفاز (مثل 8C:79:F5:12:34:56)", "AA:BB:CC:DD:EE:FF", prefs.getString("stv_mac", ""), v -> {
            if (SamsungTv.validMac(v)) prefs.edit().putString("stv_mac", v.trim().toUpperCase(java.util.Locale.US)).apply();
            else toast("صيغة MAC غير صحيحة");
            back.run();
        }));
        l.add("🔍  فحص الآن: هل التلفاز يعمل؟ (HDMI-CEC والشبكة، بدون تشغيل أو تبديل منفذ)");
        a.add(() -> {
            if (!SamsungTv.validIp(prefs.getString("stv_ip", ""))) {
                toast("أدخل عنوان التلفاز أولاً");
                return;
            }
            toast("جارٍ الفحص…");
            new Thread(() -> {
                String r = SamsungTv.probe(this, prefs);
                handler.post(() -> toast(r));
            }).start();
        });
        l.add("📺  تجربة الآن (والتلفاز يعمل: يفتح التطبيق فقط. والتلفاز مطفأ: يشغّله ثم يفتحه)");
        a.add(() -> {
            if (!SamsungTv.on(prefs)) {
                toast("فعّل الخيار وأدخل عنوان التلفاز أولاً");
                return;
            }
            SamsungTv.wakeAndOpen(this, "test");
            toast("جارٍ التشغيل… النتيجة في السطر التالي خلال دقيقة إلى دقيقتين");
            handler.postDelayed(() -> reopenMenu(this::showAlexaSettings), 60_000L);
        });
        l.add("ℹ  آخر تشغيل لتلفاز Samsung:  " + prefs.getString("stv_last", "—"));
        a.add(this::showAlexaSettings);
        l.add("ℹ  يُشغَّل التلفاز بـ HDMI-CEC إذا اخترته أعلاه (هذا الجهاز موصول بالتلفاز)، و/أو عبر الشبكة إذا كان «Power On with Mobile» مفعّلاً في التلفاز "
                + "(الإعدادات ← عام ← الشبكة ← إعدادات الخبراء). بعد الاستيقاظ يُفتح Mawaqit Home على التلفاز (أول مرة قد يسأل التلفاز «السماح لـ Mawaqit Home؟»: اختر سماح). قبل الصلاة يُسأل التلفاز أولاً عبر HDMI-CEC والشبكة: إذا كان يعمل لا يحدث شيء هنا (لا تشغيل ولا تبديل منفذ؛ تطبيق التلفاز نفسه يظهر عند الأذان)، وإذا كان مطفأ فقط يُشغَّل.");
        a.add(this::showAlexaSettings);
        l.add("📖  طريقة الإعداد خطوة بخطوة");
        a.add(() -> dialog("إعداد Alexa").setMessage(
                "1) على الجوال افتح virtualsmarthome.xyz ← URL Routine Trigger، وفعّل مهارة «URL Routine Trigger» في تطبيق Alexa.\n\n"
                        + "2) أنشئ زناداً باسم «Mawaqit Adhan»، وانسخ رابطه (JSON أو أي رابط منها).\n\n"
                        + "3) هنا: «رابط Virtual Smart Home» ← أدخل الرابط من الجوال بالرمز QR.\n\n"
                        + "4) في تطبيق Alexa: روتين جديد ← عند: منزل ذكي ← Mawaqit Adhan (جرس الباب يُضغط) ← "
                        + "الإجراء: «مخصّص» واكتب «Fire TV einschalten» (أو أمر تشغيل التلفاز الذي تقوله عادةً)، "
                        + "أضف عند الحاجة: Samsung TV ← تشغيل.\n\n5) اضغط «تجربة الآن» والتلفاز مطفأ.")
                .setPositiveButton("حسناً", (d, w) -> showAlexaSettings()).show());
        menu("🔊 تشغيل التلفاز قبل الأذان", l, a, this::backToGroup);
    }

    private void showHaSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = () -> {
            HaHook.schedule(this);
            showHaSettings();
        };
        l.add("🏡  إرسال الأحداث إلى Home Assistant:  " + onOff(prefs.getBoolean("ha_on", false)));
        a.add(() -> {
            prefs.edit().putBoolean("ha_on", !prefs.getBoolean("ha_on", false)).apply();
            back.run();
        });
        String u = prefs.getString("ha_url", "");
        l.add("🔗  رابط الـ Webhook:  " + (u.isEmpty() ? "غير محدد" : u));
        a.add(() -> promptText("رابط Webhook في Home Assistant", "http://homeassistant.local:8123/api/webhook/mawaqit_home",
                prefs.getString("ha_url", ""), v -> {
                    prefs.edit().putString("ha_url", v.trim()).apply();
                    back.run();
                }));
        l.add("⏰  حدث «الصلاة قريبة» قبل الصلاة بـ:  " + prefs.getInt("ha_lead", 60) + " ث");
        a.add(() -> numberDialog("قبل الصلاة بكم ثانية (لتشغيل التلفاز وتبديل المنفذ)", "ha_lead", 60, 10, 900, " ث", null, null, back, back));
        String[][] ev = {{"prayer_soon", "الصلاة قريبة"}, {"adhan_start", "بدء الأذان"}, {"adhan_end", "انتهاء الأذان والدعاء"},
                {"iqama_wait", "بدء عدّاد الإقامة"}, {"iqama", "أُقيمت الصلاة"}, {"prayer_end", "انتهاء وقت الصلاة"},
                {"quran_start", "بدء قراءة القرآن"}, {"quran_end", "انتهاء القرآن"}, {"azkar_start", "بدء الأذكار"}, {"azkar_end", "انتهاء الأذكار"}};
        for (final String[] e : ev) {
            l.add("    " + (prefs.getBoolean("ha_ev_" + e[0], true) ? "☑" : "☐") + "  " + e[1] + "   (" + e[0] + ")");
            a.add(() -> {
                prefs.edit().putBoolean("ha_ev_" + e[0], !prefs.getBoolean("ha_ev_" + e[0], true)).apply();
                back.run();
            });
        }
        l.add("📨  إرسال حدث تجربة الآن");
        a.add(() -> {
            HaHook.send(this, "test", 1, null);
            toast("أُرسل — النتيجة تظهر في السطر التالي بعد لحظات");
            handler.postDelayed(this::showHaSettings, 2500L);
        });
        l.add("ℹ  آخر إرسال:  " + prefs.getString("ha_last", "—"));
        a.add(this::showHaSettings);
        l.add("📖  مثال أتمتة جاهز لـ Home Assistant");
        a.add(() -> showInfo("أتمتة Home Assistant",
                "انسخ هذا في Home Assistant (Settings ← Automations ← Edit in YAML)، وغيّر media_player.tv ومصدر HDMI:",
                "alias: Mawaqit Home - TV for adhan\ntrigger:\n  - platform: webhook\n    webhook_id: mawaqit_home\n"
                        + "    allowed_methods: [POST]\n    local_only: true\naction:\n  - choose:\n"
                        + "      - conditions: \"{{ trigger.json.event == 'prayer_soon' }}\"\n        sequence:\n"
                        + "          - service: media_player.turn_on\n            target: {entity_id: media_player.tv}\n"
                        + "          - delay: 8\n          - service: media_player.select_source\n"
                        + "            target: {entity_id: media_player.tv}\n            data: {source: HDMI 2}\n"
                        + "      - conditions: \"{{ trigger.json.event == 'iqama' }}\"\n        sequence:\n"
                        + "          - service: media_player.media_pause\n            target: {entity_id: all}\n",
                "حسناً", null, null, null, null, null));
        menu("🏡 Home Assistant", l, a, this::backToGroup);
    }

    // ------------------------------------------------------------------ Night dimming

    private View nightView;
    private long nightLiftUntil;

    private void nightUpdate() {
        boolean on = prefs.getBoolean("nd_on", true);
        float target = 0f;
        if (on && !adhanRunning && !quranRunning && iqView == null && SystemClock.elapsedRealtime() > nightLiftUntil) {
            if (WakeScheduler.inNight(prefs, prefs.getInt("nd_after", 60), prefs.getInt("nd_before", 30))) {
                target = Math.max(10, Math.min(90, prefs.getInt("nd_level", 40))) / 100f;
            }
        }
        if (nightView == null) {
            if (target <= 0f) return;
            nightView = new View(this);
            nightView.setBackgroundColor(Color.BLACK);
            nightView.setAlpha(0f);
            nightView.setElevation(dp(24));
            root.addView(nightView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        if (Math.abs(nightView.getAlpha() - target) > 0.01f && !Float.valueOf(target).equals(nightView.getTag())) {
            nightView.setTag(target);
            nightView.animate().alpha(target).setDuration(ms(2500L)).start();
        }
    }

    private void showNightSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showNightSettings;
        l.add("🌙  التعتيم الليلي التلقائي:  " + onOff(prefs.getBoolean("nd_on", true)));
        a.add(() -> {
            prefs.edit().putBoolean("nd_on", !prefs.getBoolean("nd_on", true)).apply();
            nightLiftUntil = 0;
            showNightSettings();
        });
        l.add("🔅  مقدار التعتيم:  " + prefs.getInt("nd_level", 40) + "%");
        a.add(() -> numberDialog("مقدار التعتيم", "nd_level", 40, 10, 90, "%", null, null, back, back));
        l.add("⏱  يبدأ بعد العشاء بـ:  " + prefs.getInt("nd_after", 60) + " د");
        a.add(() -> numberDialog("يبدأ التعتيم بعد أذان العشاء بـ", "nd_after", 60, 0, 360, " د", null, null, back, back));
        l.add("⏱  ينتهي قبل الفجر بـ:  " + prefs.getInt("nd_before", 30) + " د");
        a.add(() -> numberDialog("ينتهي التعتيم قبل أذان الفجر بـ", "nd_before", 30, 0, 240, " د", null, null, back, back));
        l.add("👆  عند ضغط زر يرتفع التعتيم لمدّة:  " + prefs.getInt("nd_lift", 2) + " د");
        a.add(() -> numberDialog("رفع التعتيم بعد ضغط زر لمدّة", "nd_lift", 2, 1, 60, " د", null, null, back, back));
        menu("🌙 التعتيم الليلي", l, a, this::backToGroup);
    }

    // ------------------------------------------------------------------ Hijri occasions

    private static final Object[][] OCC = {
            // key, label, month, day, reminder for the evening before
            {"dhul10", "✨ باقي على العشر من ذي الحجة", 12, 1, "غداً أول أيام العشر من ذي الحجة — أفضل أيام الدنيا"},
            {"arafah", "🕋 باقي على يوم عرفة", 12, 9, "غداً يوم عرفة — صيامه يُكفّر السنة الماضية والباقية"},
            {"hijri_ny", "🗓 باقي على رأس السنة الهجرية", 1, 1, "غداً أول محرّم — بداية العام الهجري الجديد"},
            {"ashura", "📿 باقي على يوم عاشوراء", 1, 10, "غداً يوم عاشوراء — صيامه يُكفّر السنة الماضية"},
            {"last10", "✨ باقي على العشر الأواخر", 9, 21, "الليلة أولى ليالي العشر الأواخر — تحرَّوا ليلة القدر"},
    };

    private boolean occOn(String k) {
        return prefs.getBoolean("occ_" + k, true);
    }

    /** Next 13th of a Hijri month (start of the white days). */
    private long nextWhiteDays() {
        int adj = prefs.getInt("hijri_adj", 0);
        int[] h = gregToHijri(Calendar.getInstance(), adj);
        long now = System.currentTimeMillis();
        int y = h[0], m = h[1];
        for (int i = 0; i < 3; i++) {
            long t = hijriToMillis(y, m, 13, adj);
            if (t > now) return t;
            if (++m > 12) {
                m = 1;
                y++;
            }
        }
        return now;
    }

    private void occRows(List<String[]> r) {
        if (!prefs.getBoolean("occ_rows", true)) return;
        long now = System.currentTimeMillis(), win = Math.max(1, prefs.getInt("occ_win", 10)) * 86_400_000L;
        for (Object[] o : OCC) {
            String k = (String) o[0];
            if (!occOn(k)) continue;
            long t = nextHijri((Integer) o[2], (Integer) o[3]);
            if (t - now > 0 && t - now <= win) r.add(new String[]{"occ_" + k, (String) o[1], remaining(t, true), "1"});
        }
        if (occOn("white")) {
            long t = nextWhiteDays();
            if (t - now > 0 && t - now <= 3 * 86_400_000L)
                r.add(new String[]{"occ_white", "🌕 باقي على الأيام البيض", remaining(t, true), "1"});
        }
    }

    private long occCheckAt;

    /** The evening before (after Maghrib, when the Hijri day begins) a soft reminder is shown once. */
    private void occRemind() {
        long now = System.currentTimeMillis();
        if (now - occCheckAt < 60_000L || !prefs.getBoolean("occ_rem", true)) return;
        occCheckAt = now;
        int[] t = WakeScheduler.load(prefs);
        if (t == null) return;
        Calendar c = Calendar.getInstance();
        int m = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        if (m < t[3] + 5 || m > t[3] + 240) return;
        Calendar tm = Calendar.getInstance();
        tm.add(Calendar.DAY_OF_YEAR, 1);
        int[] h = gregToHijri(tm, prefs.getInt("hijri_adj", 0));
        List<String[]> msgs = new ArrayList<>();
        for (Object[] o : OCC)
            if (occOn((String) o[0]) && h[1] == (Integer) o[2] && h[2] == (Integer) o[3]) msgs.add(new String[]{(String) o[0], (String) o[4]});
        if (occOn("ashura") && h[1] == 1 && h[2] == 9)
            msgs.add(new String[]{"tasua", "غداً تاسوعاء — يُستحب صيامه مع عاشوراء"});
        if (occOn("white") && h[2] == 13) msgs.add(new String[]{"white", "غداً أول الأيام البيض (١٣–١٤–١٥) — يُستحب صيامها"});
        if (h[1] == 9 && h[2] == 1 && prefs.getBoolean("cd_ramadan", true))
            msgs.add(new String[]{"ramadan", "غداً أول رمضان حسب التقويم — تأكّد من إعلان رؤية الهلال"});
        int dow = tm.get(Calendar.DAY_OF_WEEK);
        if (prefs.getBoolean("occ_monthu", false) && (dow == Calendar.MONDAY || dow == Calendar.THURSDAY))
            msgs.add(new String[]{"monthu", "غداً " + (dow == Calendar.MONDAY ? "الاثنين" : "الخميس") + " — يُستحب صيامه"});
        String day = new java.text.SimpleDateFormat("yyyyMMdd", Locale.US).format(new java.util.Date());
        for (String[] x : msgs) {
            String key = day + x[0];
            if (prefs.getString("occ_shown_" + x[0], "").equals(key)) continue;
            prefs.edit().putString("occ_shown_" + x[0], key).apply();
            AppLog.info("OCC", "reminder " + x[0]);
            if (resumed || !Notify.on(this, Notify.OCCASION)
                    || !Notify.post(this, Notify.ID_OCCASION, "🌙 تذكير", x[1], Notify.openApp(this), 0L, 6 * 3_600_000L))
                showBubble("🌙 " + x[1], 90_000L);
            return;                                                         // one at a time; the next one in a minute
        }
    }

    private void showOccSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showOccSettings;
        l.add("🔔  تذكير مساء اليوم السابق (بعد المغرب):  " + onOff(prefs.getBoolean("occ_rem", true)));
        a.add(() -> {
            prefs.edit().putBoolean("occ_rem", !prefs.getBoolean("occ_rem", true)).apply();
            showOccSettings();
        });
        notifyRow(l, a, "🔔  التذكير كإشعار إذا كان التطبيق غير ظاهر", Notify.OCCASION, back);
        l.add("⏳  عدّادات المناسبات في بطاقة العدّادات:  " + onOff(prefs.getBoolean("occ_rows", true)));
        a.add(() -> {
            prefs.edit().putBoolean("occ_rows", !prefs.getBoolean("occ_rows", true)).apply();
            cdRefreshNow();
            showOccSettings();
        });
        l.add("📆  يظهر العدّاد قبل المناسبة بـ:  " + prefs.getInt("occ_win", 10) + " أيام");
        a.add(() -> numberDialog("يظهر عدّاد المناسبة قبلها بكم يوماً", "occ_win", 10, 1, 60, " يوم", null, this::cdRefreshNow, back, back));
        for (final Object[] o : OCC) {
            final String k = (String) o[0];
            l.add("    " + (occOn(k) ? "☑" : "☐") + "  " + ((String) o[1]).replace("باقي على ", ""));
            a.add(() -> {
                prefs.edit().putBoolean("occ_" + k, !occOn(k)).apply();
                cdRefreshNow();
                showOccSettings();
            });
        }
        l.add("    " + (occOn("white") ? "☑" : "☐") + "  🌕 الأيام البيض (كل شهر)");
        a.add(() -> {
            prefs.edit().putBoolean("occ_white", !occOn("white")).apply();
            cdRefreshNow();
            showOccSettings();
        });
        l.add("    " + (prefs.getBoolean("occ_monthu", false) ? "☑" : "☐") + "  تذكير صيام الاثنين والخميس");
        a.add(() -> {
            prefs.edit().putBoolean("occ_monthu", !prefs.getBoolean("occ_monthu", false)).apply();
            showOccSettings();
        });
        l.add("ℹ  التواريخ من التقويم الهجري الحسابي مع تصحيح الأيام في إعدادات الوقت");
        a.add(back);
        menu("🗓 المناسبات الهجرية", l, a, this::backToGroup);
    }

    // ------------------------------------------------------------------ Quran

    static final String[] SURAHS = {"الفاتحة", "البقرة", "آل عمران", "النساء", "المائدة", "الأنعام", "الأعراف",
            "الأنفال", "التوبة", "يونس", "هود", "يوسف", "الرعد", "إبراهيم", "الحجر", "النحل", "الإسراء", "الكهف", "مريم",
            "طه", "الأنبياء", "الحج", "المؤمنون", "النور", "الفرقان", "الشعراء", "النمل", "القصص", "العنكبوت", "الروم",
            "لقمان", "السجدة", "الأحزاب", "سبأ", "فاطر", "يس", "الصافات", "ص", "الزمر", "غافر", "فصلت", "الشورى",
            "الزخرف", "الدخان", "الجاثية", "الأحقاف", "محمد", "الفتح", "الحجرات", "ق", "الذاريات", "الطور", "النجم",
            "القمر", "الرحمن", "الواقعة", "الحديد", "المجادلة", "الحشر", "الممتحنة", "الصف", "الجمعة", "المنافقون",
            "التغابن", "الطلاق", "التحريم", "الملك", "القلم", "الحاقة", "المعارج", "نوح", "الجن", "المزمل", "المدثر",
            "القيامة", "الإنسان", "المرسلات", "النبأ", "النازعات", "عبس", "التكوير", "الانفطار", "المطففين", "الانشقاق",
            "البروج", "الطارق", "الأعلى", "الغاشية", "الفجر", "البلد", "الشمس", "الليل", "الضحى", "الشرح", "التين",
            "العلق", "القدر", "البينة", "الزلزلة", "العاديات", "القارعة", "التكاثر", "العصر", "الهمزة", "الفيل", "قريش",
            "الماعون", "الكوثر", "الكافرون", "النصر", "المسد", "الإخلاص", "الفلق", "الناس"};
    private static final String[] DAY_NAMES = {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};

    private QuranPlayer quranPlayer;
    private FrameLayout quranView;
    private TextView qTitle, qMeta, qAyah, qInfo, qHint;
    private FrameLayout qMid;
    private QBar qBar;
    private int qLastIdx = -1, qLastDur, qWordShown = -2, qAyahNo;
    private long qDoneMs, qDoneLetters;
    private String qAyahText = "";
    private boolean qBism;
    private String[] qWords = new String[0];
    private int[] qCum = new int[0];

    /** Thin progress bar for the surah: rounded track, gold gradient fill, soft knob. */
    private final class QBar extends View {
        float frac;
        String lStart = "", lEnd = "", lKnob = "";
        final android.graphics.Paint tp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        /** Draws text with every digit in a cell of equal width, so a running time never moves. */
        float fixedWidth(String s) {
            float cell = 0f, w = 0f;
            for (char d = '0'; d <= '9'; d++) cell = Math.max(cell, tp.measureText(String.valueOf(d)));
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                w += ch >= '0' && ch <= '9' ? cell : tp.measureText(String.valueOf(ch));
            }
            return w;
        }

        void drawFixed(Canvas c, String s, float cx, float y) {
            float cell = 0f;
            for (char d = '0'; d <= '9'; d++) cell = Math.max(cell, tp.measureText(String.valueOf(d)));
            float x = cx - fixedWidth(s) / 2f;
            for (int i = 0; i < s.length(); i++) {
                String ch = String.valueOf(s.charAt(i));
                boolean dg = s.charAt(i) >= '0' && s.charAt(i) <= '9';
                float cw = dg ? cell : tp.measureText(ch);
                c.drawText(ch, x + (cw - tp.measureText(ch)) / 2f, y, tp);
                x += cw;
            }
        }
        final android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        final android.graphics.RectF r = new android.graphics.RectF();

        QBar() {
            super(MainActivity.this);
        }

        int thick() {
            return Math.max(1, Math.round(prefs.getInt("q_bar_th", 8) * getResources().getDisplayMetrics().density / 2f));
        }

        @Override protected void onDraw(Canvas c) {
            int th = thick();
            int col = wcol("q_bar_col", 0xFFF4C95D);
            boolean rtl = prefs.getBoolean("q_bar_rtl", true), labels = prefs.getBoolean("q_bar_labels", true);
            float full = getWidth() * Math.max(20, Math.min(100, prefs.getInt("q_bar_w", 90))) / 100f;
            float lab = 0f;
            if (labels) {
                tp.setTypeface(tf(true));
                tp.setTextSize(fs(14) * Math.max(50, Math.min(250, prefs.getInt("q_bar_lsz", 100))) / 100f);
                tp.setColor(blend(col, Color.WHITE, 0.25f));
                lab = fixedWidth("-0:00:00") + dp(12);
            }
            float w = Math.max(dp(40), full - 2 * lab);
            float x0 = (getWidth() - w) / 2f, y0 = (getHeight() - th) / 2f;
            if (labels) {
                float ty = getHeight() / 2f - (tp.descent() + tp.ascent()) / 2f;
                // the bar's start (right side in Arabic) counts down, its end counts up
                drawFixed(c, rtl ? lStart : lEnd, x0 + w + lab / 2f, ty);
                drawFixed(c, rtl ? lEnd : lStart, x0 - lab / 2f, ty);
            }
            r.set(x0, y0, x0 + w, y0 + th);
            pt.setShader(null);
            pt.setColor(withAlpha(Color.WHITE, Math.max(0, Math.min(100, prefs.getInt("q_bar_track", 18))) * 255 / 100));
            c.drawRoundRect(r, th / 2f, th / 2f, pt);
            float fr = Math.max(0f, Math.min(1f, frac));
            float fx = rtl ? x0 + w - w * fr : x0 + w * fr;
            if (fr > 0.002f) {
                if (rtl) r.set(fx, y0, x0 + w, y0 + th);
                else r.set(x0, y0, fx, y0 + th);
                pt.setShader(new android.graphics.LinearGradient(rtl ? x0 + w : x0, 0, rtl ? x0 : x0 + w, 0,
                        new int[]{blend(col, Color.BLACK, 0.35f), col, blend(col, Color.WHITE, 0.35f)}, null,
                        android.graphics.Shader.TileMode.CLAMP));
                c.drawRoundRect(r, th / 2f, th / 2f, pt);
                pt.setShader(null);
                if (prefs.getBoolean("q_bar_knob", true)) {
                    pt.setColor(withAlpha(col, 90));
                    c.drawCircle(fx, y0 + th / 2f, th * 1.4f, pt);
                    pt.setColor(blend(col, Color.WHITE, 0.5f));
                    c.drawCircle(fx, y0 + th / 2f, th * 0.75f, pt);
                }
                if (prefs.getBoolean("q_bar_knobtime", true) && !lKnob.isEmpty()) {   // the reading time moves with the dot
                    tp.setTypeface(tf(true));
                    tp.setTextSize(fs(13) * Math.max(50, Math.min(250, prefs.getInt("q_bar_lsz", 100))) / 100f);
                    tp.setColor(blend(col, Color.WHITE, 0.45f));
                    float half = fixedWidth(lKnob) / 2f;
                    float kx = Math.max(x0 + half, Math.min(x0 + w - half, fx));
                    drawFixed(c, lKnob, kx, y0 - th * 1.6f - tp.descent());
                }
            }
        }
    }

    private static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    /** Latin digits, always the same width: 03:07 or 1:03:07. */
    private static String hms(long ms) {
        long s = Math.max(0, ms) / 1000;
        return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
                : String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    private static String mmss(long ms) {
        long s = Math.max(0, ms) / 1000;
        String t = s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
                : String.format(Locale.US, "%d:%02d", s / 60, s % 60);
        StringBuilder sb = new StringBuilder();
        for (char ch : t.toCharArray()) sb.append(ch >= '0' && ch <= '9' ? (char) ('٠' + (ch - '0')) : ch);
        return sb.toString();
    }

    private final Runnable qTick = new Runnable() {
        @Override public void run() {
            if (!quranRunning || (quranPlayer == null && !azkarMode)) return;
            try {
                if (azkarMode) azProgress();
                else quranProgress();
                stallCheck();
            } catch (Exception e) {
                AppLog.error("QURAN", "progress failed", e);
            }
            handler.postDelayed(this, 120L);
        }
    };

    private String qStallKey = "";
    private long qStallAt = 0L, qStartAt = 0L;
    private static final long Q_STALL_MS = 45_000L;

    /**
     * The sound must move on: if the ayah / dhikr and its position stay the same for 45 s (a stream that stopped
     * buffering, a prepare that never returns after Wi-Fi dropped), the current item is loaded again or skipped.
     */
    private void stallCheck() {
        long now = SystemClock.elapsedRealtime();
        String key;
        boolean paused;
        if (azkarMode) {
            int pos = 0;
            try {
                if (azMp != null && azReady) pos = azMp.getCurrentPosition();
            } catch (Exception ignored) {
            }
            key = azIdx + ":" + azRep + ":" + pos;
            paused = azPaused;
        } else {
            if (quranPlayer == null || quranPlayer.curIndex() < 0) {       // still reading the text: own time-outs
                qStallAt = now;
                return;
            }
            key = quranPlayer.curIndex() + ":" + quranPlayer.posMs();
            paused = quranPlayer.isPaused();
        }
        if (paused || !key.equals(qStallKey)) {
            qStallKey = key;
            qStallAt = now;
            return;
        }
        if (now - qStallAt < Q_STALL_MS) return;
        qStallAt = now;
        AppLog.info(azkarMode ? "AZKAR" : "QURAN", "sound stalled at " + key + " -> recovering (online=" + online() + ")");
        if (azkarMode) {
            azRelease();
            azNext();
        } else quranPlayer.recover(online());
    }

    /** Word colouring of the current ayah + times + progress bar, from the audio position. */
    private void quranProgress() {
        int idx = quranPlayer.curIndex(), pos = quranPlayer.posMs(), dur = quranPlayer.durMs();
        if (dur > 0 && idx == qLastIdx) qLastDur = dur;
        int n = quranPlayer.total();
        int curLetters = quranPlayer.letters(idx);
        long rest = 0;
        for (int i = idx + 1; i < n; i++) rest += quranPlayer.letters(i);
        long known = qDoneMs + (dur > 0 ? dur : 0), knownL = qDoneLetters + (dur > 0 ? curLetters : 0);
        double rate = knownL > 0 ? (double) known / knownL : 80.0;
        long total = qDoneMs + (dur > 0 ? dur : Math.round(curLetters * rate)) + Math.round(rest * rate);
        long elapsed = qDoneMs + pos;
        if (qBar != null) {
            qBar.frac = total > 0 ? (float) elapsed / total : 0f;
            qBar.lStart = "-" + hms(total - elapsed);
            qBar.lEnd = hms(elapsed);
            qBar.lKnob = hms(elapsed);
            qBar.invalidate();
        }
        if (qInfo != null && prefs.getBoolean("q_times", true)) {
            int all = quranPlayer.surahAyahs > 0 ? quranPlayer.surahAyahs : n;
            String ay = qBism ? "البسملة" : "الآية " + qAyahNo + " من " + all;
            qInfo.setText(tabDigits(ay + "     ▸ مضى " + hms(elapsed) + "     ⌛ بقي ≈ " + hms(total - elapsed)
                    + "     ◷ زمن السورة ≈ " + hms(total)));
        }
        trackWords(pos, dur);
    }

    private void trackWords(int pos, int dur) {
        if (!prefs.getBoolean("q_track", true) || dur <= 0 || qWords.length == 0) return;
        int all = qCum[qCum.length - 1];
        float f = Math.max(0f, Math.min(1f, (float) pos / dur + prefs.getInt("q_lead", 0) / 100f));
        int w = 0;
        while (w < qWords.length - 1 && qCum[w] < f * all) w++;
        if (w != qWordShown) {
            qWordShown = w;
            paintAyah(w);
        }
    }

    private void setAyahWords(String text) {
        qWords = text.trim().split("\\s+");
        qCum = new int[qWords.length];
        int c = 0;
        for (int i = 0; i < qWords.length; i++) {
            c += Math.max(1, qWords[i].replaceAll("[\\u064B-\\u065F\\u0670\\u0640\\u06D6-\\u06ED]", "").length());
            qCum[i] = c;
        }
        qWordShown = -2;
    }

    /** cur < 0: nothing read yet; otherwise words before cur are "read", word cur is highlighted. */
    private void paintAyah(int cur) {
        if (qAyah == null) return;
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        boolean track = prefs.getBoolean("q_track", true);
        int readC = wcol("q_read_col", 0xFFF4C95D), curC = wcol("q_cur_col", 0xFFFFE9A8), base = wcol("q_text_col", Color.WHITE);
        for (int i = 0; i < qWords.length; i++) {
            if (i > 0) sb.append(" ");
            int st = sb.length();
            sb.append(qWords[i]);
            int col = !track || cur < 0 ? base : i < cur ? readC : i == cur ? curC : base;
            sb.setSpan(new android.text.style.ForegroundColorSpan(col), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (track && i == cur && prefs.getBoolean("q_cur_glow", true))
                sb.setSpan(new android.text.style.BackgroundColorSpan(withAlpha(readC, 46)), st, sb.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (!qBism) {
            int st = sb.length();
            sb.append("  ﴿").append(arDigits(qAyahNo)).append("﴾");
            sb.setSpan(new android.text.style.ForegroundColorSpan(0xFFF4C95D), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.RelativeSizeSpan(0.8f), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        qAyah.setText(sb);
    }

    /** Largest text size at which the whole ayah fits the middle area (never under the header or the footer). */
    private void fitAyah() {
        if (qAyah == null || qMid == null) return;
        int w = qMid.getWidth() - qAyah.getPaddingLeft() - qAyah.getPaddingRight();
        int h = qMid.getHeight() - qAyah.getPaddingTop() - qAyah.getPaddingBottom();
        if (w <= 0 || h <= 0) {
            qMid.post(this::fitAyah);
            return;
        }
        float max = fs(48) * prefs.getInt("q_text_pct", 100) / 100f, min = fs(12);
        android.text.TextPaint tp = new android.text.TextPaint(qAyah.getPaint());
        CharSequence txt = qAyah.getText();
        float size = max;
        while (size > min) {
            tp.setTextSize(size);
            android.text.StaticLayout sl = new android.text.StaticLayout(txt, tp, w, android.text.Layout.Alignment.ALIGN_CENTER,
                    1.45f, 0f, false);
            if (sl.getHeight() <= h) break;
            size *= 0.93f;
        }
        qAyah.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(min, size));
    }
    private boolean quranRunning;
    /** Another app was on screen when the reading started; which "after" setting applies; started by hand. */
    private boolean quranReturn, qAfterTest;
    private String qAfter = AfterEvent.QURAN;
    private int quranRetry;
    private String quranReciterShown = "";

    private interface IntCb {
        void on(int v);
    }

    private String quranDefaultReciter() {
        return prefs.getString("quran_reciter", "Alafasy_128kbps");
    }

    private String quranBase(String key) {
        if ("custom".equals(key)) return prefs.getString("quran_custom_base", "");
        return "https://everyayah.com/data/" + key + "/";
    }

    private static String arDigits(int n) {
        StringBuilder sb = new StringBuilder();
        for (char c : String.valueOf(n).toCharArray()) sb.append((char) ('٠' + (c - '0')));
        return sb.toString();
    }

    /** Scheduled item waiting for its exact time after the app came to the front early (0 = none). */
    long quranDue = 0L;
    JSONObject quranPending;
    private final Runnable quranDueRun = () -> {
        JSONObject o = quranPending;
        quranPending = null;
        quranDue = 0L;
        if (o != null) startQuran(o, false);
    };

    private void quranAt(JSONObject o, long due) {
        handler.removeCallbacks(quranDueRun);
        quranPending = o;
        quranDue = due;
        AppLog.info("QURAN", "front early, reading starts in " + (due - System.currentTimeMillis()) / 1000L + " s");
        handler.postDelayed(quranDueRun, Math.max(0L, due - System.currentTimeMillis()));
    }

    private static String secsLabel(int s) {
        if (s < 60) return s + " ث";
        return s / 60 + " د" + (s % 60 == 0 ? "" : " " + s % 60 + " ث");
    }

    private void startQuran(final JSONObject o, final boolean test) {
        if (o.has("z")) {
            startAzkar(o, test);
            return;
        }
        final boolean kh = o.has("kh");
        if (quranRunning) {
            if (!test && (kh || qKhatma)) startLater(o);
            return;
        }
        if (!test && !kh && !prefs.getBoolean("quran_on", true)) return;
        if (adhanRunning) {                                           // adhan first, then the reading
            if (quranRetry++ < 40) handler.postDelayed(() -> startQuran(o, test), 20_000L);
            return;
        }
        quranRetry = 0;
        if (!test && soundMode() != 0) {
            AppLog.info("QURAN", "not played: phone is silent / vibrate / do-not-disturb");
            notifyMissedReading(o, Notify.QURAN);
            return;
        }
        if (!test) {
            String key = o.optLong("id") + "@" + System.currentTimeMillis() / (10 * 60_000L);
            if (key.equals(prefs.getString("quran_last", ""))) return;
            prefs.edit().putString("quran_last", key).apply();
        }
        int[] part = {Math.max(1, Math.min(114, o.optInt("s", 1))), o.optInt("a", 0), o.optInt("b", 0)};
        String r = o.optString("r", "");
        if (kh) {                                                     // where the khatma stands, up to the end of today's part
            Khatma.Plan plan = Khatma.plan(prefs, o, System.currentTimeMillis());
            int pos = Khatma.pos(prefs);
            qKhatmaTo = plan.to;
            part = Khatma.part(pos, plan.to);
            r = prefs.getString("kh_r", "");
            AppLog.info("KHATMA", "reading of " + plan.pages + " page(s) from page " + Khatma.pageOf(pos));
        }
        if (r.isEmpty()) r = quranDefaultReciter();
        final List<String> bases = new ArrayList<>();
        if (quranBase(r).isEmpty()) {
            toast("لم يُحدَّد رابط القارئ المخصص");
            return;
        }
        bases.add(quranBase(r));
        for (String alt : QuranPlayer.altFolders(r)) bases.add("https://everyayah.com/data/" + alt + "/");
        quranReciterShown = QuranPlayer.reciterName(r);
        quranRunning = true;
        qKhatma = kh;
        qNoteAt = 0;
        if (notice != null && retNoteUntil == 0) notice.hide();
        quranReturn = fromApp(test);
        qAfterTest = test;
        qAfter = AfterEvent.QURAN;
        qStartAt = qStallAt = SystemClock.elapsedRealtime();
        qStallKey = "";
        AppLog.info("QURAN", "start surah " + part[0] + " " + part[1] + "-" + part[2] + " reciter " + r
                + " fromApp=" + quranReturn);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        lastInput = SystemClock.elapsedRealtime();
        sleepTried = false;
        pendingReturn = null;
        try {
            if (topDlg != null) topDlg.dismiss();
        } catch (Exception ignored) {
        }
        if (railOpen) closeRail(false);
        if (sizeH > 0) applyStage(0, false);
        pauseNativeVideo();
        setSurah(part);
        try {
            HaHook.send(this, "quran_start", -1, new JSONObject().put("surah", qSurah).put("surah_ar", SURAHS[qSurah - 1]));
        } catch (Exception ignored) {
        }
        buildQuranView("سورة " + SURAHS[qSurah - 1]);
        int tvq = prefs.getInt("tvvol_quran", 0);
        float vol = tvq > 0 ? 1f : prefs.getInt("quran_vol", 70) / 100f;
        TvVolume.apply(this, tvq, "quran");
        playSurah(bases, vol);
    }

    /** part = {surah, from ayah, to ayah} (0 = from the start / to the end). */
    private void setSurah(int[] part) {
        qLastIdx = -1;
        qLastDur = 0;
        qDoneMs = 0;
        qDoneLetters = 0;
        qSurah = part[0];
        qFrom = part[1];
        qTo = part[2];
    }

    /** Reads the surah of {@link #setSurah} on the open reading screen. */
    private void playSurah(final List<String> bases, final float vol) {
        quranPlayer = new QuranPlayer(this, qSurah, qFrom, qTo, bases, vol, new QuranPlayer.Cb() {
            @Override
            public void onAyah(int ayah, String text, boolean bismillah, int index, int total) {
                if (!quranRunning || qAyah == null) return;
                if (qLastIdx >= 0 && index != qLastIdx) {
                    qDoneMs += qLastDur;
                    qDoneLetters += quranPlayer.letters(qLastIdx);
                }
                qLastIdx = index;
                qLastDur = 0;
                qAyahNo = ayah;
                qBism = bismillah;
                qAyahText = text;
                if (qKhatma) prefs.edit().putInt("kh_pos", Khatma.posOf(qSurah, Math.max(1, ayah))).apply();
                setAyahWords(text);
                paintAyah(-1);
                fitAyah();
                if (qMeta != null && quranPlayer != null) qMeta.setText(quranMetaText());
                handler.removeCallbacks(qTick);
                handler.post(qTick);
            }

            @Override
            public void onDone() {
                AppLog.info("QURAN", "finished");
                if (qKhatma) khatmaSurahDone(bases, vol);
                else stopQuran(true);
            }

            @Override
            public void onError(String msg) {
                toast(msg);
                stopQuran(true);
            }
        });
        quranPlayer.start();
    }

    /** A surah of a khatma reading is over: the next one follows on the same screen, or the reading ends. */
    private void khatmaSurahDone(List<String> bases, float vol) {
        int pos = Khatma.posOf(qSurah, qTo) + 1;
        if (pos > Khatma.LAST) {
            Khatma.finished(prefs, System.currentTimeMillis());
            QuranSched.schedule(this);
            handler.removeCallbacks(qTick);
            qBism = true;                                             // no ayah number behind this text
            qAyahText = "تمّت ختمة القرآن، تقبّل الله";
            setAyahWords(qAyahText);
            paintAyah(-1);
            fitAyah();
            if (qInfo != null) qInfo.setText("");
            final QuranPlayer done = quranPlayer;
            handler.postDelayed(() -> {
                if (quranRunning && quranPlayer == done) stopQuran(true);
            }, 7000L);
            return;
        }
        prefs.edit().putInt("kh_pos", pos).apply();
        if (pos > qKhatmaTo) {
            stopQuran(true);
            return;
        }
        quranPlayer.stop();
        setSurah(Khatma.part(pos, qKhatmaTo));
        if (qTitle != null) qTitle.setText(surahTitle("سورة " + SURAHS[qSurah - 1]));
        qStallAt = SystemClock.elapsedRealtime();
        AppLog.info("KHATMA", "goes on with surah " + qSurah + " " + qFrom + "-" + qTo);
        playSurah(bases, vol);
    }

    private static String surahTitle(String t) { return "۞  " + t + "  ۞"; }

    // A khatma reading and another reading or adhkar that are due while one of them plays wait for each other.

    /** The reading on screen belongs to the khatma, and its last place. */
    private boolean qKhatma;
    private int qKhatmaTo;
    private final List<JSONObject> quranLate = new ArrayList<>();
    private boolean lateFromApp;

    /** Another app is behind the reading that starts now (also when it follows one that covered that app). */
    private boolean fromApp(boolean test) {
        boolean r = !test && (lateFromApp || !resumed && HomeWatch.previousIsRealApp());
        lateFromApp = false;
        return r;
    }

    /** Starts the item when the reading on screen is over, up to an hour later. */
    private void startLater(JSONObject o) {
        for (JSONObject x : quranLate) if (x.optLong("id") == o.optLong("id")) return;
        try {
            o.put("until", System.currentTimeMillis() + 3_600_000L);
        } catch (Exception ignored) {
        }
        quranLate.add(o);
        AppLog.info("QURAN", "item " + o.optLong("id") + " waits, something else is playing");
        handler.removeCallbacks(quranLateRun);
        handler.postDelayed(quranLateRun, 5000L);
    }

    private final Runnable quranLateRun = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            long now = System.currentTimeMillis();
            for (Iterator<JSONObject> it = quranLate.iterator(); it.hasNext(); )
                if (it.next().optLong("until") < now) it.remove();
            if (destroyed || quranLate.isEmpty()) {
                lateFromApp = false;
                return;
            }
            if (!quranRunning && !adhanRunning && annView == null && iqView == null && quranPending == null
                    && !WakeScheduler.inWindow(prefs)) {
                JSONObject o = quranLate.remove(0);
                AppLog.info("QURAN", "item " + o.optLong("id") + " starts late");
                if (resumed) startQuran(o, false);
                else sendBroadcast(new Intent(MainActivity.this, QuranReceiver.class).putExtra("id", o.optLong("id"))
                        .putExtra("due", now));                       // brings the launcher to the front first
            }
            if (!quranLate.isEmpty()) handler.postDelayed(this, 5000L);
        }
    };

    private int qSurah, qFrom, qTo;
    private Typeface qTfCache;
    private int qTfIdx = -1;

    /** The ayah font can differ from the launcher's font (0 = same as the launcher). */
    private Typeface quranTf() {
        int f = prefs.getInt("q_font", 4);
        boolean bold = prefs.getBoolean("q_font_bold", false);
        if (f <= 0 || f >= FONT_FILES.length) return tf(true);
        int key = f * 2 + (bold ? 1 : 0);
        if (qTfCache == null || qTfIdx != key) {
            try {
                qTfCache = Typeface.createFromAsset(getAssets(), "fonts/" + FONT_FILES[f][bold ? 1 : 0] + ".ttf");
                qTfIdx = key;
            } catch (Throwable t) {
                return tf(true);
            }
        }
        return qTfCache;
    }

    private String quranMetaText() {
        StringBuilder sb = new StringBuilder("🎙 ").append(quranReciterShown);
        if (quranPlayer != null) {
            String rv = quranPlayer.revelation;
            if ("Meccan".equalsIgnoreCase(rv)) sb.append("   •   مكية");
            else if ("Medinan".equalsIgnoreCase(rv)) sb.append("   •   مدنية");
            if (quranPlayer.surahAyahs > 0) {
                sb.append("   •   ").append(arDigits(quranPlayer.surahAyahs)).append(" آية");
                int a = Math.max(1, qFrom), b = qTo <= 0 ? quranPlayer.surahAyahs : Math.min(qTo, quranPlayer.surahAyahs);
                if (a > 1 || b < quranPlayer.surahAyahs) sb.append("   •   من ").append(arDigits(a)).append(" إلى ").append(arDigits(b));
            }
        }
        if (qKhatma) sb.append("   •   الختمة: صفحة ").append(arDigits(Khatma.pageOf(Khatma.pos(prefs))))
                .append(" من ").append(arDigits(Khatma.PAGES));
        return sb.toString();
    }

    private String quranHint() {
        return isTvDevice(this) ? "OK: إيقاف مؤقت / متابعة   •   رجوع: إنهاء القراءة"
                : "لمسة: إيقاف مؤقت / متابعة   •   رجوع: إنهاء القراءة";
    }

    private void buildQuranView(String title) {
        quranView = new FrameLayout(this);
        int bga = Math.max(50, Math.min(100, prefs.getInt("q_bg_alpha", 96)));
        quranView.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(0xFF06140E, bga * 255 / 100), withAlpha(0xFF020604, bga * 255 / 100)}));
        quranView.setClickable(true);
        if (!isTvDevice(this)) quranView.setOnClickListener(v -> toggleQuranPause());
        quranView.setElevation(dp(30));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(24), dp(12), dp(24), 0);
        quranView.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        qTitle = new TextView(this);
        qTitle.setTypeface(tf(true));
        qTitle.setTextColor(wcol("q_title_col", 0xFFF4C95D));
        qTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(30) * prefs.getInt("q_title_pct", 100) / 100f);
        qTitle.setGravity(Gravity.CENTER);
        qTitle.setTextDirection(View.TEXT_DIRECTION_RTL);
        qTitle.setIncludeFontPadding(false);
        qTitle.setText(surahTitle(title));
        col.addView(qTitle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        qMeta = new TextView(this);
        qMeta.setTypeface(tf(false));
        qMeta.setTextColor(0xCCFFFFFF);
        qMeta.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(15) * prefs.getInt("q_title_pct", 100) / 100f);
        qMeta.setGravity(Gravity.CENTER);
        qMeta.setTextDirection(View.TEXT_DIRECTION_RTL);
        qMeta.setSingleLine(!portrait());
        if (portrait()) qMeta.setMaxLines(2);
        qMeta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        qMeta.setText(quranMetaText());
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.topMargin = dp(6);
        col.addView(qMeta, mp);

        View line = new View(this);
        line.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00F4C95D, 0xCCF4C95D, 0x00F4C95D}));
        LinearLayout.LayoutParams lnp = new LinearLayout.LayoutParams(Math.round(sizeW * 0.55f), Math.max(1, dp(1)));
        lnp.topMargin = dp(10);
        lnp.bottomMargin = dp(6);
        col.addView(line, lnp);

        qMid = new FrameLayout(this);                                  // the ayah gets all the space left: no overlap
        qAyah = new TextView(this);
        qAyah.setTypeface(quranTf());
        qAyah.setTextColor(wcol("q_text_col", Color.WHITE));
        qAyah.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(38));
        qAyah.setGravity(Gravity.CENTER);
        qAyah.setTextDirection(View.TEXT_DIRECTION_RTL);
        qAyah.setLineSpacing(0f, 1.45f);
        qAyah.setPadding(dp(16), dp(4), dp(16), dp(4));
        qAyah.setText("جارٍ التجهيز…");
        qMid.addView(qAyah, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        col.addView(qMid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        qInfo = new TextView(this);
        qInfo.setTypeface(tf(false));
        qInfo.setTextColor(0xCCFFFFFF);
        qInfo.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(15));
        qInfo.setGravity(Gravity.CENTER);
        qInfo.setTextDirection(View.TEXT_DIRECTION_RTL);
        qInfo.setSingleLine(!portrait());
        qInfo.setVisibility(prefs.getBoolean("q_times", true) ? View.VISIBLE : View.GONE);
        col.addView(qInfo, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        qHint = new TextView(this);
        qHint.setTypeface(tf(false));
        qHint.setTextColor(0x88FFFFFF);
        qHint.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(12));
        qHint.setGravity(Gravity.CENTER);
        qHint.setText(quranHint());
        qHint.setVisibility(prefs.getBoolean("q_hint", true) ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = dp(3);
        col.addView(qHint, hp);

        qBar = new QBar();
        qBar.setVisibility(prefs.getBoolean("q_bar", true) ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(qBar.thick() * 3 + dp(4), Math.round(fs(14) * prefs.getInt("q_bar_lsz", 100) / 100f * 1.6f))
                        + (prefs.getBoolean("q_bar_knobtime", true) ? Math.round(fs(13) * prefs.getInt("q_bar_lsz", 100) / 100f * 2.4f) : 0));
        bp.topMargin = dp(4);
        bp.bottomMargin = fine("q_bar_mb", dp(10));
        col.addView(qBar, bp);

        root.addView(quranView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Re-applies the look settings while a reading is on screen. */
    private final Runnable quranLookLive = () -> {
        if (!quranRunning || quranView == null) return;
        root.removeView(quranView);
        buildQuranView(azkarMode ? azTitle : "سورة " + SURAHS[Math.max(1, Math.min(114, qSurah)) - 1]);
        if (azkarMode && qMeta != null) qMeta.setText(azMeta());
        setAyahWords(qAyahText);
        paintAyah(qWordShown >= 0 ? qWordShown : -1);
        fitAyah();
    };

    private void showQuranLook() {
        styleLive = quranLookLive;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showQuranLook;
        l.add("— شريط التقدم أسفل الشاشة —");
        a.add(back);
        cdToggle(l, a, "إظهار شريط التقدم", "q_bar", true, back);
        cdColor(l, a, "لون الشريط (تلقائي = ذهبي)", "q_bar_col", 0, WX_COL_NAMES, back);
        cdNum(l, a, "سماكة الشريط", "q_bar_th", 8, 1, 40, "", back, false);
        cdNum(l, a, "عرض الشريط", "q_bar_w", 90, 20, 100, "%", back, false);
        cdNum(l, a, "وضوح المسار الفارغ", "q_bar_track", 18, 0, 100, "%", back, false);
        cdToggle(l, a, "نقطة مضيئة في رأس الشريط (موضع القراءة)", "q_bar_knob", true, back);
        cdToggle(l, a, "اتجاه الشريط من اليمين لليسار", "q_bar_rtl", true, back);
        cdToggle(l, a, "الوقت يمشي فوق النقطة اللامعة", "q_bar_knobtime", true, back);
        cdToggle(l, a, "الوقت على طرفي الشريط (بداية: الباقي، نهاية: المنقضي)", "q_bar_labels", true, back);
        cdNum(l, a, "حجم خط وقت الشريط", "q_bar_lsz", 100, 50, 250, "%", back, false);
        cdNum(l, a, "البعد عن أسفل الشاشة", "q_bar_mb", fineSteps(dp(10)), 0, 200, "", back, true);
        l.add("— نص الآيات —");
        a.add(back);
        final String[] qfn = FONT_NAMES.clone();
        qfn[0] = "نفس خط اللانشر";
        l.add("🔤  خط الآيات:  " + qfn[Math.max(0, Math.min(qfn.length - 1, prefs.getInt("q_font", 4)))]);
        a.add(() -> choice("خط الآيات (مستقل عن خط اللانشر)", qfn, prefs.getInt("q_font", 4), i -> {
            prefs.edit().putInt("q_font", i).apply();
            runStyleLive();
            back.run();
        }, back));
        cdToggle(l, a, "خط الآيات عريض", "q_font_bold", false, back);
        cdToggle(l, a, "تتبّع وتلوين الكلمات مع التلاوة", "q_track", true, back);
        cdColor(l, a, "لون المقروء (تلقائي = ذهبي)", "q_read_col", 0, WX_COL_NAMES, back);
        cdColor(l, a, "لون الكلمة الحالية", "q_cur_col", 0, WX_COL_NAMES, back);
        cdToggle(l, a, "إضاءة خفيفة خلف الكلمة الحالية", "q_cur_glow", true, back);
        cdColor(l, a, "لون غير المقروء (تلقائي = أبيض)", "q_text_col", 0, WX_COL_NAMES, back);
        cdNum(l, a, "أقصى حجم لنص الآية", "q_text_pct", 100, 40, 250, "%", back, false);
        cdNum(l, a, "تقديم/تأخير التلوين عن الصوت (سالب = أبطأ)", "q_lead", 0, -30, 30, "%", back, false);
        l.add("— العنوان والمعلومات —");
        a.add(back);
        cdNum(l, a, "حجم اسم السورة والقارئ", "q_title_pct", 100, 50, 250, "%", back, false);
        cdColor(l, a, "لون اسم السورة", "q_title_col", 0, WX_COL_NAMES, back);
        cdToggle(l, a, "إظهار الأوقات (الآية، مضى، بقي)", "q_times", true, back);
        cdToggle(l, a, "إظهار تلميح الأزرار", "q_hint", true, back);
        cdNum(l, a, "عتامة الخلفية", "q_bg_alpha", 96, 50, 100, "%", back, false);
        menu("🎨 مظهر صفحة القرآن والأذكار", l, a, this::backToGroup);
    }

    private void toggleQuranPause() {
        if (azkarMode) {
            try {
                if (azMp != null) {
                    if (azPaused) azMp.start();
                    else azMp.pause();
                    azPaused = !azPaused;
                }
            } catch (Exception ignored) {
            }
            if (qTitle != null) qTitle.setAlpha(azPaused ? 0.5f : 1f);
            toast(azPaused ? "إيقاف مؤقت" : "متابعة");
            return;
        }
        if (quranPlayer == null) return;
        if (quranPlayer.isPaused()) quranPlayer.resume();
        else quranPlayer.pause();
        if (qTitle != null) qTitle.setAlpha(quranPlayer.isPaused() ? 0.5f : 1f);
        if (qHint != null) qHint.setText(quranPlayer.isPaused() ? isTvDevice(this) ? "⏸ متوقف مؤقتاً — OK للمتابعة"
                : "⏸ متوقف مؤقتاً — المس الشاشة للمتابعة" : quranHint());
        toast(quranPlayer.isPaused() ? "إيقاف مؤقت" : "متابعة");
    }

    private void stopQuran(boolean returnToApp) {
        if (!quranRunning) return;
        quranRunning = false;
        qKhatma = false;
        TvVolume.restore(this, "quran end");
        handler.removeCallbacks(qTick);
        if (azkarMode) {
            azkarMode = false;
            azRelease();
            HaHook.send(this, "azkar_end", -1, null);
        } else HaHook.send(this, "quran_end", -1, null);
        if (quranPlayer != null) quranPlayer.stop();
        quranPlayer = null;
        if (quranView != null) {
            root.removeView(quranView);
            quranView = null;
        }
        qBar = null;
        // FLAG_KEEP_SCREEN_ON stays: the launcher runs its own saver (dim → black → sleep). Clearing it let the
        // device's screensaver start over the launcher 10 min after each adhan / Quran (stuck on the Mawaqit logo).
        resumeNativeVideo();
        if (returnToApp && !quranLate.isEmpty() && !WakeScheduler.inWindow(prefs)) {   // the one that waited comes first
            lateFromApp = quranReturn;
            handler.removeCallbacks(quranLateRun);
            handler.postDelayed(quranLateRun, 1500L);
        } else if (returnToApp) leaveAfter(qAfter, quranReturn, qAfterTest);
        else {
            if (sizeH > 0) applyStage(0, false);                      // the launcher's main page
            handler.postDelayed(() -> WakeUtil.resumeMedia(this), 400L);
        }
        syncAfterIdle();
    }

    // ---- schedule editor

    private String whenLabel(JSONObject o) {
        String t = o.optString("t", "fix");
        int h = o.optInt("h", 0);
        if ("fix".equals(t)) return String.format(java.util.Locale.US, "%02d:%02d", h / 60, h % 60);
        String pn = PRAYER_NAMES[Math.max(0, Math.min(4, o.optInt("p", 0)))];
        if (h == 0) return "عند أذان " + pn;
        return ("pre".equals(t) ? "قبل " : "بعد ") + pn + " بـ " + h + " د";
    }

    private String daysLabel(int mask) {
        if (mask == 127 || mask == 0) return "كل يوم";
        if (mask == 32) return "الجمعة";
        if (mask == 62) return "الاثنين–الجمعة";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) if ((mask & (1 << i)) != 0) sb.append(sb.length() > 0 ? "، " : "").append(DAY_NAMES[i]);
        return sb.toString();
    }

    private String rangeLabel(JSONObject o) {
        int a = o.optInt("a", 0), b = o.optInt("b", 0);
        return a <= 1 && b <= 0 ? "كاملة" : "الآيات " + Math.max(1, a) + "–" + (b <= 0 ? "النهاية" : String.valueOf(b));
    }

    private String itemLabel(JSONObject o) {
        String r = o.optString("r", "");
        return (o.optBoolean("on", true) ? "●  " : "○  ") + "سورة " + SURAHS[Math.max(1, Math.min(114, o.optInt("s", 1))) - 1]
                + " (" + rangeLabel(o) + ") • " + daysLabel(o.optInt("d", 127)) + " • " + whenLabel(o)
                + (r.isEmpty() ? "" : " • " + QuranPlayer.reciterName(r));
    }

    private void saveQuranItems(JSONArray ar) {
        prefs.edit().putString("quran_items", ar.toString()).apply();
        QuranSched.schedule(this);
    }

    private void putQuranItem(JSONObject o) {
        try {
            JSONArray ar = QuranSched.items(prefs);
            boolean done = false;
            for (int i = 0; i < ar.length(); i++)
                if (ar.optJSONObject(i).optLong("id") == o.optLong("id")) {
                    ar.put(i, o);
                    done = true;
                }
            if (!done) ar.put(o);
            saveQuranItems(ar);
        } catch (Exception e) {
            AppLog.error("QURAN", "save item", e);
        }
    }

    private void removeQuranItem(long id) {
        try {
            JSONArray ar = QuranSched.items(prefs), out = new JSONArray();
            for (int i = 0; i < ar.length(); i++) if (ar.optJSONObject(i).optLong("id") != id) out.put(ar.get(i));
            saveQuranItems(out);
        } catch (Exception e) {
            AppLog.error("QURAN", "remove item", e);
        }
    }

    private JSONObject newQuranItem(int surah, int from, int to, String t, int h, int p, int days) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", System.currentTimeMillis()).put("s", surah).put("a", from).put("b", to).put("r", "")
                    .put("t", t).put("h", h).put("p", p).put("d", days).put("on", true);
        } catch (Exception ignored) {
        }
        return o;
    }

    /** Pick a surah and a reciter, and the reading starts right away. */
    private void quranNow() {
        final String[] names = new String[114];
        for (int i = 0; i < 114; i++) names[i] = (i + 1) + ".  " + SURAHS[i];
        choice("استمع الآن — اختر السورة", names, Math.max(0, prefs.getInt("q_now_s", 18) - 1), si -> {
            final int surah = si + 1;
            prefs.edit().putInt("q_now_s", surah).apply();
            final String[] rn = new String[QuranPlayer.RECITERS.length + 1];
            rn[0] = "القارئ الافتراضي";
            for (int i = 0; i < QuranPlayer.RECITERS.length; i++) rn[i + 1] = QuranPlayer.RECITERS[i][1];
            choice("القارئ — سورة " + SURAHS[si], rn, prefs.getInt("q_now_r", 0), ri -> {
                prefs.edit().putInt("q_now_r", ri).apply();
                JSONObject o = newQuranItem(surah, 0, 0, "fix", 0, 0, 127);
                try {
                    if (ri > 0) o.put("r", QuranPlayer.RECITERS[ri - 1][0]);
                } catch (Exception ignored) {
                }
                pendingReturn = null;
                startQuran(o, true);
            }, this::quranNow);
        }, this::showQuranSettings);
    }

    /** Everything about the Quran and nothing else. */
    private void showQuranSettings() {
        openTab("quran", this::showQuranSettings);
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showQuranSettings;
        l.add("▶  استمع الآن (بدون جدولة)");
        a.add(this::quranNow);
        final int n = QuranSched.items(prefs).length();
        l.add("🗓  القراءة المجدولة:  " + (!prefs.getBoolean("quran_on", true) ? "إيقاف" : n == 0 ? "لا قراءات بعد" : "تشغيل  •  العدد " + n));
        a.add(this::showQuranSchedule);
        l.add("📗  ختمة القرآن:  " + (prefs.getBoolean("kh_on", false) ? "الصفحة " + Khatma.pageOf(Khatma.pos(prefs)) + " من " + Khatma.PAGES
                : prefs.getLong("kh_last", 0L) > 0L ? "اكتملت آخر ختمة " + dayText(prefs.getLong("kh_last", 0L)) : "إيقاف"));
        a.add(this::showKhatma);
        l.add("🎙  القارئ ومستوى الصوت:  " + QuranPlayer.reciterName(quranDefaultReciter()));
        a.add(this::showQuranVoice);
        l.add("🎨  مظهر صفحة القرآن (تتبّع الكلمات، شريط التقدم، الألوان…)");
        a.add(this::showQuranLook);
        long nx = prefs.getLong("next_quran", 0L);
        JSONObject ni = QuranSched.find(prefs, prefs.getLong("next_quran_id", -1L));
        l.add("ℹ  القراءة القادمة:  " + (nx == 0L || ni == null || !ni.has("z") && !ni.has("kh") && !prefs.getBoolean("quran_on", true) ? "—"
                : (ni.has("kh") ? "ورد الختمة" : ni.has("z") ? ni.optString("zt")
                : "سورة " + SURAHS[Math.max(1, Math.min(114, ni.optInt("s", 1))) - 1]) + "  "
                + new java.text.SimpleDateFormat("EEE HH:mm", java.util.Locale.getDefault()).format(new java.util.Date(nx))));
        a.add(this::showQuranSettings);
        menu("📖 القرآن الكريم", l, a, this::showLauncherSettings);
    }

    private static String placeText(int pos) {
        int[] x = Khatma.at(pos);
        return "سورة " + SURAHS[x[0] - 1] + "، الآية " + x[1];
    }

    private static String dayText(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return DAY_NAMES[c.get(Calendar.DAY_OF_WEEK) - 1] + " " + c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)];
    }

    private static final int[] KH_DAYS = {7, 10, 15, 29, 30, 60, 90, 180, 365};
    private static final String[] KH_DAY_NAMES = {"أسبوع", "10 أيام", "15 يوماً", "29 يوماً (رمضان)", "30 يوماً", "شهران",
            "3 أشهر", "6 أشهر", "سنة", "عدد آخر…"};

    /** Switched on, or started over: the days count from today, unless it waits for Ramadan. */
    private void khatmaBegin() {
        if (!prefs.getBoolean("kh_ram", false) && (Khatma.pos(prefs) == 1 || !prefs.contains("kh_start")))
            prefs.edit().putLong("kh_start", Khatma.midnight(System.currentTimeMillis())).apply();
        QuranSched.schedule(this);
    }

    private void khatmaPlace(int pos, Runnable back) {
        prefs.edit().putInt("kh_pos", pos).apply();
        back.run();
    }

    /** Everything about the khatma, inside the Quran tab. */
    private void showKhatma() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showKhatma;
        final Runnable planned = () -> {
            QuranSched.schedule(this);
            back.run();
        };
        final int pos = Khatma.pos(prefs), days = Khatma.days(prefs), n = Khatma.times(prefs).length();
        final long now = System.currentTimeMillis(), start = Khatma.start(prefs, now);
        final boolean ram = prefs.getBoolean("kh_ram", false);
        l.add("ℹ  الموضع:  " + placeText(pos) + "   •   الجزء " + Khatma.juzOf(pos) + "   •   الصفحة " + Khatma.pageOf(pos) + " من " + Khatma.PAGES);
        a.add(back);
        if (n > 0) {
            Khatma.Plan p = Khatma.plan(prefs, null, now);
            l.add("ℹ  الورد القادم:  " + p.pages + " صفحة (حوالي " + p.pages * Khatma.MIN_PER_PAGE + " دقيقة)   •   "
                    + (start > now ? "تبدأ " + dayText(start) + " و" : "") + "تنتهي " + dayText(p.end)
                    + (p.late ? "   •   بعد الموعد بسبب قراءات فاتت" : ""));
            a.add(back);
        }
        int done = prefs.getInt("kh_done", 0);
        if (done > 0) {
            l.add("ℹ  ختمات مكتملة:  " + done);
            a.add(back);
        }
        l.add("📗  تشغيل الختمة (تبدأ القراءات وحدها في أوقاتها):  " + onOff(prefs.getBoolean("kh_on", false)));
        a.add(() -> {
            boolean on = !prefs.getBoolean("kh_on", false);
            prefs.edit().putBoolean("kh_on", on).apply();
            if (on) khatmaBegin();
            else QuranSched.schedule(this);
            back.run();
        });
        l.add("▶  اقرأ الورد التالي الآن (يُحسب من الختمة)");
        a.add(() -> {
            pendingReturn = null;
            try {
                startQuran(new JSONObject().put("kh", true), true);
            } catch (Exception ignored) {
            }
        });
        l.add("📅  مدة الختمة:  " + days + " يوم");
        a.add(() -> choice("مدة الختمة", KH_DAY_NAMES, Arrays.binarySearch(KH_DAYS, days), i -> {
            if (i == KH_DAYS.length) {
                numberDialog("عدد الأيام", "kh_days", 30, 1, 1000, " يوم", null, null, planned, back);
                return;
            }
            prefs.edit().putInt("kh_days", KH_DAYS[i]).apply();
            planned.run();
        }, back));
        l.add("🌙  تبدأ الختمة:  " + (ram ? "مع أول رمضان (حسب التاريخ الهجري في التطبيق)" : dayText(start)));
        a.add(() -> choice("تبدأ الختمة", new String[]{"اليوم", "غداً", "مع أول رمضان"}, ram ? 2 : -1, i -> {
            SharedPreferences.Editor e = prefs.edit().putBoolean("kh_ram", i == 2);
            if (i < 2) e.putLong("kh_start", Khatma.dayAfter(System.currentTimeMillis(), i));
            e.apply();
            planned.run();
        }, back));
        l.add("⏰  أوقات القراءة:  " + (n == 0 ? "لا أوقات بعد" : khatmaTimesText()));
        a.add(this::showKhatmaTimes);
        l.add("↻  تعويض ما فات (الإيقاف: المقدار ثابت وتتأخر النهاية):  " + onOff(prefs.getBoolean("kh_catch", true)));
        a.add(() -> {
            prefs.edit().putBoolean("kh_catch", !prefs.getBoolean("kh_catch", true)).apply();
            back.run();
        });
        l.add("🔁  ابدأ ختمة جديدة بعد الانتهاء:  " + onOff(prefs.getBoolean("kh_rep", false)));
        a.add(() -> {
            prefs.edit().putBoolean("kh_rep", !prefs.getBoolean("kh_rep", false)).apply();
            back.run();
        });
        String r = prefs.getString("kh_r", "");
        l.add("🎙  القارئ:  " + (r.isEmpty() ? "الافتراضي (" + QuranPlayer.reciterName(quranDefaultReciter()) + ")" : QuranPlayer.reciterName(r)));
        a.add(() -> pickQuranReciter(true, k -> {
            prefs.edit().putString("kh_r", k).apply();
            back.run();
        }, back));
        l.add("📖  أكمل من جزء…");
        a.add(() -> {
            String[] j = new String[30];
            for (int i = 0; i < 30; i++) j[i] = "الجزء " + (i + 1) + "  •  " + placeText(Khatma.juzStart(i + 1));
            choice("أكمل من جزء…", j, Khatma.juzOf(pos) - 1, i -> khatmaPlace(Khatma.juzStart(i + 1), back), back);
        });
        l.add("📖  أكمل من سورة وآية…");
        a.add(() -> pickQuranSurah(s -> {
            int[] x = Khatma.at(pos);
            prefs.edit().putInt("kh_tmp", s == x[0] ? x[1] : 1).apply();
            numberDialog("سورة " + SURAHS[s - 1] + ": من الآية رقم", "kh_tmp", 1, 1, Khatma.AYAHS[s - 1], "", null, null,
                    () -> khatmaPlace(Khatma.posOf(s, prefs.getInt("kh_tmp", 1)), back), back);
        }, back));
        l.add("⏮  ابدأ من أول المصحف");
        a.add(() -> choice("الموضع يرجع إلى الفاتحة وتبدأ المدة من اليوم", new String[]{"إلغاء", "نعم، من البداية"}, -1, i -> {
            if (i == 1) {
                prefs.edit().putInt("kh_pos", 1).apply();
                khatmaBegin();
            }
            back.run();
        }, back));
        menu("📗 ختمة القرآن", l, a, this::showQuranSettings);
    }

    private String khatmaTimesText() {
        StringBuilder sb = new StringBuilder();
        JSONArray t = Khatma.times(prefs);
        for (int i = 0; i < t.length(); i++) sb.append(i > 0 ? "   •   " : "").append(whenLabel(t.optJSONObject(i)));
        return sb.toString();
    }

    /** The times of day the khatma is read at. */
    private void showKhatmaTimes() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showKhatmaTimes;
        final JSONArray t = Khatma.times(prefs);
        int[] m = Khatma.minutes(prefs);
        for (int i = 0; i < m.length; i++) {
            final int at = i;
            JSONObject o = t.optJSONObject(i);
            l.add("⏰  " + whenLabel(o) + (m[i] >= 0 && !"fix".equals(o.optString("t")) ? ":  اليوم " + hm((m[i] + 1440) % 1440) : ""));
            a.add(() -> choice("وقت قراءة الختمة", new String[]{"تغيير الوقت", "حذف هذا الوقت"}, -1, k -> {
                if (k == 0) {
                    pickQuranWhen((ty, h, p) -> saveKhatmaTime(t, at, ty, h, p), back);
                    return;
                }
                JSONArray out = new JSONArray();
                for (int x = 0; x < t.length(); x++) if (x != at) out.put(t.opt(x));
                saveKhatmaTimes(out);
            }, back));
        }
        if (t.length() < Khatma.MAX_TIMES) {
            l.add("➕  إضافة وقت");
            a.add(() -> pickQuranWhen((ty, h, p) -> saveKhatmaTime(t, t.length(), ty, h, p), back));
        }
        menu("⏰ أوقات القراءة", l, a, this::showKhatma);
    }

    private void saveKhatmaTime(JSONArray t, int at, String type, int h, int prayer) {
        try {
            t.put(at, new JSONObject().put("t", type).put("p", prayer).put("h", h));
        } catch (Exception ignored) {
        }
        saveKhatmaTimes(t);
    }

    private void saveKhatmaTimes(JSONArray t) {
        prefs.edit().putString("kh_times", t.toString()).apply();
        QuranSched.schedule(this);
        showKhatmaTimes();
    }

    /** The readings that start by themselves. */
    private void showQuranSchedule() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showQuranSchedule;
        l.add("📖  جدولة القرآن:  " + onOff(prefs.getBoolean("quran_on", true)));
        a.add(() -> {
            prefs.edit().putBoolean("quran_on", !prefs.getBoolean("quran_on", true)).apply();
            QuranSched.schedule(this);
            showQuranSchedule();
        });
        final JSONArray ar = QuranSched.items(prefs);
        for (int i = 0; i < ar.length(); i++) {
            final JSONObject o = ar.optJSONObject(i);
            if (o == null) continue;
            l.add(itemLabel(o));
            a.add(() -> showQuranItem(o.optLong("id")));
        }
        l.add("➕  إضافة جدول (سورة ← نطاق ← وقت ← أيام)");
        a.add(this::quranAdd);
        l.add("⚡  قوالب جاهزة (الكهف الجمعة، البقرة ليلاً، الملك بعد العشاء…)");
        a.add(this::quranTemplates);
        l.add("⏰  يفتح التطبيق قبل القراءة المجدولة والأذكار بـ:  "
                + secsLabel((int) (QuranSched.openLeadMs(prefs) / 1000L)));
        a.add(() -> numberDialog("يظهر التطبيق قبل القراءة المجدولة أو الأذكار بكم ثانية (1 ث – 10 د)",
                QuranSched.OPEN_KEY, QuranSched.OPEN_DEF, QuranSched.OPEN_MIN, QuranSched.OPEN_MAX, " ث", null, null,
                () -> {
                    QuranSched.schedule(this);
                    showQuranSchedule();
                }, back));
        if (!isTvDevice(this)) notifyRow(l, a, "🔔  إشعار إذا لم تبدأ القراءة لأن الجوال صامت", Notify.QURAN, back);
        afterRow(l, a, "بعد القرآن المجدول", AfterEvent.QURAN, back);
        menu("🗓 القراءة المجدولة", l, a, this::showQuranSettings);
    }

    private void showQuranVoice() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showQuranVoice;
        l.add("🎙  القارئ الافتراضي:  " + QuranPlayer.reciterName(quranDefaultReciter()));
        a.add(() -> pickQuranReciter(false, k -> {
            prefs.edit().putString("quran_reciter", k).apply();
            showQuranVoice();
        }, back));
        l.add("🔗  رابط قارئ مخصص (مجلد ملفات 001001.mp3 …):  "
                + (prefs.getString("quran_custom_base", "").isEmpty() ? "غير محدد" : "محدد"));
        a.add(() -> promptText("رابط المجلد الذي فيه ملفات الآيات (SSSAAA.mp3)", "https://…/folder/",
                prefs.getString("quran_custom_base", ""), v -> {
                    prefs.edit().putString("quran_custom_base", v).apply();
                    showQuranVoice();
                }));
        l.add("📺  صوت التلفاز وقت القراءة (رقم عدّاد التلفاز):  " + tvVolLabel("tvvol_quran", "بدون تغيير"));
        a.add(() -> tvVolumeDialog("صوت التلفاز وقت القراءة", "tvvol_quran", "بدون تغيير", back));
        l.add("🔊  مستوى صوت القرآن:  " + (prefs.getInt("tvvol_quran", 0) > 0 ? "100% (صوت التلفاز مضبوط بالرقم)"
                : prefs.getInt("quran_vol", 70) + "%"));
        a.add(() -> numberDialog("مستوى صوت القرآن", "quran_vol", 70, 5, 100, "%", null, null, back, back));
        menu("🎙 القارئ ومستوى الصوت", l, a, this::showQuranSettings);
    }

    private void showQuranItem(final long id) {
        final JSONObject o = QuranSched.find(prefs, id);
        if (o == null) {
            showQuranSchedule();
            return;
        }
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = () -> showQuranItem(id);
        l.add("▶  تشغيل الآن (تجربة)");
        a.add(() -> {
            toast("بدأت القراءة");
            startQuran(o, true);
        });
        l.add("⏻  الحالة:  " + onOff(o.optBoolean("on", true)));
        a.add(() -> {
            try {
                o.put("on", !o.optBoolean("on", true));
            } catch (Exception ignored) {
            }
            putQuranItem(o);
            showQuranItem(id);
        });
        l.add("⏰  الوقت:  " + whenLabel(o));
        a.add(() -> pickQuranWhen((t, h, p) -> {
            try {
                o.put("t", t).put("h", h).put("p", p);
            } catch (Exception ignored) {
            }
            putQuranItem(o);
            showQuranItem(id);
        }, back));
        l.add("📅  الأيام:  " + daysLabel(o.optInt("d", 127)));
        a.add(() -> pickQuranDays(m -> {
            try {
                o.put("d", m);
            } catch (Exception ignored) {
            }
            putQuranItem(o);
            showQuranItem(id);
        }, back));
        l.add("📖  السورة والنطاق:  " + SURAHS[Math.max(1, Math.min(114, o.optInt("s", 1))) - 1] + " (" + rangeLabel(o) + ")");
        a.add(() -> pickQuranSurah(s -> pickQuranRange((x, y) -> {
            try {
                o.put("s", s).put("a", x).put("b", y);
            } catch (Exception ignored) {
            }
            putQuranItem(o);
            showQuranItem(id);
        }, back), back));
        l.add("🎙  القارئ:  " + (o.optString("r", "").isEmpty() ? "الافتراضي (" + QuranPlayer.reciterName(quranDefaultReciter()) + ")"
                : QuranPlayer.reciterName(o.optString("r"))));
        a.add(() -> pickQuranReciter(true, k -> {
            try {
                o.put("r", k);
            } catch (Exception ignored) {
            }
            putQuranItem(o);
            showQuranItem(id);
        }, back));
        l.add("🗑  حذف هذا الجدول");
        a.add(() -> {
            removeQuranItem(id);
            showQuranSchedule();
        });
        menu("📖 " + itemLabel(o), l, a, this::showQuranSchedule);
    }

    private void quranAdd() {
        final Runnable back = this::showQuranSchedule;
        pickQuranSurah(s -> pickQuranRange((x, y) -> pickQuranWhen((t, h, p) -> pickQuranDays(m -> {
            putQuranItem(newQuranItem(s, x, y, t, h, p, m));
            toast("أُضيف الجدول");
            showQuranSchedule();
        }, back), back), back), back);
    }

    private void quranTemplates() {
        final Runnable back = this::showQuranSchedule;
        final String[] names = {"سورة الكهف — يوم الجمعة بعد الفجر بساعة", "سورة البقرة — يومياً الساعة 01:00",
                "سورة الملك — يومياً بعد العشاء بـ 15 دقيقة", "سورة يس — يومياً بعد الفجر بـ 20 دقيقة",
                "سورة السجدة — يومياً قبل المغرب بـ 30 دقيقة"};
        choice("قوالب جاهزة (يمكن تعديل وقتها وقارئها بعد الإضافة)", names, -1, i -> {
            JSONObject o;
            if (i == 0) o = newQuranItem(18, 0, 0, "post", 60, 0, 32);
            else if (i == 1) o = newQuranItem(2, 0, 0, "fix", 60, 0, 127);
            else if (i == 2) o = newQuranItem(67, 0, 0, "post", 15, 4, 127);
            else if (i == 3) o = newQuranItem(36, 0, 0, "post", 20, 0, 127);
            else o = newQuranItem(32, 0, 0, "pre", 30, 3, 127);
            putQuranItem(o);
            toast("أُضيف — عدّل الوقت أو القارئ بالضغط عليه");
            showQuranSchedule();
        }, back);
    }

    private void pickQuranSurah(final IntCb cb, final Runnable back) {
        final String[] names = new String[114];
        for (int i = 0; i < 114; i++) names[i] = (i + 1) + ".  سورة " + SURAHS[i];
        choice("اختر السورة", names, -1, i -> cb.on(i + 1), back);
    }

    private interface RangeCb {
        void on(int from, int to);
    }

    private void pickQuranRange(final RangeCb cb, final Runnable back) {
        choice("نطاق القراءة", new String[]{"السورة كاملة", "من آية إلى آية…"}, -1, i -> {
            if (i == 0) {
                cb.on(0, 0);
                return;
            }
            numberDialog("من الآية رقم", "q_from", 1, 1, 286, "", null, null, () ->
                    numberDialog("إلى الآية رقم", "q_to", 10, 1, 286, "", null, null, () -> {
                        int x = prefs.getInt("q_from", 1), y = prefs.getInt("q_to", 10);
                        cb.on(Math.min(x, y), Math.max(x, y));
                    }, back), back);
        }, back);
    }

    private interface WhenCb {
        void on(String type, int h, int prayer);
    }

    private void pickQuranWhen(final WhenCb cb, final Runnable back) {
        choice("متى تبدأ القراءة؟", new String[]{"في ساعة محددة من اليوم", "بعد صلاة (بعدد دقائق)", "قبل صلاة (بعدد دقائق)"},
                -1, i -> {
                    if (i == 0) {
                        numberDialog("الساعة (0 – 23)", "q_h", 1, 0, 23, "", null, null, () ->
                                numberDialog("الدقيقة (0 – 59)", "q_m", 0, 0, 59, "", null, null, () ->
                                        cb.on("fix", prefs.getInt("q_h", 1) * 60 + prefs.getInt("q_m", 0), 0), back),
                                back);
                        return;
                    }
                    final String t = i == 1 ? "post" : "pre";
                    choice("أي صلاة؟", PRAYER_NAMES, -1, pi ->
                            numberDialog(t.equals("post") ? "بعد الأذان بكم دقيقة؟" : "قبل الأذان بكم دقيقة؟", "q_off", 15, 0,
                                    240, " د", "مباشرة", null, () -> cb.on(t, prefs.getInt("q_off", 15), pi), back),
                            back);
                }, back);
    }

    private void pickQuranDays(final IntCb cb, final Runnable back) {
        choice("في أي أيام؟", new String[]{"كل يوم", "الجمعة فقط", "من الاثنين إلى الجمعة", "أيام محددة…"}, -1, i -> {
            if (i == 0) cb.on(127);
            else if (i == 1) cb.on(32);
            else if (i == 2) cb.on(62);
            else {
                final boolean[] on = new boolean[7];
                dialog("اختر الأيام").setMultiChoiceItems(DAY_NAMES, on, null)
                        .setPositiveButton("حفظ", (d, w) -> {
                            int m = 0;
                            for (int k = 0; k < 7; k++) if (on[k]) m |= 1 << k;
                            cb.on(m == 0 ? 127 : m);
                        }).setNegativeButton("إلغاء", (d, w) -> back.run()).show();
            }
        }, back);
    }

    private void pickQuranReciter(boolean withDefault, final StrCb cb, final Runnable back) {
        final List<String> keys = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        if (withDefault) {
            keys.add("");
            names.add("الافتراضي (" + QuranPlayer.reciterName(quranDefaultReciter()) + ")");
        }
        for (String[] r : QuranPlayer.RECITERS) {
            keys.add(r[0]);
            names.add(r[1]);
        }
        keys.add("custom");
        names.add("قارئ مخصص (الرابط المحدد في الإعدادات)");
        choice("اختر القارئ", names.toArray(new String[0]), -1, i -> cb.on(keys.get(i)), back);
    }

    private interface StrCb {
        void on(String v);
    }

    // ------------------------------------------------------------------ Adhan

    private android.media.MediaPlayer adhanMp, duaMp;
    private TextView duaView;
    private LinearLayout adhanCard, duaBox;          // "أذان …" while the adhan plays; the du'a text after it
    private QBar adhanBar, duaBar;                   // how far the adhan / du'a is, and the time left
    private long duaT0, duaMs;                       // du'a shown as text only: start and length
    private boolean adhanRunning, adhanReturn, duaTimeUp, duaAudioDone, adhanEndScheduled;
    private static final String DUA_TEXT = "اللَّهُمَّ رَبَّ هَذِهِ الدَّعْوَةِ التَّامَّةِ، وَالصَّلَاةِ الْقَائِمَةِ،\n"
            + "آتِ مُحَمَّدًا الْوَسِيلَةَ وَالْفَضِيلَةَ،\nوَابْعَثْهُ مَقَامًا مَحْمُودًا الَّذِي وَعَدْتَهُ";

    private long guardUntil;
    private int guardTries;

    /**
     * After a reboot other launchers (Fire TV / Google TV home) may open after us. For a few minutes we check that
     * Mawaqit Home is the app in front and bring it back if not, so the prayer times are what the screen shows.
     */
    private final Runnable guardTick = new Runnable() {
        @Override public void run() {
            if (destroyed || System.currentTimeMillis() > guardUntil || !prefs.getBoolean("boot_guard", true)) return;
            if (!resumed && !adhanRunning && !quranRunning) {
                if (++guardTries > 5) {
                    AppLog.info("GUARD", "another app keeps the front; giving up");
                    return;
                }
                AppLog.info("GUARD", "not in front after boot, bringing the launcher back");
                try {
                    Intent i = new Intent(MainActivity.this, MainActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                    startActivity(i);
                } catch (Exception e) {
                    AppLog.error("GUARD", "failed", e);
                }
            }
            handler.postDelayed(this, 3_000L);
        }
    };

    private void handleAdhanIntent(Intent in) {
        if (in == null) return;
        if (in.getBooleanExtra("boot_guard", false)) {
            in.removeExtra("boot_guard");
            AppLog.info("GUARD", "boot start received, watching the front for 3 minutes");
            guardUntil = System.currentTimeMillis() + 3 * 60_000L;
            guardTries = 0;
            handler.removeCallbacks(guardTick);
            handler.postDelayed(guardTick, 1_500L);
        }
        openFromNotification(in);
        long qid = in.getLongExtra("quran", -1L);
        if (qid >= 0) {
            long qat = in.getLongExtra("quran_at", 0L);
            long qdue = in.getLongExtra("quran_due", qat);
            in.removeExtra("quran");
            long now = System.currentTimeMillis();
            if (now - Math.max(qat, qdue) <= 5 * 60_000L) {
                JSONObject qo = QuranSched.find(prefs, qid);
                if (qo != null) {
                    for (JSONObject x : QuranSched.dueWith(prefs, qo, qdue)) startLater(x);
                    if (qdue > now + 500L) quranAt(qo, qdue);   // opened q_open_secs early: read at the exact time
                    else startQuran(qo, false);
                }
            }
            return;
        }
        int idx = in.getIntExtra("adhan", -1);
        if (idx < 0) return;
        long at = in.getLongExtra("adhan_at", 0L);
        in.removeExtra("adhan");
        final boolean tst = in.getBooleanExtra("adhan_test", false);
        in.removeExtra("adhan_test");
        long target = in.getLongExtra("adhan_target", 0L);
        in.removeExtra("adhan_target");
        if (System.currentTimeMillis() - at > 5 * 60_000L) return;        // stale intent (e.g. app restarted later)
        int lead = Math.max(0, Math.min(10, prefs.getInt("adhan_pre_secs", 3)));
        if (tst && target == 0L) target = System.currentTimeMillis() + lead * 1000L;
        announceAdhan(idx, target, tst);
    }

    // ---- "the adhan will be raised now" announcement, a few seconds before the adhan

    private android.speech.tts.TextToSpeech tts;
    private boolean ttsOk;

    private void initTts() {
        if (tts != null) return;
        try {
            tts = new android.speech.tts.TextToSpeech(getApplicationContext(), status -> {
                if (status != android.speech.tts.TextToSpeech.SUCCESS) return;
                int r = tts.setLanguage(new Locale("ar"));
                ttsOk = r >= android.speech.tts.TextToSpeech.LANG_AVAILABLE;
                AppLog.info("TTS", "Arabic voice " + (ttsOk ? "available" : "not available (" + r + ")"));
            });
        } catch (Throwable t) {
            AppLog.error("TTS", "init failed", t);
        }
    }

    private void speak(String text) {
        try {
            if (!prefs.getBoolean("pre_speak", true) || tts == null || !ttsOk) return;
            tts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ann");
        } catch (Throwable t) {
            AppLog.error("TTS", "speak failed", t);
        }
    }

    private TextView annView;
    private Boolean annReturn;
    private Runnable annGo;

    private void hideAnnounce() {
        if (annGo != null) handler.removeCallbacks(annGo);
        annGo = null;
        if (annView != null) {
            root.removeView(annView);
            annView = null;
        }
    }

    private void announceAdhan(final int idx, long target, final boolean test) {
        long wait = target - System.currentTimeMillis();
        if (adhanRunning || annView != null || wait <= 400L || wait > 15_000L) {
            startAdhan(idx, test);
            return;
        }
        if (!test) {
            String key = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date())
                    + "-" + idx;
            if (!prefs.getBoolean("adhan_on", false) || key.equals(prefs.getString("adhan_last", "")) || soundMode() != 0) {
                startAdhan(idx, test);                                   // nothing will play: let it handle that
                return;
            }
        }
        annReturn = !resumed && HomeWatch.previousIsRealApp();
        AppLog.info("ADHAN", "previous app: " + HomeWatch.lastForeign + " -> came from an app: " + annReturn);
        if (quranRunning) stopQuran(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        lastInput = SystemClock.elapsedRealtime();
        pendingReturn = null;
        try {
            if (topDlg != null) topDlg.dismiss();
        } catch (Exception ignored) {
        }
        if (railOpen) closeRail(false);
        if (sizeH > 0) applyStage(0, false);
        hideStripNow();
        pauseNativeVideo();
        String nm = idx >= 0 && idx < 5 ? PRAYER_NAMES[idx] : "";
        if (idx == 1 && Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) nm = "الجمعة";
        TextView t = new TextView(this);
        t.setText("🕌  سيُرفع الآن أذان " + nm);
        t.setTextColor(Color.WHITE);
        t.setTypeface(tf(true));
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(30));
        t.setGravity(Gravity.CENTER);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setPadding(dp(32), dp(20), dp(32), dp(20));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xE6081510);
        g.setCornerRadius(dp(24));
        g.setStroke(Math.max(1, dp(2)), 0xFFF4C95D);
        t.setBackground(g);
        t.setElevation(dp(40));
        t.setAlpha(0f);
        root.addView(t, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        t.animate().alpha(1f).setDuration(350L).start();
        annView = t;
        applyWeatherVis(true);
        if (HaHook.cecOn(this, prefs) && !SamsungTv.on(prefs)) WakeUtil.adbOneTouchPlay(this);   // make sure the TV shows this device now
        speak("سيُرفع الآن أذان " + nm);
        AppLog.info("ADHAN", "announcing " + nm + ", adhan in " + wait + " ms");
        annGo = () -> {
            annGo = null;
            startAdhan(idx, test);
        };
        handler.postDelayed(annGo, wait);
    }

    private void startAdhan(int idx, boolean test) {
        if (adhanRunning) return;
        if (quranRunning) stopQuran(false);                         // the adhan always comes first
        if (!test) {
            if (!prefs.getBoolean("adhan_on", false)) return;
            String key = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date())
                    + "-" + idx;
            if (key.equals(prefs.getString("adhan_last", ""))) return;
            prefs.edit().putString("adhan_last", key).apply();
            int sm = soundMode();
            if (sm != 0) {                                     // phone on vibrate / silent / do-not-disturb
                AppLog.info("ADHAN", "not played: sound mode " + sm);
                if (sm == 1) vibrateAlert();
                return;
            }
        }
        adhanReturn = annReturn != null ? annReturn : !resumed && HomeWatch.previousIsRealApp();
        annReturn = null;
        hideAnnounce();
        adhanRunning = true;
        AdhanPrep.launcherPlaying = true;
        adhanIdxCur = idx;
        adhanTestCur = test;
        adhanAtCur = System.currentTimeMillis();
        final boolean sounding = playPrepared(idx, test);            // sound first, then the screen
        if (!test) HaHook.send(this, "adhan_start", idx, null);
        applyWeatherVis(true);
        adhanEndScheduled = false;
        duaTimeUp = false;
        duaAudioDone = false;
        AppLog.info("ADHAN", "start " + (idx >= 0 && idx < 5 ? PRAYER_NAMES[idx] : "test") + " fromApp=" + adhanReturn);
        TvVolume.apply(this, TvVolume.forAdhan(prefs, idx), "adhan " + (idx >= 0 && idx < 5 ? PRAYER_NAMES[idx] : "test"));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        lastInput = SystemClock.elapsedRealtime();
        sleepTried = false;
        pendingReturn = null;
        try {
            if (topDlg != null) topDlg.dismiss();
        } catch (Exception ignored) {
        }
        if (railOpen) closeRail(false);
        if (sizeH > 0) applyStage(0, false);
        hideStripNow();
        pauseNativeVideo();
        handler.postDelayed(adhanGuard, 10 * 60_000L);
        showAdhanCard(idx);
        if (sounding) return;
        String pick = AdhanPrep.ownSound(prefs, idx);
        final String chosen = !pick.isEmpty() ? pick : prefs.getString("adhan_url", "");
        String u = localSound(chosen);
        if (u == null && !pick.isEmpty()) u = localSound(prefs.getString("adhan_url", ""));   // per-prayer file missing
        if (u == null) {                                  // nothing on the device yet: built-in adhan, never the network
            u = AdhanPrep.builtInAdhan(this, idx);
            AppLog.info("ADHAN", "chosen sound not on the device (" + chosen + ") -> built-in adhan");
        }
        playAdhanFrom(u, idx, true);
    }

    /** Goes on with the sound {@link AdhanPrep} made ready (it may already be sounding). False: nothing was ready. */
    private boolean playPrepared(int idx, boolean test) {
        AdhanPrep p = AdhanPrep.take(idx, test);
        if (p == null) return false;
        adhanMp = p.player();
        adhanPrepared = true;
        try {
            adhanMp.setOnPreparedListener(null);
            listenAdhan(adhanMp, idx, true, "prepared");
            if (p.startedAt() > 0) {
                AppLog.info("ADHAN", "took over the sound, playing for " + (System.currentTimeMillis() - p.startedAt()) + " ms");
            } else {
                adhanMp.start();
                AppLog.info("ADHAN", "prepared sound started");
                if (!test) AdhanPrep.logMatch(this, idx, System.currentTimeMillis());
            }
            return true;
        } catch (Exception e) {
            AppLog.error("ADHAN", "prepared sound failed", e);
            releaseAdhanMp();
            return false;
        }
    }

    // ---- progress of the adhan and of the du'a after it (setting adhan_bar)

    /** Screen width; before the first layout (opened by the adhan alarm) the display's own. */
    private int cardSpace() {
        return sizeW > 0 ? sizeW : getResources().getDisplayMetrics().widthPixels;
    }

    private LinearLayout eventCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(26), dp(18), dp(26), dp(18));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xE6081510);
        g.setCornerRadius(dp(22));
        g.setStroke(Math.max(1, dp(2)), 0xFFF4C95D);
        box.setBackground(g);
        box.setElevation(dp(20));
        return box;
    }

    /** The bar under the text (same look as the Quran bar); null when it is switched off. */
    private QBar addEventBar(LinearLayout box) {
        if (!prefs.getBoolean("adhan_bar", true)) return null;
        QBar b = new QBar();
        b.lStart = "--:--";
        b.lEnd = "00:00";
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                eventBarWidth(),
                Math.max(b.thick() * 3 + dp(4), Math.round(fs(14) * prefs.getInt("q_bar_lsz", 100) / 100f * 1.6f)));
        lp.topMargin = dp(10);
        box.addView(b, lp);
        return b;
    }

    private int eventBarWidth() {
        return Math.min(dp(460), Math.round(cardSpace() * 0.75f));
    }

    /** After a rotation (the activity is not rebuilt): the bar follows the new width. */
    private void fitEventBar(QBar b) {
        if (b == null || b.getLayoutParams() == null) return;
        b.getLayoutParams().width = eventBarWidth();
        b.requestLayout();
    }

    private void setEventBar(QBar b, long pos, long dur) {
        if (b == null || dur <= 0) return;
        pos = Math.max(0, Math.min(dur, pos));
        b.frac = (float) pos / dur;
        b.lStart = "-" + hms(dur - pos);
        b.lEnd = hms(pos);
        b.invalidate();
    }

    /** "أذان الظهر" with the bar, for as long as the adhan sounds. */
    private void showAdhanCard(int idx) {
        hideAdhanCard();
        if (!prefs.getBoolean("adhan_bar", true)) return;
        String nm = idx >= 0 && idx < 5 ? " " + PRAYER_NAMES[idx] : "";
        if (idx == 1 && Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) nm = " الجمعة";
        adhanCard = eventCard();
        TextView t = text(30, true);
        t.setText("🕌  أذان" + nm);
        t.setGravity(Gravity.CENTER);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        adhanCard.addView(t);
        if (idx == 3 && ram != null) {
            TextView f = text(18, false);
            f.setText("حان وقت الإفطار  •  تقبّل الله صيامكم");
            f.setGravity(Gravity.CENTER);
            f.setTextDirection(View.TEXT_DIRECTION_RTL);
            adhanCard.addView(f);
        }
        adhanBar = addEventBar(adhanCard);
        root.addView(adhanCard, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        handler.removeCallbacks(eventBarTick);
        handler.post(eventBarTick);
    }

    private void hideAdhanCard() {
        if (adhanCard != null) root.removeView(adhanCard);
        adhanCard = null;
        adhanBar = null;
    }

    private final Runnable eventBarTick = new Runnable() {
        @Override public void run() {
            if (!adhanRunning || (adhanBar == null && duaBar == null)) return;
            try {
                if (adhanBar != null) {
                    if (adhanMp != null && adhanPrepared) setEventBar(adhanBar, adhanMp.getCurrentPosition(), adhanMp.getDuration());
                } else if (duaMs > 0) {
                    setEventBar(duaBar, SystemClock.elapsedRealtime() - duaT0, duaMs);
                } else if (duaAudioDone) {
                    setEventBar(duaBar, 1, 1);
                } else if (duaMp != null) {
                    setEventBar(duaBar, duaMp.getCurrentPosition(), duaMp.getDuration());
                }
            } catch (Exception ignored) {                                // player between two states
            }
            handler.postDelayed(this, 200L);
        }
    };

    private boolean adhanPrepared;
    private final Runnable adhanStall = this::onAdhanStall;

    private void onAdhanStall() {
        if (!adhanRunning || adhanMp == null || adhanPrepared) return;
        AppLog.info("ADHAN", "sound did not start within 6 s -> built-in adhan");
        releaseAdhanMp();
        playAdhanFrom(AdhanPrep.builtInAdhan(this, adhanIdxCur), adhanIdxCur, false);
    }

    /** Plays one source; if it fails or hangs (e.g. waiting for the network), falls back to the built-in adhan once. */
    private void playAdhanFrom(final String u, final int idx, final boolean canFallBack) {
        handler.removeCallbacks(adhanStall);
        adhanPrepared = false;
        try {
            adhanMp = new android.media.MediaPlayer();
            adhanMp.setAudioStreamType(android.media.AudioManager.STREAM_MUSIC);
            setSource(adhanMp, u);
            float v = adhanVolume();
            adhanMp.setVolume(v, v);
            adhanMp.setOnPreparedListener(m -> {
                adhanPrepared = true;
                handler.removeCallbacks(adhanStall);
                if (!adhanRunning || m != adhanMp) return;
                AppLog.info("ADHAN", "playing, length " + m.getDuration() / 1000 + " s (" + (u.startsWith("http") ? "network" : "on device") + ")");
                m.start();
                if (!adhanTestCur) AdhanPrep.logMatch(this, idx, System.currentTimeMillis());
            });
            listenAdhan(adhanMp, idx, canFallBack, u);
            adhanMp.prepareAsync();
            if (canFallBack) handler.postDelayed(adhanStall, 6000L);
        } catch (Exception e) {
            AppLog.error("ADHAN", "play failed: " + u, e);
            releaseAdhanMp();
            if (canFallBack) playAdhanFrom(AdhanPrep.builtInAdhan(this, idx), idx, false);
            else afterAdhan();
        }
    }

    private void listenAdhan(android.media.MediaPlayer mp, final int idx, final boolean canFallBack, final String u) {
        mp.setOnCompletionListener(m -> afterAdhan());
        mp.setOnErrorListener((m, what, extra) -> {
            AppLog.info("ADHAN", "audio error what=" + what + " extra=" + extra + " url=" + u);
            handler.removeCallbacks(adhanStall);
            if (canFallBack && adhanRunning) {
                releaseAdhanMp();
                playAdhanFrom(AdhanPrep.builtInAdhan(this, idx), idx, false);
            } else {
                toast("تعذّر تشغيل صوت الأذان — جرّب صوتاً آخر");
                afterAdhan();
            }
            return true;
        });
    }

    private void setSource(android.media.MediaPlayer mp, String u) throws java.io.IOException {
        if (u.startsWith("android.resource:") || u.startsWith("content:")) mp.setDataSource(this, android.net.Uri.parse(u));
        else mp.setDataSource(u);
    }

    // ---- adhan / du'a sounds live on the device, so they never wait for the network

    private final java.util.Set<String> audioDownloading = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    private static final String[] SOUND_KEYS = {"adhan_url", "adhan_fajr_url", "adhan_p_1", "adhan_p_2", "adhan_p_3",
            "adhan_p_4", "adhan_fri_url", "adhan_dua_url"};

    /** Local playable path/URI for a chosen sound, or null if it is not on the device (a download is started). */
    private String localSound(String u) {
        if (u == null || u.isEmpty()) return null;
        String here = AdhanPrep.onDevice(this, u);
        if (here != null) return here;
        if (u.startsWith(libPrefix())) fetchLibIfMissing(new File(u).getName());
        else if (u.startsWith("http")) cacheSound(u, AdhanPrep.cacheFile(this, u));
        return null;
    }

    /** Copies every chosen adhan / du'a sound onto the device (library files and links), quietly in the background. */
    private void prefetchSounds() {
        for (String k : SOUND_KEYS) localSound(prefs.getString(k, ""));
    }

    private void cacheSound(final String url, final File f) {
        if (!online() || !audioDownloading.add(f.getAbsolutePath())) return;
        new Thread(() -> {
            try {
                File dir = f.getParentFile();
                if (dir != null) dir.mkdirs();
                java.net.HttpURLConnection h = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                h.setRequestProperty("User-Agent", "MawaqitHome");
                h.setInstanceFollowRedirects(true);
                h.setConnectTimeout(12000);
                h.setReadTimeout(60000);
                if (h.getResponseCode() / 100 != 2) throw new java.io.IOException("HTTP " + h.getResponseCode());
                File tmp = new File(f.getPath() + ".part");
                try (java.io.InputStream in = h.getInputStream(); java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                if (tmp.length() < 1000 || !tmp.renameTo(f)) throw new java.io.IOException("bad file");
                AppLog.info("AUDIO", "saved on device for offline adhan (" + f.length() / 1024 + " KB)");
            } catch (Exception e) {
                AppLog.info("AUDIO", "offline copy failed: " + e);
            } finally {
                audioDownloading.remove(f.getAbsolutePath());
            }
        }, "audiocache").start();
    }

    private final Runnable adhanGuard = () -> {
        if (adhanRunning) {
            AppLog.info("ADHAN", "guard timeout");
            endAdhan();
        }
    };

    private void releaseAdhanMp() {
        try {
            if (adhanMp != null) adhanMp.release();
        } catch (Exception ignored) {
        }
        adhanMp = null;
    }

    private void afterAdhan() {
        if (!adhanRunning) return;
        releaseAdhanMp();
        hideAdhanCard();
        if (duaView != null || duaMp != null) return;                    // already in the du'a phase
        final long minMs = Math.max(1, prefs.getInt("adhan_dua_secs", 20)) * 1000L;
        final boolean text = prefs.getBoolean("adhan_dua_show", true);
        final String auChosen = prefs.getString("adhan_dua_url", "");
        String auLocal = localSound(auChosen);
        if (auLocal == null && !auChosen.isEmpty()) {
            auLocal = "android.resource://" + getPackageName() + "/" + R.raw.dua_offline;
            AppLog.info("ADHAN", "du'a sound not on the device -> built-in du'a");
        }
        final String au = auLocal == null ? "" : auLocal;
        if (au.isEmpty()) {                                              // text only: timed by the setting
            if (text) showDuaText(minMs);
            duaAudioDone = true;
            handler.postDelayed(() -> {
                duaTimeUp = true;
                duaCheck();
            }, text ? minMs : 0L);
            return;
        }
        // With a du'a recording the text appears exactly when the recording starts, is highlighted word by
        // word along the recording, and disappears when it ends - so text and voice always agree.
        duaTimeUp = true;
        final Runnable fallback = () -> {
            if (!adhanRunning) return;
            if (text && duaView == null) showDuaText(minMs);
            else if (text) startDuaTimer(minMs);
            duaAudioDone = true;
            duaTimeUp = false;
            handler.postDelayed(() -> {
                duaTimeUp = true;
                duaCheck();
            }, text ? minMs : 0L);
        };
        try {
            duaMp = new android.media.MediaPlayer();
            duaMp.setAudioStreamType(android.media.AudioManager.STREAM_MUSIC);
            setSource(duaMp, au);
            float v = adhanVolume();
            duaMp.setVolume(v, v);
            final boolean[] duaStarted = {false};
            handler.postDelayed(() -> {
                if (duaStarted[0] || !adhanRunning || duaView != null) return;
                AppLog.info("ADHAN", "du'a sound did not start within 6 s -> text only");
                try {
                    if (duaMp != null) duaMp.release();
                } catch (Exception ignored) {
                }
                duaMp = null;
                fallback.run();
            }, 6000L);
            duaMp.setOnPreparedListener(m -> {
                duaStarted[0] = true;
                if (!adhanRunning || m != duaMp) return;
                if (text) showDuaText(0L);
                m.start();
                if (text) startDuaSync();
            });
            duaMp.setOnCompletionListener(m -> {
                handler.removeCallbacks(duaTickR);
                duaAudioDone = true;
                duaCheck();
            });
            duaMp.setOnErrorListener((m, w, e) -> {
                AppLog.info("ADHAN", "dua audio error " + w + "/" + e);
                handler.removeCallbacks(duaTickR);
                fallback.run();
                return true;
            });
            duaMp.prepareAsync();
        } catch (Exception e) {
            AppLog.error("ADHAN", "dua play failed", e);
            fallback.run();
        }
    }

    private final Runnable duaTickR = new Runnable() {
        @Override
        public void run() {
            try {
                if (duaMp == null || duaView == null || !adhanRunning) return;
                int d = duaMp.getDuration(), pos = duaMp.getCurrentPosition();
                if (d > 0) {
                    float lead = prefs.getInt("adhan_dua_lead", 4) / 100f;
                    float f = Math.max(0f, Math.min(1f, (pos / (float) d - lead) / (1f - lead - 0.03f)));
                    paintDua(f);
                }
            } catch (Exception ignored) {
            }
            handler.postDelayed(this, 120L);
        }
    };

    /** Colours the du'a words that have been recited so far (weighted by word length). */
    private void paintDua(float f) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\S+").matcher(DUA_TEXT);
        List<int[]> w = new ArrayList<>();
        float total = 0f;
        while (m.find()) {
            w.add(new int[]{m.start(), m.end()});
            total += m.end() - m.start() + 1;
        }
        SpannableString sp = new SpannableString(DUA_TEXT);
        float acc = 0f, target = f * total;
        boolean curSet = false;
        for (int[] x : w) {
            acc += x[1] - x[0] + 1;
            int col;
            if (acc <= target) col = 0xFFFFFFFF;                     // already recited
            else if (!curSet && f > 0f) {
                col = 0xFFF4C95D;                                    // being recited
                curSet = true;
            } else col = 0x77FFFFFF;                                 // still to come
            sp.setSpan(new ForegroundColorSpan(col), x[0], x[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        duaView.setText(sp);
    }

    private void startDuaSync() {
        handler.removeCallbacks(duaTickR);
        paintDua(0f);
        handler.postDelayed(duaTickR, 120L);
    }

    private void duaCheck() {
        if (!adhanRunning || adhanEndScheduled || !duaTimeUp || !duaAudioDone) return;
        adhanEndScheduled = true;
        handler.postDelayed(this::endAdhan, Math.max(0, prefs.getInt("adhan_wait", 3)) * 1000L);
    }

    /** The bar follows the clock (text without a sound) instead of the recording. */
    private void startDuaTimer(long ms) {
        duaT0 = SystemClock.elapsedRealtime();
        duaMs = ms;
    }

    /** timedMs: how long the text stays when there is no recording to follow; 0 = follow the recording. */
    private void showDuaText(long timedMs) {
        duaView = new TextView(this);
        duaView.setText(DUA_TEXT);
        duaView.setTextColor(Color.WHITE);
        duaView.setTypeface(tf(true));
        duaView.setTextSize(TypedValue.COMPLEX_UNIT_PX, fs(26));
        duaView.setGravity(Gravity.CENTER);
        duaView.setTextDirection(View.TEXT_DIRECTION_RTL);
        duaView.setLineSpacing(0f, 1.3f);
        duaBox = eventCard();
        duaBox.addView(duaView);
        duaBar = addEventBar(duaBox);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        duaView.setMaxWidth(Math.round(cardSpace() * 0.85f) - 2 * dp(26));
        root.addView(duaBox, lp);
        startDuaTimer(timedMs);
        handler.removeCallbacks(eventBarTick);
        handler.post(eventBarTick);
    }

    private int adhanIdxCur = -1;
    private boolean adhanTestCur;
    private long adhanAtCur;

    /** Adhan / du'a volume; the Fajr adhan can be quieter (share of the normal level). */
    private float adhanVolume() {
        return AdhanPrep.volume(prefs, adhanIdxCur);
    }

    /**
     * Leaves the launcher (or stays) after an adhan / iqama / reading, as chosen for that event ({@link AfterEvent}).
     * @param fromApp another app was on screen when the event started
     */
    private void leaveAfter(String event, boolean fromApp, boolean test) {
        long paused = prefs.getLong("media_paused_at", 0L);
        boolean wasPlaying = paused > 0 && System.currentTimeMillis() - paused < 25 * 60_000L;
        int mode = AfterEvent.mode(prefs, event);
        AppEntry app = byPkg.get(prefs.getString(AfterEvent.appKey(event), ""));
        int to = AfterEvent.target(mode, fromApp, wasPlaying, HomeWatch.previousIsRealApp(), app != null, test);
        AppLog.info("RETURN", "after " + event + ": mode " + mode + ", from an app: " + fromApp + ", was playing: " + wasPlaying
                + ", previous: " + HomeWatch.lastForeign + " -> " + (to == AfterEvent.TO_APP ? "open " + app.pkg
                : to == AfterEvent.TO_LAST ? "back to it" : "launcher main page"));
        boolean leave = to != AfterEvent.TO_HOME;
        if (!leave && sizeH > 0) applyStage(0, false);
        long wait = returnNotice(to, app);
        if (to == AfterEvent.TO_LAST) moveBackSoon(wait);
        else if (to == AfterEvent.TO_APP) openAppSoon(app, wait);
        // The play key would start the paused app in the background, behind the one we open.
        if (to == AfterEvent.TO_APP && !app.pkg.equals(HomeWatch.lastForeign)) WakeUtil.forgetMedia(this);
        else handler.postDelayed(() -> WakeUtil.resumeMedia(this), wait + (leave ? 2000L : 400L));
    }

    private void finishReturn(String event, boolean fromApp, boolean test) {
        // FLAG_KEEP_SCREEN_ON stays: the launcher runs its own saver (dim → black → sleep). Clearing it let the
        // device's screensaver start over the launcher 10 min after each adhan / Quran (stuck on the Mawaqit logo).
        showStripNow();
        resumeNativeVideo();
        leaveAfter(event, fromApp, test);
        syncAfterIdle();
    }

    /** Opens the chosen app, unless something new started or waits, or the person already went elsewhere. */
    private void openAppSoon(final AppEntry app, long wait) {
        handler.postDelayed(() -> {
            if (destroyed || !resumed || adhanRunning || annView != null || quranRunning || quranPending != null
                    || iqView != null || openDialogs > 0) {
                AppLog.info("RETURN", "chosen app not opened: the launcher is busy or no longer in front");
                return;
            }
            launch(app);
        }, wait);
    }

    /** Back to the previous app, after the "returning…" notice had a moment on screen (unless something new started). */
    private void moveBackSoon(long wait) {
        if (wait <= 0) {
            moveTaskToBack(true);
            return;
        }
        handler.postDelayed(() -> {
            if (destroyed || adhanRunning || quranRunning || iqView != null) return;
            moveTaskToBack(true);
        }, wait);
    }

    private void endAdhan() {
        handler.removeCallbacks(adhanGuard);
        handler.removeCallbacks(duaTickR);
        releaseAdhanMp();
        try {
            if (duaMp != null) duaMp.release();
        } catch (Exception ignored) {
        }
        duaMp = null;
        handler.removeCallbacks(eventBarTick);
        hideAdhanCard();
        if (duaBox != null) root.removeView(duaBox);
        duaBox = null;
        duaBar = null;
        duaView = null;
        adhanRunning = false;
        AdhanPrep.launcherPlaying = false;
        TvVolume.restore(this, "adhan end");
        if (!adhanTestCur) HaHook.send(this, "adhan_end", adhanIdxCur, null);
        handler.postDelayed(() -> applyWeatherVis(true), 300L);
        if (startIqama()) return;                                        // iqama countdown, then the prayer, then back
        AppLog.info("ADHAN", "finished");
        finishReturn(AfterEvent.ADHAN, adhanReturn, adhanTestCur);
    }

    // ------------------------------------------------------------------ Iqama mode (off by default)

    private LinearLayout iqView;
    private TextView iqTitle, iqTime, iqSub;
    private long iqAt, iqEnd, iqBlockAt;
    private int iqIdx;
    private boolean iqReturn, iqStarted;

    private boolean startIqama() {
        if (!prefs.getBoolean("iq_on", false) || adhanTestCur || adhanIdxCur < 0 || adhanIdxCur > 4) return false;
        boolean fri = adhanIdxCur == 1 && Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY;
        if (fri && prefs.getBoolean("iq_skip_fri", true)) return false;
        Calendar prayerDay = Calendar.getInstance();
        int[] prayerTimes = WakeScheduler.load(prefs);
        if (prayerTimes == null) return false;
        int iqMinute = MosqueTimes.iqamaMinute(prefs, prayerDay, adhanIdxCur, prayerTimes[adhanIdxCur]);
        if (iqMinute < 0) return false; // no mosque-specified iqama: do not invent one
        Calendar iqTarget = (Calendar) prayerDay.clone();
        iqTarget.set(Calendar.HOUR_OF_DAY, 0);
        iqTarget.set(Calendar.MINUTE, 0);
        iqTarget.set(Calendar.SECOND, 0);
        iqTarget.set(Calendar.MILLISECOND, 0);
        iqTarget.add(Calendar.MINUTE, iqMinute);
        long now = System.currentTimeMillis();
        long target = iqTarget.getTimeInMillis();
        if (target <= adhanAtCur || target <= now) return false;
        int min = (int) Math.max(0, (target - adhanAtCur) / 60_000L);
        if (min <= 0) return false;
        iqIdx = adhanIdxCur;
        iqAt = Math.max(now + 5000L, target);
        iqEnd = iqAt + Math.max(1, prefs.getInt("iq_pray", 10)) * 60_000L;
        iqReturn = adhanReturn;
        iqStarted = false;
        iqView = new LinearLayout(this);
        iqView.setOrientation(LinearLayout.VERTICAL);
        iqView.setGravity(Gravity.CENTER);
        iqView.setPadding(dp(36), dp(18), dp(36), dp(20));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xE6061510);
        g.setCornerRadius(dp(26));
        g.setStroke(Math.max(1, dp(2)), 0xFFF4C95D);
        iqView.setBackground(g);
        iqView.setElevation(dp(35));
        iqTitle = text(20, true);
        iqTitle.setTextColor(0xFFF4C95D);
        iqTitle.setGravity(Gravity.CENTER);
        iqTime = text(48, true);
        iqTime.setTextColor(Color.WHITE);
        iqTime.setGravity(Gravity.CENTER);
        iqSub = text(13, false);
        iqSub.setTextColor(0xCCFFFFFF);
        iqSub.setGravity(Gravity.CENTER);
        iqView.addView(iqTitle);
        iqView.addView(iqTime);
        iqView.addView(iqSub);
        root.addView(iqView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        try {
            HaHook.send(this, "iqama_wait", iqIdx, new JSONObject().put("minutes", min));
        } catch (Exception ignored) {
        }
        AppLog.info("IQAMA", "countdown " + min + " min for " + PRAYER_NAMES[iqIdx]);
        applyWeatherVis(true);
        handler.post(iqTick);
        return true;
    }

    private final Runnable iqTick = new Runnable() {
        @Override public void run() {
            if (iqView == null) return;
            long now = System.currentTimeMillis();
            String nm = PRAYER_NAMES[iqIdx];
            if (now < iqAt) {
                long sec = (iqAt - now + 999) / 1000;
                iqTitle.setText("⏳ الإقامة لصلاة " + nm + " بعد");
                iqTime.setText(tabDigits(String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)));
                iqSub.setText("رجوع: إلغاء العدّاد");
            } else if (now < iqEnd) {
                if (!iqStarted) {
                    iqStarted = true;
                    HaHook.send(MainActivity.this, "iqama", iqIdx, null);
                    if (prefs.getBoolean("iq_speak", true)) speak("أُقيمت الصلاة");
                    AppLog.info("IQAMA", "prayer time");
                }
                iqTitle.setText("🕌 أُقيمت الصلاة");
                iqTime.setText("صلاة " + nm);
                iqSub.setText("استووا واعتدلوا  •  يعود الجهاز بعد " + mmss(iqEnd - now));
            } else {
                endIqama(true);
                return;
            }
            if (prefs.getBoolean("iq_block", true) && now - iqBlockAt > 3000L) {   // keep other playback paused
                iqBlockAt = now;
                WakeUtil.pauseMedia(MainActivity.this);
            }
            handler.postDelayed(this, 500L);
        }
    };

    private void endIqama(boolean natural) {
        if (iqView == null) return;
        handler.removeCallbacks(iqTick);
        root.removeView(iqView);
        iqView = null;
        applyWeatherVis(true);
        if (natural) HaHook.send(this, "prayer_end", iqIdx, null);
        AppLog.info("IQAMA", natural ? "finished" : "cancelled");
        if (natural && prefs.getBoolean("iq_azk", false)) {
            try {
                startAzkar(new JSONObject().put("id", 9000004L).put("z", "after").put("zt", "الأذكار بعد السلام من الصلاة"), true);
                if (azkarMode) {
                    quranReturn = iqReturn;
                    qAfterTest = false;
                    return;
                }
            } catch (Exception ignored) {
            }
        }
        finishReturn(AfterEvent.IQAMA, iqReturn, false);
    }

    private void showIqamaSettings() {
        openTab("iqama", this::showIqamaSettings);
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showIqamaSettings;
        l.add("🕋  وضع الإقامة (عدّاد بعد الأذان):  " + onOff(prefs.getBoolean("iq_on", false)));
        a.add(() -> {
            prefs.edit().putBoolean("iq_on", !prefs.getBoolean("iq_on", false)).apply();
            showIqamaSettings();
        });
        l.add("ℹ  وقت الإقامة يؤخذ حصراً من تقويم المسجد على Mawaqit؛ إذا لم يحدده المسجد فلن يبدأ عدّاد الإقامة.");
        a.add(() -> showInfo("مصدر الإقامة", "وقت الإقامة يؤخذ حصراً من تقويم المسجد على Mawaqit. إذا لم يحدده المسجد فلن يبدأ عدّاد الإقامة.", null, "حسناً", null, null, null, null, null));
        l.add("🕌  مدّة الصلاة بعد الإقامة:  " + prefs.getInt("iq_pray", 10) + " د");
        a.add(() -> numberDialog("مدّة الصلاة بعد الإقامة (يبقى الجهاز هادئاً)", "iq_pray", 10, 1, 60, " د", null, null, back, back));
        l.add("📅  بدون عدّاد يوم الجمعة (الخطبة):  " + onOff(prefs.getBoolean("iq_skip_fri", true)));
        a.add(() -> {
            prefs.edit().putBoolean("iq_skip_fri", !prefs.getBoolean("iq_skip_fri", true)).apply();
            showIqamaSettings();
        });
        l.add("🔇  إبقاء أي فيديو/صوت آخر متوقفاً حتى انتهاء الصلاة:  " + onOff(prefs.getBoolean("iq_block", true)));
        a.add(() -> {
            prefs.edit().putBoolean("iq_block", !prefs.getBoolean("iq_block", true)).apply();
            showIqamaSettings();
        });
        l.add("🔈  نطق «أُقيمت الصلاة»:  " + onOff(prefs.getBoolean("iq_speak", true)));
        a.add(() -> {
            prefs.edit().putBoolean("iq_speak", !prefs.getBoolean("iq_speak", true)).apply();
            showIqamaSettings();
        });
        afterRow(l, a, "بعد الإقامة والصلاة وأذكارها (بدل خيار الأذان)", AfterEvent.IQAMA, back);
        menu("🕋 الإقامة", l, a, this::showLauncherSettings);
    }

    // ---- audio file from the phone/laptop (upload) or from the device's own file picker
    private TextCb audioPicked;

    private void audioFileUpload(final TextCb cb) {
        final String ip = localIp();
        if (ip == null) {
            toast("لا توجد شبكة محلية");
            return;
        }
        final String token = newToken();
        final String addr = "http://" + ip + ":8767/" + token;
        final Dlg[] dh = new Dlg[1];
        phoneSrv.uploadDir = new File(getFilesDir(), "audio");
        phoneSrv.lastUpload = null;
        boolean ok = phoneSrv.start(8767, (m, path, body) -> {
            if (!path.startsWith("/" + token)) return new PhoneServer.Resp(404, "text/plain", new byte[0]);
            if (m.equals("POST")) {
                final String f = phoneSrv.lastUpload;
                if (f == null) return PhoneServer.Resp.html("<h2>⚠ لم يصل الملف</h2>");
                runOnUiThread(() -> {
                    phoneSrv.stop();
                    try {
                        if (dh[0] != null) dh[0].dismiss();
                    } catch (Exception ignored) {
                    }
                    cb.on(f);
                });
                return PhoneServer.Resp.html("<h2>✓ وصل الملف إلى الشاشة</h2>");
            }
            return PhoneServer.Resp.html("<h2>رفع ملف صوتي إلى الشاشة</h2><input type=file id=f accept='audio/*,.mp3,.ogg,.m4a,.wav' "
                    + "style='font-size:18px'><p><button style='font-size:22px;padding:12px 28px' onclick=\"var x=document.getElementById('f').files[0];"
                    + "if(!x){alert('اختر ملفاً');return;}document.getElementById('s').innerText='جارٍ الرفع…';"
                    + "fetch('/" + token + "/up?name='+encodeURIComponent(x.name),{method:'POST',body:x})"
                    + ".then(r=>r.text()).then(t=>document.body.innerHTML=t).catch(e=>document.getElementById('s').innerText='فشل: '+e)\">"
                    + "⬆ رفع</button></p><p id=s></p>");
        });
        if (!ok) {
            toast("تعذّر تشغيل الخادم");
            return;
        }
        handler.postDelayed(phoneSrv::stop, 10L * 60 * 1000);
        dh[0] = qrDialog("رفع ملف صوتي من الجوال", "امسح الرمز بالجوال أو اللابتوب (نفس الواي فاي)، اختر ملف الصوت "
                + "(mp3 / ogg / m4a) ثم اضغط «رفع». الحد 80 ميغابايت.", addr, "إغلاق", null);
    }

    private void audioFileFromDevice(TextCb cb) {
        audioPicked = cb;
        try {
            Intent in = new Intent(Intent.ACTION_GET_CONTENT);
            in.setType("audio/*");
            in.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(in, "اختر ملفاً صوتياً"), 7711);
        } catch (Exception e) {
            audioPicked = null;
            toast("لا يوجد مستعرض ملفات على هذا الجهاز — استخدم «الرفع من الجوال»");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 7712) {
            if (res == RESULT_OK) loopAllowed();
            else {
                toast("لم تتم الموافقة على الاتصال الداخلي");
                showBridge();
            }
            return;
        }
        if (req != 7711 || audioPicked == null) return;
        final TextCb cb = audioPicked;
        audioPicked = null;
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri uri = data.getData();
        new Thread(() -> {
            try {
                File dir = new File(getFilesDir(), "audio");
                dir.mkdirs();
                File f = new File(dir, "audio_" + System.currentTimeMillis() + ".mp3");
                try (java.io.InputStream in = getContentResolver().openInputStream(uri);
                     java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                runOnUiThread(() -> cb.on(f.getAbsolutePath()));
            } catch (Exception e) {
                AppLog.error("AUDIO", "copy failed", e);
                runOnUiThread(() -> toast("تعذّر نسخ الملف"));
            }
        }, "audiocopy").start();
    }

    /** Built-in sound catalogue: {file in repo folder, Arabic label}. Downloaded to the device on first use. */
    private static final String[][] ADHAN_CATALOG = {
            {"Makkah.mp3", "أذان مكة المكرمة"},
            {"Makkah_Ali_Mala_1.mp3", "أذان الحرم المكي — علي بن أحمد ملا (1)"},
            {"Makkah_Ali_Mala_2.mp3", "أذان الحرم المكي — علي بن أحمد ملا (2)"},
            {"Madinah_1.mp3", "أذان الحرم المدني (1)"},
            {"Madinah_2.mp3", "أذان الحرم المدني (2)"},
            {"Afasy_HQ_1.mp3", "مشاري العفاسي — جودة عالية (1)"},
            {"Afasy_HQ_2.mp3", "مشاري العفاسي — جودة عالية (2)"},
            {"Afasy_Kuwait_1.mp3", "مشاري العفاسي — الكويت (1)"},
            {"Afasy_Kuwait_2.mp3", "مشاري العفاسي — الكويت (2)"},
            {"Islam_Sobhi.mp3", "إسلام صبحي"},
            {"Afasy_Fajr_1.mp3", "أذان الفجر — مشاري العفاسي (1)"},
            {"Afasy_Fajr_2.mp3", "أذان الفجر — مشاري العفاسي (2)"},
            {"Trablsy_Fajr_Kuwait.mp3", "أذان الفجر — أحمد الطرابلسي (الكويت)"},
            {"Mejlad_Fajr.mp3", "أذان الفجر — أحمد نواف المجلد"},
            {"Umm_Al_Quwain_Fajr.mp3", "أذان الفجر — أم القيوين"},
            {"Aassaf_Fajr_Iraq.mp3", "أذان الفجر — ياسين الأسف (العراق)"},
    };
    private static final String[][] DUA_CATALOG = {
            {"Dua_Afasy.mp3", "دعاء بعد الأذان — مشاري العفاسي"},
            {"Dua_after_adhan_Hisn_Al_Muslim.mp3", "دعاء بعد الأذان — حصن المسلم (حمد الدريهم)"},
    };

    /** Built-in library: pick a sound, it is downloaded once to the device and then works offline. */
    private void showLibrarySounds(final String dir, final TextCb cb, final Runnable back) {
        final String[][] cat = "dua".equals(dir) ? DUA_CATALOG : ADHAN_CATALOG;
        final File lib = new File(getFilesDir(), "audio/lib");
        final String[] names = new String[cat.length];
        for (int i = 0; i < cat.length; i++) {
            File f = new File(lib, cat[i][0].replaceAll("[^A-Za-z0-9._-]", "_"));
            names[i] = (f.exists() && f.length() > 1000 ? "✓  " : "⬇  ") + cat[i][1];
        }
        choice("مكتبة الأصوات (✓ محمّل على الجهاز • ⬇ يُحمَّل عند الاختيار)", names, -1, i -> downloadLibrarySound(cat[i][0],
                "https://raw.githubusercontent.com/Moh-F/Mawaqit-Home/main/audio/" + dir + "/" + cat[i][0], cb), back);
    }

    private void downloadLibrarySound(final String name, final String url, final TextCb cb) {
        final File dir = new File(getFilesDir(), "audio/lib");
        dir.mkdirs();
        final File f = new File(dir, name.replaceAll("[^A-Za-z0-9._-]", "_"));
        if (f.exists() && f.length() > 1000) {
            cb.on(f.getAbsolutePath());
            return;
        }
        toast("جارٍ التحميل…");
        new Thread(() -> {
            try {
                java.net.HttpURLConnection h = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                h.setRequestProperty("User-Agent", "MawaqitHome");
                h.setConnectTimeout(12000);
                h.setReadTimeout(60000);
                File tmp = new File(dir, f.getName() + ".part");
                try (java.io.InputStream in = h.getInputStream(); java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                if (!tmp.renameTo(f)) throw new java.io.IOException("rename failed");
                runOnUiThread(() -> cb.on(f.getAbsolutePath()));
            } catch (Exception e) {
                AppLog.error("AUDIO", "library download failed", e);
                runOnUiThread(() -> toast("تعذّر التحميل: " + e.getMessage()));
            }
        }, "audiodl").start();
    }

    private void pickAudioSource(final String title, final TextCb cb, final Runnable back) {
        pickAudioSource(title, cb, back, "adhan");
    }

    private void pickAudioSource(final String title, final TextCb cb, final Runnable back, final String lib) {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("📚  من مكتبة اللانشر (تُحمَّل على الجهاز وتعمل بدون إنترنت)");
        a.add(() -> showLibrarySounds(lib, cb, () -> pickAudioSource(title, cb, back, lib)));
        l.add("📱  رفع من الجوال / اللابتوب (رمز QR)");
        a.add(() -> audioFileUpload(cb));
        l.add("📂  اختيار من ملفات الشاشة (إن وُجد مستعرض ملفات)");
        a.add(() -> audioFileFromDevice(cb));
        l.add("🔗  رابط mp3 مباشر (يمكن إدخاله من الجوال)");
        a.add(() -> promptText("رابط ملف الصوت المباشر", "https://…/file.mp3", "", v -> {
            if (!v.startsWith("http")) {
                toast("الرابط لازم يبدأ بـ http");
                return;
            }
            cb.on(v);
        }));
        menu(title, l, a, back);
    }

    private void showBackgroundSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("📶  إبقاء الإنترنت والتطبيق يعملان بالخلفية:  " + onOff(prefs.getBoolean("bg_keep", true)));
        a.add(() -> {
            prefs.edit().putBoolean("bg_keep", !prefs.getBoolean("bg_keep", true)).apply();
            KeepAlive.sync(this);
            showBackgroundSettings();
        });
        l.add("🔋  استثناء من توفير البطارية:  " + (KeepAlive.batteryExempt(this) ? "مستثنى ✓" : "غير مستثنى ✗ (اضغط للسماح)"));
        a.add(() -> {
            if (KeepAlive.batteryExempt(this)) toast("مستثنى مسبقاً");
            else if (!KeepAlive.askBatteryExempt(this)) toast("هذا الجهاز لا يعرض هذا الخيار");
        });
        l.add("🪟  الظهور فوق التطبيقات (الدائرة فوق اليوتيوب + تشغيل الأذان من الخلفية):  "
                + (WakeUtil.canOverlay(this) ? "مفعّل ✓" : "غير مفعّل ✗"));
        a.add(this::askOverlayPermission);
        if (!isTvDevice(this) || !WakeUtil.canOverlay(this)) {       // a TV with that permission uses our own banner
            l.add("🔔  إذن الإشعارات من النظام:  " + (Notify.allowed(this) ? "مسموح ✓" : "ممنوع ✗ (اضغط للسماح)"));
            a.add(() -> {
                if (!Notify.openSystemSettings(this)) toast("هذا الجهاز لا يعرض هذه الشاشة");
            });
        }
        l.add("▶  تجربة إشعار بعد 10 ثوانٍ (اخرج من التطبيق الآن)");
        a.add(() -> {
            toast("اخرج الآن إلى تطبيق آخر");
            final Context app = getApplicationContext();
            new Handler(android.os.Looper.getMainLooper()).postDelayed(() -> Notify.post(app, Notify.ID_TEST,
                    "إشعار تجريبي", "الإشعارات تعمل على هذا الجهاز ✓", Notify.openApp(app), 0L, 60_000L), 10_000L);
        });
        l.add("🔕  احترام وضع الصامت وعدم الإزعاج (للجوال):  " + onOff(prefs.getBoolean("respect_ringer", true)));
        a.add(() -> {
            prefs.edit().putBoolean("respect_ringer", !prefs.getBoolean("respect_ringer", true)).apply();
            showBackgroundSettings();
        });
        l.add("💾  حفظ أصوات الأذان والدعاء على الجهاز الآن (للعمل بدون إنترنت)");
        a.add(() -> {
            prefetchSounds();
            toast(online() ? "جارٍ الحفظ بالخلفية" : "لا يوجد إنترنت الآن — سيُحفظ عند عودة الاتصال");
        });
        l.add("ℹ  الأذان لا ينتظر الإنترنت أبداً: يُشغَّل من الجهاز، وإن لم يُحفظ الصوت بعد فأذان مدمج.");
        a.add(this::showBackgroundSettings);
        menu("📶 ضمان الأذان في وقته", l, a, this::showAdhanSettings);
    }

    /** Once, on a phone/tablet with the adhan on: ask the system not to put the app to sleep (cuts its network). */
    private void maybeAskBatteryExempt() {
        if (isFinishing() || Platform.isTv(this) || !prefs.getBoolean("adhan_on", false)
                || !prefs.getBoolean("bg_keep", true) || prefs.getBoolean("bg_battery_asked", false)
                || KeepAlive.batteryExempt(this)) return;
        prefs.edit().putBoolean("bg_battery_asked", true).apply();
        dialog("📶 العمل بالخلفية").setMessage("حتى يبقى الإنترنت متصلاً والتطبيق جاهزاً للأذان والشاشة مطفأة، "
                        + "اسمح للتطبيق بالعمل دون قيود توفير البطارية.")
                .setPositiveButton("سماح", (d, w) -> KeepAlive.askBatteryExempt(this))
                .setNegativeButton("لاحقاً", null).show();
    }

    /** Everything about the adhan and nothing else; long groups of options are one level deeper. */
    private void showAdhanSettings() {
        openTab("adhan", this::showAdhanSettings);
        prefetchSounds();
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("🕌  تشغيل الأذان وقت الصلاة:  " + onOff(prefs.getBoolean("adhan_on", false)));
        a.add(() -> {
            prefs.edit().putBoolean("adhan_on", !prefs.getBoolean("adhan_on", false)).apply();
            WakeScheduler.scheduleAdhan(this);
            showAdhanSettings();
        });
        l.add("📿  الصلوات المفعّلة:  " + maskNames(prefs.getInt("adhan_mask", 31)));
        a.add(() -> {
            final int cur = prefs.getInt("adhan_mask", 31);
            final boolean[] on = new boolean[5];
            for (int i = 0; i < 5; i++) on[i] = (cur & (1 << i)) != 0;
            dialog("الصلوات التي يُرفع لها الأذان").setMultiChoiceItems(PRAYER_NAMES, on, null)
                    .setPositiveButton("حفظ", (d, w) -> {
                        int v = 0;
                        for (int i = 0; i < 5; i++) if (on[i]) v |= 1 << i;
                        prefs.edit().putInt("adhan_mask", v).apply();
                        WakeScheduler.scheduleAdhan(this);
                        showAdhanSettings();
                    }).setNegativeButton("إلغاء", (d, w) -> showAdhanSettings()).show();
        });
        l.add("🎙  صوت الأذان ومستواه:  " + adhanName());
        a.add(this::showAdhanVoice);
        l.add("🔔  قبل الأذان (التنبيه، الإعلان، إيقاف الفيديو):  " + onOff(prefs.getBoolean("pre_on", true)));
        a.add(this::showPreSettings);
        l.add("🤲  الدعاء وخط التقدّم:  " + onOff(prefs.getBoolean("adhan_dua_show", true)));
        a.add(this::showAdhanDua);
        l.add("↩  بعد الأذان (الانتظار، ثم إلى أين):  " + afterLabel(AfterEvent.ADHAN));
        a.add(this::showAdhanAfter);
        l.add("🔊  تشغيل التلفاز وتبديل المنفذ قبل الأذان:  "
                + new String[]{"لا شيء", "HDMI-CEC", "Alexa", "HDMI-CEC و Alexa"}[Platform.tvMode(this)]);
        a.add(this::showAlexaSettings);
        l.add("📶  ضمان الأذان في وقته (الخلفية والصلاحيات):  " + (!WakeUtil.canOverlay(this) ? "⚠ الظهور فوق التطبيقات غير مفعّل"
                : !KeepAlive.batteryExempt(this) ? "⚠ توفير البطارية قد يوقفه" : onOff(prefs.getBoolean("bg_keep", true))));
        a.add(this::showBackgroundSettings);
        l.add("▶  تجربة الأذان");
        a.add(this::showAdhanTest);
        long nx = prefs.getLong("next_adhan", 0L);
        int ni = prefs.getInt("next_adhan_idx", -1);
        l.add("ℹ  الأذان القادم:  " + (!prefs.getBoolean("adhan_on", false) || nx == 0L || ni < 0 ? "—"
                : PRAYER_NAMES[ni] + " " + new java.text.SimpleDateFormat("EEE HH:mm", java.util.Locale.getDefault())
                .format(new java.util.Date(nx))));
        a.add(this::showAdhanSettings);
        String rd = prefs.getString(AdhanPrep.STATUS_KEY, "");
        l.add("⏰  التجهيز المسبق (قبل الأذان بدقيقة، بلا صوت):  " + (rd.isEmpty() ? "يُفحص قبل الأذان القادم" : rd));
        a.add(this::showAdhanSettings);
        menu("🕌 الأذان", l, a, this::showLauncherSettings);
    }

    /** Whose voice, for which prayer, and how loud. */
    private void showAdhanVoice() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showAdhanVoice;
        l.add("🎙  صوت المؤذن:  " + adhanName());
        a.add(this::showAdhanSound);
        l.add("🕌  أذان خاص بكل صلاة (الفجر، الظهر… والجمعة)");
        a.add(this::showPerPrayerAdhan);
        l.add("📺  صوت التلفاز وقت الأذان (رقم عدّاد التلفاز، ويرجع كما كان بعده):  " + tvVolLabel("tvvol_adhan", "بدون تغيير"));
        a.add(() -> tvVolumeDialog("صوت التلفاز وقت الأذان", "tvvol_adhan", "بدون تغيير", back));
        l.add("🌙  صوت التلفاز لأذان الفجر:  " + tvVolLabel("tvvol_fajr", "مثل بقية الصلوات"));
        a.add(() -> tvVolumeDialog("صوت التلفاز لأذان الفجر — أهدأ للنائمين", "tvvol_fajr", "مثل بقية الصلوات", back));
        if (!prefs.getString("tvvol_last", "").isEmpty()) {
            l.add("ℹ  آخر ضبط لصوت التلفاز:  " + prefs.getString("tvvol_last", ""));
            a.add(back);
        }
        boolean tvSet = prefs.getInt("tvvol_adhan", 0) > 0;
        l.add("🔊  مستوى صوت الأذان (نسبة):  " + (tvSet ? "100% (صوت التلفاز مضبوط بالرقم)" : prefs.getInt("adhan_vol", 80) + "%"));
        a.add(() -> numberDialog("مستوى صوت الأذان", "adhan_vol", 80, 5, 100, "%", null, null, back, back));
        l.add("🌅  صوت أذان الفجر (نسبةً من مستوى الأذان):  " + prefs.getInt("adhan_vol_fajr", 60) + "%");
        a.add(() -> numberDialog("صوت أذان الفجر ودعائه — أهدأ للنائمين", "adhan_vol_fajr", 60, 10, 100, "%", null, null, back, back));
        menu("🎙 صوت الأذان ومستواه", l, a, this::showAdhanSettings);
    }

    private void showAdhanDua() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showAdhanDua;
        l.add("🤲  دعاء بعد الأذان (نصاً على الشاشة):  " + onOff(prefs.getBoolean("adhan_dua_show", true)));
        a.add(() -> {
            prefs.edit().putBoolean("adhan_dua_show", !prefs.getBoolean("adhan_dua_show", true)).apply();
            showAdhanDua();
        });
        l.add("⏱  مدة عرض الدعاء (عند عدم وجود صوت للدعاء):  " + prefs.getInt("adhan_dua_secs", 20) + " ث");
        a.add(() -> numberDialog("مدة عرض الدعاء بالثواني", "adhan_dua_secs", 20, 3, 120, " ث", null, null, back, back));
        l.add("🔉  صوت الدعاء (ملف أو رابط، اختياري):  " + (prefs.getString("adhan_dua_url", "").isEmpty() ? "بلا صوت" : "محدد"));
        a.add(() -> pickAudioSource("صوت الدعاء بعد الأذان", v -> {
            prefs.edit().putString("adhan_dua_url", v).apply();
            showAdhanDua();
        }, this::showAdhanDua, "dua"));
        if (!prefs.getString("adhan_dua_url", "").isEmpty()) {
            l.add("🗑  إزالة صوت الدعاء");
            a.add(() -> {
                prefs.edit().remove("adhan_dua_url").apply();
                showAdhanDua();
            });
        }
        l.add("🎚  تأخير بدء تلوين النص عن الصوت:  " + prefs.getInt("adhan_dua_lead", 4) + "%  (يُضبط إن سبق النص الصوت أو تأخر)");
        a.add(() -> numberDialog("تأخير بدء تلوين نص الدعاء (٪ من مدة التسجيل)", "adhan_dua_lead", 4, 0, 40, "%", null, null, back, back));
        l.add("▬  خط التقدّم تحت الأذان والدعاء:  " + onOff(prefs.getBoolean("adhan_bar", true)));
        a.add(() -> {
            prefs.edit().putBoolean("adhan_bar", !prefs.getBoolean("adhan_bar", true)).apply();
            showAdhanDua();
        });
        menu("🤲 الدعاء وخط التقدّم", l, a, this::showAdhanSettings);
    }

    /** What happens when the adhan and its du'a are over. */
    private void showAdhanAfter() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showAdhanAfter;
        l.add("⏳  الانتظار بعد الدعاء قبل العودة:  " + prefs.getInt("adhan_wait", 3) + " ث");
        a.add(() -> numberDialog("الانتظار بعد الدعاء (ثوانٍ)", "adhan_wait", 3, 0, 60, " ث", null, null, back, back));
        afterRow(l, a, "بعد الأذان", AfterEvent.ADHAN, back);
        l.add("💬  رسالة قصيرة عند الانتهاء («جارٍ العودة لآخر تطبيق…»، للأذان والقرآن والأذكار):  "
                + onOff(prefs.getBoolean("ret_notice", true)));
        a.add(() -> {
            prefs.edit().putBoolean("ret_notice", !prefs.getBoolean("ret_notice", true)).apply();
            showAdhanAfter();
        });
        menu("↩ بعد الأذان", l, a, this::showAdhanSettings);
    }

    private void showAdhanTest() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("▶  تجربة الأذان الآن (كاملاً مع الدعاء)");
        a.add(() -> {
            toast("بدأت التجربة");
            startAdhan(-1, true);
        });
        l.add("⏲  تجربة الأذان بعد دقيقتين (أطفئ الشاشة أو التلفزيون وانتظر)");
        a.add(() -> {
            try {
                long target = System.currentTimeMillis() + 120_000L;
                AdhanPrep.setAlarms(this, 1, target, true);
                HaHook.armFor(this, 1, target);   // Alexa / Home Assistant wake the TV first
                toast("سيبدأ الأذان بعد دقيقتين — أطفئ الشاشة الآن وانتظر");
                AppLog.info("ADHAN", "2-minute test armed");
            } catch (Exception e) {
                toast("تعذّر ضبط التجربة");
            }
        });
        l.add("▶  تجربة أذان الفجر الآن");
        a.add(() -> {
            toast("بدأت التجربة");
            startAdhan(0, true);
        });
        menu("▶ تجربة الأذان", l, a, this::showAdhanSettings);
    }

    private String maskNames(int m) {
        if (m == 31) return "الخمس";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) if ((m & (1 << i)) != 0) sb.append(sb.length() > 0 ? "، " : "").append(PRAYER_NAMES[i]);
        return sb.length() == 0 ? "لا شيء" : sb.toString();
    }

    private org.json.JSONArray adhanList() {
        try {
            return new org.json.JSONArray(prefs.getString("adhan_list", "[]"));
        } catch (Exception e) {
            return new org.json.JSONArray();
        }
    }

    private String adhanName() {
        String u = prefs.getString("adhan_url", "");
        if (u.isEmpty()) return "غير محدد";
        org.json.JSONArray ar = adhanList();
        for (int i = 0; i < ar.length(); i++)
            if (u.equals(ar.optJSONObject(i).optString("u"))) return ar.optJSONObject(i).optString("n");
        return "مخصص";
    }

    private void addAdhan(String name, String url) {
        addAdhan(name, url, true);
    }

    /** Arabic label of a library sound from its local path, or the file name. */
    private String soundLabel(String path) {
        String fn = path.substring(path.lastIndexOf('/') + 1);
        for (String[] c : ADHAN_CATALOG) if (c[0].replaceAll("[^A-Za-z0-9._-]", "_").equals(fn)) return c[1];
        for (String[] c : DUA_CATALOG) if (c[0].replaceAll("[^A-Za-z0-9._-]", "_").equals(fn)) return c[1];
        return fn.isEmpty() ? "أذان مخصص" : fn;
    }

    private void addAdhan(String name, String url, boolean select) {
        addAdhan(name, url, select ? "adhan_url" : "adhan_fajr_url");
    }

    private void addAdhan(String name, String url, String targetKey) {
        try {
            org.json.JSONArray ar = adhanList();
            boolean have = false;
            for (int i = 0; i < ar.length(); i++)
                if (url.equals(ar.optJSONObject(i).optString("u"))) have = true;
            if (!have) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("n", name.length() > 60 ? name.substring(0, 60) : name);
                o.put("u", url);
                ar.put(o);
            }
            prefs.edit().putString("adhan_list", ar.toString()).putString(targetKey, url).apply();
        } catch (Exception e) {
            AppLog.error("ADHAN", "save list", e);
        }
    }

    private void showAdhanSound() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final org.json.JSONArray ar = adhanList();
        final String cur = prefs.getString("adhan_url", "");
        for (int i = 0; i < ar.length(); i++) {
            final org.json.JSONObject o = ar.optJSONObject(i);
            if (o == null) continue;
            l.add((o.optString("u").equals(cur) ? "✔  " : "○  ") + o.optString("n"));
            a.add(() -> {
                prefs.edit().putString("adhan_url", o.optString("u")).apply();
                toast("اختير: " + o.optString("n"));
                showAdhanSound();
            });
        }
        l.add("➕  إضافة أذان من ملف أو رابط (جوال / شاشة / رابط)");
        a.add(() -> pickAudioSource("إضافة صوت أذان", v -> {
            addAdhan(soundLabel(v), v);
            showAdhanSound();
        }, this::showAdhanSound));
        if (!cur.isEmpty()) {
            l.add("🗑  حذف المحدد من القائمة");
            a.add(() -> {
                try {
                    org.json.JSONArray out = new org.json.JSONArray();
                    for (int i = 0; i < ar.length(); i++)
                        if (!cur.equals(ar.optJSONObject(i).optString("u"))) out.put(ar.get(i));
                    prefs.edit().putString("adhan_list", out.toString()).putString("adhan_url", "").apply();
                } catch (Exception ignored) {
                }
                showAdhanSound();
            });
        }
        menu("🎙 صوت المؤذن", l, a, this::showAdhanVoice);
    }

    private String soundNameOf(String key) {
        String u = prefs.getString(key, "");
        if (u.isEmpty()) return "نفس أذان بقية الصلوات";
        org.json.JSONArray ar = adhanList();
        for (int i = 0; i < ar.length(); i++)
            if (u.equals(ar.optJSONObject(i).optString("u"))) return ar.optJSONObject(i).optString("n");
        return "مخصص";
    }

    /** Which adhan for which prayer (and the Friday adhan). */
    private void showPerPrayerAdhan() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            l.add("🕌  " + PRAYER_NAMES[i] + ":  " + soundNameOf(AdhanPrep.soundKey(i)));
            a.add(() -> showPrayerSound(AdhanPrep.soundKey(idx), "أذان " + PRAYER_NAMES[idx]));
        }
        l.add("🕌  أذان الجمعة (بدل أذان الظهر يوم الجمعة):  " + soundNameOf("adhan_fri_url"));
        a.add(() -> showPrayerSound("adhan_fri_url", "أذان الجمعة"));
        menu("🕌 أذان لكل صلاة", l, a, this::showAdhanVoice);
    }

    private void showPrayerSound(final String key, final String title) {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final org.json.JSONArray ar = adhanList();
        final String cur = prefs.getString(key, "");
        final Runnable again = () -> showPrayerSound(key, title);
        l.add((cur.isEmpty() ? "✔  " : "○  ") + "نفس الأذان العام");
        a.add(() -> {
            prefs.edit().remove(key).apply();
            again.run();
        });
        for (int i = 0; i < ar.length(); i++) {
            final org.json.JSONObject o = ar.optJSONObject(i);
            if (o == null) continue;
            l.add((o.optString("u").equals(cur) ? "✔  " : "○  ") + o.optString("n"));
            a.add(() -> {
                prefs.edit().putString(key, o.optString("u")).apply();
                toast(title + ": " + o.optString("n"));
                again.run();
            });
        }
        l.add("➕  إضافة صوت من المكتبة أو ملف أو رابط");
        a.add(() -> pickAudioSource("إضافة " + title, v -> {
            addAdhan(soundLabel(v), v, key);
            again.run();
        }, again));
        menu("🕌 " + title, l, a, this::showPerPrayerAdhan);
    }

    /** Choosing the mosque: on a TV its link comes from the phone (QR code), on a phone it is pasted here. */
    private void promptUrl() {
        if (isTvDevice(this) && localIp() != null) {
            mosqueFromPhone();
            return;
        }
        showInfo("اختر مسجدك", MOSQUE_WHY + "\n\n1. ابحث باسم مدينتك أو مسجدك.\n2. افتح صفحة مسجدك من النتائج وانسخ رابطها.\n"
                        + "3. ارجع إلى هنا والصق الرابط.",
                null, "لصق الرابط", this::typeMosque, "بحث", () -> promptText("المدينة أو اسم المسجد", "", "", v -> {
                    if (v.isEmpty()) return;
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(MOSQUE_FIND + Uri.encode(v))));
                    } catch (Exception e) {
                        toast("لا يوجد متصفح على هذا الجهاز");
                    }
                }), WakeScheduler.mosqueChosen(prefs) ? "إلغاء" : "لاحقاً", null);
    }

    private static final String MOSQUE_FIND = "https://www.google.com/search?q=site%3Amawaqit.net+";  // mawaqit.net has no mosque search
    private static final String MOSQUE_WHY = "أوقات الصلاة والأذان تأتي من صفحة مسجدك على mawaqit.net فقط.";

    private void typeMosque() {
        promptText("رابط صفحة المسجد", "https://mawaqit.net/ar/…", WakeScheduler.mosqueChosen(prefs) ? url : "", v -> {
            String u = MosqueTimes.mosqueUrl(v);
            if (u.isEmpty()) toast("هذا ليس رابط صفحة مسجد على mawaqit.net");
            else useMosque(u);
        });
    }

    private void mosqueFromPhone() {
        final String token = newToken(), addr = "http://" + localIp() + ":8767/" + token;
        final Dlg[] dh = new Dlg[1];
        boolean ok = phoneSrv.start(8767, (m, path, body) -> {
            if (!path.startsWith("/" + token)) return new PhoneServer.Resp(404, "text/plain", new byte[0]);
            String err = "";
            if (m.equals("POST")) {
                String txt = "";
                try {
                    for (String kv : new String(body, "UTF-8").split("&"))
                        if (kv.startsWith("t=")) txt = urlDecode(kv.substring(2));
                } catch (Exception ignored) {
                }
                final String u = MosqueTimes.mosqueUrl(txt);
                if (!u.isEmpty()) {
                    runOnUiThread(() -> {
                        phoneSrv.stop();
                        try {
                            if (dh[0] != null) dh[0].dismiss();
                        } catch (Exception ignored) {
                        }
                        useMosque(u);
                    });
                    return PhoneServer.Resp.html("<h2>✓ أُرسل. انظر إلى التلفاز.</h2>");
                }
                err = "<p style='color:#b3261e'><b>هذا ليس رابط صفحة مسجد. يبدأ الرابط بـ mawaqit.net وفيه اسم المسجد.</b></p>";
            }
            return PhoneServer.Resp.html("<h2>اختر مسجدك</h2>" + err
                    + "<p>1. ابحث عن مسجدك:</p><form onsubmit=\"window.open('" + MOSQUE_FIND + "'+encodeURIComponent(this.q.value));return false\">"
                    + "<input name=q placeholder='المدينة أو اسم المسجد' style='width:100%;box-sizing:border-box;padding:12px;font-size:18px'>"
                    + "<p><button style='font-size:20px;padding:12px 28px'>بحث</button></p></form>"
                    + "<p>2. افتح صفحة مسجدك من النتائج وانسخ رابطها.</p><p>3. الصق الرابط هنا:</p><form method=post action='/" + token + "'>"
                    + "<input name=t dir=ltr inputmode=url autocomplete=off placeholder='https://mawaqit.net/…' "
                    + "style='width:100%;box-sizing:border-box;padding:12px;font-size:18px'>"
                    + "<p><button style='font-size:20px;padding:12px 28px'>إرسال إلى التلفاز</button></p></form>");
        });
        if (!ok) {
            typeMosque();
            return;
        }
        handler.postDelayed(phoneSrv::stop, 10L * 60 * 1000);
        dh[0] = qrDialog("اختر مسجدك", MOSQUE_WHY + "\nامسح الرمز بالجوال (نفس الواي فاي)، ابحث عن مسجدك، "
                        + "ثم الصق رابط صفحته واضغط «إرسال».", addr, "كتابة الرابط بالريموت", this::typeMosque,
                WakeScheduler.mosqueChosen(prefs) ? "إلغاء" : "لاحقاً", null);
    }

    private void useMosque(String v) {
        prefs.edit().putString("url_v2", v).apply();
        url = v;
        mqFailed = false;
        timesMissing = true;                                         // being read: not an error yet
        applyMosqueTimes("—");                                       // the old mosque's alarms go right away
        webView.getSettings().setMediaPlaybackRequiresUserGesture(false);
        webView.loadUrl(url);
        AppLog.info("SETTINGS", "url changed: " + v);
        toast("تم اختيار المسجد، جارٍ قراءة أوقاته");
    }

    /** First start and full reset: the question comes by itself, never over another window or the adhan. */
    private void askMosque() {
        if (!isFinishing() && inFront && topDlg == null && !WakeScheduler.mosqueChosen(prefs)) promptUrl();
    }

    // ---- screen saver

    private String dreamComp() {
        return getPackageName() + "/" + SaverDream.class.getName();
    }

    private boolean dreamIsSet() {
        try {
            String s = android.provider.Settings.Secure.getString(getContentResolver(), "screensaver_components");
            return s != null && s.contains(SaverDream.class.getName());
        } catch (Exception e) {
            return false;
        }
    }

    /** Makes SaverDream the device's screensaver: by itself (WRITE_SECURE_SETTINGS), self-ADB, or with help. */
    private void setDream() {
        String c = dreamComp();
        if (HomeWatch.canWriteSecure(this)) {
            try {
                android.provider.Settings.Secure.putString(getContentResolver(), "screensaver_components", c);
                android.provider.Settings.Secure.putString(getContentResolver(), "screensaver_enabled", "1");
                android.provider.Settings.Secure.putString(getContentResolver(), "screensaver_activate_on_sleep", "1");
            } catch (Exception e) {
                AppLog.error("DREAM", "secure write failed", e);
            }
        }
        if (dreamIsSet()) {
            toast("شاشة توقف الجهاز = Mawaqit Home ✓");
            showDreamSettings();
            return;
        }
        if (!AdbShell.blocked(this)) {
            AdbShell.run(this, "settings put secure screensaver_components " + c + "; settings put secure screensaver_enabled 1; "
                    + "settings put secure screensaver_activate_on_sleep 1", (ok, out) -> runOnUiThread(() -> {
                toast(dreamIsSet() ? "شاشة توقف الجهاز = Mawaqit Home ✓" : "لم ينجح — اختره من إعدادات الجهاز");
                showDreamSettings();
            }));
            return;
        }
        showInfo("تعيين شاشة التوقف", "نفّذ من الكمبيوتر (PowerShell داخل platform-tools) مرة واحدة:",
                ".\\adb shell pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS\n"
                        + ".\\adb shell settings put secure screensaver_components " + c,
                "حسناً", null, null, null, null, null);
    }

    private void showDreamSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showDreamSettings;
        l.add("📺  شاشة توقف الجهاز = Mawaqit Home:  " + (dreamIsSet() ? "مفعّلة ✓" : "غير مفعّلة ✗ — اضغط للتعيين"));
        a.add(this::setDream);
        l.add("⚙  فتح إعدادات شاشة التوقف في الجهاز (لوقت البدء)");
        a.add(() -> {
            HomeWatch.suspend(this, 5 * 60_000L);
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) {
                try {
                    startActivity(new Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception e2) {
                    toast("غير متاحة على هذا الجهاز");
                }
            }
        });
        l.add("🔅  تعتيم بعد:  " + minLabel(prefs.getInt("dr_dim", 10)) + "   بنسبة " + prefs.getInt("dr_dim_level", 60) + "%");
        a.add(() -> numberDialog("التعتيم بعد بدء شاشة التوقف بـ (0 = بدون)", "dr_dim", 10, 0, 240, " د", "بدون", null, back, back));
        l.add("    مقدار التعتيم");
        a.add(() -> numberDialog("مقدار التعتيم", "dr_dim_level", 60, 10, 90, "%", null, null, back, back));
        l.add("⬛  شاشة سوداء بعد:  " + minLabel(prefs.getInt("dr_black", 30)));
        a.add(() -> numberDialog("شاشة سوداء بعد بدء شاشة التوقف بـ (0 = بدون)", "dr_black", 30, 0, 480, " د", "بدون", null, back, back));
        l.add("💤  إطفاء الجهاز والتلفاز بعد:  " + minLabel(prefs.getInt("dr_sleep", 60)));
        a.add(() -> numberDialog("إطفاء الجهاز (والتلفاز عبر HDMI-CEC) بعد بدء شاشة التوقف بـ (0 = لا يُطفأ)", "dr_sleep", 60, 0,
                720, " د", "لا يُطفأ", null, back, back));
        l.add("ℹ  طريقة الإطفاء على " + Platform.name(this) + ":  " + sleepRouteName());
        a.add(back);
        l.add("🔗  رابط Alexa للإطفاء (Mawaqit Sleep) — للفايرستيك");
        a.add(() -> promptText("رابط URL Routine Trigger لروتين «أطفئ Fire TV»", "https://www.virtualsmarthome.xyz/url_routine_trigger/…",
                prefs.getString("alexa_sleep_url", ""), v -> {
                    prefs.edit().putString("alexa_sleep_url", v.trim()).apply();
                    showDreamSettings();
                }));
        l.add("🧪  تجربة الإطفاء الآن");
        a.add(() -> {
            if (!SleepUtil.sleep(this, "test")) toast("لا توجد طريقة إطفاء على هذا الجهاز — أضف رابط Alexa للإطفاء");
        });
        l.add("ℹ  أثناء وقت الصلاة لا تسودّ الشاشة ولا ينطفئ الجهاز، والأذان يوقظه دائماً");
        a.add(back);
        menu("📺 شاشة توقف الجهاز", l, a, this::showSaverSettings);
    }

    private String sleepRouteName() {
        switch (SleepUtil.route(this)) {
            case "admin": return "مدير الجهاز";
            case "adb": return "زر النوم عبر ADB (يطفئ التلفاز عبر HDMI-CEC)";
            case "alexa": return "روتين Alexa";
            default: return "لا يوجد — تبقى الشاشة سوداء (أضف رابط Alexa للإطفاء)";
        }
    }

    private void showSaverSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("📺  شاشة توقف الجهاز (تعمل فوق أي تطبيق، حتى اليوتيوب):  " + (dreamIsSet() ? "مفعّلة ✓" : "غير مفعّلة"));
        a.add(this::showDreamSettings);
        l.add("💤  طريقة إطفاء الجهاز هنا:  " + sleepRouteName());
        a.add(this::showDreamSettings);
        for (int i = 0; i < STAGE_NAMES.length; i++) {
            final int si = i;
            l.add(STAGE_NAMES[i] + ":  " + minLabel(stageMinutes(i)));
            a.add(() -> numberDialog(STAGE_NAMES[si]
                            + (si == 3 ? "\n(يحتاج أوقات الصلاة معروفة ليوقظه المنبّه قبل الأذان)" : ""),
                    "t" + (si + 1), STAGE_DEFAULTS[si], 0, 240, " د", "متوقف", null, () -> {
                        setStageMinutes(si, prefs.getInt("t" + (si + 1), STAGE_DEFAULTS[si]));
                        showSaverSettings();
                    }, this::showSaverSettings));
        }
        l.add("ℹ  هذه الأوقات تُحسب فقط وMawaqit Home ظاهر، وتتوقف حين تفتح تطبيقاً آخر");
        a.add(this::showSaverSettings);
        l.add("🫧  شفافية كل العناصر أثناء شاشة التوقف:  " + prefs.getInt("sv_clear", 0) + "%  (لتظهر الخلفية أكثر)");
        a.add(() -> numberDialog("شفافية الصفحة والبطاقة أثناء شاشة التوقف", "sv_clear", 0, 0, 90, "%", null,
                null, this::showSaverSettings, this::showSaverSettings));
        l.add("⚡ وضع تجربة سريع (1 / 2 / 3 دقائق)");
        a.add(() -> applyPreset(new int[]{1, 2, 3, 0}));
        l.add("↩ الافتراضي (10 / 15 / 20 / متوقف)");
        a.add(() -> applyPreset(STAGE_DEFAULTS));
        menu("حماية الشاشة — دقائق بدون استخدام الريموت", l, a, this::backToGroup);
    }

    private void applyPreset(int[] v) {
        SharedPreferences.Editor ed = prefs.edit();
        for (int j = 0; j < 4; j++) ed.putInt("t" + (j + 1), v[j]);
        ed.apply();
        lastInput = SystemClock.elapsedRealtime();
        showSaverSettings();
    }

    // ---- strip / categories / menu

    private static int stripPart = 0;
    private static final String[] STRIP_PARTS = {"🔲 الأيقونات", "▬ الشريط والصفحة", "☰ قائمة التصنيفات"};

    /** The app strip, split in three short lists instead of one long one. */
    private void showStripHome() {
        lastGroup = this::showStripHome;
        curScreen = "strip";
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final String[] sum = {"عدد الصفوف، الحجم، الشكل، التكبير", "الارتفاع، العرض، الموضع، اللون، الإخفاء",
                "المكان، الإخفاء، التصنيفات المخصصة (" + cats.size() + ")"};
        for (int i = 0; i < STRIP_PARTS.length; i++) {
            final int p = i;
            l.add(STRIP_PARTS[i].replaceFirst(" ", "  ") + ":  " + sum[i]);
            a.add(() -> {
                stripPart = p;
                showStripSettings();
            });
        }
        menu("☰ شريط التطبيقات", l, a, this::showLauncherSettings);
    }

    private void showStripSettings() {
        curScreen = "strip" + stripPart;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("☰  عدد صفوف الأيقونات:  " + rows);
        a.add(() -> choice("عدد الصفوف", new String[]{"صف واحد", "صفان", "ثلاثة صفوف"}, rows - 1,
                i -> {
                    prefs.edit().putInt("rows", i + 1).apply();
                    recreate();
                }, this::showStripSettings));
        l.add("↔  الفراغ بين الأيقونات:  " + prefs.getInt("tile_gap", 5) + " dp  (0 = ملتصقة)");
        a.add(() -> numberDialog("الفراغ بين الأيقونات", "tile_gap", 5, 0, 40, " dp", null, null,
                this::recreate, this::showStripSettings));
        l.add("📜  ترتيب الأيقونات:  " + (prefs.getInt("strip_mode", 0) == 1 ? "أسطر (تمرير طولي)" : "صف أفقي (تمرير جانبي)"));
        a.add(() -> choice("ترتيب الأيقونات عند كثرتها", new String[]{"صف أفقي — تمرير جانبي",
                "أسطر — كل سطر تحت الآخر، تمرير طولي"}, prefs.getInt("strip_mode", 0), i -> {
            prefs.edit().putInt("strip_mode", i).apply();
            recreate();
        }, this::showStripSettings));
        l.add("⬇  إخفاء الشريط تلقائياً بعد:  " + (prefs.getInt("strip_hide", 0) == 0 ? "لا يُخفى"
                : prefs.getInt("strip_hide", 0) + " ث") + "  (يعود بأي زر)");
        a.add(() -> numberDialog("إخفاء الشريط بعد (ثوانٍ بلا ضغط، 0 = لا يُخفى)", "strip_hide", 0, 0, 600, " ث",
                "لا يُخفى", null, () -> {
                    scheduleStripHide();
                    showStripSettings();
                }, this::showStripSettings));
        l.add("🎨  شكل الأيقونات:  " + ICON_STYLES[Math.max(0, Math.min(ICON_STYLES.length - 1, prefs.getInt("icon_style", 0)))]);
        a.add(() -> choice("شكل الأيقونات", ICON_STYLES, prefs.getInt("icon_style", 0), i -> {
            prefs.edit().putInt("icon_style", i).apply();
            recreate();
        }, this::showStripSettings));
        l.add("🔍  حجم الأيقونة داخل المربع:  " + prefs.getInt("icon_fill", 84) + "%");
        a.add(() -> numberDialog("حجم الأيقونة داخل المربع (أكبر = أوضح)", "icon_fill", 84, 50, 100, "%",
                null, null, this::recreate, this::showStripSettings));
        l.add("🔲  حجم الأيقونات:  " + prefs.getInt("tile_pct", 100) + "%");
        a.add(() -> numberDialog("حجم الأيقونات (يكبر حتى يملأ ارتفاع الشريط)", "tile_pct", 100, 40, 300, "%",
                null, null, this::recreate, this::showStripSettings));
        l.add("↕  ارتفاع الشريط:  " + (prefs.getInt("strip_hp", 0) == 0 ? "تلقائي" : prefs.getInt("strip_hp", 0) + "%"));
        a.add(() -> numberDialog("ارتفاع الشريط (% من الشاشة، 0 = تلقائي)", "strip_hp", 0, 0, 70, "%", "تلقائي",
                null, this::recreate, this::showStripSettings));
        l.add("↔  عرض الشريط:  " + prefs.getInt("strip_wp", 100) + "%");
        a.add(() -> numberDialog("عرض الشريط (% من الشاشة)", "strip_wp", 100, 30, 100, "%", null, null,
                this::recreate, this::showStripSettings));
        l.add("📐  ارتفاع منطقة الصفحة (يحدد ارتفاع الشريط):  " + prefs.getInt("top_pct", 82) + "%");
        a.add(() -> numberDialog("ارتفاع منطقة الصفحة = 100% − ارتفاع الشريط (قلّله مع صفين أو ثلاثة)",
                "top_pct", 82, 55, 95, "%", null, null, this::recreate, this::showStripSettings));
        l.add("▦  موضع الشريط:  " + (prefs.getBoolean("strip_over", false) ? "فوق صفحة المواقيت (يغطي أسفلها)"
                : "تحت الصفحة (منفصل)"));
        a.add(() -> choice("موضع الشريط", new String[]{"تحت الصفحة (الصفحة تنتهي فوقه)",
                "فوق الصفحة (الصفحة بكامل الشاشة والشريط يغطي أسفلها)"},
                prefs.getBoolean("strip_over", false) ? 1 : 0, i -> {
                    prefs.edit().putBoolean("strip_over", i == 1).apply();
                    recreate();
                }, this::showStripSettings));
        l.add("🖼  وضع عرض الصفحة:  " + (prefs.getInt("fit", 1) == 1 ? "ملء العرض" : "تصغير متناسب"));
        a.add(() -> choice("وضع عرض الصفحة",
                new String[]{"تصغير متناسب: حركة سلسة جداً لكن تظهر أشرطة جانبية",
                        "ملء العرض: الصفحة تملأ العرض بلا أشرطة (انتقال بتلاشي)"},
                prefs.getInt("fit", 1) == 1 ? 1 : 0, i -> {
                    prefs.edit().putInt("fit", i).apply();
                    recreate();
                }, this::showStripSettings));
        l.add("🎨  مظهر الشريط السفلي:  " + STRIP_STYLES[Math.max(0, Math.min(3, prefs.getInt("strip_style", 2)))]);
        a.add(() -> choice("مظهر الشريط السفلي", STRIP_STYLES, prefs.getInt("strip_style", 2), i -> {
            prefs.edit().putInt("strip_style", i).apply();
            applyStripStyle();
            applyWeatherStyle();
            if (i == 3) samplePageColor();
            showTab(currentTab, -1);
            showStripSettings();
        }, this::showStripSettings));
        int pc = prefs.getInt("strip_col", 0);
        l.add("🎨  لون الشريط والبطاقة:  " + PAL_NAMES[Math.min(pc, PAL_NAMES.length - 1)]);
        a.add(() -> choice("لون الشريط والبطاقة", PAL_NAMES, prefs.getInt("strip_col", 0), i -> {
            if (i < PAL_TOP.length) {
                prefs.edit().putInt("strip_col", i).apply();
                applyStripStyle();
                applyWeatherStyle();
                showStripSettings();
            } else {
                promptText("لون مخصص (#RRGGBB)", "#103A2C", prefs.getString("strip_hex", "#103A2C"),
                        v -> {
                            try {
                                Color.parseColor(v);
                                prefs.edit().putInt("strip_col", PAL_TOP.length)
                                        .putString("strip_hex", v).apply();
                                applyStripStyle();
                                applyWeatherStyle();
                            } catch (Exception e) {
                                toast("صيغة اللون غير صحيحة، مثال: #103A2C");
                            }
                            showStripSettings();
                        });
            }
        }, this::showStripSettings));
        l.add("🔆  شفافية الشريط:  " + prefs.getInt("strip_alpha", 92) + "%");
        a.add(() -> numberDialog("شفافية الشريط (100% = معتم، 0% = شفاف تماماً)", "strip_alpha", 92, 0,
                100, "%", null, this::applyStripStyle, this::showStripSettings, this::showStripSettings));
        l.add("🔳  ألواح الأيقونات المجسّمة:  " + onOff(prefs.getBoolean("tile_plate", true)));
        a.add(() -> {
            prefs.edit().putBoolean("tile_plate", !prefs.getBoolean("tile_plate", true)).apply();
            showTab(currentTab, -1);
            showStripSettings();
        });
        l.add("↔  مكان قائمة التصنيفات:  " + (railRight ? "اليمين" : "اليسار"));
        a.add(() -> choice("مكان قائمة التصنيفات", new String[]{"اليسار", "اليمين"},
                railRight ? 1 : 0, i -> {
                    prefs.edit().putInt("rail_side", i).apply();
                    recreate();
                }, this::showStripSettings));
        l.add("⏱  إخفاء القائمة تلقائياً بعد:  " + prefs.getInt("rail_secs", 6) + " ث");
        a.add(() -> numberDialog("إخفاء القائمة بعد", "rail_secs", 6, 2, 30, " ث", null, null,
                this::showStripSettings, this::showStripSettings));
        l.add("🔍  تكبير الأيقونة المحددة:  " + prefs.getInt("zoom", 114) + "%");
        a.add(() -> numberDialog("تكبير الأيقونة عند التركيز", "zoom", 114, 100, 140, "%", null, null,
                this::showStripSettings, this::showStripSettings));
        l.add("🗂  إدارة التصنيفات المخصصة (" + cats.size() + ")");
        a.add(this::showCategories);
        l.add("⬆  رفع الشريط عن حافة الشاشة (للجوال):  " + prefs.getInt("strip_lift", isTvDevice(this) ? 0 : 18));
        a.add(() -> numberDialog("رفع الشريط السفلي عن حافة الشاشة", "strip_lift", isTvDevice(this) ? 0 : 18, 0, 120, "",
                null, () -> { if (sizeW > 0) onSized(sizeW, sizeH); }, this::showStripSettings, this::showStripSettings));
        // rows in build order: 0 rows, 1 gap, 2 order, 3 auto-hide, 4 icon shape, 5 icon fill, 6 tile size, 7 strip height,
        // 8 strip width, 9 page height, 10 position, 11 page fit, 12 style, 13 colour, 14 opacity, 15 tile plates,
        // 16 rail side, 17 rail hide, 18 focus zoom, 19 categories, 20 lift
        final int[][] parts = {{0, 6, 5, 4, 15, 18, 1, 2}, {7, 8, 10, 9, 11, 12, 13, 14, 3, 20}, {16, 17, 19}};
        int part = Math.max(0, Math.min(parts.length - 1, stripPart));
        final List<String> pl = new ArrayList<>();
        final List<Runnable> pa = new ArrayList<>();
        for (int i : parts[part]) {
            if (i < l.size()) {
                pl.add(l.get(i));
                pa.add(a.get(i));
            }
        }
        menu(STRIP_PARTS[part], pl, pa, this::showStripHome);
    }

    private void showCategories() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        for (final Cat c : cats) {
            l.add(c.icon + "  " + c.name + "  (" + c.pkgs.size() + ")");
            a.add(() -> showCatMenu(c));
        }
        l.add("➕  تصنيف جديد");
        a.add(() -> promptText("اسم التصنيف", "مثال: IPTV أو الصيانة أو المشاهدة", "", name -> {
            if (name.isEmpty()) return;
            Cat c = new Cat();
            c.id = "c" + System.currentTimeMillis();
            c.name = name;
            c.icon = "📁";
            cats.add(c);
            saveCats();
            refreshTabsAfterCatChange();
            chooseCatIcon(c);
        }));
        menu("التصنيفات المخصصة", l, a, this::showStripSettings);
    }

    private void showCatMenu(final Cat c) {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("📱  اختيار التطبيقات");
        a.add(() -> editCatApps(c));
        l.add("✏  إعادة تسمية");
        a.add(() -> promptText("اسم التصنيف", "", c.name, name -> {
            if (name.isEmpty()) return;
            c.name = name;
            saveCats();
            refreshTabsAfterCatChange();
            showCatMenu(c);
        }));
        l.add("🎨  تغيير الأيقونة");
        a.add(() -> chooseCatIcon(c));
        l.add("↑  تقديم في القائمة");
        a.add(() -> moveCat(c, -1));
        l.add("↓  تأخير في القائمة");
        a.add(() -> moveCat(c, 1));
        l.add("🗑  حذف التصنيف");
        a.add(() -> dialog("حذف «" + c.name + "»؟")
                .setMessage("تُحذف القائمة فقط، والتطبيقات تبقى مثبتة.")
                .setPositiveButton("حذف", (d, w) -> {
                    cats.remove(c);
                    saveCats();
                    refreshTabsAfterCatChange();
                    showCategories();
                }).setNegativeButton("إلغاء", null).show());
        menu(c.icon + " " + c.name, l, a, this::showCategories);
    }

    private void moveCat(Cat c, int d) {
        int i = cats.indexOf(c), j = i + d;
        if (j < 0 || j >= cats.size()) {
            showCatMenu(c);
            return;
        }
        cats.remove(i);
        cats.add(j, c);
        saveCats();
        refreshTabsAfterCatChange();
        showCatMenu(c);
    }

    private void chooseCatIcon(final Cat c) {
        choice("أيقونة التصنيف", CAT_ICONS, Arrays.asList(CAT_ICONS).indexOf(c.icon), i -> {
            c.icon = CAT_ICONS[i];
            saveCats();
            refreshTabsAfterCatChange();
            showCategories();
        }, this::showCategories);
    }

    private void editCatApps(final Cat c) {
        final List<AppEntry> all = new ArrayList<>(entries);
        Collections.sort(all, (x, y) -> x.label.compareToIgnoreCase(y.label));
        String[] names = new String[all.size()];
        final boolean[] on = new boolean[all.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = all.get(i).label;
            on[i] = c.pkgs.contains(all.get(i).pkg);
        }
        dialog("تطبيقات «" + c.name + "»")
                .setMultiChoiceItems(names, on, (d, which, checked) -> on[which] = checked)
                .setPositiveButton("حفظ", (d, w) -> {
                    for (int i = 0; i < on.length; i++) {
                        String p = all.get(i).pkg;
                        if (on[i] && !c.pkgs.contains(p)) c.pkgs.add(p);
                        if (!on[i]) c.pkgs.remove(p);
                    }
                    saveCats();
                    refreshTabsAfterCatChange();
                    showCatMenu(c);
                })
                .setNegativeButton("إلغاء", null).show();
    }

    private void refreshTabsAfterCatChange() {
        String cur = tabs.isEmpty() ? "all" : tab().id;
        buildTabs();
        currentTab = Math.max(0, tabIndexById(cur));
        if (tabIndexById(cur) < 0) currentTab = tabIndexByKind(K_ALL);
        rebuildRailItems();
        showTab(currentTab, -1);
    }

    // ---- weather

    private String weatherPosName() {
        int x = prefs.getInt("w_x", 100), y = prefs.getInt("w_y", 0);
        if (Look.isNew(prefs) && !moved("w")) return "تلقائي (أفضل مكان)";
        if (x == 100 && y == 0) return "أعلى اليمين";
        if (x == 0 && y == 0) return "أعلى اليسار";
        if (x == 100 && y == 100) return "أسفل اليمين";
        if (x == 0 && y == 100) return "أسفل اليسار";
        return "مخصص (" + x + "% , " + y + "%)";
    }

    /** Pixel-level spacing of every part of the weather card (steps of half a dp, negative values allowed). */
    private void showWeatherFine() {
        final String[][] items = {
                {"w_f_dayicon", "اسم اليوم ↔ الأيقونة"}, {"w_f_date", "اسم اليوم ↔ التاريخ (سالب = أقرب)"}, {"w_f_icontemp", "الأيقونة ↔ الحرارة"},
                {"w_f_sub", "الحرارة ↔ التفاصيل (مطر/رياح…)"}, {"w_f_col", "بين أعمدة الأيام"},
                {"w_f_row", "بين صفوف الأيام"}, {"w_f_in", "فوق التفاصيل (بعد الحرارة)"}, {"w_f_line", "بين أسطر التفاصيل (رطوبة/مطر…)"},
                {"w_f_cgap", "بين «مدينتك الحالية» واسم المدينة"}, {"w_f_head1", "تحت المدينة (فوق الخط)"}, {"w_f_head2", "تحت الخط (فوق الأيام)"},
                {"w_f_padt", "هامش البطاقة: أعلى"}, {"w_f_padb", "هامش البطاقة: أسفل"},
                {"w_f_padl", "هامش البطاقة: يسار"}, {"w_f_padr", "هامش البطاقة: يمين"}};
        final int[] autoVals = {fineSteps(gDayIcon()), 0, fineSteps(gIconTemp()), fineSteps(gSub()), fineSteps(gCol()),
                fineSteps(gRow()), fineSteps(gIn()), fineSteps(gLine()), fineSteps(gCity()), fineSteps(tgt(5)), fineSteps(tgt(3)), fineSteps(padT()),
                fineSteps(padB()), fineSteps(padL()), fineSteps(padR())};
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showWeatherFine;
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            final String key = items[i][0];
            l.add(items[i][1] + ":  " + (prefs.contains(key) ? prefs.getInt(key, 0) : "تلقائي (" + autoVals[i] + ")"));
            a.add(() -> numberDialog(items[idx][1] + "  (سالب = تداخل وتقريب أكثر)", key, autoVals[idx], -40, 120,
                    "", null, this::layoutWeather, back, back));
        }
        l.add("↺  إعادة كل القيم الدقيقة إلى التلقائي");
        a.add(() -> {
            SharedPreferences.Editor ed = prefs.edit();
            for (String[] it : items) ed.remove(it[0]);
            ed.apply();
            layoutWeather();
            showWeatherFine();
        });
        menu("🎛 ضبط دقيق لمسافات البطاقة", l, a, this::showWeatherSettings);
    }

    private final Runnable wxLive = () -> {
        layoutWeather();
        applyWeatherStyle();
        updateWeatherUi();
    };

    private void showWeatherStyle() {
        styleLive = wxLive;
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showWeatherStyle;
        l.add("— اسم اليوم —");
        a.add(back);
        cdNum(l, a, "حجم خط اسم اليوم", "w_day_pct", 100, 40, 300, "%", back, false);
        cdColor(l, a, "لون اسم اليوم", "w_day_col", 0, WX_COL_NAMES, back);
        cdToggle(l, a, "اسم اليوم عريض", "w_day_bold", true, back);
        l.add("— التاريخ —");
        a.add(back);
        cdNum(l, a, "حجم خط التاريخ", "w_date_pct", 100, 40, 300, "%", back, false);
        cdColor(l, a, "لون التاريخ", "w_date_col", 0, WX_COL_NAMES, back);
        l.add("— الحرارة —");
        a.add(back);
        cdNum(l, a, "حجم خط الحرارة", "w_temp_pct", 100, 40, 300, "%", back, false);
        cdToggle(l, a, "تلوين الحرارة حسب الدرجة (أزرق بارد ← أحمر حار)", "w_heat", true, back);
        cdColor(l, a, "لون ثابت للحرارة (تلقائي = حسب الدرجة)", "w_temp_col", 0, WX_COL_NAMES, back);
        cdToggle(l, a, "الحرارة عريضة", "w_temp_bold", true, back);
        l.add("— الأيقونة والتفاصيل —");
        a.add(back);
        cdNum(l, a, "حجم أيقونة الطقس", "w_iconsz", 100, 40, 300, "%", back, false);
        cdNum(l, a, "حجم التفاصيل (رطوبة/مطر…)", "w_dsz", 100, 50, 250, "%", back, false);
        cdColor(l, a, "لون التفاصيل", "w_det_col", 0, WX_COL_NAMES, back);
        l.add("— المدينة وآخر تحديث —");
        a.add(back);
        cdNum(l, a, "حجم خط «مدينتك الحالية» والمدينة", "w_city_pct", 100, 40, 300, "%", back, false);
        cdColor(l, a, "لون المدينة", "w_city_col", 0, WX_COL_NAMES, back);
        cdToggle(l, a, "المدينة عريضة", "w_city_bold", true, back);
        cdNum(l, a, "حجم خط «آخر تحديث»", "w_age_pct", 100, 40, 300, "%", back, false);
        cdColor(l, a, "لون «آخر تحديث»", "w_age_col", 0, WX_COL_NAMES, back);
        l.add("— الخط الفاصل والإطار والخلفية —");
        a.add(back);
        cdNum(l, a, "سماكة الخط تحت المدينة", "w_sep_th", 1, 1, 12, "", back, false);
        cdColor(l, a, "لون الخط", "w_sep_col", 0, WX_COL_NAMES, back);
        cdNum(l, a, "شفافية الخط (عند اختيار لون)", "w_sep_a", 60, 5, 100, "%", back, false);
        cdColor(l, a, "لون الإطار", "w_border_col", 0, WX_COL_NAMES, back);
        cdColor(l, a, "لون الخلفية", "w_bg", 0, WX_BG_NAMES, back);
        menu("🎨 مظهر عناصر بطاقة الطقس", l, a, this::showWeatherSettings);
    }

    private void showWeatherSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showWeatherSettings;
        l.add("🎨  مظهر كل عنصر (ألوان، أحجام، خطوط…)");
        a.add(this::showWeatherStyle);
        l.add("👁  إظهار بطاقة الطقس:  " + onOff(prefs.getBoolean("w_show", true)));
        a.add(() -> {
            prefs.edit().putBoolean("w_show", !prefs.getBoolean("w_show", true)).apply();
            applyWeatherStyle();
            showWeatherSettings();
        });
        l.add("🎛  ضبط دقيق لكل مسافة في البطاقة (بكسل بكسل، حتى التداخل)");
        a.add(this::showWeatherFine);
        l.add("📌  موضع البطاقة:  " + weatherPosName());
        a.add(() -> choice("موضع البطاقة",
                new String[]{"أعلى اليمين", "أعلى اليسار", "أسفل اليمين", "أسفل اليسار",
                        "حرّكها بالريموت (أي مكان)", "تلقائي (أفضل مكان)"}, -1, i -> {
                    int[][] pos = {{100, 0}, {0, 0}, {100, 100}, {0, 100}};
                    if (i < 4) {
                        prefs.edit().putInt("w_x", pos[i][0]).putInt("w_y", pos[i][1]).apply();
                        positionWeather();
                        showWeatherSettings();
                    } else if (i == 5) {
                        prefs.edit().remove("w_x").remove("w_y").apply();
                        layoutWeather();
                        showWeatherSettings();
                    } else {
                        startWeatherMove();
                    }
                }, back));
        l.add("↔  الإزاحة الأفقية:  " + prefs.getInt("w_x", 100) + "%");
        a.add(() -> numberDialog("الإزاحة الأفقية (0 = أقصى اليسار، 100 = أقصى اليمين)", "w_x", 100, 0,
                100, "%", null, this::positionWeather, back, back));
        l.add("↕  الإزاحة الرأسية:  " + prefs.getInt("w_y", 0) + "%");
        a.add(() -> numberDialog("الإزاحة الرأسية (0 = أعلى، 100 = أسفل منطقة الصفحة)", "w_y", 0, 0,
                100, "%", null, this::positionWeather, back, back));
        l.add("🔲  حجم البطاقة:  " + prefs.getInt("w_size", 100) + "%");
        a.add(() -> numberDialog("حجم البطاقة", "w_size", 100, 40, 220, "%", null, this::layoutWeather,
                back, back));
        l.add("🔆  شفافية البطاقة:  " + prefs.getInt("w_alpha", 55) + "%  (0 = شفافة تماماً)");
        a.add(() -> numberDialog("شفافية البطاقة (0% = تذوب في الصفحة)", "w_alpha", 55, 0, 100, "%", null,
                this::applyWeatherStyle, back, back));
        l.add("▤  شكل العرض:  " + (prefs.getInt("w_layout", 0) == 1 ? "كل يوم عمود (التفاصيل فوق بعضها)" : "كل يوم صف (التفاصيل بجانب بعضها)"));
        a.add(() -> choice("شكل عرض الأيام", new String[]{"كل يوم في صف أفقي — الأجزاء بجانب بعضها (أعمدة محاذاة)",
                "كل يوم في عمود — الأيام الثلاثة جنب بعض والأجزاء فوق بعضها"},
                prefs.getInt("w_layout", 0), i -> {
                    prefs.edit().putInt("w_layout", i).apply();
                    layoutWeather();
                    showWeatherSettings();
                }, back));
        l.add("☰  أسطر كل يوم:  " + (prefs.getInt("w_lines", 1) == 1 ? "سطر واحد" : "سطران"));
        a.add(() -> choice("عدد أسطر كل يوم", new String[]{"سطران (التفاصيل تحت اليوم)", "سطر واحد (كل شيء بسطر)"},
                prefs.getInt("w_lines", 1), i -> {
                    prefs.edit().putInt("w_lines", i).apply();
                    layoutWeather();
                    showWeatherSettings();
                }, back));
        l.add("⬌  محاذاة نص اليوم:  " + new String[]{"يمين", "وسط", "يسار"}[prefs.getInt("w_align", 0) % 3]);
        a.add(() -> choice("محاذاة نص اليوم في الصفوف", new String[]{"يمين", "وسط", "يسار"},
                prefs.getInt("w_align", 0), i -> {
                    prefs.edit().putInt("w_align", i).apply();
                    layoutWeather();
                    showWeatherSettings();
                }, back));
        l.add("📏  تقليل كل المسافات (المدينة، الأيام، الرموز…):  " + prefs.getInt("w_tight", 40) + "%  (100 = أقرب ما يمكن)");
        a.add(() -> numberDialog("تقليل المسافات بين كل أجزاء البطاقة", "w_tight", 40, 0, 100, "%", null,
                this::layoutWeather, back, back));
        l.add("📍  سطر المدينة:  " + (prefs.getInt("w_city_lines", 1) == 2 ? "سطران" : "سطر واحد") + " • "
                + new String[]{"يمين", "وسط", "يسار"}[prefs.getInt("w_city_align", 1) % 3]);
        a.add(() -> choice("سطر «مدينتك الحالية» واسم المدينة", new String[]{"سطر واحد — وسط", "سطر واحد — يمين",
                "سطر واحد — يسار", "سطران (العنوان ثم اسم المدينة) — وسط", "سطران — يمين", "سطران — يسار"},
                (prefs.getInt("w_city_lines", 1) - 1) * 3 + (new int[]{1, 0, 2}[prefs.getInt("w_city_align", 1) % 3] == 0 ? 0
                        : prefs.getInt("w_city_align", 1) == 0 ? 1 : 2), i -> {
                    prefs.edit().putInt("w_city_lines", i / 3 + 1).putInt("w_city_align", new int[]{1, 0, 2}[i % 3]).apply();
                    updateWeatherHeader();
                    layoutWeather();
                    showWeatherSettings();
                }, back));
        l.add("🔠  حجم الخط داخل البطاقة:  " + prefs.getInt("w_font", 100) + "%");
        a.add(() -> numberDialog("حجم الخط داخل البطاقة (تصغير/تكبير)", "w_font", 100, 50, 250, "%", null,
                this::layoutWeather, back, back));
        l.add("📆  عدد الأيام:  " + prefs.getInt("w_days", 3));
        a.add(() -> numberDialog("عدد الأيام المعروضة", "w_days", 3, 1, 3, "", null, this::layoutWeather,
                back, back));
        l.add("🧩  المعلومات المعروضة (رطوبة، مطر، رياح، UV، يُحسّ)");
        a.add(this::showWeatherFields);
        l.add("🎨  الشكل (الزوايا والإطار والخط الفاصل)");
        a.add(this::showWeatherLook);
        l.add("🕌  إخفاء البطاقة وقت الأذان والإقامة:  " + onOff(prefs.getBoolean("w_hide_adhan", true)));
        a.add(() -> {
            prefs.edit().putBoolean("w_hide_adhan", !prefs.getBoolean("w_hide_adhan", true)).apply();
            applyWeatherVis(true);
            showWeatherSettings();
        });
        l.add("⇄  اتجاه الترتيب:  " + (prefs.getInt("w_flip", 0) == 1 ? "من اليسار لليمين" : "من اليمين لليسار"));
        a.add(() -> {
            prefs.edit().putInt("w_flip", prefs.getInt("w_flip", 0) == 1 ? 0 : 1).apply();
            layoutWeather();
            showWeatherSettings();
        });
        l.add("📍  الموقع:  " + (manualLocation() ? currentCity() : "تلقائي (" + currentCity() + ")"));
        a.add(this::showLocationSettings);
        l.add("🔄  تحديث الطقس الآن");
        a.add(() -> {
            fetchWeather();
            toast("جارٍ التحديث…");
        });
        menu("بطاقة الطقس", l, a, this::backToGroup);
    }

    private void showWeatherFields() {
        final String[] keys = {"w_hum", "w_rain", "w_wind", "w_uv", "w_feels", "w_city", "w_age"};
        final boolean[] def = {true, true, false, false, true, true, true};
        final String[] names = {"💧 الرطوبة", "🌧 احتمال المطر", "💨 سرعة الرياح", "☀ مؤشر الأشعة UV",
                "🌡 الحرارة المحسوسة (اليوم)", "📍 اسم المدينة", "🕐 وقت آخر تحديث"};
        final boolean[] on = new boolean[keys.length];
        for (int i = 0; i < keys.length; i++) on[i] = prefs.getBoolean(keys[i], def[i]);
        dialog("المعلومات المعروضة في البطاقة").setMultiChoiceItems(names, on, null)
                .setPositiveButton("حفظ", (d, w) -> {
                    SharedPreferences.Editor ed = prefs.edit();
                    for (int i = 0; i < keys.length; i++) ed.putBoolean(keys[i], on[i]);
                    ed.apply();
                    updateWeatherUi();
                    showWeatherSettings();
                })
                .setNegativeButton("إلغاء", (d, w) -> showWeatherSettings()).show();
    }

    private void showWeatherLook() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final Runnable back = this::showWeatherLook;
        l.add("⬭  استدارة الزوايا:  " + prefs.getInt("w_radius", 16));
        a.add(() -> numberDialog("استدارة زوايا البطاقة", "w_radius", 16, 0, 40, "", null,
                this::applyWeatherStyle, back, back));
        l.add("▭  سماكة الإطار:  " + prefs.getInt("w_border", 1));
        a.add(() -> numberDialog("سماكة الإطار (0 = بلا إطار)", "w_border", 1, 0, 4, "", "بلا إطار",
                this::applyWeatherStyle, back, back));
        l.add("🌗  لون البطاقة حسب الوقت (نهار/غروب/ليل):  " + onOff(prefs.getBoolean("w_tod", true)));
        a.add(() -> {
            prefs.edit().putBoolean("w_tod", !prefs.getBoolean("w_tod", true)).apply();
            applyWeatherStyle();
            showWeatherLook();
        });
        l.add("➖  الخط الفاصل تحت المدينة:  " + onOff(prefs.getBoolean("w_line", true)));
        a.add(() -> {
            prefs.edit().putBoolean("w_line", !prefs.getBoolean("w_line", true)).apply();
            layoutWeather();
            showWeatherLook();
        });
        menu("شكل بطاقة الطقس", l, a, this::showWeatherSettings);
    }

    private void showLocationSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("🌐 تلقائي حسب الإنترنت (IP)");
        a.add(() -> {
            prefs.edit().putString("loc_mode", "auto").remove("ip_ts").apply();
            toast("جارٍ تحديد الموقع تلقائياً…");
            fetchWeather();
        });
        l.add("🔎 بحث عن مدينة…");
        a.add(() -> promptText("اسم المدينة", "مثال: Saarbrücken", "", this::geocodeCity));
        menu("موقع الطقس (الحالي: " + currentCity() + ")", l, a, this::showWeatherSettings);
    }

    private void geocodeCity(final String name) {
        if (name.isEmpty()) return;
        toast("جارٍ البحث…");
        new Thread(() -> {
            String err = null;
            try {
                String u = "https://geocoding-api.open-meteo.com/v1/search?name="
                        + URLEncoder.encode(name, "UTF-8") + "&count=1&language=de&format=json";
                JSONArray r = new JSONObject(httpGet(u)).optJSONArray("results");
                if (r == null || r.length() == 0) {
                    err = "لم أجد هذه المدينة";
                } else {
                    JSONObject o = r.getJSONObject(0);
                    prefs.edit().putString("loc_mode", "manual")
                            .putString("lat", Double.toString(o.getDouble("latitude")))
                            .putString("lon", Double.toString(o.getDouble("longitude")))
                            .putString("city", o.optString("name", name)).apply();
                    AppLog.info("LOC", "manual city: " + o.optString("name") + " "
                            + o.getDouble("latitude") + "," + o.getDouble("longitude"));
                }
            } catch (Exception e) {
                AppLog.error("LOC", "geocode failed", e);
                err = "تعذّر البحث (تحقق من الإنترنت)";
            }
            final String fe = err;
            handler.post(() -> {
                if (fe != null) toast(fe);
                else {
                    toast("تم: " + currentCity());
                    fetchWeather();
                }
            });
        }, "geocode").start();
    }

    // ---- sound / motion

    private void showMotionSettings() {
        curScreen = "look";
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        final String[] places = {"لوحة جانبية يمين — الشاشة بجانبها (معاينة مباشرة)",
                "لوحة جانبية يسار — الشاشة بجانبها (معاينة مباشرة)",
                "نافذة عائمة يسار", "نافذة عائمة بالوسط", "نافذة عائمة يمين"};
        int panel = prefs.getInt("ui_panel", 0);
        final int place = panel < 2 ? panel : 2 + Math.max(0, Math.min(2, prefs.getInt("ui_side", 0)));
        l.add("📌  مكان قائمة الإعدادات:  " + places[place]);
        a.add(() -> choice("مكان قائمة الإعدادات", places, place, i -> {
            SharedPreferences.Editor e = prefs.edit().putInt("ui_panel", Math.min(i, 2));
            if (i >= 2) e.putInt("ui_side", i - 2);
            e.apply();
            showMotionSettings();
        }, this::showMotionSettings));
        l.add("🔆  تعتيم خلفية القائمة:  " + prefs.getInt("ui_alpha", 92) + "%");
        a.add(() -> numberDialog("تعتيم خلفية القائمة (أقل = ترى ما خلفها)", "ui_alpha", 92, 30, 100,
                "%", null, null, this::showMotionSettings, this::showMotionSettings));
        l.add("🎨  لون التحديد:  " + ACC_NAMES[Math.max(0, Math.min(ACC_NAMES.length - 1, prefs.getInt("ui_accent", 0)))]);
        a.add(() -> choice("لون التحديد", ACC_NAMES, prefs.getInt("ui_accent", 0), i -> {
            prefs.edit().putInt("ui_accent", i).apply();
            showMotionSettings();
        }, this::showMotionSettings));
        l.add("🔤  نوع الخط:  " + FONT_NAMES[Math.max(0, Math.min(FONT_NAMES.length - 1, prefs.getInt("font", 0)))]);
        a.add(() -> choice("نوع الخط للانشر كله", FONT_NAMES, prefs.getInt("font", 0), i -> {
            prefs.edit().putInt("font", i).apply();
            recreate();
        }, this::showMotionSettings));
        l.add("🔠  حجم الخط:  " + prefs.getInt("font_pct", 100) + "%");
        a.add(() -> numberDialog("حجم الخط في اللانشر كله", "font_pct", 100, 70, 160, "%", null, null,
                this::recreate, this::showMotionSettings));
        l.add("🔊  أصوات التنقل واللمس:  " + onOff(prefs.getBoolean("sounds", true)));
        a.add(() -> {
            prefs.edit().putBoolean("sounds", !prefs.getBoolean("sounds", true)).apply();
            applySounds(root);
            getWindow().getDecorView().setSoundEffectsEnabled(prefs.getBoolean("sounds", true));
            showMotionSettings();
        });
        l.add("🎬  مدة الحركات:  " + prefs.getInt("anim_pct", 100) + "%  (أقل = أسرع)");
        a.add(() -> numberDialog("مدة الحركات (100% = عادية)", "anim_pct", 100, 30, 250, "%", null, null,
                this::showMotionSettings, this::showMotionSettings));
        l.add("📐  عرض صفحة المواقيت المنطقي:  " + (prefs.getInt("page_vw", 960) == 0 ? "تلقائي (حسب الجهاز)"
                : prefs.getInt("page_vw", 960)) + "  (960 = نفس مظهر Fire Stick)");
        a.add(() -> numberDialog("عرض صفحة المواقيت المنطقي (أقل = عناصر أكبر)", "page_vw", 960, 0, 1920, "", "تلقائي",
                this::applyPageCss, () -> {
                    applyPageCss();
                    showMotionSettings();
                }, this::showMotionSettings));
        l.add("📺  توحيد حجم الواجهة على كل التلفزيونات:  "
                + onOff(prefs.getBoolean("norm_ui", true)) + "  (يعيد رسم الواجهة)");
        a.add(() -> {
            prefs.edit().putBoolean("norm_ui", !prefs.getBoolean("norm_ui", true)).apply();
            recreate();
        });
        menu("🎨 الخط والألوان والأصوات", l, a, this::backToGroup);
    }

    // ---- updates

    private void showUpdateSettings() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        long chk = prefs.getLong("upd_checked", 0L);
        l.add("ℹ  الإصدار الحالي:  " + Updater.currentName(this));
        a.add(this::showUpdateSettings);
        l.add("🕒  آخر فحص:  " + (chk == 0 ? "لم يُفحص بعد" : TimeCfg.dateTime(prefs, chk)));
        a.add(this::showUpdateSettings);
        if (pendingInfo != null) {
            l.add("🆕  أحدث إصدار:  " + pendingInfo.name);
            a.add(this::showUpdateSettings);
        }
        l.add("🔍  فحص التحديث الآن");
        a.add(() -> {
            toast("جارٍ الفحص…");
            checkUpdate(true);
        });
        if (pendingInfo != null) {
            l.add("⬆  تثبيت " + pendingInfo.name + " الآن");
            a.add(this::askInstall);
        }
        final int mode = prefs.getInt("upd_mode", 1);
        l.add("⚙  وضع التحديث:  " + (mode == 0 ? "يدوي" : mode == 1 ? "تنبيه فقط" : "تلقائي بالخلفية"));
        a.add(() -> choice("وضع التحديث",
                new String[]{"يدوي: لا فحص تلقائي",
                        "تنبيه: أنبّهك عند وجود تحديث",
                        "تلقائي: ينزّل ويثبّت بالخلفية أثناء شاشة الحماية ويخبرك بعدها"},
                prefs.getInt("upd_mode", 1), i -> {
                    prefs.edit().putInt("upd_mode", i).apply();
                    if (i > 0) handler.postDelayed(() -> checkUpdate(false), 3000L);
                    showUpdateSettings();
                }, this::showUpdateSettings));
        notifyRow(l, a, "🔔  إشعار بالتحديث (والتطبيق غير ظاهر)", Notify.UPDATE, this::showUpdateSettings);
        l.add("📦  مستودع التحديثات:  " + prefs.getString("upd_repo", Updater.DEFAULT_REPO));
        a.add(() -> promptText("مستودع GitHub (owner/repo)", Updater.DEFAULT_REPO,
                prefs.getString("upd_repo", Updater.DEFAULT_REPO), v -> {
                    if (v.matches("[\\w.-]+/[\\w.-]+")) {
                        prefs.edit().putString("upd_repo", v).apply();
                    } else toast("الصيغة: owner/repo");
                    showUpdateSettings();
                }));
        menu("التحديثات", l, a, this::backToGroup);
    }

    // ---- ADB bridge: how a Fire Stick reaches its own ADB (AdbLoop)

    private String bridgeState() {
        if (AdbBridge.on(this)) return AdbBridge.ready(this) ? "يعمل ✓" : "لا يعمل الآن ✗";
        return "إيقاف";
    }

    private void showBridge() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        boolean on = AdbBridge.on(this);
        l.add("🌉  استخدام الجسر:  " + onOff(on));
        a.add(() -> {
            if (!on) startLoop();
            else {
                prefs.edit().putBoolean("br_loop", false).putBoolean("br_ok", false).apply();
                showBridge();
            }
        });
        if (on) {
            String err = prefs.getString("br_err", "");
            l.add("🔍  فحص الآن:  " + (AdbBridge.ready(this) ? "آخر اتصال نجح ✓" : err.isEmpty() ? "لم يُجرَّب بعد" : err));
            a.add(() -> testBridge(false));
        }
        l.add("ℹ  كيف يعمل الجسر؟");
        a.add(this::bridgeHelp);
        menu("🌉 جسر ADB", l, a, this::showGroupSystem);
    }

    private void bridgeHelp() {
        showInfo("جسر ADB",
                "نظام Fire OS يمنع التطبيق من الاتصال بـ ADB على جهازه نفسه. "
                        + "الجسر اتصال داخلي (VPN) يفتحه التطبيق لثوانٍ عند كل أمر، فيقبله النظام. لا يخرج منه أي شيء من الجهاز، ولا يحتاج جهازاً آخر.\n\n"
                        + "1) فعّل «تصحيح ADB» من خيارات المطوّر.\n"
                        + "2) شغّل الجسر ووافق على طلب اتصال VPN.\n"
                        + "3) وافق على نافذة «Allow USB debugging?» واختر «Always allow».\n\n"
                        + "إذا رفض الجهاز: أطفئ «تصحيح ADB» 5 ثوانٍ ثم فعّله من جديد. إذا بقي يرفض، أعد تشغيل الجهاز وكرّر ذلك.\n\n"
                        + "يفيد في تثبيت التحديثات وإطفاء الجهاز وتفعيل زر Home. لا يعمل مع برنامج VPN آخر في نفس الوقت.",
                null, "حسناً", this::showBridge, null, null, null, null);
    }

    /** Android asks once whether this app may open a VPN; ours has two addresses and never leaves the device. */
    private void startLoop() {
        if (AdbLoop.otherVpn(this)) {
            showInfo("برنامج VPN يعمل الآن", "أوقف برنامج VPN الموجود على هذا الجهاز ثم أعد المحاولة. يمكنك تشغيله بعد الربط.",
                    null, "حسناً", this::showBridge, null, null, null, null);
            return;
        }
        showInfo("🌉 تشغيل الجسر",
                "يفتح التطبيق اتصالاً داخلياً لثوانٍ عند كل أمر، فيقبله النظام. لا يخرج منه أي شيء من الجهاز.\n\n"
                        + "ستظهر نافذتان، وافق عليهما:\n"
                        + "1) طلب اتصال VPN (Connection request): اختر OK.\n"
                        + "2) «Allow USB debugging?»: اختر «Always allow» ثم OK.",
                null, "متابعة", () -> {
                    try {
                        Intent i = android.net.VpnService.prepare(this);
                        if (i == null) loopAllowed();
                        else startActivityForResult(i, 7712);
                    } catch (Exception e) {
                        AppLog.info("BRIDGE", "own way: no VPN window: " + e);
                        toast("هذا الجهاز لا يدعم هذه الطريقة");
                        showBridge();
                    }
                }, "رجوع", this::showBridge, null, null);
    }

    private void loopAllowed() {
        prefs.edit().putBoolean("br_loop", true).putBoolean("br_ok", false).putBoolean("br_paired", false).apply();
        testBridge(true);
    }

    /** pairing: the system's window may appear; then a second, silent connection proves that the permission is lasting. */
    private void testBridge(final boolean pairing) {
        toast(pairing ? "جارٍ الاتصال… وافق على النافذة إن ظهرت" : "جارٍ الفحص…");
        AdbBridge.mayAsk = pairing;
        AdbShell.run(this, "echo connected", (ok, out) -> {
            AdbBridge.mayAsk = false;
            if (ok && pairing) testBridge(false);
            else if (ok && AdbShell.selfBlocked(this)) {
                showInfo("✓ الجسر يعمل", "صار التطبيق يستطيع تنفيذ أوامر ADB على هذا الجهاز.", null, "حسناً", this::showBridge,
                        null, null, null, null);
                if (prefs.getBoolean("home_watch", true) && !HomeWatch.enabled(this)) enableHomeWatch(false);
            } else if (ok) {
                showInfo("✓ لا حاجة للجسر", "ADB الذاتي يعمل على هذا الجهاز مباشرة.", null, "حسناً", this::showBridge,
                        null, null, null, null);
            } else {
                String err = prefs.getString("br_err", "");
                showInfo("✗ لم ينجح الاتصال", err.isEmpty() ? "تأكد أن «تصحيح ADB» مفعّل في خيارات المطوّر.\n\n" + out : err,
                        null, "حسناً", this::showBridge, null, null, null, null);
            }
        });
    }

    private void showAdbDialog() {
        dialog("اتصال ADB الذاتي")
                .setMessage("يسمح للانشر بتنفيذ أوامر لا يستطيعها تطبيق عادي: فتح شاشات إعدادات محمية، "
                        + "وضع الجهاز في النوم (يُطفئ التلفزيون عبر HDMI-CEC)، وتثبيت التحديثات بالخلفية.\n\n"
                        + "1) فعّل «ADB debugging» من خيارات المطوّر.\n"
                        + "2) اضغط «اختبار الاتصال». أول مرة ستظهر على التلفزيون نافذة "
                        + "«Allow USB debugging?» ← اختر «Always allow».")
                .setPositiveButton("اختبار الاتصال", (d, w) -> {
                    toast("جارٍ الاتصال… وافق على النافذة إن ظهرت");
                    AdbShell.run(MainActivity.this, "echo connected", new AdbShell.Callback() {
                        @Override public void done(boolean ok, String output) {
                            dialog(ok ? "✓ الاتصال يعمل" : "✗ فشل الاتصال")
                                    .setMessage(ok ? output : output + (AdbShell.blocked(MainActivity.this)
                                            ? "\n\nجهازك يُغلق اتصال ADB الذاتي فور فتحه (غالباً حجب من نظام Fire OS). "
                                            + "الحل: «جسر ADB» في نفس القائمة. "
                                            + "هذا لا يمنع التحديثات: تُثبَّت عبر مثبّت أندرويد."
                                            : "\n\nتأكد من تفعيل ADB debugging ثم أعد المحاولة."))
                                    .setPositiveButton("حسناً", null).show();
                        }
                    });
                }).setNeutralButton("مفتاح جديد", (d, w) -> {
                    AdbShell.resetKey(MainActivity.this);
                    toast("تم إنشاء مفتاح جديد — اضغط «اختبار الاتصال» ووافق على نافذة التلفزيون");
                }).setNegativeButton("إغلاق", null).show();
    }

    /** How busy the whole device is (1, 5 and 15 minutes; newer Android versions do not tell) and whether the bridge is on. */
    private void logLoad() {
        String load = procLine("/proc/loadavg", "");
        if (load == null) return;
        android.os.Debug.MemoryInfo own = new android.os.Debug.MemoryInfo();
        android.os.Debug.getMemoryInfo(own);
        AppLog.info("LOAD", load + " | memory free " + procMb("MemAvailable:") + " MB, swap free " + procMb("SwapFree:")
                + " MB, this app " + own.getTotalPss() / 1024 + " MB | " + procLine("/proc/stat", "processes ")
                + " | up " + android.os.SystemClock.elapsedRealtime() / 60_000L + " min | bridge "
                + (AdbBridge.on(this) ? "on" : "off"));
    }

    /** The first line of a /proc file that starts with this, null when there is none or Android keeps it to itself. */
    private static String procLine(String file, String start) {
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(file))) {
            for (String l; (l = r.readLine()) != null; ) if (l.startsWith(start)) return l;
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String procMb(String key) {
        String l = procLine("/proc/meminfo", key);
        try {
            return String.valueOf(Long.parseLong(l.replaceAll("\\D", "")) / 1024);
        } catch (Exception e) {
            return "?";
        }
    }

    private final Runnable logCloudTick = new Runnable() {
        @Override public void run() {
            logLoad();
            LogCloud.uploadAsync(MainActivity.this, "periodic", null);
            AdbBridge.retry(MainActivity.this);
            handler.postDelayed(this, 15 * 60_000L);
        }
    };

    /** A QR code + the address under it, for opening a page on a phone. */
    private void showQr(String title, String note, String url) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView t = text(13, false);
        t.setText(note);
        t.setGravity(Gravity.CENTER);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        box.addView(t);
        ImageView qr = qrView(url);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(dp(170), dp(170));
        qp.topMargin = dp(8);
        qp.bottomMargin = dp(8);
        box.addView(qr, qp);
        TextView u = text(13, true);
        u.setText(url);
        u.setTextDirection(View.TEXT_DIRECTION_LTR);
        u.setGravity(Gravity.CENTER);
        u.setTextIsSelectable(true);
        box.addView(u);
        dialog(title).setView(box).setPositiveButton("حسناً", (d, w) -> { }).show();
    }

    private void showLinks() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("🌐  صفحة الأخطاء أونلاين (من أي مكان، حتى لو تعطّل اللانشر)");
        a.add(() -> showQr("صفحة الأخطاء أونلاين", LogCloud.ready(prefs)
                ? "امسح الرمز بالجوال. أول مرة أدخل اسم المستودع والمفتاح (نفس مفتاح المزامنة)."
                : "⚠ تحتاج إعداد المزامنة (مستودع خاص + مفتاح) ليُرفع السجل. امسح الرمز للصفحة:", LogCloud.PAGE_URL));
        l.add("📱  لوحة التحكم عن بعد");
        a.add(() -> showQr("لوحة التحكم عن بعد", "امسح الرمز بالجوال:", PANEL_URL));
        l.add("🖥  السجل على الشبكة المحلية (نفس الواي فاي)");
        a.add(this::startLogServer);
        l.add("☁  رفع السجل أونلاين الآن");
        a.add(() -> {
            if (!LogCloud.ready(prefs)) {
                toast("أعدّ المزامنة أولاً (مستودع + مفتاح)");
                return;
            }
            toast("جارٍ الرفع…");
            LogCloud.uploadAsync(this, "manual", () -> runOnUiThread(() -> toast("السجل أونلاين: " + prefs.getString("log_cloud_last", "—"))));
        });
        l.add("📊  إحصاءات وتقارير الأخطاء مع كود الجهاز (بدون اسم أو مسجد أو مكان):  " + onOff(prefs.getBoolean("stats", true)));
        a.add(() -> {
            prefs.edit().putBoolean("stats", !prefs.getBoolean("stats", true)).apply();
            showLinks();
        });
        l.add("⚙  رفع السجل تلقائياً كل 15 دقيقة وعند الانهيار:  " + onOff(prefs.getBoolean("log_cloud", true))
                + "   (آخر رفع: " + prefs.getString("log_cloud_last", "—") + ")");
        a.add(() -> {
            prefs.edit().putBoolean("log_cloud", !prefs.getBoolean("log_cloud", true)).apply();
            showLinks();
        });
        menu("🔗 العناوين والرموز (QR)", l, a, this::backToGroup);
    }

    private void showLogDialog() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("📧  إرسال التقرير بالبريد (السجل + بنية الصفحة)");
        a.add(() -> emailReport(true));
        l.add("📋  نسخ التقرير كاملاً (سجل + بنية الصفحة)");
        a.add(() -> copyReport(true));
        l.add("📋  نسخ بنية الصفحة فقط");
        a.add(() -> copyReport(false));
        l.add("📧  إرسال السجل فقط بالبريد");
        a.add(() -> emailReport(false));
        l.add("👁  عرض آخر الأحداث");
        a.add(() -> dialog("آخر الأحداث").setMessage(AppLog.tail(60))
                .setPositiveButton("حسناً", null).show());
        l.add("🌐  مشاركة عبر الشبكة المحلية");
        a.add(this::startLogServer);
        l.add("📸  لقطة شاشة (الواجهة فقط) ومشاركتها بالجوال");
        a.add(() -> shareScreenshot(900L));
        l.add("📸  لقطة بعد 12 ثانية — تشمل القائمة المفتوحة (افتحها بعد الضغط)");
        a.add(() -> shareScreenshot(12_000L));
        l.add("🔎  فحص بنية الصفحة ومشاركته عبر الشبكة");
        a.add(this::inspectPage);
        l.add("🗑  مسح السجل");
        a.add(() -> {
            AppLog.clear();
            toast("تم المسح");
        });
        menu("سجل الأخطاء والتقارير", l, a, this::backToGroup);
    }

    /** Opens the mail composer with the report (page structure is refreshed first when asked). */
    private void emailReport(final boolean withDom) {
        if (!withDom) {
            sendMail(reportText(false));
            return;
        }
        toast("جارٍ فحص الصفحة…");
        webView.evaluateJavascript(JS_DOM, v -> {
            String r = v == null ? "" : v;
            try {
                r = new JSONArray("[" + r + "]").getString(0);
            } catch (Exception ignored) {
            }
            domDump = r;
            sendMail(reportText(true));
        });
    }

    /** Copies the report (or only the page structure) to the clipboard. */
    private void copyReport(final boolean full) {
        toast("جارٍ فحص الصفحة…");
        webView.evaluateJavascript(JS_DOM, v -> {
            String r = v == null ? "" : v;
            try {
                r = new JSONArray("[" + r + "]").getString(0);
            } catch (Exception ignored) {
            }
            domDump = r;
            String text = full ? reportText(true) : r;
            try {
                android.content.ClipboardManager cm =
                        (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Mawaqit Home", text));
                toast("تم النسخ ✓ (" + text.length() / 1000 + " ألف حرف)");
            } catch (Exception e) {
                AppLog.error("COPY", "clipboard failed", e);
                toast("تعذّر النسخ");
            }
        });
    }

    private void sendMail(String body) {
        if (body.length() > 150_000) body = body.substring(0, 60_000) + "\n…[cut]…\n"
                + body.substring(body.length() - 85_000);
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_SUBJECT, "Mawaqit Home report " + Updater.currentName(this));
            i.putExtra(Intent.EXTRA_TEXT, body);
            startActivity(Intent.createChooser(i, "إرسال التقرير").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            AppLog.error("MAIL", "no mail app", e);
            toast("لا يوجد تطبيق بريد على هذا الجهاز — استخدم المشاركة عبر الشبكة");
        }
    }

    // ---- page element control (CSS injected into the live Mawaqit page)

    private static final String[][] PG = {
            {"head", "اسم المسجد (العنوان)", ".header"},
            {"clock", "الساعة والثواني", ".currentTime"},
            {"hijri", "التاريخ الهجري", ".center-time > span"},
            {"greg", "التاريخ الميلادي", "#gregorianDate"},
            {"next", "الوقت المتبقي للصلاة القادمة", ".next-prayer-bloc"},
            {"shur", "الشروق", ".chourouk"},
            {"jum", "الجمعة", ".joumouaa"},
            {"pall", "الصلوات الخمس (الصف كله)", ".prayers"},
            {"p1", "الفجر", ".prayers > div:nth-child(1)"},
            {"p2", "الظهر", ".prayers > div:nth-child(2)"},
            {"p3", "العصر", ".prayers > div:nth-child(3)"},
            {"p4", "المغرب", ".prayers > div:nth-child(4)"},
            {"p5", "العشاء", ".prayers > div:nth-child(5)"},
            {"logo", "الشعار والإصدار", ".logo, .version"},
    };

    private String pgSummary(String k) {
        if (prefs.getBoolean("pg_" + k + "_h", false)) return "مخفي";
        int x = prefs.getInt("pg_" + k + "_x", 0), y = prefs.getInt("pg_" + k + "_y", 0),
                z = prefs.getInt("pg_" + k + "_s", 100);
        return x == 0 && y == 0 && z == 100 ? "افتراضي" : "↔" + x + "  ↕" + y + "  🔍" + z + "%";
    }

    private void applyPageCss() {
        StringBuilder css = new StringBuilder();
        css.append("html,body,body *{font-variant-numeric:tabular-nums!important;font-feature-settings:'tnum' 1!important}");
        final int sec = Math.max(30, Math.min(100, prefs.getInt("pg_sec", 100)));
        int pf = prefs.getInt("font", 0);
        if (pf > 0 && pf < FONT_FILES.length) {
            css.append("@font-face{font-family:'MHF';font-weight:400;src:url('/__mhfont/")
                    .append(FONT_FILES[pf][0]).append(".ttf')}")
                    .append("@font-face{font-family:'MHF';font-weight:700;src:url('/__mhfont/")
                    .append(FONT_FILES[pf][1]).append(".ttf')}")
                    .append("html,body,body *{font-family:'MHF',sans-serif!important}");
        }
        for (String[] e : PG) {
            String k = e[0];
            int x = prefs.getInt("pg_" + k + "_x", 0), y = prefs.getInt("pg_" + k + "_y", 0),
                    z = prefs.getInt("pg_" + k + "_s", 100);
            boolean h = prefs.getBoolean("pg_" + k + "_h", false);
            if (!h && ((x == 0 && y == 0 && z == 100) || portrait())) continue;   // moved for the wide page only
            css.append(e[2]).append("{");
            if (h) css.append("visibility:hidden!important;");
            else css.append("transform:translate(").append(x).append("vw,").append(y)
                    .append("vh) scale(").append(z / 100f).append(")!important;");
            css.append("}");
        }
        if (portrait()) {
            PortraitLayout g = portraitGeom();
            poSig = g.signature();
            css.append(g.css(sec));
        } else {
            if (!isTvDevice(this)) css.append(PortraitLayout.SLIDES);
            if (wideGrid()) {
                WideLayout g = wideGeom();
                poSig = g.signature();
                css.append(g.css(sec));
            }
        }
        if (ram != null) css.append(ram.css(portrait()));
        final boolean ownClock = pf > 0 || sec < 100;                   // our own copy of the clock's digits
        if (ownClock) css.append(".currentTime>div:not(#mh-ck){display:none!important}");
        if (sec < 100) css.append(".currentTime>div:nth-child(2):not(#mh-ck){font-size:").append(sec / 100f)
                .append("em!important}#mh-ck>span:last-child{opacity:.85}");
        // no mosque chosen: the page behind is only a sample, nothing of that mosque may be read as the user's own
        if (!WakeScheduler.mosqueChosen(prefs))
            css.append(".header h1,.prayers .time,.prayers .wait,.content .custom-time,.next-prayer-bloc{visibility:hidden!important}")
                    .append(".prayers>.prayer-highlighted{background:rgba(0,0,0,.45)!important;box-shadow:none!important}")
                    .append(".adhan-flash,.alarm-flash,.main-iqama-countdown,.iqama,.adhan,.douaa-between-adhan-iqama,")
                    .append(".jumua-dhikr-reminder,.adhkar-after-prayer,.message-slider{display:none!important}");
        final boolean natOn = nativeVideoWanted();
        final boolean vidOn = bgVideo() && bgVSrc() != 0 && !prefs.getString("bg_vurl", "").isEmpty() && !natOn;
        final boolean imgOn = !bgVideo() && bgSources() != 0 && bgFile().exists();
        if (vidOn || imgOn) css.append("html{background:#000!important}body{background:none!important}");
        if (natOn) css.append("html,body{background:transparent!important}");
        applyNativeVideo();
        applySaverClear();
        String js = "(function(){window.__mhvid=" + JSONObject.quote(vidOn ? prefs.getString("bg_vurl", "") : "")
                + ";window.__mhdim=" + (Math.max(0, Math.min(85, prefs.getInt("bg_dim", 35))) / 100f)
                + ";window.__mhimg=" + JSONObject.quote(imgOn ? "/__mhbg/bg_" + prefs.getInt("bg_slot", 0)
                        + ".jpg?v=" + prefs.getLong("bg_last", 0) : "")
                + ";window.__mhfade=" + Math.max(0, Math.min(10, prefs.getInt("bg_fade", 2)))
                + ";window.__mhvw=" + (sizeW > sizeH ? Math.max(0, Math.min(1920, prefs.getInt("page_vw", 960))) : portrait() ? -1 : 0)
                + ";function vp(){var w=window.__mhvw;if(!w)return;if(w<0)w='device-width';var m=document.querySelector('meta[name=viewport]');"
                + "if(!m){m=document.createElement('meta');m.setAttribute('name','viewport');"
                + "(document.head||document.documentElement).appendChild(m);}"
                + "var c='width='+w;if(m.getAttribute('content')!==c)m.setAttribute('content',c);}"
                + ";function dim(){var any=window.__mhvid||window.__mhimg||window.__mhnat,d=document.getElementById('mh-dim');"
                + "if(!any){if(d)d.remove();return;}"
                + "if(!d){d=document.createElement('div');d.id='mh-dim';d.style.cssText='position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:-1;pointer-events:none';document.body.appendChild(d);}"
                + "d.style.background='rgba(0,0,0,'+window.__mhdim+')';}"
                + "function img(){var u=window.__mhimg||'';"
                + "if(!u){for(var q=0;q<2;q++){var o=document.getElementById('mh-i'+q);if(o)o.remove();}window.__mhcur='';window.__mhpend='';return;}"
                + "for(var k=0;k<2;k++){if(!document.getElementById('mh-i'+k)){var L=document.createElement('div');L.id='mh-i'+k;"
                + "L.style.cssText='position:fixed;left:0;top:0;width:100vw;height:100vh;background-size:cover;background-position:center;background-repeat:no-repeat;opacity:0;z-index:-4';document.body.appendChild(L);}}"
                + "if(window.__mhcur===u||window.__mhpend===u)return;window.__mhpend=u;"
                + "var im=new Image();im.onload=function(){var nx=window.__mhai===0?1:0,N=document.getElementById('mh-i'+nx),O=document.getElementById('mh-i'+(nx===0?1:0));"
                + "if(!N)return;N.style.transition='none';N.style.opacity=0;N.style.zIndex=-3;N.style.backgroundImage=\"url('\"+u+\"')\";"
                + "void N.offsetWidth;N.style.transition='opacity '+window.__mhfade+'s ease-in-out';N.style.opacity=1;"
                + "window.__mhai=nx;window.__mhcur=u;"
                + "setTimeout(function(){if(O){O.style.transition='none';O.style.opacity=0;O.style.zIndex=-4;}},window.__mhfade*1000+100);};"
                + "im.onerror=function(){window.__mhpend='';};im.src=u;}"
                + ";window.__mhnat=" + (natOn ? "1" : "0")
                + ";window.__mhvm=" + prefs.getInt("bg_vmode", 2)
                + ";function vid(){var u=window.__mhvid||'',v=document.getElementById('mh-vid'),cv=document.getElementById('mh-cv');"
                + "if(!u){if(v)v.remove();if(cv)cv.remove();if(window.__mhcvt){clearInterval(window.__mhcvt);window.__mhcvt=0;}return;}"
                + "if(!document.getElementById('mh-ref')){var mt=document.createElement('meta');mt.id='mh-ref';mt.name='referrer';mt.content='no-referrer';document.head.appendChild(mt);}"
                + "if(!v){v=document.createElement('video');v.id='mh-vid';v.addEventListener('error',function(){console.log('MHVID error code='+(v.error?v.error.code:'?')+' '+v.getAttribute('data-u'));});"
                + "v.addEventListener('playing',function(){if(!window.__mhlogp){window.__mhlogp=1;console.log('MHVID playing '+v.videoWidth+'x'+v.videoHeight);}});"
                + "v.addEventListener('stalled',function(){console.log('MHVID stalled rs='+v.readyState);});"
                + "v.muted=true;v.defaultMuted=true;v.autoplay=true;v.loop=true;v.setAttribute('playsinline','');"
                + "document.body.appendChild(v);}"
                + "v.style.cssText='position:fixed;left:0;top:0;width:100vw;height:100vh;object-fit:cover;background:#000;transform:translateZ(0);z-index:'+(window.__mhvm===1?-6:-2);"
                + "if(window.__mhvm===1){if(!cv){cv=document.createElement('canvas');cv.id='mh-cv';cv.width=960;cv.height=540;"
                + "cv.style.cssText='position:fixed;left:0;top:0;width:100vw;height:100vh;z-index:-2;background:#000';document.body.appendChild(cv);}"
                + "if(!window.__mhcvt){window.__mhcvt=setInterval(function(){var vv=document.getElementById('mh-vid'),c=document.getElementById('mh-cv');"
                + "if(!vv||!c||vv.readyState<2||!vv.videoWidth)return;var x=c.getContext('2d'),sc=Math.max(c.width/vv.videoWidth,c.height/vv.videoHeight),"
                + "w=vv.videoWidth*sc,h=vv.videoHeight*sc;x.drawImage(vv,(c.width-w)/2,(c.height-h)/2,w,h);"
                + "if(!window.__mhlum){window.__mhlum=1;setTimeout(function(){try{var d=x.getImageData(0,0,c.width,c.height).data,t=0,n=0;"
                + "for(var i=0;i<d.length;i+=4096){t+=d[i]+d[i+1]+d[i+2];n+=3;}console.log('MHVID canvas avg-brightness='+Math.round(t/n));}catch(e){console.log('MHVID canvas unreadable '+e);}},3000);}},45);}}"
                + "else{if(cv)cv.remove();if(window.__mhcvt){clearInterval(window.__mhcvt);window.__mhcvt=0;}}"
                + "if(v.getAttribute('data-u')!==u){window.__mhlogp=0;window.__mhlum=0;v.setAttribute('data-u',u);v.src=u;console.log('MHVID load '+u+' mode='+window.__mhvm);var pp;try{pp=v.play();if(pp&&pp.catch)pp.catch(function(e){console.log('MHVID play-rejected '+e);});}catch(e){}"
                + "setTimeout(function(){if(v.readyState<3)console.log('MHVID slow rs='+v.readyState+' ns='+v.networkState+' paused='+v.paused);},12000);}"
                + "else if(v.paused){try{v.play();}catch(e){}}}"
                + "window.__mhcss=" + JSONObject.quote(css.toString()) + ";window.__mhfont="
                + ownClock + ";"
                + "function gw(cs,ch){var t=document.createElement('span');"
                + "t.style.cssText='position:absolute;visibility:hidden;white-space:pre;font-family:'+cs.fontFamily"
                + "+';font-size:'+cs.fontSize+';font-weight:'+cs.fontWeight;t.textContent=ch;document.body.appendChild(t);"
                + "var w=t.getBoundingClientRect().width;document.body.removeChild(t);return w;}"
                + "function dw(cs){var m=0;for(var d=0;d<10;d++)m=Math.max(m,gw(cs,''+d));return m;}"
                + "function cp(g,cs){g.style.cssText='display:inline-block;white-space:pre;direction:ltr;font-family:'+cs.fontFamily"
                + "+';font-size:'+cs.fontSize+';font-weight:'+cs.fontWeight+';color:'+cs.color+';text-shadow:'+cs.textShadow"
                + "+';line-height:'+cs.lineHeight+';letter-spacing:'+cs.letterSpacing;}"
                + "function fill(g,tx,w){if(g.__t===tx&&g.__w===w)return;g.__t=tx;g.__w=w;g.textContent='';"
                + "for(var i=0;i<tx.length;i++){var c=tx.charAt(i),s=document.createElement('span');s.textContent=c;"
                + "if(c>='0'&&c<='9')s.style.cssText='display:inline-block;text-align:center;width:'+w+'px';g.appendChild(s);}}"
                + "function fix(){var ct=document.querySelector('.currentTime');if(!ct)return;"
                + "var o=document.getElementById('mh-ck');"
                + "if(!window.__mhfont){if(o){o.remove();ct.removeAttribute('data-mh');}return;}"
                + "if(document.fonts&&document.fonts.status==='loading')return;"
                + "var kids=[];for(var i=0;i<ct.children.length;i++)if(ct.children[i].id!=='mh-ck')kids.push(ct.children[i]);"
                + "if(kids.length<2)return;var a=kids[0],b=kids[1],ca=getComputedStyle(a),cb=getComputedStyle(b);"
                + "var k=ca.fontFamily+ca.fontSize+cb.fontSize+(document.fonts?document.fonts.size:0);"
                + "if(window.__mhk!==k){window.__mhwa=dw(ca);window.__mhwb=dw(cb);window.__mhk=k;}"
                + "if(!o){o=document.createElement('div');o.id='mh-ck';"
                + "o.style.cssText='display:inline-flex;align-items:baseline;white-space:nowrap';"
                + "o.appendChild(document.createElement('span'));o.appendChild(document.createElement('span'));ct.appendChild(o);}"
                + "if(o.__k!==k){o.style.direction=getComputedStyle(ct).direction;cp(o.children[0],ca);cp(o.children[1],cb);o.__k=k;}"
                + "fill(o.children[0],a.textContent,window.__mhwa);fill(o.children[1],b.textContent,window.__mhwb);"
                + "ct.setAttribute('data-mh','1');}"
                + "function ap(){var s=document.getElementById('mh-style');"
                + "if(!s){s=document.createElement('style');s.id='mh-style';(document.head||document.body).appendChild(s);}"
                + "if(s.textContent!==window.__mhcss)s.textContent=window.__mhcss;vp();fix();vid();img();dim();}"
                + "ap();if(!window.__mhiv)window.__mhiv=setInterval(ap,3000);"
                + "if(!window.__mhiv2)window.__mhiv2=setInterval(fix,500);"
                + "if(!window.__mhmo&&window.MutationObserver){window.__mhmo=new MutationObserver(function(){"
                + "if(window.__mhbusy)return;window.__mhbusy=1;try{fix();}catch(x){}window.__mhmo.takeRecords();window.__mhbusy=0;});"
                + "window.__mhmo.observe(document.body,{childList:true,subtree:true,characterData:true});}})()";
        webView.evaluateJavascript(js, null);
    }

    private void showPageElements() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        if (portrait()) {
            l.add("ℹ  التحريك والتكبير للشكل العرضي فقط. الإخفاء يعمل بالشكلين.");
            a.add(this::showPageElements);
        }
        for (final String[] e : PG) {
            l.add(e[1] + ":  " + pgSummary(e[0]));
            a.add(() -> showPageElement(e));
        }
        l.add("↩  إعادة كل العناصر لمكانها الأصلي");
        a.add(() -> {
            SharedPreferences.Editor ed = prefs.edit();
            for (String[] e : PG) {
                ed.remove("pg_" + e[0] + "_x").remove("pg_" + e[0] + "_y")
                        .remove("pg_" + e[0] + "_s").remove("pg_" + e[0] + "_h");
            }
            ed.apply();
            applyPageCss();
            showPageElements();
        });
        menu("تحريك عناصر صفحة المواقيت", l, a, this::backToGroup);
    }

    private void showPageElement(final String[] e) {
        final String k = e[0];
        final Runnable back = () -> showPageElement(e);
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("↔  إزاحة أفقية:  " + prefs.getInt("pg_" + k + "_x", 0) + "  (سالب = يسار)");
        a.add(() -> numberDialog(e[1] + " — إزاحة أفقية (% من عرض الصفحة)", "pg_" + k + "_x", 0, -100, 100,
                "", null, this::applyPageCss, back, back));
        l.add("↕  إزاحة رأسية:  " + prefs.getInt("pg_" + k + "_y", 0) + "  (سالب = أعلى)");
        a.add(() -> numberDialog(e[1] + " — إزاحة رأسية (% من ارتفاع الصفحة)", "pg_" + k + "_y", 0, -100, 100,
                "", null, this::applyPageCss, back, back));
        l.add("🔍  الحجم:  " + prefs.getInt("pg_" + k + "_s", 100) + "%");
        a.add(() -> numberDialog(e[1] + " — الحجم", "pg_" + k + "_s", 100, 20, 300, "%", null,
                this::applyPageCss, back, back));
        l.add("👁  الإخفاء:  " + (prefs.getBoolean("pg_" + k + "_h", false) ? "مخفي" : "ظاهر"));
        a.add(() -> {
            prefs.edit().putBoolean("pg_" + k + "_h", !prefs.getBoolean("pg_" + k + "_h", false)).apply();
            applyPageCss();
            showPageElement(e);
        });
        l.add("↩  إعادة هذا العنصر لمكانه");
        a.add(() -> {
            prefs.edit().remove("pg_" + k + "_x").remove("pg_" + k + "_y").remove("pg_" + k + "_s")
                    .remove("pg_" + k + "_h").apply();
            applyPageCss();
            showPageElement(e);
        });
        menu(e[1], l, a, this::showPageElements);
    }

    private String domDump = "";

    private static final String JS_DOM = "(function(){var o=[],n=0;"
            + "function vis(e){var r=e.getBoundingClientRect();return r.width>0&&r.height>0;}"
            + "var all=document.body.getElementsByTagName('*');"
            + "for(var i=0;i<all.length&&n<900;i++){var e=all[i];if(!vis(e))continue;"
            + "var t='';for(var c=e.firstChild;c;c=c.nextSibling){if(c.nodeType==3)t+=c.nodeValue;}"
            + "t=t.replace(/\\s+/g,' ').trim();"
            + "var leaf=t.length>0||e.tagName=='IMG'||e.tagName=='CANVAS'||e.tagName=='SVG';"
            + "var r=e.getBoundingClientRect();var cs=getComputedStyle(e);"
            + "var big=(r.width>innerWidth*0.15&&r.height>innerHeight*0.1)&&e.children.length>0;"
            + "if(!leaf&&!big)continue;n++;"
            + "var d=0,p=e;while(p&&p!==document.body){d++;p=p.parentElement;}"
            + "o.push(d+'|'+e.tagName.toLowerCase()+(e.id?'#'+e.id:'')"
            + "+(e.className&&e.className.baseVal===undefined?'.'+String(e.className).trim().split(/\\s+/).join('.'):'')"
            + "+' ['+Math.round(r.left)+','+Math.round(r.top)+' '+Math.round(r.width)+'x'+Math.round(r.height)+']'"
            + "+' pos='+cs.position+' disp='+cs.display+' fs='+cs.fontSize+(t?' \"'+t.substring(0,40)+'\"':''));}"
            + "var bg=[];['html','body','.main','.sub-main','.top-content','.prayers'].forEach(function(q){"
            + "var e=document.querySelector(q);if(!e)return;var c=getComputedStyle(e);"
            + "bg.push(q+' bg='+String(c.backgroundImage).substring(0,160)+' col='+c.backgroundColor+' size='+c.backgroundSize);});"
            + "var all2=document.querySelectorAll('*');for(var j=0;j<all2.length&&bg.length<60;j++){var e2=all2[j],c2=getComputedStyle(e2);"
            + "if(c2.backgroundImage&&c2.backgroundImage!=='none'){bg.push('* '+e2.tagName.toLowerCase()+(e2.id?'#'+e2.id:'')+(e2.className&&e2.className.baseVal===undefined?'.'+String(e2.className).trim().split(/\\s+/).join('.'):'')+' bg='+String(c2.backgroundImage).substring(0,160));}}"
            + "o.push('BACKGROUNDS\\n'+bg.join('\\n'));"
            + "var im=[];Array.prototype.forEach.call(document.images,function(g){if(im.length<40)im.push(g.src+' '+g.naturalWidth+'x'+g.naturalHeight);});"
            + "o.push('IMAGES\\n'+im.join('\\n'));"
            + "var fo=[];try{document.fonts.forEach(function(f){fo.push(f.family+' '+f.weight+' '+f.status);});}catch(x){}"
            + "o.push('FONTS\\n'+fo.join('\\n'));"
            + "var ss=[];Array.prototype.forEach.call(document.styleSheets,function(x){ss.push(x.href||'inline');});"
            + "o.push('STYLESHEETS\\n'+ss.join('\\n'));"
            + "var sc=[];Array.prototype.forEach.call(document.scripts,function(x){if(x.src)sc.push(x.src);});"
            + "o.push('SCRIPTS\\n'+sc.join('\\n'));"
            + "var ls=[];try{for(var q=0;q<localStorage.length&&q<40;q++)ls.push(localStorage.key(q));}catch(x){}"
            + "o.push('LOCALSTORAGE KEYS\\n'+ls.join(', '));"
            + "try{o.push('confData keys\\n'+Object.keys(window.confData||{}).join(', '));}catch(x){}"
            + "return 'viewport '+innerWidth+'x'+innerHeight+' body.class='+document.body.className"
            + "+' iframes='+document.getElementsByTagName('iframe').length+'\\n'+o.join('\\n');})()";

    /** Dumps the live page's element tree (ids, classes, boxes) so it can be shared and analysed. */
    private void inspectPage() {
        toast("جارٍ فحص الصفحة…");
        webView.evaluateJavascript(JS_DOM, v -> {
            String r = v == null ? "" : v;
            try {
                r = new JSONArray("[" + r + "]").getString(0);
            } catch (Exception ignored) {
            }
            domDump = r;
            AppLog.info("DOM", "dumped " + r.length() + " chars");
            if (r.length() < 20) {
                toast("لم أحصل على بنية الصفحة (هل الصفحة محمّلة؟)");
            } else {
                startLogServer();
            }
        });
    }

    private String localIp() {
        try {
            Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            while (nis != null && nis.hasMoreElements()) {
                Enumeration<InetAddress> as = nis.nextElement().getInetAddresses();
                while (as.hasMoreElements()) {
                    InetAddress a = as.nextElement();
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) return a.getHostAddress();
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private String reportText() { return reportText(true); }

    private String reportText(boolean withDom) {
        return "Mawaqit Home " + Updater.currentName(this) + " (" + Updater.currentCode(this) + ")\n"
                + "Android " + android.os.Build.VERSION.RELEASE + " (API " + android.os.Build.VERSION.SDK_INT
                + ")  " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + "\n"
                + "Screen " + sizeW + "x" + sizeH + "  density " + getResources().getDisplayMetrics().density + "\n\n"
                + statusText() + (withDom ? "\n\n==== PAGE DOM ====\n" + domDump : "") + "\n\n==== LOG ====\n" + AppLog.all();
    }

    /** Serves the full log on the local network for 10 minutes, behind a random link. */
    private void startLogServer() {
        final String ip = localIp();
        if (ip == null) {
            toast("لا يوجد اتصال شبكة محلي");
            return;
        }
        stopLogServer();
        final String token = Long.toString(Math.abs(new java.security.SecureRandom().nextLong()), 36)
                .substring(0, 6);
        try {
            final ServerSocket ss = new ServerSocket(8765);
            logSrv = ss;
            new Thread(() -> {
                while (!ss.isClosed()) {
                    try {
                        Socket c = ss.accept();
                        try {
                            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()));
                            String line = r.readLine();
                            boolean ok = line != null && line.startsWith("GET /" + token);
                            boolean raw = ok && line.startsWith("GET /" + token + "/raw");
                            String rep = ok ? reportText() : "not found";
                            String page = raw || !ok ? rep : "<!doctype html><html dir=rtl><meta charset=utf-8>"
                                    + "<meta name=viewport content='width=device-width,initial-scale=1'>"
                                    + "<body style='font-family:sans-serif;margin:8px'>"
                                    + "<button id=b style='font-size:20px;padding:10px 18px' onclick='c()'>📋 نسخ التقرير كاملاً</button> "
                                    + "<a href='/" + token + "/raw'>نص خام</a>"
                                    + "<textarea id=t readonly style='width:100%;height:82vh;direction:ltr;margin-top:8px'>"
                                    + rep.replace("&", "&amp;").replace("<", "&lt;") + "</textarea>"
                                    + "<script>function c(){var t=document.getElementById('t');t.focus();t.select();"
                                    + "var ok=false;try{ok=document.execCommand('copy');}catch(e){}"
                                    + "if(!ok&&navigator.clipboard){navigator.clipboard.writeText(t.value);ok=true;}"
                                    + "document.getElementById('b').textContent=ok?'✓ تم النسخ':'حدّد النص وانسخه يدوياً';}</script>";
                            byte[] body = page.getBytes("UTF-8");
                            OutputStream o = c.getOutputStream();
                            o.write(("HTTP/1.1 " + (ok ? "200 OK" : "404 Not Found")
                                    + "\r\nContent-Type: " + (raw || !ok ? "text/plain" : "text/html") + "; charset=utf-8\r\nContent-Length: "
                                    + body.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                            o.write(body);
                            o.flush();
                        } finally {
                            c.close();
                        }
                    } catch (Exception e) {
                        if (ss.isClosed()) break;
                    }
                }
            }, "logsrv").start();
            handler.postDelayed(this::stopLogServer, 10L * 60 * 1000);
            AppLog.info("LOGSRV", "started on " + ip + ":8765");
            showQr("مشاركة السجل", "امسح الرمز أو افتح الرابط من الجوال/الكمبيوتر على نفس الواي فاي. ينتهي بعد 10 دقائق.",
                    "http://" + ip + ":8765/" + token);
        } catch (Exception e) {
            AppLog.error("LOGSRV", "start failed", e);
            toast("تعذّر تشغيل المشاركة");
        }
    }

    // ---- add own picture / video links from a phone (QR code -> small page on the local network)

    private ServerSocket linkSrv;

    private void stopLinkServer() {
        try {
            if (linkSrv != null) linkSrv.close();
        } catch (Exception ignored) {
        }
        linkSrv = null;
    }

    private static String urlDecode(String v) {
        try {
            return java.net.URLDecoder.decode(v, "UTF-8");
        } catch (Exception e) {
            return v;
        }
    }

    private static String esc(String v) {
        return v.replace("&", "&amp;").replace("<", "&lt;");
    }

    private void showLinkInput() {
        final String ip = localIp();
        if (ip == null) {
            toast("لا يوجد اتصال شبكة محلي — أدخل الروابط يدوياً");
            promptText("روابط صور (https) مفصولة بمسافة", "https://…/image.jpg", prefs.getString("bg_links", ""),
                    v -> {
                        prefs.edit().putString("bg_links", v).apply();
                        showBgSettings();
                    });
            return;
        }
        stopLinkServer();
        final String token = Long.toString(Math.abs(new java.security.SecureRandom().nextLong()), 36).substring(0, 6);
        final String addr = "http://" + ip + ":8766/" + token;
        try {
            final ServerSocket ss = new ServerSocket(8766);
            linkSrv = ss;
            new Thread(() -> {
                while (!ss.isClosed()) {
                    try {
                        Socket c = ss.accept();
                        try {
                            c.setSoTimeout(8000);
                            InputStream in = c.getInputStream();
                            ByteArrayOutputStream hd = new ByteArrayOutputStream();
                            int b, state = 0;
                            while (hd.size() < 16384 && (b = in.read()) >= 0) {      // headers end at \r\n\r\n
                                hd.write(b);
                                state = (b == '\r' && (state == 0 || state == 2)) ? state + 1
                                        : (b == '\n' && (state == 1 || state == 3)) ? state + 1 : 0;
                                if (state == 4) break;
                            }
                            String head = hd.toString("UTF-8");
                            String first = head.split("\r\n")[0];
                            boolean ok = first.contains("/" + token);
                            String page;
                            if (ok && first.startsWith("POST")) {
                                int len = 0;
                                for (String h : head.split("\r\n"))
                                    if (h.toLowerCase().startsWith("content-length:"))
                                        len = Integer.parseInt(h.substring(15).trim());
                                byte[] body = new byte[Math.min(len, 200_000)];
                                int got = 0;
                                while (got < body.length) {
                                    int n = in.read(body, got, body.length - got);
                                    if (n < 0) break;
                                    got += n;
                                }
                                String imgs = "", vids = "";
                                for (String kv : new String(body, 0, got, "UTF-8").split("&")) {
                                    int eq = kv.indexOf('=');
                                    if (eq < 0) continue;
                                    if (kv.startsWith("i=")) imgs = urlDecode(kv.substring(eq + 1));
                                    if (kv.startsWith("v=")) vids = urlDecode(kv.substring(eq + 1));
                                }
                                final String fi = TextUtils.join(" ", Backgrounds.links(imgs));
                                final String fv = TextUtils.join(" ", Backgrounds.links(vids));
                                runOnUiThread(() -> {
                                    SharedPreferences.Editor ed = prefs.edit().putString("bg_links", fi)
                                            .putString("bg_vlinks", fv);
                                    if (!fi.isEmpty()) ed.putInt("bg_src", prefs.getInt("bg_src", 0) | Backgrounds.OWN);
                                    if (!fv.isEmpty()) ed.putInt("bg_vsrc", prefs.getInt("bg_vsrc", 0) | Backgrounds.V_OWN);
                                    ed.apply();
                                    toast("وصلت الروابط من الجوال ✓");
                                    if (bgEnabled()) bgFetch(false);
                                });
                                page = "<h2>✓ تم الحفظ (" + Backgrounds.links(imgs).size() + " صورة، "
                                        + Backgrounds.links(vids).size() + " فيديو)</h2>";
                            } else if (ok) {
                                page = "<h2>روابط الخلفية الخاصة</h2><form method=post action='/" + token + "'>"
                                        + "<p>روابط الصور (رابط مباشر https، سطر لكل رابط):</p>"
                                        + "<textarea name=i rows=6 style='width:100%;direction:ltr'>"
                                        + esc(prefs.getString("bg_links", "").replace(" ", "\n")) + "</textarea>"
                                        + "<p>روابط الفيديو (mp4 / webm):</p>"
                                        + "<textarea name=v rows=6 style='width:100%;direction:ltr'>"
                                        + esc(prefs.getString("bg_vlinks", "").replace(" ", "\n")) + "</textarea>"
                                        + "<p><button style='font-size:22px;padding:12px 28px'>💾 حفظ</button></p></form>";
                            } else {
                                page = "not found";
                            }
                            byte[] out = ("<!doctype html><html dir=rtl><meta charset=utf-8>"
                                    + "<meta name=viewport content='width=device-width,initial-scale=1'>"
                                    + "<body style='font-family:sans-serif;margin:14px'>" + page).getBytes("UTF-8");
                            OutputStream o = c.getOutputStream();
                            o.write(("HTTP/1.1 " + (ok ? "200 OK" : "404 Not Found")
                                    + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + out.length
                                    + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                            o.write(out);
                            o.flush();
                        } finally {
                            c.close();
                        }
                    } catch (Exception e) {
                        if (ss.isClosed()) break;
                    }
                }
            }, "linksrv").start();
            handler.postDelayed(this::stopLinkServer, 15L * 60 * 1000);
        } catch (Exception e) {
            AppLog.error("LINKSRV", "start failed", e);
            toast("تعذّر تشغيل خادم الروابط");
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView qr = new ImageView(this);
        try {
            com.google.zxing.common.BitMatrix m = new com.google.zxing.qrcode.QRCodeWriter().encode(addr,
                    com.google.zxing.BarcodeFormat.QR_CODE, 400, 400);
            Bitmap bm = Bitmap.createBitmap(400, 400, Bitmap.Config.RGB_565);
            for (int x = 0; x < 400; x++)
                for (int y = 0; y < 400; y++) bm.setPixel(x, y, m.get(x, y) ? Color.BLACK : Color.WHITE);
            qr.setImageBitmap(bm);
        } catch (Exception e) {
            AppLog.error("LINKSRV", "qr failed", e);
        }
        TextView t = text(13, false);
        t.setText("على الجوال (نفس الواي فاي) افتح هذا العنوان أو امسح الرمز:");
        t.setGravity(Gravity.CENTER);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        box.addView(t);
        box.addView(addressView(addr));
        box.addView(qr, new LinearLayout.LayoutParams(dp(170), dp(170)));
        TextView t2 = text(13, false);
        t2.setText("ثم الصق الروابط واضغط «حفظ» — تصل هنا فوراً.");
        t2.setGravity(Gravity.CENTER);
        t2.setTextDirection(View.TEXT_DIRECTION_RTL);
        box.addView(t2);
        ScrollView lsv = new ScrollView(this);
        lsv.addView(box);
        dialog("إضافة روابط من الجوال").setView(lsv)
                .setNegativeButton("إلغاء", (d, w) -> stopLinkServer())
                .setPositiveButton("تم", (d, w) -> {
                    stopLinkServer();
                    showBgSettings();
                })
                .setNeutralButton("إدخال يدوي", (d, w) -> {
                    stopLinkServer();
                    promptText("روابط صور (https) مفصولة بمسافة", "https://…/image.jpg",
                            prefs.getString("bg_links", ""), v -> {
                                prefs.edit().putString("bg_links", v).apply();
                                showBgSettings();
                            });
                }).show();
    }

    // ---- native video background (MediaPlayer on a TextureView behind a transparent WebView)

    private final android.view.TextureView[] vtv = new android.view.TextureView[2];
    private final android.graphics.SurfaceTexture[] vst = new android.graphics.SurfaceTexture[2];
    private final android.media.MediaPlayer[] vmp = new android.media.MediaPlayer[2];
    private int vcur = -1;
    private boolean vxf;
    private FrameLayout videoBox;
    private android.animation.ValueAnimator driftAnim;
    private String videoPlaying = "";
    private static final long VXF_MS = 1800L;

    private boolean nativeVideoWanted() {
        return bgVideo() && bgVSrc() != 0 && !prefs.getString("bg_vurl", "").isEmpty()
                && prefs.getInt("bg_vmode", 2) == 2;
    }

    private void ensureVideoView() {
        if (videoBox != null) return;
        videoBox = new FrameLayout(this);
        for (int i = 0; i < 2; i++) {
            final int idx = i;
            vtv[i] = new android.view.TextureView(this);
            vtv[i].setAlpha(0f);
            vtv[i].setSurfaceTextureListener(new android.view.TextureView.SurfaceTextureListener() {
                @Override public void onSurfaceTextureAvailable(android.graphics.SurfaceTexture st, int w, int h) {
                    vst[idx] = st;
                    applyNativeVideo();
                }

                @Override public void onSurfaceTextureSizeChanged(android.graphics.SurfaceTexture st, int w, int h) {
                }

                @Override public boolean onSurfaceTextureDestroyed(android.graphics.SurfaceTexture st) {
                    releaseSlot(idx);
                    vst[idx] = null;
                    if (vcur == idx) { vcur = -1; videoPlaying = ""; }
                    return true;
                }

                @Override public void onSurfaceTextureUpdated(android.graphics.SurfaceTexture st) {
                }
            });
            videoBox.addView(vtv[i], new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        shiftLayer.addView(videoBox, 0, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        handler.postDelayed(videoTick, 400L);
    }

    private final Runnable videoTick = new Runnable() {
        @Override public void run() {
            try {
                if (nativeVideoWanted() && vcur >= 0 && !vxf && vmp[vcur] != null && !videoPlaying.isEmpty()) {
                    android.media.MediaPlayer m = vmp[vcur];
                    int d = m.getDuration();
                    if (d >= 12000 && m.isPlaying() && m.getCurrentPosition() > d - VXF_MS - 5000) {
                        vxf = true;                       // start the same clip again underneath and cross-fade
                        loadVideo(1 - vcur, videoPlaying);
                    }
                }
            } catch (Exception ignored) {
            }
            handler.postDelayed(this, 300L);
        }
    };

    private void startDrift(boolean on) {
        if (videoBox == null) return;
        if (!on) {
            if (driftAnim != null) driftAnim.cancel();
            driftAnim = null;
            videoBox.setScaleX(1f);
            videoBox.setScaleY(1f);
            videoBox.setTranslationX(0f);
            return;
        }
        if (driftAnim != null) return;
        driftAnim = android.animation.ValueAnimator.ofFloat(0f, 1f);
        driftAnim.setDuration(50_000L);
        driftAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        driftAnim.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        driftAnim.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        driftAnim.addUpdateListener(an -> {
            float v = (Float) an.getAnimatedValue();
            videoBox.setPivotX(videoBox.getWidth() * 0.5f);
            videoBox.setPivotY(videoBox.getHeight() * 0.5f);
            videoBox.setScaleX(1.0f + 0.07f * v);
            videoBox.setScaleY(1.0f + 0.07f * v);
            videoBox.setTranslationX(-videoBox.getWidth() * 0.012f * v);
        });
        driftAnim.start();
    }

    /** Called whenever the background settings change. */
    private void applyNativeVideo() {
        boolean want = nativeVideoWanted();
        webView.setBackgroundColor(want ? Color.TRANSPARENT : Color.BLACK);
        if (!want) {
            stopNativeVideo();
            if (videoBox != null) videoBox.setVisibility(View.GONE);
            return;
        }
        ensureVideoView();
        videoBox.setVisibility(View.VISIBLE);
        startDrift(prefs.getBoolean("bg_drift", true));
        String u = prefs.getString("bg_vurl", "");
        if (u.isEmpty() || u.equals(videoPlaying)) return;
        int slot = vcur < 0 ? 0 : 1 - vcur;
        if (vst[slot] == null) return;              // surface not ready yet: its listener calls us again
        videoPlaying = u;
        vxf = true;
        loadVideo(slot, u);
    }

    private void releaseSlot(int i) {
        try {
            if (vmp[i] != null) vmp[i].release();
        } catch (Exception ignored) {
        }
        vmp[i] = null;
    }

    private void stopNativeVideo() {
        releaseSlot(0);
        releaseSlot(1);
        vcur = -1;
        vxf = false;
        videoPlaying = "";
        startDrift(false);
        handler.removeCallbacks(videoTick);
        if (videoBox != null) { vtv[0].setAlpha(0f); vtv[1].setAlpha(0f); }
    }

    private void pauseNativeVideo() {
        for (int i = 0; i < 2; i++) {
            try {
                if (vmp[i] != null && vmp[i].isPlaying()) vmp[i].pause();
            } catch (Exception ignored) {
            }
        }
    }

    private void resumeNativeVideo() {
        try {
            if (vcur >= 0 && vmp[vcur] != null && !vmp[vcur].isPlaying()) vmp[vcur].start();
        } catch (Exception ignored) {
        }
        if (videoBox != null) { handler.removeCallbacks(videoTick); handler.postDelayed(videoTick, 400L); }
    }

    private void loadVideo(final int slot, final String url) {
        if (vst[slot] == null || url.isEmpty()) { vxf = false; return; }
        releaseSlot(slot);
        try {
            final android.media.MediaPlayer mp = new android.media.MediaPlayer();
            vmp[slot] = mp;
            File cached = vCacheFile(url);
            if (url.startsWith("http") && cached.length() > 100_000L) {
                mp.setDataSource(cached.getAbsolutePath());               // played from the device: no re-download
                cached.setLastModified(System.currentTimeMillis());
            } else {
                mp.setDataSource(url);
                if (url.startsWith("http")) vCacheFetch(url);            // saved once, full quality, for next time
            }
            mp.setSurface(new android.view.Surface(vst[slot]));
            mp.setLooping(false);
            mp.setVolume(prefs.getInt("bg_vol", 0) / 100f, prefs.getInt("bg_vol", 0) / 100f);
            final boolean[] shown = {false};
            final Runnable reveal = () -> {
                if (shown[0] || vmp[slot] != mp) return;
                shown[0] = true;
                final int old = vcur;
                vcur = slot;
                vxf = false;
                videoErrors = 0;
                long ms = old < 0 ? 900L : VXF_MS;
                vtv[slot].animate().alpha(1f).setDuration(ms).start();
                if (old >= 0 && old != slot) {
                    vtv[old].animate().alpha(0f).setDuration(ms).withEndAction(() -> {
                        if (vcur != old) releaseSlot(old);
                    }).start();
                }
            };
            mp.setOnPreparedListener(m -> {
                try {
                    if (vmp[slot] != m) return;
                    fitVideo(slot, m.getVideoWidth(), m.getVideoHeight());
                    if (m.getDuration() > 0 && m.getDuration() < 12000) m.setLooping(true);   // too short to cross-fade
                    m.start();
                    AppLog.info("VIDEO", "native playing slot " + slot + " " + m.getVideoWidth() + "x"
                            + m.getVideoHeight() + " dur=" + m.getDuration());
                    handler.postDelayed(reveal, 1500L);
                } catch (Exception e) {
                    AppLog.error("VIDEO", "native start failed", e);
                }
            });
            mp.setOnInfoListener((m, what, extra) -> {
                if (what == android.media.MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) reveal.run();
                return false;
            });
            mp.setOnVideoSizeChangedListener((m, w, h) -> fitVideo(slot, w, h));
            mp.setOnErrorListener((m, what, extra) -> {
                AppLog.info("VIDEO", "native error what=" + what + " extra=" + extra + " " + url);
                if (vmp[slot] == m) releaseSlot(slot);
                vxf = false;
                if (vcur < 0) videoPlaying = "";
                if (vcur < 0 && ++videoErrors <= 4 && bgVideo()) handler.postDelayed(() -> bgFetch(false), 3000L);
                return true;
            });
            mp.prepareAsync();
            AppLog.info("VIDEO", "native load slot " + slot + " " + url);
        } catch (Exception e) {
            AppLog.error("VIDEO", "native load failed", e);
            vxf = false;
            if (vcur < 0) videoPlaying = "";
        }
    }

    // ---- background video cache (original resolution, kept on the device)

    private static final java.util.Set<String> vFetching = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    private File vCacheDir() {
        File d = new File(getFilesDir(), "vcache");
        d.mkdirs();
        return d;
    }

    private File vCacheFile(String url) {
        String h;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
            byte[] b = md.digest(url.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 10; i++) sb.append(String.format(Locale.US, "%02x", b[i]));
            h = sb.toString();
        } catch (Exception e) {
            h = Integer.toHexString(url.hashCode());
        }
        return new File(vCacheDir(), h + ".mp4");
    }

    private void vCacheFetch(final String url) {
        if (!vFetching.add(url)) return;
        new Thread(() -> {
            File out = vCacheFile(url), tmp = new File(out.getPath() + ".part");
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) MawaqitHome");
                try (java.io.InputStream in = c.getInputStream(); java.io.FileOutputStream fo = new java.io.FileOutputStream(tmp)) {
                    byte[] b = new byte[65536];
                    int n;
                    while ((n = in.read(b)) > 0) fo.write(b, 0, n);
                }
                if (tmp.length() > 100_000L && tmp.renameTo(out)) {
                    AppLog.info("VIDEO", "saved on device (" + (out.length() / 1024 / 1024) + " MB) " + url);
                    vCacheTrim(out);
                } else tmp.delete();
            } catch (Exception e) {
                tmp.delete();
                AppLog.error("VIDEO", "cache download failed " + url, e);
            } finally {
                vFetching.remove(url);
            }
        }).start();
    }

    /** Keeps the cache small: newest files first, at most 8 videos and 700 MB, and always leaves 500 MB free. */
    private void vCacheTrim(File keep) {
        File[] fs = vCacheDir().listFiles((d, n) -> n.endsWith(".mp4"));
        if (fs == null) return;
        Arrays.sort(fs, (x, y) -> Long.compare(y.lastModified(), x.lastModified()));
        long total = 0;
        int count = 0;
        for (File f : fs) {
            total += f.length();
            count++;
            boolean lowSpace = getFilesDir().getUsableSpace() < 500L * 1024 * 1024;
            if (!f.equals(keep) && (count > 8 || total > 700L * 1024 * 1024 || lowSpace)) {
                total -= f.length();
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }

    /** Scale-to-fill (crop) like CSS object-fit: cover. */
    private void fitVideo(int slot, int vw, int vh) {
        if (vtv[slot] == null || vw <= 0 || vh <= 0) return;
        int sw = Math.max(1, root.getWidth()), sh = Math.max(1, root.getHeight());
        float sc = Math.max(sw / (float) vw, sh / (float) vh);
        vtv[slot].setLayoutParams(new FrameLayout.LayoutParams(Math.round(vw * sc), Math.round(vh * sc),
                Gravity.CENTER));
    }

    private void stopLogServer() {
        try {
            if (logSrv != null) logSrv.close();
        } catch (Exception ignored) {
        }
        logSrv = null;
    }

    // ------------------------------------------------- Favorites / hidden

    private void loadLists() {
        loadList("favs", favs);
        loadList("order", order);
        loadList("hidden", hidden);
        loadCats();
    }

    private void loadList(String key, List<String> out) {
        out.clear();
        String s = prefs.getString(key, "");
        if (!s.isEmpty()) out.addAll(Arrays.asList(s.split(",")));
    }

    private void saveList(String key, List<String> list) {
        prefs.edit().putString(key, TextUtils.join(",", list)).apply();
    }

    private void toggleFavorite(AppEntry a) {
        int idx = indexOfPkg(listFor(tab()), a.pkg);
        String msg;
        if (favs.contains(a.pkg)) {
            favs.remove(a.pkg);
            msg = "حُذف من المفضلة: ";
        } else {
            favs.add(a.pkg);
            msg = "أُضيف إلى المفضلة ★: ";
        }
        saveList("favs", favs);
        toast(msg + a.label);
        showTab(currentTab, idx);
    }

    private void hideApp(AppEntry a) {
        int idx = indexOfPkg(listFor(tab()), a.pkg);
        if (!hidden.contains(a.pkg)) hidden.add(a.pkg);
        saveList("hidden", hidden);
        toast("أُخفي: " + a.label + " (يُعاد من ⚙ ← التطبيقات المخفية)");
        showTab(currentTab, idx);
    }

    private void showHiddenDialog() {
        if (hidden.isEmpty()) {
            toast("لا توجد تطبيقات مخفية");
            return;
        }
        final List<String> pkgs = new ArrayList<>(hidden);
        String[] items = new String[pkgs.size()];
        for (int i = 0; i < items.length; i++) {
            AppEntry a = byPkg.get(pkgs.get(i));
            items[i] = a != null ? a.label : pkgs.get(i);
        }
        dialog("اضغط على تطبيق لإظهاره").setItems(items, (d, which) -> {
            hidden.remove(pkgs.get(which));
            saveList("hidden", hidden);
            toast("تم إظهاره");
            showTab(currentTab, -1);
        }).show();
    }

    // --------------------------------------------------------------- Backup

    private File backupFile() {
        File dir = getExternalFilesDir(null);
        if (dir == null) dir = getFilesDir();
        return new File(dir, "mawaqit-home-backup.json");
    }

    private static boolean skipKey(String k) {
        return k.equals("next_wake") || k.equals("last_code") || k.equals("upd_notified")
                || k.equals("notice") || k.equals("upd_checked") || k.equals("look_undo");
    }

    private JSONObject settingsJson(boolean profile) throws Exception {
        JSONObject o = new JSONObject();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            Object v = e.getValue();
            String k = e.getKey();
            if (skipKey(k)) continue;
            if (profile && (k.equals("profiles") || k.equals("bg_pexels") || k.equals("bg_pixabay")
                    || k.equals("bg_vurl") || k.equals("bg_last") || k.equals("bg_slot") || k.equals("bg_credit"))) continue;
            if (v instanceof String || v instanceof Integer || v instanceof Long || v instanceof Boolean) o.put(k, v);
        }
        return o;
    }

    /** The full backup: everything except access keys and secret addresses (they stay on this device). */
    private JSONObject backupJson() throws Exception {
        return BackupRules.strip(settingsJson(false));
    }

    /** Older versions wrote the access keys into the backup file: clean a file that is still there. */
    private void cleanOldBackup() {
        File f = backupFile();
        if (!f.exists()) return;
        try {
            FileInputStream in = new FileInputStream(f);
            String s = readAll(in);
            in.close();
            String clean = BackupRules.strip(new JSONObject(s)).toString(2);
            if (clean.equals(s)) return;
            FileOutputStream out = new FileOutputStream(f);
            out.write(clean.getBytes("UTF-8"));
            out.close();
        } catch (Exception e) {
            AppLog.error("BACKUP", "cleaning the old backup failed", e);
        }
    }

    private void backupSettings() {
        try {
            File f = backupFile();
            FileOutputStream out = new FileOutputStream(f);
            out.write(backupJson().toString(2).getBytes("UTF-8"));
            out.close();
            dialog("تم النسخ الاحتياطي").setMessage("المفضلة والتصنيفات والترتيب والإعدادات حُفظت في:\n\n"
                    + f.getAbsolutePath()
                    + "\n\nلنقلها لجهاز آخر:\nadb pull " + f.getAbsolutePath()
                    + "\n\nأو أرسلها بالبريد من «النسخ الاحتياطي وملفات التعريف»."
                    + "\n\nللأمان: مفاتيح الوصول وروابط Alexa وHome Assistant لا تُحفظ في النسخة، وتبقى على هذا الجهاز فقط.")
                    .setPositiveButton("حسناً", null).show();
        } catch (Exception e) {
            AppLog.error("BACKUP", "backup failed", e);
            toast("فشل النسخ الاحتياطي");
        }
    }

    /** Silent daily backup so the settings can always be restored. */
    private void autoBackup() {
        if (!prefs.getBoolean("auto_backup", true)) {
            cleanOldBackup();
            return;
        }
        try {
            FileOutputStream out = new FileOutputStream(backupFile());
            out.write(backupJson().toString(2).getBytes("UTF-8"));
            out.close();
        } catch (Exception e) {
            AppLog.error("BACKUP", "auto backup failed", e);
        }
    }

    private static boolean profileExcluded(String k) {
        return k.equals("profiles") || k.equals("bg_pexels") || k.equals("bg_pixabay") || k.equals("bg_vurl")
                || k.equals("bg_last") || k.equals("bg_slot") || k.equals("bg_credit")
                || BackupRules.secret(k) || skipKey(k);
    }

    /** A saved profile is a full snapshot: settings changed since then (absent from it) go back to default. */
    private void applyFullProfile(JSONObject o) throws Exception {
        SharedPreferences.Editor ed = prefs.edit();
        for (String k : new ArrayList<>(prefs.getAll().keySet())) {
            if (!profileExcluded(k) && !o.has(k)) ed.remove(k);
        }
        ed.apply();
        applyJson(o, true);
    }

    private void applyJson(JSONObject o, boolean profile) throws Exception {
        SharedPreferences.Editor ed = prefs.edit();
        Iterator<String> it = o.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (skipKey(k) || (profile && (k.equals("profiles") || BackupRules.secret(k)))) continue;
            Object v = o.get(k);
            if (v instanceof String) ed.putString(k, (String) v);
            else if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
            else if (v instanceof Integer) ed.putInt(k, (Integer) v);
            else if (v instanceof Long) ed.putLong(k, (Long) v);
        }
        if (profile) ed.putLong("bg_last", 0);
        ed.apply();
    }

    /** A backup brings back the look it was made with; one from before the new look has no key for it. */
    private void restoreJson(JSONObject o) throws Exception {
        applyJson(o, false);
        if (!o.has(Look.KEY) && o.length() > 40) prefs.edit().remove(Look.KEY).apply();
    }

    // ---- "best look for this screen": the look of a first install, everything else stays

    private void showBestLook() {
        final boolean undo = prefs.contains("look_undo");
        showInfo("✨ أفضل شكل لهذه الشاشة",
                "يرتّب الشاشة كما يراها من يثبّت التطبيق لأول مرة على هذا النوع من الأجهزة: الأوقات والبطاقات والشريط "
                        + "بمقاسات تناسب الشاشة ولا تتداخل.\n\nيغيّر الشكل فقط (البطاقات، الخط، الشريط، أماكن العناصر) على هذا الجهاز وحده. "
                        + "المسجد والأذان والقرآن والمفضلة وبقية الإعدادات تبقى كما هي، ويمكنك الرجوع لشكلك السابق من هنا.",
                null, "تطبيق", this::applyBestLook, undo ? "رجوع لشكلي السابق" : null, undo ? this::undoBestLook : null,
                "إلغاء", this::showGroupScreen);
    }

    private void applyBestLook() {
        try {
            JSONObject old = new JSONObject();
            SharedPreferences.Editor ed = prefs.edit();
            for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
                if (!Look.isLookKey(e.getKey())) continue;
                old.put(e.getKey(), e.getValue());
                ed.remove(e.getKey());
            }
            if (!prefs.contains("look_undo")) ed.putString("look_undo", new JSONObject().put("v", prefs.getInt(Look.KEY, 0))
                    .put("s", old).toString());
            ed.putInt(Look.KEY, Look.CURRENT).apply();
            AppLog.info("SETTINGS", "best look applied, " + old.length() + " own values kept for undo");
            recreate();
        } catch (Exception e) {
            AppLog.error("SETTINGS", "best look failed", e);
        }
    }

    private void undoBestLook() {
        try {
            JSONObject u = new JSONObject(prefs.getString("look_undo", "{}"));
            SharedPreferences.Editor ed = prefs.edit();
            for (String k : new ArrayList<>(prefs.getAll().keySet())) if (Look.isLookKey(k)) ed.remove(k);
            ed.remove("look_undo");
            if (u.optInt("v", 0) > 0) ed.putInt(Look.KEY, u.optInt("v", 0));
            else ed.remove(Look.KEY);
            ed.apply();
            applyJson(u.getJSONObject("s"), false);
            recreate();
        } catch (Exception e) {
            AppLog.error("SETTINGS", "undo of the best look failed", e);
        }
    }

    /** This device has its own look: the shared look of the other devices is only carried along, never used or changed. */
    private boolean ownLook(String k) { return prefs.contains("look_undo") && Look.isLookKey(k); }

    // ---- profiles ("Ramadan", "Friday"…): built-in presets + the user's saved snapshots

    private static final String[] PROFILE_NAMES = {"🌙 رمضان — خلفيات إسلامية وتغيير كل نصف ساعة",
            "🕌 الجمعة — صور المساجد وتعتيم خفيف", "🌌 ليلي هادئ — تعتيم عالٍ ولون أزرق",
            "🧼 نظيف — خلفية Mawaqit الأصلية بلا صور"};

    private JSONObject builtinProfile(int i) throws Exception {
        JSONObject o = new JSONObject();
        boolean pix = prefs.getString("bg_pixabay", "").length() > 8, pex = prefs.getString("bg_pexels", "").length() > 8;
        int isl = 8 | (pix ? 16 : 0) | (pex ? 32 : 0);
        if (i == 0) {
            o.put("bg_type", 0).put("bg_src", isl).put("bg_mode", 0).put("bg_every", 30).put("bg_unit", 0)
                    .put("bg_fade", 3).put("bg_dim", 40).put("w_tod", true).put("ui_accent", 0);
        } else if (i == 1) {
            o.put("bg_type", 0).put("bg_src", isl).put("bg_mode", 1).put("bg_hour", 11).put("bg_fade", 3)
                    .put("bg_dim", 30).put("ui_accent", 2);
        } else if (i == 2) {
            o.put("bg_type", 0).put("bg_src", 1 | 2).put("bg_mode", 0).put("bg_every", 3).put("bg_unit", 1)
                    .put("bg_fade", 4).put("bg_dim", 60).put("ui_accent", 3);
        } else {
            o.put("bg_src", 0).put("bg_vsrc", 0);
        }
        return o;
    }

    private void showBackupMenu() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        l.add("🎭  ملفات التعريف (رمضان، الجمعة…)");
        a.add(this::showProfiles);
        l.add("📤  نسخ احتياطي كامل إلى ملف الآن");
        a.add(this::backupSettings);
        l.add("📥  استعادة من الملف");
        a.add(this::restoreSettings);
        l.add("📧  إرسال النسخة الاحتياطية بالبريد");
        a.add(() -> {
            try {
                sendMail(backupJson().toString(2));
            } catch (Exception e) {
                toast("تعذّر");
            }
        });
        l.add("📋  نسخ النسخة الاحتياطية (للصق)");
        a.add(() -> {
            try {
                ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(
                        android.content.ClipData.newPlainText("Mawaqit Home backup", backupJson().toString(2)));
                toast("تم النسخ ✓");
            } catch (Exception e) {
                toast("تعذّر النسخ");
            }
        });
        l.add("📝  استعادة من نص ملصوق");
        a.add(() -> promptText("الصق نص النسخة الاحتياطية", "{ … }", "", v -> {
            try {
                restoreJson(new JSONObject(v.trim()));
                toast("تمت الاستعادة");
                recreate();
            } catch (Exception e) {
                toast("النص غير صالح");
            }
        }));
        l.add("🕒  نسخ احتياطي تلقائي يومي:  " + onOff(prefs.getBoolean("auto_backup", true)));
        a.add(() -> {
            prefs.edit().putBoolean("auto_backup", !prefs.getBoolean("auto_backup", true)).apply();
            showBackupMenu();
        });
        menu("النسخ الاحتياطي وملفات التعريف", l, a, this::backToGroup);
    }

    private void showProfiles() {
        final List<String> l = new ArrayList<>();
        final List<Runnable> a = new ArrayList<>();
        for (int i = 0; i < PROFILE_NAMES.length; i++) {
            final int idx = i;
            l.add(PROFILE_NAMES[i]);
            a.add(() -> dialog(PROFILE_NAMES[idx]).setMessage("يغيّر إعدادات الخلفية والألوان فقط، وبقية إعداداتك تبقى كما هي. "
                    + "يمكنك الرجوع بحفظ إعداداتك الحالية كملف قبل ذلك.")
                    .setPositiveButton("تطبيق", (d, w) -> {
                        try {
                            applyJson(builtinProfile(idx), true);
                            toast("طُبّق الملف");
                            recreate();
                        } catch (Exception e) {
                            toast("تعذّر");
                        }
                    }).setNegativeButton("رجوع", (d, w) -> showProfiles()).show());
        }
        JSONObject saved;
        try {
            saved = new JSONObject(prefs.getString("profiles", "{}"));
        } catch (Exception e) {
            saved = new JSONObject();
        }
        final JSONObject sv = saved;
        Iterator<String> it = sv.keys();
        while (it.hasNext()) {
            final String nm = it.next();
            l.add("💾  " + nm);
            a.add(() -> dialog(nm).setMessage("ملف محفوظ من إعداداتك: كل الإعدادات التي كانت وقت الحفظ.")
                    .setPositiveButton("تطبيق", (d, w) -> {
                        try {
                            applyFullProfile(sv.getJSONObject(nm));
                            toast("طُبّق الملف");
                            recreate();
                        } catch (Exception e) {
                            toast("تعذّر");
                        }
                    })
                    .setNeutralButton("حذف", (d, w) -> {
                        sv.remove(nm);
                        prefs.edit().putString("profiles", sv.toString()).apply();
                        showProfiles();
                    })
                    .setNegativeButton("رجوع", (d, w) -> showProfiles()).show());
        }
        l.add("➕  حفظ إعداداتي الحالية كملف جديد");
        a.add(() -> promptText("اسم الملف", "مثلاً: رمضان بيتي", "", v -> {
            String nm = v.trim();
            if (nm.isEmpty()) return;
            try {
                sv.put(nm, BackupRules.strip(settingsJson(true)));
                prefs.edit().putString("profiles", sv.toString()).apply();
                toast("تم الحفظ ✓");
            } catch (Exception e) {
                toast("تعذّر الحفظ");
            }
            showProfiles();
        }));
        menu("ملفات التعريف", l, a, this::showBackupMenu);
    }

    private void restoreSettings() {
        File f = backupFile();
        if (!f.exists()) {
            dialog("لا توجد نسخة احتياطية").setMessage("لم أجد الملف:\n" + f.getAbsolutePath()
                    + "\n\nإذا كانت النسخة على الكمبيوتر:\nadb push mawaqit-home-backup.json "
                    + f.getAbsolutePath())
                    .setPositiveButton("حسناً", null).show();
            return;
        }
        try {
            FileInputStream in = new FileInputStream(f);
            String s = readAll(in);
            in.close();
            restoreJson(new JSONObject(s));
            toast("تمت الاستعادة");
            recreate();
        } catch (Exception e) {
            AppLog.error("BACKUP", "restore failed", e);
            toast("فشلت الاستعادة: الملف غير صالح");
        }
    }

    // -------------------------------------------------------------- Reorder

    private void startMove(AppEntry a) {
        moveMode = true;
        movePkg = a.pkg;
        showTab(currentTab, indexOfPkg(listFor(tab()), a.pkg));
        nameLabel.setText(MOVE_HINT);
    }

    private void endMove() {
        int idx = movePkg == null ? 0 : indexOfPkg(listFor(tab()), movePkg);
        moveMode = false;
        movePkg = null;
        showTab(currentTab, Math.max(idx, 0));
    }

    private void moveBy(int delta) {
        Tab tb = tab();
        List<AppEntry> list = listFor(tb);
        int from = indexOfPkg(list, movePkg);
        if (from < 0) return;
        int to = Math.max(0, Math.min(list.size() - 1, from + delta));
        if (to == from) return;
        String neighbor = list.get(to).pkg;

        List<String> target;
        if (tb.kind == K_FAV) {
            target = favs;
        } else if (tb.kind == K_CUSTOM) {
            target = tb.cat.pkgs;
        } else {
            order.clear();
            for (AppEntry a : entries) order.add(a.pkg);
            target = order;
        }
        target.remove(movePkg);
        int ni = target.indexOf(neighbor);
        if (ni < 0) ni = target.size();
        target.add(to < from ? ni : ni + 1, movePkg);

        if (tb.kind == K_FAV) saveList("favs", favs);
        else if (tb.kind == K_CUSTOM) saveCats();
        else {
            saveList("order", order);
            sortEntries();
        }
        showTab(currentTab, indexOfPkg(listFor(tab()), movePkg));
        nameLabel.setText(MOVE_HINT);
    }

    private void sortEntries() {
        Collections.sort(entries, new Comparator<AppEntry>() {
            @Override public int compare(AppEntry x, AppEntry y) {
                int ix = order.indexOf(x.pkg), iy = order.indexOf(y.pkg);
                if (ix < 0) ix = Integer.MAX_VALUE;
                if (iy < 0) iy = Integer.MAX_VALUE;
                if (ix != iy) return ix < iy ? -1 : 1;
                return x.label.compareToIgnoreCase(y.label);
            }
        });
    }

    // ------------------------------------------------------------- App list

    private boolean reloadApps() {
        PackageManager pm = getPackageManager();
        Map<String, ResolveInfo> found = new LinkedHashMap<>();
        Map<String, Boolean> isTv = new HashMap<>();

        Intent q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            String p = ri.activityInfo.packageName;
            if (p.equals(getPackageName()) || found.containsKey(p)) continue;
            found.put(p, ri);
            isTv.put(p, true);
        }
        q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            String p = ri.activityInfo.packageName;
            if (p.equals(getPackageName()) || found.containsKey(p)) continue;
            found.put(p, ri);
            isTv.put(p, false);
        }

        TreeSet<String> sigSet = new TreeSet<>();
        for (Map.Entry<String, ResolveInfo> e : found.entrySet()) {
            sigSet.add(e.getKey() + "/" + e.getValue().activityInfo.name
                    + (isTv.get(e.getKey()) ? "T" : "M"));
        }
        String sig = TextUtils.join("|", sigSet);
        if (sig.equals(lastSig) && !entries.isEmpty()) return false;
        lastSig = sig;

        entries.clear();
        byPkg.clear();
        for (Map.Entry<String, ResolveInfo> e : found.entrySet()) {
            ResolveInfo ri = e.getValue();
            AppEntry a = new AppEntry(e.getKey(), ri.activityInfo.name,
                    ri.loadLabel(pm).toString(), hiIcon(pm, ri), isTv.get(e.getKey()));
            if (prefs.getInt("icon_style", 0) >= 9) {
                try {
                    a.banner = ri.activityInfo.loadBanner(pm);
                    if (a.banner == null) a.banner = ri.activityInfo.applicationInfo.loadBanner(pm);
                } catch (Throwable ignored) {
                }
            }
            entries.add(a);
            byPkg.put(a.pkg, a);
        }
        sortEntries();
        return true;
    }

    /** Launcher icon at xhdpi (sharp but memory-safe); trimmed + scaled so every app fills the same area. */
    private Drawable hiIcon(PackageManager pm, ResolveInfo ri) {
        Drawable d = null;
        try {
            android.content.pm.ApplicationInfo ai = ri.activityInfo.applicationInfo;
            int id = ri.activityInfo.icon != 0 ? ri.activityInfo.icon : ai.icon;
            if (id != 0) d = pm.getResourcesForApplication(ai).getDrawableForDensity(id, 320, null);
        } catch (Throwable ignored) {
        }
        try {
            if (d == null) d = ri.loadIcon(pm);
        } catch (Throwable t) {
            return pm.getDefaultActivityIcon();
        }
        if (!prefs.getBoolean("icon_norm", true)) return d;
        try {
            return normalizeIcon(d);
        } catch (Throwable t) {
            return d;
        }
    }

    private Drawable normalizeIcon(Drawable d) {
        final int N = 160;
        Bitmap src = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(src);
        d.setBounds(0, 0, N, N);
        d.draw(cv);
        int[] px = new int[N * N];
        src.getPixels(px, 0, N, 0, 0, N, N);
        int x0 = N, y0 = N, x1 = -1, y1 = -1;
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                if ((px[y * N + x] >>> 24) > 24) {
                    if (x < x0) x0 = x;
                    if (x > x1) x1 = x;
                    if (y < y0) y0 = y;
                    if (y > y1) y1 = y;
                }
            }
        }
        if (x1 < x0 || y1 < y0) return d;
        int w = x1 - x0 + 1, h = y1 - y0 + 1, m = Math.max(w, h);
        if (m < N / 3) return d;                        // practically empty: leave it
        Bitmap out = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas oc = new android.graphics.Canvas(out);
        float sc = (N * 0.96f) / m;
        android.graphics.Matrix mx = new android.graphics.Matrix();
        mx.postTranslate(-(x0 + w / 2f), -(y0 + h / 2f));
        mx.postScale(sc, sc);
        mx.postTranslate(N / 2f, N / 2f);
        android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG
                | android.graphics.Paint.ANTI_ALIAS_FLAG);
        oc.drawBitmap(src, mx, pt);
        src.recycle();
        return new android.graphics.drawable.BitmapDrawable(getResources(), out);
    }

    // --------------------------------------------------------- Screen saver

    private boolean stripHidden;

    /** Phones: the strip is lifted off the bottom edge (gesture bar / rounded corners). TVs: no lift. */
    private int stripLift() {
        return dp(prefs.getInt("strip_lift", isTvDevice(this) ? 0 : 18));
    }

    /** Slides the strip away at once (used when the adhan sound starts). */
    private void hideStripNow() {
        if (strip == null || stripH <= 0) return;
        handler.removeCallbacks(stripHideTask);
        stripHidden = true;
        strip.animate().translationY(stripH + stripLift() + dp(6)).setDuration(ms(400L)).start();
    }

    private final Runnable stripHideTask = () -> {
        if (prefs.getInt("strip_hide", 0) > 0 && (topDlg != null || openDialogs > 0 || quranRunning
                || updBusy)) {
            scheduleStripHide();                  // something is happening inside the app: keep the strip visible
            return;
        }
        if (stage == 0 && prefs.getInt("strip_hide", 0) > 0 && !railOpen && !moveMode && !wMove && strip != null) {
            stripHidden = true;
            strip.animate().translationY(stripH + stripLift() + dp(6)).setDuration(ms(500L)).start();
        }
    };

    private void scheduleStripHide() {
        handler.removeCallbacks(stripHideTask);
        int sec = prefs.getInt("strip_hide", 0);
        if (sec > 0 && stage == 0) handler.postDelayed(stripHideTask, sec * 1000L);
    }

    private void showStripNow() {
        if (stripHidden && strip != null) {
            stripHidden = false;
            strip.animate().translationY(0f).setDuration(ms(300L)).start();
            if (root.findFocus() == null) focusFirst();
        }
        scheduleStripHide();
    }

    private void applyStage(int s, boolean animate) {
        if (sizeH <= 0) {
            stage = s;
            return;
        }
        boolean ui = s == 0;
        boolean was = stage == 0;
        stage = s;
        long dur = animate ? ms(800L) : 0L;
        DecelerateInterpolator ip = new DecelerateInterpolator(1.6f);

        if (!ui && railOpen) closeRail(false);
        if (ui) applyRootBg(); else root.setBackgroundColor(Color.BLACK);   // no green edges while pixel-shifting

        stripHidden = false;
        strip.animate().translationY(ui ? 0f : stripH + stripLift() + dp(6)).setDuration(dur)
                .setInterpolator(ip).start();
        if (ui) scheduleStripHide(); else handler.removeCallbacks(stripHideTask);
        applyWeatherVis(animate);
        applyDevLabelVis(animate);
        applySaverClear();

        if (!fillMode) {
            webView.animate().scaleX(ui ? pageRatio : 1f).scaleY(ui ? pageRatio : 1f)
                    .setDuration(dur).setInterpolator(ip).start();
        } else if (was != ui) {
            resizeWebFill(!ui, animate);
        }

        float dark = s >= 3 ? 1f : (s == 2 ? DIM_ALPHA : 0f);
        overlay.animate().alpha(dark).setDuration(animate ? (s >= 2 ? 4000L : ms(500L)) : 0L).start();
        AppLog.info("SAVER", "stage " + s);
        if (ui) maybeShowNotice();
    }

    /** During the saver the page content gets more transparent so the picture / video shows more. */
    private void applySaverClear() {
        if (webView == null) return;
        int pc = prefs.getInt("sv_clear", 0);
        boolean on = stage >= 1 && stage <= 2 && pc > 0;
        String css = on ? "body > *:not(#mh-i0):not(#mh-i1):not(#mh-dim){opacity:" + (1 - pc / 100f)
                + " !important;transition:opacity 1.5s}" : "";
        webView.evaluateJavascript("(function(){var s=document.getElementById('mh-sv');if(!s){"
                + "s=document.createElement('style');s.id='mh-sv';(document.head||document.documentElement).appendChild(s);}"
                + "s.textContent='" + css + "';})()", null);
    }

    private void applyRootBg() {
        if (root == null) return;
        root.setBackground(new ColorDrawable(Color.BLACK));   // black behind everything: no coloured edge lines
    }

    private void resizeWebFill(final boolean full, boolean animate) {
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) webView.getLayoutParams();
        if (portrait()) return;                         // always the full screen, see onSized
        final int target = full || prefs.getBoolean("strip_over", false)
                ? ViewGroup.LayoutParams.MATCH_PARENT : topH;
        if (!animate) {
            lp.height = target;
            webView.setLayoutParams(lp);
            return;
        }
        webView.animate().alpha(0f).setDuration(ms(220)).withEndAction(() -> {
            lp.height = target;
            webView.setLayoutParams(lp);
            webView.animate().alpha(1f).setDuration(ms(450)).start();
        }).start();
    }

    // ----------------------------------------------------------------- Keys

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        lastInput = SystemClock.elapsedRealtime();
        int k = e.getKeyCode();
        if (nightView != null && nightView.getAlpha() > 0.02f && !quranRunning && !adhanRunning) {
            nightLiftUntil = SystemClock.elapsedRealtime() + Math.max(1, prefs.getInt("nd_lift", 2)) * 60_000L;
            nightView.animate().cancel();
            nightView.animate().alpha(0f).setDuration(ms(400L)).start();
            if (e.getAction() == KeyEvent.ACTION_DOWN) return true;     // the first key only lifts the dimming
        }
        if (iqView != null && k == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) endIqama(false);
            return true;
        }
        if (quranRunning) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (stage > 0) applyStage(0, true);            // first key only wakes the screen
                else if (k == KeyEvent.KEYCODE_BACK) stopQuran(true);
                else if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                        || k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || k == KeyEvent.KEYCODE_MEDIA_PLAY
                        || k == KeyEvent.KEYCODE_MEDIA_PAUSE) toggleQuranPause();
            }
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (stage > 0) {                       // first key only wakes the screen
                applyStage(0, true);
                return true;
            }
            if (stripHidden) {                     // first key only brings the strip back
                showStripNow();
                return true;
            }
            scheduleStripHide();
            if (wMove) {
                if (k == KeyEvent.KEYCODE_DPAD_LEFT) adjustWeather(-3, 0);
                else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) adjustWeather(3, 0);
                else if (k == KeyEvent.KEYCODE_DPAD_UP) adjustWeather(0, -3);
                else if (k == KeyEvent.KEYCODE_DPAD_DOWN) adjustWeather(0, 3);
                else if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                        || k == KeyEvent.KEYCODE_BACK) endWeatherMove();
                return true;
            }
            if (moveMode) {
                if (k == KeyEvent.KEYCODE_DPAD_LEFT) moveBy(-1);
                else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) moveBy(1);
                else if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                        || k == KeyEvent.KEYCODE_BACK) endMove();
                return true;
            }
            int toEdge = railRight ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT;
            int away = railRight ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
            if (railOpen) {
                scheduleRailClose();
                if (k == toEdge) return true;
                if (k == away || k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                        || k == KeyEvent.KEYCODE_BACK) {
                    closeRail(true);
                    return true;
                }
                return super.dispatchKeyEvent(e);   // up/down moves between categories
            }
            if (k == KeyEvent.KEYCODE_BACK) return true;
            if (k == toEdge && atEdge(!railRight)) {
                openRail();
                return true;
            }
            if ((k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN) && rows == 1
                    && prefs.getInt("strip_mode", 0) != 1) {
                return true;
            }
            if (root.findFocus() == null) focusFirst();
        } else if (moveMode || wMove) {
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    // -------------------------------------------------------------- Helpers

    private void hideSystemUi() {
        root.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
