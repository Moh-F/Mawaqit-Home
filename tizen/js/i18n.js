/* Mawaqit Home TV - languages of the interface. Copyright (c) 2026 Moh-F. All rights reserved. */
/*
 * The Arabic text in the code is the key: T('أذان {0}', name). js/lang-<code>.js holds the other languages; a text
 * missing there falls back to English, then to the Arabic itself. Lists of names (surahs, months, reciters) are
 * registered once with I18N.table() and change in place; "context|text" keys tell apart equal words (the surah
 * الفجر is not the prayer الفجر). Quran, adhkar and du'a texts are never translated.
 * tizen-test/i18n.test.js fails for a text that is not wrapped or not translated.
 */
(function (root) {
    'use strict';
    var AR = /[\u0600-\u06FF]/;
    var NAMES = [['ar', 'العربية'], ['de', 'Deutsch'], ['en', 'English']];
    var RTL = {ar: 1};
    var dict = {}, lang = 'ar', cells = [];

    function lookup(s, code) {
        var d = dict[code];
        return d && Object.prototype.hasOwnProperty.call(d, s) ? d[s] : undefined;
    }

    function find(s) {
        if (lang === 'ar') return undefined;
        var v = lookup(s, lang);
        return v === undefined ? lookup(s, 'en') : v;
    }

    /** The text in the chosen language, with {0}, {1} … replaced by the further arguments. */
    function T(s) {
        var a = arguments, v = find(s);
        return String(v === undefined ? s : v).replace(/\{(\d)\}/g, function (m, i) { return +i + 1 < a.length ? String(a[+i + 1]) : m; });
    }

    function paint(c) {
        var v = c.ctx ? find(c.ctx + '|' + c.ar) : undefined;
        if (v === undefined) v = find(c.ar);
        c.obj[c.key] = v === undefined ? c.ar : v;
    }

    var I18N = {
        NAMES: NAMES,
        T: T,
        lang: function () { return lang; },
        rtl: function () { return !!RTL[lang]; },
        add: function (code, texts) {
            var d = dict[code] = dict[code] || {};
            for (var k in texts) if (texts.hasOwnProperty(k)) d[k] = texts[k];
        },
        /** Registers every Arabic text inside a list / object, so that a change of language changes it in place. */
        table: function (obj, ctx) {
            Object.keys(obj).forEach(function (k) {
                var v = obj[k];
                if (typeof v === 'string') {
                    if (!AR.test(v)) return;
                    var c = {obj: obj, key: k, ar: v, ctx: ctx};
                    cells.push(c);
                    paint(c);
                } else if (v && typeof v === 'object') I18N.table(v, ctx);
            });
            return obj;
        },
        /** Equal words with different meanings: ctx('hour', 'الساعة') looks up "hour|الساعة". */
        ctx: function (c, s) {
            var v = find(c + '|' + s);
            return v === undefined ? T(s) : v;
        },
        /** Marks a text that is translated later, where it is shown: throw new Error(I18N.key('…')) … T(e.message). */
        key: function (s) { return s; },
        /** 'auto' = the language of the TV; English when the app does not speak it. */
        resolve: function (want, device) {
            var known = NAMES.map(function (x) { return x[0]; });
            if (known.indexOf(want) >= 0) return want;
            var d = String(device || '').toLowerCase().split(/[-_.]/)[0];
            return known.indexOf(d) >= 0 ? d : 'en';
        },
        use: function (code) {
            lang = code;
            cells.forEach(paint);
        },
        /** Ayah numbers and counts beside them: ٤ in Arabic, 4 in the other languages. */
        digits: function (n) { return lang === 'ar' ? root.MHCore.arDigits(n) : String(n); },
        _: {dict: dict, cells: cells}
    };

    root.I18N = I18N;
    root.T = T;
    if (typeof module !== 'undefined' && module.exports) module.exports = I18N;
})(typeof window !== 'undefined' ? window : global);
