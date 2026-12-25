// Browser test of the update without a computer: the real package layout, GitHub faked.
// Run: node tizen-test/ota-e2e.js   (needs Playwright + Chromium; not part of CI)
'use strict';
var fs = require('fs'), os = require('os'), path = require('path'), http = require('http');
var chromium = require('playwright').chromium, S = require('../tizen/tools/stage');

var tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'mh-ota-')), PKG = path.join(tmp, 'pkg');
var quick = function (s) { return s.replace('CONFIRM_MS = 60000', 'CONFIRM_MS = 7000').replace('CONFIRM_MS = 15000', 'CONFIRM_MS = 2000').replace('FIRST_MS = 90000', 'FIRST_MS = 1000'); };
var base0 = S.stage(S.DIR, PKG);
['boot.js', 'mh.js'].forEach(function (f) { var p = path.join(PKG, 'js', f); fs.writeFileSync(p, quick(fs.readFileSync(p, 'utf8'))); });

/** A later version: the same app with another number, plus a change. */
function ver(v, change) {
    var o = JSON.parse(JSON.stringify(base0));
    o.version = v; o.build = S.build(v);
    o.js = quick(o.js).split("var VERSION = '" + base0.version + "'").join("var VERSION = '" + v + "'");
    if (change) change(o);
    o.jsLen = o.js.length; o.cssLen = o.css.length; o.htmlLen = o.html.length;
    return o;
}
// the test runs at 10:xx local time wherever it is started, so that the prayers never cross midnight
var off = 10 - new Date().getUTCHours();
if (off < -12) off += 24;                                // no zone is further west
var ZONE = 'Etc/GMT' + (off > 0 ? '-' + off : '+' + -off);
function calendar(minsAhead) {
    var base = 600 + new Date().getUTCMinutes() + minsAhead, f = function (m) { m = (m + 1440) % 1440; return ('0' + Math.floor(m / 60)).slice(-2) + ':' + ('0' + m % 60).slice(-2); };
    var c = [], day = [base, base + 60, base + 120, base + 180, base + 240, base + 300].map(f);
    for (var i = 0; i < 12; i++) { c.push({}); for (var k = 1; k < 32; k++) c[i][k] = day; }
    return c;
}
var server = http.createServer(function (q, r) {
    var p = path.join(tmp, decodeURIComponent(q.url.split('?')[0]));
    if (!fs.existsSync(p) || fs.statSync(p).isDirectory()) { r.writeHead(404); r.end(); return; }
    r.writeHead(200, {'Content-Type': {'.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8'}[path.extname(p)] || 'application/octet-stream'});
    r.end(fs.readFileSync(p));
});
server.listen(0, async function () {
    var url = 'http://127.0.0.1:' + server.address().port + '/pkg/index.html', failed = 0, missing = [];
    var browser = await chromium.launch();
    var check = function (c, m) { console.log((c ? 'ok - ' : 'FAIL: ') + m); if (!c) failed++; };
    /** e: {gh: [{v, body, shell}], online, ahead (minutes to the first prayer)} - what this TV sees, may change later */
    async function open(e, prep) {
        var cx = await browser.newContext({viewport: {width: 1920, height: 1080}, timezoneId: ZONE}), page = await cx.newPage();
        page.on('response', function (x) { if (x.status() === 404 && x.url().indexOf('127.0.0.1') > 0 && x.url().indexOf('WEBAPIS') < 0) missing.push(x.url()); });
        await cx.route(function (u) { return u.hostname !== '127.0.0.1'; }, function (route) {
            var u = route.request().url(), H = {'Access-Control-Allow-Origin': '*'};
            if (e.offline) return route.abort();
            if (/api\.github\.com.*releases/.test(u)) return route.fulfill({headers: H, body: JSON.stringify(e.gh.map(function (x) {
                return {tag_name: 'tizen-v' + x.v, assets: [{name: 'tizen-ota-s' + (x.shell || base0.shell) + '.json', browser_download_url: 'https://github.com/dl/' + x.v}]}; }))});
            var m = /github\.com\/dl\/(.*)$/.exec(u);
            if (m) return route.fulfill({headers: H, body: e.gh.filter(function (x) { return x.v === m[1]; })[0].body});
            if (/mawaqit\.net/.test(u)) return route.fulfill({headers: H, contentType: 'text/html; charset=utf-8', body: '<script>var confData = ' + JSON.stringify({name: 'م', calendar: calendar(e.ahead || 40), iqamaCalendar: []}) + ';</script>'});
            return route.fulfill({status: 404, headers: H, body: ''});
        });
        await page.addInitScript(function (p) { if (!localStorage.getItem('t')) { localStorage.setItem('t', 1); for (var k in p) localStorage.setItem('mh.' + k, JSON.stringify(p[k])); } },
            Object.assign({lang: 'ar', url: 'https://mawaqit.net/ar/test-mosque', azk_m_on: false, azk_e_on: false, azk_after_on: false}, prep || {}));
        await page.goto(url);
        await page.waitForFunction(function () { return window.App && App.prayerData && App.prayerData(); }, null, {timeout: 20000});
        return page;
    }
    var version = function (p) { return p.evaluate(function () { return window.App && App.version; }).catch(function () { return ''; }); };
    var until = async function (p, v, ms) { for (var i = 0; i < ms / 250; i++) { if (await version(p) === v) return true; await p.waitForTimeout(250); } return false; };
    var press = function (p) { return p.evaluate(function () { Ota.now(UI.bubble); }); };
    var bubble = function (p) { return p.evaluate(function () { return document.getElementById('bubble').textContent; }); };
    var pack = base0.version;

    var good = ver('1.90.0', function (o) { o.html = o.html.replace('<div id="stage">', '<div id="stage"><i id="newPart"></i>'); o.css += '\n#newPart { opacity: .5; }'; });
    await Promise.all([
        async function () {
            var e = {gh: [{v: '1.89.0', body: 'x'}, {v: '1.90.0', body: JSON.stringify(good)}]}, p;
            p = await open(e, {ota_auto: false});
            check(await version(p) === pack, 'package starts through the loader');
            await p.waitForTimeout(2500);
            var st = await p.evaluate(function () { return Ota.status(); });
            check(/يتوفر الإصدار 1\.90\.0/.test(st), 'automatic off: only says that a version is available (' + st + ')');
            await p.evaluate(function () { document.dispatchEvent(new KeyboardEvent('keydown', {keyCode: 40})); });
            await p.waitForTimeout(500);
            check(await p.evaluate(function () { return /تحديث التطبيق إلى 1\.90\.0/.test(document.querySelector('#tiles .tile.focus').textContent); }), 'update tile first in the strip, selected');
            await p.screenshot({path: path.join(tmp, 'strip.png')});
            await p.evaluate(function () { ['keydown', 'keyup'].forEach(function (e) { document.dispatchEvent(new KeyboardEvent(e, {keyCode: 13})); }); });
            check(await until(p, '1.90.0', 15000), 'one OK press: new version runs');
            await p.waitForTimeout(4500);
            check(/تم التحديث إلى الإصدار 1\.90\.0/.test(await bubble(p)), 'says so (' + await bubble(p) + ')');
            check(await p.evaluate(function () { return getComputedStyle(document.getElementById('newPart')).opacity === '0.5' && Store.get('ota_auto') === false; }), 'page and CSS of the new version, settings kept');
            check(await p.evaluate(function () { return document.fonts.load('40px Tajawal', 'أ').then(function (f) { return f.length > 0; }); }), 'fonts load from the package');
            await p.screenshot({path: path.join(tmp, 'updated.png')});
            e.offline = true;
            await p.reload(); await p.waitForTimeout(3500);
            check(await version(p) === '1.90.0' && await p.evaluate(function () { return !!App.prayerData() && localStorage.getItem('mhota.try') === '0'; }), 'offline start: new version, saved prayer times');
            e.offline = false;
            await p.evaluate(function () { localStorage.setItem('mhota.js', localStorage.getItem('mhota.js').slice(0, 5000)); });
            await p.reload(); await p.waitForTimeout(1500);
            check(await version(p) === pack, 'half a file in the storage: the packaged version runs');
            await p.context().close();
        },
        async function () {
            var e = {gh: [{v: '1.90.0', body: JSON.stringify(good).slice(0, 90000)}]}, p;
            p = await open(e, {ota_auto: false}); await press(p); await p.waitForTimeout(2000);
            check(await version(p) === pack && /تعذّر/.test(await bubble(p)) && !await p.evaluate(function () { return localStorage.getItem('mhota.meta'); }), 'interrupted download: nothing kept (' + await bubble(p) + ')');
            e.offline = true; await press(p); await p.waitForTimeout(1000);
            check(/تعذّر/.test(await bubble(p)), 'no internet: says so'); e.offline = false;
            e.gh = [{v: '1.91.0', body: '', shell: base0.shell + 1}]; await press(p); await p.waitForTimeout(1000);
            check(/1\.91\.0 يحتاج تثبيتاً من الكمبيوتر/.test(await bubble(p)), 'version for a newer package: says so');
            await p.context().close();
        },
        async function () {
            var e = {gh: [{v: '1.90.0', body: JSON.stringify(ver('1.90.0', function (o) { o.js = 'throw new Error("broken");' + o.js; }))}]}, p;
            p = await open(e, {ota_auto: false}); await press(p); await p.waitForTimeout(6000);
            check(await version(p) === pack && await p.evaluate(function () { return localStorage.getItem('mhota.bad'); }) === '[19000]', 'version that throws: back to the packaged one at once');
            check(/لم يعمل الإصدار الجديد/.test(await bubble(p)), 'says so (' + await bubble(p) + ')');
            await p.context().close();
        },
        async function () {
            var e = {gh: [{v: '1.90.0', body: JSON.stringify(ver('1.90.0', function (o) { o.js = o.js.replace('function tick() {', 'function tick() { throw new Error("tick");'); }))}]}, p;
            p = await open(e, {ota_auto: false}); await press(p); await p.waitForTimeout(3000);
            check(await until(p, pack, 12000), 'version whose main loop does not run: back to the packaged one by itself');
            await p.context().close();
        },
        async function () {
            var e = {gh: [{v: '1.90.0', body: JSON.stringify(good)}]}, p;
            p = await open(e); await p.waitForTimeout(4500);
            check(await version(p) === pack && await p.evaluate(function () { return Ota.ready; }) === '1.90.0', 'automatic: downloaded silently, no restart while the remote was just used');
            await p.evaluate(function () { var n = Date.now; App.idle = function () { return true; }; });
            check(await until(p, '1.90.0', 6000), 'automatic: starts by itself once nobody uses the app');
            await p.context().close();
        },
        async function () {
            var e = {gh: [{v: '1.90.0', body: JSON.stringify(good)}], ahead: 1}, p;
            p = await open(e); await p.evaluate(function () { App.idle = function () { return true; }; }); await press(p); await p.waitForTimeout(4000);
            check(await version(p) === pack, 'adhan in a minute: no restart (' + await bubble(p) + ')');
            await p.context().close();
        }
    ].map(function (f) { return f(); }));

    check(!missing.length, 'no missing files ' + missing.join(' '));
    console.log(failed ? failed + ' FAILED' : 'all passed', tmp);
    await browser.close(); server.close(); process.exit(failed ? 1 : 0);
});
