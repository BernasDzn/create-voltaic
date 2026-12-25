#!/usr/bin/env python3
"""Thermopile: a hot plate, a layer of thermocouples in an andesite frame, and copper fins on top.

From the bottom: an iron plate that years over a fire have tempered straw, purple and blue; two rows
of cells (dark zinc antimonide blocks joined by constantan strips) seen between andesite corner
posts; the cold plate; seven copper fins that run from front to back; and a bakelite bridge across
them with the + and - posts and the link that joins the two sections: two straps side by side for
parallel, one across for series.

Writes models/block/thermopile{,_series}{,_burnt}.json, textures/block/style/thermopile_{plate,cells,
cells_burnt}.png, the blockstate (facing x series x burnt) and the item model.

Anchors (model pixels): + post (4, 16.25, 8), - post (12, 16.25, 8).

Run from the repo root:  python3 art/tools/create_style/gen_thermopile.py
"""
import json, math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import ASSETS, FACES, ANDESITE, BAKELITE, BRASS, canvas, put, save, Model

NAME = 'thermopile'
SIDES = ('north', 'south', 'east', 'west')
IRON = ['#6b6a6b', '#595858', '#4f4f4f', '#3f3e42']
# steel that has been hot: straw at 220 degrees, purple at 280, blue at 310
STRAW = ['#a08a55', '#8a7446']
PURPLE = ['#6d5568', '#5a4657']
BLUE = ['#56657f', '#475369']
# zinc antimonide: a dark semiconductor with a silver-blue sheen; constantan: a pale coppery grey
ZNSB = ['#7d8ea6', '#5f6e87', '#46536a', '#333d4f']
CONSTANTAN = ['#cdbfa9', '#a8987f', '#7d6f5b']
CHAR = ['#4a3f3a', '#352c28', '#271f1c', '#1b1513']
FINS = [1.5 + 2 * i for i in range(7)]


def mix(a, b, k):
    """{a} and {b} blended, {k} of the way to {b}."""
    return '#' + ''.join('%02x' % round(int(a[i:i + 2], 16) * (1 - k) + int(b[i:i + 2], 16) * k) for i in (1, 3, 5))


def tex_plate():
    """The hot plate from below: blue in the middle, where the fire is, then purple, straw and plain
    iron. The two bottom rows are its sides, which only the tips of the flames reach."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5)) * 0.4 + math.hypot(x - 7.5, y - 7.5) * 0.6
            pal = BLUE if d < 3 else PURPLE if d < 4.6 else STRAW if d < 6.2 else IRON[1:3]
            put(im, x, y, pal[(x + y) % 4 == 0])
    for x in range(16):
        d = abs(x - 7.5)
        for y, base, k in ((14, IRON[0], 0.15), (15, IRON[2], 0.45)):
            tint = PURPLE[0] if d < 2 else STRAW[0] if d < 6 else base
            put(im, x, y, IRON[3] if x == 15 else mix(base, tint, k if d < 5 else k / 2))
    return im


def tex_cells(burnt):
    """The couples side by side: a block of zinc antimonide, a thin constantan leg, and the strips
    that join them, over one gap and under the next, so that the current goes up and down through
    all of them in a row."""
    im = canvas()
    pal, leg = (CHAR, CHAR) if burnt else (ZNSB, CONSTANTAN)
    for y in range(16):
        for x in range(16):
            col, row = x % 4, y % 4
            c = [pal[0], pal[1], BAKELITE[3], leg[1]][col]
            if row == 0 and col > 0:
                c = leg[0] if col < 3 else leg[1]             # over: from the block to its own leg
            elif row == 3 and col in (3, 0, 1):
                c = leg[2] if col == 3 else leg[1]            # under: from the leg to the next block
            elif row in (0, 3):
                c = pal[2] if col < 2 else BAKELITE[3]
            if burnt and (x * 5 + y * 7) % 9 == 0:
                c = CHAR[3]
            put(im, x, y, c)
    if burnt:                                                 # beads of what ran out
        for x, y in ((2, 2), (5, 1), (9, 2), (12, 1)):
            put(im, x, y, ZNSB[0])
            put(im, x, y + 1, ZNSB[1])
    return im


def model(series, burnt):
    m = Model(NAME + ('_series' if series else '') + ('_burnt' if burnt else ''), {
        'plate': 'voltaic:block/style/thermopile_plate',
        'cells': 'voltaic:block/style/thermopile_cells' + ('_burnt' if burnt else ''),
        'casing': 'create:block/andesite_casing',
        'fin': 'minecraft:block/copper_block',
        'box': 'voltaic:block/style/bakelite',
        'brass': 'create:block/brass_block',
        'terminal': 'voltaic:block/style/terminal',
    }, 'create:block/andesite_casing')
    m.box('hot_plate', (0, 0, 0), (16, 2, 16), 'plate', cull=('down',) + SIDES)
    m.box('cells', (1.5, 2, 1.5), (14.5, 6, 14.5), 'cells', faces=SIDES,
          uv={f: [0, 0, 13, 4] for f in SIDES})
    # the andesite frame, from the edges of the casing: its corner posts, and round the cold plate
    for x in (1, 13.5):
        for z in (1, 13.5):
            m.box('corner', (x, 2, z), (x + 1.5, 6, z + 1.5), 'casing', faces=SIDES, uv={f: [0, 5, 1.5, 9] for f in SIDES})
    m.box('cold_plate', (1, 6, 1), (15, 8, 15), {**{f: 'casing' for f in SIDES}, 'up': 'fin', 'down': 'casing'},
          uv={f: [1, 0, 15, 2] for f in SIDES})
    for i, x in enumerate(FINS):
        m.box(f'fin_{i}', (x, 8, 1.5), (x + 1, 13, 14.5), 'fin', faces=SIDES + ('up',))
    # brass tie rods hold the fins together, front and back
    for z in (3.5, 11.5):
        m.box('rod', (1, 10, z), (15, 11, z + 1), 'brass', faces=('east', 'west', 'up', 'down', 'north', 'south'))
    m.box('bridge', (2, 12, 6), (14, 14, 10), 'box')
    m.box('plate', (5.5, 6.5, 0.75), (10.5, 7.5, 1), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    if series:
        m.box('link', (6, 14, 7.5), (10, 14.5, 8.5), 'brass', faces=SIDES + ('up',))
    else:
        for z in (6.5, 8.5):
            m.box('link', (6, 14, z), (10, 14.5, z + 1), 'brass', faces=SIDES + ('up',))
    for x in (6.25, 9):
        for z in (6.625, 8.625) if not series else (7.625,):
            m.box('nut', (x, 14.5, z), (x + 0.75, 14.875, z + 0.75), 'terminal', faces=SIDES + ('up',),
                  uv={f: [1, 0, 2, 1] for f in SIDES + ('up',)})
    anchors = (m.post(4, 8, 14, '+'), m.post(12, 8, 14, '-'))
    m.write()
    return anchors


def main():
    save(tex_plate(), 'thermopile_plate')
    save(tex_cells(False), 'thermopile_cells')
    save(tex_cells(True), 'thermopile_cells_burnt')
    variants = {}
    for series in (False, True):
        for burnt in (False, True):
            anchors = model(series, burnt)
            for facing, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
                v = {'model': f'voltaic:block/{NAME}' + ('_series' if series else '') + ('_burnt' if burnt else '')}
                if y:
                    v['y'] = y
                variants[f'burnt={str(burnt).lower()},facing={facing},series={str(series).lower()}'] = v
    with open(os.path.join(ASSETS, f'blockstates/{NAME}.json'), 'w') as fh:
        json.dump({'variants': variants}, fh, indent=2)
        fh.write('\n')
    with open(os.path.join(ASSETS, f'models/item/{NAME}.json'), 'w') as fh:
        json.dump({'parent': f'voltaic:block/{NAME}'}, fh, indent=2)
        fh.write('\n')
    print(NAME, '+', anchors[0], '-', anchors[1])


if __name__ == '__main__':
    main()
