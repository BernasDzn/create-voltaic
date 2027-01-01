#!/usr/bin/env python3
"""Cuts the sheets of item icons apart: python3 tools/wiki/icons.py <folder with dump.json and shots/>

Each sheet was drawn on black and on white, which tells how much of each pixel is see-through."""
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
print(len(names), 'icons')
