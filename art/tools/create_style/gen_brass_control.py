#!/usr/bin/env python3
"""Create-style batch 2 (brass tier, control and switchboard): relay, contactor, solenoid switch
(each + _on), circuit breaker (+ _tripped, lever partial), synchroscope, frequency meter, and the
oscilloscope's knobs.

Run from the repo root: python3 art/tools/create_style/gen_brass_control.py [out_models_dir]

Layout rules for this batch (see art/CREATE_STYLE.md):
- Every block is wall-authored (Placement.SURFACE: back plate at z 14..16, front faces north).
  The back plate is a Create brass casing panel with brass corner bolts, like the meters.
- Mechanisms keep their old geometry and travel (relay armature tilt, contactor armature
  stroke, solenoid plunger drop, breaker lever pivot, needle pivots): only materials change,
  so renderers and the _on models line up as before.
- Terminals: + / − posts (red / blue-black) for coils and meter ports; inline line / load
  terminals get the same post with a plain brass cap. Wall gear posts leave the case sideways
  (+ on the low model x side); the narrow solenoid switch and the breaker take line on top
  and load underneath. ANCHORS (printed at the end) are what the block classes use.
"""
import json, math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ORIG, ANCHORS, OUT  # noqa: F401

GROUP = 'brass_control'
BRASS_CAP = [0, 0, 2, 2]   # terminal atlas: plain brass, for inline line / load terminals


def T(name):
    return f'voltaic:block/style/{GROUP}_{name}'


BASE_TEX = {
    'casing': 'create:block/brass_casing',
    'brass': 'create:block/brass_block',
    'iron': 'create:block/industrial_iron_block',
    'coil': 'voltaic:block/style/coil',
    'bakelite': 'voltaic:block/style/bakelite',
    'copper': 'voltaic:block/style/copper',
    'porcelain': 'voltaic:block/style/porcelain',
    'terminal': 'voltaic:block/style/terminal',
}


def tex(**extra):
    t = dict(BASE_TEX)
    t.update(extra)
    return t


# ---------------------------------------------------------------- batch textures
def tex_chute():
    """Arc chute: moulded bakelite with vertical splitter-plate slots."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = BAKELITE[1]
            if x % 3 == 2:
                c = BAKELITE[3]                  # slot between splitter plates
            elif x % 3 == 0:
                c = BAKELITE[0]                  # lit plate edge
            if y in (0, 15):
                c = BAKELITE[2]
            put(im, x, y, c)
    return im


def dial_ground():
    im = canvas()
    for y in range(16):
        for x in range(16):
            put(im, x, y, BAKELITE[2])
    for y in range(3, 13):
        for x in range(3, 13):
            put(im, x, y, CREAM[2] if x in (3, 12) or y in (3, 12) else CREAM[0])
    return im


def tex_dial_sync():
    """Synchroscope: full ring of ticks round the centre pivot, red in-phase mark at twelve,
    small red 'fast' arrowhead clockwise of it and a dark 'slow' one anticlockwise."""
    im = dial_ground()
    cx = cy = 7.5          # pivot (8, 8) in model px; the dial texture is world-aligned
    for k in range(12):
        a = math.radians(k * 30)
        x, y = cx + 3.5 * math.sin(a), cy - 3.5 * math.cos(a)
        if k == 0:
            continue
        put(im, round(x), round(y), BAKELITE[2])
    put(im, 7, 4, RED[1])
    put(im, 8, 4, RED[1])
    put(im, 7, 5, RED[0])
    put(im, 8, 5, RED[0])
    put(im, 10, 4, RED[1])                       # fast >
    put(im, 11, 5, RED[1])
    put(im, 5, 4, BAKELITE[3])                    # < slow
    put(im, 4, 5, BAKELITE[3])
    return im


def tex_dial_hz():
    """Frequency meter: 120° tick arc with the rated-frequency tick in red, 'Hz' below."""
    im = dial_ground()
    cx, cy = 7.5, 8.5
    for deg in range(-60, 61, 20):
        a = math.radians(deg)
        x, y = cx + 3.6 * math.sin(a), cy - 3.6 * math.cos(a)
        put(im, round(x), round(y), BAKELITE[2])
    put(im, 7, 5, RED[1])
    put(im, 8, 5, RED[1])
    glyphs = [(4, 9, ['#.#', '#.#', '###', '#.#']), (8, 9, ['###', '.##', '##.', '###'])]
    for gx, gy, rows in glyphs:
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch == '#':
                    put(im, gx + i, gy + j, BAKELITE[3])
    return im


def write_textures():
    save(tex_chute(), f'{GROUP}_chute')
    save(tex_dial_sync(), f'{GROUP}_dial_sync')
    save(tex_dial_hz(), f'{GROUP}_dial_hz')


# ---------------------------------------------------------------- shared pieces
def backplate(m, x0, y0, x1, y1, bolts=True):
    """Create brass casing panel at z 14..16, frame band showing on the face, with corner bolts."""
    m.box('backplate', (x0, y0, 14), (x1, y1, 16), 'casing', cull=('south',),
          uv={'north': [0, 0, 16, 16], 'south': [0, 0, 16, 16],
              'east': [0, 0, 2, 16], 'west': [0, 0, 2, 16], 'up': [0, 0, 16, 2], 'down': [0, 14, 16, 16]})
    if bolts:
        for i, (x, y) in enumerate(((x0 + 0.5, y0 + 0.5), (x1 - 1.5, y0 + 0.5),
                                    (x0 + 0.5, y1 - 1.5), (x1 - 1.5, y1 - 1.5))):
            m.box(f'bolt_{i}', (x, y, 13.5), (x + 1, y + 1, 14), 'brass',
                  faces=('north', 'east', 'west', 'up', 'down'))


def brass_cap(m, label):
    """Recolour the post just added (stem + cap) as an inline brass terminal named `label`."""
    stem, cap = m.elements[-2], m.elements[-1]
    stem['name'] = f'post_{label}_stem'
    cap['name'] = f'post_{label}_cap'
    for f in cap['faces'].values():
        f['uv'] = list(BRASS_CAP)


def side_post(m, x0, y, polarity, d, label=None):
    a = m.post_side(x0, y, 15, polarity, d)
    if label:
        brass_cap(m, label)
    return a


def write(m, orig_name):
    m.write(os.path.join(ORIG, orig_name + '.json'))


# ---------------------------------------------------------------- relay (light RelayBlock)
def relay(on):
    name = 'relay_on' if on else 'relay'
    m = Model(name, tex(), 'create:block/brass_casing')
    backplate(m, 2, 1, 14, 15)
    m.box('base', (3, 3.25, 13.5), (13, 12.75, 14), 'bakelite', faces=('north', 'east', 'west', 'up', 'down'))
    # magnet: iron yoke, coil between bakelite cheeks
    m.box('yoke_back', (6, 4, 12.75), (10, 9.75, 13.5), 'iron')
    m.box('yoke_foot', (6, 4, 9.75), (10, 4.75, 12.75), 'iron')
    m.box('coil_cheek_bottom', (6.25, 4.75, 9.75), (9.75, 5.25, 12.75), 'bakelite')
    m.box('coil', (6.5, 5.25, 10), (9.5, 8.75, 12.5), 'coil', faces=('north', 'east', 'west'))
    m.box('coil_cheek_top', (6.25, 8.75, 9.75), (9.75, 9.25, 12.75), 'bakelite')
    m.box('pole_face', (7, 9.25, 10.5), (9, 9.75, 12), 'iron')
    m.box('hinge_0', (5.5, 9.5, 12.75), (6, 10.75, 13.5), 'brass')
    m.box('hinge_1', (10, 9.5, 12.75), (10.5, 10.75, 13.5), 'brass')
    # fixed contacts on brass brackets
    m.box('fixed_contact_l', (4, 7, 9), (5.5, 7.75, 9.75), 'copper')
    m.box('contact_bracket_l', (4.25, 7, 9.75), (5.25, 7.75, 13.5), 'brass')
    m.box('fixed_contact_r', (10.5, 7, 9), (12, 7.75, 9.75), 'copper')
    m.box('contact_bracket_r', (10.75, 7, 9.75), (11.75, 7.75, 13.5), 'brass')
    # moving armature: tilted 22.5° when released, flat when pulled in (same as before)
    rot = None if on else {'angle': 22.5, 'axis': 'x', 'origin': [8, 9.75, 13.5]}
    m.box('armature', (6, 9.75, 9), (10, 10.5, 13.5), 'iron', rot=rot)
    m.box('lifter', (7, 8.25, 9), (9, 9.75, 9.75), 'bakelite', rot=rot)
    m.box('contact_blade', (4, 7.75, 9), (12, 8.25, 9.75), 'copper', rot=rot)
    # copper straps on the base to the side posts
    m.box('strap_line', (2, 12, 13.25), (5.25, 13, 13.5), 'copper')
    m.box('strap_line_down', (4.25, 7.75, 13.25), (5.25, 12, 13.5), 'copper', faces=('north', 'east', 'west'))
    m.box('strap_load', (10.75, 12, 13.25), (14, 13, 13.5), 'copper')
    m.box('strap_load_down', (10.75, 7.75, 13.25), (11.75, 12, 13.5), 'copper', faces=('north', 'east', 'west'))
    m.box('lead_plus', (2, 3, 13.25), (7, 3.75, 13.5), 'copper')
    m.box('lead_minus', (9, 3, 13.25), (14, 3.75, 13.5), 'copper')
    a = {
        'coil+': side_post(m, 2, 3.5, '+', -1),
        'coil-': side_post(m, 14, 3.5, '-', 1),
        'line': side_post(m, 2, 12.5, '+', -1, 'line'),
        'load': side_post(m, 14, 12.5, '-', 1, 'load'),
    }
    ANCHORS['relay'] = a
    write(m, 'relay')


# ---------------------------------------------------------------- contactor (heavy RelayBlock)
def contactor(on):
    name = 'contactor_on' if on else 'contactor'
    m = Model(name, tex(chute=T('chute')), 'create:block/brass_casing')
    backplate(m, 1, 0, 15, 16)
    m.box('frame_back', (3, 2.5, 13), (13, 10.5, 14), 'iron', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('frame_cheek_0', (3, 2.5, 9.25), (4, 10.5, 13), 'iron')
    m.box('frame_cheek_1', (12, 2.5, 9.25), (13, 10.5, 13), 'iron')
    m.box('coil', (4.5, 3.25, 9.5), (11.5, 9.75, 13), 'coil', faces=('east', 'west', 'up', 'down'))
    m.box('coil_flange', (4.25, 3, 9), (11.75, 10, 9.5), 'bakelite')
    m.box('pole_face', (6.25, 5, 8.75), (9.75, 8, 9), 'iron')
    for i, x in enumerate((3, 6, 9, 12)):
        m.box(f'fixed_contact_{i}', (x, 10.5, 9.5), (x + 1, 12.5, 14), 'copper')
    m.box('strap_line', (3, 12.5, 13.25), (4, 14, 14), 'copper')
    m.box('strap_load', (12, 12.5, 13.25), (13, 14, 14), 'copper')
    m.box('strap_line_post', (1, 13, 13.25), (3, 14, 14), 'copper')
    m.box('strap_load_post', (13, 13, 13.25), (15, 14, 14), 'copper')
    m.box('link_inner', (7, 11.25, 12), (9, 11.75, 13), 'copper')
    m.box('arc_chute', (2, 13, 7.5), (14, 15.5, 11.5), 'chute')
    m.box('chute_bracket_0', (5, 13.25, 11.5), (6.5, 14.75, 14), 'brass')
    m.box('chute_bracket_1', (9.5, 13.25, 11.5), (11, 14.75, 14), 'brass')
    # moving carrier: 1.5 px stroke towards the magnet when energised (same as before)
    dz = 1.5 if on else 0
    m.box('armature', (5.5, 3.5, 6.25 + dz), (10.5, 9.5, 7.25 + dz), 'iron')
    m.box('armature_bolt', (7.5, 6, 6 + dz), (8.5, 7, 6.25 + dz), 'brass')
    m.box('carrier_arm', (7.25, 9.5, 6.25 + dz), (8.75, 10.75, 7.25 + dz), 'bakelite')
    m.box('crossbar', (2.5, 10.75, 6.25 + dz), (13.5, 11.5, 7.25 + dz), 'bakelite')
    m.box('bridge_l', (3, 10.75, 7.25 + dz), (7, 12.25, 8 + dz), 'copper')
    m.box('bridge_r', (9, 10.75, 7.25 + dz), (13, 12.25, 8 + dz), 'copper')
    m.box('lead_plus', (1, 1.5, 13.25), (5, 2.5, 14), 'copper')
    m.box('lead_minus', (11, 1.5, 13.25), (15, 2.5, 14), 'copper')
    a = {
        'coil+': side_post(m, 1, 2, '+', -1),
        'coil-': side_post(m, 15, 2, '-', 1),
        'line': side_post(m, 1, 13.5, '+', -1, 'line'),
        'load': side_post(m, 15, 13.5, '-', 1, 'load'),
    }
    ANCHORS['contactor'] = a
    write(m, 'contactor')


# ---------------------------------------------------------------- solenoid switch
def solenoid_switch(on):
    name = 'solenoid_switch_on' if on else 'solenoid_switch'
    m = Model(name, tex(), 'create:block/brass_casing')
    backplate(m, 4, 2, 12, 14)
    m.box('frame_foot', (5, 4, 11.25), (11, 4.5, 14), 'iron')
    m.box('frame_bar_0', (5, 4.5, 12.5), (5.5, 9, 14), 'iron')
    m.box('frame_bar_1', (10.5, 4.5, 12.5), (11, 9, 14), 'iron')
    m.box('coil_cheek_bottom', (5.75, 4.5, 11.25), (10.25, 5, 13.75), 'bakelite')
    m.box('coil', (6, 5, 11.5), (10, 8, 13.5), 'coil', faces=('north', 'east', 'west'))
    m.box('coil_cheek_top', (5.75, 8, 11.25), (10.25, 8.5, 13.75), 'bakelite')
    m.box('fixed_contact_l', (5.25, 9.25, 11.75), (6.5, 10, 14), 'copper')
    m.box('fixed_contact_r', (9.5, 9.25, 11.75), (10.75, 10, 14), 'copper')
    m.box('strap_top', (10.75, 9.25, 13.5), (11.75, 10, 14), 'copper')
    m.box('strap_side', (11, 3.5, 13.5), (11.75, 9.25, 14), 'copper')
    m.box('strap_foot', (8.5, 3, 13.5), (11.75, 3.5, 14), 'copper')
    m.box('strap_load', (7.5, 2, 13.5), (8.5, 3.5, 14), 'copper', faces=('north', 'east', 'west', 'up'))
    # plunger drops 1.5 px when energised; the braid stretches to the line strap
    dy = -1.5 if on else 0
    m.box('plunger', (7.25, 7.5 + dy, 11.75), (8.75, 10.75 + dy, 13.25), 'iron')
    m.box('plunger_head', (7, 10.75 + dy, 11.5), (9, 11.5 + dy, 13.5), 'brass')
    m.box('blade', (5, 11.5 + dy, 11.75), (11, 12 + dy, 12.75), 'copper')
    m.box('braid', (7.5, 12 + dy, 12.75), (8.5, 12.5, 13.5), 'copper')
    m.box('strap_line', (7.5, 12.5, 13.5), (8.5, 14, 14), 'copper', faces=('north', 'east', 'west', 'down'))
    p = m.post(8, 15, 14, '+', 1.0)
    brass_cap(m, 'line')
    q = m.post_down(8, 15, 2, '-', 1.0)
    brass_cap(m, 'load')
    ANCHORS['solenoid_switch'] = {'line': p, 'load': q}
    write(m, 'solenoid_switch')


# ---------------------------------------------------------------- circuit breaker
def circuit_breaker(tripped):
    name = 'circuit_breaker_tripped' if tripped else 'circuit_breaker'
    flag = 'voltaic:block/circuit_breaker_flag_tripped' if tripped else 'voltaic:block/circuit_breaker_flag'
    m = Model(name, tex(chute=T('chute'), flag=flag), 'create:block/brass_casing')
    backplate(m, 1, 0, 15, 16)
    # moulded bakelite case; the lever (partial) pivots at (8, 5, 5.25) in front of it
    m.box('body', (3, 2, 6), (13, 11, 14), 'bakelite', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('arc_chute_0', (3.5, 11, 6.5), (7.5, 14, 11.5), 'chute', faces=('north', 'east', 'west', 'up'))
    m.box('arc_chute_1', (8.5, 11, 6.5), (12.5, 14, 11.5), 'chute', faces=('north', 'east', 'west', 'up'))
    m.box('line_bus_0', (4.75, 11, 11.5), (6.25, 14, 12.5), 'copper', faces=('north', 'east', 'west'))
    m.box('line_bus_1', (9.75, 11, 11.5), (11.25, 14, 12.5), 'copper', faces=('north', 'east', 'west'))
    m.box('line_bridge', (4.75, 14, 11.5), (11.25, 14.75, 13.5), 'copper')
    m.box('load_bridge', (4.5, 1, 9), (11.5, 2, 12), 'copper', faces=('north', 'east', 'west', 'down'))
    # flag window: green closed / red tripped, brass bezel; porcelain rating plate
    m.box('flag', (3.5, 8, 5.75), (6.5, 10, 6), 'flag', faces=('north',), uv='full')
    m.box('bezel_top', (3, 10, 5.5), (7, 10.5, 6), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('bezel_bottom', (3, 7.5, 5.5), (7, 8, 6), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('bezel_left', (6.5, 8, 5.5), (7, 10, 6), 'brass', faces=('north', 'east', 'west'))
    m.box('bezel_right', (3, 8, 5.5), (3.5, 10, 6), 'brass', faces=('north', 'east', 'west'))
    m.box('nameplate', (9.5, 8, 5.75), (12.5, 9.5, 6), 'porcelain', faces=('north', 'east', 'west', 'up', 'down'))
    # overcurrent trip coil (right) and time-delay dashpot (left), on the back plate
    m.box('trip_coil', (13.5, 3, 8.5), (15.5, 8, 11.5), 'coil', faces=('north', 'east', 'west'))
    m.box('coil_cheek_0', (13.25, 2.5, 8.25), (15.75, 3, 11.75), 'bakelite')
    m.box('coil_cheek_1', (13.25, 8, 8.25), (15.75, 8.5, 11.75), 'bakelite')
    m.box('trip_link', (13, 5, 9.25), (13.5, 6, 10.25), 'iron')
    m.box('dashpot', (0.75, 3, 8.5), (2.75, 7, 11), 'brass')
    m.box('dashpot_rod', (1.5, 7, 9.5), (2, 9, 10), 'iron')
    m.box('dashpot_link', (2, 8.5, 9.5), (3, 9, 10), 'iron')
    p = m.post(8, 12.5, 14.75, '+', 0.5)
    brass_cap(m, 'line')
    q = m.post_down(8, 10.5, 1, '-', 0.25)
    brass_cap(m, 'load')
    ANCHORS['circuit_breaker'] = {'line': p, 'load': q}
    write(m, 'circuit_breaker')


def breaker_lever():
    """Partial: same pivot (8, 5, 5.25) and shape as before, brass arm, bakelite grip."""
    m = Model('circuit_breaker/lever', {'brass': 'create:block/brass_block',
                                       'bakelite': 'voltaic:block/style/bakelite'},
              'voltaic:block/style/bakelite')
    m.box('hub', (6.5, 4, 4.5), (9.5, 6, 6), 'brass')
    m.box('arm', (7.25, 6, 4.75), (8.75, 12, 5.75), 'brass')
    m.box('ferrule', (7, 12, 4.5), (9, 12.5, 6), 'brass')
    m.box('grip', (6.75, 12.5, 4.25), (9.25, 15, 6.25), 'bakelite')
    m.write(os.path.join(ORIG, 'circuit_breaker/lever.json'))


# ---------------------------------------------------------------- dial instruments
def dial_case(m):
    backplate(m, 1, 1, 15, 15, bolts=False)
    m.box('dial', (3, 3, 12.5), (13, 13, 14), {'north': 'dial', 'east': 'bakelite', 'west': 'bakelite',
                                                'up': 'bakelite', 'down': 'bakelite', 'south': None})
    for nm, f, t in (('bezel_t', (2, 13, 12), (14, 14, 14)), ('bezel_b', (2, 2, 12), (14, 3, 14)),
                     ('bezel_l', (13, 3, 12), (14, 13, 14)), ('bezel_r', (2, 3, 12), (3, 13, 14))):
        m.box(nm, f, t, 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    for i, (x, y) in enumerate(((1.5, 1.5), (13.5, 1.5), (1.5, 13.5), (13.5, 13.5))):
        m.box(f'bolt_{i}', (x, y, 13.5), (x + 1, y + 1, 14), 'brass', faces=('north', 'east', 'west', 'up', 'down'))


def synchroscope():
    """Needle partial pivots at (8, 8, 12.5) on the dial face, as before. Two voltage ports:
    running bus on the left posts, incoming machine on the right, + above −."""
    m = Model('synchroscope', tex(dial=T('dial_sync')), 'create:block/brass_casing')
    dial_case(m)
    ANCHORS['synchroscope'] = {
        'bus+': m.post_side(1, 10, 15, '+', -1), 'bus-': m.post_side(1, 6, 15, '-', -1),
        'inc+': m.post_side(15, 10, 15, '+', 1), 'inc-': m.post_side(15, 6, 15, '-', 1),
    }
    names = {}   # post_side names by polarity only: keep names unique
    for e in m.elements:
        if e['name'].startswith('post_'):
            n = names.get(e['name'], 0)
            names[e['name']] = n + 1
            e['name'] = e['name'] + ('_bus' if n == 0 else '_incoming')
    m.write(os.path.join(ORIG, 'synchroscope.json'))


def frequency_meter():
    """Same case and posts as the voltmeter (batch 0): + left, − right, at y 8."""
    m = Model('frequency_meter', tex(dial=T('dial_hz')), 'create:block/brass_casing')
    dial_case(m)
    ANCHORS['frequency_meter'] = {'+': m.post_side(1, 8, 15, '+', -1), '-': m.post_side(15, 8, 15, '-', 1)}
    m.write(os.path.join(ORIG, 'frequency_meter.json'))


# ---------------------------------------------------------------- oscilloscope knobs
def oscilloscope_knobs():
    """The oscilloscope already follows the guide; only its knobs move to style/bakelite.
    Everything else (trace rectangle x 5-14, y 3-10.2, tube face z 2.5) is left untouched."""
    path = os.path.join(OUT, 'oscilloscope.json')
    m = json.load(open(path))
    m['textures']['bakelite'] = 'voltaic:block/style/bakelite'
    for e in m['elements']:
        if e.get('name', '').startswith('knob_') and not e['name'].startswith('knob_mark'):
            for fc, face in e['faces'].items():
                face['texture'] = '#bakelite'
                face['uv'] = [round(v, 4) for v in clamp_uv(auto_uv(fc, e['from'], e['to']))]
    with open(path, 'w') as fh:
        json.dump(m, fh, indent=2)


if __name__ == '__main__':
    write_textures()
    for s in (False, True):
        relay(s)
        contactor(s)
        solenoid_switch(s)
        circuit_breaker(s)
    breaker_lever()
    synchroscope()
    frequency_meter()
    oscilloscope_knobs()
    for k, v in ANCHORS.items():
        print(k, '  '.join(f'{n} {tuple(round(c, 3) for c in p)}' for n, p in v.items()))
