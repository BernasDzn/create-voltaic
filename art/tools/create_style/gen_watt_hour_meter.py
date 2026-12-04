#!/usr/bin/env python3
"""Watt-hour meter (a Thomson recording wattmeter): a brass-casing case with a brass bezel and a
glass front; inside, the register plate with five pointer dials at the top, two copper series
coils either side of the armature drum, and the copper brake disc turning between two red
horseshoe magnets at the bottom. A bakelite terminal cover under the case carries the four posts
(line +, line -, load +, load -), pointing out of the front.

Placement.UPRIGHT: one model per mount, all in the north-facing HORIZONTAL frame, so the posts
and the moving parts sit in the same place on every face. Floor: two iron feet. Wall: lugs behind
the case. Ceiling: a rod and rose on the case top.

Moving parts are partials (models/block/watt_hour_meter/): rotor (spindle, armature, disc; turns
about the vertical axis x 8, z 12), pointer (one dial's pointer, pivot x 8, y DIAL_Y, pointing up)
and glass (the front pane, drawn translucent by the renderer).

Run from the repo root:  python3 art/tools/create_style/gen_watt_hour_meter.py
"""
import json, math, os, sys
from PIL import Image
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ASSETS, ORIG, FACES, TEX, canvas, put, rgb, save, tex_shade, Model, RED, CREAM, BAKELITE, BRASS  # noqa: F401

NAME = 'watt_hour_meter'
FRONT = ('north', 'east', 'west', 'up', 'down')
# dial centres (model px), left to right as seen from the front: 1000, 100, 10, 1 and 0.1 kWh
DIAL_X = (12.4, 10.2, 8.0, 5.8, 3.6)
DIAL_Y = 12.125
DIAL_R = 1.0
POSTS_X = (4.0, 6.6667, 9.3333, 12.0)   # line +, line -, load +, load -
POST_Y = 3.25
POST_TIP_Z = 6.5
TEX_MAGNET = 'voltaic:block/style/wh_magnet'
TEX_REGISTER = 'voltaic:block/style/wh_register'
TEX_GLASS = 'voltaic:block/style/wh_glass'


def tex_register():
    """Register plate at 2x density: a bakelite plate with five cream dials (the last one, the
    tenth-kWh test dial, ringed red), each with four quarter ticks. World-aligned on the north
    face: texture pixel = 2 * (16 - model px)."""
    n = 32
    im = Image.new('RGBA', (n, n), rgb(BAKELITE[1]))
    for y in range(n):
        for x in range(n):
            if y == 0 or x == 0:
                im.putpixel((x, y), rgb(BAKELITE[0]))
            elif y == n - 1 or x == n - 1:
                im.putpixel((x, y), rgb(BAKELITE[3]))
    for i, cx in enumerate(DIAL_X):
        u, v = 2 * (16 - cx), 2 * (16 - DIAL_Y)
        for y in range(n):
            for x in range(n):
                d = math.hypot(x + 0.5 - u, y + 0.5 - v)
                if d < 2 * DIAL_R:
                    im.putpixel((x, y), rgb(CREAM[0] if d < 2 * DIAL_R - 0.6 else CREAM[1]))
                elif i == 4 and d < 2 * DIAL_R + 0.7:
                    im.putpixel((x, y), rgb(RED[1]))
        for k in range(4):
            a = math.radians(90 * k)
            px, py = int(math.floor(u + 1.4 * math.sin(a))), int(math.floor(v - 1.4 * math.cos(a)))
            im.putpixel((px, py), rgb(CREAM[2]))
    return im


def tex_glass():
    """Front pane: a faint cool tint and one thin diagonal glint, so the works stay easy to see."""
    im = Image.new('RGBA', (16, 16), (210, 228, 235, 18))
    for y in range(16):
        for x in range(16):
            if x + y == 7 and 1 < x < 6:
                im.putpixel((x, y), (255, 255, 255, 52))
    return im


def body(m):
    """The case, the bezel, the mechanism's fixed parts and the terminal cover with its posts."""
    edge = {'north': [0, 0, 16, 16], 'south': [0, 0, 16, 16], 'east': [0, 0, 2, 16], 'west': [0, 0, 2, 16],
            'up': [0, 0, 16, 2], 'down': [0, 14, 16, 16]}
    m.box('back', (1.5, 2, 15), (14.5, 15, 16), 'casing', uv=edge)
    m.box('side_l', (13.5, 2, 9), (14.5, 15, 15), 'casing', faces=FRONT)
    m.box('side_r', (1.5, 2, 9), (2.5, 15, 15), 'casing', faces=FRONT)
    m.box('top', (2.5, 14, 9), (13.5, 15, 15), 'casing', faces=('up', 'down'))
    m.box('floor', (2.5, 4.5, 9), (13.5, 5, 15), 'casing', faces=('up',))
    # brass bezel round the glass
    for nm, f, t in (('bezel_t', (1.5, 14, 8.5), (14.5, 15, 9)), ('bezel_b', (1.5, 4.5, 8.5), (14.5, 5.25, 9)),
                     ('bezel_l', (13.75, 5.25, 8.5), (14.5, 14, 9)), ('bezel_r', (1.5, 5.25, 8.5), (2.25, 14, 9))):
        m.box(nm, f, t, 'brass', faces=FRONT)
    for i, (x, y) in enumerate(((1.75, 14.25), (13.75, 14.25), (1.75, 4.5), (13.75, 4.5))):
        m.box(f'bolt_{i}', (x, y, 8.25), (x + 0.5, y + 0.5, 8.5), 'brass', faces=FRONT)
    # register plate with the dials, on two brass pillars
    m.box('register', (2.5, 10.5, 12), (13.5, 13.75, 12.5), {'north': 'register', 'up': 'bakelite', 'down': 'bakelite',
                                                            'east': 'bakelite', 'west': 'bakelite', 'south': None})
    # two series (current) coils either side of the armature drum, on a bakelite bridge
    m.box('coil_l', (9.75, 7.5, 10.5), (12.25, 10.25, 13.5), 'coil')
    m.box('coil_r', (3.75, 7.5, 10.5), (6.25, 10.25, 13.5), 'coil')
    m.box('bridge', (3.25, 10.25, 11.5), (12.75, 10.5, 13.5), 'bakelite')
    m.box('bearing', (7.5, 5, 11.5), (8.5, 5.5, 12.5), 'brass')
    # brake magnets: red horseshoes, open towards the disc edge
    for side, (x0, x1, yoke) in (('l', (10.5, 13, (12.25, 13))), ('r', (3, 5.5, (3, 3.75)))):
        m.box(f'magnet_{side}_top', (x0, 6.75, 11), (x1, 7.25, 13), 'magnet')
        m.box(f'magnet_{side}_bottom', (x0, 5, 11), (x1, 5.5, 13), 'magnet')
        m.box(f'magnet_{side}_yoke', (yoke[0], 5.5, 11), (yoke[1], 6.75, 13), 'magnet')
    # terminal cover and the four posts, pointing out of the front
    m.box('cover', (2, 2, 8), (14, 4.5, 15), 'bakelite')
    anchors = []
    for i, x in enumerate(POSTS_X):
        pol = '+' if i % 2 == 0 else '-'
        cap_u = [8, 0, 10, 2] if pol == '+' else [12, 0, 14, 2]
        m.box(f'post_{i}_stem', (x - 0.6, POST_Y - 0.6, 7.25), (x + 0.6, POST_Y + 0.6, 8), 'terminal',
              faces=('east', 'west', 'up', 'down'), uv={fc: [0, 0, 1.2, 0.75] for fc in FACES})
        m.box(f'post_{i}_cap', (x - 0.9, POST_Y - 0.9, POST_TIP_Z), (x + 0.9, POST_Y + 0.9, 7.25), 'terminal',
              uv={fc: cap_u for fc in FACES})
        anchors.append((x, POST_Y, POST_TIP_Z))
    return anchors


TEXTURES = {
    'casing': 'create:block/brass_casing',
    'brass': 'create:block/brass_block',
    'iron': 'create:block/industrial_iron_block',
    'bakelite': 'voltaic:block/style/bakelite',
    'coil': 'voltaic:block/style/coil',
    'terminal': 'voltaic:block/style/terminal',
    'magnet': TEX_MAGNET,
    'register': TEX_REGISTER,
}


def mount(m, face):
    if face == 'floor':
        for nm, x in (('foot_l', 11), ('foot_r', 3)):
            m.box(nm, (x, 0, 9.5), (x + 2, 2, 15.5), 'iron')
    elif face == 'wall':
        m.box('lug_top', (6.5, 15, 15), (9.5, 16, 16), 'iron', faces=('north', 'east', 'west', 'up', 'down'))
        m.box('lug_bottom', (6.5, 1, 15), (9.5, 2, 16), 'iron', faces=('north', 'east', 'west', 'up', 'down'))
    else:
        m.box('rod', (7.5, 15, 11.5), (8.5, 15.5, 12.5), 'iron', faces=('north', 'south', 'east', 'west'))
        m.box('rose', (6, 15.5, 10), (10, 16, 14), 'iron')


def rotor(m):
    """Spindle, armature drum and brake disc: turns about x 8, z 12."""
    m.box('spindle', (7.75, 5.5, 11.75), (8.25, 10.25, 12.25), 'brass', faces=('north', 'south', 'east', 'west'))
    m.box('armature', (6.75, 8, 11), (9.25, 10, 13), 'coil')
    m.box('commutator', (7.25, 7.25, 11.5), (8.75, 8, 12.5), 'brass')
    # the disc: eight overlapping bars at 22.5 degree steps make a 16-sided disc of radius 2.9
    r, w = 2.9, 1.25
    flat = [4, 4, 5, 5]
    for k, (ang, swap) in enumerate(((0, False), (0, True), (22.5, False), (22.5, True),
                                     (-22.5, False), (-22.5, True), (45, False), (-45, False))):
        y0 = 6 + 0.002 * k
        if swap:
            f, t = (8 - w / 2, y0, 12 - r), (8 + w / 2, y0 + 0.5, 12 + r)
        else:
            f, t = (8 - r, y0, 12 - w / 2), (8 + r, y0 + 0.5, 12 + w / 2)
        m.box(f'disc_{k}', f, t, 'disc', uv={fc: flat for fc in FACES},
              rot={'angle': ang, 'axis': 'y', 'origin': [8, 6, 12]} if ang else None)
    m.box('disc_hub', (7, 6, 11), (9, 6.6, 13), 'disc', uv={fc: flat for fc in FACES})
    # the black mark on the rim, to count turns by
    m.box('mark', (7.6, 5.95, 12 - r - 0.05), (8.4, 6.55, 12 - r + 0.6), 'bakelite')


def write_partial(name, elements, textures):
    os.makedirs(os.path.join(ORIG, NAME), exist_ok=True)
    with open(os.path.join(ORIG, NAME, name + '.json'), 'w') as fh:
        json.dump({'credit': 'Create: Voltaic, generated by art/tools/create_style/gen_watt_hour_meter.py',
                   'parent': 'block/block', 'textures': textures, 'elements': elements}, fh, indent=2)


def partials():
    r = Model('rotor', {'brass': 'create:block/brass_block', 'coil': 'voltaic:block/style/coil',
                        'disc': 'voltaic:block/style/copper', 'bakelite': 'voltaic:block/style/bakelite'},
              'create:block/brass_block')
    rotor(r)
    write_partial('rotor', r.elements, r.textures)
    p = Model('pointer', {'pointer': 'voltaic:block/style/bakelite'}, 'voltaic:block/style/bakelite')
    p.box('pointer', (7.875, DIAL_Y - 0.2, 11.8), (8.125, DIAL_Y + 0.85, 11.95), 'pointer',
          faces=('north', 'east', 'west', 'up', 'down'), uv={fc: [1, 1, 2, 2] for fc in FACES})
    write_partial('pointer', p.elements, p.textures)
    g = Model('glass', {'glass': TEX_GLASS}, TEX_GLASS)
    g.box('pane', (2.25, 5.25, 8.7), (13.75, 14, 8.75), 'glass', faces=('north',), shade=False)
    write_partial('glass', g.elements, g.textures)
    return r


def blockstate():
    variants = {}
    for face, suffix in (('floor', ''), ('wall', '_wall'), ('ceiling', '_ceiling')):
        for facing, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
            v = {'model': f'voltaic:block/{NAME}{suffix}'}
            if y:
                v['y'] = y
            variants[f'face={face},facing={facing}'] = v
    with open(os.path.join(ASSETS, f'blockstates/{NAME}.json'), 'w') as fh:
        json.dump({'variants': variants}, fh, indent=2)


def item_model(rot):
    """The floor model with its rotor and pointers at rest, so the item shows the whole meter."""
    m = Model(f'{NAME}_item', dict(TEXTURES, disc='voltaic:block/style/copper'), 'create:block/brass_casing')
    body(m)
    mount(m, 'floor')
    m.elements += rot.elements
    for x in DIAL_X:
        m.box('pointer', (x - 0.125, DIAL_Y - 0.2, 11.8), (x + 0.125, DIAL_Y + 0.85, 11.95), 'bakelite',
              faces=('north',), uv={'north': [1, 1, 2, 2]})
    display = json.load(open(os.path.join(ORIG, 'voltmeter.json')))['display']
    display = json.loads(json.dumps(display))
    display['gui'] = {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]}
    display['fixed'] = {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]}
    m.write()
    with open(os.path.join(ORIG, f'{NAME}_item.json')) as fh:
        j = json.load(fh)
    j['display'] = display
    with open(os.path.join(ORIG, f'{NAME}_item.json'), 'w') as fh:
        json.dump(j, fh, indent=2)
    with open(os.path.join(ASSETS, f'models/item/{NAME}.json'), 'w') as fh:
        json.dump({'parent': f'voltaic:block/{NAME}_item'}, fh, indent=2)


def check(path):
    j = json.load(open(path))
    for e in j['elements']:
        assert all(-16 <= v <= 32 for v in e['from'] + e['to']), (path, e['name'])
        assert all(e['to'][i] >= e['from'][i] for i in range(3)), (path, e['name'])
        r = e.get('rotation')
        assert r is None or r['angle'] in (-45, -22.5, 0, 22.5, 45), (path, e['name'])
        for f in e['faces'].values():
            assert f['texture'][1:] in j['textures'], (path, e['name'])


def main():
    save(tex_shade(RED, seam=False), 'wh_magnet')
    tex_register().save(os.path.join(TEX, 'wh_register.png'))
    tex_glass().save(os.path.join(TEX, 'wh_glass.png'))
    anchors = None
    for face, suffix in (('floor', ''), ('wall', '_wall'), ('ceiling', '_ceiling')):
        m = Model(NAME + suffix, TEXTURES, 'create:block/brass_casing')
        anchors = body(m)
        mount(m, face)
        m.write()
        check(os.path.join(ORIG, NAME + suffix + '.json'))
    rot = partials()
    for p in ('rotor', 'pointer', 'glass'):
        check(os.path.join(ORIG, NAME, p + '.json'))
    blockstate()
    item_model(rot)
    check(os.path.join(ORIG, NAME + '_item.json'))
    print(NAME, 'posts', anchors)


if __name__ == '__main__':
    main()
