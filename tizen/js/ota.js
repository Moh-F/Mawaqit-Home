/*
 * Mawaqit Home TV - update from GitHub without a computer. Copyright (c) 2026 Moh-F. All rights reserved.
 * Every 30 minutes the newest tizen-vX.Y.Z release is looked up. Its tizen-ota-s<shell>.json (page + scripts + CSS) is
 * downloaded, checked and kept in localStorage; the package's loader (shell/boot.js) starts it at the next start. The app
 * restarts into it by itself while nobody uses the TV app and no adhan / reading is near, or at once from "تحديث الآن".
 * A version that only exists for a newer loader (s number) needs one install from the computer: `needsPc`.
 * Only active in the installed package (MH_BOOT from the loader), never in the source folder.
 */
(function (root) {
    'use strict';
    var REPO = 'Moh-F/Mawaqit-Home';
    var CHECK_MS = 30 * 60000, FIRST_MS = 90000, CONFIRM_MS = 15000;
    var KEYS = ['mhota.meta', 'mhota.js', 'mhota.css', 'mhota.html', 'mhota.try'];
    var boot = root.MH_BOOT || null;
    var LS = null;
    try { LS = root.localStorage; } catch (e) { LS = null; }

    var Ota = {ready: '', available: '', needsPc: '', busy: false, checkedAt: 0, error: '', whenSafe: false};

    function versionBuild(v) {
        var p = String(v).split('.').map(Number);
        return p.length === 3 && p.every(function (x) { return x >= 0 && x < 100; }) ? p[0] * 10000 + p[1] * 100 + p[2] : 0;
    }

    /**
     * From GitHub's release list (ordered by date, not by version): {best: newest version this loader can run, or null;
     * pc: newest version that needs a newer package, or ''}. Only versions above `have` and not in `bad`. Pure.
     */
    function pick(releases, have, shell, bad) {
        var best = null, pc = null;
        (releases || []).forEach(function (r) {
            var m = /^tizen-v(\d+\.\d+\.\d+)$/.exec(r && r.tag_name || '');
            if (!m || r.draft || r.prerelease) return;
            var b = versionBuild(m[1]);
            if (b <= have) return;
            (r.assets || []).forEach(function (a) {
                var s = /^tizen-ota-s(\d+)\.json$/.exec(a.name);
                if (!s) return;
                var o = {version: m[1], build: b, url: a.browser_download_url};
                if (+s[1] > shell) { if (!pc || b > pc.build) pc = o; }
                else if (bad.indexOf(b) < 0 && (!best || b > best.build)) best = o;
            });
        });
        return {best: best, pc: pc ? pc.version : ''};
    }

    /**
     * The dashboard's answer about a trial build (only test devices get one) as an entry of the release list, or null: a
     * trial is then found, checked and started exactly like a published version. Pure.
     */
    function trialRelease(answer) {
        try {
            var o = JSON.parse(answer);
            return o.trial === true && versionBuild(o.version) && Array.isArray(o.assets) ? {tag_name: 'tizen-v' + o.version, assets: o.assets} : null;
        } catch (e) { return null; }
    }

    /** Checks a downloaded file; returns what the loader needs to know about it, or throws. Pure. */
    function validate(o, want, shell) {
        if (!o || typeof o.js !== 'string' || typeof o.css !== 'string' || typeof o.html !== 'string') throw new Error('bad update file');
        if (o.build !== want.build || o.version !== want.version) throw new Error('update file is for another version');
        if (!(o.shell <= shell)) throw new Error('needs a newer package');
        if (!o.js || o.js.length !== o.jsLen || !o.css || o.css.length !== o.cssLen || !o.html || o.html.length !== o.htmlLen) throw new Error('update file incomplete');
        /* jshint evil:true */
        new Function(o.js);                              // parses on this TV's engine (nothing runs)
        return {version: o.version, build: o.build, shell: o.shell, jsLen: o.jsLen, cssLen: o.cssLen, htmlLen: o.htmlLen};
    }

    function parse(k) { try { return JSON.parse(LS.getItem(k) || 'null'); } catch (e) { return null; } }
    function clear() { KEYS.forEach(function (k) { LS.removeItem(k); }); }

    function put(o, meta) {
        LS.setItem('mhota.js', o.js);
        LS.setItem('mhota.css', o.css);
        LS.setItem('mhota.html', o.html);
        LS.setItem('mhota.meta', JSON.stringify(meta));  // last: the loader only trusts complete sets
    }

    function store(o, meta) {
        clear();
        try { put(o, meta); } catch (e) {
            // storage full: the Quran texts are only a cache, they are downloaded again when needed
            clear();
            Object.keys(LS).forEach(function (k) { if (/^mh\.cache\.q\d+$/.test(k)) LS.removeItem(k); });
            try { put(o, meta); } catch (e2) { clear(); throw new Error('no room for the update'); }
        }
    }

    function get(url, ms, ok, fail) {
        var x = new XMLHttpRequest(), done = false;
        function end(err) { if (done) return; done = true; if (err) fail(new Error(err)); else ok(x.responseText); }
        x.open('GET', url, true);
        x.timeout = ms;
        x.onload = function () { end(x.status >= 200 && x.status < 300 ? '' : 'HTTP ' + x.status); };
        x.onerror = function () { end('no connection'); };
        x.ontimeout = function () { end('timeout'); };
        try { x.send(); } catch (e) { end(String(e.message || e)); }
    }

    Ota.enabled = function () { return !!(boot && LS); };
    Ota.current = function () { return versionBuild(App.version); };

    /**
     * Looks for a newer version and, with download, keeps it for the next start. done(version ready to start, or '').
     * Ota.error / available / needsPc tell the rest.
     */
    Ota.check = function (download, done) {
        done = done || function () { /* nothing to report */ };
        if (!Ota.enabled() || Ota.busy) { done(''); return; }
        Ota.busy = true;
        Ota.checkedAt = Date.now();
        function end(v, err) {
            Ota.busy = false;
            Ota.error = err || '';
            if (err) Log.info('OTA', 'check: ' + err);   // a network failure is not an app error
            done(v);
        }
        get('https://api.github.com/repos/' + REPO + '/releases?per_page=50', 20000, function (t) {
            var list;
            try { list = JSON.parse(t); } catch (e) { end('', 'bad answer from GitHub'); return; }
            Stats.trial(function (answer) {
                var x = trialRelease(answer);
                choose(x ? list.concat(x) : list);
            });
        }, function (e) { end('', e.message); });

        function choose(list) {
            var r = pick(list, Ota.current(), boot.shell, parse('mhota.bad') || []);
            Ota.needsPc = r.pc && (!r.best || versionBuild(r.pc) > r.best.build) ? r.pc : '';
            Ota.available = r.best ? r.best.version : '';
            if (!r.best) { Ota.ready = ''; end(''); return; }
            var m = parse('mhota.meta');
            if (m && m.build === r.best.build) { Ota.ready = m.version; end(m.version); return; }
            if (!download) { end(''); return; }
            get(r.best.url, 120000, function (t2) {
                var meta;
                try {
                    var o = JSON.parse(t2);
                    meta = validate(o, r.best, boot.shell);
                    store(o, meta);
                } catch (e) { end('', String(e && e.message || e)); return; }
                Ota.ready = meta.version;
                Log.info('OTA', 'v' + meta.version + ' downloaded');
                end(meta.version);
            }, function (e) { end('', e.message); });
        }
    };

    /** Start the downloaded version now. */
    Ota.restart = function (manual) {
        Log.info('OTA', 'restart into v' + Ota.ready);
        LS.setItem('mhota.from', JSON.stringify({at: Date.now(), idle: App.lastInput(), manual: !!manual}));
        root.location.reload();
    };

    /** The button: look, download and start, with one press. say(text) shows the progress. */
    Ota.now = function (say) {
        if (Ota.busy) { say(T('جاري البحث عن تحديث…')); return; }
        LS.removeItem('mhota.bad');                      // asked for by hand: a version that failed before may try again
        say(T('جاري البحث عن تحديث وتنزيله…'), 0);
        Ota.check(true, function (v) {
            if (v && App.quiet(2, 1)) { say(T('جاري التحديث إلى {0}…', v), 0); setTimeout(function () { Ota.restart(true); }, 1200); }
            else if (v) { Ota.whenSafe = true; say(T('نُزّل الإصدار {0}، وسيبدأ تلقائياً بعد الأذان أو القراءة', v), 6000); }
            else if (Ota.error) say(T('تعذّر التحديث: تحقق من الإنترنت ثم أعد المحاولة'), 6000);
            else if (Ota.needsPc) say(T('الإصدار {0} يحتاج تثبيتاً من الكمبيوتر هذه المرة', Ota.needsPc), 8000);
            else say(T('لديك أحدث إصدار ({0})', App.version), 4000);
        });
    };

    /** What the settings row says. */
    Ota.status = function () {
        if (!Ota.enabled()) return T('غير متاح في هذه النسخة');
        if (Ota.busy) return T('جاري البحث…');
        if (Ota.ready) return T('الإصدار {0} جاهز', Ota.ready);
        if (Ota.available) return T('يتوفر الإصدار {0}', Ota.available);
        if (Ota.needsPc) return T('الإصدار {0} يحتاج الكمبيوتر', Ota.needsPc);
        if (Ota.error) return T('تعذّر الفحص الأخير');
        return Ota.checkedAt ? T('لديك أحدث إصدار') : T('لم يُفحص بعد');
    };

    var startedAt = Date.now();
    /** Called at the end of every main-loop round: reaching it means that the app runs. */
    Ota.tick = function (now) {
        if (!Ota.enabled()) return;
        if (!boot.ok && now - startedAt > CONFIRM_MS) {
            boot.ok = true;                              // the loader's one-minute check is satisfied
            if (boot.ota) LS.setItem('mhota.try', '0');
        }
        if (now < Ota.checkedAt) Ota.checkedAt = 0;      // the TV clock was corrected
        if (Ota.ready && boot.ok && (Ota.whenSafe ? App.quiet(3, 1) : Store.get('ota_auto') && App.idle(5) && App.quiet(15, 5))) {
            Ota.restart(false);
            return;
        }
        if (!Ota.busy && now - startedAt > FIRST_MS && now - Ota.checkedAt > CHECK_MS && navigator.onLine && App.quiet(3, 1, true)) {
            Ota.check(!!Store.get('ota_auto'));
        }
    };

    /** At the start: what the last restart left behind, {idle, manual} or null. */
    Ota.start = function () {
        if (!Ota.enabled()) return null;
        var m = parse('mhota.meta');
        if (m && !(m.build > boot.build)) clear();       // a newer package was installed from the computer
        var why = LS.getItem('mhota.why');
        if (why) { LS.removeItem('mhota.why'); Log.err('OTA', 'went back to the packaged version, update failed: ' + why); }
        if (boot.ota) Log.info('OTA', 'downloaded version on package ' + boot.build + ' (shell ' + boot.shell + ')');
        var f = parse('mhota.from');
        LS.removeItem('mhota.from');
        if (!f || !(Date.now() - f.at < 120000)) return null;
        f.ok = !!boot.ota;
        return f;
    };

    Ota._ = {pick: pick, trialRelease: trialRelease, validate: validate, versionBuild: versionBuild};
    root.Ota = Ota;
})(this);
