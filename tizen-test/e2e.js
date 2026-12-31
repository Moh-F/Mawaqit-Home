// Browser smoke test of the Tizen app with all network calls faked.
// Run: node tizen-test/e2e.js [outDir]   (needs Playwright + Chromium; not part of CI)
'use strict';
var path = require('path'), fs = require('fs'), http = require('http');
var chromium = require('playwright').chromium;

var ROOT = path.join(__dirname, '..', 'tizen');
var OUT = process.argv[2] || path.join(__dirname, 'out');
fs.mkdirSync(OUT, {recursive: true});

function hm(m) { m = (m + 1440) % 1440; return ('0' + Math.floor(m / 60)).slice(-2) + ':' + ('0' + m % 60).slice(-2); }

// prayer times built around "now" so the next adhan is 1-2 minutes away
var d = new Date(), nowMin = d.getHours() * 60 + d.getMinutes();
var next = nowMin + 2;
var times = [next - 600, next - 300, next, next + 120, next + 240].map(function (m) { return Math.max(1, Math.min(1438, m)); });
for (var i = 1; i < 5; i++) if (times[i] <= times[i - 1]) times[i] = times[i - 1] + 1;
// the times live only in the mosque calendar (today + tomorrow); confData.times is deliberately stale (a cached /m/ page)
var calendar = [], tmr = new Date(d.getTime() + 86400000);
for (var mi = 0; mi < 12; mi++) calendar.push({});
calendar[d.getMonth()][String(d.getDate())] = [hm(times[0]), hm(times[0] + 90)].concat(times.slice(1).map(hm));
calendar[tmr.getMonth()][String(tmr.getDate())] = [hm(times[0]), hm(times[0] + 90)].concat(times.slice(1).map(hm));
// no latitude / longitude, like the mosque pages now: the place comes from the IP service
var conf = {name: 'مسجد التجربة', times: times.map(function (m) { return hm(m - 30); }), shuruq: '07:45', jumua: '13:30',
    hijriAdjustment: 0, iqamaCalendar: [], calendar: calendar};
var mosque = '<!doctype html><html><body style="margin:0;background:#0b3d2e;color:#fff;font:60px sans-serif;display:flex;align-items:center;'
    + 'justify-content:center;height:100vh">صفحة Mawaqit (وهمية للاختبار)<script>var confData = ' + JSON.stringify(conf) + ';</script></body></html>';
var weather = {current: {temperature_2m: 7.4, relative_humidity_2m: 81, weather_code: 3, apparent_temperature: 4.1, wind_speed_10m: 14, is_day: 1},
    daily: {time: ['2026-11-30', '2026-12-01', '2026-12-02'], weather_code: [3, 61, 0], temperature_2m_max: [8, 6, 9],
        temperature_2m_min: [2, 1, -1], precipitation_probability_max: [20, 80, 5]}};
var photo = fs.readFileSync(path.join(ROOT, 'img', 'moon_tex.jpg'));
var mp3 = fs.readFileSync(path.join(ROOT, 'audio', 'Madinah_1.mp3'));
var ayahs = {data: {ayahs: [{text: 'بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ ٱلْحَمْدُ لِلَّهِ'}, {text: 'ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَٰلَمِينَ'}, {text: Array(9).join('يَٰٓأَيُّهَا ٱلَّذِينَ ءَامَنُوٓا۟ إِذَا تَدَايَنتُم بِدَيْنٍ إِلَىٰٓ أَجَلٍ مُّسَمًّى فَٱكْتُبُوهُ ')}]}};

var server = http.createServer(function (req, res) {
    var p = path.join(ROOT, decodeURIComponent(req.url.split('?')[0]));
    if (p.indexOf(ROOT) !== 0 || !fs.existsSync(p) || fs.statSync(p).isDirectory()) { res.writeHead(404); res.end(); return; }
    var ext = path.extname(p);
    // the length matters: without it the player may report an endless sound (duration Infinity) and the bars stay at 0
    res.writeHead(200, {'Content-Length': fs.statSync(p).size, 'Content-Type': {'.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json',
        '.mp3': 'audio/mpeg', '.png': 'image/png', '.jpg': 'image/jpeg', '.ttf': 'font/ttf'}[ext] || 'application/octet-stream'});
    fs.createReadStream(p).pipe(res);
});

server.listen(0, async function () {
    var base = 'http://127.0.0.1:' + server.address().port + '/';
    var browser = await chromium.launch({args: ['--autoplay-policy=no-user-gesture-required']});
    var page = await browser.newPage({viewport: {width: 1920, height: 1080}});
    var errors = [];
    page.on('pageerror', function (e) { errors.push(String(e)); });
    page.on('console', function (m) { if (/ E \[/.test(m.text())) errors.push(m.text()); });
    await page.route('**/*', function (route) {
        var u = route.request().url();
        if (u.indexOf(base) === 0) return route.continue();
        if (/mawaqit\.net/.test(u)) return route.fulfill({status: 200, contentType: 'text/html; charset=utf-8', body: mosque});
        if (/geocoding-api\.open-meteo/.test(u)) return route.fulfill({status: 200, contentType: 'application/json', body: JSON.stringify({results: [{name: 'Saarbrücken', latitude: 49.2326, longitude: 7.0098}]})});
        if (/open-meteo/.test(u)) return route.fulfill({status: 200, contentType: 'application/json', body: JSON.stringify(weather)});
        if (/ipwho/.test(u)) return route.fulfill({status: 200, contentType: 'application/json', body: JSON.stringify({success: true, latitude: 49.2, longitude: 7, city: 'Saarbrucken'})});
        if (/alquran\.cloud/.test(u)) return route.fulfill({status: 200, contentType: 'application/json', body: JSON.stringify(ayahs)});
        if (/commons\.wikimedia\.org/.test(u)) return route.fulfill({status: 200, contentType: 'application/json', body: JSON.stringify({query: {pages: {1: {imageinfo: [
            {thumburl: 'https://upload.wikimedia.org/test/photo.jpg', width: 1920, height: 1080, extmetadata: {Artist: {value: 'Tester'}, LicenseShortName: {value: 'CC BY-SA 4.0'}}}]}}}})});
        if (/upload\.wikimedia\.org/.test(u)) return route.fulfill({status: 200, contentType: 'image/jpeg', body: photo});
        if (/\.mp3/.test(u)) return route.fulfill({status: 200, contentType: 'audio/mpeg', headers: {'Access-Control-Allow-Origin': '*'}, body: mp3});
        return route.fulfill({status: 404, body: ''});
    });
    var shot = async function (n) { await page.screenshot({path: path.join(OUT, n + '.png')}); console.log('shot ' + n); };
    var key = async function (code) {
        await page.evaluate(function (c) {
            document.dispatchEvent(new KeyboardEvent('keydown', {keyCode: c, bubbles: true}));
            document.dispatchEvent(new KeyboardEvent('keyup', {keyCode: c, bubbles: true}));
        }, code);
        await page.waitForTimeout(250);
    };
    var mode = function () { return page.evaluate(function () { return Player.mode; }); };
    var check = function (c, msg) { if (!c) { errors.push('FAIL: ' + msg); console.log('FAIL: ' + msg); } else console.log('ok - ' + msg); };

    await page.addInitScript(function () { if (!localStorage.getItem('mh.url')) localStorage.setItem('mh.url', '"https://mawaqit.net/ar/test-mosque"'); if (!localStorage.getItem('mh.lang')) localStorage.setItem('mh.lang', '"ar"'); });
    await page.goto(base + 'index.html');
    await page.waitForFunction(function () { return document.getElementById('splash').classList.contains('gone'); }, null, {timeout: 15000});
    await page.waitForTimeout(800);
    var pd = await page.evaluate(function () { return App.prayerData(); });
    check(pd && pd.times[2] === times[2], 'prayer times read from the mosque calendar, not the stale confData.times');
    var ts = await page.evaluate(function () { var e = document.getElementById('tstat'); return e.className + '|' + e.textContent; });
    check(/^ts-online\|● أونلاين$/.test(ts), 'green "● أونلاين" status (' + ts + ')');
    check(await page.evaluate(function () { return !document.getElementById('weather').classList.contains('off'); }), 'weather card shown');
    // the IP service gives "Saarbrucken" (ASCII): the card must show the real spelling, and when it was updated
    var wc = await page.evaluate(function () {
        var q = function (e) { return document.querySelector('#weather ' + e).textContent; };
        return {city: q('.w-city'), age: q('.w-age')};
    });
    check(wc.city === 'Saarbrücken', 'weather card: city with its umlaut (' + wc.city + ')');
    check(/^آخر تحديث: \d\d:\d\d$/.test(wc.age), 'weather card: time of the last update (' + wc.age + ')');
    check(await page.evaluate(function () {
        var w = document.getElementById('weather'), a = w.getBoundingClientRect(), j = document.querySelector('#board .b-jm').getBoundingClientRect();
        return j.width > 0 && a.right <= j.left && w.scrollWidth <= w.clientWidth;
    }), 'weather card beside the Jumuah card, nothing cut or covered');
    await shot('01-main');
    check(await page.evaluate(function () {
        var w = document.getElementById('bNW'), v = document.getElementById('bNT');
        return w.offsetWidth > 0 && w.getBoundingClientRect().left > v.getBoundingClientRect().right - 2;
    }), '"بعد" is on the right of the time left (RTL)');

    await key(40);                                              // arrow: bottom strip
    await page.waitForTimeout(400);
    await shot('02-strip');
    var ss = await page.evaluate(function () {
        var r = document.getElementById('strip').getBoundingClientRect(), t = document.querySelectorAll('#tiles .tile'), b = getComputedStyle(document.getElementById('bg'));
        return {w: Math.round(r.width), h: Math.round(r.height), col: t.length > 1 && t[1].getBoundingClientRect().top > t[0].getBoundingClientRect().bottom - 2,
            tr: b.transform || b.webkitTransform, sel: Array.prototype.indexOf.call(t, document.querySelector('#tiles .tile.focus'))};
    });
    await key(40);
    var ss2 = await page.evaluate(function () { return Array.prototype.indexOf.call(document.querySelectorAll('#tiles .tile'), document.querySelector('#tiles .tile.focus')); });
    check(ss.w <= 340 && ss.h > 1000 && ss.col && /matrix\(0\.82/.test(ss.tr) && ss2 === ss.sel + 1, 'apps strip: column on the right, down moves, home screen shrinks (' + JSON.stringify(ss) + ',' + ss2 + ')');
    await key(38);
    await key(403);                                             // red: settings
    check(await page.evaluate(function () { return Menu.isOpen(); }), 'settings open with the red key');
    await page.waitForTimeout(400);
    await shot('03-settings');
    var sd = await page.evaluate(function () {
        var m = document.getElementById('menu').getBoundingClientRect(), b = getComputedStyle(document.getElementById('bg'));
        return {cls: document.body.className, w: Math.round(m.width), right: Math.round(window.innerWidth - m.right), tr: b.transform || b.webkitTransform};
    });
    check(/mside/.test(sd.cls) && /mopen/.test(sd.cls) && sd.w <= 700 && /matrix\(0\.66/.test(sd.tr), 'settings: tall column on the right, home screen shrinks to its left (' + JSON.stringify(sd) + ')');
    var selText = function () { return page.evaluate(function () { var e = document.querySelector('#menuList .mi.sel .ml'); return e ? e.textContent : ''; }); };
    var goRow = async function (t) {
        for (var g = 0; g < 40; g++) { if ((await selText()) === t) return true; await key(40); }
        return false;
    };
    // one tab per subject: walk every settings page and collect its rows
    var pages = await page.evaluate(function () {
        var out = {}, open = Menu.open, info = Menu.info, cur = {t: Menu.token().title, items: Menu.token().items}, skip = /^(استمع الآن|تجربة أذان صلاة…)$/;
        var text = function (v) { return typeof v === 'function' ? v() : v; };
        Menu.open = function (t, items) { cur = {t: t, items: items}; };
        Menu.info = function (t) { cur = {t: t, items: []}; };
        var walk = function (depth) {
            var c = cur;
            if (out[c.t]) return;
            out[c.t] = c.items.filter(function (i) { return i.label !== undefined && !i.info; }).map(function (i) { return text(i.label); });
            if (depth < 3) c.items.forEach(function (i) { if (i.go && !skip.test(text(i.label))) { cur = null; i.act(); if (cur) walk(depth + 1); } });
        };
        walk(0);
        Menu.open = open; Menu.info = info;
        return out;
    });
    var tabs = pages['الإعدادات'];
    check(['الأذان', 'الإقامة', 'المسجد والأوقات', 'القرآن الكريم', 'الأذكار'].every(function (t, i) { return tabs[i] === t; }), 'settings: adhan, iqama, mosque, Quran, adhkar are tabs of their own');
    check(pages['الأذان'].length <= 9 && !pages['الأذان'].some(function (r) { return /إقامة|القرآن|أذكار/.test(r); }), 'adhan tab: short, only the adhan (' + pages['الأذان'].length + ' rows)');
    check(!pages['الإقامة'].some(function (r) { return /أذكار|المعوّذتان/.test(r); }) && pages['الأذكار'].indexOf('الأذكار بعد الصلاة بالصوت') >= 0, 'the adhkar after the prayer are in the adhkar tab');
    var where = {}, twice = [];
    Object.keys(pages).forEach(function (p) {
        if (/^(الإعدادات|الموقع|اسم المدينة)$/.test(p)) return;
        pages[p].forEach(function (r) { if (/^(حفظ|إلغاء|رجوع|تم|الافتراضي|بدون)$/.test(r)) return; (where[r] = where[r] || []).push(p); });
    });
    ['صوت التلفاز وقت الأذان', 'الثواني في الفقاعة', 'بطاقة الطقس', 'بطاقة العدّادات', 'رابط صفحة المسجد (Mawaqit)', 'بعد الإقامة والصلاة', 'بعد القراءة المجدولة', 'بعد أذكار الصباح والمساء', 'بعد أذكار النوم', 'صلوات الأذكار المكتوبة', 'حالة أوقات الصلاة بأعلى الشاشة (● أونلاين)']
        .forEach(function (r) { if ((where[r] || []).length !== 1) twice.push(r + ' = ' + (where[r] || []).join(' + ')); });
    check(!twice.length, 'every option is in one place only ' + twice.join(', '));
    await key(13);                                              // adhan settings
    await shot('04-adhan-settings');
    await goRow('صوت الأذان ومستواه'); await key(13);
    await shot('04-adhan-voice');
    // a grey line too long for its row scrolls on the selected row
    for (var g0 = 0; g0 < 12; g0++) { if (await page.evaluate(function () { var e = document.querySelector('#menuList .mi.sel .ml'); return e && /صوت التلفاز وقت الأذان/.test(e.textContent); })) break; await key(40); }
    await page.waitForTimeout(3500);
    var mq = await page.evaluate(function () {
        var b = document.querySelector('#menuList .mi.sel .ms'), m = b && b.firstChild;
        return {on: !!b && b.classList.contains('mqon'), tr: m ? (m.style.transform || m.style.webkitTransform) : ''};
    });
    check(mq.on && /translateX\(\d+/.test(mq.tr), 'long setting line scrolls on the selected row (' + JSON.stringify(mq) + ')');
    await shot('04a-marquee');
    await key(10009);
    check((await selText()) === 'صوت الأذان ومستواه', 'Back returns to the adhan tab, on the same row');
    await key(10009); await key(10009);

    // scheduled Quran reading at a fixed hour: the time can be changed and is saved
    await page.evaluate(function () { Store.set('quran_items', []); });
    await key(403);
    await goRow('القرآن الكريم'); await key(13);
    await shot('04b-quran-settings');
    await goRow('القراءات المجدولة'); await key(13);
    await goRow('+ إضافة قراءة مجدولة'); await key(13);
    await goRow('نوع التوقيت'); await key(13);
    await goRow('ساعة محددة'); await key(13);
    check(await goRow('الساعة'), 'fixed-hour row shown');
    await shot('04c-new-reading');
    await key(13);                                              // time picker
    for (var dg of [0, 6, 4, 5]) await key(48 + dg);            // 06:45
    await shot('04d-time-picker');
    await key(13);
    var shown = await page.evaluate(function () { return document.getElementById('menuList').textContent; });
    check(shown.indexOf('06:45') >= 0, 'time picker sets 06:45');
    check(shown.indexOf('undefined') < 0 && shown.indexOf('صوت التلفاز أثناء القراءة') >= 0, 'reading editor: TV volume row, no "undefined" row');
    await goRow('حفظ'); await key(13);
    var items = await page.evaluate(function () { return Store.get('quran_items'); });
    check(items.length === 1 && items[0].t === 'fix' && items[0].h === 405, 'scheduled reading saved at 06:45 (' + JSON.stringify(items) + ')');
    await shot('04e-quran-saved');
    // reopen it: the time is still there, and "back without saving" keeps the saved one
    await goRow('سورة الكهف'); await key(13);
    await goRow('الساعة'); await key(39); await key(39);       // +10 min, not saved
    await goRow('رجوع بدون حفظ'); await key(13);
    items = await page.evaluate(function () { return Store.get('quran_items'); });
    check(items[0].h === 405, 'unsaved edits are dropped');
    await key(403);

    // TV section + Back stays
    await key(403);
    await goRow('التلفاز والريموت');
    await shot('04f-settings-bottom');
    await key(13);
    await shot('04g-tv-settings');
    await key(403);
    await key(10009);
    check(await page.evaluate(function () { return !!document.getElementById('bubble') && !document.getElementById('bubble').classList.contains('hidden'); }), 'Back keeps the app open and explains why');

    // built-in board
    await page.evaluate(function () { Store.set('bg_mode', 'own'); });
    await key(406);
    await page.waitForTimeout(700);
    await shot('05-board');
    check(await page.evaluate(function () { return !document.getElementById('bSr').classList.contains('hidden') && document.getElementById('b_sh').classList.contains('hidden'); }),
        'sunrise beside the clock (not in the row)');
    check(await page.evaluate(function () { return document.querySelectorAll('#bS i.dg').length === 2; }), 'seconds in fixed-width digit boxes');
    // photo background
    await page.evaluate(function () { Store.set('photo_on', true); });
    await page.waitForTimeout(1500);
    check(await page.evaluate(function () {
        return /photo\.jpg/.test(document.getElementById('phA').style.backgroundImage + document.getElementById('phB').style.backgroundImage);
    }), 'photo background loaded');
    await shot('05b-board-photo');
    await page.evaluate(function () { Store.set('photo_on', false); });
    await page.waitForTimeout(600);
    await page.evaluate(function () { Store.set('bg_mode', 'own'); UI.placeAll(); });

    // 1.5.0 look: fonts, ring, fixed themes, Ramadan preview
    check(await page.evaluate(function () { return document.body.classList.contains('fn-messiri') && document.body.classList.contains('fd-cairo'); }),
        'default fonts El Messiri (names) + Cairo (numbers)');
    check(await page.evaluate(function () {
        return document.getElementById('bNext').classList.contains('ring') && +document.getElementById('bRingF').style.strokeDashoffset >= 0
            && document.getElementById('bRN').textContent.length > 0;
    }), 'countdown ring shown with the time left');
    await page.evaluate(function () { return document.fonts && document.fonts.ready; });
    var themes = ['fajr', 'dhuhr', 'maghrib', 'night'];
    for (var th of themes) {
        await page.evaluate(function (x) { Store.set('theme_mode', x); UI.board(App.prayerData()); }, th);
        await page.waitForTimeout(process.env.SLOW ? 6500 : 400);
        check(await page.evaluate(function (x) { return document.body.classList.contains('th-' + x); }, th), 'theme ' + th);
        await shot('05c-theme-' + th);
    }
    await page.evaluate(function () { Store.set('theme_mode', 'auto'); Store.set('ram_mode', 'on'); UI.board(App.prayerData()); });
    await page.waitForTimeout(9000);                             // one ticker turn
    check(await page.evaluate(function () {
        return /الإمساك/.test(document.getElementById('b_p0').textContent) && /الإفطار/.test(document.getElementById('b_p3').textContent);
    }), 'Ramadan: Imsak on the Fajr card, Iftar on the Maghrib card');
    check(await page.evaluate(function () { return /باقي على (الإفطار|الإمساك)/.test(UI.cdRows(App.prayerData().times)[0][0]); }), 'Ramadan countdown row first');
    await shot('05d-ramadan');
    await page.evaluate(function () { Store.set('ram_mode', 'auto'); Store.set('ring_on', false); Store.set('font_names', 'tajawal'); Store.set('font_digits', 'tajawal'); UI.placeAll(); UI.board(App.prayerData()); });
    await page.waitForTimeout(500);
    await shot('05e-classic');
    check(await page.evaluate(function () { return !document.getElementById('bNext').classList.contains('ring'); }), 'ring can be turned off');
    await page.evaluate(function () { Store.set('ring_on', true); Store.set('font_names', 'messiri'); Store.set('font_digits', 'cairo'); UI.placeAll(); });
    await key(403);
    check(await goRow('المظهر والخطوط'), 'settings: look entry');
    await key(13);
    await shot('05f-look-settings');
    await key(403);
    await key(403);
    check(await goRow('وضع رمضان'), 'settings: Ramadan entry');
    await key(13);
    await shot('05g-ramadan-settings');
    await key(403);
    await page.waitForTimeout(400);
    // smooth transitions: the menu fades out before it is hidden
    await key(403);
    check(await page.evaluate(function () { Menu.close(); return document.getElementById('menu').classList.contains('fx-out'); }), 'menu fades out');
    await page.waitForTimeout(400);
    check(await page.evaluate(function () { return document.getElementById('menu').classList.contains('hidden'); }), 'menu hidden after the fade');

    // adhan -> du'a -> iqama, sped up
    await page.evaluate(function () {
        Store.set('adhan_on', false);           // the fake mosque's own next adhan must not cut into these sped-up checks
        Store.set('iq_on', true); Store.set('iq_src', 'manual'); Store.set('iq_2', 1);
        Player.announce(2, Date.now() + 1500, false);
    });
    await page.waitForTimeout(300);
    check(await mode() === 'ann', 'announcement banner before the adhan');
    await shot('06-announce');
    await page.waitForTimeout(1700);
    check(await mode() === 'adhan', 'adhan playing');
    var evBar = function (id) {
        return page.evaluate(function (id) {
            var b = document.querySelector('#' + id + ' .evbar');
            return b ? {w: parseFloat(b.querySelector('.fill').style.width) || 0, left: b.children[0].textContent, done: b.children[2].textContent} : null;
        }, id);
    };
    await page.waitForTimeout(1500);
    var b1 = await evBar('ann');
    await shot('06b-adhan-bar');
    await page.waitForTimeout(1500);
    var b2 = await evBar('ann');
    check(b1 && b2 && b2.w > b1.w && b1.w > 0 && /^-\d\d:\d\d$/.test(b2.left), 'progress bar under the adhan moves (' + JSON.stringify([b1, b2]) + ')');
    await page.evaluate(function () { document.getElementById('aMain').dispatchEvent(new Event('ended')); });
    await page.waitForTimeout(1500);
    check(await mode() === 'dua', 'du\'a after the adhan');
    var b3 = await evBar('dua');
    check(b3 && b3.w > 0 && b3.w < 50, 'progress bar under the du\'a (' + JSON.stringify(b3) + ')');
    await shot('07-dua');
    await page.evaluate(function () { document.getElementById('aDua').dispatchEvent(new Event('ended')); });
    await page.waitForTimeout(3600);
    var im = await mode();
    check(im === 'iqama', 'iqama countdown after the du\'a (' + im + ')');
    if (im !== 'iqama') console.log(await page.evaluate(function () { return Log.lines().slice(-10).join('\n'); }));
    await shot('08-iqama');
    await key(10009);
    check(await mode() === null, 'Back cancels the iqama');

    // du'a as text only: the bar follows adhan_dua_secs; adhan_bar off: no bar at all
    await page.evaluate(function () {
        window.__dua = Store.get('adhan_dua_url');
        Store.set('iq_on', false); Store.set('adhan_dua_url', ''); Store.set('adhan_dua_secs', 4);
        Player.mode = 'adhan'; Player.afterAdhan();
    });
    await page.waitForTimeout(2000);
    var b4 = await evBar('dua');
    await page.waitForTimeout(2400);
    var b5 = await evBar('dua');
    check(b4.w > 30 && b4.w < 70 && b5.w === 100 && b5.left === '-00:00', 'text-only du\'a: bar timed by the setting (' + JSON.stringify([b4, b5]) + ')');
    await page.evaluate(function () { Player.stop(false); Store.set('adhan_bar', false); Player.adhan(2, true); });
    await page.waitForTimeout(400);
    check(await evBar('ann') === null && await mode() === 'adhan', 'adhan_bar off: no bar');
    await page.evaluate(function () { Player.stop(false); Store.set('adhan_bar', true); Store.set('adhan_dua_url', window.__dua); Store.set('adhan_dua_secs', 20); });

    // offline: a sound from the internet is replaced by the built-in adhan right away (never waits for the network)
    await page.evaluate(function () { Store.set('adhan_url', 'Islam_Sobhi.mp3'); Store.set('iq_on', false); });
    // (navigator.onLine is faked: real offline mode would also block this local test server, unlike files inside the .wgt)
    await page.evaluate(function () { Object.defineProperty(navigator, 'onLine', {get: function () { return false; }, configurable: true}); });
    await page.evaluate(function () { Player.adhan(2, true); });
    await page.waitForTimeout(500);
    var src = await page.evaluate(function () { return document.getElementById('aMain').src; });
    check(await mode() === 'adhan' && /audio\/Makkah\.mp3$/.test(src), 'offline adhan plays the built-in sound (' + src.split('/').pop() + ')');
    await page.evaluate(function () { delete navigator.onLine; });
    await key(10009);
    await page.waitForTimeout(300);
    if (await mode()) { await page.evaluate(function () { Player.stop(false); }); }

    // a stream that never starts -> built-in adhan after 6 s
    await page.route('**/Islam_Sobhi.mp3', function () { /* hang: never answer */ });
    await page.evaluate(function () { Player.adhan(3, true); });
    await page.waitForTimeout(6800);
    src = await page.evaluate(function () { return document.getElementById('aMain').src; });
    check(await mode() === 'adhan' && /audio\/Makkah\.mp3$/.test(src), 'stalled stream falls back to the built-in adhan (' + src.split('/').pop() + ')');
    await page.evaluate(function () { Player.stop(false); Store.set('adhan_url', 'Makkah.mp3'); });

    // an internet adhan is downloaded into memory before its second and starts on time
    await page.unroute('**/Islam_Sobhi.mp3');
    await page.evaluate(function () { Store.set('adhan_url', 'Islam_Sobhi.mp3'); Store.set('adhan_pre_secs', 1); Store.set('ann_snd', false); Player.announce(2, Date.now() + 2500, false); });
    await page.waitForTimeout(1200);
    var prep = await page.evaluate(function () { return {src: document.getElementById('aMain').src, mode: Player.mode, shown: Player.annShown}; });
    check(/Islam_Sobhi\.mp3$/.test(prep.src) && prep.mode === 'ann' && !prep.shown, 'adhan loaded into the player before its time, no banner yet (' + prep.src.split('/').pop() + ')');
    await page.waitForTimeout(800);
    check(await page.evaluate(function () { return Player.annShown; }), 'banner adhan_pre_secs before the adhan');
    await page.waitForTimeout(1300);
    var late = await page.evaluate(function () {
        var l = Log.lines().filter(function (x) { return /\[ADHAN\] sound after /.test(x); }).pop() || '';
        return +(/after (\d+) ms/.exec(l) || [0, 99999])[1];
    });
    check(await mode() === 'adhan' && late < 500, 'adhan sound starts on its second (' + late + ' ms late)');
    await page.evaluate(function () { Player.stop(false); Store.set('adhan_url', 'Makkah.mp3'); Store.set('adhan_pre_secs', 3); });

    // silent get-ready: a built-in sound is prepared and that same player starts; a stream that hangs or fails is replaced in time
    await page.evaluate(function () { Player.announce(2, Date.now() + 2500, false); });
    await page.waitForTimeout(3200);
    var rl = await page.evaluate(function () { return Log.lines().slice(-12).join('\n'); });
    check(/ready \d+ ms before the adhan \(built-in\)/.test(rl) && /start [^\n]*\(prepared\)/.test(rl) && await mode() === 'adhan'
        && await page.evaluate(function () { var a = document.getElementById('aMain'); return !a.paused && a.currentTime > 0.2; }), 'built-in adhan prepared, checked and started');
    await page.evaluate(function () { Player.stop(false); Store.set('adhan_url', 'Islam_Sobhi.mp3'); });
    await page.route('**/Islam_Sobhi.mp3', function () { /* hang: never answer */ });
    await page.evaluate(function () { Player.announce(2, Date.now() + 9000, false); });
    await page.waitForTimeout(4500);
    var sp = await page.evaluate(function () { return {src: document.getElementById('aMain').getAttribute('src'), ready: Player.prep && Player.prep.ready, paused: document.getElementById('aMain').paused, note: Store.cacheGet('ready')}; });
    check(sp.src === 'audio/Makkah.mp3' && sp.ready && sp.paused && /جاهز/.test(sp.note), 'hanging stream replaced by the built-in adhan before its time, silently (' + JSON.stringify(sp) + ')');
    await page.waitForTimeout(5000);
    late = await page.evaluate(function () { var l = Log.lines().filter(function (x) { return /\[ADHAN\] sound after /.test(x); }).pop() || ''; return +(/after (\d+) ms/.exec(l) || [0, 99999])[1]; });
    check(await mode() === 'adhan' && late < 300, 'and it starts on its second (' + late + ' ms late)');
    await page.evaluate(function () { Player.stop(false); });
    await page.unroute('**/Islam_Sobhi.mp3');
    await page.route('**/Islam_Sobhi.mp3', function (r) { r.fulfill({status: 404, body: ''}); });
    await page.evaluate(function () { Player.announce(2, Date.now() + 3000, false); });
    await page.waitForTimeout(1500);
    check(await page.evaluate(function () { return Player.prep && Player.prep.src === 'audio/Makkah.mp3' && Player.prep.ready; }), 'missing file: built-in adhan ready at once');
    await page.unroute('**/Islam_Sobhi.mp3');
    await page.evaluate(function () { Player.stop(false); Store.set('adhan_url', 'Makkah.mp3'); });

    await page.route('**/everyayah.com/**', function (route) {                        // ayahs of ~15 s (one part each)
        route.fulfill({status: 200, contentType: 'audio/mpeg', headers: {'Access-Control-Allow-Origin': '*'}, body: mp3.slice(0, 30000)});
    });
    // Quran through Web Audio: each ayah scheduled on the audio clock exactly where the previous one ends
    await page.evaluate(function () { Store.set('adhan_on', false); Store.set('q_wa', true); Player.stop(false); Player.quran({s: 1, a: 0, b: 0, r: ''}, true); });
    await page.waitForFunction(function () { var q = Player.q; return q && q.sched && q.sched[q.i + 1]; }, null, {timeout: 20000}).catch(function () { /* reported below */ });     // asked for with the last 5 s of an ayah
    var wa = await page.evaluate(function () {
        var q = Player.q;
        if (!q || !q.wa || !q.waOn) return 'web audio not playing: ' + JSON.stringify(q && {wa: q.wa, on: q.waOn}) + ' ' + Log.lines().slice(-4).join(' | ');
        var a = q.sched[q.i], b = q.sched[q.i + 1];
        if (!b) return 'next ayah not scheduled';
        var gap = Math.round((b.t - (a.t + a.d)) * 1000);
        return Math.abs(gap) <= 1 && !document.getElementById('aMain').getAttribute('src') ? 'ok' : 'gap ' + gap + ' ms';
    });
    check(wa === 'ok', 'Quran: next ayah scheduled back to back on the audio clock, no <audio> used (' + wa + ')');
    check(await page.evaluate(function () { return !/التحميل/.test(document.getElementById('plInfo').textContent); }), 'Web Audio reading left "loading"');
    await page.evaluate(function () { Player.qNext(); });
    await page.waitForTimeout(1500);
    check(await page.evaluate(function () { var q = Player.q; return q && q.wa && q.i === 1 && q.sched && q.sched[1] && q.srcs.length > 0; }), 'Next key restarts the clock at the next ayah');
    await page.evaluate(function () { Player.stop(false); Store.set('q_wa', false); });
    await page.unroute('**/everyayah.com/**');

    // 1.9.7: a long reading must not keep every played ayah in memory, and must never hang on one that does not come
    var clip = fs.readFileSync(path.join(ROOT, 'audio', 'ann', 'ann_0.wav'));          // ~2 s "ayahs"
    await page.route('**/everyayah.com/**', function (route) {
        if (/001003\.mp3$/.test(route.request().url())) return;                       // ayah 3: never answers
        route.fulfill({status: 200, contentType: 'audio/wav', headers: {'Access-Control-Allow-Origin': '*'}, body: clip});
    });
    await page.evaluate(function () { Store.set('q_wa', true); Player.quran({s: 1, a: 0, b: 0, r: ''}, true); });
    await page.waitForTimeout(3800);
    var mem = await page.evaluate(function () { var q = Player.q; return q && {i: q.i, n: q.srcs.length, wa: q.wa}; });
    check(mem && mem.wa && mem.i === 1 && mem.n === 1, 'played ayahs are let go (' + JSON.stringify(mem) + ')');
    await page.waitForTimeout(30000);
    var hang = await page.evaluate(function () {
        var l = Log.lines().join('\n');
        return {again: /not ready \d+ s after/.test(l), off: /web audio off \(ayah 3 not ready after 15 s\)|web audio off \(.*again\)/.test(l), wa: Player.q && Player.q.wa};
    });
    check(hang.again && hang.off && hang.wa === false, 'an ayah that never loads: tried again, then the <audio> player goes on (' + JSON.stringify(hang) + ')');
    await page.evaluate(function () { Player.stop(false); Store.set('q_wa', false); });
    await page.unroute('**/everyayah.com/**');

    // 1.14.3: a long ayah is decoded in parts, never whole (al-Baqarah 102 ran the TV out of memory)
    var longMp3 = fs.readFileSync(path.join(ROOT, 'audio', 'Makkah.mp3'));             // 202 s as every ayah
    var offline = false;
    await page.route('**/everyayah.com/**', function (route) {
        if (offline) return route.abort('internetdisconnected');
        route.fulfill({status: 200, contentType: 'audio/mpeg', headers: {'Access-Control-Allow-Origin': '*'}, body: longMp3});
    });
    await page.evaluate(function () { Store.set('q_wa', true); Player.quran({s: 1, a: 0, b: 0, r: ''}, true, {n: 2, sec: 180, tries: 1}); });
    await page.waitForTimeout(4000);
    var held = function () {
        return page.evaluate(function () {
            var q = Player.q, secs = 0, k;
            if (!q || !q.wa) return {wa: q && q.wa};
            q.srcs.forEach(function (x) { secs += x.buffer.duration; });
            for (k in q.bufs) for (var p in q.bufs[k].buf) secs += q.bufs[k].buf[p].b.duration;
            var sc = q.sched[q.i];
            return {wa: q.wa, n: q.items[q.i].n, sec: Math.round(Player.WA.ctx.currentTime - sc.t), secs: Math.round(secs), kept: Store.cacheGet('reading')};
        });
    };
    var h1 = await held();
    check(h1.wa && h1.n === 2 && h1.sec >= 170 && h1.sec <= 182, 'a cut-off reading goes on inside its ayah (' + JSON.stringify(h1) + ')');
    check(h1.secs < 40, 'long ayahs: only parts are decoded in memory (' + h1.secs + ' s of sound, whole ayahs would be 606 s)');
    // 1.23.1: the parts are written into the same few buffers again and again
    await page.evaluate(function () {
        var W = Player.WA, make = W.ctx.createBuffer;
        window.__made = 0;
        W.ctx.createBuffer = function (a, b, c) { window.__made++; return make.call(W.ctx, a, b, c); };
    });
    await page.waitForTimeout(12000);
    var pool = await page.evaluate(function () { var q = Player.q; delete Player.WA.ctx.createBuffer; return {made: window.__made, own: Player.WA.own, wa: q && q.wa, sec: q && Math.round(Player.WA.ctx.currentTime - q.sched[q.i].t)}; });
    check(pool.wa && pool.own && pool.made <= 2 && pool.sec > h1.sec + 9, '12 s further: no new sound memory (' + JSON.stringify(pool) + ')');
    check(h1.kept && h1.kept.n === 2 && h1.kept.item.s === 1, 'the place of the reading is kept');
    // Next pressed quickly to a far ayah: the ones on the way are not loaded (al-Baqarah took 4 times the memory)
    var asked = [];
    var note = function (r) { if (/everyayah/.test(r.url())) asked.push(r.url().slice(-7, -4)); };
    page.on('request', note);
    await page.evaluate(function () {
        window.__txt = Store.cacheGet('q112'); var a = [], i; for (i = 0; i < 40; i++) a.push('كلمة ' + i);
        Store.cachePut('q112', a);
        Player.quran({s: 112, a: 1, b: 0, r: ''}, true);
        var n = 0, t = setInterval(function () { if (++n > 38) { clearInterval(t); return; } Player.qNext(); }, 60);
    });
    await page.waitForTimeout(6500);
    page.removeListener('request', note);
    var far = await page.evaluate(function () { var q = Player.q; Store.cachePut('q112', window.__txt); return q && {n: q.items[q.i].n, wa: q.wa, srcs: q.srcs.length, bufs: Object.keys(q.bufs).length}; });
    check(far && far.wa && far.n === 38 && far.srcs > 0 && far.bufs <= 3 && asked.length <= 8, 'Next to a far ayah loads only that one (' + JSON.stringify(far) + ', asked for ' + asked.join() + ')');
    await page.evaluate(function () { Player.quran({s: 1, a: 0, b: 0, r: ''}, true, {n: 2, sec: 180, tries: 1}); });
    await page.waitForTimeout(3000);
    // network gone when the last ayah is needed: wait there, then go on with it (it used to skip to the end)
    offline = true;
    await page.evaluate(function () { var q = Player.q; q.bufs = {}; q.pre = {}; q.wait = {}; });
    await page.evaluate(function () { Player.q.i = 2; Player.q.sched = null; Player.qPlay(); });
    await page.waitForTimeout(6000);
    var w1 = await page.evaluate(function () { return {i: Player.q && Player.q.i, info: document.getElementById('plInfo').textContent}; });
    check(w1.i === 2 && /لا يوجد اتصال/.test(w1.info), 'no network: the reading waits at its ayah (' + JSON.stringify(w1) + ')');
    offline = false;
    await page.waitForTimeout(7000);
    var w2 = await held();
    check(w2.wa && w2.n === 3 && !/لا يوجد/.test(await page.evaluate(function () { return document.getElementById('plInfo').textContent; })), 'network back: goes on with the same ayah (' + JSON.stringify(w2) + ')');
    await page.evaluate(function () { Player.stop(false); });
    check(await page.evaluate(function () { return !Store.cacheGet('reading') && Player.cutOff(Date.now()) === null; }), 'a stopped reading is not started again later');
    check(await page.evaluate(function () {
        var now = Date.now(), r = {item: {s: 2}, n: 102, sec: 40, at: now - 60000, tries: 0}, a, b;
        Store.cachePut('reading', {item: {s: 2}, n: 102, sec: 40, at: now - 3600000, tries: 0}); a = Player.cutOff(now);
        r.tries = 3; Store.cachePut('reading', r); b = Player.cutOff(now);
        return a === null && b === null;
    }), 'not after an hour, and not for ever at the same ayah');
    await page.unroute('**/everyayah.com/**');
    await page.evaluate(function () { Store.set('q_wa', false); });

    // Quran through one <audio> (the switch off, or Web Audio missing)
    await page.evaluate(function () { Player.quran({s: 1, a: 0, b: 0, r: ''}, true); });
    await page.waitForTimeout(1500);
    var qm = await mode();
    check(qm === 'quran', 'Quran reading started (' + qm + ')');
    if (qm !== 'quran') console.log(await page.evaluate(function () { return Log.lines().slice(-12).join('\n'); }));
    // one player at a time (the TV has one audio decoder): the second <audio> stays empty, the next ayah follows at once
    var gap = await page.evaluate(function () {
        var q = Player.q, el = q.el, i0 = q.i;
        if (document.getElementById('aDua').getAttribute('src')) return 'second player was loaded';
        el.dispatchEvent(new Event('ended'));
        return Player.q.i === i0 + 1 && Player.q.el === el ? 'ok' : 'did not move on';
    });
    await page.waitForTimeout(400);
    var playing = await page.evaluate(function () { var q = Player.q; return q && !q.el.paused && q.el.currentTime > 0 && !document.getElementById('aDua').getAttribute('src'); });
    check(gap === 'ok' && playing, 'next ayah starts at once in the same player, second player untouched (' + gap + ')');
    // the TV's player cannot play blob: URLs (1.7.0 regression): media must be real addresses, and the player must leave "loading"
    var info = await page.evaluate(function () {
        return {blob: ['aMain', 'aDua'].some(function (id) { return /^blob:/.test(document.getElementById(id).src); }), text: document.getElementById('plInfo').textContent};
    });
    check(!info.blob && !/التحميل/.test(info.text), 'Quran plays real addresses, no blob: (' + info.text + ')');
    await page.waitForTimeout(1500);
    var pi = await page.evaluate(function () { return document.getElementById('plInfo').textContent; });
    var dg = await page.evaluate(function () { return document.querySelectorAll('#plInfo .num i.dg').length; });
    var bar = await page.evaluate(function () { return [document.getElementById('plT0').textContent, document.getElementById('plKT').textContent, document.getElementById('plT1').textContent]; });
    check(/^-\d\d:\d\d$/.test(bar[0]) && /^\d\d:\d\d$/.test(bar[1]) && bar[1] === bar[2], 'bar: time left at its start, time reached on the marker and at its end (' + bar + ')');
    check(/مضى \d\d:\d\d/.test(pi) && /بقي/.test(pi) && /زمن السورة/.test(pi) && dg > 8,
        'player line: ayah of, elapsed, left, surah time in fixed-width digits (' + pi + ')');
    check(await page.evaluate(function () { return /مكية/.test(document.getElementById('plMeta').textContent) && !!document.querySelector('#plText .an'); }),
        'surah line (Meccan, ayahs) and the ayah number in the text');
    await shot('09-quran');
    // a long ayah: wrapped over several lines, all of it on the screen
    await page.evaluate(function () { Player.qNext(); });
    await page.waitForTimeout(1200);
    var fit = await page.evaluate(function () {
        var t = document.getElementById('plText'), m = document.getElementById('plMid');
        return {lines: Math.round(t.offsetHeight / parseFloat(getComputedStyle(t).lineHeight)), fits: t.offsetHeight <= m.clientHeight && t.scrollWidth <= m.clientWidth + 2,
            fs: t.style.fontSize};
    });
    check(fit.lines >= 3 && fit.fits, 'long ayah wraps and fits the screen (' + JSON.stringify(fit) + ')');
    await shot('09b-quran-long');
    await key(10009);

    await page.evaluate(function () { Store.set('q_wa', true); });
    // adhkar
    await page.evaluate(function () { Player.azkar({z: 'ms', zt: 'أذكار الصباح'}, true); });
    await page.waitForTimeout(1500);
    check(await mode() === 'azkar', 'adhkar started');
    await shot('10-azkar');
    await key(10009);

    // adhkar after the prayer as text only: no sound, the next one comes by itself
    await page.evaluate(function () { Player.azkar({z: 'after', zt: 'الأذكار بعد السلام من الصلاة', text: true, p: 1}, true); });
    await page.waitForTimeout(1500);
    var az = await page.evaluate(function () { return {n: Player.q.items.length, c: document.getElementById('plCount').textContent, w: document.getElementById('plNote').textContent}; });
    check(az.n === 13 && /يُكرَّر 3 مرات/.test(az.c) && /مسلم/.test(az.w), 'after-prayer adhkar: one per page with times and source, Fajr/Maghrib-only ones left out at Dhuhr (' + JSON.stringify(az) + ')');
    var tx = await page.evaluate(function () {
        return {m: Player.mode, src: document.getElementById('aMain').getAttribute('src') || '', plain: document.getElementById('plText').className,
            fill: parseFloat(document.getElementById('plFill').style.width), info: document.getElementById('plInfo').textContent};
    });
    check(tx.m === 'azkar' && !tx.src && tx.plain === 'plain' && tx.fill > 0 && /الذكر 1 من/.test(tx.info), 'adhkar after the prayer shown as text (' + JSON.stringify(tx) + ')');
    await shot('10b-azkar-text');
    await key(13);                                              // pause
    var p1 = await page.evaluate(function () { return Player.q.txt.left; });
    await page.waitForTimeout(1200);
    check(await page.evaluate(function (p) { return Player.q.paused && Player.q.txt.left === p; }, p1), 'text adhkar pause');
    await key(13); await key(37);                               // resume, next
    check(await page.evaluate(function () { return Player.q.i === 1; }), 'text adhkar: next with the arrow');
    await page.waitForTimeout(600);
    await shot('10c-azkar-text-2');
    // counter on a dhikr said many times: 33, 32, ... (Western digits)
    var ct = await page.evaluate(function () {
        var q = Player.q, i = -1;
        q.items.forEach(function (x, k) { if (i < 0 && x.c === 33) i = k; });
        q.i = i; Player.qPlay();
        return {i: i, n: document.getElementById('plCtrN').textContent, on: document.getElementById('plCtr').className !== 'off', secs: q.items[i].secs};
    });
    await page.waitForTimeout(3500);
    var ct2 = await page.evaluate(function () { return document.getElementById('plCtrN').textContent; });
    check(ct.on && ct.n === '33' && +ct2 < 33 && +ct2 >= 30, 'dhikr counter counts down 33, 32, ... (' + JSON.stringify(ct) + ' -> ' + ct2 + ')');
    await shot('10d-azkar-counter');
    var an = await page.evaluate(function () {
        var q = Player.q, i = -1;
        q.items.forEach(function (x, k) { if (i < 0 && /الفلق/.test(x.w)) i = k; });
        q.i = i; Player.qPlay();
        return Array.prototype.map.call(document.querySelectorAll('#plText .an'), function (e) { return e.textContent; }).join(' ');
    });
    check(an === '﴿١﴾ ﴿٢﴾ ﴿٣﴾ ﴿٤﴾ ﴿٥﴾', 'Falaq in the adhkar has its ayah numbers ١..٥ (' + an + ')');
    await page.waitForTimeout(500);
    await shot('10e-azkar-falaq');
    var qs = await page.evaluate(function () {
        var r = {};
        Player.azkar({z: 'after', text: true, p: 0}, true);
        r.fajr = Player.q.items.length; r.fq = Player.q.items.filter(function (x) { return /الفلق/.test(x.w); })[0].c;
        Store.set('azk_after_qul3', false);
        Player.azkar({z: 'after', text: true, p: 1}, true);
        r.dq = Player.q.items.filter(function (x) { return /الفلق/.test(x.w); })[0].c;
        Store.set('azk_after_qul3', true);
        Player.azkar({z: 'after', text: true, p: 1}, true);
        r.dq3 = Player.q.items.filter(function (x) { return /الفلق/.test(x.w); })[0].c;
        return r;
    });
    check(qs.fajr === 16 && qs.fq === 3 && qs.dq === 1 && qs.dq3 === 3, 'Fajr adhkar (16) and the Quls 3 times (' + JSON.stringify(qs) + ')');
    await key(10009);

    // TV volume: a level of the TV's own scale for the adhan (Fajr apart) and per scheduled reading, then back as it was
    await page.evaluate(function () {
        window.__vol = 20; window.__mute = true;
        window.tizen = {tvaudiocontrol: {getVolume: function () { return window.__vol; }, setVolume: function (v) { window.__vol = v; },
            isMute: function () { return window.__mute; }, setMute: function (m) { window.__mute = m; }}};
        Store.set('adhan_tv_vol', 11); Store.set('adhan_tv_vol_fajr', 5); Store.set('adhan_on', false);
        Player.adhan(0, true);
    });
    await page.waitForTimeout(500);
    var v1 = await page.evaluate(function () { return [window.__vol, window.__mute]; });
    await page.evaluate(function () { Player.stop(false); });
    var v2 = await page.evaluate(function () { return [window.__vol, window.__mute]; });
    await page.evaluate(function () { Player.adhan(2, true); });
    await page.waitForTimeout(300);
    var v3 = await page.evaluate(function () { var v = window.__vol; Player.stop(false); return v; });
    check(v1[0] === 5 && !v1[1] && v2[0] === 20 && v2[1] && v3 === 11, 'adhan TV volume: Fajr 5, others 11, restored to 20 + mute (' + v1 + ' / ' + v2 + ' / ' + v3 + ')');
    await page.evaluate(function () { Player.quran({s: 1, a: 0, b: 0, r: '', v: 7}, true); });
    await page.waitForTimeout(300);
    var v4 = await page.evaluate(function () { var v = window.__vol; Player.stop(false); return [v, window.__vol]; });
    check(v4[0] === 7 && v4[1] === 20, 'scheduled reading at TV volume 7, restored after (' + v4 + ')');
    check(await page.evaluate(function () { Store.set('ann_snd', true); return Player.chime(); }), 'banner chime plays (Web Audio)');
    // the spoken banner: the recorded clip is decoded ahead and plays with the banner, 4 s before the adhan
    await page.evaluate(function () { Store.set('ann_snd', true); Store.set('adhan_pre_secs', 3); Player.voiceLoad(1, Date.now()); });
    await page.waitForTimeout(1500);
    var vo = await page.evaluate(function () { var b = Player.voices[Player.voiceFile(1, Date.now())]; return {ok: !!(b && b.duration), d: b && b.duration, ms: b && b.duration ? Player.voice(1, Date.now()) : 0}; });
    check(vo.ok && vo.d > 1 && vo.d < 4 && vo.ms > 1000, 'spoken "adhan about to be called" clip decoded and played (' + JSON.stringify(vo) + ')');
    await page.evaluate(function () { delete window.tizen; Store.set('adhan_tv_vol', 0); Store.set('adhan_tv_vol_fajr', 0); });

    // the round "Asr in 01:23" bubble on the board before the adhan
    await page.evaluate(function () { Store.set('pre_on', true); Store.set('pre_min', 120); Store.set('pre_mask', 31); Store.set('adhan_pre_secs', 0); });
    await page.waitForTimeout(1200);
    var pre = await page.evaluate(function () {
        var e = document.getElementById('pre'), r = e.getBoundingClientRect();
        return {shown: !e.classList.contains('hidden') && r.width > 100, round: Math.abs(r.width - r.height) < 2, txt: e.textContent};
    });
    check(pre.shown && pre.round && /بعد\d+:\d\d/.test(pre.txt), 'pre-prayer bubble shown as a circle (' + JSON.stringify(pre) + ')');
    await shot('11-pre-bubble');
    await page.evaluate(function () { Store.set('pre_min', 10); Store.set('adhan_pre_secs', 3); });

    // text notice before a scheduled reading ("سوف تبدأ قراءة سورة … بعد قليل") until it starts, then gone
    await page.evaluate(function () {
        Store.set('pre_on', false);
        var d = new Date(Date.now() + 120000), m = d.getHours() * 60 + d.getMinutes();
        Store.set('q_open_secs', 600);
        Store.set('quran_on', true);
        Store.set('quran_items', [{id: 77, s: 18, a: 0, b: 0, r: '', t: 'fix', h: m, d: 127, on: true}]);
    });
    await page.waitForTimeout(1300);
    var qn = await page.evaluate(function () { var e = document.getElementById('notice'); return {on: !e.classList.contains('hidden'), txt: e.textContent}; });
    check(qn.on && /سوف تبدأ قراءة سورة الكهف بعد قليل/.test(qn.txt) && /\d+:\d\d/.test(qn.txt), 'notice before the scheduled reading (' + JSON.stringify(qn) + ')');
    await shot('12-quran-notice');
    await page.evaluate(function () { Store.set('q_open_secs', 30); });
    await page.waitForTimeout(1300);
    check(await page.evaluate(function () { return document.getElementById('notice').classList.contains('hidden'); }), 'no notice outside the lead time');
    await page.evaluate(function () { Store.set('q_open_secs', 600); Player.quran({s: 1, a: 0, b: 0, r: ''}, true); });
    await page.waitForTimeout(1300);
    check(await page.evaluate(function () { return document.getElementById('notice').classList.contains('hidden'); }), 'notice gone once a reading plays');
    // natural end of a reading: "جارٍ العودة…" for a moment, then back to the previous app (TV.hide)
    var rn = await page.evaluate(function () {
        Store.set('quran_items', []);
        var hid = 0, h = TV.hide; TV.hide = function () { hid++; };
        Player.stop(false);
        Store.set('after_quran', 2);
        Player.mode = 'quran'; Player.ret = true; Player.ev = 'quran'; Player.evTest = false; Player.stop(true);
        var e = document.getElementById('notice'), r = {on: !e.classList.contains('hidden'), txt: e.textContent};
        return new Promise(function (ok) { setTimeout(function () { r.hid1 = hid; setTimeout(function () { r.hid2 = hid; TV.hide = h; ok(r); }, 1500); }, 1000); });
    });
    check(rn.on && /جارٍ العودة لآخر تطبيق مفتوح/.test(rn.txt) && rn.hid1 === 0 && rn.hid2 === 1, 'return notice, then back to the previous app (' + JSON.stringify(rn) + ')');
    await shot('13-return-notice');
    await page.waitForTimeout(1500);
    check(await page.evaluate(function () { return document.getElementById('notice').classList.contains('hidden'); }), 'return notice goes away');

    // the TV's own banner: only while hidden, once per event, and never when the TV has no such function
    var nb = await page.evaluate(function () {
        var r = {none: TV.canBanner(), test: TV.banner('a', 'b')}, got = [], hidden = true;
        window.webapis = window.webapis || {};
        webapis.postPlainNotification = function (a, b) { got.push(a + '|' + b); };
        Object.defineProperty(document, 'hidden', {configurable: true, get: function () { return hidden; }});
        Store.set('pre_mask', 31); Store.set('pre_min', 120); Store.set('adhan_on', false);
        return new Promise(function (ok) { setTimeout(function () {
            r.got = got.slice();
            delete document.hidden; delete webapis.postPlainNotification; Store.set('pre_min', 10); ok(r);
        }, 7500); });
    });
    check(nb.none === false && nb.test === 'unsupported' && nb.got.some(function (x) { return /^صلاة .+ بعد .+\|الأذان الساعة \d\d:\d\d$/.test(x); })
        && nb.got.every(function (x) { return /^(صلاة .+ بعد .+\|الأذان الساعة |حان وقت صلاة .+\|)\d\d:\d\d$/.test(x); })
        && nb.got.filter(function (x, i) { return nb.got.indexOf(x) !== i; }).length === 0, 'TV banner over another app (' + JSON.stringify(nb) + ')');
    // "a chosen app" after an event: picked from the TV's list, opened at the end; no list = said plainly, nothing saved
    var pick = async function (list, down) {
        await page.evaluate(function (l) {
            TV.apps = function (ok) { ok(l); };
            Store.set('after_azkar', -1); Store.set('after_azkar_app', null);
            Menu.close();
        }, list);
        await key(403);
        await goRow('الأذكار'); await key(13);
        await goRow('بعد أذكار الصباح والمساء'); await key(13);
        await goRow('تطبيق معيّن…');
        if (down) await shot('14-after-choice');
        await key(13);
        for (var g = 0; g < down; g++) await key(40);
        if (down) await shot('15-after-apps');
    };
    await pick([], 0);
    var none = await page.evaluate(function () { return {txt: document.getElementById('menuList').textContent, m: Store.get('after_azkar'), a: Store.get('after_azkar_app')}; });
    check(/لا يعرض قائمة تطبيقاته/.test(none.txt) && /YouTube/.test(none.txt) && none.m === -1 && none.a === null, 'no app list: the well-known apps instead, nothing saved yet');
    await goRow('YouTube');
    await shot('16-known-apps');
    await key(13);
    var kn = await page.evaluate(function () { return {m: Store.get('after_azkar'), a: Store.get('after_azkar_app')}; });
    check(kn.m === 3 && kn.a && kn.a.name === 'YouTube' && kn.a.ids.length === 3, 'a well-known app is saved with all its ids');
    // the first ids are refused, the last one opens; then none opens and the viewer is told
    var tried = await page.evaluate(function () {
        var had = window.tizen, ids = [], good = '111299001912';
        window.tizen = {application: {launch: function (id, ok, fail) { ids.push(id); setTimeout(function () { if (id === good) ok(); else fail({name: 'NotFoundError'}); }, 5); }}};
        var failed = 0, app = Store.get('after_azkar_app');
        TV.launch(app, function () { failed++; });
        return new Promise(function (done) { setTimeout(function () {
            var first = {ids: ids.slice(), failed: failed};
            good = '';
            TV.launch('x.Y', function () { failed++; });
            setTimeout(function () { window.tizen = had; done({first: first, failed: failed}); }, 300);
        }, 300); });
    });
    check(tried.first.ids.join() === kn.a.ids.join() && !tried.first.failed && tried.failed === 1, 'every id is tried until one opens (' + JSON.stringify(tried) + ')');
    await goRow('جرّب فتحه الآن');
    await shot('17-known-app-try');
    await pick([{id: 'b.B', name: 'Beta'}, {id: 'a.A', name: 'Alpha'}], 1);
    await key(13);
    var got = await page.evaluate(function () { return {m: Store.get('after_azkar'), a: Store.get('after_azkar_app'), txt: document.getElementById('menuList').textContent}; });
    check(got.m === 3 && got.a && got.a.id === 'b.B' && /فتح Beta/.test(got.txt), 'app chosen for after the adhkar (' + JSON.stringify(got.a) + ')');
    var op = async function (ev, test) {
        return page.evaluate(function (x) {
            Menu.close();
            var opened = [], l = TV.launch, h = TV.hide, hid = 0;
            TV.launch = function (a) { opened.push(a.id || a); }; TV.hide = function () { hid++; };
            Player.stop(false);
            Player.mode = 'azkar'; Player.ret = false; Player.ev = x[0]; Player.evTest = x[1]; Player.stop(true);
            var txt = document.getElementById('notice').textContent;
            return new Promise(function (ok) { setTimeout(function () { TV.launch = l; TV.hide = h; ok({opened: opened, hid: hid, txt: txt}); }, 2600); });
        }, [ev, test]);
    };
    var o1 = await op('azkar', false), o2 = await op('sleep', false), o3 = await op('azkar', true);
    check(o1.opened.join() === 'b.B' && /جارٍ فتح «Beta»/.test(o1.txt) && !o1.hid, 'chosen app opens after its event (' + JSON.stringify(o1) + ')');
    check(!o2.opened.length && !o3.opened.length && !o2.hid && !o3.hid, 'not after another event, not after a manual try');
    // the spoken adhkar after the iqama keep the return state of the adhan, though their text loads later
    var ch = await page.evaluate(function () {
        Player.stop(false);
        Player.azkar({z: 'after', zt: 'x', text: true, p: 1, ret: true}, true);
        var r = {ret: Player.ret, ev: Player.ev, test: Player.evTest};
        Player.stop(false);
        return r;
    });
    check(ch.ret === true && ch.ev === 'iqama' && ch.test === false, 'adhkar after the iqama go on with its return (' + JSON.stringify(ch) + ')');

    // a message from the developer (js/stats.js): waits while something plays, then shows once
    var dm = await page.evaluate(function () {
        var pd = App.prayerData(), keep = pd.times, r = {}, got = 0, ok = function () { got++; };
        Menu.close();
        pd.times = [];                                   // no prayer near
        var busy = Player.busy; Player.busy = function () { return true; };
        Stats.show({id: 'm1', title: 'رسالة من المطوّر', text: 'نص الرسالة'}, ok);
        r.busy = Menu.isOpen() || got > 0;
        Player.busy = busy;
        Stats.show({id: 'm1', title: 'رسالة من المطوّر', text: 'نص الرسالة'}, ok);
        r.open = Menu.isOpen(); r.got = got; r.txt = document.body.innerText.indexOf('نص الرسالة') >= 0;
        Menu.close(); pd.times = keep;
        return r;
    });
    check(!dm.busy && dm.open && dm.got === 1 && dm.txt, 'message from the developer waits for a free screen (' + JSON.stringify(dm) + ')');

    // the real trigger: wait for the next prayer minute from the fake page (max ~2 min)
    var at = await page.evaluate(function () { var p = App.prayerData(); return MHCore.atMinute(p.times[2]); });
    var wait = at - Date.now() - 4000;
    if (!process.env.QUICK && wait > 0 && wait < 130000) {
        console.log('waiting ' + Math.round(wait / 1000) + ' s for the scheduled adhan…');
        await page.evaluate(function () { Store.set('adhan_last', ''); Store.set('adhan_on', true); });
        await page.waitForTimeout(wait + 2500);
        var m = await mode();
        check(m === 'ann' || m === 'adhan', 'scheduled adhan fires on time (' + m + ')');
        await page.waitForTimeout(3000);
        check(await mode() === 'adhan', 'adhan playing at the prayer minute');
    }

    console.log(errors.length ? 'ERRORS:\n' + errors.join('\n') : 'no errors');
    await browser.close();
    server.close();
    process.exit(errors.filter(function (e) { return /FAIL|Error/.test(e); }).length ? 1 : 0);
});
