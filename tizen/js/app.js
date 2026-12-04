/* Mawaqit Home TV - main loop, data, remote control and settings. Copyright (c) 2026 Moh-F. All rights reserved. */
(function (root) {
    'use strict';
    var C = MHCore, D = MHData, K = Menu.K, $ = UI.$;
    var VERSION = '1.2.0';

    var SHIFTS = [[0, 0], [3, 0], [3, 3], [0, 3], [-3, 3], [-3, 0], [-3, -3], [0, -3], [3, -3]];

    var st = {
        conf: null,          // raw Mawaqit confData (cached)
        pd: null,            // parsed for today: {times, shuruq, jumua, iqama, name, lat, lon, hijriAdj}
        source: '—',
        weather: null,
        lastInput: Date.now(),
        stage: 0,
        stripOn: false, tiles: [], tileSel: 0, moving: -1,
        day: -1,
        shiftI: 0,
        alarmAt: 0,          // when an alarm brought us to the front
        hiddenAt: 0,
        nightLiftUntil: 0,
        backAt: 0,
        pageLoadedAt: 0,
        itemDone: {}
    };

    // ---------------------------------------------------------------- network
    function http(url, ok, fail, ms) {
        var x = new XMLHttpRequest();
        var done = false;
        x.open('GET', url, true);
        x.timeout = ms || 20000;
        x.onreadystatechange = function () {
            if (x.readyState !== 4 || done) return;
            done = true;
            if ((x.status >= 200 && x.status < 300) || (x.status === 0 && x.responseText)) ok(x.responseText);
            else if (fail) fail(new Error('HTTP ' + x.status + ' ' + url.split('?')[0]));
        };
        x.ontimeout = function () { if (!done) { done = true; if (fail) fail(new Error('timeout ' + url.split('?')[0])); } };
        try { x.send(); } catch (e) { done = true; if (fail) fail(e); }
    }

    function json(url, ok, fail, ms) {
        http(url, function (t) {
            var o;
            try { o = JSON.parse(t); } catch (e) { if (fail) fail(e); return; }
            ok(o);
        }, fail, ms);
    }

    // ---------------------------------------------------------------- prayer times
    function setPrayer(pd, source) {
        st.pd = pd;
        st.source = source;
        Log.info('PRAYER', source + ': ' + pd.times.map(C.hm).join(' '));
        scheduleAlarms();
    }

    function parseToday() {
        if (!st.conf) return false;
        var pd = C.parseConf(st.conf, new Date());
        if (!pd) return false;
        setPrayer(pd, 'صفحة Mawaqit (confData)');
        return true;
    }

    function fetchPrayer(done) {
        var url = Store.get('url');
        http(url, function (html) {
            var conf = C.extractConfData(html);
            if (conf && C.parseConf(conf, new Date())) {
                st.conf = conf;
                Store.cachePut('conf', {url: url, at: Date.now(), conf: conf});
                parseToday();
            } else {
                Log.info('PRAYER', 'confData not found in page -> fallback');
                fetchAladhan();
            }
            if (done) done();
        }, function (e) {
            Log.err('PRAYER', e);
            if (!st.pd) fetchAladhan();
            if (done) done();
        }, 25000);
    }

    function fetchAladhan() {
        var loc = location();
        var d = new Date();
        var day = C.pad2(d.getDate()) + '-' + C.pad2(d.getMonth() + 1) + '-' + d.getFullYear();
        json('https://api.aladhan.com/v1/timings/' + day + '?latitude=' + loc.lat + '&longitude=' + loc.lon + '&method=13', function (o) {
            var tm = o && o.data && o.data.timings;
            var t = tm && C.timesFromArray([tm.Fajr, tm.Dhuhr, tm.Asr, tm.Maghrib, tm.Isha]);
            if (!t) return;
            setPrayer({times: t, shuruq: C.parseHm(tm.Sunrise), jumua: -1, iqama: [-1, -1, -1, -1, -1], name: '', lat: loc.lat, lon: loc.lon, hijriAdj: null},
                'Aladhan (Diyanet) — بديل');
        }, function (e) { Log.err('ALADHAN', e); });
    }

    function location() {
        var lat = Store.get('w_lat'), lon = Store.get('w_lon');
        if (lat !== null && lon !== null) return {lat: lat, lon: lon, city: Store.get('w_city')};
        if (st.pd && st.pd.lat !== null) return {lat: st.pd.lat, lon: st.pd.lon, city: Store.get('w_city') || ''};
        var ip = Store.cacheGet('ip');
        if (ip) return ip;
        return {lat: 49.2402, lon: 6.9969, city: 'Saarbrücken'};
    }

    function ipLookup(done) {
        if (Store.get('w_lat') !== null || Store.cacheGet('ip')) { done(); return; }
        json('https://ipwho.is/?fields=success,latitude,longitude,city', function (o) {
            if (o && o.success !== false && o.latitude) Store.cachePut('ip', {lat: o.latitude, lon: o.longitude, city: o.city || ''});
            done();
        }, function () { done(); }, 8000);
    }

    // ---------------------------------------------------------------- weather (Open-Meteo, no key)
    function fetchWeather() {
        var loc = location();
        var u = 'https://api.open-meteo.com/v1/forecast?latitude=' + loc.lat + '&longitude=' + loc.lon
            + '&current=temperature_2m,relative_humidity_2m,weather_code,apparent_temperature,wind_speed_10m,is_day'
            + '&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=3';
        json(u, function (j) {
            try {
                var c = j.current, d = j.daily, w = {
                    at: Date.now(), city: loc.city, temp: Math.round(c.temperature_2m), hum: Math.round(c.relative_humidity_2m),
                    code: c.weather_code, isDay: c.is_day !== 0,
                    feels: c.apparent_temperature !== undefined ? Math.round(c.apparent_temperature) : null,
                    wind: c.wind_speed_10m !== undefined ? Math.round(c.wind_speed_10m) : null, days: []
                };
                for (var i = 0; i < 3; i++) {
                    w.days.push({date: d.time[i] + 'T12:00:00', code: d.weather_code[i], max: Math.round(d.temperature_2m_max[i]),
                        min: Math.round(d.temperature_2m_min[i]),
                        rain: d.precipitation_probability_max && d.precipitation_probability_max[i] !== null ? d.precipitation_probability_max[i] : -1});
                }
                st.weather = w;
                Store.cachePut('weather', w);
                UI.weather(w);
            } catch (e) { Log.err('WEATHER', e); }
        }, function (e) { Log.err('WEATHER', e); });
    }

    // ---------------------------------------------------------------- page / background
    function loadPage() {
        var live = Store.get('bg_mode') === 'live';
        UI.show($('page'), live);
        UI.show($('board'), !live);
        if (live) {
            $('page').src = Store.get('url');
            st.pageLoadedAt = Date.now();
        } else $('page').src = 'about:blank';
    }

    // ---------------------------------------------------------------- alarms: bring the app forward for each event
    function scheduleAlarms() {
        var list = [], now = Date.now();
        var t = st.pd && st.pd.times;
        if (t && Store.get('adhan_on') && Store.get('adhan_autoopen')) {
            for (var k = 0; k < 5; k++) {
                if (!(Store.get('adhan_mask') & (1 << k))) continue;
                var at = C.nextPrayer(t, k, now + 90000) - 60000;
                list.push({at: at, kind: 'adhan', arg: k});
            }
        }
        if (Store.get('adhan_autoopen')) {
            allItems().forEach(function (o) {
                var n = C.itemNext(o, t, now + 60000);
                if (n && n - now < 2 * C.DAY) list.push({at: n - 30000, kind: 'item', arg: o.id});
            });
        }
        var ta = Store.get('alarm_test_at');
        if (ta && ta > now) list.push({at: ta - 15000, kind: 'test', arg: 0});
        list = list.filter(function (a) { return a.at > now + 5000; });
        var n = TV.setAlarms(list);
        if (TV.tizen) Log.info('ALARM', n + ' alarm(s) set');
    }

    // ---------------------------------------------------------------- schedule items (Quran + adhkar)
    function azkarItems() {
        var r = [];
        if (Store.get('azk_m_on')) r.push({id: 9000001, z: 'ms', zt: 'أذكار الصباح', t: 'post', p: 0, h: Store.get('azk_m_off'), d: 127, on: true});
        if (Store.get('azk_e_on')) r.push({id: 9000002, z: 'ms', zt: 'أذكار المساء', t: 'post', p: 2, h: Store.get('azk_e_off'), d: 127, on: true});
        if (Store.get('azk_s_on')) r.push({id: 9000003, z: 'sleep', zt: 'أذكار النوم', t: 'post', p: 4, h: Store.get('azk_s_off'), d: 127, on: true});
        return r;
    }

    function allItems() {
        var q = Store.get('quran_on') ? (Store.get('quran_items') || []).filter(function (o) { return o.on !== false; }) : [];
        return azkarItems().concat(q);
    }

    function checkItems(now) {
        var t = st.pd && st.pd.times;
        var d = new Date(now), m = d.getHours() * 60 + d.getMinutes();
        allItems().forEach(function (o) {
            var im = C.itemMinute(o, t);
            if (im < 0 || im !== m || !((o.d === undefined ? 127 : o.d) & (1 << d.getDay()))) return;
            var key = o.id + '@' + d.toDateString() + '@' + m;
            if (st.itemDone[key] || Store.get('item_last') === key) return;
            if (Player.busy()) return;               // adhan / another reading first; retried next tick within the minute
            st.itemDone[key] = 1;
            Store.set('item_last', key);
            if (o.z) Player.azkar(o, false); else Player.quran(o, false);
        });
    }

    // ---------------------------------------------------------------- adhan trigger
    function checkAdhan(now) {
        var t = st.pd && st.pd.times;
        if (!t) return;
        var lead = Math.max(0, Math.min(10, Store.get('adhan_pre_secs'))) * 1000;
        for (var k = 0; k < 5; k++) {
            var at = C.atMinute(t[k], now);
            if (now >= at - lead && now < at + 120000) {
                if (Player.mode === 'ann' || Player.mode === 'adhan' || Player.mode === 'dua') return;
                if (!Player.claim(k, at)) continue;
                if (at - now > 400) Player.announce(k, at, false); else Player.adhan(k, false);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- occasions: reminder the evening before
    var occCheckAt = 0;
    function occRemind(now) {
        if (now - occCheckAt < 60000 || !Store.get('occ_rem') || !st.pd) return;
        occCheckAt = now;
        var t = st.pd.times, d = new Date(now), m = d.getHours() * 60 + d.getMinutes();
        if (m < t[3] + 5 || m > t[3] + 240) return;
        var tm = new Date(now + C.DAY), h = C.gregToHijri(tm, App.hijriAdj()), msgs = [];
        D.OCC.forEach(function (o) { if (Store.get('occ_' + o[0]) && h[1] === o[2] && h[2] === o[3]) msgs.push([o[0], o[4]]); });
        if (Store.get('occ_ashura') && h[1] === 1 && h[2] === 9) msgs.push(['tasua', 'غداً تاسوعاء — يُستحب صيامه مع عاشوراء']);
        if (Store.get('occ_white') && h[2] === 13) msgs.push(['white', 'غداً أول الأيام البيض (١٣–١٤–١٥) — يُستحب صيامها']);
        if (h[1] === 9 && h[2] === 1 && Store.get('cd_ramadan')) msgs.push(['ramadan', 'غداً أول رمضان حسب التقويم — تأكّد من إعلان رؤية الهلال']);
        var dow = tm.getDay();
        if (Store.get('occ_monthu') && (dow === 1 || dow === 4)) msgs.push(['monthu', 'غداً ' + (dow === 1 ? 'الاثنين' : 'الخميس') + ' — يُستحب صيامه']);
        var day = d.toDateString();
        for (var i = 0; i < msgs.length; i++) {
            var key = day + msgs[i][0];
            if (Store.get('occ_shown_' + msgs[i][0]) === key) continue;
            Store.set('occ_shown_' + msgs[i][0], key);
            UI.bubble(msgs[i][1], 90000);
            return;
        }
    }

    // ---------------------------------------------------------------- screen saver stages, pixel shift, night dimming
    function applyStage(s) {
        if (s === st.stage) return;
        st.stage = s;
        $('widgets').classList[s >= 1 ? 'add' : 'remove']('off');
        if (s >= 1) hideStrip();
        $('dim').style.opacity = s === 2 ? 0.65 : s >= 3 ? 1 : 0;
    }

    function saverTick(now) {
        if (Player.busy() || Menu.isOpen()) { applyStage(0); return; }
        var idle = (now - st.lastInput) / 60000, s = 0;
        for (var i = 0; i < 3; i++) {
            var m = Store.get('st_' + i);
            if (m > 0 && idle >= m) s = i + 1;
        }
        if (s > 1 && C.nearAdhan(st.pd && st.pd.times, now)) s = 1;     // never dark around an adhan
        applyStage(s);
        // night dimming
        var target = 0;
        if (Store.get('nd_on') && !Player.busy() && now > st.nightLiftUntil && st.pd &&
            C.inNight(st.pd.times, new Date(now), Store.get('nd_after'), Store.get('nd_before'))) {
            target = Math.max(10, Math.min(90, Store.get('nd_level'))) / 100;
        }
        $('night').style.opacity = target;
    }

    function pixelShift() {
        if (!Store.get('shift_on')) { st.shiftI = 0; } else st.shiftI = (st.shiftI + 1) % SHIFTS.length;
        var s = SHIFTS[st.shiftI];
        var tr = 'translate(' + s[0] * 1.5 + 'px,' + s[1] * 1.5 + 'px)';
        $('widgets').style.transform = tr;
        $('bg').style.transform = tr;
    }

    // ---------------------------------------------------------------- bottom strip
    function buildTiles() {
        var t = [
            {ic: '⚙', name: 'الإعدادات', act: showSettings},
            {ic: '۞', name: 'استمع للقرآن', act: quranNow},
            {ic: '❁', name: 'الأذكار', act: azkarNow},
            {ic: '◷', name: 'أوقات اليوم', act: showStatus},
            {ic: '◴', name: 'تجربة الفتح التلقائي', act: alarmTest},
            {ic: '↻', name: 'تحديث الأوقات', act: function () { loadPage(); fetchPrayer(); fetchWeather(); UI.bubble('جاري التحديث…'); }}
        ];
        (Store.get('fav_apps') || []).forEach(function (a) {
            t.push({img: a.icon, name: a.name, app: a.id, act: function () { TV.launch(a.id); }});
        });
        st.tiles = t;
        var h = '';
        t.forEach(function (x, i) {
            h += '<div class="tile' + (i === st.tileSel ? ' focus' : '') + (i === st.moving ? ' moving' : '') + '">'
                + (x.img ? '<img src="' + UI.esc(x.img) + '" onerror="this.style.display=\'none\'">' : '<div class="ic">' + x.ic + '</div>')
                + '<div>' + UI.esc(x.name) + '</div></div>';
        });
        $('tiles').innerHTML = h;
        var f = $('tiles').children[st.tileSel];
        if (f) $('tiles').scrollLeft = Math.max(0, f.offsetLeft - 600);
        $('stripHint').textContent = st.moving >= 0 ? 'وضع التحريك: يمين/يسار للتحريك • OK للتثبيت'
            : 'OK: فتح   •   OK مطوّلة على تطبيق: تحريك/إزالة   •   الأحمر: الإعدادات   •   الأخضر: القرآن   •   الأصفر: الأذكار';
    }

    var stripTimer = 0;
    function showStrip() {
        if (!st.stripOn) st.stripAt = Date.now();
        st.stripOn = true;
        if (st.tileSel >= st.tiles.length) st.tileSel = 0;
        buildTiles();
        UI.show($('strip'), true);
        document.body.classList.add('strip-on');
        clearTimeout(stripTimer);
        stripTimer = setTimeout(hideStrip, 25000);
    }

    function hideStrip() {
        st.stripOn = false;
        st.moving = -1;
        UI.show($('strip'), false);
        document.body.classList.remove('strip-on');
    }

    var okDownAt = 0, okLong = false;
    function stripKey(code, repeat) {
        clearTimeout(stripTimer);
        stripTimer = setTimeout(hideStrip, 25000);
        var n = st.tiles.length;
        var favStart = 6;              // favourite apps sit between the fixed tiles and "+"
        if (code === K.LEFT || code === K.RIGHT) {
            var dir = code === K.LEFT ? 1 : -1;        // RTL row: left moves forward
            if (st.moving >= 0) {
                var favs = Store.get('fav_apps').slice(), i = st.moving - favStart, j = i + dir;
                if (j >= 0 && j < favs.length) {
                    var x = favs[i]; favs[i] = favs[j]; favs[j] = x;
                    Store.set('fav_apps', favs);
                    st.moving += dir; st.tileSel = st.moving;
                }
            } else st.tileSel = Math.max(0, Math.min(n - 1, st.tileSel + dir));
            buildTiles();
            return true;
        }
        if (code === K.OK) {
            if (st.moving >= 0) { st.moving = -1; buildTiles(); return true; }
            if (repeat) {
                if (!okLong && Date.now() - okDownAt > 700) {
                    okLong = true;
                    var tl = st.tiles[st.tileSel];
                    if (tl && tl.app) appMenu(st.tileSel - favStart);
                }
                return true;
            }
            return true;                                // the action runs on key up (so a long press can be told apart)
        }
        if (code === K.UP || code === K.BACK || code === K.ESC) { hideStrip(); return true; }
        return false;
    }

    function appMenu(i) {
        var favs = Store.get('fav_apps');
        var a = favs[i];
        if (!a) return;
        Menu.open(a.name, [
            {label: 'فتح', act: function () { Menu.close(); TV.launch(a.id); }},
            {label: 'تحريك', act: function () { Menu.close(); st.moving = 6 + i; st.tileSel = st.moving; showStrip(); }},
            {label: 'إزالة من المفضلة', act: function () {
                Store.set('fav_apps', favs.filter(function (x) { return x.id !== a.id; }));
                Menu.close(); st.tileSel = 0; showStrip();
            }},
            {label: 'إلغاء', act: Menu.close}
        ]);
    }

    // ---------------------------------------------------------------- keys
    function onKey(e) {
        var code = e.keyCode;
        var now = Date.now();
        var wasIdle = st.stage > 0;
        st.lastInput = now;
        if (code === K.OK && !e.repeat) { okDownAt = now; okLong = false; }
        // night dimming lifts for a while after any key
        if ($('night').style.opacity > 0) { st.nightLiftUntil = now + Store.get('nd_lift') * 60000; $('night').style.opacity = 0; }
        if (Menu.key(code)) { e.preventDefault(); return; }
        if (Player.key(code)) { e.preventDefault(); return; }
        if (wasIdle) { applyStage(0); e.preventDefault(); return; }           // the first press only wakes
        if (st.stripOn && stripKey(code, e.repeat)) { e.preventDefault(); return; }
        switch (code) {
            case 403: showSettings(); break;                                 // red
            case 404: quranNow(); break;                                     // green
            case 405: azkarNow(); break;                                     // yellow
            case 406: loadPage(); fetchPrayer(); UI.bubble('جاري تحديث الصفحة…'); break;   // blue
            case 457: showStatus(); break;                                   // info
            case K.BACK:
            case K.ESC:
                if (now - st.backAt < 2500) { st.backAt = 0; UI.hideBubble(); TV.hide(); }
                else { st.backAt = now; UI.bubble('اضغط رجوع مرة أخرى لإخفاء التطبيق (يبقى يعمل للأذان)'); }
                break;
            case K.LEFT: case K.RIGHT: case K.UP: case K.DOWN: case K.OK:
                showStrip();
                break;
            default:
                return;
        }
        e.preventDefault();
    }

    function onKeyUp(e) {
        if (e.keyCode !== K.OK || !st.stripOn || Menu.isOpen() || Player.busy()) return;
        if (okLong) { okLong = false; return; }
        if (st.moving >= 0 || okDownAt <= (st.stripAt || 0)) return;
        var t = st.tiles[st.tileSel];
        if (t && Date.now() - okDownAt < 700) { App.click(); t.act(); }
    }

    // ---------------------------------------------------------------- settings
    function onOff(k) { return function () { return Store.get(k) ? 'مفعّل' : 'متوقف'; }; }
    function tog(label, k, after) { return {label: label, value: onOff(k), act: function () { Store.toggle(k); if (after) after(); }}; }
    function num(label, k, min, max, step, unit, back, after) {
        return {label: label, value: function () { return Store.get(k) + (unit || ''); },
            act: function () { Menu.number(label, k, min, max, step, unit, back, after); }};
    }

    function showSettings() {
        hideStrip();
        var back = showSettings;
        Menu.open('إعدادات Mawaqit Home', [
            {label: 'الأذان والدعاء', act: function () { showAdhan(); }},
            {label: 'وضع الإقامة', act: function () { showIqama(); }},
            {label: 'الأذكار', act: function () { showAzkar(); }},
            {label: 'القرآن الكريم', act: function () { showQuran(); }},
            {label: 'الصفحة والعرض', act: function () { showDisplay(); }},
            {label: 'العدّادات والمناسبات', act: function () { showCountdown(); }},
            {label: 'حماية الشاشة والتعتيم الليلي', act: function () { showSaver(); }},
            {label: 'الطقس والموقع', act: function () { showWeather(); }},
            {label: 'فحص أوقات الصلاة والتنبيهات', act: showStatus},
            {label: 'نسخ احتياطي واستعادة', act: showBackup},
            {label: 'سجل الأحداث', act: function () { Menu.info('سجل الأحداث', Log.lines().slice(-80).reverse().join('\n') || '—', back, true); }},
            {label: 'حول التطبيق', act: showAbout},
            {label: 'إغلاق', act: Menu.close}
        ], Menu.close);
    }

    /** Sound chooser: library, bundled, custom URL; plays a short preview. */
    function pickSound(title, key, kind, allowNone, back) {
        var cat = kind === 'dua' ? D.DUA_CATALOG : D.ADHAN_CATALOG;
        var cur = Store.get(key), fx = $('aFx');
        var items = [];
        if (allowNone) items.push({label: (cur ? '○ ' : '● ') + (allowNone === true ? 'بدون' : allowNone), act: function () { Store.set(key, ''); fx.pause(); back(); }});
        cat.forEach(function (c) {
            items.push({
                label: (cur === c[0] ? '● ' : '○ ') + c[1] + (D.BUNDLED[c[0]] ? '' : '  (من الإنترنت)'),
                act: function () { Store.set(key, c[0]); fx.pause(); back(); },
                lr: function () { fx.src = Player.soundUrl(c[0]); fx.volume = 0.6; fx.play(); }
            });
        });
        items.push({label: 'رابط ملف صوت مخصص (https)…', act: function () {
            Menu.text('رابط ملف الصوت المباشر', /^https?:/.test(cur) ? cur : 'https://', function (v) {
                if (/^https?:\/\/.+/.test(v)) Store.set(key, v);
                back();
            }, back);
        }});
        Menu.open(title, items, function () { fx.pause(); back(); }, 0, 'OK: اختيار   •   يمين/يسار: تجربة الصوت   •   رجوع');
    }

    function showAdhan() {
        var back = showAdhan;
        var items = [
            tog('الأذان', 'adhan_on', scheduleAlarms),
            {label: 'صوت الأذان', value: function () { return Player.soundLabel(Store.get('adhan_url')); }, act: function () { pickSound('صوت الأذان', 'adhan_url', 'adhan', false, back); }},
            {label: 'صوت أذان الفجر', value: function () { return Store.get('adhan_fajr_url') ? Player.soundLabel(Store.get('adhan_fajr_url')) : 'نفس الأذان'; },
                act: function () { pickSound('صوت أذان الفجر', 'adhan_fajr_url', 'adhan', 'نفس صوت الأذان', back); }},
            {label: 'صوت أذان الجمعة', value: function () { return Store.get('adhan_fri_url') ? Player.soundLabel(Store.get('adhan_fri_url')) : 'نفس الأذان'; },
                act: function () { pickSound('صوت أذان الجمعة', 'adhan_fri_url', 'adhan', 'نفس صوت الأذان', back); }}
        ];
        [1, 2, 3, 4].forEach(function (k) {
            items.push({label: 'صوت أذان ' + D.PRAYERS[k], value: function () { return Store.get('adhan_p' + k) ? Player.soundLabel(Store.get('adhan_p' + k)) : 'نفس الأذان'; },
                act: function () { pickSound('صوت أذان ' + D.PRAYERS[k], 'adhan_p' + k, 'adhan', 'نفس صوت الأذان', back); }});
        });
        items.push({label: 'الصلوات التي يُرفع لها الأذان', value: function () { return maskNames(Store.get('adhan_mask')); },
            act: function () { pickMask('الصلوات التي يُرفع لها الأذان', 'adhan_mask', back); }});
        items.push(num('مستوى الصوت', 'adhan_vol', 5, 100, 5, '%', back));
        items.push(num('صوت الفجر (نسبة من المستوى)', 'adhan_vol_fajr', 10, 100, 5, '%', back));
        items.push(num('إعلان «سيُرفع الآن الأذان» قبل الأذان بـ', 'adhan_pre_secs', 0, 10, 1, ' ث', back));
        items.push(tog('عرض دعاء ما بعد الأذان', 'adhan_dua_show'));
        items.push({label: 'صوت الدعاء', value: function () { return Player.soundLabel(Store.get('adhan_dua_url')); },
            act: function () { pickSound('صوت دعاء ما بعد الأذان', 'adhan_dua_url', 'dua', 'نص فقط بدون صوت', back); }});
        items.push(num('مدة عرض الدعاء (بدون صوت)', 'adhan_dua_secs', 5, 120, 5, ' ث', back));
        items.push(num('انتظار بعد الدعاء', 'adhan_wait', 0, 60, 1, ' ث', back));
        items.push(tog('فتح التطبيق تلقائياً وقت الأذان (التلفزيون يعمل)', 'adhan_autoopen', scheduleAlarms));
        items.push(tog('الرجوع لما كان يُعرض بعد الأذان', 'adhan_return'));
        items.push(num('شارة العدّ قبل الأذان: تظهر قبل', 'pre_min', 1, 120, 1, ' د', back));
        items.push(tog('شارة العدّ قبل الأذان', 'pre_on'));
        items.push({label: 'تجربة الفتح التلقائي: أذان تجريبي بعد دقيقتين', act: alarmTest});
        D.PRAYERS.forEach(function (p, k) {
            items.push({label: 'تجربة أذان ' + p, act: function () { Menu.close(); Player.adhan(k, true); }});
        });
        Menu.open('الأذان والدعاء', items, showSettings);
    }

    /** Hide the app and let the Tizen alarm bring it back in 2 minutes with a test adhan. */
    function alarmTest() {
        var at = Date.now() + 120000;
        Store.set('alarm_test_at', at);
        scheduleAlarms();
        Menu.close();
        hideStrip();
        Log.info('ALARM', 'test at ' + new Date(at).toTimeString().slice(0, 8));
        if (!TV.tizen) { UI.bubble('هذه التجربة تعمل على التلفزيون فقط', 4000); return; }
        UI.bubble('سيُغلق التطبيق الآن. افتح قناة أو تطبيقاً آخر، وخلال دقيقتين يجب أن يظهر التطبيق وحده ويرفع أذاناً تجريبياً.', 0);
        setTimeout(function () { UI.hideBubble(); TV.hide(); }, 6000);
    }

    function checkAlarmTest(now) {
        var at = Store.get('alarm_test_at');
        if (!at || now < at) return;
        Store.set('alarm_test_at', 0);
        var ok = st.alarmAt > 0 && now - st.alarmAt < 5 * 60000;
        Log.info('ALARM', 'test due; brought forward by the alarm: ' + ok);
        if (at < now - 10 * 60000) return;                  // much too late: skip silently
        if (!Player.busy()) Player.adhan(1, true);
        UI.bubble(ok ? 'نجحت التجربة: المنبّه فتح التطبيق في وقته' : 'لم يفتح المنبّه التطبيق (التطبيق كان مفتوحاً أصلاً أو التلفزيون لا يدعم المنبّه)', 10000);
    }

    function maskNames(m) {
        var r = D.PRAYERS.filter(function (p, k) { return m & (1 << k); });
        return r.length === 5 ? 'كل الصلوات' : r.length ? r.join('، ') : 'لا شيء';
    }

    function pickMask(title, key, back) {
        var items = D.PRAYERS.map(function (p, k) {
            return {label: p, value: function () { return Store.get(key) & (1 << k) ? '✓' : '✗'; },
                act: function () { Store.set(key, Store.get(key) ^ (1 << k)); scheduleAlarms(); }};
        });
        items.push({label: 'تم', act: back});
        Menu.open(title, items, back);
    }

    function showIqama() {
        var back = showIqama;
        var items = [
            tog('وضع الإقامة (عدّاد بعد الأذان)', 'iq_on'),
            {label: 'وقت الإقامة', value: function () { return Store.get('iq_src') === 'mosque' ? 'من المسجد (Mawaqit)' : 'يدوي (دقائق بعد الأذان)'; },
                act: function () { Store.set('iq_src', Store.get('iq_src') === 'mosque' ? 'manual' : 'mosque'); }}
        ];
        D.PRAYERS.forEach(function (p, k) {
            items.push(num(p + ': الإقامة بعد الأذان بـ (يدوي/احتياطي)', 'iq_' + k, 0, 60, 1, ' د', back));
        });
        items.push(num('مدّة الصلاة بعد الإقامة', 'iq_pray', 1, 60, 1, ' د', back));
        items.push(tog('بدون عدّاد يوم الجمعة (الخطبة)', 'iq_skip_fri'));
        items.push(tog('الأذكار بعد الصلاة تلقائياً', 'iq_azk'));
        Menu.open('وضع الإقامة', items, showSettings);
    }

    function showAzkar() {
        var back = showAzkar;
        Menu.open('الأذكار', [
            tog('أذكار الصباح (بعد الفجر)', 'azk_m_on', scheduleAlarms),
            num('أذكار الصباح بعد الفجر بـ', 'azk_m_off', 0, 300, 5, ' د', back, scheduleAlarms),
            tog('أذكار المساء (بعد العصر)', 'azk_e_on', scheduleAlarms),
            num('أذكار المساء بعد العصر بـ', 'azk_e_off', 0, 300, 5, ' د', back, scheduleAlarms),
            tog('أذكار النوم (بعد العشاء)', 'azk_s_on', scheduleAlarms),
            num('أذكار النوم بعد العشاء بـ', 'azk_s_off', 0, 400, 5, ' د', back, scheduleAlarms),
            num('أقصى تكرار للذكر الواحد', 'azk_rep', 1, 100, 1, '', back),
            num('فاصل بين الأذكار', 'azk_gap', 0, 30, 1, ' ث', back),
            {label: 'الرجوع لما كان يُعرض بعد الانتهاء', value: function () { return Store.get('quran_after') === 1 ? 'نعم' : 'لا'; },
                act: function () { Store.set('quran_after', Store.get('quran_after') === 1 ? 0 : 1); }},
            {label: 'استمع الآن: أذكار الصباح والمساء', act: function () { Menu.close(); Player.azkar({z: 'ms', zt: 'أذكار الصباح والمساء'}, true); }},
            {label: 'استمع الآن: الأذكار بعد الصلاة', act: function () { Menu.close(); Player.azkar({z: 'after', zt: 'الأذكار بعد السلام من الصلاة'}, true); }},
            {label: 'استمع الآن: أذكار النوم', act: function () { Menu.close(); Player.azkar({z: 'sleep', zt: 'أذكار النوم'}, true); }}
        ], showSettings);
    }

    function azkarNow() {
        var h = new Date().getHours();
        var o = h >= 19 || h < 3 ? {z: 'sleep', zt: 'أذكار النوم'} : {z: 'ms', zt: h < 12 ? 'أذكار الصباح' : 'أذكار المساء'};
        Menu.close(); hideStrip();
        Player.azkar(o, true);
    }

    // ---- Quran
    function reciterName(k) { return (D.RECITERS.filter(function (r) { return r[0] === k; })[0] || [0, k || 'الافتراضي'])[1]; }

    function quranNow() {
        hideStrip();
        var last = Store.get('q_now_s') || 18;
        Menu.choice('استمع الآن — اختر السورة', D.SURAHS.map(function (s, i) { return (i + 1) + '. ' + s; }), last - 1, function (i) {
            Store.set('q_now_s', i + 1);
            Menu.close();
            Player.quran({s: i + 1, a: 0, b: 0, r: ''}, true);
        }, Menu.close);
    }

    function whenLabel(o) {
        if (o.t === 'fix') return 'الساعة ' + C.hm(o.h);
        return (o.t === 'pre' ? 'قبل ' : 'بعد ') + D.PRAYERS[o.p] + ' بـ ' + o.h + ' د';
    }

    function daysLabel(m) {
        if (m === 127) return 'كل يوم';
        return D.DAY_NAMES.filter(function (d, i) { return m & (1 << i); }).join('، ') || 'لا يوم';
    }

    function saveItem(o) {
        var ar = (Store.get('quran_items') || []).filter(function (x) { return x.id !== o.id; });
        ar.push(o);
        Store.set('quran_items', ar);
        scheduleAlarms();
    }

    function showQuran() {
        var back = showQuran;
        var items = [
            {label: 'استمع الآن', act: quranNow},
            tog('القراءة المجدولة', 'quran_on', scheduleAlarms),
            {label: 'القارئ الافتراضي', value: function () { return reciterName(Store.get('q_reciter')); },
                act: function () { pickReciter(Store.get('q_reciter'), function (k) { Store.set('q_reciter', k); back(); }, back); }},
            num('حجم خط الآيات', 'q_size', 50, 160, 5, '%', back),
            {label: '+ إضافة قراءة مجدولة', act: function () {
                editItem({id: Date.now(), s: 18, a: 0, b: 0, r: '', t: 'pre', p: 1, h: 30, d: 32, on: true}, true);
            }}
        ];
        (Store.get('quran_items') || []).forEach(function (o) {
            items.push({label: (o.on === false ? '⏸ ' : '') + 'سورة ' + D.SURAHS[o.s - 1] + (o.a || o.b ? ' (' + (o.a || 1) + '–' + (o.b || 'النهاية') + ')' : ''),
                value: whenLabel(o) + ' • ' + daysLabel(o.d), act: function () { editItem(o, false); }});
        });
        Menu.open('القرآن الكريم', items, showSettings);
    }

    function pickReciter(cur, ok, back) {
        Menu.choice('القارئ', D.RECITERS.map(function (r) { return r[1]; }),
            Math.max(0, D.RECITERS.map(function (r) { return r[0]; }).indexOf(cur)), function (i) { ok(D.RECITERS[i][0]); }, back);
    }

    function editItem(o, isNew) {
        var back = function () { editItem(o, isNew); };
        var ints = function (k, t, min, max, unit) {
            return {label: t, value: function () { return o[k] + (unit || ''); }, lr: function (d) { o[k] = Math.max(min, Math.min(max, o[k] + d)); Menu.refresh(); },
                act: function () { Store.set('_tmp', o[k]); Menu.number(t, '_tmp', min, max, 1, unit, back, function (v) { o[k] = v; }); }};
        };
        var items = [
            {label: 'السورة', value: function () { return o.s + '. ' + D.SURAHS[o.s - 1]; }, act: function () {
                Menu.choice('السورة', D.SURAHS.map(function (s, i) { return (i + 1) + '. ' + s; }), o.s - 1, function (i) { o.s = i + 1; o.a = 0; o.b = 0; back(); }, back);
            }},
            ints('من الآية (0 = البداية)', 'a', 0, 286),
            ints('إلى الآية (0 = النهاية)', 'b', 0, 286),
            {label: 'القارئ', value: function () { return o.r ? reciterName(o.r) : 'الافتراضي'; }, act: function () { pickReciter(o.r, function (k) { o.r = k; back(); }, back); }},
            {label: 'نوع التوقيت', value: function () { return o.t === 'fix' ? 'ساعة محددة' : o.t === 'pre' ? 'قبل صلاة' : 'بعد صلاة'; },
                act: function () { o.t = o.t === 'fix' ? 'pre' : o.t === 'pre' ? 'post' : 'fix'; if (o.t === 'fix') o.h = 21 * 60; else o.h = 30; }},
            {label: 'الصلاة', value: function () { return o.t === 'fix' ? '—' : D.PRAYERS[o.p]; }, act: function () { o.p = (o.p + 1) % 5; }},
            {label: 'الوقت', value: function () { return o.t === 'fix' ? C.hm(o.h) : o.h + ' د'; },
                lr: function (d) { o.h = o.t === 'fix' ? (o.h + d * 5 + 1440) % 1440 : Math.max(0, Math.min(600, o.h + d * 5)); Menu.refresh(); },
                act: function () {
                    if (o.t === 'fix') {
                        Menu.text('الوقت (مثل 21:30)', C.hm(o.h), function (v) { var m = C.parseHm(v); if (m >= 0) o.h = m; back(); }, back);
                    } else { Store.set('_tmp', o.h); Menu.number('دقائق', '_tmp', 0, 600, 5, ' د', back, function (v) { o.h = v; }); }
                }},
            {label: 'الأيام', value: function () { return daysLabel(o.d); }, act: function () {
                var di = D.DAY_NAMES.map(function (n, i) {
                    return {label: n, value: function () { return o.d & (1 << i) ? '✓' : '✗'; }, act: function () { o.d ^= (1 << i); }};
                });
                di.push({label: 'كل يوم', act: function () { o.d = 127; }});
                di.push({label: 'تم', act: back});
                Menu.open('الأيام', di, back);
            }},
            {label: 'مفعّلة', value: function () { return o.on !== false ? 'نعم' : 'لا'; }, act: function () { o.on = o.on === false; }},
            {label: 'حفظ', act: function () { saveItem(o); showQuran(); }},
            {label: 'تجربة الآن', act: function () { Menu.close(); Player.quran(o, true); }}
        ];
        if (!isNew) items.push({label: 'حذف', act: function () {
            Store.set('quran_items', (Store.get('quran_items') || []).filter(function (x) { return x.id !== o.id; }));
            scheduleAlarms();
            showQuran();
        }});
        items.push({label: 'رجوع بدون حفظ', act: showQuran});
        Menu.open(isNew ? 'قراءة جديدة' : 'قراءة مجدولة', items, showQuran, 0, 'OK: تغيير   •   يمين/يسار: تعديل سريع للأرقام');
    }

    function showDisplay() {
        var back = showDisplay;
        var posItem = function (id, name) {
            return {label: 'موضع ' + name, value: function () {
                var p = Store.get('pos_' + id);
                return (UI.POS.filter(function (x) { return x[0] === p; })[0] || [0, 'الافتراضي'])[1];
            }, act: function () {
                Menu.choice('موضع ' + name, UI.POS.map(function (p) { return p[1]; }),
                    UI.POS.map(function (p) { return p[0]; }).indexOf(Store.get('pos_' + id)), function (i) {
                        Store.set('pos_' + id, UI.POS[i][0]); UI.placeAll(); back();
                    }, back);
            }};
        };
        Menu.open('الصفحة والعرض', [
            {label: 'رابط صفحة المسجد (Mawaqit)', value: function () { return Store.get('url').replace(/^https:\/\/(www\.)?mawaqit\.net\//, ''); },
                act: function () {
                    Menu.text('رابط صفحة المواقيت', Store.get('url'), function (v) {
                        if (/^https:\/\//.test(v)) { Store.set('url', v); Store.cachePut('conf', null); st.conf = null; loadPage(); fetchPrayer(); }
                        else UI.bubble('الرابط لازم يبدأ بـ https://');
                        back();
                    }, back, 'مثال: https://mawaqit.net/ar/اسم-المسجد');
                }},
            {label: 'الخلفية', value: function () { return Store.get('bg_mode') === 'live' ? 'صفحة Mawaqit (قد يمنعها الموقع)' : 'لوحة الأوقات'; },
                act: function () { Store.set('bg_mode', Store.get('bg_mode') === 'live' ? 'own' : 'live'); UI.placeAll(); loadPage(); }},
            {label: 'تحديث الصفحة الآن', act: function () { loadPage(); fetchPrayer(); UI.bubble('جاري التحديث…'); }},
            num('إعادة تحميل الصفحة كل', 'reload_h', 1, 24, 1, ' س', back),
            tog('الساعة والتاريخ', 'clock_on', UI.clock),
            tog('اسم الجهاز بأعلى الشاشة', 'dev_name', UI.devName),
            posItem('clock', 'الساعة'),
            tog('بطاقة الطقس', 'w_on', function () { UI.weather(st.weather); }),
            posItem('weather', 'الطقس'),
            tog('بطاقة العدّادات', 'cd_on'),
            posItem('cd', 'العدّادات'),
            tog('بطاقة القمر', 'moon_on', function () { UI.moon(true); }),
            posItem('moon', 'القمر'),
            num('حجم القمر', 'moon_size', 40, 250, 10, '%', back, function () { UI.moon(true); }),
            num('توهّج القمر', 'moon_glow', 0, 100, 5, '%', back, function () { UI.moon(true); }),
            posItem('pre', 'شارة ما قبل الأذان'),
            tog('عدّ بالثواني في الشارة', 'pre_secs'),
            num('حجم البطاقات', 'ui_size', 60, 160, 5, '%', back, UI.placeAll),
            tog('صوت النقر', 'sounds_click')
        ], showSettings);
    }

    function showCountdown() {
        var back = showCountdown;
        var items = [
            tog('رمضان', 'cd_ramadan'), tog('عيد الفطر', 'cd_fitr'), tog('عيد الأضحى', 'cd_adha'),
            tog('باقي للفجر', 'cd_fajr'), tog('باقي للمغرب', 'cd_maghrib'),
            tog('الفجر/المغرب في رمضان فقط', 'cd_pray_ramadan'),
            tog('صفوف المناسبات الهجرية', 'occ_rows'),
            num('تظهر المناسبة قبلها بـ', 'occ_win', 1, 60, 1, ' يوم', back)
        ];
        D.OCC.forEach(function (o) { items.push(tog(o[1].replace('باقي على ', ''), 'occ_' + o[0])); });
        items.push(tog('الأيام البيض', 'occ_white'));
        items.push(tog('تذكير مساء اليوم السابق (بعد المغرب)', 'occ_rem'));
        items.push(tog('تذكير صيام الاثنين والخميس', 'occ_monthu'));
        items.push({label: 'تصحيح التاريخ الهجري', value: function () {
            return Store.get('hijri_auto') && st.pd && st.pd.hijriAdj !== null ? 'من المسجد (' + st.pd.hijriAdj + ')' : String(Store.get('hijri_adj'));
        }, act: function () {
            Menu.choice('تصحيح التاريخ الهجري', ['من إعدادات المسجد (تلقائي)', '-2', '-1', '0', '+1', '+2'],
                Store.get('hijri_auto') ? 0 : Store.get('hijri_adj') + 3, function (i) {
                    Store.set('hijri_auto', i === 0);
                    if (i > 0) Store.set('hijri_adj', i - 3);
                    back();
                }, back);
        }});
        items.push({label: '+ إضافة عدّاد لمناسبة خاصة', act: function () {
            Menu.text('اسم المناسبة', '', function (t) {
                if (!t) { back(); return; }
                Menu.text('التاريخ والوقت (YYYY-MM-DD HH:MM)', new Date(Date.now() + 7 * C.DAY).toISOString().slice(0, 10) + ' 00:00', function (v) {
                    var m = /^(\d{4})-(\d{1,2})-(\d{1,2})(?:\s+(\d{1,2}):(\d{2}))?/.exec(v);
                    if (m) {
                        var ev = Store.get('cd_events').slice();
                        ev.push({id: Date.now(), t: t, ts: new Date(+m[1], +m[2] - 1, +m[3], +(m[4] || 0), +(m[5] || 0)).getTime(), on: true});
                        Store.set('cd_events', ev);
                    } else UI.bubble('صيغة التاريخ غير صحيحة');
                    back();
                }, back);
            }, back);
        }});
        (Store.get('cd_events') || []).forEach(function (e) {
            items.push({label: 'حذف: ' + e.t, value: new Date(e.ts).toLocaleDateString(), act: function () {
                Store.set('cd_events', Store.get('cd_events').filter(function (x) { return x.id !== e.id; }));
                back();
            }});
        });
        Menu.open('العدّادات والمناسبات', items, showSettings);
    }

    function showSaver() {
        var back = showSaver;
        Menu.open('حماية الشاشة والتعتيم الليلي', [
            {label: 'بدون ضغط أي زر:', info: true},
            num('إخفاء البطاقات بعد', 'st_0', 0, 120, 1, ' د', back),
            num('تعتيم الشاشة بعد', 'st_1', 0, 120, 1, ' د', back),
            num('شاشة سوداء بعد (الصفحة والأذان يعملان خلفها)', 'st_2', 0, 240, 1, ' د', back),
            {label: 'حول كل أذان (5 د قبله إلى 20 د بعده) لا تعتيم ولا سواد. 0 = أبداً.', info: true},
            tog('تحريك بكسل كل دقيقة (حماية من الحرق)', 'shift_on'),
            tog('التعتيم الليلي التلقائي', 'nd_on'),
            num('مقدار التعتيم الليلي', 'nd_level', 10, 90, 5, '%', back),
            num('يبدأ بعد أذان العشاء بـ', 'nd_after', 0, 360, 10, ' د', back),
            num('ينتهي قبل أذان الفجر بـ', 'nd_before', 0, 240, 10, ' د', back),
            num('عند ضغط زر يرتفع التعتيم لمدّة', 'nd_lift', 1, 60, 1, ' د', back)
        ], showSettings);
    }

    function showWeather() {
        var back = showWeather;
        Menu.open('الطقس والموقع', [
            tog('بطاقة الطقس', 'w_on', function () { UI.weather(st.weather); }),
            {label: 'الموقع', value: function () {
                return Store.get('w_lat') !== null ? Store.get('w_city') || (Store.get('w_lat') + ', ' + Store.get('w_lon')) : 'تلقائي (' + (location().city || 'المسجد') + ')';
            }, act: function () {
                Menu.text('اسم المدينة', Store.get('w_city') || '', function (name) {
                    if (!name) { back(); return; }
                    json('https://geocoding-api.open-meteo.com/v1/search?count=8&language=ar&name=' + encodeURIComponent(name), function (o) {
                        var r = (o && o.results) || [];
                        if (!r.length) { UI.bubble('لم يتم العثور على المدينة'); back(); return; }
                        Menu.choice('اختر المدينة', r.map(function (x) { return x.name + '، ' + (x.admin1 || '') + ' ' + (x.country || ''); }), -1, function (i) {
                            Store.set('w_city', r[i].name); Store.set('w_lat', r[i].latitude); Store.set('w_lon', r[i].longitude);
                            fetchWeather(); back();
                        }, back);
                    }, function () { UI.bubble('تعذّر البحث — تحقق من الإنترنت'); back(); });
                }, back);
            }},
            {label: 'الموقع تلقائياً (من المسجد / الإنترنت)', act: function () {
                Store.set('w_lat', null); Store.set('w_lon', null); Store.set('w_city', ''); fetchWeather(); back();
            }},
            {label: 'تحديث الطقس الآن', act: function () { fetchWeather(); UI.bubble('جاري تحديث الطقس…'); }},
            {label: 'بيانات الطقس: Open-Meteo (CC BY 4.0)', info: true}
        ], showSettings);
    }

    function showApps() {
        hideStrip();
        Menu.open('التطبيقات', [{label: 'جاري قراءة التطبيقات المثبّتة…', info: true}, {label: 'رجوع', act: Menu.close}], Menu.close);
        TV.apps(function (list) {
            if (!Menu.isOpen()) return;
            var favs = Store.get('fav_apps') || [];
            var isFav = function (id) { return favs.some(function (f) { return f.id === id; }); };
            var items = list.sort(function (a, b) { return a.name.localeCompare(b.name); }).map(function (a) {
                return {label: a.name, value: function () { return isFav(a.id) ? '★' : '☆'; }, act: function () {
                    favs = Store.get('fav_apps') || [];
                    if (isFav(a.id)) favs = favs.filter(function (f) { return f.id !== a.id; }); else favs = favs.concat([a]);
                    Store.set('fav_apps', favs);
                }};
            });
            if (!items.length) items.push({label: TV.tizen ? 'لم يسمح التلفزيون بقراءة قائمة التطبيقات.' : 'قائمة التطبيقات متاحة على التلفزيون فقط.', info: true});
            items.push({label: 'تم', act: function () { Menu.close(); showStrip(); }});
            Menu.open('التطبيقات المفضلة (★ تظهر في الشريط السفلي)', items, Menu.close);
        });
    }

    function showStatus() {
        hideStrip();
        var pd = st.pd, txt = '';
        if (pd) {
            txt += 'المصدر: ' + st.source + (pd.name ? '\nالمسجد: ' + pd.name : '') + '\n\n';
            D.PRAYERS.forEach(function (p, k) {
                txt += p + ':  ' + C.hm(pd.times[k]) + (pd.iqama[k] >= 0 ? '   •  الإقامة ' + C.hm(pd.iqama[k]) : '') + '\n';
            });
            if (pd.shuruq >= 0) txt += 'الشروق:  ' + C.hm(pd.shuruq) + '\n';
            if (pd.jumua >= 0) txt += 'الجمعة:  ' + C.hm(pd.jumua) + '\n';
            var u = C.upcoming(pd.times, 31);
            if (u) txt += '\nالقادمة: ' + UI.prayerName(u.idx, u.at) + ' بعد ' + C.remaining(u.at, false);
        } else txt = 'أوقات الصلاة غير معروفة بعد. تحقق من الإنترنت ومن رابط صفحة المسجد.';
        txt += '\n\nالأذان: ' + (Store.get('adhan_on') ? 'مفعّل' : 'متوقف') + '  •  الإقامة: ' + (Store.get('iq_on') ? 'مفعّلة' : 'متوقفة');
        txt += '\nفتح تلقائي وقت الأذان: ' + (Store.get('adhan_autoopen') ? (TV.tizen ? 'مفعّل (منبّه Tizen)' : 'على التلفزيون فقط') : 'متوقف');
        Menu.info('أوقات اليوم والتنبيهات', txt, Menu.close);
    }

    function showBackup() {
        var back = showBackup;
        var b = Store.cacheGet('backup');
        Menu.open('نسخ احتياطي واستعادة', [
            {label: 'نسخ احتياطي الآن', value: b ? 'آخر نسخة ' + new Date(b.at).toLocaleString() : '', act: function () {
                Store.cachePut('backup', {at: Date.now(), s: Store.snapshot()});
                UI.bubble('تم حفظ نسخة احتياطية على التلفزيون'); back();
            }},
            {label: 'استعادة آخر نسخة', dis: !b, act: function () {
                if (!b) return;
                Store.apply(b.s); UI.placeAll(); loadPage(); fetchPrayer(); scheduleAlarms(); UI.bubble('تمت الاستعادة'); back();
            }},
            {label: 'إعادة كل الإعدادات للوضع الافتراضي', act: function () {
                Menu.open('تأكيد', [{label: 'نعم، أعد الضبط', act: function () {
                    Store.reset(); UI.placeAll(); loadPage(); fetchPrayer(); scheduleAlarms(); Menu.close(); UI.bubble('تمت إعادة الضبط');
                }}, {label: 'إلغاء', act: back}], back, 1);
            }},
            {label: 'نسخة تلقائية تُحفظ كل يوم.', info: true}
        ], showSettings);
    }

    function showAbout() {
        Menu.info('حول Mawaqit Home', 'Mawaqit Home لتلفزيونات سامسونغ (Tizen)  •  الإصدار ' + VERSION
            + '\n\nالجهاز: ' + TV.model()
            + '\n\nالخصوصية: لا تحليلات ولا تتبّع. الإعدادات والسجل محفوظة على التلفزيون فقط.'
            + '\n\nالأوقات: صفحة Mawaqit الخاصة بمسجدك (المحتوى لأصحابه)، والبديل Aladhan. الطقس: Open-Meteo (CC BY 4.0). '
            + 'نص القرآن: api.alquran.cloud، والتلاوات: everyayah.com. الأذكار: Islamic Pro - Azkar API (MIT). الخطوط: Tajawal و Amiri (SIL OFL 1.1).'
            + '\n\n© 2026 Moh-F. جميع الحقوق محفوظة.', showSettings);
    }

    // ---------------------------------------------------------------- data helpers used by the player
    function quranText(s, ok) {
        var c = Store.cacheGet('q' + s);
        if (c && c.length) { ok(c); return; }
        json('https://api.alquran.cloud/v1/surah/' + s + '/quran-uthmani', function (o) {
            var a = o && o.data && o.data.ayahs && o.data.ayahs.map(function (x) { return x.text; });
            if (a && a.length) Store.cachePut('q' + s, a);
            ok(a && a.length ? a : null);
        }, function (e) { Log.err('QURAN', e); ok(null); });
    }

    var azSets = null;
    function azkarSet(k, ok) {
        var pick = function () { ok((azSets || []).filter(function (s) { return s.k === k; })[0] || null); };
        if (azSets) { pick(); return; }
        json('data/azkar.json', function (a) { azSets = a; pick(); }, function (e) { Log.err('AZKAR', e); ok(null); });
    }

    // ---------------------------------------------------------------- main loop
    var lastMoon = 0, lastWeather = Date.now(), lastPrayerFetch = Date.now(), lastShift = 0, lastBackup = '';

    function tick() {
        var now = Date.now(), d = new Date(now);
        UI.clock();
        if (Store.get('bg_mode') !== 'live') UI.board(st.pd);
        UI.countdown(st.pd && st.pd.times);
        UI.pre(st.pd && st.pd.times, Player.busy());
        if (now - lastMoon > 600000) { lastMoon = now; UI.moon(); }
        checkAdhan(now);
        checkAlarmTest(now);
        checkItems(now);
        occRemind(now);
        saverTick(now);
        if (now - lastShift > 60000) { lastShift = now; pixelShift(); }
        if (d.getDate() !== st.day) {                                   // new day: re-read times, back up settings
            if (st.day !== -1) { if (!parseToday()) fetchPrayer(); UI.moon(true); }
            st.day = d.getDate();
            var key = d.toDateString();
            if (lastBackup !== key) { lastBackup = key; Store.cachePut('autobackup', {at: now, s: Store.snapshot()}); }
        }
        if (now - lastWeather > 600000) { lastWeather = now; fetchWeather(); }
        if (now - lastPrayerFetch > 3600000) { lastPrayerFetch = now; fetchPrayer(); }
        if (Store.get('bg_mode') === 'live' && now - st.pageLoadedAt > Store.get('reload_h') * 3600000 && !Player.busy()) loadPage();
    }

    // ---------------------------------------------------------------- app control (alarm launches)
    function handleLaunch() {
        var ld = TV.launchData();
        if (!ld.mh) return;
        st.alarmAt = Date.now();
        Log.info('ALARM', 'launched for ' + ld.mh + ' ' + ld.arg);
        applyStage(0);
        // the regular loop starts the adhan / item at its exact minute; nothing else to do here
    }

    var App = {
        version: VERSION,
        prayerData: function () { return st.pd; },
        hijriAdj: function () {
            if (Store.get('hijri_auto') && st.pd && st.pd.hijriAdj !== null) return st.pd.hijriAdj;
            return Store.get('hijri_adj');
        },
        quranText: quranText,
        azkarSet: azkarSet,
        onMenu: function (open) { if (open) { hideStrip(); applyStage(0); } },
        click: function () {
            if (!Store.get('sounds_click')) return;
            try { var a = $('aFx'); a.src = 'data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQAAAAA='; a.play(); } catch (e) { /* ignore */ }
        },
        chime: function () { /* the TV has no speech engine for web apps; the iqama panel is the signal */ },
        /** bring the screen to its normal state for an event */
        wake: function () {
            Menu.close();
            hideStrip();
            applyStage(0);
            st.lastInput = Date.now();
            $('night').style.opacity = 0;
            st.nightLiftUntil = Date.now() + 60000;
        },
        /** Go back to what was on the TV only if an alarm brought us forward. */
        shouldReturn: function () {
            return Store.get('adhan_return') && st.alarmAt > 0 && Date.now() - st.alarmAt < 30 * 60000;
        },
        afterEvent: function (ret) {
            applyStage(0);
            st.lastInput = Date.now();
            if (ret) { st.alarmAt = 0; Log.info('RETURN', 'back to the previous app'); setTimeout(TV.hide, 800); }
        }
    };
    root.App = App;

    // ---------------------------------------------------------------- boot
    function fit() {
        var s = Math.min(window.innerWidth / 1920, window.innerHeight / 1080);
        $('stage').style.transform = 'scale(' + s + ')';
    }

    function boot() {
        fit();
        window.addEventListener('resize', fit);
        UI.splash(10);
        Player.init();
        TV.registerKeys();
        TV.screenSaver(false);
        document.addEventListener('keydown', onKey);
        document.addEventListener('keyup', onKeyUp);
        if (!Store.get('mig_11')) { Store.set('mig_11', true); Store.set('bg_mode', 'own'); }   // mawaqit.net refuses the frame
        UI.placeAll();
        Log.info('APP', 'start v' + VERSION + ' on ' + (TV.tizen ? 'Tizen' : 'browser'));
        var cc = Store.cacheGet('conf');
        if (cc && cc.conf && cc.url === Store.get('url')) { st.conf = cc.conf; parseToday(); }
        st.weather = Store.cacheGet('weather');
        UI.weather(st.weather);
        UI.splash(30);
        loadPage();
        UI.splash(50);
        handleLaunch();
        window.addEventListener('appcontrol', handleLaunch);
        document.addEventListener('visibilitychange', function () {
            if (document.hidden) { st.hiddenAt = Date.now(); TV.screenSaver(true); return; }
            TV.screenSaver(false);
            Log.info('APP', 'visible again');
            handleLaunch();
            if (!parseToday()) fetchPrayer();
            tick();
        });
        window.addEventListener('online', function () { Log.info('NET', 'online'); loadPage(); fetchPrayer(); fetchWeather(); });
        window.addEventListener('offline', function () { UI.bubble('لا يوجد اتصال بالإنترنت — بانتظار الشبكة…', 8000); });
        ipLookup(function () {
            UI.splash(70);
            fetchPrayer(function () {
                UI.splash(90);
                lastWeather = Date.now();
                lastPrayerFetch = Date.now();
                fetchWeather();
                UI.moon(true);
                UI.splash(100);
            });
        });
        // never keep the splash longer than 12 s, even offline
        setTimeout(function () { UI.splash(100); }, 12000);
        tick();
        setInterval(tick, 500);
    }

    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot); else boot();
})(this);
