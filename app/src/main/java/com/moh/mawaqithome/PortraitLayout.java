package com.moh.mawaqithome;

import java.util.Locale;

/**
 * Upright (phone) layout: where every part of the screen goes when it is taller than wide, in device pixels.
 * From top to bottom: status pills, mosque name, clock card, sunrise | moon | Jumua, the five prayers as a list,
 * the cards (countdown, weather), then the app strip. The page parts are placed with CSS inside the live Mawaqit
 * page (which only knows a wide layout), the native cards use the same numbers, so nothing can overlap.
 * Plain numbers and strings only: covered by PortraitLayoutTest.
 */
final class PortraitLayout {
    final int w, h, bottom, margin, gap;
    int headT, headH, clockT, clockH, trioT, trioH, prayT, prayH, bandT, bandH;
    int sideW, moonL, moonW;                 // sunrise / Jumua card width, and the moon's box between them
    private final float text, density;

    /**
     * @param bottom   first pixel that belongs to the app strip (everything must end above it)
     * @param pills    status pills (device name / online) are shown at the top
     * @param moon     the moon sits between sunrise and Jumua
     * @param cards    weather and/or countdown card are shown
     * @param cardsPct share of the free height the cards get
     * @param textPct  text size of the page
     */
    PortraitLayout(int w, int h, float density, int bottom, boolean pills, boolean moon, boolean cards,
                   int cardsPct, int textPct) {
        this.w = w;
        this.h = h;
        this.bottom = bottom;
        this.density = density;
        this.text = Math.max(60, Math.min(130, textPct)) / 100f;
        margin = dp(12);
        gap = dp(6);
        int top = dp(pills ? 32 : 10);
        int free = Math.max(dp(200), bottom - gap - top);
        bandH = cards ? Math.round(free * Math.max(10, Math.min(45, cardsPct)) / 100f) : 0;
        int page = free - bandH - (cards ? gap : 0) - 3 * gap;
        headH = Math.round(page * 0.09f);
        clockH = Math.round(page * 0.26f);
        trioH = Math.round(page * 0.155f);
        prayH = page - headH - clockH - trioH;
        headT = top;
        clockT = headT + headH + gap;
        trioT = clockT + clockH + gap;
        prayT = trioT + trioH + gap;
        bandT = prayT + prayH + gap;
        int inner = w - 2 * margin;
        moonW = moon ? Math.round(inner * 0.26f) : 0;
        sideW = (inner - moonW - (moon ? 2 : 1) * gap) / 2;
        moonL = margin + sideW + gap;
    }

    private int dp(float v) { return Math.round(v * density); }

    /** Changes whenever the page needs new CSS. */
    String signature() { return w + "x" + h + ":" + prayT + ":" + prayH + ":" + bandH + ":" + moonW + ":" + text; }

    /**
     * Scale for each card so that they stand side by side in the band: each one fills its height at most, and all
     * shrink together when they are too wide. Never enlarged beyond maxScale.
     */
    static float[] fit(int[] cw, int[] ch, int availW, int availH, int gap, float maxScale) {
        float[] s = new float[cw.length];
        float total = 0f;
        for (int i = 0; i < cw.length; i++) {
            s[i] = Math.min(maxScale, availH / (float) Math.max(1, ch[i]));
            total += cw[i] * s[i];
        }
        float room = availW - gap * (cw.length - 1);
        if (total > room && total > 0f) for (int i = 0; i < s.length; i++) s[i] *= Math.max(0.05f, room / total);
        return s;
    }

    /** Pixels as vw: the page is exactly as wide as the screen, whatever its own pixel ratio is. */
    private String u(float px) { return String.format(Locale.US, "%.3fvw", px * 100f / w); }

    private String box(int top, int height) {
        return "position:absolute!important;top:" + u(top) + "!important;height:" + u(height) + "!important;";
    }

    private String wide() {
        return "left:" + u(margin) + "!important;right:" + u(margin) + "!important;width:auto!important;margin:0!important;";
    }

    /** Text size: the wanted share of the height, but never wider than maxW allows (both in pixels). */
    private String fs(float byHeight, float byWidth) {
        return "font-size:" + u(Math.min(byHeight * text, byWidth)) + "!important;";
    }

    String css() { return css(100); }

    /** @param sec size of the clock's seconds, percent of the hours: smaller seconds leave room for larger hours */
    String css(int sec) {
        float clock = 8f / (5f + 3f * sec / 100f);
        int inner = w - 2 * margin;
        float row = prayH / 5f;
        int card = Math.round(clockH * 0.74f), next = clockH - card;
        int big = clockH + gap + trioH;
        String round = "border-radius:" + u(dp(14)) + "!important;";
        String centre = "align-items:center!important;justify-content:center!important;";
        StringBuilder c = new StringBuilder();
        // wrappers step out of the way: the parts below are placed on the page itself
        c.append(".top-content{position:static!important;height:auto!important;overflow:visible!important}")
                .append(".top-content .content{position:static!important;display:block;margin:0!important}");
        // mosque name
        c.append(".top-content .header{").append(box(headT, headH)).append(wide()).append("display:flex;").append(centre).append("}")
                .append(".header h1{").append(fs(headH * 0.44f, w * 0.055f))
                .append("width:100%!important;padding:0!important;margin:0!important;line-height:1.12!important;white-space:normal!important;overflow:visible!important}");
        // clock card: time, both dates side by side, next prayer under it
        c.append(".content .middle-bloc{").append(box(clockT, clockH)).append(wide()).append("}")
                .append(".center-time{height:").append(u(card)).append("!important;padding:0!important;").append(round).append("}")
                .append(".content .currentTime{").append(fs(card * (sec < 100 ? 0.66f : 0.62f), inner * 0.205f * clock))
                .append("height:68%!important;line-height:1!important;margin:0!important;display:flex!important}")
                .append("#hijriDate,#gregorianDate{").append(fs(card * 0.19f, inner * 0.052f))
                .append("top:68%!important;line-height:1.3!important;opacity:1!important;animation:none!important;transition:none!important;white-space:nowrap}")
                .append("#hijriDate{left:46%!important;right:2%!important}#gregorianDate{left:2%!important;right:56%!important}")
                .append(".center-time:not(:has(#hijriDate)) #gregorianDate{left:0!important;right:0!important}")
                .append("#hijriDate img{height:1em!important;width:auto!important;margin:0!important}")
                .append(".content .next-prayer-bloc{height:").append(u(next)).append("!important;line-height:").append(u(next))
                .append("!important;margin:0!important;").append(fs(next * 0.56f, inner * 0.062f)).append("}")
                .append(".next-prayer-bloc img{height:1em!important;width:auto!important;margin:0 .4em!important;vertical-align:middle}");
        // sunrise (or imsak) right, Jumua (or Eid) left
        String side = box(trioT, trioH) + "width:" + u(sideW) + "!important;margin:0!important;display:flex!important;"
                + "flex-direction:column!important;";
        c.append(".top-content .content>div:first-child{").append(side).append("right:").append(u(margin)).append("!important;left:auto!important}")
                .append(".top-content .content>div:last-child{").append(side).append("left:").append(u(margin)).append("!important;right:auto!important}")
                .append(".content .custom-time{flex:1 1 0;min-height:0;width:100%!important;margin:0!important;padding:0!important;background:rgba(0,0,0,.45);")
                .append(round).append("display:flex;flex-direction:column;").append(centre)
                .append("line-height:1.2!important;").append(fs(trioH * 0.27f, sideW * 0.17f)).append("}")
                .append(".content .custom-time .time{").append(fs(trioH * 0.38f, sideW * 0.24f)).append("line-height:1.15!important}")
                .append(".joumouaa .prayer{display:flex;flex-wrap:wrap;justify-content:center;gap:0 .4em}");
        // the five prayers: one line each (name, time, iqama)
        c.append(".prayers{").append(box(prayT, prayH)).append(wide())
                .append("padding:0!important;display:flex!important;flex-direction:column!important;justify-content:space-between!important}")
                .append(".prayers>div{width:100%!important;height:").append(u(row - gap * 0.7f)).append("!important;padding:0 ").append(u(dp(16)))
                .append("!important;margin:0!important;").append(round)
                .append("display:flex!important;flex-direction:row!important;align-items:center!important;box-sizing:border-box}")
                .append(".prayers>div>div{line-height:1.15!important;margin:0!important;padding:0!important}")
                .append(".prayers .name{display:block!important;flex:1.1 1 0;text-align:start!important;").append(fs(row * 0.46f, inner * 0.072f)).append("}")
                .append(".prayers .time{flex:1 1 0;text-align:center!important;").append(fs(row * 0.58f, inner * 0.095f)).append("}")
                .append(".prayers .wait{flex:.8 1 0;justify-content:flex-end!important;opacity:.85;").append(fs(row * 0.42f, inner * 0.065f)).append("}")
                .append(".prayers>.prayer-highlighted{box-shadow:0 0 0 ").append(u(dp(1.5f))).append(" rgba(244,201,93,.9)}");
        // adhan / iqama countdown take the place of the clock, the hadith everything above the prayers
        c.append(".top-content .adhan-flash,.top-content .alarm-flash,.top-content .main-iqama-countdown{").append(box(clockT, big)).append(wide())
                .append("padding:0!important;").append(centre).append("}")
                .append(".top-content .adhan-flash{").append(fs(w * 0.14f, w * 0.15f)).append("}")
                .append(".top-content .alarm-flash{").append(fs(w * 0.075f, w * 0.08f)).append("}")
                .append(".adhan-flash img,.alarm-flash img{width:").append(u(w * 0.18f)).append("!important;height:auto!important}")
                .append(".top-content .main-iqama-countdown{display:flex;flex-direction:column}")
                .append(".main-iqama-countdown .text{").append(fs(w * 0.1f, w * 0.11f)).append("line-height:1.3!important}")
                .append(".main-iqama-countdown .countdown{").append(fs(w * 0.26f, w * 0.27f)).append("line-height:1.1!important}")
                .append(".random-hadith{").append(box(headT, prayT - gap - headT)).append(wide()).append("}")
                .append(".next-prayer-bloc-hadith{margin:0!important;").append(fs(w * 0.05f, w * 0.055f)).append("}");
        // full-screen slides: sizes made for a wide screen would leave tiny or cut text
        c.append(".iqama .top{").append(fs(w * 0.17f, w * 0.18f)).append("}.iqama .bottom{").append(fs(w * 0.075f, w * 0.08f))
                .append("bottom:").append(u(h - bottom + dp(12))).append("!important;padding:0!important}")
                .append(".slider li{height:").append(u(bottom - dp(20))).append("!important}.duaa li{height:")
                .append(u(bottom - dp(100))).append("!important;padding-top:0!important}")
                .append(".duaa li>div{box-sizing:border-box;padding:0 ").append(u(margin)).append("!important;").append(fs(w * 0.066f, w * 0.08f)).append("}")
                .append(".adhan,.douaa-between-adhan-iqama,.jumua-dhikr-reminder{").append(fs(w * 0.06f, w * 0.065f))
                .append("height:").append(u(h)).append("!important;box-sizing:border-box;padding:").append(u(dp(40))).append(" ")
                .append(u(dp(18))).append("!important}")
                .append(".adhan p,.douaa-between-adhan-iqama p,.jumua-dhikr-reminder .ar{font-size:1em!important;line-height:1.9!important;margin-top:1em!important}")
                .append(".adhan .title,.douaa-between-adhan-iqama .title,.jumua-dhikr-reminder .title,.adhkar-after-prayer .title{width:90%!important;")
                .append(fs(w * 0.065f, w * 0.07f)).append("height:auto!important}")
                .append(".message-slider .currentTimeShort{width:34vw!important}")
                .append(".store,.version,.logo{display:none!important}");
        c.append(SLIDES);
        return c.toString();
    }

    /** The page fixes its slide widths once while loading; after a turn of the phone they must follow the new width. */
    static final String SLIDES = ".duaa li{width:100vw!important}.duaa ul{width:1200vw!important}";
}
