#!/usr/bin/env python3
"""Create-style batch 1 (andesite tier): dynamo (+rotor kept), knife switch (+blade), fuse box (+blown),
resistor bank (+hot), electric heater (3 states), wire connector, incandescent lamp (+on).

Run from the repo root: python3 art/tools/create_style/gen_andesite.py [out_models_dir]
Prints each block's terminal anchors (model pixels) for the block classes.
"""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ORIG, ANCHORS, OUT  # noqa: F401

CASING = 'create:block/andesite_casing'
ALLOY = 'create:block/andesite_block'      # plain andesite alloy: frames, cages, rods
BRASS_BLOCK = 'create:block/brass_block'

CAP_UV = {'+': [8, 0, 10, 2], '-': [12, 0, 14, 2], 'line': [0, 0, 2, 2]}
AXES = {'+x': (0, 1), '-x': (0, -1), '+y': (1, 1), '-y': (1, -1), '+z': (2, 1), '-z': (2, -1)}


class AModel(Model):
    """Model with an optional render_type and neoforge light on chosen elements."""
    render_type = None

    def write(self, display_from=None):
        super().write(display_from)
        if self.render_type:
            p = os.path.join(OUT, self.name + '.json')
            m = json.load(open(p))
            m = {'credit': m['credit'], 'parent': m['parent'], 'render_type': self.render_type,
                 **{k: v for k, v in m.items() if k not in ('credit', 'parent')}}
            json.dump(m, open(p, 'w'), indent=2)

    def glow(self, el):
        el['shade'] = False
        el['neoforge_data'] = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}
        return el

    def post_dir(self, centre, axis, base, polarity, height=1.0):
        """Terminal post leaving a surface along any axis. centre: the two coordinates across the
        axis, in x, y, z order with the axis one ignored; base: where the stem starts on the axis.
        polarity '+', '-' or 'line' (brass cap: an inline device's line / load terminal).
        Returns the cap's outer centre, the terminal anchor."""
        i, s = AXES[axis]
        c = list(centre)
        cap_u = CAP_UV[polarity]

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
        self.box(f'post_{polarity}_cap', f, t, 'terminal', uv={fc: cap_u for fc in FACES})
        a = list(c)
        a[i] = base + s * (height + 0.75)
        return tuple(a)


# ---------------------------------------------------------------- textures (style/andesite_*)
STEEL = ['#7d827f', '#5f6361', '#4a4d4b', '#353837']
GLOW_HOT = ['#ffd27a', '#ff9a3c', '#e2582a', '#8e2c1a']
GLOW_SUPER = ['#f4fbff', '#c9ecff', '#7fc4ef', '#3f86c4']   # white-blue, like Create's superheated blaze
FIBRE = ['#e9dcb4', '#d4c38e', '#b09d68']


def tex_fuse(blown):
    """Cartridge fuse: cream fibre tube with a rating band; blown: scorched, cracked window."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = FIBRE[1]
            if y in (0, 1):
                c = FIBRE[0]
            if y in (14, 15):
                c = FIBRE[2]
            if 6 <= x <= 9 and 5 <= y <= 10:
                c = RED[1] if not blown else BAKELITE[3]           # red rating band / burnt window
            if blown and ((x * 7 + y * 3) % 5 == 0 or (4 <= x <= 11 and 6 <= y <= 9)):
                c = BAKELITE[2] if (x + y) % 3 else BAKELITE[1]
            put(im, x, y, c)
    return im


def tex_grid(hot):
    """Resistor grid: one serpentine ribbon on a transparent ground (cutout); hot: glowing.
    2 px vertical runs at x 1, 5, 9, 13, joined alternately at the top and bottom."""
    im = canvas()
    pal = GLOW_HOT if hot else ['#c3c8c4', '#9ea39f', '#747875', '#4f5250']
    for k, x0 in enumerate((1, 5, 9, 13)):
        for y in range(1, 15):
            put(im, x0, y, pal[0] if y % 6 else pal[1])
            put(im, x0 + 1, y, pal[2] if y % 6 else pal[3])
    for k, x0 in enumerate((1, 5, 9)):
        y0 = 1 if k % 2 == 0 else 13
        for x in range(x0, x0 + 6):
            put(im, x, y0, pal[1])
            put(im, x, y0 + 1, pal[2])
    return im


def tex_element(state):
    """Heater element: helical wire wound on a ceramic former."""
    pal = {'cold': ['#b8a48c', '#97846d', '#76654f', '#54473b'], 'heated': GLOW_HOT, 'superheated': GLOW_SUPER}[state]
    im = canvas()
    for y in range(16):
        for x in range(16):
            band = (x + y) % 4
            c = [pal[0], pal[1], pal[1], pal[2]][band]
            if y % 4 == 3:
                c = PORCELAIN[2] if state == 'cold' else pal[3]
            put(im, x, y, c)
    return im


def tex_hotplate(state):
    """Cast hot plate (heater top): steel field, raised rim, centre glow in the heated states."""
    import math
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = STEEL[1]
            if x in (0, 15) or y in (0, 15):
                c = STEEL[3]
            elif x in (1, 14) or y in (1, 14):
                c = STEEL[0] if (x == 1 or y == 1) else STEEL[2]
            d = math.hypot(x - 7.5, y - 7.5)
            if state != 'cold' and d < 6.2 and 1 < x < 14 and 1 < y < 14:
                pal = GLOW_HOT if state == 'heated' else GLOW_SUPER
                c = pal[3] if d > 5 else pal[2] if d > 3.6 else pal[1] if d > 2 else pal[0]
            elif 2 < x < 13 and 2 < y < 13 and (round(d) % 3 == 0):
                c = STEEL[2]                                          # spiral groove rings
            put(im, x, y, c)
    return im


def tex_bulb(on):
    im = canvas()
    pal = ['#fff6d6', '#ffe49a', '#f6c35a', '#d9973a'] if on else ['#e9eef0', '#cfd8dc', '#aebbc1', '#8d9ca4']
    for y in range(16):
        for x in range(16):
            c = pal[1]
            if x == 0 or y == 0:
                c = pal[0]
            if x == 15 or y == 15:
                c = pal[2]
            if (x, y) in ((3, 3), (4, 3), (3, 4)):
                c = pal[0]                                            # glint
            put(im, x, y, c)
    return im


def write_textures():
    save(tex_fuse(False), 'andesite_fuse')
    save(tex_fuse(True), 'andesite_fuse_blown')
    save(tex_grid(False), 'andesite_grid')
    save(tex_grid(True), 'andesite_grid_hot')
    for s in ('cold', 'heated', 'superheated'):
        save(tex_element(s), f'andesite_element_{s}')
        save(tex_hotplate(s), f'andesite_hotplate_{s}')
    save(tex_bulb(False), 'andesite_bulb')
    save(tex_bulb(True), 'andesite_bulb_on')


T = 'voltaic:block/style/'


# ---------------------------------------------------------------- dynamo  (DIRECTIONAL, shaft along z)
def dynamo():
    m = AModel('dynamo', {
        'casing': CASING, 'alloy': ALLOY, 'coil': T + 'coil', 'bakelite': T + 'bakelite',
        'copper': T + 'copper', 'terminal': T + 'terminal',
    }, CASING)
    m.box('base', (0, 0, 0), (16, 2, 16), 'casing', cull=('down',))
    # end bells with a 5x5 bore; the rotor partial (x/y 3.75-12.25, z 2.25-13) spins between them
    H0, H1 = 5.5, 10.5
    for side, (z0, z1) in (('n', (0, 2)), ('s', (14, 16))):
        cull = ('north',) if side == 'n' else ('south',)
        m.box(f'end_{side}_l', (1, 2, z0), (H0, 14, z1), 'casing', cull=cull)
        m.box(f'end_{side}_r', (H1, 2, z0), (15, 14, z1), 'casing', cull=cull)
        m.box(f'end_{side}_b', (H0, 2, z0), (H1, H0, z1), 'casing', cull=cull)
        m.box(f'end_{side}_t', (H0, H1, z0), (H1, 14, z1), 'casing', cull=cull)
    # field yoke over the armature, field coils either side; the commutator end (z 2-5) stays open
    m.box('yoke', (1, 12.5, 5), (15, 14, 14), 'casing', faces=('north', 'east', 'west', 'up', 'down'))
    for nm, x0, x1 in (('w', 1, 3.5), ('e', 12.5, 15)):
        m.box(f'field_coil_{nm}', (x0, 2.5, 6), (x1, 12.5, 13), 'coil', faces=('north', 'south', 'east', 'west'))
        m.box(f'pole_{nm}_front', (x0 - 0.25 if nm == 'w' else x0, 2, 5), (x1 if nm == 'w' else x1 + 0.25, 12.5, 6), 'alloy')
        m.box(f'pole_{nm}_back', (x0 - 0.25 if nm == 'w' else x0, 2, 13), (x1 if nm == 'w' else x1 + 0.25, 12.5, 14), 'alloy')
    # brush gear on the commutator: bakelite holders, copper leads up to the terminal box
    for nm, x0, x1 in (('w', 3, 4.75), ('e', 11.25, 13)):
        m.box(f'brush_holder_{nm}', (x0, 7, 2.5), (x1, 9, 4.25), 'bakelite')
        m.box(f'brush_lead_{nm}', (x0 + 0.5, 9, 3), (x0 + 1.25, 14, 3.75), 'copper')
    m.box('terminal_box', (4.5, 14, 1), (11.5, 15.5, 5), 'bakelite')
    ANCHORS['dynamo'] = (m.post(6, 3, 15.5, '+', 1.0), m.post(10, 3, 15.5, '-', 1.0))
    m.box('nameplate', (5.5, 14, 8), (10.5, 14.25, 11), 'copper', faces=('up', 'north', 'south', 'east', 'west'))
    m.write(os.path.join(ORIG, 'dynamo.json'))


# ---------------------------------------------------------------- knife switch  (SURFACE_FLAT, floor-authored)
def knife_switch():
    m = AModel('knife_switch', {
        'casing': CASING, 'copper': T + 'copper', 'porcelain': T + 'porcelain', 'terminal': T + 'terminal',
    }, CASING)
    m.box('base', (2, 0, 0), (14, 2, 16), 'casing', cull=('down',))
    for k, x in enumerate((3.0, 9.0)):
        # jaw end (north) and hinge end (south) on porcelain pads; geometry matches the blade partial
        m.box(f'jaw_pad_{k}', (x, 2, 1.5), (x + 4, 2.5, 4.5), 'porcelain')
        m.box(f'jaw_cheek_l_{k}', (x + 0.5, 2.5, 2), (x + 1.5, 6, 4), 'copper')
        m.box(f'jaw_cheek_r_{k}', (x + 2.5, 2.5, 2), (x + 3.5, 6, 4), 'copper')
        m.box(f'hinge_pad_{k}', (x, 2, 11.5), (x + 4, 2.5, 15), 'porcelain')
        m.box(f'hinge_cheek_l_{k}', (x + 0.5, 2.5, 12.5), (x + 1.5, 5.5, 14.5), 'copper')
        m.box(f'hinge_cheek_r_{k}', (x + 2.5, 2.5, 12.5), (x + 3.5, 5.5, 14.5), 'copper')
    # copper straps tie both poles to one brass post at each end (line = south, load = north)
    m.box('strap_s', (4, 2.5, 14.5), (12, 3, 15.5), 'copper')
    m.box('strap_n', (4, 2.5, 0.5), (12, 3, 1.5), 'copper')
    ANCHORS['knife_switch'] = (m.post_dir((8, 0, 15), '+y', 3, 'line', 1.0),
                               m.post_dir((8, 0, 1), '+y', 3, 'line', 1.0))
    m.write(os.path.join(ORIG, 'knife_switch.json'))

    b = AModel('knife_switch/blade', {'copper': T + 'copper', 'bakelite': T + 'bakelite', 'alloy': ALLOY}, T + 'copper')
    # same elements, names and pivot (y 4.5, z 13.5) as before
    b.box('blade_0', (4.5, 3, 2), (5.5, 5.5, 14), 'copper')
    b.box('pin_0', (3.25, 4, 13), (6.75, 5, 14), 'alloy')
    b.box('blade_1', (10.5, 3, 2), (11.5, 5.5, 14), 'copper')
    b.box('pin_1', (9.25, 4, 13), (12.75, 5, 14), 'alloy')
    b.box('crossbar', (4, 5.5, 4), (12, 6.5, 6), 'bakelite')
    b.box('handle_stem', (7, 6.5, 4.25), (9, 9, 5.75), 'bakelite')
    b.box('handle_knob', (6.5, 9, 3.5), (9.5, 11, 6.5), 'bakelite')
    b.write(os.path.join(ORIG, 'knife_switch/blade.json'))


# ---------------------------------------------------------------- fuse box  (SURFACE, wall-authored)
def fuse_box(blown=False):
    name = 'fuse_box_blown' if blown else 'fuse_box'
    m = AModel(name, {
        'casing': CASING, 'alloy': ALLOY, 'brass': BRASS_BLOCK, 'porcelain': T + 'porcelain',
        'bakelite': T + 'bakelite', 'fuse': T + ('andesite_fuse_blown' if blown else 'andesite_fuse'),
        'terminal': T + 'terminal',
    }, CASING)
    m.box('body', (1, 1, 6), (15, 15, 16), 'casing', cull=('south',))
    # door frame around a window onto the cartridge
    m.box('door_bottom', (1, 1, 3), (15, 5, 6), 'casing', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('door_top', (1, 11, 3), (15, 15, 6), 'casing', faces=('north', 'east', 'west', 'up', 'down'))
    m.box('door_left', (1, 5, 3), (4, 11, 6), 'casing', faces=('north', 'east', 'west'))
    m.box('door_right', (12, 5, 3), (15, 11, 6), 'casing', faces=('north', 'east', 'west'))
    m.box('hinge_lower', (0.25, 2, 3.5), (1, 4.5, 5), 'alloy')
    m.box('hinge_upper', (0.25, 11.5, 3.5), (1, 14, 5), 'alloy')
    m.box('latch', (13, 7, 2.25), (14.5, 9, 3), 'bakelite')
    m.box('carrier', (4.5, 6, 5.5), (11.5, 10, 6), 'porcelain', faces=('north',))
    m.box('clip_w', (4.5, 6.5, 4.5), (5.5, 9.5, 5.5), 'brass')
    m.box('clip_e', (10.5, 6.5, 4.5), (11.5, 9.5, 5.5), 'brass')
    m.box('fuse_tube', (5.5, 7, 3.75), (10.5, 9, 5.25), 'fuse')
    m.box('ferrule_w', (4.75, 6.75, 3.5), (5.5, 9.25, 5.5), 'brass')
    m.box('ferrule_e', (10.5, 6.75, 3.5), (11.25, 9.25, 5.5), 'brass')
    # supply in at the top, load out at the bottom
    ANCHORS[name] = (m.post_dir((8, 0, 10.5), '+y', 15, 'line', 0.5),
                     m.post_dir((8, 0, 10.5), '-y', 1, 'line', 0.5))
    m.write(os.path.join(ORIG, 'fuse_box.json'))


# ---------------------------------------------------------------- resistor bank  (HORIZONTAL)
def resistor_bank(hot=False):
    name = 'resistor_bank_hot' if hot else 'resistor_bank'
    m = AModel(name, {
        'casing': CASING, 'alloy': ALLOY, 'porcelain': T + 'porcelain', 'bakelite': T + 'bakelite',
        'grid': T + ('andesite_grid_hot' if hot else 'andesite_grid'), 'terminal': T + 'terminal',
    }, CASING)
    m.render_type = 'minecraft:cutout'
    m.box('base', (0, 0, 0), (16, 2, 16), 'casing', cull=('down',))
    m.box('lid', (0, 14, 0), (16, 16, 16), 'casing', cull=('up',))
    for i, (x, z) in enumerate(((0, 0), (14, 0), (0, 14), (14, 14))):
        m.box(f'post_{i}', (x, 2, z), (x + 2, 14, z + 2), 'casing')
    # guard rails at mid height on all four sides
    m.box('rail_n', (2, 7.5, 0.5), (14, 8.5, 1.5), 'alloy')
    m.box('rail_s', (2, 7.5, 14.5), (14, 8.5, 15.5), 'alloy')
    m.box('rail_w', (0.5, 7.5, 2), (1.5, 8.5, 14), 'alloy')
    m.box('rail_e', (14.5, 7.5, 2), (15.5, 8.5, 14), 'alloy')
    # five ribbon grids on two tie rods with porcelain spacers
    for k, z in enumerate((3.5, 5.75, 8, 10.25, 12.5)):
        el = m.box(f'grid_{k}', (3, 3, z - 0.01), (13, 13, z + 0.01), 'grid', faces=('north', 'south'),
                   uv={'north': [0, 0, 16, 16], 'south': [0, 0, 16, 16]})
        if hot:
            m.glow(el)
    for k, y in enumerate((4.5, 11.5)):
        m.box(f'tie_rod_{k}', (7.5, y - 0.5, 2), (8.5, y + 0.5, 14), 'alloy')
        m.box(f'spacer_n_{k}', (7, y - 1, 2), (9, y + 1, 3), 'porcelain')
        m.box(f'spacer_s_{k}', (7, y - 1, 13), (9, y + 1, 14), 'porcelain')
    m.box('terminal_strip', (3, 16, 6.5), (13, 17, 9.5), 'bakelite', faces=('north', 'south', 'east', 'west', 'up'))
    ANCHORS[name] = (m.post_dir((5, 0, 8), '+y', 17, 'line', 1.0), m.post_dir((11, 0, 8), '+y', 17, 'line', 1.0))
    m.write(os.path.join(ORIG, 'resistor_bank.json'))


# ---------------------------------------------------------------- electric heater  (HORIZONTAL, under a basin)
def electric_heater(state='cold'):
    name = {'cold': 'electric_heater', 'heated': 'electric_heater_heated',
            'superheated': 'electric_heater_superheated'}[state]
    m = AModel(name, {
        'casing': CASING, 'alloy': ALLOY, 'porcelain': T + 'porcelain',
        'element': T + f'andesite_element_{state}', 'plate': T + f'andesite_hotplate_{state}',
        'terminal': T + 'terminal',
    }, CASING)
    m.box('base', (0, 0, 0), (16, 2, 16), 'casing', cull=('down',))
    m.box('hot_plate', (0, 14, 0), (16, 16, 16), {'up': 'plate', 'down': 'casing', 'north': 'casing',
                                                   'south': 'casing', 'east': 'casing', 'west': 'casing'},
          cull=('up',), uv={'up': [0, 0, 16, 16]})
    if state != 'cold':
        m.glow(m.elements[-1])
        m.elements[-1]['neoforge_data']['block_light'] = 15
    for i, (x, z) in enumerate(((0, 0), (14, 0), (0, 14), (14, 14))):
        m.box(f'post_{i}', (x, 2, z), (x + 2, 14, z + 2), 'casing')
    m.box('back_panel', (2, 2, 13.5), (14, 14, 14.5), 'casing')
    # guard bars across the open front and sides
    for k, y in enumerate((5.5, 10)):
        m.box(f'bar_n_{k}', (2, y, 0.5), (14, y + 1, 1.5), 'alloy')
        m.box(f'bar_w_{k}', (0.5, y, 2), (1.5, y + 1, 14), 'alloy')
        m.box(f'bar_e_{k}', (14.5, y, 2), (15.5, y + 1, 14), 'alloy')
    # three element coils wound on four porcelain formers
    for i, (x, z) in enumerate(((3, 3), (11, 3), (3, 10.5), (11, 10.5))):
        m.box(f'former_{i}', (x, 2, z), (x + 2, 14, z + 2), 'porcelain')
    for k, y in enumerate((3.5, 7.25, 11)):
        for nm, f, t in (('n', (5, y, 3.25), (11, y + 1.5, 4.75)), ('s', (5, y, 10.75), (11, y + 1.5, 12.25)),
                         ('w', (3.25, y, 5), (4.75, y + 1.5, 10.5)), ('e', (11.25, y, 5), (12.75, y + 1.5, 10.5))):
            el = m.box(f'element_{nm}_{k}', f, t, 'element')
            if state != 'cold':
                m.glow(el)
    # terminals leave the back (+ at low x)
    ANCHORS[name] = (m.post_dir((5, 8, 0), '+z', 14.5, '+', 0.75), m.post_dir((11, 8, 0), '+z', 14.5, '-', 0.75))
    m.write(os.path.join(ORIG, 'electric_heater.json'))


# ---------------------------------------------------------------- wire connector  (pin insulator, facing up)
def wire_connector():
    m = AModel('wire_connector', {'alloy': ALLOY, 'porcelain': T + 'porcelain', 'brass': BRASS_BLOCK}, T + 'porcelain')
    m.box('base_plate', (5, 0, 5), (11, 1, 11), 'alloy', cull=('down',))
    m.box('pin', (7, 1, 7), (9, 3, 9), 'alloy')
    m.box('lower_skirt', (5, 3, 5), (11, 4.5, 11), 'porcelain')
    m.box('body', (6, 4.5, 6), (10, 8, 10), 'porcelain')
    m.box('upper_skirt', (5.5, 6, 5.5), (10.5, 7, 10.5), 'porcelain')
    m.box('neck', (6.5, 8, 6.5), (9.5, 9, 9.5), 'porcelain')
    m.box('tie_wire', (6.25, 8.25, 6.25), (9.75, 8.75, 9.75), 'brass')     # wires land here (8.5 px out)
    m.box('cap', (6, 9, 6), (10, 10, 10), 'porcelain')
    m.write(os.path.join(ORIG, 'wire_connector.json'))


# ---------------------------------------------------------------- incandescent lamp  (hanging; FACING=DOWN model)
def lamp(on=False):
    name = 'incandescent_lamp_on' if on else 'incandescent_lamp'
    m = AModel(name, {
        'casing': CASING, 'alloy': ALLOY, 'brass': BRASS_BLOCK, 'bakelite': T + 'bakelite',
        'bulb': T + ('andesite_bulb_on' if on else 'andesite_bulb'), 'terminal': T + 'terminal',
    }, CASING)
    m.render_type = 'minecraft:cutout'
    m.box('rose', (3, 15, 3), (13, 16, 13), 'casing', cull=('up',))
    m.box('rose_dome', (6, 14, 6), (10, 15, 10), 'bakelite')
    # anchors stay where LampBlock has them: (4.5, 13, 8) and (11.5, 13, 8)
    ANCHORS[name] = (m.post_down(4.5, 8, 15, '+', 1.25), m.post_down(11.5, 8, 15, '-', 1.25))
    m.box('stem', (7.5, 12, 7.5), (8.5, 14, 8.5), 'alloy')
    m.box('socket', (6.5, 10.5, 6.5), (9.5, 12, 9.5), 'brass')
    m.box('collar', (6, 9.5, 6), (10, 10.5, 10), 'brass')
    m.box('bulb_neck', (7, 9, 7), (9, 9.5, 9), 'bulb')
    m.box('bulb_shoulder', (6.5, 8, 6.5), (9.5, 9, 9.5), 'bulb')
    m.box('bulb_body', (6, 5.5, 6), (10, 8, 10), 'bulb')
    m.box('bulb_bottom', (6.5, 4.75, 6.5), (9.5, 5.5, 9.5), 'bulb')
    m.box('bulb_tip', (7.75, 4.25, 7.75), (8.25, 4.75, 8.25), 'bulb')
    if on:
        for el in m.elements[-5:]:
            m.glow(el)
    # (filament is hidden inside the opaque bulb in game; kept out of the model)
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


if __name__ == '__main__':
    write_textures()
    dynamo()
    knife_switch()
    fuse_box()
    fuse_box(True)
    resistor_bank()
    resistor_bank(True)
    for s in ('cold', 'heated', 'superheated'):
        electric_heater(s)
    wire_connector()
    lamp()
    lamp(True)
    for k, (p, n) in ANCHORS.items():
        print(f'{k}: {p}  {n}')
