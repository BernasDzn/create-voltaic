#!/usr/bin/env python3
"""Create-style restyle: preview batch (dc_motor, ammeter, capacitor_bank).

Style rules live in art/CREATE_STYLE.md. In short:
- Casings, brass and copper metal are Create's / vanilla's own textures, *referenced* by resource
  location (create:block/andesite_casing, create:block/brass_block, minecraft:block/copper_block...),
  never copied into Voltaic. Resource packs that retexture Create retexture Voltaic too.
- Only electrical detail (windings, porcelain, bakelite, dials, cans, terminal caps) is Voltaic's own,
  painted in a palette sampled from Create's casings.
- UVs are world-aligned (Blockbench "auto UV"), the way Create maps its casings, so a 2 px slab
  shows the casing's frame band and holes cut through plates keep the pattern continuous.

Run from the repo root:  python3 art/tools/create_style/gen_create_style.py [out_models_dir]
Without an argument, models go to mod/.../models/block (overwriting the current ones).
"""
import json, os, sys
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '../../..'))
ASSETS = os.path.join(ROOT, 'mod/src/main/resources/assets/voltaic')
TEX = os.path.join(ASSETS, 'textures/block/style')
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ASSETS, 'models/block')

# ---------------------------------------------------------------- palette (sampled from Create)
ANDESITE = ['#9aa49d', '#828784', '#60635f', '#505351', '#3e403f']
BRASS = ['#ffeb8c', '#f7cb6c', '#cea05a', '#9e6947', '#724731']
COPPER = ['#e3826c', '#d67b5b', '#b26247', '#9a5038', '#6e3426']
WOOD_DARK = ['#53381a', '#492f17', '#3a2411', '#301e0e']
PORCELAIN = ['#f4efe2', '#e2dccb', '#c9c1ad', '#a69d88']
BAKELITE = ['#4a3426', '#3a281d', '#2c1f17', '#21170f']
RED = ['#e0574a', '#b83a33', '#7e2522']
BLUE = ['#5a6f9e', '#3c4c74', '#273250']   # − is dark blue-black, matches the spool highlight
CREAM = ['#f3e9c6', '#e4d6aa', '#c9b98a']
AMBER = ['#ffd27a', '#e8a33c', '#9a5b1d', '#5a3612']


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def canvas():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))


def save(img, name):
    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, name + '.png'))


def put(img, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        img.putpixel((x, y), rgb(c))


def tex_coil():
    """Copper field winding: horizontal turns, a cloth tape band every 5 rows, soft top light."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            if y % 5 == 4:
                c = BAKELITE[1] if x % 4 else BAKELITE[2]          # cotton tape between layers
            else:
                band = y % 5
                c = [COPPER[0], COPPER[1], COPPER[2], COPPER[3]][band]
                if (x + y * 3) % 7 == 0:
                    c = COPPER[min(band + 1, 3)]                   # turn seams
            put(im, x, y, c)
    return im


def tex_shade(pal, seam=True):
    """Generic Create-like material: flat fill, 1 px light top-left edge, dark bottom-right edge."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = pal[1]
            if x == 0 or y == 0:
                c = pal[0]
            if x == 15 or y == 15:
                c = pal[2]
            if seam and (x * 5 + y * 3) % 11 == 0 and 0 < x < 15 and 0 < y < 15:
                c = pal[2]
            put(im, x, y, c)
    return im


def tex_can():
    """Oil-filled capacitor can: andesite-grey steel, vertical seam, cream rating label band."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = ANDESITE[1]
            if x % 5 == 0:
                c = ANDESITE[0]
            if x % 5 == 4:
                c = ANDESITE[2]
            if y in (0, 15):
                c = ANDESITE[3]
            if y in (7, 8):
                c = CREAM[0] if y == 7 else CREAM[1]              # rating band
            if y in (3, 12):
                c = ANDESITE[3]                                   # rolled seams
            put(im, x, y, c)
    return im


def tex_terminal():
    """Terminal atlas: x 0-7 brass post, x 8-11 red (+) cap, x 12-15 blue-black (−) cap."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            if x < 8:
                c = BRASS[1] if x % 4 in (0, 1) else BRASS[2]
                if y % 4 == 3:
                    c = BRASS[3]                                  # screw thread
            elif x < 12:
                c = RED[0] if y < 4 else RED[1]
                if x == 11:
                    c = RED[2]
            else:
                c = BLUE[0] if y < 4 else BLUE[1]
                if x == 15:
                    c = BLUE[2]
            put(im, x, y, c)
    return im


def tex_dial(letter='A'):
    """Cream dial in a 10x10 window (3..12): 120° tick arc, red overload ticks, big letter."""
    import math
    im = canvas()
    for y in range(16):
        for x in range(16):
            put(im, x, y, BAKELITE[2])
    for y in range(3, 13):
        for x in range(3, 13):
            c = CREAM[0]
            if x in (3, 12) or y in (3, 12):
                c = CREAM[2]
            put(im, x, y, c)
    cx, cy = 7.5, 8.5  # pivot (8, 8) in model px; the dial texture is world-aligned
    for i, deg in enumerate(range(-60, 61, 20)):
        a = math.radians(deg)
        x, y = cx + 3.6 * math.sin(a), cy - 3.6 * math.cos(a)
        put(im, round(x), round(y), RED[1] if deg >= 40 else BAKELITE[2])
    glyph = {'A': ['.#.', '#.#', '###', '#.#'], 'V': ['#.#', '#.#', '#.#', '.#.']}[letter]
    for j, row in enumerate(glyph):
        for i, ch in enumerate(row):
            if ch == '#':
                put(im, 6 + i, 9 + j, BAKELITE[3])
    return im


def tex_lamp(on=False):
    im = canvas()
    pal = AMBER if on else ['#8a6a3a', '#6a4e28', '#4a341a', '#2e1f10']
    for y in range(16):
        for x in range(16):
            c = pal[1]
            if x in (0, 15) or y in (0, 15):
                c = pal[3]
            elif x == 1 or y == 1:
                c = pal[0]
            put(im, x, y, c)
    return im


# ---------------------------------------------------------------- model helpers
FACES = ('north', 'south', 'east', 'west', 'up', 'down')


def auto_uv(face, f, t):
    x1, y1, z1 = f
    x2, y2, z2 = t
    return {
        'north': [16 - x2, 16 - y2, 16 - x1, 16 - y1],
        'south': [x1, 16 - y2, x2, 16 - y1],
        'east': [16 - z2, 16 - y2, 16 - z1, 16 - y1],
        'west': [z1, 16 - y2, z2, 16 - y1],
        'up': [x1, z1, x2, z2],
        'down': [x1, 16 - z2, x2, 16 - z1],
    }[face]


def clamp_uv(uv):
    """Wrap world-aligned UVs into 0..16 (for elements poking above y 16 or past the block)."""
    out = list(uv)
    for a, b in ((0, 2), (1, 3)):
        while min(out[a], out[b]) < 0:
            out[a] += 16
            out[b] += 16
        while max(out[a], out[b]) > 16 and min(out[a], out[b]) >= 16:
            out[a] -= 16
            out[b] -= 16
        if max(out[a], out[b]) > 16:  # straddles the tile edge: slide it inside
            d = max(out[a], out[b]) - 16
            out[a] -= d
            out[b] -= d
    return out


class Model:
    def __init__(self, name, textures, particle):
        self.name = name
        self.textures = dict(textures)
        self.textures['particle'] = particle
        self.elements = []

    def box(self, name, f, t, tex, faces=FACES, uv=None, cull=(), rot=None, shade=True):
        """tex: texture key, or {face: key}. uv: None (auto), 'full', or {face: [u1,v1,u2,v2]}."""
        el = {'name': name, 'from': list(f), 'to': list(t), 'faces': {}}
        for fc in faces:
            key = tex[fc] if isinstance(tex, dict) else tex
            if key is None:
                continue
            if isinstance(uv, dict) and fc in uv:
                u = uv[fc]
            elif uv == 'full':
                u = [0, 0, 16, 16]
            else:
                u = clamp_uv(auto_uv(fc, f, t))
            face = {'uv': [round(v, 4) for v in u], 'texture': '#' + key}
            if fc in cull:
                face['cullface'] = fc
            el['faces'][fc] = face
        if rot:
            el['rotation'] = rot
        if not shade:
            el['shade'] = False
        self.elements.append(el)
        return el

    def post(self, x, z, y0, polarity, height=1.5):
        """Shared terminal post: 2x2 brass stem + 0.5 px coloured cap. (x, z) is the centre.
        Returns the anchor point at the cap top, for ElectricalBlock.terminalAnchor."""
        cap_u = [8, 0, 10, 2] if polarity == '+' else [12, 0, 14, 2]
        self.box(f'post_{polarity}_stem', (x - 1, y0, z - 1), (x + 1, y0 + height, z + 1), 'terminal',
                 faces=('north', 'south', 'east', 'west'),
                 uv={fc: [0, 0, 2, height] for fc in ('north', 'south', 'east', 'west')})
        top = y0 + height + 0.75
        self.box(f'post_{polarity}_cap', (x - 1.25, y0 + height, z - 1.25), (x + 1.25, top, z + 1.25), 'terminal',
                 uv={fc: cap_u for fc in FACES})
        return (x, top, z)

    def post_down(self, x, z, y0, polarity, height=1.0):
        """Hanging variant for meters: stem goes down from y0, cap underneath."""
        cap_u = [8, 0, 10, 2] if polarity == '+' else [12, 0, 14, 2]
        self.box(f'post_{polarity}_stem', (x - 1, y0 - height, z - 1), (x + 1, y0, z + 1), 'terminal',
                 faces=('north', 'south', 'east', 'west'),
                 uv={fc: [0, 0, 2, height] for fc in ('north', 'south', 'east', 'west')})
        bot = y0 - height - 0.75
        self.box(f'post_{polarity}_cap', (x - 1.25, bot, z - 1.25), (x + 1.25, y0 - height, z + 1.25), 'terminal',
                 uv={fc: cap_u for fc in FACES})
        return (x, bot, z)

    def post_side(self, x0, y, z, polarity, direction):
        """Sideways post for wall-mounted gear: leaves the case at x0 heading +x (direction 1) or
        -x (direction -1); 0.5 px stem + 0.5 px cap, so it ends on the block edge."""
        cap_u = [8, 0, 10, 2] if polarity == '+' else [12, 0, 14, 2]
        d = direction
        s0, s1 = sorted((x0, x0 + 0.5 * d))
        c0, c1 = sorted((x0 + 0.5 * d, x0 + 1.0 * d))
        self.box(f'post_{polarity}_stem', (s0, y - 1, z - 1), (s1, y + 1, z + 1), 'terminal',
                 faces=('north', 'south', 'up', 'down'), uv={fc: [0, 0, 2, 0.5] for fc in FACES})
        self.box(f'post_{polarity}_cap', (c0, y - 1.25, z - 1.25), (c1, y + 1.25, z + 1.25), 'terminal',
                 uv={fc: cap_u for fc in FACES})
        return (x0 + 1.0 * d, y, z)

    def write(self, display_from=None):
        m = {'credit': 'Create: Voltaic, generated by art/tools/create_style/gen_create_style.py',
             'parent': 'block/block', 'textures': self.textures, 'elements': self.elements}
        if display_from and os.path.exists(display_from):
            d = json.load(open(display_from)).get('display')
            if d:
                m['display'] = d
        os.makedirs(os.path.dirname(os.path.join(OUT, self.name + '.json')), exist_ok=True)
        with open(os.path.join(OUT, self.name + '.json'), 'w') as fh:
            json.dump(m, fh, indent=2)


ORIG = os.path.join(ASSETS, 'models/block')
ANCHORS = {}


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
    save(tex_coil(), 'coil')
    save(tex_shade(PORCELAIN, seam=False), 'porcelain')
    save(tex_shade(BAKELITE), 'bakelite')
    save(tex_can(), 'can')
    save(tex_shade(COPPER), 'copper')
    save(tex_terminal(), 'terminal')
    save(tex_dial('A'), 'dial_a')
    save(tex_dial('V'), 'dial_v')
    save(tex_lamp(False), 'lamp')
    save(tex_lamp(True), 'lamp_on')
    dc_motor()
    ammeter()
    ammeter('V', 'voltmeter')
    for n in range(5):
        capacitor_bank(n)
    for k, (p, n) in ANCHORS.items():
        print(f'{k}: + {p}  − {n}')
