/* Mawaqit Home TV - on-screen widgets. Copyright (c) 2026 Moh-F. All rights reserved. */
(function (root) {
    'use strict';
    var C = MHCore, D = MHData;

    function $(id) { return document.getElementById(id); }

    function esc(s) {
        return String(s).replace(/[&<>"]/g, function (c) { return {'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;'}[c]; });
    }

    /**
     * Numbers whose digits change every second: each digit in a fixed-width box, so nothing shifts as they tick
     * (Tajawal has proportional digits and Chromium 47 ignores font-variant-numeric).
     */
    function num(str) {
        return esc(str).replace(/[0-9\u0660-\u0669]/g, '<i class="dg">$&</i>').replace(/:/g, '<i class="dc">:</i>');
    }
    function setNum(el, str) {
        if (el._n === str) return;            // no DOM work when nothing changed
        el._n = str;
        el.innerHTML = num(str);
    }

    /**
     * Arabic text with numbers in it ("05 ساعة  12 دقيقة"): every number becomes a left-to-right island of fixed-width
     * digits, so the digits neither jump while they tick nor swap places in the right-to-left line. "|" = spaced dot.
     */
    function numRuns(str) {
        return esc(str).replace(/[0-9\u0660-\u0669]+(?::[0-9\u0660-\u0669]+)*/g, function (r) { return '<span class="num">' + num(r) + '</span>'; })
            .replace(/\|/g, '<i class="sp">•</i>');
    }
    function setRuns(el, str) {
        if (el._n === str) return;
        el._n = str;
        el.innerHTML = numRuns(str);
    }

    /** Show / hide. With smooth transitions on, an element with class "fx" fades out before it is hidden. */
    function show(el, on) {
        clearTimeout(el._fx);
        if (on) { el.classList.remove('fx-out'); el.classList.remove('hidden'); return; }
        if (el.classList.contains('hidden')) return;
        // nothing is drawn while the app is hidden: no fade then, it could stay on the screen half-way
        if (document.hidden || !el.classList.contains('fx') || !document.body.classList.contains('anim')) { el.classList.remove('fx-out'); el.classList.add('hidden'); return; }
        el.classList.add('fx-out');
        el._fx = setTimeout(function () { el.classList.remove('fx-out'); el.classList.add('hidden'); }, 280);
    }

    /** Friday dhuhr is "الجمعة" */
    function prayerName(idx, at) {
        var d = at ? new Date(at) : new Date();
        if (idx === 1 && d.getDay() === 5) return T('الجمعة');
        return D.PRAYERS[idx] || '';
    }

    function hijriText(adj) {
        var h = C.gregToHijri(new Date(), adj);
        return T('{0} {1} {2} هـ', h[2], D.HIJRI_MONTHS[Math.max(1, Math.min(12, h[1])) - 1], h[0]);
    }

    function gregText() {
        var d = new Date();
        return T('{0}  {1} {2} {3}', D.DAY_NAMES[d.getDay()], d.getDate(), D.MONTHS[d.getMonth()], d.getFullYear());
    }

    // ---------------------------------------------------------------- weather icons (SVG: the TV may lack colour emoji)
    var WI = {
        sun: '<circle cx="32" cy="32" r="12" fill="#FFC83D"/><g stroke="#FFC83D" stroke-width="4" stroke-linecap="round">'
            + '<path d="M32 6v8M32 50v8M6 32h8M50 32h8M13.6 13.6l5.7 5.7M44.7 44.7l5.7 5.7M13.6 50.4l5.7-5.7M44.7 19.3l5.7-5.7"/></g>',
        moon: '<path d="M40 8a24 24 0 1 0 16 38A20 20 0 0 1 40 8z" fill="#F4E7B0"/>',
        cloud: '<path d="M18 50h30a11 11 0 0 0 0-22 15 15 0 0 0-29 3A9.5 9.5 0 0 0 18 50z" fill="#D9E2EA"/>',
        partly: '<circle cx="24" cy="22" r="10" fill="#FFC83D"/><path d="M20 52h28a10 10 0 0 0 0-20 14 14 0 0 0-27 3A8.5 8.5 0 0 0 20 52z" fill="#E6EDF3"/>',
        fog: '<g stroke="#C9D3DC" stroke-width="5" stroke-linecap="round"><path d="M10 24h44M14 34h40M10 44h44"/></g>',
        rain: '<path d="M16 40h32a10 10 0 0 0 0-20 14 14 0 0 0-27 3A8.5 8.5 0 0 0 16 40z" fill="#B8C4CF"/>'
            + '<g stroke="#5BB8FF" stroke-width="4" stroke-linecap="round"><path d="M22 46l-3 8M32 46l-3 8M42 46l-3 8"/></g>',
        shower: '<circle cx="22" cy="18" r="8" fill="#FFC83D"/><path d="M18 40h30a10 10 0 0 0 0-20 14 14 0 0 0-27 3A8.5 8.5 0 0 0 18 40z" fill="#D2DBE3"/>'
            + '<g stroke="#5BB8FF" stroke-width="4" stroke-linecap="round"><path d="M28 46l-3 8M40 46l-3 8"/></g>',
        snow: '<path d="M16 38h32a10 10 0 0 0 0-20 14 14 0 0 0-27 3A8.5 8.5 0 0 0 16 38z" fill="#D9E2EA"/>'
            + '<g fill="#fff"><circle cx="22" cy="48" r="3.5"/><circle cx="32" cy="54" r="3.5"/><circle cx="42" cy="48" r="3.5"/></g>',
        storm: '<path d="M16 38h32a10 10 0 0 0 0-20 14 14 0 0 0-27 3A8.5 8.5 0 0 0 16 38z" fill="#8E9AA6"/>'
            + '<path d="M34 40l-8 12h7l-4 10 12-15h-7l4-7z" fill="#FFD43B"/>'
    };

    function wIcon(code, day, small) {
        return '<svg class="wi' + (small ? ' s' : '') + '" viewBox="0 0 64 64">' + WI[C.weatherKind(code, day)] + '</svg>';
    }

    function heat(t) {
        if (t >= 30) return '#FF7A59';
        if (t >= 22) return '#FFB066';
        if (t >= 12) return '#FFFFFF';
        if (t >= 3) return '#8FD3FF';
        return '#B5C7FF';
    }

    // ---------------------------------------------------------------- widgets
    var UI = {
        $: $, esc: esc, num: num, setNum: setNum, numRuns: numRuns, setRuns: setRuns, show: show, prayerName: prayerName, hijriText: hijriText,

        clock: function () {
            var el = $('clock');
            if (!Store.get('clock_on') || Store.get('bg_mode') !== 'live') { el.classList.add('off'); return; }   // the board has its own clock
            el.classList.remove('off');
            var d = new Date();
            el.innerHTML = '<div class="c-t num">' + num(C.pad2(d.getHours()) + ':' + C.pad2(d.getMinutes()))
                + '<small>' + num(':' + C.pad2(d.getSeconds())) + '</small></div><div class="c-d">' + esc(gregText()) + '</div>'
                + '<div class="c-h">' + esc(hijriText(App.hijriAdj())) + '</div>';
        },

        /** Prayer-times status: 'choose' (no mosque entered yet), 'online' (green dot); 'saved' (page not read, saved mosque calendar) and 'none' (no times): red, always shown. */
        timesStat: function (state) {
            var el = $('tstat');
            if (!el) return;
            var on = state !== 'online' || !!Store.get('times_badge');    // red messages stay until the page is read
            document.body.classList[on ? 'add' : 'remove']('tstat');
            if (!on) { el.className = 'off'; return; }
            el.className = 'ts-' + state;
            el.innerHTML = state === 'online' ? '<b>●</b> ' + T('أونلاين')
                : state === 'choose' ? T('اختر مسجدك لتظهر أوقات الصلاة ويُرفع الأذان: الإعدادات ← المسجد والأوقات ← رابط صفحة المسجد')
                : state === 'saved' ? T('⚠ تعذّر جلب الأوقات من صفحة المسجد — الأذان بأوقات المسجد المحفوظة لليوم')
                : T('⚠ تعذّر جلب أوقات الصلاة الصحيحة من صفحة المسجد — لن يُرفع الأذان حتى تُقرأ');
        },

        devName: function () {
            var el = $('devname'), on = !!Store.get('dev_name');
            document.body.classList[on ? 'add' : 'remove']('devname');
            if (!on) { el.classList.add('off'); return; }
            el.textContent = '\uD83D\uDCFA  ' + TV.deviceName();     // TV emoji
            el.classList.remove('off');
        },

        weather: function (w) {
            var el = $('weather');
            if (!Store.get('w_on') || !w) { el.classList.add('off'); return; }
            el.classList.remove('off');
            var days = '';
            for (var i = 0; i < Math.min(3, w.days.length); i++) {
                var dd = w.days[i];
                days += '<div class="w-day"><div>' + (i === 0 ? T('اليوم') : i === 1 ? T('غداً') : esc(D.DAY_NAMES[new Date(dd.date).getDay()]))
                    + '</div>' + wIcon(dd.code, true, true) + '<div class="mx"><span style="color:' + heat(dd.max) + '">' + dd.max
                    + '°</span> / ' + dd.min + '°</div>' + (dd.rain >= 0 ? '<div>☂ ' + dd.rain + '%</div>' : '') + '</div>';
            }
            var upd = '';
            if (Store.get('w_age') && w.at) {
                var a = new Date(w.at), age = Math.round((Date.now() - w.at) / 60000);
                upd = '<div class="w-age' + (age >= 30 ? ' old' : '') + '">' + T('آخر تحديث:') + ' '
                    + (a.toDateString() === new Date().toDateString() ? '' : '<span class="num">' + C.pad2(a.getDate()) + '.' + C.pad2(a.getMonth() + 1) + '.</span> ')
                    + '<span class="num">' + C.pad2(a.getHours()) + ':' + C.pad2(a.getMinutes()) + '</span></div>';
            }
            el.innerHTML = '<div class="w-city">' + esc(w.city || '') + '</div>'
                + '<div class="w-now">' + wIcon(w.code, w.isDay) + '<span class="tmp" style="color:' + heat(w.temp) + '">' + w.temp + '°</span></div>'
                + '<div class="w-sub">' + (w.feels !== null ? '<span>' + T('المحسوسة {0}°', w.feels) + '</span> ' : '') + '<span>' + T('رطوبة {0}%', w.hum) + '</span>'
                + (w.wind !== null ? ' <span>' + T('رياح {0} كم/س', w.wind) + '</span>' : '') + '</div>'
                + '<div class="w-days">' + days + '</div>'
                + upd;
        },

        /** Countdown card rows, like the Android cdRows(). */
        cdRows: function (times) {
            var r = [], adj = App.hijriAdj(), now = Date.now();
            var hm = C.gregToHijri(new Date(), adj)[1];
            if (Store.get('cd_ramadan') && hm !== 9) r.push([T('باقي على رمضان'), C.remaining(C.nextHijri(9, 1, adj), true)]);
            if (Store.get('cd_fitr')) r.push([T('باقي على عيد الفطر'), C.remaining(C.nextHijri(10, 1, adj), true)]);
            if (Store.get('cd_adha')) r.push([T('باقي على عيد الأضحى'), C.remaining(C.nextHijri(12, 10, adj), true)]);
            var tomorrowDate = new Date(now);
            tomorrowDate.setDate(tomorrowDate.getDate() + 1);
            var tomorrowPd = App.prayerForDate ? App.prayerForDate(tomorrowDate) : null;
            var tomorrowTimes = tomorrowPd && tomorrowPd.times;
            var ram = times && App.ramadan() ? C.ramadanTimes(times, App.imsakMin(), now, tomorrowTimes) : null;
            if (ram && ram.at > now) r.unshift([ram.next === 'iftar' ? T('باقي على الإفطار') : T('باقي على الإمساك'), C.remaining(ram.at, false)]);
            var showPray = !ram && (!Store.get('cd_pray_ramadan') || hm === 9);
            if (times && showPray && Store.get('cd_fajr')) {
                var fajrAt = C.nextPrayer(times, 0, now, tomorrowTimes);
                if (fajrAt) r.push([T('باقي للفجر'), C.remaining(fajrAt, false)]);
            }
            if (times && showPray && Store.get('cd_maghrib')) {
                var maghribAt = C.nextPrayer(times, 3, now, tomorrowTimes);
                if (maghribAt) r.push([T('باقي للمغرب'), C.remaining(maghribAt, false)]);
            }
            if (Store.get('occ_rows')) {
                var win = Math.max(1, Store.get('occ_win')) * C.DAY;
                D.OCC.forEach(function (o) {
                    if (!Store.get('occ_' + o[0])) return;
                    var t = C.nextHijri(o[2], o[3], adj);
                    if (t - now > 0 && t - now <= win) r.push([o[1], C.remaining(t, true)]);
                });
                if (Store.get('occ_white')) {
                    var tw = C.nextWhiteDays(adj);
                    if (tw - now > 0 && tw - now <= 3 * C.DAY) r.push([T('باقي على الأيام البيض'), C.remaining(tw, true)]);
                }
            }
            (Store.get('cd_events') || []).forEach(function (e) {
                if (e.ts > now && e.on !== false) r.push([e.t, C.remaining(e.ts, true)]);
            });
            return r;
        },

        countdown: function (times) {
            var el = $('cd');
            var rows = Store.get('cd_on') ? UI.cdRows(times) : [];
            if (!rows.length) { el.classList.add('off'); return; }
            el.classList.remove('off');
            el.innerHTML = rows.map(function (x) {
                return '<div class="r"><div class="l">' + esc(x[0]) + '</div><div class="v">' + numRuns(x[1]) + '</div></div>';
            }).join('');
        },

        // ---------------------------------------------------------------- moon (texture + terminator shadow)
        moonImg: null,
        moonDrawn: '',
        moonWait: [],
        loadMoonImg: function (cb) {
            if (UI.moonImg && UI.moonImg.complete) return;
            UI.moonWait.push(cb);
            if (UI.moonImg) return;
            UI.moonImg = new Image();
            UI.moonImg.onload = function () { UI.moonWait.forEach(function (f) { f(); }); UI.moonWait = []; };
            UI.moonImg.src = 'img/moon_tex.jpg';
        },
        /** Moon with its real phase: texture, dark limb and terminator, optional glow. */
        drawMoon: function (cv, age, glow) {
            var g = cv.getContext('2d'), W = cv.width, r = W * (glow > 0 ? 0.38 : 0.48), cx = W / 2, cy = W / 2;
            g.clearRect(0, 0, W, W);
            var lit = C.moonLit(age);
            if (glow > 0) {
                var gr = g.createRadialGradient(cx, cy, r, cx, cy, W / 2);
                gr.addColorStop(0, 'rgba(255,244,214,' + (0.55 * glow * (0.25 + 0.75 * lit)) + ')');
                gr.addColorStop(1, 'rgba(255,244,214,0)');
                g.fillStyle = gr;
                g.fillRect(0, 0, W, W);
            }
            g.save();
            g.beginPath();
            g.arc(cx, cy, r, 0, Math.PI * 2);
            g.clip();
            if (UI.moonImg && UI.moonImg.complete && UI.moonImg.naturalWidth) g.drawImage(UI.moonImg, cx - r, cy - r, 2 * r, 2 * r);
            else { g.fillStyle = '#d8d8d0'; g.fillRect(cx - r, cy - r, 2 * r, 2 * r); }
            var waxing = age < C.SYNODIC / 2;                        // waxing: lit on the right
            var k = Math.cos(2 * Math.PI * age / C.SYNODIC);         // 1 new moon, -1 full moon
            var sgn = waxing ? 1 : -1;
            g.fillStyle = 'rgba(0,0,0,0.86)';
            g.beginPath();
            g.moveTo(cx, cy - r);
            g.arc(cx, cy, r, -Math.PI / 2, Math.PI / 2, waxing);     // along the dark limb, top -> bottom
            for (var i = 0; i <= 40; i++) {                          // terminator, bottom -> top
                var a = Math.PI / 2 - Math.PI * i / 40;
                g.lineTo(cx + Math.cos(a) * r * k * sgn, cy + Math.sin(a) * r);
            }
            g.closePath();
            g.fill();
            g.restore();
        },
        moon: function (force) {
            var el = $('moon');
            if (!Store.get('moon_on')) { el.classList.add('off'); return; }
            el.classList.remove('off');
            var age = C.moonAge(Date.now());
            var key = age.toFixed(2);
            if (!force && key === UI.moonDrawn) return;
            UI.moonDrawn = key;
            var sz = Math.round(150 * Math.max(40, Math.min(250, Store.get('moon_size'))) / 100);
            var cv = $('moonCv');
            cv.style.width = cv.style.height = sz + 'px';
            var draw = function () { UI.drawMoon(cv, age, Store.get('moon_glow') / 100); };
            UI.loadMoonImg(draw);
            draw();
            var h = C.gregToHijri(new Date(), App.hijriAdj());
            $('moonTxt').textContent = C.moonPhaseName(age) + ' • ' + h[2] + ' ' + D.HIJRI_MONTHS[h[1] - 1];
        },

        /** "العصر بعد 04:59" badge in the last minutes before an adhan. */
        pre: function (times, busy) {
            var el = $('pre');
            var now = Date.now(), tomorrowDate = new Date(now);
            tomorrowDate.setDate(tomorrowDate.getDate() + 1);
            var tomorrowPd = App.prayerForDate ? App.prayerForDate(tomorrowDate) : null;
            var u = times && Store.get('pre_on') && !busy ?
                C.upcoming(times, Store.get('pre_mask'), now, tomorrowPd && tomorrowPd.times) : null;
            var rem = u ? u.at - Date.now() : 0;
            var lead = Store.get('adhan_pre_secs') * 1000;
            if (!u || rem <= lead || rem > Store.get('pre_min') * 60000) { show(el, false); return; }
            var tm = Store.get('pre_secs') ? C.mmss(rem) : T('{0} د', Math.ceil(rem / 60000));
            var circ = Store.get('pre_shape') !== 'pill', k = (circ ? 'c' : 'p') + Store.get('pre_size');
            if (el._k !== k) {                                  // shape / size changed: rebuild
                el._k = k;
                var d = Math.round(230 * Math.max(50, Math.min(250, Store.get('pre_size'))) / 100);
                el.className = el.className.replace(/\b(circle|pill)\b/g, '').replace(/\s+$/, '') + (circ ? ' circle' : ' pill');
                el.style.width = el.style.height = circ ? d + 'px' : '';
                el.style.fontSize = circ ? Math.round(d * 0.2) + 'px' : Math.round(38 * d / 230) + 'px';
                el.innerHTML = '<span class="n"></span><span class="a">' + T('بعد') + '</span><span class="t num"></span>';
                el._n = el._t = null;
            }
            var nm = prayerName(u.idx, u.at);
            if (el._n !== nm) { el._n = nm; el.children[0].textContent = nm; }
            setNum(el.children[2], tm);
            show(el, true);
        },

        // ---------------------------------------------------------------- the prayer board (main screen)
        b: null,
        boardBuild: function () {
            var el = $('board');
            var stars = '';
            for (var i = 0; i < 70; i++) {
                var x = (i * 137.5) % 100, y = (i * 61.8 + (i % 7) * 9) % 62;    // spread without randomness
                stars += '<i style="left:' + x.toFixed(1) + '%;top:' + y.toFixed(1) + '%;-webkit-animation-delay:' + (i % 9) * 0.7
                    + 's;animation-delay:' + (i % 9) * 0.7 + 's;' + (i % 5 === 0 ? 'width:4px;height:4px;' : '') + '"></i>';
            }
            var cards = '';
            var keys = [['p0', T('الفجر')], ['sh', T('الشروق')], ['p1', T('الظهر')], ['p2', T('العصر')], ['p3', T('المغرب')], ['p4', T('العشاء')]];
            keys.forEach(function (k) {
                cards += '<div class="b-p" id="b_' + k[0] + '"><div class="n">' + k[1] + '</div><div class="t">--:--</div><div class="i"></div><div class="tg"></div></div>';
            });
            el.innerHTML = '<div id="sky"><div class="sky-l" id="skyA"></div><div class="sky-l" id="skyB"></div>'
                + '<div class="ph-l" id="phA"></div><div class="ph-l" id="phB"></div><div id="phDim"></div>'
                + '<div class="glow g1"></div><div class="glow g2"></div><div id="stars">' + stars + '</div><div class="pattern"></div></div>'
                + '<div class="b-head"><div class="b-name" id="bName"></div><div class="b-sub" id="bSub"></div></div>'
                + '<div class="b-center"><div class="b-clockrow"><div class="b-side b-sr" id="bSr"></div>'
                + '<div class="b-clock num"><span id="bHM"></span><small id="bS"></small></div><div class="b-side b-jm" id="bJm"></div></div>'
                + '<div class="b-date" id="bDate"></div>'
                + '<div class="b-hijri"><canvas id="bMoon" width="96" height="96"></canvas><span id="bHijri"></span></div></div>'
                + '<div class="b-next" id="bNext"><div class="b-rw"><svg class="b-ring" viewBox="0 0 160 160">'
                + '<circle class="rt" cx="80" cy="80" r="' + UI.RING_R + '"/><circle class="rf" id="bRingF" cx="80" cy="80" r="' + UI.RING_R
                + '" transform="rotate(-90 80 80)" stroke-dasharray="' + UI.ringLen() + '"/></svg>'
                + '<div class="b-rc"><div class="b-rn num" id="bRN"></div><div class="b-ru" id="bRU"></div></div></div>'
                + '<div class="b-ntx"><div class="b-nl">' + T('الصلاة القادمة') + '</div><div class="b-nn" id="bNN"></div>'
                + '<div class="b-nt"><span class="w" id="bNW">' + T('بعد') + '</span> <span class="v num" id="bNT"></span></div><div class="b-bar"><div class="b-fill" id="bFill"></div></div></div></div>'
                + '<div class="b-ticker" id="bTick"></div>'
                + '<div class="b-row" id="bRow">' + cards + '</div><div id="phCredit"></div>';
            UI.b = {phase: '', sky: 0, ph: 0, tick: 0, tickAt: 0, moonKey: '', day: -1};
        },

        SKY: {
            night: 'radial-gradient(ellipse at 70% 10%, #1c2a63 0%, #0a1233 45%, #03061a 100%)',
            dawn: 'linear-gradient(to bottom, #1d1b4a 0%, #5a3f78 55%, #c27a7f 100%)',
            morning: 'linear-gradient(to bottom, #0f4c6e 0%, #2b86a0 60%, #8fd0d6 100%)',
            day: 'linear-gradient(to bottom, #0b5a54 0%, #13826e 60%, #5cb89a 100%)',
            golden: 'linear-gradient(to bottom, #4a3110 0%, #94601e 60%, #e0a24a 100%)',
            sunset: 'linear-gradient(to bottom, #2c1240 0%, #8c2f45 55%, #ef8a4c 100%)'
        },

        /** Board photo background: cross-fade to a new picture once it has loaded; keeps the old one on failure. */
        photoShow: function (url, credit, ok, fail) {
            if (!UI.b) UI.boardBuild();
            var img = new Image();
            img.onload = function () {
                var B = UI.b, top = B.ph ? $('phA') : $('phB'), bot = B.ph ? $('phB') : $('phA');
                top.style.backgroundImage = 'url("' + url.replace(/"/g, '%22') + '")';
                top.style.opacity = 1;
                bot.style.opacity = 0;
                B.ph = 1 - B.ph;
                $('phCredit').textContent = credit || '';
                if (ok) ok();
            };
            img.onerror = function () { if (fail) fail(new Error('image ' + url.split('?')[0])); };
            img.src = url;
        },

        photoState: function (on) {
            if (!UI.b) UI.boardBuild();
            document.body.classList[on ? 'add' : 'remove']('photo');
            if (!on) { $('phA').style.opacity = 0; $('phB').style.opacity = 0; $('phCredit').textContent = ''; }
            $('phDim').style.opacity = on ? Math.max(0, Math.min(85, Store.get('photo_dim'))) / 100 : 0;
        },

        RING_R: 70,
        ringLen: function () { return (2 * Math.PI * UI.RING_R).toFixed(1); },

        /** Colour theme: follows the prayer time (auto), fixed, or off (classic gold). Returns the sky phase to show. */
        theme: function (ph) {
            var mode = Store.get('theme_mode') || 'auto';
            var th = mode === 'auto' ? C.phaseTheme(ph) : C.THEME_SKY[mode] ? mode : '';
            var cls = th ? 'th-' + th : '';
            if (document.body.getAttribute('data-th') !== cls) {
                ['fajr', 'dhuhr', 'maghrib', 'night'].forEach(function (x) { document.body.classList.remove('th-' + x); });
                if (cls) document.body.classList.add(cls);
                document.body.setAttribute('data-th', cls);
            }
            return C.THEME_SKY[mode] || ph;
        },

        /** Fonts and transitions (body classes; the CSS does the rest). */
        look: function () {
            var b = document.body, fn = Store.get('font_names'), fd = Store.get('font_digits');
            (b.className.match(/\bf[nd]-[a-z]+/g) || []).forEach(function (c) { b.classList.remove(c); });
            b.classList.add('fn-' + (UI.FONTS_N[fn] ? fn : 'tajawal'));
            b.classList.add('fd-' + (UI.FONTS_D[fd] ? fd : 'tajawal'));
            b.classList[Store.get('anim_on') ? 'add' : 'remove']('anim');
        },
        FONTS_N: I18N.table({messiri: 'المسيري (أنيق)', reemkufi: 'ريم كوفي (كوفي)', cairo: 'القاهرة (حديث)', amiri: 'أميري (نسخ)', tajawal: 'تجوّل (الأصلي)'}, 'font'),
        FONTS_D: I18N.table({cairo: 'القاهرة', messiri: 'المسيري', reemkufi: 'ريم كوفي', tajawal: 'تجوّل (الأصلي)'}, 'font'),

        setSky: function (ph) {
            var B = UI.b;
            ph = UI.theme(ph);
            if (B.phase === ph) return;
            var first = !B.phase;
            B.phase = ph;
            document.body.setAttribute('data-sky', ph);
            var top = B.sky ? $('skyA') : $('skyB'), bot = B.sky ? $('skyB') : $('skyA');
            top.style.background = UI.SKY[ph];
            if (first) { top.style.transition = 'none'; }
            top.style.opacity = 1;
            bot.style.opacity = 0;
            if (first) setTimeout(function () { top.style.transition = ''; }, 50);
            B.sky = 1 - B.sky;
        },

        board: function (p) {
            if (!UI.b) UI.boardBuild();
            var B = UI.b, d = new Date(), now = d.getTime(), t = p && p.times;
            var m = d.getHours() * 60 + d.getMinutes();
            UI.setSky(C.skyPhase(t, p ? p.shuruq : -1, m));
            setNum($('bHM'), C.pad2(d.getHours()) + ':' + C.pad2(d.getMinutes()));
            setNum($('bS'), C.pad2(d.getSeconds()));
            var side = !!Store.get('b_side');
            if (B.side !== side + '' + (p ? p.shuruq + '/' + p.jumua : '')) {     // sunrise / Jumuah beside the clock, or in their old places
                B.side = side + '' + (p ? p.shuruq + '/' + p.jumua : '');
                B.dateSet = false;
                B.p = null;
                var chip = function (el, name, tm) {
                    el.innerHTML = side && tm >= 0 ? '<span class="sn">' + esc(name) + '</span><span class="st num">' + num(C.hm(tm)) + '</span>' : '';
                    show(el, side && tm >= 0);
                };
                chip($('bSr'), T('الشروق'), p ? p.shuruq : -1);
                chip($('bJm'), T('الجمعة'), p ? p.jumua : -1);
                document.body.classList[side ? 'add' : 'remove']('b-sideon');
            }
            if (B.day !== d.getDate() || !B.dateSet) {
                B.day = d.getDate();
                B.dateSet = true;
                $('bDate').textContent = gregText();
                $('bName').textContent = p && p.name ? p.name : 'Mawaqit Home';
                $('bSub').textContent = p && p.jumua >= 0 && !side ? T('الجمعة {0}', C.hm(p.jumua)) : '';
            }
            $('bHijri').textContent = hijriText(App.hijriAdj());
            var age = C.moonAge(now), mk = age.toFixed(1);
            if (mk !== B.moonKey) {
                B.moonKey = mk;
                var cv = $('bMoon');
                var draw = function () { UI.drawMoon(cv, age, 0); };
                UI.loadMoonImg(draw);
                draw();
            }
            if (!t) {
                $('bNN').textContent = '…';
                $('bNW').style.display = 'none';
                $('bNT').textContent = Store.get('url') ? T('بانتظار أوقات الصلاة') : T('اختر مسجدك أولاً');
                $('bNT')._n = null;
                return;
            }
            if (p !== B.p) {                                          // new data: names and times on the cards
                B.p = p;
                B.dateSet = false;
                var set = function (id, name, tm, iq) {
                    var c = $('b_' + id);
                    c.children[0].textContent = name;
                    c.children[1].textContent = tm >= 0 ? C.hm(tm) : '--:--';
                    c.children[2].textContent = iq >= 0 ? T('الإقامة {0}', C.hm(iq)) : '';
                };
                var fri = d.getDay() === 5;
                set('p0', T('الفجر'), t[0], p.iqama[0]);
                set('sh', T('الشروق'), p.shuruq, -1);
                set('p1', fri ? T('الجمعة') : T('الظهر'), fri && p.jumua >= 0 ? p.jumua : t[1], fri ? -1 : p.iqama[1]);
                set('p2', T('العصر'), t[2], p.iqama[2]);
                set('p3', T('المغرب'), t[3], p.iqama[3]);
                set('p4', T('العشاء'), t[4], p.iqama[4]);
                B.ram = null;
                UI.show($('b_sh'), p.shuruq >= 0 && !side);
            }
            var yesterdayDate = new Date(d.getTime());
            yesterdayDate.setDate(yesterdayDate.getDate() - 1);
            var tomorrowDate = new Date(d.getTime());
            tomorrowDate.setDate(tomorrowDate.getDate() + 1);
            var yesterdayPd = App.prayerForDate ? App.prayerForDate(yesterdayDate) : null;
            var tomorrowPd = App.prayerForDate ? App.prayerForDate(tomorrowDate) : null;
            var sp = C.prayerSpan(t, now, yesterdayPd && yesterdayPd.times, tomorrowPd && tomorrowPd.times);
            var ids = ['p0', 'p1', 'p2', 'p3', 'p4'];
            for (var i = 0; i < 5; i++) {
                var c = $('b_' + ids[i]);
                var past = t[i] <= m && !(sp && sp.idx === i);
                c.className = 'b-p' + (sp && sp.idx === i ? ' next' : past ? ' past' : '');
            }
            $('b_sh').className = 'b-p sh' + (p.shuruq >= 0 && p.shuruq <= m ? ' past' : '') + (p.shuruq < 0 || Store.get('b_side') ? ' hidden' : '');
            // Ramadan: Imsak on the Fajr card, Iftar on the Maghrib card
            var ram = App.ramadan() ? C.ramadanTimes(t, App.imsakMin(), now, tomorrowPd && tomorrowPd.times) : null;
            var rk = ram ? ram.imsak + '/' + ram.iftar : '';
            if (B.ram !== rk) {
                B.ram = rk;
                $('b_p0').children[3].textContent = ram ? T('الإمساك {0}', C.hm(ram.imsak)) : '';
                $('b_p3').children[3].textContent = ram ? T('الإفطار {0}', C.hm(ram.iftar)) : '';
                document.body.classList[ram ? 'add' : 'remove']('ramadan');
            }
            if (sp) {
                $('bNN').textContent = prayerName(sp.idx, sp.at) + '  ' + C.hm(t[sp.idx]);
                var rem = sp.at - now, s = Math.ceil(rem / 1000);
                $('bNW').style.display = '';
                setNum($('bNT'), C.pad2(Math.floor(s / 3600)) + ':' + C.pad2(Math.floor(s / 60) % 60) + ':' + C.pad2(s % 60));
                $('bFill').style.width = (sp.frac * 100).toFixed(2) + '%';
                var ring = !!Store.get('ring_on');
                $('bNext').className = 'b-next' + (rem < 10 * 60000 ? ' soon' : '') + (ring ? ' ring' : '');
                if (ring) {
                    $('bRingF').style.strokeDashoffset = (UI.ringLen() * sp.frac).toFixed(1);    // the arc shrinks towards the adhan
                    if (s >= 3600) { setNum($('bRN'), Math.floor(s / 3600) + ':' + C.pad2(Math.floor(s / 60) % 60)); $('bRU').textContent = T('ساعة'); }
                    else if (s >= 60) { setNum($('bRN'), String(Math.ceil(s / 60))); $('bRU').textContent = T('دقيقة'); }
                    else { setNum($('bRN'), String(s)); $('bRU').textContent = T('ثانية'); }
                }
            }
            // ticker: countdowns and occasions, one at a time
            if (now - B.tickAt > 8000) {
                B.tickAt = now;
                var rows = Store.get('cd_on') ? UI.cdRows(t) : [];
                var el = $('bTick');
                if (!rows.length) { el.className = 'b-ticker'; el.textContent = ''; return; }
                B.tick = (B.tick + 1) % (rows.length * 2);
                B.rowIdx = ram && rows.length > 1 ? (B.tick % 2 ? 1 + (B.tick >> 1) % (rows.length - 1) : 0) : B.tick % rows.length;
                el.className = 'b-ticker';
                setTimeout(function () {
                    var r = UI.cdRows(t)[B.rowIdx] || rows[0];
                    el.innerHTML = '<b>' + esc(r[0]) + '</b>  ' + numRuns(r[1].replace('\n', '  '));
                    el.className = 'b-ticker on';
                }, 450);
            } else if (B.rowIdx !== undefined && $('bTick').className === 'b-ticker on') {
                var rr = UI.cdRows(t)[B.rowIdx];
                if (rr) { var tx = '<b>' + esc(rr[0]) + '</b>  ' + numRuns(rr[1].replace('\n', '  ')); if ($('bTick')._h !== tx) { $('bTick')._h = tx; $('bTick').innerHTML = tx; } }
            }
        },

        /** After a change of language: every text is built again. */
        redraw: function () {
            UI.b = null;
            $('pre')._k = '';
            UI.clock();
        },

        bubbleTimer: 0,
        bubble: function (text, ms) {
            var el = $('bubble');
            el.textContent = text;
            show(el, true);
            clearTimeout(UI.bubbleTimer);
            if (ms !== 0) UI.bubbleTimer = setTimeout(function () { show(el, false); }, ms || 2500);
        },
        hideBubble: function () { show($('bubble'), false); },

        splash: function (pct) {
            $('splashFill').style.width = pct + '%';
            $('splashPct').textContent = pct + '%';
            if (pct >= 100) setTimeout(function () { $('splash').classList.add('gone'); }, 300);
        },

        /** Widget corner positions (settings). */
        POS: I18N.table([['w-tl', 'أعلى اليسار'], ['w-tr', 'أعلى اليمين'], ['w-ml', 'وسط اليسار'], ['w-mr', 'وسط اليمين'],
            ['w-bl', 'أسفل اليسار'], ['w-br', 'أسفل اليمين'], ['w-tc', 'أعلى الوسط'], ['w-bc', 'أسفل الوسط']]),
        placeAll: function () {
            var def = {clock: 'w-tl', weather: 'w-tr', cd: 'w-ml', moon: 'w-bl', pre: Store.get('bg_mode') !== 'live' ? 'w-mr' : 'w-br'};
            Object.keys(def).forEach(function (id) {
                var el = $(id), want = Store.get('pos_' + id) || def[id];
                UI.POS.forEach(function (p) { el.classList.remove(p[0]); });
                el.classList.add(want);
            });
            var own = Store.get('bg_mode') !== 'live';
            document.body.classList[own ? 'add' : 'remove']('own');
            var s = Math.max(60, Math.min(160, Store.get('ui_size'))) / 100;
            ['clock', 'weather', 'cd', 'moon', 'pre'].forEach(function (id) { $(id).style.zoom = s; });
            UI.devName();
            UI.look();
        }
    };

    root.UI = UI;
})(this);
