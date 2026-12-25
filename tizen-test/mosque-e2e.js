// A TV shows times and calls the adhan only for the mosque its user chose. All network calls are faked.
// Run: node tizen-test/mosque-e2e.js [picture.png]   (needs Playwright + Chromium)
'use strict';
var path = require('path'), fs = require('fs'), http = require('http');
var chromium = require('playwright').chromium;
var ROOT = path.join(__dirname, '..', 'tizen'), OLD = 'https://mawaqit.net/ar/byty-saarbrucken-66115-germany';
var A = 'https://mawaqit.net/ar/mosque-a', B = 'https://mawaqit.net/ar/mosque-b';

function page(day) {
    var cal = [];
    for (var m = 0; m < 12; m++) { cal.push({}); for (var d = 1; d < 32; d++) cal[m][d] = day; }
    return '<script>var confData = ' + JSON.stringify({name: 'م', calendar: cal, iqamaCalendar: []}) + ';</script>';
}
var DAY_A = ['06:01', '08:00', '12:01', '15:01', '18:01', '20:01'], DAY_B = ['06:22', '08:22', '12:22', '15:22', '18:22', '20:22'];

var server = http.createServer(function (q, r) {
    var p = path.join(ROOT, decodeURIComponent(q.url.split('?')[0]));
    if (!fs.existsSync(p) || fs.statSync(p).isDirectory()) { r.writeHead(404); r.end(); return; }
    r.writeHead(200, {'Content-Type': {'.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8'}[path.extname(p)] || 'application/octet-stream'});
    r.end(fs.readFileSync(p));
});
server.listen(0, async function () {
    var base = 'http://127.0.0.1:' + server.address().port + '/index.html', failed = 0, asked = [], hold = null, down = {}, relay = {};
    var browser = await chromium.launch();
    var check = function (c, m) { console.log((c ? 'ok - ' : 'FAIL: ') + m); if (!c) failed++; };
    async function open(prep) {
        var cx = await browser.newContext({viewport: {width: 1920, height: 1080}}), p = await cx.newPage();
        await cx.route(function (u) { return u.hostname !== '127.0.0.1'; }, async function (route) {
            var u = route.request().url();
            var rid = /\/v1\/relay\/([0-9a-f]+)/.exec(u), put = rid && relay[rid[1]];
            if (rid) { delete relay[rid[1]]; return route.fulfill({status: put ? 200 : 404, headers: {'Access-Control-Allow-Origin': '*'}, body: put || ''}); }
            if (!/mawaqit\.net/.test(u)) return route.fulfill({status: 404, body: ''});
            asked.push(u);
            if (down[u]) return route.abort();
            if (hold && u === A) await hold;
            return route.fulfill({headers: {'Access-Control-Allow-Origin': '*'}, contentType: 'text/html; charset=utf-8', body: page(u === B ? DAY_B : DAY_A)}).catch(function () {});
        });
        await p.addInitScript(function (o) {
            if (localStorage.getItem('t')) return;
            localStorage.setItem('t', 1);
            localStorage.setItem('mh.lang', '"ar"');
            for (var k in o) localStorage.setItem('mh.' + k, JSON.stringify(o[k]));
        }, prep);
        await p.goto(base);
        await p.waitForFunction(function () { return document.getElementById('splash').classList.contains('gone'); }, null, {timeout: 20000});
        return p;
    }
    var see = function (p) {
        return p.evaluate(function () {
            var d = App.prayerData(), t = document.getElementById('tstat');
            return {url: Store.get('url'), dhuhr: d ? d.times[1] : null, stat: t.className, text: t.textContent, board: document.getElementById('board').textContent};
        });
    };
    var until = function (p, min) { return p.waitForFunction(function (m) { var d = App.prayerData(); return d && d.times[1] === m; }, min, {timeout: 10000}); };

    var tv = await open({}), s = await see(tv);
    check(s.url === '' && s.dhuhr === null && !asked.length, 'new TV: no mosque, no times, no mosque page read');
    check(s.stat === 'ts-choose' && /اختر مسجدك/.test(s.text) && /اختر مسجدك/.test(s.board), 'new TV: the screen asks for the mosque');
    if (process.argv[2]) await tv.waitForTimeout(1500), await tv.screenshot({path: process.argv[2]});
    await tv.reload();
    await tv.waitForTimeout(1500);
    check((await see(tv)).url === '', 'new TV: still none after a restart');

    // choosing: A answers slowly, B is chosen meanwhile, then A's late answer must be ignored
    var go;
    hold = new Promise(function (r) { go = r; });
    var set = function (p, u) { return p.evaluate(function (x) { Store.set('url', x); Sync.onApplied({url: x}, 'test'); }, u); };
    await set(tv, A);
    await set(tv, B);
    await until(tv, 742);
    go(); hold = null;
    await tv.waitForTimeout(800);
    s = await see(tv);
    check(s.dhuhr === 742 && s.stat !== 'ts-choose', 'the chosen mosque is used, a late answer of another one is ignored');

    down[A] = true;                                      // the new mosque cannot be read: the old one's times must not stay
    await set(tv, A);
    s = await see(tv);
    check(s.dhuhr === null, 'changing the mosque drops the old times at once');
    await tv.waitForTimeout(800);
    s = await see(tv);
    check(s.dhuhr === null && s.stat === 'ts-none', 'new mosque not readable: no times rather than the old mosque\'s');
    down = {};

    // the whole way: first start -> QR code -> the real phone page -> relay -> the TV reads that mosque
    tv = await open({});
    await tv.waitForFunction(function () { return Sync.pairUrl(); }, null, {timeout: 20000});
    s = await tv.evaluate(function () { return {menu: document.getElementById('menu').textContent, qr: !document.getElementById('qr').classList.contains('hidden'), url: Sync.pairUrl()}; });
    check(s.qr && /اختر مسجدك/.test(s.menu), 'first start: the question with the QR code comes by itself');
    if (process.argv[2]) await tv.waitForTimeout(800), await tv.screenshot({path: process.argv[2].replace('.png', '-ask.png')});
    var ph = await (await browser.newContext({viewport: {width: 390, height: 844}, locale: 'ar'})).newPage();
    await ph.route('**/*', function (r) {
        var u = r.request().url();
        if (/\/v1\/relay\//.test(u)) { relay[u.split('/').pop()] = r.request().postData(); return r.fulfill({status: 200, headers: {'Access-Control-Allow-Origin': '*'}, body: '{}'}); }
        return r.fulfill({contentType: 'text/html; charset=utf-8', body: fs.readFileSync(path.join(__dirname, '../docs/mosque/index.html'))});
    });
    await ph.goto(s.url);
    check(await ph.evaluate(function () { var u; window.open = function (x) { u = x; }; document.getElementById('q').value = 'Köln'; document.getElementById('go').click(); return u; })
        === 'https://www.google.com/search?q=site%3Amawaqit.net%20K%C3%B6ln', 'phone page: the search is limited to mawaqit.net');
    await ph.fill('#u', 'https://example.com/ar/mosque-b');
    await ph.click('#b');
    check(/ليس رابط/.test(await ph.textContent('#st')) && !Object.keys(relay).length, 'phone page: another site is refused');
    if (process.argv[2]) await ph.screenshot({path: process.argv[2].replace('.png', '-phone.png')});
    await ph.fill('#u', 'https://mawaqit.net/ar/m/mosque-b');
    await ph.click('#b');
    await until(tv, 742);
    s = await see(tv);
    check(s.url === B && await tv.evaluate(function () { return !Menu.isOpen() && document.getElementById('qr').classList.contains('hidden'); }), 'the TV has the mosque from the phone and the question is gone');
    check(/✓/.test(await ph.textContent('#st')), 'phone page: says it was sent');

    // the question in the other languages: every line translated, and all of it inside the menu
    for (var l of [['de', /Moschee wählen/], ['en', /Choose your mosque/]]) {
        tv = await open({lang: l[0]});
        await tv.waitForFunction(function () { return Sync.pairUrl(); }, null, {timeout: 20000});
        await tv.waitForTimeout(800);
        s = await tv.evaluate(function () {
            var m = document.getElementById('menu');
            return {text: m.textContent, wide: [].some.call(m.querySelectorAll('*'), function (e) { return e.children.length === 0 && e.scrollWidth > e.clientWidth + 2 && getComputedStyle(e).display !== 'inline'; })};
        });
        check(l[1].test(s.text) && !/[\u0620-\u064A]/.test(s.text) && !s.wide, 'first start in ' + l[0] + ': the question is translated and nothing is cut');
        if (process.argv[2]) await tv.screenshot({path: process.argv[2].replace('.png', '-ask-' + l[0] + '.png')});
    }

    // no answer, "later", then typed with the remote from the settings
    tv = await open({});
    await tv.waitForFunction(function () { return Sync.pairUrl(); }, null, {timeout: 20000});
    await tv.keyboard.press('Escape');
    await tv.waitForTimeout(700);
    check(await tv.evaluate(function () { return !Menu.isOpen() && !Sync.pairing() && document.getElementById('qr').classList.contains('hidden'); }), 'Back: later, nothing keeps waiting');

    var used = await open({mig_11: true, mig_19: true});
    await until(used, 721);
    check((await see(used)).url === OLD, 'a TV in use that relied on the built-in mosque keeps it');
    var own = await open({mig_11: true, mig_19: true, url: B});
    await until(own, 742);
    check((await see(own)).url === B, 'a TV in use keeps the mosque it chose');

    await browser.close();
    server.close();
    console.log(failed ? failed + ' FAILED' : 'all passed');
    process.exit(failed ? 1 : 0);
});
