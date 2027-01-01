"""Pixel painting for the machine kit.

A `Canvas` does not hold colours. Every texel is a material and a tone on that material's ramp, so
shading (a bevel, a recess, the shadow of the part above) is always a step along the ramp: shadows
shift in hue the way hand-made Minecraft textures do, and never turn to grey mud.

A skin is a function `skin(canvas)` that paints one face. Skins are chained with `+`:

    plate(BRASS) + rivets() + label(4, 5, 8, 3)

One texel is always one model pixel, the density of vanilla and of Create.
Light comes from the top left of each face, as in Create's own textures.
"""
import math
import random

import numpy as np

# ------------------------------------------------------------------------------------- materials
# Nine tones each: 0 deepest shadow, 1-2 outline, 3-5 body, 6-7 lit edge, 8 glint.
RAMPS = {
    'andesite': '262b29 3b413e 4f5552 646b67 7b837e 8f9893 a4aea8 bac4bd d3dbd4',
    'iron': '14181b 1f2529 2a3136 363e44 434c52 536066 6b777c 8a969a b0babc',
    'steel': '1c1b1e 2b2a2e 3b3a3e 4b494c 5b585a 6c6866 827d79 9d9791 bfb9b1',
    'brass': '3d2018 623a28 8a563a b07f4b d0a055 e5b963 f4d078 ffe695 fff6c0',
    'copper': '3a1a18 5e2c25 833f30 a5523d c0674d d47c5e e59677 f3b496 fbd6be',
    'spruce': '211508 36230f 493018 5c3f21 6f4f2a 815e34 947040 aa8551 c29d68',
    'darkwood': '110a06 1d130a 291b0f 362414 442e1a 533921 644629 775634 8f6b45',
    'porcelain': '4a453c 6f685b 948b7a b5ab97 cfc6b2 e0d9c8 ede8da f7f4eb ffffff',
    'bakelite': '0c0908 16110f 211917 2d221e 3a2c26 493830 5d483d 7b6252 a08673',
    'red': '2a0b0e 4b1216 701b1d 942624 b5362d cf4c3b e26a50 f0937a fbc4ae',
    'blue': '0d1220 161e34 222d4c 2f3e66 3f5282 54699b 7085b2 95a8cb c2cfe4',
    'green': '0b1a14 13291f 1d3b2c 29503b 37664a 4a7d5b 659873 8ab593 b8d4ba',
    'cream': '5b4f38 7d6f50 a3936d c3b389 d9cba1 e8dcb7 f2e9cb f9f3df fffdf2',
    'wire': '2b100c 4a1d14 6e2f1d 944528 b55f35 cf7b47 e49a62 f3bb87 fcdcb4',
    'rubber': '08080a 101013 18181c 212126 2c2c31 3a3a40 4d4d54 696970 8d8d94',
    'zinc': '3b4446 566163 73807f 8f9c99 a9b5b0 bfcac3 d3dcd4 e6ece4 f8fbf6',
    'violet': '170b20 2a1438 40204f 5a2f6b 773f88 9555a2 b374ba d09bd2 ecc8ea',
    'void': '05050a 0a0a12 10101b 171725 1f1f31 2a2a40 3a3a55 50506f 70708f',
    'stone': '2e2d2c 434241 585654 6d6a67 827f7b 969390 aaa7a3 bfbcb8 d5d3cf',
    'firebrick': '2a1a12 45291b 633b26 7f4d32 9a6240 b37a52 c89469 dbb087 eccdab',
    'paper': '6a604c 8b8066 aca083 c8bd9f dcd3b7 e9e2ca f3eedb faf7ea ffffff',
    'phosphor': '06140f 0a2018 103024 174534 226048 2f8562 46b585 7be3b2 c9ffe4',
    'amber': '3a1c08 66310d 954b13 c46c1c e8932c f9b64a ffd578 ffeca9 fffbe0',
    'lead': '20262b 303940 424d55 55626b 6a7881 7f8d95 97a4aa b1bbbf cfd6d8',
    # what glows: deep and saturated at the edges, nearly white where it is hottest
    'lit red': '6a1010 8f1714 b51e1a d72c22 f0452f ff6a4c ff9672 ffc6a8 fff0e2',
    'lit green': '0c4c20 13692a 1c8a36 2aab44 45ca52 72e36c a0f490 ccffb8 f3ffe4',
    'lit amber': '733008 984710 bd6114 dc7f1c f49e2c ffbc48 ffd674 ffeba8 fffbe2',
    'lit blue': '12267c 1a38a0 244ec4 3268e2 4c88f6 74a8ff a0c8ff cbe3ff f1f9ff',
    'lit white': '69748a 8490a6 9fabc0 bac5d6 d3dcea e8eef8 f6f9ff ffffff ffffff',
    'nickel': '35302b 514a42 6d655b 8a8174 a69d8e c0b8a8 d6cfc0 e8e3d6 f9f6ee',
    'lit violet': '3c1c78 54299c 6f3cc0 8c55dc a874f2 c296ff d8b6ff ebd6ff fbf4ff',
    'yellow': '3a2608 664310 946818 bd8c1e dcae2a edc63e f6da62 fceb94 fffbd2',  # enamel
}
RAMPS = {k: [tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) for h in v.split()] for k, v in RAMPS.items()}
ANDESITE, IRON, STEEL, BRASS, COPPER, SPRUCE, DARKWOOD, PORCELAIN, BAKELITE = (
    'andesite', 'iron', 'steel', 'brass', 'copper', 'spruce', 'darkwood', 'porcelain', 'bakelite')
RED, BLUE, GREEN, CREAM, WIRE, RUBBER, ZINC, VIOLET, VOID, STONE, FIREBRICK, PAPER, PHOSPHOR, AMBER, LEAD = (
    'red', 'blue', 'green', 'cream', 'wire', 'rubber', 'zinc', 'violet', 'void', 'stone', 'firebrick', 'paper',
    'phosphor', 'amber', 'lead')
LIT_RED, LIT_GREEN, LIT_AMBER, LIT_BLUE, LIT_WHITE, LIT_VIOLET = (
    'lit red', 'lit green', 'lit amber', 'lit blue', 'lit white', 'lit violet')
NICKEL, YELLOW = 'nickel', 'yellow'
NAMES = list(RAMPS)
WOODS = {SPRUCE, DARKWOOD}


class Canvas:
    """One face: `m` the material of each texel, `t` its tone, `raw` colours that no shade touches."""

    def __init__(self, w, h, seed=0, face='north'):
        self.w, self.h, self.face = w, h, face
        self.m = np.full((h, w), -1, int)
        self.t = np.zeros((h, w))
        self.raw = np.zeros((h, w, 4), int)
        self.lit = np.zeros((h, w), bool)  # keeps its tone in the shade (a lamp, a glow)
        self.rng = random.Random(seed)

    def set(self, x, y, mat, tone):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.m[y, x] = NAMES.index(mat)
            self.t[y, x] = tone
            self.raw[y, x] = 0
            self.lit[y, x] = False

    def color(self, x, y, rgba):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.raw[y, x] = tuple(rgba) + (255,) * (4 - len(rgba))

    def add(self, x, y, d):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.t[y, x] += d

    def rect(self, x, y, w, h, mat, tone):
        for j in range(y, y + h):
            for i in range(x, x + w):
                self.set(i, j, mat, tone)

    def clear(self, x, y, w=1, h=1):
        self.m[max(y, 0):y + h, max(x, 0):x + w] = -1

    def turn(self, tones, share):
        """Shades a glowing face by the way it looks: the game doesn't, or lamps on some walls would be dull."""
        self.t += tones
        self.raw[..., :3] = self.raw[..., :3] * share

    def image(self, shade=None):
        """RGBA texels; `shade` is how many tones the surroundings take from each."""
        out = np.zeros((self.h, self.w, 4), np.uint8)
        for y in range(self.h):
            for x in range(self.w):
                if self.raw[y, x, 3]:
                    c = self.raw[y, x].astype(float)
                    if shade is not None and not self.lit[y, x]:
                        c[:3] *= 1 - 0.12 * shade[y, x]
                    out[y, x] = np.clip(c, 0, 255)
                elif self.m[y, x] >= 0:
                    part = 0 if shade is None or self.lit[y, x] else 0.5 if NAMES[self.m[y, x]].startswith('lit ') else 1
                    t = self.t[y, x] - (part * shade[y, x] if part else 0)
                    out[y, x] = RAMPS[NAMES[self.m[y, x]]][int(min(8, max(0, math.floor(t + 0.5))))] + (255,)
        return out


class Skin:
    def __init__(self, *layers):
        self.layers = layers

    def __add__(self, other):
        return Skin(*self.layers, *(other.layers if isinstance(other, Skin) else (other,)))

    def __call__(self, c):
        for f in self.layers:
            f(c)


def skin(fn):
    """Decorator: `fn(canvas, ...)` becomes a factory of skins."""
    def make(*a, **k):
        return Skin(lambda c: fn(c, *a, **k))
    make.__name__, make.__doc__ = fn.__name__, fn.__doc__
    make.paint = fn
    return make


# ------------------------------------------------------------------------------------- surfaces
def _streaks(c, x0, y0, w, h, along, amp, tones=(-1, 0, 0, 0, 1)):
    """Grain: runs of three to seven texels along one axis, never lone specks."""
    n, m = (h, w) if along == 'v' else (w, h)
    d = np.zeros((h, w))
    for line in range(m):
        i = -c.rng.randrange(4)
        while i < n:
            run, tone = c.rng.randint(3, 7), c.rng.choice(tones) * amp
            for k in range(max(i, 0), min(i + run, n)):
                if along == 'v':
                    d[k, line] = tone
                else:
                    d[line, k] = tone
            i += run
    return d


def surface(c, mat, x0=0, y0=0, w=None, h=None, base=4.0, grain=None):
    """The body of a material: polished diagonals on brass, copper and iron, grain on wood and stone."""
    w, h = c.w - x0 if w is None else w, c.h - y0 if h is None else h
    if w <= 0 or h <= 0:
        return
    if grain is None:
        grain = 'v' if mat in WOODS else 'flat' if mat in (PORCELAIN, BAKELITE, RED, BLUE, GREEN, CREAM, PAPER, RUBBER) else 'gloss'
    if grain in ('v', 'h'):
        d = _streaks(c, x0, y0, w, h, grain, 0.7)
        if mat in WOODS and min(w, h) >= 5:  # the gaps between boards
            step, i = c.rng.choice((4, 5)), c.rng.choice((3, 4))
            while i < (w if grain == 'v' else h) - 1:
                if grain == 'v':
                    d[:, i] = -1.3
                else:
                    d[i, :] = -1.3
                i += step
    elif grain == 'gloss':
        d, off = np.zeros((h, w)), c.rng.randrange(9)
        jit = [c.rng.randrange(2) for _ in range(h)]
        for y in range(h):
            for x in range(w):
                k = (x + y + off + jit[y]) % 11
                d[y, x] = 0.8 if k in (2, 3, 4) else -0.6 if k in (7, 8) else 0
        if min(w, h) < 4:
            d *= 0.5
    elif grain == 'rough':  # cast metal: soft blotches, two texels across
        d = np.zeros((h, w))
        for y in range(0, h, 2):
            for x in range(-(y // 2 % 2), w, 2):
                d[y:y + 2, max(x, 0):x + 2] = c.rng.choice((-0.6, 0, 0, 0, 0.6))
    else:
        d = np.zeros((h, w))
    for y in range(h):
        for x in range(w):
            c.set(x0 + x, y0 + y, mat, base + d[y, x])


def bevel(c, mat, x=0, y=0, w=None, h=None, hi=6.4, lo=2.0, open=''):
    """A lit top and left edge, a dark bottom and right one. `open`: sides (tblr) that run on into the next part."""
    w, h = c.w - x if w is None else w, c.h - y if h is None else h
    x1, y1 = x + w - 1, y + h - 1
    if w >= 2 and h >= 2:
        for j in range(y, y + h):
            if 'r' not in open:
                c.set(x1, j, mat, lo + 0.6)
            if 'l' not in open:
                c.set(x, j, mat, hi - 0.6)
        for i in range(x, x + w):
            if 'b' not in open:
                c.set(i, y1, mat, lo)
            if 't' not in open:
                c.set(i, y, mat, hi)
        if 't' not in open and 'l' not in open:
            c.set(x, y, mat, hi + 0.8)
        if 'b' not in open and 'r' not in open:
            c.set(x1, y1, mat, lo - 0.8)
        if w > 2 and h > 2:
            if 't' not in open and 'r' not in open:
                c.set(x1, y, mat, (hi + lo) / 2)
            if 'b' not in open and 'l' not in open:
                c.set(x, y1, mat, (hi + lo) / 2)
    elif h == 1 and w > 1:
        for i in range(x, x + w):
            c.set(i, y, mat, 5 if i < x1 else 3)
        c.set(x, y, mat, 6)
    elif w == 1 and h > 1:
        for j in range(y, y + h):
            c.set(x, j, mat, 5 if j < y1 else 3)
        c.set(x, y, mat, 6)


@skin
def block(c, mat, base=4.4, grain=None, open=''):
    """A solid lump of one material with its edges bevelled: the skin of every small part."""
    surface(c, mat, base=base, grain=grain)
    s = min(c.w, c.h)
    k = 0.7 if s <= 2 else 1
    bevel(c, mat, hi=base + 2.0 * k, lo=base - 2.0 * k, open=open)


@skin
def plate(c, mat, base=4.2, grain=None, open=''):
    """A large casting: dark outline, bright rim inside it, polished face."""
    if min(c.w, c.h) < 6:
        block.paint(c, mat, base + 0.3, grain, open)
        return
    surface(c, mat, base=base, grain=grain)
    ox, oy = 0 if 'l' in open else 1, 0 if 't' in open else 1
    ow, oh = c.w - ox - (0 if 'r' in open else 1), c.h - oy - (0 if 'b' in open else 1)
    bevel(c, mat, ox, oy, ow, oh, hi=6.6, lo=3.4, open=open)
    outline(c, mat, open=open)


def outline(c, mat, tl=2.4, br=1.4, open=''):
    for i in range(c.w):
        if 't' not in open:
            c.set(i, 0, mat, tl)
        if 'b' not in open:
            c.set(i, c.h - 1, mat, br)
    for j in range(c.h):
        if 'l' not in open:
            c.set(0, j, mat, tl if j < c.h - 1 else br)
        if 'r' not in open:
            c.set(c.w - 1, j, mat, br)


@skin
def casing(c, mat, panel, grain=None, frame=2, round=False, open=''):
    """Create's way to build a case: a metal frame, `frame` texels wide, round a sunk panel."""
    x0, y0 = 0 if 'l' in open else frame, 0 if 't' in open else frame
    w, h = c.w - x0 - (0 if 'r' in open else frame), c.h - y0 - (0 if 'b' in open else frame)
    surface(c, mat, base=4.4)
    if w > 0 and h > 0:
        surface(c, panel, x0, y0, w, h, grain=grain, base=4.2)
        for i in range(w):  # the frame's shadow on the panel
            if 't' not in open:
                c.add(x0 + i, y0, -1.5)
            if 'b' not in open:
                c.add(x0 + i, y0 + h - 1, -0.8)
        for j in range(h):
            if 'l' not in open:
                c.add(x0, y0 + j, -1.3)
            if 'r' not in open:
                c.add(x0 + w - 1, y0 + j, -0.8)
    f = frame - 1
    if frame == 1:
        bevel(c, mat, hi=6.4, lo=3.0, open=open)
    else:
        bevel(c, mat, 0 if 'l' in open else f, 0 if 't' in open else f,
              c.w - (0 if 'l' in open else f) - (0 if 'r' in open else f),
              c.h - (0 if 't' in open else f) - (0 if 'b' in open else f), hi=6.8, lo=4.6, open=open)
        for k in range(f - 1):  # wide frames: flat metal between outline and rim
            for i in range(c.w):
                c.set(i, 1 + k, mat, 5), c.set(i, c.h - 2 - k, mat, 3.6)
            for j in range(1 + k, c.h - 1 - k):
                c.set(1 + k, j, mat, 4.8), c.set(c.w - 2 - k, j, mat, 3.8)
        outline(c, mat, open=open)
    if round and w > 2 and h > 2:
        for x, y in ((x0, y0), (x0 + w - 1, y0), (x0, y0 + h - 1), (x0 + w - 1, y0 + h - 1)):
            c.set(x, y, mat, 4.2)


@skin
def turned(c, mat, axis='v', base=4.4, bands=(), depth=2.4):
    """Something round: lit a third of the way across, dark at both sides. `axis`: which way it runs.
    `bands`: positions along it with a turned ring (a lit line and its shadow)."""
    across = c.w if axis == 'v' else c.h
    for y in range(c.h):
        for x in range(c.w):
            i, k = (x, y) if axis == 'v' else (y, x)
            u = (i + 0.5) / across
            t = base + depth * (math.cos(math.pi * (u - 0.32) * 1.35) - 0.55)
            c.set(x, y, mat, t)
    for b in bands:
        for i in range(across):
            for d, e in ((0, 1.3), (1, -1.5)):
                c.add(i if axis == 'v' else b + d, b + d if axis == 'v' else i, e)


@skin
def winding(c, axis='h', mat=WIRE, tape=None, every=0, base=4.2, sides=True):
    """Turns of enamelled wire, each two texels; `axis` is the way the wire runs."""
    n, m = (c.h, c.w) if axis == 'h' else (c.w, c.h)
    for i in range(n):
        for k in range(m):
            t = base + (1.0 if i % 2 == 0 else -1.0)
            if sides:
                u = (k + 0.5) / m
                t += 1.2 * (math.cos(math.pi * (u - 0.4) * 1.2) - 0.7)
            mt = mat
            if tape and every and i % every in (every - 1,):
                mt, t = tape, 4.6 if k % 3 else 3.4
            x, y = (k, i) if axis == 'h' else (i, k)
            c.set(x, y, mt, t)


@skin
def fins(c, mat, axis='v', period=2, base=4.2):
    """Cooling fins or laminations edge on: a lit line, then its gap."""
    for y in range(c.h):
        for x in range(c.w):
            i = x if axis == 'v' else y
            c.set(x, y, mat, base + (1.4 if i % period == 0 else -1.6 if i % period == period - 1 else 0))


@skin
def dark(c, mat=IRON, tone=0.6):
    """The inside of something: a hole, a gap."""
    for y in range(c.h):
        for x in range(c.w):
            edge = min(x, y, c.w - 1 - x, c.h - 1 - y)
            c.set(x, y, mat, tone if edge else tone + 1)


@skin
def flat(c, mat, tone):
    c.rect(0, 0, c.w, c.h, mat, tone)


@skin
def glow(c, *colors, soft=True):
    """Light: the first colour in the middle, the last at the rim."""
    n = len(colors)
    for y in range(c.h):
        for x in range(c.w):
            e = min(x, y, c.w - 1 - x, c.h - 1 - y)
            c.color(x, y, _hex(colors[max(0, n - 1 - e)]))
            c.lit[y, x] = True


@skin
def lens(c, mat, base=4.6, core=0.0):
    """A glowing lens or lamp glass: bevelled like any solid part, `core` tones hotter in the middle."""
    block.paint(c, mat, base, 'flat')
    if core:
        for y in range(c.h):
            for x in range(c.w):
                d = math.hypot((x + 0.5) / c.w - 0.46, (y + 0.5) / c.h - 0.46) * 2
                c.add(x, y, core * max(0, 1 - d * d))


@skin
def glass(c, tint='#cfe8ea', body=0.22, rim=0.62, shine=True):
    """Clear glass for a translucent model: a firm rim, a faint body, one slanting reflection."""
    r, g, b = _hex(tint)
    for y in range(c.h):
        for x in range(c.w):
            e = min(x, y, c.w - 1 - x, c.h - 1 - y)
            a = rim if e == 0 else body
            k = 1.0
            if shine and e and (x + y) % max(6, (c.w + c.h) * 2 // 3) in (2, 3):
                a, k = min(1, body + 0.35), 1.12
            c.color(x, y, [min(255, int(v * k * (1 if e else 0.86))) for v in (r, g, b)] + [int(a * 255)])


def _hex(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in range(0, len(h), 2))


# ------------------------------------------------------------------------------------- details
@skin
def rivets(c, inset=1, every=0, mat=None, top=True, bottom=True):
    """A rivet in each corner, and along the edges every `every` texels."""
    xs, ys = [inset, c.w - 1 - inset], [inset, c.h - 1 - inset]
    pts = {(x, y) for x in xs for y in ys}
    if every:
        pts |= {(x, y) for x in range(inset, c.w - inset, every) for y in ys}
        pts |= {(x, y) for y in range(inset, c.h - inset, every) for x in xs}
    for x, y in pts:
        if (y < c.h / 2 and not top) or (y >= c.h / 2 and not bottom):
            continue
        m = mat or NAMES[c.m[y, x]]
        c.set(x, y, m, 7.4)


@skin
def studs(c, *points, mat=ZINC):
    """Bolt heads, one texel with a shadow under it."""
    for x, y in points:
        c.set(x, y, mat, 6)
        c.add(x + 1, y, -1)
        c.add(x, y + 1, -1.4)


@skin
def bolts(c, *points, mat=ZINC):
    """Bolt heads of two by two texels."""
    for x, y in points:
        c.set(x, y, mat, 7), c.set(x + 1, y, mat, 5)
        c.set(x, y + 1, mat, 4.4), c.set(x + 1, y + 1, mat, 2.6)
        for i in (0, 1):
            c.add(x + i, y + 2, -1.4)
            c.add(x + 2, y + i, -0.8)


@skin
def inset(c, x, y, w, h, mat=None, grain=None, base=3.6, rim=None):
    """A recess: dark under its top and left edge, lit along the bottom and right one."""
    m = mat or NAMES[c.m[min(y, c.h - 1), min(x, c.w - 1)]]
    surface(c, m, x, y, w, h, base=base, grain=grain)
    for i in range(w):
        c.add(x + i, y, -1.6)
    for j in range(1, h):
        c.add(x, y + j, -1.2)
    if rim:
        for i in range(-1, w + 1):
            c.set(x + i, y - 1, rim, 3), c.set(x + i, y + h, rim, 7)
        for j in range(h):
            c.set(x - 1, y + j, rim, 3.4), c.set(x + w, y + j, rim, 6)
        c.set(x - 1, y - 1, rim, 2.6)


@skin
def raised(c, x, y, w, h, mat, base=4.6, grain=None, shadow=True):
    """A plate standing proud of the face, with its shadow below and right."""
    if shadow:
        for i in range(1, w + 1):
            c.add(x + i, y + h, -1.6)
        for j in range(1, h):
            c.add(x + w, y + j, -1.2)
    surface(c, mat, x, y, w, h, base=base, grain=grain)
    bevel(c, mat, x, y, w, h, hi=base + 2, lo=base - 1.8)


@skin
def label(c, x, y, w, h, mat=BRASS, ink=None, rows=None):
    """A maker's plate: raised, with engraved lines."""
    raised.paint(c, x, y, w, h, mat, base=5, grain='flat')
    for j in range(y + 1, y + h - 1, 2) if rows is None else rows:
        i = x + 1
        while i < x + w - 1:
            run = c.rng.randint(1, 3)
            for k in range(i, min(i + run, x + w - 1)):
                c.set(k, j, ink or mat, 2.2)
            i += run + 1


@skin
def vent(c, x, y, w, n, pitch=2, mat=None):
    """Louvres: `n` slots, each a dark slit over a lit lip."""
    for k in range(n):
        for i in range(w):
            m = mat or NAMES[c.m[min(c.h - 1, y), min(c.w - 1, x)]]
            c.set(x + i, y + k * pitch, m, 0.6)
            if pitch > 1:
                c.set(x + i, y + k * pitch + 1, m, 6.2 if i else 5)


@skin
def grille(c, x, y, w, h, mat=None, tone=0.5):
    """Round holes in rows."""
    for j in range(h):
        for i in range(w):
            if (i + j) % 2 == 0:
                c.set(x + i, y + j, mat or NAMES[c.m[y + j, x + i]], tone)


@skin
def seam(c, at, axis='h', lo=-1.8, hi=1.0):
    """Where two castings meet: a dark line and the lit edge below it."""
    for i in range(c.w if axis == 'h' else c.h):
        if axis == 'h':
            c.add(i, at, lo), c.add(i, at + 1, hi)
        else:
            c.add(at, i, lo), c.add(at + 1, i, hi)


@skin
def band(c, at, width, mat, axis='h', base=4.6):
    """A strap round the part."""
    n = c.w if axis == 'h' else c.h
    for k in range(width):
        t = base + (1.6 if k == 0 else -1.4 if k == width - 1 else 0)
        for i in range(n):
            x, y = (i, at + k) if axis == 'h' else (at + k, i)
            c.set(x, y, mat, t)
    for i in range(n):
        if axis == 'h':
            c.add(i, at + width, -1.2)
        else:
            c.add(at + width, i, -1.0)


@skin
def hole(c, x, y, w, h, rim=None, mat=IRON, corners=True):
    """An opening into the dark, with a rim of `rim` when given."""
    if rim:
        for j in range(y - 1, y + h + 1):
            for i in range(x - 1, x + w + 1):
                if corners or not (i in (x - 1, x + w) and j in (y - 1, y + h)):
                    c.set(i, j, rim, 3.2 if j < y or i < x else 6.2)
    for j in range(h):
        for i in range(w):
            c.set(x + i, y + j, mat, 0.2 if j or i else 0)


@skin
def draw(c, x, y, rows, key, lit=False):
    """A small drawing: `key` maps a character to (material, tone) or a hex colour."""
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch in key:
                v = key[ch]
                if isinstance(v, str):
                    c.color(x + i, y + j, _hex(v))
                else:
                    c.set(x + i, y + j, *v)
                if lit and 0 <= y + j < c.h and 0 <= x + i < c.w:
                    c.lit[y + j, x + i] = True


@skin
def tint(c, d, x=0, y=0, w=None, h=None):
    """Shifts a region by `d` tones."""
    for j in range(y, y + (c.h - y if h is None else h)):
        for i in range(x, x + (c.w - x if w is None else w)):
            c.add(i, j, d)


@skin
def cut(c, x, y, w, h):
    """Cuts a hole right through."""
    c.clear(x, y, w, h)


FONT = {k: v.split('/') for k, v in {
    'A': '.#./#.#/###/#.#/#.#', 'B': '##./#.#/##./#.#/##.', 'C': '.##/#../#../#../.##', 'D': '##./#.#/#.#/#.#/##.',
    'E': '###/#../##./#../###', 'F': '###/#../##./#../#..', 'G': '.##/#../#.#/#.#/.##', 'H': '#.#/#.#/###/#.#/#.#',
    'I': '#/#/#/#/#', 'K': '#.#/#.#/##./#.#/#.#', 'L': '#../#../#../#../###', 'M': '#...#/##.##/#.#.#/#...#/#...#',
    'N': '#..#/##.#/#.##/#..#/#..#', 'O': '###/#.#/#.#/#.#/###', 'P': '##./#.#/##./#../#..', 'R': '##./#.#/##./#.#/#.#',
    'S': '.##/#../.#./..#/##.', 'T': '###/.#./.#./.#./.#.', 'U': '#.#/#.#/#.#/#.#/###', 'V': '#.#/#.#/#.#/#.#/.#.',
    'W': '#...#/#...#/#.#.#/##.##/#...#', 'X': '#.#/#.#/.#./#.#/#.#', 'Y': '#.#/#.#/.#./.#./.#.', 'Z': '###/..#/.#./#../###',
    'h': '#../#../##./#.#/#.#', 'k': '#../#.#/##./#.#/#.#', 'z': '.../###/.#./#../###', '0': '###/#.#/#.#/#.#/###',
    '1': '.#./##./.#./.#./###', '2': '##./..#/.#./#../###', '3': '###/..#/.##/..#/###', '4': '#.#/#.#/###/..#/..#',
    '5': '###/#../##./..#/##.', '6': '.##/#../###/#.#/###', '7': '###/..#/.#./.#./.#.', '8': '###/#.#/###/#.#/###',
    '9': '###/#.#/###/..#/##.', '~': '.../##./.##/.../...', '-': '.../.../###/.../...', '+': '.../.#./###/.#./...', ' ': './././.', '.': './././#',
}.items()}


def text_width(s):
    return sum(len(FONT[ch][0]) + 1 for ch in s) - 1


@skin
def text(c, x, y, s, mat=BAKELITE, tone=1):
    """Lettering, five texels high."""
    for ch in s:
        g = FONT[ch]
        for j, row in enumerate(g):
            for i, v in enumerate(row):
                if v == '#':
                    c.set(x + i, y + j + 5 - len(g), mat, tone)
        x += len(g[0]) + 1
