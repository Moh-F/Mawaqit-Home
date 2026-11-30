/* Mawaqit Home TV - remote-controlled menus. Copyright (c) 2026 Moh-F. All rights reserved. */
(function (root) {
    'use strict';
    var K = {LEFT: 37, UP: 38, RIGHT: 39, DOWN: 40, OK: 13, BACK: 10009, ESC: 27, BS: 8};

    var cur = null;          // {title, items, sel, back, kind, ...}
    var mem = {};            // last selected row per menu title (so "back" lands where you were)
    var box, list, title, hint;

    function init() {
        box = UI.$('menu');
        list = UI.$('menuList');
        title = UI.$('menuTitle');
        hint = UI.$('menuHint');
    }

    function val(v) { return typeof v === 'function' ? v() : v; }

    function render() {
        if (!cur) return;
        title.textContent = cur.title;
        mem[cur.title] = cur.sel;
        var h = '';
        cur.items.forEach(function (it, i) {
            var cls = 'mi' + (i === cur.sel ? ' sel' : '') + (it.info ? ' info' : '') + (it.mono ? ' mono' : '') + (it.dis ? ' dis' : '');
            if (it.input) {
                h += '<div class="' + cls + '"><input id="menuInput" type="text" value="' + UI.esc(it.input) + '"></div>';
                return;
            }
            var v = it.value !== undefined ? val(it.value) : '';
            h += '<div class="' + cls + '"><span>' + UI.esc(val(it.label)) + '</span>' + (v !== '' ? '<span class="v">' + UI.esc(v) + '</span>' : '') + '</div>';
        });
        list.innerHTML = h;
        hint.textContent = cur.hint || 'OK: اختيار   •   رجوع: للخلف   •   الأحمر: إغلاق';
        var el = list.children[cur.sel];
        if (el) {
            var top = el.offsetTop, bottom = top + el.offsetHeight;
            if (top < list.scrollTop + 10) list.scrollTop = Math.max(0, top - 10);
            else if (bottom > list.scrollTop + list.clientHeight - 10) list.scrollTop = bottom - list.clientHeight + 10;
        }
    }

    function firstSelectable(items, s) {
        s = Math.max(0, Math.min(items.length - 1, s || 0));
        for (var i = s; i < items.length; i++) if (!items[i].info) return i;
        return s;
    }

    var Menu = {
        K: K,
        isOpen: function () { return !!cur; },

        /**
         * items: [{label, value?, act?, info?, mono?}]  (label/value may be functions so rows refresh after an action)
         */
        open: function (t, items, back, sel, hintText) {
            if (!box) init();
            if (sel === undefined || sel === null) sel = mem[t] || 0;
            cur = {title: t, items: items, back: back || Menu.close, sel: firstSelectable(items, sel), hint: hintText};
            UI.show(box, true);
            list.scrollTop = 0;
            render();
            App.onMenu(true);
        },

        refresh: function () { render(); },

        close: function () {
            cur = null;
            if (box) UI.show(box, false);
            App.onMenu(false);
        },

        /** Pick one entry; the current one is marked. */
        choice: function (t, labels, selected, onPick, back) {
            Menu.open(t, labels.map(function (l, i) {
                return {label: (i === selected ? '● ' : '○ ') + l, act: function () { onPick(i); }};
            }), back, selected);
        },

        /** Number with left/right (and digits). */
        number: function (t, key, min, max, step, unit, back, after) {
            var v = Store.get(key);
            if (typeof v !== 'number') v = min;
            var typed = '';
            var it = {
                label: 'القيمة (يسار/يمين للتغيير، أو أرقام الريموت)',
                value: function () { return '◀  ' + v + (unit || '') + '  ▶'; },
                act: function () { Store.set(key, v); if (after) after(v); back(); }
            };
            Menu.open(t, [it, {label: 'حفظ', act: it.act}, {label: 'إلغاء', act: back}], back, 0,
                'يمين/يسار: تغيير   •   OK: حفظ   •   رجوع: إلغاء');
            cur.adjust = function (dir) { v = Math.max(min, Math.min(max, v + dir * (step || 1))); typed = ''; render(); };
            cur.digit = function (d) {
                typed = (typed + d).slice(-4);
                v = Math.max(min, Math.min(max, parseInt(typed, 10)));
                render();
            };
        },

        /** Free text through the TV's on-screen keyboard. */
        text: function (t, initial, onOk, back, note) {
            var items = [{input: initial || ' '}, {label: 'حفظ', act: function () { done(); }}, {label: 'إلغاء', act: back}];
            if (note) items.push({label: note, info: true});
            function done() {
                var inp = document.getElementById('menuInput');
                var v = inp ? inp.value.trim() : '';
                if (inp) inp.blur();
                onOk(v);
            }
            Menu.open(t, items, back, 0, 'OK على الحقل: لوحة المفاتيح   •   الأسفل: حفظ');
            var inp = document.getElementById('menuInput');
            if (inp) {
                inp.value = initial || '';
                inp.addEventListener('keydown', function (e) {
                    if (e.keyCode === 65376 || e.keyCode === K.OK) { e.preventDefault(); inp.blur(); }  // IME "Done"
                    if (e.keyCode === K.DOWN || e.keyCode === 65377) { inp.blur(); cur.sel = 1; render(); }
                });
            }
            cur.typing = true;
        },

        info: function (t, text, back, mono) {
            Menu.open(t, String(text).split('\n\n').map(function (p) { return {label: p, info: true, mono: !!mono}; })
                .concat([{label: 'رجوع', act: back || Menu.close}]), back, 0);
            cur.sel = cur.items.length - 1;
            cur.scrollOnly = true;
            render();
        },

        key: function (code) {
            if (!cur) return false;
            var inp = document.getElementById('menuInput');
            if (inp && document.activeElement === inp) return false;     // the keyboard has it
            var n = cur.items.length;
            switch (code) {
                case K.UP:
                    if (cur.scrollOnly) { list.scrollTop -= 120; return true; }
                    for (var i = cur.sel - 1; i >= 0; i--) if (!cur.items[i].info) { cur.sel = i; break; }
                    render();
                    return true;
                case K.DOWN:
                    if (cur.scrollOnly) { list.scrollTop += 120; return true; }
                    for (var j = cur.sel + 1; j < n; j++) if (!cur.items[j].info) { cur.sel = j; break; }
                    render();
                    return true;
                case K.LEFT:
                case K.RIGHT:
                    // RTL: right = smaller, left = bigger feels odd on a number; keep right = +
                    if (cur.adjust) cur.adjust(code === K.RIGHT ? 1 : -1);
                    else if (cur.items[cur.sel] && cur.items[cur.sel].lr) cur.items[cur.sel].lr(code === K.RIGHT ? 1 : -1);
                    return true;
                case K.OK:
                    var it = cur.items[cur.sel];
                    if (it && it.input && inp) { inp.focus(); return true; }
                    if (it && it.act) {
                        App.click();
                        var before = cur;
                        it.act();
                        if (cur === before) render();
                    }
                    return true;
                case K.BACK:
                case K.ESC:
                case K.BS:
                    cur.back();
                    return true;
                case 403:                                                    // red: close everything
                    Menu.close();
                    return true;
                default:
                    if (code >= 48 && code <= 57 && cur.digit) { cur.digit(code - 48); return true; }
                    return true;                                             // swallow everything else while open
            }
        }
    };

    root.Menu = Menu;
})(this);
