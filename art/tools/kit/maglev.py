#!/usr/bin/env python3
"""Maglev: the guideway with its windings, in every shape a track of Create's has, the skids of the bogey that floats
over it, and the power station beside it. A coil is 8 px long, and so is a magnet on the skids: one pole of the motor.

Create's own tracks give the measures: the rails' middles are 15.44 px from the track's, and the pieces that curves are
put together from lie 1 px lower than those of a straight one."""
from shapes import *

OUT = 15.44      # from the track's middle to a rail's
WIDE = 3         # half a rail
RAIL = (1.1, 5.1)
ENDS = {'north': None, 'south': None}


@skin
def coils(c, axis='v', at=0):
    """Windings seen from above, one behind the other along `axis`: a loop of copper round an iron tooth."""
    n, m = (c.h, c.w) if axis == 'v' else (c.w, c.h)
    for i in range(n):
        k = (i + at) % 8
        for j in range(m):
            e = min(j, m - 1 - j)
            if k in (0, 7):
                mat, t = IRON, 1.6 if k else 2.4
            elif k in (1, 6) or e == 0:
                mat, t = COPPER, 6 if (k == 1 or j == 0) else 4.2
                if e == 0 and k in (1, 6):
                    t -= 1.2
            elif k in (2, 5) or e == 1:
                mat, t = COPPER, 3.4 if (k == 2 or j == 1) else 5
            else:
                mat, t = IRON, 5.6 if k == 3 else 4.4
            c.set(*((j, i) if axis == 'v' else (i, j)), mat, t)


@skin
def heads(c, at=0):
    """The same from the side: the ends of the loops hang over the core."""
    for x in range(c.w):
        k = (x + at) % 8
        for y in range(c.h):
            if y == c.h - 1:
                c.set(x, y, IRON, 3)
            elif k in (0, 7):
                c.set(x, y, IRON, 2 if k else 3)
            else:
                c.set(x, y, COPPER, (5.6 if y % 2 == 0 else 3.4) + (0.6 if k == 1 else -0.8 if k == 6 else 0))


def rail(b, x, y0, y1, z0, z1, rot=None):
    b.box((x - WIDE, y0, z0), (x + WIDE, y1, z1), {'up': coils(), 'ew': heads(), 'down': block(IRON, base=3), 'ns': block(COPPER, base=4)}, rot=rot)


def bed(b, y, z0, z1, pitch, rot=None, x=8):
    """Sleepers of cast stone, and along the middle the duct that the power station's cables lie in."""
    b.box((x - 3, y - 1, z0), (x + 3, y + 2, z1), {'*': block(IRON, base=4), 'up': duct()}, rot=rot)
    z = z0
    while z < z1 - 1:
        b.box((x - 21, y - 2, z + 1), (x + 21, y + 1, z + pitch - 1), {'*': block(ANDESITE), 'up': sleeper()}, rot=rot)
        z += pitch


@skin
def sleeper(c):
    surface(c, ANDESITE, base=4.6)
    bevel(c, ANDESITE, hi=6.2, lo=2.8)
    for x in (3, 9, c.w - 10, c.w - 4):  # the bolts either side of each rail
        c.set(x, c.h // 2 - 1, ZINC, 6.6)
        c.set(x, c.h // 2, ZINC, 3)


@skin
def duct(c):
    """Its lid, in lengths of 8 px, with a yellow flash on it."""
    for y in range(c.h):
        for x in range(c.w):
            k = y % 8
            t = 5 if x == 0 or k == 0 else 3 if x == c.w - 1 or k == 7 else 4.2
            c.set(x, y, IRON, t)
            if (k, x) in ((2, 3), (3, 2), (3, 3), (4, 2), (4, 3), (5, 2)):
                c.set(x, y, AMBER, 5.4)


def stretch(b, y, z0, z1, pitch, rot=None):
    bed(b, y, z0, z1, pitch, rot)
    for s in (-1, 1):
        rail(b, 8 + s * OUT, y + RAIL[0], y + RAIL[1], z0, z1, rot)


def maglev_track():
    m = Machine('maglev_track')
    m.particle = 'voltaic:block/machine/maglev_track'
    def model(name, make, like='maglev_track/z_ortho'):
        b = m.model('maglev_track/' + name, like=like)
        make(b)
        return b
    x = ('y', 90, (8, 8, 8))
    along = lambda b, y=0: stretch(b, y, 0, 16, 8)
    across = lambda b, y=0: turned_90(b, lambda t: stretch(t, y, 0, 16, 8))
    slant = lambda a: lambda b, y=0: stretch(b, y, -3.4, 19.4, 7.6, ('y', a, (8, 8, 8)))
    model('z_ortho', along)
    model('x_ortho', across)
    model('diag', slant(45))
    model('diag_2', slant(-45))
    # 1 px lower and 2.4 px further up the slope, as Create's
    model('ascending', lambda b: stretch(b, 7, -0.9, 21.9, 7.6, ('x', -45, (8, 8, 8))))
    model('teleport', lambda b: stretch(b, 0, 0, 24, 8))
    low = -0.05  # one of the two that cross lies a hair lower
    for name, one, two in (('cross_ortho', along, across), ('cross_diag', slant(45), slant(-45)), ('cross_d1_xo', across, slant(45)),
                           ('cross_d1_zo', along, slant(45)), ('cross_d2_xo', across, slant(-45)), ('cross_d2_zo', along, slant(-45))):
        model(name, lambda b: (one(b), two(b, low)))
    model('tie', lambda b: bed(b, -0.94, 0, 8, 8))
    s = m.model('maglev_track/segment')
    rail(s, 0, 0, 4, 0, 8)
    i = m.model('maglev_track/item', like='maglev_track/z_ortho')
    along(i)
    m.save()


def turned_90(b, make):
    """What `make` builds along z, built along x."""
    t = Model(b.machine, 'part')
    make(t)
    # up, seen from above, is turned a quarter; along x its coils lie side by side
    for q in t.boxes:
        lo, hi = (q.f[2], q.f[1], 16 - q.t[0]), (q.t[2], q.t[1], 16 - q.f[0])
        s = {k: q.skins.get(o) for k, o in (('north', 'east'), ('south', 'west'), ('east', 'south'), ('west', 'north'), ('down', 'down'))}
        s['up'] = quarter(q.skins['up'])
        b.boxes.append(Box(lo, hi, {k: v for k, v in s.items() if v}))


def quarter(sk):
    def paint(c):
        t = Canvas(c.h, c.w, 1, c.face)
        sk(t)
        for k in ('m', 't', 'raw', 'lit'):
            getattr(c, k)[:] = np.rot90(getattr(t, k), 1)
    return Skin(paint)


@skin
def magnets(c):
    """North and south by turns, each a pole long."""
    for x in range(c.w):
        mat = RED if (x // 8) % 2 == 0 else BLUE
        for y in range(c.h):
            t = 4.6 + (1.4 if y == 0 or x % 8 == 0 else -1.4 if y == c.h - 1 or x % 8 == 7 else 0)
            c.set(x, y, mat, t)


def maglev_bogey():
    """The skids: centred on (8, 0, 8), y from the track's block."""
    m = Machine('maglev_bogey')
    m.particle = 'create:block/railway_casing'
    b = m.model('maglev_bogey/skids', parent=None)
    for s in (-1, 1):
        c = 8 + s * OUT
        inner, outer = c - s * 5, c + s * 5
        def span(a, e):
            return (min(a, e), max(a, e))
        x0, x1 = span(inner, outer)
        b.box((x0, 8, -8), (x1, 13, 24), {'*': block(STEEL), 'ew': casing(STEEL, STEEL) + rivets(1, every=8, mat=ZINC),
              'up': plate(STEEL) + rivets(1, every=8, mat=ZINC)})
        for z0, z1 in ((-10, -8), (24, 26)):  # the noses
            b.box((x0 + 1, 8, z0), (x1 - 1, 12, z1), block(CREAM, base=5))
        # over the rail, and down its outer side: the magnets
        x0, x1 = span(c - s * 3, c + s * 3)
        b.box((x0, 7, -8), (x1, 8, 24), {'*': magnets(), 'ns': block(RED)})
        x0, x1 = span(outer - s * 1, outer + s * 1)
        b.box((x0, 2, -8), (x1, 8, 24), {'ew': magnets(), '*': block(STEEL)})
        b.box((x0, 8, -8), (x1, 9, 24), block(BRASS, base=5))
    # what ties them together, and the springs the carriage rests on
    for z in (-3, 13):
        b.box((-3, 9, z), (19, 13, z + 6), {'*': block(IRON), 'ns': casing(IRON, IRON), 'up': plate(IRON)})
    # the jaws at both ends that hold the coupling by a pin, a block from the middle (MaglevBogeyBlock.getConnectorAnchorOffset)
    for z0, z1, pin in ((19, 26, 24), (-10, -3, -8)):
        for y in (8.4, 12.6):
            b.box((5, y, z0), (11, y + 1, z1), {'*': block(IRON), 'ud': plate(IRON)})
        b.box((7, 7.9, pin - 1), (9, 14.1, pin + 1), block(BRASS))
    b.box((3, 9, 3), (13, 14, 13), {'*': block(STEEL), 'up': plate(STEEL)})
    drum(b, 5, 14, 19, ribs(RUBBER, 'h', base=5, ends=False), block(RUBBER))
    b.box((2, 19, 2), (14, 21, 14), {'*': block(BRASS), 'down': plate(BRASS)})
    m.save()


def maglev_power_station():
    m = Machine('maglev_power_station')
    m.particle = 'create:block/andesite_casing'
    for name in ('maglev_power_station', 'maglev_power_station_on'):
        on = name.endswith('on')
        b = m.model(name, like='maglev_power_station')
        b.box((0, 0, 0), (16, 2, 16), {'*': block(ANDESITE), 'down': plate(ANDESITE)})
        b.box((1, 2, 2), (15, 12, 13), {'*': block(STEEL), 'ew': casing(STEEL, IRON) + vent(3, 3, 5, 3), 'north': None})
        # the doors: the left one with louvres, the right one with the meter and the lamps
        b.box((1, 2, 1), (8, 12, 2), {'*': block(STEEL), 'north': plate(STEEL) + vent(1, 2, 5, 3) + raised(5, 6, 1, 2, BRASS)})
        b.box((8, 2, 1), (15, 12, 2), {'*': block(STEEL), 'north': plate(STEEL) + inset(1, 1, 5, 4, mat=CREAM, base=6) + meter(on)})
        for i, (col, lit) in enumerate(((RED, not on), (GREEN, on))):
            x = 10 + 2 * i
            b.box((x, 4, 0.5), (x + 1, 5, 1), {'*': glow('#ff9a70', '#e04828') if lit and i == 0 else glow('#c8ffb0', '#3fc25a') if lit else block(col, base=2.6)},
                  solid=False, light=10 if lit else 0)
        # the roof: the link's capacitors in front, the line's posts behind them
        b.box((0, 12, 0), (16, 13, 16), {'*': block(IRON), 'up': plate(IRON) + rivets(1, mat=ZINC)})
        for x in (2, 6, 10):
            b.box((x, 13, 2), (x + 4, 16, 6), {'sides': turned(CREAM, 'v', base=4.8), 'up': block(ZINC, base=5) + studs((1, 1), (2, 1), mat=BRASS)})
        b.terminal(4, 16, 11, '+')
        b.terminal(12, 16, 11, '-')
        # the socket for the cable to the track, and the three cores that come together in it
        b.box((2, 2, 13), (14, 12, 15), {'*': block(IRON), 'south': casing(IRON, IRON) + rivets(1, mat=ZINC)})
        socket(b)
        b.terminal(8, 7, 18, '0', 'south', size=5, base=1)
        b.terminal(0, 4, 13, 'e', 'west', stem=0, base=0)
    m.save()


def socket(b):
    b.box((4, 3, 15), (12, 11, 15.6), {'*': block(BRASS), 'south': plate(BRASS) + bolts((1, 1))})


def maglev_track_connector():
    """Stands beside the track, 24 px from its middle: a junction box with the cable's gland on top, and three leads under
    the skids' magnets (they come out to 20.4 px, down to y 2) to a shoe on the outer side of the windings."""
    m = Machine('maglev_track_connector')
    m.particle = 'create:block/andesite_casing'
    for name, coil in (('maglev_track_connector', -5.5), ('maglev_track_connector_far', -14)):
        b = m.model(name, like='maglev_track_connector')
        b.box((1, 0, 3), (15, 2, 15), {'*': block(ANDESITE), 'up': plate(ANDESITE)})
        b.box((2, 2, 4), (14, 9, 14), {'*': block(STEEL), 'ew': casing(STEEL, IRON) + vent(3, 2, 4, 3),
              'ns': casing(STEEL, IRON) + rivets(1, mat=ZINC)})
        b.box((1, 9, 3), (15, 10, 15), {'*': block(IRON), 'up': plate(IRON) + rivets(1, mat=ZINC)})
        b.terminal(8, 13, 9, '0', size=5, base=1)
        # the leads, a colour for each, and the shoe
        for x, col in ((3, RED), (7, CREAM), (11, BLUE)):
            b.box((x, 2, 2), (x + 2, 6, 4), {'*': turned(RUBBER, 'h', base=5), 'up': block(RUBBER)})
            b.box((x - 0.2, 4, 1.8), (x + 2.2, 5, 4), block(col, base=5))
            b.box((x, 0.2, coil + 1), (x + 2, 1.8, 3), {'*': turned(RUBBER, 'v', base=5), 'ns': block(RUBBER)})
            b.box((x, 1.8, 2), (x + 2, 2, 3), block(RUBBER, base=5))
        b.box((2, 0.1, coil), (14, 1.9, coil + 1.5), {'*': block(BRASS), 'up': plate(BRASS)})
    m.save()


def maglev_cable():
    """A drum of thick orange cable, three cores at its end."""
    m = Machine('maglev_cable')
    b = m.model('item/maglev_cable', parent=None)
    for x in (1, 13):
        for (y0, z0, y1, z1) in ((2, 3, 14, 13), (3, 2, 13, 14)):
            e = 0.02 if y0 == 3 else 0
            b.box((x - e, y0, z0), (x + 2 + e, y1, z1), {'*': block(IRON), 'ew': plate(IRON) + inset(4, 5, 2, 2, mat=BRASS, base=3)})
    for (y0, z0, y1, z1) in ((4, 5, 12, 11), (5, 4, 11, 12)):
        b.box((3, y0, z0), (13, y1, z1), {'sides': winding('v', mat=AMBER, sides=False), 'ends': winding('v', mat=AMBER, sides=False)})
    b.box((6, 12, 7), (9, 14, 14), {'*': block(AMBER, base=5)})
    for x, col in ((6, RED), (7, CREAM), (8, BLUE)):
        b.box((x, 12.5, 14), (x + 1, 13.5, 15), {'*': block(col, base=5), 'south': block(COPPER, base=6)})
    m.save()


def meter(on):
    def paint(c):
        for x, y in ((2, 3), (3, 2), (4, 2)):
            c.set(x, y, BAKELITE, 4)
        for x, y in (((4, 3), (3, 4)) if on else ((2, 4), (3, 4))):
            c.set(x, y, RED, 4)
    return Skin(paint)


if __name__ == '__main__':
    run(maglev_track, maglev_bogey, maglev_power_station, maglev_track_connector, maglev_cable)
