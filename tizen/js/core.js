/*
 * Mawaqit Home for Samsung Tizen TV - pure logic (no DOM, no Tizen APIs).
 * Copyright (c) 2026 Moh-F. All rights reserved.
 * Runs in the TV and in Node (tests): see tizen/test/core.test.js
 */
(function (root) {
    'use strict';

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
        var m = /^\s*(\d{1,2})\s*[:.\u066B\u060C,]\s*(\d{2})/.exec(latinDigits(s));
        if (!m) return -1;
        var h = +m[1], mi = +m[2];
        if (h > 23 || mi > 59) return -1;
        return h * 60 + mi;
    }

    /** The JSON object literal that follows "confData =" in the Mawaqit page, or null. */
    function extractConfData(html) {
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
        var idx = a.length === 6 ? [0, 2, 3, 4, 5] : [0, 1, 2, 3, 4];
        var t = [];
        for (var i = 0; i < 5; i++) {
            t[i] = parseHm(a[idx[i]]);
            if (t[i] < 0) return null;
        }
        for (i = 1; i < 5; i++) if (t[i] <= t[i - 1]) return null;
        return t;
    }

    /** Calendar entry for a date: conf.calendar[month0][day] (Mawaqit uses 1-based day keys). */
    function calEntry(cal, date) {
        if (!cal || !cal.length) return null;
        var m = cal[date.getMonth()];
        if (!m) return null;
        return m[String(date.getDate())] || m[date.getDate()] || null;
    }

    /**
     * Everything the app needs from Mawaqit's confData, for one date:
     * {times[5], shuruq, jumua, iqama[5] (absolute minutes or -1), name, lat, lon, hijriAdj}
     */
    function parseConf(conf, date) {
        if (!conf || typeof conf !== 'object') return null;
        date = date || new Date();
        var today = new Date();
        var sameDay = date.toDateString() === today.toDateString();
        var times = null, shuruq = -1;
        var cal = calEntry(conf.calendar, date);
        if (sameDay && conf.times) times = timesFromArray(conf.times);
        if (!times && cal) times = timesFromArray(cal);
        if (!times && conf.times) times = timesFromArray(conf.times);
        if (!times) return null;
        if (cal && cal.length === 6) shuruq = parseHm(cal[1]);
        if (shuruq < 0 && sameDay) shuruq = parseHm(conf.shuruq);
        var iq = [-1, -1, -1, -1, -1];
        var ic = calEntry(conf.iqamaCalendar, date);
        if (ic && ic.length >= 5) {
            for (var i = 0; i < 5; i++) {
                var v = String(ic[i]);
                var rel = /^\s*\+?\s*(\d{1,3})\s*$/.exec(v);
                if (rel) iq[i] = times[i] + (+rel[1]);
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

    /** Next occurrence (ms) of prayer idx given today's minutes. */
    function nextPrayer(times, idx, now) {
        if (!times) return 0;
        now = now || Date.now();
        var t = atMinute(times[idx], now);
        if (t <= now) t = atMinute(times[idx], now + DAY);
        return t;
    }

    /** {idx, at} of the next prayer among the mask (bit k = prayer k). */
    function upcoming(times, mask, now) {
        var best = null;
        if (!times) return null;
        if (mask === undefined) mask = 31;
        for (var k = 0; k < 5; k++) {
            if (!(mask & (1 << k))) continue;
            var t = nextPrayer(times, k, now);
            if (!best || t < best.at) best = {idx: k, at: t};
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
        if (!full) return pad2(days * 24 + hrs) + ' ساعة  ' + pad2(mins) + ' دقيقة';
        return (months > 0 ? months + ' شهر  ' : '') + days + ' يوم\n' + pad2(hrs) + ' ساعة  ' + pad2(mins) + ' دقيقة  ' + pad2(secs) + ' ثانية';
    }

    function mmss(ms) {
        var s = Math.max(0, Math.ceil(ms / 1000));
        return pad2(Math.floor(s / 60)) + ':' + pad2(s % 60);
    }

    /** Within the "quiet" window around any adhan (no dimming / black screen): 5 min before to 20 min after. */
    function nearAdhan(times, now, before, after) {
        if (!times) return false;
        now = now || Date.now();
        before = (before === undefined ? 5 : before) * 60000;
        after = (after === undefined ? 20 : after) * 60000;
        for (var k = 0; k < 5; k++) {
            for (var o = -1; o <= 1; o++) {
                var t = atMinute(times[k], now + o * DAY);
                if (now >= t - before && now <= t + after) return true;
            }
        }
        return false;
    }

    /** Night dimming window: from isha+after to fajr-before (minutes of day). */
    function inNight(times, nowDate, after, before) {
        if (!times) return false;
        var m = nowDate.getHours() * 60 + nowDate.getMinutes();
        var from = (times[4] + after) % 1440;
        var to = ((times[0] - before) % 1440 + 1440) % 1440;
        return from > to ? (m >= from || m < to) : (m >= from && m < to);
    }

    /** Quran / adhkar schedule item -> minute of day (or -1). t: fix | pre | post */
    function itemMinute(o, times) {
        var t = o.t || 'fix';
        if (t === 'fix') return o.h || 0;
        if (!times) return -1;
        var p = Math.max(0, Math.min(4, o.p || 0));
        return ((times[p] + (t === 'pre' ? -(o.h || 0) : (o.h || 0))) % 1440 + 1440) % 1440;
    }

    /** Next fire time (ms) of an item within 8 days, honouring its day mask (bit0 = Sunday). */
    function itemNext(o, times, now) {
        now = now || Date.now();
        var m = itemMinute(o, times);
        if (m < 0) return 0;
        var mask = o.d === undefined ? 127 : o.d;
        for (var i = 0; i < 8; i++) {
            var base = now + i * DAY;
            var t = atMinute(m, base);
            if (t <= now) continue;
            if (mask & (1 << new Date(t).getDay())) return t;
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
        if (age < 1.0 || age >= 28.5) return 'محاق';
        if (age < 6.4) return 'هلال متزايد';
        if (age < 8.4) return 'تربيع أول';
        if (age < 13.8) return 'أحدب متزايد';
        if (age < 15.8) return 'بدر';
        if (age < 21.1) return 'أحدب متناقص';
        if (age < 23.1) return 'تربيع ثانٍ';
        return 'هلال متناقص';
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

    /** {prev, next} prayer moments (ms) around now, for the progress bar. */
    function prayerSpan(times, now) {
        now = now || Date.now();
        var u = upcoming(times, 31, now);
        if (!u) return null;
        var prev = 0;
        for (var k = 0; k < 5; k++) {
            for (var o = -1; o <= 0; o++) {
                var t = atMinute(times[k], now + o * DAY);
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

    /** {imsak, iftar (minute of day), next: 'imsak'|'iftar', at (ms)}: what the fasting countdown points to. */
    function ramadanTimes(times, imsakMin, now) {
        if (!times) return null;
        now = now || Date.now();
        var im = times[0] - Math.max(0, imsakMin || 0), d = new Date(now), m = d.getHours() * 60 + d.getMinutes();
        var r = {imsak: (im + 1440) % 1440, iftar: times[3]};
        if (m >= im && m < times[3]) { r.next = 'iftar'; r.at = atMinute(times[3], now); }      // fasting: count to iftar
        else { r.next = 'imsak'; r.at = atMinute(r.imsak, now); if (r.at <= now) r.at = atMinute(r.imsak, now + DAY); }
        return r;
    }

    var api = {
        phaseTheme: phaseTheme, THEME_SKY: THEME_SKY, ramadanNow: ramadanNow, ramadanTimes: ramadanTimes,
        skyPhase: skyPhase, prayerSpan: prayerSpan,
        DAY: DAY, pad2: pad2, hm: hm, parseHm: parseHm, extractConfData: extractConfData, timesFromArray: timesFromArray,
        parseConf: parseConf, gregToHijri: gregToHijri, hijriToMillis: hijriToMillis, nextHijri: nextHijri,
        nextWhiteDays: nextWhiteDays, atMinute: atMinute, nextPrayer: nextPrayer, upcoming: upcoming, remaining: remaining,
        mmss: mmss, latinDigits: latinDigits, nearAdhan: nearAdhan, inNight: inNight, itemMinute: itemMinute, itemNext: itemNext, moonAge: moonAge,
        moonPhaseName: moonPhaseName, moonLit: moonLit, SYNODIC: SYNODIC, wordAt: wordAt, arDigits: arDigits,
        weatherKind: weatherKind
    };
    if (typeof module !== 'undefined' && module.exports) module.exports = api;
    else root.MHCore = api;
})(this);
