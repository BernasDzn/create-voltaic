"""Pixel-art painting and model building for what stands on a circuit board.

Everything on a board is drawn at one density: a texel is a quarter of a model pixel (64 to a block,
as an item lying on the ground has). A part is a handful of boxes; each face of each box is a little
picture painted here with a ramp of five hue-shifted tones, lit from the top left, dark at the foot.

Coordinates of a part are pixels from its own point: +x along the part's direction, +z across it
(towards the reader of the drawing), y up from the board. The model file puts that point at (8, 0, 8).
"""
import json
import os
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '../../..'))
ASSETS = os.path.join(ROOT, 'mod/src/main/resources/assets/voltaic')
T = 4  # texels to a pixel

# ---- palettes: five tones, light to dark, shifted warm in the light and cool in the shade --------------------
# brass, copper, iron, bakelite and the terminals' red and blue are tones of the machines' ramps (art/tools/kit)
BRASS = ['#ffe695', '#f0c56d', '#d0a055', '#996142', '#6a3e2b']
COPPER = ['#f3b496', '#d9866a', '#b5593f', '#883f30', '#5e2c25']
STEEL = ['#eef0ea', '#cdd2cf', '#a3aaaa', '#777f82', '#50565b']
IRON = ['#b0babc', '#7f8b90', '#5c676d', '#434c52', '#30383d']
EPOXY = ['#666a76', '#474a55', '#363842', '#2a2b34', '#1f2028']
BAKELITE = ['#93775f', '#5d483d', '#48372f', '#33271f', '#211917']
RED = ['#f3a08a', '#d8543f', '#b5362d', '#872324', '#5a191c']
BLUE = ['#8fb4e0', '#5d86c4', '#4267a6', '#304c84', '#243662']
NIGHT = ['#8695b8', '#4c5f8e', '#35456e', '#28345a', '#1c2541']   # the minus and ground terminals
YELLOW = ['#fff0a0', '#f2cb54', '#d9a53a', '#aa7630', '#7c5228']
GREEN = ['#a8d88a', '#6fb25e', '#4c8f4e', '#386d44', '#2a5038']
CREAM = ['#fbf3da', '#efe3bf', '#d9caa0', '#b5a27c', '#8a775a']
WHITE = ['#fbfaf2', '#e9e6d9', '#cfcbbd', '#a8a499', '#7f7c76']
TAN = ['#f0d6a4', '#ddb980', '#bf9460', '#966c48', '#6e4c38']
OCHRE = ['#f8d070', '#dfa840', '#bd8230', '#8e5c28', '#643e22']
SLATE = ['#8493a8', '#56657c', '#404d62', '#303a4c', '#232a38']
TAPE = ['#f8e08c', '#e8bc52', '#c89438', '#966a2c', '#6a4824']
SMOKE = ['#9c86c0', '#66528c', '#4a3a6c', '#352950', '#251c3a']
SKY = ['#c2f0f2', '#6fc9d8', '#3f9cb6', '#2c708e', '#22506c']
TEAL = ['#a4e0d4', '#5cb4ac', '#3a8c8c', '#2a686e', '#204c54']
PURPLE = ['#c8a0e8', '#9c6ccc', '#7748ac', '#583488', '#3e2464']
PAPER = ['#f4e4c0', '#dcc69a', '#c0a478', '#987c5a', '#705a44']   # a loudspeaker's cone
CHAR = ['#5a5250', '#3c3636', '#2a2526', '#1e1a1c', '#141214']


def rgba(c, a=255):
    if isinstance(c, tuple):
        return c if len(c) == 4 else c + (a,)
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def mix(a, b, f):
    a, b = rgba(a), rgba(b)
    return tuple(round(p + (q - p) * f) for p, q in zip(a, b))


GLYPHS = {
    '0': '### #.# #.# #.# ###', '1': '.#. ##. .#. .#. ###', '2': '### ..# ### #.. ###', '3': '### ..# .## ..# ###',
    '4': '#.# #.# ### ..# ..#', '5': '### #.. ### ..# ###', '6': '### #.. ### #.# ###', '7': '### ..# ..# .#. .#.',
    '8': '### #.# ### #.# ###', '9': '### #.# ### ..# ###', 'V': '#.# #.# #.# #.# .#.', 'T': '### .#. .#. .#. .#.',
    'N': '#.# ### ### #.# #.#', 'P': '### #.# ### #.. #..', 'J': '..# ..# ..# #.# ###', 'D': '##. #.# #.# #.# ##.',
    'G': '### #.. #.# #.# ###', 'A': '.#. #.# ### #.# #.#', 'F': '### #.. ##. #.. #..', '-': '... ... ### ... ...',
    '+': '... .#. ### .#. ...', '~': '... ..# ### #.. ...', '.': '. . . . #', 'M': '#.# ### ### #.# #.#',
    'R': '##. #.# ##. #.# #.#', 'S': '### #.. ### ..# ###', 'C': '### #.. #.. #.. ###', 'I': '### .#. .#. .#. ###',
}


class Px:
    """A little picture, (0, 0) at the top left."""

    def __init__(self, w, h, fill=None):
        self.w, self.h = w, h
        self.im = Image.new('RGBA', (w, h), rgba(fill) if fill else (0, 0, 0, 0))

    def put(self, x, y, c, a=255):
        if 0 <= x < self.w and 0 <= y < self.h and c is not None:
            self.im.putpixel((x, y), rgba(c, a))
        return self

    def get(self, x, y):
        return self.im.getpixel((x, y))

    def rect(self, x0, y0, x1, y1, c, a=255):
        """Filled, corners included."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, c, a)
        return self

    def row(self, y, c, x0=0, x1=None):
        return self.rect(x0, y % self.h if y < 0 else y, self.w - 1 if x1 is None else x1, y % self.h if y < 0 else y, c)

    def col(self, x, c, y0=0, y1=None):
        x = x % self.w if x < 0 else x
        return self.rect(x, y0, x, self.h - 1 if y1 is None else y1, c)

    def clear(self, x, y):
        self.im.putpixel((x, y), (0, 0, 0, 0))
        return self

    def text(self, s, x, y, c, shadow=None):
        """Three by five letters, a texel apart; returns the picture."""
        for ch in s:
            rows = GLYPHS[ch].split()
            for j, r in enumerate(rows):
                for i, q in enumerate(r):
                    if q == '#':
                        if shadow and y + j + 1 < self.h and (j == len(rows) - 1 or rows[j + 1][i] != '#'):
                            self.put(x + i, y + j + 1, shadow)
                        self.put(x + i, y + j, c)
            x += len(rows[0]) + 1
        return self

    def rows(self, y, lines, key):
        """Pixel map: a string a row, each letter a colour of {@code key}, '.' left alone."""
        for j, line in enumerate(lines):
            for i, ch in enumerate(line):
                if ch in key:
                    self.put(i, y + j, key[ch])
        return self


def text_width(s):
    return sum(len(GLYPHS[c].split()[0]) + 1 for c in s) - 1


# ---- skins: what a face looks like, (width, height, face) -> Px --------------------------------------------------

def speck(x, y, w):
    """A few scattered places, always the same ones: the soft grain of a Minecraft texture."""
    return (x * 7 + y * 13 + (x * y) % 5 + w) % 11


def solid(r, grain=True, edge=True):
    """A plain block of a material: light top and left edge, dark right and bottom one, a little grain."""
    def paint(w, h, face):
        p = Px(w, h, r[2] if face != 'up' else mix(r[1], r[2], 0.45))
        base = p.get(0, 0)
        if grain and w > 3 and h > 3:
            for y in range(1, h - 1):
                for x in range(1, w - 1):
                    s = speck(x, y, w)
                    if s == 0:
                        p.put(x, y, mix(base, r[1], 0.4))
                    elif s == 5:
                        p.put(x, y, mix(base, r[3], 0.4))
        if not edge:
            return p
        if h > 1:
            p.row(-1, r[3])
            p.row(0, r[1] if face != 'up' else r[0])
        if w > 2:
            p.col(0, r[1], 0, h - 2 if h > 1 else 0)
            p.col(-1, r[3], 1 if h > 1 else 0)
        if w > 2 and h > 2:
            p.put(0, 0, r[0]).put(w - 1, h - 1, r[4])
        return p
    return paint


def flat(c):
    return lambda w, h, face: Px(w, h, c)


CYLINDER = {1: [2], 2: [1, 3], 3: [1, 1, 3], 4: [1, 0, 2, 3], 5: [2, 0, 1, 2, 3], 6: [2, 0, 1, 2, 2, 3], 7: [2, 1, 0, 1, 2, 2, 3],
            8: [2, 1, 0, 1, 2, 2, 3, 3], 9: [2, 1, 0, 1, 1, 2, 2, 3, 3], 10: [3, 2, 1, 0, 1, 2, 2, 2, 3, 3],
            12: [3, 2, 1, 1, 0, 1, 2, 2, 2, 3, 3, 4]}


def tones(n):
    return CYLINDER.get(n) or [min(4, max(0, round(abs(i / (n - 1) - 0.3) * 4.4))) for i in range(n)]


def upright(r, top=True):
    """The side of a standing cylinder."""
    def paint(w, h, face):
        p = Px(w, h)
        for x, k in enumerate(tones(w)):
            p.col(x, r[k])
        if top and h > 2:
            for x, k in enumerate(tones(w)):
                p.put(x, 0, r[max(0, k - 1)])
                p.put(x, h - 1, r[min(4, k + 1)])
        return p
    return paint


def lying(r, bands=()):
    """A cylinder lying along the face's width; bands: (column, ramp) painted round it."""
    def paint(w, h, face):
        p = Px(w, h)
        if face == 'up':
            k = {1: [0], 2: [0, 1], 3: [1, 0, 1], 4: [1, 0, 1, 2], 5: [2, 0, 0, 1, 2]}.get(h) or tones(h)
        else:
            k = {1: [2], 2: [1, 3], 3: [1, 2, 3], 4: [1, 2, 2, 3], 5: [1, 2, 2, 3, 3]}.get(h) or [2] * h
        for y in range(h):
            for x in range(w):
                p.put(x, y, r[k[y]])
            for x, b in bands:
                p.put(x if x >= 0 else w + x, y, b[k[y]])
        return p
    return paint


def framed(rim, inner):
    """A face in a one-texel rim of ramp rim round what inner paints."""
    def paint(w, h, face):
        p = solid(rim, grain=False)(w, h, face)
        if w > 2 and h > 2:
            q = inner(w - 2, h - 2, face)
            p.im.paste(q.im, (1, 1), q.im)
        return p
    return paint


# ---- models --------------------------------------------------------------------------------------------------------

class Sheet:
    """A square texture that faces' pictures are packed into; equal pictures share a place."""

    def __init__(self, name, size=128, ground='#3a3a40'):
        self.name, self.size, self.ground = name, size, ground
        self.pictures = {}

    def add(self, p):
        key = (p.w, p.h, p.im.tobytes())
        self.pictures.setdefault(key, p)
        return key

    def pack(self):
        order = sorted(self.pictures, key=lambda k: (-k[1], -k[0], k[2]))
        self.at = {}
        x = y = shelf = 0
        # unused ground is opaque: far off, the game mixes neighbours, and holes would fray the edges
        im = Image.new('RGBA', (self.size, self.size), rgba(self.ground))
        for k in order:
            w, h, _ = k
            if x + w > self.size:
                x, y, shelf = 0, y + shelf, 0
            if y + h > self.size:
                raise SystemExit(f'{self.name}: sheet of {self.size} is full')
            im.paste(self.pictures[k].im, (x, y))
            self.at[k] = (x, y)
            x += w
            shelf = max(shelf, h)
        d = os.path.join(ASSETS, 'textures/block/board')
        os.makedirs(d, exist_ok=True)
        im.save(os.path.join(d, self.name + '.png'))
        return y + shelf


MODELS = {}


class Part:
    """One model: boxes with a painted picture on every face that can be seen."""

    def __init__(self, name, sheet):
        self.name, self.sheet, self.els = name, sheet, []
        assert name not in MODELS, name
        MODELS[name] = self

    def box(self, x0, y0, z0, x1, y1, z1, skin, faces='uewns', rot=None):
        """skin: a painter for all faces, or {'u': ..., 'n': ..., '*': the rest}; faces: which are there (d for the underside)."""
        dims = {'u': (x1 - x0, z1 - z0), 'd': (x1 - x0, z1 - z0), 'n': (x1 - x0, y1 - y0), 's': (x1 - x0, y1 - y0),
                'e': (z1 - z0, y1 - y0), 'w': (z1 - z0, y1 - y0)}
        long = {'u': 'up', 'd': 'down', 'n': 'north', 's': 'south', 'e': 'east', 'w': 'west'}
        out = {}
        for f in faces:
            s = skin.get(f, skin.get('*')) if isinstance(skin, dict) else skin
            if s is None:
                continue
            w, h = (max(1, round(v * T)) for v in dims[f])
            p = s if isinstance(s, Px) else s(w, h, long[f])
            out[long[f]] = self.sheet.add(p)
        self.els.append(((x0, y0, z0), (x1, y1, z1), out, rot))
        return self

    def can(self, cx, cz, d, y0, y1, side, top=None, open_top=False):
        """A standing round thing d pixels across, stepped at the texel: side paints it seen from the front."""
        n = round(d * T)
        widths = ROUND[n]
        front = side(n, max(1, round((y1 - y0) * T)), 'south')
        lid = None if open_top else (top or solid(EPOXY))(n, n, 'up')
        if lid:
            for z in range(n):
                for x in range(n):
                    if not (n - widths[z]) // 2 <= x < (n + widths[z]) // 2:
                        lid.clear(x, z)
        h = front.h
        z = 0
        while z < n:
            e = z
            while e < n and widths[e] == widths[z]:
                e += 1
            w = widths[z]
            i = (n - w) // 2
            faces, skin = 'ew', {'e': cut(front, n - e, 0, n - z, h), 'w': cut(front, z, 0, e, h)}
            if lid:
                faces += 'u'
                skin['u'] = cut(lid, i, z, n - i, e)
            if z == 0 or widths[z - 1] < w:
                faces += 'n'
                skin['n'] = cut(front, i, 0, n - i, h)
            if e == n or widths[e] < w:
                faces += 's'
                skin['s'] = cut(front, i, 0, n - i, h)
            self.box(cx - w / 2 / T, y0, cz - d / 2 + z / T, cx + w / 2 / T, y1, cz - d / 2 + e / T, skin, faces)
            z = e
        return self

    def over(self, cx, cz, wide=1.12, up=0.03):
        """Makes this a shell round a like part whose middle is (cx, cz): wider than it and up a little higher, so
        that no face of the one lies in a plane with one of the other, which would flicker."""
        def moved(p, top):
            return cx + (p[0] - cx) * wide, p[1] + (up if top or p[1] > 0 else 0), cz + (p[2] - cz) * wide
        self.els = [(moved(a, False), moved(b, True), faces, rot) for a, b, faces, rot in self.els]
        return self

    def cutout(self, cx, cy, cz, picture, thick, axis='x', rim=None):
        """A pixel picture stood up and given thickness, as the game does to an item: its width runs along axis."""
        w, h = picture.w / T, picture.h / T
        full = [[picture.get(x, y)[3] > 0 for x in range(picture.w)] for y in range(picture.h)]
        mirrored = Px(picture.w, picture.h)
        mirrored.im = picture.im.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
        a, b = -thick / 2, thick / 2

        def put(u0, y0, u1, y1, skin, faces):
            # u along the picture, thickness across it
            if axis == 'x':
                self.box(cx + u0, y0, cz + a, cx + u1, y1, cz + b, skin, faces)
            else:
                turn = {'s': 'e', 'n': 'w', 'e': 'n', 'w': 's', 'u': 'u'}
                self.box(cx + a, y0, cz - u1, cx + b, y1, cz - u0, {turn[k]: v for k, v in skin.items()},
                         ''.join(turn[f] for f in faces))
        put(-w / 2, cy, w / 2, cy + h, {'s': picture, 'n': mirrored}, 'sn')
        deep = max(1, round(thick * T))
        for y in range(picture.h):  # upper edges, run by run
            x = 0
            while x < picture.w:
                if full[y][x] and (y == 0 or not full[y - 1][x]):
                    e = x
                    while e < picture.w and full[y][e] and (y == 0 or not full[y - 1][e]):
                        e += 1
                    strip = Px(e - x, deep)
                    for i in range(x, e):
                        for q in range(deep):
                            strip.put(i - x, q, mix(picture.get(i, y), '#ffffff', 0.12))
                    top = cy + h - y / T
                    if axis != 'x':
                        t = Px(deep, e - x)
                        t.im = strip.im.transpose(Image.Transpose.ROTATE_90)
                        strip = t
                    put(-w / 2 + x / T, top - 1 / T, -w / 2 + e / T, top, {'u': strip}, 'u')
                    x = e
                else:
                    x += 1
        for x in range(picture.w):  # upright edges
            for side, dx in (('w', -1), ('e', 1)):
                y = 0
                while y < picture.h:
                    if full[y][x] and not (0 <= x + dx < picture.w and full[y][x + dx]):
                        e = y
                        while e < picture.h and full[e][x] and not (0 <= x + dx < picture.w and full[e][x + dx]):
                            e += 1
                        strip = Px(deep, e - y)
                        for j in range(y, e):
                            for q in range(deep):
                                strip.put(q, j - y, picture.get(x, j))
                        top = cy + h - y / T
                        put(-w / 2 + x / T, top - (e - y) / T, -w / 2 + (x + 1) / T, top, {side: strip}, side)
                        y = e
                    else:
                        y += 1
        return self

    def write(self):
        size = self.sheet.size
        els = []
        for a, b, faces, rot in self.els:
            out = {}
            for f, key in faces.items():
                x, y = self.sheet.at[key]
                k = 16 / size
                out[f] = {'uv': [round(v * k, 5) for v in (x, y, x + key[0], y + key[1])], 'texture': '#0'}
            e = {'from': [round(a[0] + 8, 4), round(a[1], 4), round(a[2] + 8, 4)],
                 'to': [round(b[0] + 8, 4), round(b[1], 4), round(b[2] + 8, 4)], 'faces': out}
            if rot:
                e['rotation'] = rot
            els.append(e)
        tex = f'voltaic:block/board/{self.sheet.name}'
        m = {'credit': 'Create: Voltaic, generated by art/tools/board/gen_board_parts.py', 'ambientocclusion': False,
             'textures': {'0': tex, 'particle': tex}, 'elements': els}
        d = os.path.join(ASSETS, 'models/block/board')
        os.makedirs(d, exist_ok=True)
        with open(os.path.join(d, self.name + '.json'), 'w') as fh:
            json.dump(m, fh, separators=(',', ':'))
            fh.write('\n')


def cut(p, x0, y0, x1, y1):
    q = Px(x1 - x0, y1 - y0)
    q.im = p.im.crop((x0, y0, x1, y1))
    return q


ROUND = {
    3: [3, 3, 3], 4: [2, 4, 4, 2], 5: [3, 5, 5, 5, 3], 6: [4, 6, 6, 6, 6, 4], 7: [3, 5, 7, 7, 7, 5, 3],
    8: [4, 6, 8, 8, 8, 8, 6, 4], 9: [5, 7, 9, 9, 9, 9, 9, 7, 5], 10: [4, 8, 8, 10, 10, 10, 10, 8, 8, 4],
    12: [6, 8, 10, 12, 12, 12, 12, 12, 12, 10, 8, 6],
}


def write_all():
    sheets = []
    for m in MODELS.values():
        if m.sheet not in sheets:
            sheets.append(m.sheet)
    for s in sheets:
        used = s.pack()
        print(f'{s.name}: {len(s.pictures)} pictures, {used}/{s.size} rows')
    # drop what earlier runs left behind
    d = os.path.join(ASSETS, 'models/block/board')
    if os.path.isdir(d):
        for f in os.listdir(d):
            if f[:-5] not in MODELS:
                os.remove(os.path.join(d, f))
    for m in MODELS.values():
        m.write()
    faces = {n: sum(len(e[2]) for e in m.els) for n, m in MODELS.items()}
    print(len(MODELS), 'models; most faces:', sorted(faces.items(), key=lambda t: -t[1])[:8])
