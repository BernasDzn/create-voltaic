"""Power transformer, arc furnace, mercury-arc rectifier, electrolytic refinery."""
from shapes import *


def bushing(b, x, z, y0, top, polarity, sheds, wide=5):
    """A porcelain bushing: skirts on a core, and the terminal on its end (`top` is the cap's)."""
    end = top - 2
    b.box((x - 2, y0, z - 2), (x + 2, end, z + 2), {'sides': turned(PORCELAIN, 'v', base=4.6), 'up': block(PORCELAIN, base=5)})
    r = wide / 2
    for k in range(sheds):
        y = y0 + 1 + 2 * k
        b.box((x - r, y, z - r), (x + r, y + 1, z + r), {'*': block(PORCELAIN, base=5), 'down': flat(PORCELAIN, 2.4)})
    b.terminal(x, top, z, polarity, base=0)


@skin
def dial(c, marks=5):
    """The tap changer's plate: five studs on an arc round the hub, one for each 30 degree step."""
    plate.paint(c, BRASS)
    for x in range(2, c.w - 2):
        for y in range(2, c.h - 2):
            if math.hypot(x - (c.w - 1) / 2, y - (c.h - 1) / 2) <= 4.3:
                c.set(x, y, BAKELITE, 2.6)
    for k in range(marks):
        a = math.radians(22.5 + 30 * k)
        x, y = c.w / 2 - 3.3 * math.cos(a), c.h / 2 - 3.3 * math.sin(a)  # seen from the north, x runs to the left
        c.set(int(x), int(y), RED if k in (0, marks - 1) else CREAM, 6)


def power_transformer():
    m = Machine('power_transformer')
    m.particle = 'create:block/industrial_iron_block'
    for hot in (False, True):
        transformer_body(m.model('power_transformer' + ('_hot' if hot else ''), like='power_transformer'), LEAD, hot)
    h = m.model('power_transformer/tap_handle')
    rot = ('z', 22.5, (12.5, 11.5, 1.75))
    h.box((11, 10, 0), (14, 13, 2), {'*': block(BRASS), 'north': block(BRASS, base=5) + studs((1, 1))})
    h.box((14, 11, 0.5), (17, 12, 1.5), block(IRON, base=5), rot=rot)
    h.box((16, 10, -0.5), (18, 13, 1.75), block(BAKELITE), rot=rot)
    m.save()


@skin
def heat(c):
    """Oil too hot: the fins glow dully towards the top."""
    for y in range(c.h):
        for x in range(c.w):
            u = 1 - y / max(1, c.h - 1)
            if u > 0.25:
                c.set(x, y, FIREBRICK if u < 0.6 else COPPER, c.t[y, x] - (0.6 if u < 0.6 else 0))


def transformer_body(b, metal, hot):
    fin = heat() if hot else Skin()
    for z in (5, 23):  # skids
        b.box((0, 0, z), (32, 2, z + 4), {'*': block(STEEL), 'up': block(STEEL)})
    b.box((6, 2, 3), (26, 4, 29), {'*': block(IRON), 'up': plate(IRON)})
    wall = casing(IRON, IRON, grain='rough')
    b.box((7, 4, 4), (25, 21, 28), {'*': wall, 'ends': plate(IRON)})
    for x in (15, 21):  # stiffeners
        b.box((x, 4, 28), (x + 2, 21, 30), block(IRON, base=4.8)), b.box((x - 6, 4, 28), (x - 4, 21, 30), block(IRON, base=4.8))
    b.box((6, 21, 3), (26, 24, 29), {'*': block(IRON, base=4.8), 'sides': block(IRON, base=4.8) + rivets(1, every=4, mat=BRASS, bottom=False), 'up': plate(IRON, grain='rough')})
    # radiators
    for x0, x1, h0 in ((1, 7, 2), (25, 31, 27)):
        for z in range(6, 26, 4):
            b.box((x0, 6, z), (x1, 18, z + 2), {'*': block(metal) + fin, 'ns': block(metal) + seam_v() + fin})
        for y in (4, 18):
            b.box((h0, y, 4), (h0 + 3, y + 3, 26), {'*': block(metal, base=4.8), 'ew': turned(metal, 'h', base=4.6), 'ends': turned(metal, 'v', base=4.8)})
    # conservator: the oil's expansion tank, on two saddles
    for x in (9, 20):
        b.box((x, 24, 20), (x + 3, 26, 28), block(IRON))
    roll(b, 4, 7, 25, 28, 24, turned_bands(IRON, (3, 14)), rings((5, IRON, 4.6), (2.2, BRASS, 5)))
    b.box((14, 24, 18), (18, 26, 21), block(BRASS))
    # tap changer, rating plate, drain valve
    b.box((7, 6, 2), (18, 17, 4), {'*': block(BRASS), 'north': dial()})
    b.box((19, 12, 3), (24, 16, 4), {'*': block(BRASS), 'north': block(BRASS, base=5) + label(1, 1, 3, 2)})
    b.box((20, 5, 2), (22, 7, 4), block(BRASS)), b.box((19, 5, 1), (23, 7, 2), block(RED))
    b.box((8, 4, 3), (10, 5, 4), block(COPPER))
    for x, pol in ((12, '+'), (20, '-')):
        bushing(b, x, 14, 24, 32, pol, 3)
        bushing(b, x, 7, 24, 28, pol, 1)


@skin
def seam_v(c):
    for y in range(1, c.h - 1):
        c.add(c.w // 2, y, -1.2), c.add(c.w // 2 - 1, y, 0.6)


def turned_bands(mat, at, strap=BRASS):
    """For the long side of a lying drum: straps round it at `at`."""
    sk = turned(mat, 'h', base=4.6, depth=1.6)
    for a in at:
        sk += band(a, 2, strap, axis='v')
    return sk


def roll(b, r, x0, x1, cy, cz, side, end, **k):
    """A drum lying along the x axis."""
    prev = 0
    for hy, hz in steps(r):
        for lo, hi in ([(cy - hy, cy + hy)] if not prev else [(cy + prev, cy + hy), (cy - hy, cy - prev)]):
            w = x1 - x0
            sk = {'ns': part_of(side, w, 2 * r, 0, cy + r - hi, 5), 'up': part_of(side, w, 2 * r, 0, r - hz, 6),
                  'down': part_of(side, w, 2 * r, 0, r - hz, 7),
                  'west': part_of(end, 2 * r, 2 * r, r - hz, cy + r - hi, 8), 'east': part_of(end, 2 * r, 2 * r, r - hz, cy + r - hi, 8)}
            b.box((x0, lo, cz - hz), (x1, hi, cz + hz), sk, **k)
        prev = hy


# -------------------------------------------------------------------------------------- arc furnace
SHELL = ((7, 14), (11, 11), (14, 7))
INNER = ((6, 12), (9, 9), (12, 6))
ROOF = ((5, 11), (8, 8), (11, 5))


@skin
def plates(c, mat=IRON, every=7, rows=(1, -2)):
    """Riveted boiler plate: vertical seams and rows of rivets."""
    surface(c, mat, base=4.4, grain='rough')
    for x in range(c.w):
        c.set(x, 0, mat, 6.2), c.set(x, c.h - 1, mat, 2)
        if x % every == 0:
            for y in range(1, c.h - 1):
                c.add(x, y, -1.8), c.add(x + 1, y, 1)
        if x % every in (2, 5) and c.h > 5:
            for r in rows:
                c.set(x, r % c.h, STEEL, 7), c.add(x, r % c.h + 1, -1)


@skin
def firebricks(c):
    surface(c, FIREBRICK, base=4.4)
    for y in range(c.h):
        for x in range(c.w):
            if y % 3 == 2 or (x + (y // 3 % 2) * 3) % 6 == 5:
                c.set(x, y, FIREBRICK, 2)
            elif y % 3 == 0:
                c.add(x, y, 0.9)


HOT = ('#ffe9a8', '#ff9d3a', '#d8501c')
E1, E2, E3 = (12, 17), (5, 12), (5, 22)


def arc_furnace():
    m = Machine('arc_furnace')
    m.particle = 'create:block/industrial_iron_block'
    b, e, g = m.model('arc_furnace'), m.model('arc_furnace/electrodes'), m.model('arc_furnace/glow')
    k = dict(cx=8, cz=17)
    for x in (-2, 12):  # cradle
        b.box((x, 0, 4), (x + 6, 2, 30), block(STEEL)), b.box((x + 1, 2, 7), (x + 5, 4, 27), block(IRON))
    drum(b, 12, 4, 6, plates(rows=()), None, plate(IRON), shape=INNER, **k)
    drum(b, 14, 6, 16, plates(), plate(IRON), plate(IRON), shape=SHELL, **k)
    drum(b, 15, 10, 12, flat(STEEL, 4) + band(0, 1, STEEL, axis='h'), flat(STEEL, 5.6), flat(STEEL, 2), shape=((7, 15), (12, 12), (15, 7)), **k)
    drum(b, 12, 16, 18, dark(FIREBRICK, 1.6), None, shape=INNER, **k)
    drum(b, 14, 18, 20, block(IRON, base=5) + rivets(0, every=5, mat=ZINC, bottom=False), plate(IRON), flat(IRON, 1.6), shape=SHELL, **k)
    drum(b, 11, 20, 22, firebricks(), firebricks(), shape=ROOF, **k)
    for x, z in (E1, E2, E3):  # collars round the electrodes
        b.ring((x - 3, 22, z - 3), (x + 3, 23, z + 3), (x - 2, z - 2, x + 2, z + 2), block(COPPER, base=4.6), axis='y')
        g.box((x - 3, 22, z - 3), (x + 3, 23.05, z + 3), {'up': _port()}, solid=False, light=15)
    # the tapping spout, over the front of the block
    b.box((4, 7, 1), (12, 9, 4), block(IRON)), b.box((4, 9, 0), (6, 12, 4), block(IRON)), b.box((10, 9, 0), (12, 12, 4), block(IRON))
    b.box((6, 9, 0), (10, 10, 4), {'*': firebricks()})
    b.box((6, 10, 2.9), (10, 13, 3.2), {'north': dark(FIREBRICK, 0.8)})
    b.box((5, 13, 2), (11, 15, 4), block(STEEL))
    g.box((6, 10, 2.85), (10, 13, 3), {'north': glow(HOT[0], HOT[1])}, solid=False, light=15)
    g.box((6, 9, 0), (10, 10.05, 3), {'up': glow(HOT[1], HOT[2])}, solid=False, light=15)
    # charging door on the working side, with its counterweight arm
    b.ring((-8, 6, 11), (-6, 16, 23), (13, 8, 21, 14), {'*': block(STEEL), 'west': plate(STEEL) + rivets(1, mat=ZINC)}, axis='x')
    b.box((-7, 8, 13), (-6, 14, 21), {'west': firebricks() + inset(1, 1, 6, 1, base=0.8)})
    g.box((-7.05, 12, 14), (-7, 13, 20), {'west': glow(HOT[0], HOT[1])}, solid=False, light=15)
    drum(g, 12, 16.02, 17.98, _seal(), None, shape=((6, 12.05), (9, 9.05), (12.05, 6)), solid=False, light=15, **k)
    # working platform and control desk
    b.box((-16, 0, 2), (-7, 2, 32), {'*': block(IRON), 'up': plate(IRON) + tread()})
    b.box((-15, 2, 22), (-8, 11, 31), {'*': casing(IRON, IRON, frame=1), 'up': plate(BRASS)})
    b.box((-15, 11, 24), (-10, 14, 31), {'*': casing(BRASS, DARKWOOD, frame=1), 'east': casing(BRASS, BAKELITE, frame=1) + inset(2, 1, 1, 1, mat=CREAM, base=7) + inset(4, 1, 1, 1, mat=GREEN, base=7)})
    b.box((-15, 2, 4), (-9, 7, 12), {'*': block(STEEL), 'up': dark(IRON, 1)}), b.box((-14, 7, 5), (-10, 8, 11), {'*': block(FIREBRICK), 'up': firebricks()})
    for z in (3, 29):  # cooling water, in and out
        b.box((-9, 2, z), (-7, 20, z + 2), {'sides': turned(COPPER, 'v'), 'up': block(COPPER)})
        b.box((-9, 18, z), (0, 20, z + 2), {'*': turned(COPPER, 'h'), 'ew': block(COPPER)})
    # transformer house: the electrodes' rams come out of its top
    b.box((23, 0, 5), (32, 3, 29), block(STEEL))
    b.box((23, 3, 6), (32, 18, 28), {'*': casing(IRON, IRON, grain='rough'), 'ew': casing(IRON, IRON, grain='rough') + vent(4, 5, 14, 4, mat=IRON), 'up': plate(IRON)})
    b.box((22, 8, 13), (23, 14, 21), {'*': block(BRASS), 'west': plate(BRASS) + label(2, 2, 4, 2)})
    for z, pol in ((10, '+'), (24, '-')):
        b.terminal(30, 21, z, pol)
    for (x, z), ram in zip((E1, E2, E3), (17, 12, 22)):
        e.box((x - 2, 20, z - 2), (x + 2, 32, z + 2), {'sides': turned(RUBBER, 'v', base=4.6, depth=1.8) + band(4, 1, RUBBER, axis='h'), 'ends': block(RUBBER)})
        e.box((x - 3, 26, z - 3), (x + 3, 29, z + 3), {'*': block(COPPER, base=4.6), 'sides': block(COPPER, base=4.6) + rivets(1, mat=BRASS)})
        e.box((x + 3, 26, z - 1), (24, 29, z + 1), {'*': block(COPPER), 'ns': plate(COPPER)})
        e.box((23, 25, ram - 2), (27, 30, ram + 2), block(PORCELAIN, base=4.8))
        e.box((23.5, 14, ram - 1.5), (26.5, 25, ram + 1.5), {'sides': turned(ZINC, 'v'), 'up': None, 'down': None})
        b.box((22.9, 18, ram - 2.5), (27, 19, ram + 2.5), block(BRASS))
    e.ref(b), b.ref(e)
    b.occluders = []
    item = m.model('item/arc_furnace', like='arc_furnace')
    item.boxes = b.boxes + e.boxes
    m.save()


@skin
def tread(c):
    for y in range(3, c.h - 3):
        for x in range(3, c.w - 3):
            if (x + y) % 4 == 0 and (y // 2) % 2:
                c.add(x, y, 1.5)


@skin
def _port(c):
    for y in range(c.h):
        for x in range(c.w):
            if min(x, y, c.w - 1 - x, c.h - 1 - y) == 0:
                c.color(x, y, (255, 166, 66))


@skin
def _seal(c):
    for y in range(c.h):
        for x in range(c.w):
            c.color(x, y, (255, 214, 120) if (x // 3 + y) % 3 else (255, 150, 50))
            c.lit[y, x] = True


# ---------------------------------------------------------------------------------------- rectifier
def rectifier():
    m = Machine('rectifier')
    m.particle = 'create:block/copper_casing'
    for name in ('rectifier', 'rectifier_on'):
        on = name.endswith('on')
        b = m.model(name, like='rectifier', layer='translucent')
        b.box((0, 0, 0), (16, 3, 16), {'*': block(COPPER), 'up': casing(COPPER, BAKELITE, grain='flat'), 'down': plate(COPPER)})
        for x in (0, 12):  # columns that carry the terminals
            for z in (0, 12):
                b.box((x + 0.5, 3, z + 0.5), (x + 3.5, 11, z + 3.5), {'sides': block(BAKELITE), 'up': None})
                b.box((x, 3, z), (x + 4, 4, z + 4), block(COPPER))
                b.box((x + 0.5, 11, z + 0.5), (x + 3.5, 12, z + 3.5), block(COPPER))
                b.terminal(x + 2, 15, z + 2, '+' if x == 0 else '-', size=2)
        # the bulb: a pool of mercury, the arc above it, glass round both
        b.box((6, 3, 6), (10, 5, 10), {'*': block(IRON), 'up': block(ZINC, base=6)})
        if on:
            b.box((7, 5, 7), (9, 8, 9), {'sides': glow('#fff4ff', '#e2b4ff')}, light=15, solid=False)
            b.box((5, 8, 5), (11, 13, 11), {'*': glow('#f6dcff', '#c488f4', '#8a4fd0')}, light=15, solid=False)
        tint_ = '#d9b8ff' if on else '#bfe3e6'
        gl = glass(tint_, body=0.3 if on else 0.2, rim=0.7)
        b.box((5, 4, 5), (11, 6, 11), {'sides': gl}, solid=False, light=8 if on else 0)
        b.box((4, 6, 4), (12, 14, 12), {'*': gl, 'down': gl}, solid=False, light=8 if on else 0)
        b.box((6, 14, 6), (10, 16, 10), {'*': block(BAKELITE), 'up': block(BRASS)})
        for f, t, cap0, cap1 in (((7, 9, 2), (9, 11, 4), (6, 8, 1), (10, 12, 2)), ((7, 9, 12), (9, 11, 14), (6, 8, 14), (10, 12, 15)),
                                 ((2, 9, 7), (4, 11, 9), (1, 8, 6), (2, 12, 10)), ((12, 9, 7), (14, 11, 9), (14, 8, 6), (15, 12, 10))):
            b.box(f, t, {'*': gl}, solid=False, light=8 if on else 0)  # the anodes' arms
            b.box(cap0, cap1, block(IRON, base=4.8))
    m.save()


# ------------------------------------------------------------------------------- electrolytic refinery
def electrolytic_refinery():
    m = Machine('electrolytic_refinery')
    m.particle = 'create:block/copper_casing'
    b = m.model('electrolytic_refinery', layer='translucent')
    for x in (-14, 5, 24):
        b.box((x, 0, 4), (x + 6, 5, 30), block(ANDESITE))
    side = casing(COPPER, DARKWOOD, frame=2)
    b.box((-15, 5, 3), (31, 8, 31), {'*': block(COPPER)})
    for z0, z1, out in ((3, 6, 'north'), (28, 31, 'south')):
        b.box((-15, 8, z0), (31, 25, z1), {out: side, '*': block(COPPER)})
    for x0, x1, out in ((-15, -12, 'west'), (28, 31, 'east')):
        b.box((x0, 8, 6), (x1, 25, 28), {out: side, '*': block(COPPER)})
    b.ring((-15, 25, 3), (31, 27, 31), (-12, 6, 28, 28), {'*': block(COPPER, base=4.6), 'up': plate(COPPER) + rivets(1, every=6, mat=BRASS)}, inner=block(COPPER, base=3), axis='y')
    b.box((-12, 8, 6), (28, 21, 28), {'up': bath()}, solid=False)
    b.box((-12, 8, 6), (28, 9, 28), {'up': flat(LEAD, 2)})
    for i in range(7):  # plates by turns: anode, cathode
        x, mat = -9 + 5 * i + i // 3, (COPPER if i % 2 == 0 else ZINC)
        b.box((x, 10, 8), (x + 2, 26, 26), {'*': block(mat), 'ew': plate(mat, grain='rough')})
        b.box((x, 27, 3), (x + 2, 29, 31), block(BRASS if i % 2 == 0 else LEAD))
        for z in (9, 23):
            b.box((x, 26, z), (x + 2, 27, z + 2), block(BRASS))
    b.box((2, 18, 1), (14, 22, 3), {'*': block(BAKELITE), 'north': plate(BAKELITE)})
    b.terminal(5, 25, 2, '+'), b.terminal(11, 25, 2, '-')
    m.save()


@skin
def bath(c):
    for y in range(c.h):
        for x in range(c.w):
            k = 1.12 if (x + 2 * y) % 13 in (0, 1) else 1
            c.color(x, y, [int(v * k) for v in (52, 138, 172)] + [170])


if __name__ == '__main__':
    run(power_transformer, arc_furnace, rectifier, electrolytic_refinery)
