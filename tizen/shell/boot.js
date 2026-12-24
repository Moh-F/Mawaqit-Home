/*
 * Start-up loader of the installed package (copied to js/boot.js by tools/stage.js; not used in the source folder).
 * A Samsung TV app may not install a .wgt over itself, so js/ota.js downloads a newer version of the app (page, all
 * scripts, CSS) and keeps it in localStorage; this loader starts that instead of the code in the package.
 * The packaged code always stays as the way back. It runs when there is no download, the download is incomplete or older
 * than the package, it needs a newer loader (SHELL), it threw while starting, it did not report "running" within a
 * minute, or it failed to start 3 times in a row. Nothing here needs the network.
 * SHELL: see shell/shell.json. Copyright (c) 2026 Moh-F. All rights reserved.
 */
(function (g) {
    'use strict';
    var SHELL = 0;   // filled in by tools/stage.js from shell/shell.json
    var BUILD = 0;   // packaged build, filled in by tools/stage.js
    var CONFIRM_MS = 60000;
    var boot = g.MH_BOOT = {shell: SHELL, build: BUILD, ota: 0, ok: false};
    var LS = null;
    try { LS = g.localStorage; } catch (e) { LS = null; }

    function badList() {
        try { return JSON.parse(LS.getItem('mhota.bad') || '[]'); } catch (e) { return []; }
    }
    function markBad(build, why) {
        var l = badList();
        if (l.indexOf(build) < 0) l.push(build);
        LS.setItem('mhota.bad', JSON.stringify(l.slice(-20)));
        LS.setItem('mhota.why', build + ': ' + why);
        LS.removeItem('mhota.meta');
    }

    function useOta() {
        var meta = JSON.parse(LS.getItem('mhota.meta') || 'null');
        if (!meta || !(meta.build > BUILD) || !(meta.shell <= SHELL) || badList().indexOf(meta.build) >= 0) return false;
        var tries = +(LS.getItem('mhota.try') || 0);
        if (tries >= 3) { markBad(meta.build, 'did not start 3 times'); return false; }
        var js = LS.getItem('mhota.js'), css = LS.getItem('mhota.css'), html = LS.getItem('mhota.html');
        if (!js || js.length !== meta.jsLen || !css || css.length !== meta.cssLen || !html || html.length !== meta.htmlLen) return false;
        LS.setItem('mhota.try', String(tries + 1));      // js/ota.js sets it back to 0 once the app runs
        var failed = '';
        function onErr(e) { failed = String(e && e.message || 'error'); }
        g.addEventListener('error', onErr);
        var link = document.getElementById('app-css');
        var st = document.createElement('style');
        st.textContent = css;
        document.head.appendChild(st);
        if (link) link.parentNode.removeChild(link);
        document.body.innerHTML = html;
        var s = document.createElement('script');
        s.text = js;
        document.body.appendChild(s);                    // runs at once
        g.removeEventListener('error', onErr);
        if (failed) {
            markBad(meta.build, failed);
            g.location.reload();
            return true;
        }
        boot.ota = meta.build;
        setTimeout(function () {
            if (boot.ok) return;
            markBad(meta.build, 'not running after ' + CONFIRM_MS / 1000 + ' s');
            g.location.reload();
        }, CONFIRM_MS);
        return true;
    }

    var done = false;
    try { done = !!LS && useOta(); } catch (e) { done = false; }
    if (!done) document.write('<script src="js/mh.js"><\/script>');
})(window);
