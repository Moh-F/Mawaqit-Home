/*
 * Mawaqit Home for Samsung Tizen TV - pure logic (no DOM, no Tizen APIs).
 * Copyright (c) 2026 Moh-F. All rights reserved.
 * Runs in the TV and in Node (tests): see tizen/test/core.test.js
 */
(function (root) {
    'use strict';

    var T = typeof module !== 'undefined' && module.exports ? require('./i18n.js').T : root.T;
    var DAY = 86400000;

    function pad2(v) { return v < 10 ? '0' + v : String(v); }

    function hm(m) { m = ((m % 1440) + 1440) % 1440; return pad2(Math.floor(m / 60)) + ':' + pad2(m % 60); }

    /** "05:42" (or "5:42 AM"-free strings) -> minutes after midnight, or -1. */
    /** Arabic-Indic / Persian digits (from the TV keyboard) -> 0-9 */
    function latinDigits(s) {
        return String(s).replace(/[\u0660-\u0669]/g, function (c) { return String(c.charCodeAt(0) - 0x0660); })
            .replace(/[\u06F0-\u06F9]/g, function (c) { return String(c.charCodeAt(0) - 0x06F0); });
    }

    function parseHm(s) {
        if (typeof s !== 'string') return -1;
        var normalized = latinDigits(s);
        var m = /^\s*(\d{1,2}):(\d{2})\s*$/.exec(normalized);
        if (!m || m[0].length !== normalized.length) return -1;
        var h = +m[1], mi = +m[2];
        if (h > 23 || mi > 59) return -1;
        return h * 60 + mi;
    }

    /** The key of Mawaqit's page script (build/3109.*.js); if it changes, the app reads the new one from the page scripts. */
    var MW_KEY = 'k3Yq9vT2mW8xR4pL7nB1cZ6hJ0sD5fGa';

    /** The base64 text of <script id="screen-payload"> (desktop Mawaqit pages since 12-2026), or null. */
    function screenPayload(html) {
        var m = typeof html === 'string' && /id=["']screen-payload["'][^>]*>([^<]+)</.exec(html);
        return m ? m[1].replace(/\s+/g, '') : null;
    }

    /** Same as the page: atob, 16-byte salt, byte ^ salt[i % 16] ^ key[i % 32], UTF-8, JSON. Null on failure. */
    function decodePayload(b64, key) {
        try {
            var e = atob(b64), n = '';
            key = key || MW_KEY;
            if (e.length <= 16) return null;
            for (var s = 16; s < e.length; s++) {
                var o = s - 16;
                n += String.fromCharCode(e.charCodeAt(s) ^ e.charCodeAt(o % 16) ^ key.charCodeAt(o % key.length));
            }
            try { n = decodeURIComponent(escape(n)); } catch (x) { /* plain ASCII / escaped JSON */ }
            return JSON.parse(n);
        } catch (err) {
            return null;
        }
    }

    /** The decode key read from a Mawaqit page script, or null. */
    function payloadKey(js) {
        if (typeof js !== 'string' || js.indexOf('screen-payload') < 0) return null;
        var m = /["']([A-Za-z0-9]{32})["']/.exec(js);
        return m ? m[1] : null;
    }

    /** confData of a Mawaqit page: the "confData = {...}" literal (/m/ pages) or the obfuscated payload. Null if neither. */
    function extractConfData(html, key) {
        var lit = confLiteral(html);
        if (lit) return lit;
        var p = screenPayload(html);
        return p ? decodePayload(p, key) : null;
    }

    /** The JSON object literal that follows "confData =" in the Mawaqit page, or null. */
    function confLiteral(html) {
        if (typeof html !== 'string') return null;
        var i = html.search(/confData\s*=\s*\{/);
        if (i < 0) return null;
        i = html.indexOf('{', i);
        var depth = 0, inStr = false, q = '', esc = false;
        for (var j = i; j < html.length; j++) {
            var c = html.charAt(j);
            if (inStr) {
                if (esc) esc = false;
                else if (c === '\\') esc = true;
                else if (c === q) inStr = false;
                continue;
            }
            if (c === '"' || c === "'") { inStr = true; q = c; } else if (c === '{') depth++;
            else if (c === '}') {
                depth--;
                if (depth === 0) {
                    try { return JSON.parse(html.substring(i, j + 1)); } catch (e) { return null; }
                }
            }
        }
        return null;
    }

    /** Five prayer minutes [fajr, dhuhr, asr, maghrib, isha] from an array of 5 or 6 (with shuruq) strings. */
    function timesFromArray(a) {
        if (!a || (a.length !== 5 && a.length !== 6)) return null;
        // Validate every supplied value, including sunrise, in chronological order.
        if (a.length === 6) {
            var all = [];
            for (var j = 0; j < 6; j++) {
                all[j] = parseHm(a[j]);
                if (all[j] < 0 || (j && all[j] <= all[j - 1])) return null;
            }
        }
        var idx = a.length === 6 ? [0, 2, 3, 4, 5] : [0, 1, 2, 3, 4];
        var t = [];
        for (var i = 0; i < 5; i++) {
            t[i] = parseHm(a[idx[i]]);
            if (t[i] < 0) return null;
        }
        for (i = 1; i < 5; i++) if (t[i] <= t[i - 1]) return null;
        return t;
    }

    /** Same rule as MosqueTimes.samePage on Android: https, same site, same last path part (it names the mosque). */
    function samePage(configured, actual) {
        function parts(u) {
            var m = /^(https?):\/\/([^\/?#]+)([^?#]*)/i.exec(String(u || '').trim());
            return m && {
                https: m[1].toLowerCase() === 'https',
                site: m[2].toLowerCase().replace(/^www\./, '').replace(/:443$/, ''),
                slug: m[3].replace(/\/+$/, '').split('/').pop().toLowerCase()
            };
        }
        var a = parts(configured), b = parts(actual);
        return !!(a && b && b.https && a.site === b.site && a.slug && a.slug === b.slug);
    }

    /** Calendar entry for a date: conf.calendar[month0][day] (Mawaqit uses 1-based day keys). */
    function calEntry(cal, date) {
        if (!cal || !cal.length) return null;
        var m = cal[date.getMonth()];
        if (!m) return null;
        return m[String(date.getDate())] || m[date.getDate()] || null;
    }

    /**
     * The mosque's page in a text the user pasted (a link, or a shared message with one), or ''. The mobile (/m/) and
     * widget (/w/) pages become the full page. Same rule as MosqueTimes.mosqueUrl (Android) and docs/mosque.
     */
    function mosqueUrl(text) {
        var m = /(?:^|[^\w.\-])(?:(?:www|admin)\.)?mawaqit\.net\/(?:([a-z]{2})\/)?(?:[mw]\/)?([a-z0-9][a-z0-9\-]{2,})(?=$|[\s?#\/"'<>,;)])/i.exec(String(text || ''));
        if (!m || /^backoffice$/i.test(m[2])) return '';
        return 'https://mawaqit.net/' + (m[1] || 'ar').toLowerCase() + '/' + m[2].toLowerCase();
    }

    /**
     * Everything the app needs from Mawaqit's confData, for one date:
     * {times[5], shuruq, jumua, iqama[5] (absolute minutes or -1), name, lat, lon, hijriAdj}
     */
    function parseConf(conf, date) {
        if (!conf || typeof conf !== 'object') return null;
        date = date || new Date();
        // Only the mosque's calendar for this exact date. Never confData.times: the /m/ pages come from Cloudflare's
        // cache (26 days old seen on 12-16), so "times" can be weeks out of date.
        var times = null, shuruq = -1;
        var cal = calEntry(conf.calendar, date);
        if (cal) times = timesFromArray(cal);
        if (!times) return null;
        if (cal && cal.length === 6) shuruq = parseHm(cal[1]);
        var iq = [-1, -1, -1, -1, -1];
        var ic = calEntry(conf.iqamaCalendar, date);
        if (ic && ic.length >= 5) {
            for (var i = 0; i < 5; i++) {
                var v = String(ic[i]);
                var rel = /^\s*\+?\s*(\d{1,3})\s*$/.exec(v);
                if (rel && +rel[1] <= 600) iq[i] = times[i] + (+rel[1]);
                else if (parseHm(v) >= 0) iq[i] = parseHm(v);
            }
        }
        var lat = parseFloat(conf.latitude), lon = parseFloat(conf.longitude);
        return {
            times: times,
            shuruq: shuruq,
            jumua: parseHm(conf.jumua),
            iqama: iq,
            name: typeof conf.name === 'string' ? conf.name : '',
            lat: isFinite(lat) ? lat : null,
            lon: isFinite(lon) ? lon : null,
            hijriAdj: isFinite(parseInt(conf.hijriAdjustment, 10)) ? parseInt(conf.hijriAdjustment, 10) : null,
            imsakMin: parseInt(conf.imsakNbMinBeforeFajr, 10) > 0 ? parseInt(conf.imsakNbMinBeforeFajr, 10) : null
        };
    }

    // ---------------------------------------------------------------- Hijri (tabular, same as the Android app)

    function gregToHijri(date, adjDays) {
        var d = new Date(date.getFullYear(), date.getMonth(), date.getDate() + (adjDays || 0));
        var epochDay = Math.floor(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / DAY);
        var jd = epochDay + 2440588;
        var l = jd - 1948440 + 10632;
        var n = Math.floor((l - 1) / 10631);
        l = l - 10631 * n + 354;
        var j = Math.floor((10985 - l) / 5316) * Math.floor((50 * l) / 17719) + Math.floor(l / 5670) * Math.floor((43 * l) / 15238);
        l = l - Math.floor((30 - j) / 15) * Math.floor((17719 * j) / 50) - Math.floor(j / 16) * Math.floor((15238 * j) / 43) + 29;
        var m = Math.floor((24 * l) / 709);
        var dd = l - Math.floor((709 * m) / 24);
        var y = 30 * n + j - 30;
        return [y, m, dd];
    }

    /** Local midnight (ms) of a Hijri date. */
    function hijriToMillis(y, m, d, adjDays) {
        var jdn = d + Math.ceil(29.5 * (m - 1)) + (y - 1) * 354 + Math.floor((3 + 11 * y) / 30) + 1948440 - 1;
        var u = new Date((jdn - 2440588) * DAY);
        return new Date(u.getUTCFullYear(), u.getUTCMonth(), u.getUTCDate() - (adjDays || 0)).getTime();
    }

    /** Next Hijri month/day strictly in the future (ms). */
    function nextHijri(month, day, adjDays, now) {
        now = now || Date.now();
        var h = gregToHijri(new Date(now), adjDays);
        for (var y = h[0]; y <= h[0] + 2; y++) {
            var t = hijriToMillis(y, month, day, adjDays);
            if (t > now) return t;
        }
        return now;
    }

    function nextWhiteDays(adjDays, now) {
        now = now || Date.now();
        var h = gregToHijri(new Date(now), adjDays), y = h[0], m = h[1];
        for (var i = 0; i < 3; i++) {
            var t = hijriToMillis(y, m, 13, adjDays);
            if (t > now) return t;
            if (++m > 12) { m = 1; y++; }
        }
        return now;
    }

    // ---------------------------------------------------------------- prayers

    function atMinute(min, base) {
        var d = base ? new Date(base) : new Date();
        d.setHours(0, 0, 0, 0);
        return d.getTime() + min * 60000;
    }

    /** Next occurrence; after today's row, tomorrow's own dated row is mandatory. */
    function nextPrayer(times, idx, now, tomorrowTimes) {
        if (!times || idx < 0 || idx > 4) return 0;
        now = now || Date.now();
        var t = atMinute(times[idx], now);
        if (t > now) return t;
        if (!tomorrowTimes || tomorrowTimes[idx] === undefined || tomorrowTimes[idx] < 0) return 0;
        var d = new Date(now);
        d.setDate(d.getDate() + 1);
        return new Date(d.getFullYear(), d.getMonth(), d.getDate(),
            Math.floor(tomorrowTimes[idx] / 60), tomorrowTimes[idx] % 60, 0, 0).getTime();
    }

    /** {idx, at} of the next prayer among the mask; no same-day approximation for tomorrow. */
    function upcoming(times, mask, now, tomorrowTimes) {
        var best = null;
        if (!times) return null;
        if (mask === undefined) mask = 31;
        for (var k = 0; k < 5; k++) {
            if (!(mask & (1 << k))) continue;
            var t = nextPrayer(times, k, now, tomorrowTimes);
            if (t && (!best || t < best.at)) best = {idx: k, at: t};
        }
        return best;
    }

    /** "3 شهر  12 يوم\n05 ساعة ..." like the Android countdown card. */
    function remaining(target, full, now) {
        now = now || Date.now();
        if (target <= now) return '—';
        var months = 0, t = new Date(now);
        while (months < 24) {
            var t2 = new Date(t.getTime());
            t2.setMonth(t2.getMonth() + 1);
            if (t2.getTime() > target) break;
            t = t2;
            months++;
        }
        var ms = target - t.getTime();
        var days = Math.floor(ms / DAY), hrs = Math.floor(ms / 3600000) % 24, mins = Math.floor(ms / 60000) % 60,
            secs = Math.floor(ms / 1000) % 60;
        if (!full) return T('{0} ساعة  {1} دقيقة', pad2(days * 24 + hrs), pad2(mins));
        return T('{0}{1} يوم\n{2} ساعة  {3} دقيقة  {4} ثانية', months > 0 ? T('{0} شهر  ', months) : '', days, pad2(hrs), pad2(mins), pad2(secs));
    }

    function mmss(ms) {
        var s = Math.max(0, Math.ceil(ms / 1000));
        return pad2(Math.floor(s / 60)) + ':' + pad2(s % 60);
    }

    /** Which banner a prayer needs now: 'before' (within lead ms of it), 'at' (its first minute) or ''. done = {before, at}: given for. */
    function bannerDue(now, target, lead, done) {
        if (!target) return '';
        if (now >= target) return now < target + 60000 && done.at !== target ? 'at' : '';
        return now >= target - lead && done.before !== target ? 'before' : '';
    }

    /** "10 دقائق" with the right Arabic form, whole minutes rounded up. */
    function minsLabel(ms) {
        var m = Math.max(1, Math.ceil(ms / 60000));
        return m === 1 ? T('دقيقة واحدة') : m === 2 ? T('دقيقتين') : m <= 10 ? T('{0} دقائق', m) : T('{0} دقيقة', m);
    }

    /** Lead (ms) before a scheduled Quran / adhkar item at which the app comes to the front: 1 s .. 10 min, default 20 s. */
    function openLead(secs) {
        var s = secs === null || secs === undefined || secs === '' ? NaN : Math.round(+secs);
        if (isNaN(s)) s = 20;
        return Math.max(1, Math.min(600, s)) * 1000;
    }

    /** "20 ث", "2 د", "2 د 30 ث" */
    function secsLabel(secs) {
        var s = Math.max(0, Math.round(+secs) || 0);
        return s < 60 ? T('{0} ث', s) : T('{0} د{1}', Math.floor(s / 60), s % 60 ? T(' {0} ث', s % 60) : '');
    }

    /** Quiet window around adhan; each adjacent day must resolve its own Mawaqit row. */
    function nearAdhan(timesForDate, now, before, after) {
        if (typeof timesForDate !== 'function') return false;
        now = now || Date.now();
        before = (before === undefined ? 5 : before) * 60000;
        after = (after === undefined ? 20 : after) * 60000;
        var base = new Date(now);
        base.setHours(0, 0, 0, 0);
        for (var o = -1; o <= 1; o++) {
            var day = new Date(base.getTime());
            day.setDate(day.getDate() + o);
            var times = timesForDate(day);
            if (!times) continue;
            for (var k = 0; k < 5; k++) {
                var t = atMinute(times[k], day.getTime());
                if (now >= t - before && now <= t + after) return true;
            }
        }
        return false;
    }

    /** Night window uses yesterday's isha, today's fajr, or today's isha and tomorrow's fajr. */
    function inNight(timesForDate, nowDate, after, before) {
        if (typeof timesForDate !== 'function') return false;
        after = Math.max(0, after || 0) * 60000;
        before = Math.max(0, before || 0) * 60000;
        var now = nowDate.getTime(), today = new Date(now);
        today.setHours(0, 0, 0, 0);
        var current = timesForDate(today);
        if (!current) return false;
        var fajrLimit = atMinute(current[0], today.getTime()) - before;
        if (now < fajrLimit) {
            var yesterday = new Date(today.getTime());
            yesterday.setDate(yesterday.getDate() - 1);
            var previous = timesForDate(yesterday);
            if (!previous) return false;
            var previousIsha = atMinute(previous[4], yesterday.getTime()) + after;
            return now >= previousIsha && now < fajrLimit;
        }
        var ishaLimit = atMinute(current[4], today.getTime()) + after;
        var tomorrow = new Date(today.getTime());
        tomorrow.setDate(tomorrow.getDate() + 1);
        var next = timesForDate(tomorrow);
        if (!next) return false;
        var nextFajrLimit = atMinute(next[0], tomorrow.getTime()) - before;
        return now >= ishaLimit && now < nextFajrLimit;
    }

    /** Quran / adhkar schedule item -> minute of day (or -1). t: fix | pre | post */
    function itemMinute(o, times) {
        var t = o.t || 'fix';
        if (t === 'fix') return o.h || 0;
        if (!times) return -1;
        var p = Math.max(0, Math.min(4, o.p || 0));
        return ((times[p] + (t === 'pre' ? -(o.h || 0) : (o.h || 0))) % 1440 + 1440) % 1440;
    }

    /** Next fire time (ms) of an item within 8 days, honouring its day mask (bit0 = Sunday) and its first day (o.from). */
    function itemNext(o, timesForDate, now) {
        now = now || Date.now();
        var mask = o.d === undefined ? 127 : o.d;
        var firstDay = new Date(now);
        firstDay.setHours(0, 0, 0, 0);
        for (var i = 0; i < 8; i++) {
            var date = new Date(firstDay.getTime());
            date.setDate(firstDay.getDate() + i);
            var times = typeof timesForDate === 'function' ? timesForDate(date) : timesForDate;
            var m = itemMinute(o, times);
            if (m < 0) continue;
            var t = new Date(date.getFullYear(), date.getMonth(), date.getDate(),
                Math.floor(m / 60), m % 60, 0, 0).getTime();
            if (t <= now || (o.from && t < o.from)) continue;
            if (mask & (1 << date.getDay())) return t;
        }
        return 0;
    }

    // ---------------------------------------------------------------- moon

    var SYNODIC = 29.530588853;

    function moonAge(ms) {
        var jd = ms / DAY + 2440587.5;
        var d = (jd - 2451550.1) % SYNODIC;
        return d < 0 ? d + SYNODIC : d;
    }

    function moonPhaseName(age) {
        if (age < 1.0 || age >= 28.5) return T('محاق');
        if (age < 6.4) return T('هلال متزايد');
        if (age < 8.4) return T('تربيع أول');
        if (age < 13.8) return T('أحدب متزايد');
        if (age < 15.8) return T('بدر');
        if (age < 21.1) return T('أحدب متناقص');
        if (age < 23.1) return T('تربيع ثانٍ');
        return T('هلال متناقص');
    }

    /** Lit fraction 0..1 */
    function moonLit(age) { return (1 - Math.cos(2 * Math.PI * age / SYNODIC)) / 2; }

    /** Word-length-weighted index of the word being recited at fraction f of a recording. */
    function wordAt(words, f) {
        var total = 0, i;
        for (i = 0; i < words.length; i++) total += words[i].length + 1;
        var target = f * total, acc = 0;
        for (i = 0; i < words.length; i++) {
            acc += words[i].length + 1;
            if (acc > target) return i;
        }
        return words.length - 1;
    }

    function arDigits(n) {
        return String(n).replace(/[0-9]/g, function (d) { return '٠١٢٣٤٥٦٧٨٩'.charAt(+d); });
    }

    /** Lower case without marks, for comparing place names; "de" also writes ä ö ü as ae oe ue. */
    function foldName(s, de) {
        s = String(s || '').toLowerCase().replace(/ß/g, 'ss');
        if (de) s = s.replace(/ä/g, 'ae').replace(/ö/g, 'oe').replace(/ü/g, 'ue');
        return s.normalize ? s.normalize('NFD').replace(/[\u0300-\u036f]/g, '') : s;
    }

    /**
     * IP services return ASCII names ("Saarbrucken"); picks the real spelling ("Saarbrücken") from geocoder results:
     * the nearest result within about 50 km, the same name first. Nothing near: the name stays as it is.
     */
    function cityName(name, lat, lon, results) {
        var best = null, bestD = 1e9, n = foldName(name);
        (results || []).forEach(function (r) {
            var d = Math.abs(r.latitude - lat) + Math.abs(r.longitude - lon);
            if (!r.name || !(d < 0.5) || (r.feature_code && !/^PPL/.test(r.feature_code))) return;      // towns only, no airports
            if (foldName(r.name) !== n && foldName(r.name, true) !== n) d += 1;
            if (d < bestD) { bestD = d; best = r.name; }
        });
        return best || name;
    }

    function weatherKind(code, day) {
        if (code === 0 || code === 1) return day === false ? 'moon' : 'sun';
        if (code === 2) return day === false ? 'cloud' : 'partly';
        if (code === 3) return 'cloud';
        if (code === 45 || code === 48) return 'fog';
        if ((code >= 51 && code <= 57) || (code >= 80 && code <= 82)) return 'shower';
        if (code >= 61 && code <= 67) return 'rain';
        if ((code >= 71 && code <= 77) || code === 85 || code === 86) return 'snow';
        if (code >= 95) return 'storm';
        return 'cloud';
    }

    /**
     * Sky colour phase for the board: night, dawn, morning, day, golden (afternoon), sunset.
     * m = minute of day; shuruq may be -1 (then fajr + 90).
     */
    function skyPhase(times, shuruq, m) {
        if (!times) return 'day';
        var sh = shuruq >= 0 ? shuruq : times[0] + 90;
        if (m < times[0] || m >= times[4]) return 'night';
        if (m < sh + 20) return 'dawn';
        if (m < times[1]) return 'morning';
        if (m < times[2]) return 'day';
        if (m < times[3] - 35) return 'golden';
        if (m < times[3] + 30) return 'sunset';
        return 'night';
    }

    /** Prayer progress uses the previous/current/next dated mosque rows; missing rows stay unknown. */
    function prayerSpan(times, now, yesterdayTimes, tomorrowTimes) {
        now = now || Date.now();
        var u = upcoming(times, 31, now, tomorrowTimes);
        if (!u) return null;
        var today = new Date(now);
        today.setHours(0, 0, 0, 0);
        var yesterday = new Date(today.getTime());
        yesterday.setDate(yesterday.getDate() - 1);
        var prev = 0;
        var sets = [{times: yesterdayTimes, day: yesterday}, {times: times, day: today}];
        for (var s = 0; s < sets.length; s++) {
            if (!sets[s].times) continue;
            for (var k = 0; k < 5; k++) {
                var t = atMinute(sets[s].times[k], sets[s].day.getTime());
                if (t <= now && t > prev) prev = t;
            }
        }
        return {idx: u.idx, at: u.at, prev: prev, frac: prev ? Math.max(0, Math.min(1, (now - prev) / (u.at - prev))) : 0};
    }

    /** Board colour theme for a sky phase: fajr, dhuhr, maghrib or night. */
    function phaseTheme(ph) {
        return ph === 'dawn' ? 'fajr' : ph === 'sunset' ? 'maghrib' : ph === 'night' ? 'night' : 'dhuhr';
    }

    /** Sky phase shown by a fixed theme. */
    var THEME_SKY = {fajr: 'dawn', dhuhr: 'day', maghrib: 'sunset', night: 'night'};

    /**
     * Ramadan on the board: from the Maghrib before the 1st of Ramadan (the first suhoor) until the Maghrib
     * of its last day (Eid night). mode: auto | on (always, to preview) | off.
     */
    function ramadanNow(mode, times, adjDays, now) {
        if (mode === 'on') return true;
        if (mode === 'off' || !times) return false;
        now = now || Date.now();
        var d = new Date(now), m = d.getHours() * 60 + d.getMinutes();
        if (m >= times[3]) return gregToHijri(new Date(now + DAY), adjDays)[1] === 9;
        return gregToHijri(d, adjDays)[1] === 9;
    }

    /** Today's imsak/iftar; tomorrow's imsak countdown requires tomorrow's own mosque row. */
    function ramadanTimes(times, imsakMin, now, tomorrowTimes) {
        if (!times) return null;
        now = now || Date.now();
        var lead = Math.max(0, imsakMin || 0), im = times[0] - lead;
        var d = new Date(now), m = d.getHours() * 60 + d.getMinutes();
        var r = {imsak: (im + 1440) % 1440, iftar: times[3]};
        if (m >= im && m < times[3]) {
            r.next = 'iftar';
            r.at = atMinute(times[3], now);
        } else {
            r.next = 'imsak';
            if (m < im) r.at = atMinute(r.imsak, now);
            else if (tomorrowTimes && tomorrowTimes[0] >= 0) {
                var tomorrow = new Date(now);
                tomorrow.setDate(tomorrow.getDate() + 1);
                r.at = atMinute(tomorrowTimes[0] - lead, tomorrow.getTime());
            } else r.at = 0;
        }
        return r;
    }

    /** Bare letters: no BOM, diacritics, Quranic marks or tatweel, alef forms as one (to compare Quran text). */
    function bare(t) {
        return String(t || '').replace(/[\uFEFF\u200F\u200E\u064B-\u065F\u0670\u0640\u06D6-\u06ED]/g, '')
            .replace(/[\u0671\u0622\u0623\u0625]/g, '\u0627').replace(/\s+/g, ' ').trim();
    }

    /** Ayah 1 without the Bismillah the text source puts before it (the Bismillah is read as its own item). */
    function dropBasmala(t) {
        var w = String(t || '').replace(/^[\uFEFF\s]+/, '').split(/\s+/);
        if (w.length > 4 && bare(w.slice(0, 4).join(' ')) === 'بسم الله الرحمن الرحيم') return w.slice(4).join(' ');
        return String(t || '').replace(/^\uFEFF/, '');
    }

    /** Letters of an ayah without its diacritics (the reading time follows them, as on Android). */
    function letters(text) {
        return String(text || '').replace(/[\u064B-\u065F\u0670\u0640\u06D6-\u06ED\s]/g, '').length || 1;
    }

    /**
     * Reading time (seconds): lens[i] = known length of item i, lets[i] = its letters. Unknown items are estimated
     * from the seconds per letter of the known ones. {total, done, exact}: done = time read up to item i at pos.
     */
    function readEst(lens, lets, i, pos) {
        var kl = 0, ks = 0, n = lets.length, k;
        for (k = 0; k < n; k++) if (lens[k] > 0) { ks += lens[k]; kl += lets[k]; }
        var rate = kl ? ks / kl : 0.08, total = 0, done = 0, exact = true;
        for (k = 0; k < n; k++) {
            var l = lens[k] > 0 ? lens[k] : (exact = false, lets[k] * rate);
            total += l;
            if (k < i) done += l;
        }
        done += Math.max(0, pos || 0);
        return {total: total, done: Math.min(done, total), exact: exact};
    }

    /** "01:02:03" over an hour, else "02:03". */
    function hms(sec) {
        sec = Math.max(0, Math.round(sec));
        var h = Math.floor(sec / 3600);
        return (h ? pad2(h) + ':' : '') + pad2(Math.floor(sec / 60) % 60) + ':' + pad2(sec % 60);
    }

    /** Seconds a dhikr stays on screen when it is shown as text only (no sound): by its length, 8 to 45 s. */
    function textSecs(text) {
        var w = String(text || '').split(/\s+/).filter(function (x) { return x; }).length;
        return Math.max(8, Math.min(45, Math.round(4 + w * 0.7)));
    }

    /** Seconds a dhikr said c times stays on its page: time to read it, or c times its words, at most 90 s. */
    function dhikrSecs(text, c) {
        var w = String(text || '').split(/\s+/).filter(function (x) { return x; }).length;
        return Math.max(textSecs(text), Math.min(90, Math.round((c || 1) * Math.max(1.3, w * 0.45))));
    }

    /** End of prayer from the mosque's iqama only; missing iqama means no prayer-end event. */
    function prayerEnd(times, iqama, idx, at, src, iqMin, prayMin) {
        if (!times || !iqama || idx < 0 || idx > 4 || iqama[idx] < 0) return 0;
        var iq = atMinute(iqama[idx], at);
        if (iq < at) return 0;
        return iq + Math.max(1, prayMin || 0) * 60000;
    }

    // Where the screen goes when an event ends: "after_<event>" (events: adhan, iqama = iqama + prayer + its adhkar,
    // quran, azkar = morning / evening, sleep). Same numbers as AfterEvent.java; 1 (last app only if it was playing)
    // is Android only, a TV web app cannot tell whether another app was playing.
    var AFTER = {HOME: 0, LAST: 2, APP: 3};

    /** The mode in force: the chosen one, or (-1 = never chosen) what the settings before 1.20.0 did. */
    function afterMode(ev, chosen, adhanReturn, quranAfter) {
        if (chosen === AFTER.HOME || chosen === AFTER.LAST || chosen === AFTER.APP) return chosen;
        var adhan = ev === 'adhan' || ev === 'iqama';
        return adhanReturn && (adhan || quranAfter === 1) ? AFTER.LAST : AFTER.HOME;
    }

    /** What happens now. byAlarm: our alarm brought the app over another one; test: started by hand, no chosen app is opened. */
    function afterTarget(mode, byAlarm, hasApp, test) {
        if (mode === AFTER.LAST && byAlarm) return AFTER.LAST;
        if (mode === AFTER.APP && hasApp && !test) return AFTER.APP;
        return AFTER.HOME;
    }

    /** The event of an adhkar set. */
    function afterAzkarEvent(z) { return z === 'after' ? 'iqama' : z === 'sleep' ? 'sleep' : 'azkar'; }

    /**
     * Frame table of an MP3 file: {sr, spf, off} (off[i] = byte where frame i starts, the last entry = end of the
     * sound), or null for anything else. The info frame of the encoder (Xing / Info / VBRI) holds no sound: left out.
     */
    function mp3Map(b) {
        var BR1 = [0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320], BR2 = [0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160];
        var n = b.length, p = 0, sr = 0, spf = 0, off = [], h, x;
        var head = function (o) {
            if (o + 4 > n || b[o] !== 0xFF || (b[o + 1] & 0xE0) !== 0xE0) return null;
            var v = (b[o + 1] >> 3) & 3, br = b[o + 2] >> 4, s = (b[o + 2] >> 2) & 3;
            if (v === 1 || ((b[o + 1] >> 1) & 3) !== 1 || !br || br === 15 || s === 3) return null;      // MPEG 1 / 2 / 2.5, layer III
            var rate = [44100, 48000, 32000][s] >> (v === 3 ? 0 : v === 2 ? 1 : 2);
            return {v1: v === 3, sr: rate, mono: b[o + 3] >> 6 === 3,
                len: Math.floor((v === 3 ? 144 * BR1[br] : 72 * BR2[br]) * 1000 / rate) + ((b[o + 2] >> 1) & 1)};
        };
        if (n > 10 && b[0] === 0x49 && b[1] === 0x44 && b[2] === 0x33) p = 10 + (b[6] << 21 | b[7] << 14 | b[8] << 7 | b[9]);     // ID3v2 tag
        while (p + 4 <= n) {
            h = head(p);
            if (!h || (sr && h.sr !== sr) || (!sr && p + h.len < n && !head(p + h.len))) { p++; continue; }          // not a frame: look on
            if (p + h.len > n) break;                                                                               // cut off at the end
            if (!sr) {
                sr = h.sr; spf = h.v1 ? 1152 : 576;
                x = p + 4 + (h.v1 ? (h.mono ? 17 : 32) : (h.mono ? 9 : 17));
                var tag = String.fromCharCode(b[x], b[x + 1], b[x + 2], b[x + 3]), vbri = String.fromCharCode(b[p + 36], b[p + 37], b[p + 38], b[p + 39]);
                if (tag === 'Xing' || tag === 'Info' || vbri === 'VBRI') { p += h.len; continue; }
            }
            off.push(p);
            p += h.len;
            x = p;
        }
        if (off.length < 10) return null;
        off.push(x);
        return {sr: sr, spf: spf, off: off};
    }

    /** How many parts of about `secs` seconds the sound is decoded in (1 = in one go). */
    function mp3Parts(m, secs) { return Math.max(1, Math.round((m.off.length - 1) * m.spf / m.sr / secs)); }

    /**
     * Part k of n: the bytes from..to to decode, its length in seconds, and how much sound follows it (tail). A frame
     * borrows bits from the frames before it, so 12 frames ahead of the part are decoded too and not played.
     */
    function mp3Part(m, n, k) {
        var all = m.off.length - 1, a = Math.round(all * k / n), z = Math.round(all * (k + 1) / n), e = Math.min(all, z + 2), f = m.spf / m.sr;
        return {from: m.off[Math.max(0, a - 12)], to: m.off[e], frames: e - Math.max(0, a - 12), at: a * f, len: (z - a) * f, tail: (e - z) * f};
    }

    /**
     * The bytes of a part as an MP3 of its own (Uint8Array). An info frame with the number of frames comes first:
     * without it the decoder guesses the length from the bit rate and cuts a variable-bit-rate file short.
     */
    function mp3Slice(b, p) {
        var v1 = ((b[p.from + 1] >> 3) & 3) === 3, h2 = (b[p.from + 2] & 0x0C) | (v1 ? 0x50 : 0x80);                // 64 kbit/s, same sample rate
        var rate = [44100, 48000, 32000][(h2 >> 2) & 3] >> (v1 ? 0 : ((b[p.from + 1] >> 3) & 3) === 2 ? 1 : 2);
        var len = Math.floor((v1 ? 144 : 72) * 64000 / rate), mono = b[p.from + 3] >> 6 === 3;
        var o = new Uint8Array(len + p.to - p.from), x = 4 + (v1 ? (mono ? 17 : 32) : (mono ? 9 : 17));
        o[0] = 0xFF; o[1] = b[p.from + 1] | 1; o[2] = h2; o[3] = b[p.from + 3];
        [0x58, 0x69, 0x6E, 0x67, 0, 0, 0, 1, p.frames >>> 24, (p.frames >> 16) & 255, (p.frames >> 8) & 255, p.frames & 255].forEach(function (c, i) { o[x + i] = c; });   // "Xing", flags, frames
        o.set(b.subarray(p.from, p.to), len);
        return o;
    }

    var api = {
        AFTER: AFTER, afterMode: afterMode, afterTarget: afterTarget, afterAzkarEvent: afterAzkarEvent,
        mp3Slice: mp3Slice, mp3Map: mp3Map, mp3Parts: mp3Parts, mp3Part: mp3Part,
        phaseTheme: phaseTheme, THEME_SKY: THEME_SKY, ramadanNow: ramadanNow, ramadanTimes: ramadanTimes,
        skyPhase: skyPhase, prayerSpan: prayerSpan,
        DAY: DAY, pad2: pad2, hm: hm, parseHm: parseHm, extractConfData: extractConfData, MW_KEY: MW_KEY,
        screenPayload: screenPayload, decodePayload: decodePayload, payloadKey: payloadKey, timesFromArray: timesFromArray,
        parseConf: parseConf, samePage: samePage, mosqueUrl: mosqueUrl, gregToHijri: gregToHijri, hijriToMillis: hijriToMillis, nextHijri: nextHijri,
        nextWhiteDays: nextWhiteDays, atMinute: atMinute, nextPrayer: nextPrayer, upcoming: upcoming, remaining: remaining,
        mmss: mmss, latinDigits: latinDigits, nearAdhan: nearAdhan, inNight: inNight, itemMinute: itemMinute, itemNext: itemNext, openLead: openLead, bannerDue: bannerDue, minsLabel: minsLabel, secsLabel: secsLabel, moonAge: moonAge,
        moonPhaseName: moonPhaseName, moonLit: moonLit, SYNODIC: SYNODIC, wordAt: wordAt, arDigits: arDigits,
        weatherKind: weatherKind, cityName: cityName, letters: letters, bare: bare, dropBasmala: dropBasmala, readEst: readEst, hms: hms, textSecs: textSecs, dhikrSecs: dhikrSecs, prayerEnd: prayerEnd
    };
    if (typeof module !== 'undefined' && module.exports) module.exports = api;
    else root.MHCore = api;
})(this);
