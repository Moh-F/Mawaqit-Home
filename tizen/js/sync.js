/* Mawaqit Home TV - settings sync and phone remote through the private GitHub repository the Android app uses.
 * Copyright (c) 2026 Moh-F. All rights reserved.
 *
 *   sync/settings.json  {rev, by, name, at, settings{...}}  - written by every device and by the web panel
 *   sync/cmds.json      {cmds:[{id, t, to, arg, k, v}]}     - written by the web panel (docs/remote), run by devices
 *
 * Same protocol as RemoteSync.java. The TV only reads and writes the keys both apps understand the same way
 * (or keys only the TV uses, which Android stores and ignores). Device-bound keys (sizes, positions, TV volume,
 * Back behaviour, favourite apps) never leave the TV. A Tizen web app cannot listen on the local network, so the
 * phone reaches the TV through this repository: commands arrive within about a minute, from anywhere.
 *
 * Pairing without typing a token on the remote: the TV shows a QR code with the panel link and a fresh key in the
 * #fragment; the panel encrypts {repo, tok} with it (AES-256-GCM) and drops it into the dashboard relay, where only
 * the TV can read it (the relay deletes it on first read and after 15 minutes anyway).
 */
(function (root) {
    'use strict';

    var API = 'https://api.github.com/repos/';
    var RELAY = 'https://apps-dashboard.moh-online83.workers.dev/v1/relay/';
    var PANEL = 'https://moh-f.github.io/Mawaqit-Home/remote/';
    var MOSQUE = 'https://moh-f.github.io/Mawaqit-Home/mosque/';
    var POLL_MS = 60000;

    // ---------------------------------------------------------------- which keys travel, and how

    /** Never synced: this TV only, or the same key name means something else on Android. */
    var LOCAL = {
        bg_mode: 1,          // Android: int background mode; TV: 'own' / 'live'
        w_city: 1,           // Android: boolean; TV: city name
        cd_events: 1,        // Android stores a JSON string in another shape
        quran_items: 1,      // idem
        kh_on: 1, kh_days: 1, kh_start: 1, kh_pos: 1, kh_ram: 1, kh_times: 1, kh_catch: 1, kh_r: 1, kh_v: 1, kh_rep: 1, kh_done: 1, kh_last: 1,    // each device reads its own khatma
        ui_size: 1, reload_h: 1, auto_refresh: 1, fav_apps: 1, sounds_click: 1, back_stay: 1, ota_auto: 1, lang: 1,
        stats: 1,
        adhan_tv_vol: 1, adhan_tv_vol_fajr: 1, ann_snd: 1,    // TV volume levels: this TV's own scale (Android uses adhan_vol %)
        azk_after_on: 1, azk_after_mask: 1, pre_shape: 1, pre_size: 1, q_bg: 1,
        q_tr: 1, q_tr_lang: 1, q_tr_name: 1, q_tr_size: 1,
        adhan_autoopen: 1, autoopen_secs: 1, q_open_secs: 1, alarm_test_at: 1, ntf_before: 1, ntf_at: 1, watchdog: 1, q_now_s: 1, q_join: 1, q_wa: 1,
        pos_clock: 1, pos_weather: 1, pos_cd: 1, pos_moon: 1, pos_pre: 1,
        theme_mode: 1, ring_on: 1, font_names: 1, font_digits: 1, anim_on: 1, menu_side: 1, strip_side: 1, azk_after_qul3: 1,    // look of this TV (1.5.0)
        after_adhan: 1, after_iqama: 1, after_quran: 1, after_azkar: 1, after_sleep: 1,         // installed apps differ per device
        after_adhan_app: 1, after_iqama_app: 1, after_quran_app: 1, after_azkar_app: 1, after_sleep_app: 1,
        b_side: 1, photo_on: 1, photo_src: 1, photo_min: 1, photo_dim: 1, photo_links: 1   // board layout and photos (1.4.0)
    };
    /** TV key -> key in settings.json (Android names the per-prayer adhan sounds adhan_p_N). */
    var RENAME = {adhan_p1: 'adhan_p_1', adhan_p2: 'adhan_p_2', adhan_p3: 'adhan_p_3', adhan_p4: 'adhan_p_4'};
    var SOUND = {adhan_url: 1, adhan_fajr_url: 1, adhan_fri_url: 1, adhan_dua_url: 1, adhan_p1: 1, adhan_p2: 1, adhan_p3: 1, adhan_p4: 1};
    var BACK = {};
    for (var rk in RENAME) if (RENAME.hasOwnProperty(rk)) BACK[RENAME[rk]] = rk;

    function shared(defaults) {
        var out = [];
        for (var k in defaults) if (defaults.hasOwnProperty(k) && !LOCAL[k] && k.indexOf('mig_') !== 0) out.push(k);
        return out;
    }

    function remoteKey(k) { return RENAME[k] || k; }
    function localKey(rk) { return BACK[rk] || rk; }

    /** Android writes its built-in sounds as "lib://File_Name.mp3" (characters outside [A-Za-z0-9._-] become _). */
    function libName(n) { return String(n).replace(/[^A-Za-z0-9._-]/g, '_'); }

    function catalogNames() {
        var D = root.MHData || {}, out = [];
        (D.ADHAN_CATALOG || []).concat(D.DUA_CATALOG || []).forEach(function (c) { out.push(c[0]); });
        for (var b in (D.BUNDLED || {})) if (D.BUNDLED.hasOwnProperty(b)) out.push(b);
        return out;
    }

    /** A value from settings.json in TV form, or undefined when the TV cannot use it. */
    function fromRemote(k, v, def) {
        if (k === 'url') return typeof v === 'string' && /^https:\/\//.test(v) ? v : undefined;   // never takes the mosque away
        if (SOUND[k]) {
            if (typeof v !== 'string') return undefined;
            if (v === '' || /^https:\/\//.test(v)) return v;
            var m = /^lib:\/\/(.+)$/.exec(v);
            if (!m) return undefined;                                  // a file that lives on one Android device
            var names = catalogNames();
            for (var i = 0; i < names.length; i++) if (libName(names[i]) === m[1]) return names[i];
            return undefined;
        }
        return typeOk(def, v) ? v : undefined;
    }

    /** A TV value in settings.json form, or undefined when it should not travel. */
    function toRemote(k, v) {
        if (k === 'url' && !v) return undefined;                       // no mosque chosen here: nothing to tell the others
        if (SOUND[k]) {
            if (typeof v !== 'string') return undefined;
            if (v === '' || /^https?:\/\//.test(v)) return v;
            return 'lib://' + libName(v);
        }
        return v;
    }

    function typeOk(def, v) {
        if (def === null || def === undefined) return v === null || typeof v === 'number';
        if (typeof def === 'number') return typeof v === 'number' && isFinite(v) && (Math.floor(def) !== def || Math.floor(v) === v);
        if (typeof def === 'boolean') return typeof v === 'boolean';
        if (typeof def === 'string') return typeof v === 'string';
        return false;
    }

    function same(a, b) { return JSON.stringify(a) === JSON.stringify(b); }

    /** Remote settings -> {key: value} the TV should change (only keys that differ). */
    function incoming(remote, defaults, get) {
        var out = {};
        shared(defaults).forEach(function (k) {
            var rk = remoteKey(k);
            if (!remote || !remote.hasOwnProperty(rk)) return;
            var v = fromRemote(k, remote[rk], defaults[k]);
            if (v !== undefined && !same(v, get(k))) out[k] = v;
        });
        return out;
    }

    /**
     * The document to write: everything already in settings.json (Android's keys stay untouched) plus the TV's
     * shared values. A key Android already holds with another JSON type is left alone, so Android never reads a
     * boolean where it stored a number.
     */
    function outgoing(remote, defaults, get) {
        var out = {}, k;
        for (k in (remote || {})) if (remote.hasOwnProperty(k)) out[k] = remote[k];
        shared(defaults).forEach(function (key) {
            var rk = remoteKey(key), v = toRemote(key, get(key));
            if (v === undefined) return;
            if (out.hasOwnProperty(rk) && out[rk] !== null && v !== null && typeof out[rk] !== typeof v) return;
            out[rk] = v;
        });
        return out;
    }

    /** What the TV shares right now (to notice its own changes). */
    function fingerprint(defaults, get) {
        var o = {};
        shared(defaults).forEach(function (k) { o[k] = get(k); });
        return JSON.stringify(o);
    }

    /** New commands for this device: [{...}], and the highest id seen. */
    function newCommands(cmds, last, me, now) {
        var max = last, run = [];
        (cmds || []).forEach(function (c) {
            var id = +c.id || 0;
            if (last < 0) { max = Math.max(max, id); return; }       // first run: never replay old commands
            if (id <= last) return;
            max = Math.max(max, id);
            var to = c.to || '*';
            if (to !== '*' && me.indexOf(to) < 0) return;
            if (now - id > 15 * 60000) return;                          // too old to still make sense
            run.push(c);
        });
        return {run: run, max: max};
    }

    // ---------------------------------------------------------------- base64 / utf-8
    function b64enc(s) { return root.btoa(unescape(encodeURIComponent(s))); }
    function b64dec(s) { return decodeURIComponent(escape(root.atob(String(s).replace(/\s/g, '')))); }
    function b64url(bytes) {
        return MHCrypto.toBase64(bytes).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
    }
    function hex(bytes) { return bytes.map(function (b) { return ('0' + b.toString(16)).slice(-2); }).join(''); }

    // ---------------------------------------------------------------- state on the TV (outside the settings snapshot)
    function cfg() { return Store.cacheGet('sync') || {}; }
    function saveCfg(c) { Store.cachePut('sync', c); }
    function deviceId() {
        var c = cfg();
        if (!c.id) { c.id = hex(MHCrypto.random(4)); saveCfg(c); }
        return c.id;
    }
    function deviceName() { var c = cfg(); return c.name || TV.deviceName(); }
    function configured() { var c = cfg(); return !!(c.on && /^[\w.-]+\/[\w.-]+$/.test(c.repo || '') && c.tok); }

    // ---------------------------------------------------------------- HTTP
    function req(method, url, body, headers, ok, fail) {
        var x = new XMLHttpRequest(), done = false;
        x.open(method, url, true);
        x.timeout = 25000;
        for (var h in (headers || {})) if (headers.hasOwnProperty(h)) x.setRequestHeader(h, headers[h]);
        x.onreadystatechange = function () {
            if (x.readyState !== 4 || done) return;
            done = true;
            ok(x.status, x.responseText);
        };
        x.ontimeout = function () { if (!done) { done = true; fail(new Error(I18N.key('انتهت المهلة'))); } };
        x.onerror = function () { if (!done) { done = true; fail(new Error(I18N.key('لا اتصال'))); } };
        try { x.send(body || null); } catch (e) { done = true; fail(e); }
    }

    function gh(method, path, body, ok, fail) {
        var c = cfg();
        req(method, API + c.repo + '/contents/' + path + (method === 'GET' ? '?t=' + Date.now() : ''),
            body ? JSON.stringify(body) : null,
            {'Authorization': 'Bearer ' + c.tok, 'Accept': 'application/vnd.github+json', 'Content-Type': 'application/json'},
            function (code, text) {
                if (code === 401 || code === 403) { fail(new Error(T('المفتاح مرفوض ({0})', code))); return; }
                var o = null;
                try { o = text ? JSON.parse(text) : null; } catch (e) { /* not JSON */ }
                ok(code, o);
            }, fail);
    }

    // ---------------------------------------------------------------- one round
    var S = {status: '—', busy: false, sha: null, timer: 0};

    function stamp() { var d = new Date(); return MHCore.pad2(d.getHours()) + ':' + MHCore.pad2(d.getMinutes()); }

    function round(done) {
        done = done || function () {};
        if (!configured()) { S.status = cfg().repo ? T('متوقفة') : T('غير مربوطة'); done(); return; }
        if (S.busy) { done(); return; }
        S.busy = true;
        var fail = function (e) { S.busy = false; S.status = '✗ ' + T(e && e.message || e); Log.info('SYNC', 'round failed: ' + S.status); done(); };
        pullSettings(function () {
            pullCmds(function () {
                pushIfChanged(function () {
                    S.busy = false;
                    S.status = '✓ ' + stamp() + ' (rev ' + (cfg().rev || 0) + ')';
                    done();
                }, fail);
            }, fail);
        }, fail);
    }

    function pullSettings(next, fail) {
        gh('GET', 'sync/settings.json', null, function (code, o) {
            if (code === 404) { S.sha = null; S.remote = {}; next(); return; }
            if (code !== 200 || !o) { fail(new Error('HTTP ' + code)); return; }
            S.sha = o.sha;
            var doc;
            try { doc = JSON.parse(b64dec(o.content)); } catch (e) { fail(e); return; }
            S.remote = doc.settings || {};
            var c = cfg(), rev = +doc.rev || 0, mine = doc.by === deviceId(), first = !(c.rev > 0);
            if (rev > (c.rev || 0) && (!mine || first)) {
                var ch = incoming(S.remote, Store.DEFAULTS, Store.get), n = 0;
                for (var k in ch) if (ch.hasOwnProperty(k)) { Store.set(k, ch[k]); n++; }
                c = cfg();
                c.rev = rev;
                c.hash = fingerprint(Store.DEFAULTS, Store.get);
                saveCfg(c);
                Log.info('SYNC', 'revision ' + rev + ' from ' + (doc.name || doc.by) + ': ' + n + ' change(s)');
                if (n && Sync.onApplied) Sync.onApplied(ch, doc.name || doc.by);
            } else if (rev > (c.rev || 0)) { c.rev = rev; saveCfg(c); }
            next();
        }, fail);
    }

    function pullCmds(next, fail) {
        gh('GET', 'sync/cmds.json', null, function (code, o) {
            if (code === 404) { next(); return; }
            if (code !== 200 || !o) { fail(new Error('HTTP ' + code)); return; }
            var cmds;
            try { cmds = JSON.parse(b64dec(o.content)).cmds; } catch (e) { fail(e); return; }
            var c = cfg(), last = typeof c.cmd === 'number' ? c.cmd : -1;
            var r = newCommands(cmds, last, [deviceId(), deviceName()], Date.now());
            if (r.max !== last) { c.cmd = r.max; saveCfg(c); }
            r.run.forEach(function (cmd) {
                Log.info('SYNC', 'command ' + cmd.t);
                try { if (Sync.onCommand) Sync.onCommand(cmd); } catch (e) { Log.err('SYNC', e); }
            });
            next();
        }, fail);
    }

    function pushIfChanged(next, fail) {
        var c = cfg();
        if (c.recv) { next(); return; }                                  // receive-only TV
        var fp = fingerprint(Store.DEFAULTS, Store.get);
        if (fp === c.hash) { next(); return; }
        if (Date.now() - (c.pushed || 0) < 20000) { next(); return; }   // let a burst of changes settle
        var rev = (c.rev || 0) + 1;
        var doc = {rev: rev, by: deviceId(), name: deviceName(), at: Date.now(), settings: outgoing(S.remote, Store.DEFAULTS, Store.get)};
        var body = {message: 'settings rev ' + rev + ' from ' + deviceName(), content: b64enc(JSON.stringify(doc, null, 1))};
        if (S.sha) body.sha = S.sha;
        gh('PUT', 'sync/settings.json', body, function (code, o) {
            if (code === 200 || code === 201) {
                S.sha = o && o.content && o.content.sha;
                S.remote = doc.settings;
                c = cfg();
                c.rev = rev; c.hash = fp; c.pushed = Date.now();
                saveCfg(c);
                Log.info('SYNC', 'pushed revision ' + rev);
            } else if (code === 409 || code === 422) {
                Log.info('SYNC', 'push conflict, will pull first');
            } else { fail(new Error('HTTP ' + code)); return; }
            next();
        }, fail);
    }

    // ---------------------------------------------------------------- pairing through the phone
    var pair = null;

    /**
     * Shows a page to the phone and waits 15 minutes for its answer through the relay. page = its address up to the
     * code; take(message) returns true when the message was the expected one.
     */
    function waitPhone(page, take, onTimeout) {
        pairStop();
        var id = hex(MHCrypto.random(16)), key = MHCrypto.random(32);
        var p = pair = {id: id, key: key, url: page + id + '.' + b64url(key), until: Date.now() + 15 * 60000, timer: 0};
        var tick = function () {
            if (pair !== p) return;
            if (Date.now() > p.until) { pair = null; if (onTimeout) onTimeout(); return; }
            req('GET', RELAY + p.id + '?_=' + Date.now(), null, {}, function (code, text) {
                if (pair !== p) return;
                if (code === 200 && text) {
                    var msg = null;
                    try {
                        var data = JSON.parse(text).data;
                        msg = JSON.parse(MHCrypto.fromUtf8(MHCrypto.decryptBytes(MHCrypto.fromBase64(data), p.key)));
                    } catch (e) { Log.info('SYNC', 'pairing message unreadable'); }
                    if (msg && take(msg)) return;
                }
                p.timer = setTimeout(tick, 3000);
            }, function () { if (pair === p) p.timer = setTimeout(tick, 6000); });
        };
        p.timer = setTimeout(tick, 1500);
        return p;
    }

    /** Starts a pairing session: {url} for the QR code; done({repo}) when the phone answered. */
    function pairStart(done, onTimeout) {
        return waitPhone(PANEL + '#pair=', function (msg) {
            if (!/^[\w.-]+\/[\w.-]+$/.test(msg.repo || '') || !msg.tok) return false;
            pair = null;
            var c = cfg();
            c.repo = msg.repo; c.tok = msg.tok; c.on = true;
            c.rev = 0; c.hash = ''; c.cmd = -1;                   // join as a new device: take the shared settings first
            saveCfg(c);
            Log.info('SYNC', 'paired with ' + msg.repo);
            Sync.start();
            done({repo: msg.repo});
            return true;
        }, onTimeout);
    }

    /** The mosque's page from the phone: done(address). */
    function mosqueStart(done, onTimeout) {
        return waitPhone(MOSQUE + '#m=', function (msg) {
            var u = root.MHCore.mosqueUrl(msg.mosque);
            if (!u) return false;
            pair = null;
            done(u);
            return true;
        }, onTimeout);
    }

    function pairStop() { if (pair) { clearTimeout(pair.timer); pair = null; } }

    // ---------------------------------------------------------------- public
    var Sync = {
        PANEL: PANEL,
        status: function () { return S.status; },
        configured: configured,
        cfg: function () { var c = cfg(); return {on: !!c.on, repo: c.repo || '', recv: !!c.recv, name: c.name || '', hasTok: !!c.tok, rev: c.rev || 0}; },
        set: function (k, v) {
            var c = cfg();
            c[k] = v;
            if (k === 'repo' || k === 'tok') { c.rev = 0; c.hash = ''; c.cmd = -1; S.sha = null; }
            saveCfg(c);
        },
        forget: function () { saveCfg({id: cfg().id}); S.status = T('غير مربوطة'); Sync.stop(); },
        deviceId: deviceId,
        deviceName: deviceName,
        start: function () {
            Sync.stop();
            if (!configured()) { S.status = cfg().repo ? T('متوقفة') : T('غير مربوطة'); return; }
            var loop = function () { round(function () { S.timer = setTimeout(loop, POLL_MS); }); };
            S.timer = setTimeout(loop, 4000);
        },
        stop: function () { clearTimeout(S.timer); S.timer = 0; },
        now: function (done) { round(done); },
        pairStart: pairStart,
        mosqueStart: mosqueStart,
        pairStop: pairStop,
        pairing: function () { return !!pair; },
        pairUrl: function () { return pair ? pair.url : ''; },
        /** hooks set by app.js: onApplied(changes, from), onCommand(cmd) */
        onApplied: null,
        onCommand: null,
        // pure helpers (unit tests)
        _: {shared: shared, incoming: incoming, outgoing: outgoing, fromRemote: fromRemote, toRemote: toRemote,
            newCommands: newCommands, fingerprint: fingerprint, localKey: localKey, remoteKey: remoteKey, typeOk: typeOk}
    };

    root.Sync = Sync;
})(this);
