// Unit tests for tizen/js/khatma.js (the same cases as KhatmaTest.java) - run: node tizen-test/khatma.test.js
'use strict';
var assert = require('assert'), fs = require('fs'), path = require('path');
var K = require('../tizen/js/khatma.js');
var A = JSON.parse(/MHData\.AYAHS = (\[[\d,\s]+\])/.exec(fs.readFileSync(path.join(__dirname, '../tizen/js/data.js'), 'utf8'))[1]);
var n = 0;
function t(name, fn) { fn(); n++; console.log('ok - ' + name); }
function day(d) { return new Date(2027, 1, d).getTime(); }
function at(d, m) { return new Date(2027, 1, d, Math.floor(m / 60), m % 60).getTime(); }

t('places: surah and ayah, page and juz of the Madinah mushaf', function () {
    assert.strictEqual(K.posOf(A, 114, 6), K.LAST);
    for (var i = 1; i <= K.LAST; i++) { var x = K.at(A, i); assert.strictEqual(K.posOf(A, x.s, x.a), i); }
    [[1, 1, 1], [2, 1, 2], [2, 142, 22], [3, 1, 50], [4, 1, 77], [18, 1, 293], [36, 1, 440], [67, 1, 562], [78, 1, 582], [112, 1, 604]].forEach(function (c) {
        assert.strictEqual(K.pageOf(K.posOf(A, c[0], c[1])), c[2], c.join());
    });
    assert.strictEqual(K.pageEnd(604), K.LAST);
    assert.deepStrictEqual(K.at(A, K.pageEnd(1)), {s: 1, a: 7});
    assert.deepStrictEqual(K.at(A, K.juzStart(2)), {s: 2, a: 142});
    assert.deepStrictEqual(K.at(A, K.juzStart(30)), {s: 78, a: 1});
    assert.strictEqual(K.juzOf(K.juzStart(15) - 1), 14);
});

/** Runs a khatma to its end; skip(day, reading) = that one is missed. -> {days, most: pages of the longest reading} */
function run(days, mins, catchUp, skip) {
    var pos = 1, most = 0, start = day(1);
    for (var d = 0; d < days * 4; d++) for (var k = 0; k < mins.length; k++) {
        if (skip && skip(d, k)) continue;
        var p = K.plan({pos: pos, start: start, days: days, catchUp: catchUp, mins: mins}, at(1 + d, mins[k]), mins[k]);
        assert.ok(p.to >= pos);
        most = Math.max(most, p.pages);
        pos = p.to + 1;
        if (pos > K.LAST) return {days: d + 1, most: most, last: k};
    }
    return null;
}

t('a khatma without a miss ends on its last day', function () {
    [[30, [700, 950, 1150]], [29, [300, 800, 900, 1000, 1200]], [30, [720]], [7, [600, 1200]], [3, [60]], [365, [1200]]].forEach(function (c) {
        var r = run(c[0], c[1], true);
        assert.strictEqual(r.days, c[0], JSON.stringify([c, r]));
        assert.strictEqual(r.last, c[1].length - 1);
        assert.strictEqual(r.most, Math.ceil(604 / (c[0] * c[1].length)));
    });
});

t('missed readings are spread over the rest, at most twice the usual amount', function () {
    var r = run(30, [700, 950, 1150], true, function (d) { return d >= 5 && d < 10; });
    assert.strictEqual(r.days, 30);
    assert.ok(r.most <= 14 && r.most > 7);
    r = run(30, [700], true, function (d) { return d < 25; });                 // the TV was off for 25 days
    assert.ok(r.days > 30 && r.most <= 42);
});

t('fixed amount: the end moves instead', function () {
    var r = run(30, [700], false, function (d) { return d < 5; });
    assert.strictEqual(r.most, 21);
    assert.strictEqual(r.days, 34);                                             // 29 readings of 21 pages
});

t('what the menu shows: end of the khatma, before it starts and when it slips', function () {
    var c = {pos: 1, start: day(8), days: 29, catchUp: true, mins: [700, 1150]};
    var p = K.plan(c, at(1, 1300));
    assert.strictEqual(p.pages, 11);
    assert.strictEqual(p.end, day(36));
    assert.strictEqual(p.late, false);
    p = K.plan({pos: 1, start: day(1), days: 10, catchUp: true, mins: [700]}, at(20, 700));
    assert.strictEqual(p.pages, 61);
    assert.strictEqual(p.late, true);
    assert.strictEqual(p.end, day(29));
    p = K.plan({pos: K.posOf(A, 112, 2), start: day(1), days: 10, catchUp: true, mins: [700]}, at(3, 100));
    assert.strictEqual(p.pages, 1);
    assert.strictEqual(p.to, K.LAST);
});

t('a reading over several surahs is read surah by surah', function () {
    var pos = K.posOf(A, 1, 3), to = K.posOf(A, 2, 5);
    assert.deepStrictEqual(K.part(A, pos, to), {s: 1, a: 3, b: 7});
    assert.deepStrictEqual(K.part(A, K.posOf(A, 2, 1), to), {s: 2, a: 1, b: 5});
});

console.log(n + ' tests passed');
