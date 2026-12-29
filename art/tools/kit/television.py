"""Television: camera, transmitter, roof aerial and set."""
from shapes import *

KNOBS = [(13.5, 2.6), (11.3, 2.6), (9.1, 2.6), (6.9, 2.6), (4.7, 2.6), (2.5, 2.6)]  # SetBlock says the same


@skin
def tube(c):
    """Dark glass, with the window behind one in it."""
    m, n = (c.w - 1) / 2, (c.h - 1) / 2
    for y in range(c.h):
        for x in range(c.w):
            u, v = (x - m) / m, (y - n) / n
            c.set(x, y, PHOSPHOR, 1.7 - 0.7 * (u * u + v * v))
    for x, y, w, h in ((3, 2, 3, 3), (7, 2, 1, 3)):
        for j in range(h):
            for i in range(w):
                c.add(x + i - (j if w > 1 else j), y + j, 0.8)


@skin
def bezel(c, deep=3):
    """A mask pressed from sheet brass: bright on its shoulder, falling away to the glass."""
    tones = [6, 4.8, 4.4, 2.8, 2.4]
    for y in range(c.h):
        for x in range(c.w):
            d, side = min((x, 0), (y, 1), (c.w - 1 - x, 2), (c.h - 1 - y, 3))
            c.set(x, y, BRASS, tones[min(d, 4)] + (0.5 if side < 2 else -0.7) * (1 if d < 2 else -1))


@skin
def scale(c, rows, key):
    surface(c, CREAM, base=5.2, grain='flat')
    bevel(c, CREAM, hi=2.6, lo=6.2)
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch != '.':
                c.set(1 + i, 1 + j, *key[ch])


def cabinet(b):
    """The set without its knobs."""
    veneer = casing(SPRUCE, DARKWOOD, frame=1)
    for x in (1, 13):
        for z in (4, 11):
            b.box((x, 0, z), (x + 2, 1, z + 2), {'*': block(BRASS)})
    b.box((0, 1, 3), (16, 14, 14), {'*': plate(DARKWOOD), 'ew': veneer + grille(3, 3, 5, 7, tone=0.4), 'south': plate(DARKWOOD) + vent(2, 2, 3, 5) + vent(11, 2, 3, 5),
                                    'north': dark(DARKWOOD, 1)})
    b.box((0, 14, 3), (16, 15, 14), {'*': block(SPRUCE, base=4.8), 'up': plate(SPRUCE, grain='h')})
    # the front: a brass mask round the glass, and the panel for the knobs
    b.ring((0, 4, 2), (16, 15, 3), (1.5, 4.5, 14.5, 14), {'*': block(BRASS), 'north': bezel()}, inner=flat(BRASS, 2.6), density=2)
    b.box((1.5, 4.5, 2.99), (14.5, 14, 3), {'north': tube()}, faces=('north',), solid=False, ao=False)
    b.box((0, 1, 2), (16, 4, 3), {'*': block(DARKWOOD), 'north': casing(BRASS, DARKWOOD, frame=1)})
    # the neck of the tube behind, under its cap
    b.box((6, 3, 14), (10, 13, 15), {'*': block(BAKELITE), 'south': plate(BAKELITE) + rivets()})
    for y in (3, 7.5, 12):
        for x, pol in ((11, '0'), (5, '0')):
            b.terminal(x, y, 16, pol, 'south', size=2, base=0)


def knob(b, at=(0, 0, 0)):
    """Turns about x = y = 0 and stands out towards -z; its mark points up."""
    b.off = np.array(at, float)
    b.box((-0.8, -0.8, -1), (0.8, 0.8, 0), {'*': block(BRASS, base=5), 'north': rings((0.8, BRASS, 5.4), (0.45, BRASS, 4.2))}, density=4, solid=False)
    b.box((-0.15, 0.1, -1.15), (0.15, 0.8, -1), {'*': flat(BAKELITE, 1)}, density=4, solid=False)
    b.off = np.zeros(3)


def television_set():
    m = Machine('television_set')
    m.particle = 'minecraft:block/dark_oak_planks'
    cabinet(m.model('television_set'))
    knob(m.model('television_set/knob'))
    item = m.model('item/television_set', like='television_set')
    cabinet(item)
    for x, y in KNOBS:
        knob(item, (x, y, 2))
    m.save()


def television_transmitter():
    m = Machine('television_transmitter')
    m.particle = 'create:block/brass_casing'
    b = m.model('television_transmitter', layer='cutout')
    case = casing(BRASS, DARKWOOD)
    b.box((0, 0, 3), (16, 1, 14), {'*': block(BRASS)}), b.box((0, 15, 3), (16, 16, 14), {'*': block(BRASS), 'up': casing(BRASS, DARKWOOD) + vent(4, 3, 8, 3)})
    b.box((0, 1, 3), (1, 15, 14), {'*': block(BRASS), 'west': case + vent(3, 4, 5, 4), 'east': dark(DARKWOOD, 2)})
    b.box((15, 1, 3), (16, 15, 14), {'*': block(BRASS), 'east': case + vent(3, 4, 5, 4), 'west': dark(DARKWOOD, 2)})
    b.box((1, 1, 12), (15, 15, 14), {'*': plate(DARKWOOD), 'south': casing(BRASS, DARKWOOD, frame=1)})
    # below: the panel with channel dial and two meters
    b.box((1, 1, 2), (15, 7, 12), {'*': block(BRASS), 'north': plate(BRASS, base=4.6), 'up': plate(ZINC, base=3.6)})
    b.box((2, 3, 1.5), (6, 6, 2), {'*': block(BAKELITE), 'north': scale(['.##.....', '#..#..r.', '......r.', '...n....'][:4], {'#': (BAKELITE, 3), 'r': (RED, 4), 'n': (BAKELITE, 1)})}, density=2)
    b.box((10, 3, 1.5), (14, 6, 2), {'*': block(BAKELITE), 'north': scale(['.#.#.#..', '#.....r.', '...n....', '...n....'], {'#': (BAKELITE, 3), 'r': (RED, 4), 'n': (BAKELITE, 1)})}, density=2)
    b.box((7, 2.5, 1), (9, 4.5, 2), {'*': block(BAKELITE, base=5), 'north': rings((1, BAKELITE, 5), (0.6, BAKELITE, 3.6))}, density=2)
    b.box((7.75, 3.5, 0.9), (8.25, 4.5, 1), flat(CREAM, 6), density=2, solid=False)
    b.box((7.5, 5.5, 1.6), (8.5, 6.5, 2), {'*': block(RED, base=5)}, density=2)
    # above, behind glass: the output valves with their coil between them
    b.ring((0, 6, 2), (16, 16, 3), (2, 8, 14, 14), {'*': block(BRASS), 'north': plate(BRASS, base=5)}, inner=flat(BRASS, 3), corners=1)
    for x in (4.5, 11.5):
        drum(b, 1, 7, 8, block(BAKELITE), block(BAKELITE), cx=x, cz=7)
        b.box((x - 1, 8, 6), (x + 1, 12, 8), {'*': lens(AMBER, 4.4), 'ns': glow('#ffe9b0', '#f6a33a', '#8a4a18')}, density=2)
        b.box((x - 0.5, 12, 6.5), (x + 0.5, 13, 7.5), block(ZINC))
        b.box((x - 0.25, 13, 6.75), (x + 0.25, 14.5, 7.25), block(COPPER), density=2)
    for k in range(3):
        b.ring((6.5, 8.5, 5 + 2 * k), (9.5, 11.5, 6 + 2 * k), (7, 9, 9, 11), {'*': block(COPPER, base=5)}, inner=flat(COPPER, 3), density=2)
    b.box((1, 14, 6.5), (15, 14.5, 7.5), block(COPPER), density=2)
    for y in (3, 8, 13):
        for x, pol in ((11, '0'), (5, '0')):
            b.terminal(x, y, 16, pol, 'south', size=2, base=0)
    m.save()


def stand(b):
    b.box((3, 0, 3), (13, 1, 14), {'*': block(IRON), 'up': plate(IRON)})
    b.box((4, 1, 4), (12, 3, 12), {'*': block(BRASS), 'up': casing(BRASS, DARKWOOD, frame=1)})
    b.box((3, 1, 12), (13, 3, 14), {'*': block(BAKELITE)})
    b.box((7, 3, 7), (9, 6, 9), {'sides': turned(ZINC, 'v')})
    b.box((6, 5, 6), (10, 7, 10), {'*': block(BRASS)})
    for x, pol in ((12, '0'), (9.5, '0'), (6.5, '0'), (4, '0')):
        b.terminal(x, 1.5, 16, pol, 'south', size=2, base=0)


def head(b, at=(0, 0, 0)):
    """About its pivot, looking towards -z."""
    b.off = np.array(at, float)
    b.box((-1, -5, -1), (1, -3, 1), {'*': block(ZINC)})
    case = casing(BRASS, DARKWOOD, frame=1)
    b.box((-3, -3, -5), (3, 3, 4), {'*': case, 'up': case + vent(1, 5, 4, 2), 'north': plate(BRASS), 'south': plate(DARKWOOD)})
    # the viewfinder, a small tube of its own in a hood
    b.box((-3, -1, 4), (3, 3.5, 5), {'*': block(BAKELITE), 'south': dark(PHOSPHOR, 1.4)}, density=2)
    b.box((-3.5, 3, 4), (3.5, 4, 7), {'*': block(BAKELITE, base=5)})
    for x in (-3.5, 3):
        b.box((x, -1, 4), (x + 0.5, 3, 7), {'*': block(BAKELITE, base=4.6)}, density=2)
    b.box((-3.5, -1.5, 4), (3.5, -1, 6), {'*': block(BAKELITE, base=5)}, density=2)
    # focus wheel, and the arm one turns it by
    b.box((3, -1, -2), (3.5, 1, 0), {'*': block(BRASS), 'east': rings((1, BRASS, 5.4), (0.5, ZINC, 5))}, density=2)
    b.box((-4, -2, 0), (-3, -1, 7), {'*': turned(ZINC, 'h'), 'ns': block(ZINC)})
    b.box((-4, -2, 7), (-3, -1, 9), {'*': block(SPRUCE)})
    b.box((-1, 3, -3), (1, 3.5, -1), {'*': block(BRASS)}, density=2)
    b.box((-0.5, 3.5, -2.5), (0.5, 4.5, -1.5), {'*': block(RED, base=2.6)}, density=2)
    b.off = np.zeros(3)


@skin
def objective(c):
    """The front of the lens: blue glass deep in its ring."""
    k, m = c.w / 4, (c.w - 1) / 2
    for y in range(c.h):
        for x in range(c.w):
            d = math.hypot(x - m, y - m) / k
            c.set(x, y, *((BRASS, 5.4) if d > 1.55 else (BAKELITE, 1.4) if d > 1.2 else (BLUE, 4 - (x + y - 2 * m) / k)))


def optic(b, at=(0, 0, 0)):
    b.off = np.array(at, float)
    b.box((-2, -2, -6.5), (2, 2, -3), {'*': block(BRASS, base=4.6), 'north': objective()}, density=2)
    b.box((-1.5, -1.5, -7), (1.5, 1.5, -6.5), {'*': block(BAKELITE, base=4.4), 'north': objective()}, density=2)
    b.off = np.zeros(3)


def television_camera():
    m = Machine('television_camera')
    m.particle = 'create:block/brass_casing'
    stand(m.model('television_camera'))
    head(m.model('television_camera/head'))
    optic(m.model('television_camera/lens'))
    lamp = m.model('television_camera/lamp')
    lamp.box((-0.6, 3.5, -2.6), (0.6, 4.6, -1.4), {'*': lens(LIT_RED, 4.6)}, density=2, light=15, solid=False)
    item = m.model('item/television_camera', like='television_camera')
    stand(item), head(item, (8, 11, 8)), optic(item, (8, 11, 8))
    m.save()


def television_aerial():
    m = Machine('television_aerial')
    m.particle = 'minecraft:block/iron_block'
    b = m.model('television_aerial')
    b.box((5, 0, 5), (11, 1, 11), {'*': block(IRON), 'up': plate(IRON) + rivets(inset=1)})
    b.box((7.5, 1, 7.5), (8.5, 20, 8.5), {'sides': turned(ZINC, 'v'), 'ends': block(ZINC)})
    b.box((6, 2, 6), (10, 6, 10), {'*': block(BAKELITE), 'ns': plate(BAKELITE) + label(1, 1, 2, 1)})
    b.box((7.5, 17.5, 1), (8.5, 18.5, 15), {'*': turned(ZINC, 'h'), 'ns': block(ZINC)})
    b.box((7, 17, 7), (9, 19, 9), {'*': block(BRASS)})
    # in front the dipole, in two halves with their insulator; behind it a longer rod by itself
    for y0, y1 in ((6, 17), (19, 30)):
        b.box((7.5, y0, 2), (8.5, y1, 3), {'sides': turned(ZINC, 'v'), 'ends': block(BRASS)})
    b.box((7, 17, 1), (9, 19, 4), {'*': block(PORCELAIN)})
    b.box((7.5, 4, 13), (8.5, 32, 14), {'sides': turned(ZINC, 'v'), 'ends': block(BRASS)})
    # the twin lead down to the box
    b.box((7.25, 16.8, 3.5), (8.75, 17.3, 7.5), block(RUBBER), density=2)
    b.box((7.25, 6, 7), (8.75, 17.3, 7.5), {'*': turned(RUBBER, 'v')}, density=2)
    b.terminal(12, 4, 8, '0', 'east', size=2, base=0)
    b.terminal(4, 4, 8, '0', 'west', size=2, base=0)
    m.save()


if __name__ == '__main__':
    run(television_camera, television_transmitter, television_aerial, television_set)
