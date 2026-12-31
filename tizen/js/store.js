/* Mawaqit Home TV - settings, log and Tizen platform helpers. Copyright (c) 2026 Moh-F. All rights reserved. */
(function (root) {
    'use strict';

    // Same keys and defaults as the Android app where the feature exists, so the two behave alike.
    var DEFAULTS = {
        url: '',                    // the user's own mosque page; none chosen = no times and no adhan
        bg_mode: 'own',             // own = built-in prayer board; live = the Mawaqit page (mawaqit.net refuses to be framed)
        adhan_on: true,
        adhan_url: 'Makkah.mp3',
        adhan_fajr_url: 'Umm_Al_Quwain_Fajr.mp3',
        adhan_fri_url: '',
        adhan_p1: '', adhan_p2: '', adhan_p3: '', adhan_p4: '',
        adhan_mask: 31,             // which prayers get an adhan
        adhan_vol: 80,              // Android only (a % of the phone/stick volume); kept so it still syncs. The TV uses adhan_tv_vol
        adhan_vol_fajr: 60,
        adhan_tv_vol: 0,            // TV volume level (the TV's own 0-100 scale) for the adhan; 0 = leave it as it is
        adhan_tv_vol_fajr: 0,       // the same for Fajr; 0 = same as the other prayers
        ann_snd: true,              // speak "the adhan of … is about to be called" with the banner (recorded clips, else a chime)
        adhan_pre_secs: 3,          // banner "the adhan is about to be called" N s before
        adhan_bar: true,            // progress bar + time left under the adhan and the du'a (same key as Android)
        adhan_dua_show: true,
        adhan_dua_url: 'Dua_Afasy.mp3',
        adhan_dua_secs: 20,
        adhan_dua_lead: 4,
        adhan_wait: 3,
        adhan_return: true,         // before 1.20.0; still decides for an event whose after_* is -1
        adhan_autoopen: true,       // bring the app to the front for the adhan (Tizen alarm)
        autoopen_secs: 10,          // seconds before the adhan the alarm brings the app to the front (Moh: 10)
        q_open_secs: 20,            // seconds before a scheduled Quran / adhkar item the app comes to the front (Moh: 1 s .. 10 min)
        iq_on: false,
        iq_src: 'mosque',           // mosque = iqama times from Mawaqit, manual = minutes below
        iq_0: 20, iq_1: 15, iq_2: 15, iq_3: 7, iq_4: 15,
        iq_pray: 10,
        iq_skip_fri: true,
        iq_azk: false,
        azk_after_on: true,         // the adhkar after the prayer as text on the screen once the prayer is over (iqama + iq_pray)
        azk_after_mask: 31,
        azk_after_qul3: true,       // Ikhlas, Falaq, Nas 3 times after every prayer (off: 3 after Fajr / Maghrib, once otherwise)
        pre_on: true, pre_min: 10, pre_secs: true, pre_mask: 31,
        ntf_before: true, ntf_at: true,     // the TV's own banner over another app: pre_min before a prayer / at its time
        pre_shape: 'circle',        // circle (like the Android badge) | pill
        pre_size: 100,
        w_on: true, w_age: true, w_city: '', w_lat: null, w_lon: null,
        clock_on: true,
        times_badge: true,          // "● أونلاين" when the mosque page was read (same key as Android)
        dev_name: true,             // small "current device" label at the top centre (same key as Android)
        cd_on: true, cd_ramadan: true, cd_fitr: true, cd_adha: true, cd_fajr: true, cd_maghrib: true, cd_pray_ramadan: true,
        cd_events: [],
        occ_rows: true, occ_rem: true, occ_win: 10, occ_monthu: false,
        occ_dhul10: true, occ_arafah: true, occ_hijri_ny: true, occ_ashura: true, occ_last10: true, occ_white: true,
        hijri_adj: 0, hijri_auto: true,
        moon_on: true, moon_size: 100, moon_glow: 45,
        st_0: 10, st_1: 15, st_2: 20,  // idle minutes: hide icons, dim, black (0 = never)
        shift_on: true,
        nd_on: true, nd_level: 40, nd_after: 60, nd_before: 30, nd_lift: 2,
        azk_m_on: true, azk_m_off: 30, azk_e_on: true, azk_e_off: 30, azk_s_on: false, azk_s_off: 120,
        azk_rep: 3, azk_gap: 1,
        quran_on: true, quran_items: [], q_reciter: 'Alafasy_128kbps', q_size: 100,
        q_wa: true,                 // Quran through Web Audio: ayahs scheduled back to back on the audio clock (no gap)
                q_join: 200,                // ms cut from the end of each ayah file so the ayahs run on as one recitation
        // khatma (js/khatma.js): the whole Quran over kh_days days, read at kh_times; kh_pos = the ayah it goes on with (1 .. 6236)
        kh_on: false, kh_days: 30, kh_start: 0, kh_pos: 1,
        kh_ram: false,              // it waits for the first day of Ramadan, then kh_start is fixed
        kh_times: [{t: 'pre', p: 1, h: 45}, {t: 'pre', p: 3, h: 45}, {t: 'post', p: 4, h: 60}],
        kh_catch: true,             // missed readings are spread over the rest (off: the khatma ends later)
        kh_r: '', kh_v: 0,          // reciter ('' = the default one) and TV volume (0 = leave it)
        kh_rep: false,              // a new khatma starts by itself the day after
        kh_done: 0, kh_last: 0,     // finished khatmas, and when the last one ended
        quran_after: 0,             // before 1.20.0 (0 stay in the app, 1 previous app); the same fallback
        // what happens when an event ends (MHCore.AFTER): -1 not chosen yet, 0 home screen, 2 last app, 3 the app {id, name}
        after_adhan: -1, after_iqama: -1, after_quran: -1, after_azkar: -1, after_sleep: -1,
        after_adhan_app: null, after_iqama_app: null, after_quran_app: null, after_azkar_app: null, after_sleep_app: null,
        ret_notice: true,           // "جارٍ العودة لآخر تطبيق مفتوح…" at the end of an adhan / scheduled reading
        ui_size: 100,
        reload_h: 3,
        auto_refresh: true,         // fresh home screen after half an hour away, once a day, and when the picture stands still
        watchdog: true,
        stats: true,                // anonymous statistics + error reports to the dashboard (js/stats.js, same key as Android)
        fav_apps: [],
        sounds_click: false,
        lang: 'auto',               // language of the interface: 'auto' = the TV's, or ar / de / en (js/i18n.js)
        ota_auto: true,             // download and start new versions silently (js/ota.js); off: only "تحديث الآن"
        pos_clock: '', pos_weather: '', pos_cd: '', pos_moon: '', pos_pre: '',
        q_now_s: 18,
        q_bg: 88,                   // how dark the Quran / adhkar screen is over the home screen behind it (%)
        q_tr: '',                   // translation under the ayah: key at QuranEnc.com ('' = none), its language and title
        q_tr_lang: '', q_tr_name: '',
        q_tr_size: 100,             // its size (%), beside the size of the ayah
        q_hint: true,               // "OK: pause / resume  •  Back: end the reading" line
        b_side: true,               // board: sunrise right of the clock, Jumuah left of it (else sunrise card + Jumuah under the name)
        photo_on: false,            // board: photo background that changes every photo_min minutes
        photo_src: 'nature',        // nature | islamic | bing | links
        photo_min: 30, photo_dim: 45, photo_links: '',
        back_stay: true,            // Back never hides the app: it stays the TV's "last app" (Autorun Last App)
        alarm_test_at: 0,
        // look of the board (1.5.0)
        theme_mode: 'auto',         // auto = colours follow the prayer time; fajr / dhuhr / maghrib / night = fixed; off = classic gold
        ring_on: true,              // countdown ring around the time left to the next prayer
        font_names: 'messiri',      // tajawal | cairo | messiri | reemkufi | amiri
        font_digits: 'cairo',       // tajawal | cairo | messiri | reemkufi
        anim_on: true,              // smooth fades between screens
        strip_side: true,           // the apps / actions strip as a column on the right (off: the old row at the bottom)
        menu_side: true,            // settings as a tall column on the right, the home screen shrinks to its left (no overlap)
        ram_mode: 'auto',           // Ramadan mode: auto (during Ramadan) | on (always, to preview) | off
        ram_imsak: 10               // imsak = minutes before Fajr when the mosque does not give it
    };

    var PFX = 'mh.';
    var cache = {};

    function get(k) {
        if (cache.hasOwnProperty(k)) return cache[k];
        var v;
        try {
            var s = localStorage.getItem(PFX + k);
            v = s === null ? undefined : JSON.parse(s);
        } catch (e) { v = undefined; }
        if (v === undefined) v = DEFAULTS[k];
        cache[k] = v;
        return v;
    }

    function set(k, v) {
        cache[k] = v;
        try { localStorage.setItem(PFX + k, JSON.stringify(v)); } catch (e) { /* storage full / blocked */ }
        Store.emit(k);
    }

    function toggle(k) { set(k, !get(k)); return get(k); }

    function snapshot() {
        var o = {};
        for (var k in DEFAULTS) if (DEFAULTS.hasOwnProperty(k)) o[k] = get(k);
        return o;
    }

    function apply(o) {
        for (var k in o) if (o.hasOwnProperty(k) && DEFAULTS.hasOwnProperty(k)) set(k, o[k]);
    }

    function reset() {
        try {
            var del = [];
            for (var i = 0; i < localStorage.length; i++) {
                var key = localStorage.key(i);
                if (key.indexOf(PFX) === 0 && key.indexOf(PFX + 'cache.') !== 0 &&
                    key !== PFX + 'stats_id' && key !== PFX + 'dev_code') del.push(key);
            }
            del.forEach(function (x) { localStorage.removeItem(x); });
        } catch (e) { /* ignore */ }
        cache = {};
    }

    var listeners = [];
    var Store = {
        DEFAULTS: DEFAULTS, get: get, set: set, toggle: toggle, snapshot: snapshot, apply: apply, reset: reset,
        on: function (fn) { listeners.push(fn); },
        emit: function (k) { listeners.forEach(function (fn) { try { fn(k); } catch (e) { Log.err('STORE', e); } }); },
        /** small JSON cache (prayer data, weather, Quran text) */
        cacheGet: function (k) {
            try { return JSON.parse(localStorage.getItem(PFX + 'cache.' + k)); } catch (e) { return null; }
        },
        cachePut: function (k, v) {
            try { localStorage.setItem(PFX + 'cache.' + k, JSON.stringify(v)); } catch (e) { /* ignore */ }
        },
        cacheDrop: function (k) { localStorage.removeItem(PFX + 'cache.' + k); }
    };

    // ---------------------------------------------------------------- log (ring buffer; js/stats.js reports errors, cleaned)
    var lines = [];
    var Log = {
        info: function (tag, msg) { Log.add('I', tag, msg); },
        err: function (tag, e) { Log.fail(tag, e && e.message ? e.message : String(e), e && e.stack); },
        fail: function (tag, msg, stack) {
            var before = lines.slice(-30);
            Log.add('E', tag, msg);
            try { if (Log.onError) Log.onError(tag, msg, stack, before); } catch (x) { /* a report must never cause an error */ }
        },
        onError: null,
        add: function (lv, tag, msg) {
            var d = new Date();
            var line = MHCore.pad2(d.getHours()) + ':' + MHCore.pad2(d.getMinutes()) + ':' + MHCore.pad2(d.getSeconds())
                + ' ' + lv + ' [' + tag + '] ' + msg;
            lines.push(line);
            if (lines.length > 300) lines.shift();
            if (root.console) console.log(line);
        },
        lines: function () { return lines.slice(); }
    };
    root.onerror = function (m, src, ln, col, e) { Log.fail('JS', m + ' @' + (src || '').split('/').pop() + ':' + ln, e && e.stack); };

    // ---------------------------------------------------------------- Tizen / Samsung helpers (no-ops in a browser)
    var hasTizen = typeof root.tizen !== 'undefined';
    var devName = '';
    var TV = {
        tizen: hasTizen,
        appId: function () {
            try { return tizen.application.getCurrentApplication().appInfo.id; } catch (e) { return null; }
        },
        registerKeys: function () {
            if (!hasTizen || !tizen.tvinputdevice) return;
            ['MediaPlayPause', 'MediaPlay', 'MediaPause', 'MediaStop', 'MediaFastForward', 'MediaRewind',
                'ColorF0Red', 'ColorF1Green', 'ColorF2Yellow', 'ColorF3Blue', 'Info',
                '0', '1', '2', '3', '4', '5', '6', '7', '8', '9'].forEach(function (k) {
                try { tizen.tvinputdevice.registerKey(k); } catch (e) { /* not on this model */ }
            });
        },
        /** Keep the TV's own screensaver away while the prayer screen is shown. */
        screenSaver: function (on) {
            try {
                if (root.webapis && webapis.appcommon) {
                    webapis.appcommon.setScreenSaver(on ? webapis.appcommon.AppCommonScreenSaverState.SCREEN_SAVER_ON
                        : webapis.appcommon.AppCommonScreenSaverState.SCREEN_SAVER_OFF);
                }
            } catch (e) { Log.err('TV', e); }
        },
        hide: function () {
            try { if (hasTizen) tizen.application.getCurrentApplication().hide(); } catch (e) { Log.err('TV', e); }
        },
        exit: function () {
            try { if (hasTizen) tizen.application.getCurrentApplication().exit(); else root.close(); } catch (e) { Log.err('TV', e); }
        },
        /** Newer Samsung TVs let an app show the TV's own banner over whatever runs; older ones have no such function. */
        canBanner: function () { return !!(root.webapis && typeof webapis.postPlainNotification === 'function'); },
        /** Shows that banner. Returns '' or why it was refused. */
        banner: function (title, text) {
            if (!TV.canBanner()) return 'unsupported';
            try { webapis.postPlainNotification(title, text); Log.info('NOTIFY', title); return ''; }
            catch (e) { Log.info('NOTIFY', 'refused: ' + (e.name || '') + ' ' + (e.message || e)); return String(e.name || e.message || e); }
        },
        /** What started us: an alarm passes {mh: "adhan"|"item", ...} through the app control data. */
        launchData: function () {
            var r = {};
            try {
                var ctl = tizen.application.getCurrentApplication().getRequestedAppControl();
                var data = ctl && ctl.appControl && ctl.appControl.data || [];
                data.forEach(function (d) { r[d.key] = d.value && d.value[0]; });
            } catch (e) { /* browser / no data */ }
            return r;
        },
        /** One alarm per upcoming event; the TV launches (or brings forward) the app at that time. */
        setAlarms: function (list) {
            if (!hasTizen || !tizen.alarm) return 0;
            var id = TV.appId(), n = 0;
            try { tizen.alarm.removeAll(); } catch (e) { Log.err('ALARM', e); }
            list.forEach(function (a) {
                try {
                    var ctl = new tizen.ApplicationControl('http://tizen.org/appcontrol/operation/default', null, null, null,
                        [new tizen.ApplicationControlData('mh', [a.kind]), new tizen.ApplicationControlData('arg', [String(a.arg)])]);
                    tizen.alarm.add(new tizen.AlarmAbsolute(new Date(a.at)), id, ctl);
                    n++;
                } catch (e) { Log.err('ALARM', e); }
            });
            return n;
        },
        /**
         * While a scheduled reading runs: an alarm 3 minutes ahead, moved on every minute. If the TV closes the app in the
         * middle, the alarm opens it again and the reading goes on at its ayah. on = false takes it away.
         */
        guardId: null,
        guard: function (on) {
            if (!hasTizen || !tizen.alarm) return;
            if (TV.guardId !== null) { try { tizen.alarm.remove(TV.guardId); } catch (e) { /* already gone (setAlarms) */ } TV.guardId = null; }
            if (!on) return;
            try {
                var a = new tizen.AlarmAbsolute(new Date(Date.now() + 180000));
                tizen.alarm.add(a, TV.appId(), new tizen.ApplicationControl('http://tizen.org/appcontrol/operation/default', null, null, null,
                    [new tizen.ApplicationControlData('mh', ['resume'])]));
                TV.guardId = a.id;
            } catch (e) { Log.err('ALARM', e); }
        },
        apps: function (ok) {
            if (!hasTizen) { ok([]); return; }
            try {
                tizen.application.getAppsInfo(function (list) {
                    var all = list.filter(function (a) { return a.id && a.name && a.id !== TV.appId(); });
                    var shown = all.filter(function (a) { return a.show !== false; });
                    Log.info('APPS', 'the TV lists ' + list.length + ' apps, ' + shown.length + ' to show');
                    ok((shown.length ? shown : all).map(function (a) { return {id: a.id, name: a.name, icon: a.iconPath}; }));
                }, function (e) { Log.err('APPS', e); ok([]); });
            } catch (e) { Log.err('APPS', e); ok([]); }
        },
        /** For a TV that keeps its list to itself: well-known apps, those it admits to have first (has: true). U+200E keeps the plus of "Disney+" at its end in Arabic. */
        knownApps: function () {
            var l = MHData.TV_APPS.map(function (a) {
                var has = a.ids.some(function (id) {
                    try { return !!tizen.application.getAppInfo(id); } catch (e) { return false; }
                });
                return {id: a.ids[0], ids: a.ids, dial: a.dial, name: a.name.replace(/\+$/, '+\u200E'), has: has};
            });
            return l.filter(function (a) { return a.has; }).concat(l.filter(function (a) { return !a.has; }));
        },
        /**
         * Opens an app: its id, or {id, ids?, dial?} from knownApps - then every id is tried, first through the system, then
         * through the TV's own remote server on this TV (port 8001), until one opens. onFail once, when none did.
         */
        launch: function (app, onFail) {
            var ids = app.ids || [app.id || app], ways = [], at = 0;
            var here = 'http://127.0.0.1:8001/';
            ids.forEach(function (id) { ways.push({s: id}); });
            if (app.ids) {
                ids.forEach(function (id) { if (/^\d+$/.test(id)) ways.push({u: here + 'api/v2/applications/' + id}); });
                if (app.dial) ways.push({u: here + 'ws/apps/' + app.dial});
            }
            (function next() {
                if (at >= ways.length) { Log.info('APPS', 'could not open ' + ids[0]); if (onFail) onFail(); return; }
                var w = ways[at++], over = false;
                var done = function (ok, e) {
                    if (over) return;
                    over = true;
                    clearTimeout(timer);
                    if (ok) { Log.info('APPS', 'opened with ' + (w.s || w.u)); return; }
                    if (ways.length === 1) Log.err('APPS', e);
                    next();
                };
                // no answer at all: go on, unless the other app is already in front
                var timer = setTimeout(function () { done(document.hidden, 'no answer'); }, 5000);
                try {
                    if (w.s) { tizen.application.launch(w.s, function () { done(true); }, function (e) { done(false, e); }); return; }
                    var x = new XMLHttpRequest();
                    x.open('POST', w.u, true);
                    x.onload = function () { done(x.status >= 200 && x.status < 300, 'http ' + x.status); };
                    x.onerror = function () { done(false, 'no connection'); };
                    x.send();
                } catch (e) { done(false, e); }
            })();
        },
        /** TV speaker volume 0-100 (tizen.tvaudiocontrol); null where not available. */
        volume: function () {
            try { return tizen.tvaudiocontrol.getVolume(); } catch (e) { return null; }
        },
        setVolume: function (v) {
            try { tizen.tvaudiocontrol.setVolume(Math.max(0, Math.min(100, Math.round(v)))); return true; } catch (e) { Log.err('VOLUME', e); return false; }
        },
        muted: function () {
            try { return tizen.tvaudiocontrol.isMute(); } catch (e) { return false; }
        },
        setMute: function (on) {
            try { tizen.tvaudiocontrol.setMute(!!on); } catch (e) { Log.err('VOLUME', e); }
        },
        /**
         * For an adhan or a scheduled reading: unmute and set the TV volume to this level of its own scale (0 = leave
         * it). Remembers how it was, once, so volumeRestore puts back what the viewer had.
         */
        volumeTo: function (level, why) {
            level = Math.round(+level || 0);
            if (!(level > 0)) return;
            var v = TV.volume();
            if (v === null) return;
            var m = TV.muted();
            if (!TV._vol) TV._vol = {was: v, mute: m};
            TV._vol.set = Math.min(100, level);
            if (m) TV.setMute(false);
            if (v !== TV._vol.set) TV.setVolume(TV._vol.set);
            Log.info('VOLUME', (why || '') + ': ' + v + (m ? ' (muted)' : '') + ' -> ' + TV._vol.set);
        },
        /** After it: put it back, unless someone changed the volume meanwhile. */
        volumeRestore: function () {
            var o = TV._vol;
            if (!o) return;
            TV._vol = null;
            if (TV.volume() === o.set && o.was !== o.set) TV.setVolume(o.was);
            if (o.mute) TV.setMute(true);
            Log.info('VOLUME', 'restored ' + o.was);
        },
        _vol: null,
        // Samsung does not let apps read the name given to the TV, so show make + model, e.g. "Samsung UE55TU7000"
        deviceName: function () {
            if (devName) return devName;
            var m = '';
            try { m = webapis.productinfo.getRealModel() || ''; } catch (e) { /* not a Samsung TV */ }
            if (!m) { try { m = webapis.productinfo.getModel() || ''; } catch (e) { /* not a Samsung TV */ } }
            devName = m ? 'Samsung ' + m : (TV.tizen ? 'Samsung Smart TV' : 'Browser');
            return devName;
        },
        model: function () {
            try { return webapis.productinfo.getRealModel() + ' / ' + webapis.productinfo.getFirmware(); } catch (e) { return navigator.userAgent; }
        }
    };

    root.Store = Store;
    root.Log = Log;
    root.TV = TV;
})(this);
