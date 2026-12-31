/* Mawaqit Home TV - main loop, data, remote control and settings. Copyright (c) 2026 Moh-F. All rights reserved. */
(function (root) {
    'use strict';
    var C = MHCore, D = MHData, K = Menu.K, $ = UI.$;
    var VERSION = '1.23.2';

    var SHIFTS = [[0, 0], [3, 0], [3, 3], [0, 3], [-3, 3], [-3, 0], [-3, -3], [0, -3], [3, -3]];

    var st = {
        prefetchAt: {},      // prayer index -> when its adhan was last downloaded ahead
        conf: null,          // raw Mawaqit confData (cached)
        confAt: 0,           // when the mosque page was last read
        confFresh: false,    // the last read of the page worked (else: saved calendar)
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
        itemDone: {},
        late: {}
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
        if (!pd) { st.pd = null; st.source = '—'; scheduleAlarms(); timesBadge(); return false; }
        setPrayer(pd, st.confFresh ? T('صفحة المسجد (Mawaqit)') : T('أوقات المسجد المحفوظة'));
        timesBadge();
        return true;
    }

    /**
     * Prayer times come ONLY from the mosque's Mawaqit page (its calendar). No calculated fallback: if the page
     * cannot be read, the last calendar of this page is kept (still the mosque's own times for today's date);
     * with none there are no times, no adhan, and the screen says so.
     */
    function fetchPrayer(done) {
        var url = Store.get('url');
        function finish() { if (done) done(); }
        if (!url) { dropTimes(); finish(); return; }           // no mosque chosen yet
        http(url, function (html) {
            if (url !== Store.get('url')) { finish(); return; }    // the mosque was changed meanwhile
            var conf = C.extractConfData(html, Store.cacheGet('mwkey') || C.MW_KEY);
            if (conf && C.parseConf(conf, new Date())) { gotConf(url, conf); finish(); return; }
            var p = C.screenPayload(html);
            if (!p) { noTimes('no prayer calendar in the page'); finish(); return; }
            findKey(url, html, function (k) {                      // Mawaqit changed the page key: read the new one
                if (url !== Store.get('url')) { finish(); return; }
                var c2 = k && C.decodePayload(p, k);
                if (c2 && C.parseConf(c2, new Date())) { Store.cachePut('mwkey', k); gotConf(url, c2); }
                else noTimes('page payload could not be read');
                finish();
            });
        }, function (e) {
            if (url !== Store.get('url')) { finish(); return; }
            Log.err('PRAYER', e);
            noTimes(String(e && e.message || e));
            finish();
        }, 25000);
    }

    function gotConf(url, conf) {
        st.conf = conf;
        st.confAt = Date.now();
        st.confFresh = true;
        Store.cachePut('conf', {url: url, at: st.confAt, conf: conf});
        parseToday();
    }

    /** Another mosque, or none: nothing of the one before stays, neither its times nor its alarms. */
    function dropTimes() {
        st.conf = null;
        st.confFresh = false;
        st.pd = null;
        st.source = '—';
        scheduleAlarms();
        timesBadge();
    }

    function noTimes(why) {
        st.confFresh = false;
        if (parseToday()) { Log.info('PRAYER', 'mosque page not read (' + why + ') -> saved mosque calendar'); return; }
        st.pd = null;
        st.source = '—';
        Log.err('PRAYER', 'no prayer times from the mosque page: ' + why + ' (no adhan until it loads)');
        scheduleAlarms();
        timesBadge();
    }

    function findKey(url, html, cb) {
        var origin = (/^https?:\/\/[^\/]+/.exec(url) || [''])[0], srcs = [], m, re = /src="(\/build\/[^"]+\.js)"/g;
        while ((m = re.exec(html))) srcs.push(origin + m[1]);
        (function next(i) {
            if (i >= srcs.length) { cb(null); return; }
            http(srcs[i], function (js) { var k = C.payloadKey(js); if (k) cb(k); else next(i + 1); },
                function () { next(i + 1); }, 15000);
        })(0);
    }

    /** "● أونلاين" (green dot) when the mosque page was read in the last 3 h; red message when there are no times. */
    function timesBadge() {
        var state = !Store.get('url') ? 'choose' : !st.pd ? 'none' : (st.confFresh && navigator.onLine !== false && Date.now() - st.confAt < 3 * 3600000) ? 'online' : 'saved';
        UI.timesStat(state);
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

    /** The IP service drops ä ö ü ß from the city; asks the geocoder once for the real spelling (again later if offline). */
    function fixCity() {
        var ip = Store.cacheGet('ip');
        if (!ip || !ip.city || ip.named) return;
        json('https://geocoding-api.open-meteo.com/v1/search?count=10&language=de&name=' + encodeURIComponent(ip.city), function (o) {
            var old = ip.city;
            ip.city = C.cityName(old, ip.lat, ip.lon, o && o.results);
            ip.named = true;
            Store.cachePut('ip', ip);
            Log.info('LOC', 'city ' + old + ' -> ' + ip.city);
            if (st.weather && st.weather.city === old) {
                st.weather.city = ip.city;
                Store.cachePut('weather', st.weather);
                UI.weather(st.weather);
            }
        }, function (e) { Log.info('LOC', 'city name lookup failed: ' + (e && e.message || e)); }, 8000);
    }

    // ---------------------------------------------------------------- weather (Open-Meteo, no key)
    function fetchWeather() {
        fixCity();
        var loc = location();
        var u = 'https://api.open-meteo.com/v1/forecast?latitude=' + loc.lat + '&longitude=' + loc.lon
            + '&current=temperature_2m,relative_humidity_2m,weather_code,apparent_temperature,wind_speed_10m,is_day'
            + '&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=3';
        json(u, function (j) {
            try {
                // the city is read here, not when asking: fixCity() may have answered in between
                var c = j.current, d = j.daily, w = {
                    at: Date.now(), city: location().city, temp: Math.round(c.temperature_2m), hum: Math.round(c.relative_humidity_2m),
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
        }, function (e) { Log.err('WEATHER', e); UI.weather(st.weather); });      // the card shows how old its data is
    }

    // ---------------------------------------------------------------- photo background on the board (no API keys)
    var PHOTO_SRC = I18N.table([['nature', 'طبيعة ومناظر (Wikimedia)'], ['islamic', 'مساجد وعمارة إسلامية (Wikimedia)'],
        ['bing', 'صورة Bing اليومية'], ['links', 'روابط صوري الخاصة']]);
    var ph = {at: 0, busy: false, fails: 0};

    function wikiPhoto(q, ok, fail) {
        var off = Math.floor(Math.random() * 120);
        var u = 'https://commons.wikimedia.org/w/api.php?action=query&format=json&origin=*&generator=search&gsrnamespace=6&gsrlimit=40'
            + '&gsroffset=' + off + '&gsrsearch=' + encodeURIComponent('incategory:"Featured_pictures_on_Wikimedia_Commons" ' + q)
            + '&prop=imageinfo&iiprop=url%7Csize%7Cextmetadata&iiurlwidth=1920';
        json(u, function (o) {
            var pages = o && o.query && o.query.pages, list = [];
            for (var k in pages) {
                if (!pages.hasOwnProperty(k) || !pages[k].imageinfo) continue;
                var ii = pages[k].imageinfo[0], em = ii.extmetadata || {};
                if (!(ii.width >= 1600 && ii.width > ii.height * 1.2)) continue;
                var artist = em.Artist ? String(em.Artist.value).replace(/<[^>]*>/g, '').trim() : '';
                list.push([ii.thumburl || ii.url, 'Wikimedia Commons' + (artist ? ' — ' + artist : '') + (em.LicenseShortName ? ' (' + em.LicenseShortName.value + ')' : '')]);
            }
            if (!list.length) { fail(new Error('no wikimedia photo')); return; }
            var pick = list[Math.floor(Math.random() * list.length)];
            ok(pick[0], pick[1]);
        }, fail);
    }

    function photoPick(ok, fail) {
        var src = Store.get('photo_src');
        if (src === 'islamic') wikiPhoto('mosque', ok, fail);
        else if (src === 'bing') {
            json('https://www.bing.com/HPImageArchive.aspx?format=js&n=1&mkt=en-US&idx=' + Math.floor(Math.random() * 8), function (o) {
                var im = o && o.images && o.images[0];
                if (!im) { fail(new Error('bing')); return; }
                ok((/^http/.test(im.url) ? '' : 'https://www.bing.com') + im.url, 'Bing — ' + (im.copyright || ''));
            }, fail);
        } else if (src === 'links') {
            var l = String(Store.get('photo_links') || '').split(/[\s,;]+/).filter(function (x) { return /^https?:\/\//.test(x); });
            if (!l.length) { fail(new Error('no photo links')); return; }
            ok(l[Math.floor(Math.random() * l.length)], '');
        } else wikiPhoto('landscape', ok, fail);
    }

    /** A new picture every photo_min minutes (and right away when turned on); a failure retries after 2 minutes. */
    function photoTick(now, force) {
        var on = Store.get('photo_on') && Store.get('bg_mode') !== 'live';
        if (on !== ph.on) {
            ph.on = on;
            UI.photoState(on);
            if (on) {
                var last = Store.cacheGet('photo');
                if (last && last.url) UI.photoShow(last.url, last.credit);
                ph.at = last && last.at ? last.at : 0;
            }
        }
        if (!on || ph.busy) return;
        var every = Math.max(1, Store.get('photo_min')) * 60000;
        if (!force && ph.at && now - ph.at < (ph.fails ? 120000 : every)) return;
        ph.busy = true;
        ph.at = now;
        var fail = function (e) { ph.busy = false; ph.fails++; Log.err('PHOTO', e); };
        photoPick(function (url, credit) {
            UI.photoShow(url, credit, function () {
                ph.busy = false; ph.fails = 0;
                Store.cachePut('photo', {url: url, credit: credit, at: now});
                Log.info('PHOTO', 'new background');
            }, fail);
        }, fail);
    }

    // ---------------------------------------------------------------- page / background
    function loadPage() {
        var live = Store.get('bg_mode') === 'live';
        UI.show($('page'), live);
        UI.show($('board'), !live);
        if (live && Store.get('url')) {
            $('page').src = Store.get('url');
            st.pageLoadedAt = Date.now();
        } else $('page').src = 'about:blank';
    }

    // ---------------------------------------------------------------- alarms: bring the app forward for each event
    /** Next prayer time only from the Mawaqit row for that exact date. */
    function prayerAt(k, from) {
        if (k < 0 || k > 4) return 0;
        var firstDay = new Date(from);
        firstDay.setHours(0, 0, 0, 0);
        for (var d = 0; d < 8; d++) {
            var day = new Date(firstDay.getTime());
            day.setDate(firstDay.getDate() + d);
            var pd = st.conf ? C.parseConf(st.conf, day) : null;
            var t = pd && pd.times;
            if (!t) continue;
            var at = new Date(day.getFullYear(), day.getMonth(), day.getDate(),
                Math.floor(t[k] / 60), t[k] % 60, 0, 0).getTime();
            if (at > from) return at;
        }
        return 0;
    }

    function scheduleAlarms() {
        var list = [], now = Date.now();
        if (Store.get('adhan_on') && Store.get('adhan_autoopen')) {
            for (var k = 0; k < 5; k++) {
                if (!(Store.get('adhan_mask') & (1 << k))) continue;
                var prayerTime = prayerAt(k, now + 90000);
                if (prayerTime) {
                    var at = prayerTime - Math.max(5, Math.min(120, +Store.get('autoopen_secs') || 10)) * 1000;
                    list.push({at: at, kind: 'adhan', arg: k});
                }
            }
        }
        if (Store.get('adhan_autoopen')) {
            allItems().forEach(function (o) {
                var n = C.itemNext(o, function (date) {
                    var pd = st.conf ? C.parseConf(st.conf, date) : null;
                    return pd && pd.times;
                }, now + 60000);
                if (n && n - now < 2 * C.DAY) list.push({at: n - C.openLead(Store.get('q_open_secs')), kind: 'item', arg: o.id});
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
        if (Store.get('azk_m_on')) r.push({id: 9000001, z: 'ms', zt: T('أذكار الصباح'), t: 'post', p: 0, h: Store.get('azk_m_off'), d: 127, on: true});
        if (Store.get('azk_e_on')) r.push({id: 9000002, z: 'ms', zt: T('أذكار المساء'), t: 'post', p: 2, h: Store.get('azk_e_off'), d: 127, on: true});
        if (Store.get('azk_s_on')) r.push({id: 9000003, z: 'sleep', zt: T('أذكار النوم'), t: 'post', p: 4, h: Store.get('azk_s_off'), d: 127, on: true});
        return r;
    }

    function allItems() {
        var q = Store.get('quran_on') ? (Store.get('quran_items') || []).filter(function (o) { return o.on !== false; }) : [];
        return azkarItems().concat(q, khatmaItems());
    }

    // ---------------------------------------------------------------- khatma (rules in js/khatma.js)
    /** First day of the khatma (midnight). One that waits for Ramadan follows the Hijri date until Ramadan is here. */
    function khatmaStart(now) {
        if (!Store.get('kh_ram')) return Store.get('kh_start') || Khatma.midnight(now);
        var adj = App.hijriAdj();
        if (C.gregToHijri(new Date(now), adj)[1] !== 9) return C.nextHijri(9, 1, adj, now);
        Store.set('kh_ram', false);
        Store.set('kh_start', Khatma.midnight(now));
        return Khatma.midnight(now);
    }

    /** Its readings as schedule items; the part of the Quran is worked out when one starts (khatmaPart). */
    function khatmaItems() {
        if (!Store.get('kh_on')) return [];
        var from = khatmaStart(Date.now());
        return (Store.get('kh_times') || []).slice(0, 10).map(function (o, i) {
            return {id: 9000100 + i, kh: true, from: from, t: o.t, p: o.p, h: o.h, d: 127, on: true};
        });
    }

    /** The plan for the reading o (null = one started by hand now): see Khatma.plan. */
    function khatmaPlan(o, now) {
        var t = st.pd && st.pd.times, min = o ? C.itemMinute(o, t) : -1;
        return Khatma.plan({pos: Store.get('kh_pos'), start: khatmaStart(now), days: Store.get('kh_days'), catchUp: Store.get('kh_catch'),
            mins: (Store.get('kh_times') || []).map(function (x) { return C.itemMinute(x, t); })}, now, min < 0 ? undefined : min);
    }

    /** The surah part to read from place pos on, in a reading that ends at place to. */
    function khatmaPart(pos, to) {
        var x = Khatma.part(D.AYAHS, pos, to);
        return {s: x.s, a: x.a, b: x.b, r: Store.get('kh_r'), v: Store.get('kh_v'), kh: true, to: to};
    }

    function readKhatma(o, byHand) {
        var pl = khatmaPlan(o, Date.now());
        Log.info('KHATMA', 'reading of ' + pl.pages + ' page(s) from page ' + Khatma.pageOf(Store.get('kh_pos')));
        Player.quran(khatmaPart(Store.get('kh_pos'), pl.to), byHand);
    }

    /** The player is at ayah n of a khatma part (0 = behind its end). Keeps the place; returns the next part of this reading, or null. */
    function khatmaAt(item, n) {
        var pos = Khatma.posOf(D.AYAHS, item.s, n || item.b) + (n ? 0 : 1);
        if (!n && item.khEnd) return null;                          // counted already
        if (pos > Khatma.LAST) {
            item.khEnd = true;
            var again = Store.get('kh_rep'), now = Date.now();
            Store.set('kh_pos', 1); Store.set('kh_done', Store.get('kh_done') + 1); Store.set('kh_last', now);
            Store.set('kh_on', again); Store.set('kh_ram', false); Store.set('kh_start', Khatma.dayAfter(now, 1));
            Log.info('KHATMA', 'finished' + (again ? ', a new one starts tomorrow' : ''));
            scheduleAlarms();
            return null;
        }
        if (Store.get('kh_pos') !== pos) Store.set('kh_pos', pos);
        return !n && pos <= item.to ? khatmaPart(pos, item.to) : null;
    }

    function checkItems(now) {
        var t = st.pd && st.pd.times;
        var d = new Date(now), m = d.getHours() * 60 + d.getMinutes();
        allItems().forEach(function (o) {
            var im = C.itemMinute(o, t);
            if (o.from && now < o.from) return;
            if (im < 0 || im !== m || !((o.d === undefined ? 127 : o.d) & (1 << d.getDay()))) return;
            var key = o.id + '@' + d.toDateString() + '@' + m;
            if (st.itemDone[key] || Store.get('item_last') === key) return;
            if (Player.busy()) {                     // adhan / another reading first; retried next tick within the minute
                if (o.kh || Player.khatma()) st.late[key] = {o: o, until: now + 60 * 60000};      // a khatma reading and the rest wait for each other
                return;
            }
            startItem(o, key);
        });
        if (Player.busy()) return;
        for (var k in st.late) {
            var l = st.late[k];
            if (now > l.until || st.itemDone[k]) { delete st.late[k]; continue; }
            if (C.nearAdhan(timesOf, now, 5, 20) || Menu.isOpen()) return;
            delete st.late[k];
            Log.info('QURAN', 'item ' + l.o.id + ' starts late, something else was playing');
            startItem(l.o, k);
            return;
        }
    }

    function timesOf(date) { var pd = st.conf ? C.parseConf(st.conf, date) : null; return pd && pd.times; }

    function startItem(o, key) {
        st.itemDone[key] = 1;
        Store.set('item_last', key);
        App.front('a scheduled reading');
        if (o.z) Player.azkar(o, false); else if (o.kh) readKhatma(o, false); else Player.quran(o, false);
    }

    // ---------------------------------------------------------------- text notices (before a scheduled reading, on return)
    var retNoteUntil = 0, retNoteTimer = 0;

    /** Lead time of a scheduled reading (q_open_secs: when the app opens, 1..600 s, default 20) = how long the notice shows. */
    function noticeSecs() { var v = +Store.get('q_open_secs'); return Math.max(1, Math.min(600, v > 0 ? v : 20)); }

    function notice(html) {
        var el = $('notice');
        if (html === null) { if (el._h) { el._h = ''; UI.show(el, false); } return; }
        if (el._h === html) return;
        if (!el._h) UI.show(el, true);
        el._h = html;
        el.innerHTML = html;
    }

    /** Gone at once, without the fade: the last picture before the app is hidden must not show it any more. */
    function noticeOff() {
        var el = $('notice');
        clearTimeout(retNoteTimer);
        clearTimeout(el._fx);
        retNoteUntil = 0;
        el._h = '';
        el.classList.remove('fx-out');
        el.classList.add('hidden');
        el.innerHTML = '';
    }

    /** The next scheduled item within the notice lead time, or null: {o, at}. */
    function noticeItem(now) {
        var lead = noticeSecs() * 1000, best = null;
        allItems().forEach(function (o) {
            var n = C.itemNext(o, function (date) {
                var pd = st.conf ? C.parseConf(st.conf, date) : null;
                return pd && pd.times;
            }, now);
            if (n && n - now <= lead && (!best || n < best.at)) best = {o: o, at: n};
        });
        return best;
    }

    /** Every second: "سوف تبدأ قراءة سورة … بعد قليل" from (start - lead) until the reading starts. */
    function quranNotice(now) {
        if (retNoteUntil) {
            if (now < retNoteUntil) return;
            retNoteUntil = 0;
            notice(null);
        }
        var it = Player.busy() ? null : noticeItem(now);
        if (!it) { notice(null); return; }
        var what = it.o.z ? T('سوف تبدأ {0}', it.o.zt || T('الأذكار')) : it.o.kh ? T('سوف تبدأ قراءة ورد الختمة') : T('سوف تبدأ قراءة سورة {0}', D.SURAHS[Math.max(1, Math.min(114, it.o.s || 1)) - 1]);
        notice(UI.esc(T('{0} بعد قليل', what)) + '<span class="t">' + UI.numRuns(C.mmss(it.at - now)) + '</span>');
    }

    /** "جارٍ العودة لآخر تطبيق مفتوح…" at the natural end of an adhan / reading. */
    function returnNotice(to, app) {
        if (!Store.get('ret_notice')) return false;
        retNoteUntil = Date.now() + 2500;
        clearTimeout(retNoteTimer);
        retNoteTimer = setTimeout(noticeOff, 3500);      // its own end, whatever happens to the main loop or the other app
        notice(UI.esc(to === C.AFTER.APP ? T('جارٍ فتح «{0}»…', app.name) : to === C.AFTER.LAST ? T('جارٍ العودة لآخر تطبيق مفتوح…') : T('جارٍ العودة للشاشة الرئيسية…')));
        return true;
    }

    // ---------------------------------------------------------------- the TV's own banner while another app is on screen
    var ntfDone = {before: 0, at: 0}, ntfAt = 0;

    /**
     * Before a prayer (pre_min, pre_mask: as the bubble) and at its time, the latter only when the app does not open
     * itself for the adhan. While the app is on the screen the bubble and the adhan are there: then only marked as given.
     */
    function prayerBanner(now) {
        if (now - ntfAt < 3000 || !TV.canBanner()) return;
        ntfAt = now;
        for (var k = 0; k < 5; k++) {
            if (!(Store.get('pre_mask') & (1 << k))) continue;
            var target = prayerAt(k, now - 60000), due = C.bannerDue(now, target, Store.get('pre_min') * 60000, ntfDone);
            if (!due) continue;
            ntfDone[due] = target;
            var opens = Store.get('adhan_on') && Store.get('adhan_autoopen') && (Store.get('adhan_mask') & (1 << k));
            if (!document.hidden || !Store.get('ntf_' + due) || (due === 'at' && opens)) continue;
            var name = k === 1 && new Date(target).getDay() === 5 ? T('الجمعة') : D.PRAYERS[k], d = new Date(target);
            var hm = ('0' + d.getHours()).slice(-2) + ':' + ('0' + d.getMinutes()).slice(-2);
            if (due === 'before') TV.banner(T('صلاة {0} بعد {1}', name, C.minsLabel(target - now)), T('الأذان الساعة {0}', hm));
            else TV.banner(T('حان وقت صلاة {0}', name), hm);
        }
    }

    function bannerTest() {
        var r = TV.banner(T('إشعار تجريبي'), T('الإشعارات تعمل على هذا التلفاز'));
        UI.bubble(r === 'unsupported' ? T('هذا التلفاز لا يتيح للتطبيقات إشعارات فوق التطبيقات الأخرى')
            : r ? T('رفض التلفاز الإشعار: {0}', r) : T('أُرسل الإشعار. إن لم يظهر شريط من التلفاز فهو لا يدعمه'), 8000);
    }

    // ---------------------------------------------------------------- adhkar after the prayer (text)
    /** Should the adhkar after prayer idx be shown as text now? (marks it done for today) */
    function afterAzkar(idx, at) {
        if (!Store.get('azk_after_on') || idx < 0 || idx > 4 || !(Store.get('azk_after_mask') & (1 << idx))) return false;
        var d = new Date(at || Date.now()), key = d.toDateString() + '-' + idx;
        if (Store.get('azk_after_last') === key) return false;
        Store.set('azk_after_last', key);
        return true;
    }

    /** Without the iqama screen: the same moment (iqama + iq_pray) is worked out from the times. */
    function checkAfterAzkar(now) {
        var t = st.pd && st.pd.times;
        if (!t || !Store.get('azk_after_on') || Player.busy() || Menu.isOpen() || document.hidden) return;
        for (var k = 0; k < 5; k++) {
            var at = C.atMinute(t[k], now);
            if (k === 1 && new Date(now).getDay() === 5 && Store.get('iq_skip_fri')) continue;   // Jumuah: no iqama time
            var end = C.prayerEnd(t, st.pd.iqama, k, at, Store.get('iq_src'), Store.get('iq_' + k), Store.get('iq_pray'));
            if (!end || now < end || now > end + 3 * 60000) continue;
            if (!afterAzkar(k, at)) continue;
            Log.info('AZKAR', 'after ' + D.PRAYERS[k] + ' (text)');
            Player.azkar({z: 'after', zt: T('الأذكار بعد السلام من الصلاة'), text: true, p: k}, false);
            return;
        }
    }

    // ---------------------------------------------------------------- adhan trigger
    function checkAdhan(now) {
        var t = st.pd && st.pd.times;
        if (!t) return;
        // the sound is loaded into the player 20 s ahead (or earlier when the banner comes earlier), then starts on its second
        var lead = Math.max(20000, Math.max(0, Math.min(10, Store.get('adhan_pre_secs'))) * 1000 + 5000);
        for (var k = 0; k < 5; k++) {
            var at = C.atMinute(t[k], now);
            // download the adhan into memory in the 15 minutes before (once per prayer, again if the download failed)
            if (now >= at - 15 * 60000 && now < at - lead && Store.get('adhan_on') && (Store.get('adhan_mask') & (1 << k))
                && now - (st.prefetchAt[k] || 0) > 120000) {
                st.prefetchAt[k] = now;
                Player.prefetch(k, at);
            }
            if (now >= at - lead && now < at + 120000) {
                if (Player.mode === 'ann' || Player.mode === 'adhan' || Player.mode === 'dua') return;
                if (!Player.claim(k, at)) continue;
                if (at - now > 400) Player.announce(k, at, false); else Player.adhan(k, false, at);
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
        if (Store.get('occ_ashura') && h[1] === 1 && h[2] === 9) msgs.push(['tasua', T('غداً تاسوعاء — يُستحب صيامه مع عاشوراء')]);
        if (Store.get('occ_white') && h[2] === 13) msgs.push(['white', T('غداً أول الأيام البيض (١٣–١٤–١٥) — يُستحب صيامها')]);
        if (h[1] === 9 && h[2] === 1 && Store.get('cd_ramadan')) msgs.push(['ramadan', T('غداً أول رمضان حسب التقويم — تأكّد من إعلان رؤية الهلال')]);
        var dow = tm.getDay();
        if (Store.get('occ_monthu') && (dow === 1 || dow === 4)) msgs.push(['monthu', T('غداً {0} — يُستحب صيامه', dow === 1 ? T('الاثنين') : T('الخميس'))]);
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

    /** Light now, without the 2.5 s fade: a fade that began while the app was hidden may never be drawn. */
    function lightNow() {
        applyStage(0);
        ['dim', 'night'].forEach(function (id) {
            var e = $(id);
            e.style.transition = 'none';
            e.style.opacity = 0;
            e.getBoundingClientRect();                   // applied before the fade is switched on again
            e.style.transition = '';
        });
    }

    // ---------------------------------------------------------------- a fresh home screen when it is needed
    var AWAY_MS = 30 * 60000, OLD_MS = 24 * 3600000, FROZEN_MS = 15000;
    var bootAt = Date.now(), paint = {at: Date.now(), tick: Date.now(), asked: false, nudged: false};

    /** Page, times and weather again, without a restart. */
    function refreshData() {
        loadPage();
        lastPrayerFetch = lastWeather = Date.now();
        fetchPrayer();
        fetchWeather();
    }

    /** Makes the engine draw everything again. */
    function redraw() {
        var s = $('stage');
        s.style.opacity = 0.99;
        s.getBoundingClientRect();
        setTimeout(function () { s.style.opacity = ''; }, 120);
    }

    /** Starts the page of the app again; a dimmed screen stays dimmed (js/ota.js reads mhota.from). */
    function restartPage(why) {
        Log.info('SCREEN', 'page starts again: ' + why);
        Store.cachePut('restartAt', Date.now());
        try { localStorage.setItem('mhota.from', JSON.stringify({at: Date.now(), idle: st.lastInput, manual: false})); } catch (e) { /* storage full: only the dimming is lost */ }
        root.location.reload();
    }

    /** Every round: is the picture still being drawn? And once a day, unused and far from any event, a fresh start. */
    function screenWatch(now) {
        if (document.hidden || now - paint.tick > 4000 || now < paint.tick) paint.at = now;     // hidden, frozen by the TV, or the clock moved
        paint.tick = now;
        if (document.hidden) return;
        if (!paint.asked) {
            paint.asked = true;
            requestAnimationFrame(function () { paint.asked = paint.nudged = false; paint.at = Date.now(); });
        }
        var still = now - paint.at;
        if (still > FROZEN_MS / 3 && !paint.nudged) { paint.nudged = true; Log.info('SCREEN', 'no new picture for ' + still + ' ms'); redraw(); }
        if (!Store.get('auto_refresh')) return;
        if (still > FROZEN_MS && now - (Store.cacheGet('restartAt') || 0) > AWAY_MS && App.quiet(2, 5)) {
            Log.fail('SCREEN', 'the picture stood still, the page starts again');
            restartPage('the picture stood still');
        } else if (now - bootAt > OLD_MS && App.idle(30) && App.quiet(15, 25)) restartPage('once a day');
    }

    /** The app is on the screen again. */
    function backOnScreen() {
        var away = st.hiddenAt ? Date.now() - st.hiddenAt : 0;
        paint.at = paint.tick = Date.now();
        noticeOff();
        st.lastInput = Date.now();                       // someone or an alarm opened it: the time away was no idling (it came up black)
        lightNow();
        redraw();
        if (away > AWAY_MS && Store.get('auto_refresh')) { Log.info('SCREEN', 'away for ' + Math.round(away / 60000) + ' min -> refreshed'); refreshData(); }
    }

    function saverTick(now) {
        if (Player.busy() || Menu.isOpen()) { applyStage(0); return; }
        var idle = (now - st.lastInput) / 60000, s = 0;
        for (var i = 0; i < 3; i++) {
            var m = Store.get('st_' + i);
            if (m > 0 && idle >= m) s = i + 1;
        }
        var timesForDate = function (date) {
            var pd = st.conf ? C.parseConf(st.conf, date) : null;
            return pd && pd.times;
        };
        if (s > 1 && C.nearAdhan(timesForDate, now)) s = 1;
        applyStage(s);
        var target = 0;
        if (Store.get('nd_on') && !Player.busy() && now > st.nightLiftUntil &&
            C.inNight(timesForDate, new Date(now), Store.get('nd_after'), Store.get('nd_before'))) {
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
            // inline SVG icons: the TV's fonts lack many symbols (◷ ◴ showed as empty boxes on the UE50MU6170)
            {ic: 'gear', name: T('الإعدادات'), act: showSettings},
            {ic: 'quran', name: T('استمع للقرآن'), act: quranNow},
            {ic: 'azkar', name: T('الأذكار'), act: azkarNow},
            {ic: 'clock', name: T('أوقات اليوم'), act: showStatus},
            {ic: 'alarm', name: T('تجربة الفتح التلقائي'), act: alarmTest},
            {ic: 'reload', name: T('تحديث الأوقات'), act: function () { refreshData(); redraw(); UI.bubble(T('جاري التحديث…')); }}
        ];
        var nv = Ota.ready || Ota.available;
        if (nv) t.unshift({ic: 'update', name: T('تحديث التطبيق إلى {0}', nv), act: function () { hideStrip(); Ota.now(UI.bubble); }});
        st.favStart = t.length;        // favourite apps come after the fixed tiles
        (Store.get('fav_apps') || []).forEach(function (a) {
            t.push({img: a.icon, name: a.name, app: a.id, act: function () { openApp(a); }});
        });
        st.tiles = t;
        var h = '';
        t.forEach(function (x, i) {
            h += '<div class="tile' + (i === st.tileSel ? ' focus' : '') + (i === st.moving ? ' moving' : '') + '">'
                + (x.img ? '<img src="' + UI.esc(x.img) + '" onerror="this.style.display=\'none\'">' : '<div class="ic">' + (x.ic ? Menu.icon(x.ic) : UI.esc(x.name.charAt(0))) + '</div>')
                + '<div>' + UI.esc(x.name) + '</div></div>';
        });
        $('tiles').innerHTML = h;
        var f = $('tiles').children[st.tileSel];
        var side = Store.get('strip_side');
        if (f && side) $('tiles').scrollTop = Math.max(0, f.offsetTop - 360);
        else if (f) $('tiles').scrollLeft = Math.max(0, f.offsetLeft - 600);
        $('stripHint').textContent = side
            ? (st.moving >= 0 ? T('أعلى/أسفل للتحريك • OK للتثبيت') : T('OK: فتح • OK مطوّلة: تحريك/إزالة • رجوع أو يسار: إغلاق'))
            : st.moving >= 0 ? T('وضع التحريك: يمين/يسار للتحريك • OK للتثبيت')
            : T('OK: فتح   •   OK مطوّلة على تطبيق: تحريك/إزالة   •   الأحمر: الإعدادات   •   الأخضر: القرآن   •   الأصفر: الأذكار');
    }

    var stripTimer = 0;
    function showStrip() {
        if (!st.stripOn) st.stripAt = Date.now();
        st.stripOn = true;
        if (st.tileSel >= st.tiles.length) st.tileSel = 0;
        buildTiles();
        document.body.classList[Store.get('strip_side') ? 'add' : 'remove']('sside');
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
        var favStart = st.favStart;
        var side = Store.get('strip_side');
        if (side && code === K.LEFT) { hideStrip(); return true; }    // column on the right: left = away from it
        if (side ? code === K.UP || code === K.DOWN : code === K.LEFT || code === K.RIGHT) {
            var dir = code === (I18N.rtl() ? K.LEFT : K.RIGHT) || code === K.DOWN ? 1 : -1;   // row: forward in the reading direction; column: down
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
        if ((code === K.UP && !side) || code === K.BACK || code === K.ESC) { hideStrip(); return true; }
        if (side && code === K.RIGHT) return true;
        return false;
    }

    function openApp(a) { TV.launch(a, function () { UI.bubble(T('تعذّر فتح «{0}»', a.name), 6000); }); }

    function appMenu(i) {
        var favs = Store.get('fav_apps');
        var a = favs[i];
        if (!a) return;
        Menu.open(a.name, [
            {label: T('فتح'), act: function () { Menu.close(); openApp(a); }},
            {label: T('تحريك'), act: function () { Menu.close(); st.moving = st.favStart + i; st.tileSel = st.moving; showStrip(); }},
            {label: T('إزالة من المفضلة'), act: function () {
                Store.set('fav_apps', favs.filter(function (x) { return x.id !== a.id; }));
                Menu.close(); st.tileSel = 0; showStrip();
            }},
            {label: T('إلغاء'), act: Menu.close}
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
            case 406: loadPage(); fetchPrayer(); UI.bubble(T('جاري تحديث الصفحة…')); break;   // blue
            case 457: showStatus(); break;                                   // info
            case K.BACK:
            case K.ESC:
                if (Store.get('back_stay')) {                                 // the app stays on screen (and the TV's "last app")
                    if (now - st.backAt > 60000) UI.bubble(T('زر الرجوع لا يغلق التطبيق — للخروج استعمل زر Home، والخيار في الإعدادات ← التلفاز والريموت'), 5000);
                    st.backAt = now;
                    break;
                }
                if (now - st.backAt < 2500) { st.backAt = 0; UI.hideBubble(); TV.hide(); }
                else { st.backAt = now; UI.bubble(T('اضغط رجوع مرة أخرى لإخفاء التطبيق (يبقى يعمل للأذان)')); }
                break;
            case 447: case 448: case 449:                                    // volume / mute: the TV handles them
                return;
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
    function onOff(k) { return function () { return !!Store.get(k); }; }
    function tog(label, k, after, sub) { return {label: label, sub: sub, sw: onOff(k), act: function () { Store.toggle(k); if (after) after(); }}; }
    function num(label, k, min, max, step, unit, back, after, sub) {
        return {label: label, sub: sub, value: function () { return Store.get(k) + (unit || ''); },
            lr: function (d) { Store.set(k, Math.max(min, Math.min(max, Store.get(k) + d * (step || 1)))); if (after) after(Store.get(k)); Menu.refresh(); },
            act: function () { Menu.number(label, k, min, max, step, unit, back, after); }};
    }
    function sec(t) { return {section: t}; }

    /** A TV volume level (the TV's own scale); 0 = zeroText (leave the volume). get/put read and write the value. */
    function volRow(label, get, put, zeroText, back, sub) {
        var now = function () { var v = TV.volume(); return v === null ? '' : T('صوت التلفاز الآن: {0}{1}', v, TV.muted() ? T(' (صامت)') : ''); };
        return {label: label, sub: function () { return [sub, now()].filter(function (x) { return x; }).join('  •  '); },
            value: function () { return get() > 0 ? String(get()) : zeroText; },
            lr: function (d) { put(Math.max(0, Math.min(100, get() + d))); Menu.refresh(); },
            act: function () { Store.set('_tmp', get()); Menu.number(label, '_tmp', 0, 100, 1, '', back, function (v) { put(v); }); }};
    }
    function volKey(label, k, zeroText, back, sub) {
        return volRow(label, function () { return +Store.get(k) || 0; }, function (v) { Store.set(k, v); }, zeroText, back, sub);
    }
    // ---- what happens when an event ends (one row per event, in that event's own page)
    function afterMode(ev) { return C.afterMode(ev, Store.get('after_' + ev), Store.get('adhan_return'), Store.get('quran_after')); }

    function afterValue(ev) {
        var m = afterMode(ev), app = Store.get('after_' + ev + '_app');
        return m === C.AFTER.APP && app ? T('فتح {0}', app.name) : m === C.AFTER.LAST ? T('آخر تطبيق مفتوح') : T('الصفحة الرئيسية');
    }

    function afterRow(label, ev, back, sub) {
        return {label: label, sub: sub, go: true, value: function () { return afterValue(ev); }, act: function () { pickAfter(label, ev, back); }};
    }

    function pickAfter(label, ev, back) {
        var modes = [C.AFTER.HOME, C.AFTER.LAST, C.AFTER.APP];
        Menu.choice(label, [T('الصفحة الرئيسية للتطبيق'), T('آخر تطبيق أو قناة كانت مفتوحة'), T('تطبيق معيّن…')], modes.indexOf(afterMode(ev)), function (i) {
            if (modes[i] === C.AFTER.APP) { pickAfterApp(label, ev, back); return; }
            Store.set('after_' + ev, modes[i]);
            back();
        }, back);
    }

    /** The app list comes from the TV itself; saved only once an app is picked, so the option never points nowhere. */
    function pickAfterApp(label, ev, back) {
        var up = function () { pickAfter(label, ev, back); };
        Menu.open(label, [{label: T('جاري قراءة تطبيقات التلفاز…'), info: true}, {label: T('رجوع'), act: up}], up);
        var mine = Menu.token();
        TV.apps(function (list) {
            if (!Menu.isOpen() || Menu.token() !== mine) return;
            list = list.filter(function (a) { return a.id && a.name; }).sort(function (a, b) { return a.name.localeCompare(b.name); });
            if (!list.length) { pickKnownApp(label, ev, back, up); return; }
            var cur = Store.get('after_' + ev + '_app') || {};
            Menu.choice(label, list.map(function (a) { return a.name; }), list.map(function (a) { return a.id; }).indexOf(cur.id), function (i) {
                Store.set('after_' + ev + '_app', {id: list[i].id, name: list[i].name});
                Store.set('after_' + ev, C.AFTER.APP);
                back();
            }, up);
        });
    }

    /** The TV keeps its list to itself: well-known apps instead, and a try, because nobody can tell whether one is installed. */
    function pickKnownApp(label, ev, back, up) {
        var cur = Store.get('after_' + ev + '_app') || {};
        var items = [{label: T('هذا التلفاز لا يعرض قائمة تطبيقاته للتطبيقات الأخرى، فهذه أشهر التطبيقات. اختر واحداً ثم جرّب فتحه.'), info: true}];
        TV.knownApps().forEach(function (a) {
            items.push({label: a.name, value: function () { return a.id === cur.id ? '✓' : a.has ? T('مثبّت') : ''; }, act: function () {
                Store.set('after_' + ev + '_app', {id: a.id, ids: a.ids, dial: a.dial, name: a.name});
                Store.set('after_' + ev, C.AFTER.APP);
                Menu.open(label, [
                    {label: T('تم اختيار «{0}». إذا لم يفتح في التجربة فهو غير مثبّت أو لا يسمح التلفاز بفتحه.', a.name), info: true},
                    {label: T('جرّب فتحه الآن'), act: function () { openApp(a); }},
                    {label: T('اختيار تطبيق آخر'), act: function () { pickKnownApp(label, ev, back, up); }},
                    {label: T('تم'), act: back}
                ], back);
            }});
        });
        items.push({label: T('رجوع'), act: up});
        Menu.open(label, items, up);
    }

    /** The language of the interface: 'auto' follows the TV. Everything on the screen is drawn again. */
    function useLang() {
        var tv = '';
        try { tv = navigator.language || navigator.userLanguage || ''; } catch (e) { /* unknown: English */ }
        I18N.use(I18N.resolve(Store.get('lang'), tv));
        var h = document.documentElement, rtl = I18N.rtl();
        h.lang = I18N.lang();
        h.dir = rtl ? 'rtl' : 'ltr';
        document.body.classList[rtl ? 'remove' : 'add']('ltr');
        $('plCtrL').textContent = T('المتبقي');
        $('qrTxt').textContent = T('امسح الرمز بكاميرا الجوال');
    }

    /** Findable for everyone, whatever language is on. */
    function langLabel() { return I18N.lang() === 'en' ? 'Language' : T('اللغة') + ' / Language'; }

    function pickLang(back) {
        var ks = ['auto'].concat(I18N.NAMES.map(function (x) { return x[0]; }));
        Menu.choice(langLabel(), [T('لغة التلفاز (تلقائي)')].concat(I18N.NAMES.map(function (x) { return x[1]; })), ks.indexOf(Store.get('lang')), function (i) {
            Store.set('lang', ks[i]);
            Menu.close();
            useLang();
            UI.redraw();
            ph.on = undefined;                             // the photo comes back on the new board
            parseToday(); timesBadge(); scheduleAlarms();
            UI.weather(st.weather);
            UI.moon(true);
            tick();
            back();
        }, back);
    }
    function langName() {
        var k = Store.get('lang'), n = I18N.NAMES.filter(function (x) { return x[0] === I18N.lang(); })[0][1];
        return k === 'auto' ? T('تلقائي: {0}', n) : n;
    }

    function go(icon, label, sub, fn) { return {icon: icon, label: label, sub: sub, go: true, act: fn}; }
    /** A row that opens a sub-page of the same tab. */
    function page(label, sub, fn) { return {label: label, sub: sub, go: true, act: fn}; }

    function showSettings() {
        hideStrip();
        var back = showSettings;
        var on = function (k, yes, no) { return Store.get(k) ? yes : no; };
        Menu.open(T('الإعدادات'), [
            sec(T('الصلاة')),
            go('adhan', T('الأذان'), function () {
                return on('adhan_on', T('مفعّل'), T('متوقف')) + '  •  ' + Player.soundLabel(Store.get('adhan_url')) + '  •  ' + maskNames(Store.get('adhan_mask'));
            }, function () { showAdhan(); }),
            go('iqama', T('الإقامة'), function () {
                return on('iq_on', T('مفعّل • من تقويم المسجد'), T('متوقف'));
            }, function () { showIqama(); }),
            go('clock', T('المسجد والأوقات'), function () { return (st.pd && st.pd.name) || st.source; }, showMosque),
            sec(T('التلاوة والذكر')),
            go('quran', T('القرآن الكريم'), function () {
                var n = (Store.get('quran_items') || []).length;
                return reciterName(Store.get('q_reciter')) + '  •  ' + (n ? T('{0} قراءة مجدولة', n) : T('لا قراءات مجدولة'));
            }, function () { showQuran(); }),
            go('azkar', T('الأذكار'), function () {
                var r = [];
                if (Store.get('azk_m_on')) r.push(T('الصباح')); if (Store.get('azk_e_on')) r.push(T('المساء')); if (Store.get('azk_s_on')) r.push(T('النوم'));
                return r.length ? T('تلقائياً: {0}', r.join(T('، '))) : T('بدون أذكار تلقائية');
            }, function () { showAzkar(); }),
            sec(T('رمضان والمناسبات')),
            go('ramadan', T('وضع رمضان'), function () {
                var m = Store.get('ram_mode');
                return (m === 'off' ? T('متوقف') : m === 'on' ? T('ظاهر دائماً (معاينة)') : T('تلقائي في رمضان')) + (App.ramadan() ? T('  •  مفعّل الآن') : '');
            }, showRamadan),
            go('events', T('العدّادات والمناسبات'), T('رمضان، العيدان، المناسبات الهجرية والتذكير'), function () { showCountdown(); }),
            sec(T('الشاشة')),
            go('display', T('الشاشة والبطاقات'), function () {
                return T('{0}  •  حجم البطاقات {1}%', Store.get('bg_mode') === 'live' ? T('صفحة Mawaqit') : T('لوحة الأوقات'), Store.get('ui_size'));
            }, function () { showDisplay(); }),
            go('look', T('المظهر والخطوط'), function () {
                return themeName(Store.get('theme_mode')) + '  •  ' + UI.FONTS_N[Store.get('font_names')] + (Store.get('ring_on') ? T('  •  حلقة العدّ') : '');
            }, showLook),
            go('weather', T('الطقس والموقع'), function () { return on('w_on', location().city || T('تلقائي'), T('البطاقة مخفية')); }, function () { showWeather(); }),
            go('saver', T('حماية الشاشة والتعتيم الليلي'), function () {
                return T('تعتيم بعد {0} د  •  ليلي {1}', Store.get('st_1'), on('nd_on', Store.get('nd_level') + '%', T('متوقف')));
            }, function () { showSaver(); }),
            sec(T('التلفاز')),
            go('tv', T('التلفاز والريموت'), function () {
                var v = TV.volume();
                return (Store.get('back_stay') ? T('الرجوع لا يغلق التطبيق') : T('الرجوع مرتين يخفي التطبيق')) + (v !== null ? T('  •  الصوت {0}', v) : '');
            }, function () { showTv(); }),
            go('phone', T('التحكم من الجوال والمزامنة'), function () {
                return Sync.configured() ? T('مربوط  •  {0}', Sync.status()) : T('غير مربوط  •  اربطه بالجوال عبر رمز QR');
            }, showSync),
            sec(T('الصيانة')),
            go('backup', T('نسخ احتياطي واستعادة'), T('نسخة تلقائية كل يوم'), showBackup),
            go('log', T('سجل الأحداث'), T('للتشخيص عند وجود مشكلة'), function () { Menu.info(T('سجل الأحداث'), Log.lines().slice(-80).reverse().join('\n') || '—', back, true); }),
            go('update', T('تحديث التطبيق'), function () { return T('الإصدار {0}  •  {1}', VERSION, Ota.status()); }, showUpdate),
            go('about', T('حول التطبيق'), T('الإصدار {0}', VERSION), showAbout)
        ], Menu.close, null, T('OK: فتح   •   رجوع أو الأحمر: إغلاق'));
    }

    /** TV: Back behaviour, speaker volume and a minimum volume for the adhan. */
    function showTv() {
        var back = showTv;
        var hasVol = TV.volume() !== null;
        var items = [
            sec(T('زر الرجوع')),
            {label: T('زر الرجوع لا يُخفي التطبيق'), sub: function () {
                return Store.get('back_stay') ? T('الرجوع لا يغلق ولا يخفي التطبيق، فيبقى «آخر تطبيق» عند تشغيل التلفاز') : T('الرجوع مرتين يخفي التطبيق (يبقى يعمل للأذان)');
            }, sw: onOff('back_stay'), act: function () { Store.toggle('back_stay'); }},
            sec(T('الصوت')),
            {label: T('صوت التلفاز'), sub: hasVol ? T('يمين/يسار للتغيير، وأزرار الصوت في الريموت تعمل دائماً') : T('أزرار الصوت في الريموت تعمل دائماً داخل التطبيق'),
                value: function () { var v = TV.volume(); return v === null ? T('غير متاح') : (TV.muted() ? T('صامت  ') : '') + v; },
                lr: hasVol ? function (d) { var v = TV.volume(); if (v !== null) TV.setVolume(v + d); Menu.refresh(); } : undefined,
                act: hasVol ? function () { TV.setMute(!TV.muted()); } : undefined},
            sec(T('المطوّر')),
            {label: T('كود هذا الجهاز'), sub: T('كود ثابت لهذا التلفاز، يعرفه به المطوّر عند المساعدة'), value: function () { return Stats.code() || '—'; }},
            tog(T('إحصاءات وتقارير الأخطاء'), 'stats', null, T('كود الجهاز وإصدار التطبيق وموديل التلفاز والأخطاء فقط. لا يُرسل المسجد ولا المكان ولا الروابط'))
        ];
        Menu.open(T('التلفاز والريموت'), items, showSettings);
    }

    /** Sound chooser: library, bundled, custom URL; plays a short preview. */
    function pickSound(title, key, kind, allowNone, back) {
        var cat = kind === 'dua' ? D.DUA_CATALOG : D.ADHAN_CATALOG;
        var cur = Store.get(key), fx = $('aFx');
        var items = [];
        if (allowNone) items.push({label: allowNone === true ? T('بدون') : allowNone, value: cur ? '' : '✓', act: function () { Store.set(key, ''); fx.pause(); back(); }});
        cat.forEach(function (c) {
            items.push({
                label: c[1], sub: D.BUNDLED[c[0]] ? T('داخل التطبيق (بدون إنترنت)') : T('من الإنترنت'), value: cur === c[0] ? '✓' : '',
                act: function () { Store.set(key, c[0]); fx.pause(); back(); },
                lr: function () { fx.src = Player.soundUrl(c[0]); fx.volume = 0.6; fx.play(); }
            });
        });
        items.push({label: T('رابط ملف صوت مخصص (https)…'), value: /^https?:/.test(cur) ? '✓' : '', act: function () {
            Menu.text(T('رابط ملف الصوت المباشر'), /^https?:/.test(cur) ? cur : 'https://', function (v) {
                if (/^https?:\/\/.+/.test(v)) Store.set(key, v);
                back();
            }, back);
        }});
        Menu.open(title, items, function () { fx.pause(); back(); }, Math.max(0, cat.map(function (c) { return c[0]; }).indexOf(cur)) + (allowNone ? 1 : 0),
            T('OK: اختيار   •   يمين/يسار: تجربة الصوت   •   رجوع'));
    }

    function soundRow(label, key, sameText, back, kind) {
        return {label: label, go: true, value: function () { return Store.get(key) ? Player.soundLabel(Store.get(key)) : sameText || T('بدون'); },
            act: function () { pickSound(label, key, kind || 'adhan', sameText ? T('نفس صوت الأذان') : false, back); }};
    }

    /** Everything about the adhan and nothing else; long groups of options are one level deeper. */
    function showAdhan() {
        var back = showAdhan;
        var items = [
            tog(T('رفع الأذان تلقائياً'), 'adhan_on', scheduleAlarms, T('في وقت كل صلاة مختارة بالأسفل')),
            {label: T('الصلوات التي يُرفع لها الأذان'), go: true, value: function () { return maskNames(Store.get('adhan_mask')); },
                act: function () { pickMask(T('الصلوات التي يُرفع لها الأذان'), 'adhan_mask', back); }},
            page(T('صوت الأذان ومستواه'), function () { return Player.soundLabel(Store.get('adhan_url')); }, showAdhanVoice),
            page(T('قبل الأذان'), T('الرسالة، النطق، فقاعة الوقت الباقي'), showAdhanPre),
            page(T('الدعاء وخط التقدّم'), T('نص الدعاء وصوته بعد الأذان'), showAdhanDua),
            page(T('فتح التطبيق وقت الأذان'), function () { return Store.get('adhan_autoopen') ? T('تلقائياً، قبل الأذان بـ {0} ث', Store.get('autoopen_secs')) : T('متوقف'); }, showAdhanOpen),
            page(T('بعد الأذان'), function () { return afterValue('adhan'); }, showAdhanAfter),
            sec(T('تجربة'))
        ];
        items.push({label: T('تجربة أذان صلاة…'), go: true, act: function () {
            Menu.choice(T('تجربة أذان'), D.PRAYERS, -1, function (k) { Menu.close(); Player.testAdhan(k); }, back);
        }});
        Menu.open(T('الأذان'), items, showSettings);
    }

    /** Whose voice, for which prayer, and how loud. */
    function showAdhanVoice() {
        var back = showAdhanVoice;
        var items = [
            soundRow(T('صوت الأذان'), 'adhan_url', '', back),
            soundRow(T('صوت أذان الفجر'), 'adhan_fajr_url', T('نفس الأذان'), back),
            {label: T('صوت مختلف لصلاة معيّنة'), sub: T('الجمعة، الظهر، العصر، المغرب، العشاء'), go: true,
                value: function () {
                    var n = ['adhan_fri_url', 'adhan_p1', 'adhan_p2', 'adhan_p3', 'adhan_p4'].filter(function (k) { return Store.get(k); }).length;
                    return n ? T('{0} مختلف', n) : T('كلها نفس الأذان');
                }, act: showAdhanPer}
        ];
        items.push(volKey(T('صوت التلفاز وقت الأذان'), 'adhan_tv_vol', T('بدون تغيير'), back,
            T('رقم من عدّاد صوت التلفاز (مثلاً 11)، يُضبط قبل الأذان ويرجع كما كان بعده. 0 = بدون تغيير')));
        items.push(volKey(T('صوت التلفاز لأذان الفجر'), 'adhan_tv_vol_fajr', T('مثل بقية الصلوات'), back, T('مثلاً 5 لأذان أهدأ في الليل')));
        Menu.open(T('صوت الأذان ومستواه'), items, showAdhan);
    }

    /** The message, the spoken sentence and the bubble before the adhan. */
    function showAdhanPre() {
        var back = showAdhanPre;
        var items = [];
        items.push(num(T('رسالة «سيُرفع الآن الأذان» قبله بـ'), 'adhan_pre_secs', 0, 10, 1, T(' ث'), back, null, T('0 = بدون رسالة، والأذان يبدأ في ثانيته بالضبط')));
        items.push(tog(T('نطق «سيُرفع الآن أذان …» بالصوت'), 'ann_snd', null, T('تُسمع الجملة مع الرسالة وتنتهي قبل الأذان (الرسالة تظهر 4 ث على الأقل)')));
        items.push(tog(T('فقاعة «الظهر بعد 05:00»'), 'pre_on', null, T('دائرة تعدّ الوقت الباقي للأذان، فوق الشاشة الرئيسية')));
        items.push(num(T('تظهر الفقاعة قبل الأذان بـ'), 'pre_min', 1, 120, 1, T(' د'), back));
        if (TV.canBanner()) {
            items.push(tog(T('إشعار قبل الصلاة فوق التطبيقات الأخرى'), 'ntf_before', null, T('بنفس مهلة الفقاعة، حين تشاهد تطبيقاً آخر')));
            items.push(tog(T('إشعار «حان وقت الصلاة»'), 'ntf_at', null, T('فقط إذا كان التطبيق لا يفتح وحده للأذان')));
        }
        items.push({label: T('تجربة إشعار التلفاز'), sub: T('يبيّن هل يسمح هذا التلفاز بإشعارات فوق التطبيقات'), act: bannerTest});
        items.push({label: T('شكل الفقاعة'), value: function () { return Store.get('pre_shape') === 'pill' ? T('مستطيلة') : T('دائرة'); },
            act: function () { Store.set('pre_shape', Store.get('pre_shape') === 'pill' ? 'circle' : 'pill'); }});
        items.push(num(T('حجم الفقاعة'), 'pre_size', 50, 200, 10, '%', back));
        items.push(tog(T('الثواني في الفقاعة'), 'pre_secs', null, T('وإلا الدقائق فقط')));
        items.push({label: T('موضع الفقاعة'), go: true, value: function () {
            var p = Store.get('pos_pre');
            return (UI.POS.filter(function (x) { return x[0] === p; })[0] || [0, T('الافتراضي')])[1];
        }, act: function () {
            Menu.choice(T('موضع الفقاعة'), [T('الافتراضي')].concat(UI.POS.map(function (p) { return p[1]; })),
                Math.max(0, UI.POS.map(function (p) { return p[0]; }).indexOf(Store.get('pos_pre')) + 1), function (i) {
                    Store.set('pos_pre', i ? UI.POS[i - 1][0] : ''); UI.placeAll(); back();
                }, back);
        }});
        Menu.open(T('قبل الأذان'), items, showAdhan);
    }

    /** The du'a after the adhan and the progress line under both. */
    function showAdhanDua() {
        var back = showAdhanDua;
        var items = [];
        items.push(tog(T('عرض نص الدعاء على الشاشة'), 'adhan_dua_show'));
        items.push(soundRow(T('صوت الدعاء'), 'adhan_dua_url', '', back, 'dua'));
        items.push(num(T('مدة عرض النص إذا لم يكن للدعاء صوت'), 'adhan_dua_secs', 5, 120, 5, T(' ث'), back));
        items.push(tog(T('خط التقدّم تحت الأذان والدعاء'), 'adhan_bar', null, T('يمتلئ مع الصوت ويعرض الوقت الباقي حتى ينتهي')));
        Menu.open(T('الدعاء وخط التقدّم'), items, showAdhan);
    }

    /** Coming to the front by itself for the adhan. */
    function showAdhanOpen() {
        var back = showAdhanOpen;
        var items = [];
        items.push(tog(T('فتح التطبيق تلقائياً وقت الأذان'), 'adhan_autoopen', scheduleAlarms, T('إذا كان التلفاز يعمل على قناة أو تطبيق آخر')));
        items.push(num(T('يظهر التطبيق قبل الأذان بـ'), 'autoopen_secs', 5, 120, 5, T('ث'), back, scheduleAlarms, T('ما يُشاهَد يتوقف من هذه اللحظة فقط')));
        items.push({label: T('تجربة الفتح التلقائي'), sub: T('يُخفى التطبيق، وبعد دقيقتين يجب أن يظهر وحده بأذان تجريبي'), act: alarmTest});
        Menu.open(T('فتح التطبيق وقت الأذان'), items, showAdhan);
    }

    /** What happens when the adhan and its du'a are over. */
    function showAdhanAfter() {
        var back = showAdhanAfter;
        var items = [];
        items.push(num(T('بقاء الشاشة بعد انتهاء الدعاء'), 'adhan_wait', 0, 60, 1, T(' ث'), back, null, T('ثم تبدأ الإقامة أو يعود التلفاز لما كان عليه')));
        items.push(afterRow(T('بعد الأذان'), 'adhan', back, T('إذا كان عدّاد الإقامة مفعّلاً يُطبَّق خيار تبويب «الإقامة» بدلاً منه')));
        items.push(tog(T('رسالة «جارٍ العودة لآخر تطبيق»'), 'ret_notice', null, T('تظهر لحظات عند انتهاء الأذان أو القرآن أو الأذكار')));
        Menu.open(T('بعد الأذان'), items, showAdhan);
    }

    /** Other adhan sounds for Friday and each prayer (empty = the main adhan). */
    function showAdhanPer() {
        var back = showAdhanPer;
        var items = [soundRow(T('أذان الجمعة'), 'adhan_fri_url', T('نفس الأذان'), back)];
        [1, 2, 3, 4].forEach(function (k) { items.push(soundRow(T('أذان {0}', D.PRAYERS[k]), 'adhan_p' + k, T('نفس الأذان'), back)); });
        items.push({label: T('أذان الفجر يُختار في الصفحة السابقة.'), info: true});
        Menu.open(T('صوت مختلف لصلاة معيّنة'), items, showAdhanVoice);
    }

    /** Hide the app and let the Tizen alarm bring it back in 2 minutes with a test adhan. */
    function alarmTest() {
        var at = Date.now() + 120000;
        Store.set('alarm_test_at', at);
        scheduleAlarms();
        Menu.close();
        hideStrip();
        Log.info('ALARM', 'test at ' + new Date(at).toTimeString().slice(0, 8));
        if (!TV.tizen) { UI.bubble(T('هذه التجربة تعمل على التلفزيون فقط'), 4000); return; }
        UI.bubble(T('سيُغلق التطبيق الآن. افتح قناة أو تطبيقاً آخر، وخلال دقيقتين يجب أن يظهر التطبيق وحده ويرفع أذاناً تجريبياً.'), 0);
        setTimeout(function () { UI.hideBubble(); TV.hide(); }, 6000);
    }

    function checkAlarmTest(now) {
        var at = Store.get('alarm_test_at');
        if (!at || now < at) return;
        Store.set('alarm_test_at', 0);
        var ok = st.alarmAt > 0 && now - st.alarmAt < 5 * 60000;
        Log.info('ALARM', 'test due; brought forward by the alarm: ' + ok);
        if (at < now - 10 * 60000) return;                  // much too late: skip silently
        if (!Player.busy()) Player.testAdhan(1);
        UI.bubble(ok ? T('نجحت التجربة: المنبّه فتح التطبيق في وقته') : T('لم يفتح المنبّه التطبيق (التطبيق كان مفتوحاً أصلاً أو التلفزيون لا يدعم المنبّه)'), 10000);
    }

    function maskNames(m) {
        var r = D.PRAYERS.filter(function (p, k) { return m & (1 << k); });
        return r.length === 5 ? T('كل الصلوات') : r.length ? r.join(T('، ')) : T('لا شيء');
    }

    function pickMask(title, key, back) {
        var items = D.PRAYERS.map(function (p, k) {
            return {label: p, sw: function () { return !!(Store.get(key) & (1 << k)); },
                act: function () { Store.set(key, Store.get(key) ^ (1 << k)); scheduleAlarms(); }};
        });
        items.push({label: T('تم'), act: back});
        Menu.open(title, items, back);
    }

    function showIqama() {
        var back = showIqama;
        var items = [
            tog(T('عدّاد الإقامة بعد الأذان'), 'iq_on', null, T('يعتمد حصراً على وقت الإقامة المحدد في تقويم المسجد على Mawaqit')),
            {label: T('مصدر وقت الإقامة'), sub: T('من تقويم المسجد فقط؛ عند غياب الوقت لا يبدأ العدّاد'), info: true},
            sec(T('بعد الإقامة')),
            num(T('مدّة عرض «أُقيمت الصلاة»'), 'iq_pray', 1, 60, 1, T(' د'), back, null, T('ثم تعود الشاشة الرئيسية')),
            tog(T('بدون عدّاد يوم الجمعة'), 'iq_skip_fri', null, T('لأن الخطبة بين الأذان والإقامة')),
            afterRow(T('بعد الإقامة والصلاة'), 'iqama', back)
        ];
        Menu.open(T('الإقامة'), items, showSettings);
    }

    function showAzkar() {
        var back = showAzkar;
        Menu.open(T('الأذكار'), [
            sec(T('تلقائياً كل يوم')),
            tog(T('أذكار الصباح'), 'azk_m_on', scheduleAlarms, T('بعد الفجر')),
            num(T('بعد الفجر بـ'), 'azk_m_off', 0, 300, 5, T(' د'), back, scheduleAlarms),
            tog(T('أذكار المساء'), 'azk_e_on', scheduleAlarms, T('بعد العصر')),
            num(T('بعد العصر بـ'), 'azk_e_off', 0, 300, 5, T(' د'), back, scheduleAlarms),
            tog(T('أذكار النوم'), 'azk_s_on', scheduleAlarms, T('بعد العشاء')),
            num(T('بعد العشاء بـ'), 'azk_s_off', 0, 400, 5, T(' د'), back, scheduleAlarms),
            sec(T('بعد الصلاة')),
            tog(T('الأذكار بعد الصلاة كتابةً على الشاشة'), 'azk_after_on', null, T('بعد الإقامة وانتهاء الصلاة (المدّة في «الإقامة»)، حتى بدون عدّاد الإقامة')),
            {label: T('صلوات الأذكار المكتوبة'), go: true, value: function () { return maskNames(Store.get('azk_after_mask')); },
                act: function () { pickMask(T('صلوات الأذكار المكتوبة'), 'azk_after_mask', back); }},
            tog(T('الإخلاص والمعوّذتان 3 مرات بعد كل صلاة'), 'azk_after_qul3', null, T('عند الإيقاف: 3 مرات بعد الفجر والمغرب، ومرة بعد غيرهما')),
            tog(T('الأذكار بعد الصلاة بالصوت'), 'iq_azk', null, T('بعد عدّاد الإقامة، بدل الكتابة فقط')),
            sec(T('القراءة')),
            num(T('أقصى تكرار للذكر الواحد'), 'azk_rep', 1, 100, 1, '', back),
            num(T('سكوت بين ذكر وآخر'), 'azk_gap', 0, 30, 1, T(' ث'), back),
            sec(T('بعد الانتهاء')),
            afterRow(T('بعد أذكار الصباح والمساء'), 'azkar', back),
            afterRow(T('بعد أذكار النوم'), 'sleep', back),
            sec(T('استمع الآن')),
            {label: T('استمع الآن: أذكار الصباح والمساء'), act: function () { Menu.close(); Player.azkar({z: 'ms', zt: T('أذكار الصباح والمساء')}, true); }},
            {label: T('استمع الآن: الأذكار بعد الصلاة'), act: function () { Menu.close(); Player.azkar({z: 'after', zt: T('الأذكار بعد السلام من الصلاة')}, true); }},
            {label: T('اعرض الآن: الأذكار بعد الصلاة كتابةً'), act: function () { Menu.close(); Player.azkar({z: 'after', zt: T('الأذكار بعد السلام من الصلاة'), text: true}, true); }},
            {label: T('استمع الآن: أذكار النوم'), act: function () { Menu.close(); Player.azkar({z: 'sleep', zt: T('أذكار النوم')}, true); }}
        ], showSettings);
    }

    function azkarNow() {
        var h = new Date().getHours();
        var o = h >= 19 || h < 3 ? {z: 'sleep', zt: T('أذكار النوم')} : {z: 'ms', zt: h < 12 ? T('أذكار الصباح') : T('أذكار المساء')};
        Menu.close(); hideStrip();
        Player.azkar(o, true);
    }

    // ---- Quran
    function reciterName(k) { k = D.reciter(k); return (D.RECITERS.filter(function (r) { return r[0] === k; })[0] || [0, k || T('الافتراضي')])[1]; }

    function quranNow() {
        hideStrip();
        var last = Store.get('q_now_s') || 18;
        Menu.choice(T('استمع الآن — اختر السورة'), D.SURAHS.map(function (s, i) { return (i + 1) + '. ' + s; }), last - 1, function (i) {
            Store.set('q_now_s', i + 1);
            Menu.close();
            Player.quran({s: i + 1, a: 0, b: 0, r: ''}, true);
        }, Menu.close);
    }

    function whenLabel(o) {
        if (o.t === 'fix') return T('الساعة {0}', C.hm(o.h));
        return o.t === 'pre' ? T('قبل {0} بـ {1} د', D.PRAYERS[o.p], o.h) : T('بعد {0} بـ {1} د', D.PRAYERS[o.p], o.h);
    }

    function daysLabel(m) {
        if (m === 127) return T('كل يوم');
        return D.DAY_NAMES.filter(function (d, i) { return m & (1 << i); }).join(T('، ')) || T('لا يوم');
    }

    function saveItem(o) {
        var ar = (Store.get('quran_items') || []).filter(function (x) { return x.id !== o.id; });
        ar.push(o);
        Store.set('quran_items', ar);
        scheduleAlarms();
    }

    /** Everything about the Quran and nothing else. */
    function showQuran() {
        var back = showQuran;
        Menu.open(T('القرآن الكريم'), [
            {label: T('استمع الآن'), sub: T('اختر سورة وتبدأ التلاوة'), go: true, act: quranNow},
            page(T('القراءات المجدولة'), function () {
                var n = (Store.get('quran_items') || []).length;
                return !Store.get('quran_on') ? T('متوقفة') : n ? T('العدد {0}', n) : T('سور تُقرأ وحدها في أوقات تختارها');
            }, showQuranSched),
            page(T('ختمة القرآن'), khatmaLine, showKhatma),
            sec(T('التلاوة')),
            {label: T('القارئ الافتراضي'), go: true, value: function () { return reciterName(Store.get('q_reciter')); },
                act: function () { pickReciter(Store.get('q_reciter'), function (k) { Store.set('q_reciter', k); back(); }, back); }},
            tog(T('تلاوة متصلة بلا سكوت بين الآيات'), 'q_wa', null, T('كل آية تبدأ بالضبط حيث تنتهي السابقة. أوقفه إذا ظهرت مشكلة في الصوت')),
            num(T('وصل الآيات'), 'q_join', 0, 800, 50, T(' ملّي ث'), back, null,
                T('يحذف السكوت في آخر كل آية لتُسمع التلاوة متصلة. 0 = بدون حذف، زِده إذا بقي فاصل وأنقصه إذا انقطع آخر الآية')),
            sec(T('ترجمة المعاني')),
            {label: T('ترجمة المعاني تحت الآية'), go: true, sub: T('من موقع QuranEnc.com'), value: function () { return Store.get('q_tr') ? Store.get('q_tr_name') : T('بدون'); },
                act: function () { pickTranslation(back); }},
            num(T('حجم خط الترجمة'), 'q_tr_size', 60, 160, 5, '%', back, null, T('بالنسبة إلى حجم الآية')),
            sec(T('مظهر صفحة القراءة')),
            num(T('حجم خط الآيات (الأقصى)'), 'q_size', 50, 160, 5, '%', back, null, T('الآية تُعرض كاملة دائماً، ويصغر الخط للآيات الطويلة فقط')),
            num(T('تعتيم الشاشة الرئيسية خلف القراءة'), 'q_bg', 40, 100, 5, '%', back, null, T('100% = خلفية سوداء بالكامل')),
            tog(T('سطر «OK: إيقاف مؤقت • رجوع: إنهاء»'), 'q_hint')
        ], showSettings);
    }

    /** Language, then one of its translations. The names are those of the source, never translated. */
    function pickTranslation(back) {
        var here = function () { pickTranslation(back); };
        Menu.choice(T('ترجمة المعاني تحت الآية'), [T('بدون')].concat(QTr.LANGS.map(function (l) { return l[1]; })),
            Store.get('q_tr') ? 1 + QTr.LANGS.map(function (l) { return l[0]; }).indexOf(Store.get('q_tr_lang')) : 0, function (i) {
                if (!i) { Store.set('q_tr', ''); back(); return; }
                var lang = QTr.LANGS[i - 1], at = Menu.token();
                UI.bubble(T('جاري التحميل…'), 0);
                qtr.list(lang[0], function (l) {
                    if (Menu.token() !== at) { UI.hideBubble(); return; }
                    if (!l.length) { UI.bubble(T('تعذّر تحميل الترجمات — تحقق من الإنترنت'), 5000); return; }
                    UI.hideBubble();
                    Menu.choice(lang[1], l.map(function (x) { return x.t; }), l.map(function (x) { return x.k; }).indexOf(Store.get('q_tr')), function (j) {
                        Store.set('q_tr_lang', lang[0]); Store.set('q_tr_name', l[j].t); Store.set('q_tr', l[j].k);
                        back();
                    }, here);
                });
            }, back);
    }

    // ---- khatma
    function dayText(ms) { var d = new Date(ms); return T('{0} {1} {2}', D.DAY_NAMES[d.getDay()], d.getDate(), D.MONTHS[d.getMonth()]); }

    function placeText(pos) {
        var x = Khatma.at(D.AYAHS, pos);
        return T('سورة {0}، الآية {1}', D.SURAHS[x.s - 1], x.a);
    }

    /** One line for the Quran page: off, waiting for its first day, or how far it is. */
    function khatmaLine() {
        if (!Store.get('kh_on')) return Store.get('kh_last') ? T('اكتملت آخر ختمة {0}', dayText(Store.get('kh_last'))) : T('القرآن كاملاً مقسّماً على أيام تختارها، وكل قراءة تكمل من حيث توقفت');
        var s = khatmaStart(Date.now());
        if (s > Date.now()) return T('تبدأ {0}', dayText(s));
        return T('صفحة {0} من {1}', Khatma.pageOf(Store.get('kh_pos')), Khatma.PAGES);
    }

    /** Switched on, or from the beginning again: the days count from today while nothing was read yet. */
    function khatmaBegin() {
        if (!Store.get('kh_ram') && (Store.get('kh_pos') === 1 || !Store.get('kh_start'))) Store.set('kh_start', Khatma.midnight(Date.now()));
        scheduleAlarms();
    }

    /** Everything about the khatma, inside the Quran tab. */
    function showKhatma() {
        var back = showKhatma;
        var DAYS = [[7, T('أسبوع')], [10, T('10 أيام')], [15, T('15 يوماً')], [29, T('29 يوماً (رمضان)')], [30, T('30 يوماً')], [60, T('شهران')], [90, T('3 أشهر')], [180, T('6 أشهر')], [365, T('سنة')]];
        Menu.open(T('ختمة القرآن'), [
            {info: true, label: function () {
                var pos = Store.get('kh_pos'), now = Date.now(), n = (Store.get('kh_times') || []).length, done = Store.get('kh_done');
                var txt = T('الموضع: {0}\nالجزء {1}   •   الصفحة {2} من {3}', placeText(pos), Khatma.juzOf(pos), Khatma.pageOf(pos), Khatma.PAGES);
                if (!n) return txt + '\n' + T('لا أوقات قراءة بعد: أضف وقتاً من «أوقات القراءة»');
                var p = khatmaPlan(null, now), s = khatmaStart(now);
                txt += '\n' + T('صفحات كل قراءة: {0} (حوالي {1} دقيقة)', p.pages, p.pages * Khatma.MIN_PER_PAGE);
                txt += '\n' + (s > now ? T('تبدأ {0} وتنتهي {1}', dayText(s), dayText(p.end)) : T('تنتهي {0}', dayText(p.end))) + (p.late ? T('   •   بعد الموعد بسبب قراءات فاتت') : '');
                return done ? txt + '   •   ' + T('ختمات مكتملة: {0}', done) : txt;
            }},
            tog(T('تشغيل الختمة'), 'kh_on', function () { if (Store.get('kh_on')) khatmaBegin(); else scheduleAlarms(); back(); }, T('القراءات تبدأ وحدها في أوقاتها')),
            {label: T('اقرأ الورد التالي الآن'), sub: T('يُحسب من الختمة'), act: function () { Menu.close(); hideStrip(); readKhatma(null, true); }},
            sec(T('الخطة')),
            {label: T('مدة الختمة'), go: true, value: function () { return T('{0} يوم', Store.get('kh_days')); }, act: function () {
                Menu.choice(T('مدة الختمة'), DAYS.map(function (x) { return x[1]; }).concat(T('عدد آخر…')), DAYS.map(function (x) { return x[0]; }).indexOf(Store.get('kh_days')), function (i) {
                    if (i === DAYS.length) { Menu.number(T('عدد الأيام'), 'kh_days', 1, 1000, 1, '', back, scheduleAlarms); return; }
                    Store.set('kh_days', DAYS[i][0]); scheduleAlarms(); back();
                }, back);
            }},
            {label: T('تبدأ الختمة'), go: true, sub: Store.get('kh_ram') ? T('حسب التاريخ الهجري في التطبيق') : null, value: function () { return Store.get('kh_ram') ? T('مع أول رمضان') : dayText(khatmaStart(Date.now())); }, act: function () {
                Menu.choice(T('تبدأ الختمة'), [T('اليوم'), T('غداً'), T('مع أول رمضان')], Store.get('kh_ram') ? 2 : -1, function (i) {
                    Store.set('kh_ram', i === 2);
                    if (i < 2) Store.set('kh_start', Khatma.dayAfter(Date.now(), i));
                    scheduleAlarms(); back();
                }, back);
            }},
            page(T('أوقات القراءة'), function () { return (Store.get('kh_times') || []).map(whenLabel).join('   •   ') || T('لا أوقات بعد'); }, showKhatmaTimes),
            tog(T('تعويض ما فات'), 'kh_catch', scheduleAlarms, T('القراءات الفائتة تُوزَّع على الباقي فتنتهي الختمة في موعدها. عند الإيقاف يبقى المقدار ثابتاً وتتأخر النهاية')),
            tog(T('ابدأ ختمة جديدة بعد الانتهاء'), 'kh_rep', null, T('من اليوم التالي، بنفس المدة والأوقات')),
            sec(T('الصوت')),
            {label: T('القارئ'), go: true, value: function () { return Store.get('kh_r') ? reciterName(Store.get('kh_r')) : T('الافتراضي'); },
                act: function () { pickReciter(Store.get('kh_r'), function (k) { Store.set('kh_r', k); back(); }, back); }},
            volKey(T('صوت التلفاز أثناء القراءة'), 'kh_v', T('بدون تغيير'), back, T('رقم من عدّاد صوت التلفاز (منخفض ليلاً، أعلى نهاراً)، ويرجع كما كان بعد القراءة')),
            sec(T('الموضع')),
            {label: T('أكمل من جزء…'), go: true, value: function () { return T('الجزء {0}', Khatma.juzOf(Store.get('kh_pos'))); }, act: function () {
                var l = [];
                for (var j = 1; j <= 30; j++) l.push(T('الجزء {0}', j) + '  •  ' + placeText(Khatma.juzStart(j)));
                Menu.choice(T('أكمل من جزء…'), l, Khatma.juzOf(Store.get('kh_pos')) - 1, function (i) { Store.set('kh_pos', Khatma.juzStart(i + 1)); back(); }, back);
            }},
            {label: T('أكمل من سورة وآية…'), go: true, value: function () { return placeText(Store.get('kh_pos')); }, act: function () {
                var x = Khatma.at(D.AYAHS, Store.get('kh_pos'));
                Menu.choice(T('أكمل من سورة وآية…'), D.SURAHS.map(function (s, i) { return (i + 1) + '. ' + s; }), x.s - 1, function (i) {
                    Store.set('_tmp', i === x.s - 1 ? x.a : 1);
                    Menu.number(T('من الآية'), '_tmp', 1, D.AYAHS[i], 1, '', back, function (v) { Store.set('kh_pos', Khatma.posOf(D.AYAHS, i + 1, v)); });
                }, back);
            }},
            {label: T('ابدأ من أول المصحف'), danger: true, sub: T('الموضع يرجع إلى الفاتحة وتبدأ المدة من اليوم'), act: function () {
                Menu.open(T('ابدأ من أول المصحف'), [{label: T('نعم، من البداية'), act: function () { Store.set('kh_pos', 1); khatmaBegin(); back(); }}, {label: T('إلغاء'), act: back}], back, 1);
            }}
        ], showQuran);
    }

    function showKhatmaTimes() {
        var back = showKhatmaTimes, list = Store.get('kh_times') || [];
        var items = list.map(function (o, i) {
            return {label: whenLabel(o), sub: function () { var m = C.itemMinute(o, st.pd && st.pd.times); return o.t !== 'fix' && m >= 0 ? T('اليوم {0}', C.hm(m)) : null; }, go: true,
                act: function () { editKhatmaTime(JSON.parse(JSON.stringify(o)), i); }};
        });
        if (list.length < 10) items.push({label: T('+ إضافة وقت'), act: function () { editKhatmaTime({t: 'post', p: 1, h: 45}, -1); }});
        Menu.open(T('أوقات القراءة'), items, showKhatma);
    }

    function editKhatmaTime(o, i) {
        var save = function (put) {
            var l = (Store.get('kh_times') || []).slice();
            if (i < 0) l.push(o); else if (put) l[i] = o; else l.splice(i, 1);
            Store.set('kh_times', l); scheduleAlarms(); showKhatmaTimes();
        };
        var items = whenRows(o, function () { editKhatmaTime(o, i); });
        items.push(sec(''), {label: T('حفظ'), sub: function () { return whenLabel(o); }, act: function () { delete o.hFix; save(true); }});
        if (i >= 0) items.push({label: T('حذف هذا الوقت'), danger: true, act: function () { save(false); }});
        items.push({label: T('رجوع بدون حفظ'), act: showKhatmaTimes});
        Menu.open(T('وقت قراءة الختمة'), items, showKhatmaTimes, null, T('OK: تغيير   •   يمين/يسار: تعديل سريع   •   رجوع: بدون حفظ'));
    }

    /** The readings that start by themselves. */
    function showQuranSched() {
        var back = showQuranSched;
        var items = [
            tog(T('تشغيل القراءات المجدولة'), 'quran_on', scheduleAlarms, T('سور تُقرأ وحدها في أوقات تختارها')),
            {label: T('يظهر التطبيق قبل القراءة المجدولة والأذكار بـ'), sub: T('من 1 ث إلى 10 د. القراءة نفسها تبدأ في وقتها'),
                value: function () { return C.secsLabel(C.openLead(Store.get('q_open_secs')) / 1000); },
                lr: function (d) {
                    var v = Store.get('q_open_secs'), st = v >= 120 ? 30 : v >= 30 ? 5 : 1;
                    Store.set('q_open_secs', Math.max(1, Math.min(600, v + d * st))); scheduleAlarms(); Menu.refresh();
                },
                act: function () { Menu.number(T('يظهر التطبيق قبل القراءة المجدولة بـ (ثوانٍ)'), 'q_open_secs', 1, 600, 1, T(' ث'), back, scheduleAlarms); }},
            afterRow(T('بعد القراءة المجدولة'), 'quran', back),
            {label: T('+ إضافة قراءة مجدولة'), act: function () {
                editItem({id: Date.now(), s: 18, a: 0, b: 0, r: '', t: 'pre', p: 1, h: 30, d: 32, on: true, v: 0}, true);
            }}
        ];
        (Store.get('quran_items') || []).forEach(function (o) {
            items.push({label: T('{0}سورة {1}{2}', o.on === false ? T('(موقوفة) ') : '', D.SURAHS[o.s - 1], o.a || o.b ? ' (' + (o.a || 1) + '–' + (o.b || T('النهاية')) + ')' : ''),
                sub: whenLabel(o) + '  •  ' + daysLabel(o.d) + (o.r ? '  •  ' + reciterName(o.r) : '') + (o.v > 0 ? T('  •  صوت {0}', o.v) : ''), go: true, act: function () { editItem(JSON.parse(JSON.stringify(o)), false); }});
        });
        Menu.open(T('القراءات المجدولة'), items, showQuran);
    }

    function pickReciter(cur, ok, back) {
        Menu.choice(T('القارئ'), D.RECITERS.map(function (r) { return r[1]; }),
            Math.max(0, D.RECITERS.map(function (r) { return r[0]; }).indexOf(D.reciter(cur))), function (i) { ok(D.RECITERS[i][0]); }, back);
    }

    /** Rows for the time of a reading: a fixed hour, or before / after a prayer. */
    function whenRows(o, back) {
        var TYPES = [['fix', T('ساعة محددة')], ['pre', T('قبل صلاة')], ['post', T('بعد صلاة')]];
        var typeIdx = function () { return Math.max(0, TYPES.map(function (x) { return x[0]; }).indexOf(o.t)); };
        return [
            {label: T('نوع التوقيت'), go: true, value: function () { return TYPES[typeIdx()][1]; }, act: function () {
                Menu.choice(T('نوع التوقيت'), TYPES.map(function (x) { return x[1]; }), typeIdx(), function (i) {
                    var t = TYPES[i][0];
                    if (t !== o.t) {                                  // keep a time that was already set for this type
                        if (t === 'fix') o.h = o.t === 'fix' ? o.h : (typeof o.hFix === 'number' ? o.hFix : 21 * 60);
                        else if (o.t === 'fix') { o.hFix = o.h; o.h = 30; }
                        o.t = t;
                    }
                    back();
                }, back);
            }},
            {label: T('الصلاة'), dis: o.t === 'fix', go: o.t !== 'fix', value: function () { return o.t === 'fix' ? '—' : D.PRAYERS[o.p]; }, act: function () {
                if (o.t === 'fix') return;
                Menu.choice(T('الصلاة'), D.PRAYERS, o.p, function (i) { o.p = i; back(); }, back);
            }},
            {label: function () { return o.t === 'fix' ? T('الساعة') : (o.t === 'pre' ? T('قبل الصلاة بـ') : T('بعد الصلاة بـ')); },
                value: function () { return o.t === 'fix' ? C.hm(o.h) : T('{0} د', o.h); },
                lr: function (d) { o.h = o.t === 'fix' ? (o.h + d * 5 + 1440) % 1440 : Math.max(0, Math.min(600, o.h + d * 5)); Menu.refresh(); },
                act: function () {
                    if (o.t === 'fix') Menu.time(T('وقت القراءة'), o.h, function (m) { o.h = m; back(); }, back);
                    else { Store.set('_tmp', o.h); Menu.number(T('دقائق'), '_tmp', 0, 600, 5, T(' د'), back, function (v) { o.h = v; }); }
                }}
        ];
    }

    function editItem(o, isNew) {
        var back = function () { editItem(o, isNew); };
        var ints = function (t, k, min, max, unit) {
            return {label: t, value: function () { return o[k] ? o[k] + (unit || '') : (k === 'a' ? T('البداية') : T('النهاية')); },
                lr: function (d) { o[k] = Math.max(min, Math.min(max, o[k] + d)); Menu.refresh(); },
                act: function () { Store.set('_tmp', o[k]); Menu.number(t, '_tmp', min, max, 1, unit, back, function (v) { o[k] = v; }); }};
        };
        var items = [
            sec(T('ماذا')),
            {label: T('السورة'), go: true, value: function () { return o.s + '. ' + D.SURAHS[o.s - 1]; }, act: function () {
                Menu.choice(T('السورة'), D.SURAHS.map(function (s, i) { return (i + 1) + '. ' + s; }), o.s - 1, function (i) { o.s = i + 1; o.a = 0; o.b = 0; back(); }, back);
            }},
            ints(T('من الآية'), 'a', 0, 286),
            ints(T('إلى الآية'), 'b', 0, 286),
            {label: T('القارئ'), go: true, value: function () { return o.r ? reciterName(o.r) : T('الافتراضي'); }, act: function () { pickReciter(o.r, function (k) { o.r = k; back(); }, back); }},
            volRow(T('صوت التلفاز أثناء القراءة'), function () { return +o.v || 0; }, function (v) { o.v = v; }, T('بدون تغيير'), back,
                T('رقم من عدّاد صوت التلفاز (منخفض ليلاً، أعلى نهاراً)، ويرجع كما كان بعد القراءة')),
            sec(T('متى'))
        ].concat(whenRows(o, back), [
            {label: T('الأيام'), go: true, value: function () { return daysLabel(o.d); }, act: function () {
                var di = D.DAY_NAMES.map(function (n, i) {
                    return {label: n, sw: function () { return !!(o.d & (1 << i)); }, act: function () { o.d ^= (1 << i); }};
                });
                di.push({label: T('كل يوم'), act: function () { o.d = 127; }});
                di.push({label: T('تم'), act: back});
                Menu.open(T('الأيام'), di, back);
            }},
            {label: T('مفعّلة'), sw: function () { return o.on !== false; }, act: function () { o.on = o.on === false; }},
            sec(''),
            {label: T('حفظ'), sub: function () { return T('سورة {0}  •  {1}  •  {2}{3}', D.SURAHS[o.s - 1], whenLabel(o), daysLabel(o.d), o.v > 0 ? T('  •  صوت {0}', o.v) : ''); },
                act: function () { delete o.hFix; saveItem(o); UI.bubble(T('تم حفظ القراءة: {0}', whenLabel(o)), 3000); showQuranSched(); }},
            {label: T('تجربة الآن'), act: function () { Menu.close(); Player.quran(o, true); }}
        ]);
        if (!isNew) items.push({label: T('حذف هذه القراءة'), danger: true, act: function () {
            Store.set('quran_items', (Store.get('quran_items') || []).filter(function (x) { return x.id !== o.id; }));
            scheduleAlarms();
            showQuranSched();
        }});
        items.push({label: T('رجوع بدون حفظ'), act: showQuranSched});
        Menu.open(isNew ? T('قراءة جديدة') : T('قراءة مجدولة'), items, showQuranSched, null, T('OK: تغيير   •   يمين/يسار: تعديل سريع   •   رجوع: بدون حفظ'));
    }

    /** The mosque page the times come from, and what was read from it. */
    function showMosque() {
        var back = showMosque;
        Menu.open(T('المسجد والأوقات'), [
            {label: T('رابط صفحة المسجد (Mawaqit)'), go: true, value: function () { return Store.get('url').replace(/^https:\/\/(www\.)?mawaqit\.net\//, ''); },
                act: function () { pickMosque(back); }},
            {label: T('تحديث أوقات الصلاة الآن'), sub: T('من صفحة المسجد'), act: function () { loadPage(); fetchPrayer(); UI.bubble(T('جاري التحديث…')); }},
            page(T('أوقات اليوم والتنبيهات'), st.source, showStatus),
            tog(T('حالة أوقات الصلاة بأعلى الشاشة (● أونلاين)'), 'times_badge', timesBadge)
        ], showSettings);
    }

    /** Where a card sits on the home screen. */
    function posRow(id, name, back) {
        return {label: T('موضع {0}', name), go: true, value: function () {
            var p = Store.get('pos_' + id);
            return (UI.POS.filter(function (x) { return x[0] === p; })[0] || [0, T('الافتراضي')])[1];
        }, act: function () {
            Menu.choice(T('موضع {0}', name), UI.POS.map(function (p) { return p[1]; }),
                UI.POS.map(function (p) { return p[0]; }).indexOf(Store.get('pos_' + id)), function (i) {
                    Store.set('pos_' + id, UI.POS[i][0]); UI.placeAll(); back();
                }, back);
        }};
    }

    function showDisplay() {
        var back = showDisplay;
        Menu.open(T('الشاشة والبطاقات'), [
            sec(T('الشاشة الرئيسية')),
            {label: T('الشاشة الرئيسية'), value: function () { return Store.get('bg_mode') === 'live' ? T('صفحة Mawaqit') : T('لوحة الأوقات'); },
                sub: function () { return Store.get('bg_mode') === 'live' ? T('قد يمنع الموقع عرضها داخل التطبيق') : T('لوحة متحركة مدمجة بأوقات المسجد'); },
                act: function () { Store.set('bg_mode', Store.get('bg_mode') === 'live' ? 'own' : 'live'); UI.placeAll(); loadPage(); }},
            num(T('إعادة تحميل صفحة Mawaqit كل'), 'reload_h', 1, 24, 1, T(' س'), back, null, T('عند اختيار «صفحة Mawaqit» فقط')),
            tog(T('تحديث الشاشة الرئيسية تلقائياً'), 'auto_refresh', null, T('بعد غياب نصف ساعة، ومرة كل يوم، وإذا تجمّدت الصورة. لا يحدث قرب الأذان أو القراءة')),
            {label: T('تحديث الشاشة الرئيسية الآن'), act: function () { Menu.close(); restartPage('by hand'); }},
            sec(T('خلفية الصور (على لوحة الأوقات)')),
            tog(T('صورة خلفية تتبدّل'), 'photo_on', function () { photoTick(Date.now(), true); }, T('بدل السماء المتحركة')),
            {label: T('مصدر الصور'), go: true, value: function () {
                return (PHOTO_SRC.filter(function (x) { return x[0] === Store.get('photo_src'); })[0] || PHOTO_SRC[0])[1];
            }, act: function () {
                Menu.choice(T('مصدر الصور'), PHOTO_SRC.map(function (x) { return x[1]; }),
                    PHOTO_SRC.map(function (x) { return x[0]; }).indexOf(Store.get('photo_src')), function (i) {
                        Store.set('photo_src', PHOTO_SRC[i][0]);
                        if (PHOTO_SRC[i][0] === 'links' && !Store.get('photo_links')) { editPhotoLinks(back); return; }
                        photoTick(Date.now(), true); back();
                    }, back);
            }},
            {label: T('روابط صوري'), sub: T('روابط https لصور، مفصولة بمسافة أو فاصلة'), go: true,
                value: function () { var n = String(Store.get('photo_links') || '').split(/[\s,;]+/).filter(function (x) { return /^https?:/.test(x); }).length; return n ? T('{0} رابط', n) : T('لا شيء'); },
                act: function () { editPhotoLinks(back); }},
            num(T('تتبدّل الصورة كل'), 'photo_min', 5, 720, 5, T(' د'), back),
            num(T('تعتيم الصورة'), 'photo_dim', 0, 85, 5, '%', back, function () { UI.photoState(Store.get('photo_on') && Store.get('bg_mode') !== 'live'); },
                T('حتى تبقى الأوقات واضحة')),
            {label: T('صورة جديدة الآن'), act: function () { if (Store.get('photo_on')) { photoTick(Date.now(), true); UI.bubble(T('جاري تحميل صورة…'), 3000); } else UI.bubble(T('فعّل «صورة خلفية تتبدّل» أولاً'), 3000); }},
            sec(T('البطاقات')),
            tog(T('الشروق والجمعة بجانب الساعة'), 'b_side', null, T('الشروق يمين الساعة، والجمعة يسارها')),
            tog(T('الساعة والتاريخ'), 'clock_on', UI.clock),
            tog(T('اسم الجهاز بأعلى الشاشة'), 'dev_name', UI.devName),
            posRow('clock', T('الساعة'), back),
            tog(T('بطاقة القمر'), 'moon_on', function () { UI.moon(true); }),
            posRow('moon', T('القمر'), back),
            num(T('حجم القمر'), 'moon_size', 40, 250, 10, '%', back, function () { UI.moon(true); }),
            num(T('توهّج القمر'), 'moon_glow', 0, 100, 5, '%', back, function () { UI.moon(true); }),
            sec(T('عام')),
            num(T('حجم البطاقات'), 'ui_size', 60, 160, 5, '%', back, UI.placeAll),
            tog(T('صوت خفيف عند ضغط أزرار الريموت'), 'sounds_click')
        ], showSettings);
    }

    function editPhotoLinks(back) {
        Menu.text(T('روابط الصور'), Store.get('photo_links') || 'https://', function (v) {
            Store.set('photo_links', v === 'https://' ? '' : v);
            if (Store.get('photo_src') === 'links') photoTick(Date.now(), true);
            back();
        }, back, T('مثال: https://example.com/1.jpg https://example.com/2.jpg'));
    }

    var THEMES = I18N.table([['auto', 'تلقائي حسب وقت الصلاة'], ['fajr', 'الفجر'], ['dhuhr', 'الظهر'], ['maghrib', 'المغرب'], ['night', 'الليل'], ['off', 'كلاسيكي (ذهبي)']], 'theme');
    function themeName(k) { return (THEMES.filter(function (x) { return x[0] === k; })[0] || THEMES[0])[1]; }

    /** Look of the prayer board: colour theme, countdown ring, fonts, transitions. */
    function showLook() {
        var back = showLook;
        var pickFont = function (title, key, fonts) {
            var ks = Object.keys(fonts);
            return {label: title, go: true, value: function () { return fonts[Store.get(key)] || fonts.tajawal; }, act: function () {
                Menu.choice(title, ks.map(function (k) { return fonts[k]; }), ks.indexOf(Store.get(key)), function (i) {
                    Store.set(key, ks[i]); UI.look(); back();
                }, back);
            }};
        };
        Menu.open(T('المظهر والخطوط'), [
            sec(langLabel()),
            {label: langLabel(), go: true, sub: T('لغة القوائم والأوقات. القرآن والأذكار تبقى بالعربية'), value: langName, act: function () { pickLang(showLook); }},
            sec(T('الألوان')),
            {label: T('ألوان اللوحة'), go: true, value: function () { return themeName(Store.get('theme_mode')); },
                sub: T('تلقائي: فجر وردي، ظهر مشمس، مغرب برتقالي، ليل فضي'), act: function () {
                    Menu.choice(T('ألوان اللوحة'), THEMES.map(function (x) { return x[1]; }),
                        THEMES.map(function (x) { return x[0]; }).indexOf(Store.get('theme_mode')), function (i) {
                            Store.set('theme_mode', THEMES[i][0]); if (UI.b) UI.board(st.pd); back();
                        }, back);
                }},
            sec(T('الصلاة القادمة')),
            tog(T('حلقة العدّ التنازلي'), 'ring_on', function () { if (UI.b) UI.board(st.pd); }, T('دائرة تتناقص حتى الأذان بدل الشريط')),
            sec(T('الخطوط')),
            pickFont(T('خط الأسماء والنصوص'), 'font_names', UI.FONTS_N),
            pickFont(T('خط الأرقام والساعة'), 'font_digits', UI.FONTS_D),
            sec(T('الحركة')),
            tog(T('انتقالات ناعمة بين الشاشات'), 'anim_on', UI.look, T('ظهور واختفاء تدريجي للقوائم والأذان والقرآن')),
            sec(T('قائمة الإعدادات')),
            tog(T('قائمة طولية على اليمين'), 'menu_side', function () { Menu.side(); }, T('الشاشة الرئيسية تصغر لليسار فلا تغطي القائمة أوقات الصلاة')),
            sec(T('شريط التطبيقات (سهم من الشاشة الرئيسية)')),
            tog(T('شريط التطبيقات طولي على اليمين'), 'strip_side', null, T('بدل الصف السفلي الذي يغطي أوقات الصلاة؛ الشاشة الرئيسية تصغر قليلاً لليسار'))
        ], showSettings);
    }

    /** Ramadan: Imsak and Iftar on the board, countdown to Iftar / Imsak. */
    function showRamadan() {
        var back = showRamadan;
        var MODES = [['auto', T('تلقائي في رمضان')], ['on', T('ظاهر دائماً (معاينة)')], ['off', T('متوقف')]];
        Menu.open(T('وضع رمضان'), [
            {label: T('وضع رمضان'), go: true, value: function () {
                return (MODES.filter(function (x) { return x[0] === Store.get('ram_mode'); })[0] || MODES[0])[1];
            }, sub: T('يبدأ من مغرب آخر يوم في شعبان وينتهي بمغرب آخر يوم في رمضان'), act: function () {
                Menu.choice(T('وضع رمضان'), MODES.map(function (x) { return x[1]; }), MODES.map(function (x) { return x[0]; }).indexOf(Store.get('ram_mode')),
                    function (i) { Store.set('ram_mode', MODES[i][0]); if (UI.b) UI.board(st.pd); back(); }, back);
            }},
            num(T('الإمساك قبل الفجر بـ'), 'ram_imsak', 0, 30, 1, T(' د'), back, function () { if (UI.b) UI.board(st.pd); },
                st.pd && st.pd.imsakMin ? T('المسجد يحدّده بـ {0} د (يُستخدم بدل هذا)', st.pd.imsakMin) : T('المسجد لا يحدّده، فيُستخدم هذا الرقم')),
            {info: true, label: function () {
                var r = st.pd && st.pd.times ? MHCore.ramadanTimes(st.pd.times, App.imsakMin()) : null;
                return r ? T('اليوم:  الإمساك {0}   •   الإفطار {1}\nعلى اللوحة: الإمساك فوق بطاقة الفجر، الإفطار فوق بطاقة المغرب، والعدّ للإفطار أو للإمساك في الشريط.', MHCore.hm(r.imsak), MHCore.hm(r.iftar)) : T('بانتظار أوقات الصلاة');
            }}
        ], showSettings);
    }

    function showCountdown() {
        var back = showCountdown;
        var items = [
            sec(T('العدّادات')),
            tog(T('بطاقة العدّادات'), 'cd_on', null, T('الباقي على رمضان والعيد والمناسبات')),
            posRow('cd', T('العدّادات'), back),
            tog(T('رمضان'), 'cd_ramadan'), tog(T('عيد الفطر'), 'cd_fitr'), tog(T('عيد الأضحى'), 'cd_adha'),
            tog(T('باقي للفجر'), 'cd_fajr'), tog(T('باقي للمغرب'), 'cd_maghrib'),
            tog(T('الفجر والمغرب في رمضان فقط'), 'cd_pray_ramadan'),
            sec(T('المناسبات الهجرية')),
            tog(T('صفوف المناسبات الهجرية'), 'occ_rows'),
            num(T('تظهر المناسبة قبلها بـ'), 'occ_win', 1, 60, 1, T(' يوم'), back)
        ];
        D.OCC.forEach(function (o) { items.push(tog(o[5], 'occ_' + o[0])); });
        items.push(tog(T('الأيام البيض'), 'occ_white'));
        items.push(sec(T('التذكير')));
        items.push(tog(T('تذكير مساء اليوم السابق'), 'occ_rem', null, T('بعد المغرب')));
        items.push(tog(T('تذكير صيام الاثنين والخميس'), 'occ_monthu'));
        items.push(sec(T('التاريخ والمناسبات الخاصة')));
        items.push({label: T('تصحيح التاريخ الهجري'), go: true, value: function () {
            return Store.get('hijri_auto') && st.pd && st.pd.hijriAdj !== null ? T('من المسجد ({0})', st.pd.hijriAdj) : String(Store.get('hijri_adj'));
        }, act: function () {
            Menu.choice(T('تصحيح التاريخ الهجري'), [T('من إعدادات المسجد (تلقائي)'), '-2', '-1', '0', '+1', '+2'],
                Store.get('hijri_auto') ? 0 : Store.get('hijri_adj') + 3, function (i) {
                    Store.set('hijri_auto', i === 0);
                    if (i > 0) Store.set('hijri_adj', i - 3);
                    back();
                }, back);
        }});
        items.push({label: T('+ إضافة عدّاد لمناسبة خاصة'), act: function () {
            Menu.text(T('اسم المناسبة'), '', function (t) {
                if (!t) { back(); return; }
                Menu.text(T('التاريخ والوقت (YYYY-MM-DD HH:MM)'), new Date(Date.now() + 7 * C.DAY).toISOString().slice(0, 10) + ' 00:00', function (v) {
                    var m = /^(\d{4})-(\d{1,2})-(\d{1,2})(?:\s+(\d{1,2}):(\d{2}))?/.exec(v);
                    if (m) {
                        var ev = Store.get('cd_events').slice();
                        ev.push({id: Date.now(), t: t, ts: new Date(+m[1], +m[2] - 1, +m[3], +(m[4] || 0), +(m[5] || 0)).getTime(), on: true});
                        Store.set('cd_events', ev);
                    } else UI.bubble(T('صيغة التاريخ غير صحيحة'));
                    back();
                }, back);
            }, back);
        }});
        (Store.get('cd_events') || []).forEach(function (e) {
            items.push({label: T('حذف: {0}', e.t), danger: true, value: new Date(e.ts).toLocaleDateString(), act: function () {
                Store.set('cd_events', Store.get('cd_events').filter(function (x) { return x.id !== e.id; }));
                back();
            }});
        });
        Menu.open(T('العدّادات والمناسبات'), items, showSettings);
    }

    function showSaver() {
        var back = showSaver;
        Menu.open(T('حماية الشاشة والتعتيم الليلي'), [
            sec(T('إذا لم يُضغط أي زر في الريموت (0 = معطّل)')),
            num(T('إخفاء البطاقات بعد'), 'st_0', 0, 120, 1, T(' د'), back),
            num(T('تعتيم الشاشة بعد'), 'st_1', 0, 120, 1, T(' د'), back),
            num(T('شاشة سوداء بعد'), 'st_2', 0, 240, 1, T(' د'), back, null, T('الأذان يعمل خلفها، ولا تعتيم من 5 د قبل الأذان إلى 20 د بعده')),
            tog(T('تحريك المحتوى قليلاً كل دقيقة'), 'shift_on', null, T('يحمي الشاشة من بقاء أثر الصورة الثابتة')),
            sec(T('التعتيم الليلي')),
            tog(T('تعتيم الشاشة ليلاً'), 'nd_on', null, T('من بعد العشاء إلى قبل الفجر')),
            num(T('مقدار التعتيم'), 'nd_level', 10, 90, 5, '%', back),
            num(T('يبدأ بعد أذان العشاء بـ'), 'nd_after', 0, 360, 10, T(' د'), back),
            num(T('ينتهي قبل أذان الفجر بـ'), 'nd_before', 0, 240, 10, T(' د'), back),
            num(T('ضغطة زر تلغي التعتيم لمدّة'), 'nd_lift', 1, 60, 1, T(' د'), back)
        ], showSettings);
    }

    function showWeather() {
        var back = showWeather;
        Menu.open(T('الطقس والموقع'), [
            tog(T('بطاقة الطقس'), 'w_on', function () { UI.weather(st.weather); }),
            posRow('weather', T('الطقس'), back),
            tog(T('وقت آخر تحديث على البطاقة'), 'w_age', function () { UI.weather(st.weather); }),
            {label: T('الموقع'), go: true, value: function () {
                return Store.get('w_lat') !== null ? Store.get('w_city') || (Store.get('w_lat') + ', ' + Store.get('w_lon')) : T('تلقائي ({0})', location().city || T('المسجد'));
            }, act: function () {
                Menu.text(T('اسم المدينة'), Store.get('w_city') || '', function (name) {
                    if (!name) { back(); return; }
                    json('https://geocoding-api.open-meteo.com/v1/search?count=8&language=' + I18N.lang() + '&name=' + encodeURIComponent(name), function (o) {
                        var r = (o && o.results) || [];
                        if (!r.length) { UI.bubble(T('لم يتم العثور على المدينة')); back(); return; }
                        Menu.choice(T('اختر المدينة'), r.map(function (x) { return T('{0}، {1} {2}', x.name, x.admin1 || '', x.country || ''); }), -1, function (i) {
                            Store.set('w_city', r[i].name); Store.set('w_lat', r[i].latitude); Store.set('w_lon', r[i].longitude);
                            fetchWeather(); back();
                        }, back);
                    }, function () { UI.bubble(T('تعذّر البحث — تحقق من الإنترنت')); back(); });
                }, back);
            }},
            {label: T('الموقع تلقائياً (من المسجد / الإنترنت)'), act: function () {
                Store.set('w_lat', null); Store.set('w_lon', null); Store.set('w_city', ''); fetchWeather(); back();
            }},
            {label: T('تحديث الطقس الآن'), act: function () { fetchWeather(); UI.bubble(T('جاري تحديث الطقس…')); }},
            {label: T('بيانات الطقس: Open-Meteo (CC BY 4.0)'), info: true}
        ], showSettings);
    }

    function showApps() {
        hideStrip();
        Menu.open(T('التطبيقات'), [{label: T('جاري قراءة التطبيقات المثبّتة…'), info: true}, {label: T('رجوع'), act: Menu.close}], Menu.close);
        TV.apps(function (list) {
            if (!Menu.isOpen()) return;
            var known = !list.length;
            if (known) list = TV.knownApps();
            var favs = Store.get('fav_apps') || [];
            var isFav = function (id) { return favs.some(function (f) { return f.id === id; }); };
            var items = (known ? list : list.sort(function (a, b) { return a.name.localeCompare(b.name); })).map(function (a) {
                return {label: a.name, value: function () { return isFav(a.id) ? '★' : '☆'; }, act: function () {
                    favs = Store.get('fav_apps') || [];
                    if (isFav(a.id)) favs = favs.filter(function (f) { return f.id !== a.id; }); else favs = favs.concat([a]);
                    Store.set('fav_apps', favs);
                }};
            });
            if (known) items.unshift({label: T('هذا التلفاز لا يعرض قائمة تطبيقاته للتطبيقات الأخرى، فهذه أشهر التطبيقات. اختر المثبّت منها.'), info: true});
            items.push({label: T('تم'), act: function () { Menu.close(); showStrip(); }});
            Menu.open(T('التطبيقات المفضلة (★ تظهر في الشريط السفلي)'), items, Menu.close);
        });
    }

    function showStatus() {
        hideStrip();
        var pd = st.pd, txt = '';
        if (pd) {
            txt += T('المصدر: {0}{1}\n\n', st.source, pd.name ? T('\nالمسجد: {0}', pd.name) : '');
            D.PRAYERS.forEach(function (p, k) {
                txt += p + ':  ' + C.hm(pd.times[k]) + (pd.iqama[k] >= 0 ? T('   •  الإقامة {0}', C.hm(pd.iqama[k])) : '') + '\n';
            });
            if (pd.shuruq >= 0) txt += T('الشروق:  {0}\n', C.hm(pd.shuruq));
            if (pd.jumua >= 0) txt += T('الجمعة:  {0}\n', C.hm(pd.jumua));
            var tomorrowDate = new Date();
            tomorrowDate.setDate(tomorrowDate.getDate() + 1);
            var tomorrowPd = App.prayerForDate ? App.prayerForDate(tomorrowDate) : null;
            var u = C.upcoming(pd.times, 31, Date.now(), tomorrowPd && tomorrowPd.times);
            if (u) txt += T('\nالقادمة: {0} بعد {1}', UI.prayerName(u.idx, u.at), C.remaining(u.at, false));
        } else txt = T('أوقات الصلاة غير معروفة بعد. تحقق من الإنترنت ومن رابط صفحة المسجد.');
        txt += T('\n\nالأذان: {0}  •  الإقامة: {1}', Store.get('adhan_on') ? T('مفعّل') : T('متوقف'), Store.get('iq_on') ? T('مفعّلة') : T('متوقفة'));
        txt += T('\nفتح تلقائي وقت الأذان: {0}', Store.get('adhan_autoopen') ? (TV.tizen ? T('مفعّل (منبّه Tizen)') : T('على التلفزيون فقط')) : T('متوقف'));
        if (Store.cacheGet('ready')) txt += T('\nالتجهيز المسبق للأذان: {0}', Store.cacheGet('ready'));
        if (Store.cacheGet('adhanAt')) txt += T('\nآخر أذان: {0}', Store.cacheGet('adhanAt'));
        Menu.info(T('أوقات اليوم والتنبيهات'), txt, Menu.close);
    }

    function showBackup() {
        var back = showBackup;
        var b = Store.cacheGet('backup');
        Menu.open(T('نسخ احتياطي واستعادة'), [
            {label: T('نسخ احتياطي الآن'), value: b ? T('آخر نسخة {0}', new Date(b.at).toLocaleString()) : '', act: function () {
                Store.cachePut('backup', {at: Date.now(), s: Store.snapshot()});
                UI.bubble(T('تم حفظ نسخة احتياطية على التلفزيون')); back();
            }},
            {label: T('استعادة آخر نسخة'), dis: !b, act: function () {
                if (!b) return;
                var mosque = Store.get('url');
                Store.apply(b.s);
                if (!Store.get('url') && mosque) Store.set('url', mosque);
                UI.placeAll(); loadPage(); fetchPrayer(); scheduleAlarms(); UI.bubble(T('تمت الاستعادة')); back();
            }},
            {label: T('إعادة كل الإعدادات للوضع الافتراضي'), danger: true, act: function () {
                Menu.open(T('تأكيد'), [{label: T('نعم، أعد الضبط'), act: function () {
                    var mosque = Store.get('url'), lang = Store.get('lang');
                    Store.reset();
                    Store.set('url', mosque);                  // the mosque stays, like on Android
                    Store.set('lang', lang);                   // and so does the language
                    UI.placeAll(); loadPage(); fetchPrayer(); scheduleAlarms(); Menu.close(); UI.bubble(T('تمت إعادة الضبط'));
                }}, {label: T('إلغاء'), act: back}], back, 1);
            }},
            {label: T('نسخة تلقائية تُحفظ كل يوم.'), info: true}
        ], showSettings);
    }

    // ---------------------------------------------------------------- phone remote and settings sync (sync.js)
    function showSync() {
        var back = showSync;
        var c = Sync.cfg();
        var items = [
            {label: T('الحالة'), value: function () { return Sync.configured() ? Sync.status() : (c.repo ? T('متوقفة') : T('غير مربوط')); }},
            {label: T('ربط بالجوال (رمز QR)'), sub: T('امسح الرمز بكاميرا الجوال، وصفحة التحكم ترسل المستودع والمفتاح مشفّرين للتلفاز'), go: true, act: showPair}
        ];
        if (c.repo) {
            items.push(
                {label: T('المزامنة والأوامر'), sub: T('المستودع {0}', c.repo), sw: function () { return Sync.cfg().on; }, act: function () {
                    Sync.set('on', !Sync.cfg().on); Sync.start(); Menu.refresh();
                }},
                {label: T('هذا التلفاز يستقبل فقط'), sub: T('يأخذ الإعدادات المشتركة ولا يرسل تغييراته'), sw: function () { return Sync.cfg().recv; }, act: function () {
                    Sync.set('recv', !Sync.cfg().recv); Menu.refresh();
                }},
                {label: T('مزامنة الآن'), act: function () {
                    UI.bubble(T('جاري المزامنة…'), 0);
                    Sync.now(function () { UI.bubble(Sync.status(), 4000); Menu.refresh(); });
                }},
                {label: T('اسم هذا التلفاز'), sub: T('يظهر في صفحة التحكم، ويمكن توجيه الأوامر له باسمه'), value: Sync.deviceName(), go: true, act: function () {
                    Menu.text(T('اسم هذا التلفاز'), Sync.deviceName(), function (v) { Sync.set('name', v); back(); }, back);
                }},
                {label: T('فصل التلفاز وحذف المفتاح منه'), danger: true, act: function () {
                    Menu.open(T('تأكيد'), [{label: T('نعم، افصل'), act: function () { Sync.forget(); UI.bubble(T('تم الفصل وحذف المفتاح من التلفاز')); back(); }},
                        {label: T('إلغاء'), act: back}], back, 1);
                }}
            );
        }
        items.push({label: T('صفحة التحكم: {0} — منها: تجربة أذان، تشغيل سورة، إيقاف، رسالة على الشاشة، وتغيير أي إعداد. الأمر يصل خلال دقيقة تقريباً. إعدادات هذا التلفاز (الأحجام، المواقع، الصوت، زر الرجوع) لا تُزامن.', Sync.PANEL.replace('https://', '')), info: true});
        Menu.open(T('التحكم من الجوال والمزامنة'), items, showSettings);
    }

    function showPair() {
        var box = $('qr'), done = false;
        var close = function () { Sync.pairStop(); UI.show(box, false); showSync(); };
        var p = Sync.pairStart(function (r) {
            done = true;
            UI.show(box, false);
            UI.bubble(T('✓ تم الربط مع {0} — المزامنة تعمل الآن', r.repo), 6000);
            showSync();
        }, function () { UI.show(box, false); UI.bubble(T('انتهت صلاحية الرمز — افتح الربط من جديد'), 6000); showSync(); });
        $('qrCode').innerHTML = '';
        $('qrCode').appendChild(qrCanvas(p.url, 520));
        UI.show(box, true);
        Menu.open(T('ربط بالجوال'), [
            {label: T('1. امسح الرمز بكاميرا الجوال.'), info: true},
            {label: T('2. في الصفحة: اكتب المستودع الخاص (مثل Moh-F/mawaqit-sync) ومفتاح GitHub، إن لم يكونا محفوظين على الجوال.'), info: true},
            {label: T('3. اضغط «ربط التلفاز». يتصل التلفاز خلال ثوانٍ.'), info: true},
            {label: T('الرمز صالح 15 دقيقة. المفتاح يُشفَّر على الجوال ولا يقرؤه إلا هذا التلفاز.'), info: true},
            {label: T('إلغاء'), act: close}
        ], close, 4);
        var watch = setInterval(function () {                           // menu closed some other way: stop waiting
            if (done || !Sync.pairing()) { clearInterval(watch); return; }
            if (!Menu.isOpen()) { clearInterval(watch); Sync.pairStop(); UI.show(box, false); }
        }, 1000);
    }

    /** Choosing the mosque: its link comes from the phone (QR code), or is typed with the remote. Opens by itself until one is chosen. */
    function pickMosque(back) {
        var box = $('qr'), title = T('اختر مسجدك');
        var leave = function () { Sync.pairStop(); UI.show(box, false); };
        var close = function () { leave(); if (back) back(); else Menu.close(); };
        var p = Sync.mosqueStart(function (u) { leave(); Menu.close(); useMosque(u); },
            function () { UI.show(box, false); if (Menu.isOpen()) close(); });
        $('qrCode').innerHTML = '';
        $('qrCode').appendChild(qrCanvas(p.url, 520));
        UI.show(box, true);
        Menu.open(title, [
            {label: T('أوقات الصلاة والأذان تأتي من صفحة مسجدك على mawaqit.net فقط.'), info: true},
            {label: T('1. امسح الرمز بكاميرا الجوال.'), info: true},
            {label: T('2. ابحث باسم مدينتك أو مسجدك، وافتح صفحته وانسخ رابطها.'), info: true},
            {label: T('3. الصق الرابط واضغط «إرسال إلى التلفاز».'), info: true},
            {label: T('كتابة الرابط بالريموت'), go: true, act: function () {
                leave();
                Menu.text(T('رابط صفحة المسجد'), Store.get('url'), function (v) {
                    var u = C.mosqueUrl(v);
                    if (!u) { UI.bubble(T('هذا ليس رابط صفحة مسجد على mawaqit.net'), 5000); return; }
                    if (back) back(); else Menu.close();
                    useMosque(u);
                }, function () { pickMosque(back); }, T('مثال: https://mawaqit.net/ar/اسم-المسجد'));
            }},
            {label: Store.get('url') ? T('إلغاء') : T('لاحقاً'), act: close}
        ], close, 4);
        var mine = Menu.token(), was = Store.get('url');
        var watch = setInterval(function () {               // the menu went another way, or the mosque arrived through the sync
            if (Sync.pairUrl() !== p.url) { clearInterval(watch); return; }
            if (Menu.token() !== mine) { clearInterval(watch); leave(); }
            else if (Store.get('url') !== was) { clearInterval(watch); close(); }
        }, 500);
    }

    function useMosque(u) {
        if (u !== Store.get('url')) { Store.set('url', u); Store.cachePut('conf', null); }
        loadPage();
        UI.bubble(T('جاري قراءة أوقات مسجدك…'), 0);
        fetchPrayer(function () {
            if (u !== Store.get('url')) return;
            UI.bubble(st.pd ? '✓ ' + (st.pd.name || T('تم اختيار المسجد')) : T('تعذّرت قراءة أوقات هذه الصفحة. تأكد من الرابط ومن الإنترنت.'), 7000);
            fetchWeather();
        });
    }

    /** First start: the question comes by itself, but never over the adhan, a menu or a hidden app. */
    function askMosque() {
        if (!Store.get('url') && !document.hidden && !Menu.isOpen() && !Player.busy()) { applyStage(0); pickMosque(); }
    }

    function qrCanvas(text, px) {
        var q = root.qrcode(0, 'M');
        q.addData(text);
        q.make();
        var n = q.getModuleCount(), quiet = 3, cell = Math.max(2, Math.floor(px / (n + quiet * 2)));
        var size = cell * (n + quiet * 2);
        var cv = document.createElement('canvas');
        cv.width = size; cv.height = size;
        var x = cv.getContext('2d');
        x.fillStyle = '#ffffff'; x.fillRect(0, 0, size, size);
        x.fillStyle = '#000000';
        for (var r = 0; r < n; r++) for (var c = 0; c < n; c++) if (q.isDark(r, c)) x.fillRect((c + quiet) * cell, (r + quiet) * cell, cell, cell);
        return cv;
    }

    /** Settings that arrived from another device or the web panel. */
    function afterSync(ch, from) {
        UI.placeAll();
        scheduleAlarms();
        if (ch.hasOwnProperty('url')) { loadPage(); fetchPrayer(); }
        for (var k in ch) if (ch.hasOwnProperty(k) && /^w_/.test(k)) { fetchWeather(); break; }
        if (Menu.isOpen()) Menu.refresh();
        UI.bubble(T('⟳ وصلت إعدادات جديدة من «{0}»', from), 5000);
    }

    /** A command from the web panel (same set as the Android app). */
    function runCommand(c) {
        var arg = String(c.arg === undefined || c.arg === null ? '' : c.arg).trim();
        var front = function () { if (document.hidden && TV.tizen) TV.launch(TV.appId()); App.wake(); };
        switch (c.t) {
            case 'adhan_test': {
                var i = /^[0-4]$/.test(arg) ? +arg : 1;
                front(); Player.testAdhan(i); break;
            }
            case 'quran_play': {
                var s = parseInt(arg, 10);
                if (s >= 1 && s <= 114) { front(); Player.quran({s: s}, true); }
                break;
            }
            case 'stop': Player.stop(false); App.afterEvent(false); break;
            case 'reload': loadPage(); fetchPrayer(); fetchWeather(); break;
            case 'wake': front(); break;
            case 'msg': if (arg) { front(); UI.bubble('📩 ' + arg, 20000); } break;
            case 'set': {
                var k = Sync._.localKey(String(c.k || ''));
                if (!Store.DEFAULTS.hasOwnProperty(k) || Sync._.shared(Store.DEFAULTS).indexOf(k) < 0) break;
                var v = Sync._.fromRemote(k, c.v, Store.DEFAULTS[k]);
                if (v === undefined) { Log.info('SYNC', 'set ' + k + ': value not usable here'); break; }
                var o = {}; o[k] = v;
                Store.set(k, v);
                afterSync(o, T('صفحة التحكم'));
                break;
            }
            default:
        }
    }

    function showUpdate() {
        Menu.open(T('تحديث التطبيق'), [
            {label: T('تحديث الآن'), sub: Ota.status, act: function () { Menu.close(); Ota.now(UI.bubble); }},
            tog(T('تحديث تلقائي صامت'), 'ota_auto', null, T('يُنزَّل فور توفره (فحص كل نصف ساعة)، ويبدأ حين لا يستخدم أحد التطبيق ولا يقترب أذان أو قراءة')),
            {label: T('الإعدادات والأوقات المحفوظة تبقى كما هي. إذا لم تعمل نسخة جديدة يرجع التطبيق وحده للنسخة المثبّتة.'), info: true}
        ], showSettings);
    }

    /** A notice from the dashboard: only on a free screen, never near an adhan; it closes by itself. */
    function statsNotice(x, shown) {
        var t = st.pd && st.pd.times, now = new Date(), m = now.getHours() * 60 + now.getMinutes();
        var near = t && t.some(function (p) { return m > p - 10 && m < p + 25; });
        if (near || document.hidden || Player.busy() || Menu.isOpen()) { setTimeout(function () { statsNotice(x, shown); }, 5 * 60000); return; }
        Menu.info(x.title, x.text);
        shown();
        var mine = Menu.token();
        setTimeout(function () { if (Menu.token() === mine) Menu.close(); }, 120000);
    }

    function showAbout() {
        Menu.info(T('حول Mawaqit Home'), T('Mawaqit Home لتلفزيونات سامسونغ (Tizen)  •  الإصدار {0}\n\nالجهاز: {1}\n\nالخصوصية: لا تحليلات ولا تتبّع. الإعدادات والسجل على التلفزيون فقط، إلا إذا ربطته بمستودع المزامنة الخاص بك.\n\nالأوقات: صفحة Mawaqit الخاصة بمسجدك فقط (المحتوى لأصحابه)، بدون أي مصدر بديل. الطقس: Open-Meteo (CC BY 4.0). نص القرآن: api.alquran.cloud، وترجمة المعاني: QuranEnc.com، والتلاوات: everyayah.com. الأذكار: Islamic Pro - Azkar API (MIT). الخطوط: Tajawal و Amiri (SIL OFL 1.1).\n\n© 2026 Moh-F. جميع الحقوق محفوظة.', VERSION, TV.model()), showSettings);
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

    var qtr = QTr.create(json, Store, function (s) { return D.AYAHS[s - 1]; }, Log, Date.now);
    /** The chosen translation of a surah (js/translation.js), or null. */
    function quranTr(s, ok) {
        if (Store.get('q_tr')) qtr.sura({k: Store.get('q_tr'), l: Store.get('q_tr_lang'), t: Store.get('q_tr_name')}, s, ok); else ok(null);
    }

    var azSets = null;
    function azkarSet(k, ok) {
        var pick = function () { ok((azSets || []).filter(function (s) { return s.k === k; })[0] || null); };
        if (azSets) { pick(); return; }
        json('data/azkar.json', function (a) { azSets = a; pick(); }, function (e) { Log.err('AZKAR', e); ok(null); });
    }

    // ---------------------------------------------------------------- network: recover after standby / a drop
    var netDown = false, lastNetCheck = 0;
    function netBack() {
        netDown = false;
        loadPage(); fetchPrayer(); fetchWeather();
        lastWeather = lastPrayerFetch = Date.now();
    }
    /** The 'online' event is not always delivered after the TV wakes up: check every 10 s while the network was down. */
    function netWatch(now) {
        if (!netDown || now - lastNetCheck < 10000 || Player.busy()) return;
        lastNetCheck = now;
        if (navigator.onLine) { Log.info('NET', 'back online -> refreshing'); netBack(); }
    }

    // ---------------------------------------------------------------- main loop
    var lastMoon = 0, lastWeather = Date.now(), lastPrayerFetch = Date.now(), lastShift = 0, lastBackup = '', lastBadge = 0;

    var stepErr = {};
    /** One round step: a fault in it must not stop the others (the adhan, the notice, the black screen ...). */
    function step(name, fn) {
        try { fn(); return true; } catch (e) {
            var now = Date.now();
            if (!(now - stepErr[name] < 3600000)) { stepErr[name] = now; Log.err('LOOP ' + name, e); }
            return false;
        }
    }

    function tick() {
        var now = Date.now(), d = new Date(now), busy = Player.busy() && !Player.quietPrep(), ok = true;
        [
            ['adhan', function () { checkAdhan(now); }],
            ['clock', UI.clock],
            ['board', function () { if (Store.get('bg_mode') !== 'live') UI.board(st.pd); }],
            ['photo', function () { photoTick(now); }],
            ['countdown', function () { UI.countdown(st.pd && st.pd.times); }],
            ['pre', function () { UI.pre(st.pd && st.pd.times, busy); }],
            ['moon', function () { if (now - lastMoon > 600000) { lastMoon = now; UI.moon(); } }],
            ['alarmTest', function () { checkAlarmTest(now); }],
            ['items', function () { checkItems(now); }],
            ['notice', function () { quranNotice(now); }],
            ['banner', function () { prayerBanner(now); }],
            ['azkar', function () { checkAfterAzkar(now); }],
            ['occasions', function () { occRemind(now); }],
            ['saver', function () { saverTick(now); }],
            ['shift', function () { if (now - lastShift > 60000) { lastShift = now; pixelShift(); } }],
            ['day', function () {
                if (d.getDate() === st.day) return;                     // new day: re-read times, back up settings
                var first = st.day === -1, key = d.toDateString();
                st.day = d.getDate();
                if (!first) { if (!parseToday()) fetchPrayer(); UI.moon(true); }
                if (lastBackup !== key) { lastBackup = key; Store.cachePut('autobackup', {at: now, s: Store.snapshot()}); }
            }],
            ['net', function () { netWatch(now); }],
            ['weather', function () { if (now - lastWeather > 600000) { lastWeather = now; fetchWeather(); } }],
            // hourly; every 2 min while there are no mosque times at all
            ['times', function () { if (now - lastPrayerFetch > (st.pd ? 3600000 : 120000)) { lastPrayerFetch = now; fetchPrayer(); } }],
            ['badge', function () { if (now - lastBadge > 30000) { lastBadge = now; timesBadge(); } }],
            ['page', function () { if (Store.get('bg_mode') === 'live' && now - st.pageLoadedAt > Store.get('reload_h') * 3600000 && !Player.busy()) loadPage(); }],
            ['screen', function () { screenWatch(now); }]
        ].forEach(function (x) { if (!step(x[0], x[1])) ok = false; });
        // a downloaded version proves itself with a round without a fault; one that already did still gets its updates
        if (ok || (root.MH_BOOT && root.MH_BOOT.ok)) Ota.tick(now);
    }

    // ---------------------------------------------------------------- app control (alarm launches)
    function handleLaunch() {
        var ld = TV.launchData();
        if (!ld.mh) return;
        if (ld.mh === 'resume') { Log.info('ALARM', 'launched to go on with the reading'); return; }     // resumeReading does it
        st.alarmAt = Date.now();
        Log.info('ALARM', 'launched for ' + ld.mh + ' ' + ld.arg);
        lightNow();
        // the regular loop starts the adhan / item at its exact minute; nothing else to do here
    }

    var App = {
        version: VERSION,
        prayerData: function () { return st.pd; },
        prayerForDate: function (date) { return st.conf ? C.parseConf(st.conf, date) : null; },
        hijriAdj: function () {
            if (Store.get('hijri_auto') && st.pd && st.pd.hijriAdj !== null) return st.pd.hijriAdj;
            return Store.get('hijri_adj');
        },
        /** Ramadan mode is showing now (setting + Hijri date + Maghrib boundary). */
        ramadan: function () { return MHCore.ramadanNow(Store.get('ram_mode'), st.pd && st.pd.times, App.hijriAdj()); },
        imsakMin: function () { return st.pd && st.pd.imsakMin ? st.pd.imsakMin : Store.get('ram_imsak'); },
        quranText: quranText,
        quranTr: quranTr,
        khatmaAt: khatmaAt,
        _items: allItems,
        restartPage: restartPage,
        afterAzkar: afterAzkar,
        azkarSet: azkarSet,
        onMenu: function (open) { if (open) { hideStrip(); applyStage(0); } },
        click: function () {
            if (!Store.get('sounds_click')) return;
            try { var a = $('aFx'); a.src = 'data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQAAAAA='; a.play(); } catch (e) { /* ignore */ }
        },
        chime: function () { /* the TV has no speech engine for web apps; the iqama panel is the signal */ },
        lastInput: function () { return st.lastInput; },
        idle: function (min) { return Date.now() - st.lastInput > min * 60000; },
        /**
         * Safe moment for a restart: nothing plays or is open, the app is on the screen (or hiddenOk), no scheduled reading or adhkar
         * within `before` minutes, and no adhan within `before` minutes ahead / `after` minutes ago.
         */
        quiet: function (before, after, hiddenOk) {
            var now = Date.now(), ahead = before * 60000;
            if (Player.busy() || Menu.isOpen() || (document.hidden && !hiddenOk) || st.moving >= 0) return false;
            var timesFor = function (date) { var pd = st.conf ? C.parseConf(st.conf, date) : null; return pd && pd.times; };
            if (C.nearAdhan(timesFor, now, before, after)) return false;
            if (allItems().some(function (o) { var n = C.itemNext(o, timesFor, now - 60000); return n && n - now < ahead; })) return false;
            if (Object.keys(st.late).length) return false;
            var test = Store.get('alarm_test_at');
            if (test && test > now - 60000 && test - now < ahead) return false;
            var t = st.pd && st.pd.times;
            if (!t || !Store.get('azk_after_on')) return true;
            for (var k = 0; k < 5; k++) {                // the adhkar shown after the prayer
                var end = C.prayerEnd(t, st.pd.iqama, k, C.atMinute(t[k], now), Store.get('iq_src'), Store.get('iq_' + k), Store.get('iq_pray'));
                if (end && now > end - ahead && now < end + 3 * 60000) return false;
            }
            return true;
        },
        /** bring the screen to its normal state for an event */
        wake: function () {
            Menu.close();
            hideStrip();
            lightNow();
            st.lastInput = Date.now();
            st.nightLiftUntil = Date.now() + 60000;
        },
        /** Something else was on the TV: an alarm of ours brought the app forward. */
        byAlarm: function () { return st.alarmAt > 0 && Date.now() - st.alarmAt < 30 * 60000; },
        /**
         * An adhan or a scheduled reading starts while the app is still behind something else (the TV's alarm did not bring
         * it up, but the sound plays from there): bring it forward, up to 3 tries.
         */
        front: function (why, n) {
            n = n || 0;
            if (!n && st.fronting) return;
            st.fronting = false;
            if (!TV.tizen || !document.hidden || !Store.get('adhan_autoopen')) return;
            if (n >= 3) { Log.fail('ALARM', 'the app stayed hidden at ' + why); return; }
            Log.info('ALARM', 'still hidden at ' + why + ' -> opening, try ' + (n + 1));
            st.alarmAt = Date.now();
            st.fronting = true;
            TV.launch(TV.appId());
            setTimeout(function () { if (Player.busy()) App.front(why, n + 1); else st.fronting = false; }, 2500);
        },
        /** ret = App.byAlarm() when the event started; natural = it ran to its end; ev / test: see MHCore.afterTarget. */
        afterEvent: function (ret, natural, ev, test) {
            applyStage(0);
            st.lastInput = Date.now();
            if (!natural) return;
            var app = Store.get('after_' + ev + '_app'), to = C.afterTarget(afterMode(ev), ret, !!app, test);
            var shown = returnNotice(to, app);
            Log.info('RETURN', 'after ' + ev + ': ' + (to === C.AFTER.APP ? 'open ' + app.id : to === C.AFTER.LAST ? 'back to the previous app' : 'home screen'));
            if (to === C.AFTER.HOME) return;
            st.alarmAt = 0;
            // the notice gets a moment on screen first; nothing is hidden if a new adhan / reading started meanwhile
            setTimeout(function () {
                noticeOff();
                if (Player.busy()) return;
                // a moment for a picture without the notice: the TV shows the last one it has when the app comes back
                setTimeout(function () {
                    if (Player.busy()) return;
                    if (to === C.AFTER.LAST) { TV.hide(); return; }
                    if (document.hidden || Menu.isOpen()) return;    // the viewer went elsewhere: do not pull them away
                    openApp(app);
                }, 200);
            }, shown ? 2000 : 600);
        }
    };
    root.App = App;

    /** The TV closed the app in the middle of a reading: go on at the same ayah. */
    function resumeReading() {
        var r = Player.cutOff(Date.now());
        if (!r || Player.busy() || Menu.isOpen()) return;
        Log.info('QURAN', 'going on with the reading that was cut off');
        if (r.ret) st.alarmAt = Date.now();                  // at its end back to what was on before, as planned
        Player.quran(r.item, r.test, r);
    }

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
        var used = Store.get('mig_11');                 // set at the first start of every version
        if (!Store.get('mig_url')) {                    // until 1.14 a mosque was built in: a TV in use keeps it, a new one has none
            if (Store.get('mig_11') && !Store.get('url')) Store.set('url', 'https://mawaqit.net/ar/byty-saarbrucken-66115-germany');
            Store.set('mig_url', true);
        }
        Store.on(function (k) { if (k === 'url') dropTimes(); });
        if (!Store.get('mig_11')) { Store.set('mig_11', true); Store.set('bg_mode', 'own'); }   // mawaqit.net refuses the frame
        if (!Store.get('mig_19')) {                     // 1.9.0: "minimum TV volume for the adhan" -> the adhan TV volume level
            Store.set('mig_19', true);
            if (Store.get('tv_min_vol') > 0 && !(Store.get('adhan_tv_vol') > 0)) Store.set('adhan_tv_vol', Store.get('tv_min_vol'));
        }
        if (!Store.get('mig_lang')) {                   // the app was Arabic only: a TV in use stays Arabic, a new one follows the TV
            Store.set('mig_lang', true);
            if (used && Store.get('lang') === 'auto') Store.set('lang', 'ar');
        }
        useLang();
        UI.placeAll();
        var upd = Ota.start();
        if (upd && !upd.manual) {
            st.lastInput = Math.min(Date.now(), upd.idle);   // silent: a dimmed screen stays dimmed
            if (Store.get('st_2') > 0 && Date.now() - st.lastInput > Store.get('st_2') * 60000) {      // it was black: no bright start screen at night
                $('splash').style.display = 'none';
                $('dim').style.transition = 'none';
                applyStage(3);
                $('dim').getBoundingClientRect();
                $('dim').style.transition = '';
            }
        }
        if (upd && upd.manual) setTimeout(function () {
            UI.bubble(upd.ok ? T('تم التحديث إلى الإصدار {0}', VERSION) : T('لم يعمل الإصدار الجديد، ورجع التطبيق إلى {0}', VERSION), 6000);
        }, 4000);
        Log.info('APP', 'start v' + VERSION + ' on ' + (TV.tizen ? 'Tizen' : 'browser'));
        var cc = Store.cacheGet('conf');
        if (cc && cc.conf && cc.url === Store.get('url')) {
            st.conf = cc.conf; st.confAt = cc.at || 0; st.confFresh = Date.now() - st.confAt < 3 * 3600000; parseToday();
        }
        timesBadge();
        st.weather = Store.cacheGet('weather');
        UI.weather(st.weather);
        UI.splash(30);
        loadPage();
        UI.splash(50);
        if (!upd) handleLaunch();                       // after an update restart the TV still reports the alarm of before
        window.addEventListener('appcontrol', handleLaunch);
        document.addEventListener('visibilitychange', function () {
            if (document.hidden) { st.hiddenAt = Date.now(); TV.screenSaver(true); TV.guard(false); return; }
            TV.screenSaver(false);
            Log.info('APP', 'visible again');
            backOnScreen();
            // the TV may have dropped the network while we were hidden / in standby: reconnect as soon as it is back
            if (!navigator.onLine || Date.now() - st.hiddenAt > 5 * 60000) netDown = true;
            handleLaunch();
            if (!parseToday()) fetchPrayer();
            tick();
        });
        window.addEventListener('online', function () { Log.info('NET', 'online'); netBack(); });
        window.addEventListener('offline', function () {
            Log.info('NET', 'offline');
            netDown = true;
            if (!Player.busy()) UI.bubble(T('لا يوجد اتصال بالإنترنت — بانتظار الشبكة…'), 8000);   // the adhan plays from the TV anyway
        });
        Stats.show = statsNotice;
        Stats.start(VERSION);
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
        setTimeout(resumeReading, 5000);
        setTimeout(askMosque, 13000);                   // the splash is gone by then
        window.addEventListener('pagehide', function () { Player.closing(); });
        Sync.onApplied = afterSync;
        Sync.onCommand = runCommand;
        Sync.start();
        tick();
        setInterval(tick, 500);
    }

    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot); else boot();
})(this);
