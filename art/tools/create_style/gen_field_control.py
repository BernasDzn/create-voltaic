#!/usr/bin/env python3
"""Field control: the carbon-pile voltage regulator, the Ward Leonard field controller (one model per
handle notch), and field terminals (F+ / F-) added to the dynamo, DC motor, station dynamo and alternator.

Run from the repo root: python3 art/tools/create_style/gen_field_control.py [out_models_dir]
The machine models are patched in place: elements named fterm_* are replaced, the rest is left alone,
so it can be run again. Prints the anchors the block classes use.
"""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ORIG, ANCHORS, OUT  # noqa: F401

BRASS_CAP = [0, 0, 2, 2]

TEX = {
    'casing': 'create:block/brass_casing',
    'brass': 'create:block/brass_block',
    'iron': 'create:block/industrial_iron_block',
    'coil': 'voltaic:block/style/coil',
    'bakelite': 'voltaic:block/style/bakelite',
    'copper': 'voltaic:block/style/copper',
    'porcelain': 'voltaic:block/style/porcelain',
    'graphite': 'voltaic:block/style/iron_graphite',
    'terminal': 'voltaic:block/style/terminal',
}


def brass_cap(m, label):
    stem, cap = m.elements[-2], m.elements[-1]
    stem['name'] = f'post_{label}_stem'
    cap['name'] = f'post_{label}_cap'
    for f in cap['faces'].values():
        f['uv'] = list(BRASS_CAP)


# ---------------------------------------------------------------- voltage regulator (SURFACE, wall-authored)
def voltage_regulator():
    """Carbon-pile regulator on a brass panel: the pile stack in a porcelain-ended frame on the left,
    the sensing solenoid on the right, the armature lever across the top pressing on the pile through a
    spring, a dashpot under the coil and the set-point knob on the front."""
    m = Model('voltage_regulator', TEX, 'create:block/brass_casing')
    m.box('backplate', (2, 1, 14), (14, 15, 16), 'casing', cull=('south',),
          uv={'north': [0, 0, 16, 16], 'south': [0, 0, 16, 16],
              'east': [0, 0, 2, 16], 'west': [0, 0, 2, 16], 'up': [0, 0, 16, 2], 'down': [0, 14, 16, 16]})
    for i, (x, y) in enumerate(((2.5, 1.5), (12.5, 1.5), (2.5, 13.5), (12.5, 13.5))):
        m.box(f'bolt_{i}', (x, y, 13.5), (x + 1, y + 1, 14), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('base', (3, 2.5, 13.25), (13, 13.5, 14), 'bakelite', faces=('north', 'east', 'west', 'up', 'down'))
    # carbon pile: a stack of graphite discs between porcelain end blocks, held in a brass frame
    m.box('pile_foot', (3.75, 3, 9.5), (7.25, 4.25, 13.25), 'porcelain')
    for k in range(9):
        y = 4.25 + k * 0.75
        inset = 0.25 if k % 2 else 0
        m.box(f'pile_disc_{k}', (4 + inset, y, 9.75 + inset), (7 - inset, y + 0.75, 13 - inset), 'graphite')
    m.box('pile_head', (3.75, 11, 9.5), (7.25, 12, 13.25), 'porcelain')
    for nm, x in (('w', 3.25), ('e', 7.25)):
        m.box(f'pile_rod_{nm}', (x, 3, 11), (x + 0.5, 12.5, 11.75), 'brass')
    m.box('spring_cap', (4.75, 12, 10.5), (6.25, 12.5, 12.25), 'brass')
    # solenoid: coil between bakelite cheeks on an iron frame
    m.box('coil_frame', (8.5, 3, 12.5), (12.5, 10.5, 13.25), 'iron')
    m.box('coil_cheek_lo', (8.75, 5, 9.5), (12.25, 5.5, 12.5), 'bakelite')
    m.box('coil', (9, 5.5, 9.75), (12, 9.5, 12.25), 'coil', faces=('north', 'east', 'west'))
    m.box('coil_cheek_hi', (8.75, 9.5, 9.5), (12.25, 10, 12.5), 'bakelite')
    m.box('plunger', (10, 10, 10.5), (11, 12, 11.5), 'iron')
    # dashpot under the coil
    m.box('dashpot', (9.5, 3, 10), (11.5, 5, 12), 'brass')
    m.box('dashpot_rod', (10.25, 2.5, 10.75), (10.75, 3, 11.25), 'iron')
    # armature lever across the top, pivot on the right, pressing the pile's spring cap
    m.box('lever', (4.5, 12.5, 10.25), (12.5, 13.25, 11.75), 'iron')
    m.box('pivot', (12, 11.5, 10), (13, 13.5, 12.75), 'brass')
    # set-point knob and its brass index plate
    m.box('knob_plate', (8.75, 10.75, 8.5), (12.25, 12.25, 8.75), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('knob', (10, 11, 7.5), (11, 12, 8.5), 'bakelite')
    # copper leads to the posts
    m.box('lead_sense_p', (2, 3.25, 13.25), (9, 3.75, 13.5), 'copper')
    m.box('lead_sense_n', (11.5, 3.25, 13.25), (14, 3.75, 13.5), 'copper')
    m.box('lead_pile_a', (2, 12.25, 13.25), (4, 12.75, 13.5), 'copper')
    m.box('lead_pile_b', (12.5, 12.25, 13.25), (14, 12.75, 13.5), 'copper')
    a = {
        'sense+': m.post_side(2, 3.5, 15, '+', -1),
        'sense-': m.post_side(14, 3.5, 15, '-', 1),
    }
    a['pile_a'] = m.post_side(2, 12.5, 15, '+', -1)
    brass_cap(m, 'pile_a')
    a['pile_b'] = m.post_side(14, 12.5, 15, '-', 1)
    brass_cap(m, 'pile_b')
    ANCHORS['voltage_regulator'] = a
    m.write()


# ---------------------------------------------------------------- field controller (HORIZONTAL, faces north)
HANDLE_ANGLES = (-45, -22.5, 0, 22.5, 45)


def field_controller(notch):
    """A Ward Leonard master controller: a cast-iron pillar with a brass top, the notched quadrant
    and the handle on it, and the terminal board on its back. Notch 2 is the centre (off); the
    handle swings 22.5 degrees per model, toward the player's right for forward."""
    angle = HANDLE_ANGLES[notch]
    m = Model(f'field_controller_{notch}', TEX, 'create:block/industrial_iron_block')
    m.box('plinth', (2.5, 0, 3.5), (13.5, 1.5, 12.5), 'iron', cull=('down',))
    m.box('pillar', (4, 1.5, 5), (12, 12.5, 11), 'iron')
    m.box('band_lo', (3.75, 3, 4.75), (12.25, 3.75, 11.25), 'brass')
    m.box('band_hi', (3.75, 10.5, 4.75), (12.25, 11.25, 11.25), 'brass')
    m.box('top', (3, 12.5, 4), (13, 13.5, 12), 'casing',
          uv={'up': [0, 0, 16, 16], 'down': [0, 0, 16, 16], 'north': [0, 0, 16, 2], 'south': [0, 0, 16, 2],
              'east': [0, 0, 16, 2], 'west': [0, 0, 16, 2]})
    # notched quadrant: brass arc of studs in front of the spindle
    for k, a in enumerate(HANDLE_ANGLES):
        import math
        r = 3.6
        x = 8 + r * math.sin(math.radians(a))
        z = 8 - r * math.cos(math.radians(a))
        tex = 'copper' if k == 2 else 'brass'
        m.box(f'notch_{k}', (x - 0.4, 13.5, z - 0.4), (x + 0.4, 13.9, z + 0.4), tex)
    m.box('spindle_boss', (7, 13.5, 7), (9, 14.25, 9), 'brass')
    rot = {'angle': angle, 'axis': 'y', 'origin': [8, 14, 8]} if angle else None
    m.box('handle_arm', (7.5, 14.25, 3.25), (8.5, 15, 9), 'brass', rot=rot)
    m.box('handle_grip', (7.25, 15, 3), (8.75, 17.5, 4.5), 'bakelite', rot=rot)
    # front index plate: forward / off / reverse
    m.box('index_plate', (6, 7, 4.75), (10, 9.5, 5), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    # terminal board on the back: supply (top row), output to the field (bottom row)
    m.box('terminal_board', (4.5, 3.5, 11), (11.5, 10, 11.5), 'bakelite')
    a = {
        'supply+': m.post_dir((6, 8.5, 0), '+z', 11.5, '+', 0.75),
        'supply-': m.post_dir((10, 8.5, 0), '+z', 11.5, '-', 0.75),
        'out+': m.post_dir((6, 5, 0), '+z', 11.5, '+', 0.75),
        'out-': m.post_dir((10, 5, 0), '+z', 11.5, '-', 0.75),
    }
    if notch == 2:
        ANCHORS['field_controller'] = a
    m.write()


def post_dir(self, centre, axis, base, polarity, height=1.0):
    """A post leaving a surface along any axis (see gen_andesite.AModel.post_dir)."""
    axes = {'+x': (0, 1), '-x': (0, -1), '+y': (1, 1), '-y': (1, -1), '+z': (2, 1), '-z': (2, -1)}
    cap_uv = {'+': [8, 0, 10, 2], '-': [12, 0, 14, 2], 'line': [0, 0, 2, 2]}
    i, s = axes[axis]
    c = list(centre)

    def span(a0, a1, half):
        f, t = [0, 0, 0], [0, 0, 0]
        for k in range(3):
            if k == i:
                f[k], t[k] = sorted((a0, a1))
            else:
                f[k], t[k] = c[k] - half, c[k] + half
        return f, t

    side = [fc for fc in FACES if fc not in {0: ('east', 'west'), 1: ('up', 'down'), 2: ('north', 'south')}[i]]
    f, t = span(base, base + s * height, 1)
    self.box(f'post_{polarity}_stem', f, t, 'terminal', faces=side, uv={fc: [0, 0, 2, 2] for fc in side})
    f, t = span(base + s * height, base + s * (height + 0.75), 1.25)
    self.box(f'post_{polarity}_cap', f, t, 'terminal', uv={fc: cap_uv[polarity] for fc in FACES})
    a = list(c)
    a[i] = base + s * (height + 0.75)
    return tuple(a)


Model.post_dir = post_dir


# ---------------------------------------------------------------- field terminals on the machines
def patch(name, add):
    """Replaces the fterm_* elements of an existing model with what `add(m)` builds."""
    path = os.path.join(OUT, name + '.json')
    data = json.load(open(path))
    data['elements'] = [e for e in data['elements'] if not e.get('name', '').startswith('fterm_')]
    m = Model(name, data['textures'], data['textures'].get('particle', ''))
    if 'bakelite' not in data['textures']:
        data['textures']['bakelite'] = 'voltaic:block/style/bakelite'
    if 'terminal' not in data['textures']:
        data['textures']['terminal'] = 'voltaic:block/style/terminal'
    anchors = add(m)
    for e in m.elements:
        e['name'] = 'fterm_' + e['name']
    data['elements'].extend(m.elements)
    with open(path, 'w') as fh:
        json.dump(data, fh, indent=2)
    ANCHORS[name + ' field'] = anchors


def dynamo_field(m):
    # a second, lower bakelite strip behind the armature terminal box, on the yoke
    m.box('field_strip', (4.75, 14, 5.25), (11.25, 14.75, 7.75), 'bakelite')
    return {'F+': m.post(6.5, 6.5, 14.75, '+', 0.75), 'F-': m.post(9.5, 6.5, 14.75, '-', 0.75)}


def dc_motor_field(m):
    m.box('field_strip', (5, 14.5, 10), (11, 15.25, 12.5), 'bakelite')
    return {'F+': m.post(6.5, 11.25, 15.25, '+', 0.75), 'F-': m.post(9.5, 11.25, 15.25, '-', 0.75)}


def station_dynamo_field(m):
    # caps on the two field bushings that were only studs, kept under the y = 32 model limit
    return {'F+': m.post(4.5, 19, 30.75, '+', 0.5), 'F-': m.post(11.5, 19, 30.75, '-', 0.5)}


def alternator_field(m):
    # slip-ring leads come up to two smaller bushings at the back of the terminal box lid
    m.box('field_bushing_a', (4.5, 28.5, 24.75), (6.5, 29, 26.75), 'porcelain')
    m.box('field_bushing_b', (9.5, 28.5, 24.75), (11.5, 29, 26.75), 'porcelain')
    return {'F+': m.post(5.5, 25.75, 29, '+', 0.75), 'F-': m.post(10.5, 25.75, 29, '-', 0.75)}


if __name__ == '__main__':
    voltage_regulator()
    for n in range(5):
        field_controller(n)
    patch('dynamo', dynamo_field)
    patch('dc_motor', dc_motor_field)
    patch('station_dynamo', station_dynamo_field)
    patch('alternator', alternator_field)
    for k, v in ANCHORS.items():
        print(k, '  '.join(f'{n} {tuple(round(c, 3) for c in p)}' for n, p in v.items()))
