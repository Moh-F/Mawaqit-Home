/* Mawaqit Home TV - the khatma: the whole Quran, divided over a number of days. Copyright (c) 2026 Moh-F. All rights reserved. */
/*
 * Pure rules. The Android version (Khatma.java) will use the same ones, with the same tests. A place in the Quran is one number, 1 .. 6236
 * (Al-Fatiha 1 = 1). The Quran is divided by the 604 pages of the Madinah mushaf, so every reading ends at the end
 * of a page: remaining pages / remaining readings. A missed reading is spread over the ones that are left.
 */
(function (root) {
    'use strict';
    var DAY = 86400000, LAST = 6236, PAGES = 604;
    var MIN_PER_PAGE = 3;                                           // about 30 hours for the whole Quran at a measured pace

    // ayahs on each page of the Madinah mushaf (Hafs), and the first ayah of each juz
    // (numbers taken from "quran-meta", https://www.npmjs.com/package/quran-meta, MIT License)
    var PAGE_AYAHS = [
        7, 5, 11, 8, 5, 8, 11, 9, 4, 8, 7, 7, 5, 5, 8, 4, 7, 7, 7, 8, 7, 4, 8, 10, 6, 7, 5, 5, 4, 6, 6, 8, 5, 4, 5,
        6, 3, 4, 8, 3, 4, 4, 3, 5, 5, 5, 7, 1, 4, 9, 6, 7, 7, 8, 8, 7, 9, 9, 7, 6, 8, 9, 8, 7, 6, 11, 8, 8, 5, 4, 8,
        8, 7, 6, 8, 6, 6, 5, 3, 5, 4, 3, 7, 4, 7, 7, 8, 6, 9, 5, 7, 5, 3, 7, 4, 8, 8, 6, 7, 6, 7, 7, 8, 8, 5, 3, 3,
        4, 4, 4, 6, 8, 5, 5, 4, 5, 7, 7, 6, 6, 6, 7, 6, 8, 5, 5, 7, 8, 10, 9, 8, 9, 8, 7, 9, 5, 8, 9, 4, 7, 9, 8, 6,
        7, 6, 5, 4, 5, 6, 8, 11, 11, 8, 7, 6, 8, 6, 10, 6, 8, 6, 8, 9, 16, 10, 7, 6, 6, 6, 4, 4, 7, 8, 9, 8, 11, 8,
        8, 9, 8, 7, 5, 7, 9, 8, 6, 6, 7, 7, 6, 5, 5, 4, 7, 7, 7, 7, 4, 7, 7, 7, 6, 7, 5, 6, 5, 7, 6, 8, 6, 5, 8, 9,
        11, 8, 9, 8, 10, 9, 9, 8, 7, 7, 9, 9, 8, 8, 9, 9, 10, 7, 9, 11, 9, 10, 10, 8, 8, 7, 6, 9, 11, 6, 9, 8, 9, 8,
        8, 5, 8, 5, 10, 6, 8, 6, 5, 8, 6, 9, 9, 10, 15, 16, 20, 19, 20, 15, 8, 12, 8, 8, 12, 10, 8, 7, 8, 6, 9, 8, 8,
        10, 7, 10, 10, 11, 11, 9, 8, 9, 11, 10, 8, 11, 11, 5, 7, 7, 11, 8, 8, 13, 9, 14, 13, 11, 14, 13, 13, 13, 12,
        19, 15, 25, 14, 13, 12, 11, 11, 15, 12, 10, 10, 14, 11, 9, 13, 15, 9, 9, 11, 11, 5, 10, 8, 7, 8, 8, 9, 9, 8,
        6, 17, 10, 15, 17, 15, 15, 15, 14, 10, 10, 7, 4, 5, 7, 10, 5, 3, 5, 9, 9, 12, 11, 12, 12, 10, 19, 20, 21, 23,
        28, 25, 23, 24, 23, 21, 13, 9, 13, 9, 11, 8, 13, 12, 10, 8, 8, 7, 7, 8, 7, 9, 11, 7, 7, 10, 8, 9, 7, 8, 7, 7,
        11, 11, 10, 9, 8, 9, 9, 10, 11, 8, 9, 6, 11, 9, 10, 6, 9, 7, 8, 5, 8, 7, 4, 8, 11, 7, 7, 8, 9, 8, 9, 9, 8, 7,
        12, 8, 6, 13, 15, 13, 14, 16, 13, 24, 27, 25, 26, 24, 27, 29, 16, 10, 16, 19, 22, 10, 5, 11, 10, 9, 7, 9, 11,
        7, 8, 9, 9, 8, 7, 9, 9, 8, 11, 8, 11, 9, 9, 9, 8, 8, 10, 5, 7, 9, 13, 7, 12, 12, 11, 14, 13, 13, 16, 18, 21,
        20, 13, 9, 10, 10, 9, 6, 8, 7, 11, 8, 10, 9, 9, 6, 8, 5, 5, 7, 7, 15, 20, 16, 24, 21, 23, 17, 18, 26, 18, 24,
        21, 22, 22, 24, 27, 27, 34, 26, 23, 8, 7, 6, 5, 6, 5, 10, 4, 6, 7, 8, 5, 6, 7, 9, 8, 7, 7, 9, 9, 5, 7, 7, 5,
        12, 14, 19, 27, 18, 26, 28, 29, 15, 18, 13, 15, 19, 18, 30, 28, 26, 20, 25, 31, 30, 25, 31, 42, 29, 25, 28,
        27, 22, 32, 30, 23, 27, 29, 26, 27, 12, 18, 21, 17, 14, 14, 15
    ];
    var JUZ = [
        1, 149, 260, 386, 517, 641, 751, 900, 1042, 1201, 1328, 1479, 1649, 1803, 2030, 2215, 2484, 2674, 2876, 3215,
        3386, 3564, 3733, 4090, 4265, 4511, 4706, 5105, 5242, 5673
    ];
    var pageStart = [], p = 1;
    PAGE_AYAHS.forEach(function (n) { pageStart.push(p); p += n; });

    function clamp(v, a, b) { return Math.max(a, Math.min(b, Math.round(+v) || a)); }

    /** Number of the last entry of a rising list that is not after pos, counted from 1. */
    function rank(list, pos) {
        var lo = 0, hi = list.length - 1;
        while (lo < hi) { var m = (lo + hi + 1) >> 1; if (list[m] <= pos) lo = m; else hi = m - 1; }
        return lo + 1;
    }

    function pageOf(pos) { return rank(pageStart, clamp(pos, 1, LAST)); }
    function juzOf(pos) { return rank(JUZ, clamp(pos, 1, LAST)); }
    function juzStart(j) { return JUZ[clamp(j, 1, 30) - 1]; }
    function pageEnd(pg) { return pg >= PAGES ? LAST : pageStart[pg] - 1; }

    /** Surah and ayah -> place. ayahs = the ayah count of each surah. */
    function posOf(ayahs, s, a) {
        var x = 0;
        s = clamp(s, 1, 114);
        for (var i = 0; i < s - 1; i++) x += ayahs[i];
        return x + clamp(a, 1, ayahs[s - 1]);
    }

    /** Place -> {s, a}. */
    function at(ayahs, pos) {
        var s = 1;
        pos = clamp(pos, 1, LAST);
        while (pos > ayahs[s - 1]) { pos -= ayahs[s - 1]; s++; }
        return {s: s, a: pos};
    }

    function midnight(ms) { var d = new Date(ms); d.setHours(0, 0, 0, 0); return d.getTime(); }

    /** Whole days from one date to another (a day of 23 or 25 hours counts as one). */
    function dayDiff(from, to) { return Math.round((midnight(to) - midnight(from)) / DAY); }

    /**
     * Readings left in the plan, the one at minute `min` of today included (at least 1).
     * mins = minute of the day of each reading (-1 = not known yet), days = the last day of the plan minus today.
     */
    function readingsLeft(mins, min, days) {
        if (days < 0) return 1;
        return Math.max(1, mins.filter(function (m) { return m < 0 || m >= min; }).length + mins.length * days);
    }

    /** Pages per reading when nothing is missed. */
    function usual(perDay, days) { return Math.max(1, Math.ceil(PAGES / Math.max(1, perDay * days))); }

    /**
     * Pages of the next reading. catchUp: what was missed is spread over the readings that are left, but never more than
     * twice the usual amount (after a long pause the khatma then ends later); else always the usual amount.
     */
    function pagesNow(pos, left, late, base, catchUp) {
        var rem = PAGES - pageOf(pos) + 1;
        if (!catchUp || late) return Math.min(rem, base);
        return Math.min(rem, Math.max(1, Math.min(base * 2, Math.ceil(rem / left))));
    }

    /**
     * The whole plan as it stands: c = {pos, start, days, catchUp, mins}, now, min = minute of today of the reading that
     * is due (default: now). -> {pages, to: last ayah of this reading, end: day the khatma ends, late: the plan slips}
     */
    function plan(c, now, min) {
        var d = new Date(now), today = midnight(now), per = Math.max(1, c.mins.length);
        if (min === undefined) min = d.getHours() * 60 + d.getMinutes();
        var day = Math.max(today, c.start), lastDay = dayAfter(c.start, c.days - 1), left = dayDiff(day, lastDay);
        var mins = day > today ? c.mins.map(function () { return -1; }) : c.mins;
        var base = usual(per, c.days), n = readingsLeft(mins, min, left), pages = pagesNow(c.pos, n, left < 0, base, c.catchUp);
        var need = Math.ceil((PAGES - pageOf(c.pos) + 1) / pages), first = mins.filter(function (m) { return m < 0 || m >= min; }).length;
        var end = need <= first ? day : dayAfter(day, Math.ceil((need - first) / per));
        // while it catches up the amounts shrink as they go: then it ends on its last day, or before
        var slips = end > lastDay && (left < 0 || !c.catchUp || need > n);
        return {pages: pages, to: pageEnd(Math.min(PAGES, pageOf(c.pos) + pages - 1)), end: slips ? end : c.catchUp ? lastDay : end, late: slips};
    }

    function dayAfter(ms, n) { var d = new Date(midnight(ms)); d.setDate(d.getDate() + n); return d.getTime(); }

    /** The part of a reading (place pos .. to) that lies in one surah: {s, a, b}. */
    function part(ayahs, pos, to) {
        var x = at(ayahs, pos), end = posOf(ayahs, x.s, ayahs[x.s - 1]);
        return {s: x.s, a: x.a, b: x.a + Math.min(to, end) - pos};
    }

    var api = {LAST: LAST, PAGES: PAGES, MIN_PER_PAGE: MIN_PER_PAGE, pageOf: pageOf, juzOf: juzOf, juzStart: juzStart, pageEnd: pageEnd, posOf: posOf, at: at,
        midnight: midnight, dayDiff: dayDiff, dayAfter: dayAfter, readingsLeft: readingsLeft, usual: usual, pagesNow: pagesNow, plan: plan, part: part};
    if (typeof module !== 'undefined' && module.exports) module.exports = api;
    else root.Khatma = api;
})(this);
