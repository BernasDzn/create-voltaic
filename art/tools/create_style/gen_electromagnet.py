#!/usr/bin/env python3
"""Electromagnet: a pot-type lifting magnet the size of a block, the kind that hangs from a crane.

A rounded cast-steel body with a machined pole face underneath (inner pole disc, brass wear ring
over the coil, outer pole ring), radial ribs and a lifting shackle on top, and a bakelite terminal
box carrying the + and - posts. Authored hanging (FACING = DOWN, pole face at y 0); the blockstate
turns it like the lamp socket: UP x180, SOUTH x90, WEST x90 y90, NORTH x90 y180, EAST x90 y270.
LampBlock.orient does the same maths for anchors.

Also the electro-permanent Lifting Magnet (lifting_magnet{,_on}{,_burnt}): a rectangular lifter
with a striped multi-pole face, a grab and a release winding (two terminal boxes, four posts) and a
flag window that shows red while the AlNiCo is magnetised. Same hanging frame and rotations.
Lifting magnet anchors: grab + (3, 14.25, 12.25), grab - (6, 14.25, 12.25),
release + (10, 14.25, 12.25), release - (13, 14.25, 12.25).

FACING = UP uses separate standing models (electromagnet_floor, lifting_magnet_floor*), authored in
place with no rotation: pole face on top, a pedestal and plinth below, terminal boxes on the plinth.
Floor anchors (pixels, unrotated): electromagnet + (5.5, 6.5, 13), - (10.5, 6.5, 13); lifting magnet
grab + (3, 6.5, 13), grab - (6, 6.5, 13), release + (10, 6.5, 13), release - (13, 6.5, 13).

Writes models/block/electromagnet{,_burnt}.json, textures/block/style/magnet_{face,steel,box_burnt}.png,
the blockstate (facing x burnt) and the item model.

Anchors (hanging model pixels): + post (5.5, 14.25, 12.5), - post (10.5, 14.25, 12.5).

Run from the repo root:  python3 art/tools/create_style/gen_electromagnet.py
"""
import json, math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ASSETS, ORIG, FACES, canvas, put, save, Model, BRASS, BAKELITE  # noqa: F401

NAME = 'electromagnet'
# cast steel, a little bluer and lighter than Create's industrial iron so the machined face reads
STEEL = ['#c3c8cb', '#a5abaf', '#868c90', '#676c70', '#4b4f52']
CHAR = ['#3b302a', '#2c2420', '#211b18', '#17120f']
ROT = {'down': {}, 'up': {'x': 180}, 'south': {'x': 90}, 'west': {'x': 90, 'y': 90},
       'north': {'x': 90, 'y': 180}, 'east': {'x': 90, 'y': 270}}
TOP = ('north', 'south', 'east', 'west', 'up')


def tex_face():
    """The pole face seen from below: outer pole ring, brass wear ring, inner pole disc. Machined
    steel gets concentric turning marks; outside the 14 px disc is the body's dark chamfer."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d > 7.6:
                c = STEEL[3]
            elif d > 7.0:
                c = STEEL[2]                                    # outer chamfer
            elif d > 4.6:
                c = STEEL[0] if int(d * 2) % 3 == 0 else STEEL[1]   # outer pole, turning marks
            elif d > 3.4:
                c = BRASS[2] if d > 4.0 else BRASS[1]           # wear ring over the coil
            elif d > 3.0:
                c = STEEL[2]
            else:
                c = STEEL[0] if int(d * 2) % 3 == 1 else STEEL[1]   # inner pole
            put(im, x, y, c)
    put(im, 7, 7, STEEL[2])                                     # centre punch
    return im


def tex_steel():
    """Cast steel: flat fill, light top-left, dark bottom-right, a casting seam band."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = STEEL[2]
            if x == 0 or y == 0:
                c = STEEL[1]
            if x == 15 or y == 15:
                c = STEEL[3]
            if y == 7:
                c = STEEL[3]                                    # parting line of the casting
            elif y == 8:
                c = STEEL[1]
            put(im, x, y, c)
    return im


def tex_burnt():
    """The terminal box after the coil has cooked: charred bakelite, a soot streak."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = CHAR[1]
            if x == 0 or y == 0:
                c = CHAR[0]
            if x == 15 or y == 15:
                c = CHAR[2]
            if (x * 7 + y * 3) % 13 == 0:
                c = CHAR[3]
            put(im, x, y, c)
    return im


def model(burnt):
    m = Model(NAME + ('_burnt' if burnt else ''), {
        'steel': 'voltaic:block/style/magnet_steel',
        'face': 'voltaic:block/style/magnet_face',
        'iron': 'create:block/industrial_iron_block',
        'brass': 'create:block/brass_block',
        'box': 'voltaic:block/style/magnet_box_burnt' if burnt else 'voltaic:block/style/bakelite',
        'terminal': 'voltaic:block/style/terminal',
    }, 'create:block/industrial_iron_block')
    # pole face and rounded body (two crossed boxes give the chamfered disc)
    side = ('north', 'south', 'east', 'west')
    for nm, f, t in (('x', (1, 0, 2.5), (15, 9, 13.5)), ('z', (2.5, 0, 1), (13.5, 9, 15))):
        m.box('pole_' + nm, f, (t[0], 1, t[2]), {'down': 'face', **{s: 'steel' for s in side}},
              faces=('down',) + side, cull=('down',))
        m.box('body_' + nm, (f[0], 1, f[2]), t, 'steel', faces=side + ('up',))
    # top lid and radial ribs (Create's industrial iron, so it sits with the heavy machines)
    m.box('lid', (3, 9, 3), (13, 10, 13), 'iron', faces=TOP)
    m.box('rib_x', (1.5, 9, 7), (14.5, 11, 9), 'iron', faces=TOP)
    m.box('rib_z', (7, 9, 1.5), (9, 11, 10.5), 'iron', faces=TOP)
    # lifting shackle across the ribs
    m.box('lug_a', (6, 11, 3.5), (10, 13.5, 4.5), 'iron', faces=TOP)
    m.box('lug_b', (6, 11, 7.5), (10, 13.5, 8.5), 'iron', faces=TOP)
    m.box('shackle', (7, 13.5, 2.5), (9, 15, 9.5), 'iron', faces=TOP + ('down',))
    m.box('pin', (5.5, 12, 5.5), (10.5, 13, 6.5), 'brass', faces=FACES)
    # terminal box with the posts, on the south side of the lid
    m.box('term_box', (3.5, 9, 10.5), (12.5, 12, 14.5), 'box', faces=TOP)
    m.box('gland', (7, 9.5, 14.5), (9, 11.5, 15.5), 'brass', faces=('south', 'east', 'west', 'up', 'down'))
    # nameplate on the north flank
    m.box('plate', (5.5, 3.5, 0.5), (10.5, 6.5, 1), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    anchors = (m.post(5.5, 12.5, 12, '+'), m.post(10.5, 12.5, 12, '-'))
    m.write()
    return anchors


def tex_poles():
    """Multi-pole face of the lifting magnet: steel pole strips along x, brass spacers."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            band = y % 4
            c = BRASS[2] if band == 3 else (STEEL[0] if band == 0 else STEEL[1])
            if x in (0, 15):
                c = STEEL[3]
            put(im, x, y, c)
    return im


def tex_flag(on):
    """Mechanical state flag behind glass: red while magnetised, cream when released."""
    im = canvas()
    pal = ['#e0574a', '#b83a33', '#7e2522'] if on else ['#f3e9c6', '#e4d6aa', '#c9b98a']
    for y in range(16):
        for x in range(16):
            c = pal[1]
            if y < 5:
                c = pal[0]
            if x == 15 or y == 15:
                c = pal[2]
            put(im, x, y, c)
    return im


def lifting(on, burnt):
    name = 'lifting_magnet' + ('_on' if on else '') + ('_burnt' if burnt else '')
    m = Model(name, {
        'steel': 'voltaic:block/style/magnet_steel',
        'face': 'voltaic:block/style/magnet_poles',
        'iron': 'create:block/industrial_iron_block',
        'brass': 'create:block/brass_block',
        'box': 'voltaic:block/style/magnet_box_burnt' if burnt else 'voltaic:block/style/bakelite',
        'flag': 'voltaic:block/style/magnet_flag' + ('_on' if on else ''),
        'terminal': 'voltaic:block/style/terminal',
    }, 'create:block/industrial_iron_block')
    side = ('north', 'south', 'east', 'west')
    m.box('poles', (1, 0, 1.5), (15, 1, 14.5), {'down': 'face', **{s: 'steel' for s in side}},
          faces=('down',) + side, cull=('down',))
    m.box('body', (1, 1, 1.5), (15, 9, 14.5), 'steel', faces=side + ('up',))
    m.box('cheek_w', (0.5, 2, 3), (1, 8, 13), 'iron', faces=('north', 'south', 'west', 'up', 'down'))
    m.box('cheek_e', (15, 2, 3), (15.5, 8, 13), 'iron', faces=('north', 'south', 'east', 'up', 'down'))
    m.box('lid', (2, 9, 2.5), (14, 10, 10), 'iron', faces=TOP)
    m.box('lug_a', (6, 10, 4), (7, 13.5, 8), 'iron', faces=FACES)
    m.box('lug_b', (9, 10, 4), (10, 13.5, 8), 'iron', faces=FACES)
    m.box('shackle', (6.5, 13.5, 3), (9.5, 15, 9), 'iron', faces=TOP + ('down',))
    m.box('pin', (5.5, 11.5, 5.5), (10.5, 12.5, 6.5), 'brass', faces=FACES)
    # grab (west) and release (east) terminal boxes; a brass strip marks the grab side
    m.box('box_grab', (1.5, 9, 10.5), (7.5, 12, 14), 'box', faces=TOP)
    m.box('box_release', (8.5, 9, 10.5), (14.5, 12, 14), 'box', faces=TOP)
    m.box('mark_grab', (1.5, 10, 14), (7.5, 11, 14.5), 'brass', faces=('south', 'east', 'west', 'up', 'down'))
    # state flag window on the north flank
    m.box('flag_frame', (5, 3, 1), (11, 7, 1.25), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('flag', (5.5, 3.5, 0.75), (10.5, 6.5, 1), 'flag', faces=('north',), uv={'north': [0, 0, 16, 16]})
    anchors = (m.post(3, 12.25, 12, '+'), m.post(6, 12.25, 12, '-'))
    rel = (m.post(10, 12.25, 12, '+'), m.post(13, 12.25, 12, '-'))
    for el in m.elements[-4:]:
        el['name'] = el['name'].replace('post_', 'release_post_')
    m.write()
    return anchors + rel


def floor_model(burnt):
    """Standing electromagnet (FACING = UP), authored in place: the pole face on top, the body on
    an industrial-iron pedestal and plinth, the terminal box on the plinth under the overhang."""
    m = Model(NAME + '_floor' + ('_burnt' if burnt else ''), {
        'steel': 'voltaic:block/style/magnet_steel',
        'face': 'voltaic:block/style/magnet_face',
        'iron': 'create:block/industrial_iron_block',
        'brass': 'create:block/brass_block',
        'box': 'voltaic:block/style/magnet_box_burnt' if burnt else 'voltaic:block/style/bakelite',
        'terminal': 'voltaic:block/style/terminal',
    }, 'create:block/industrial_iron_block')
    side = ('north', 'south', 'east', 'west')
    m.box('plinth', (1, 0, 1), (15, 2, 15), 'iron', faces=side + ('up', 'down'), cull=('down',))
    m.box('pedestal', (4, 2, 3), (12, 8, 10), 'iron', faces=side)
    for nm, f, t in (('x', (1, 8, 2.5), (15, 16, 13.5)), ('z', (2.5, 8, 1), (13.5, 16, 15))):
        m.box('body_' + nm, f, (t[0], 15, t[2]), 'steel', faces=side + ('down',))
        m.box('pole_' + nm, (f[0], 15, f[2]), t, {'up': 'face', **{s: 'steel' for s in side}},
              faces=('up',) + side, cull=('up',))
    m.box('plate', (5.5, 10, 0.5), (10.5, 13, 1), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('term_box', (3.5, 2, 11), (12.5, 4.5, 14.5), 'box', faces=TOP)
    m.box('gland', (7, 2.5, 14.5), (9, 4, 15.5), 'brass', faces=('south', 'east', 'west', 'up', 'down'))
    anchors = (m.post(5.5, 13, 4.5, '+', height=1.25), m.post(10.5, 13, 4.5, '-', height=1.25))
    m.write()
    return anchors


def lifting_floor(on, burnt):
    """Standing lifting magnet (FACING = UP): pole strips on top, the two winding boxes on the plinth."""
    name = 'lifting_magnet_floor' + ('_on' if on else '') + ('_burnt' if burnt else '')
    m = Model(name, {
        'steel': 'voltaic:block/style/magnet_steel',
        'face': 'voltaic:block/style/magnet_poles',
        'iron': 'create:block/industrial_iron_block',
        'brass': 'create:block/brass_block',
        'box': 'voltaic:block/style/magnet_box_burnt' if burnt else 'voltaic:block/style/bakelite',
        'flag': 'voltaic:block/style/magnet_flag' + ('_on' if on else ''),
        'terminal': 'voltaic:block/style/terminal',
    }, 'create:block/industrial_iron_block')
    side = ('north', 'south', 'east', 'west')
    m.box('plinth', (1, 0, 1), (15, 2, 15), 'iron', faces=side + ('up', 'down'), cull=('down',))
    m.box('pedestal', (3, 2, 3), (13, 8, 10), 'iron', faces=side)
    m.box('body', (1, 8, 1.5), (15, 15, 14.5), 'steel', faces=side + ('down',))
    m.box('poles', (1, 15, 1.5), (15, 16, 14.5), {'up': 'face', **{s: 'steel' for s in side}},
          faces=('up',) + side, cull=('up',))
    m.box('cheek_w', (0.5, 9, 3), (1, 14, 13), 'iron', faces=('north', 'south', 'west', 'up', 'down'))
    m.box('cheek_e', (15, 9, 3), (15.5, 14, 13), 'iron', faces=('north', 'south', 'east', 'up', 'down'))
    m.box('flag_frame', (5, 10, 1), (11, 14, 1.5), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('flag', (5.5, 10.5, 0.75), (10.5, 13.5, 1), 'flag', faces=('north',), uv={'north': [0, 0, 16, 16]})
    m.box('box_grab', (1.5, 2, 11), (7.5, 4.5, 14.5), 'box', faces=TOP)
    m.box('box_release', (8.5, 2, 11), (14.5, 4.5, 14.5), 'box', faces=TOP)
    m.box('mark_grab', (1.5, 3, 14.5), (7.5, 4, 15), 'brass', faces=('south', 'east', 'west', 'up', 'down'))
    grab = (m.post(3, 13, 4.5, '+', height=1.25), m.post(6, 13, 4.5, '-', height=1.25))
    rel = (m.post(10, 13, 4.5, '+', height=1.25), m.post(13, 13, 4.5, '-', height=1.25))
    for el in m.elements[-4:]:
        el['name'] = el['name'].replace('post_', 'release_post_')
    m.write()
    return grab + rel


def blockstate():
    variants = {}
    for facing, rot in ROT.items():
        for burnt in (False, True):
            if facing == 'up':
                v = {'model': f'voltaic:block/{NAME}_floor' + ('_burnt' if burnt else '')}
            else:
                v = {'model': f'voltaic:block/{NAME}' + ('_burnt' if burnt else '')}
                v.update(rot)
            variants[f'burnt={str(burnt).lower()},facing={facing}'] = v
    with open(os.path.join(ASSETS, f'blockstates/{NAME}.json'), 'w') as fh:
        json.dump({'variants': variants}, fh, indent=2)
    variants = {}
    for facing, rot in ROT.items():
        for on in (False, True):
            for burnt in (False, True):
                suffix = ('_on' if on else '') + ('_burnt' if burnt else '')
                if facing == 'up':
                    v = {'model': 'voltaic:block/lifting_magnet_floor' + suffix}
                else:
                    v = {'model': 'voltaic:block/lifting_magnet' + suffix}
                    v.update(rot)
                variants[f'burnt={str(burnt).lower()},facing={facing},magnetized={str(on).lower()}'] = v
    with open(os.path.join(ASSETS, 'blockstates/lifting_magnet.json'), 'w') as fh:
        json.dump({'variants': variants}, fh, indent=2)


def item_model():
    display = {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.25, 0.25, 0.25]},
        'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.375, 0.375, 0.375]},
        'thirdperson_lefthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.375, 0.375, 0.375]},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.4, 0.4, 0.4]},
        'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 0, 0], 'scale': [0.4, 0.4, 0.4]},
    }
    for name in (NAME, 'lifting_magnet'):
        with open(os.path.join(ASSETS, f'models/item/{name}.json'), 'w') as fh:
            json.dump({'parent': f'voltaic:block/{name}', 'display': display}, fh, indent=2)


def main():
    save(tex_face(), 'magnet_face')
    save(tex_steel(), 'magnet_steel')
    save(tex_burnt(), 'magnet_box_burnt')
    anchors = model(False)
    model(True)
    save(tex_poles(), 'magnet_poles')
    save(tex_flag(False), 'magnet_flag')
    save(tex_flag(True), 'magnet_flag_on')
    for on in (False, True):
        for burnt in (False, True):
            la = lifting(on, burnt)
    fa = floor_model(False)
    floor_model(True)
    for on in (False, True):
        for burnt in (False, True):
            lf = lifting_floor(on, burnt)
    blockstate()
    item_model()
    print('electromagnet_floor (FACING=UP, unrotated) +', fa[0], '-', fa[1])
    print('lifting_magnet_floor grab', lf[0], lf[1], 'release', lf[2], lf[3])
    print(NAME, '+', anchors[0], '-', anchors[1])
    print('lifting_magnet grab', la[0], la[1], 'release', la[2], la[3])


if __name__ == '__main__':
    main()
