// Translation of the meanings (js/translation.js), with a fake QuranEnc.com - run: node tizen-test/translation.test.js
'use strict';
var assert = require('assert'), QTr = require('../tizen/js/translation.js');
var n = 0;
function t(name, fn) { fn(); n++; console.log('ok - ' + name); }

function sura(s, count, text) {
    var r = [];
    for (var i = 1; i <= count; i++) r.push({id: '1', sura: String(s), aya: String(i), arabic_text: 'x', translation: text + i, footnotes: i === 2 ? '[1] note' : ''});
    return {result: r};
}
function world() {
    var w = {now: 1e12, version: '1.1.6', asked: [], down: false, kept: {}, fails: [], answer: null};
    w.store = {cacheGet: function (k) { return w.kept[k] === undefined ? null : JSON.parse(w.kept[k]); },
        cachePut: function (k, v) { w.kept[k] = JSON.stringify(v); }, cacheDrop: function (k) { delete w.kept[k]; }};
    w.q = QTr.create(function (url, ok, fail) {
        w.asked.push(url.split('/v1/')[1]);
        if (w.down) return fail(new Error('timeout'));
        if (/list/.test(url)) return ok({translations: [{key: 'german_x', title: 'German - X', version: w.version, direction: 'ltr'}]});
        ok(w.answer || sura(+url.split('/').pop(), 3, 'v' + w.version + ' '));
    }, w.store, function () { return 3; }, {info: function () {}, fail: function (a, m) { w.fails.push(m); }}, function () { return w.now; });
    w.get = function (s) { var out; w.q.sura({k: 'german_x', l: 'de', t: 'German - X'}, s, function (x) { out = x; }); return out; };
    return w;
}

t('a surah comes with its version and is kept: the second time nothing is asked', function () {
    var w = world(), a = w.get(112);
    assert.deepStrictEqual([a.v, a.t, a.d, a.a[1]], ['1.1.6', 'German - X', 'ltr', {t: 'v1.1.6 2', f: 1}]);
    assert.strictEqual(a.a[0].f, 0);
    w.asked.length = 0;
    assert.deepStrictEqual(w.get(112), a);
    assert.deepStrictEqual(w.asked, []);
});

t('a new version replaces the kept text', function () {
    var w = world();
    w.get(112);
    w.version = '1.2.0'; w.now += 86400001;
    var a = w.get(112);
    assert.deepStrictEqual([a.v, a.a[0].t], ['1.2.0', 'v1.2.0 1']);
});

t('no network: the kept surah with its own version, others without a translation', function () {
    var w = world();
    w.get(112);
    w.down = true; w.now += 86400001;
    assert.strictEqual(w.get(112).v, '1.1.6');
    assert.strictEqual(w.get(113), null);
    assert.deepStrictEqual(w.fails, []);                    // a network error is not reported
});

t('a surah with missing or shifted ayahs is not shown', function () {
    var w = world();
    [sura(112, 2, 'a'), sura(113, 3, 'a'), {}, null].forEach(function (x) {
        w.answer = x || {result: null};
        assert.strictEqual(w.get(112), null);
    });
    w.answer = sura(112, 3, 'a');
    w.answer.result[1].aya = '3';
    assert.strictEqual(w.get(112), null);
    assert.strictEqual(w.fails.length, 5);
});

t('the TV keeps only the surahs used last', function () {
    assert.deepStrictEqual(QTr._.trim([{id: 'c', n: 60}, {id: 'b', n: 40}, {id: 'a', n: 1}], 100).map(function (x) { return x.id; }), ['c', 'b']);
    var w = world(), long = new Array(40000).join('x');
    for (var s = 1; s <= 5; s++) { w.answer = sura(s, 3, long); w.get(s); }          // 120,000 letters each
    assert.deepStrictEqual(Object.keys(w.kept).filter(function (k) { return /^tr\.german/.test(k); }).sort(), ['tr.german_x.4', 'tr.german_x.5']);
});

console.log(n + ' tests passed');
