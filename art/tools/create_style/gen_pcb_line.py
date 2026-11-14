#!/usr/bin/env python3
"""Create-style batch 5: the PCB fabrication line.

drafting table, creative PCB table, CNC router (+gantry, spindle), laminator (+rollers),
UV exposure unit (3 states), process tank (+stirrer), screen printer (+screen, squeegee),
assembly bench, test fixture (3 states, +press, lever, needle).

These machines already have detailed geometry (art/tools/pcb/gen_pcb*.py) that the renderers
depend on: board positions, partial pivots, travel limits, shaft bores. So this batch keeps every
element where it is and restyles the materials, the way the guide asks:
- the green cast-iron shells become Create's brass casing (the PCB line is brass tier),
- the black iron frames, legs and hoops become Create's industrial iron,
- polished steel becomes Create's andesite alloy, gauge brass becomes Create's brass block,
- red fibre and bakelite become the shared style bakelite, copper the shared style copper,
all referenced by resource location with world-aligned UVs. Process textures (film, UV tubes,
etchant, nails, dials, lamps, paper, mesh...) stay Voltaic's own.
- The old back-panel binding caps become the shared brass terminal posts, pointing out of the back,
  at the ElectricalBlock default spacing (+ at model x - 2.5, - at x + 2.5, cap face at z 16),
  so they sit exactly where wires attach.
- The creative PCB table uses Create's creative casing instead of industrial iron.

Idempotent: run from the repo root after (re)running the art/tools/pcb generators.
  python3 art/tools/create_style/gen_pcb_line.py
"""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ORIG, auto_uv, clamp_uv, FACES  # noqa: F401

CREDIT = 'Create: Voltaic, restyled by art/tools/create_style/gen_pcb_line.py'

# old texture -> new texture; world-aligned UVs are recomputed for faces that change to these
MATERIALS = {
    'voltaic:block/circuit_breaker_iron': 'create:block/brass_casing',
    'voltaic:block/gauge_case': 'create:block/brass_casing',
    'voltaic:block/pcb_iron_vent': 'create:block/brass_casing',
    'voltaic:block/heater_iron': 'create:block/industrial_iron_block',
    'voltaic:block/control_steel': 'create:block/andesite_block',
    'voltaic:block/gauge_brass': 'create:block/brass_block',
    'voltaic:block/control_fibre': 'voltaic:block/style/bakelite',
    'voltaic:block/control_bakelite': 'voltaic:block/style/bakelite',
    'voltaic:block/knife_switch_copper': 'voltaic:block/style/copper',
    # the process tank's wooden staves: a brass-cased tank like Create's own machines
    'voltaic:block/process_tank_staves': 'create:block/brass_casing',
}
CREATIVE = dict(MATERIALS)
CREATIVE.update({
    'voltaic:block/pcb_creative_iron': 'create:block/creative_casing',
    'voltaic:block/pcb_creative_gold': 'create:block/brass_block',
})
RESTYLED = set(MATERIALS.values()) | set(CREATIVE.values())

# model (under models/block) -> port centre x of its back terminal pair, or None for no posts.
MODELS = {
    'drafting_table': None, 'creative_pcb_table': None,
    'cnc_router': None, 'cnc_router_gantry': None, 'cnc_router_spindle': None,
    'laminator': 12, 'laminator_roller_bottom': None, 'laminator_roller_top': None,
    'uv_exposure_unit': 8, 'uv_exposure_unit_on': 8, 'uv_exposure_unit_open': 8,
    'process_tank': 8, 'process_tank/stirrer': None,
    'screen_printer': None, 'screen_printer/screen': None, 'screen_printer/squeegee': None,
    'assembly_bench': 12,
    'test_fixture': 8, 'test_fixture_pass': 8, 'test_fixture_fail': 8,
    'test_fixture/press': None, 'test_fixture/lever': None, 'test_fixture/needle': None,
    # item models that bake the block and its partials together
    '../item/cnc_router': None, '../item/laminator': 12, '../item/process_tank': 8,
    '../item/screen_printer': None, '../item/test_fixture': 8,
}
POST_Y = 3          # every machine's portAnchor is (x, 3, 16)
OLD_POWER = ('power_block', 'power_pos_cap', 'power_neg_cap')


def back_posts(elements, x):
    """Bakelite terminal block on the back face, two shared posts pointing +z (out of the back)."""
    old = {e['name']: e for e in elements if e.get('name') in OLD_POWER}
    z0 = old['power_block']['from'][2] if 'power_block' in old else 14.75
    out = [e for e in elements if e.get('name') not in OLD_POWER and not e.get('name', '').startswith('post_')]
    def box(name, f, t, tex, faces=FACES, uv=None):
        el = {'name': name, 'from': list(f), 'to': list(t), 'faces': {}}
        for fc in faces:
            u = uv[fc] if uv else clamp_uv(auto_uv(fc, f, t))
            el['faces'][fc] = {'uv': [round(v, 4) for v in u], 'texture': '#' + tex}
        out.append(el)
    z0 = min(z0, 14.75)
    zb = 15.25                                          # terminal block face the posts leave from
    box('power_block', (x - 4, POST_Y - 2, z0), (x + 4, POST_Y + 2, zb), 'style_bakelite',
        faces=('north', 'south', 'east', 'west', 'up', 'down'))
    anchors = []
    for pol, px in (('+', x - 2.5), ('-', x + 2.5)):
        cap_u = [8, 0, 10, 2] if pol == '+' else [12, 0, 14, 2]
        box(f'post_{pol}_stem', (px - 1, POST_Y - 1, zb), (px + 1, POST_Y + 1, zb + 0.25), 'terminal',
            faces=('east', 'west', 'up', 'down'), uv={fc: [0, 0, 2, 0.25] for fc in FACES})
        box(f'post_{pol}_cap', (px - 1.25, POST_Y - 1.25, zb + 0.25), (px + 1.25, POST_Y + 1.25, 16), 'terminal',
            uv={fc: cap_u for fc in FACES})
        anchors.append((px, POST_Y, 16))
    return out, anchors


def restyle(name, post_x):
    path = os.path.join(ORIG, name + '.json')
    m = json.load(open(path))
    table = CREATIVE if 'creative' in name else MATERIALS
    tex = m['textures']
    for k, v in list(tex.items()):
        tex[k] = table.get(v, v)
    if post_x is not None:
        tex['terminal'] = 'voltaic:block/style/terminal'
        tex['style_bakelite'] = 'voltaic:block/style/bakelite'
    # world-aligned UVs on every face now using a Create material
    for e in m['elements']:
        for fc, face in e['faces'].items():
            if tex.get(face['texture'][1:]) in RESTYLED:
                face['uv'] = [round(v, 4) for v in clamp_uv(auto_uv(fc, e['from'], e['to']))]
    anchors = None
    if post_x is not None:
        m['elements'], anchors = back_posts(m['elements'], post_x)
    m['credit'] = CREDIT
    with open(path, 'w') as fh:
        json.dump(m, fh, indent=2)
    return anchors


if __name__ == '__main__':
    for name, x in MODELS.items():
        a = restyle(name, x)
        if a:
            print(f'{name}: + {a[0]}  - {a[1]}')
