// Browser test of the khatma (js/khatma.js + app.js + player.js) with all network calls faked.
// Run: node tizen-test/khatma-e2e.js [outDir]   (needs Playwright + Chromium; not part of CI)
'use strict';
var path = require('path'), fs = require('fs'), http = require('http');
var chromium = require('playwright').chromium;
var ROOT = path.join(__dirname, '..', 'tizen');
var OUT = process.argv[2] || path.join(__dirname, 'out');
fs.mkdirSync(OUT, {recursive: true});
var AYAHS = JSON.parse(/MHData\.AYAHS = (\[[\d,\s]+\])/.exec(fs.readFileSync(path.join(ROOT, 'js', 'data.js'), 'utf8'))[1]);
var clip = fs.readFileSync(path.join(ROOT, 'audio', 'ann', 'ann_0.wav'));              // ~2 s "ayahs"

function hm(m) { return ('0' + Math.floor(m / 60)).slice(-2) + ':' + ('0' + m % 60).slice(-2); }
var row = [330, 420, 750, 870, 1000, 1090].map(hm), calendar = [];
for (var mi = 0; mi < 12; mi++) { calendar.push({}); for (var dd = 1; dd <= 31; dd++) calendar[mi][dd] = row; }
var mosque = '<html><script>var confData = ' + JSON.stringify({name: 'مسجد التجربة', shuruq: '07:00', jumua: '13:30', iqamaCalendar: [], calendar: calendar}) + ';</script></html>';

var server = http.createServer(function (req, res) {
    var p = path.join(ROOT, decodeURIComponent(req.url.split('?')[0]));
    if (p.indexOf(ROOT) !== 0 || !fs.existsSync(p) || fs.statSync(p).isDirectory()) { res.writeHead(404); res.end(); return; }
    res.writeHead(200, {'Content-Type': {'.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json'}[path.extname(p)] || 'application/octet-stream'});
    fs.createReadStream(p).pipe(res);
});

server.listen(0, async function () {
    var base = 'http://127.0.0.1:' + server.address().port + '/', bad = 0, asked = [];
    var browser = await chromium.launch({args: ['--autoplay-policy=no-user-gesture-required']});
    var ctx = await browser.newContext({viewport: {width: 1920, height: 1080}});
    var page = await ctx.newPage();
    var check = function (c, msg) { console.log((c ? 'ok - ' : 'FAIL: ') + msg); if (!c) bad++; };
    page.on('pageerror', function (e) { check(false, String(e)); });
    await page.route('**/*', function (route) {
        var u = route.request().url(), m;
        if (u.indexOf(base) === 0) return route.continue();
        if (/mawaqit\.net/.test(u)) return route.fulfill({status: 200, contentType: 'text/html; charset=utf-8', body: mosque});
        if ((m = /alquran\.cloud\/v1\/surah\/(\d+)/.exec(u))) {
            var l = [];
            for (var a = 1; a <= AYAHS[m[1] - 1]; a++) l.push({text: (a === 1 && m[1] !== '1' ? 'بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ ' : '') + 'قُلْ هُوَ ٱللَّهُ أَحَدٌ'});
            return route.fulfill({status: 200, contentType: 'application/json', body: JSON.stringify({data: {ayahs: l}})});
        }
        if ((m = /everyayah\.com\/.*\/(\d{6})\.mp3/.exec(u))) { asked.push(m[1]); return route.fulfill({status: 200, contentType: 'audio/wav', headers: {'Access-Control-Allow-Origin': '*'}, body: clip}); }
        return route.fulfill({status: 404, body: ''});
    });
    // 13:00 on Monday 1 February 2027: one week before Ramadan, far from any prayer
    await page.clock.install({time: new Date(2027, 1, 1, 13, 0, 0)});
    await page.addInitScript(function () {
        if (localStorage.getItem('mh.url')) return;
        localStorage.setItem('mh.url', '"https://mawaqit.net/ar/test-mosque"'); localStorage.setItem('mh.lang', '"ar"');
        ['azk_m_on', 'azk_e_on', 'azk_after_on', 'ota_auto', 'stats', 'pre_on'].forEach(function (k) { localStorage.setItem('mh.' + k, 'false'); });
    });
    var start = async function () {
        await page.goto(base + 'index.html');
        await page.waitForFunction(function () { return document.getElementById('splash').classList.contains('gone') && App.prayerData(); }, null, {timeout: 20000});
    };
    await start();
    var ev = function (f, a) { return page.evaluate(f, a); };
    var key = async function (c) {
        await ev(function (k) { ['keydown', 'keyup'].forEach(function (t) { document.dispatchEvent(new KeyboardEvent(t, {keyCode: k, bubbles: true})); }); }, c);
        await page.waitForTimeout(150);
    };
    var goRow = async function (t) {
        for (var g = 0; g < 45; g++) {
            if ((await ev(function () { var e = document.querySelector('#menuList .mi.sel .ml'); return e ? e.textContent : ''; })) === t) return true;
            await key(40);
        }
        check(false, 'row not found: ' + t);
        return false;
    };
    var shot = function (n) { return page.screenshot({path: path.join(OUT, n + '.png')}); };
    var text = function (id) { return ev(function (i) { return document.getElementById(i).textContent; }, id); };

    // settings: Quran tab > khatma, switched on, with Ramadan
    await key(403);
    await goRow('القرآن الكريم'); await key(13);
    await goRow('ختمة القرآن'); await key(13);
    await goRow('تشغيل الختمة'); await key(13);
    var s = await ev(function () { return {on: Store.get('kh_on'), today: Store.get('kh_start') === Khatma.midnight(Date.now())}; });
    check(s.on && s.today, 'switched on: the days count from today');
    await shot('khatma-1-page');
    check(/صفحات كل قراءة: 7 /.test(await text('menuList')) && /تنتهي الثلاثاء 2 /.test(await text('menuList')), '30 days, 3 readings: 7 pages each, ends on Tuesday 2 March');
    await goRow('تبدأ الختمة'); await key(13);
    await goRow('مع أول رمضان'); await key(13);
    s = await ev(function () { return {ram: Store.get('kh_ram'), txt: document.getElementById('menuList').textContent, next: MHCore.gregToHijri(new Date(MHCore.nextHijri(9, 1, App.hijriAdj())), App.hijriAdj())}; });
    check(s.ram && s.next[1] === 9 && s.next[2] === 1 && /تبدأ \S+ [789] /.test(s.txt), 'waits for the first of Ramadan');
    check(await ev(function () { return !App._items().some(function (o) { return o.kh && MHCore.itemNext(o, [330, 750, 870, 1000, 1090]) < MHCore.nextHijri(9, 1, App.hijriAdj()); }); }), 'no reading before that day');
    await goRow('أوقات القراءة'); await key(13);
    await shot('khatma-2-times');
    await goRow('+ إضافة وقت'); await key(13);
    await goRow('حفظ'); await key(13);
    check(await ev(function () { return Store.get('kh_times').length === 4; }), 'a reading time added');
    await key(403);

    // a scheduled reading over several surahs, on the same screen: place 108:1 .. end of page 603 (111)
    await ev(function () {
        var d = new Date(Date.now() + 60000);
        Store.set('kh_ram', false); Store.set('kh_days', 1); Store.set('kh_start', Khatma.midnight(Date.now()));
        Store.set('kh_pos', Khatma.posOf(MHData.AYAHS, 108, 3));
        Store.set('kh_times', [{t: 'fix', p: 0, h: d.getHours() * 60 + d.getMinutes()}, {t: 'fix', p: 0, h: 1439}]);
    });
    await page.clock.runFor(45000);
    check(/سوف تبدأ قراءة ورد الختمة/.test(await text('notice')), 'notice before the reading');
    await page.waitForFunction(function () { return Player.q && Player.q.item && Player.q.item.kh && Player.q.items.length; }, null, {timeout: 30000});
    s = await ev(function () { return {s: Player.q.s, from: Player.q.from, to: Player.q.item.to, end: Khatma.pageEnd(603), hid: 0}; });
    check(s.s === 108 && s.from === 3 && s.to >= s.end, 'the reading starts by itself at the saved ayah (' + JSON.stringify(s) + ')');
    await ev(function () {
        window._hid = 0; window._q108 = Player.q;
        setInterval(function () { if (Player.mode !== 'quran' || document.getElementById('player').classList.contains('hidden')) window._hid++; }, 50);
    });
    await page.waitForFunction(function () { return Player.q && Player.q.s === 109 && Player.q.i >= 2 && Player.q.waOn; }, null, {timeout: 40000});
    s = await ev(function () { return {hid: window._hid, pos: Khatma.at(MHData.AYAHS, Store.get('kh_pos')), meta: document.getElementById('plMeta').textContent, n: Player.q.items[Player.q.i].n}; });
    var left = await ev(function () { return Object.keys(window._q108.bufs).length + Object.keys(window._q108.wait).length; });
    check(left === 0, 'the sound of the surah before is let go (' + left + ')');
    check(s.hid === 0, 'the next surah follows, the screen never went away');
    check(s.pos.s === 109 && s.pos.a === s.n, 'the place is kept ayah by ayah (' + JSON.stringify(s.pos) + ')');
    check(/الختمة: صفحة/.test(s.meta), 'khatma page in the line under the title');
    await shot('khatma-3-reading');

    // stopped with Back, then closed: the next reading goes on there
    await key(10009);
    s = await ev(function () { return {mode: Player.mode, pos: Store.get('kh_pos')}; });
    check(s.mode === null, 'Back ends the reading');
    await start();
    check(await ev(function (p) { return Store.get('kh_pos') === p; }, s.pos), 'the place survives a restart');
    await ev(function () { Store.set('kh_pos', Khatma.posOf(MHData.AYAHS, 113, 4)); });
    await key(403);
    await goRow('القرآن الكريم'); await key(13);
    await goRow('ختمة القرآن'); await key(13);
    asked = [];
    await goRow('اقرأ الورد التالي الآن'); await key(13);
    await page.waitForFunction(function () { return Player.q && Player.q.s === 114; }, null, {timeout: 40000});
    check(asked.indexOf('113004') >= 0 && asked.indexOf('113003') < 0, 'read by hand: from 113:4 on');
    await page.waitForFunction(function () { return /تمّت ختمة القرآن/.test(document.getElementById('plInfo').textContent); }, null, {timeout: 60000});
    await shot('khatma-4-end');
    s = await ev(function () { return {on: Store.get('kh_on'), pos: Store.get('kh_pos'), done: Store.get('kh_done')}; });
    check(!s.on && s.pos === 1 && s.done === 1, 'finished: counted once, back at the start, off (' + JSON.stringify(s) + ')');

    // an adhkar session due while the khatma plays waits for it
    await ev(function () {
        Player.stop(false);
        Store.set('kh_on', true); Store.set('kh_start', Khatma.midnight(Date.now())); Store.set('kh_pos', Khatma.posOf(MHData.AYAHS, 109, 5)); Store.set('kh_times', [{t: 'fix', p: 0, h: 1439}]);
        Player.quran({s: 109, a: 5, b: 6, r: '', kh: true, to: Khatma.posOf(MHData.AYAHS, 109, 6)}, true);
        var d = new Date();
        Store.set('quran_items', [{id: 5, s: 112, a: 1, b: 2, r: '', t: 'fix', h: d.getHours() * 60 + d.getMinutes(), d: 127, on: true}]);
    });
    await page.waitForFunction(function () { return Player.q && Player.q.s === 112; }, null, {timeout: 60000});
    check(true, 'another scheduled item waits for the khatma reading and then starts');

    await ev(function () { Player.stop(false); Store.set('lang', 'de'); });
    await start();
    await key(403);
    await goRow('Heiliger Koran'); await key(13);
    await goRow('Koran-Khatma'); await key(13);
    check(/Seiten pro Lesung/.test(await text('menuList')) && !/[\u0620-\u064A]/.test(await text('menuList')), 'the page in German');
    await shot('khatma-5-de');
    console.log(bad ? bad + ' FAILED' : 'all passed');
    await browser.close();
    server.close();
    process.exit(bad ? 1 : 0);
});
