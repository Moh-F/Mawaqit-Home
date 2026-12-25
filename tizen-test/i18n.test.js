// Languages of the Tizen app: every Arabic text in the code is wrapped and translated - run: node tizen-test/i18n.test.js
'use strict';
var assert = require('assert'), fs = require('fs'), path = require('path');
var JS = path.join(__dirname, '..', 'tizen', 'js');
var LETTER = /[\u0620-\u064A]/;
var n = 0;
function t(name, fn) { fn(); n++; console.log('ok - ' + name); }

global.window = undefined;
var I18N = require('../tizen/js/i18n.js');
['lang-en.js', 'lang-de.js'].forEach(function (f) { new Function('I18N', fs.readFileSync(path.join(JS, f), 'utf8'))(I18N); });
var dict = I18N._.dict;
var MHData = new Function('I18N', fs.readFileSync(path.join(JS, 'data.js'), 'utf8') + '\nreturn MHData;')(I18N);
var dataCells = I18N._.cells.slice();

/** Every string literal of a script, comments and regular expressions skipped: [{v, at, before}] (before = the code just ahead of it). */
function strings(src) {
    var out = [], i = 0, last = '';
    while (i < src.length) {
        var c = src[i], d = src.substr(i, 2);
        if (d === '//') { i = src.indexOf('\n', i); if (i < 0) break; continue; }
        if (d === '/*') { i = src.indexOf('*/', i) + 2; continue; }
        if (c === '/' && (/[(,=:\[!&|?{};+\n]/.test(last || '\n') || /\breturn\s*$/.test(src.slice(Math.max(0, i - 12), i)))) {
            var cls = false;
            for (i++; cls || src[i] !== '/'; i++) { if (src[i] === '\\') i++; else if (src[i] === '[') cls = true; else if (src[i] === ']') cls = false; }
            last = '/'; i++; continue;
        }
        if (c === '\'' || c === '"') {
            var s = i;
            for (i++; src[i] !== c; i++) if (src[i] === '\\') i++;
            i++;
            out.push({v: new Function('return ' + src.slice(s, i))(), at: src.slice(0, s).split('\n').length, before: src.slice(Math.max(0, s - 40), s)});
            last = c; continue;
        }
        if (/\S/.test(c)) last = c;
        i++;
    }
    return out;
}

// Arabic that is not a text of the interface
var NOT_UI = [/^بِسْمِ ٱللَّهِ/, /^بسم الله الرحمن الرحيم$/, /^ا$/];
var keys = {}, loose = [];
fs.readdirSync(JS).filter(function (f) { return !/^(i18n|data|lang-.*)\.js$/.test(f); }).forEach(function (f) {
    var src = fs.readFileSync(path.join(JS, f), 'utf8'), tables = [], re = /I18N\.table\(/g, m;
    while ((m = re.exec(src))) {                                // lines from the call to its closing bracket
        var depth = 1, j = re.lastIndex;
        for (; depth; j++) depth += src[j] === '(' ? 1 : src[j] === ')' ? -1 : 0;
        var line = function (p) { return src.slice(0, p).split('\n').length; }, ctx = /, '(\w+)'\)$/.exec(src.slice(m.index, j));
        tables.push({from: line(m.index), to: line(j), ctx: ctx ? ctx[1] + '|' : ''});
    }
    strings(src).forEach(function (s) {
        var c = /\bI18N\.ctx\('(\w+)', $/.exec(s.before);
        if (/\b(T|I18N\.key)\($/.test(s.before)) keys[s.v] = f + ':' + s.at;
        else if (c) keys[c[1] + '|' + s.v] = f + ':' + s.at;
        else if (LETTER.test(s.v) && !NOT_UI.some(function (r) { return r.test(s.v); })) {
            var tb = tables.filter(function (x) { return s.at >= x.from && s.at <= x.to; })[0];
            if (tb) keys[tb.ctx + s.v] = f + ':' + s.at; else loose.push(f + ':' + s.at + ' ' + s.v);
        }
    });
});
strings(fs.readFileSync(path.join(JS, 'data.js'), 'utf8')).forEach(function (s) { if (/I18N\.key\($/.test(s.before)) keys[s.v] = 'data.js:' + s.at; });

t('every Arabic text in the code goes through T() / I18N', function () {
    assert.ok(Object.keys(keys).length > 500, 'found ' + Object.keys(keys).length);
    assert.deepStrictEqual(loose, []);
});

t('every text has an English and a German translation', function () {
    ['en', 'de'].forEach(function (l) {
        assert.deepStrictEqual(Object.keys(keys).filter(function (k) { return !dict[l].hasOwnProperty(k); }).map(function (k) { return l + ' ' + keys[k] + ' ' + k; }), []);
    });
    dataCells.forEach(function (c) { assert.ok(dict.en[c.ctx + '|' + c.ar] || dict.en[c.ar], 'data.js: ' + c.ar); });
});

t('translations keep the placeholders, the line breaks and the spaces at both ends', function () {
    var ph = function (s) { return (s.match(/\{\d\}|\n/g) || []).sort().join(); };
    ['en', 'de'].forEach(function (l) {
        Object.keys(dict[l]).forEach(function (k) {
            var v = dict[l][k], a = k.replace(/^[a-z]+\|/, '');
            assert.strictEqual(ph(v), ph(a), l + ': ' + k);
            assert.strictEqual(/^\s/.test(v) + '' + /\s$/.test(v), /^\s/.test(a) + '' + /\s$/.test(a), l + ' spaces: "' + k + '"');
        });
    });
});

t('only glyphs of the bundled fonts: Latin-1 and a few signs', function () {
    ['en', 'de'].forEach(function (l) {
        Object.keys(dict[l]).forEach(function (k) {
            var odd = dict[l][k].replace(/[\n\u0020-\u00FF–—•…„“”★⚠✓✗⟳●]/g, '');
            assert.ok(!odd || dict[l][k] === k, l + ': ' + dict[l][k]);
        });
    });
});

t('the key hints have the same keys in every language ("OK: …   •   Back: …")', function () {
    Object.keys(keys).filter(function (k) { return k.split('   •   ').length > 1 && /: /.test(k); }).forEach(function (k) {
        ['en', 'de'].forEach(function (l) {
            assert.strictEqual(dict[l][k].split('   •   ').length, k.split('   •   ').length, l + ': ' + k);
            dict[l][k].split('\n')[0].split('   •   ').forEach(function (p) { assert.ok((p.match(/:/g) || []).length <= 1, l + ': one ":" per key: ' + p); });
        });
    });
});

t('T: Arabic stays as written, other languages fall back to English, then to Arabic', function () {
    var T = I18N.T;
    assert.strictEqual(I18N.lang(), 'ar');
    assert.strictEqual(T('أذان {0}', 'العصر'), 'أذان العصر');
    I18N.use('de');
    assert.strictEqual(T('أذان {0}', 'Asr'), 'Asr-Adhan');
    assert.strictEqual(T('من {0} إلى {1}{2}', '{1}', 5, ''), 'Von {1} bis 5');            // arguments are not read as placeholders
    assert.strictEqual(T('نص بلا ترجمة'), 'نص بلا ترجمة');
    I18N.add('en', {'إنجليزي فقط': 'English only'});
    assert.strictEqual(T('إنجليزي فقط'), 'English only');
    I18N.use('ar');
});

t('lists change in place and back; equal words keep their own meaning', function () {
    I18N.use('en');
    assert.strictEqual(MHData.PRAYERS[0], 'Fajr');
    assert.strictEqual(MHData.SURAHS[88], 'Al-Fajr');
    assert.strictEqual(MHData.SURAHS[113], 'An-Nas');
    assert.strictEqual(MHData.DAY_NAMES[5], 'Friday');
    I18N.use('de');
    assert.strictEqual(MHData.DAY_NAMES[5], 'Freitag');
    assert.strictEqual(MHData.SURAHS[17], 'Al-Kahf');
    assert.ok(LETTER.test(MHData.DUA_TEXT) && LETTER.test(MHData.AFTER_AZKAR[0].t), 'the du\'a and the adhkar stay Arabic');
    I18N.use('ar');
    assert.strictEqual(MHData.SURAHS[88], 'الفجر');
    assert.strictEqual(MHData.DAY_NAMES[5], 'الجمعة');
});

t('the language: chosen, or the TV\'s, or English', function () {
    assert.strictEqual(I18N.resolve('ar', 'de-DE'), 'ar');
    assert.strictEqual(I18N.resolve('auto', 'de-DE'), 'de');
    assert.strictEqual(I18N.resolve('auto', 'ar'), 'ar');
    assert.strictEqual(I18N.resolve('auto', 'tr-TR'), 'en');
    assert.strictEqual(I18N.resolve('auto', ''), 'en');
});

console.log(n + ' tests passed');
