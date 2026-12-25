#!/usr/bin/env python3
"""Puts the rendered words and props together into the mod's logo, banner and icon, and the README's small pictures.

    python3 art/tools/branding/compose.py <words_dir> <props_dir> <out_dir>

See README.md for the renders it needs. Sizes are in pixels of a 3000 px wide banner; everything is saved from that.
"""
import math
import os
import sys
from PIL import Image, ImageChops, ImageFilter

INK = (14, 11, 16, 255)
words_dir, props_dir, out = sys.argv[1:4]
os.makedirs(os.path.join(out, 'readme'), exist_ok=True)


def dilate(mask, r):
    """Grows a mask by r pixels with round corners."""
    big = Image.new('L', mask.size)
    for i in range(16):
        a = math.tau * i / 16
        big = ImageChops.lighter(big, ImageChops.offset(mask, round(r * math.cos(a)), round(r * math.sin(a))))
    return ImageChops.lighter(big, mask.filter(ImageFilter.MaxFilter(2 * (r // 2) + 1)))


def inked(im, r):
    """The picture with a black outline r pixels wide."""
    pad = Image.new('RGBA', (im.width + 4 * r, im.height + 4 * r))
    pad.paste(im, (2 * r, 2 * r))
    base = Image.new('RGBA', pad.size, INK)
    base.putalpha(dilate(pad.getchannel('A'), r))
    base.alpha_composite(pad)
    return base


def word(name):
    return Image.open(os.path.join(words_dir, name + '.png')).convert('RGBA')


def wordmark(names, r=13):
    size = word(names[0]).size
    im = Image.new('RGBA', (size[0] + 4 * r, size[1] + 4 * r))
    for n in names:
        im.alpha_composite(inked(word(n), r))
    return im.crop(im.getbbox())


def prop(name, size, r=11):
    im = Image.open(os.path.join(props_dir, name + '.png')).convert('RGBA')
    im = im.crop(im.getbbox())
    k = size / max(im.size)
    return inked(im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS), r)


def save(im, name, width=None):
    if width:
        im = im.resize((width, round(im.height * width / im.width)), Image.LANCZOS)
    im.save(os.path.join(out, name))
    print(name, im.size)


logo = wordmark(['tagline', 'voltaic', 'create'])
plain = wordmark(['voltaic', 'create'])
save(plain, 'logo.png', 2000)

# Banner: machines at the back, parts in front of them, the words over everything. (name, size, centre x, centre y)
W, H = 3000, 1000
LEFT = [('alternator', 640, 390, 345), ('rectifier', 380, 655, 800), ('battery', 430, 265, 690), ('triode', 260, 455, 865), ('inductor', 210, 95, 880)]
RIGHT = [('transformer', 640, 2610, 345), ('heater', 370, 2340, 805), ('oscilloscope', 450, 2735, 690), ('timer', 260, 2545, 880), ('led', 230, 2905, 870)]
banner = Image.new('RGBA', (W, H))
for name, size, x, y in LEFT + RIGHT:
    p = prop(name, size)
    banner.alpha_composite(p, (max(0, min(W - p.width, x - p.width // 2)), max(0, min(H - p.height, y - p.height // 2))))
k = 1960 / logo.width
mark = logo.resize((1960, round(logo.height * k)), Image.LANCZOS)
banner.alpha_composite(mark, ((W - mark.width) // 2, (H - mark.height) // 2))
save(banner, 'banner.png', 2400)

# Icon: the V and its bolt on a dark tile in a copper frame, drawn on a 16 x 16 grid like a block face.
g = 64
tile = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16):
        d = min(x, y, 15 - x, 15 - y)
        lit = x + y < 15
        c = {0: (236, 138, 98) if lit else (140, 55, 38), 1: (200, 92, 62) if lit else (172, 72, 48), 2: (24, 20, 36) if lit else (52, 48, 78)}.get(d)
        if c is None:
            t = y / 15
            c = tuple(round(a + (b - a) * t) for a, b in zip((52, 52, 84), (30, 28, 50)))
        if (x in (1, 14)) and (y in (1, 14)):
            c = (255, 206, 160)
        tile.putpixel((x, y), c + (255,))
icon = tile.resize((16 * g, 16 * g), Image.NEAREST)
for n, wide, x, y in (('icon_v', 690, 512, 505), ('icon_bolt', 430, 512, 520)):
    im = word(n)
    im = im.crop(im.getbbox())
    im = inked(im.resize((wide, round(im.height * wide / im.width)), Image.LANCZOS), 16)
    icon.alpha_composite(im, (x - im.width // 2, y - im.height // 2))
save(icon, 'icon.png', 512)

# README: one machine beside each line of the tour, all in pictures of the same size.
for name in ('power', 'wiring', 'machines', 'instruments', 'radio'):
    p = prop('readme_' + name, 960, 24)
    p.thumbnail((236, 236), Image.LANCZOS)
    im = Image.new('RGBA', (240, 240))
    im.alpha_composite(p, ((240 - p.width) // 2, (240 - p.height) // 2))
    save(im, os.path.join('readme', name + '.png'))
