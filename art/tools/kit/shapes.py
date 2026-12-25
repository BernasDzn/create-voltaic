"""Shapes that several machines share: round bodies about the shaft line, rings, beds."""
from kit import *

ROUND = {7: ((3, 7), (5, 6), (6, 5), (7, 3)), 6: ((2, 6), (4, 5), (5, 4), (6, 2)), 5: ((2, 5), (4, 4), (5, 2)),
         4: ((3, 4), (4, 3)), 3: ((2, 3), (3, 2))}


def steps(r, step=2):
    """A circle as slabs: (half height, half width), from the widest to the topmost."""
    if r in ROUND:
        return ROUND[r]
    out, y = [], 0
    while y < r:
        h = step if out else max(step, int(r * 0.4))
        y2 = min(y + h, r)
        w = int(math.sqrt(max(0, r * r - ((y + y2) / 2) ** 2)) + 0.5) if out else r
        if out and out[-1][1] == w:
            out[-1] = (y2, w)
        else:
            out.append((y2, w))
        y = y2
    return tuple(out)


def barrel(b, r, z0, z1, along, across, end, cx=8, cy=8, skip_bottom=False, step=2, **k):
    """A round body about the shaft from stacked slabs. `along`: skin of the top and bottom faces (z runs
    down the canvas), `across`: of the sides (z runs across it), `end`: of the whole round end."""
    prev = 0
    for hy, hx in steps(r, step):
        for sgn in (1, -1):
            if sgn < 0 and (prev == 0 or skip_bottom and hy == r):
                continue
            lo, hi = (cy - hy if prev == 0 else cy + prev, cy + hy) if sgn > 0 else (cy - hy, cy - prev)
            ends = {fc: part_of(end, 2 * r, 2 * r, r - hx, cy + r - hi, 11) for fc in ('north', 'south')} if end else {'ns': None}
            b.box((cx - hx, lo, z0), (cx + hx, hi, z1), {'up': along, 'down': along, 'east': across, 'west': across, **ends}, **k)
        prev = hy


def drum(b, r, y0, y1, side, up, down=None, cx=8, cz=8, step=2, shape=None, **k):
    """A round body standing upright. `side` is painted once across the whole width, so light runs round it;
    `up` and `down` are the whole round ends."""
    prev = 0
    for hz, hx in shape or steps(r, step):
        spans = [(cz - hz, cz + hz)] if not prev else [(cz + prev, cz + hz), (cz - hz, cz - prev)]
        for z0, z1 in spans:
            h = y1 - y0
            sk = {'ns': part_of(side, 2 * r, h, r - hx, 0, 5) if side else None}
            if side:
                sk['west'] = part_of(side, 2 * r, h, z0 - cz + r, 0, 6)
                sk['east'] = part_of(side, 2 * r, h, cz + r - z1, 0, 6)
            sk['up'] = part_of(up, 2 * r, 2 * r, r - hx, z0 - cz + r, 7) if up else None
            sk['down'] = part_of(down or up, 2 * r, 2 * r, r - hx, cz + r - z1, 8) if down or up else None
            b.box((cx - hx, y0, z0), (cx + hx, y1, z1), sk, **k)
        prev = hz


@skin
def rings(c, *bands, base=4.4):
    """A round end seen flat: `bands` of (outer radius, material, tone) from the outside in, each lit at its
    top left and dark at its bottom right."""
    cx, cy = (c.w - 1) / 2, (c.h - 1) / 2
    for y in range(c.h):
        for x in range(c.w):
            d = math.hypot(x - cx, y - cy)
            mat, tone = bands[0][1:]
            for r, m, t in bands:
                if d <= r:
                    mat, tone = m, t
            slope = ((x - cx) + (y - cy)) / max(d, 0.7)
            edge = min(abs(d - q[0]) for q in bands)
            c.set(x, y, mat, tone + (-slope * 0.9 if edge < 0.9 else -slope * 0.25))


def octagon(b, r, thick, z0, z1, outer, inner, face, side=None, length=None, sink=1, c=(8, 8), only=None, **k):
    """A heavy ring about the shaft: four straight segments and four at 45 degrees, `sink` pixels shorter."""
    length = length or 2 * round(r * math.tan(math.pi / 8))
    h, (cx, cy) = length / 2, c
    side = side or face
    for ang in (0, 45, -45):
        if only and ang not in only:
            continue
        rot = ('z', ang, (cx, cy, 8)) if ang else None
        a, e = (z0 + sink, z1 - sink) if ang else (z0, z1)
        b.box((cx - h, cy + r - thick, a), (cx + h, cy + r, e), {'up': outer, 'down': inner, 'ns': face, 'ew': side}, rot=rot, **k)
        b.box((cx - h, cy - r, a), (cx + h, cy - r + thick, e), {'down': outer, 'up': inner, 'ns': face, 'ew': side}, rot=rot, **k)
        if ang <= 0:
            pass
        if not ang:
            b.box((cx + r - thick, cy - h, a), (cx + r, cy + h, e), {'east': outer, 'west': inner, 'ns': face, 'ends': side}, **k)
            b.box((cx - r, cy - h, a), (cx - r + thick, cy + h, e), {'west': outer, 'east': inner, 'ns': face, 'ends': side}, **k)


def spokes(n8=True):
    """The eight directions round the shaft: (axis box builder angle, which side)."""
    out = [(0, s) for s in 'tblr']
    return out + [(45, 't'), (45, 'b'), (-45, 't'), (-45, 'b')] if n8 else out


def radial(b, ang, side, r0, r1, half, z0, z1, skins, c=(8, 8), **k):
    """A block that stands on the shaft line at radius r0..r1. `skins`: out, in, face (north and south), flank."""
    cx, cy = c
    rot = ('z', ang, (cx, cy, 8)) if ang else None
    o, i, f, s = skins['out'], skins.get('in'), skins['face'], skins['flank']
    if side == 't':
        b.box((cx - half, cy + r0, z0), (cx + half, cy + r1, z1), {'up': o, 'down': i, 'ns': f, 'ew': s}, rot=rot, **k)
    elif side == 'b':
        b.box((cx - half, cy - r1, z0), (cx + half, cy - r0, z1), {'down': o, 'up': i, 'ns': f, 'ew': s}, rot=rot, **k)
    elif side == 'r':
        b.box((cx + r0, cy - half, z0), (cx + r1, cy + half, z1), {'east': o, 'west': i, 'ns': f, 'ends': s}, rot=rot, **k)
    else:
        b.box((cx - r1, cy - half, z0), (cx - r0, cy + half, z1), {'west': o, 'east': i, 'ns': f, 'ends': s}, rot=rot, **k)


@skin
def ribs(c, mat, axis, base=4.2, ends=True, period=2):
    """A finned casting: ribs two texels apart, with a machined rim at both ends."""
    for y in range(c.h):
        for x in range(c.w):
            i, k, n = (x, y, c.h) if axis == 'v' else (y, x, c.w)
            t = base + (1.5 if i % period == 0 else -1.7 if i % period == period - 1 else -0.2)
            if ends and k in (0, n - 1):
                t = base + (1.8 if k == 0 else -0.6)
            c.set(x, y, mat, t)


@skin
def armature(c, axis):
    """Laminated iron with copper bars in its slots."""
    for y in range(c.h):
        for x in range(c.w):
            i, k, n = (x, y, c.h) if axis == 'v' else (y, x, c.w)
            if k in (0, n - 1):
                c.set(x, y, WIRE, 5 if i % 2 else 3.6)
            elif i % 3 == 1:
                c.set(x, y, WIRE, 5.4 if k % 2 else 4.6)
            else:
                c.set(x, y, IRON, 4.6 if i % 3 == 0 else 2.8)


@skin
def commutator(c, axis):
    for y in range(c.h):
        for x in range(c.w):
            i = x if axis == 'v' else y
            c.set(x, y, COPPER, 5.8 if i % 2 == 0 else 2.6)


def bar_skins(paint):
    """The same skin with its bars along the shaft on every side."""
    return {'up': paint('v'), 'down': paint('v'), 'east': paint('h'), 'west': paint('h')}


def feet(b, x0, z0, x1, z1, y, mat, size=3, h=1):
    for x in (x0, x1 - size):
        for z in (z0, z1 - size):
            b.box((x, y, z), (x + size, y + h, z + size), {'*': block(mat), 'up': block(mat) + studs((size // 2, size // 2))})
