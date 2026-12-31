/* Unit tests of the MP3 decoder of the Quran player: node tizen-test/mp3.test.js */
'use strict';
var assert = require('assert'), fs = require('fs'), path = require('path');
var C = require('../tizen/js/core.js'), M = require('../tizen/js/mp3.js');
var count = 0;
function t(name, fn) { fn(); count++; console.log('ok - ' + name); }
function load(f) { return new Uint8Array(fs.readFileSync(path.join(__dirname, f))); }
function decode(b, m, from, to, d) {
    var mono = b[m.off[0] + 3] >> 6 === 3, l = new Float32Array((to - from) * m.spf), r = mono ? null : new Float32Array(l.length);
    d = d || new M.Decoder();
    d.reset();
    for (var i = from; i < to; i++) assert.strictEqual(d.frame(b, m.off[i], m.off[i + 1], l, r, (i - from) * m.spf), m.spf);
    return {l: l, r: r};
}
/** How much of x is the tone f: amplitude and the share of everything else. */
function tone(x, f, sr) {
    var a = 0, b = 0, e = 0, n = x.length, i, w = 2 * Math.PI * f / sr;
    for (i = 0; i < n; i++) { a += x[i] * Math.sin(w * i); b += x[i] * Math.cos(w * i); e += x[i] * x[i]; }
    var amp = 2 * Math.sqrt(a * a + b * b) / n;
    return {amp: amp, rest: Math.max(0, 1 - amp * amp / 2 / (e / n))};
}

// tone.mp3: left 1000 Hz at 0.5, right 440 Hz at 0.4 with short breaks (short blocks), joint stereo; the encoder takes 5% off
t('a tone comes out as that tone, left and right apart', function () {
    var b = load('tone.mp3'), m = C.mp3Map(b), n = m.off.length - 1, s = decode(b, m, 0, n);
    var l = tone(s.l.subarray(8820, 52920), 1000, 44100), r = tone(s.r.subarray(8820, 22050), 440, 44100);
    assert.ok(Math.abs(l.amp - 0.475) < 0.005 && l.rest < 0.001, JSON.stringify(l));
    assert.ok(Math.abs(r.amp - 0.38) < 0.005 && r.rest < 0.002, JSON.stringify(r));
});

t('a part decoded with 12 frames ahead of it is the same sound as in the whole (one decoder used again)', function () {
    ['tone.mp3', '../tizen/audio/Makkah.mp3'].forEach(function (f) {
        var b = load(f), m = C.mp3Map(b), whole = decode(b, m, 0, Math.min(300, m.off.length - 1)), d = new M.Decoder();
        [20, 31, 40].forEach(function (a) {
            var p = decode(b, m, a - 12, a + 10, d), worst = 0;
            for (var i = 0; i < 10 * m.spf; i++) worst = Math.max(worst, Math.abs(p.l[12 * m.spf + i] - whole.l[a * m.spf + i]));
            assert.ok(worst < 1e-4, f + ' from frame ' + a + ': ' + worst);
        });
    });
});

t('broken bytes: silence or noise, never an exception, and good frames after them are right again', function () {
    var b = load('tone.mp3'), m = C.mp3Map(b), n = m.off.length - 1, good = decode(b, m, 0, n), bad = new Uint8Array(b), i, seed = 7;
    for (var k = 10; k < 16; k++) for (i = m.off[k] + 4; i < m.off[k + 1]; i++) bad[i] = (seed = (seed * 1103515245 + 12345) & 0x7fffffff) >> 16;
    var s = decode(bad, m, 0, n), worst = 0;
    for (i = 24 * m.spf; i < 30 * m.spf; i++) worst = Math.max(worst, Math.abs(s.l[i] - good.l[i]));
    assert.ok(worst < 1e-4, String(worst));
});
console.log(count + ' tests passed');
