// Unit tests for tizen/js/core.js - run: node tizen-test/core.test.js
'use strict';
var assert = require('assert');
var C = require('../tizen/js/core.js');
var n = 0;
function t(name, fn) { fn(); n++; console.log('ok - ' + name); }

t('parseHm accepts only complete HH:mm values with shared digit rules', function () {
    assert.strictEqual(C.parseHm('05:30'), 330);
    assert.strictEqual(C.parseHm('05:42'), 342);
    assert.strictEqual(C.parseHm(' 7:05 '), 425);
    assert.strictEqual(C.parseHm('٢١:٣٠'), 1290);
    assert.strictEqual(C.parseHm('۲۱:۴۵'), 1305);
    assert.strictEqual(C.parseHm('05:30xyz'), -1);
    assert.strictEqual(C.parseHm('24:00'), -1);
    assert.strictEqual(C.parseHm('05:60'), -1);
    assert.strictEqual(C.parseHm('5:3'), -1);
    assert.strictEqual(C.parseHm('05.30'), -1);
    assert.strictEqual(C.parseHm('05،30'), -1);
    assert.strictEqual(C.parseHm(null), -1);
    assert.strictEqual(C.hm(342), '05:42');
    assert.strictEqual(C.hm(-10), '23:50');
});

var page = '<html><script>var x = 1;\n var confData = {"name":"Masjid {Test}","times":["06:10","12:30","15:01","17:20","18:45"],'
    + '"shuruq":"07:50","jumua":"13:00","latitude":"49.24","longitude":"6.99","hijriAdjustment":-1,'
    + '"iqamaCalendar":[' + Array(12).fill('{"1":["+20","+10","15:20","+5","19:00"]}').join(',') + '],'
    + '"calendar":[' + Array(12).fill('{"1":["06:00","07:40","12:00","14:00","16:00","18:00"]}').join(',') + ']};\n</script></html>';

t('after an event: old settings until one is chosen, then the chosen one', function () {
    var A = C.AFTER;
    ['adhan', 'iqama'].forEach(function (e) {
        assert.strictEqual(C.afterMode(e, -1, true, 0), A.LAST);
        assert.strictEqual(C.afterMode(e, -1, false, 1), A.HOME);
    });
    ['quran', 'azkar', 'sleep'].forEach(function (e) {
        assert.strictEqual(C.afterMode(e, -1, true, 0), A.HOME);
        assert.strictEqual(C.afterMode(e, -1, true, 1), A.LAST);
        assert.strictEqual(C.afterMode(e, -1, false, 1), A.HOME);      // up to 1.14 adhan_return off also held these back
    });
    assert.strictEqual(C.afterMode('adhan', A.HOME, true, 1), A.HOME);
    assert.strictEqual(C.afterMode('quran', A.APP, false, 0), A.APP);
    assert.strictEqual(C.afterTarget(A.LAST, true, false, false), A.LAST);
    assert.strictEqual(C.afterTarget(A.LAST, false, true, false), A.HOME);   // nothing was open before
    assert.strictEqual(C.afterTarget(A.APP, false, true, false), A.APP);
    assert.strictEqual(C.afterTarget(A.APP, true, false, false), A.HOME);
    assert.strictEqual(C.afterTarget(A.APP, true, true, true), A.HOME);      // started by hand
    assert.deepStrictEqual(['ms', 'sleep', 'after'].map(C.afterAzkarEvent), ['azkar', 'sleep', 'iqama']);
});

t('extractConfData handles braces in strings', function () {
    var c = C.extractConfData(page);
    assert.ok(c);
    assert.strictEqual(c.name, 'Masjid {Test}');
    assert.strictEqual(C.extractConfData('<html>nothing</html>'), null);
});

t('parseConf: always the calendar of the date, never the (possibly weeks-old) confData.times', function () {
    var c = C.extractConfData(page);
    var d = new Date();
    d.setMonth(d.getMonth() + 1, 1);
    var p = C.parseConf(c, d);
    assert.deepStrictEqual(p.times, [360, 720, 840, 960, 1080]);
    assert.strictEqual(p.shuruq, 460);
    assert.deepStrictEqual(p.iqama, [380, 730, 920, 965, 1140]);
    assert.strictEqual(p.jumua, 780);
    assert.strictEqual(p.lat, 49.24);
    assert.strictEqual(p.hijriAdj, -1);
    var today = new Date();
    if (today.getDate() === 1) assert.deepStrictEqual(C.parseConf(c, today).times, [360, 720, 840, 960, 1080]);
    else assert.strictEqual(C.parseConf(c, today), null);      // no calendar entry for today -> no times (no guessing)
});

t('parseConf limits mosque-relative iqama to 600 minutes and preserves next-day offset', function () {
    var d = new Date(2026, 0, 1), cal = [], iq = [];
    for (var i = 0; i < 12; i++) { cal.push({}); iq.push({}); }
    cal[0]['1'] = ['05:00', '12:00', '14:00', '16:00', '18:00'];
    iq[0]['1'] = ['+601', '+0', '+10', '+5', '+600'];
    var p = C.parseConf({calendar: cal, iqamaCalendar: iq}, d);
    assert.deepStrictEqual(p.iqama, [-1, 720, 850, 965, 1680]);
});

t('parseConf: no calendar -> null even when confData.times exists', function () {
    assert.strictEqual(C.parseConf({times: ['06:10', '12:30', '15:01', '17:20', '18:45']}, new Date()), null);
});

t('extractConfData decodes the obfuscated screen-payload of desktop pages', function () {
    var conf = {name: 'بيتي', calendar: [{'16': ['06:28', '08:16', '12:28', '14:18', '16:37', '18:07']}]};
    var json = unescape(encodeURIComponent(JSON.stringify(conf)));       // UTF-8 bytes as chars
    var salt = 'ABCDEFGHIJKLMNOP', key = C.MW_KEY, out = salt;
    for (var i = 0; i < json.length; i++) out += String.fromCharCode(json.charCodeAt(i) ^ salt.charCodeAt(i % 16) ^ key.charCodeAt(i % 32));
    var html = '<script>let mosqueId = 1</script><script type="application/octet-stream" id="screen-payload">'
        + Buffer.from(out, 'latin1').toString('base64') + '\n</script>';
    var c = C.extractConfData(html);
    assert.strictEqual(c.name, 'بيتي');
    assert.deepStrictEqual(C.timesFromArray(c.calendar[0]['16']), [388, 748, 858, 997, 1087]);
    assert.strictEqual(C.extractConfData(html, 'wrongkeywrongkeywrongkeywrongkey'), null);
    assert.strictEqual(C.payloadKey('var i="k3Yq9vT2mW8xR4pL7nB1cZ6hJ0sD5fGa";document.getElementById("screen-payload")'), C.MW_KEY);
    assert.strictEqual(C.payloadKey('nothing here'), null);
});

t('timesFromArray rejects unordered times', function () {
    assert.strictEqual(C.timesFromArray(['06:00', '05:00', '15:00', '17:00', '19:00']), null);
    assert.strictEqual(C.timesFromArray(['06:00']), null);
    assert.strictEqual(C.timesFromArray(['06:00', '05:00', '12:00', '14:00', '16:00', '18:00']), null);
    assert.strictEqual(C.timesFromArray(['06:00', 'not-a-time', '12:00', '14:00', '16:00', '18:00']), null);
});

t('hijri round trip (known dates)', function () {
    // 1 Ramadan 1447 (tabular) = 18 Feb 2026 or one day around it
    var h = C.gregToHijri(new Date(2026, 1, 18), 0);
    assert.strictEqual(h[0], 1447);
    assert.strictEqual(h[1], 9);
    assert.ok(h[2] === 1 || h[2] === 2, 'day ' + h[2]);
    for (var m = 1; m <= 12; m++) {
        var ms = C.hijriToMillis(1448, m, 10, 0);
        var back = C.gregToHijri(new Date(ms), 0);
        assert.deepStrictEqual(back, [1448, m, 10]);
    }
    // adjustment shifts by a day
    var a = C.gregToHijri(new Date(2026, 5, 1), 1), b = C.gregToHijri(new Date(2026, 5, 2), 0);
    assert.deepStrictEqual(a, b);
});

t('nextHijri is in the future', function () {
    var now = new Date(2026, 10, 30, 12).getTime();
    var r = C.nextHijri(9, 1, 0, now);
    assert.ok(r > now);
    assert.deepStrictEqual(C.gregToHijri(new Date(r), 0).slice(1), [9, 1]);
});

t('nextPrayer / upcoming', function () {
    var times = [300, 720, 900, 1020, 1140];
    var now = new Date(2026, 10, 30, 11, 59).getTime();
    var u = C.upcoming(times, 31, now);
    assert.strictEqual(u.idx, 1);
    assert.strictEqual(new Date(u.at).getHours(), 12);
    var u2 = C.upcoming(times, 1, now);                  // no tomorrow calendar supplied
    assert.strictEqual(u2, null);
    var tomorrow = [301, 721, 901, 1021, 1141];
    var u3 = C.upcoming(times, 1, now, tomorrow);
    assert.strictEqual(u3.idx, 0);
    assert.strictEqual(new Date(u3.at).getDate(), 1);
    assert.strictEqual(new Date(u3.at).getMinutes(), 1);
});

t('remaining formats', function () {
    var now = new Date(2026, 0, 1, 0, 0, 0).getTime();
    assert.strictEqual(C.remaining(now + 3723000, false, now), '01 ساعة  02 دقيقة');
    assert.strictEqual(C.remaining(now - 1, true, now), '—');
    assert.ok(/^1 شهر  2 يوم/.test(C.remaining(new Date(2026, 1, 3, 1, 0, 0).getTime(), true, now)));
});

t('nearAdhan / inNight require each dated mosque row', function () {
    var times = [300, 720, 900, 1020, 1140];
    var base = new Date(2026, 10, 30, 0, 0).getTime();
    var rows = {29: times, 30: times, 1: null, 2: [360, 720, 900, 1020, 1140]};
    var resolve = function (date) { return rows[date.getDate()] || null; };
    assert.ok(C.nearAdhan(resolve, base + 717 * 60000));
    assert.ok(C.nearAdhan(resolve, base + 739 * 60000));
    assert.ok(!C.nearAdhan(resolve, base + 800 * 60000));
    // Missing tomorrow must not borrow today's Fajr to create a quiet window.
    assert.ok(!C.nearAdhan(resolve, base + C.DAY + 297 * 60000));
    var nightRows = {29: times, 30: times, 1: [306, 720, 900, 1020, 1140]};
    var nightResolve = function (date) { return nightRows[date.getDate()] || null; };
    assert.ok(C.inNight(nightResolve, new Date(2026, 10, 30, 23, 0), 60, 30));
    assert.ok(C.inNight(nightResolve, new Date(2026, 10, 30, 3, 0), 60, 30));
    assert.ok(!C.inNight(nightResolve, new Date(2026, 10, 30, 4, 40), 60, 30));
    assert.ok(!C.inNight(nightResolve, new Date(2026, 10, 30, 13, 0), 60, 30));
});

t('schedule items', function () {
    var times = [300, 720, 900, 1020, 1140];
    assert.strictEqual(C.itemMinute({t: 'fix', h: 1290}, times), 1290);
    assert.strictEqual(C.itemMinute({t: 'pre', p: 1, h: 30}, times), 690);
    assert.strictEqual(C.itemMinute({t: 'post', p: 0, h: 30}, times), 330);
    assert.strictEqual(C.itemMinute({t: 'post', p: 0, h: 30}, null), -1);
    var now = new Date(2026, 10, 30, 12, 0).getTime();       // Monday
    var fri = C.itemNext({t: 'pre', p: 1, h: 30, d: 32}, times, now);   // Fridays only
    assert.strictEqual(new Date(fri).getDay(), 5);
    assert.strictEqual(new Date(fri).getHours(), 11);
});

t('itemNext resolves each future date from its own mosque calendar row', function () {
    var now = new Date(2026, 10, 30, 12, 0).getTime();
    var next = C.itemNext({t: 'pre', p: 0, h: 30, d: 127}, function (date) {
        if (date.getDate() === 30) return [300, 720, 900, 1020, 1140];
        if (date.getDate() === 1) return null; // missing date row: skip, do not reuse yesterday
        if (date.getDate() === 2) return [360, 720, 900, 1020, 1140];
        return null;
    }, now);
    var result = new Date(next);
    assert.strictEqual(result.getDate(), 2);
    assert.strictEqual(result.getHours(), 5);
    assert.strictEqual(result.getMinutes(), 30);
});

t('open lead before scheduled items', function () {
    assert.strictEqual(C.openLead(undefined), 20000);          // default 20 s
    assert.strictEqual(C.openLead('x'), 20000);
    assert.strictEqual(C.openLead(0), 1000);                   // 1 s .. 10 min
    assert.strictEqual(C.openLead(1), 1000);
    assert.strictEqual(C.openLead(90), 90000);
    assert.strictEqual(C.openLead(5000), 600000);
    assert.strictEqual(C.secsLabel(20), '20 ث');
    assert.strictEqual(C.secsLabel(120), '2 د');
    assert.strictEqual(C.secsLabel(150), '2 د 30 ث');
});

t('moon', function () {
    var full = new Date(Date.UTC(2026, 0, 3, 10)).getTime();  // full moon 3 Jan 2026
    var age = C.moonAge(full);
    assert.ok(age > 13.5 && age < 16, 'age ' + age);
    assert.strictEqual(C.moonPhaseName(age), 'بدر');
    assert.ok(C.moonLit(age) > 0.95);
});

t('wordAt and digits', function () {
    var w = ['aa', 'bbbb', 'c'];
    assert.strictEqual(C.wordAt(w, 0), 0);
    assert.strictEqual(C.wordAt(w, 0.5), 1);
    assert.strictEqual(C.wordAt(w, 1), 2);
    assert.strictEqual(C.arDigits(105), '١٠٥');
    assert.strictEqual(C.weatherKind(0, false), 'moon');
    assert.strictEqual(C.weatherKind(63, true), 'rain');
});

t('city name from the IP service gets its real spelling back', function () {
    var r = [{name: 'Saarbrücken', latitude: 49.2326, longitude: 7.0098}, {name: 'Saarbrücken-Schafbrücke', latitude: 49.24, longitude: 7.0}];
    assert.strictEqual(C.cityName('Saarbrucken', 49.24, 7.0, r), 'Saarbrücken');
    assert.strictEqual(C.cityName('Koeln', 50.94, 6.96, [{name: 'Köln', latitude: 50.93, longitude: 6.95}]), 'Köln');
    assert.strictEqual(C.cityName('Munich', 48.14, 11.58, [{name: 'München', latitude: 48.137, longitude: 11.575}]), 'München');
    assert.strictEqual(C.cityName('Giessen', 50.58, 8.68, [{name: 'Gießen', latitude: 50.587, longitude: 8.678}]), 'Gießen');
    assert.strictEqual(C.cityName('Saarbrucken', 52.5, 13.4, r), 'Saarbrucken');       // same name, far away
    assert.strictEqual(C.cityName('Cologne', 50.94, 6.96, [{name: 'Konrad-Adenauer-Flughafen', latitude: 50.94, longitude: 6.96, feature_code: 'AIRP'},
        {name: 'Köln', latitude: 50.933, longitude: 6.95, feature_code: 'PPLA2'}]), 'Köln');
    assert.strictEqual(C.cityName('Berlin', 52.5, 13.4, undefined), 'Berlin');
});

t('sky phase and prayer span', function () {
    var times = [300, 720, 900, 1020, 1140];
    assert.strictEqual(C.skyPhase(times, 420, 200), 'night');
    assert.strictEqual(C.skyPhase(times, 420, 330), 'dawn');
    assert.strictEqual(C.skyPhase(times, 420, 500), 'morning');
    assert.strictEqual(C.skyPhase(times, 420, 800), 'day');
    assert.strictEqual(C.skyPhase(times, 420, 950), 'golden');
    assert.strictEqual(C.skyPhase(times, 420, 1010), 'sunset');
    assert.strictEqual(C.skyPhase(times, 420, 1100), 'night');
    var now = new Date(2026, 10, 30, 13, 30).getTime();
    var sp = C.prayerSpan(times, now);
    assert.strictEqual(sp.idx, 2);
    assert.ok(Math.abs(sp.frac - 0.5) < 0.001, 'frac ' + sp.frac);
    var earlyNow = new Date(2026, 10, 30, 2, 0).getTime();
    var earlyUnknown = C.prayerSpan(times, earlyNow); // no yesterday row: previous prayer is unknown
    assert.strictEqual(earlyUnknown.frac, 0);
    var early = C.prayerSpan(times, earlyNow, times, null); // yesterday's own Mawaqit row is supplied
    assert.strictEqual(early.idx, 0);
    assert.ok(early.frac > 0.5 && early.frac < 1);
});

t('phase themes', function () {
    assert.strictEqual(C.phaseTheme('dawn'), 'fajr');
    assert.strictEqual(C.phaseTheme('morning'), 'dhuhr');
    assert.strictEqual(C.phaseTheme('golden'), 'dhuhr');
    assert.strictEqual(C.phaseTheme('sunset'), 'maghrib');
    assert.strictEqual(C.phaseTheme('night'), 'night');
    assert.strictEqual(C.THEME_SKY.maghrib, 'sunset');
});

t('Ramadan: tomorrow imsak needs tomorrow mosque row', function () {
    var T = [300, 780, 960, 1140, 1230];
    var tomorrow = [306, 780, 960, 1140, 1230];
    var at = function (h, mi) { var d = new Date(2027, 1, 20); d.setHours(h, mi, 0, 0); return d.getTime(); };
    var r = C.ramadanTimes(T, 10, at(3, 0));
    assert.strictEqual(r.imsak, 290); assert.strictEqual(r.iftar, 1140);
    assert.strictEqual(r.next, 'imsak'); assert.strictEqual(r.at, at(4, 50));
    r = C.ramadanTimes(T, 10, at(4, 55));
    assert.strictEqual(r.next, 'iftar'); assert.strictEqual(r.at, at(19, 0));
    r = C.ramadanTimes(T, 10, at(12, 0));
    assert.strictEqual(r.next, 'iftar');
    r = C.ramadanTimes(T, 10, at(21, 0), tomorrow);
    assert.strictEqual(r.next, 'imsak'); assert.strictEqual(r.at, at(4, 56) + C.DAY);
    r = C.ramadanTimes(T, 10, at(21, 0));
    assert.strictEqual(r.next, 'imsak'); assert.strictEqual(r.at, 0);
});

t('Ramadan: starts at the Maghrib before the 1st, ends at the last Maghrib', function () {
    var T = [300, 780, 960, 1140, 1230];
    assert.strictEqual(C.ramadanNow('on', null), true);
    assert.strictEqual(C.ramadanNow('off', T), false);
    // find the 1st of Ramadan 1448 with this calendar (tabular, adj 0)
    var d = new Date(2027, 0, 20, 12, 0, 0);
    while (!(C.gregToHijri(d, 0)[1] === 9 && C.gregToHijri(d, 0)[2] === 1)) d = new Date(d.getTime() + C.DAY);
    var eve = new Date(d.getTime() - C.DAY);
    eve.setHours(18, 0, 0, 0); assert.strictEqual(C.ramadanNow('auto', T, 0, eve.getTime()), false);
    eve.setHours(19, 30, 0, 0); assert.strictEqual(C.ramadanNow('auto', T, 0, eve.getTime()), true);
    assert.strictEqual(C.ramadanNow('auto', T, 0, d.getTime()), true);
    var e = new Date(d.getTime());
    while (C.gregToHijri(e, 0)[1] === 9) e = new Date(e.getTime() + C.DAY);   // 1 Shawwal
    var last = new Date(e.getTime() - C.DAY);
    last.setHours(12, 0, 0, 0); assert.strictEqual(C.ramadanNow('auto', T, 0, last.getTime()), true);
    last.setHours(19, 30, 0, 0); assert.strictEqual(C.ramadanNow('auto', T, 0, last.getTime()), false);
});

t('parseConf: imsak minutes from the mosque', function () {
    var cal = [], d = new Date(), m = {};
    m[String(d.getDate())] = ['05:00', '13:00', '16:00', '19:00', '20:30'];
    for (var i = 0; i < 12; i++) cal.push(i === d.getMonth() ? m : {});
    var p = C.parseConf({calendar: cal, imsakNbMinBeforeFajr: 15}, d);
    assert.strictEqual(p.imsakMin, 15);
    assert.strictEqual(C.parseConf({calendar: cal}, d).imsakMin, null);
});

t('reading time: estimated by letters, exact once all lengths are known', function () {
    assert.strictEqual(C.letters('بِسْمِ ٱللَّهِ'), 'بسمٱلله'.length);
    var e = C.readEst([10, 0, 0], [100, 50, 200], 1, 2);
    assert.strictEqual(Math.round(e.total), 35);          // 0.1 s per letter for the unknown ones
    assert.strictEqual(e.done, 12);
    assert.strictEqual(e.exact, false);
    e = C.readEst([10, 5, 20], [100, 50, 200], 2, 0);
    assert.deepStrictEqual(e, {total: 35, done: 15, exact: true});
    assert.strictEqual(C.hms(65), '01:05');
    assert.strictEqual(C.hms(3725), '01:02:05');
});

t('surah tables: 114 surahs, 6236 ayahs', function () {
    var src = require('fs').readFileSync(require('path').join(__dirname, '../tizen/js/data.js'), 'utf8');
    var D = new Function(src + '; return MHData;')();
    assert.strictEqual(D.AYAHS.length, 114);
    assert.strictEqual(D.AYAHS.reduce(function (a, b) { return a + b; }, 0), 6236);
    assert.strictEqual(D.SURAHS.length, 114);
    assert.ok(D.MEDINAN.indexOf(2) >= 0 && D.MEDINAN.indexOf(18) < 0);
});

t('end of the prayer requires mosque iqama; local fallback is ignored', function () {
    var at = C.atMinute(750);
    assert.strictEqual(C.prayerEnd([370, 750, 901, 1040, 1125], [-1, 765, -1, -1, -1], 1, at, 'mosque', 10, 8), C.atMinute(773));
    assert.strictEqual(C.prayerEnd([370, 750, 901, 1040, 1125], [-1, -1, -1, -1, -1], 1, at, 'mosque', 10, 8), 0);
    // A mosque-relative Isha iqama after midnight must remain on the next calendar day.
    var lateAt = C.atMinute(1380);
    var lateEnd = C.prayerEnd([300, 720, 900, 1020, 1380], [-1, -1, -1, -1, 1680], 4, lateAt, 'mosque', 0, 8);
    assert.strictEqual(lateEnd, C.atMinute(1688, lateAt));
    // The obsolete local source preference is ignored; the actual mosque iqama remains authoritative.
    assert.strictEqual(C.prayerEnd([370, 750, 901, 1040, 1125], [-1, 765, -1, -1, -1], 1, at, 'manual', 0, 8), C.atMinute(773));
    assert.ok(C.textSecs('a b c') >= 8 && C.textSecs(Array(200).join('w ')) === 45);
});

t('ayah 1 loses the Bismillah the text source puts before it (BOM, Uthmani marks)', function () {
    assert.strictEqual(C.dropBasmala('\uFEFFبِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ ٱلْحَمْدُ لِلَّهِ'), 'ٱلْحَمْدُ لِلَّهِ');
    assert.strictEqual(C.dropBasmala('بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ تَبَٰرَكَ'), 'تَبَٰرَكَ');
    assert.strictEqual(C.dropBasmala('الٓمٓ'), 'الٓمٓ');
});

t('times are taken only from the configured mosque page', function () {
    var own = 'https://mawaqit.net/ar/my-mosque';
    assert.strictEqual(C.samePage(own, 'https://mawaqit.net/ar/m/my-mosque'), true);
    assert.strictEqual(C.samePage(own, 'https://www.mawaqit.net/en/my-mosque/?x=1'), true);
    assert.strictEqual(C.samePage(own, 'https://mawaqit.net/ar/other-mosque'), false);
    assert.strictEqual(C.samePage(own, 'https://example.org/ar/my-mosque'), false);
    assert.strictEqual(C.samePage(own, 'http://mawaqit.net/ar/my-mosque'), false);
    assert.strictEqual(C.samePage(own, 'https://mawaqit.net/ar/'), false);
    assert.strictEqual(C.samePage(own, ''), false);
    assert.strictEqual(C.samePage('https://mawaqit.net/', 'https://mawaqit.net/'), false);
});

t('prayer banner: once before and once at the prayer, minutes in Arabic', function () {
    var T = 1e12, L = 600000, no = {before: 0, at: 0};
    assert.strictEqual(C.bannerDue(T - L - 1, T, L, no), '');
    assert.strictEqual(C.bannerDue(T - L, T, L, no), 'before');
    assert.strictEqual(C.bannerDue(T - 5, T, L, {before: T, at: 0}), '');
    assert.strictEqual(C.bannerDue(T, T, L, no), 'at');
    assert.strictEqual(C.bannerDue(T, T, L, {before: 0, at: T}), '');
    assert.strictEqual(C.bannerDue(T + 60000, T, L, no), '');
    assert.strictEqual(C.bannerDue(T, 0, L, no), '');
    assert.strictEqual([500, 119000, 599000, 660000].map(C.minsLabel).join(), 'دقيقة واحدة,دقيقتين,10 دقائق,11 دقيقة');
});

t('MP3 in parts: every frame once, each part an MP3 of its own with its frame count', function () {
    var b = new Uint8Array(require('fs').readFileSync(require('path').join(__dirname, '../tizen/audio/Makkah.mp3')));
    var m = C.mp3Map(b), all = m.off.length - 1, n = C.mp3Parts(m, 15), sum = 0;
    assert.strictEqual(m.sr, 16000);
    assert.strictEqual(m.spf, 576);
    assert.ok(Math.abs(all * m.spf / m.sr - 202.46) < 0.1, 'length');
    assert.strictEqual(n, 13);
    for (var k = 0; k < n; k++) {
        var p = C.mp3Part(m, n, k);
        assert.ok(Math.abs(p.at - sum) < 1e-6 && p.len > 14 && p.len < 17);
        sum += p.len;
        var s = C.mp3Slice(b, p), sm = C.mp3Map(s);
        assert.strictEqual(sm.off.length - 1, p.frames);                  // the info frame is not counted as sound
        assert.ok(p.frames * m.spf / m.sr >= p.len + p.tail - 1e-6);
        assert.ok(s.length < 60000);
    }
    assert.ok(Math.abs(sum - all * m.spf / m.sr) < 1e-6);
    assert.strictEqual(C.mp3Parts(m, 1000), 1);
});

t('MP3 frame table: ID3 tag, encoder info frame and a cut-off end are not sound; a WAV is none', function () {
    var fr = function (tag) { var f = new Uint8Array(417); f.set([0xFF, 0xFB, 0x90, 0x00]); if (tag) f.set([0x49, 0x6E, 0x66, 0x6F], 36); return f; };   // 128k 44.1 kHz stereo
    var id3 = new Uint8Array(110); id3.set([0x49, 0x44, 0x33, 3, 0, 0, 0, 0, 0, 100]);
    var parts = [id3, fr(true)], len;
    for (var i = 0; i < 20; i++) parts.push(fr());
    parts.push(fr().subarray(0, 200));
    len = parts.reduce(function (a, p) { return a + p.length; }, 0);
    var b = new Uint8Array(len), o = 0;
    parts.forEach(function (p) { b.set(p, o); o += p.length; });
    var m = C.mp3Map(b);
    assert.strictEqual(m.off.length, 21);
    assert.strictEqual(m.off[0], 110 + 417);
    assert.strictEqual(m.off[20], 110 + 21 * 417);
    assert.strictEqual(C.mp3Map(new Uint8Array(require('fs').readFileSync(require('path').join(__dirname, '../tizen/audio/ann/ann_0.wav')))), null);
    assert.strictEqual(C.mp3Map(new Uint8Array(5000)), null);
});

t('mosque link from pasted text', function () {
    var a = 'https://mawaqit.net/ar/grande-mosquee-de-paris';
    [a, a + '?x=1', a + '/', 'mawaqit.net/ar/grande-mosquee-de-paris', 'http://www.mawaqit.net/ar/m/grande-mosquee-de-paris#t',
        'https://mawaqit.net/ar/w/grande-mosquee-de-paris', 'https://mawaqit.net/grande-mosquee-de-paris', 'https://admin.mawaqit.net/ar/grande-mosquee-de-paris',
        'مسجدنا: https://mawaqit.net/AR/Grande-Mosquee-de-Paris  شكراً'].forEach(function (s) { assert.strictEqual(C.mosqueUrl(s), a, s); });
    assert.strictEqual(C.mosqueUrl('https://mawaqit.net/en/m/ljm'), 'https://mawaqit.net/en/ljm');
    assert.strictEqual(C.mosqueUrl('https://mawaqit.net/fr/mosque-b'), 'https://mawaqit.net/fr/mosque-b');
    [null, '', 'https://mawaqit.net/', 'https://mawaqit.net/ar', 'https://mawaqit.net/ar/backoffice/mosque', 'https://notmawaqit.net/ar/mosque-b',
        'https://mawaqit.net.evil.com/ar/mosque-b', 'https://example.com/ar/mosque-b'].forEach(function (s) { assert.strictEqual(C.mosqueUrl(s), '', String(s)); });
});

console.log(n + ' tests passed');
