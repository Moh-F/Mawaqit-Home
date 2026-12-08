#!/usr/bin/env python3
"""Draw the Samsung TV (Tizen) launcher icon: 512x512, 24-bit RGB, full-bleed background.

The TV launcher fits the config.xml icon into a SQUARE tile without keeping the aspect ratio, so a
512x423 image (Samsung's size for the Seller Office store listing only) comes out stretched. The mosque
is drawn in 512x423 design units and centred in the square; no transparency, everything important
inside the centre (a rounded/squircle mask may be applied). Run: python3 tools/tizen_icon.py
"""
import os
from PIL import Image, ImageDraw, ImageFilter

W, H, S = 512, 512, 4            # final size, supersampling factor
DY = (H - 423) / 2 - 6           # design is 512x423: centre it vertically (a little higher, the base is heavy)
w, h = W * S, H * S
GOLD = (244, 201, 93)
img = Image.new('RGB', (w, h))
px = ImageDraw.Draw(img)
top, bot = (14, 74, 58), (31, 133, 98)
for y in range(h):               # diagonal-ish vertical gradient
    t = y / (h - 1)
    px.line([(0, y), (w, y)], fill=tuple(int(top[i] + (bot[i] - top[i]) * t) for i in range(3)))

# soft halo behind the dome
halo = Image.new('L', (w, h), 0)
ImageDraw.Draw(halo).ellipse([w / 2 - 150 * S, (60 + DY) * S, w / 2 + 150 * S, (360 + DY) * S], fill=60)
halo = halo.filter(ImageFilter.GaussianBlur(30 * S))
img = Image.composite(Image.new('RGB', (w, h), (255, 255, 255)), img, halo)
d = ImageDraw.Draw(img)

def R(x0, y0, x1, y1):           # 512x423 design units -> supersampled box
    return [x0 * S, (y0 + DY) * S, x1 * S, (y1 + DY) * S]

cx = W / 2
base_y = 318                     # mosque sits in the middle ~60 % of the height
# base
d.rectangle(R(cx - 150, base_y, cx + 150, base_y + 20), fill=GOLD)
# dome: half-ellipse on a short drum
d.rectangle(R(cx - 86, base_y - 46, cx + 86, base_y), fill=GOLD)
d.ellipse(R(cx - 86, base_y - 150, cx + 86, base_y - 6), fill=GOLD)
d.polygon([(cx * S, (base_y - 178 + DY) * S), ((cx - 22) * S, (base_y - 140 + DY) * S), ((cx + 22) * S, (base_y - 140 + DY) * S)], fill=GOLD)
# finial + crescent
d.rectangle(R(cx - 3, base_y - 200, cx + 3, base_y - 170), fill=GOLD)
m = Image.new('L', (w, h), 0)
md = ImageDraw.Draw(m)
md.ellipse(R(cx - 20, base_y - 244, cx + 20, base_y - 204), fill=255)
md.ellipse(R(cx - 9, base_y - 250, cx + 25, base_y - 212), fill=0)          # bite out of the disc -> crescent
img.paste(GOLD, (0, 0), m)
d = ImageDraw.Draw(img)
# minarets
for sx in (-1, 1):
    mx = cx + sx * 122
    d.rectangle(R(mx - 13, base_y - 150, mx + 13, base_y), fill=GOLD)
    d.rectangle(R(mx - 19, base_y - 110, mx + 19, base_y - 100), fill=GOLD)      # balcony
    d.polygon([(mx * S, (base_y - 196 + DY) * S), ((mx - 15) * S, (base_y - 150 + DY) * S), ((mx + 15) * S, (base_y - 150 + DY) * S)], fill=GOLD)
# door
d.ellipse(R(cx - 20, base_y - 58, cx + 20, base_y - 18), fill=(20, 92, 70))
d.rectangle(R(cx - 20, base_y - 38, cx + 20, base_y), fill=(20, 92, 70))

out = img.resize((W, H), Image.LANCZOS)
path = os.path.join(os.path.dirname(__file__), '..', 'tizen', 'icon.png')
out.save(path, optimize=True)
print('wrote', os.path.normpath(path), out.size, out.mode)
