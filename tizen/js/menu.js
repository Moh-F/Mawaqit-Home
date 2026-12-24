/* Mawaqit Home TV - remote-controlled menus. Copyright (c) 2026 Moh-F. All rights reserved. */
(function (root) {
    'use strict';
    var K = {LEFT: 37, UP: 38, RIGHT: 39, DOWN: 40, OK: 13, BACK: 10009, ESC: 27, BS: 8};
    // TV volume / mute / channel keys: never swallowed, the TV handles them (even while a menu is open)
    var PASS = {447: 1, 448: 1, 449: 1, 427: 1, 428: 1, 175: 1, 174: 1, 173: 1};

    var cur = null;          // {title, items, sel, back, ...}
    var mem = {};            // last selected row per menu title (so "back" lands where you were)
    var trail = [];          // titles of the menus above this one (breadcrumb)
    var box, list, title, crumb, hint, scr, scrFill;

    // small line icons (inline SVG: old TVs have no colour emoji)
    var ICONS = {
        adhan: '<path d="M6 14v-4h3l5-4v12l-5-4H6z"/><path d="M17 8.5a4.5 4.5 0 0 1 0 7M19.5 6a8 8 0 0 1 0 12"/>',
        iqama: '<circle cx="12" cy="13" r="7.5"/><path d="M12 9v4l2.5 2.5M9.5 3h5"/>',
        quran: '<path d="M12 6.5C10 5 7 4.5 4 5v13c3-.5 6 0 8 1.5 2-1.5 5-2 8-1.5V5c-3-.5-6 0-8 1.5z"/><path d="M12 6.5v13"/>',
        azkar: '<circle cx="12" cy="5" r="1.8"/><circle cx="17" cy="8" r="1.8"/><circle cx="18" cy="13.5" r="1.8"/><circle cx="7" cy="8" r="1.8"/><circle cx="6" cy="13.5" r="1.8"/><path d="M12 16v5M9.5 21h5"/>',
        display: '<rect x="3" y="4.5" width="18" height="12" rx="2"/><path d="M8 20h8M12 16.5V20"/>',
        events: '<rect x="3.5" y="5" width="17" height="15" rx="2"/><path d="M3.5 10h17M8 3v4M16 3v4"/>',
        saver: '<path d="M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z"/>',
        weather: '<path d="M7 18h10a4 4 0 0 0 0-8 5.5 5.5 0 0 0-10.6 1.5A3.3 3.3 0 0 0 7 18z"/>',
        tv: '<rect x="3" y="5" width="18" height="12" rx="2"/><path d="M9 21h6M8 2l4 3 4-3"/>',
        status: '<path d="M8 6h12M8 12h12M8 18h12"/><circle cx="4" cy="6" r="1"/><circle cx="4" cy="12" r="1"/><circle cx="4" cy="18" r="1"/>',
        backup: '<path d="M4 7h16v13H4zM3 4h18v3H3zM10 11h4"/>',
        log: '<path d="M6 3h9l4 4v14H6z"/><path d="M14 3v5h5M9 13h7M9 17h5"/>',
        phone: '<rect x="7" y="2.5" width="10" height="19" rx="2"/><path d="M11 18.5h2"/>',
        about: '<circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7.5v.5"/>',
        look: '<path d="M12 3a9 9 0 1 0 0 18c1.2 0 1.8-.8 1.8-1.7 0-1.2-1-1.6-1-2.6 0-.9.7-1.5 1.7-1.5H17a4 4 0 0 0 4-4C21 6.6 17 3 12 3z"/><circle cx="7.5" cy="11" r="1"/><circle cx="10" cy="7" r="1"/><circle cx="15" cy="7.5" r="1"/>',
        ramadan: '<path d="M15 3.5a8.5 8.5 0 1 0 5.5 12.6A7 7 0 0 1 15 3.5z"/><path d="M18 5.5l.6 1.4 1.4.6-1.4.6-.6 1.4-.6-1.4-1.4-.6 1.4-.6z"/>',
        close: '<path d="M6 6l12 12M18 6L6 18"/>',
        gear: '<circle cx="12" cy="12" r="3"/><path d="M12 2.5v3M12 18.5v3M2.5 12h3M18.5 12h3M5.3 5.3l2.1 2.1M16.6 16.6l2.1 2.1M5.3 18.7l2.1-2.1M16.6 7.4l2.1-2.1"/>',
        clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3.5 2"/>',
        alarm: '<circle cx="12" cy="13" r="7.5"/><path d="M12 9.5V13l2.5 1.5M4 5.5L7 3M20 5.5L17 3"/>',
        update: '<path d="M12 3.5v11M7.5 10.5L12 15l4.5-4.5M4.5 20h15"/>',
        reload: '<path d="M20 12a8 8 0 1 1-2.3-5.7"/><path d="M20 4v4.5h-4.5"/>'
    };
    function icon(k) {
        return ICONS[k] ? '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">' + ICONS[k] + '</svg>' : '';
    }
    var CHEV = '<svg class="chev" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M15 5l-7 7 7 7"/></svg>';

    function init() {
        box = UI.$('menu');
        list = UI.$('menuList');
        title = UI.$('menuTitle');
        crumb = UI.$('menuCrumb');
        hint = UI.$('menuHint');
        scr = UI.$('menuScroll');
        scrFill = UI.$('menuScrollFill');
    }

    function val(v) { return typeof v === 'function' ? v() : v; }
    function selectable(it) { return it && !it.info && it.section === undefined; }

    /** "OK: اختيار   •   رجوع: للخلف" -> key chips */
    function hintHtml(t) {
        return String(t).split('•').map(function (p) {
            p = p.trim();
            var i = p.indexOf(':');
            if (i < 0) return '<span class="hk">' + UI.esc(p) + '</span>';
            return '<span class="hk"><b>' + UI.esc(p.slice(0, i).trim()) + '</b>' + UI.esc(p.slice(i + 1).trim()) + '</span>';
        }).join('');
    }

    function row(it, i) {
        if (it.section !== undefined) return it.section ? '<div class="msec">' + UI.esc(val(it.section)) + '</div>' : '<div class="msec gap"></div>';
        var cls = 'mi' + (i === cur.sel ? ' sel' : '') + (it.info ? ' info' : '') + (it.mono ? ' mono' : '') + (it.dis ? ' dis' : '')
            + (it.icon ? ' big' : '') + (it.danger ? ' danger' : '');
        if (it.input !== undefined) {
            return '<div class="' + cls + '"><input id="menuInput" type="text" value="' + UI.esc(it.input) + '"></div>';
        }
        if (it.info) return '<div class="' + cls + '">' + UI.esc(val(it.label)) + '</div>';
        var h = '<div class="' + cls + '">';
        if (it.icon) h += '<span class="mic">' + icon(it.icon) + '</span>';
        var sub = it.sub !== undefined ? val(it.sub) : '';
        h += '<span class="mt"><span class="ml">' + UI.esc(val(it.label)) + '</span>' + (sub ? '<span class="ms"><span class="mq">' + UI.esc(sub) + '</span></span>' : '') + '</span>';
        if (it.sw) {
            h += '<span class="sw' + (val(it.sw) ? ' on' : '') + '"><i></i></span>';
        } else {
            var v = it.value !== undefined ? val(it.value) : '';
            if (v !== '' && v !== null) h += '<span class="v' + (it.lr || cur.adjust ? ' lr' : '') + '"><span class="mq">' + UI.esc(v) + '</span></span>';
            if (it.go) h += CHEV;
        }
        return h + '</div>';
    }

    function render() {
        if (!cur) return;
        title.textContent = cur.title;
        crumb.textContent = trail.length ? trail.join(I18N.rtl() ? '  ‹  ' : '  ›  ') : 'Mawaqit Home';
        mem[cur.title] = cur.sel;
        var inp = document.getElementById('menuInput');
        if (inp && cur.items[0] && cur.items[0].input !== undefined) cur.items[0].input = inp.value;    // keep what was typed
        var h = '';
        for (var i = 0; i < cur.items.length; i++) h += row(cur.items[i], i);
        list.innerHTML = h;
        hint.innerHTML = hintHtml(cur.hint || T('OK: اختيار   •   رجوع: للخلف   •   الأحمر: إغلاق'));
        var el = list.children[cur.sel];
        if (el && !cur.scrollOnly) {
            var top = el.offsetTop, bottom = top + el.offsetHeight;
            if (cur.sel <= firstSelectable(cur.items, 0)) list.scrollTop = 0;
            else if (top < list.scrollTop + 10) list.scrollTop = Math.max(0, top - 60);
            else if (bottom > list.scrollTop + list.clientHeight - 10) list.scrollTop = bottom - list.clientHeight + 30;
        }
        scrollBar();
        marquee(el);
    }

    /**
     * A line too long for its row (the grey line under a setting, or its value) scrolls slowly on the selected row,
     * pauses at the end, and starts again, so the whole sentence can be read.
     */
    var mqT = 0;
    function marquee(el) {
        clearTimeout(mqT);
        if (!el || !el.querySelectorAll) return;
        var boxes = el.querySelectorAll('.ms, .v'), runs = [];
        for (var i = 0; i < boxes.length; i++) {
            var b = boxes[i], m = b.firstChild;
            if (!m || !m.classList || !m.classList.contains('mq')) continue;
            var over = m.offsetWidth - b.clientWidth;
            if (over > 4) { b.classList.add('mqon'); runs.push({m: m, over: over + 12}); }
        }
        if (!runs.length) return;
        var longest = 0;
        runs.forEach(function (r) { longest = Math.max(longest, r.over); });
        var secs = Math.max(2, longest / 70);                        // ~70 px per second
        var step = function () {
            runs.forEach(function (r) { r.m.style.transition = r.m.style.webkitTransition = 'none'; r.m.style.transform = r.m.style.webkitTransform = 'none'; });
            mqT = setTimeout(function () {
                runs.forEach(function (r) {
                    var tr = 'transform ' + (secs * r.over / longest).toFixed(2) + 's linear';
                    r.m.style.webkitTransition = '-webkit-' + tr; r.m.style.transition = tr;
                    r.m.style.transform = r.m.style.webkitTransform = 'translateX(' + (I18N.rtl() ? r.over : -r.over) + 'px)';   // the hidden end is on the left in RTL
                });
                mqT = setTimeout(step, secs * 1000 + 2200);
            }, 1500);
        };
        step();
    }

    function scrollBar() {
        var sh = list.scrollHeight, ch = list.clientHeight;
        if (sh <= ch + 2) { scr.style.display = 'none'; return; }
        scr.style.display = 'block';
        var hgt = Math.max(8, ch / sh * 100);
        scrFill.style.height = hgt + '%';
        scrFill.style.top = (list.scrollTop / (sh - ch)) * (100 - hgt) + '%';
    }

    function firstSelectable(items, s) {
        s = Math.max(0, Math.min(items.length - 1, s || 0));
        for (var i = s; i < items.length; i++) if (selectable(items[i])) return i;
        for (var j = s; j >= 0; j--) if (selectable(items[j])) return j;
        return s;
    }

    var Menu = {
        K: K,
        icon: icon,
        isOpen: function () { return !!cur; },
        /** the open menu itself, to tell later whether it is still the same one */
        token: function () { return cur; },

        /**
         * items: [{label, sub?, value?, sw?, go?, icon?, act?, lr?, info?, section?, mono?, dis?}]
         * label/sub/value/sw may be functions so rows refresh after an action.
         */
        open: function (t, items, back, sel, hintText) {
            if (!box) init();
            if (sel === undefined || sel === null) sel = mem[t] || 0;
            var ti = trail.indexOf(t);
            if (!cur) trail = [];
            else if (ti >= 0) trail = trail.slice(0, ti);               // going back up
            else if (cur.title !== t) trail = trail.concat([cur.title]); // one level deeper
            cur = {title: t, items: items, back: back || Menu.close, sel: firstSelectable(items, sel), hint: hintText};
            UI.show(box, true);
            Menu.side();
            list.scrollTop = 0;
            render();
            App.onMenu(true);
        },

        refresh: function () { render(); },

        /** Tall column on the right (menu_side): the home screen shrinks to the free space on its left. */
        side: function () {
            var b = document.body;
            b.classList[Store.get('menu_side') ? 'add' : 'remove']('mside');
            b.classList[cur ? 'add' : 'remove']('mopen');
        },

        close: function () {
            clearTimeout(mqT);
            cur = null;
            trail = [];
            if (box) UI.show(box, false);
            Menu.side();
            App.onMenu(false);
        },

        /** Pick one entry; the current one is marked. */
        choice: function (t, labels, selected, onPick, back) {
            Menu.open(t, labels.map(function (l, i) {
                return {label: l, value: i === selected ? '✓' : '', act: function () { onPick(i); }};
            }), back, selected, T('OK: اختيار   •   رجوع: للخلف'));
        },

        /** Number with left/right (and digits). */
        number: function (t, key, min, max, step, unit, back, after) {
            var v = Store.get(key);
            if (typeof v !== 'number') v = min;
            var typed = '';
            var save = function () { Store.set(key, v); if (after) after(v); back(); };
            Menu.open(t, [
                {label: T('القيمة'), sub: T('من {0} إلى {1}{2}', min, max, unit || ''), value: function () { return v + (unit || ''); }, act: save},
                {label: T('حفظ'), act: save},
                {label: T('إلغاء'), act: back}
            ], back, 0, T('يمين/يسار: تغيير   •   الأرقام: كتابة مباشرة   •   OK: حفظ   •   رجوع: إلغاء'));
            cur.adjust = function (dir) { v = Math.max(min, Math.min(max, v + dir * (step || 1))); typed = ''; render(); };
            cur.digit = function (d) {
                typed = (typed + d).slice(-4);
                v = Math.max(min, Math.min(max, parseInt(typed, 10)));
                render();
            };
        },

        /**
         * Clock time (minutes after midnight) without the on-screen keyboard:
         * left/right change the hour or the minute row, digits type HHMM directly.
         */
        time: function (t, minutes, onOk, back) {
            var m = ((+minutes || 0) % 1440 + 1440) % 1440, typed = '';
            var hh = function () { return Math.floor(m / 60); }, mm = function () { return m % 60; };
            var pad = MHCore.pad2;
            var save = function () { onOk(m); };
            Menu.open(t, [
                {label: T('الوقت'), value: function () { return MHCore.hm(m); }, act: save},
                {label: I18N.ctx('hour', 'الساعة'), value: function () { return pad(hh()); }, act: save,
                    lr: function (d) { m = ((hh() + d + 24) % 24) * 60 + mm(); typed = ''; render(); }},
                {label: T('الدقيقة'), value: function () { return pad(mm()); }, act: save,
                    lr: function (d) { m = hh() * 60 + (mm() + d + 60) % 60; typed = ''; render(); }},
                {label: T('حفظ'), act: save},
                {label: T('إلغاء'), act: back}
            ], back, 1, T('يمين/يسار: تغيير   •   الأرقام: اكتب 2130 لـ 21:30   •   OK: حفظ   •   رجوع: إلغاء'));
            cur.digit = function (d) {
                typed = (typed + d).slice(-4);
                var n = parseInt(typed, 10);
                var h = typed.length <= 2 ? n : Math.floor(n / 100), mi = typed.length <= 2 ? 0 : n % 100;
                if (h <= 23 && mi <= 59) m = h * 60 + mi;
                render();
            };
            // the first row adjusts in 5-minute steps
            cur.items[0].lr = function (d) { m = (m + d * 5 + 1440) % 1440; typed = ''; render(); };
        },

        /** Free text through the TV's on-screen keyboard. */
        text: function (t, initial, onOk, back, note) {
            var items = [{input: initial || ''}, {label: T('حفظ'), act: function () { done(); }}, {label: T('إلغاء'), act: back}];
            if (note) items.push({label: note, info: true});
            function done() {
                var inp = document.getElementById('menuInput');
                var v = inp ? inp.value.trim() : String(items[0].input || '').trim();
                if (inp) inp.blur();
                onOk(v);
            }
            Menu.open(t, items, back, 0, T('OK على الحقل: لوحة المفاتيح   •   الأسفل: حفظ'));
            var mine = cur;
            var wire = function () {
                var inp = document.getElementById('menuInput');
                if (!inp || inp._wired) return;
                inp._wired = true;
                inp.addEventListener('input', function () { items[0].input = inp.value; });
                inp.addEventListener('keydown', function (e) {
                    if (cur !== mine) return;
                    if (e.keyCode === 65376 || e.keyCode === K.OK) { e.preventDefault(); items[0].input = inp.value; inp.blur(); }  // IME "Done"
                    if (e.keyCode === K.DOWN || e.keyCode === 65377) { items[0].input = inp.value; inp.blur(); cur.sel = 1; render(); wire(); }
                });
            };
            wire();
            cur.after = wire;          // re-attach after every render (the row is rebuilt)
            cur.typing = true;
        },

        info: function (t, text, back, mono) {
            Menu.open(t, String(text).split('\n\n').map(function (p) { return {label: p, info: true, mono: !!mono}; })
                .concat([{label: T('رجوع'), act: back || Menu.close}]), back, 0, T('أعلى/أسفل: تمرير   •   OK أو رجوع: للخلف'));
            cur.sel = cur.items.length - 1;
            cur.scrollOnly = true;
            render();
            list.scrollTop = 0;
            scrollBar();
        },

        key: function (code) {
            if (!cur) return false;
            if (PASS[code]) return false;                                    // volume, mute, channel: the TV's
            var inp = document.getElementById('menuInput');
            if (inp && document.activeElement === inp) return false;     // the keyboard has it
            var n = cur.items.length, before = cur;
            switch (code) {
                case K.UP:
                    if (cur.scrollOnly) { list.scrollTop -= 160; scrollBar(); return true; }
                    for (var i = cur.sel - 1; i >= 0; i--) if (selectable(cur.items[i])) { cur.sel = i; break; }
                    if (i < 0) for (var w = n - 1; w > cur.sel; w--) if (selectable(cur.items[w])) { cur.sel = w; break; }   // wrap
                    render();
                    break;
                case K.DOWN:
                    if (cur.scrollOnly) { list.scrollTop += 160; scrollBar(); return true; }
                    for (var j = cur.sel + 1; j < n; j++) if (selectable(cur.items[j])) { cur.sel = j; break; }
                    if (j >= n) cur.sel = firstSelectable(cur.items, 0);                                              // wrap
                    render();
                    break;
                case K.LEFT:
                case K.RIGHT:
                    var d = code === K.RIGHT ? 1 : -1;
                    var r = cur.items[cur.sel];
                    if (r && r.lr) r.lr(d);
                    else if (cur.adjust) cur.adjust(d);
                    break;
                case K.OK:
                    var it = cur.items[cur.sel];
                    if (it && it.input !== undefined && inp) { inp.focus(); return true; }
                    if (it && it.act && !it.dis) {
                        App.click();
                        it.act();
                        if (cur === before) render();
                    }
                    break;
                case K.BACK:
                case K.ESC:
                case K.BS:
                    cur.back();
                    break;
                case 403:                                                    // red: close everything
                    Menu.close();
                    return true;
                default:
                    if (code >= 48 && code <= 57 && cur.digit) { cur.digit(code - 48); break; }
                    return true;                                             // swallow everything else while open
            }
            if (cur && cur.after) cur.after();
            return true;
        }
    };

    root.Menu = Menu;
})(this);
