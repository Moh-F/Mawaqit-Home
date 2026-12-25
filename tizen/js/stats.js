/*
 * Mawaqit Home TV - usage statistics without personal data, messages from the developer and error reports, through the shared
 * dashboard (Moh-F/Apps-Dashboard), like Stats.java in the Android app.
 * Sends after start and every 12 h: random id and fingerprint, app version, TV model, Tizen version, number of errors. Errors (message,
 * stack, the log lines before) follow a minute after they happen or at the next start. Never sent: the mosque, the place,
 * web addresses, the sync repository or its key; network errors stay in the log on the TV.
 * Off switch: "stats" in the TV section of the settings. Copyright (c) 2026 Moh-F. All rights reserved.
 */
(function (root) {
    'use strict';
    var BASE = 'https://apps-dashboard.moh-online83.workers.dev';
    var APP = 'mawaqit-home-tizen';
    var SALT = 'mawaqit-home-tizen-lic-v1:', CODE = /^[A-Z]{1,4}-[0-9A-Z]{4}-[0-9A-Z]{4}$/;
    var EVERY = 12 * 3600000, AGAIN = 3600000, MAX = 20, CTX = 15;
    var NET = /\bHTTP \d|\btimeout\b|network|لا اتصال|^image /i;                       // not an error of the app
    var PRIVATE = /\[(LOC|SYNC|PHOTO)\]|\[PRAYER\].*\d\d:\d\d \d\d:\d\d/;              // place, repository, times of the mosque
    var queue = Store.cacheGet('reports') || [];
    var seen = {}, errors = 0, timer = 0, sending = false, version = '';

    function clean(s) {
        return String(s)
            .replace(/[\w.+-]+@[\w-]+\.[\w.-]+/g, '<email>')
            .replace(/(gh[pousr]_[A-Za-z0-9]{16,}|github_pat_[A-Za-z0-9_]{16,})/g, '<token>')
            .replace(/\b(https?|wss?):\/\/[^\s"')]+/gi, '<url>')
            .replace(/(bearer|token|authorization|password|passwd|secret|apikey|api_key|key)(["\s:=]+)[^\s",}&]+/gi, '$1$2<redacted>')
            .replace(/\b\d{1,3}(\.\d{1,3}){3}\b/g, '<ip>');
    }

    function save() { Store.cachePut('reports', queue); }

    /** From the log: one error, its stack and the lines before it. The same error is queued once an hour at most. */
    function onError(tag, msg, stack, before) {
        if (NET.test(msg)) return;
        errors++;
        if (!Store.get('stats')) return;
        var m = clean(msg).substring(0, 2000), key = tag + ' ' + m, now = Date.now();
        if (seen[key] && now - seen[key] < AGAIN) return;
        seen[key] = now;
        var r = {t: new Date(now).toISOString(), l: 'error', tag: tag, m: m,
            ctx: before.filter(function (l) { return !PRIVATE.test(l); }).slice(-CTX).map(function (l) { return clean(l).substring(0, 300); }).join('\n')};
        if (stack) r.st = clean(stack).substring(0, 8000);
        queue.push(r);
        if (queue.length > MAX) queue = queue.slice(-MAX);
        save();
        if (!timer) timer = setTimeout(function () { timer = 0; sendReports(); }, 60000);
    }

    /** 1.13.1 -> 11301, so the dashboard can compare versions */
    function build(v) {
        var p = String(v).split('.');
        return (+p[0] || 0) * 10000 + (+p[1] || 0) * 100 + (+p[2] || 0);
    }

    function newId() {
        var a = new Uint8Array(16), s = '';
        crypto.getRandomValues(a);
        for (var i = 0; i < a.length; i++) s += (a[i] < 16 ? '0' : '') + a[i].toString(16);
        return s;
    }

    /**
     * Who this TV is, also after the app was removed and installed again: SHA-256 of the TV's own ids, salted for this
     * app. [first, second]; the second one keeps the TV known if the first ever changes. The product id (DUID) needs a
     * privilege in config.xml and is there after a later installation; the Tizen id needs none.
     */
    function fingerprints() {
        var duid = '', tid = '', out = [];
        try { duid = webapis.productinfo.getDuid() || ''; } catch (e) { /* no privilege, or not a TV */ }
        try { tid = tizen.systeminfo.getCapability('http://tizen.org/system/tizenid') || ''; } catch (e) { /* not on this TV */ }
        if (duid) out.push(hash('duid:' + duid));
        if (tid) out.push(hash('tid:' + tid));
        return out;
    }

    function hash(s) {
        return MHCrypto.sha256(MHCrypto.utf8(SALT + s)).map(function (b) { return (b < 16 ? '0' : '') + b.toString(16); }).join('');
    }

    function device() {
        if (!Store.get('stats_id')) Store.set('stats_id', newId());
        var os = 'browser';
        try { os = 'Tizen ' + tizen.systeminfo.getCapability('http://tizen.org/feature/platform.version'); } catch (e) { /* desktop browser */ }
        return {app: APP, id: Store.get('stats_id'), ver: version, build: build(version), kind: 'tv', model: TV.deviceName(), android: os};
    }

    function post(path, body, ok, fail) {
        var x = new XMLHttpRequest();
        x.open('POST', BASE + path, true);
        x.timeout = 15000;
        x.setRequestHeader('Content-Type', 'application/json');
        x.onreadystatechange = function () {
            if (x.readyState !== 4) return;
            if (x.status === 200) ok(x.responseText);
            else { Log.info('STATS', path + ' not sent (' + x.status + ')'); if (fail) fail(); }
        };
        x.send(JSON.stringify(body));
    }

    function sendReports() {
        if (!Store.get('stats')) { if (queue.length) { queue = []; save(); } return; }
        if (sending || !queue.length) return;
        var list = queue.slice(), b = device();
        b.reports = list;
        sending = true;
        post('/v1/report', b, function () {
            sending = false;
            queue = queue.filter(function (r) { return list.indexOf(r) < 0; });
            save();
        }, function () { sending = false; });
    }

    /** What to show for an answer of the dashboard, or null. A message is shown once (its id is kept in stats_seen). */
    function notice(o) {
        if (o.blocked) return {title: 'Mawaqit Home', text: T('تم حظر هذا الجهاز من قبل المطوّر.\nID {0}', Stats.code() || String(Store.get('stats_id')).substring(0, 8))};
        var m = o.message, text = m && m.id && m.id !== Store.get('stats_seen') && (m[I18N.lang()] || m.en || m.ar || m.de);
        if (text) return {id: m.id, title: T('رسالة من المطوّر'), text: text};
        if (o.minBuild > build(version)) return {title: T('تحديث مطلوب'), text: T('هذه النسخة قديمة. ثبّت الإصدار الأحدث من Mawaqit Home على التلفاز.')};
        return null;
    }

    function ping(again) {
        if (!Store.get('stats')) return;
        var b = device(), n = errors;
        b.lang = 'ar';
        b.errors = n;
        var fp = fingerprints();
        if (fp[0]) b.fp = fp[0];
        if (fp[1]) b.fp2 = fp[1];
        post('/v1/ping', b, function (t) {
            var o;
            try { o = JSON.parse(t); } catch (e) { return; }
            if (o.newId) {                                           // the id of another TV: take an own one
                if (again === true) return;
                Store.set('stats_id', newId());
                return ping(true);
            }
            errors -= n;
            if (CODE.test(o.code || '')) Store.set('dev_code', o.code);
            var x = notice(o);
            if (x && Stats.show) Stats.show(x, function () { if (x.id) Store.set('stats_seen', x.id); });
        });
    }

    /** Asks for a trial build: done(answer), '' for no test device, no answer or statistics off. */
    function trial(done) {
        if (!Store.get('stats')) { done(''); return; }
        var b = device(), x = new XMLHttpRequest();
        x.open('GET', BASE + '/v1/trial?app=' + APP + '&id=' + b.id + '&build=' + b.build, true);
        x.timeout = 8000;
        x.onreadystatechange = function () { if (x.readyState === 4) done(x.status === 200 ? x.responseText : ''); };
        x.send();
    }

    function round() { ping(); sendReports(); }

    var Stats = {
        /** show(notice, shown): set by app.js, puts the notice on the screen when nothing plays */
        show: null,
        trial: trial,
        /** the permanent code of this TV (MHT-XXXX-XXXX), given by the dashboard; '' before the first contact */
        code: function () { return Store.get('dev_code') || ''; },
        start: function (v) {
            version = v;
            setTimeout(round, 25000);
            setInterval(round, EVERY);
        },
        _: {clean: clean, build: build, notice: notice, ping: ping, sendReports: sendReports, queue: function () { return queue; }, version: function (v) { version = v; }}
    };
    Log.onError = onError;
    root.Stats = Stats;
})(this);
