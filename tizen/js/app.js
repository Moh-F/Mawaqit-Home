/* Mawaqit Home TV - main loop, data, remote control and settings. Copyright (c) 2026 Moh-F. All rights reserved. */
(function (root) {
    'use strict';
    var C = MHCore, D = MHData, K = Menu.K, $ = UI.$;
    var VERSION = '1.16.0';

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
        if (!pd) { st.pd = null; st.source = '—'; scheduleAlarms(); timesBadge(); return false; }
        setPrayer(pd, st.confFresh ? 'صفحة المسجد (Mawaqit)' : 'أوقات المسجد المحفوظة');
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
    var PHOTO_SRC = [['nature', 'طبيعة ومناظر (Wikimedia)'], ['islamic', 'مساجد وعمارة إسلامية (Wikimedia)'],
        ['bing', 'صورة Bing اليومية'], ['links', 'روابط صوري الخاصة']];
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

    // ---------------------------------------------------------------- text notices (before a scheduled reading, on return)
    var retNoteUntil = 0;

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
        var what = it.o.z ? 'سوف تبدأ ' + (it.o.zt || 'الأذكار') : 'سوف تبدأ قراءة سورة ' + D.SURAHS[Math.max(1, Math.min(114, it.o.s || 1)) - 1];
        notice(UI.esc(what + ' بعد قليل') + '<span class="t">' + UI.numRuns(C.mmss(it.at - now)) + '</span>');
    }

    /** "جارٍ العودة لآخر تطبيق مفتوح…" at the natural end of an adhan / reading. */
    function returnNotice(to, app) {
        if (!Store.get('ret_notice')) return false;
        retNoteUntil = Date.now() + 2500;
        notice(UI.esc(to === C.AFTER.APP ? 'جارٍ فتح «' + app.name + '»…' : to === C.AFTER.LAST ? 'جارٍ العودة لآخر تطبيق مفتوح…' : 'جارٍ العودة للشاشة الرئيسية…'));
        return true;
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
            Player.azkar({z: 'after', zt: 'الأذكار بعد السلام من الصلاة', text: true, p: k}, false);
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
            {ic: 'gear', name: 'الإعدادات', act: showSettings},
            {ic: 'quran', name: 'استمع للقرآن', act: quranNow},
            {ic: 'azkar', name: 'الأذكار', act: azkarNow},
            {ic: 'clock', name: 'أوقات اليوم', act: showStatus},
            {ic: 'alarm', name: 'تجربة الفتح التلقائي', act: alarmTest},
            {ic: 'reload', name: 'تحديث الأوقات', act: function () { loadPage(); fetchPrayer(); fetchWeather(); UI.bubble('جاري التحديث…'); }}
        ];
        var nv = Ota.ready || Ota.available;
        if (nv) t.unshift({ic: 'update', name: 'تحديث التطبيق إلى ' + nv, act: function () { hideStrip(); Ota.now(UI.bubble); }});
        st.favStart = t.length;        // favourite apps come after the fixed tiles
        (Store.get('fav_apps') || []).forEach(function (a) {
            t.push({img: a.icon, name: a.name, app: a.id, act: function () { TV.launch(a.id); }});
        });
        st.tiles = t;
        var h = '';
        t.forEach(function (x, i) {
            h += '<div class="tile' + (i === st.tileSel ? ' focus' : '') + (i === st.moving ? ' moving' : '') + '">'
                + (x.img ? '<img src="' + UI.esc(x.img) + '" onerror="this.style.display=\'none\'">' : '<div class="ic">' + Menu.icon(x.ic) + '</div>')
                + '<div>' + UI.esc(x.name) + '</div></div>';
        });
        $('tiles').innerHTML = h;
        var f = $('tiles').children[st.tileSel];
        var side = Store.get('strip_side');
        if (f && side) $('tiles').scrollTop = Math.max(0, f.offsetTop - 360);
        else if (f) $('tiles').scrollLeft = Math.max(0, f.offsetLeft - 600);
        $('stripHint').textContent = side
            ? (st.moving >= 0 ? 'أعلى/أسفل للتحريك • OK للتثبيت' : 'OK: فتح • OK مطوّلة: تحريك/إزالة • رجوع أو يسار: إغلاق')
            : st.moving >= 0 ? 'وضع التحريك: يمين/يسار للتحريك • OK للتثبيت'
            : 'OK: فتح   •   OK مطوّلة على تطبيق: تحريك/إزالة   •   الأحمر: الإعدادات   •   الأخضر: القرآن   •   الأصفر: الأذكار';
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
            var dir = code === K.LEFT || code === K.DOWN ? 1 : -1;   // RTL row: left moves forward; column: down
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

    function appMenu(i) {
        var favs = Store.get('fav_apps');
        var a = favs[i];
        if (!a) return;
        Menu.open(a.name, [
            {label: 'فتح', act: function () { Menu.close(); TV.launch(a.id); }},
            {label: 'تحريك', act: function () { Menu.close(); st.moving = st.favStart + i; st.tileSel = st.moving; showStrip(); }},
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
                if (Store.get('back_stay')) {                                 // the app stays on screen (and the TV's "last app")
                    if (now - st.backAt > 60000) UI.bubble('زر الرجوع لا يغلق التطبيق — للخروج استعمل زر Home، والخيار في الإعدادات ← التلفاز والريموت', 5000);
                    st.backAt = now;
                    break;
                }
                if (now - st.backAt < 2500) { st.backAt = 0; UI.hideBubble(); TV.hide(); }
                else { st.backAt = now; UI.bubble('اضغط رجوع مرة أخرى لإخفاء التطبيق (يبقى يعمل للأذان)'); }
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
        var now = function () { var v = TV.volume(); return v === null ? '' : 'صوت التلفاز الآن: ' + v + (TV.muted() ? ' (صامت)' : ''); };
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
        return m === C.AFTER.APP && app ? 'فتح ' + app.name : m === C.AFTER.LAST ? 'آخر تطبيق مفتوح' : 'الصفحة الرئيسية';
    }

    function afterRow(label, ev, back, sub) {
        return {label: label, sub: sub, go: true, value: function () { return afterValue(ev); }, act: function () { pickAfter(label, ev, back); }};
    }

    function pickAfter(label, ev, back) {
        var modes = [C.AFTER.HOME, C.AFTER.LAST, C.AFTER.APP];
        Menu.choice(label, ['الصفحة الرئيسية للتطبيق', 'آخر تطبيق أو قناة كانت مفتوحة', 'تطبيق معيّن…'], modes.indexOf(afterMode(ev)), function (i) {
            if (modes[i] === C.AFTER.APP) { pickAfterApp(label, ev, back); return; }
            Store.set('after_' + ev, modes[i]);
            back();
        }, back);
    }

    /** The app list comes from the TV itself; saved only once an app is picked, so the option never points nowhere. */
    function pickAfterApp(label, ev, back) {
        var up = function () { pickAfter(label, ev, back); };
        Menu.open(label, [{label: 'جاري قراءة تطبيقات التلفاز…', info: true}, {label: 'رجوع', act: up}], up);
        var mine = Menu.token();
        TV.apps(function (list) {
            if (!Menu.isOpen() || Menu.token() !== mine) return;
            list = list.filter(function (a) { return a.id && a.name; }).sort(function (a, b) { return a.name.localeCompare(b.name); });
            if (!list.length) {
                Menu.open(label, [{label: TV.tizen ? 'لم يسمح التلفاز بقراءة قائمة تطبيقاته، فلا يمكن اختيار تطبيق معيّن على هذا التلفاز.'
                    : 'قائمة التطبيقات متاحة على التلفاز فقط.', info: true}, {label: 'رجوع', act: up}], up);
                return;
            }
            var cur = Store.get('after_' + ev + '_app') || {};
            Menu.choice(label, list.map(function (a) { return a.name; }), list.map(function (a) { return a.id; }).indexOf(cur.id), function (i) {
                Store.set('after_' + ev + '_app', {id: list[i].id, name: list[i].name});
                Store.set('after_' + ev, C.AFTER.APP);
                back();
            }, up);
        });
    }

    function go(icon, label, sub, fn) { return {icon: icon, label: label, sub: sub, go: true, act: fn}; }
    /** A row that opens a sub-page of the same tab. */
    function page(label, sub, fn) { return {label: label, sub: sub, go: true, act: fn}; }

    function showSettings() {
        hideStrip();
        var back = showSettings;
        var on = function (k, yes, no) { return Store.get(k) ? yes : no; };
        Menu.open('الإعدادات', [
            sec('الصلاة'),
            go('adhan', 'الأذان', function () {
                return on('adhan_on', 'مفعّل', 'متوقف') + '  •  ' + Player.soundLabel(Store.get('adhan_url')) + '  •  ' + maskNames(Store.get('adhan_mask'));
            }, function () { showAdhan(); }),
            go('iqama', 'الإقامة', function () {
                return on('iq_on', 'مفعّل • من تقويم المسجد', 'متوقف');
            }, function () { showIqama(); }),
            go('clock', 'المسجد والأوقات', function () { return (st.pd && st.pd.name) || st.source; }, showMosque),
            sec('التلاوة والذكر'),
            go('quran', 'القرآن الكريم', function () {
                var n = (Store.get('quran_items') || []).length;
                return reciterName(Store.get('q_reciter')) + '  •  ' + (n ? n + ' قراءة مجدولة' : 'لا قراءات مجدولة');
            }, function () { showQuran(); }),
            go('azkar', 'الأذكار', function () {
                var r = [];
                if (Store.get('azk_m_on')) r.push('الصباح'); if (Store.get('azk_e_on')) r.push('المساء'); if (Store.get('azk_s_on')) r.push('النوم');
                return r.length ? 'تلقائياً: ' + r.join('، ') : 'بدون أذكار تلقائية';
            }, function () { showAzkar(); }),
            sec('رمضان والمناسبات'),
            go('ramadan', 'وضع رمضان', function () {
                var m = Store.get('ram_mode');
                return (m === 'off' ? 'متوقف' : m === 'on' ? 'ظاهر دائماً (معاينة)' : 'تلقائي في رمضان') + (App.ramadan() ? '  •  مفعّل الآن' : '');
            }, showRamadan),
            go('events', 'العدّادات والمناسبات', 'رمضان، العيدان، المناسبات الهجرية والتذكير', function () { showCountdown(); }),
            sec('الشاشة'),
            go('display', 'الشاشة والبطاقات', function () {
                return (Store.get('bg_mode') === 'live' ? 'صفحة Mawaqit' : 'لوحة الأوقات') + '  •  حجم البطاقات ' + Store.get('ui_size') + '%';
            }, function () { showDisplay(); }),
            go('look', 'المظهر والخطوط', function () {
                return themeName(Store.get('theme_mode')) + '  •  ' + UI.FONTS_N[Store.get('font_names')] + (Store.get('ring_on') ? '  •  حلقة العدّ' : '');
            }, showLook),
            go('weather', 'الطقس والموقع', function () { return on('w_on', location().city || 'تلقائي', 'البطاقة مخفية'); }, function () { showWeather(); }),
            go('saver', 'حماية الشاشة والتعتيم الليلي', function () {
                return 'تعتيم بعد ' + Store.get('st_1') + ' د  •  ليلي ' + on('nd_on', Store.get('nd_level') + '%', 'متوقف');
            }, function () { showSaver(); }),
            sec('التلفاز'),
            go('tv', 'التلفاز والريموت', function () {
                var v = TV.volume();
                return (Store.get('back_stay') ? 'الرجوع لا يغلق التطبيق' : 'الرجوع مرتين يخفي التطبيق') + (v !== null ? '  •  الصوت ' + v : '');
            }, function () { showTv(); }),
            go('phone', 'التحكم من الجوال والمزامنة', function () {
                return Sync.configured() ? 'مربوط  •  ' + Sync.status() : 'غير مربوط  •  اربطه بالجوال عبر رمز QR';
            }, showSync),
            sec('الصيانة'),
            go('backup', 'نسخ احتياطي واستعادة', 'نسخة تلقائية كل يوم', showBackup),
            go('log', 'سجل الأحداث', 'للتشخيص عند وجود مشكلة', function () { Menu.info('سجل الأحداث', Log.lines().slice(-80).reverse().join('\n') || '—', back, true); }),
            go('update', 'تحديث التطبيق', function () { return 'الإصدار ' + VERSION + '  •  ' + Ota.status(); }, showUpdate),
            go('about', 'حول التطبيق', 'الإصدار ' + VERSION, showAbout)
        ], Menu.close, null, 'OK: فتح   •   رجوع أو الأحمر: إغلاق');
    }

    /** TV: Back behaviour, speaker volume and a minimum volume for the adhan. */
    function showTv() {
        var back = showTv;
        var hasVol = TV.volume() !== null;
        var items = [
            sec('زر الرجوع'),
            {label: 'زر الرجوع لا يُخفي التطبيق', sub: function () {
                return Store.get('back_stay') ? 'الرجوع لا يغلق ولا يخفي التطبيق، فيبقى «آخر تطبيق» عند تشغيل التلفاز' : 'الرجوع مرتين يخفي التطبيق (يبقى يعمل للأذان)';
            }, sw: onOff('back_stay'), act: function () { Store.toggle('back_stay'); }},
            sec('الصوت'),
            {label: 'صوت التلفاز', sub: hasVol ? 'يمين/يسار للتغيير، وأزرار الصوت في الريموت تعمل دائماً' : 'أزرار الصوت في الريموت تعمل دائماً داخل التطبيق',
                value: function () { var v = TV.volume(); return v === null ? 'غير متاح' : (TV.muted() ? 'صامت  ' : '') + v; },
                lr: hasVol ? function (d) { var v = TV.volume(); if (v !== null) TV.setVolume(v + d); Menu.refresh(); } : undefined,
                act: hasVol ? function () { TV.setMute(!TV.muted()); } : undefined},
            sec('المطوّر'),
            tog('إحصاءات مجهولة وتقارير الأخطاء', 'stats', null, 'رقم عشوائي وإصدار التطبيق وموديل التلفاز والأخطاء فقط. لا يُرسل المسجد ولا المكان ولا الروابط')
        ];
        Menu.open('التلفاز والريموت', items, showSettings);
    }

    /** Sound chooser: library, bundled, custom URL; plays a short preview. */
    function pickSound(title, key, kind, allowNone, back) {
        var cat = kind === 'dua' ? D.DUA_CATALOG : D.ADHAN_CATALOG;
        var cur = Store.get(key), fx = $('aFx');
        var items = [];
        if (allowNone) items.push({label: allowNone === true ? 'بدون' : allowNone, value: cur ? '' : '✓', act: function () { Store.set(key, ''); fx.pause(); back(); }});
        cat.forEach(function (c) {
            items.push({
                label: c[1], sub: D.BUNDLED[c[0]] ? 'داخل التطبيق (بدون إنترنت)' : 'من الإنترنت', value: cur === c[0] ? '✓' : '',
                act: function () { Store.set(key, c[0]); fx.pause(); back(); },
                lr: function () { fx.src = Player.soundUrl(c[0]); fx.volume = 0.6; fx.play(); }
            });
        });
        items.push({label: 'رابط ملف صوت مخصص (https)…', value: /^https?:/.test(cur) ? '✓' : '', act: function () {
            Menu.text('رابط ملف الصوت المباشر', /^https?:/.test(cur) ? cur : 'https://', function (v) {
                if (/^https?:\/\/.+/.test(v)) Store.set(key, v);
                back();
            }, back);
        }});
        Menu.open(title, items, function () { fx.pause(); back(); }, Math.max(0, cat.map(function (c) { return c[0]; }).indexOf(cur)) + (allowNone ? 1 : 0),
            'OK: اختيار   •   يمين/يسار: تجربة الصوت   •   رجوع');
    }

    function soundRow(label, key, sameText, back, kind) {
        return {label: label, go: true, value: function () { return Store.get(key) ? Player.soundLabel(Store.get(key)) : sameText || 'بدون'; },
            act: function () { pickSound(label, key, kind || 'adhan', sameText ? 'نفس صوت الأذان' : false, back); }};
    }

    /** Everything about the adhan and nothing else; long groups of options are one level deeper. */
    function showAdhan() {
        var back = showAdhan;
        var items = [
            tog('رفع الأذان تلقائياً', 'adhan_on', scheduleAlarms, 'في وقت كل صلاة مختارة بالأسفل'),
            {label: 'الصلوات التي يُرفع لها الأذان', go: true, value: function () { return maskNames(Store.get('adhan_mask')); },
                act: function () { pickMask('الصلوات التي يُرفع لها الأذان', 'adhan_mask', back); }},
            page('صوت الأذان ومستواه', function () { return Player.soundLabel(Store.get('adhan_url')); }, showAdhanVoice),
            page('قبل الأذان', 'الرسالة، النطق، فقاعة الوقت الباقي', showAdhanPre),
            page('الدعاء وخط التقدّم', 'نص الدعاء وصوته بعد الأذان', showAdhanDua),
            page('فتح التطبيق وقت الأذان', function () { return Store.get('adhan_autoopen') ? 'تلقائياً، قبل الأذان بـ ' + Store.get('autoopen_secs') + ' ث' : 'متوقف'; }, showAdhanOpen),
            page('بعد الأذان', function () { return afterValue('adhan'); }, showAdhanAfter),
            sec('تجربة')
        ];
        items.push({label: 'تجربة أذان صلاة…', go: true, act: function () {
            Menu.choice('تجربة أذان', D.PRAYERS, -1, function (k) { Menu.close(); Player.testAdhan(k); }, back);
        }});
        Menu.open('الأذان', items, showSettings);
    }

    /** Whose voice, for which prayer, and how loud. */
    function showAdhanVoice() {
        var back = showAdhanVoice;
        var items = [
            soundRow('صوت الأذان', 'adhan_url', '', back),
            soundRow('صوت أذان الفجر', 'adhan_fajr_url', 'نفس الأذان', back),
            {label: 'صوت مختلف لصلاة معيّنة', sub: 'الجمعة، الظهر، العصر، المغرب، العشاء', go: true,
                value: function () {
                    var n = ['adhan_fri_url', 'adhan_p1', 'adhan_p2', 'adhan_p3', 'adhan_p4'].filter(function (k) { return Store.get(k); }).length;
                    return n ? n + ' مختلف' : 'كلها نفس الأذان';
                }, act: showAdhanPer}
        ];
        items.push(volKey('صوت التلفاز وقت الأذان', 'adhan_tv_vol', 'بدون تغيير', back,
            'رقم من عدّاد صوت التلفاز (مثلاً 11)، يُضبط قبل الأذان ويرجع كما كان بعده. 0 = بدون تغيير'));
        items.push(volKey('صوت التلفاز لأذان الفجر', 'adhan_tv_vol_fajr', 'مثل بقية الصلوات', back, 'مثلاً 5 لأذان أهدأ في الليل'));
        Menu.open('صوت الأذان ومستواه', items, showAdhan);
    }

    /** The message, the spoken sentence and the bubble before the adhan. */
    function showAdhanPre() {
        var back = showAdhanPre;
        var items = [];
        items.push(num('رسالة «سيُرفع الآن الأذان» قبله بـ', 'adhan_pre_secs', 0, 10, 1, ' ث', back, null, '0 = بدون رسالة، والأذان يبدأ في ثانيته بالضبط'));
        items.push(tog('نطق «سيُرفع الآن أذان …» بالصوت', 'ann_snd', null, 'تُسمع الجملة مع الرسالة وتنتهي قبل الأذان (الرسالة تظهر 4 ث على الأقل)'));
        items.push(tog('فقاعة «الظهر بعد 05:00»', 'pre_on', null, 'دائرة تعدّ الوقت الباقي للأذان، فوق الشاشة الرئيسية'));
        items.push(num('تظهر الفقاعة قبل الأذان بـ', 'pre_min', 1, 120, 1, ' د', back));
        items.push({label: 'شكل الفقاعة', value: function () { return Store.get('pre_shape') === 'pill' ? 'مستطيلة' : 'دائرة'; },
            act: function () { Store.set('pre_shape', Store.get('pre_shape') === 'pill' ? 'circle' : 'pill'); }});
        items.push(num('حجم الفقاعة', 'pre_size', 50, 200, 10, '%', back));
        items.push(tog('الثواني في الفقاعة', 'pre_secs', null, 'وإلا الدقائق فقط'));
        items.push({label: 'موضع الفقاعة', go: true, value: function () {
            var p = Store.get('pos_pre');
            return (UI.POS.filter(function (x) { return x[0] === p; })[0] || [0, 'الافتراضي'])[1];
        }, act: function () {
            Menu.choice('موضع الفقاعة', ['الافتراضي'].concat(UI.POS.map(function (p) { return p[1]; })),
                Math.max(0, UI.POS.map(function (p) { return p[0]; }).indexOf(Store.get('pos_pre')) + 1), function (i) {
                    Store.set('pos_pre', i ? UI.POS[i - 1][0] : ''); UI.placeAll(); back();
                }, back);
        }});
        Menu.open('قبل الأذان', items, showAdhan);
    }

    /** The du'a after the adhan and the progress line under both. */
    function showAdhanDua() {
        var back = showAdhanDua;
        var items = [];
        items.push(tog('عرض نص الدعاء على الشاشة', 'adhan_dua_show'));
        items.push(soundRow('صوت الدعاء', 'adhan_dua_url', '', back, 'dua'));
        items.push(num('مدة عرض النص إذا لم يكن للدعاء صوت', 'adhan_dua_secs', 5, 120, 5, ' ث', back));
        items.push(tog('خط التقدّم تحت الأذان والدعاء', 'adhan_bar', null, 'يمتلئ مع الصوت ويعرض الوقت الباقي حتى ينتهي'));
        Menu.open('الدعاء وخط التقدّم', items, showAdhan);
    }

    /** Coming to the front by itself for the adhan. */
    function showAdhanOpen() {
        var back = showAdhanOpen;
        var items = [];
        items.push(tog('فتح التطبيق تلقائياً وقت الأذان', 'adhan_autoopen', scheduleAlarms, 'إذا كان التلفاز يعمل على قناة أو تطبيق آخر'));
        items.push(num('يظهر التطبيق قبل الأذان بـ', 'autoopen_secs', 5, 120, 5, 'ث', back, scheduleAlarms, 'ما يُشاهَد يتوقف من هذه اللحظة فقط'));
        items.push({label: 'تجربة الفتح التلقائي', sub: 'يُخفى التطبيق، وبعد دقيقتين يجب أن يظهر وحده بأذان تجريبي', act: alarmTest});
        Menu.open('فتح التطبيق وقت الأذان', items, showAdhan);
    }

    /** What happens when the adhan and its du'a are over. */
    function showAdhanAfter() {
        var back = showAdhanAfter;
        var items = [];
        items.push(num('بقاء الشاشة بعد انتهاء الدعاء', 'adhan_wait', 0, 60, 1, ' ث', back, null, 'ثم تبدأ الإقامة أو يعود التلفاز لما كان عليه'));
        items.push(afterRow('بعد الأذان', 'adhan', back, 'إذا كان عدّاد الإقامة مفعّلاً يُطبَّق خيار تبويب «الإقامة» بدلاً منه'));
        items.push(tog('رسالة «جارٍ العودة لآخر تطبيق»', 'ret_notice', null, 'تظهر لحظات عند انتهاء الأذان أو القرآن أو الأذكار'));
        Menu.open('بعد الأذان', items, showAdhan);
    }

    /** Other adhan sounds for Friday and each prayer (empty = the main adhan). */
    function showAdhanPer() {
        var back = showAdhanPer;
        var items = [soundRow('أذان الجمعة', 'adhan_fri_url', 'نفس الأذان', back)];
        [1, 2, 3, 4].forEach(function (k) { items.push(soundRow('أذان ' + D.PRAYERS[k], 'adhan_p' + k, 'نفس الأذان', back)); });
        items.push({label: 'أذان الفجر يُختار في الصفحة السابقة.', info: true});
        Menu.open('صوت مختلف لصلاة معيّنة', items, showAdhanVoice);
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
        if (!Player.busy()) Player.testAdhan(1);
        UI.bubble(ok ? 'نجحت التجربة: المنبّه فتح التطبيق في وقته' : 'لم يفتح المنبّه التطبيق (التطبيق كان مفتوحاً أصلاً أو التلفزيون لا يدعم المنبّه)', 10000);
    }

    function maskNames(m) {
        var r = D.PRAYERS.filter(function (p, k) { return m & (1 << k); });
        return r.length === 5 ? 'كل الصلوات' : r.length ? r.join('، ') : 'لا شيء';
    }

    function pickMask(title, key, back) {
        var items = D.PRAYERS.map(function (p, k) {
            return {label: p, sw: function () { return !!(Store.get(key) & (1 << k)); },
                act: function () { Store.set(key, Store.get(key) ^ (1 << k)); scheduleAlarms(); }};
        });
        items.push({label: 'تم', act: back});
        Menu.open(title, items, back);
    }

    function showIqama() {
        var back = showIqama;
        var items = [
            tog('عدّاد الإقامة بعد الأذان', 'iq_on', null, 'يعتمد حصراً على وقت الإقامة المحدد في تقويم المسجد على Mawaqit'),
            {label: 'مصدر وقت الإقامة', sub: 'من تقويم المسجد فقط؛ عند غياب الوقت لا يبدأ العدّاد', info: true},
            sec('بعد الإقامة'),
            num('مدّة عرض «أُقيمت الصلاة»', 'iq_pray', 1, 60, 1, ' د', back, null, 'ثم تعود الشاشة الرئيسية'),
            tog('بدون عدّاد يوم الجمعة', 'iq_skip_fri', null, 'لأن الخطبة بين الأذان والإقامة'),
            afterRow('بعد الصلاة وأذكارها', 'iqama', back)
        ];
        Menu.open('الإقامة', items, showSettings);
    }

    function showAzkar() {
        var back = showAzkar;
        Menu.open('الأذكار', [
            sec('تلقائياً كل يوم'),
            tog('أذكار الصباح', 'azk_m_on', scheduleAlarms, 'بعد الفجر'),
            num('بعد الفجر بـ', 'azk_m_off', 0, 300, 5, ' د', back, scheduleAlarms),
            tog('أذكار المساء', 'azk_e_on', scheduleAlarms, 'بعد العصر'),
            num('بعد العصر بـ', 'azk_e_off', 0, 300, 5, ' د', back, scheduleAlarms),
            tog('أذكار النوم', 'azk_s_on', scheduleAlarms, 'بعد العشاء'),
            num('بعد العشاء بـ', 'azk_s_off', 0, 400, 5, ' د', back, scheduleAlarms),
            sec('بعد الصلاة'),
            tog('الأذكار بعد الصلاة كتابةً على الشاشة', 'azk_after_on', null, 'بعد الإقامة وانتهاء الصلاة (المدّة في «الإقامة»)، حتى بدون عدّاد الإقامة'),
            {label: 'صلوات الأذكار المكتوبة', go: true, value: function () { return maskNames(Store.get('azk_after_mask')); },
                act: function () { pickMask('صلوات الأذكار المكتوبة', 'azk_after_mask', back); }},
            tog('الإخلاص والمعوّذتان 3 مرات بعد كل صلاة', 'azk_after_qul3', null, 'عند الإيقاف: 3 مرات بعد الفجر والمغرب، ومرة بعد غيرهما'),
            tog('الأذكار بعد الصلاة بالصوت', 'iq_azk', null, 'بعد عدّاد الإقامة، بدل الكتابة فقط'),
            sec('القراءة'),
            num('أقصى تكرار للذكر الواحد', 'azk_rep', 1, 100, 1, '', back),
            num('سكوت بين ذكر وآخر', 'azk_gap', 0, 30, 1, ' ث', back),
            sec('بعد الانتهاء'),
            afterRow('بعد أذكار الصباح والمساء', 'azkar', back),
            afterRow('بعد أذكار النوم', 'sleep', back),
            sec('استمع الآن'),
            {label: 'استمع الآن: أذكار الصباح والمساء', act: function () { Menu.close(); Player.azkar({z: 'ms', zt: 'أذكار الصباح والمساء'}, true); }},
            {label: 'استمع الآن: الأذكار بعد الصلاة', act: function () { Menu.close(); Player.azkar({z: 'after', zt: 'الأذكار بعد السلام من الصلاة'}, true); }},
            {label: 'اعرض الآن: الأذكار بعد الصلاة كتابةً', act: function () { Menu.close(); Player.azkar({z: 'after', zt: 'الأذكار بعد السلام من الصلاة', text: true}, true); }},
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
    function reciterName(k) { k = D.reciter(k); return (D.RECITERS.filter(function (r) { return r[0] === k; })[0] || [0, k || 'الافتراضي'])[1]; }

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

    /** Everything about the Quran and nothing else. */
    function showQuran() {
        var back = showQuran;
        Menu.open('القرآن الكريم', [
            {label: 'استمع الآن', sub: 'اختر سورة وتبدأ التلاوة', go: true, act: quranNow},
            page('القراءات المجدولة', function () {
                var n = (Store.get('quran_items') || []).length;
                return !Store.get('quran_on') ? 'متوقفة' : n ? 'العدد ' + n : 'سور تُقرأ وحدها في أوقات تختارها';
            }, showQuranSched),
            sec('التلاوة'),
            {label: 'القارئ الافتراضي', go: true, value: function () { return reciterName(Store.get('q_reciter')); },
                act: function () { pickReciter(Store.get('q_reciter'), function (k) { Store.set('q_reciter', k); back(); }, back); }},
            tog('تلاوة متصلة بلا سكوت بين الآيات', 'q_wa', null, 'كل آية تبدأ بالضبط حيث تنتهي السابقة. أوقفه إذا ظهرت مشكلة في الصوت'),
            num('وصل الآيات', 'q_join', 0, 800, 50, ' ملّي ث', back, null,
                'يحذف السكوت في آخر كل آية لتُسمع التلاوة متصلة. 0 = بدون حذف، زِده إذا بقي فاصل وأنقصه إذا انقطع آخر الآية'),
            sec('مظهر صفحة القراءة'),
            num('حجم خط الآيات (الأقصى)', 'q_size', 50, 160, 5, '%', back, null, 'الآية تُعرض كاملة دائماً، ويصغر الخط للآيات الطويلة فقط'),
            num('تعتيم الشاشة الرئيسية خلف القراءة', 'q_bg', 40, 100, 5, '%', back, null, '100% = خلفية سوداء بالكامل'),
            tog('سطر «OK: إيقاف مؤقت • رجوع: إنهاء»', 'q_hint')
        ], showSettings);
    }

    /** The readings that start by themselves. */
    function showQuranSched() {
        var back = showQuranSched;
        var items = [
            tog('تشغيل القراءات المجدولة', 'quran_on', scheduleAlarms, 'سور تُقرأ وحدها في أوقات تختارها'),
            {label: 'يظهر التطبيق قبل القراءة المجدولة والأذكار بـ', sub: 'من 1 ث إلى 10 د. القراءة نفسها تبدأ في وقتها',
                value: function () { return C.secsLabel(C.openLead(Store.get('q_open_secs')) / 1000); },
                lr: function (d) {
                    var v = Store.get('q_open_secs'), st = v >= 120 ? 30 : v >= 30 ? 5 : 1;
                    Store.set('q_open_secs', Math.max(1, Math.min(600, v + d * st))); scheduleAlarms(); Menu.refresh();
                },
                act: function () { Menu.number('يظهر التطبيق قبل القراءة المجدولة بـ (ثوانٍ)', 'q_open_secs', 1, 600, 1, ' ث', back, scheduleAlarms); }},
            afterRow('بعد القراءة المجدولة', 'quran', back),
            {label: '+ إضافة قراءة مجدولة', act: function () {
                editItem({id: Date.now(), s: 18, a: 0, b: 0, r: '', t: 'pre', p: 1, h: 30, d: 32, on: true, v: 0}, true);
            }}
        ];
        (Store.get('quran_items') || []).forEach(function (o) {
            items.push({label: (o.on === false ? '(موقوفة) ' : '') + 'سورة ' + D.SURAHS[o.s - 1] + (o.a || o.b ? ' (' + (o.a || 1) + '–' + (o.b || 'النهاية') + ')' : ''),
                sub: whenLabel(o) + '  •  ' + daysLabel(o.d) + (o.r ? '  •  ' + reciterName(o.r) : '') + (o.v > 0 ? '  •  صوت ' + o.v : ''), go: true, act: function () { editItem(JSON.parse(JSON.stringify(o)), false); }});
        });
        Menu.open('القراءات المجدولة', items, showQuran);
    }

    function pickReciter(cur, ok, back) {
        Menu.choice('القارئ', D.RECITERS.map(function (r) { return r[1]; }),
            Math.max(0, D.RECITERS.map(function (r) { return r[0]; }).indexOf(D.reciter(cur))), function (i) { ok(D.RECITERS[i][0]); }, back);
    }

    function editItem(o, isNew) {
        var back = function () { editItem(o, isNew); };
        var ints = function (t, k, min, max, unit) {
            return {label: t, value: function () { return o[k] ? o[k] + (unit || '') : (k === 'a' ? 'البداية' : 'النهاية'); },
                lr: function (d) { o[k] = Math.max(min, Math.min(max, o[k] + d)); Menu.refresh(); },
                act: function () { Store.set('_tmp', o[k]); Menu.number(t, '_tmp', min, max, 1, unit, back, function (v) { o[k] = v; }); }};
        };
        var TYPES = [['fix', 'ساعة محددة'], ['pre', 'قبل صلاة'], ['post', 'بعد صلاة']];
        var typeIdx = function () { return Math.max(0, TYPES.map(function (x) { return x[0]; }).indexOf(o.t)); };
        var items = [
            sec('ماذا'),
            {label: 'السورة', go: true, value: function () { return o.s + '. ' + D.SURAHS[o.s - 1]; }, act: function () {
                Menu.choice('السورة', D.SURAHS.map(function (s, i) { return (i + 1) + '. ' + s; }), o.s - 1, function (i) { o.s = i + 1; o.a = 0; o.b = 0; back(); }, back);
            }},
            ints('من الآية', 'a', 0, 286),
            ints('إلى الآية', 'b', 0, 286),
            {label: 'القارئ', go: true, value: function () { return o.r ? reciterName(o.r) : 'الافتراضي'; }, act: function () { pickReciter(o.r, function (k) { o.r = k; back(); }, back); }},
            volRow('صوت التلفاز أثناء القراءة', function () { return +o.v || 0; }, function (v) { o.v = v; }, 'بدون تغيير', back,
                'رقم من عدّاد صوت التلفاز (منخفض ليلاً، أعلى نهاراً)، ويرجع كما كان بعد القراءة'),
            sec('متى'),
            {label: 'نوع التوقيت', go: true, value: function () { return TYPES[typeIdx()][1]; }, act: function () {
                Menu.choice('نوع التوقيت', TYPES.map(function (x) { return x[1]; }), typeIdx(), function (i) {
                    var t = TYPES[i][0];
                    if (t !== o.t) {                                  // keep a time that was already set for this type
                        if (t === 'fix') o.h = o.t === 'fix' ? o.h : (typeof o.hFix === 'number' ? o.hFix : 21 * 60);
                        else if (o.t === 'fix') { o.hFix = o.h; o.h = 30; }
                        o.t = t;
                    }
                    back();
                }, back);
            }},
            {label: 'الصلاة', dis: o.t === 'fix', go: o.t !== 'fix', value: function () { return o.t === 'fix' ? '—' : D.PRAYERS[o.p]; }, act: function () {
                if (o.t === 'fix') return;
                Menu.choice('الصلاة', D.PRAYERS, o.p, function (i) { o.p = i; back(); }, back);
            }},
            {label: function () { return o.t === 'fix' ? 'الساعة' : (o.t === 'pre' ? 'قبل الصلاة بـ' : 'بعد الصلاة بـ'); },
                value: function () { return o.t === 'fix' ? C.hm(o.h) : o.h + ' د'; },
                lr: function (d) { o.h = o.t === 'fix' ? (o.h + d * 5 + 1440) % 1440 : Math.max(0, Math.min(600, o.h + d * 5)); Menu.refresh(); },
                act: function () {
                    if (o.t === 'fix') Menu.time('وقت القراءة', o.h, function (m) { o.h = m; back(); }, back);
                    else { Store.set('_tmp', o.h); Menu.number('دقائق', '_tmp', 0, 600, 5, ' د', back, function (v) { o.h = v; }); }
                }},
            {label: 'الأيام', go: true, value: function () { return daysLabel(o.d); }, act: function () {
                var di = D.DAY_NAMES.map(function (n, i) {
                    return {label: n, sw: function () { return !!(o.d & (1 << i)); }, act: function () { o.d ^= (1 << i); }};
                });
                di.push({label: 'كل يوم', act: function () { o.d = 127; }});
                di.push({label: 'تم', act: back});
                Menu.open('الأيام', di, back);
            }},
            {label: 'مفعّلة', sw: function () { return o.on !== false; }, act: function () { o.on = o.on === false; }},
            sec(''),
            {label: 'حفظ', sub: function () { return 'سورة ' + D.SURAHS[o.s - 1] + '  •  ' + whenLabel(o) + '  •  ' + daysLabel(o.d) + (o.v > 0 ? '  •  صوت ' + o.v : ''); },
                act: function () { delete o.hFix; saveItem(o); UI.bubble('تم حفظ القراءة: ' + whenLabel(o), 3000); showQuranSched(); }},
            {label: 'تجربة الآن', act: function () { Menu.close(); Player.quran(o, true); }}
        ];
        if (!isNew) items.push({label: 'حذف هذه القراءة', danger: true, act: function () {
            Store.set('quran_items', (Store.get('quran_items') || []).filter(function (x) { return x.id !== o.id; }));
            scheduleAlarms();
            showQuranSched();
        }});
        items.push({label: 'رجوع بدون حفظ', act: showQuranSched});
        Menu.open(isNew ? 'قراءة جديدة' : 'قراءة مجدولة', items, showQuranSched, null, 'OK: تغيير   •   يمين/يسار: تعديل سريع   •   رجوع: بدون حفظ');
    }

    /** The mosque page the times come from, and what was read from it. */
    function showMosque() {
        var back = showMosque;
        Menu.open('المسجد والأوقات', [
            {label: 'رابط صفحة المسجد (Mawaqit)', go: true, value: function () { return Store.get('url').replace(/^https:\/\/(www\.)?mawaqit\.net\//, ''); },
                act: function () {
                    Menu.text('رابط صفحة المواقيت', Store.get('url'), function (v) {
                        if (/^https:\/\//.test(v)) { Store.set('url', v); Store.cachePut('conf', null); loadPage(); fetchPrayer(); }
                        else UI.bubble('الرابط لازم يبدأ بـ https://');
                        back();
                    }, back, 'مثال: https://mawaqit.net/ar/اسم-المسجد');
                }},
            {label: 'تحديث أوقات الصلاة الآن', sub: 'من صفحة المسجد', act: function () { loadPage(); fetchPrayer(); UI.bubble('جاري التحديث…'); }},
            page('أوقات اليوم والتنبيهات', st.source, showStatus),
            tog('حالة أوقات الصلاة بأعلى الشاشة (● أونلاين)', 'times_badge', timesBadge)
        ], showSettings);
    }

    /** Where a card sits on the home screen. */
    function posRow(id, name, back) {
        return {label: 'موضع ' + name, go: true, value: function () {
            var p = Store.get('pos_' + id);
            return (UI.POS.filter(function (x) { return x[0] === p; })[0] || [0, 'الافتراضي'])[1];
        }, act: function () {
            Menu.choice('موضع ' + name, UI.POS.map(function (p) { return p[1]; }),
                UI.POS.map(function (p) { return p[0]; }).indexOf(Store.get('pos_' + id)), function (i) {
                    Store.set('pos_' + id, UI.POS[i][0]); UI.placeAll(); back();
                }, back);
        }};
    }

    function showDisplay() {
        var back = showDisplay;
        Menu.open('الشاشة والبطاقات', [
            sec('الشاشة الرئيسية'),
            {label: 'الشاشة الرئيسية', value: function () { return Store.get('bg_mode') === 'live' ? 'صفحة Mawaqit' : 'لوحة الأوقات'; },
                sub: function () { return Store.get('bg_mode') === 'live' ? 'قد يمنع الموقع عرضها داخل التطبيق' : 'لوحة متحركة مدمجة بأوقات المسجد'; },
                act: function () { Store.set('bg_mode', Store.get('bg_mode') === 'live' ? 'own' : 'live'); UI.placeAll(); loadPage(); }},
            num('إعادة تحميل صفحة Mawaqit كل', 'reload_h', 1, 24, 1, ' س', back, null, 'عند اختيار «صفحة Mawaqit» فقط'),
            sec('خلفية الصور (على لوحة الأوقات)'),
            tog('صورة خلفية تتبدّل', 'photo_on', function () { photoTick(Date.now(), true); }, 'بدل السماء المتحركة'),
            {label: 'مصدر الصور', go: true, value: function () {
                return (PHOTO_SRC.filter(function (x) { return x[0] === Store.get('photo_src'); })[0] || PHOTO_SRC[0])[1];
            }, act: function () {
                Menu.choice('مصدر الصور', PHOTO_SRC.map(function (x) { return x[1]; }),
                    PHOTO_SRC.map(function (x) { return x[0]; }).indexOf(Store.get('photo_src')), function (i) {
                        Store.set('photo_src', PHOTO_SRC[i][0]);
                        if (PHOTO_SRC[i][0] === 'links' && !Store.get('photo_links')) { editPhotoLinks(back); return; }
                        photoTick(Date.now(), true); back();
                    }, back);
            }},
            {label: 'روابط صوري', sub: 'روابط https لصور، مفصولة بمسافة أو فاصلة', go: true,
                value: function () { var n = String(Store.get('photo_links') || '').split(/[\s,;]+/).filter(function (x) { return /^https?:/.test(x); }).length; return n ? n + ' رابط' : 'لا شيء'; },
                act: function () { editPhotoLinks(back); }},
            num('تتبدّل الصورة كل', 'photo_min', 5, 720, 5, ' د', back),
            num('تعتيم الصورة', 'photo_dim', 0, 85, 5, '%', back, function () { UI.photoState(Store.get('photo_on') && Store.get('bg_mode') !== 'live'); },
                'حتى تبقى الأوقات واضحة'),
            {label: 'صورة جديدة الآن', act: function () { if (Store.get('photo_on')) { photoTick(Date.now(), true); UI.bubble('جاري تحميل صورة…', 3000); } else UI.bubble('فعّل «صورة خلفية تتبدّل» أولاً', 3000); }},
            sec('البطاقات'),
            tog('الشروق والجمعة بجانب الساعة', 'b_side', null, 'الشروق يمين الساعة، والجمعة يسارها'),
            tog('الساعة والتاريخ', 'clock_on', UI.clock),
            tog('اسم الجهاز بأعلى الشاشة', 'dev_name', UI.devName),
            posRow('clock', 'الساعة', back),
            tog('بطاقة القمر', 'moon_on', function () { UI.moon(true); }),
            posRow('moon', 'القمر', back),
            num('حجم القمر', 'moon_size', 40, 250, 10, '%', back, function () { UI.moon(true); }),
            num('توهّج القمر', 'moon_glow', 0, 100, 5, '%', back, function () { UI.moon(true); }),
            sec('عام'),
            num('حجم البطاقات', 'ui_size', 60, 160, 5, '%', back, UI.placeAll),
            tog('صوت خفيف عند ضغط أزرار الريموت', 'sounds_click')
        ], showSettings);
    }

    function editPhotoLinks(back) {
        Menu.text('روابط الصور', Store.get('photo_links') || 'https://', function (v) {
            Store.set('photo_links', v === 'https://' ? '' : v);
            if (Store.get('photo_src') === 'links') photoTick(Date.now(), true);
            back();
        }, back, 'مثال: https://example.com/1.jpg https://example.com/2.jpg');
    }

    var THEMES = [['auto', 'تلقائي حسب وقت الصلاة'], ['fajr', 'الفجر'], ['dhuhr', 'الظهر'], ['maghrib', 'المغرب'], ['night', 'الليل'], ['off', 'كلاسيكي (ذهبي)']];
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
        Menu.open('المظهر والخطوط', [
            sec('الألوان'),
            {label: 'ألوان اللوحة', go: true, value: function () { return themeName(Store.get('theme_mode')); },
                sub: 'تلقائي: فجر وردي، ظهر مشمس، مغرب برتقالي، ليل فضي', act: function () {
                    Menu.choice('ألوان اللوحة', THEMES.map(function (x) { return x[1]; }),
                        THEMES.map(function (x) { return x[0]; }).indexOf(Store.get('theme_mode')), function (i) {
                            Store.set('theme_mode', THEMES[i][0]); if (UI.b) UI.board(st.pd); back();
                        }, back);
                }},
            sec('الصلاة القادمة'),
            tog('حلقة العدّ التنازلي', 'ring_on', function () { if (UI.b) UI.board(st.pd); }, 'دائرة تتناقص حتى الأذان بدل الشريط'),
            sec('الخطوط'),
            pickFont('خط الأسماء والنصوص', 'font_names', UI.FONTS_N),
            pickFont('خط الأرقام والساعة', 'font_digits', UI.FONTS_D),
            sec('الحركة'),
            tog('انتقالات ناعمة بين الشاشات', 'anim_on', UI.look, 'ظهور واختفاء تدريجي للقوائم والأذان والقرآن'),
            sec('قائمة الإعدادات'),
            tog('قائمة طولية على اليمين', 'menu_side', function () { Menu.side(); }, 'الشاشة الرئيسية تصغر لليسار فلا تغطي القائمة أوقات الصلاة'),
            sec('شريط التطبيقات (سهم من الشاشة الرئيسية)'),
            tog('شريط التطبيقات طولي على اليمين', 'strip_side', null, 'بدل الصف السفلي الذي يغطي أوقات الصلاة؛ الشاشة الرئيسية تصغر قليلاً لليسار')
        ], showSettings);
    }

    /** Ramadan: Imsak and Iftar on the board, countdown to Iftar / Imsak. */
    function showRamadan() {
        var back = showRamadan;
        var MODES = [['auto', 'تلقائي في رمضان'], ['on', 'ظاهر دائماً (معاينة)'], ['off', 'متوقف']];
        Menu.open('وضع رمضان', [
            {label: 'وضع رمضان', go: true, value: function () {
                return (MODES.filter(function (x) { return x[0] === Store.get('ram_mode'); })[0] || MODES[0])[1];
            }, sub: 'يبدأ من مغرب آخر يوم في شعبان وينتهي بمغرب آخر يوم في رمضان', act: function () {
                Menu.choice('وضع رمضان', MODES.map(function (x) { return x[1]; }), MODES.map(function (x) { return x[0]; }).indexOf(Store.get('ram_mode')),
                    function (i) { Store.set('ram_mode', MODES[i][0]); if (UI.b) UI.board(st.pd); back(); }, back);
            }},
            num('الإمساك قبل الفجر بـ', 'ram_imsak', 0, 30, 1, ' د', back, function () { if (UI.b) UI.board(st.pd); },
                st.pd && st.pd.imsakMin ? 'المسجد يحدّده بـ ' + st.pd.imsakMin + ' د (يُستخدم بدل هذا)' : 'المسجد لا يحدّده، فيُستخدم هذا الرقم'),
            {info: true, label: function () {
                var r = st.pd && st.pd.times ? MHCore.ramadanTimes(st.pd.times, App.imsakMin()) : null;
                return r ? 'اليوم:  الإمساك ' + MHCore.hm(r.imsak) + '   •   الإفطار ' + MHCore.hm(r.iftar)
                    + '\nعلى اللوحة: الإمساك فوق بطاقة الفجر، الإفطار فوق بطاقة المغرب، والعدّ للإفطار أو للإمساك في الشريط.' : 'بانتظار أوقات الصلاة';
            }}
        ], showSettings);
    }

    function showCountdown() {
        var back = showCountdown;
        var items = [
            sec('العدّادات'),
            tog('بطاقة العدّادات', 'cd_on', null, 'الباقي على رمضان والعيد والمناسبات'),
            posRow('cd', 'العدّادات', back),
            tog('رمضان', 'cd_ramadan'), tog('عيد الفطر', 'cd_fitr'), tog('عيد الأضحى', 'cd_adha'),
            tog('باقي للفجر', 'cd_fajr'), tog('باقي للمغرب', 'cd_maghrib'),
            tog('الفجر والمغرب في رمضان فقط', 'cd_pray_ramadan'),
            sec('المناسبات الهجرية'),
            tog('صفوف المناسبات الهجرية', 'occ_rows'),
            num('تظهر المناسبة قبلها بـ', 'occ_win', 1, 60, 1, ' يوم', back)
        ];
        D.OCC.forEach(function (o) { items.push(tog(o[1].replace('باقي على ', ''), 'occ_' + o[0])); });
        items.push(tog('الأيام البيض', 'occ_white'));
        items.push(sec('التذكير'));
        items.push(tog('تذكير مساء اليوم السابق', 'occ_rem', null, 'بعد المغرب'));
        items.push(tog('تذكير صيام الاثنين والخميس', 'occ_monthu'));
        items.push(sec('التاريخ والمناسبات الخاصة'));
        items.push({label: 'تصحيح التاريخ الهجري', go: true, value: function () {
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
            items.push({label: 'حذف: ' + e.t, danger: true, value: new Date(e.ts).toLocaleDateString(), act: function () {
                Store.set('cd_events', Store.get('cd_events').filter(function (x) { return x.id !== e.id; }));
                back();
            }});
        });
        Menu.open('العدّادات والمناسبات', items, showSettings);
    }

    function showSaver() {
        var back = showSaver;
        Menu.open('حماية الشاشة والتعتيم الليلي', [
            sec('إذا لم يُضغط أي زر في الريموت (0 = معطّل)'),
            num('إخفاء البطاقات بعد', 'st_0', 0, 120, 1, ' د', back),
            num('تعتيم الشاشة بعد', 'st_1', 0, 120, 1, ' د', back),
            num('شاشة سوداء بعد', 'st_2', 0, 240, 1, ' د', back, null, 'الأذان يعمل خلفها، ولا تعتيم من 5 د قبل الأذان إلى 20 د بعده'),
            tog('تحريك المحتوى قليلاً كل دقيقة', 'shift_on', null, 'يحمي الشاشة من بقاء أثر الصورة الثابتة'),
            sec('التعتيم الليلي'),
            tog('تعتيم الشاشة ليلاً', 'nd_on', null, 'من بعد العشاء إلى قبل الفجر'),
            num('مقدار التعتيم', 'nd_level', 10, 90, 5, '%', back),
            num('يبدأ بعد أذان العشاء بـ', 'nd_after', 0, 360, 10, ' د', back),
            num('ينتهي قبل أذان الفجر بـ', 'nd_before', 0, 240, 10, ' د', back),
            num('ضغطة زر تلغي التعتيم لمدّة', 'nd_lift', 1, 60, 1, ' د', back)
        ], showSettings);
    }

    function showWeather() {
        var back = showWeather;
        Menu.open('الطقس والموقع', [
            tog('بطاقة الطقس', 'w_on', function () { UI.weather(st.weather); }),
            posRow('weather', 'الطقس', back),
            tog('وقت آخر تحديث على البطاقة', 'w_age', function () { UI.weather(st.weather); }),
            {label: 'الموقع', go: true, value: function () {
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
            var tomorrowDate = new Date();
            tomorrowDate.setDate(tomorrowDate.getDate() + 1);
            var tomorrowPd = App.prayerForDate ? App.prayerForDate(tomorrowDate) : null;
            var u = C.upcoming(pd.times, 31, Date.now(), tomorrowPd && tomorrowPd.times);
            if (u) txt += '\nالقادمة: ' + UI.prayerName(u.idx, u.at) + ' بعد ' + C.remaining(u.at, false);
        } else txt = 'أوقات الصلاة غير معروفة بعد. تحقق من الإنترنت ومن رابط صفحة المسجد.';
        txt += '\n\nالأذان: ' + (Store.get('adhan_on') ? 'مفعّل' : 'متوقف') + '  •  الإقامة: ' + (Store.get('iq_on') ? 'مفعّلة' : 'متوقفة');
        txt += '\nفتح تلقائي وقت الأذان: ' + (Store.get('adhan_autoopen') ? (TV.tizen ? 'مفعّل (منبّه Tizen)' : 'على التلفزيون فقط') : 'متوقف');
        if (Store.cacheGet('ready')) txt += '\nالتجهيز المسبق للأذان: ' + Store.cacheGet('ready');
        if (Store.cacheGet('adhanAt')) txt += '\nآخر أذان: ' + Store.cacheGet('adhanAt');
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
                var mosque = Store.get('url');
                Store.apply(b.s);
                if (!Store.get('url') && mosque) Store.set('url', mosque);
                UI.placeAll(); loadPage(); fetchPrayer(); scheduleAlarms(); UI.bubble('تمت الاستعادة'); back();
            }},
            {label: 'إعادة كل الإعدادات للوضع الافتراضي', danger: true, act: function () {
                Menu.open('تأكيد', [{label: 'نعم، أعد الضبط', act: function () {
                    var mosque = Store.get('url');
                    Store.reset();
                    Store.set('url', mosque);                  // the mosque stays, like on Android
                    UI.placeAll(); loadPage(); fetchPrayer(); scheduleAlarms(); Menu.close(); UI.bubble('تمت إعادة الضبط');
                }}, {label: 'إلغاء', act: back}], back, 1);
            }},
            {label: 'نسخة تلقائية تُحفظ كل يوم.', info: true}
        ], showSettings);
    }

    // ---------------------------------------------------------------- phone remote and settings sync (sync.js)
    function showSync() {
        var back = showSync;
        var c = Sync.cfg();
        var items = [
            {label: 'الحالة', value: function () { return Sync.configured() ? Sync.status() : (c.repo ? 'متوقفة' : 'غير مربوط'); }},
            {label: 'ربط بالجوال (رمز QR)', sub: 'امسح الرمز بكاميرا الجوال، وصفحة التحكم ترسل المستودع والمفتاح مشفّرين للتلفاز', go: true, act: showPair}
        ];
        if (c.repo) {
            items.push(
                {label: 'المزامنة والأوامر', sub: 'المستودع ' + c.repo, sw: function () { return Sync.cfg().on; }, act: function () {
                    Sync.set('on', !Sync.cfg().on); Sync.start(); Menu.refresh();
                }},
                {label: 'هذا التلفاز يستقبل فقط', sub: 'يأخذ الإعدادات المشتركة ولا يرسل تغييراته', sw: function () { return Sync.cfg().recv; }, act: function () {
                    Sync.set('recv', !Sync.cfg().recv); Menu.refresh();
                }},
                {label: 'مزامنة الآن', act: function () {
                    UI.bubble('جاري المزامنة…', 0);
                    Sync.now(function () { UI.bubble(Sync.status(), 4000); Menu.refresh(); });
                }},
                {label: 'اسم هذا التلفاز', sub: 'يظهر في صفحة التحكم، ويمكن توجيه الأوامر له باسمه', value: Sync.deviceName(), go: true, act: function () {
                    Menu.text('اسم هذا التلفاز', Sync.deviceName(), function (v) { Sync.set('name', v); back(); }, back);
                }},
                {label: 'فصل التلفاز وحذف المفتاح منه', danger: true, act: function () {
                    Menu.open('تأكيد', [{label: 'نعم، افصل', act: function () { Sync.forget(); UI.bubble('تم الفصل وحذف المفتاح من التلفاز'); back(); }},
                        {label: 'إلغاء', act: back}], back, 1);
                }}
            );
        }
        items.push({label: 'صفحة التحكم: ' + Sync.PANEL.replace('https://', '') + ' — منها: تجربة أذان، تشغيل سورة، إيقاف، رسالة على الشاشة، '
            + 'وتغيير أي إعداد. الأمر يصل خلال دقيقة تقريباً. إعدادات هذا التلفاز (الأحجام، المواقع، الصوت، زر الرجوع) لا تُزامن.', info: true});
        Menu.open('التحكم من الجوال والمزامنة', items, showSettings);
    }

    function showPair() {
        var box = $('qr'), done = false;
        var close = function () { Sync.pairStop(); UI.show(box, false); showSync(); };
        var p = Sync.pairStart(function (r) {
            done = true;
            UI.show(box, false);
            UI.bubble('✓ تم الربط مع ' + r.repo + ' — المزامنة تعمل الآن', 6000);
            showSync();
        }, function () { UI.show(box, false); UI.bubble('انتهت صلاحية الرمز — افتح الربط من جديد', 6000); showSync(); });
        $('qrCode').innerHTML = '';
        $('qrCode').appendChild(qrCanvas(p.url, 520));
        UI.show(box, true);
        Menu.open('ربط بالجوال', [
            {label: '1. امسح الرمز بكاميرا الجوال.', info: true},
            {label: '2. في الصفحة: اكتب المستودع الخاص (مثل Moh-F/mawaqit-sync) ومفتاح GitHub، إن لم يكونا محفوظين على الجوال.', info: true},
            {label: '3. اضغط «ربط التلفاز». يتصل التلفاز خلال ثوانٍ.', info: true},
            {label: 'الرمز صالح 15 دقيقة. المفتاح يُشفَّر على الجوال ولا يقرؤه إلا هذا التلفاز.', info: true},
            {label: 'إلغاء', act: close}
        ], close, 4);
        var watch = setInterval(function () {                           // menu closed some other way: stop waiting
            if (done || !Sync.pairing()) { clearInterval(watch); return; }
            if (!Menu.isOpen()) { clearInterval(watch); Sync.pairStop(); UI.show(box, false); }
        }, 1000);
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
        UI.bubble('⟳ وصلت إعدادات جديدة من «' + from + '»', 5000);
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
                afterSync(o, 'صفحة التحكم');
                break;
            }
            default:
        }
    }

    function showUpdate() {
        Menu.open('تحديث التطبيق', [
            {label: 'تحديث الآن', sub: Ota.status, act: function () { Menu.close(); Ota.now(UI.bubble); }},
            tog('تحديث تلقائي صامت', 'ota_auto', null, 'يُنزَّل فور توفره (فحص كل نصف ساعة)، ويبدأ حين لا يستخدم أحد التطبيق ولا يقترب أذان أو قراءة'),
            {label: 'الإعدادات والأوقات المحفوظة تبقى كما هي. إذا لم تعمل نسخة جديدة يرجع التطبيق وحده للنسخة المثبّتة.', info: true}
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
        Menu.info('حول Mawaqit Home', 'Mawaqit Home لتلفزيونات سامسونغ (Tizen)  •  الإصدار ' + VERSION
            + '\n\nالجهاز: ' + TV.model()
            + '\n\nالخصوصية: لا تحليلات ولا تتبّع. الإعدادات والسجل على التلفزيون فقط، إلا إذا ربطته بمستودع المزامنة الخاص بك.'
            + '\n\nالأوقات: صفحة Mawaqit الخاصة بمسجدك فقط (المحتوى لأصحابه)، بدون أي مصدر بديل. الطقس: Open-Meteo (CC BY 4.0). '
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

    function tick() {
        var now = Date.now(), d = new Date(now);
        UI.clock();
        if (Store.get('bg_mode') !== 'live') UI.board(st.pd);
        photoTick(now);
        UI.countdown(st.pd && st.pd.times);
        UI.pre(st.pd && st.pd.times, Player.busy() && !Player.quietPrep());
        if (now - lastMoon > 600000) { lastMoon = now; UI.moon(); }
        checkAdhan(now);
        checkAlarmTest(now);
        checkItems(now);
        quranNotice(now);
        checkAfterAzkar(now);
        occRemind(now);
        saverTick(now);
        if (now - lastShift > 60000) { lastShift = now; pixelShift(); }
        if (d.getDate() !== st.day) {                                   // new day: re-read times, back up settings
            if (st.day !== -1) { if (!parseToday()) fetchPrayer(); UI.moon(true); }
            st.day = d.getDate();
            var key = d.toDateString();
            if (lastBackup !== key) { lastBackup = key; Store.cachePut('autobackup', {at: now, s: Store.snapshot()}); }
        }
        netWatch(now);
        if (now - lastWeather > 600000) { lastWeather = now; fetchWeather(); }
        // hourly; every 2 min while there are no mosque times at all
        if (now - lastPrayerFetch > (st.pd ? 3600000 : 120000)) { lastPrayerFetch = now; fetchPrayer(); }
        if (now - lastBadge > 30000) { lastBadge = now; timesBadge(); }
        if (Store.get('bg_mode') === 'live' && now - st.pageLoadedAt > Store.get('reload_h') * 3600000 && !Player.busy()) loadPage();
        Ota.tick(now);                                  // last: getting here means the whole round worked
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
        prayerForDate: function (date) { return st.conf ? C.parseConf(st.conf, date) : null; },
        hijriAdj: function () {
            if (Store.get('hijri_auto') && st.pd && st.pd.hijriAdj !== null) return st.pd.hijriAdj;
            return Store.get('hijri_adj');
        },
        /** Ramadan mode is showing now (setting + Hijri date + Maghrib boundary). */
        ramadan: function () { return MHCore.ramadanNow(Store.get('ram_mode'), st.pd && st.pd.times, App.hijriAdj()); },
        imsakMin: function () { return st.pd && st.pd.imsakMin ? st.pd.imsakMin : Store.get('ram_imsak'); },
        quranText: quranText,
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
            applyStage(0);
            st.lastInput = Date.now();
            $('night').style.opacity = 0;
            st.nightLiftUntil = Date.now() + 60000;
        },
        /** Something else was on the TV: an alarm of ours brought the app forward. */
        byAlarm: function () { return st.alarmAt > 0 && Date.now() - st.alarmAt < 30 * 60000; },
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
                if (Player.busy()) return;
                if (to === C.AFTER.LAST) { TV.hide(); return; }
                if (document.hidden || Menu.isOpen()) return;        // the viewer went elsewhere: do not pull them away
                TV.launch(app.id, function () { UI.bubble('تعذّر فتح «' + app.name + '»', 6000); });
            }, shown ? 2200 : 800);
        }
    };
    root.App = App;

    /** The TV closed the app in the middle of a reading: go on at the same ayah. */
    function resumeReading() {
        var r = Player.cutOff(Date.now());
        if (!r || Player.busy() || Menu.isOpen()) return;
        Log.info('QURAN', 'going on with the reading that was cut off');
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
        UI.placeAll();
        var upd = Ota.start();
        if (upd && !upd.manual) st.lastInput = Math.min(Date.now(), upd.idle);   // silent: a dimmed screen stays dimmed
        if (upd && upd.manual) setTimeout(function () {
            UI.bubble(upd.ok ? 'تم التحديث إلى الإصدار ' + VERSION : 'لم يعمل الإصدار الجديد، ورجع التطبيق إلى ' + VERSION, 6000);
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
            if (document.hidden) { st.hiddenAt = Date.now(); TV.screenSaver(true); return; }
            TV.screenSaver(false);
            Log.info('APP', 'visible again');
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
            if (!Player.busy()) UI.bubble('لا يوجد اتصال بالإنترنت — بانتظار الشبكة…', 8000);   // the adhan plays from the TV anyway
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
        window.addEventListener('pagehide', function () { Player.closing(); });
        Sync.onApplied = afterSync;
        Sync.onCommand = runCommand;
        Sync.start();
        tick();
        setInterval(tick, 500);
    }

    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot); else boot();
})(this);
