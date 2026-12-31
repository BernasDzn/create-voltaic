#!/usr/bin/env python3
"""The nuclear power station: the reactor's vessel in its cage, the drives on its lid, its gauge, the heat exchanger that
goes under a boiler, depleted uranium and what a meltdown leaves.

RodDriveBlock and ReactorGaugeBlock have the terminals' places, their renderers those of the pointer and the needle;
ReactorShellBlock says where the nozzles are."""
from shapes import *

LO, HI = -16, 32  # the vessel is three blocks across


@skin
def shell(c, bands=(), base=5.1):
    """Thick plate rolled round: light from the left, seams with bolts where the rings are welded together."""
    surface(c, NICKEL, base=base - 0.5, grain='v')
    for at in bands:
        for y in range(max(0, at), min(c.h, at + 4)):
            for x in range(c.w):
                c.set(x, y, BRASS, base - 0.4)
    for y in range(c.h):
        for x in range(c.w):
            u = (x + 0.5) / c.w
            c.add(x, y, 1.9 * (math.cos(math.pi * (u - 0.33) * 1.35) - 0.55))
    for at in bands:
        for x in range(c.w):
            for y, d in ((at, 1.2), (at + 3, -1.8)):
                if 0 <= y < c.h:
                    c.add(x, y, d)
            for y in (at + 1, at + 2):
                if 0 <= y < c.h:
                    c.add(x, y, 0.5)
            if x % 6 == 3 and 0 <= at + 1 < c.h:
                c.add(x, at + 1, 1.8)
                if at + 2 < c.h:
                    c.add(x, at + 2, -1.6)


def girder(b, f, t, axis):
    b.box(f, t, {'*': block(IRON, base=4.4), 'sides': girder_face(axis)} if axis == 'y' else {'*': girder_face(axis)})


@skin
def girder_face(c, axis):
    """A riveted beam: raised at both edges."""
    surface(c, IRON, base=3.9, grain='v' if axis == 'y' else 'h')
    n, w = (c.h, c.w) if axis == 'y' else (c.w, c.h)
    for i in range(n):
        for j, d in ((0, 2.2), (1, 0.8), (w - 2, -0.6), (w - 1, -1.8)):
            c.add(*((j, i) if axis == 'y' else (i, j)), d)
        if i % 8 == 4 and w > 3:
            c.add(*((w // 2, i) if axis == 'y' else (i, w // 2)), 2.4)
            if i + 1 < n:
                c.add(*((w // 2, i + 1) if axis == 'y' else (i + 1, w // 2)), -1.6)


def nozzle(b, side, y, mat):
    """A flange at the middle of a side for a pipe to go on, out to the edge of the vessel's space."""
    d = 1 if side in 'es' else -1
    a = 8 + d * 24
    face = {'e': 'east', 'w': 'west', 'n': 'north', 's': 'south'}[side]

    def at(near, far, half, sk):
        lo, hi = sorted((a - d * near, a - d * far))
        f, t = ((lo, y - half, 8 - half), (hi, y + half, 8 + half)) if side in 'ew' else ((8 - half, y - half, lo), (8 + half, y + half, hi))
        b.box(f, t, sk)
    hole_face = Skin(lambda c: rings.__wrapped__(c, (99, mat, 4.6), (4.6, IRON, 3.4), (3.4, IRON, 0.4))) if hasattr(rings, '__wrapped__') else rings((99, mat, 4.6), (4.6, IRON, 3.4), (3.4, IRON, 0.4))
    at(0, 2, 6, {'*': block(mat), face: hole_face + studs((1, 1), (10, 1), (1, 10), (10, 10))})
    at(2, 5, 5, {'*': turned(mat, 'h' if side in 'ew' else 'v')})


def cage(b, y0, y1, rails, foot=False):
    """The frame it stands in, which pipes, gauges and ladders find their hold on."""
    for x in (LO, HI - 5):
        for z in (LO, HI - 5):
            girder(b, (x, y0, z), (x + 5, y1, z + 5), 'y')
            if foot:
                b.box((x - 0, y0 - 3, z - 0), (x + 5, y0, z + 5), block(STEEL, base=3.6))
    for y in rails:
        for z in (LO, HI - 2):
            girder(b, (LO + 5, y, z), (HI - 5, y + 4, z + 2), 'x')
        for x in (LO, HI - 2):
            girder(b, (x, y, LO + 5), (x + 2, y + 4, HI - 5), 'z')


def lower(b, top=32):
    b.box((LO, -16, LO), (HI, -13, HI), {'*': plate(STEEL), 'up': plate(STEEL, base=3.6)})
    cage(b, -13, top, (6, 22) if top > 20 else (0,))
    h = top + 13
    drum(b, 21, -13, top, shell(tuple(range(h % 12, h, 12))), rings((21, STEEL, 4.2)), step=4)
    for s in 'nesw':
        nozzle(b, s, -8, ZINC)


def upper(b, y=0, drives=True):
    """From the outlets to the lid, whose seats for the drives end at y + 32."""
    cage(b, y, y + 15, ())
    drum(b, 21, y, y + 15, shell((1,)), rings((21, STEEL, 4.2)), step=4)
    for s in 'nesw':
        nozzle(b, s, y + 8, COPPER)
    # the joint: two flanges with a line of light between them, and the nuts on top
    drum(b, 23, y + 15, y + 18, turned(STEEL, 'v', base=4.8), rings((23, STEEL, 5), (18, STEEL, 3)), step=4)
    drum(b, 22, y + 18, y + 19, dark(COPPER, 3), None, None, step=4)
    drum(b, 23, y + 19, y + 22, turned(STEEL, 'v', base=5), rings((23, STEEL, 5.2), (18, STEEL, 3)), step=4)
    for i in range(16):
        a = math.pi * (i + 0.5) / 8
        x, z = round((8 + 20.5 * math.cos(a)) * 2) / 2, round((8 + 20.5 * math.sin(a)) * 2) / 2
        b.box((x - 1, y + 22, z - 1), (x + 1, y + 24.5, z + 1), {'*': block(ZINC, base=4.6), 'up': block(ZINC, base=6)})
    # the lid, a dome in three steps
    for r, y0, y1, t in ((18, 22, 25, 4.6), (15, 25, 28, 5), (10, 28, 30, 5.4)):
        drum(b, r, y + y0, y + y1, turned(STEEL, 'v', base=t), rings((r, STEEL, t + 0.6), (r - 2, STEEL, t)), step=4 if r > 12 else 3)
    if drives:
        for x, z in ((8, 8), (24, 8), (8, 24), (-8, 8), (8, -8)):
            drum(b, 4, y + 22, y + 31, turned(ZINC, 'v'), None)
            drum(b, 4, y + 22, y + 31, turned(ZINC, 'v'), None, cx=x, cz=z) if (x, z) != (8, 8) else None
            drum(b, 6, y + 31, y + 32, turned(BRASS, 'v'), rings((6, BRASS, 5), (4, IRON, 1.2)), cx=x, cz=z)
    # the relief valve at the corner: up from the outlets' ring, its spring in a brass bonnet, and the pipe out to the sky
    b.box((23, y + 5, 23), (28.5, y + 9, 28.5), {'*': block(STEEL)})
    b.box((25, y + 9, 25), (30, y + 15, 30), {'*': turned(ZINC, 'v')})
    b.box((24, y + 15, 24), (31, y + 23, 31), {'*': block(BRASS), 'sides': block(BRASS) + rivets(1), 'up': block(BRASS, base=5.6)})
    b.box((23, y + 17, 25.5), (24, y + 21, 29.5), block(RED, base=4.8)), b.box((25.5, y + 17, 23), (29.5, y + 21, 24), block(RED, base=4.8))
    b.box((25.5, y + 23, 25.5), (29.5, y + 32, 29.5), {'*': turned(ZINC, 'v'), 'up': rings((4, ZINC, 5.4), (1.5, IRON, 0.5))})


def reactor_vessel():
    m = Machine('reactor_vessel')
    m.particle = 'create:block/industrial_iron_block'
    lower(m.model('reactor_vessel'))
    upper(m.model('reactor_vessel/head'))
    whole = m.model('reactor_vessel/item')
    lower(whole, top=0), upper(whole)
    m.save()


# ------------------------------------------------------------------------------------- the drives

@skin
def scale(c):
    """The slot that the pointer goes up in, and the marks beside it."""
    surface(c, CREAM, base=5.2, grain='flat')
    for y in range(c.h):
        c.set(c.w // 2 - 1, y, IRON, 0.6), c.set(c.w // 2, y, IRON, 0.9)
        if y % 2 == 0:
            c.set(0, y, BAKELITE, 3), c.set(c.w - 1, y, BAKELITE, 3)
            if y % 4 == 0:
                c.set(1, y, BAKELITE, 3)


def rod_drive():
    m = Machine('rod_drive')
    m.particle = 'create:block/brass_casing'
    b = m.model('rod_drive')
    b.box((1, 0, 2), (15, 2, 15), {'*': plate(STEEL), 'up': plate(STEEL, base=4) + studs((1, 2), (12, 2), (1, 11), (12, 11))})
    # the strip with the terminals
    b.box((0, 0, 0), (16, 3, 3), {'*': block(BAKELITE)})
    for x, p in ((14, '0'), (11, '0'), (5, '+'), (2, '-')):
        b.terminal(x, 5, 1.5, p, 'up', base=0, size=2)
    # the magnet's winding below, the screw's housing above, the motor on top
    drum(b, 6, 2, 5, turned(IRON, 'v'), rings((6, IRON, 4.8)), cz=9)
    drum(b, 5, 5, 13, turned(BRASS, 'v'), rings((5, BRASS, 5)), cz=9)
    b.box((5, 5, 3), (11, 14, 5), {'*': block(BRASS), 'north': block(BRASS, base=5)})
    b.box((6, 5.5, 2.75), (10, 13.5, 3), {'*': None, 'north': scale()})
    drum(b, 6, 13, 16, turned(IRON, 'v', base=4.6), rings((6, IRON, 5), (4, IRON, 3.4), (1.5, BRASS, 5.6)), cz=9)
    b.box((13, 3, 6), (15, 14, 12), {'*': block(IRON), 'east': vent(1, 2, 4, 4) if False else casing(IRON, STEEL, frame=1)})
    b.box((12, 9, 8), (13, 11, 10), block(COPPER))
    b.box((7, 14, 2.6), (9, 15.6, 3), {'*': block(BAKELITE), 'north': lens(RED, base=2.4)})
    p = m.model('rod_drive/pointer', parent=None)
    p.box((6.5, 5.5, 2), (9.5, 6.5, 2.75), {'*': block(RED, base=4.6), 'north': block(RED, base=5.4)})
    l = m.model('rod_drive/lamp', parent=None)
    l.box((7, 14, 2.45), (9, 15.6, 2.95), {'*': flat(LIT_GREEN, 4), 'north': lens(LIT_GREEN)}, light=15)
    m.save()


# ------------------------------------------------------------------------------------- the gauge

@skin
def round_dial(c):
    """A scale of 240 degrees, red at its end, at two texels to the pixel."""
    n, m = c.w / 2, c.h / 2
    surface(c, CREAM, base=5.4, grain='flat')
    for y in range(c.h):
        for x in range(c.w):
            dx, dy = x + 0.5 - n, y + 0.5 - m
            d, a = math.hypot(dx, dy), math.degrees(math.atan2(dx, -dy))
            if d > n + 0.4:
                c.set(x, y, BRASS, 4.4)
            elif d > n - 0.9:
                c.set(x, y, CREAM, 3.2 if dx + dy < 0 else 6)
            elif abs(a) <= 124 and n - 2.2 < d:
                c.set(x, y, RED if a > 78 else BAKELITE, 4 if a > 78 else 3)
            elif abs(a) <= 124 and n - 4 < d and min(abs(a - t) for t in range(-120, 121, 40)) * math.pi / 180 * d < 0.75:
                c.set(x, y, BAKELITE, 3)


def reactor_gauge():
    m = Machine('reactor_gauge')
    m.particle = 'create:block/brass_casing'
    b = m.model('reactor_gauge')
    b.box((2, 1, 14), (14, 15, 16), {'*': plate(STEEL)})
    b.box((3, 1.5, 12), (13, 4, 14), {'*': block(BAKELITE)})
    for x, p in ((12, '-'), (8, '0'), (4, '+')):
        b.terminal(x, 2.5, 10.5, p, 'north', stem=0, base=1, size=2)
    b.box((2, 4, 12.5), (14, 15, 14), {'*': block(BRASS), 'north': block(BRASS) + cut(1, 0, 0, 0)})
    b.ring((2, 3.5, 11), (14, 15.5, 12.5), (3, 4.5, 13, 14.5), {'*': block(BRASS), 'north': block(BRASS, base=5)}, inner=flat(BRASS, 3), corners=2, chamfer=1)
    b.box((3, 4.5, 12.4), (13, 14.5, 12.5), {'*': None, 'north': round_dial()}, density=2)
    n = m.model('reactor_gauge/needle', parent=None)
    n.box((7.5, 9.5, 11.8), (8.5, 13.5, 12.1), {'*': flat(RED, 3), 'north': turned(RED, 'v')})
    n.box((7, 8.5, 11.5), (9, 10.5, 12.3), {'*': block(BRASS)})
    m.save()


# ------------------------------------------------------------------------------------- the exchanger

def heat_exchanger():
    m = Machine('heat_exchanger')
    m.particle = 'create:block/copper_casing'
    b = m.model('heat_exchanger')
    end = rings((99, COPPER, 4.6), (4.6, IRON, 3.4), (3.4, IRON, 0.5)) + studs((1, 1), (14, 1), (1, 14), (14, 14))
    for z0, z1, f in ((0, 2, 'north'), (14, 16, 'south')):
        b.box((0, 0, z0), (16, 16, z1), {'*': block(COPPER), f: end, ('south' if f == 'north' else 'north'): plate(COPPER, base=3.4)})
    # tubes, one row behind the other
    for y in (3, 7, 11):
        for x in (1, 5, 9, 13):
            b.box((x, y, 2), (x + 2, y + 2, 14), {'*': turned(COPPER, 'v' if False else 'h', base=5), 'ns': None, 'ud': turned(COPPER, 'v', base=5)} if False else
                  {'east': turned(COPPER, 'h', base=5), 'west': turned(COPPER, 'h', base=5), 'up': turned(COPPER, 'v', base=5.4), 'down': turned(COPPER, 'v', base=3)})
    b.box((3, 2, 2), (13, 13, 14), {'east': dark(IRON, 1), 'west': dark(IRON, 1)})
    # the plate that touches the boiler, the sole, and two plates that keep the tubes apart
    b.box((0, 14, 2), (16, 16, 14), {'*': block(IRON), 'up': plate(IRON, base=4.8) + fins(IRON, 'h', 3, base=4.6), 'ns': None})
    b.box((0, 0, 2), (16, 2, 14), {'*': block(IRON, base=3.6), 'ns': None})
    for z in (5, 10):
        b.box((0.5, 2, z), (15.5, 14, z + 1), {'*': block(BRASS)})
    m.save()


# ------------------------------------------------------------------------------------- plain blocks

@skin
def crust(c, hot):
    """Cracked slag; the cracks glow while there is heat under it."""
    import random
    rnd = random.Random(7)
    seeds = [(rnd.uniform(0, 16), rnd.uniform(0, 16), rnd.uniform(-.7, .7)) for _ in range(9)]
    for y in range(c.h):
        for x in range(c.w):
            d = sorted((min(abs(x + .5 - a), 16 - abs(x + .5 - a)) ** 2 + min(abs(y + .5 - e), 16 - abs(y + .5 - e)) ** 2, t) for a, e, t in seeds)
            gap = math.sqrt(d[1][0]) - math.sqrt(d[0][0])
            if gap < 0.25 + 0.22 * hot and hot > 0:
                c.set(x, y, LIT_AMBER if hot > 1 else LIT_RED, (7.6, 6, 3.4)[3 - int(hot)] - gap * 2.4 if hot > 1 else 3.2 - gap * 2)
            elif gap < 0.6:
                c.set(x, y, IRON, 0.6)
            else:
                c.set(x, y, LIT_RED if hot > 2 else IRON, (1.2 if hot > 2 else 2.6) + d[0][1] + (0.7 if gap > 2.2 else 0) + rnd.uniform(-.35, .35))


def blocks():
    for age in range(4):
        m = Machine(f'corium_{age}')
        b = m.model(f'corium/{age}')
        b.box((0, 0, 0), (16, 16, 16), {'*': crust(3 - age)}, light=(12, 8, 3, 0)[age])
        m.save()
    m = Machine('depleted_uranium_block')
    b = m.model('depleted_uranium_block')
    b.box((0, 0, 0), (16, 16, 16), {'*': casing(LEAD, IRON, frame=1) + rivets(2)})
    m.save()


if __name__ == '__main__':
    run(reactor_vessel, rod_drive, reactor_gauge, heat_exchanger, blocks)
