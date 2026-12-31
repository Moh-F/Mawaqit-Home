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
        try { a.onended = a.onerror = a.ontimeupdate = a.onplaying = a.oncanplay = null; a.pause(); a.removeAttribute('src'); a.load(); } catch (e) { /* ignore */ }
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
        PART: 5,            // s of sound decoded at a time
        FADE: 0.008,        // s over which two parts of one ayah overlap
        own: true,          // decode with js/mp3.js in fixed memory; false = the TV's decodeAudioData
        dec: null, pre: null, jobs: [], job: null, pool: [], ms: 0, secs: 0,

        /** cb(ArrayBuffer or null, HTTP status: 0 = no network) */
        fetch: function (u, cb) {
            try {
                var x = new XMLHttpRequest();
                x.open('GET', u, true);
                x.responseType = 'arraybuffer';
                x.timeout = 60000;
                x.onload = function () {
                    // files inside the .wgt (and file://) answer with status 0: that is fine when the bytes are there
                    var ok = (x.status === 0 || (x.status >= 200 && x.status < 300)) && x.response && x.response.byteLength >= 1000;
                    cb(ok ? x.response : null, x.status || 200);
                };
                x.onerror = x.ontimeout = function () { cb(null, 0); };
                x.send();
                return x;
            } catch (e) { Log.err('WA', e); cb(null, 0); }
            return null;
        },
        /** cb(AudioBuffer or null) */
        decode: function (ab, name, cb) {
            var once = function (b) { if (cb) { var f = cb; cb = null; f(b); } };
            // a decode that never answers (low memory on the TV) must not hold the reading forever
            setTimeout(function () { if (cb) { Log.info('WA', 'decode timed out ' + name); once(null); } }, 25000);
            try {
                WA.ctx.decodeAudioData(ab, function (b) { once(b); }, function () { Log.info('WA', 'cannot decode ' + name); once(null); });
            } catch (e) { Log.err('WA', e); once(null); }
        },
        /** A short sound decoded whole: cb(AudioBuffer or null) */
        load: function (u, cb) {
            WA.fetch(u, function (ab) { if (ab) WA.decode(ab, u.split('/').slice(-2).join('/'), cb); else cb(null); });
        },

        /**
         * One ayah: cb(clip or null, HTTP status); returns the clip at once, so that WA.drop can stop the download.
         * Decoded sound takes ~0.4 MB per second, so an ayah stays an MP3 in memory (up to 4 MB) and is decoded in parts of
         * 5 s, each just before it is heard. sec = where the reading starts inside the ayah.
         * clip: {n parts, k next part to play, full length in s, buf: decoded parts}
         */
        clip: function (u, sec, cb) {
            var c = {n: 1, k: 0, at: 0, full: 0, name: u.split('/').slice(-2).join('/'), buf: {}, raw: null, dead: false};
            c.x = WA.fetch(u, function (ab, status) {
                c.x = null;
                if (c.dead) return;
                if (!ab) { cb(null, status); return; }
                var raw = new Uint8Array(ab), m = C.mp3Map(raw);
                if (!m) {                                            // not a plain MP3: the TV decodes it whole
                    WA.decode(ab, c.name, function (b) {
                        if (c.dead) return;
                        if (b) { c.full = b.duration; c.buf[0] = {b: b, off: 0, len: b.duration}; }
                        cb(b ? c : null, status);
                    });
                    return;
                }
                c.map = m; c.raw = raw;
                c.n = C.mp3Parts(m, WA.PART);
                c.full = (m.off.length - 1) * m.spf / m.sr;
                c.k = Math.max(0, Math.min(c.n - 1, Math.floor((sec || 0) / c.full * c.n)));
                c.at = C.mp3Part(m, c.n, c.k).at;
                WA.part(c, c.k, function (ok) { cb(ok ? c : null, status); });
            });
            return c;
        },
        /** The clip is not needed any more: stop its download and take its memory back. */
        drop: function (c) {
            if (!c || c.dead) return;
            c.dead = true;
            if (c.x) try { c.x.abort(); } catch (e) { /* already done */ }
            for (var k in c.buf) if (c.buf.hasOwnProperty(k)) WA.give(c.buf[k]);
            c.x = c.raw = null; c.buf = {};
        },
        /** A sound buffer for a part: one that was used before, or a new one while there are only a few. */
        take: function (ch, rate) {
            var len = Math.ceil((WA.PART + 0.5) * rate);
            for (var i = WA.pool.length - 1; i >= 0; i--) {
                var b = WA.pool.splice(i, 1)[0];
                if (b.numberOfChannels === ch && b.sampleRate === rate && b.length >= len) return b;   // (another reciter's format: let go)
            }
            return WA.ctx.createBuffer(ch, len, rate);
        },
        give: function (x) { if (x && x.own && WA.pool.length < 8) { x.own = false; WA.pool.push(x.b); } },

        /** Decode part k of a clip into c.buf[k]; cb(true / false), never called for a dropped clip. first = before the parts that only wait. */
        part: function (c, k, cb, first) {
            var p = C.mp3Part(c.map, c.n, k), mono = c.raw[c.map.off[0] + 3] >> 6 === 3, b = null;
            if (WA.own) try { b = WA.take(mono ? 1 : 2, c.map.sr); } catch (e) { Log.info('WA', 'no buffer at ' + c.map.sr + ' Hz'); }
            if (!b) { WA.partTv(c, k, p, cb); return; }
            WA.jobs[first ? 'unshift' : 'push']({c: c, k: k, p: p, cb: cb, x: {b: b, off: 0, len: p.len, own: true}, l: b.getChannelData(0), r: mono ? null : b.getChannelData(1),
                i: Math.max(0, p.a - 12), ms: 0});
            if (!WA.job) WA.work();
        },
        /** Decodes the waiting parts one after the other, a few milliseconds at a time, so the screen stays smooth. */
        work: function () {
            var j = WA.job, m, n, t0 = Date.now(), slice = document.hidden ? 150 : 10;      // timers of a hidden page run once a second
            if (!j) {
                j = WA.job = WA.jobs.shift() || null;
                if (!j) return;
                if (!WA.dec) { WA.dec = new root.MHMp3.Decoder(); WA.pre = [new Float32Array(1152), new Float32Array(1152)]; }
                WA.dec.reset();
            }
            if (j.c.dead) { WA.give(j.x); WA.job = null; setTimeout(WA.work, 0); return; }
            m = j.c.map;
            try {
                for (; j.i < j.p.e && Date.now() - t0 < slice; j.i++) {
                    if (j.i < j.p.a) WA.dec.frame(j.c.raw, m.off[j.i], m.off[j.i + 1], WA.pre[0], j.r && WA.pre[1], 0);
                    else WA.dec.frame(j.c.raw, m.off[j.i], m.off[j.i + 1], j.l, j.r, (j.i - j.p.a) * m.spf);
                }
            } catch (e) {
                Log.err('WA', e);
                WA.give(j.x); WA.job = null; WA.own = false;
                WA.partTv(j.c, j.k, j.p, j.cb);
                setTimeout(WA.work, 0);
                return;
            }
            j.ms += Date.now() - t0;
            if (j.i < j.p.e) { setTimeout(WA.work, 4); return; }
            for (n = (j.p.e - j.p.a) * m.spf, t0 = Math.min(j.l.length, n + Math.ceil(m.sr / 20)); n < t0; n++) { j.l[n] = 0; if (j.r) j.r[n] = 0; }  // what the buffer held before
            WA.job = null;
            WA.ms += j.ms; WA.secs += j.p.len;
            if (WA.secs > 20) {                                       // every 20 s of sound: is this TV fast enough?
                if (WA.ms > WA.secs * 400) { WA.own = false; Log.info('WA', 'own decoder too slow here'); }
                else if (!WA.told) { WA.told = true; Log.info('WA', 'fixed memory, decoding takes ' + (WA.ms / WA.secs / 10).toFixed(1) + '% of the time'); }
                WA.ms = WA.secs = 0;
            }
            WA.ready(j.c, j.k, j.x);
            j.cb(true);
            if (!WA.job) setTimeout(WA.work, 0);
        },
        /** The same with the TV's own decoder (new memory for every part). */
        partTv: function (c, k, p, cb) {
            WA.decode(C.mp3Slice(c.raw, p).buffer, c.name + ' part ' + (k + 1), function (b) {
                if (c.dead) return;
                if (!b || b.duration < p.len + p.tail - 1) { cb(false); return; }
                // measured from the end of the decoded piece: some decoders leave out the first frames
                var off = Math.max(0, b.duration - p.len - p.tail);
                WA.ready(c, k, {b: b, off: off, len: b.duration - off - p.tail});
                cb(true);
            });
        },
        /** Two parts of an ayah overlap for a moment: the same sound fades out here and in there, so there is no seam. */
        ready: function (c, k, x) {
            var b = x.b, f = Math.round(WA.FADE * b.sampleRate), s = Math.round(x.off * b.sampleRate), e = Math.round((x.off + x.len) * b.sampleRate);
            for (var ch = 0; ch < b.numberOfChannels; ch++) {
                var d = b.getChannelData(ch);
                for (var i = 0; i < f; i++) {
                    if (k > 0) d[s + i] *= i / f;
                    if (k < c.n - 1) d[e + i] *= 1 - i / f;
                }
            }
            c.buf[k] = x;
        }
    };

    function isOnline() { return typeof navigator === 'undefined' || navigator.onLine !== false; }

    function soundLabel(name) {
        if (!name) return T('بدون');
        var all = D.ADHAN_CATALOG.concat(D.DUA_CATALOG);
        for (var i = 0; i < all.length; i++) if (all[i][0] === name) return all[i][1];
        return name.split('/').pop();
    }

    function words(text) { return text.split(/\s+/).filter(function (w) { return w.length; }); }

    function paintWords(el, ws, cur, tail) {
        var h = '';
        for (var i = 0; i < ws.length; i++) {
            h += '<span class="w' + (/^\uFD3F[\u0660-\u0669]+\uFD3E$/.test(ws[i]) ? ' an' : '')     // ﴿٣﴾ inside a dhikr text: gold like the Quran's
                + (i < cur ? ' done' : i === cur ? ' cur' : '') + '">' + UI.esc(ws[i]) + '</span> ';
        }
        el.innerHTML = h + (tail || '');
    }

    /** Move the highlight from word `was` to word `cur` in a painted text (no rebuilding of the whole ayah for each word). */
    function stepWords(el, was, cur) {
        for (var i = Math.max(0, Math.min(was, cur)); i <= Math.max(was, cur) && i < el.children.length; i++) {
            var w = el.children[i], c = w.className.replace(/ (done|cur)/g, '');
            w.className = c + (i < cur ? ' done' : i === cur ? ' cur' : '');
        }
    }

    /** ﴿٤﴾ after the ayah (none for the Bismillah / a dhikr). */
    function ayahMark(it) { return it && it.n ? '<span class="an">\u00A0﴿' + MHCore.arDigits(it.n) + '﴾</span>' : ''; }

    /** Progress bar at the bottom of a panel (adhan, du'a): fills as the sound plays, with the time left and elapsed. */
    function eventBar(host) {
        if (!Store.get('adhan_bar')) return function () { /* switched off */ };
        var el = document.createElement('div');
        el.className = 'evbar';
        el.innerHTML = '<div class="t l"></div><div class="track"><div class="fill"></div></div><div class="t e"></div>';
        host.appendChild(el);
        return function (pos, dur) {
            if (!(dur > 0) || !isFinite(dur)) return;            // length not known yet
            pos = Math.max(0, Math.min(dur, pos));
            var done = Math.floor(pos);
            el.children[1].firstChild.style.width = (pos / dur * 100).toFixed(2) + '%';
            UI.setNum(el.children[0], '-' + C.hms(Math.round(dur) - done));
            UI.setNum(el.children[2], C.hms(done));
        };
    }

    var P = {
        mode: null,         // null | ann | adhan | dua | iqama | quran | azkar
        idx: -1, test: false, at: 0, ret: false,
        soundUrl: soundUrl, soundLabel: soundLabel, offlineSound: offlineSound, Snd: Snd, WA: WA,

        busy: function () { return P.mode !== null; },
        /** Only getting the adhan ready (its banner not shown yet): the screen stays as it is. */
        quietPrep: function () { return P.mode === 'ann' && !P.annShown; },
        annShown: false,

        init: function () { aMain = $('aMain'); aDua = $('aDua'); },

        /** The players always run at full volume: the loudness is the TV's own volume level (tvLevel). */
        volume: function () { return 1; },

        /** TV volume level for the adhan of prayer idx (0 = leave the TV volume as it is). */
        tvLevel: function (idx) {
            var f = +Store.get('adhan_tv_vol_fajr') || 0;
            return idx === 0 && f > 0 ? f : +Store.get('adhan_tv_vol') || 0;
        },

        /**
         * A soft two-tone chime with the "about to be called" banner (Web Audio, nothing to download). It ends well
         * before the adhan, and the audio clock is put to sleep again so the adhan has the TV's audio output to itself.
         */
        /** Spoken "the adhan of … is about to be called" (the TV has no Arabic speech engine: recorded clips in the .wgt). */
        voiceFile: function (idx, at) {
            return 'audio/ann/ann_' + (idx === 1 && new Date(at || Date.now()).getDay() === 5 ? 'fri' : idx) + '.wav';
        },
        voices: {},
        /** Decode the clip ahead (Web Audio, from the .wgt itself), so it plays at once with the banner. */
        voiceLoad: function (idx, at) {
            var f = P.voiceFile(idx, at);
            if (!Store.get('ann_snd') || P.voices[f] || !WA.ok()) return;
            P.voices[f] = 'loading';
            WA.load(f, function (b) {
                if (b) { P.voices[f] = b; return; }
                delete P.voices[f];                                     // try again next time instead of the chime for good
                Log.info('ADHAN', 'no spoken clip ' + f);
            });
        },
        /** Play the clip (else the chime); returns its length in ms, 0 when nothing played. */
        voice: function (idx, at) {
            var b = P.voices[P.voiceFile(idx, at)];
            if (!b || typeof b === 'string') { Log.info('ADHAN', 'spoken clip not ready (' + (b || 'none') + '), chime'); return P.chime() ? 1600 : 0; }
            try {
                var ctx = WA.ctx;
                if (ctx.state === 'suspended' && ctx.resume) ctx.resume();
                var src = ctx.createBufferSource();
                src.buffer = b;
                src.connect(WA.gain);
                WA.gain.gain.value = 1;
                src.start(ctx.currentTime + 0.05);
                var ms = Math.round(b.duration * 1000) + 100;
                setTimeout(function () { if (P.mode !== 'quran' && ctx.suspend && ctx.state === 'running') ctx.suspend(); }, ms + 300);
                Log.info('ADHAN', 'spoken banner ' + ms + ' ms');
                return ms;
            } catch (e) { Log.err('VOICE', e); return 0; }
        },

        chime: function () {
            if (!Store.get('ann_snd') || !WA.ok()) return false;
            try {
                var ctx = WA.ctx, wasOff = ctx.state === 'suspended';
                if (wasOff && ctx.resume) ctx.resume();
                var t0 = ctx.currentTime + 0.05;
                [[784, 0], [587, 0.55]].forEach(function (n) {             // G5 then D5, like a doorbell
                    var o = ctx.createOscillator(), g = ctx.createGain();
                    o.type = 'sine';
                    o.frequency.value = n[0];
                    g.gain.setValueAtTime(0.0001, t0 + n[1]);
                    g.gain.exponentialRampToValueAtTime(0.5, t0 + n[1] + 0.03);
                    g.gain.exponentialRampToValueAtTime(0.0001, t0 + n[1] + 0.9);
                    o.connect(g);
                    g.connect(WA.gain);
                    o.start(t0 + n[1]);
                    o.stop(t0 + n[1] + 0.95);
                });
                WA.gain.gain.value = 1;
                setTimeout(function () {
                    if (P.mode !== 'quran' && ctx.suspend && ctx.state === 'running') ctx.suspend();
                }, 1700);
                return true;
            } catch (e) { Log.err('CHIME', e); return false; }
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

        /** "The last self-check said…" for the status page (kept on this TV only). */
        readyNote: function (idx, at, test, s) {
            var d = new Date(at);
            Store.cachePut('ready', (test ? T('(تجربة) ') : '') + UI.prayerName(idx, at) + ' ' + C.pad2(d.getHours()) + ':' + C.pad2(d.getMinutes()) + '  ' + s);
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
            // the spoken banner needs ~3 s and must be over before the adhan: the banner comes at least 4 s ahead then
            if (lead > 0 && Store.get('ann_snd')) { lead = Math.max(lead, 4000); P.voiceLoad(idx, at); }
            var el = $('ann');
            P.annShown = false;
            var banner = function () {
                if (P.mode !== 'ann') return;
                P.annShown = true;
                App.wake(true);
                if (!test) App.front('the adhan');
                el.textContent = T('سيُرفع الآن أذان {0}', UI.prayerName(idx, at));
                UI.show(el, true);
                TV.volumeTo(P.tvLevel(idx), 'adhan');
                // the spoken line (or the chime) only when there is time for it before the adhan
                if (Store.get('ann_snd') && at - Date.now() >= 2600) P.voice(idx, at);
            };
            Log.info('ADHAN', 'prepare ' + idx + ' in ' + (at - Date.now()) + ' ms');
            var name = P.adhanName(idx, at), u = soundUrl(name), local = offlineSound(name, idx, false);
            // silent get-ready: the player loads the sound and answers "ready"; what is not ready 6 s before the adhan is
            // replaced by the built-in sound while there is still time
            var load = function (src) {
                if (P.mode !== 'ann' || !src) return;
                stopAudio(aMain);
                var p = P.prep = {idx: idx, src: src, ready: false};
                aMain.preload = 'auto';
                aMain.oncanplay = function () {
                    if (P.prep !== p || p.ready) return;
                    p.ready = true;
                    var left = Math.max(0, at - Date.now());
                    Log.info('ADHAN', 'ready ' + left + ' ms before the adhan' + (src === local ? ' (built-in)' : ''));
                    P.readyNote(idx, at, test, T('✓ جاهز قبل الأذان بـ {0} ث{1}', Math.round(left / 1000), src === local ? T(' (الأذان المدمج)') : ''));
                };
                aMain.onerror = function () { if (P.prep === p) spare('player error'); };
                aMain.src = src;
                try { aMain.load(); } catch (e) { /* ignore */ }
            };
            var spare = function (why) {
                if (P.mode !== 'ann') return;
                if (P.prep && P.prep.src === local) {
                    Log.info('ADHAN', 'built-in sound not ready: ' + why);
                    P.readyNote(idx, at, test, T('✗ لم يجهز الصوت'));
                    return;
                }
                Log.info('ADHAN', 'chosen sound not ready (' + why + ') -> built-in ' + local);
                load(local);
            };
            if (at - Date.now() > 8000) later(function () { if (!P.prep || !P.prep.ready) spare('not ready 6 s before the adhan'); }, at - 6000 - Date.now());
            if (Snd.local(u) || !isOnline()) load(Snd.local(u) ? u : local);
            else Snd.get(u, function (b) { load(b || (isOnline() ? '' : local)); }, true);
            if (lead > 0) later(banner, Math.max(0, at - lead - Date.now()));
            else later(function () { if (P.mode === 'ann') TV.volumeTo(P.tvLevel(idx), 'adhan'); }, Math.max(0, at - 1500 - Date.now()));
            later(function () { UI.show(el, false); P.mode = null; P.adhan(idx, test, at); }, Math.max(0, at - Date.now()));
        },

        /** Test adhan: like a real one (downloaded first, banner, then the sound on its second). */
        testAdhan: function (idx) {
            if (P.mode === 'ann' || P.mode === 'adhan' || P.mode === 'dua') return;
            var u = soundUrl(P.adhanName(idx, Date.now())), went = false;
            P.voiceLoad(idx, Date.now());
            var go = function () {
                if (went) return;
                went = true;
                if (UI.hideBubble) UI.hideBubble();
                var lead = Math.max(0, Math.min(10, Store.get('adhan_pre_secs'))) * 1000;
                if (lead > 0 && Store.get('ann_snd')) lead = Math.max(lead, 4000);
                P.announce(idx, Date.now() + Math.max(1500, lead + 500), true);
            };
            if (Snd.local(u) || Snd.ready(u) || !isOnline()) { go(); return; }
            UI.bubble(T('جاري تجهيز صوت الأذان…'), 0);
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
            P.ret = App.byAlarm(); P.ev = 'adhan'; P.evTest = !!test;
            var name = P.adhanName(idx, P.at);
            var u = soundUrl(name), local = offlineSound(name, idx, false);
            if (!Snd.local(u) && Snd.ready(u)) u = Snd.ready(u);              // already downloaded: plays at once
            // the adhan never waits for the network: offline -> the built-in sound right away
            else if (u !== local && !isOnline()) { Log.info('ADHAN', 'offline -> built-in ' + local); u = local; }
            Log.info('ADHAN', 'start ' + (D.PRAYERS[idx] || 'test') + ' ' + (u.indexOf('blob:') === 0 ? name + ' (memory)' : u)
                + (prep ? ' (prepared)' : '') + ' late ' + (Date.now() - P.at) + ' ms');
            var started = false, bar = null;
            var play = function (src, canFallBack, ready) {
                if (!ready) stopAudio(aMain);
                aMain.volume = P.volume(idx);
                aMain.onplaying = function () {
                    started = true;
                    var d = new Date(P.at);      // match record: the sound vs the mosque's time for this prayer
                    if (!P.test) Store.cachePut('adhanAt', T('{0} {1}:{2}  (بعد {3} ث)', UI.prayerName(idx, P.at), C.pad2(d.getHours()), C.pad2(d.getMinutes()), ((Date.now() - P.at) / 1000).toFixed(2)));
                    Log.info('ADHAN', 'sound after ' + (Date.now() - P.at) + ' ms of the mosque time ' + C.pad2(d.getHours()) + ':' + C.pad2(d.getMinutes()));
                };
                aMain.ontimeupdate = function () { if (bar) bar(aMain.currentTime, aMain.duration); };
                aMain.onended = function () { P.afterAdhan(); };
                aMain.onerror = function () {
                    Log.info('ADHAN', 'audio error ' + src);
                    if (canFallBack && P.mode === 'adhan') { play(local, false); return; }
                    UI.bubble(T('تعذّر تشغيل صوت الأذان — اختر صوتاً آخر'), 6000);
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
            // (the attribute, not .src: that one is always absolute and never equals a file inside the .wgt)
            if (prep && aMain.getAttribute('src') === prep.src) play(prep.src, prep.src !== local, true);
            else play(u, u !== local);
            later(function () { if (P.mode === 'adhan') P.afterAdhan(); }, 10 * 60000);   // guard
            App.wake(true);
            if (!test) App.front('the adhan');
            TV.volumeTo(P.tvLevel(idx), 'adhan');
            UI.show($('ann'), true);
            $('ann').textContent = T('أذان {0}', UI.prayerName(idx));
            if (idx === 3 && !test && App.ramadan()) $('ann').innerHTML += '<div class="ann-sub">' + T('حان وقت الإفطار • تقبّل الله صيامكم') + '</div>';
            bar = eventBar($('ann'));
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
            var box = $('dua'), el = null, bar = null, ws = words(D.DUA_TEXT.replace(/\n/g, ' \n '));
            var finish = function () { later(P.endAdhan, Math.max(0, Store.get('adhan_wait')) * 1000); };
            var showText = function (sync) {
                if (!text) return;
                box.innerHTML = '';
                el = document.createElement('div');
                box.appendChild(el);
                bar = eventBar(box);
                if (!sync) el.textContent = D.DUA_TEXT;
                else paintWords(el, ws, -1);
                UI.show(box, true);
            };
            /** No recording: the text stays minMs and the bar follows the clock. */
            var textOnly = function () {
                showText(false);
                later(finish, text ? minMs : 0);
                if (!text) return;
                var t0 = Date.now();
                var tick = function () {
                    var ms = Date.now() - t0;
                    bar(ms / 1000, minMs / 1000);
                    if (ms < minMs) later(tick, 250);
                };
                tick();
            };
            if (!au) { textOnly(); return; }
            stopAudio(aDua);
            aDua.volume = P.volume(P.idx);
            var duaOn = false;
            aDua.onplaying = function () { duaOn = true; showText(true); };
            aDua.ontimeupdate = function () {
                if (!el || !aDua.duration) return;
                bar(aDua.currentTime, aDua.duration);
                var lead = Store.get('adhan_dua_lead') / 100;
                var f = Math.max(0, Math.min(1, (aDua.currentTime / aDua.duration - lead) / (1 - lead - 0.03)));
                paintWords(el, ws, f <= 0 ? -1 : C.wordAt(ws, f));
            };
            aDua.onended = function () { if (el) { paintWords(el, ws, ws.length); bar(1, 1); } finish(); };
            var gaveUp = false;
            var noDuaSound = function (why) {
                if (gaveUp || P.mode !== 'dua') return;
                gaveUp = true;
                Log.info('ADHAN', why);
                stopAudio(aDua);
                textOnly();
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
            var now = Date.now();
            var pd = App.prayerData();
            if (!pd || !pd.iqama || pd.iqama[P.idx] < 0) {
                Log.info('IQAMA', 'mosque calendar has no iqama for this prayer; skipping countdown');
                return false;
            }
            var at = C.atMinute(pd.iqama[P.idx]);
            if (at <= now) return false;
            P.iqAt = Math.max(now + 5000, at);
            P.iqEnd = P.iqAt + Math.max(1, Store.get('iq_pray')) * 60000;
            P.iqStarted = false;
            P.mode = 'iqama';
            P.ev = 'iqama';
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
                $('iqTitle').textContent = T('الإقامة لصلاة {0} بعد', nm);
                t.className = '';
                UI.setNum(t, C.mmss(P.iqAt - now));
                UI.setRuns($('iqSub'), T('رجوع: إلغاء العدّاد'));
            } else if (now < P.iqEnd) {
                if (!P.iqStarted) { P.iqStarted = true; Log.info('IQAMA', 'prayer'); App.chime(); }
                $('iqTitle').textContent = T('أُقيمت الصلاة');
                t.className = 'txt';
                t.textContent = T('صلاة {0}', nm);
                t._n = null;
                UI.setRuns($('iqSub'), T('استووا واعتدلوا|تعود الشاشة بعد {0}', C.mmss(P.iqEnd - now)));
            } else { P.endIqama(true); return; }
            P.iqTimer = setTimeout(P.iqTick, 500);
        },

        endIqama: function (natural) {
            if (P.mode !== 'iqama') return;
            clearTimeout(P.iqTimer);
            UI.show($('iq'), false);
            P.mode = null;
            Log.info('IQAMA', natural ? 'finished' : 'cancelled');
            var txt = natural && App.afterAzkar(P.idx, P.at);
            if (natural && (txt || Store.get('iq_azk'))) {
                P.azkar({z: 'after', zt: T('الأذكار بعد السلام من الصلاة'), text: txt, p: P.idx, ret: P.ret}, true);
                return;
            }
            P.finish(P.ret);
        },

        // ---------------------------------------------------------------- Quran / adhkar shared view
        q: null,

        HINT: function () { return T('OK: إيقاف مؤقت / متابعة   •   رجوع: إنهاء القراءة'); },

        openView: function (t, meta) {
            App.wake(true);
            var pl = $('player');
            pl.style.backgroundColor = 'rgba(3, 12, 8, ' + (Math.max(40, Math.min(100, Store.get('q_bg'))) / 100) + ')';
            $('plTitle').textContent = '۞  ' + t + '  ۞';
            $('plMeta').textContent = meta || '';
            $('plText').innerHTML = '';
            $('plText').className = '';
            $('plInfo').textContent = T('جاري التحميل…');
            $('plInfo')._n = null;
            $('plHint').textContent = (P.q && P.q.hint) || '';
            $('plFill').style.width = '0%';
            $('plKnob').style[I18N.rtl() ? 'right' : 'left'] = '0%';
            ['plT0', 'plT1', 'plKT'].forEach(function (id) { $(id).textContent = ''; $(id)._n = null; });
            $('plCount').textContent = $('plNote').textContent = '';
            $('plTr').textContent = $('plSrc').textContent = '';
            $('plCtr').className = 'off';
            UI.show(pl, true);
        },

        /** The translation of the ayah on the screen (none for the Bismillah before a surah) and the line that names it. */
        showTr: function (q) {
            var it = q.items[q.i], x = q.tr && it && it.n ? q.tr.a[it.n - 1] : null;
            $('plTr').textContent = x ? x.t : '';
            $('plTr').style.direction = q.tr ? q.tr.d : 'ltr';
            $('plSrc').textContent = q.tr ? q.tr.t + '  •  ' + q.tr.v + '  •  QuranEnc.com' + (x && x.f ? '  •  ' + T('الحواشي على الموقع') : '') : '';
        },

        /** Surah line under the title, like the Android player: reciter • Meccan/Medinan • ayahs • from–to. */
        quranMeta: function (q) {
            var s = q.s, all = D.AYAHS ? D.AYAHS[s - 1] : 0;
            var r = '🎙 ' + q.rname + '   •   ' + (D.MEDINAN && D.MEDINAN.indexOf(s) >= 0 ? T('مدنية') : T('مكية'));
            if (all) r += T('   •   {0} آية', I18N.digits(all));
            if (q.from > 1 || (q.to && q.to < all)) r += T('   •   من {0} إلى {1}', I18N.digits(q.from), I18N.digits(q.to || all));
            if (q.item && q.item.kh) r += T('   •   الختمة: صفحة {0} من {1}', I18N.digits(Khatma.pageOf(Khatma.posOf(D.AYAHS, s, q.from))), I18N.digits(Khatma.PAGES));
            return r;
        },

        /**
         * Largest size (up to q_size) at which the whole ayah fits the middle of the screen, wrapped over its lines.
         * Its translation gets half of that size (times q_tr_size), and both have to fit together.
         */
        fitText: function () {
            var el = $('plBox'), box = $('plMid'), ar = $('plText'), tr = $('plTr'), half = tr.textContent ? Store.get('q_tr_size') / 200 : 0;
            var max = Math.round(96 * Store.get('q_size') / 100), min = 24;
            var h = box.clientHeight, w = box.clientWidth;
            var size = function (fs) { ar.style.fontSize = fs + 'px'; if (half) tr.style.fontSize = Math.max(18, Math.round(fs * half)) + 'px'; };
            if (!h || !w) { size(Math.round(70 * Store.get('q_size') / 100)); return; }
            var fits = function (fs) { size(fs); return el.offsetHeight <= h && el.scrollWidth <= w + 2; };
            if (fits(max)) return;
            var lo = min, hi = max;
            while (hi - lo > 1) { var m = (lo + hi) >> 1; if (fits(m)) lo = m; else hi = m; }
            size(lo);
        },

        /**
         * item: {s, a, b, r, v} surah, from, to (0 = whole), reciter key, TV volume level (0 = leave it).
         * from: a reading that was cut off (P.cutOff) goes on at its ayah and second.
         * item.kh: part of a khatma reading that ends at place item.to; its next surah (go = true) follows on the same screen.
         */
        quran: function (item, test, from, go) {
            if (P.mode === 'adhan' || P.mode === 'dua' || P.mode === 'ann' || P.mode === 'iqama') return;
            var ret = P.ret;
            if (go) P.surahEnd(); else if (P.mode) P.stop(false);
            var s = Math.max(1, Math.min(114, item.s || 1));
            var rec = D.reciter(item.r || Store.get('q_reciter'));
            P.mode = 'quran';
            P.ret = go ? ret : !test && App.byAlarm(); P.ev = 'quran'; P.evTest = !!test;
            var q = P.q = {kind: 'quran', s: s, rec: rec, items: [], i: 0, base: 0, paused: false, test: test,
                wa: !!Store.get('q_wa') && WA.ok(), from: Math.max(1, item.a || 1), to: item.b || 0, hint: Store.get('q_hint') ? P.HINT() : ''};
            q.item = {s: s, a: item.a || 0, b: item.b || 0, r: rec, v: item.v || 0};
            if (item.kh) { q.item.kh = true; q.item.to = item.to; }
            var cut = q.cut = from || null;
            if (from && from.tries > 1) q.wa = false;                   // cut off twice at the same ayah: the other player
            // last resort: if this reciter's files do not load, the reading goes on with Alafasy instead of stopping
            var keys = [rec].concat(D.RECITER_ALT[rec] || []).filter(function (k) { return !D.RECITER_GONE[k]; });
            if (keys.indexOf('Alafasy_128kbps') < 0) keys.push('Alafasy_128kbps');
            // some recordings have the Bismillah at the start of ayah 1: then it is not read a second time on its own
            var bi = D.BASMALA_IN[keys[0]], baked = s !== 1 && s !== 9 && (bi === 'all' || (bi || []).indexOf(s) >= 0);
            q.bases = keys.map(function (k) { return 'https://everyayah.com/data/' + k + '/'; });
            var rname = (D.RECITERS.filter(function (r) { return r[0] === rec; })[0] || [0, T('قارئ مخصص')])[1];
            q.rname = q.rname0 = rname;
            q.rec = rec;
            P.openView(T('سورة {0}', D.SURAHS[s - 1]), P.quranMeta(q));
            if (item.v > 0 && !go) TV.volumeTo(item.v, 'quran');
            Log.info('QURAN', (item.kh ? 'khatma: ' : '') + 'surah ' + s + ' ' + rec + (item.v > 0 ? ' at TV volume ' + item.v : ''));
            App.quranTr(s, function (tr) {                              // the reading never waits for it
                if (P.q !== q) return;
                q.tr = tr;
                if (q.items.length) { P.showTr(q); P.fitText(); }
            });
            App.quranText(s, function (ayahs) {
                if (P.q !== q) return;
                if (!ayahs) { $('plInfo').textContent = T('تعذّر تحميل نص السورة — تحقق من الإنترنت'); later(function () { if (P.q === q) P.stop(true); }, 6000); return; }
                var from = q.from, to = item.b ? Math.min(item.b, ayahs.length) : ayahs.length;
                q.to = to;
                q.all = ayahs.length;
                $('plMeta').textContent = P.quranMeta(q);
                if (from === 1 && s !== 1 && s !== 9 && !baked) q.items.push({n: 0, text: BISMILLAH, file: '001001.mp3'});
                if (baked) Log.info('QURAN', 'Bismillah is in the recording of ayah 1');
                for (var n = from; n <= to; n++) {
                    var txt = ayahs[n - 1];
                    if (n === 1 && s !== 1) {                           // the text source puts the Bismillah before ayah 1
                        txt = C.dropBasmala(txt);
                        if (baked && s !== 9) txt = BISMILLAH + ' ' + txt;   // heard together, shown together
                    }
                    q.items.push({n: n, text: txt, file: ('00' + s).slice(-3) + ('00' + n).slice(-3) + '.mp3'});
                }
                q.total = to - from + 1;
                q.lets = q.items.map(function (it) { return C.letters(it.text); });
                q.lens = [];
                if (cut) {
                    q.items.forEach(function (it, k) { if (it.n === cut.n) q.i = k; });
                    q.seek = cut.sec || 0;
                }
                P.qPlay();
            });
        },

        /**
         * The place of the reading, kept on the TV while it plays: if the TV closes the app in the middle (or it
         * crashes), the next start goes on from there. Every end that is ours (finished, Back, adhan, app closed) clears it.
         */
        keepPlace: function (q, sec) {
            var n = q.items[q.i].n, now = Date.now();
            if (q.kind !== 'quran' || q.paused || (q.keptN === n && now - q.keptAt < 10000)) return;
            q.keptN = n; q.keptAt = now;
            if (!q.test && !(now - q.guardAt < 60000)) { q.guardAt = now; TV.guard(!document.hidden); }
            Store.cachePut('reading', {item: q.item, test: !!q.test, n: n, sec: Math.floor(sec), at: now, ret: P.ret, tries: q.cut && q.cut.n === n ? q.cut.tries : 0});
        },
        /** At the start of the app: the reading that was cut off less than 15 minutes ago, or null. Asked once. */
        cutOff: function (now) {
            var r = Store.cacheGet('reading');
            if (!r || !r.item) return null;
            Store.cachePut('reading', null);
            var fresh = now >= r.at && now - r.at < 15 * 60000;
            var msg = 'reading cut off at surah ' + r.item.s + ' ayah ' + r.n + ', ' + r.sec + ' s';
            if (fresh) Log.fail('QURAN', msg); else Log.info('QURAN', msg + ', long ago');
            r.tries = (r.tries || 0) + 1;
            return fresh && r.tries < 4 ? r : null;
        },

        /** The app is being closed in the normal way (not a crash): nothing to go on with later. */
        closing: function () { if (P.q && P.q.kind === 'quran') { Store.cachePut('reading', null); TV.guard(false); } },

        /**
         * o: {z: set key, zt: title, text: true = shown as text only, p: prayer index, ret: return state of the iqama before it}. The adhkar after the prayer as
         * text come one per page (MHData.AFTER_AZKAR): the dhikr, how many times to say it, and when / its source.
         */
        azkar: function (o, test) {
            if (P.mode === 'adhan' || P.mode === 'dua' || P.mode === 'ann') return;
            if (P.mode && P.mode !== 'iqama') P.stop(false);
            var textAfter = o.text && (o.z || 'ms') === 'after' && D.AFTER_AZKAR;
            var go = function (set) {
                if (!set) { UI.bubble(T('تعذّر تحميل نصوص الأذكار')); if (o.text || o.ret !== undefined) P.finish(P.ret); return; }
                if (P.mode === 'adhan' || P.mode === 'dua' || P.mode === 'ann') return;
                P.mode = 'azkar';
                var auto = o.ret !== undefined;             // goes on from the iqama: its return, not a try by hand
                P.ret = auto ? o.ret : !test && App.byAlarm();
                P.ev = C.afterAzkarEvent(o.z || 'ms'); P.evTest = !!test && !auto;
                var hint = !Store.get('q_hint') ? '' : o.text ? T('OK: إيقاف مؤقت / متابعة   •   يمين/يسار: السابق/التالي   •   رجوع: إنهاء') : P.HINT();
                var q = P.q = {kind: 'azkar', items: [], i: 0, paused: false, test: test, textOnly: !!o.text, hint: hint};
                set.items.forEach(function (it) {
                    var t = String(it.t).replace(/\(\(|\)\)/g, '').replace(/\s+/g, ' ').trim();
                    var c = it.q3 ? (Store.get('azk_after_qul3') || o.p === 0 || o.p === 3 ? 3 : 1) : it.c || 1;
                    q.items.push({text: t, file: it.f && !o.text ? D.REPO_RAW + 'azkar/' + it.f : '', c: c, w: it.w ? T(it.w) : '',
                        secs: o.text ? C.dhikrSecs(t, c) : 0});
                });
                q.total = q.items.length;
                var reps = Math.max(1, Store.get('azk_rep'));
                q.lets = q.items.map(function (x) { return C.letters(x.text) * (o.text ? 1 : Math.min(x.c, reps)); });
                q.lens = o.text ? q.items.map(function (x) { return x.secs; }) : [];
                var pn = o.p >= 0 && o.p <= 4 ? UI.prayerName(o.p) : '';
                P.openView(o.zt || set.title, o.text ? (pn ? [T('بعد صلاة {0}', pn)] : []).concat(T('{0} ذكراً، كل ذكر في صفحة', q.total)).join('   •   ') : '');
                Log.info('AZKAR', 'start ' + (o.zt || set.title) + (o.text ? ' (text)' : ''));
                P.qPlay();
            };
            if (textAfter) {
                go({title: T('الأذكار بعد السلام من الصلاة'), items: D.AFTER_AZKAR.filter(function (x) { return !x.p || !(o.p >= 0) || x.p.indexOf(o.p) >= 0; })});
                return;
            }
            App.azkarSet(o.z || 'ms', go);
        },

        qPlay: function () {
            var q = P.q;
            if (!q) return;
            P.txtStop(q);
            if (q.item && q.item.kh) {
                var it0 = q.items[q.i], nx0 = App.khatmaAt(q.item, it0 ? Math.max(1, it0.n) : 0);
                if (!it0 && nx0) { P.quran(nx0, q.test, null, true); return; }           // the next surah of this reading
            }
            if (q.i >= q.items.length) {
                $('plFill').style.width = '100%';
                $('plKnob').style[I18N.rtl() ? 'right' : 'left'] = '100%';
                UI.setNum($('plT0'), '-00:00');
                UI.setRuns($('plInfo'), q.kind === 'azkar' ? T('تقبّل الله') : q.item.khEnd ? T('تمّت ختمة القرآن، تقبّل الله') : T('صدق الله العظيم'));
                later(function () { if (P.q === q) P.stop(true); }, q.kind === 'quran' && q.item.khEnd ? 10000 : 3000);
                return;
            }
            var it = q.items[q.i];
            q.words = words(it.text);
            q.wordShown = -2;
            q.rep = 1;
            q.reps = q.kind === 'azkar' && !q.textOnly ? Math.max(1, Math.min(it.c, Math.max(1, Store.get('azk_rep')))) : 1;
            $('plText').className = it.file ? '' : 'plain';
            $('plCount').textContent = q.textOnly && it.c > 1 ? (it.c <= 10 ? T('يُكرَّر {0} مرات', it.c) : T('يُكرَّر {0} مرة', it.c)) : q.textOnly ? T('مرة واحدة') : '';
            q.ctr = -1;
            $('plCtr').className = q.textOnly && it.c > 1 ? '' : 'off';    // counter: c, c-1 .. 1 over the page
            if (q.textOnly && it.c > 1) P.ctrShow(it.c);
            $('plNote').textContent = q.textOnly ? it.w || '' : '';
            paintWords($('plText'), q.words, -1, ayahMark(it));
            P.showTr(q);
            P.fitText();
            q.seq = (q.seq || 0) + 1;
            var my = q.seq;
            if (q.wa && it.file) { if (!q.sched || !q.sched[q.i]) P.waGo(q); return; }      // started by the audio clock
            if (!it.file) { P.txtStart(q, it.secs || C.textSecs(it.text)); return; }          // text only: by its length (and times)
            var nx = q.next;
            q.next = null;
            if (nx && nx.i === q.i && nx.el.src === nx.src) { P.qGo(nx.el, nx.src, true); return; }   // already waiting in the other player
            P.qFetch(q, q.i, function (src) { if (P.q === q && q.seq === my) P.qGo(null, src, false); });
        },

        /** An item without sound stays secs on the screen (pausable), then the next one. */
        txtStart: function (q, secs) {
            q.txt = {d: secs, left: secs * 1000, at: 0, seq: q.seq};
            P.txtRun(q);
        },
        txtRun: function (q) {
            var t = q.txt;
            if (!t || t.seq !== q.seq) return;
            clearTimeout(t.to); clearInterval(t.iv);
            P.txtShow(q);
            if (q.paused) return;
            t.at = Date.now();
            t.to = setTimeout(function () { if (P.q === q && q.txt === t) { P.txtStop(q); P.qNext(); } }, t.left);
            t.iv = setInterval(function () { if (P.q === q && q.txt === t) P.txtShow(q); else clearInterval(t.iv); }, 500);
        },
        txtShow: function (q) {
            var t = q.txt, gone = t.d * 1000 - t.left + (q.paused || !t.at ? 0 : Date.now() - t.at);
            P.qProgress(t.d, Math.min(t.d, gone / 1000));
        },
        txtPause: function (q) {
            var t = q.txt;
            if (!t) return;
            clearTimeout(t.to); clearInterval(t.iv);
            if (q.paused && t.at) { t.left = Math.max(300, t.left - (Date.now() - t.at)); t.at = 0; P.txtShow(q); }
            else if (!q.paused) P.txtRun(q);
        },
        txtStop: function (q) {
            if (q && q.txt) { clearTimeout(q.txt.to); clearInterval(q.txt.iv); q.txt = null; }
        },

        // ---------------------------------------------------------------- Quran through Web Audio
        /** Clip of ayah i (downloads it once; tries the other folders like the <audio> path). cb(clip or null, true = no network) */
        waLoad: function (q, i, cb) {
            if (!q.items[i] || !q.items[i].file) { cb(null); return; }
            if (q.bufs[i]) { cb(q.bufs[i]); return; }
            if (q.wait[i]) { q.wait[i].push(cb); return; }
            var mine = q.wait[i] = [cb], sec = i === q.i ? q.seek || 0 : 0;
            var list = P.qUrls(q, i), k = 0;
            var done = function (c, net) {
                if (q.wait[i] !== mine) { WA.drop(c); return; }              // given up by the watchdog: a new load runs
                if (c) q.bufs[i] = c;
                q.netAt = net ? Date.now() : 0;
                delete q.wait[i];
                mine.forEach(function (f) { f(c, net); });
            };
            var next = function () {
                if (P.q !== q) return;
                if (k >= list.length) { done(null); return; }
                var u = list[k++];
                mine.c = WA.clip(u, sec, function (c, status) {
                    if (P.q !== q) { WA.drop(c); return; }
                    if (!c && status === 0 && q.waOn) { done(null, true); return; }      // it played until now: the network, not the file
                    if (!c) { next(); return; }
                    if (k > 1) {
                        var bi = q.bases.indexOf(u.slice(0, u.length - q.items[i].file.length));
                        if (bi > q.base) { q.base = bi; P.qBase(q); }
                    }
                    done(c);
                });
            };
            next();
        },

        /** Let go of the ayahs in memory and on their way outside from..to (to < from = all of them). */
        waClear: function (q, from, to) {
            var i;
            for (i in q.bufs) if (q.bufs.hasOwnProperty(i) && (+i < from || +i > to || q.bufs[i].used)) { WA.drop(q.bufs[i]); delete q.bufs[i]; }
            for (i in q.wait) if (q.wait.hasOwnProperty(i) && (+i < from || +i > to)) { WA.drop(q.wait[i].c); delete q.wait[i]; }
        },

        /** Schedule ayah i on the audio clock at `when` (0 = now); the end of the ayah is cut by q_join ms. */
        waStart: function (q, i, when) {
            q.req[i] = 1;
            var g = q.gen;
            P.waLoad(q, i, function (c, net) {
                if (P.q !== q || !q.wa || q.gen !== g) return;
                var t = Math.max(WA.ctx.currentTime + 0.03, when || 0);
                if (!c) {
                    if (net) { q.req[i] = 0; return; }                       // waTick asks again
                    if (!q.waOn) { P.waFallback(q, 'first ayah did not load'); return; }
                    Log.info('QURAN', 'no sound for ayah ' + (q.items[i].n || 0) + ', skipped');
                    q.sched[i] = {t: t, d: 0.5, full: 0.5, done: true};
                    if (i + 1 < q.items.length) P.waStart(q, i + 1, t + 0.5); else q.endAt = t + 0.5;
                    return;
                }
                q.sched[i] = {t: t - c.at, d: c.full - c.at, full: c.full, end: t, done: false};
                P.waPart(q, i);
                if (!q.waOn) { q.waOn = true; Log.info('QURAN', 'web audio: gapless'); }
            });
        },

        /** Put the next part of ayah i (decoded) on the clock, exactly where the sound scheduled so far ends. */
        waPart: function (q, i) {
            var c = q.bufs[i], sc = q.sched[i], ctx = WA.ctx, x = c.buf[c.k], last = c.k === c.n - 1;
            var late = ctx.currentTime + 0.03 - sc.end;
            if (late > 0) { sc.t += late; sc.end += late; }                  // it came too late: the rest moves on by as much
            var cut = last && i + 1 < q.items.length ? Math.max(0, Math.min(800, Store.get('q_join'))) / 1000 : 0;
            var len = Math.max(0.2, x.len - cut), src = ctx.createBufferSource();
            src.buffer = x.b;
            src.connect(WA.gain);
            src.start(sc.end, x.off);
            src._i = i;
            src._x = x;
            src._end = sc.end + len + (last ? 0.015 : WA.FADE);
            try { src.stop(src._end); } catch (e) { /* older engines */ }
            q.srcs.push(src);
            sc.end += len;
            sc.used = true;
            delete c.buf[c.k];                                               // from here on only the source holds it
            c.k++;
            c.used = true;
            if (!last) return;
            sc.done = true;
            sc.d = sc.end - sc.t;
            c.raw = null;
            if (i + 1 >= q.items.length) q.endAt = sc.end;
        },

        /** Start (or restart after Next / Back) the reading at q.i through Web Audio. */
        waGo: function (q) {
            P.waStopSrc(q);
            q.sched = {}; q.req = {}; q.bufs = q.bufs || {}; q.wait = q.wait || {}; q.pre = {}; q.endAt = 0;
            P.waClear(q, q.i, q.i + 2);                                       // skipped ayahs: their downloads stop, their memory is free
            q.gen = (q.gen || 0) + 1;
            q.partBusy = 0; q.partBad = 0; q.netFrom = 0;
            WA.gain.gain.value = 1;
            if (WA.ctx.resume && WA.ctx.state === 'suspended' && !q.paused) WA.ctx.resume();
            var g = q.gen, first = q.i, go = false;
            // Next / Back pressed quickly, on the way to a far ayah: only the ayah where the presses stop is loaded. (Before
            // 1.23.2 each one was, and going through al-Baqarah to its last ayah took four times the memory of the reading.)
            q.hold = !!q.goAt && Date.now() - q.goAt < 700;
            q.goAt = Date.now();
            var load = function () {
                if (P.q !== q || !q.wa || q.gen !== g) return;
                q.hold = false;
                // The first ayah waits (up to 6 s) for the next one, so a short Bismillah is not followed by a pause
                var begin = function () { if (go || P.q !== q || q.gen !== g) return; go = true; P.waStart(q, first, 0); };
                P.waLoad(q, first, function (c) {
                    if (!c || c.n > 1 || first + 1 >= q.items.length) begin();
                    else P.waLoad(q, first + 1, begin);
                });
                later(begin, 6000);
                later(function () { if (P.q === q && q.wa && !q.waOn && q.i === first) P.waFallback(q, 'no sound after 20 s'); }, 20000);
            };
            if (q.hold) later(load, 450); else load();
            if (!q.waTimer) q.waTimer = setInterval(function () { P.waTick(q); }, 200);
        },

        /** Clock tick: which ayah is sounding, its words and the bar; asks for the next part / ayah in time. */
        waTick: function (q) {
            if (P.q !== q || !q.wa) { clearInterval(q.waTimer); return; }
            var now = WA.ctx.currentTime, c = q.i, net = q.netAt && Date.now() - q.netAt < 4000;
            while (q.sched[c + 1] && now >= q.sched[c + 1].t) c++;
            if (c !== q.i) { q.i = c; q.seek = 0; P.qPlay(); }
            var sc = q.sched[q.i];
            if (!sc) {                                               // waiting for this ayah: not forever
                if (q.paused || !q.waOn || q.hold) { q.wNoSc = 0; return; }
                if (!q.req[q.i] && !net) P.waStart(q, q.i, 0);        // the network failed on it: once more
                if (P.netWait(q, !!q.netAt)) return;
                if (!q.wNoSc) q.wNoSc = Date.now();
                else if (Date.now() - q.wNoSc > 15000) { q.wNoSc = 0; P.waFallback(q, 'ayah ' + ((q.items[q.i] || {}).n || 0) + ' not ready after 15 s'); }
                return;
            }
            q.wNoSc = 0;
            if (!sc.done) P.waMore(q, q.i, now);                     // next part of this ayah
            else if (q.i + 1 < q.items.length && !q.req[q.i + 1] && !net) P.waStart(q, q.i + 1, sc.t + sc.d);   // next ayah, on the second
            for (var a = 1; a < 3; a++) {                            // the next two wait in memory (each only its first part decoded)
                if (q.i + a >= q.items.length || q.bufs[q.i + a] || q.pre[q.i + a] || net || now < sc.t) continue;
                q.pre[q.i + a] = 1;
                P.waPre(q, q.i + a);
            }
            for (var j in q.bufs) if (q.bufs.hasOwnProperty(j) && +j < q.i) { WA.drop(q.bufs[j]); delete q.bufs[j]; }
            // every played piece is let go at once (1.9.6 kept them all and the TV ran out of memory)
            q.srcs = q.srcs.filter(function (x) {
                if (now < x._end + 0.3) return true;
                try { x.disconnect(); } catch (e) { /* ignore */ }
                try { x.buffer = null; } catch (e) { /* older engines keep it until the source is collected */ }
                WA.give(x._x);                                       // the next part is written into it
                return false;
            });
            if (P.waWatch(q, now, sc)) return;
            P.qProgress(sc.full, Math.max(0, Math.min(sc.full, now - sc.t)));
            if (q.endAt && now >= q.endAt) { clearInterval(q.waTimer); q.waTimer = 0; q.i = q.items.length; P.qPlay(); }
        },

        /** Ayah i in memory ahead of its turn; after a network failure waTick asks again. */
        waPre: function (q, i) { P.waLoad(q, i, function (c, net) { if (net) q.pre[i] = 0; }); },

        /** Decode the next part of the ayah that is sounding, while the part before it plays. */
        waMore: function (q, i, now) {
            var c = q.bufs[i], sc = q.sched[i], g = q.gen;
            if (!c || q.partBusy || now < sc.end - WA.PART) return;
            q.partBusy = 1;
            WA.part(c, c.k, function (ok) {
                if (P.q !== q || !q.wa || q.gen !== g) return;
                q.partBusy = 0;
                if (ok) { q.partBad = 0; P.waPart(q, i); return; }
                if (++q.partBad < 3) return;                         // the next tick tries again
                q.seek = sc.end - sc.t;
                P.waFallback(q, 'part ' + (c.k + 1) + ' of ayah ' + (q.items[i].n || 0) + ' cannot be decoded');
            }, true);
        },

        /**
         * The reading must move on. Clock frozen (TV took the audio output) or the next ayah / part never ready (download /
         * decode hung) -> start again from where it is; a second time on the same ayah -> the <audio> player.
         * true = handled, stop this tick.
         */
        waWatch: function (q, now, sc) {
            var wall = Date.now(), over = now - sc.end;              // s of silence since the last scheduled sound
            if (q.paused) { q.wClock = now; q.wAt = wall; return false; }
            if (P.netWait(q, !!q.netAt && sc.done && over > 1)) return true;
            if (q.wClock !== now) { q.wClock = now; q.wAt = wall; }
            var why = '', at = q.i, sec = Math.max(0, Math.min(now, sc.end) - sc.t);
            if (wall - q.wAt > 8000) {
                why = 'audio clock stopped at ' + now.toFixed(1) + ' (' + WA.ctx.state + ')';
                if (WA.ctx.resume && !q.wResumed) { q.wResumed = true; q.wAt = wall; WA.ctx.resume(); Log.info('QURAN', why + ' -> resume'); return false; }
            } else if (!sc.done && over > 6) {
                why = 'part ' + (q.bufs[q.i] ? q.bufs[q.i].k + 1 : 0) + ' of ayah ' + (q.items[q.i].n || 0) + ' not ready ' + Math.round(over) + ' s after the previous one ended';
            } else if (sc.done && q.i + 1 < q.items.length && !q.sched[q.i + 1] && over > 6) {
                why = 'ayah ' + (q.items[q.i + 1].n || 0) + ' not ready ' + Math.round(over) + ' s after the previous one ended';
            }
            if (!why) return false;
            if (sc.done && over > 0) { at = Math.min(q.i + 1, q.items.length - 1); sec = 0; }
            q.wResumed = false;
            q.wAt = wall;
            q.stalls = q.stallAt === at ? (q.stalls || 0) + 1 : 1;
            q.stallAt = at;
            q.seek = sec;
            if (q.stalls >= 2) { q.i = at; P.waFallback(q, why + ', again'); return true; }
            Log.info('QURAN', why + ' -> again from ayah ' + ((q.items[at] || {}).n || 0));
            P.waClear(q, 1, 0);
            q.i = at;
            q.sched = null;
            P.qPlay();
            return true;
        },

        /**
         * No network and nothing left to play: say so and wait, the reading goes on by itself at the same ayah. (Before
         * 1.14.0 every ayah that did not load was skipped, so a short drop could run through the rest of the surah.)
         * After 15 minutes it ends, not as a finished reading. true = waiting.
         */
        netWait: function (q, down) {
            if (!down) { q.netFrom = 0; return false; }
            if (!q.netFrom) { q.netFrom = Date.now(); Log.info('QURAN', 'no network, waiting at ayah ' + ((q.items[q.i] || {}).n || 0)); }
            q.wAt = Date.now();
            if (Date.now() - q.netFrom > 15 * 60000) {
                Log.info('QURAN', 'no network for 15 min, reading ended');
                P.stop(false);
                App.afterEvent(false);
                UI.bubble(T('توقفت القراءة: لا يوجد اتصال بالإنترنت'), 8000);
                return true;
            }
            $('plInfo')._n = null;
            $('plInfo').textContent = T('لا يوجد اتصال بالإنترنت — تكمل القراءة من نفس الآية حين يعود');
            return true;
        },

        waStopSrc: function (q) {
            (q.srcs || []).forEach(function (x) { try { x.stop(0); } catch (e) { /* already stopped */ } try { x.disconnect(); } catch (e) { /* ignore */ }
                setTimeout(function () { WA.give(x._x); }, 300);     // the sound card may still be on its last samples
            });
            q.srcs = [];
        },

        /** Web Audio failed here: the same reading goes on with the <audio> player (at q.seek seconds of the ayah). */
        waFallback: function (q, why) {
            Log.info('QURAN', 'web audio off (' + why + ') -> audio element');
            P.waStopSrc(q);
            clearInterval(q.waTimer); q.waTimer = 0;
            P.waClear(q, 1, 0);
            q.wa = false; q.sched = null; q.bufs = {}; q.wait = {}; q.netFrom = 0;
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
                q.rname = T('مشاري العفاسي (تعذّر صوت {0})', q.rname0);
                $('plMeta').textContent = P.quranMeta(q);
                UI.bubble(T('تعذّر تحميل صوت {0} — تكمل القراءة بصوت مشاري العفاسي', q.rname0), 6000);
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
            el.volume = 1;
            var moved = Date.now(), lastT = -1, sec = q.seek || 0;         // sec: the ayah goes on from there
            q.seek = 0;
            el.ontimeupdate = function () {
                if (P.q !== q || q.el !== el) return;
                if (el.currentTime !== lastT) { lastT = el.currentTime; moved = Date.now(); }
                P.qProgress(); P.qJoin(q, el, my);
            };
            // a stream that stops in the middle (no error, no end): after 25 s without moving, the next ayah
            var guard = setInterval(function () {
                if (P.q !== q || q.seq !== my || q.el !== el) { clearInterval(guard); return; }
                if (q.paused || lastT < 0 || el.ended) { moved = Date.now(); return; }
                if (Date.now() - moved > 25000) {
                    clearInterval(guard);
                    Log.info('QURAN', 'audio stopped at ' + Math.round(lastT) + ' s of ayah ' + ((q.items[q.i] || {}).n || 0));
                    el.onended = null;
                    P.netCheck(q, my, lastT, P.qNext);
                }
            }, 2000);
            timers.push(guard);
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
                if (P.q !== q || q.seq !== my) return;
                if (sec > 1) try { el.currentTime = sec; } catch (e) { /* from the start of the ayah then */ }
                q.netFrom = 0;
                P.qPrep(q);
            };
            el.onerror = function () {
                if (P.q !== q || q.el !== el || q.seq !== my) return;
                el.onerror = null;
                P.netCheck(q, my, Math.max(sec, lastT), failed);
            };
            var failed = function () {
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

        /** <audio> failed in the Quran: is it the file (-> go) or the network (-> wait, then the same ayah again from sec)? */
        netCheck: function (q, my, sec, go) {
            if (q.kind !== 'quran') { go(); return; }
            WA.fetch('https://everyayah.com/data/Alafasy_128kbps/001001.mp3?' + Date.now(), function (ab, status) {
                if (P.q !== q || q.seq !== my || q.paused) { if (P.q === q && q.seq === my) later(function () { P.netCheck(q, my, sec, go); }, 5000); return; }
                if (status !== 0) {
                    if (!q.netFrom) { go(); return; }
                    q.netFrom = 0;
                    q.seek = sec;
                    P.qPlay();                                        // back: the same ayah again
                    return;
                }
                if (P.netWait(q, true) && P.q === q) later(function () { P.netCheck(q, my, sec, go); }, 5000);
            });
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

        qNext: function () { var q = P.q; if (!q) return; q.i++; q.seek = 0; if (q.wa) q.sched = null; P.qPlay(); },
        qPrev: function () { var q = P.q; if (!q) return; q.i = Math.max(0, q.i - 1); q.seek = 0; if (q.wa) q.sched = null; P.qPlay(); },

        qProgress: function (wDur, wPos) {
            var q = P.q;
            if (!q || !q.items[q.i]) return;
            var el = q.el || aMain, it = q.items[q.i];
            var dur = wDur !== undefined ? wDur : el.duration || 0, pos = wPos !== undefined ? wPos : el.currentTime || 0;
            if (!isFinite(dur)) dur = 0;
            var f = dur ? Math.min(1, pos / dur) : 0;
            var n = q.items.length, info, sp = '|';                  // UI.setRuns draws "|" as a spaced dot
            // reading time: lengths heard so far, the rest estimated from their letters (no time per ayah on the screen)
            if (!q.lens) q.lens = [];
            if (!q.lets) q.lets = q.items.map(function (x) { return C.letters(x.text); });
            if (dur) { q.lens[q.i] = dur * q.reps; P.keepPlace(q, pos); }
            var e = C.readEst(q.lens, q.lets, q.i, (q.rep - 1) * dur + pos), ap = e.exact ? '' : '≈ ';
            var frac = e.total ? Math.min(1, e.done / e.total) : 0;
            if (q.kind === 'azkar') {
                var c = it.c;
                info = T('الذكر {0} من {1}', q.i + 1, n);
                if (c > 1 && !q.textOnly) {
                    info = [info, T('التكرار {0} من {1}', q.rep, q.reps)].join(sp);
                    if (c > q.reps) info = info.concat('  ', T('(يُقال {0} مرة)', c));
                }
            } else {
                var part = q.from > 1 || q.to < q.all, len = ap + C.hms(e.total);
                info = [it.n ? T('الآية {0} من {1}', it.n, q.all || q.total) : T('البسملة'), T('مضى {0}', C.hms(e.done)),
                    T('بقي {0}{1}', ap, C.hms(e.total - e.done)), part ? T('زمن القراءة {0}', len) : T('زمن السورة {0}', len)].join(sp);
            }
            $('plFill').style.width = (frac * 100).toFixed(1) + '%';
            $('plKnob').style[I18N.rtl() ? 'right' : 'left'] = (frac * 100).toFixed(2) + '%';
            UI.setNum($('plT0'), '-' + C.hms(e.total - e.done));          // start of the bar: time left, counting down
            UI.setNum($('plKT'), C.hms(e.done));                          // on the marker: time reached
            UI.setNum($('plT1'), C.hms(e.done));                          // end of the bar: time elapsed, counting up
            UI.setRuns($('plInfo'), info);
            if (q.textOnly && it.c > 1 && dur) P.ctrShow(Math.max(1, it.c - Math.floor(pos * it.c / dur)));
            if (q.paused) { q.pauseHint = true; $('plHint').textContent = T('متوقف مؤقتاً — OK للمتابعة'); }
            else if (q.pauseHint) { q.pauseHint = false; $('plHint').textContent = q.hint || ''; }
            if (!it.file) return;
            var cur = f <= 0.02 ? -1 : C.wordAt(q.words, Math.min(1, f / 0.97));
            if (cur !== q.wordShown) { stepWords($('plText'), q.wordShown, cur); q.wordShown = cur; }
        },

        /** The dhikr counter: how many times are left (Western digits, fixed width), with a short pulse on each change. */
        ctrShow: function (n) {
            var q = P.q, el = $('plCtrN');
            if (!q || q.ctr === n) return;
            q.ctr = n;
            UI.setNum(el, String(n));
            var r = $('plCtr');
            r.classList.remove('tick');
            void r.offsetWidth;
            r.classList.add('tick');
        },

        togglePause: function () {
            var q = P.q;
            if (!q) return;
            q.paused = !q.paused;
            if (q.paused && q.guardAt) { q.guardAt = 0; TV.guard(false); }
            if (q.txt) { P.txtPause(q); return; }
            if (q.wa && q.sched) {
                if (WA.ctx.suspend) { if (q.paused) WA.ctx.suspend(); else WA.ctx.resume(); }
                else if (q.paused) { P.waStopSrc(q); q.sched = null; } else P.waGo(q);
                P.qProgress(q.sched && q.sched[q.i] ? q.sched[q.i].full : undefined, q.sched && q.sched[q.i] ? Math.max(0, WA.ctx.currentTime - q.sched[q.i].t) : undefined);
                return;
            }
            var el = q.el || aMain;
            if (q.paused) el.pause(); else el.play();
            P.qProgress();
        },

        // ---------------------------------------------------------------- end / stop
        finish: function (ret) {
            App.afterEvent(ret, true, P.ev, P.evTest);
        },

        /** A khatma reading goes on with its next surah: the sound of this one is over, the screen and the TV volume stay. */
        surahEnd: function () {
            clearTimers();
            stopAudio(aMain); stopAudio(aDua);
            if (P.q && P.q.bufs) { P.waStopSrc(P.q); P.waClear(P.q, 1, 0); }          // its sound memory serves the next surah
            if (P.q) clearInterval(P.q.waTimer);
            P.txtStop(P.q);
        },

        /** A khatma reading is on. */
        khatma: function () { return !!(P.q && P.q.item && P.q.item.kh); },

        /** Stop whatever runs. userBack = the viewer pressed Back. */
        stop: function (natural, keepMain) {
            var m = P.mode;
            clearTimers();
            clearTimeout(P.iqTimer);
            if (!keepMain) { stopAudio(aMain); P.prep = null; }
            stopAudio(aDua);
            if (P.q && P.q.bufs) { P.waStopSrc(P.q); P.waClear(P.q, 1, 0); clearInterval(P.q.waTimer); setTimeout(function () { if (!P.q) WA.pool = []; }, 1000); }
            P.txtStop(P.q);
            if (WA.ctx && WA.ctx.suspend && WA.ctx.state === 'running') WA.ctx.suspend();      // idle: free the TV's audio output
            ['ann', 'dua', 'iq', 'player'].forEach(function (id) { UI.show($(id), false); });
            if (P.q && P.q.kind === 'quran') { Store.cachePut('reading', null); if (P.q.guardAt) TV.guard(false); }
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
                if (code === (I18N.rtl() ? K.LEFT : K.RIGHT)) { P.qNext(); return true; }     // forward = the reading direction
                if (code === K.LEFT || code === K.RIGHT) { P.qPrev(); return true; }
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
