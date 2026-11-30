/* Mawaqit Home TV - on-screen widgets. Copyright (c) 2026 Moh-F. All rights reserved. */
(function (root) {
    'use strict';
    var C = MHCore, D = MHData;

    function $(id) { return document.getElementById(id); }

    function esc(s) {
        return String(s).replace(/[&<>"]/g, function (c) { return {'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;'}[c]; });
    }

    function show(el, on) { el.classList[on ? 'remove' : 'add']('hidden'); }

    /** Friday dhuhr is "الجمعة" */
    function prayerName(idx, at) {
        var d = at ? new Date(at) : new Date();
        if (idx === 1 && d.getDay() === 5) return 'الجمعة';
        return D.PRAYERS[idx] || '';
    }

    function hijriText(adj) {
        var h = C.gregToHijri(new Date(), adj);
        return h[2] + ' ' + D.HIJRI_MONTHS[Math.max(1, Math.min(12, h[1])) - 1] + ' ' + h[0] + ' هـ';
    }

    function gregText() {
        var d = new Date();
        return D.DAY_NAMES[d.getDay()] + '  ' + d.getDate() + ' ' + D.MONTHS[d.getMonth()] + ' ' + d.getFullYear();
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
        $: $, esc: esc, show: show, prayerName: prayerName, hijriText: hijriText,

        clock: function () {
            var el = $('clock');
            if (!Store.get('clock_on') || Store.get('bg_mode') !== 'live') { el.classList.add('off'); return; }   // the board has its own clock
            el.classList.remove('off');
            var d = new Date();
            el.innerHTML = '<div class="c-t">' + C.pad2(d.getHours()) + ':' + C.pad2(d.getMinutes())
                + '<small>:' + C.pad2(d.getSeconds()) + '</small></div><div class="c-d">' + esc(gregText()) + '</div>'
                + '<div class="c-h">' + esc(hijriText(App.hijriAdj())) + '</div>';
        },

        weather: function (w) {
            var el = $('weather');
            if (!Store.get('w_on') || !w) { el.classList.add('off'); return; }
            el.classList.remove('off');
            var days = '';
            for (var i = 0; i < Math.min(3, w.days.length); i++) {
                var dd = w.days[i];
                days += '<div class="w-day"><div>' + (i === 0 ? 'اليوم' : i === 1 ? 'غداً' : esc(D.DAY_NAMES[new Date(dd.date).getDay()]))
                    + '</div>' + wIcon(dd.code, true, true) + '<div class="mx"><span style="color:' + heat(dd.max) + '">' + dd.max
                    + '°</span> / ' + dd.min + '°</div>' + (dd.rain >= 0 ? '<div>☂ ' + dd.rain + '%</div>' : '') + '</div>';
            }
            var age = Math.round((Date.now() - w.at) / 60000);
            el.innerHTML = '<div class="w-city">' + esc(w.city || '') + '</div>'
                + '<div class="w-now">' + wIcon(w.code, w.isDay) + '<span class="tmp" style="color:' + heat(w.temp) + '">' + w.temp + '°</span></div>'
                + '<div class="w-sub">' + (w.feels !== null ? 'المحسوسة ' + w.feels + '°  ' : '') + 'رطوبة ' + w.hum + '%'
                + (w.wind !== null ? '  رياح ' + w.wind + ' كم/س' : '') + '</div>'
                + '<div class="w-days">' + days + '</div>'
                + (age >= 30 ? '<div class="w-age">آخر تحديث قبل ' + age + ' د</div>' : '');
        },

        /** Countdown card rows, like the Android cdRows(). */
        cdRows: function (times) {
            var r = [], adj = App.hijriAdj(), now = Date.now();
            var hm = C.gregToHijri(new Date(), adj)[1];
            if (Store.get('cd_ramadan') && hm !== 9) r.push(['باقي على رمضان', C.remaining(C.nextHijri(9, 1, adj), true)]);
            if (Store.get('cd_fitr')) r.push(['باقي على عيد الفطر', C.remaining(C.nextHijri(10, 1, adj), true)]);
            if (Store.get('cd_adha')) r.push(['باقي على عيد الأضحى', C.remaining(C.nextHijri(12, 10, adj), true)]);
            var showPray = !Store.get('cd_pray_ramadan') || hm === 9;
            if (times && showPray && Store.get('cd_fajr')) r.push(['باقي للفجر', C.remaining(C.nextPrayer(times, 0), false)]);
            if (times && showPray && Store.get('cd_maghrib')) r.push(['باقي للمغرب', C.remaining(C.nextPrayer(times, 3), false)]);
            if (Store.get('occ_rows')) {
                var win = Math.max(1, Store.get('occ_win')) * C.DAY;
                D.OCC.forEach(function (o) {
                    if (!Store.get('occ_' + o[0])) return;
                    var t = C.nextHijri(o[2], o[3], adj);
                    if (t - now > 0 && t - now <= win) r.push([o[1], C.remaining(t, true)]);
                });
                if (Store.get('occ_white')) {
                    var tw = C.nextWhiteDays(adj);
                    if (tw - now > 0 && tw - now <= 3 * C.DAY) r.push(['باقي على الأيام البيض', C.remaining(tw, true)]);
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
                return '<div class="r"><div class="l">' + esc(x[0]) + '</div><div class="v">' + esc(x[1]) + '</div></div>';
            }).join('');
        },

        // ---------------------------------------------------------------- moon (texture + terminator shadow)
        moonImg: null,
        moonDrawn: '',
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
            var draw = function () {
                var g = cv.getContext('2d'), W = cv.width, r = W * 0.38, cx = W / 2, cy = W / 2;
                g.clearRect(0, 0, W, W);
                var lit = C.moonLit(age), glow = Store.get('moon_glow') / 100;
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
                // shadow over the unlit part: the dark limb plus the terminator (a half ellipse)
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
            };
            if (!UI.moonImg) {
                UI.moonImg = new Image();
                UI.moonImg.onload = draw;
                UI.moonImg.src = 'img/moon_tex.jpg';
            }
            draw();
            var h = C.gregToHijri(new Date(), App.hijriAdj());
            $('moonTxt').textContent = C.moonPhaseName(age) + ' • ' + h[2] + ' ' + D.HIJRI_MONTHS[h[1] - 1];
        },

        /** "العصر بعد 04:59" badge in the last minutes before an adhan. */
        pre: function (times, busy) {
            var el = $('pre');
            var u = times && Store.get('pre_on') && !busy ? C.upcoming(times, Store.get('pre_mask')) : null;
            var rem = u ? u.at - Date.now() : 0;
            var lead = Store.get('adhan_pre_secs') * 1000;
            if (!u || rem <= lead || rem > Store.get('pre_min') * 60000) { show(el, false); return; }
            show(el, true);
            var tm = Store.get('pre_secs') ? C.mmss(rem) : Math.ceil(rem / 60000) + ' د';
            el.innerHTML = '<span class="n">' + esc(prayerName(u.idx, u.at)) + '</span><span class="a">بعد</span><span class="t">' + tm + '</span>';
        },

        /** Built-in prayer board (when the Mawaqit page cannot be shown). */
        board: function (p) {
            var el = $('board');
            var d = new Date();
            var t = p && p.times, html = '';
            html += '<div class="b-name">' + esc(p && p.name || 'Mawaqit Home') + '</div>';
            html += '<div class="b-clock">' + C.pad2(d.getHours()) + ':' + C.pad2(d.getMinutes()) + '<small>:' + C.pad2(d.getSeconds()) + '</small></div>';
            html += '<div class="b-date">' + esc(gregText()) + '  •  ' + esc(hijriText(App.hijriAdj())) + '</div>';
            if (t) {
                var u = C.upcoming(t, 31);
                html += '<div class="b-row">';
                for (var i = 0; i < 5; i++) {
                    var iq = p.iqama && p.iqama[i] >= 0 ? p.iqama[i] : -1;
                    html += '<div class="b-p' + (u && u.idx === i ? ' next' : '') + '"><div class="n">' + esc(prayerName(i)) + '</div><div class="t">'
                        + C.hm(t[i]) + '</div><div class="i">' + (iq >= 0 ? C.hm(iq) : '&nbsp;') + '</div></div>';
                }
                html += '</div>';
                var ex = [];
                if (p.shuruq >= 0) ex.push('الشروق ' + C.hm(p.shuruq));
                if (p.jumua >= 0) ex.push('الجمعة ' + C.hm(p.jumua));
                if (ex.length) html += '<div class="b-extra">' + esc(ex.join('   •   ')) + '</div>';
                if (u) html += '<div class="b-next">' + esc(prayerName(u.idx, u.at)) + ' بعد ' + C.remaining(u.at, false) + '</div>';
            } else html += '<div class="b-extra">بانتظار أوقات الصلاة…</div>';
            el.innerHTML = html;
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
        POS: [['w-tl', 'أعلى اليسار'], ['w-tr', 'أعلى اليمين'], ['w-ml', 'وسط اليسار'], ['w-mr', 'وسط اليمين'],
            ['w-bl', 'أسفل اليسار'], ['w-br', 'أسفل اليمين'], ['w-tc', 'أعلى الوسط'], ['w-bc', 'أسفل الوسط']],
        placeAll: function () {
            var def = {clock: 'w-tl', weather: 'w-tr', cd: 'w-ml', moon: 'w-bl', pre: 'w-br'};
            Object.keys(def).forEach(function (id) {
                var el = $(id), want = Store.get('pos_' + id) || def[id];
                UI.POS.forEach(function (p) { el.classList.remove(p[0]); });
                el.classList.add(want);
            });
            var s = Math.max(60, Math.min(160, Store.get('ui_size'))) / 100;
            ['clock', 'weather', 'cd', 'moon', 'pre'].forEach(function (id) { $(id).style.zoom = s; });
        }
    };

    root.UI = UI;
})(this);
