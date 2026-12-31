package com.moh.mawaqithome;

import java.util.Locale;

/**
 * Wide screens (TV, tablet, phone on its side) in the new look: one grid for the mosque page and the native cards,
 * in device pixels, so nothing can overlap at any size or aspect ratio.
 *
 *   countdown / moon |     mosque name      | weather
 *                    |   clock and dates    |
 *   Jumua            |     next prayer      | sunrise
 *   Isha  |  Maghrib  |  Asr  |  Dhuhr  |  Fajr
 *
 * Plain numbers and strings only: covered by WideLayoutTest.
 */
final class WideLayout {
    final int w, bottom, margin, gap;
    final int sideW, leftL, rightL, midL, midW;            // the two side columns and the middle
    final int top, upH, pillsH, headT, headH, clockT, clockH, nextH, prayT, prayH;
    final int cardH, factT, factH;                         // side columns: card on top, sunrise / Jumua under it
    private final int factFreeT, factFreeH;                // the same without a card above
    private final boolean left, right;

    /**
     * @param bottom first pixel of the app strip
     * @param margin distance to the edges of the screen
     * @param pillsH height of the line with the device name and "online", 0 = not shown
     * @param left   a card stands above Jumua
     * @param right  a card stands above sunrise
     */
    WideLayout(int w, int bottom, int margin, int pillsH, boolean left, boolean right) {
        this.w = w;
        this.bottom = bottom;
        this.margin = margin;
        this.pillsH = pillsH;
        this.left = left;
        this.right = right;
        gap = Math.max(4, Math.round(margin * 0.55f));
        int inner = w - 2 * margin;
        sideW = Math.round(inner * 0.225f);
        leftL = margin;
        rightL = w - margin - sideW;
        midL = margin + sideW + gap;
        midW = inner - 2 * (sideW + gap);
        top = Math.round(margin * 0.7f);
        int free = bottom - top - gap;                      // a gap above the strip
        prayH = Math.round((free - gap) * 0.39f);
        upH = free - gap - prayH;
        prayT = top + upH + gap;
        int mid = upH - pillsH - gap;                       // name + clock block (the next prayer hangs on the clock)
        headH = Math.round(mid * 0.25f);
        nextH = Math.round(mid * 0.19f);
        clockH = mid - headH - nextH;
        headT = top + pillsH;
        clockT = headT + headH + gap;
        factH = Math.round(upH * 0.2f);
        factT = top + upH - factH;
        cardH = upH - factH - gap;
        factFreeH = Math.round(upH * 0.45f);
        factFreeT = clockT + (clockH + nextH - factFreeH) / 2;
    }

    String signature() { return "w" + w + ":" + bottom + ":" + margin + ":" + pillsH + left + right; }

    private String u(float px) { return String.format(Locale.US, "%.3fvw", px * 100f / w); }

    private String box(int l, int t, int bw, int bh) {
        return "position:absolute!important;left:" + u(l) + "!important;top:" + u(t) + "!important;width:" + u(bw)
                + "!important;height:" + u(bh) + "!important;right:auto!important;bottom:auto!important;margin:0!important;"
                + "box-sizing:border-box!important;";
    }

    private String fs(float byHeight, float byWidth) {
        return "font-size:" + u(Math.min(byHeight, byWidth)) + "!important;";
    }

    private String fact(boolean card, int l) {
        return box(l, card ? factT : factFreeT, sideW, card ? factH : factFreeH);
    }

    private static final String CENTRE = "display:flex!important;align-items:center!important;justify-content:center!important;";

    /** Sunrise or Jumua: one line under a card, otherwise name over time like on the original page. */
    private String factText(String side, boolean card) {
        float h = card ? factH : factFreeH;
        String s = ".top-content .content>div:" + side;
        boolean de = "de".equals(I18n.lang());      // "Freitagsgebet" is twice as long as "الجمعة"
        return s + " .custom-time{" + (card ? "flex-direction:row!important;gap:.45em;" + fs(h * 0.42f, sideW * (de ? 0.08f : 0.115f))
                : "flex-direction:column!important;" + fs(h * 0.26f, sideW * 0.2f)) + "}"
                + s + " .custom-time .time{" + (card ? fs(h * 0.52f, sideW * (de ? 0.125f : 0.145f)) : fs(h * 0.36f, sideW * 0.27f))
                + "line-height:1.1!important}";
    }

    String css() { return css(100); }

    /** @param sec size of the clock's seconds, percent of the hours: smaller seconds leave room for larger hours */
    String css(int sec) {
        float clock = 8f / (5f + 3f * sec / 100f);
        String round = "border-radius:" + u(margin * 0.9f) + "!important;";
        float col = (w - 2 * margin - 4 * gap) / 5f;
        StringBuilder c = new StringBuilder();
        c.append(".top-content{position:static!important;height:auto!important;overflow:visible!important}")
                .append(".top-content .content{position:static!important;display:block;margin:0!important}");
        c.append(".top-content .header{").append(box(midL, headT, midW, headH)).append(CENTRE).append("}")
                .append(".header h1{").append(fs(headH * 0.52f, midW * 0.062f))
                .append("width:100%!important;padding:0!important;margin:0!important;line-height:1.15!important;"
                        + "white-space:normal!important;overflow:visible!important;text-align:center!important}");
        c.append(".content .middle-bloc{").append(box(midL, clockT, midW, clockH + nextH)).append("}")
                .append(".center-time{width:100%!important;height:").append(u(clockH)).append("!important;margin:0!important;padding:0!important;")
                .append(round).append("border-bottom-left-radius:0!important;border-bottom-right-radius:0!important}")
                .append(".content .currentTime{").append(fs(clockH * (sec < 100 ? 0.62f : 0.56f), midW * 0.185f * clock))
                .append("height:66%!important;line-height:1!important;margin:0!important;display:flex!important;align-items:center!important}")
                .append("#hijriDate,#gregorianDate{").append(fs(clockH * 0.18f, midW * 0.046f))
                .append("top:66%!important;line-height:1.3!important;opacity:1!important;animation:none!important;"
                        + "transition:none!important;white-space:nowrap}")
                .append("#hijriDate{left:49%!important;right:1%!important}#gregorianDate{left:1%!important;right:51%!important}")
                .append(".center-time:not(:has(#hijriDate)) #gregorianDate{left:0!important;right:0!important}")
                .append("#hijriDate img{height:1em!important;width:auto!important;margin:0!important}")
                .append(".content .next-prayer-bloc{width:100%!important;height:").append(u(nextH)).append("!important;line-height:")
                .append(u(nextH)).append("!important;margin:0!important;padding:0!important;").append(fs(nextH * 0.56f, midW * 0.06f))
                .append(round).append("border-top-left-radius:0!important;border-top-right-radius:0!important}")
                .append(".next-prayer-bloc img{height:1em!important;width:auto!important;margin:0 .4em!important;vertical-align:middle}");
        String fact = "display:flex!important;flex-direction:column!important;gap:" + u(gap / 2f) + "!important;";
        c.append(".top-content .content>div:first-child{").append(fact(right, rightL)).append(fact).append("}")
                .append(".top-content .content>div:last-child{").append(fact(left, leftL)).append(fact).append("}")
                .append(".content .custom-time{flex:1 1 0;min-height:0;width:100%!important;margin:0!important;padding:0!important;"
                        + "background:rgba(0,0,0,.45);line-height:1.15!important;").append(round)
                .append("display:flex;align-items:center!important;justify-content:center!important}")      // may be hidden by the page (imsak, Eid)
                .append(factText("first-child", right)).append(factText("last-child", left))
                .append(".joumouaa .prayer{display:flex;flex-wrap:wrap;justify-content:center;gap:0 .4em}");
        c.append(".prayers{").append(box(margin, prayT, w - 2 * margin, prayH))
                .append("padding:0!important;display:flex!important;flex-direction:row!important;gap:").append(u(gap)).append("!important}")
                .append(".prayers>div{flex:1 1 0!important;width:auto!important;min-width:0!important;height:100%!important;padding:")
                .append(u(prayH * 0.04f)).append(" 0!important;margin:0!important;box-sizing:border-box!important;").append(round)
                .append("display:flex!important;flex-direction:column!important;align-items:center!important;justify-content:space-evenly!important}")
                .append(".prayers>div>div{line-height:1.1!important;margin:0!important;padding:0!important;height:auto!important}")
                .append(".prayers .name{").append(fs(prayH * 0.2f, col * 0.21f)).append("}")
                .append(".prayers .time{").append(fs(prayH * 0.3f, col * 0.3f)).append("}")
                .append(".prayers .wait{").append(fs(prayH * 0.17f, col * 0.18f)).append("}");
        // adhan, iqama countdown and hadith take the whole room above the prayers
        int big = prayT - gap - clockT;
        c.append(".top-content .adhan-flash,.top-content .alarm-flash,.top-content .main-iqama-countdown{")
                .append(box(margin, clockT, w - 2 * margin, big)).append("padding:0!important;align-items:center!important;justify-content:center!important}")
                .append(".top-content .main-iqama-countdown{display:flex;flex-direction:column}")
                .append(".main-iqama-countdown .text{").append(fs(big * 0.24f, w * 0.07f)).append("line-height:1.25!important}")
                .append(".main-iqama-countdown .countdown{").append(fs(big * 0.5f, w * 0.16f)).append("line-height:1.1!important}")
                .append(".top-content .adhan-flash{").append(fs(big * 0.36f, w * 0.09f)).append("}")
                .append(".top-content .alarm-flash{").append(fs(big * 0.24f, w * 0.055f)).append("}")
                .append(".random-hadith{").append(box(margin, headT, w - 2 * margin, prayT - gap - headT)).append("}")
                .append(".store,.version,.logo{display:none!important}");
        return c.toString();
    }
}
