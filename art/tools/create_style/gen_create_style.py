#!/usr/bin/env python3
"""Create-style batch 0: dc_motor, ammeter, voltmeter, capacitor_bank (+ step variants).
Run from the repo root: python3 art/tools/create_style/gen_create_style.py [out_models_dir]"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ORIG, ANCHORS  # noqa: F401

# ---------------------------------------------------------------- dc_motor  (andesite tier)
def dc_motor():
    m = Model('dc_motor', {
        'casing': 'create:block/andesite_casing',
        'coil': 'voltaic:block/style/coil',
        'bakelite': 'voltaic:block/style/bakelite',
        'terminal': 'voltaic:block/style/terminal',
    }, 'create:block/andesite_casing')
    m.box('base', (0, 0, 0), (16, 2, 16), 'casing', cull=('down',))
    H0, H1 = 5.5, 10.5          # 5x5 shaft bore, 0.5 px clearance around Create's 4x4 shaft
    for side, (z0, z1) in (('n', (0, 3)), ('s', (13, 16))):
        cull = ('north',) if side == 'n' else ('south',)
        m.box(f'end_{side}_l', (0, 2, z0), (H0, 16, z1), 'casing', cull=cull)
        m.box(f'end_{side}_r', (H1, 2, z0), (16, 16, z1), 'casing', cull=cull)
        m.box(f'end_{side}_b', (H0, 2, z0), (H1, H0, z1), 'casing', cull=cull)
        m.box(f'end_{side}_t', (H0, H1, z0), (H1, 16, z1), 'casing', cull=cull)
    m.box('stator', (1.5, 2, 3), (14.5, 14.5, 13), 'coil', faces=('east', 'west', 'up'))
    for i, z in enumerate((5.5, 9.5)):
        m.box(f'band_{i}', (1, 2, z), (15, 15, z + 1), 'casing', faces=('east', 'west', 'up'),
              uv={'east': [0, 1, 1, 14], 'west': [0, 1, 1, 14], 'up': [1, 0, 15, 1]})
    m.box('terminal_box', (5, 14.5, 6.5), (11, 16, 9.5), 'bakelite')
    ANCHORS['dc_motor'] = (m.post(6.5, 8, 16, '+'), m.post(9.5, 8, 16, '-'))
    m.write(os.path.join(ORIG, 'dc_motor.json'))


# ---------------------------------------------------------------- ammeter  (brass tier)
def ammeter(letter='A', name='ammeter'):
    m = Model(name, {
        'casing': 'create:block/brass_casing',
        'brass': 'create:block/brass_block',
        'dial': f'voltaic:block/style/dial_{letter.lower()}',
        'bakelite': 'voltaic:block/style/bakelite',
        'terminal': 'voltaic:block/style/terminal',
    }, 'create:block/brass_casing')
    # backplate: a Create brass casing panel, full frame visible on the face
    m.box('backplate', (1, 1, 14), (15, 15, 16), 'casing', cull=('south',),
          uv={'north': [0, 0, 16, 16], 'south': [0, 0, 16, 16],
              'east': [0, 0, 2, 16], 'west': [0, 0, 2, 16], 'up': [0, 0, 16, 2], 'down': [0, 14, 16, 16]})
    m.box('dial', (3, 3, 12.5), (13, 13, 14), {'north': 'dial', 'east': 'bakelite', 'west': 'bakelite',
                                                'up': 'bakelite', 'down': 'bakelite', 'south': None})
    for nm, f, t in (('bezel_t', (2, 13, 12), (14, 14, 14)), ('bezel_b', (2, 2, 12), (14, 3, 14)),
                     ('bezel_l', (13, 3, 12), (14, 13, 14)), ('bezel_r', (2, 3, 12), (3, 13, 14))):
        m.box(nm, f, t, 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    for i, (x, y) in enumerate(((1.5, 1.5), (13.5, 1.5), (1.5, 13.5), (13.5, 13.5))):
        m.box(f'bolt_{i}', (x, y, 13.5), (x + 1, y + 1, 14), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    # + at low model x, like every other block (ElectricalBlock's default puts + at -x)
    ANCHORS[name] = (m.post_side(1, 8, 15, '+', -1), m.post_side(15, 8, 15, '-', 1))
    m.write(os.path.join(ORIG, name + '.json'))


# ---------------------------------------------------------------- capacitor_bank  (copper tier)
def capacitor_bank(steps=0):
    name = 'capacitor_bank' if steps == 0 else f'capacitor_bank_{steps}'
    m = Model(name, {
        'casing': 'create:block/copper_casing',
        'copper': 'voltaic:block/style/copper',
        'can': 'voltaic:block/style/can',
        'porcelain': 'voltaic:block/style/porcelain',
        'lamp': 'voltaic:block/style/lamp',
        'lamp_on': 'voltaic:block/style/lamp_on',
        'terminal': 'voltaic:block/style/terminal',
    }, 'create:block/copper_casing')
    m.box('base', (0, 0, 0), (16, 3, 16), 'casing', cull=('down',))
    m.box('lid', (0, 13, 0), (16, 16, 16), 'casing', cull=('up',))
    for i, (x, z) in enumerate(((0, 0), (14, 0), (0, 14), (14, 14))):
        m.box(f'post_{i}', (x, 3, z), (x + 2, 13, z + 2), 'casing')
    for i, (x, z) in enumerate(((2.5, 2.5), (8.5, 2.5), (2.5, 8.5), (8.5, 8.5))):
        m.box(f'can_{i}', (x, 3, z), (x + 5, 13, z + 5), 'can', faces=('north', 'south', 'east', 'west'),
              uv={fc: [0, 3, 5, 13] for fc in ('north', 'south', 'east', 'west')})
    # porcelain bushings through the lid; the back pair carries the terminals
    for i, (x, z) in enumerate(((5, 5), (11, 5), (5, 11), (11, 11))):
        m.box(f'bushing_{i}', (x - 1.5, 16, z - 1.5), (x + 1.5, 17, z + 1.5), 'porcelain',
              faces=('north', 'south', 'east', 'west', 'up'))
    m.box('strap_front', (3.5, 17, 4.5), (12.5, 17.5, 5.5), 'copper')
    ANCHORS['capacitor_bank'] = (m.post(5, 11, 17, '+', 1.0), m.post(11, 11, 17, '-', 1.0))
    # step lamps on the lid's front edge; step 1 is on the viewer's left (east, +x)
    for k in range(1, 5):
        x = 2.5 + (4 - k) * 3
        lit = k <= steps
        el = m.box(f'lamp_{k}', (x, 13.75, -0.5), (x + 2, 15.25, 0), 'lamp_on' if lit else 'lamp',
                   faces=('north', 'east', 'west', 'up', 'down'), uv={fc: [1, 1, 3, 2.5] for fc in FACES},
                   shade=not lit)
        if lit:
            el['neoforge_data'] = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}
    m.write(os.path.join(ORIG, 'capacitor_bank.json'))


if __name__ == '__main__':
    write_shared_textures()
    dc_motor()
    ammeter()
    ammeter('V', 'voltmeter')
    for n in range(5):
        capacitor_bank(n)
    for k, (p, n) in ANCHORS.items():
        print(f'{k}: + {p}  - {n}')
