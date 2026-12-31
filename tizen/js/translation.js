/* Mawaqit Home TV - translation of the meanings under the ayah. Copyright (c) 2026 Moh-F. All rights reserved. */
/*
 * The texts come from QuranEnc.com when they are needed and are shown under its terms: unchanged, with the name of the
 * translation, its version and the source on the screen, and always the latest version. They are never part of the app.
 * The list of a language names the current version (asked once a day); a surah kept on the TV from an older version is
 * loaded again. Without a network the kept surah is shown, and a surah that is not kept is simply read without it.
 */
(function (root) {
    'use strict';
    var API = 'https://quranenc.com/api/v1/', DAY = 86400000;
    var KEEP = 250000;                  // letters kept on the TV: localStorage is small and the app's updates need it too
    var LANGS = [['de', 'Deutsch'], ['en', 'English'], ['fr', 'Français'], ['es', 'Español'], ['it', 'Italiano'], ['tr', 'Türkçe'],
        ['nl', 'Nederlands'], ['bs', 'Bosanski'], ['sq', 'Shqip'], ['id', 'Bahasa Indonesia']];

    /** Answer of translations/list -> [{k: key, t: title, v: version, d: 'ltr' | 'rtl'}]. */
    function parseList(o) {
        return ((o && o.translations) || []).filter(function (x) { return x && /^[a-z0-9_]+$/.test(x.key) && x.title; }).map(function (x) {
            return {k: x.key, t: String(x.title), v: String(x.version || ''), d: x.direction === 'rtl' ? 'rtl' : 'ltr'};
        });
    }

    /** Answer of translation/sura -> [{t: text, f: 1 when it has footnotes}] by ayah, or null unless every ayah is there. */
    function parseSura(o, s, count) {
        var out = [], r = o && o.result;
        if (!r || r.length !== count) return null;
        for (var i = 0; i < count; i++) {
            if (+r[i].sura !== s || +r[i].aya !== i + 1 || typeof r[i].translation !== 'string') return null;
            out.push({t: r[i].translation, f: r[i].footnotes ? 1 : 0});
        }
        return out;
    }

    /** Which kept surahs stay (newest use first) so that all of them together stay under max letters. */
    function trim(index, max) {
        var sum = 0;
        return index.filter(function (x) { sum += x.n; return sum <= max; });
    }

    function create(json, store, ayahs, log, now) {
        var id = function (k, s) { return 'tr.' + k + '.' + s; };

        /** done(list, error): the list kept for less than a day, or a new one; the old one when the network is away. */
        function list(lang, done) {
            var c = store.cacheGet('trl.' + lang);
            if (c && now() - c.at >= 0 && now() - c.at < DAY) { done(c.l); return; }
            json(API + 'translations/list/' + lang, function (o) {
                var l = parseList(o);
                if (l.length) store.cachePut('trl.' + lang, {at: now(), l: l});
                done(l.length ? l : c ? c.l : []);
            }, function (e) { log.info('QURAN', 'translation list: ' + e.message); done(c ? c.l : []); });
        }

        function keep(k, s, v, a) {
            var n = a.reduce(function (sum, x) { return sum + x.t.length + 20; }, 0), was = store.cacheGet('tr.index') || [], me = id(k, s);
            var next = trim([{id: me, n: n}].concat(was.filter(function (x) { return x.id !== me; })), KEEP);
            was.forEach(function (x) { if (!next.some(function (y) { return y.id === x.id; })) store.cacheDrop(x.id); });
            store.cachePut('tr.index', next);
            if (next.length) store.cachePut(me, {v: v, a: a});
        }

        /** tr: {k, t, l} as chosen in the settings. done({a: texts by ayah, v: version, d: direction, t: title}) or done(null). */
        function sura(tr, s, done) {
            list(tr.l, function (l) {
                var info = l.filter(function (x) { return x.k === tr.k; })[0], c = store.cacheGet(id(tr.k, s));
                var give = function (a, v) { done({a: a, v: v, d: info ? info.d : 'ltr', t: info ? info.t : tr.t}); };
                if (c && (!info || c.v === info.v)) { keep(tr.k, s, c.v, c.a); give(c.a, c.v); return; }
                if (!info) { done(null); return; }              // without its version it may not be shown
                json(API + 'translation/sura/' + tr.k + '/' + s, function (o) {
                    var a = parseSura(o, s, ayahs(s));
                    if (a) { keep(tr.k, s, info.v, a); give(a, info.v); return; }
                    log.fail('QURAN', 'translation ' + tr.k + ' surah ' + s + ': unexpected answer');
                    done(null);
                }, function (e) { log.info('QURAN', 'translation: ' + e.message); if (c) give(c.a, c.v); else done(null); });
            });
        }
        return {list: list, sura: sura};
    }

    var QTr = {LANGS: LANGS, create: create, _: {parseList: parseList, parseSura: parseSura, trim: trim}};
    if (typeof module !== 'undefined' && module.exports) module.exports = QTr;
    root.QTr = QTr;
})(typeof window !== 'undefined' ? window : this);
