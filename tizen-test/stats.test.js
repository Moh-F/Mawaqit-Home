// Unit tests for tizen/js/stats.js (error reports, statistics, notices) - run: node tizen-test/stats.test.js
'use strict';
var assert = require('assert'), fs = require('fs'), vm = require('vm'), path = require('path'), nodeCrypto = require('crypto');
var mem = {}, sent = [], status = 200, answer = {}, timers = [];
var ctx = {console: {log: function () {}}, JSON: JSON, Uint8Array: Uint8Array, Error: Error,
    setTimeout: function (f, ms) { timers.push([f, ms]); return timers.length; }, setInterval: function () {}, clearTimeout: function () {},
    crypto: {getRandomValues: function (a) { nodeCrypto.randomFillSync(a); return a; }}, navigator: {userAgent: 'test'},
    localStorage: {getItem: function (k) { return mem.hasOwnProperty(k) ? mem[k] : null; }, setItem: function (k, v) { mem[k] = String(v); }},
    XMLHttpRequest: function () {
        var x = this;
        x.open = function (m, u) { x.u = u; };
        x.setRequestHeader = function () {};
        x.send = function (b) { sent.push({url: x.u, body: JSON.parse(b)}); x.readyState = 4; x.status = status; x.responseText = JSON.stringify(answer); x.onreadystatechange(); };
    }};
ctx.window = ctx;
vm.createContext(ctx);
['i18n.js', 'lang-en.js', 'lang-de.js', 'core.js', 'store.js', 'stats.js'].forEach(function (f) {
    vm.runInContext(fs.readFileSync(path.join(__dirname, '..', 'tizen', 'js', f), 'utf8'), ctx, {filename: f});
});
var Log = ctx.Log, Store = ctx.Store, S = ctx.Stats._;
var n = 0;
function t(name, fn) { fn(); n++; console.log('ok - ' + name); }
S.version('1.13.1');

t('an error is queued once, with its stack and cleaned context', function () {
    Log.info('LOC', 'city Berlin -> Saarbrucken');
    Log.info('PRAYER', 'My Mosque: 06:28 12:28 14:18 16:37 18:07');
    Log.info('SYNC', 'paired with someone/repo');
    Log.info('ADHAN', 'start fajr https://example.org/a.mp3?token=abc');
    Log.err('WA', new Error('decode https://example.org/secret/x.mp3 failed'));
    Log.err('WA', new Error('decode https://example.org/secret/x.mp3 failed'));
    var q = S.queue();
    assert.strictEqual(q.length, 1);
    assert.strictEqual(q[0].m, 'decode <url> failed');
    assert.ok(/\n\s+at /.test(q[0].st));
    assert.ok(/start fajr <url>/.test(q[0].ctx));
    assert.ok(!/example|Mosque|Saarbr|someone|06:28|abc/.test(JSON.stringify(q)), JSON.stringify(q));
    assert.strictEqual(JSON.parse(mem[Object.keys(mem).filter(function (k) { return /cache\.reports$/.test(k); })[0]]).length, 1);   // survives a restart
    assert.deepStrictEqual(timers.map(function (x) { return x[1]; }), [60000]);
});

t('network errors stay on the TV', function () {
    ['HTTP 0 https://mawaqit.net/ar/x', 'timeout https://x', 'no prayer times from the mosque page: HTTP 503 u (no adhan until it loads)', 'image https://x', 'لا اتصال']
        .forEach(function (m) { Log.err('X', new Error(m)); });
    assert.strictEqual(S.queue().length, 1);
    Log.err('PRAYER', 'no prayer times from the mosque page: page payload could not be read (no adhan until it loads)');
    assert.strictEqual(S.queue().length, 2);
});

t('reports stay until the dashboard took them', function () {
    status = 0;
    S.sendReports();
    assert.strictEqual(S.queue().length, 2);
    status = 200;
    S.sendReports();
    assert.strictEqual(S.queue().length, 0);
    var b = sent[1].body;
    assert.strictEqual(sent[1].url, 'https://apps-dashboard.moh-online83.workers.dev/v1/report');
    assert.deepStrictEqual([b.app, b.ver, b.build, b.kind, b.reports.length], ['mawaqit-home-tizen', '1.13.1', 11301, 'tv', 2]);
    assert.ok(/^[0-9a-f]{32}$/.test(b.id));
    assert.strictEqual(b.id, sent[0].body.id);
});

t('ping: message once, block, old version', function () {
    var shown = [];
    ctx.Stats.show = function (x, done) { shown.push(x.text); done(); };
    answer = {message: {id: 'm1', ar: 'مرحبا', en: 'hi'}, minBuild: 0, blocked: false};
    S.ping(); S.ping();
    assert.deepStrictEqual(shown, ['مرحبا']);
    assert.strictEqual(sent[2].body.errors, 3);       // every occurrence counts, also a repeated one
    assert.strictEqual(sent[3].body.errors, 0);
    assert.strictEqual(S.notice({minBuild: 11301}), null);
    assert.ok(/قديمة/.test(S.notice({minBuild: 11400}).text));
    assert.ok(/حظر/.test(S.notice({blocked: true}).text));
    ctx.I18N.use('de');                               // the message in the language of the TV, else in English
    assert.strictEqual(S.notice({message: {id: 'm2', ar: 'مرحبا', en: 'hi', de: 'hallo'}}).text, 'hallo');
    assert.strictEqual(S.notice({message: {id: 'm2', ar: 'مرحبا', en: 'hi'}}).text, 'hi');
    assert.strictEqual(S.notice({message: {id: 'm2', ar: 'مرحبا'}}).text, 'مرحبا');
    ctx.I18N.use('ar');
});

t('nothing is sent when switched off, and the id is not part of a backup', function () {
    Store.set('stats', false);
    var c = sent.length;
    Log.err('X', new Error('while off'));
    S.ping(); S.sendReports();
    assert.strictEqual(sent.length, c);
    assert.strictEqual(S.queue().length, 0);
    assert.ok(!('stats_id' in Store.snapshot()));
});
console.log(n + ' tests passed');
