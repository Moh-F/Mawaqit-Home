/*
 * Copies the app into a package folder for the .wgt: all scripts joined into js/mh.js (order of index.html), started
 * through js/boot.js (shell/boot.js), which runs a newer downloaded version when there is one.
 * Also returns the content of that download (tizen-ota-s<shell>.json, published with every TV release, read by js/ota.js):
 * page + scripts + CSS. Everything else (config.xml, icon, fonts, audio, images, data, the loader) only exists in the
 * package: shell/shell.json holds its fingerprint and number. When one of those changes, `node tizen/tools/stage.js --shell`
 * raises the number, and TVs then need one install from the computer; the unit test fails until that was done.
 */
'use strict';
var fs = require('fs'), path = require('path'), crypto = require('crypto');

var SCRIPT = /^[ \t]*<script src="js\/([\w.-]+\.js)"><\/script>[ \t]*\r?\n/gm;
var ASSETS = ['audio', 'data', 'fonts', 'img', 'icon.png'];
var DIR = path.join(__dirname, '..');

function read(dir, f) { return fs.readFileSync(path.join(dir, f), 'utf8').replace(/\r\n/g, '\n'); }

function version(dir) { return /<widget[^>]*\sversion="([\d.]+)"/.exec(read(dir, 'config.xml'))[1]; }

function build(v) {
    var p = v.split('.').map(Number);
    if (p.length !== 3 || p.some(function (x) { return !(x >= 0 && x < 100); })) throw new Error('version must be X.Y.Z, each below 100');
    return p[0] * 10000 + p[1] * 100 + p[2];
}

function files(dir, f) {
    var p = path.join(dir, f);
    if (!fs.statSync(p).isDirectory()) return [f];
    return fs.readdirSync(p).sort().reduce(function (a, x) { return a.concat(files(dir, f + '/' + x)); }, []);
}

/** Fingerprint of everything a download cannot replace (the version number in config.xml does not count). */
function fingerprint(dir) {
    var h = crypto.createHash('sha256');
    ASSETS.reduce(function (a, f) { return a.concat(files(dir, f)); }, []).forEach(function (f) {
        h.update(f + '\0').update(crypto.createHash('sha256').update(fs.readFileSync(path.join(dir, f))).digest());
    });
    h.update(read(dir, 'config.xml').replace(/(<widget[^>]*\sversion=")[\d.]+"/, '$1"'));
    h.update(read(dir, 'shell/boot.js'));
    h.update(read(dir, 'index.html').split('<body>')[0]);
    return h.digest('hex');
}

function stage(dir, out) {
    var shell = JSON.parse(read(dir, 'shell/shell.json'));
    if (shell.fingerprint !== fingerprint(dir)) throw new Error('package files changed: run node tizen/tools/stage.js --shell');
    fs.rmSync(out, {recursive: true, force: true});
    fs.mkdirSync(path.join(out, 'js'), {recursive: true});
    ASSETS.concat(['config.xml', 'css']).forEach(function (f) { fs.cpSync(path.join(dir, f), path.join(out, f), {recursive: true}); });

    var html = read(dir, 'index.html'), names = [], m;
    SCRIPT.lastIndex = 0;
    while ((m = SCRIPT.exec(html))) names.push(m[1]);
    fs.readdirSync(path.join(dir, 'js')).forEach(function (f) {
        if (names.indexOf(f) < 0) throw new Error('index.html does not load js/' + f);
    });
    var js = names.map(function (n) { return '/* ---- js/' + n + ' */\n' + read(dir, 'js/' + n).replace(/\s+$/, '') + '\n;\n'; }).join('');
    fs.writeFileSync(path.join(out, 'js', 'mh.js'), js);

    var v = version(dir), b = build(v);
    if (js.indexOf("var VERSION = '" + v + "'") < 0) throw new Error('VERSION in js/app.js is not ' + v + ' (config.xml)');
    var boot = read(dir, 'shell/boot.js').replace('var SHELL = 0;', 'var SHELL = ' + shell.shell + ';').replace('var BUILD = 0;', 'var BUILD = ' + b + ';');
    if (boot.indexOf('var SHELL = ' + shell.shell + ';') < 0 || boot.indexOf('var BUILD = ' + b + ';') < 0) throw new Error('shell/boot.js: markers missing');
    fs.writeFileSync(path.join(out, 'js', 'boot.js'), boot);

    var first = true;
    fs.writeFileSync(path.join(out, 'index.html'), html.replace(SCRIPT, function () {
        if (!first) return '';
        first = false;
        return '<script src="js/boot.js"></script>\n';
    }));
    var body = html.split('<body>')[1].split('<script')[0];
    // the CSS becomes a <style> in index.html: its addresses are then relative to the package root, not to css/
    var css = read(dir, 'css/app.css').replace(/url\((['"]?)\.\.\//g, 'url($1');
    return {version: v, build: b, shell: shell.shell, jsLen: js.length, cssLen: css.length, htmlLen: body.length, js: js, css: css, html: body};
}

module.exports = {stage: stage, fingerprint: fingerprint, version: version, build: build, DIR: DIR};

if (require.main === module) {
    if (process.argv[2] === '--shell') {
        var file = path.join(DIR, 'shell', 'shell.json');
        var old = fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')) : {shell: 0}, fp = fingerprint(DIR);
        if (old.fingerprint === fp) console.log('package files unchanged, shell stays ' + old.shell);
        else {
            fs.writeFileSync(file, JSON.stringify({shell: old.shell + 1, fingerprint: fp}, null, 2) + '\n');
            console.log('shell ' + old.shell + ' -> ' + (old.shell + 1) + ': TVs need one install from the computer for this version');
        }
    } else {
        var o = stage(DIR, process.argv[2] || path.join(DIR, '..', 'dist', 'tizen-stage'));
        console.log('staged v' + o.version + ' (shell ' + o.shell + ', ' + Math.round(o.js.length / 1024) + ' KB of scripts)');
    }
}
