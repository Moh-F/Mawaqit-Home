#!/usr/bin/env python3
"""Draw the Samsung TV (Tizen) launcher icons: 24-bit RGB, full-bleed background, mosque centred.

What the 2017 TV (UE50MU6170, Tizen 3.0) does with the config.xml icon (checked with `sdb shell 0 vd_applist`):
it makes its own copies in /opt/share/webappservice/apps_icon/ - Panel/<id>/250x250.png (apps list) and
FirstScreen/<id>/245x138.png (the home bar) - and STRETCHES the icon to each size, ignoring its aspect ratio.
Store apps get a separate wide tile from Samsung; a sideloaded app only has config.xml. Tested on that TV: with two <icon> entries it takes the first one only, for both places. So we ship ONE
wide icon (Moh's choice: the home bar is what he sees every day; the apps list shows it a little narrow):
  tizen/icon.png  490x276  ~16:9  (home bar, 2x of 245x138)
Run: python3 tools/tizen_icon.py
"""
import os
from PIL import Image, ImageDraw, ImageFilter

S = 4                            # supersampling factor
GOLD = (244, 201, 93)
DOOR = (20, 92, 70)
# The mosque is drawn in "design units": x 106..406, y 74..338 (centre 256, 206).
MX, MY = 256, 206


def draw(W, H, k):
    """W x H icon, mosque scaled by k (1 = 300 design units wide)."""
    w, h = W * S, H * S
    img = Image.new('RGB', (w, h))
    px = ImageDraw.Draw(img)
    top, bot = (14, 74, 58), (31, 133, 98)
    for y in range(h):
        t = y / (h - 1)
        px.line([(0, y), (w, y)], fill=tuple(int(top[i] + (bot[i] - top[i]) * t) for i in range(3)))

    ox, oy = W / 2, H / 2 - 2 * k  # mosque centre on the canvas (a little high: the base is heavy)

    def X(x): return (ox + (x - MX) * k) * S
    def Y(y): return (oy + (y - MY) * k) * S
    def R(x0, y0, x1, y1): return [X(x0), Y(y0), X(x1), Y(y1)]
    def P(*pts): return [(X(a), Y(b)) for a, b in pts]

    halo = Image.new('L', (w, h), 0)
    ImageDraw.Draw(halo).ellipse(R(106, 56, 406, 356), fill=60)
    halo = halo.filter(ImageFilter.GaussianBlur(30 * k * S))
    img = Image.composite(Image.new('RGB', (w, h), (255, 255, 255)), img, halo)
    d = ImageDraw.Draw(img)

    cx, by = 256, 318
    d.rectangle(R(cx - 150, by, cx + 150, by + 20), fill=GOLD)                       # base
    d.rectangle(R(cx - 86, by - 46, cx + 86, by), fill=GOLD)                         # drum
    d.ellipse(R(cx - 86, by - 150, cx + 86, by - 6), fill=GOLD)                      # dome
    d.polygon(P((cx, by - 178), (cx - 22, by - 140), (cx + 22, by - 140)), fill=GOLD)
    d.rectangle(R(cx - 3, by - 200, cx + 3, by - 170), fill=GOLD)                    # finial
    m = Image.new('L', (w, h), 0)
    md = ImageDraw.Draw(m)
    md.ellipse(R(cx - 20, by - 244, cx + 20, by - 204), fill=255)
    md.ellipse(R(cx - 9, by - 250, cx + 25, by - 212), fill=0)                       # crescent
    img.paste(GOLD, (0, 0), m)
    d = ImageDraw.Draw(img)
    for sx in (-1, 1):                                                               # minarets
        mx = cx + sx * 122
        d.rectangle(R(mx - 13, by - 150, mx + 13, by), fill=GOLD)
        d.rectangle(R(mx - 19, by - 110, mx + 19, by - 100), fill=GOLD)
        d.polygon(P((mx, by - 196), (mx - 15, by - 150), (mx + 15, by - 150)), fill=GOLD)
    d.ellipse(R(cx - 20, by - 58, cx + 20, by - 18), fill=DOOR)                      # door
    d.rectangle(R(cx - 20, by - 38, cx + 20, by), fill=DOOR)
    return img.resize((W, H), Image.LANCZOS)


here = os.path.join(os.path.dirname(__file__), '..', 'tizen')
for name, W, H, k in (('icon.png', 490, 276, 0.72),):
    out = draw(W, H, k)
    p = os.path.normpath(os.path.join(here, name))
    out.save(p, optimize=True)
    print('wrote', p, out.size, out.mode)
