"""Paints the inventory icons of the light bulbs (textures/item/lamp_bulb_*.png, burnt_out_bulb.png)
and writes their item models. The bulbs in a placed lamp are 3D: art/tools/kit/fittings.py.

Run from the repo root:  python3 art/tools/create_style/gen_bulb_items.py
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import ASSETS, BRASS  # noqa: E402
from item_outline import rim  # noqa: E402
from PIL import Image  # noqa: E402

ITEM_TEX = os.path.join(ASSETS, 'textures/item')


def hexa(h, a=255):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


# ---------------------------------------------------------------- item icons
GLASS_PAL = {'j': '#f4fbfc', 'g': '#d3e5eb', 'h': '#b2cbd4', 'i': '#8fb0bd'}
SMOKE_PAL = {'j': '#9a948b', 'g': '#6e6860', 'h': '#5a554f', 'i': '#46423e'}
LEAD = '#9aa09f'
WIRE = '#6b5a48'


def sprite(rx, ry, cy, neck_rows, cap, cap_rows, burnt=False):
    """A bulb lit from the top left: glass ellipse, neck, cap below, filament inside."""
    pal = SMOKE_PAL if burnt else GLASS_PAL
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    cx = 7.5

    def px(x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            im.putpixel((x, y), hexa(c))

    top = None
    for y in range(16):
        for x in range(16):
            dx, dy = (x - cx) / rx, (y - cy) / ry
            if dx * dx + dy * dy <= 1.0:
                top = y if top is None else top
                light = -0.6 * dx - 0.5 * dy
                c = pal['j'] if light > 0.55 else pal['g'] if light > -0.05 else pal['h'] if light > -0.5 else pal['i']
                px(x, y, c)
    bottom = int(cy + ry)
    # neck: a narrowing glass waist down to the cap
    y = bottom + 1
    for w in neck_rows:
        for x in range(8 - w, 8 + w):
            px(x, y, pal['h'] if x >= 8 else pal['g'])
        y += 1
    cap_top = y
    # lead-ins and the coil, seen through the glass
    fy = int(round(cy + 0.5))
    span = max(1, int(rx * 0.45))
    for x in (8 - span - 1, 8 + span):
        for yy in range(fy, cap_top):
            px(x, yy, LEAD if not burnt else '#6d6a66')
    for x in range(8 - span - 1, 8 + span + 1):
        if burnt and x in (7, 8):
            continue
        px(x, fy - (x % 2), WIRE if not burnt else '#2e2a27')
    # the cap
    for r in range(cap_rows):
        yy = cap_top + r
        if cap == 'screw':
            c0, c1 = (BRASS[1], BRASS[3]) if r % 2 == 0 else (BRASS[2], BRASS[4])
            for x in range(5, 11):
                px(x, yy, c0 if x < 9 else c1)
        else:   # bayonet: a plain shell with two pins
            for x in range(5, 11):
                px(x, yy, BRASS[1] if x < 8 else BRASS[2])
            if r == 1:
                px(4, yy, BRASS[3])
                px(11, yy, BRASS[3])
    yy = cap_top + cap_rows
    for x in (7, 8):   # the foot contact on its insulator
        px(x, yy, '#3a2a20' if cap == 'screw' else '#2c1f17')
    if yy + 1 < 16:
        px(7, yy + 1, BRASS[2])
        px(8, yy + 1, BRASS[3])
    return rim(im)


SPRITES = {
    'lamp_bulb_12v_10w': dict(rx=3.2, ry=3.2, cy=6.5, neck_rows=[2], cap='screw', cap_rows=3),
    'lamp_bulb_120v_60w': dict(rx=4.6, ry=4.4, cy=5.0, neck_rows=[3, 2], cap='screw', cap_rows=4),
    'lamp_bulb_240v_60w': dict(rx=4.6, ry=4.4, cy=5.0, neck_rows=[3, 2], cap='bayonet', cap_rows=4),
    'lamp_bulb_120v_100w': dict(rx=5.8, ry=5.3, cy=5.6, neck_rows=[3], cap='screw', cap_rows=3),
    'lamp_bulb_240v_100w': dict(rx=5.8, ry=5.3, cy=5.6, neck_rows=[3], cap='bayonet', cap_rows=3),
}


def items():
    os.makedirs(ITEM_TEX, exist_ok=True)
    for name, spec in SPRITES.items():
        sprite(**spec).save(os.path.join(ITEM_TEX, name + '.png'))
    sprite(**SPRITES['lamp_bulb_120v_60w'], burnt=True).save(os.path.join(ITEM_TEX, 'burnt_out_bulb.png'))
    for name in list(SPRITES) + ['burnt_out_bulb']:
        with open(os.path.join(ASSETS, 'models/item', name + '.json'), 'w') as fh:
            json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'voltaic:item/{name}'}}, fh,
                      indent=2)


if __name__ == '__main__':
    items()
