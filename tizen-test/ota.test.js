// Unit tests for the update without a computer (tizen/js/ota.js, tizen/tools/stage.js) - run: node tizen-test/ota.test.js
'use strict';
var assert = require('assert'), fs = require('fs'), os = require('os'), path = require('path'), vm = require('vm');
var S = require('../tizen/tools/stage');
var ctx = {console: console};
vm.createContext(ctx);
vm.runInContext(fs.readFileSync(path.join(S.DIR, 'js', 'ota.js'), 'utf8'), ctx);
var X = ctx.Ota._, n = 0;
function t(name, fn) { fn(); n++; console.log('ok - ' + name); }
function rel(v, shells, more) {
    var r = {tag_name: 'tizen-v' + v, assets: [{name: 'x.wgt'}].concat(shells.map(function (s) { return {name: 'tizen-ota-s' + s + '.json', browser_download_url: v}; }))};
    for (var k in more) r[k] = more[k];
    return r;
}

t('newest by version, not by date; other releases are ignored', function () {
    var r = X.pick([rel('1.9.9', [1]), {tag_name: 'latest', assets: [{name: 'a.apk'}]}, rel('1.15.2', [1]), rel('1.16.0', [], {}), rel('1.17.0', [1], {draft: true}), rel('1.15.10', [1])], 11400, 1, []);
    assert.strictEqual(r.best.version, '1.15.10');
    assert.strictEqual(r.pc, '');
    assert.strictEqual(X.pick([rel('1.14.0', [1])], 11400, 1, []).best, null);
});

t('a failed version is skipped, one that needs a newer package is reported', function () {
    var l = [rel('1.17.0', [2]), rel('1.16.0', [1]), rel('1.15.0', [1])];
    var r = X.pick(l, 11400, 1, [11600]);
    assert.strictEqual(r.best.version, '1.15.0');
    assert.strictEqual(r.pc, '1.17.0');
    assert.strictEqual(X.pick(l, 11400, 2, []).best.version, '1.17.0');
});

t('a trial build for a test device is taken like a release, anything else is ignored', function () {
    var files = [{name: 'tizen-ota-s1.json', browser_download_url: 'trial'}];
    var x = X.trialRelease(JSON.stringify({version: '1.15.0', build: 11500, assets: files, trial: true}));
    assert.strictEqual(X.pick([rel('1.14.0', [1])].concat(x), 11400, 1, []).best.url, 'trial');
    assert.strictEqual(X.pick([rel('1.15.1', [1])].concat(x), 11400, 1, []).best.version, '1.15.1');
    ['', '<html>', 'null', '{"error":"github"}', '{"trial":true,"version":"x","assets":[]}', '{"trial":true,"version":"1.15.0"}', JSON.stringify({version: '1.15.0', assets: files})]
        .forEach(function (a) { assert.strictEqual(X.trialRelease(a), null, a); });
});

var out = fs.mkdtempSync(path.join(os.tmpdir(), 'mh-stage-')), o = S.stage(S.DIR, out);
t('package: loader + joined scripts, shell number and versions agree (else: node tizen/tools/stage.js --shell)', function () {
    var html = fs.readFileSync(path.join(out, 'index.html'), 'utf8');
    assert.strictEqual((html.match(/<script src="js\//g) || []).length, 1);
    assert.ok(html.indexOf('js/boot.js') > 0 && fs.existsSync(path.join(out, 'audio', 'Makkah.mp3')) && !fs.existsSync(path.join(out, 'tools')));
    assert.ok(o.css.indexOf('../') < 0 && o.css.indexOf("url('fonts/") > 0);
    assert.ok(o.html.indexOf('id="stage"') > 0 && o.html.indexOf('id="aFx"') > 0 && o.html.indexOf('<script') < 0);
});
fs.rmSync(out, {recursive: true, force: true});

t('download is checked before it is kept', function () {
    var want = {version: o.version, build: o.build};
    function bad(change, re) { var c = JSON.parse(JSON.stringify(o)); change(c); assert.throws(function () { X.validate(c, want, o.shell); }, re); }
    assert.strictEqual(X.validate(o, want, o.shell).build, o.build);
    bad(function (c) { c.js = c.js.slice(0, -10); }, /incomplete/);
    bad(function (c) { c.html = ''; }, /incomplete/);
    bad(function (c) { c.version = '9.9.9'; }, /another version/);
    bad(function (c) { c.shell = o.shell + 1; }, /newer package/);
    bad(function (c) { c.js += '}'; c.jsLen++; }, /Unexpected token/);
});

console.log(n + ' tests passed');
