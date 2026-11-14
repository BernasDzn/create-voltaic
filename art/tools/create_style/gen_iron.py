#!/usr/bin/env python3
"""Create-style batch 4 (industrial iron): station dynamo (+rotor), power transformer (+hot, tap handle),
arc furnace (+electrodes, glow).

The geometry of these multiblocks comes from the art threads (frozen in iron_src/). This generator keeps
every element, pivot and partial position, re-materials each part by name (Create's industrial iron and
railway casing for the structure, Voltaic's electrical textures for windings, porcelain, contacts),
re-maps UVs world-aligned (pieces split on block boundaries, so each face samples one 16 px tile the way
Create's casings do), and swaps the old bushing studs for the shared terminal posts.

Run from the repo root: python3 art/tools/create_style/gen_iron.py [out_models_dir]"""
import copy, json, os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ORIG, ANCHORS, OUT  # noqa: F401

SRC = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'iron_src')
IRON = ['#989797', '#8d8b8b', '#757171', '#595858', '#494848', '#3f3e42', '#2b2b2e']  # sampled from Create
GRAPHITE = ['#5e6064', '#4a4c50', '#3a3c40', '#2c2e31']
FIREBRICK = ['#efe0c0', '#dcc9a3', '#c2ab84', '#9c8463']
GLOW = ['#fff3c4', '#ffd27a', '#ffad42', '#f08a2c']

TEXTURES = {
    'iron': 'create:block/industrial_iron_block',
    'iron_top': 'create:block/industrial_iron_block_top',
    'rail': 'create:block/railway_casing_side',
    'brass': 'create:block/brass_block',
    'coil': 'voltaic:block/style/coil',
    'copper': 'voltaic:block/style/copper',
    'porcelain': 'voltaic:block/style/porcelain',
    'bakelite': 'voltaic:block/style/bakelite',
    'terminal': 'voltaic:block/style/terminal',
    'lamp': 'voltaic:block/style/lamp',
    'lam': 'voltaic:block/style/iron_lamination',
    'fins': 'voltaic:block/style/iron_radiator',
    'graphite': 'voltaic:block/style/iron_graphite',
    'firebrick': 'voltaic:block/style/iron_firebrick',
    'glow': 'voltaic:block/style/iron_glow',
    'dial': 'voltaic:block/style/iron_tap_dial',
}


# ---------------------------------------------------------------- batch textures
def tex_lamination():
    """Laminated electrical steel: thin horizontal sheets, varnish line every other row."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = IRON[2] if y % 2 == 0 else IRON[3]
            if y % 4 == 3:
                c = IRON[4]
            if x == 0 or y == 0:
                c = IRON[1]
            if x == 15 or y == 15:
                c = IRON[5]
            put(im, x, y, c)
    return im


def tex_radiator(hot=False):
    """Pressed-steel radiator fins: vertical corrugations in Create's industrial-iron greys."""
    pal = IRON if not hot else ['#d88a5a', '#c0683f', '#a04a2c', '#7c3622', '#5e2a1d', '#4a231b', '#341914']
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = [pal[1], pal[2], pal[3], pal[2]][x % 4]
            if y in (0, 15):
                c = pal[4]
            put(im, x, y, c)
    return im


def tex_graphite():
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = GRAPHITE[1]
            if x % 6 == 0:
                c = GRAPHITE[0]
            if (x * 7 + y * 3) % 13 == 0:
                c = GRAPHITE[2]
            if x == 15 or y == 15:
                c = GRAPHITE[3]
            put(im, x, y, c)
    return im


def tex_firebrick():
    """Refractory brick, 8x4 courses offset by half a brick."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            row = y // 4
            off = 4 if row % 2 else 0
            c = FIREBRICK[1]
            if y % 4 == 0:
                c = FIREBRICK[0]
            if y % 4 == 3 or (x + off) % 8 == 7:
                c = FIREBRICK[3]
            put(im, x, y, c)
    return im


def tex_glow():
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = GLOW[1]
            if (x + y) % 5 == 0:
                c = GLOW[0]
            if (x * 3 + y) % 7 == 0:
                c = GLOW[2]
            put(im, x, y, c)
    return im


def tex_tap_dial():
    """Cream tap-changer plate with a dark border; the tap marks are separate model elements."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = CREAM[0]
            if x in (0, 15) or y in (0, 15):
                c = BAKELITE[2]
            elif x == 14 or y == 14:
                c = CREAM[2]
            put(im, x, y, c)
    return im


def write_textures():
    save(tex_lamination(), 'iron_lamination')
    save(tex_radiator(False), 'iron_radiator')
    save(tex_radiator(True), 'iron_radiator_hot')
    save(tex_graphite(), 'iron_graphite')
    save(tex_firebrick(), 'iron_firebrick')
    save(tex_glow(), 'iron_glow')
    save(tex_tap_dial(), 'iron_tap_dial')


# ---------------------------------------------------------------- re-materialing
AXES = {'x': 0, 'y': 1, 'z': 2}
NEG_FACE = {0: 'west', 1: 'down', 2: 'north'}
POS_FACE = {0: 'east', 1: 'up', 2: 'south'}


def split16(f, t):
    """Split a box at every block boundary (multiple of 16) strictly inside it.
    Yields (from, to, faces_to_drop) so the internal faces at the cuts are left out."""
    pieces = [(list(f), list(t), set())]
    for a in range(3):
        out = []
        for pf, pt, drop in pieces:
            cuts = [k * 16 for k in range(-1, 3) if pf[a] < k * 16 < pt[a]]
            edges = [pf[a]] + cuts + [pt[a]]
            for i in range(len(edges) - 1):
                nf, nt, nd = list(pf), list(pt), set(drop)
                nf[a], nt[a] = edges[i], edges[i + 1]
                if i > 0:
                    nd.add(NEG_FACE[a])
                if i < len(edges) - 2:
                    nd.add(POS_FACE[a])
                out.append((nf, nt, nd))
        pieces = out
    return pieces


class Restyler(Model):
    """A Model built from a frozen art-thread model: each element gets a material by name."""

    def __init__(self, name, src, rules, particle='create:block/industrial_iron_block'):
        super().__init__(name, {}, particle)
        self.src = json.load(open(os.path.join(SRC, src + '.json')))
        self.rules = [(re.compile(p), mat) for p, mat in rules]
        self.used = set()

    def material(self, name):
        for rx, mat in self.rules:
            if rx.search(name):
                return mat
        raise KeyError(f'{self.name}: no material rule for element {name!r}')

    def add(self, el, mat=None):
        mat = mat or self.material(el['name'])
        if mat is None:
            return
        faces = [fc for fc in FACES if fc in el['faces']]
        for i, (f, t, drop) in enumerate(split16(el['from'], el['to'])):
            fs = [fc for fc in faces if fc not in drop]
            if not fs:
                continue
            nm = el['name'] if i == 0 else f"{el['name']}~{i}"
            new = self.box(nm, f, t, mat, faces=fs, rot=el.get('rotation'), shade=el.get('shade', True))
            if 'neoforge_data' in el:
                new['neoforge_data'] = el['neoforge_data']
        self.used.add(mat)

    def restyle(self, skip=()):
        for el in self.src['elements']:
            if any(re.search(s, el['name']) for s in skip):
                continue
            self.add(el)

    def box(self, name, f, t, tex, **kw):
        keys = tex.values() if isinstance(tex, dict) else [tex]
        for k in keys:
            if k:
                self.textures[k] = TEXTURES[k]
        return super().box(name, f, t, tex, **kw)


# ---------------------------------------------------------------- station dynamo  (iron tier)
DYNAMO_RULES = [
    (r'^(bedplate|pedestal_.*_foot|yoke_foot)', 'iron'),
    (r'^(pedestal_.*_column|bearing_.*_(cheek|cap)_?[we]?$|bearing_.*_cap$)', 'iron'),
    (r'oiler|end_cap|nameplate|brush_holder', 'brass'),
    (r'^yoke_', 'rail'),
    (r'^flange_', 'iron'),
    (r'^field_coil', 'coil'),
    (r'^pole_shoe', 'lam'),
    (r'^rocker', 'iron'),
    (r'^brush_', 'graphite'),
    (r'^lead_', 'copper'),
    (r'^terminal_frame', 'iron'),
    (r'^terminal_board', 'bakelite'),
    (r'^bushing_.*_(skirt|body)', 'porcelain'),
    (r'^bushing_field_.*_stud', 'brass'),
    (r'^lifting_lug', 'iron'),
]
ROTOR_RULES = [
    (r'^(commutator|riser)', 'copper'),
    (r'^armature', 'lam'),
    (r'^end_turns', 'coil'),
    (r'^shaft_stub', 'iron'),
]


def station_dynamo():
    m = Restyler('station_dynamo', 'station_dynamo', DYNAMO_RULES)
    # the + and - bushings lose their body and stud; the shared posts stand on the porcelain skirt
    m.restyle(skip=(r'^bushing_(pos|neg)_(body|stud)$',))
    p = m.post(4.5, 13.5, 30.75, '+', height=0.5)
    n = m.post(11.5, 13.5, 30.75, '-', height=0.5)
    # shunt-field links: copper straps from the field bushings to the armature posts
    m.box('field_link_pos', (4, 30.75, 14.5), (5, 31.25, 18.5), 'copper')
    m.box('field_link_neg', (11, 30.75, 14.5), (12, 31.25, 18.5), 'copper')
    ANCHORS['station_dynamo'] = (p, n)
    m.write()

    r = Restyler('station_dynamo/rotor', 'station_dynamo_rotor', ROTOR_RULES)
    r.restyle()
    r.write()


# ---------------------------------------------------------------- power transformer  (iron tier)
TRANSFORMER_RULES = [
    (r'^skid|^base_flange|^lid$|^rib_rear|^lifting_lug', 'iron'),
    (r'^tank', 'rail'),
    (r'^fin_', 'fins'),
    (r'^header_', 'iron'),
    (r'^conservator_(saddle|filler)', 'iron'),
    (r'^conservator_band', 'brass'),
    (r'^conservator_sight_glass|^buchholz_window', 'lamp'),
    (r'^conservator_\d', 'rail'),
    (r'^buchholz_(relay|pipe)', 'brass'),
    (r'^breather_jar', 'lamp'),
    (r'^breather', 'iron'),
    (r'^tap_housing', 'iron'),
    (r'^tap_dial', 'dial'),
    (r'^tap_boss', 'brass'),
    (r'^tap_mark', 'bakelite'),
    (r'^rating_plate|^drain_valve_(body|spout)', 'brass'),
    (r'^drain_valve_wheel', 'iron'),
    (r'^earth_terminal', 'copper'),
]
TAP_RULES = [
    (r'^hub', 'brass'),
    (r'^lever', 'iron'),
    (r'^(grip|pointer)', 'bakelite'),
]
# terminal posts: + at the lower model x. HV pair mid-lid (z 14), LV pair near the front (z 6.75)
HV_X, LV_X, HV_Z, LV_Z = (12.5, 19.5), (12.5, 19.5), 14, 6.75


def bushing(m, tag, x, z, y0, height, sheds, polarity):
    """Square Create-style porcelain bushing: iron flange, porcelain core with sheds, terminal post on top."""
    m.box(f'{tag}_flange', (x - 1.75, y0, z - 1.75), (x + 1.75, y0 + 0.5, z + 1.75), 'iron')
    top = y0 + 0.5 + height
    m.box(f'{tag}_core', (x - 1, y0 + 0.5, z - 1), (x + 1, top, z + 1), 'porcelain',
          faces=('north', 'south', 'east', 'west'))
    for i in range(sheds):
        y = y0 + 1.25 + i * (height - 1.5) / max(sheds - 1, 1)
        m.box(f'{tag}_shed{i}', (x - 1.5, y, z - 1.5), (x + 1.5, y + 0.5, z + 1.5), 'porcelain')
    return m.post(x, z, top, polarity, height=1.0)


def power_transformer():
    m = Restyler('power_transformer', 'power_transformer', TRANSFORMER_RULES)
    m.restyle(skip=(r'^(hv|lv)_\d_',))
    hv = [bushing(m, f'hv_{i}', x, HV_Z, 23.5, 6.25, 4, pol) for i, (x, pol) in enumerate(zip(HV_X, '+-'))]
    lv = [bushing(m, f'lv_{i}', x, LV_Z, 23.5, 2.25, 2, pol) for i, (x, pol) in enumerate(zip(LV_X, '+-'))]
    ANCHORS['power_transformer HV'] = tuple(hv)
    ANCHORS['power_transformer LV'] = tuple(lv)
    m.write()
    hot = {'credit': 'Create: Voltaic, generated by art/tools/create_style/gen_iron.py',
           'parent': 'voltaic:block/power_transformer',
           'textures': {'fins': 'voltaic:block/style/iron_radiator_hot'}}
    with open(os.path.join(OUT, 'power_transformer_hot.json'), 'w') as fh:
        json.dump(hot, fh, indent=2)

    t = Restyler('power_transformer/tap_handle', 'power_transformer_tap_handle', TAP_RULES)
    t.restyle()
    t.write()


# ---------------------------------------------------------------- arc furnace  (iron tier)
FURNACE_RULES = [
    (r'^(rail_[we]|rocker_)', 'iron'),
    (r'^hearth', 'iron'),
    (r'^(lower|upper)_shell', 'rail'),
    (r'^band_|^flange_|^roof_ring|^roof_tier|^rib_|^roof_lug', 'iron'),
    (r'^seal_', 'bakelite'),
    (r'^delta_|^spout_channel', 'firebrick'),
    (r'^collar_', 'copper'),
    (r'^spout_', 'iron'),
    (r'^nameplate|^door_handle', 'brass'),
    (r'^door_(lintel|sill|jamb)', 'iron'),
    (r'^door_slit', 'bakelite'),
    (r'^door$', 'rail'),
    (r'^platform$', 'iron_top'),
    (r'^platform_step|^rail_post|^handrail|^plinth|^mast', 'iron'),
    (r'^(manifold|riser)', 'copper'),
    (r'^term_box', 'iron'),
    (r'^bushing', 'porcelain'),
    (r'^cable\d_low', 'copper'),
]
ELECTRODE_RULES = [
    (r'_electrode$', 'graphite'),
    (r'_clamp$|_bus$|_cable_lug$', 'copper'),
    (r'_clamp_band$', 'brass'),
    (r'_arm$', 'iron'),
    (r'_sleeve$', 'porcelain'),
    (r'_cable$', 'bakelite'),
]
FURNACE_POSTS = ((30, 10.25, '+'), (30, 23.75, '-'))   # (x, z) on the terminal box lid, + at lower z


def arc_furnace():
    m = Restyler('arc_furnace', 'arc_furnace', FURNACE_RULES)
    m.restyle(skip=(r'^term_box$',))
    # the terminal box grows to the plinth's ends to carry the + and - posts beside the electrode feeds
    m.add({'name': 'term_box', 'from': [28, 3.5, 8.5], 'to': [32, 9, 25.5], 'faces': dict.fromkeys(FACES)}, 'iron')
    ANCHORS['arc_furnace'] = tuple(m.post(x, z, 9, pol) for x, z, pol in FURNACE_POSTS)
    m.write()

    e = Restyler('arc_furnace/electrodes', 'arc_furnace_electrodes', ELECTRODE_RULES)
    e.restyle()
    e.write()

    g = Restyler('arc_furnace/glow', 'arc_furnace_glow', [(r'^glow', 'glow')])
    g.restyle()
    g.write()

    # the item shows the furnace with its electrodes in (block + electrodes partial, item display kept)
    item_path = os.path.join(OUT, '..', 'item', 'arc_furnace.json')
    display = json.load(open(item_path)).get('display') if os.path.exists(item_path) else None
    item = {'credit': 'Create: Voltaic, generated by art/tools/create_style/gen_iron.py', 'parent': 'block/block',
            'textures': {**m.textures, **e.textures}, 'elements': m.elements + e.elements}
    if display:
        item['display'] = display
    with open(item_path, 'w') as fh:
        json.dump(item, fh, indent=2)


def check(path):
    """Every coordinate inside Minecraft's -16..32 model limit, every texture key defined."""
    m = json.load(open(path))
    for e in m['elements']:
        for v in e['from'] + e['to']:
            assert -16 <= v <= 32, (path, e['name'], v)
        for fc in e['faces'].values():
            assert fc['texture'][1:] in m['textures'], (path, e['name'], fc['texture'])
            assert all(0 <= u <= 16 for u in fc['uv']), (path, e['name'], fc['uv'])
    return len(m['elements'])


if __name__ == '__main__':
    write_textures()
    station_dynamo()
    power_transformer()
    arc_furnace()
    for n in ('station_dynamo', 'station_dynamo/rotor', 'power_transformer', 'power_transformer/tap_handle',
              'arc_furnace', 'arc_furnace/electrodes', 'arc_furnace/glow', '../item/arc_furnace'):
        print(f'{n}: {check(os.path.join(OUT, n + ".json"))} elements')
    for k, (p, n) in ANCHORS.items():
        print(f'{k}: + {p}  - {n}')
