// The app in Arabic, German and English in Chromium: no Arabic left over, layout direction, switching from the menu.
// run: NODE_PATH=$(npm root -g) node tizen-test/lang-e2e.js   (screenshots with SHOTS=<folder>)
'use strict';
var http = require('http'), fs = require('fs'), path = require('path'), chromium = require('playwright').chromium;
var ROOT = path.join(__dirname, '..', 'tizen'), SHOTS = process.env.SHOTS || '';
var TYPES = {'.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json', '.png': 'image/png', '.jpg': 'image/jpeg'};
var failed = 0;
function check(c, m) { console.log((c ? 'ok - ' : 'FAIL: ') + m); if (!c) failed++; }

var cal = [], iqama = [];
for (var m = 0; m < 12; m++) {
    cal.push({}); iqama.push({});
    for (var d = 1; d <= 31; d++) { cal[m][d] = ['06:28', '08:16', '12:28', '14:18', '16:37', '18:07']; iqama[m][d] = ['+20', '+10', '+10', '+5', '+10']; }
}
var CONF = {name: 'Test Mosque', jumua: '13:00', hijriAdjustment: 0, calendar: cal, iqamaCalendar: iqama};
var WEATHER = {current: {temperature_2m: 7.4, relative_humidity_2m: 81, weather_code: 3, apparent_temperature: 4.1, wind_speed_10m: 14, is_day: 1},
    daily: {time: ['2026-12-24', '2026-12-25', '2026-12-26'], weather_code: [3, 61, 0], temperature_2m_max: [8, 6, 9], temperature_2m_min: [2, 1, -1], precipitation_probability_max: [20, 80, 5]}};
var AYAHS = ['قُلْ هُوَ ٱللَّهُ أَحَدٌ', 'ٱللَّهُ ٱلصَّمَدُ', 'لَمْ يَلِدْ وَلَمْ يُولَدْ', 'وَلَمْ يَكُن لَّهُۥ كُفُوًا أَحَدٌۢ'];

var server = http.createServer(function (q, r) {
    var p = path.join(ROOT, decodeURIComponent(q.url.split('?')[0]));
    if (!fs.existsSync(p) || fs.statSync(p).isDirectory()) { r.writeHead(404); return r.end(); }
    r.writeHead(200, {'Content-Type': TYPES[path.extname(p)] || 'application/octet-stream'});
    fs.createReadStream(p).pipe(r);
});

server.listen(0, async function () {
    var base = 'http://127.0.0.1:' + server.address().port + '/', browser = await chromium.launch({args: ['--autoplay-policy=no-user-gesture-required']});

    /** A TV whose own language is `tv`, with these settings saved; `run(ms)` lets its clock go on. */
    async function open(tv, saved) {
        var cx = await browser.newContext({viewport: {width: 1920, height: 1080}, deviceScaleFactor: SHOTS ? 2 : 1, locale: tv}), p = await cx.newPage();
        p.errors = [];
        p.on('pageerror', function (e) { p.errors.push(String(e)); });
        await p.clock.install({time: new Date(2026, 11, 24, 13, 0, 0)});
        await cx.route(function (u) { return u.hostname !== '127.0.0.1'; }, function (route) {
            var u = route.request().url(), json = function (o) { return route.fulfill({contentType: 'application/json', body: JSON.stringify(o)}); };
            if (/mawaqit\.net/.test(u)) return route.fulfill({contentType: 'text/html; charset=utf-8', body: '<script>var confData = ' + JSON.stringify(CONF) + ';</script>'});
            if (/geocoding/.test(u)) return json({results: [{name: 'Berlin', latitude: 52.5, longitude: 13.4}]});
            if (/open-meteo/.test(u)) return json(WEATHER);
            if (/ipwho/.test(u)) return json({success: true, latitude: 52.5, longitude: 13.4, city: 'Berlin'});
            if (/alquran/.test(u)) return json({data: {ayahs: AYAHS.map(function (t) { return {text: t}; })}});
            return route.fulfill({status: 404, body: ''});
        });
        await p.addInitScript(function (o) {
            if (localStorage.getItem('t')) return;
            localStorage.setItem('t', 1);
            for (var k in o) localStorage.setItem('mh.' + k, JSON.stringify(o[k]));
        }, Object.assign({url: 'https://mawaqit.net/ar/test-mosque'}, saved));
        await p.goto(base + 'index.html');
        await p.clock.runFor(15000);
        return p;
    }
    async function key(p, c) {
        await p.evaluate(function (c) { ['keydown', 'keyup'].forEach(function (e) { document.dispatchEvent(new KeyboardEvent(e, {keyCode: c, bubbles: true})); }); }, c);
        await p.clock.runFor(600);
    }
    async function shot(p, name) { if (SHOTS) { await p.waitForTimeout(700); await p.screenshot({path: path.join(SHOTS, name + '.jpg'), type: 'jpeg', quality: 85}); } }
    var state = function (p) { return p.evaluate(function () { return {lang: I18N.lang(), dir: document.documentElement.dir, ltr: document.body.classList.contains('ltr'), board: document.getElementById('board').textContent}; }); };

    /** Opens every menu page that can be reached with OK and returns the texts of all rows: {title, rows: [text]}. */
    function walk(p) {
        return p.evaluate(function () {
            var pages = [], seen = {}, orig = Menu.open, cap = null, v = function (x) { return typeof x === 'function' ? x() : x; };
            Menu.open = function (title, items, back, sel, hint) { cap = {title: title, items: items, hint: hint}; return orig.apply(Menu, arguments); };
            function visit(c, depth) {
                if (seen[c.title] || depth > 4) return;
                seen[c.title] = 1;
                pages.push({title: c.title, rows: [c.hint || ''].concat(c.items.map(function (i) { return [v(i.section), v(i.label), v(i.sub), v(i.value)].filter(Boolean).join(' | '); }))});
                c.items.forEach(function (i) { if (i.go && i.act) { cap = null; i.act(); if (cap) visit(cap, depth + 1); } });
            }
            [403, 457].forEach(function (k) { cap = null; document.dispatchEvent(new KeyboardEvent('keydown', {keyCode: k, bubbles: true})); if (cap) visit(cap, 0); });
            Menu.open = orig; Menu.close();
            return pages;
        });
    }
    var ARABIC = /[\u0620-\u064A]/;

    async function translated(lang) {
        var p = await open('ar', {lang: lang}), s = await state(p);
        check(s.lang === lang && s.dir === 'ltr' && s.ltr && !ARABIC.test(s.board), lang + ': board left to right, no Arabic (' + s.board.slice(0, 60) + ')');
        check(await p.evaluate(function () { return document.querySelector('#board .b-p').getBoundingClientRect().left < innerWidth / 2; }), lang + ': Fajr is the first prayer on the left');
        await shot(p, lang + '-1-board');
        await key(p, 403); await shot(p, lang + '-2-settings');
        await key(p, 13); await shot(p, lang + '-3-adhan'); await key(p, 403);
        var pages = await walk(p), left = [];
        pages.forEach(function (g) { [g.title].concat(g.rows).forEach(function (r) { if (ARABIC.test(r) && r !== 'العربية') left.push(g.title + ': ' + r); }); });
        check(pages.length > 25 && !left.length, lang + ': ' + pages.length + ' menu pages, no Arabic ' + JSON.stringify(left.slice(0, 5)));
        await p.evaluate(function () { Player.quran({s: 112}, true); });
        await p.clock.runFor(1500);
        var q = await p.evaluate(function () { return {title: document.getElementById('plTitle').textContent, info: document.getElementById('plInfo').textContent, dir: getComputedStyle(document.getElementById('plText')).direction}; });
        check(/Al-Ikhlas/.test(q.title) && !ARABIC.test(q.info) && q.dir === 'rtl', lang + ': Quran screen translated, the ayah stays right to left ' + JSON.stringify(q));
        await shot(p, lang + '-4-quran');
        await p.evaluate(function () { Player.stop(false); });
        check(!p.errors.length, lang + ': no script errors ' + p.errors.join());
        await p.context().close();
    }

    await Promise.all([translated('de'), translated('en'), (async function () {
        var p = await open('de-DE', {mig_11: true}), s = await state(p);
        check(s.lang === 'ar' && s.dir === 'rtl' && !s.ltr && /العصر/.test(s.board), 'a TV in use before the languages stays Arabic, also a German one');
        await shot(p, 'ar-1-board');
        await p.evaluate(function () { var o = Menu.choice; Menu.choice = function (t, names, sel, pick) { Menu.choice = o; o.apply(Menu, arguments); window.pick = pick; window.names = names; }; });
        await key(p, 403);
        for (var i = 0; i < 40 && !await p.evaluate(function () { return /المظهر والخطوط/.test(document.querySelector('#menuList .sel').textContent); }); i++) await key(p, 40);
        await key(p, 13); await key(p, 13);                       // the language is the first row
        check(await p.evaluate(function () { return names.join() === 'لغة التلفاز (تلقائي),العربية,Deutsch,English'; }), 'language list opens from the look settings');
        await key(p, 40); await key(p, 13);                       // Deutsch
        s = await state(p);
        check(s.lang === 'de' && s.ltr && /Asr/.test(s.board) && !ARABIC.test(s.board), 'the whole screen changes at once, without a restart');
        check(!ARABIC.test(await p.textContent('#menuTitle')), 'and the open menu too');
        await p.reload(); await p.clock.runFor(15000);
        check((await state(p)).lang === 'de', 'the choice is kept');
        check(!p.errors.length, 'no script errors ' + p.errors.join());
        await p.context().close();
    }()), (async function () {
        var want = {'de-DE': 'de', 'tr-TR': 'en', 'ar': 'ar'};
        for (var tv in want) {
            var p = await open(tv, {});
            check((await state(p)).lang === want[tv], 'new TV set to ' + tv + ': ' + want[tv]);
            await p.context().close();
        }
    }())]).catch(function (e) { check(false, e.stack); });
    await browser.close(); server.close();
    console.log(failed ? failed + ' FAILED' : 'all passed');
    process.exit(failed ? 1 : 0);
});
