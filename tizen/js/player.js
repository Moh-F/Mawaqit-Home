/* Mawaqit Home TV - adhan, du'a, iqama, Quran and adhkar. Copyright (c) 2026 Moh-F. All rights reserved. */
(function (root) {
    'use strict';
    var C = MHCore, D = MHData, $ = function (id) { return document.getElementById(id); };
    var BISMILLAH = 'بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ';

    var aMain, aDua;
    var timers = [];
    function later(fn, ms) { var t = setTimeout(fn, ms); timers.push(t); return t; }
    function clearTimers() { timers.forEach(clearTimeout); timers = []; }

    function stopAudio(a) {
        try { a.onended = a.onerror = a.ontimeupdate = a.onplaying = null; a.pause(); a.removeAttribute('src'); a.load(); } catch (e) { /* ignore */ }
    }

    /** Library name / bundled file / full URL -> playable URL */
    function soundUrl(name) {
        if (!name) return '';
        if (/^https?:\/\//.test(name)) return name;
        if (D.BUNDLED[name]) return 'audio/' + name;
        var dir = D.DUA_CATALOG.some(function (c) { return c[0] === name; }) ? 'dua/' : 'adhan/';
        return D.REPO_RAW + dir + encodeURIComponent(name);
    }

    /** Built-in adhan / du'a inside the .wgt: used when the chosen sound would need the network and it is not there. */
    function offlineSound(name, idx, dua) {
        if (name && D.BUNDLED[name]) return 'audio/' + name;
        if (dua) return 'audio/Dua_Afasy.mp3';
        return idx === 0 ? 'audio/Umm_Al_Quwain_Fajr.mp3' : 'audio/Makkah.mp3';
    }

    function isOnline() { return typeof navigator === 'undefined' || navigator.onLine !== false; }

    function soundLabel(name) {
        if (!name) return 'بدون';
        var all = D.ADHAN_CATALOG.concat(D.DUA_CATALOG);
        for (var i = 0; i < all.length; i++) if (all[i][0] === name) return all[i][1];
        return name.split('/').pop();
    }

    function words(text) { return text.split(/\s+/).filter(function (w) { return w.length; }); }

    function paintWords(el, ws, cur) {
        var h = '';
        for (var i = 0; i < ws.length; i++) h += '<span class="w' + (i < cur ? ' done' : i === cur ? ' cur' : '') + '">' + UI.esc(ws[i]) + '</span> ';
        el.innerHTML = h;
    }

    var P = {
        mode: null,         // null | ann | adhan | dua | iqama | quran | azkar
        idx: -1, test: false, at: 0, ret: false,
        soundUrl: soundUrl, soundLabel: soundLabel, offlineSound: offlineSound,

        busy: function () { return P.mode !== null; },

        init: function () { aMain = $('aMain'); aDua = $('aDua'); },

        volume: function (idx) {
            var v = Store.get('adhan_vol') / 100;
            if (idx === 0) v *= Math.max(10, Math.min(100, Store.get('adhan_vol_fajr'))) / 100;
            return Math.max(0, Math.min(1, v));
        },

        /** Should this prayer get an adhan now? (marks it done) */
        claim: function (idx, at) {
            if (!Store.get('adhan_on') || !(Store.get('adhan_mask') & (1 << idx))) return false;
            var d = new Date(at);
            var key = d.getFullYear() + '-' + (d.getMonth() + 1) + '-' + d.getDate() + '-' + idx;
            if (Store.get('adhan_last') === key) return false;
            Store.set('adhan_last', key);
            return true;
        },

        /** Banner a few seconds before, then the adhan exactly on time. */
        announce: function (idx, at, test) {
            if (P.mode === 'ann' || P.mode === 'adhan' || P.mode === 'dua') return;
            if (P.mode) P.stop(false);
            P.mode = 'ann';
            P.idx = idx; P.test = !!test; P.at = at;
            App.wake(true);
            var el = $('ann');
            el.textContent = 'سيُرفع الآن أذان ' + UI.prayerName(idx, at);
            UI.show(el, true);
            Log.info('ADHAN', 'announce ' + idx + ' in ' + (at - Date.now()) + ' ms');
            later(function () { UI.show(el, false); P.mode = null; P.adhan(idx, test); }, Math.max(0, at - Date.now()));
        },

        adhan: function (idx, test) {
            if (P.mode === 'adhan' || P.mode === 'dua') return;
            if (P.mode) P.stop(false);
            clearTimers();
            P.mode = 'adhan';
            P.idx = idx; P.test = !!test; P.at = Date.now();
            P.ret = App.shouldReturn();
            App.wake(true);
            TV.volumeBoost(Store.get('tv_min_vol'));
            var pick = '';
            if (idx === 1 && new Date().getDay() === 5) pick = Store.get('adhan_fri_url');
            if (!pick && idx === 0) pick = Store.get('adhan_fajr_url');
            if (!pick && idx > 0) pick = Store.get('adhan_p' + idx);
            var name = pick || Store.get('adhan_url');
            var u = soundUrl(name), local = offlineSound(name, idx, false);
            // the adhan never waits for the network: offline -> the built-in sound right away
            if (u !== local && !isOnline()) { Log.info('ADHAN', 'offline -> built-in ' + local); u = local; }
            Log.info('ADHAN', 'start ' + (D.PRAYERS[idx] || 'test') + ' ' + u);
            UI.show($('ann'), true);
            $('ann').textContent = 'أذان ' + UI.prayerName(idx);
            if (idx === 3 && !test && App.ramadan()) $('ann').innerHTML += '<div class="ann-sub">حان وقت الإفطار • تقبّل الله صيامكم</div>';
            var started = false;
            var play = function (src, canFallBack) {
                stopAudio(aMain);
                aMain.volume = P.volume(idx);
                aMain.onplaying = function () { started = true; };
                aMain.onended = function () { P.afterAdhan(); };
                aMain.onerror = function () {
                    Log.info('ADHAN', 'audio error ' + src);
                    if (canFallBack && P.mode === 'adhan') { play(local, false); return; }
                    UI.bubble('تعذّر تشغيل صوت الأذان — اختر صوتاً آخر', 6000);
                    P.afterAdhan();
                };
                aMain.src = src;
                var pr = aMain.play();
                if (pr && pr.catch) pr.catch(function (e) { if (!e || e.name !== 'AbortError') Log.err('ADHAN', e); });   // Abort = we switched source
                // a sound from the internet that has not started after 6 s (no network yet) -> built-in adhan
                if (canFallBack) later(function () {
                    if (P.mode === 'adhan' && !started) { Log.info('ADHAN', 'no sound after 6 s -> built-in ' + local); play(local, false); }
                }, 6000);
            };
            play(u, u !== local);
            later(function () { if (P.mode === 'adhan') P.afterAdhan(); }, 10 * 60000);   // guard
        },

        afterAdhan: function () {
            if (P.mode !== 'adhan') return;
            stopAudio(aMain);
            UI.show($('ann'), false);
            P.mode = 'dua';
            var duaName = Store.get('adhan_dua_url');
            var text = Store.get('adhan_dua_show'), au = soundUrl(duaName);
            if (au && !isOnline()) au = offlineSound(duaName, P.idx, true);
            var minMs = Math.max(1, Store.get('adhan_dua_secs')) * 1000;
            var el = $('dua'), ws = words(D.DUA_TEXT.replace(/\n/g, ' \n '));
            var finish = function () { later(P.endAdhan, Math.max(0, Store.get('adhan_wait')) * 1000); };
            var showText = function (sync) {
                if (!text) return;
                el.innerHTML = '';
                if (!sync) el.textContent = D.DUA_TEXT;
                else paintWords(el, ws, -1);
                UI.show(el, true);
            };
            if (!au) {
                showText(false);
                later(finish, text ? minMs : 0);
                return;
            }
            stopAudio(aDua);
            aDua.volume = P.volume(P.idx);
            var duaOn = false;
            aDua.onplaying = function () { duaOn = true; showText(true); };
            aDua.ontimeupdate = function () {
                if (!text || !aDua.duration) return;
                var lead = Store.get('adhan_dua_lead') / 100;
                var f = Math.max(0, Math.min(1, (aDua.currentTime / aDua.duration - lead) / (1 - lead - 0.03)));
                paintWords(el, ws, f <= 0 ? -1 : C.wordAt(ws, f));
            };
            aDua.onended = function () { if (text) paintWords(el, ws, ws.length); finish(); };
            var gaveUp = false;
            var noDuaSound = function (why) {
                if (gaveUp || P.mode !== 'dua') return;
                gaveUp = true;
                Log.info('ADHAN', why);
                stopAudio(aDua);
                showText(false);
                later(finish, text ? minMs : 0);
            };
            aDua.onerror = function () { noDuaSound('dua audio error'); };
            aDua.src = au;
            var pr = aDua.play();
            if (pr && pr.catch) pr.catch(function (e) { Log.err('DUA', e); });
            later(function () { if (!duaOn) noDuaSound('dua sound did not start within 6 s -> text only'); }, 6000);
        },

        endAdhan: function () {
            if (P.mode !== 'dua' && P.mode !== 'adhan') return;
            stopAudio(aMain);
            stopAudio(aDua);
            UI.show($('dua'), false);
            UI.show($('ann'), false);
            P.mode = null;
            clearTimers();
            TV.volumeRestore();
            if (P.iqama()) return;
            P.finish(P.ret);
        },

        // ---------------------------------------------------------------- iqama
        iqAt: 0, iqEnd: 0, iqStarted: false, iqTimer: 0,
        iqama: function () {
            if (!Store.get('iq_on') || P.test || P.idx < 0 || P.idx > 4) return false;
            var fri = P.idx === 1 && new Date().getDay() === 5;
            if (fri && Store.get('iq_skip_fri')) return false;
            var now = Date.now(), at = 0;
            var pd = App.prayerData();
            if (Store.get('iq_src') === 'mosque' && pd && pd.iqama && pd.iqama[P.idx] >= 0) at = C.atMinute(pd.iqama[P.idx]);
            if (!at || at < now - 60000) {
                var min = Store.get('iq_' + P.idx);
                if (!(min > 0)) return false;
                at = P.at + min * 60000;
            }
            P.iqAt = Math.max(now + 5000, at);
            P.iqEnd = P.iqAt + Math.max(1, Store.get('iq_pray')) * 60000;
            P.iqStarted = false;
            P.mode = 'iqama';
            UI.show($('iq'), true);
            Log.info('IQAMA', 'countdown to ' + new Date(P.iqAt).toTimeString().slice(0, 5));
            P.iqTick();
            return true;
        },

        iqTick: function () {
            if (P.mode !== 'iqama') return;
            var now = Date.now(), nm = D.PRAYERS[P.idx];
            var t = $('iqTime');
            if (now < P.iqAt) {
                $('iqTitle').textContent = 'الإقامة لصلاة ' + nm + ' بعد';
                t.className = '';
                UI.setNum(t, C.mmss(P.iqAt - now));
                $('iqSub').textContent = 'رجوع: إلغاء العدّاد';
            } else if (now < P.iqEnd) {
                if (!P.iqStarted) { P.iqStarted = true; Log.info('IQAMA', 'prayer'); App.chime(); }
                $('iqTitle').textContent = 'أُقيمت الصلاة';
                t.className = 'txt';
                t.textContent = 'صلاة ' + nm;
                t._n = null;
                $('iqSub').textContent = 'استووا واعتدلوا  •  تعود الشاشة بعد ' + C.mmss(P.iqEnd - now);
            } else { P.endIqama(true); return; }
            P.iqTimer = setTimeout(P.iqTick, 500);
        },

        endIqama: function (natural) {
            if (P.mode !== 'iqama') return;
            clearTimeout(P.iqTimer);
            UI.show($('iq'), false);
            P.mode = null;
            Log.info('IQAMA', natural ? 'finished' : 'cancelled');
            if (natural && Store.get('iq_azk')) {
                var r = P.ret;
                P.azkar({z: 'after', zt: 'الأذكار بعد السلام من الصلاة'}, true);
                P.ret = r;
                return;
            }
            P.finish(P.ret);
        },

        // ---------------------------------------------------------------- Quran / adhkar shared view
        q: null,

        openView: function (t, meta) {
            App.wake(true);
            $('plTitle').textContent = t;
            $('plMeta').textContent = meta || '';
            $('plText').innerHTML = '';
            $('plInfo').textContent = 'جاري التحميل…';
            $('plFill').style.width = '0%';
            $('plKnob').style.right = '0%';
            ['plT0', 'plT1', 'plKT'].forEach(function (id) { $(id).textContent = ''; $(id)._n = null; });
            $('plText').style.fontSize = Math.round(70 * Store.get('q_size') / 100) + 'px';
            UI.show($('player'), true);
        },

        fitText: function () {
            var el = $('plText'), fs = Math.round(70 * Store.get('q_size') / 100);
            el.style.fontSize = fs + 'px';
            var guard = 0;
            while (el.scrollHeight > el.clientHeight + 4 && fs > 26 && guard++ < 30) { fs -= 4; el.style.fontSize = fs + 'px'; }
        },

        /** item: {s, a, b, r} surah, from, to (0 = whole), reciter key */
        quran: function (item, test) {
            if (P.mode === 'adhan' || P.mode === 'dua' || P.mode === 'ann' || P.mode === 'iqama') return;
            if (P.mode) P.stop(false);
            var s = Math.max(1, Math.min(114, item.s || 1));
            var rec = D.reciter(item.r || Store.get('q_reciter'));
            P.mode = 'quran';
            P.ret = !test && Store.get('quran_after') === 1 && App.shouldReturn();
            var q = P.q = {kind: 'quran', s: s, rec: rec, items: [], i: 0, base: 0, paused: false, test: test};
            q.bases = [rec].concat(D.RECITER_ALT[rec] || []).map(function (k) { return 'https://everyayah.com/data/' + k + '/'; });
            var rname = (D.RECITERS.filter(function (r) { return r[0] === rec; })[0] || [0, 'قارئ مخصص'])[1];
            q.rname = rname;
            P.openView('سورة ' + D.SURAHS[s - 1], rname);
            Log.info('QURAN', 'surah ' + s + ' ' + rec);
            App.quranText(s, function (ayahs) {
                if (P.q !== q) return;
                if (!ayahs) { $('plInfo').textContent = 'تعذّر تحميل نص السورة — تحقق من الإنترنت'; later(function () { if (P.q === q) P.stop(true); }, 6000); return; }
                var from = Math.max(1, item.a || 1), to = item.b ? Math.min(item.b, ayahs.length) : ayahs.length;
                if (from === 1 && s !== 1 && s !== 9) q.items.push({n: 0, text: BISMILLAH, file: '001001.mp3'});
                for (var n = from; n <= to; n++) {
                    var txt = ayahs[n - 1];
                    if (n === 1 && s !== 1 && /^بِسْمِ/.test(txt)) txt = txt.split(/\s+/).slice(4).join(' ');
                    q.items.push({n: n, text: txt, file: ('00' + s).slice(-3) + ('00' + n).slice(-3) + '.mp3'});
                }
                q.total = to - from + 1;
                P.qPlay();
            });
        },

        azkar: function (o, test) {
            if (P.mode === 'adhan' || P.mode === 'dua' || P.mode === 'ann') return;
            if (P.mode && P.mode !== 'iqama') P.stop(false);
            App.azkarSet(o.z || 'ms', function (set) {
                if (!set) { UI.bubble('تعذّر تحميل نصوص الأذكار'); return; }
                P.mode = 'azkar';
                P.ret = !test && Store.get('quran_after') === 1 && App.shouldReturn();
                var q = P.q = {kind: 'azkar', items: [], i: 0, paused: false, test: test};
                set.items.forEach(function (it) {
                    q.items.push({
                        text: String(it.t).replace(/\(\(|\)\)/g, '').replace(/\s+/g, ' ').trim(),
                        file: it.f ? D.REPO_RAW + 'azkar/' + it.f : '',
                        c: it.c || 1
                    });
                });
                q.total = q.items.length;
                P.openView(o.zt || set.title, '');
                Log.info('AZKAR', 'start ' + (o.zt || set.title));
                P.qPlay();
            });
        },

        qPlay: function () {
            var q = P.q;
            if (!q) return;
            if (q.i >= q.items.length) {
                $('plInfo').textContent = q.kind === 'azkar' ? 'تقبّل الله' : 'صدق الله العظيم';
                $('plFill').style.width = '100%';
                $('plKnob').style.right = '100%';
                if (q.lens && q.lens.length) UI.setNum($('plKT'), ($('plT1')._n || '').replace('≈ ', ''));
                later(function () { if (P.q === q) P.stop(true); }, 3000);
                return;
            }
            var it = q.items[q.i];
            q.words = words(it.text);
            q.rep = 1;
            q.reps = q.kind === 'azkar' ? Math.max(1, Math.min(it.c, Math.max(1, Store.get('azk_rep')))) : 1;
            paintWords($('plText'), q.words, -1);
            P.fitText();
            $('plMeta').textContent = q.kind === 'quran' ? (it.n ? 'الآية ' + C.arDigits(it.n) : 'البسملة') + '  •  ' + q.rname : '';
            P.qAudio(it.file ? (q.kind === 'quran' ? q.bases[q.base] + it.file : it.file) : '');
        },

        qAudio: function (u) {
            var q = P.q;
            stopAudio(aMain);
            if (!u) { later(P.qNext, 5000); return; }
            aMain.volume = Math.min(1, Store.get('adhan_vol') / 100);
            aMain.ontimeupdate = P.qProgress;
            aMain.onended = function () {
                if (P.q !== q) return;
                if (q.rep < q.reps) { q.rep++; aMain.currentTime = 0; aMain.play(); return; }
                later(P.qNext, q.kind === 'azkar' ? Math.max(0, Store.get('azk_gap')) * 1000 + 300 : 150);
            };
            aMain.onerror = function () {
                if (P.q !== q) return;
                if (q.kind === 'quran' && q.base < q.bases.length - 1) {
                    q.base++;
                    Log.info('QURAN', 'trying another folder ' + q.bases[q.base]);
                    P.qAudio(q.bases[q.base] + q.items[q.i].file);
                    return;
                }
                Log.info(q.kind.toUpperCase(), 'audio error ' + u);
                later(P.qNext, 4000);                         // the text stays a moment, then the next one
            };
            // Tizen's player sometimes neither plays nor reports an error for a missing file: treat 12 s of silence as an error
            var started = false, err = aMain.onerror;
            aMain.onplaying = function () { started = true; };
            later(function () {
                if (P.q === q && !started && !q.paused && aMain.onerror === err) { Log.info('QURAN', 'no sound after 12 s'); err(); }
            }, 12000);
            aMain.src = u;
            if (!q.paused) { var pr = aMain.play(); if (pr && pr.catch) pr.catch(function (e) { Log.err('PLAY', e); }); }
        },

        qNext: function () { if (!P.q) return; P.q.i++; P.qPlay(); },
        qPrev: function () { if (!P.q) return; P.q.i = Math.max(0, P.q.i - 1); P.qPlay(); },

        qProgress: function () {
            var q = P.q;
            if (!q) return;
            var dur = aMain.duration || 0, pos = aMain.currentTime || 0, f = dur ? Math.min(1, pos / dur) : 0;
            var n = q.items.length;
            var frac = (q.i + (q.rep - 1 + f) / q.reps) / Math.max(1, n);
            $('plFill').style.width = (frac * 100).toFixed(1) + '%';
            P.qTimes(q, frac, dur, pos);
            var info;
            if (q.kind === 'azkar') {
                var c = q.items[q.i].c;
                info = 'الذكر ' + (q.i + 1) + ' من ' + n + (c > 1 ? '     التكرار ' + q.rep + ' من ' + q.reps + (c > q.reps ? '  (يُقال ' + c + ' مرة)' : '') : '');
            } else {
                var it = q.items[q.i];
                info = (it.n ? 'الآية ' + it.n : 'البسملة') + ' من ' + q.total;
            }
            $('plInfo').textContent = info + (q.paused ? '     ⏸ متوقف' : '');
            var cur = f <= 0.02 ? -1 : C.wordAt(q.words, Math.min(1, f / 0.97));
            if (cur !== q.wordShown) { q.wordShown = cur; paintWords($('plText'), q.words, cur); }
        },

        /**
         * Times on the bar: 00:00 at its start, the (estimated) length of the whole reading at its end, and the time
         * reached under the moving marker. Each ayah / dhikr is its own file, so the total is estimated from the
         * lengths already known and becomes exact once all are known (≈ until then).
         */
        qTimes: function (q, frac, dur, pos) {
            if (!q.lens) q.lens = [];
            var it = q.items[q.i];
            if (dur && isFinite(dur)) q.lens[q.i] = dur * q.reps;
            else if (it && !it.file) q.lens[q.i] = 5;
            var known = 0, nk = 0, before = 0, beforeUnknown = 0;
            for (var i = 0; i < q.items.length; i++) {
                var l = q.lens[i];
                if (l) { known += l; nk++; }
                if (i < q.i) { if (l) before += l; else beforeUnknown++; }
            }
            var avg = nk ? known / nk : 0;
            var total = known + avg * (q.items.length - nk);
            var at = before + avg * beforeUnknown + (dur ? (q.rep - 1) * dur + pos : 0);
            UI.setNum($('plT0'), '00:00');
            UI.setNum($('plT1'), avg ? (nk < q.items.length ? '≈ ' : '') + C.mmss(total * 1000) : '--:--');
            UI.setNum($('plKT'), C.mmss(at * 1000));
            $('plKnob').style.right = Math.max(0, Math.min(100, frac * 100)).toFixed(2) + '%';
        },

        togglePause: function () {
            var q = P.q;
            if (!q) return;
            q.paused = !q.paused;
            if (q.paused) aMain.pause(); else aMain.play();
            P.qProgress();
        },

        // ---------------------------------------------------------------- end / stop
        finish: function (ret) {
            App.afterEvent(ret);
        },

        /** Stop whatever runs. userBack = the viewer pressed Back. */
        stop: function (natural) {
            var m = P.mode;
            clearTimers();
            clearTimeout(P.iqTimer);
            stopAudio(aMain);
            stopAudio(aDua);
            ['ann', 'dua', 'iq', 'player'].forEach(function (id) { UI.show($(id), false); });
            P.mode = null;
            P.q = null;
            TV.volumeRestore();
            if (m) Log.info('PLAYER', 'stop ' + m + (natural ? ' (done)' : ''));
            if (m && natural) P.finish(P.ret);
        },

        key: function (code) {
            var K = Menu.K;
            if (!P.mode) return false;
            if (P.mode === 'quran' || P.mode === 'azkar') {
                if (code === K.OK || code === 10252 || code === 415 || code === 19) { P.togglePause(); return true; }
                if (code === K.LEFT) { P.qNext(); return true; }                 // RTL: left = forward
                if (code === K.RIGHT) { P.qPrev(); return true; }
                if (code === K.BACK || code === 413 || code === K.ESC) { P.stop(false); App.afterEvent(false); return true; }
                return true;
            }
            if (P.mode === 'iqama' && (code === K.BACK || code === K.ESC)) { P.endIqama(false); App.afterEvent(false); return true; }
            if (code === K.BACK || code === 413 || code === K.ESC) {                // stop the adhan
                P.stop(false);
                App.afterEvent(false);
                return true;
            }
            return true;
        }
    };

    root.Player = P;
})(this);
