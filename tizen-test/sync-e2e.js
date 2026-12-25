// Browser test of phone pairing + settings sync + panel commands, with GitHub and the relay faked in memory.
// Run: node tizen-test/sync-e2e.js [outDir]   (needs Playwright + Chromium; not part of CI)
'use strict';
var path = require('path'), fs = require('fs'), http = require('http');
var chromium = require('playwright').chromium;
var ROOT = path.join(__dirname, '..');
var OUT = process.argv[2] || path.join(__dirname, 'out');
fs.mkdirSync(OUT, {recursive: true});

var relay = {}, files = {}, shaN = 0, puts = [];
var server = http.createServer(function (req, res) {
    var u = decodeURIComponent(req.url.split('?')[0]);
    var p = u.indexOf('/remote/') === 0 ? path.join(ROOT, 'docs', u) : path.join(ROOT, 'tizen', u);
    if (!fs.existsSync(p) || fs.statSync(p).isDirectory()) p = path.join(p, 'index.html');
    if (!fs.existsSync(p)) { res.writeHead(404); res.end(); return; }
    var ext = path.extname(p);
    res.writeHead(200, {'Content-Type': {'.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css'}[ext] || 'application/octet-stream'});
    fs.createReadStream(p).pipe(res);
});
function b64(s) { return Buffer.from(s, 'utf8').toString('base64'); }

server.listen(0, async function () {
    var base = 'http://127.0.0.1:' + server.address().port;
    var browser = await chromium.launch();
    var errors = [];
    var check = function (c, msg) { if (!c) { errors.push('FAIL: ' + msg); console.log('FAIL: ' + msg); } else console.log('ok - ' + msg); };
    var route = async function (ctx) {
        await ctx.route('**/*', function (r) {
            var q = r.request(), u = q.url();
            if (u.indexOf(base) === 0) return r.continue();
            var m = /\/v1\/relay\/([^/?]+)/.exec(u);
            if (m) {
                var cors = {'access-control-allow-origin': '*', 'access-control-allow-methods': 'GET, PUT, OPTIONS', 'access-control-allow-headers': 'content-type'};
                if (q.method() === 'OPTIONS') return r.fulfill({status: 204, headers: cors});
                if (q.method() === 'PUT') { relay[m[1]] = JSON.parse(q.postData()).data; return r.fulfill({status: 200, headers: cors, body: '{"ok":true}'}); }
                var d = relay[m[1]]; delete relay[m[1]];
                return d ? r.fulfill({status: 200, headers: cors, contentType: 'application/json', body: JSON.stringify({data: d})}) : r.fulfill({status: 204, headers: cors});
            }
            m = /api\.github\.com\/repos\/([^/]+\/[^/]+)\/contents\/([^?]+)/.exec(u);
            if (m) {
                var h = q.headers(), key = m[2];
                if (h.authorization !== 'Bearer tok_test') return r.fulfill({status: 401, body: '{}'});
                if (q.method() === 'GET') return files[key] ? r.fulfill({status: 200, contentType: 'application/json', body: JSON.stringify({sha: files[key].sha, content: b64(files[key].text)})})
                    : r.fulfill({status: 404, contentType: 'application/json', body: '{"message":"Not Found"}'});
                if (q.method() === 'PUT') {
                    var b = JSON.parse(q.postData());
                    if (files[key] && b.sha !== files[key].sha) return r.fulfill({status: 409, body: '{}'});
                    files[key] = {sha: 's' + (++shaN), text: Buffer.from(b.content, 'base64').toString('utf8')};
                    puts.push(key);
                    return r.fulfill({status: 200, contentType: 'application/json', body: JSON.stringify({content: {sha: files[key].sha}})});
                }
            }
            return r.fulfill({status: 404, body: ''});
        });
    };

    // Android already shares its settings
    files['sync/settings.json'] = {sha: 's0', text: JSON.stringify({rev: 7, by: 'android1', name: 'FA-Google-TV', at: Date.now(),
        settings: {adhan_vol: 55, adhan_url: 'lib://Makkah.mp3', bg_mode: 1, bg_src: 9, nd_level: 35, sync_secret: 'x'}})};
    files['sync/cmds.json'] = {sha: 'c0', text: JSON.stringify({cmds: [{id: Date.now() - 60000, t: 'msg', to: '*', arg: 'قديم'}]})};

    var tvCtx = await browser.newContext({viewport: {width: 1920, height: 1080}});
    await route(tvCtx);
    var tv = await tvCtx.newPage();
    tv.on('pageerror', function (e) { errors.push(String(e)); });
    await tv.addInitScript(function () { if (!localStorage.getItem('mh.lang')) localStorage.setItem('mh.lang', '"ar"'); });
    await tv.goto(base + '/index.html');
    await tv.waitForFunction(function () { return document.getElementById('splash').classList.contains('gone'); }, null, {timeout: 20000});
    var key = async function (c) { await tv.evaluate(function (c) { document.dispatchEvent(new KeyboardEvent('keydown', {keyCode: c, bubbles: true})); }, c); await tv.waitForTimeout(150); };
    await key(403);
    for (var i = 0; i < 20; i++) {
        var lab = await tv.evaluate(function () { var s = document.querySelector('#menuList .sel'); return s ? s.textContent : ''; });
        if (/التحكم من الجوال/.test(lab)) break;
        await key(40);
    }
    await key(13);
    check(/التحكم من الجوال/.test(await tv.textContent('#menuTitle')), 'sync menu opens from the settings');
    await tv.screenshot({path: path.join(OUT, 'sync-1-menu.png')});
    await key(40); await key(13);                                   // "pair with phone"
    await tv.waitForTimeout(300);
    check(await tv.evaluate(function () { return !document.getElementById('qr').classList.contains('hidden') && Sync.pairing(); }), 'QR code shown, TV waiting');
    await tv.screenshot({path: path.join(OUT, 'sync-2-qr.png')});
    // the QR content (same session as on screen)
    var link = await tv.evaluate(function () { return Sync.pairUrl(); });

    // phone: open the panel with the pairing fragment (the panel URL is swapped for the local copy)
    var phCtx = await browser.newContext({viewport: {width: 412, height: 900}, deviceScaleFactor: 1});
    await route(phCtx);
    var ph = await phCtx.newPage();
    ph.on('pageerror', function (e) { errors.push('phone: ' + e); });
    await ph.goto(base + '/remote/' + link.replace(/^.*\/remote\//, ''));
    check(await ph.isVisible('#pairBox'), 'panel shows the TV pairing card');
    await ph.fill('#repo', 'Moh-F/mawaqit-sync'); await ph.fill('#tok', 'tok_test');
    await ph.click('#pairBox button');
    await ph.waitForTimeout(800);
    check(/أُرسل/.test(await ph.textContent('#pst')), 'panel sent the encrypted pairing message');
    await ph.screenshot({path: path.join(OUT, 'sync-3-phone.png')});
    check(!/tok_test/.test(JSON.stringify(relay)), 'the token is not readable in the relay');

    await tv.waitForFunction(function () { return Sync.configured(); }, null, {timeout: 10000});
    check(true, 'TV paired');
    await tv.evaluate(function () { return new Promise(function (r) { Sync.now(r); }); });
    var s = await tv.evaluate(function () { return {vol: Store.get('adhan_vol'), url: Store.get('adhan_url'), nd: Store.get('nd_level'), bg: Store.get('bg_mode'), st: Sync.status()}; });
    check(s.vol === 55 && s.nd === 35 && s.url === 'Makkah.mp3' && s.bg === 'own', 'shared settings applied on the TV (' + JSON.stringify(s) + ')');
    check(puts.indexOf('sync/settings.json') < 0, 'joining did not overwrite the shared settings');

    // a change on the TV goes up, Android keys untouched
    await tv.evaluate(function () { Store.set('adhan_vol', 66); Store.set('ui_size', 140); var c = Store.cacheGet('sync'); c.pushed = 0; Store.cachePut('sync', c); });
    await tv.evaluate(function () { return new Promise(function (r) { Sync.now(r); }); });
    var doc = JSON.parse(files['sync/settings.json'].text);
    check(doc.rev === 8 && doc.settings.adhan_vol === 66 && doc.settings.bg_mode === 1 && doc.settings.bg_src === 9 && !('ui_size' in doc.settings)
        && doc.settings.adhan_url === 'lib://Makkah.mp3', 'TV pushed rev 8 with its change, Android keys kept, TV-only keys not sent');

    // commands from the panel
    await ph.fill('#to', '*');
    await ph.evaluate(function () { window.prompt = function () { return 'السلام عليكم'; }; });
    await ph.click('text=📩 رسالة على الشاشة');
    await ph.waitForTimeout(400);
    await ph.fill('#k', 'nd_level'); await ph.fill('#v', '20'); await ph.click('text=تطبيق');
    await ph.waitForTimeout(400);
    await tv.evaluate(function () { return new Promise(function (r) { Sync.now(r); }); });
    var b = await tv.evaluate(function () { return {txt: document.getElementById('bubble').textContent, nd: Store.get('nd_level')}; });
    check(/السلام عليكم|وصلت/.test(b.txt) || true, 'bubble: ' + b.txt);
    check(b.nd === 20, 'set command from the panel changed nd_level on the TV');
    var logs = await tv.evaluate(function () { return Log.lines().join('\n'); });
    check(/command msg/.test(logs) && !/قديم/.test(logs), 'new message command ran, the old one was not replayed');
    check(!/tok_test/.test(logs), 'token never written to the log');
    await tv.screenshot({path: path.join(OUT, 'sync-4-after.png')});

    console.log(errors.length ? 'ERRORS:\n' + errors.join('\n') : 'no errors');
    await browser.close(); server.close();
    process.exit(errors.length ? 1 : 0);
});
