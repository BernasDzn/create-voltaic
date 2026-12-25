"""Builds the mod's block models: boxes with a skin on each face, packed into one texture per machine.

    m = Machine('dynamo')                      # one texture, textures/block/machine/dynamo.png
    b = m.model('dynamo')                      # one model, models/block/dynamo.json
    b.box((0, 0, 0), (16, 2, 16), plate(IRON))
    b.box((2, 2, 2), (14, 9, 14), {'*': plate(ANDESITE), 'up': plate(ANDESITE) + rivets()})
    m.save()

What it does by itself:
- paints every face at one texel per model pixel;
- leaves out faces, or whole boxes' worth of them, that other parts of the model cover;
- shades every texel by what stands near it (a tone or two down its ramp), so parts sit on each
  other instead of floating;
- sets cullface on faces that lie on the block's boundary;
- keeps the item `display` of the model it replaces.

Coordinates are model pixels, -16..32, the front to the north. Keep them whole: a half pixel shows as a
squashed texel.
"""
import json
import math
import os
import zlib

import numpy as np
from PIL import Image

from paint import *  # noqa: F401,F403  (families import everything from here)
from paint import Canvas

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '../../..'))
ASSETS = os.environ.get('KIT_ASSETS') or os.path.join(ROOT, 'mod/src/main/resources/assets/voltaic')
FACES = ('north', 'south', 'east', 'west', 'up', 'down')
# each face: origin corner (which of from/to per axis), then the axis and sign its texels run along (right, down)
_FRAME = {
    'north': ((1, 1, 0), (0, -1), (1, -1), (2, -1)), 'south': ((0, 1, 1), (0, 1), (1, -1), (2, 1)),
    'west': ((0, 1, 0), (2, 1), (1, -1), (0, -1)), 'east': ((1, 1, 1), (2, -1), (1, -1), (0, 1)),
    'up': ((0, 1, 0), (0, 1), (2, 1), (1, 1)), 'down': ((0, 0, 1), (0, 1), (2, -1), (1, -1)),
}
# what glows has no shading from the game, so its faces are painted as the light falls: tones up or down, share of a plain colour
TURN = {'up': (0.5, 1.0), 'north': (0, 1.0), 'south': (0, 1.0), 'east': (-1.0, 0.85), 'west': (-1.0, 0.85), 'down': (-1.8, 0.7)}
OPPOSITE = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east', 'up': 'down', 'down': 'up'}
GROUPS = {'sides': ('north', 'south', 'east', 'west'), 'ends': ('up', 'down'), 'ns': ('north', 'south'), 'ew': ('east', 'west')}


def _dirs():
    """Directions over the hemisphere above a face, as (right, down, out)."""
    out = []
    for ring, n in ((0.35, 4), (0.8, 8)):
        for k in range(n):
            a = 2 * math.pi * (k + ring) / n
            out.append((ring * math.cos(a), ring * math.sin(a), math.sqrt(1 - ring * ring)))
    return np.array(out)


DIRS = _dirs()
REACH = (0.7, 1.7, 3.0, 4.6)


def part_of(sk, W, H, ox, oy, seed):
    """The piece of a `W` by `H` face that starts at (ox, oy)."""
    def paint(c):
        big = Canvas(math.ceil(W), math.ceil(H), seed, c.face)
        sk(big)
        x, y = int(ox), int(oy)
        rows, cols = np.minimum(y + np.arange(c.h), big.h - 1), np.minimum(x + np.arange(c.w), big.w - 1)
        for k in ('m', 't', 'raw', 'lit'):
            getattr(c, k)[:] = getattr(big, k)[rows][:, cols]
    return Skin(paint)


class Box:
    def __init__(self, f, t, skins, rot=None, solid=True, shade=True, light=0, cull=True, name=None, ao=True, density=1):
        self.f, self.t = np.array(f, float), np.array(t, float)
        self.skins, self.rot, self.solid, self.light, self.cull = skins, rot, solid, light, cull
        self.shade = shade and not light  # what glows is shaded in its paint instead, the same on every wall: see TURN
        self.name, self.ao, self.density = name, ao, density  # density 2 only for scales too fine to read at 1
        if rot:
            axis, angle, origin = rot
            self.o, a = np.array(origin, float), math.radians(angle)
            i, j = [(1, 2), (2, 0), (0, 1)]['xyz'.index(axis)]
            self.R = np.eye(3)
            self.R[i, i] = self.R[j, j] = math.cos(a)
            self.R[i, j], self.R[j, i] = -math.sin(a), math.sin(a)

    def world(self, p):
        return (p - self.o) @ self.R.T + self.o if self.rot else p

    def inside(self, p, eps=0.0):
        q = (p - self.o) @ self.R + self.o if self.rot else p
        return np.all((q > self.f + eps) & (q < self.t - eps), axis=-1)

    def texels(self, face, w, h, out=0.0):
        """World positions of a face's texel centres, and its right, down and outward directions."""
        org, (ra, rs), (da, ds), (na, ns) = _FRAME[face]
        o = np.where(np.array(org) == 1, self.t, self.f)
        r, d, n = np.zeros(3), np.zeros(3), np.zeros(3)
        r[ra], d[da], n[na] = rs, ds, ns
        sw, sh = (self.t - self.f)[ra] / w, (self.t - self.f)[da] / h
        x, y = np.meshgrid((np.arange(w) + 0.5) * sw, (np.arange(h) + 0.5) * sh)
        p = o + x[..., None] * r + y[..., None] * d + out * n
        if self.rot:
            return self.world(p), r @ self.R.T, d @ self.R.T, n @ self.R.T
        return p, r, d, n


class Model:
    def __init__(self, machine, name, occluders=(), parent='block/block', display=None, layer=None):
        self.layer = layer  # render type: None (solid), 'cutout' or 'translucent'
        self.machine, self.name, self.parent, self.boxes = machine, name, parent, []
        self.occluders, self.display, self.extra = list(occluders), display, []
        self.off = np.zeros(3)

    def box(self, f, t, skins, faces=None, **k):
        """`skins`: one skin, or {face or group: skin or None}; '*' stands for the faces not named."""
        table = {}
        if isinstance(skins, dict):
            for key, v in skins.items():
                for fc in GROUPS.get(key, FACES if key == '*' else (key,)):
                    if key in FACES or fc not in table or key in GROUPS and table[fc][1] == '*':
                        table[fc] = (v, key)
            table = {fc: v for fc, (v, _) in table.items() if v is not None}
            for fc in FACES:  # a face named outright always wins
                if fc in skins:
                    table.pop(fc, None)
                    if skins[fc] is not None:
                        table[fc] = skins[fc]
        else:
            table = {fc: skins for fc in FACES}
        if faces:
            table = {fc: s for fc, s in table.items() if fc in faces}
        lo = np.minimum(f, t) + self.off
        hi = np.maximum(f, t) + self.off
        if k.get('rot'):
            ax, ang, org = k['rot']
            k['rot'] = (ax, ang, tuple(np.array(org, float) + self.off))
        b = Box(lo, hi, table, **k)
        self.boxes.append(b)
        return b

    def ring(self, f, t, hole, skins, inner=None, axis='z', corners=0, chamfer=0, **k):
        """A plate from `f` to `t` with an opening through it: `hole` = (a0, b0, a1, b1) on the two other axes
        (x, y for z; x, z for y; z, y for x). The plate is painted whole, then cut into four, so frames and
        rivets run round the opening. `corners`: texels filled in at the opening's corners, which rounds it."""
        a, b = {'z': (0, 1), 'y': (0, 2), 'x': (2, 1)}[axis]
        n = 'xyz'.index(axis)
        a0, b0, a1, b1 = hole
        parts = [((f[a], f[b]), (t[a], b0)), ((f[a], b1), (t[a], t[b])), ((f[a], b0), (a0, b1)), ((a1, b0), (t[a], b1))]
        if chamfer:  # the plate's own corners cut back
            (l, lo_), (r_, hi_) = parts[0]
            parts[0:2] = [((l + chamfer, f[b]), (r_ - chamfer, f[b] + chamfer)), ((l, f[b] + chamfer), (r_, b0)),
                          ((l + chamfer, t[b] - chamfer), (r_ - chamfer, t[b])), ((l, b1), (r_, t[b] - chamfer))]
        for i in range(corners):
            w = corners - i
            for x0 in (a0, a1 - w):
                for y0 in (b0 + i, b1 - i - 1):
                    parts.append(((x0, y0), (x0 + w, y0 + 1)))
        inner = inner or dark(IRON)
        base = skins if isinstance(skins, dict) else {'*': skins}
        seed = zlib.crc32(f'{self.machine.name}/{len(self.boxes)}'.encode())
        for (x0, y0), (x1, y1) in parts:
            if x1 - x0 <= 0 or y1 - y0 <= 0:
                continue
            lo, hi = [0] * 3, [0] * 3
            lo[a], lo[b], lo[n], hi[a], hi[b], hi[n] = x0, y0, f[n], x1, y1, t[n]
            table = {}
            for fc in FACES:
                org, (ra, rs), (da, ds), (na, ns) = _FRAME[fc]
                face_at = (hi if ns > 0 else lo)[na]
                outer = face_at == (t if ns > 0 else f)[na]
                if not outer:
                    table[fc] = inner
                    continue
                sk = next((base[q] for q in (fc, *[g for g, m in GROUPS.items() if fc in m], '*') if q in base), None)
                if sk is None:
                    continue
                W, H = abs(t[ra] - f[ra]), abs(t[da] - f[da])
                ox = lo[ra] - f[ra] if rs > 0 else t[ra] - hi[ra]
                oy = lo[da] - f[da] if ds > 0 else t[da] - hi[da]
                table[fc] = part_of(sk, W, H, ox, oy, seed + zlib.crc32(fc.encode()))
            self.box(lo, hi, table, **k)

    def ref(self, *boxes_from):
        """Lets the parts of other models shade this one (a housing round its rotor)."""
        self.occluders += [b for m in boxes_from for b in m.boxes]
        return self

    def terminal(self, x, y, z, polarity, direction='up', base=1, size=3, stem=1, collar=PORCELAIN):
        """The mod's terminal: a porcelain (or bakelite) collar, a brass stud and a coloured cap whose
        outer middle is (x, y, z), the point a wire hangs from. `base`: the collar's thickness."""
        return _terminal(self, x, y, z, polarity, direction, base, size, stem, collar)

    # ------------------------------------------------------------------------------- output
    def elements(self):
        solids = [b for b in self.boxes + self.occluders if b.solid]
        xb = [b for b in self.boxes]
        single = all(np.all(b.f >= -0.001) and np.all(b.t <= 16.001) for b in xb)
        out = []
        for idx, b in enumerate(self.boxes):
            el = {'from': _num(b.f), 'to': _num(b.t)}
            if b.name:
                el = {'name': b.name, **el}
            if b.rot:
                el['rotation'] = {'angle': b.rot[1], 'axis': b.rot[0], 'origin': _num(b.rot[2])}
            if not b.shade:
                el['shade'] = False
            if b.light:
                el['neoforge_data'] = {'block_light': b.light, 'sky_light': b.light}
            faces = {}
            for fc in FACES:
                s = b.skins.get(fc)
                if s is None:
                    continue
                _, (ra, _), (da, _), (na, ns) = _FRAME[fc]
                size = b.t - b.f
                if size[ra] < 1e-6 or size[da] < 1e-6:
                    continue
                w, h = (max(1, math.ceil(size[a] * b.density - 0.01)) for a in (ra, da))
                p, r, d, n = b.texels(fc, w, h, out=0.02)
                others = [q for q in solids if q is not b]
                if b.solid and others:
                    # a face is dropped when nothing of it can be seen: sampled at texel corners too
                    fine, *_ = b.texels(fc, w * 3, h * 3, out=0.02)
                    hid = np.zeros(fine.shape[:2], bool)
                    for q in others:
                        hid |= q.inside(fine, eps=-1e-4)
                    if hid.all():
                        continue
                seed = zlib.crc32(f'{self.machine.name}/{self.machine.seed_names.get(self.name, self.name)}/{idx}/{fc}'.encode())
                c = Canvas(w, h, seed, fc)
                s(c)
                if b.light:
                    c.turn(*TURN[fc])
                shade = np.zeros((h, w))
                if b.ao and others:
                    start = p + n * 0.05
                    for dr in DIRS:
                        v = dr[0] * r + dr[1] * d + dr[2] * n
                        free = np.ones((h, w), bool)
                        for k, reach in enumerate(REACH):
                            q = start + v * reach
                            hit = np.zeros((h, w), bool)
                            for o in others:
                                hit |= o.inside(q)
                            hit &= free
                            shade += hit * (1.0, 0.8, 0.5, 0.25)[k] * (0.55 + 0.45 * dr[2])
                            free &= ~hit
                    shade = shade / len(DIRS) * 4.6
                    shade = np.minimum(shade, 2.6)
                img = c.image(shade)
                if img[..., 3].max() == 0:
                    continue
                face = {'uv': self.machine.atlas.add(img), 'texture': '#0'}
                edge = {'north': b.f[2] == 0, 'south': b.t[2] == 16, 'west': b.f[0] == 0, 'east': b.t[0] == 16,
                        'down': b.f[1] == 0, 'up': b.t[1] == 16}[fc]
                if edge and single and b.cull and not b.rot:
                    face['cullface'] = fc
                faces[fc] = face
            if faces:
                el['faces'] = faces
                out.append(el)
        return out

    def path(self):
        return os.path.join(ASSETS, 'models', self.name if '/' in self.name and self.name.split('/')[0] in ('block', 'item')
                            else 'block/' + self.name) + '.json'


def _num(v):
    return [int(x) if float(x).is_integer() else round(float(x), 3) for x in v]


class Atlas:
    """Packs the painted faces; equal ones share their place."""

    def __init__(self):
        self.images, self.keys = [], {}

    def add(self, img):
        key = (img.shape, img.tobytes())
        if key not in self.keys:
            self.keys[key] = len(self.images)
            self.images.append(img)
        return self.keys[key]  # replaced by the UV once everything is packed

    def pack(self):
        order = sorted(range(len(self.images)), key=lambda i: (-self.images[i].shape[0], -self.images[i].shape[1]))
        for W, H in ((16, 16), (32, 16), (32, 32), (64, 32), (64, 64), (128, 64), (128, 128), (256, 128), (256, 256), (512, 256), (512, 512)):
            place = self._try(order, W, H)
            if place:
                return W, H, place
        raise ValueError('texture too large')

    def _try(self, order, W, H):
        """Skyline packing, lowest place first."""
        sky, place = [0] * W, {}
        for i in order:
            h, w = self.images[i].shape[:2]
            if w > W:
                return None
            best = None
            for x in range(W - w + 1):
                y = max(sky[x:x + w])
                if y + h <= H and (best is None or y < best[1]):
                    best = (x, y)
            if best is None:
                return None
            x, y = best
            place[i] = (x, y)
            sky[x:x + w] = [y + h] * w
        return place

    def image(self, W, H, place):
        im = np.zeros((H, W, 4), np.uint8)
        used = np.zeros((H, W), bool)
        for i, (x, y) in place.items():
            h, w = self.images[i].shape[:2]
            im[y:y + h, x:x + w] = self.images[i]
            used[y:y + h, x:x + w] = True
        # run the edges out into the free space, so that smaller mip levels don't pick up black
        for _ in range(4):
            for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
                s, su = np.roll(im, (dy, dx), (0, 1)), np.roll(used, (dy, dx), (0, 1))
                take = ~used & su
                im[take] = s[take]
                used |= take
        return im


class Machine:
    def __init__(self, name, texture=None):
        self.name, self.atlas, self.models = name, Atlas(), []
        self.texture = texture or 'block/machine/' + name
        self.seed_names = {}  # variant -> the model whose random grain it shares

    def model(self, name, like=None, **k):
        m = Model(self, name, **k)
        if like:
            self.seed_names[name] = self.seed_names.get(like, like)
        self.models.append(m)
        return m

    def save(self):
        done = [(m, m.elements()) for m in self.models]
        W, H, place = self.atlas.pack()
        img = Image.fromarray(self.atlas.image(W, H, place), 'RGBA')
        f = os.path.join(ASSETS, 'textures', self.texture + '.png')
        os.makedirs(os.path.dirname(f), exist_ok=True)
        img.save(f)
        for m, els in done:
            for e in els:
                for face in e['faces'].values():
                    i = face['uv']
                    x, y = place[i]
                    h, w = self.atlas.images[i].shape[:2]
                    face['uv'] = [round(v, 4) for v in (x * 16 / W, y * 16 / H, (x + w) * 16 / W, (y + h) * 16 / H)]
            path, display = m.path(), m.display
            if display is None and os.path.exists(path):
                display = json.load(open(path)).get('display')
            ref = 'voltaic:' + self.texture
            out = {'credit': 'Create: Voltaic, generated by art/tools/kit'}
            if m.parent:
                out['parent'] = m.parent
            if m.layer:
                out['render_type'] = 'minecraft:' + m.layer
            out['texture_size'] = [W, H]
            out['textures'] = {'0': ref, 'particle': ref if not m.machine.__dict__.get('particle') else m.machine.particle}
            out['elements'] = els
            if display:
                out['display'] = display
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, 'w') as fh:
                json.dump(out, fh, indent=1)
                fh.write('\n')
        n = sum(len(e) for _, e in done)
        print(f'{self.name:22} {W}x{H}  {len(self.models)} models, {n} elements')


def _terminal(b, x, y, z, polarity, direction, base, size, stem, collar):
    col = {'+': RED, '-': BLUE, '0': BRASS, 'e': GREEN, 'L2': AMBER, 'L3': CREAM}[polarity]
    axis, sign = {'up': (1, 1), 'down': (1, -1), 'east': (0, 1), 'west': (0, -1), 'north': (2, -1), 'south': (2, 1)}[direction]
    c = np.array([x, y, z], float)

    def slab(d0, d1, s, sk, name=None):  # from depth d1 to d0 behind the tip, s wide
        lo, hi = c - s / 2, c + s / 2
        a, e = c[axis] - sign * d0, c[axis] - sign * d1
        lo[axis], hi[axis] = min(a, e), max(a, e)
        b.box(lo, hi, sk, name=name)
    cap = Skin(lambda q: (surface(q, col, base=4.6, grain='flat'), bevel(q, col, hi=6.4, lo=2.6)))
    slab(0, 1, size, cap, 'terminal_' + polarity)
    if stem:
        slab(1, 1 + stem, 2, block(BRASS))
    if base:
        slab(1 + stem, 1 + stem + base, size + 1, block(collar, base=4.8 if collar == PORCELAIN else 4))


def run(*makers):
    """Makes the machines named on the command line, or all of them, side by side."""
    import sys
    from multiprocessing import Pool
    wanted = [f for f in makers if not sys.argv[1:] or f.__name__ in sys.argv[1:]]
    with Pool(min(4, len(wanted) or 1)) as pool:
        for r in [pool.apply_async(f) for f in wanted]:
            r.get()
