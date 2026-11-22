"""Electrolytic electrodes: a rack that sits on a Create basin's rim and hangs plates into it.

North-facing model, + at the lower model X. Plates reach down into the basin below
(y < 0). UVs are world-aligned like Create's casings. Writes
mod/src/main/resources/assets/voltaic/models/block/electrodes.json and prints the anchors.
"""
import json, os

ROOT = os.path.join(os.path.dirname(__file__), '..', '..', '..')
OUT = os.path.join(ROOT, 'mod/src/main/resources/assets/voltaic/models/block/electrodes.json')

def wrap(a, b):
    """Shift a coordinate span into 0..16 for UVs."""
    k = 0
    while a + k < 0:
        k += 16
    while b + k > 16:
        k -= 16
    return a + k, b + k

def box(name, f, t, tex, faces='nsewud', uv=None):
    x1, y1, z1 = f
    x2, y2, z2 = t
    X1, X2 = wrap(x1, x2)
    Y1, Y2 = wrap(y1, y2)
    Z1, Z2 = wrap(z1, z2)
    auto = {
        'north': [16 - X2, 16 - Y2, 16 - X1, 16 - Y1],
        'south': [X1, 16 - Y2, X2, 16 - Y1],
        'west': [Z1, 16 - Y2, Z2, 16 - Y1],
        'east': [16 - Z2, 16 - Y2, 16 - Z1, 16 - Y1],
        'up': [X1, Z1, X2, Z2],
        'down': [X1, 16 - Z2, X2, 16 - Z1],
    }
    keys = {'n': 'north', 's': 'south', 'e': 'east', 'w': 'west', 'u': 'up', 'd': 'down'}
    out = {}
    for c in faces:
        k = keys[c]
        out[k] = {'uv': uv if uv else auto[k], 'texture': tex}
    return {'name': name, 'from': list(f), 'to': list(t), 'faces': out}

def tall(name, f, t, tex, faces='nsewud'):
    """A box that crosses y = 0, split so each part's UVs stay inside one tile."""
    if f[1] < 0 < t[1]:
        lo = box(name + '_low', f, (t[0], 0, t[2]), tex, faces.replace('u', ''))
        hi = box(name + '_high', (f[0], 0, f[2]), t, tex, faces.replace('d', ''))
        return [lo, hi]
    return [box(name, f, t, tex, faces)]

E = []
# trestles standing on the basin rim
for side, x in (('west', 0), ('east', 14)):
    for z in (2, 12):
        E.append(box('leg_%s_%d' % (side, z), (x, 0, z), (x + 2, 8, z + 2), '#casing'))
    E.append(box('rail_' + side, (x, 8, 2), (x + 2, 9, 14), '#casing'))
# porcelain insulators carrying the bus bars
for x in (0.5, 14.5):
    for z in (3.5, 11.5):
        E.append(box('insulator', (x, 9, z), (x + 1, 10.5, z + 1), '#porcelain', 'nsewu'))
# bus bars: anode (+) at the front, cathode (-) at the back
E.append(box('anode_bar', (0, 10.5, 3), (16, 12, 5), '#brass'))
E.append(box('cathode_bar', (0, 10.5, 11), (16, 12, 13), '#brass'))
# plates, alternating along x: copper anodes at both ends, iron cathodes between
for i, x in enumerate((3, 5.5, 8, 10.5, 13)):
    anode = i % 2 == 0
    tex = '#copper' if anode else '#iron'
    E += tall(('anode' if anode else 'cathode') + str(i), (x - 0.5, -12, 4), (x + 0.5, 9, 12), tex)
    lz = (4, 5) if anode else (11, 12)  # lug up to its own bar
    E.append(box('lug' + str(i), (x - 0.5, 9, lz[0]), (x + 0.5, 10.5, lz[1]), tex, 'nsew'))
# terminal posts on the bars
STEM = [0, 0, 2, 1]
for sign, x, z, cap in (('+', 2, 4, [8, 0, 10, 2]), ('-', 14, 12, [12, 0, 14, 2])):
    E.append(box('post_%s_stem' % sign, (x - 1, 12, z - 1), (x + 1, 13, z + 1), '#terminal', 'nsew', STEM))
    E.append(box('post_%s_cap' % sign, (x - 1.25, 13, z - 1.25), (x + 1.25, 13.75, z + 1.25), '#terminal',
                 'nsewud', cap))
    print('anchor', sign, (x, 13.75, z))

model = {
    'parent': 'block/block',
    'textures': {
        'casing': 'create:block/copper_casing',
        'brass': 'create:block/brass_block',
        'copper': 'voltaic:block/style/copper',
        'iron': 'create:block/industrial_iron_block',
        'porcelain': 'voltaic:block/style/porcelain',
        'terminal': 'voltaic:block/style/terminal',
        'particle': 'create:block/copper_casing',
    },
    'display': {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, 2.5, 0], 'scale': [0.5, 0.5, 0.5]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 4, 0], 'scale': [0.25, 0.25, 0.25]},
        'fixed': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 3, 2.5], 'scale': [0.375, 0.375, 0.375]},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 3, 0], 'scale': [0.4, 0.4, 0.4]},
    },
    'elements': E,
}
with open(OUT, 'w') as fh:
    json.dump(model, fh, indent=2)
print('wrote', OUT, len(E), 'elements')
