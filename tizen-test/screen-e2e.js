// Browser test: the return notice, coming back to the app, the adhan while the app is hidden, and the refresh of the home screen.
// Run: node tizen-test/screen-e2e.js   (needs Playwright + Chromium; not part of CI). ROOT=<folder> tests another copy of tizen/.
'use strict';
var path = require('path'), fs = require('fs'), http = require('http');
var chromium = require('playwright').chromium;
var ROOT = process.env.ROOT || path.join(__dirname, '..', 'tizen');

function hm(m) { return ('0' + Math.floor(m / 60)).slice(-2) + ':' + ('0' + m % 60).slice(-2); }
var row = [330, 420, 750, 870, 1000, 1090].map(hm), calendar = [];            // Fajr 05:30, Dhuhr 12:30, Asr 14:30, Maghrib 16:40, Isha 18:10
for (var mi = 0; mi < 12; mi++) { calendar.push({}); for (var dd = 1; dd <= 31; dd++) calendar[mi][dd] = row; }
var mosque = '<html><script>var confData = ' + JSON.stringify({name: 'مسجد التجربة', shuruq: '07:00', jumua: '13:30', iqamaCalendar: [], calendar: calendar}) + ';</script></html>';
var server = http.createServer(function (req, res) {
    var p = path.join(ROOT, decodeURIComponent(req.url.split('?')[0]));
    if (p.indexOf(ROOT) !== 0 || !fs.existsSync(p) || fs.statSync(p).isDirectory()) { res.writeHead(404); res.end(); return; }
    res.writeHead(200, {'Content-Length': fs.statSync(p).size, 'Content-Type': {'.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json', '.mp3': 'audio/mpeg'}[path.extname(p)] || 'application/octet-stream'});
    fs.createReadStream(p).pipe(res);
});

server.listen(0, async function () {
    var base = 'http://127.0.0.1:' + server.address().port + '/', bad = 0, pages = 0;
    var browser = await chromium.launch({args: ['--autoplay-policy=no-user-gesture-required']});
    var check = function (c, msg) { console.log((c ? 'ok - ' : 'FAIL: ') + msg); if (!c) bad++; };
    // own page per case: 13:00 on 1 February 2027, a fake TV whose hide() and launch() switch document.hidden
    var open = async function (h, m) {
        var ctx = await browser.newContext({viewport: {width: 960, height: 540}});
        var page = await ctx.newPage();
        page.loads = 0;
        page.on('load', function () { page.loads++; });
        await page.route('**/*', function (route) {
            var u = route.request().url();
            if (u.indexOf(base) === 0) return route.continue();
            if (/mawaqit\.net/.test(u)) { pages++; return route.fulfill({status: 200, contentType: 'text/html; charset=utf-8', body: mosque}); }
            return route.fulfill({status: 404, body: ''});
        });
        await page.clock.install({time: new Date(2027, 1, 1, h, m, 0)});
        await page.addInitScript(function () {
            var away = false;
            Object.defineProperty(document, 'hidden', {get: function () { return away; }, configurable: true});
            window.__away = function (v) { if (away === v) return; away = v; document.dispatchEvent(new Event('visibilitychange')); };
            window.__launches = 0; window.__refuse = 0; window.__atHide = null;
            window.tizen = {
                application: {
                    getCurrentApplication: function () { return {appInfo: {id: 'me'}, hide: function () { window.__atHide = document.getElementById('notice').className; window.__away(true); }, getRequestedAppControl: function () { return null; }}; },
                    launch: function (id, ok) { window.__launches++; if (window.__refuse-- > 0) { ok(); return; } window.__away(false); ok(); }
                }
            };
            if (localStorage.getItem('mh.url')) return;
            localStorage.setItem('mh.url', '"https://mawaqit.net/ar/test-mosque"'); localStorage.setItem('mh.lang', '"ar"');
            ['azk_m_on', 'azk_e_on', 'azk_after_on', 'ota_auto', 'stats', 'pre_on', 'nd_on'].forEach(function (k) { localStorage.setItem('mh.' + k, 'false'); });
        });
        await page.goto(base + 'index.html');
        await page.waitForFunction(function () { return window.App && App.prayerData(); }, null, {timeout: 20000});
        await page.clock.runFor(15000);
        return page;
    };
    var dim = function (p) { return p.evaluate(function () { return +getComputedStyle(document.getElementById('dim')).opacity; }); };
    var noticeShown = function (p) { return p.evaluate(function () { return !document.getElementById('notice').classList.contains('hidden'); }); };
    var log = function (p) { return p.evaluate(function () { return Log.lines().join('\n'); }); };

    // 1. returning to the last app: the notice is off the screen before the app hides, and never there on return
    var p = await open(13, 0);
    await p.evaluate(function () { Store.set('after_adhan', 2); App.afterEvent(true, true, 'adhan', false); });
    await p.clock.runFor(500);
    check(await noticeShown(p), 'the notice shows before leaving');
    await p.clock.runFor(3000);
    check(/hidden/.test(await p.evaluate(function () { return window.__atHide; }) || ''), 'it is gone before the app hides');
    // two hours in another app
    await p.clock.fastForward(2 * 3600000 - 60000);
    await p.clock.runFor(5000);
    var n = pages;
    await p.evaluate(function () { window.__away(false); });
    await p.clock.runFor(4000);
    check(!(await noticeShown(p)), 'no notice after two hours away');
    await p.waitForTimeout(3000);
    check(await dim(p) < 0.05, 'back after two hours: the screen is light, not black (' + await dim(p) + ')');
    check(pages > n, 'and the times were read again');
    await p.context().close();

    // 2. a fault in one part of the main loop leaves the rest running
    p = await open(13, 0);
    await p.evaluate(function () { UI.countdown = function () { throw new Error('test fault'); }; Store.set('after_adhan', 0); App.afterEvent(true, true, 'adhan', false); });
    await p.clock.runFor(5000);
    check(!(await noticeShown(p)), 'the notice ends although another part of the loop fails');
    check((await log(p)).split('test fault').length === 2, 'the fault is reported once, not every round');
    await p.context().close();

    // 3. the adhan starts while the app is hidden and the TV did not bring it up
    p = await open(14, 28);
    await p.evaluate(function () { window.__away(true); window.__refuse = 1; });
    await p.clock.runFor(110000);
    await p.clock.runFor(18000);
    var s = await p.evaluate(function () { return {mode: Player.mode, hidden: document.hidden, l: window.__launches}; });
    check(s.mode === 'adhan' && !s.hidden && s.l === 2, 'hidden at the adhan: the app opens itself, a refused try is repeated ' + JSON.stringify(s));
    await p.waitForTimeout(200);
    check(await dim(p) < 0.05, 'and the screen is light at once');
    await p.context().close();

    // 4. switched off by the user: stays where it is
    p = await open(14, 28);
    await p.evaluate(function () { Store.set('adhan_autoopen', false); window.__away(true); });
    await p.clock.runFor(128000);
    check(await p.evaluate(function () { return document.hidden && !window.__launches; }), 'opening for the adhan switched off: the app stays behind');
    await p.context().close();

    // 5. the picture stands still -> a new start, not during an adhan, and not again and again
    p = await open(13, 0);
    await p.evaluate(function () { window.requestAnimationFrame = function () { return 0; }; });
    var loads = p.loads;
    await p.clock.runFor(40000);
    await p.waitForTimeout(1500);
    check(p.loads === loads + 1, 'no new picture for 15 s: the page starts again (' + (p.loads - loads) + ')');
    await p.waitForFunction(function () { return window.App && App.prayerData(); });
    await p.evaluate(function () { window.requestAnimationFrame = function () { return 0; }; });
    loads = p.loads;
    await p.clock.runFor(60000);
    await p.waitForTimeout(500);
    check(p.loads === loads, 'at most once in half an hour');
    await p.context().close();

    p = await open(14, 30);
    await p.evaluate(function () { window.requestAnimationFrame = function () { return 0; }; });
    loads = p.loads;
    await p.clock.runFor(60000);
    await p.waitForTimeout(500);
    check(p.loads === loads, 'never around an adhan');
    await p.context().close();

    // 6. by hand, as the settings row does it
    p = await open(13, 0);
    loads = p.loads;
    await p.evaluate(function () { App.restartPage('by hand'); });
    await p.waitForTimeout(1500);
    check(p.loads === loads + 1, 'refresh by hand starts the page again');
    await p.context().close();

    // 7. working normally: no needless restart
    p = await open(13, 0);
    loads = p.loads;
    for (var i = 0; i < 6; i++) { await p.clock.runFor(10000); await p.waitForTimeout(50); }
    check(p.loads === loads, 'a healthy screen is left alone');
    await p.context().close();

    console.log(bad ? bad + ' FAILED' : 'all passed');
    await browser.close();
    server.close();
    process.exit(bad ? 1 : 0);
});
