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

    /**
     * Sound cache: a file is downloaded whole (XHR) and played from memory (blob: URL). Playing from memory starts at
     * once and never stalls mid-file, so the adhan starts on the second and the ayahs follow each other without the
     * network pause between files. Entries marked keep (adhan / du'a) stay; the rest (ayahs, adhkar) are trimmed.
     */
    var Snd = {
        e: {}, order: [], MAX: 14,
        // OFF: the TV's media player (Tizen 3.0, UE50MU6170) does not play blob: URLs - it stays silent with no
        // error (1.7.0: Quran stuck on "loading"). Addresses are played directly; the next file is preloaded
        // in the other <audio> element instead. Kept switchable for players that can.
        MEM: false,
        local: function (u) { return !u || !/^https?:\/\//.test(u); },
        /** cb(blobUrl or null). Local files (audio/…) come back as they are. */
        get: function (u, cb, keep) {
            if (Snd.local(u) || !Snd.MEM) { if (cb) cb(u || null); return; }
            var e = Snd.e[u];
            if (e) {
                if (keep) e.keep = true;
                if (e.st === 'ok') { if (cb) cb(e.obj); } else if (cb) e.cbs.push(cb);
                return;
            }
            e = Snd.e[u] = {st: 'loading', cbs: cb ? [cb] : [], keep: !!keep, obj: null};
            Snd.order.push(u);
            Snd.trim();
            var done = function (ok, blob) {
                if (ok) { e.st = 'ok'; e.obj = URL.createObjectURL(blob); }
                else delete Snd.e[u];                       // failed: a later call tries again
                var cbs = e.cbs; e.cbs = [];
                cbs.forEach(function (f) { try { f(e.obj); } catch (er) { Log.err('SND', er); } });
            };
            try {
                var x = new XMLHttpRequest();
                x.open('GET', u, true);
                x.responseType = 'arraybuffer';
                x.timeout = 90000;
                x.onload = function () {
                    var b = x.response;
                    // the type is set here: raw.githubusercontent.com serves mp3 as application/octet-stream
                    if (x.status >= 200 && x.status < 300 && b && b.byteLength > 2000) done(true, new Blob([b], {type: 'audio/mpeg'}));
                    else { Log.info('SND', 'download ' + x.status + ' ' + u.split('/').slice(-2).join('/')); done(false); }
                };
                x.onerror = x.ontimeout = function () { Log.info('SND', 'download failed ' + u.split('/').slice(-2).join('/')); done(false); };
                x.send();
            } catch (er) { Log.err('SND', er); done(false); }
        },
        /** The blob: URL if the file is already in memory, else ''. */
        ready: function (u) { if (!Snd.MEM) return ''; var e = Snd.e[u]; return e && e.st === 'ok' ? e.obj : ''; },
        trim: function () {
            var loose = Snd.order.filter(function (u) { return Snd.e[u] && !Snd.e[u].keep; });
            while (loose.length > Snd.MAX) {
                var u = loose.shift(), e = Snd.e[u];
                if (e.st === 'loading') continue;
                if (e.obj && ((aMain && aMain.src === e.obj) || (aDua && aDua.src === e.obj))) continue;   // playing
                if (e.obj) { try { URL.revokeObjectURL(e.obj); } catch (er) { /* ignore */ } }
                delete Snd.e[u];
                Snd.order.splice(Snd.order.indexOf(u), 1);
            }
        }
    };

    /**
     * Web Audio for the Quran: each ayah is downloaded, decoded, and scheduled on the audio clock to start exactly
     * where the previous one ends, so the recitation runs on with no gap. The TV plays only one <audio> at a time and
     * each new file there costs ~0.4 s; Web Audio has neither limit (checked on the UE50MU6170).
     */
    var WA = {
        ctx: null, gain: null,
        ok: function () {
            if (WA.ctx) return true;
            try {
                var AC = root.AudioContext || root.webkitAudioContext;
                if (!AC) return false;
                WA.ctx = new AC();
                WA.gain = WA.ctx.createGain();
                WA.gain.connect(WA.ctx.destination);
                return true;
            } catch (e) { Log.err('WA', e); WA.ctx = null; return false; }
        },
        /** cb(AudioBuffer or null) */
        load: function (u, cb) {
            var once = function (b) { if (cb) { var f = cb; cb = null; f(b); } };
            try {
                var x = new XMLHttpRequest();
                x.open('GET', u, true);
                x.responseType = 'arraybuffer';
                x.timeout = 30000;
                x.onload = function () {
                    if (x.status < 200 || x.status >= 300 || !x.response || x.response.byteLength < 1000) { once(null); return; }
                    try {
                        WA.ctx.decodeAudioData(x.response, function (b) { once(b); }, function () { Log.info('WA', 'cannot decode ' + u.split('/').slice(-2).join('/')); once(null); });
                    } catch (e) { Log.err('WA', e); once(null); }
                };
                x.onerror = x.ontimeout = function () { once(null); };
                x.send();
            } catch (e) { Log.err('WA', e); once(null); }
        }
    };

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
        soundUrl: soundUrl, soundLabel: soundLabel, offlineSound: offlineSound, Snd: Snd,

        busy: function () { return P.mode !== null; },
        /** Only getting the adhan ready (its banner not shown yet): the screen stays as it is. */
        quietPrep: function () { return P.mode === 'ann' && !P.annShown; },
        annShown: false,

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

        /** The sound name for this prayer: Friday, Fajr, per-prayer, else the main adhan. */
        adhanName: function (idx, at) {
            var pick = '';
            if (idx === 1 && new Date(at || Date.now()).getDay() === 5) pick = Store.get('adhan_fri_url');
            if (!pick && idx === 0) pick = Store.get('adhan_fajr_url');
            if (!pick && idx > 0) pick = Store.get('adhan_p' + idx);
            return pick || Store.get('adhan_url');
        },

        /** Download the adhan (and du'a) of a prayer into memory ahead of time, so it starts on the second. */
        prefetch: function (idx, at) {
            if (!isOnline()) return;
            Snd.get(soundUrl(P.adhanName(idx, at)), null, true);
            Snd.get(soundUrl(Store.get('adhan_dua_url')), null, true);
        },

        DUAL: false,        // preload the next ayah in the second <audio> (only where the player allows two at once)
        prep: null,         // {idx, src}: the adhan file already loaded into aMain, waiting for its second

        /**
         * Called some seconds before the adhan: loads the sound into the player now, shows the "about to be called"
         * banner adhan_pre_secs before, and starts the adhan exactly at its time.
         */
        announce: function (idx, at, test) {
            if (P.mode === 'ann' || P.mode === 'adhan' || P.mode === 'dua') return;
            if (P.mode) P.stop(false);
            P.mode = 'ann';
            P.idx = idx; P.test = !!test; P.at = at;
            var lead = Math.max(0, Math.min(10, Store.get('adhan_pre_secs'))) * 1000;
            var el = $('ann');
            P.annShown = false;
            var banner = function () {
                if (P.mode !== 'ann') return;
                P.annShown = true;
                App.wake(true);
                el.textContent = 'سيُرفع الآن أذان ' + UI.prayerName(idx, at);
                UI.show(el, true);
            };
            Log.info('ADHAN', 'prepare ' + idx + ' in ' + (at - Date.now()) + ' ms');
            var name = P.adhanName(idx, at), u = soundUrl(name), local = offlineSound(name, idx, false);
            var load = function (src) {
                if (P.mode !== 'ann' || !src) return;
                stopAudio(aMain);
                aMain.preload = 'auto';
                aMain.src = src;
                try { aMain.load(); } catch (e) { /* ignore */ }
                P.prep = {idx: idx, src: src};
            };
            if (Snd.local(u) || !isOnline()) load(Snd.local(u) ? u : local);
            else Snd.get(u, function (b) { load(b || (isOnline() ? '' : local)); }, true);
            if (lead > 0) later(banner, Math.max(0, at - lead - Date.now()));
            later(function () { UI.show(el, false); P.mode = null; P.adhan(idx, test, at); }, Math.max(0, at - Date.now()));
        },

        /** Test adhan: like a real one (downloaded first, banner, then the sound on its second). */
        testAdhan: function (idx) {
            if (P.mode === 'ann' || P.mode === 'adhan' || P.mode === 'dua') return;
            var u = soundUrl(P.adhanName(idx, Date.now())), went = false;
            var go = function () {
                if (went) return;
                went = true;
                if (UI.hideBubble) UI.hideBubble();
                var lead = Math.max(0, Math.min(10, Store.get('adhan_pre_secs'))) * 1000;
                P.announce(idx, Date.now() + Math.max(1500, lead + 500), true);
            };
            if (Snd.local(u) || Snd.ready(u) || !isOnline()) { go(); return; }
            UI.bubble('جاري تجهيز صوت الأذان…', 0);
            Snd.get(u, go, true);
            setTimeout(go, 15000);                       // very slow network: go on, the adhan falls back to the built-in sound
        },

        adhan: function (idx, test, at) {
            if (P.mode === 'adhan' || P.mode === 'dua') return;
            var prep = P.prep && P.prep.idx === idx && P.mode !== 'quran' && P.mode !== 'azkar' ? P.prep : null;
            P.prep = null;
            if (P.mode) P.stop(false, !!prep);
            clearTimers();
            P.mode = 'adhan';
            P.idx = idx; P.test = !!test; P.at = at || Date.now();
            P.ret = App.shouldReturn();
            var name = P.adhanName(idx, P.at);
            var u = soundUrl(name), local = offlineSound(name, idx, false);
            if (!Snd.local(u) && Snd.ready(u)) u = Snd.ready(u);              // already downloaded: plays at once
            // the adhan never waits for the network: offline -> the built-in sound right away
            else if (u !== local && !isOnline()) { Log.info('ADHAN', 'offline -> built-in ' + local); u = local; }
            Log.info('ADHAN', 'start ' + (D.PRAYERS[idx] || 'test') + ' ' + (u.indexOf('blob:') === 0 ? name + ' (memory)' : u)
                + (prep ? ' (prepared)' : '') + ' late ' + (Date.now() - P.at) + ' ms');
            var started = false;
            var play = function (src, canFallBack, ready) {
                if (!ready) stopAudio(aMain);
                aMain.volume = P.volume(idx);
                aMain.onplaying = function () { started = true; Log.info('ADHAN', 'sound after ' + (Date.now() - P.at) + ' ms'); };
                aMain.onended = function () { P.afterAdhan(); };
                aMain.onerror = function () {
                    Log.info('ADHAN', 'audio error ' + src);
                    if (canFallBack && P.mode === 'adhan') { play(local, false); return; }
                    UI.bubble('تعذّر تشغيل صوت الأذان — اختر صوتاً آخر', 6000);
                    P.afterAdhan();
                };
                if (!ready) aMain.src = src;
                var pr = aMain.play();
                if (pr && pr.catch) pr.catch(function (e) { if (!e || e.name !== 'AbortError') Log.err('ADHAN', e); });   // Abort = we switched source
                // a sound from the internet that has not started after 6 s (no network yet) -> built-in adhan
                if (canFallBack) later(function () {
                    if (P.mode === 'adhan' && !started) { Log.info('ADHAN', 'no sound after 6 s -> built-in ' + local); play(local, false); }
                }, 6000);
            };
            // sound first, then the screen: nothing heavy may run between the second of the adhan and play()
            if (prep && aMain.src === prep.src) play(prep.src, prep.src !== local, true);
            else play(u, u !== local);
            later(function () { if (P.mode === 'adhan') P.afterAdhan(); }, 10 * 60000);   // guard
            App.wake(true);
            TV.volumeBoost(Store.get('tv_min_vol'));
            UI.show($('ann'), true);
            $('ann').textContent = 'أذان ' + UI.prayerName(idx);
            if (idx === 3 && !test && App.ramadan()) $('ann').innerHTML += '<div class="ann-sub">حان وقت الإفطار • تقبّل الله صيامكم</div>';
        },

        afterAdhan: function () {
            if (P.mode !== 'adhan') return;
            stopAudio(aMain);
            UI.show($('ann'), false);
            P.mode = 'dua';
            var duaName = Store.get('adhan_dua_url');
            var text = Store.get('adhan_dua_show'), au = soundUrl(duaName);
            if (au && Snd.ready(au)) au = Snd.ready(au);
            else if (au && !isOnline()) au = offlineSound(duaName, P.idx, true);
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
            var q = P.q = {kind: 'quran', s: s, rec: rec, items: [], i: 0, base: 0, paused: false, test: test,
                wa: !!Store.get('q_wa') && WA.ok()};
            // last resort: if this reciter's files do not load, the reading goes on with Alafasy instead of stopping
            var keys = [rec].concat(D.RECITER_ALT[rec] || []);
            if (keys.indexOf('Alafasy_128kbps') < 0) keys.push('Alafasy_128kbps');
            q.bases = keys.map(function (k) { return 'https://everyayah.com/data/' + k + '/'; });
            var rname = (D.RECITERS.filter(function (r) { return r[0] === rec; })[0] || [0, 'قارئ مخصص'])[1];
            q.rname = q.rname0 = rname;
            q.rec = rec;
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
            q.seq = (q.seq || 0) + 1;
            var my = q.seq;
            if (q.wa && it.file) { if (!q.sched || !q.sched[q.i]) P.waGo(q); return; }      // started by the audio clock
            if (!it.file) { later(function () { if (P.q === q && q.seq === my) P.qNext(); }, 5000); return; }
            var nx = q.next;
            q.next = null;
            if (nx && nx.i === q.i && nx.el.src === nx.src) { P.qGo(nx.el, nx.src, true); return; }   // already waiting in the other player
            P.qFetch(q, q.i, function (src) { if (P.q === q && q.seq === my) P.qGo(null, src, false); });
        },

        // ---------------------------------------------------------------- Quran through Web Audio
        /** Decoded ayah i (downloads it once; tries the other folders like the <audio> path). */
        waLoad: function (q, i, cb) {
            if (!q.items[i] || !q.items[i].file) { cb(null); return; }
            if (q.bufs[i]) { cb(q.bufs[i]); return; }
            if (q.wait[i]) { q.wait[i].push(cb); return; }
            q.wait[i] = [cb];
            var list = P.qUrls(q, i), k = 0;
            var done = function (b) {
                if (b) q.bufs[i] = b;
                var w = q.wait[i] || [];
                delete q.wait[i];
                w.forEach(function (f) { f(b); });
            };
            var next = function () {
                if (P.q !== q) return;
                if (k >= list.length) { done(null); return; }
                var u = list[k++];
                WA.load(u, function (b) {
                    if (P.q !== q) return;
                    if (!b) { next(); return; }
                    if (k > 1) {
                        var bi = q.bases.indexOf(u.slice(0, u.length - q.items[i].file.length));
                        if (bi > q.base) { q.base = bi; P.qBase(q); }
                    }
                    done(b);
                });
            };
            next();
        },

        /** Schedule ayah i on the audio clock at `when` (0 = now), cutting q_join ms of its end. */
        waStart: function (q, i, when) {
            q.req[i] = 1;
            var g = q.gen;
            P.waLoad(q, i, function (b) {
                if (P.q !== q || !q.wa || q.gen !== g) return;
                var ctx = WA.ctx, t = Math.max(ctx.currentTime + 0.03, when || 0);
                if (!b) {
                    if (!q.waOn) { P.waFallback(q, 'first ayah did not load'); return; }
                    Log.info('QURAN', 'no sound for ayah ' + (q.items[i].n || 0) + ', skipped');
                    q.sched[i] = {t: t, d: 0.5, full: 0.5};
                    if (i + 1 < q.items.length) P.waStart(q, i + 1, t + 0.5); else q.endAt = t + 0.5;
                    return;
                }
                var cut = i + 1 < q.items.length ? Math.max(0, Math.min(800, Store.get('q_join'))) / 1000 : 0;
                var d = Math.max(0.2, b.duration - cut);
                var src = ctx.createBufferSource();
                src.buffer = b;
                src.connect(WA.gain);
                src.start(t);
                try { src.stop(t + d + 0.015); } catch (e) { /* older engines */ }
                q.srcs.push(src);
                q.sched[i] = {t: t, d: d, full: b.duration};
                if (!q.waOn) { q.waOn = true; Log.info('QURAN', 'web audio: gapless'); }
                if (i + 1 >= q.items.length) q.endAt = t + d;
            });
        },

        /** Start (or restart after Next / Back) the reading at q.i through Web Audio. */
        waGo: function (q) {
            P.waStopSrc(q);
            q.sched = {}; q.req = {}; q.bufs = q.bufs || {}; q.wait = q.wait || {}; q.endAt = 0;
            q.gen = (q.gen || 0) + 1;
            WA.gain.gain.value = Math.min(1, Store.get('adhan_vol') / 100);
            if (WA.ctx.resume && WA.ctx.state === 'suspended' && !q.paused) WA.ctx.resume();
            // The first ayah waits (up to 6 s) for the next one, so a short Bismillah is not followed by a pause
            var g = q.gen, first = q.i, go = false;
            var begin = function () { if (go || P.q !== q || q.gen !== g) return; go = true; P.waStart(q, first, 0); };
            P.waLoad(q, first, function (b) {
                if (!b || first + 1 >= q.items.length) begin();
                else P.waLoad(q, first + 1, begin);
            });
            later(begin, 6000);
            if (!q.waTimer) q.waTimer = setInterval(function () { P.waTick(q); }, 200);
            var cur = q.i;
            later(function () { if (P.q === q && q.wa && !q.waOn && q.i === cur) P.waFallback(q, 'no sound after 20 s'); }, 20000);
        },

        /** Clock tick: which ayah is sounding, its words and the bar; asks for the next ayah in time. */
        waTick: function (q) {
            if (P.q !== q || !q.wa) { clearInterval(q.waTimer); return; }
            var now = WA.ctx.currentTime, c = q.i;
            while (q.sched[c + 1] && now >= q.sched[c + 1].t) c++;
            if (c !== q.i) { q.i = c; P.qPlay(); }
            var sc = q.sched[q.i];
            if (!sc) return;
            if (q.i + 1 < q.items.length && !q.req[q.i + 1]) P.waStart(q, q.i + 1, sc.t + sc.d);   // next one, on the second
            if (q.i + 2 < q.items.length && now > sc.t) P.waLoad(q, q.i + 2, function () { /* ready in memory */ });
            for (var j in q.bufs) if (q.bufs.hasOwnProperty(j) && +j < q.i - 1) delete q.bufs[j];
            P.qProgress(sc.full, Math.max(0, Math.min(sc.full, now - sc.t)));
            if (q.endAt && now >= q.endAt) { clearInterval(q.waTimer); q.waTimer = 0; q.i = q.items.length; P.qPlay(); }
        },

        waStopSrc: function (q) {
            (q.srcs || []).forEach(function (x) { try { x.stop(0); } catch (e) { /* already stopped */ } try { x.disconnect(); } catch (e) { /* ignore */ } });
            q.srcs = [];
        },

        /** Web Audio failed here: the same reading goes on with the <audio> player. */
        waFallback: function (q, why) {
            Log.info('QURAN', 'web audio off (' + why + ') -> audio element');
            P.waStopSrc(q);
            clearInterval(q.waTimer); q.waTimer = 0;
            q.wa = false; q.sched = null;
            P.qPlay();
        },

        /** The files of item i, in the order to try (Quran: the reciter's folder, then its alternatives). */
        qUrls: function (q, i) {
            var it = q.items[i];
            if (!it || !it.file) return [];
            if (q.kind !== 'quran') return [it.file];
            return q.bases.slice(q.base).map(function (b) { return b + it.file; });
        },

        /** cb(src) with item i downloaded into memory; if no copy downloads, its first address (streamed). */
        qFetch: function (q, i, cb) {
            var list = P.qUrls(q, i), k = 0;
            if (!list.length) { cb(''); return; }
            for (var j = 0; j < list.length; j++) if (Snd.ready(list[j])) { cb(Snd.ready(list[j])); return; }
            var next = function () {
                if (P.q !== q) return;
                if (k >= list.length) { cb(list[0]); return; }
                var u = list[k++];
                Snd.get(u, function (b) {
                    if (P.q !== q) return;
                    if (!b) { next(); return; }
                    if (q.kind === 'quran' && k > 1) {                   // this reciter's file lives in another folder
                        var bi = q.bases.indexOf(u.slice(0, u.length - q.items[i].file.length));
                        if (bi > q.base) { q.base = bi; P.qBase(q); }
                    }
                    cb(b);
                });
            };
            next();
        },

        /** The reading moved to another folder (another copy, or the fallback reciter). */
        qBase: function (q) {
            Log.info('QURAN', 'using folder ' + q.bases[q.base]);
            if (q.base === q.bases.length - 1 && q.rec !== 'Alafasy_128kbps' && /Alafasy_128kbps/.test(q.bases[q.base])) {
                q.rname = 'مشاري العفاسي (تعذّر صوت ' + q.rname0 + ')';
                UI.bubble('تعذّر تحميل صوت ' + q.rname0 + ' — تكمل القراءة بصوت مشاري العفاسي', 6000);
            }
        },

        /** Load the next items: the next one waits ready in the other player, the one after in memory. */
        qPrep: function (q) {
            // OFF on the TV: loading a second <audio> while the first plays takes the TV's single audio decoder away
            // from the playing one (1.7.0/1.7.1: Quran silent, stuck on "loading"). One player at a time, as in 1.6.0.
            if (!P.DUAL) return;
            var i = q.i + 1;
            if (q.kind === 'quran' && q.items[i + 1]) P.qFetch(q, i + 1, function () { /* memory only */ });
            if (!q.items[i] || !q.items[i].file) return;
            var cur = q.i;
            P.qFetch(q, i, function (src) {
                if (P.q !== q || q.i !== cur || !src) return;
                var other = q.el === aMain ? aDua : aMain;
                stopAudio(other);
                other.preload = 'auto';
                other.src = src;
                try { other.load(); } catch (e) { /* ignore */ }
                q.next = {i: i, el: other, src: src};
            });
        },

        /** Start item q.i in el (a prepared player) or in the current player with src. */
        qGo: function (el, src, prepared) {
            var q = P.q, my = q.seq;
            var old = q.el;
            if (!el) { el = old || aMain; stopAudio(el); }
            if (old && old !== el) stopAudio(old);
            q.el = el;
            el.volume = Math.min(1, Store.get('adhan_vol') / 100);
            el.ontimeupdate = function () { if (P.q === q && q.el === el) { P.qProgress(); P.qJoin(q, el, my); } };
            el.onended = function () {
                if (P.q !== q || q.el !== el || q.seq !== my) return;
                if (q.rep < q.reps) { q.rep++; el.currentTime = 0; el.play(); return; }
                if (q.kind === 'azkar') later(P.qNext, Math.max(0, Store.get('azk_gap')) * 1000 + 300);
                else P.qNext();                                       // Quran: the next ayah at once
            };
            var started = false;
            el.onplaying = function () {
                if (started) return;
                started = true;
                if (P.q === q && q.seq === my) P.qPrep(q);
            };
            el.onerror = function () {
                if (P.q !== q || q.el !== el || q.seq !== my) return;
                el.onerror = null;
                var it = q.items[q.i];
                if (q.kind === 'quran' && q.base < q.bases.length - 1 && src.indexOf(q.bases[q.base]) === 0) {
                    q.base++;
                    P.qBase(q);
                    P.qFetch(q, q.i, function (s2) { if (P.q === q && q.seq === my) P.qGo(null, s2, false); });
                    return;
                }
                Log.info(q.kind.toUpperCase(), 'audio error ' + (it && it.file));
                later(function () { if (P.q === q && q.seq === my) P.qNext(); }, 4000);    // the text stays a moment, then the next one
            };
            // Tizen's player sometimes neither plays nor reports an error for a missing file: treat 12 s of silence as an error
            later(function () {
                if (P.q === q && q.seq === my && !started && !q.paused && el.onerror) { Log.info('QURAN', 'no sound after 12 s'); el.onerror(); }
            }, 12000);
            if (!prepared) el.src = src;
            if (!q.paused) { var pr = el.play(); if (pr && pr.catch) pr.catch(function (e) { if (!e || e.name !== 'AbortError') Log.err('PLAY', e); }); }
        },

        /**
         * Ayahs joined into one recitation: the next ayah starts q_join ms before this file ends, cutting the
         * silence at its end (each ayah is its own file with a little silence after the voice).
         */
        qJoin: function (q, el, my) {
            if (q.kind !== 'quran' || q.joinSet === my || q.paused || !q.items[q.i + 1]) return;
            var cut = Math.max(0, Math.min(800, Store.get('q_join')));
            var dur = el.duration, left = (dur - el.currentTime) * 1000;
            if (!cut || !isFinite(dur) || !dur || left > 1500) return;
            q.joinSet = my;
            later(function () {
                if (P.q === q && q.seq === my && !q.paused && q.el === el) { el.onended = null; P.qNext(); }
            }, Math.max(0, left - cut));
        },

        qNext: function () { var q = P.q; if (!q) return; q.i++; if (q.wa) q.sched = null; P.qPlay(); },
        qPrev: function () { var q = P.q; if (!q) return; q.i = Math.max(0, q.i - 1); if (q.wa) q.sched = null; P.qPlay(); },

        qProgress: function (wDur, wPos) {
            var q = P.q;
            if (!q) return;
            var el = q.el || aMain;
            var dur = wDur !== undefined ? wDur : el.duration || 0, pos = wPos !== undefined ? wPos : el.currentTime || 0;
            var f = dur ? Math.min(1, pos / dur) : 0;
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
            if (q.wa && q.sched) {
                if (WA.ctx.suspend) { if (q.paused) WA.ctx.suspend(); else WA.ctx.resume(); }
                else if (q.paused) { P.waStopSrc(q); q.sched = null; } else P.waGo(q);
                return;
            }
            var el = q.el || aMain;
            if (q.paused) el.pause(); else el.play();
            P.qProgress();
        },

        // ---------------------------------------------------------------- end / stop
        finish: function (ret) {
            App.afterEvent(ret);
        },

        /** Stop whatever runs. userBack = the viewer pressed Back. */
        stop: function (natural, keepMain) {
            var m = P.mode;
            clearTimers();
            clearTimeout(P.iqTimer);
            if (!keepMain) { stopAudio(aMain); P.prep = null; }
            stopAudio(aDua);
            if (P.q && P.q.srcs) { P.waStopSrc(P.q); clearInterval(P.q.waTimer); }
            if (WA.ctx && WA.ctx.suspend && WA.ctx.state === 'running') WA.ctx.suspend();      // idle: free the TV's audio output
            ['ann', 'dua', 'iq', 'player'].forEach(function (id) { UI.show($(id), false); });
            P.mode = null;
            P.q = null;
            TV.volumeRestore();
            if (m) Log.info('PLAYER', 'stop ' + m + (natural ? ' (done)' : ''));
            if (m && natural) P.finish(P.ret);
        },

        key: function (code) {
            var K = Menu.K;
            if (!P.mode || P.quietPrep()) return false;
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
