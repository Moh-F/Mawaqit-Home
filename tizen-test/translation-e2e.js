// Translation of the meanings on the Quran screen and in the settings. All network calls are faked.
// Run: node tizen-test/translation-e2e.js [picture folder [arabic.json translation.json]]   (needs Playwright + Chromium)
// The two files ({"quran": [{chapter, verse, text}]}) put real texts of al-Baqarah 282 on the pictures.
'use strict';
var path = require('path'), fs = require('fs'), http = require('http');
var chromium = require('playwright').chromium;
var ROOT = path.join(__dirname, '..', 'tizen'), OUT = process.argv[2];
var server = http.createServer(function (q, r) {
    var p = path.join(ROOT, decodeURIComponent(q.url.split('?')[0]));
    if (!fs.existsSync(p) || fs.statSync(p).isDirectory()) { r.writeHead(404); r.end(); return; }
    r.writeHead(200, {'Content-Type': {'.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8'}[path.extname(p)] || 'application/octet-stream'});
    r.end(fs.readFileSync(p));
});
var real = [3, 4].map(function (i) { return process.argv[i] ? JSON.parse(fs.readFileSync(process.argv[i], 'utf8')).quran : null; });
function text(i, s, n, filler) {
    var hit = real[i] && real[i].filter(function (x) { return x.chapter === s && x.verse === n; })[0];
    return hit ? hit.text : new Array(s === 2 && n === 282 ? (i ? 230 : 129) : 6).join(filler).trim();
}
var mp3 = fs.readFileSync(path.join(ROOT, 'audio', 'Madinah_1.mp3'));

server.listen(0, async function () {
    var base = 'http://127.0.0.1:' + server.address().port + '/index.html', failed = 0, slow = null, down = false;
    var check = function (c, m) { console.log((c ? 'ok - ' : 'FAIL: ') + m); if (!c) failed++; };
    var browser = await chromium.launch(), cx = await browser.newContext({viewport: {width: 1920, height: 1080}}), p = await cx.newPage();
    var errors = [];
    p.on('pageerror', function (e) { errors.push(String(e)); });
    var send = function (route, o) { return route.fulfill({headers: {'Access-Control-Allow-Origin': '*'}, contentType: 'application/json', body: JSON.stringify(o)}).catch(function () {}); };
    await cx.route(function (u) { return u.hostname !== '127.0.0.1'; }, async function (route) {
        var u = route.request().url(), m;
        if (/quranenc\.com/.test(u) && down) return route.abort();
        if (/translations\/list\/de/.test(u)) return send(route, {translations: [{key: 'german_one', title: 'Deutsch - Eins', version: '1.0.16', direction: 'ltr'}, {key: 'german_two', title: 'Deutsch - Zwei', version: '1.1.6', direction: 'ltr'}]});
        if ((m = /translation\/sura\/german_two\/(\d+)/.exec(u))) {
            if (slow) await slow;
            var s = +m[1], c = await p.evaluate(function (x) { return MHData.AYAHS[x - 1]; }, s), r = [];
            for (var i = 1; i <= c; i++) r.push({sura: String(s), aya: String(i), translation: text(1, s, i, 'Wort' + i + ' '), footnotes: i === 2 ? '[1] x' : ''});
            return send(route, {result: r});
        }
        if ((m = /alquran\.cloud\/v1\/surah\/(\d+)/.exec(u))) {
            var n = await p.evaluate(function (x) { return MHData.AYAHS[x - 1]; }, +m[1]), a = [];
            for (var k = 1; k <= n; k++) a.push({text: text(0, +m[1], k, 'كَلِمَةٌ ')});
            return send(route, {data: {ayahs: a}});
        }
        if (/\.mp3/.test(u)) return route.fulfill({status: 200, contentType: 'audio/mpeg', headers: {'Access-Control-Allow-Origin': '*'}, body: mp3});
        return route.fulfill({status: 404, body: ''});
    });
    await p.addInitScript(function () { if (!localStorage.getItem('mh.lang')) { localStorage.setItem('mh.lang', '"ar"'); localStorage.setItem('mh.url', '"https://mawaqit.net/ar/test-mosque"'); } });
    await p.goto(base);
    await p.waitForFunction(function () { return document.getElementById('splash').classList.contains('gone'); }, null, {timeout: 20000});
    var see = function () {
        return p.evaluate(function () {
            var b = document.getElementById('plBox'), m = document.getElementById('plMid'), g = function (x) { return document.getElementById(x); };
            return {tr: g('plTr').textContent, src: g('plSrc').textContent, i: Player.q && Player.q.i, n: Player.q && Player.q.items[Player.q.i] && Player.q.items[Player.q.i].n,
                fits: b.offsetHeight <= m.clientHeight, ar: parseInt(g('plText').style.fontSize, 10), trs: parseInt(g('plTr').style.fontSize, 10)};
        });
    };
    var shown = function (re) { return p.waitForFunction(function (x) { return new RegExp(x).test(document.getElementById('plTr').textContent); }, re, {timeout: 8000}); };
    var shot = async function (n) { if (OUT) await p.waitForTimeout(1200); if (OUT) await p.screenshot({path: path.join(OUT, n + '.png')}); };
    var play = function (a, b, s) { return p.evaluate(function (o) { Player.quran(o, true); }, {s: s, a: a, b: b, r: ''}); };

    await play(2, 3, 112);
    await p.waitForFunction(function () { return Player.q && Player.q.items.length; });
    var s = await see();
    check(s.tr === '' && s.src === '', 'off by default: the screen is as before');

    await p.evaluate(function () { Player.stop(false); });
    var pick = async function (re) {
        await p.waitForFunction(function (x) { return [].some.call(document.querySelectorAll('#menuList .mi'), function (e) { return new RegExp(x).test(e.textContent); }); }, re);
        for (var i = 0; i < 40 && !await p.evaluate(function (x) { return new RegExp(x).test(document.querySelector('#menuList .sel').textContent); }, re); i++) await p.keyboard.press('ArrowDown');
        await p.keyboard.press('Enter');
    };
    await p.evaluate(function () { document.dispatchEvent(new KeyboardEvent('keydown', {keyCode: 403, bubbles: true})); });
    await pick('^القرآن'); await pick('ترجمة المعاني تحت الآية'); await pick('Deutsch'); await pick('Zwei');
    check(await p.evaluate(function () { return Store.get('q_tr') === 'german_two' && Store.get('q_tr_lang') === 'de' && /Deutsch - Zwei/.test(document.getElementById('menuList').textContent); }), 'settings: language, then the translation');
    await shot('tr-settings');
    await p.evaluate(function () { Menu.close(); });

    var go;
    slow = new Promise(function (r) { go = r; });
    await play(1, 3, 112);
    await p.waitForFunction(function () { return Player.q && Player.q.items.length; });
    s = await see();
    check(s.n === 0 && s.tr === '', 'the reading starts without waiting for the translation');
    go(); slow = null;
    await p.waitForFunction(function () { return Player.q.tr; });
    s = await see();
    check(s.n === 0 && s.tr === '' && s.src === 'Deutsch - Zwei  •  1.1.6  •  QuranEnc.com', 'the source and its version are named; none under the Bismillah');
    await p.evaluate(function () { Player.qNext(); });
    await shown('^Wort1 |Er ist');
    s = await see();
    check(s.n === 1 && s.fits && s.trs === Math.round(s.ar / 2), 'ayah 1 with its own translation');
    await shot('tr-short');
    await p.evaluate(function () { Player.qNext(); });
    check(/الحواشي/.test((await see()).src), 'an ayah with footnotes says where they are');
    await p.evaluate(function () { Player.stop(false); });
    check((await see()).tr === '' || await p.evaluate(function () { Player.azkar({z: 'after', text: true}, true); return document.getElementById('plTr').textContent === '' && document.getElementById('plSrc').textContent === ''; }), 'nothing left of it on the adhkar screen');
    await p.evaluate(function () { Player.stop(false); });

    await play(282, 283, 2);                                          // the longest ayah
    await p.waitForFunction(function () { return Player.q.tr && Player.q.items.length; });
    s = await see();
    check(s.n === 282 && s.tr.length > 1000 && s.fits && s.ar >= 24 && s.trs >= 18, 'the longest ayah and its translation fit together ' + JSON.stringify({ar: s.ar, tr: s.trs}));
    await shot('tr-long');
    await p.evaluate(function () { Store.set('q_tr_size', 160); Player.fitText(); });
    s = await see();
    check(s.fits, 'also at the largest size of the translation ' + JSON.stringify({ar: s.ar, tr: s.trs}));
    await p.evaluate(function () { Player.stop(false); });

    // a khatma reading that crosses into the next surah: that surah gets its own translation
    await p.evaluate(function () { Player.quran({s: 112, a: 4, b: 4, r: '', kh: true, to: 6225 + 2}, true); });
    await p.waitForFunction(function () { return Player.q.tr && Player.q.items.length; });
    await p.evaluate(function () { Player.qNext(); });
    await p.waitForFunction(function () { return Player.q && Player.q.s === 113 && Player.q.tr && Player.q.items.length; }, null, {timeout: 15000});
    await p.evaluate(function () { if (!Player.q.items[Player.q.i].n) Player.qNext(); });
    s = await see();
    check(s.n === 1 && s.tr !== '' && s.fits, 'khatma: the next surah comes with its own translation');
    await p.evaluate(function () { Player.stop(false); });

    down = true;
    await play(1, 2, 112);
    await p.waitForFunction(function () { return Player.q.tr && Player.q.items.length; });
    check(true, 'without a network: the kept surah');
    await p.evaluate(function () { Player.stop(false); });
    check(!errors.length, 'no script errors ' + errors.join());
    await browser.close(); server.close();
    console.log(failed ? failed + ' FAILED' : 'all passed');
    process.exit(failed ? 1 : 0);
});
