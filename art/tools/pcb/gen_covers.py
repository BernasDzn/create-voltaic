#!/usr/bin/env python3
"""The casings over placed circuit boards: four front plates, their models and the board's block states.

A cover is a flat instrument panel, so that digits, lamps and key caps read well on it and a
wall of covered boards reads as one front: a thin rim lit from the top left, a quiet plate and a
screw in each corner. Palettes from create_style/style.py; original art, nothing sampled from
Create's pictures but the colours.

Run from the repo root:  python3 art/tools/pcb/gen_covers.py
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '../create_style'))
from style import ANDESITE, ASSETS, BRASS, COPPER, canvas, put  # noqa: E402

TOP = 3.5   # PanelLayout.TOP
SLATE = ['#566068', '#3b444b', '#333b41', '#2b3237', '#1e2428']
# name: (rim light, rim, rim dark, plate tones from light to dark, screw light, screw dark)
COVERS = {
    'andesite': (ANDESITE[0], ANDESITE[1], ANDESITE[3], ['#6c706d', '#676b68', '#60635f'], ANDESITE[0], ANDESITE[4]),
    'brass': (BRASS[0], BRASS[1], BRASS[3], ['#e3b765', '#dbac5f', '#d2a45b'], BRASS[0], BRASS[4]),
    'copper': (COPPER[0], COPPER[1], COPPER[3], ['#cf7558', '#c86e52', '#bf684c'], '#f0a184', COPPER[4]),
    'railway': (BRASS[1], BRASS[2], BRASS[4], [SLATE[1], SLATE[2], '#30373d'], SLATE[0], SLATE[4]),
}


def plate(rim_light, rim, rim_dark, tones, screw_light, screw_dark):
    im = canvas()
    for y in range(16):
        for x in range(16):
            # brushed along x: short streaks a tone apart, none long enough to read as a line
            streak = (x // 5 * 7 + y * 11 + (y * y) % 5) % 6
            c = tones[0] if streak == 0 else tones[2] if streak == 3 else tones[1]
            if x == 0 or y == 0:
                c = rim_light if x + y < 16 else rim
            if x == 15 or y == 15:
                c = rim_dark
            put(im, x, y, c)
    for x in (1, 13):
        for y in (1, 13):
            put(im, x, y, screw_light)
            put(im, x + 1, y, rim)
            put(im, x, y + 1, rim)
            put(im, x + 1, y + 1, screw_dark)
    return im


def write(path, data):
    path = os.path.join(ASSETS, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(data, f, indent=2)
        f.write('\n')


def model(name):
    tex = f'voltaic:block/circuit_board/cover_{name}'
    side = {'uv': [0, 0, 16, TOP], 'texture': '#cover'}
    return {
        'parent': 'minecraft:block/block',
        'textures': {'particle': tex, 'cover': tex, 'bottom': 'voltaic:block/circuit_board/plate_bottom'},
        'elements': [{'from': [0, 0, 0], 'to': [16, TOP, 16], 'faces': {
            'up': {'uv': [0, 0, 16, 16], 'texture': '#cover'},
            'down': {'uv': [0, 0, 16, 16], 'texture': '#bottom', 'cullface': 'down'},
            **{d: dict(side) for d in ('north', 'south', 'east', 'west')}}}],
    }


for name, colours in COVERS.items():
    plate(*colours).save(os.path.join(ASSETS, f'textures/block/circuit_board/cover_{name}.png'))
    write(f'models/block/circuit_board_{name}.json', model(name))

variants = {}
for cover in ('none', *COVERS):
    for face, x in (('floor', 0), ('wall', 90), ('ceiling', 180)):
        for i, facing in enumerate(('north', 'east', 'south', 'west')):
            v = {'model': 'voltaic:block/circuit_board' + ('' if cover == 'none' else f'_{cover}')}
            if i:
                v['y'] = 90 * i
            if x:
                v['x'] = x
            variants[f'cover={cover},face={face},facing={facing}'] = v
write('blockstates/circuit_board.json', {'variants': variants})
