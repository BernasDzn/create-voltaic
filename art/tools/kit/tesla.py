#!/usr/bin/env python3
"""The Tesla coil: its foot with the spark gap's wheel and the primary, the winding, the toroid, the coil that
catches what it sends, and the gas tube that lights in its field.

TeslaCoilBlock has the terminals' places, TeslaCoilRenderer those of the wheel and of the clamp on the primary."""
from shapes import *

RINGS = range(10, 23, 2)  # the primary: radii of its turns, 0.62 m to 1.39 m (CoilShape)


def eight(b, r, y0, y1, thick, skins, c=(8, 8), sink=0.0, **k):
    """A flat ring lying level: four straight bars and four at 45 degrees. `skins`: outer, up, side."""
    h = r * math.tan(math.pi / 8)
    h = round(h * 2) / 2
    for ang in (0, 45):
        rot = ('y', ang, (c[0], 8, c[1])) if ang else None
        d = 0.02 if ang else 0
        for s in (1, -1):
            a, e = sorted((c[1] + s * r, c[1] + s * (r - thick)))
            b.box((c[0] - h, y0 + d, a), (c[0] + h, y1 - d, e), skins, rot=rot, **k)
            a, e = sorted((c[0] + s * r, c[0] + s * (r - thick)))
            b.box((a, y0 + d, c[1] - h), (e, y1 - d, c[1] + h), skins, rot=rot, **k)


@skin
def deck(c):
    """The board that carries the primary: varnished planks with a brass edge."""
    surface(c, DARKWOOD, base=4.6, grain='h')
    for y in range(0, c.h, 8):
        for x in range(c.w):
            c.add(x, y, -1.6)
    for x in range(c.w):
        for y in (0, c.h - 1):
            c.set(x, y, BRASS, 6 if y == 0 else 3)
    for y in range(c.h):
        for x in (0, c.w - 1):
            c.set(x, y, BRASS, 6 if x == 0 else 3)


@skin
def turns(c, mat=WIRE):
    """Close turns of fine wire on a round body, lit a third of the way across."""
    for y in range(c.h):
        for x in range(c.w):
            u = (x + 0.5) / c.w
            t = 4.5 + 2.2 * (math.cos(math.pi * (u - 0.34) * 1.35) - 0.55) + (0.55 if y % 2 == 0 else -0.55)
            c.set(x, y, mat, t)


def foot():
    m = Machine('tesla_coil')
    m.particle = 'create:block/industrial_iron_block'
    body(m.model('tesla_coil'))
    wheel(m.model('tesla_coil/wheel', parent=None))
    t = m.model('tesla_coil/tap', parent=None)  # at the shaft line; the renderer moves it out to its turn
    t.box((6.5, 13.5, 7), (9.5, 16, 9), {'*': block(BRASS, base=5), 'up': block(BRASS, base=5.6) + studs((1, 0))})
    t.box((7, 16, 7.5), (9, 17, 8.5), block(RED, base=4.8))
    whole = m.model('tesla_coil/item', like='tesla_coil')
    body(whole), wheel(whole)
    m.save()


def body(b):
    # bed, open behind the middle where the shaft comes in
    for f, t in (((-16, 0, -16), (32, 2, 17)), ((-16, 0, 17), (2, 2, 32)), ((14, 0, 17), (32, 2, 32))):
        b.box(f, t, {'*': plate(STEEL), 'up': block(STEEL, base=3.8)})
    # what is in it: transformer and choke on one side, the tank's capacitors on the other
    for x0, x1 in ((-15, 1), (15, 31)):
        front = casing(BRASS, IRON) + rivets(1)
        front += (inset(3, 2, 10, 6, mat=BAKELITE, base=1.4) if x0 > 0 else inset(2, 2, 12, 6, mat=PORCELAIN, base=4.8))
        flank = casing(BRASS, IRON) + vent(5, 3, 14, 2) + vent(27, 3, 14, 2) + rivets(1, every=9)
        b.box((x0, 2, -13), (x1, 12, 31), {'*': block(BRASS), 'north': front, 'ew': flank,
                                          'south': casing(BRASS, IRON) + label(4, 3, 8, 4) + rivets(1)})
    b.box((1, 2, -6), (15, 12, 16), {'*': block(IRON, base=3.2), 'south': casing(IRON, STEEL) + ring_hole()})
    # the window on the wheel
    b.ring((1, 2, -13), (15, 12, -12), (3, 2.5, 13, 11.5), {'*': block(BRASS), 'north': block(BRASS, base=5)}, corners=2)
    b.box((1, 2, -12), (3, 12, -6), block(IRON, base=2.4)), b.box((13, 2, -12), (15, 12, -6), block(IRON, base=2.4))
    b.box((3, 2, -7), (13, 12, -6), dark(IRON, 1))
    # the fixed electrodes, left and right of it
    for x0, x1, s in ((1, 3, 1), (13, 15, -1)):
        b.box((x0, 6, -14), (x1, 8, -12), {'*': turned(COPPER, 'h'), 'ew': block(COPPER, base=5)})
        lo, hi = sorted((8 + s * -5, 8 + s * -4.5))
        b.box((lo, 6.5, -13.5), (hi, 7.5, -12.5), block(ZINC, base=6))
    b.terminal(-5, 8, -16, '+', 'north'), b.terminal(-11, 8, -16, '-', 'north')
    b.terminal(24, 8, -16, 'e', 'north')
    # deck
    for f, t in (((-16, 12, -16), (32, 13, 32)),):
        b.box(f, t, {'*': block(BRASS), 'up': deck(), 'down': plate(IRON)})
    # posts beside the shaft hold the deck up behind
    for x0 in (2, 12):
        b.box((x0, 2, 29), (x0 + 2, 12, 31), {'*': block(BRASS)})
    # combs that the primary lies in, and the primary itself
    for ang in (0, 45):
        rot = ('y', ang, (8, 8, 8)) if ang else None
        for s in (1, -1):
            a, e = sorted((8 + s * 7, 8 + s * 23))
            n = 0.02 if ang else 0
            if not (ang == 0 and s == -1):
                b.box((7, 13, a), (9, 14 - n, e), {'*': block(PORCELAIN, base=4.8)}, rot=rot)
            b.box((a, 13, 7), (e, 14 - n, 9), {'*': block(PORCELAIN, base=4.8)}, rot=rot)
    for r in RINGS:
        eight(b, r, 14, 15, 1, {'*': block(COPPER, base=4.8), 'up': block(COPPER, base=6), 'down': None})
    # the strike rail round it, on posts
    eight(b, 24, 15, 16, 1, {'*': block(BRASS, base=5), 'up': block(BRASS, base=6.4)})
    for x, z in ((8, -15.5), (8, 31.5), (-15.5, 8), (31.5, 8)):
        b.box((x - .5, 13, z - .5), (x + .5, 15, z + .5), block(ZINC, base=5))
    # where the winding stands
    drum(b, 7, 13, 14, turned(BAKELITE, 'v'), rings((7, BAKELITE, 4.4), (5, BAKELITE, 3.6)))
    drum(b, 5, 14, 16, turned(PORCELAIN, 'v', base=4.8), rings((5, PORCELAIN, 5)))


def wheel(w):
    x, y = 8, 7
    barrel(w, 3, -12, -10.5, turned(BAKELITE, 'v', base=4.6), turned(BAKELITE, 'h', base=4.6), rings((3, BAKELITE, 4.8), (1.6, BRASS, 5.4)), cx=x, cy=y)
    w.box((x - 1, y - 1, -10.5), (x + 1, y + 1, -7), block(STEEL, base=5))
    for ang, side in spokes():
        radial(w, ang, side, 2.5, 4, 0.5, -13, -10.5, {'out': block(ZINC, base=6), 'face': block(ZINC, base=6), 'flank': block(ZINC, base=5)}, c=(x, y))


@skin
def ring_hole(c):
    """Round the shaft."""
    cx, cy = c.w / 2, 4  # the shaft is at y 8 of a wall from 2 to 12
    for y in range(c.h):
        for x in range(c.w):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d < 2.9:
                c.set(x, y, IRON, 0.4)
            elif d < 4:
                c.set(x, y, BRASS, 6 if x + y < cx + cy else 3.4)


def secondary_winding():
    m = Machine('secondary_winding')
    b = m.model('secondary_winding')
    drum(b, 5, 0, 16, turns(), rings((5, BAKELITE, 4), (3.6, BAKELITE, 0.8)))
    m.save()


@skin
def spun(c, k):
    """A layer of the toroid: sheet metal, brighter the higher it looks."""
    for y in range(c.h):
        for x in range(c.w):
            u = (x + 0.5) / c.w
            c.set(x, y, ZINC, k + 1.3 * (math.cos(math.pi * (u - 0.32) * 1.3) - 0.5) + (0.25 if (x // 2) % 5 == 0 else 0))


def toroid():
    m = Machine('toroid')
    for name in ('toroid', 'toroid/point'):
        b = m.model(name, like='toroid')
        prof = ((13, 4, 5, 1.6), (15, 5, 6, 2.4), (16, 6, 8, 3.4), (16, 8, 10, 4.2), (15, 10, 11, 5), (13, 11, 12, 5.6))
        for r, y0, y1, t in prof:
            drum(b, r, y0, y1, spun(t), rings((r, ZINC, min(6.2, t + 0.6)), (r - 2.5, ZINC, min(6, t)), (9, ZINC, 3.4), (8, BRASS, 4.6), (6, ZINC, 4.4)), step=3)
        # the dish in its middle is painted on; the neck it stands on
        drum(b, 5, 0, 1, turned(BAKELITE, 'v'), rings((5, BAKELITE, 4)))
        drum(b, 3, 1, 4, turned(BRASS, 'v'), rings((3, BRASS, 5)))
        b.box((6.5, 12, 6.5), (9.5, 13, 9.5), {'*': block(BRASS), 'up': block(BRASS, base=5.6)})
        if name == 'toroid':
            b.box((7.5, 13, 7.5), (8.5, 13.5, 8.5), block(ZINC, base=6))
        else:
            b.box((7.5, 13, 7.5), (8.5, 20, 8.5), {'*': turned(BRASS, 'v')})
            b.box((7, 19.5, 7), (9, 21.5, 9), {'*': block(ZINC, base=6)})
    m.save()


def receiving_coil():
    m = Machine('receiving_coil')
    m.particle = 'create:block/brass_casing'
    b = m.model('receiving_coil')
    b.box((0, 0, 0), (16, 2, 16), {'*': plate(STEEL), 'up': block(STEEL, base=3.8)})
    b.box((1, 2, 3), (15, 9, 13), {'*': block(BRASS), 'north': casing(BRASS, IRON, frame=1) + rivets(1), 'ew': casing(BRASS, IRON, frame=1) + vent(3, 2, 4, 2),
                                  'south': casing(BRASS, IRON, frame=1)})
    b.box((0, 9, 2), (16, 10, 14), {'*': block(BRASS), 'up': block(DARKWOOD, base=4.6, grain='h')})
    # the knob of the tap, between the terminals
    b.box((6.5, 4, 2), (9.5, 7, 3), {'*': block(BAKELITE, base=4), 'north': block(BAKELITE, base=4.6) + draw(1, 0, ['#'], {'#': (CREAM, 6)})})
    b.terminal(12, 6, 0, '+', 'north'), b.terminal(4, 6, 0, '-', 'north')
    b.terminal(8, 6, 16, 'e', 'south')
    # the pick-up winding: a few turns of thick copper about the foot of the tall one
    drum(b, 6, 10, 15, None, rings((6, PORCELAIN, 5)), step=2)
    for y in (10, 12, 14):
        eight(b, 7, y, y + 1, 1, {'*': block(COPPER, base=5), 'up': block(COPPER, base=6)})
    drum(b, 6, 10, 15, turned(PORCELAIN, 'v', base=4.6), None)
    drum(b, 5, 15, 16, turned(BAKELITE, 'v'), rings((5, BAKELITE, 4)))
    m.save()


def discharge_tube():
    m = Machine('discharge_tube')
    tube = ((2, 3), (3, 2))
    core = ((1, 2), (2, 1))
    names = []
    for name in ('discharge_tube', 'discharge_tube/glow', 'discharge_tube/glow_2', 'discharge_tube/glow_4', 'discharge_tube/glow_7'):
        lit = name != 'discharge_tube'
        b = m.model(name, like='discharge_tube', layer='translucent')
        for y0, y1 in ((0, 2), (14, 16)):
            drum(b, 3, y0, y1, turned(BRASS, 'v'), rings((3, BRASS, 5), (1.4, PORCELAIN, 5)), shape=tube)
        for y0, y1 in ((2, 4), (12, 14)):  # the electrodes
            b.box((7.5, y0, 7.5), (8.5, y1, 8.5), block(ZINC, base=5))
        if lit:
            drum(b, 2, 3, 13, glow('#ffffff', '#f2f2f2'), glow('#ffffff'), shape=core, light=15, name='gas', solid=False)
        drum(b, 3, 2, 14, glass('#ffffff', body=0.45 if lit else 0.3, rim=0.62 if lit else 0.55), None, shape=tube, solid=False, name='gas',
             light=12 if lit else 0)
        names.append((b, int(name[-1]) if name[-1].isdigit() else 0))
    m.save()
    for b, level in names:  # what is glass or gas takes the colour of the dye
        d = json.load(open(b.path()))
        for e in d['elements']:
            if e.get('name') == 'gas':
                for f in e['faces'].values():
                    f['tintindex'] = level
        with open(b.path(), 'w') as fh:
            json.dump(d, fh, indent=1)
            fh.write('\n')


if __name__ == '__main__':
    run(foot, secondary_winding, toroid, receiving_coil, discharge_tube)
