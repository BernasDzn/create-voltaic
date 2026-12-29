"""The telephone and the exchange's line selector."""
from shapes import *

DIAL = (8, 7)  # the dial's middle on the front
HOLES, HOLE = 3.05, 0.78  # how far from it the finger holes are, and their radius
ROWS = [1, 4, 7, 10, 13]  # relays: the foot of each coil
COLUMNS = [5, 1]


def around(n):
    """Where hole `n` (1 to 9, 10 for the 0) is from the dial's middle, right and up as one faces it."""
    a = math.radians(30 * n)
    return HOLES * math.cos(a), HOLES * math.sin(a)


@skin
def figures(c):
    """The enamel plate under the finger wheel."""
    k = c.w / 8.8
    m = (c.w - 1) / 2
    for y in range(c.h):
        for x in range(c.w):
            d = math.hypot(x - m, y - m) / k
            if d < 4.3:
                c.set(x, y, CREAM, 5.6 if d < 4 else 3.6)
    for n in range(1, 11):
        r, u = around(n)
        text.paint(c, round(m + r * k - 1), round(m - u * k - 2), str(n % 10), BAKELITE, 0.6)


@skin
def wheel(c):
    """The finger wheel: ten holes, and a card in the middle for the number."""
    k = c.w / 8.4
    m = (c.w - 1) / 2
    for y in range(c.h):
        for x in range(c.w):
            r, u = (x - m) / k, (m - y) / k
            d = math.hypot(r, u)
            if d > 4.12:
                continue
            near = min((math.hypot(r - around(n)[0], u - around(n)[1]), n) for n in range(1, 11))
            hx, hy = around(near[1])
            light = (u - r) / max(d, 0.5)
            if near[0] < HOLE:
                continue
            if near[0] < HOLE + 0.24:  # the holes' edges are worn bright, on the side away from the light
                c.set(x, y, ZINC, 4.4 - ((u - hy) - (r - hx)) * 1.7)
            elif d < 1.35:
                c.set(x, y, PAPER, 6.4 if d < 1.15 else 3.4)
            elif d < 1.75:
                c.set(x, y, BRASS, 4.6 + light * 1.4)
            else:
                c.set(x, y, BAKELITE, (5.4 if d > 3.88 else 3.4) + light * (1.5 if d > 3.88 else 0.5))


def round_plate(b, sk, r, z, density):
    b.box((-r, -r, z), (r, r, z), {'north': sk}, density=density, solid=False, ao=False)


def handset(b, at=(0, 0, 0)):
    """Lies along x with its cups down, which end at y = 0; one speaks into the end at +x, where the cord is."""
    b.off = np.array(at, float)
    shine = {'*': block(BAKELITE, base=4), 'up': block(BAKELITE, base=5)}
    b.box((-5, 2, -1), (5, 4, 1), {'*': turned(BAKELITE, 'h', base=4.4), 'up': block(BAKELITE, base=5.4)})
    for s in (-1, 1):
        x0, x1 = sorted((3.5 * s, 7.5 * s))
        b.box((x0, 1, -2), (x1, 3, 2), shine)
        b.box((x0 + 0.5, 3, -1), (x1 - 0.5, 4, 1), shine)
        b.box((x0 + 0.5, 0, -1.5), (x1 - 0.5, 1, 1.5), {'*': block(BRASS, base=4.4), 'down': dark(BAKELITE, 1.6) + grille(1, 0, 1, 3, tone=0.4)})
    b.box((7.5, 1.5, -0.5), (8, 2.5, 0.5), block(BRASS))
    b.off = np.zeros(3)


def telephone():
    m = Machine('telephone')
    m.particle = 'minecraft:block/black_terracotta'
    for tail in ('', '_wall', '_ceiling'):
        b = m.model('telephone' + tail, like='telephone', layer='cutout')
        b.box((1, 0, 4), (15, 1, 15), {'*': block(BRASS), 'up': plate(BRASS)})
        b.box((2, 1, 5), (14, 11, 14), {'*': plate(BAKELITE, base=4), 'ew': plate(BAKELITE, base=4) + vent(3, 5, 3, 3)})
        b.box((3, 11, 6), (13, 12, 13), {'*': block(BAKELITE, base=5), 'up': plate(BAKELITE, base=4.6)})
        barrel(b, 5, 4, 5, block(BRASS, base=4.8), block(BRASS, base=4.4), rings((5, BRASS, 5), (4.2, BRASS, 3.4)), cx=DIAL[0], cy=DIAL[1])
        b.off = np.array([*DIAL, 0], float)
        round_plate(b, figures(), 4.4, 3.98, 5)
        r, u = 4.1 * math.cos(math.radians(-30)), 4.1 * math.sin(math.radians(-30))
        b.box((-r - 0.9, u - 0.4, 2.9), (-r + 0.9, u + 0.4, 3.4), {'*': block(BRASS, base=5.6)}, density=2, solid=False)
        b.box((-r - 0.9, u - 0.4, 3.4), (-r - 0.3, u + 0.4, 4), {'*': block(BRASS, base=4)}, density=2, solid=False)
        b.off = np.zeros(3)
        for x in (5, 10):  # the cradle
            b.box((x, 12, 7), (x + 1, 14, 8), block(BRASS, base=5)), b.box((x, 12, 11), (x + 1, 14, 12), block(BRASS, base=5))
            b.box((x, 12, 8), (x + 1, 13, 11), block(BRASS, base=4.4))
        for x in (3, 13):
            b.terminal(x, 14, 13, '0', size=2, base=0)
        if tail == '_wall':
            b.box((4, 2, 14), (12, 11, 16), {'*': block(IRON)})
        elif tail == '_ceiling':
            for x in (6, 9):
                b.box((x, 11, 13), (x + 1, 16, 14), block(IRON, base=5))
    w = m.model('telephone/wheel', layer='cutout')
    round_plate(w, wheel(), 4.2, 0, 5)
    handset(m.model('telephone/handset'))
    item = m.model('item/telephone', like='telephone', layer='cutout')
    item.boxes = list(m.models[0].boxes)
    item.off = np.array([*DIAL, 3.5], float)
    round_plate(item, wheel(), 4.2, 0, 5)
    handset(item, (8, 12, 9.5))
    m.save()


# ------------------------------------------------------------------------------------ line selector
@skin
def bank(c):
    """Ten rows of contacts, one above the other."""
    for y in range(c.h):
        for x in range(c.w):
            if y % 2 == 0:
                c.set(x, y, BRASS, 5.4 if x % 2 == 0 else 3.6)
            else:
                c.set(x, y, BAKELITE, 2.4)


@skin
def teeth(c, axis):
    for y in range(c.h):
        for x in range(c.w):
            i, k, n = (y, x, c.w) if axis == 'h' else (x, y, c.h)
            c.set(x, y, ZINC, (5.8 if i % 2 == 0 else 2.6) - (abs(k - (n - 1) / 2) / n) * 1.6)


def line_selector():
    m = Machine('line_selector')
    m.particle = 'create:block/brass_casing'
    b = m.model('line_selector')
    for x in (0, 15):
        b.box((x, 0, 2), (x + 1, 16, 14), {'*': block(BRASS), 'north': block(BRASS, base=5) + studs((0, 1), (0, 14))})
    b.box((1, 0, 12), (15, 16, 14), {'*': plate(DARKWOOD), 'south': casing(BRASS, DARKWOOD, frame=1)})
    b.box((1, 0, 3), (15, 1, 12), {'*': block(BRASS), 'up': plate(BRASS, base=3.8)})
    b.box((8, 1, 4), (9, 16, 12), {'*': block(BRASS, base=4), 'north': block(BRASS, base=4.6)})
    for x in COLUMNS:
        for y in ROWS:
            b.box((x + 0.5, y, 5), (x + 2.5, y + 2, 9), winding('v'), density=2)
            for c in (x, x + 2.5):
                b.box((c, y, 5), (c + 0.5, y + 2, 9), {'*': block(BAKELITE, base=4.6)}, density=2)
            b.box((x, y, 9), (x + 3, y + 3, 10), {'*': block(IRON, base=4.4)})
            b.box((x, y, 10), (x + 3, y + 2, 12), {'*': block(BAKELITE)})
    # the shaft's side: a header with number and lamp, and the bank of contacts round the wipers
    b.box((9, 13, 2), (15, 16, 4), {'*': block(BRASS), 'north': plate(BRASS, base=4.6) + raised(2, 0, 4, 3, PAPER, base=5.4, shadow=False)})
    b.box((13.5, 14, 1.5), (14.5, 15, 2), {'*': block(AMBER, base=2.4), 'north': block(AMBER, base=2.8)})
    b.box((9, 2, 10), (15, 8, 11), {'*': block(BAKELITE), 'north': bank()}, density=2)
    for x0, x1, inner in ((9, 9.5, 'east'), (14.5, 15, 'west')):
        b.box((x0, 2, 7), (x1, 8, 10), {'*': block(BAKELITE), inner: bank()}, density=2)
    b.box((9, 15, 4), (15, 16, 12), {'*': block(BRASS, base=4.4)})  # the shaft's bearing
    for x, y, pol in ((11, 11, '0'), (5, 11, '0'), (11, 5, '+'), (5, 5, '-')):
        b.terminal(x, y, 16, pol, 'south', base=0)
    a = m.model('line_selector/armature')
    a.box((0, 0, 4), (3, 0.5, 9), {'*': block(IRON, base=5.4), 'north': block(ZINC, base=5.4)}, solid=False)
    s = m.model('line_selector/shaft')  # turns about its own middle, which is at x = z = 0
    s.box((-0.5, 1, -0.5), (0.5, 10, 0.5), {'sides': turned(ZINC, 'v'), 'ends': block(ZINC)})
    s.box((-1, 7, -1), (1, 10, 1), {'sides': teeth('h'), 'ends': block(ZINC)}, density=2)
    s.box((-1.5, 5, -1.5), (1.5, 6.5, 1.5), {'sides': teeth('v'), 'ends': block(ZINC)}, density=2)
    s.box((0.5, 1.5, -0.5), (2, 2, 0.5), {'*': block(BRASS, base=5.4)}, density=2)
    s.box((2, 1.5, -0.5), (2.5, 2, 0.5), {'*': block(COPPER, base=5.6)}, density=2)
    l = m.model('line_selector/lamp')
    l.box((13.4, 13.9, 1.4), (14.6, 15.1, 2), {'*': lens(LIT_AMBER, 4.4)}, light=15, solid=False)
    item = m.model('item/line_selector', like='line_selector')
    item.boxes = list(b.boxes)
    for x in COLUMNS:
        for y in ROWS:
            item.box((x, y + 2.4, 4), (x + 3, y + 2.9, 9), {'*': block(IRON, base=5.4), 'north': block(ZINC, base=5.4)}, solid=False)
    item.off = np.array([12, 0, 7], float)
    for q in list(s.boxes):
        item.box(q.f, q.t, q.skins, density=q.density)
    m.save()


if __name__ == '__main__':
    run(telephone, line_selector)
