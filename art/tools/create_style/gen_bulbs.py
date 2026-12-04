#!/usr/bin/env python3
"""Lamp socket and light bulbs.

The lamp socket (voltaic:incandescent_lamp, hanging model, FACING=DOWN) is the andesite rose, brass
socket and wire guard that gen_andesite.py used to draw with a bulb built in. The bulb is now its own
pair of multipart models, picked by the blockstate's `bulb` (shape) and `filament` (state):

  bulb_<shape>_glass_<state>     translucent glass envelope (lit/dim glass glows)
  bulb_<shape>_filament_<state>  cutout filament and its two lead-in wires (full-bright when lit)

shape: small (12 V 10 W), standard (60 W), large (100 W); state: cold, dim, lit, burnt (a burnt
bulb's glass is blackened by evaporated tungsten and its filament is parted).

Also writes the glass and filament textures (textures/block/style/bulb_*.png), the blockstate, the
bulb and burnt-bulb item icons (textures/item/lamp_bulb_*.png, burnt_out_bulb.png) and item models.
120 V bulbs have an Edison screw cap, 240 V ones a bayonet cap, as in the countries that use them.

Anchors are unchanged from gen_andesite.py: + post (4.5, 13, 8), - post (11.5, 13, 8).

Run from the repo root:  python3 art/tools/create_style/gen_bulbs.py
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import ASSETS, ORIG, BRASS, canvas, put, save  # noqa: E402
from gen_andesite import AModel, CASING, ALLOY, BRASS_BLOCK, T  # noqa: E402
from item_outline import rim  # noqa: E402
from PIL import Image  # noqa: E402

SHAPES = ('small', 'standard', 'large')
STATES = ('cold', 'dim', 'lit', 'burnt')
# blockstate `bulb` values per shape
BULBS = {'small': ['12v_10w'], 'standard': ['120v_60w', '240v_60w'], 'large': ['120v_100w', '240v_100w']}
ITEM_TEX = os.path.join(ASSETS, 'textures/item')


# ---------------------------------------------------------------- textures
def hexa(h, a=255):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


GLASS = {   # (body colour, highlight, alpha of body)
    'cold': ('#cfe2ea', '#ffffff', 118),
    'dim': ('#ff9a3c', '#ffd7a0', 150),
    'lit': ('#fff1c4', '#ffffff', 215),
    'burnt': ('#4e4842', '#7a736a', 190),
}
FILAMENT = {'cold': '#5a5652', 'dim': '#ff7a1e', 'lit': '#fffbe8', 'burnt': '#3e3a37'}


def tex_glass(state):
    """Glass seen through: a faint tint, a soft vertical sheen and one bright glint. World-aligned UVs
    put a slice of this on every face, so it is kept smooth rather than patterned."""
    body, hi, alpha = GLASS[state]
    br, bg, bb, _ = hexa(body)
    hr, hg, hb, _ = hexa(hi)
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            # a sheen band down the left third, darker towards the right edge
            k = max(0.0, 1 - abs(x - 4) / 4.0) * 0.45
            d = 1 - 0.18 * (x / 15)
            r = int((br * d) * (1 - k) + hr * k)
            g = int((bg * d) * (1 - k) + hg * k)
            b = int((bb * d) * (1 - k) + hb * k)
            a = int(alpha * (0.85 + 0.15 * (x / 15)))
            if state == 'burnt' and y < 6:   # the deposit is heaviest above the filament
                r, g, b, a = int(r * 0.8), int(g * 0.8), int(b * 0.8), min(255, a + 30)
            im.putpixel((x, y), (min(r, 255), min(g, 255), min(b, 255), a))
    for x, y in ((3, 3), (4, 3), (3, 4)):
        im.putpixel((x, y), hexa(hi, min(255, alpha + 80)))
    return im


def tex_filament(state):
    im = canvas()
    c = FILAMENT[state]
    for y in range(16):
        for x in range(16):
            put(im, x, y, c)
    if state in ('dim', 'lit'):
        core = '#ffd060' if state == 'dim' else '#ffffff'
        for x in range(16):
            for y in (7, 8):
                put(im, x, y, core)
    return im


def tex_lead():
    im = canvas()
    for y in range(16):
        for x in range(16):
            put(im, x, y, '#b9bebd' if x % 4 else '#8e9392')
    return im


def write_textures():
    for s in STATES:
        save(tex_glass(s), f'bulb_glass_{s}')
        save(tex_filament(s), f'bulb_filament_{s}')
    save(tex_lead(), 'bulb_lead')


# ---------------------------------------------------------------- models
def socket():
    """The socket alone: gen_andesite's lamp without its bulb."""
    m = AModel('incandescent_lamp', {
        'casing': CASING, 'alloy': ALLOY, 'brass': BRASS_BLOCK, 'bakelite': T + 'bakelite', 'terminal': T + 'terminal',
    }, CASING)
    m.render_type = 'minecraft:cutout'
    m.box('rose', (3, 15, 3), (13, 16, 13), 'casing', cull=('up',))
    m.box('rose_dome', (6, 14, 6), (10, 15, 10), 'bakelite')
    m.post_down(4.5, 8, 15, '+', 1.25)
    m.post_down(11.5, 8, 15, '-', 1.25)
    m.box('stem', (7.5, 12, 7.5), (8.5, 14, 8.5), 'alloy')
    m.box('socket', (6.5, 10.5, 6.5), (9.5, 12, 9.5), 'brass')
    m.box('collar', (6, 9.5, 6), (10, 10.5, 10), 'brass')
    # the shell's mouth, dark inside: seen when no bulb is in
    m.box('socket_mouth', (6.75, 9.45, 6.75), (9.25, 9.5, 9.25), 'bakelite', faces=('down',))
    for nm, f, t in (('n', (7.75, 4, 4), (8.25, 9.5, 4.5)), ('s', (7.75, 4, 11.5), (8.25, 9.5, 12)),
                     ('w', (4, 4, 7.75), (4.5, 9.5, 8.25)), ('e', (11.5, 4, 7.75), (12, 9.5, 8.25))):
        m.box(f'cage_post_{nm}', f, t, 'alloy')
    for y in (4.0, 6.75, 9.0):
        m.box(f'cage_ring_n_{y}', (4, y, 4), (12, y + 0.5, 4.5), 'alloy')
        m.box(f'cage_ring_s_{y}', (4, y, 11.5), (12, y + 0.5, 12), 'alloy')
        m.box(f'cage_ring_w_{y}', (4, y, 4.5), (4.5, y + 0.5, 11.5), 'alloy')
        m.box(f'cage_ring_e_{y}', (11.5, y, 4.5), (12, y + 0.5, 11.5), 'alloy')
    for nm, f, t in (('n', (7.75, 9.05, 4.5), (8.25, 9.45, 6)), ('s', (7.75, 9.05, 10), (8.25, 9.45, 11.5)),
                     ('w', (4.5, 9.05, 7.75), (6, 9.45, 8.25)), ('e', (10, 9.05, 7.75), (11.5, 9.45, 8.25))):
        m.box(f'cage_spoke_{nm}', f, t, 'alloy')
    m.write(os.path.join(ORIG, 'incandescent_lamp.json'))


# Glass stacks, top to bottom (from, to), hanging below the collar at y 9.5; the filament's height
# and half-length; the lead-ins' x.
GEOMETRY = {
    'small': dict(glass=[((7.25, 9, 7.25), (8.75, 9.5, 8.75)), ((6.5, 6.75, 6.5), (9.5, 9, 9.5)),
                         ((7, 6.25, 7), (9, 6.75, 9))],
                  fil_y=7.5, fil_half=0.6, stem=((7.6, 8, 7.6), (8.4, 9, 8.4))),
    'standard': dict(glass=[((7, 9, 7), (9, 9.5, 9)), ((6.5, 8, 6.5), (9.5, 9, 9.5)), ((6, 5.5, 6), (10, 8, 10)),
                            ((6.5, 4.75, 6.5), (9.5, 5.5, 9.5)), ((7.75, 4.25, 7.75), (8.25, 4.75, 8.25))],
                     fil_y=6.5, fil_half=0.85, stem=((7.6, 7.25, 7.6), (8.4, 9, 8.4))),
    'large': dict(glass=[((7, 9, 7), (9, 9.5, 9)), ((6, 8, 6), (10, 9, 10)), ((5, 4.75, 5), (11, 8, 11)),
                         ((5.75, 4, 5.75), (10.25, 4.75, 10.25)), ((7.75, 3.5, 7.75), (8.25, 4, 8.25))],
                  fil_y=6.0, fil_half=1.1, stem=((7.55, 7, 7.55), (8.45, 9, 8.45))),
}


def glass(shape, state):
    g = GEOMETRY[shape]
    lit = state in ('dim', 'lit')
    m = AModel(f'bulb_{shape}_glass_{state}', {'glass': T + f'bulb_glass_{state}'}, T + 'bulb_glass_cold')
    m.render_type = 'minecraft:translucent'
    boxes = g['glass']
    for i, (f, t) in enumerate(boxes):
        faces = ['north', 'south', 'east', 'west']
        # a face lying inside its neighbour would show as a second pane: only the exposed caps
        if i == len(boxes) - 1 or boxes[i + 1][1][0] - boxes[i + 1][0][0] < t[0] - f[0]:
            faces.append('down')
        if i > 0 and boxes[i - 1][1][0] - boxes[i - 1][0][0] < t[0] - f[0]:
            faces.append('up')
        el = m.box(f'glass_{i}', f, t, 'glass', faces=tuple(faces))
        if lit:
            m.glow(el)
            el['neoforge_data']['block_light'] = 15 if state == 'lit' else 11
    sf, st = g['stem']   # the glass stem the lead-ins are sealed into
    el = m.box('stem', sf, st, 'glass', faces=('north', 'south', 'east', 'west', 'down'))
    if lit:
        m.glow(el)
    m.write()


def filament(shape, state):
    g = GEOMETRY[shape]
    lit = state in ('dim', 'lit')
    m = AModel(f'bulb_{shape}_filament_{state}', {
        'filament': T + f'bulb_filament_{state}', 'lead': T + 'bulb_lead',
    }, T + 'bulb_lead')
    m.render_type = 'minecraft:cutout'
    y, h = g['fil_y'], g['fil_half']
    x0, x1 = 8 - h, 8 + h
    for nm, x in (('lead_a', x0), ('lead_b', x1)):
        m.box(nm, (x - 0.125, y, 7.875), (x + 0.125, 9.5, 8.125), 'lead')
    if state == 'burnt':
        # parted near the middle, the two ends sagging apart
        m.box('coil_a', (x0, y - 0.25, 7.8), (7.75, y + 0.25, 8.2), 'filament')
        m.box('coil_b', (8.35, y - 0.45, 7.8), (x1, y + 0.05, 8.2), 'filament')
    else:
        el = m.box('coil', (x0, y - 0.25, 7.8), (x1, y + 0.25, 8.2), 'filament')
        if lit:
            m.glow(el)
            el['neoforge_data']['block_light'] = 15 if state == 'lit' else 12
    m.write()


# Blockstate rotations of the hanging model, as the old variants had them.
FACINGS = {'down': {}, 'up': {'x': 180}, 'south': {'x': 90}, 'west': {'x': 90, 'y': 90},
           'north': {'x': 90, 'y': 180}, 'east': {'x': 90, 'y': 270}}


def blockstate():
    parts = []
    for facing, rot in FACINGS.items():
        parts.append({'when': {'facing': facing}, 'apply': {'model': 'voltaic:block/incandescent_lamp', **rot}})
        for shape in SHAPES:
            for state in STATES:
                when = {'facing': facing, 'bulb': '|'.join(BULBS[shape]), 'filament': state}
                for part in ('filament', 'glass'):
                    parts.append({'when': when, 'apply': {'model': f'voltaic:block/bulb_{shape}_{part}_{state}', **rot}})
    with open(os.path.join(ASSETS, 'blockstates/incandescent_lamp.json'), 'w') as fh:
        json.dump({'multipart': parts}, fh, indent=2)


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
    write_textures()
    socket()
    for shape in SHAPES:
        for state in STATES:
            glass(shape, state)
            filament(shape, state)
    blockstate()
    items()
    for old in ('models/block/incandescent_lamp_on.json', 'textures/block/style/andesite_bulb.png',
                'textures/block/style/andesite_bulb_on.png'):
        p = os.path.join(ASSETS, old)
        if os.path.exists(p):
            os.remove(p)
