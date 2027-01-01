#!/usr/bin/env python3
"""Finishes the pictures: python3 tools/wiki/icons.py <folder with dump.json and shots/>

Cuts the sheets of item icons apart. Each was drawn on black and on white, which tells how much of each pixel is
see-through. And cuts the empty dark round opened machines away."""
import json, sys
from pathlib import Path
import numpy as np
from PIL import Image

at = Path(sys.argv[1])
names = json.loads((at / 'dump.json').read_text())['icons']
for n in range((len(names) + 239) // 240):
    b, w = (np.asarray(Image.open(at / f'shots/_icons-{n}-{c}.png').convert('RGB'), float) for c in ('black', 'white'))
    alpha = np.clip(255 - (w - b).mean(2), 0, 255)
    rgb = np.clip(b / np.maximum(alpha, 1)[..., None] * 255, 0, 255)
    sheet = Image.fromarray(np.dstack([rgb, alpha]).round().astype('uint8'), 'RGBA')
    for i, name in enumerate(names[n * 240:(n + 1) * 240]):
        x, y = 8 + i % 12 * 80, 8 + i // 12 * 80
        sheet.crop((x, y, x + 64, y + 64)).save(at / f"shots/icon-{name.split(':')[1]}.png", optimize=True)
for f in at.glob('shots/*-b.png'):
    if not f.name.startswith(('ready-', 'nuclear-index')):
        continue
    im = Image.open(f).convert('RGB')
    a = np.asarray(im, int)
    there = (abs(a - a[20, 20]).max(2) > 10)
    there[:8], there[-8:], there[:, :8], there[:, -8:] = False, False, False, False
    ys, xs = there.any(1).nonzero()[0], there.any(0).nonzero()[0]
    box = (max(6, xs[0] - 30), max(6, ys[0] - 30), min(im.width - 6, xs[-1] + 30), min(im.height - 6, ys[-1] + 30))
    if box[2] - box[0] < im.width - 20:
        im.crop(box).save(f, optimize=True)
print(len(names), 'icons')
