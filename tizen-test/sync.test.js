// Unit tests for tizen/js/sync.js (settings mapping with the Android app, commands, pairing crypto) - run: node tizen-test/sync.test.js
'use strict';
var assert = require('assert'), fs = require('fs'), vm = require('vm'), path = require('path'), nodeCrypto = require('crypto');
var ctx = {console: console, Buffer: Buffer, decodeURIComponent: decodeURIComponent, escape: escape, unescape: unescape,
    encodeURIComponent: encodeURIComponent, Uint8Array: Uint8Array,
    btoa: function (s) { return Buffer.from(s, 'binary').toString('base64'); },
    atob: function (s) { return Buffer.from(s, 'base64').toString('binary'); },
    crypto: {getRandomValues: function (a) { nodeCrypto.randomFillSync(a); return a; }}};
var mem = {};
ctx.localStorage = {getItem: function (k) { return mem.hasOwnProperty(k) ? mem[k] : null; }, setItem: function (k, v) { mem[k] = String(v); },
    removeItem: function (k) { delete mem[k]; }, key: function (i) { return Object.keys(mem)[i]; }, get length() { return Object.keys(mem).length; }};
ctx.window = ctx;
vm.createContext(ctx);
['i18n.js', 'core.js', 'data.js', 'store.js', 'crypto.js', 'sync.js'].forEach(function (f) {
    vm.runInContext(fs.readFileSync(path.join(__dirname, '..', 'tizen', 'js', f), 'utf8'), ctx, {filename: f});
});
var Store = ctx.Store, X = ctx.Sync._, D = Store.DEFAULTS;
var n = 0;
function t(name, fn) { fn(); n++; console.log('ok - ' + name); }

t('device-bound and differently typed keys never travel', function () {
    var s = X.shared(D);
    ['bg_mode', 'w_city', 'cd_events', 'quran_items', 'ui_size', 'pos_clock', 'fav_apps', 'back_stay', 'adhan_tv_vol', 'adhan_tv_vol_fajr', 'alarm_test_at']
        .forEach(function (k) { assert.ok(s.indexOf(k) < 0, k); });
    ['adhan_on', 'adhan_vol', 'iq_0', 'nd_level', 'adhan_url', 'adhan_p2', 'url'].forEach(function (k) { assert.ok(s.indexOf(k) >= 0, k); });
});

t('Android sound paths map to the TV catalogue and back', function () {
    assert.strictEqual(X.fromRemote('adhan_url', 'lib://Makkah.mp3', 'x'), 'Makkah.mp3');
    assert.strictEqual(X.fromRemote('adhan_url', 'https://x.org/a.mp3', 'x'), 'https://x.org/a.mp3');
    assert.strictEqual(X.fromRemote('adhan_url', '/storage/emulated/0/a.mp3', 'x'), undefined);
    assert.strictEqual(X.fromRemote('adhan_url', 'lib://Unknown.mp3', 'x'), undefined);
    assert.strictEqual(X.fromRemote('adhan_url', '', 'x'), '');
    assert.strictEqual(X.toRemote('adhan_dua_url', 'Dua_Afasy.mp3'), 'lib://Dua_Afasy.mp3');
    assert.strictEqual(X.toRemote('adhan_url', ''), '');
    assert.strictEqual(X.remoteKey('adhan_p3'), 'adhan_p_3');
    assert.strictEqual(X.localKey('adhan_p_3'), 'adhan_p3');
});

t('incoming takes only usable values that differ', function () {
    var get = function (k) { return D[k]; };
    var ch = X.incoming({adhan_vol: 55, adhan_on: 'yes', iq_1: 12.5, adhan_mask: 31, bg_mode: 1, ui_size: 140,
        adhan_p_2: 'lib://Makkah.mp3', w_lat: 49.2, unknown_android_key: 3}, D, get);
    assert.deepStrictEqual(JSON.parse(JSON.stringify(ch)), {adhan_vol: 55, adhan_p2: 'Makkah.mp3', w_lat: 49.2});
});

t('outgoing keeps Android keys and never changes their JSON type', function () {
    var vals = {url: '', adhan_vol: 70, adhan_on: false, adhan_url: 'Makkah.mp3', ui_size: 150, bg_mode: 'live', st_0: 5, w_lat: 49.24};
    var get = function (k) { return vals.hasOwnProperty(k) ? vals[k] : D[k]; };
    var remote = {bg_mode: 2, bg_src: 9, adhan_vol: 80, adhan_on: true, nd_level: '40'};
    var out = X.outgoing(remote, D, get);
    assert.strictEqual(out.bg_mode, 2);              // Android's own meaning untouched
    assert.strictEqual(out.bg_src, 9);               // Android-only key kept
    assert.strictEqual(out.adhan_vol, 70);
    assert.strictEqual(out.adhan_on, false);
    assert.strictEqual(out.adhan_url, 'lib://Makkah.mp3');
    assert.strictEqual(out.nd_level, '40');          // type clash: left alone
    assert.ok(!('ui_size' in out));                  // TV only
    assert.strictEqual(out.st_0, 5);                 // TV-only key that Android stores and ignores
    assert.strictEqual(out.w_lat, 49.24);
    assert.strictEqual(remote.adhan_vol, 80);        // input not modified
});

t('commands: no replay on first run, target and age filters', function () {
    var now = 10000000000;
    var cmds = [{id: now - 1000, t: 'msg', to: '*'}, {id: now - 500, t: 'stop', to: 'other'}, {id: now - 20 * 60000, t: 'wake', to: '*'},
        {id: now - 100, t: 'adhan_test', to: 'Samsung UE50MU6170'}];
    var first = X.newCommands(cmds, -1, ['abc', 'Samsung UE50MU6170'], now);
    assert.strictEqual(first.run.length, 0);
    assert.strictEqual(first.max, now - 100);
    var r = X.newCommands(cmds, now - 30 * 60000, ['abc', 'Samsung UE50MU6170'], now);
    assert.strictEqual(r.run.map(function (c) { return c.t; }).join(), 'msg,adhan_test');
    assert.strictEqual(r.max, now - 100);
});

t('pairing message from the phone page (WebCrypto AES-GCM) opens on the TV', function () {
    var key = nodeCrypto.randomBytes(32), iv = nodeCrypto.randomBytes(12);
    var c = nodeCrypto.createCipheriv('aes-256-gcm', key, iv);
    var enc = Buffer.concat([c.update(JSON.stringify({repo: 'Moh-F/mawaqit-sync', tok: 'ghp_تجربة'}), 'utf8'), c.final()]);
    var all = Buffer.concat([Buffer.from([1]), iv, enc, c.getAuthTag()]);
    var C = ctx.MHCrypto;
    var o = JSON.parse(C.fromUtf8(C.decryptBytes(C.fromBase64(all.toString('base64')), Array.prototype.slice.call(key))));
    assert.strictEqual(o.repo, 'Moh-F/mawaqit-sync');
    assert.strictEqual(o.tok, 'ghp_تجربة');
    all[20] ^= 1;
    assert.throws(function () { C.decryptBytes(C.fromBase64(all.toString('base64')), Array.prototype.slice.call(key)); });
});

console.log(n + ' tests passed');
