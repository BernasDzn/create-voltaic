"""Panel meters, synchroscope, watt-hour meter and oscilloscope."""
from shapes import *

INK = {'#': (BAKELITE, 3), '+': (CREAM, 1.6), 'r': (RED, 4), 'g': (GREEN, 4)}
METER = {
    'V': ['#..#', '#..#', '#..#', '.##.'],
    'A': ['.##.', '#..#', '####', '#..#'],
    'Hz': ['#..#.###', '####..#.', '#..#.#..', '#..#.###'],
}

@skin
def dial(c, letters=None, rows=None, x=1, y=1, w=12, h=12):
    """A cream scale sunk in its case; `rows` or a 120 degree arc with the red end on the right."""
    surface(c, CREAM, x, y, w, h, base=5.2, grain='flat')
    for i in range(w):
        c.add(x + i, y, -2), c.add(x + i, y + h - 1, 0.8)
    for j in range(1, h):
        c.add(x, y + j, -1.4), c.add(x + w - 1, y + j, 0.6)
    if rows is None:
        rows = ['............', '....+##+....', '..++....+r..', '.++......rr.', '.#........r.']
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch != '.':
                c.set(x + i, y + j, *INK[ch])
    if letters:
        g = METER[letters]
        for j, row in enumerate(g):
            for i, ch in enumerate(row):
                if ch == '#':
                    c.set(x + (w - len(g[0])) // 2 + i, y + 7 + j, BAKELITE, 3)


def wall_case(b, face, posts):
    """A round-shouldered brass case on a mounting plate, its scale sunk two pixels behind the bezel."""
    b.box((3, 15, 14), (13, 16, 16), block(BRASS)), b.box((3, 0, 14), (13, 1, 16), block(BRASS))
    for x in (4, 11):
        for y in (0, 15):
            b.box((x, y, 13), (x + 1, y + 1, 14), block(ZINC))
    b.box((1, 1, 13), (15, 15, 16), {'*': plate(BRASS), 'sides': block(BRASS), 'south': plate(DARKWOOD), 'north': face})
    b.ring((1, 1, 11), (15, 15, 13), (2, 2, 14, 14), {'*': block(BRASS), 'north': block(BRASS, base=5)}, inner=flat(BRASS, 3), corners=2, chamfer=1)
    for x in (1, 14):
        for y in (1, 14):
            b.box((x, y, 11.5), (x + 1, y + 1, 13), flat(BRASS, 3.6))
    for x, y, pol in posts:
        b.terminal(x, y, 14.5, pol, 'west' if x == 0 else 'east', stem=0, base=0)


def meters():
    for name, letters, pol in (('ammeter', 'A', '00'), ('voltmeter', 'V', '+-'), ('frequency_meter', 'Hz', '+-')):
        m = Machine(name, texture='block/machine/' + name)
        m.particle = 'create:block/brass_casing'
        b = m.model(name)
        rows = ['............', '....+gg+....', '..++....++..', '.++......++.', '.#........#.'] if letters == 'Hz' else None
        wall_case(b, dial(letters, rows), [(0, 8, pol[0]), (16, 8, pol[1])])
        m.save()
    m = Machine('gauge_needle')
    m.particle = 'create:block/brass_casing'
    n = m.model('gauge/needle', parent=None)
    n.box((7.5, 8, 12), (8.5, 12, 12.4), {'*': flat(RED, 3), 'north': turned(RED, 'v')})
    n.box((7, 7, 11.6), (9, 9, 12.6), {'*': block(BRASS)})
    m.save()
    m = Machine('synchroscope')
    m.particle = 'create:block/brass_casing'
    b = m.model('synchroscope')
    rows = ['............', '....+gg+....', '..++....++..', '.++......++.', '.+........+.', '.#........#.',
            '.#........#.', '.+........+.', '.++......++.', '..++....++..', '....+##+....', '............']
    arrows = draw(4, 4, ['.#', '##', '.#'], {'#': (RED, 4)}) + draw(9, 4, ['#.', '##', '#.'], {'#': (BLUE, 4)})
    wall_case(b, dial(None, rows) + arrows, [(0, 11, '+'), (0, 5, '-'), (16, 11, '+'), (16, 5, '-')])
    n = m.model('synchroscope/needle', parent=None)
    n.box((7.5, 8, 12), (8.5, 13, 12.4), {'*': flat(IRON, 1), 'north': turned(IRON, 'v', base=2)})
    n.box((7.5, 5, 12), (8.5, 8, 12.4), {'*': flat(IRON, 1), 'north': turned(IRON, 'v', base=2)})
    n.box((7, 3.5, 11.8), (9, 5.5, 12.5), block(BRASS))
    n.box((7, 7, 11.6), (9, 9, 12.6), {'*': block(BRASS)})
    m.save()


# ------------------------------------------------------------------------------- watt-hour meter
@skin
def register(c):
    """Five little dials at two texels to the pixel; the renderer sets a pointer on each."""
    surface(c, BAKELITE, base=3.4)
    bevel(c, BAKELITE, hi=5, lo=1.4)
    disc = ['.##.', '####', '####', '.##.']
    for k in range(5):
        for j, row in enumerate(disc):
            for i, ch in enumerate(row):
                c.set(5 * k + i, 2 + j, *((CREAM, 6 - (i + j) * 0.3) if ch == '#' else (RED if k == 4 else BAKELITE, 4 if k == 4 else 2)))


def watt_hour_meter():
    m = Machine('watt_hour_meter')
    m.particle = 'create:block/brass_casing'
    item = None
    rotor = m.model('watt_hour_meter/rotor', parent=None)
    rotor.box((7.5, 5, 11.5), (8.5, 10, 12.5), block(BRASS))
    rotor.box((7, 7, 11), (9, 9, 13), {'*': block(WIRE), 'sides': winding('h')})
    # the disc: three overlapping slabs make it round
    edge, face = block(ZINC, base=5), flat(ZINC, 5)
    rotor.box((6, 6, 9), (10, 7, 15), {'*': edge, 'ends': block(ZINC, base=4.6, open='lr')})
    rotor.box((5, 6, 10), (6, 7, 14), {'*': edge, 'ends': block(ZINC, base=4.6, open='r')})
    rotor.box((10, 6, 10), (11, 7, 14), {'*': edge, 'ends': block(ZINC, base=4.6, open='l')})
    rotor.box((7.5, 5.97, 8.97), (8.5, 7.03, 10), block(RED))
    pointer = m.model('watt_hour_meter/pointer', parent=None)
    pointer.box((7.8, 11.8, 11.7), (8.2, 12.9, 11.9), flat(BAKELITE, 0))
    glass = m.model('watt_hour_meter/glass')

    @skin
    def pane(c):
        for y in range(c.h):
            for x in range(c.w):
                d = (x + y) % 13
                c.color(x, y, (226, 240, 244, 70 if d in (3, 4) else 46 if d == 6 else 22))
    glass.box((2, 5, 8.5), (14, 14, 8.6), pane(), faces=('north',), ao=False)

    def case(b):
        wood = casing(BRASS, DARKWOOD)
        b.box((1, 2, 15), (15, 15, 16), {'*': block(BRASS), 'north': plate(DARKWOOD), 'south': plate(DARKWOOD)})
        b.box((1, 5, 9), (2, 15, 15), {'*': block(BRASS), 'west': wood, 'east': dark(DARKWOOD, 2)})
        b.box((14, 5, 9), (15, 15, 15), {'*': block(BRASS), 'east': wood, 'west': dark(DARKWOOD, 2)})
        b.box((2, 14, 9), (14, 15, 15), {'*': block(BRASS), 'up': wood, 'down': dark(DARKWOOD, 1)})
        b.ring((1, 5, 8), (15, 15, 9), (2, 6, 14, 14), {'*': block(BRASS, base=5)}, inner=flat(BRASS, 3), corners=1, chamfer=1)
        # the works: register, series coils each side of the armature, drag magnets astride the disc
        b.box((2, 10, 12), (14, 14, 13), {'*': block(BAKELITE), 'north': register()}, density=2)
        for x0, x1 in ((10, 13), (3, 6)):
            b.box((x0, 8, 10), (x1, 10, 14), {'*': winding('h'), 'ends': block(WIRE)})
        for x0, x1, xi in ((11, 14, 13), (2, 5, 2)):
            b.box((x0, 7, 11), (x1, 8, 13), block(RED)), b.box((x0, 5, 11), (x1, 6, 13), block(RED))
            b.box((xi, 6, 11), (xi + 1, 7, 13), block(RED))
        # the terminal box below
        b.box((1, 2, 7), (15, 5, 15), {'*': plate(BAKELITE), 'sides': block(BAKELITE)})
        for x, pol in ((2, '+'), (6, '-'), (10, '+'), (14, '-')):
            b.terminal(x, 3.5, 5, pol, 'north', size=2, stem=1, base=0)
    floor, wall, ceiling = m.model('watt_hour_meter'), m.model('watt_hour_meter_wall', like='watt_hour_meter'), m.model('watt_hour_meter_ceiling', like='watt_hour_meter')
    item = m.model('watt_hour_meter_item', like='watt_hour_meter')
    for b in (floor, wall, ceiling, item):
        case(b)
    for b in (floor, item):
        for x0 in (2, 11):
            b.box((x0, 0, 8), (x0 + 3, 2, 15), block(IRON))
    wall.box((6, 15, 14), (10, 16, 16), block(BRASS) + studs((1, 0))), wall.box((6, 1, 14), (10, 2, 16), block(BRASS))
    ceiling.box((6, 15, 10), (10, 16, 14), block(IRON))
    rotor_boxes = [q for q in rotor.boxes]
    item.boxes += rotor_boxes
    m.save()


# ---------------------------------------------------------------------------------- oscilloscope
def oscilloscope():
    m = Machine('oscilloscope')
    m.particle = 'create:block/brass_casing'
    floor = m.model('oscilloscope')
    wall, ceiling = m.model('oscilloscope_wall', like='oscilloscope'), m.model('oscilloscope_ceiling', like='oscilloscope')

    @skin
    def tube(c):
        for y in range(c.h):
            for x in range(c.w):
                e = min(x, y, c.w - 1 - x, c.h - 1 - y)
                c.set(x, y, PHOSPHOR, 0.6 if e == 0 else 1.4)
    for b in (floor, wall, ceiling):
        shell = casing(BRASS, DARKWOOD, grain='h')
        b.box((1, 1, 3), (15, 12, 16), {'*': shell, 'ew': shell + vent(4, 4, 5, 3, mat=DARKWOOD), 'south': shell + vent(4, 4, 6, 3, mat=DARKWOOD), 'north': plate(BRASS)})
        for x0 in (1, 12):
            for z0 in (3, 13):
                b.box((x0, 0, z0), (x0 + 3, 1, z0 + 3), block(RUBBER))
        # the tube in its hood
        b.ring((4, 2, 1), (15, 11, 3), (5, 3, 14, 10), {'*': block(BRASS), 'north': block(BRASS, base=5)}, inner=dark(BAKELITE, 2), chamfer=1)
        b.box((5, 3, 2.9), (14, 10, 3), {'north': tube()}, solid=False)
        # three knobs down the right-hand side, four jacks under the tube
        for y in (3, 6, 9):
            b.box((1.5, y - 1, 1.5), (3.5, y + 1, 3), {'*': block(BAKELITE), 'north': block(BAKELITE, base=4.4) + draw(1, 0, ['#'], {'#': (CREAM, 6)})})
        jack = {14: ('#f7d27a', '#c99a3c'), 11: ('#6fd0d8', '#3b8f9c'), 9: ('#e794bd', '#a9527f'), 6: ('#8ed682', '#4c9148')}
        for x, (hi, lo) in jack.items():
            b.box((x - 1, 1, 2), (x, 2, 3), {'*': glow(lo), 'up': glow(hi), 'north': glow(hi)})
        # a carrying handle in cast brass
        b.box((2, 12, 9), (4, 14, 11), block(BRASS)), b.box((12, 12, 9), (14, 14, 11), block(BRASS))
        b.box((2, 14, 9), (14, 15, 11), {'*': block(BRASS), 'ends': block(BRASS) + band(4, 4, BAKELITE, axis='v')})
    wall.box((6, 12, 15.99), (10, 16, 16), block(IRON)), wall.box((7, 15, 8), (9, 16, 16), block(IRON)), wall.box((7, 13, 7), (9, 16, 9), block(IRON))
    ceiling.box((7, 13, 7), (9, 16, 9), block(IRON)), ceiling.box((7, 13, 9), (9, 14, 12), block(IRON)), ceiling.box((6, 15, 7), (10, 16, 12), block(IRON))
    m.save()


if __name__ == '__main__':
    run(meters, watt_hour_meter, oscilloscope)
