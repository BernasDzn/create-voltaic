#!/usr/bin/env python3
"""LED pilot light: a panel indicator on a small brass-casing plate, a bakelite collar, a brass
bezel and a domed coloured lens. Wall-authored (back plate at z 16, lens facing north), used with
Placement.SURFACE so it also stands on floors and hangs from ceilings.

Writes, per lens colour, an unlit and a lit model (the lit lens is full-bright and unshaded), the
lens textures (textures/block/style/led_lens_<colour>[_on].png), the blockstate and the item model.

Anchors (model pixels): + post (2, 8, 15), - post (14, 8, 15).

Run from the repo root:  python3 art/tools/create_style/gen_led.py
"""
import json, math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ASSETS, ORIG, FACES, canvas, put, save, Model  # noqa: F401

NAME = 'led_pilot_light'
# (unlit: rim, body, shadow), (lit: core, body, rim)
LENSES = {
    'red':   (['#8a443e', '#6a302b', '#4a221f'], ['#ffe2da', '#ff6e58', '#d8392b']),
    'amber': (['#8c6a32', '#6c4f23', '#4c3718'], ['#fff3c8', '#ffc244', '#dc8c1a']),
    'green': (['#4a7150', '#36553b', '#263d2a'], ['#e2ffd8', '#72f078', '#2cb848']),
    'blue':  (['#46598a', '#33426a', '#24304d'], ['#e0ecff', '#6aaaff', '#2f68dc']),
    'white': (['#b4b8b4', '#949894', '#6e726f'], ['#ffffff', '#f2f5ff', '#c4cfe8']),
}
SIDES = ('north', 'south', 'east', 'west', 'up', 'down')
FRONT = ('north', 'east', 'west', 'up', 'down')


def tex_lens(colours, lit):
    """A domed lens seen face-on: bright core, darker rim, a glint at the top left."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if lit:
                c = colours[0] if d < 1.0 else colours[1] if d < 2.4 else colours[2]
            else:
                c = colours[1] if d < 2.0 else colours[0] if d < 2.6 else colours[2]
            put(im, x, y, c)
    put(im, 6, 6, '#ffffff' if lit else colours[0])
    if not lit:
        put(im, 6, 6, '#d8dcdc')   # glint on the dark glass
    return im


def model(colour, lit):
    name = f'{NAME}_{colour}' + ('_on' if lit else '')
    m = Model(name, {
        'casing': 'create:block/brass_casing',
        'brass': 'create:block/brass_block',
        'bakelite': 'voltaic:block/style/bakelite',
        'terminal': 'voltaic:block/style/terminal',
        'lens': f'voltaic:block/style/led_lens_{colour}' + ('_on' if lit else ''),
    }, 'create:block/brass_casing')
    m.box('plate', (3, 3, 14), (13, 13, 16), 'casing', cull=('south',),
          uv={'north': [0, 0, 16, 16], 'south': [0, 0, 16, 16], 'east': [0, 0, 2, 16], 'west': [0, 0, 2, 16],
              'up': [0, 0, 16, 2], 'down': [0, 14, 16, 16]})
    for i, (x, y) in enumerate(((3.5, 3.5), (11.5, 3.5), (3.5, 11.5), (11.5, 11.5))):
        m.box(f'bolt_{i}', (x, y, 13.5), (x + 1, y + 1, 14), 'brass', faces=FRONT)
    m.box('collar', (5, 5, 12.5), (11, 11, 14), 'bakelite', faces=FRONT)
    for nm, f, t in (('bezel_t', (4.5, 10.5, 11), (11.5, 11.5, 12.5)), ('bezel_b', (4.5, 4.5, 11), (11.5, 5.5, 12.5)),
                     ('bezel_l', (10.5, 5.5, 11), (11.5, 10.5, 12.5)), ('bezel_r', (4.5, 5.5, 11), (5.5, 10.5, 12.5))):
        m.box(nm, f, t, 'brass', faces=FRONT)
    lens = m.box('lens', (5.5, 5.5, 10.5), (10.5, 10.5, 12.5), 'lens', faces=FRONT, shade=not lit)
    dome = m.box('dome', (6.5, 6.5, 10), (9.5, 9.5, 10.5), 'lens', faces=FRONT, shade=not lit)
    if lit:
        for el in (lens, dome):
            el['neoforge_data'] = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}
    anchors = (m.post_side(3, 8, 15, '+', -1), m.post_side(13, 8, 15, '-', 1))
    m.write()
    return anchors


def blockstate():
    base = json.load(open(os.path.join(ASSETS, 'blockstates/voltmeter.json')))['variants']
    variants = {}
    for key, v in base.items():
        for colour in LENSES:
            for lit in (False, True):
                out = dict(v)
                out['model'] = f'voltaic:block/{NAME}_{colour}' + ('_on' if lit else '')
                variants[f'{key},color={colour},lit={str(lit).lower()}'] = out
    with open(os.path.join(ASSETS, f'blockstates/{NAME}.json'), 'w') as fh:
        json.dump({'variants': variants}, fh, indent=2)


def item_model():
    display = json.load(open(os.path.join(ORIG, 'voltmeter.json')))['display']
    display = json.loads(json.dumps(display))
    display['gui'] = {'rotation': [20, 160, 0], 'translation': [0, 0, 0], 'scale': [1.25, 1.25, 1.25]}
    display['ground']['scale'] = [0.5, 0.5, 0.5]
    display['fixed'] = {'rotation': [0, 0, 0], 'translation': [0, 0, -5], 'scale': [1, 1, 1]}
    for hand in ('firstperson_righthand', 'firstperson_lefthand'):
        display[hand]['scale'] = [0.7, 0.7, 0.7]
    for hand in ('thirdperson_righthand', 'thirdperson_lefthand'):
        display[hand]['scale'] = [0.6, 0.6, 0.6]
    with open(os.path.join(ASSETS, f'models/item/{NAME}.json'), 'w') as fh:
        json.dump({'parent': f'voltaic:block/{NAME}_red_on', 'display': display}, fh, indent=2)


def main():
    anchors = None
    for colour, (off, on) in LENSES.items():
        save(tex_lens(off, False), f'led_lens_{colour}')
        save(tex_lens(on, True), f'led_lens_{colour}_on')
        anchors = model(colour, False)
        model(colour, True)
    blockstate()
    item_model()
    print(NAME, '+', anchors[0], '-', anchors[1])


if __name__ == '__main__':
    main()
