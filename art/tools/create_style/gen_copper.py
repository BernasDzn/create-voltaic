#!/usr/bin/env python3
"""Create-style batch 3 (copper tier: storage and AC): lead-acid battery (+ busbars), mercury-arc
rectifier (+ on), induction motor (+ rotor), three-phase alternator (+ rotor), electrolytic refinery
(+ cathodes, item model).

Run from the repo root: python3 art/tools/create_style/gen_copper.py [out_models_dir]

The pre-restyle models are kept in copper_src/ as the geometry source: every partial keeps its
elements, pivots and travel exactly, and only its textures change. Structural parts are re-cut in
Create's copper casing with world-aligned UVs; the electrical working parts (rectifier bulb, refinery
bath and plates, alternator nameplates) keep their painted atlas.
"""
import copy, json, os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ORIG, ANCHORS, OUT, FACES  # noqa: F401

SRC = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'copper_src')
LAMINATION = ['#a7aeaa', '#8a908d', '#6c716e', '#555957', '#3e403f']
GLASS = ['#d9e6dc', '#bccdc2', '#9fb3a8', '#7d8f86']
ACID = ['#9cc4b4', '#82ad9c', '#6a9483']
LEAD = ['#7c8590', '#5f6670', '#474d56']


def src(name):
    return json.load(open(os.path.join(SRC, name + '.json')))


# ---------------------------------------------------------------- batch textures
def tex_lamination():
    """Electrical steel stack: andesite-grey sheets, a dark seam every second row, rivet line."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = LAMINATION[1] if y % 2 == 0 else LAMINATION[2]
            if x == 0 or y == 0:
                c = LAMINATION[0]
            if x == 15 or y == 15:
                c = LAMINATION[3]
            if x in (4, 11) and y % 4 == 1:
                c = LAMINATION[4]                                  # through-bolts
            put(im, x, y, c)
    return im


def tex_cell():
    """Glass accumulator jar: pale glass, acid up to row 3, lead plates as vertical stripes."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            if y < 3:
                c = GLASS[0] if y == 0 or x == 0 else GLASS[1]       # air gap above the acid
            else:
                c = ACID[1]
                if x % 3 == 1:
                    c = LEAD[1] if y > 4 else LEAD[0]                # plates seen through the acid
                if x % 3 == 2:
                    c = ACID[2]
                if y == 3:
                    c = ACID[0]                                      # meniscus
            if x == 15 or y == 15:
                c = GLASS[3]
            put(im, x, y, c)
    return im


def write_textures():
    save(tex_lamination(), 'copper_lamination')
    save(tex_cell(), 'copper_cell')


# ---------------------------------------------------------------- helpers
def cuts(a, b):
    out = [a] + [k * 16 for k in range(-1, 3) if a < k * 16 < b] + [b]
    return list(zip(out, out[1:]))


def tbox(m, name, f, t, tex, faces=FACES, cull=(), rot=None, shade=True):
    """Model.box split on the 16 px grid so world-aligned UVs never leave the 0..16 sprite.
    Pieces keep the element's rotation origin, so the geometry is unchanged; inner faces are dropped."""
    pieces = [(x, y, z) for x in cuts(f[0], t[0]) for y in cuts(f[1], t[1]) for z in cuts(f[2], t[2])]
    for i, (xs, ys, zs) in enumerate(pieces):
        pf, pt = (xs[0], ys[0], zs[0]), (xs[1], ys[1], zs[1])
        keep = [fc for fc in faces if (
            (fc == 'west' and pf[0] == f[0]) or (fc == 'east' and pt[0] == t[0]) or
            (fc == 'down' and pf[1] == f[1]) or (fc == 'up' and pt[1] == t[1]) or
            (fc == 'north' and pf[2] == f[2]) or (fc == 'south' and pt[2] == t[2]))]
        if keep:
            m.box(name if len(pieces) == 1 else f'{name}#{i}', pf, pt, tex, faces=keep,
                  cull=[c for c in cull if c in keep], rot=copy.deepcopy(rot), shade=shade)


def keep(m, el, key):
    """Copy a source element unchanged, pointing its faces at texture `key`."""
    e = copy.deepcopy(el)
    for fc in e['faces'].values():
        fc['texture'] = '#' + key
    m.elements.append(e)


def restyle(m, elements, rules):
    """rules: list of (regex, action); action is a texture key, 'keep:<key>' or 'drop'."""
    for el in elements:
        for pat, act in rules:
            if re.fullmatch(pat, el['name']):
                break
        else:
            raise SystemExit(f'{m.name}: no rule for element {el["name"]}')
        if act == 'drop':
            continue
        if act.startswith('keep:'):
            keep(m, el, act[5:])
            continue
        faces = [fc for fc in FACES if fc in el['faces']]
        cull = [fc for fc in faces if el['faces'][fc].get('cullface') == fc]
        tbox(m, el['name'], el['from'], el['to'], act, faces=faces, cull=cull, rot=el.get('rotation'),
             shade=el.get('shade', True))


def finish(m, extra=None, display_from=None):
    m.write(display_from)
    path = os.path.join(OUT, m.name + '.json')
    d = json.load(open(path))
    d['credit'] = 'Create: Voltaic, generated by art/tools/create_style/gen_copper.py'
    for k, v in (extra or {}).items():
        if v is None:
            d.pop(k, None)
        else:
            d[k] = v
    with open(path, 'w') as fh:
        json.dump(d, fh, indent=2)


T_CASING = 'create:block/copper_casing'
COMMON = {
    'casing': T_CASING,
    'copper': 'voltaic:block/style/copper',
    'coil': 'voltaic:block/style/coil',
    'porcelain': 'voltaic:block/style/porcelain',
    'bakelite': 'voltaic:block/style/bakelite',
    'brass': 'create:block/brass_block',
    'lamination': 'voltaic:block/style/copper_lamination',
    'terminal': 'voltaic:block/style/terminal',
}


def tex(*keys, **more):
    d = {k: COMMON[k] for k in keys}
    d.update(more)
    return d


# ---------------------------------------------------------------- lead-acid battery
def battery():
    m = Model('lead_acid_battery', tex('casing', 'terminal', 'bakelite', cell='voltaic:block/style/copper_cell'),
              T_CASING)
    m.box('base', (0, 0, 0), (16, 2, 16), 'casing', cull=('down',))
    m.box('lid', (0, 13, 0), (16, 16, 16), 'casing', cull=('up',))
    for i, (x, z) in enumerate(((0, 0), (14, 0), (0, 14), (14, 14))):
        m.box(f'corner_{i}', (x, 2, z), (x + 2, 13, z + 2), 'casing')
    # front panel carries the charge gauge partial (plate at z -0.5..0, segments at -0.75)
    m.box('front_panel', (2, 2, 0), (14, 13, 1.5), 'casing', faces=('north', 'south', 'east', 'west'))
    for i, (x, z) in enumerate(((2.5, 2.5), (8.5, 2.5), (2.5, 8.5), (8.5, 8.5))):
        z0 = max(z, 1.5)
        m.box(f'cell_{i}', (x, 2, z0), (x + 5, 13, z + 5), 'cell', faces=('north', 'south', 'east', 'west'),
              uv={fc: [0, 3, 5, 14] for fc in ('north', 'south', 'east', 'west')})
    for i, x in enumerate((4.5, 10.5)):
        m.box(f'vent_{i}', (x, 16, 11), (x + 1.5, 16.5, 12.5), 'bakelite', faces=('north', 'south', 'east', 'west', 'up'))
    p = m.post(5, 4.5, 16, '+', 1.0)
    n = m.post(11, 4.5, 16, '-', 1.0)
    ANCHORS['lead_acid_battery'] = (p, n)
    finish(m, display_from=os.path.join(SRC, 'lead_acid_battery.json'))

    # busbars, drawn by the battery in front: strap from each post to the same post one block on
    bb = Model('lead_acid_battery/busbar_south', tex('copper', 'brass'), COMMON['copper'])
    for pol, x in (('pos', 5), ('neg', 11)):
        bb.box(f'strap_{pol}', (x - 0.5, 16, 4.5), (x + 0.5, 16.5, 20.5), 'copper',
               faces=('north', 'south', 'east', 'west', 'up'))
        bb.box(f'splice_{pol}', (x - 0.75, 16, 15), (x + 0.75, 16.75, 17), 'copper',
               faces=('north', 'south', 'east', 'west', 'up'))
        for j, z in enumerate((15.25, 16.25)):
            bb.box(f'bolt_{pol}_{j}', (x - 0.25, 16.75, z), (x + 0.25, 17, z + 0.5), 'brass',
                   faces=('north', 'south', 'east', 'west', 'up'))
    finish(bb)
    be = Model('lead_acid_battery/busbar_east', tex('copper', 'brass'), COMMON['copper'])
    be.box('strap', (11, 16, 4), (21, 16.5, 5), 'copper', faces=('north', 'south', 'east', 'west', 'up'))
    be.box('splice', (15, 16, 3.75), (17, 16.75, 5.25), 'copper', faces=('north', 'south', 'east', 'west', 'up'))
    for j, x in enumerate((15.25, 16.25)):
        be.box(f'bolt_{j}', (x, 16.75, 4.25), (x + 0.5, 17, 4.75), 'brass', faces=('north', 'south', 'east', 'west', 'up'))
    finish(be)


# ---------------------------------------------------------------- mercury-arc rectifier
RECT_GLASS = r'(mercury_pool|arc_column|plasma|bulb_.*|arm_.|anode_glow_.|anode_.|anode_lead_.|cathode_seat|cathode_cap)'
RECT_POSTS = {'nw': (1.75, 1.75), 'ne': (14.25, 1.75), 'sw': (1.75, 14.25), 'se': (14.25, 14.25)}


def rectifier(on):
    name = 'rectifier_on' if on else 'rectifier'
    s = src(name)
    m = Model(name, tex('casing', 'copper', 'porcelain', 'terminal', glass=s['textures']['0']), T_CASING)
    m.box('plinth', (0, 0, 0), (16, 2.5, 16), 'casing', cull=('down',))
    restyle(m, s['elements'], [
        (RECT_GLASS, 'keep:glass'),
        (r'band_.', 'copper'),
        (r'(plinth|nameplate|cathode_bus|post_..|insulator_..|terminal_..|strap_..)', 'drop'),
    ])
    for k, (x, z) in RECT_POSTS.items():
        m.box(f'column_{k}', (x - 1.25, 2.5, z - 1.25), (x + 1.25, 12, z + 1.25), 'casing',
              faces=('north', 'south', 'east', 'west'))
        m.box(f'insulator_{k}', (x - 1, 12, z - 1), (x + 1, 13.5, z + 1), 'porcelain',
              faces=('north', 'south', 'east', 'west', 'up'))
        m.box(f'shed_{k}', (x - 1.5, 12.5, z - 1.5), (x + 1.5, 13, z + 1.5), 'porcelain')
    # AC in on the front pair, DC out on the back pair; + at the lower model X
    a = (m.post(1.75, 1.75, 13.5, '+', 1.0), m.post(14.25, 1.75, 13.5, '-', 1.0))
    d = (m.post(1.75, 14.25, 13.5, '+', 1.0), m.post(14.25, 14.25, 13.5, '-', 1.0))
    ANCHORS['rectifier AC'] = a
    ANCHORS['rectifier DC'] = d
    finish(m, {'render_type': 'minecraft:translucent'})


# ---------------------------------------------------------------- induction motor
def induction_motor():
    m = Model('induction_motor', tex('casing', 'coil', 'bakelite', 'terminal'), T_CASING)
    m.box('base', (0, 0, 0), (16, 2, 16), 'casing', cull=('down',))
    H0, H1 = 5.5, 10.5           # 5x5 shaft bore around Create's 4x4 shaft
    m.box('end_n_l', (0, 2, 0), (H0, 16, 2.5), 'casing', cull=('north',))
    m.box('end_n_r', (H1, 2, 0), (16, 16, 2.5), 'casing', cull=('north',))
    m.box('end_n_b', (H0, 2, 0), (H1, H0, 2.5), 'casing', cull=('north',))
    m.box('end_n_t', (H0, H1, 0), (H1, 16, 2.5), 'casing', cull=('north',))
    # stator windings, seen through windows in the side walls
    m.box('stator', (1.5, 2, 2.5), (14.5, 14.5, 12.5), 'coil', faces=('east', 'west'))
    for side, (x0, x1) in (('w', (0, 1.5)), ('e', (14.5, 16))):
        cull = ('west',) if side == 'w' else ('east',)
        m.box(f'wall_{side}_b', (x0, 2, 2.5), (x1, 4.5, 12.5), 'casing', faces=('east', 'west', 'up'), cull=cull)
        m.box(f'wall_{side}_t', (x0, 12.5, 2.5), (x1, 16, 12.5), 'casing', faces=('east', 'west', 'down'), cull=cull)
        m.box(f'wall_{side}_f', (x0, 4.5, 2.5), (x1, 12.5, 4.5), 'casing', faces=('east', 'west', 'south'), cull=cull)
        m.box(f'wall_{side}_k', (x0, 4.5, 11.5), (x1, 12.5, 12.5), 'casing', faces=('east', 'west', 'north'), cull=cull)
    m.box('top', (1.5, 14.5, 2.5), (14.5, 16, 12.5), 'casing', faces=('up',), cull=('up',))
    # fan cowl: side walls, roof and a slotted back grille (the rotor's fan turns at z 13..14.25)
    m.box('cowl_w', (0, 2, 12.5), (2, 16, 16), 'casing', faces=('west', 'east', 'up', 'south'), cull=('west',))
    m.box('cowl_e', (14, 2, 12.5), (16, 16, 16), 'casing', faces=('west', 'east', 'up', 'south'), cull=('east',))
    m.box('cowl_top', (2, 14, 12.5), (14, 16, 16), 'casing', faces=('up', 'down', 'south'), cull=('up',))
    for i, (y0, y1) in enumerate(((2, 3), (4, H0), (H1, 12), (13, 14))):
        m.box(f'grille_{i}', (2, y0, 15), (14, y1, 16), 'casing', faces=('north', 'south', 'up', 'down'),
              cull=('south',))
    m.box('grille_l', (2, H0, 15), (H0, H1, 16), 'casing', faces=('north', 'south', 'east'), cull=('south',))
    m.box('grille_r', (H1, H0, 15), (14, H1, 16), 'casing', faces=('north', 'south', 'west'), cull=('south',))
    m.box('terminal_box', (5, 16, 4.5), (11, 17, 8.5), 'bakelite', faces=('north', 'south', 'east', 'west', 'up'))
    ANCHORS['induction_motor'] = (m.post(6.5, 6.5, 17, '+', 1.0), m.post(9.5, 6.5, 17, '-', 1.0))
    finish(m, {'render_type': 'minecraft:cutout'}, display_from=os.path.join(SRC, 'induction_motor.json'))

    r = Model('induction_motor/rotor', tex('copper', 'lamination', 'casing'), COMMON['copper'])
    restyle(r, src('induction_motor_rotor')['elements'], [
        (r'end_ring_.*', 'copper'),
        (r'core_.*', 'lamination'),
        (r'fan_hub_.*', 'copper'),
        (r'blade_.*', 'casing'),
    ])
    finish(r, {'parent': None, 'render_type': 'minecraft:cutout'})


# ---------------------------------------------------------------- three-phase alternator
def alternator():
    s = src('alternator')
    m = Model('alternator', tex('casing', 'coil', 'lamination', 'copper', 'porcelain', 'bakelite', 'brass',
                                'terminal', plate=s['textures']['0']), T_CASING)
    restyle(m, s['elements'], [
        (r'(bedplate|pedestal_.*|stator_foot_.|exciter_foot|brush_post)', 'casing'),
        (r'bearing_.*_oiler', 'brass'),
        (r'bearing_.*', 'casing'),
        (r'exciter_(yoke|flange)_..', 'casing'),
        (r'exciter_pole_..', 'lamination'),
        (r'(exciter_brush_.|slip_brush_.|brush_bar)', 'bakelite'),
        (r'(exciter_brush_holder_.|slip_brush_holder_.|exciter_rocker.*)', 'brass'),
        (r'field_lead_.*', 'copper'),
        (r'(stator_frame_..|frame_ring_.*)', 'casing'),
        (r'stator_core_..', 'lamination'),
        (r'end_turns_.*', 'coil'),
        (r'(rear_arm_.|rear_hub_.*)', 'casing'),
        (r'terminal_box.*', 'casing'),
        (r'bushing_.*', 'drop'),
        (r'lifting_lug_front', 'brass'),
        (r'nameplate_.', 'keep:plate'),
    ])
    # two line terminals on porcelain bushings on the terminal box lid (the old U/V/W bushings went)
    for pol, x in (('+', 5.5), ('-', 10.5)):
        m.box(f'bushing_{pol}', (x - 1.5, 28.5, 20.5), (x + 1.5, 29.25, 23.5), 'porcelain')
        m.box(f'bushing_{pol}_core', (x - 1, 29.25, 21), (x + 1, 30, 23), 'porcelain',
              faces=('north', 'south', 'east', 'west', 'up'))
    ANCHORS['alternator'] = (m.post(5.5, 22, 30, '+', 1.0), m.post(10.5, 22, 30, '-', 1.0))
    finish(m, {'parent': None, 'ambientocclusion': False})

    r = Model('alternator/rotor', tex('casing', 'coil', 'lamination', 'copper', 'bakelite'), T_CASING)
    restyle(r, src('alternator_rotor')['elements'], [
        (r'exciter_commutator_.*', 'copper'),
        (r'exciter_armature_.*', 'coil'),
        (r'slip_sleeve_.*', 'bakelite'),
        (r'slip_ring_.*', 'copper'),
        (r'shaft_collar_.*', 'casing'),
        (r'(hub|rim_..|pole_..|pole_shoe_..|shaft_stub)', 'lamination'),
        (r'field_coil_..', 'coil'),
    ])
    finish(r, {'parent': None})


# ---------------------------------------------------------------- electrolytic refinery
def refinery():
    s = src('electrolytic_refinery')
    m = Model('electrolytic_refinery', tex('casing', 'copper', 'porcelain', 'bakelite', 'brass', 'terminal',
                                           bath=s['textures']['0']), T_CASING)
    restyle(m, s['elements'], [
        (r'(plinth_.|tank_.*|cap_.)', 'casing'),
        (r'(lining_.*|electrolyte)', 'keep:bath'),
        (r'hoop.*', 'drop'),
        (r'bus_._insulator.', 'porcelain'),
        (r'bus_.', 'copper'),
        (r'anode._plate', 'keep:bath'),
        (r'anode._(bar|saddle|strap_.)', 'copper'),
        (r'cathode._saddle', 'porcelain'),
        (r'shelf.*', 'casing'),
        (r'term_..._(body|shed.)', 'porcelain'),
        (r'term_..._(cap|nut)', 'drop'),
        (r'term_..._tag', 'keep:bath'),
        (r'lead_.*', 'drop'),
        (r'standoff_.*', 'porcelain'),
        (r'nameplate', 'keep:bath'),
        (r'drain_body', 'brass'),
        (r'drain_handle', 'bakelite'),
    ])
    p = m.post(5, 1.5, 25.5, '+', 1.0)
    n = m.post(11, 1.5, 25.5, '-', 1.0)
    ANCHORS['electrolytic_refinery'] = (p, n)
    # leads leave behind the posts: + up to the anode bus, − along the front and east side to the cathode rail
    m.box('lead_pos_riser', (4.5, 23, 2.5), (5.5, 28.25, 3.5), 'copper')
    m.box('lead_pos_run', (4.5, 28.25, 2.5), (5.5, 29, 3.5), 'copper')
    m.box('lead_neg_riser', (10.5, 23, 2.5), (11.5, 27.75, 3.25), 'copper')
    m.box('lead_neg_front', (11.5, 27, 2.5), (32, 27.75, 3.25), 'copper')
    m.box('lead_neg_east', (31.25, 27, 3.25), (32, 27.75, 30.5), 'copper')
    m.box('lead_neg_up', (31.25, 27.75, 29.25), (32, 29.25, 30.5), 'copper')
    finish(m, {'render_type': 'minecraft:translucent', 'ambientocclusion': False})

    c = Model('electrolytic_refinery/cathodes', tex('copper', 'brass', bath=s['textures']['0']), COMMON['copper'])
    restyle(c, src('electrolytic_refinery_cathodes')['elements'], [
        (r'cathode._plate', 'keep:bath'),
        (r'cathode._(bar|loop_.)', 'copper'),
        (r'rail_.', 'copper'),
        (r'lug_..', 'brass'),
    ])
    finish(c, {'parent': None, 'render_type': 'minecraft:translucent', 'ambientocclusion': False})

    # item model: block + cathodes at one third scale, (x+16, y+8, z+8) / 3
    item_path = os.path.join(OUT, '../item/electrolytic_refinery.json')
    item = json.load(open(item_path))
    sc = lambda v, o: round((v + o) / 3, 4)
    off = (16, 8, 8)
    els = []
    for e in copy.deepcopy(m.elements + c.elements):
        e['from'] = [sc(v, off[i]) for i, v in enumerate(e['from'])]
        e['to'] = [sc(v, off[i]) for i, v in enumerate(e['to'])]
        if 'rotation' in e:
            e['rotation']['origin'] = [sc(v, off[i]) for i, v in enumerate(e['rotation']['origin'])]
        els.append(e)
    tx = dict(m.textures)
    tx.update(c.textures)
    tx['particle'] = T_CASING
    item.update({'credit': 'Create: Voltaic, generated by art/tools/create_style/gen_copper.py',
                 'textures': tx, 'elements': els})
    item.pop('texture_size', None)
    with open(item_path, 'w') as fh:
        json.dump(item, fh, indent=2)


if __name__ == '__main__':
    write_textures()
    battery()
    rectifier(False)
    rectifier(True)
    induction_motor()
    alternator()
    refinery()
    for k, (p, n) in ANCHORS.items():
        print(f'{k}: + {p}  - {n}')
