#!/usr/bin/env python3
"""Electric railway: the bracket that holds the contact wire, the clamp on the rails, the pantograph and the
motor. The numbers of the arms are also in PantographRenderer, those of the clamps in CatenaryBracketBlock."""
from shapes import *

LIVE = ZINC   # what carries the line's volts
TUBE = IRON


def porcelain(b, axis, c0, c1, at, sheds, r=2, big=3):
    """An insulator along `axis` from c0 to c1, its middle at `at` on the two other axes, with a shed at each of `sheds`."""
    i = 'xyz'.index(axis)
    def put(a0, a1, s, sk):
        lo, hi = [0] * 3, [0] * 3
        o = [k for k in range(3) if k != i]
        lo[i], hi[i] = a0, a1
        for k, v in zip(o, at):
            lo[k], hi[k] = v - s, v + s
        b.box(lo, hi, sk)
    put(c0, c1, r, block(PORCELAIN, base=4.4))
    for s in sheds:
        put(s, s + 1, big, block(PORCELAIN, base=5.2))


def clamps(b, z):
    """The rod between the carrying wire (y = 11) and the contact wire (y = 3), with a clamp on each."""
    b.box((6, 10, z - 1), (10, 12, z + 1), block(LIVE, base=4.4))
    b.box((7, 5, z - 1), (9, 10, z + 1), {'*': block(BRASS, base=4)})
    b.box((6, 3, z - 1), (10, 5, z + 1), {'*': block(COPPER, base=4.6)})


def catenary_bracket():
    m = Machine('catenary_bracket')
    b = m.model('catenary_bracket')
    b.box((4, 1, 15), (12, 15, 16), {'*': block(IRON), 'north': plate(IRON) + studs((1, 1), (6, 1), (1, 12), (6, 12), mat=ZINC)})
    b.box((6, 9, 14), (10, 13, 15), block(IRON, base=5))
    b.box((6, 2, 14), (10, 6, 15), block(IRON, base=5))
    porcelain(b, 'z', 8, 14, (8, 11), (9, 11, 13))
    porcelain(b, 'z', 10, 14, (8, 4), (11, 13))
    # the arm, live from here on
    b.box((7, 10, -10), (9, 12, 8), {'*': turned(TUBE, 'h', base=5), 'ends': turned(TUBE, 'v', base=5)})
    b.box((6, 9, 6), (10, 13, 8), block(LIVE, base=4.2))
    b.box((6, 2, 8), (10, 6, 10), block(LIVE, base=4.2))
    # the stay, from the lower insulator up to the arm
    b.box((7.5, 4, -1), (8.5, 5, 9), block(TUBE, base=5), rot=('x', 45, (8, 4, 9)), solid=False)
    b.box((6.5, 9.5, 1), (9.5, 12.5, 3), block(LIVE, base=4.2))
    b.box((6, 9, -11), (10, 13, -10), block(LIVE, base=4.6))
    clamps(b, -8)
    d = m.model('catenary_bracket_down')
    d.box((4, 15, 4), (12, 16, 12), {'*': block(IRON), 'down': plate(IRON) + studs((1, 1), (6, 1), (1, 6), (6, 6), mat=ZINC)})
    porcelain(d, 'y', 12, 15, (8, 8), (13,))
    clamps(d, 8)
    i = m.model('catenary_bracket/item')
    i.boxes += [moved(q, (0, 0, 4)) for q in b.boxes]
    m.save()


def moved(q, by):
    """The same box somewhere else."""
    import copy
    c = copy.copy(q)
    c.f, c.t = q.f + np.array(by, float), q.t + np.array(by, float)
    if q.rot:
        c.rot = (q.rot[0], q.rot[1], tuple(np.array(q.rot[2], float) + np.array(by, float)))
        c.o = q.o + np.array(by, float)
    return c


def rail_bond():
    m = Machine('rail_bond')
    for name, reach in (('rail_bond', 9), ('rail_bond_far', -7)):
        b = m.model(name, like='rail_bond')
        b.box((4, 0, 10), (12, 3, 16), {'*': block(ANDESITE), 'up': plate(ANDESITE)})
        b.box((5, 3, 11), (11, 4, 15), {'*': block(BRASS), 'up': plate(BRASS)})
        # the strap to the rail, and the jaws on its foot
        b.box((7, 2, reach + 1), (9, 3, 10), {'*': winding('v', mat=COPPER, sides=False), 'ns': block(COPPER)})
        b.box((5, 1, reach), (11, 3, reach + 2), {'*': block(IRON), 'up': block(IRON, base=5) + studs((1, 0), (4, 0), mat=ZINC)})
        b.box((7, 3, reach), (9, 4, reach + 2), block(BRASS, base=5))
        b.terminal(8, 7, 13, '0', base=1, size=3)
    m.save()


def frame(b):
    """The pantograph's frame, on four insulators."""
    for x in (0, 13):
        for z in (0, 13):
            b.box((x, 0, z), (x + 3, 3, z + 3), block(PORCELAIN, base=4.6))
            b.box((x, 1, z), (x + 3, 2, z + 3), block(PORCELAIN, base=5.4))
    for x in (0, 14):
        b.box((x, 3, 0), (x + 2, 5, 16), {'*': block(RED, base=4.4), 'up': block(RED, base=5)})
    for z in (1, 13):
        b.box((2, 3, z), (14, 5, z + 2), {'*': block(RED, base=4.2), 'up': block(RED, base=5)})
    for x in (3, 11):  # the hinge
        b.box((x, 3, 6), (x + 2, 7, 10), {'*': block(IRON), 'ew': block(IRON) + studs((1, 1), mat=BRASS)})
    b.box((2, 3, 7), (14, 4, 9), block(IRON, base=3.6))
    for x in (6, 9):  # the springs that push the arms up
        b.box((x, 4, 3), (x + 1, 5, 13), winding('v', mat=ZINC, sides=False))


def lower(b, z=20):
    """The lower arm, lying forward from its hinge at (y 8, `z`): 28 px."""
    b.box((5, 7, z - 1), (11, 9, z + 1), turned(IRON, 'h', base=4.6))
    b.box((7, 7, z - 28), (9, 9, z - 1), {'*': turned(RED, 'v', base=4.8), 'ew': turned(RED, 'h', base=4.8), 'ns': block(RED)})
    b.box((9, 7, z - 27), (10, 8, z - 4), block(ZINC, base=4.8))
    b.box((4, 7, z - 29), (12, 9, z - 27), {'*': turned(IRON, 'h', base=4.8), 'ew': block(BRASS)})


def upper(b, z=-4, length=28):
    """The upper arm, lying back from the knee at (y 8, `z`)."""
    for x in (5, 10):
        b.box((x, 7.5, z), (x + 1, 8.5, z + length), {'*': turned(RED, 'v', base=5), 'ew': turned(RED, 'h', base=5)})
    for at in (7, 14, 21):
        if at < length - 2:
            b.box((6, 7.5, z + at), (10, 8.5, z + at + 1), block(IRON, base=5), solid=False)
    b.box((4.5, 7, z + length - 1), (11.5, 9, z + length + 1), turned(IRON, 'h', base=4.8))


def pan(b, y=0):
    """The pan over its joint at (8, 8, 8): two strips of carbon, 3 px higher."""
    b.box((6, 8 + y, 6), (10, 9 + y, 10), block(IRON, base=4.8))
    for x in (0, 15):
        b.box((x, 8 + y, 4), (x + 1, 9 + y, 12), block(IRON, base=5))
    b.box((0, 8 + y, 7), (16, 9 + y, 9), block(IRON, base=4.4))
    for z in (4, 10):
        b.box((-7, 9 + y, z), (23, 10 + y, z + 2), block(COPPER, base=4.4))
        b.box((-7, 10 + y, z), (23, 11 + y, z + 2), {'*': block(BAKELITE, base=3), 'up': block(BAKELITE, base=4.4)})
        for x0, x1, s in ((-9, -7, 1), (23, 25, -1)):  # the horns, bent down so that no wire gets under them
            b.box((x0, 9 + y, z), (x1, 10 + y, z + 2), block(ZINC, base=5))
            b.box((x0 - 1 if s > 0 else x1 - 1, 7 + y, z), (x0 + 1 if s > 0 else x1 + 1, 9 + y, z + 2), block(ZINC, base=4.6))


def pantograph():
    m = Machine('pantograph')
    m.particle = 'minecraft:block/iron_block'
    b = m.model('pantograph')
    frame(b)
    lower(m.model('pantograph/lower', parent=None))
    upper(m.model('pantograph/upper', parent=None))
    pan(m.model('pantograph/pan', parent=None))
    i = m.model('pantograph/item')
    frame(i)
    # up on its arms: steeper than 45 degrees the format can't turn a box
    def arm(make, rot, by, *a):
        t = Model(m, 'part')
        make(t, *a)
        for q in t.boxes:
            q.rot = ('x', rot, (8, 8, by[3]))
            i.boxes.append(moved(Box(q.f, q.t, q.skins, q.rot, solid=False), by[:3]))
    arm(short_lower, 45, (0, -3, 0, 8))
    arm(short_upper, -45, (0, 6.9, -9.9, 8))
    t = Model(m, 'part')
    pan(t)
    i.boxes += [moved(q, (0, 16.8, 0)) for q in t.boxes]
    m.save()


def short_lower(b):
    b.box((7, 7, -6), (9, 9, 8), {'*': turned(RED, 'v', base=4.8), 'ew': turned(RED, 'h', base=4.8), 'ns': block(RED)})
    b.box((4, 7, -7), (12, 9, -5), {'*': turned(IRON, 'h', base=4.8), 'ew': block(BRASS)})


def short_upper(b):
    for x in (5, 10):
        b.box((x, 7.5, 8), (x + 1, 8.5, 22), {'*': turned(RED, 'v', base=5), 'ew': turned(RED, 'h', base=5)})


def traction_motor():
    """A box of a motor, as they hang between a bogey's wheels: a cast shell, its gear case at the front, air vents
    and the hatch over the brushes."""
    m = Machine('traction_motor')
    m.particle = 'create:block/andesite_casing'
    b = m.model('traction_motor')
    shell = casing(STEEL, IRON)
    b.box((2, 1, 4), (14, 13, 14), {'*': shell, 'ew': shell + vent(2, 5, 6, 3), 'down': plate(IRON)})
    b.box((3, 13, 5), (13, 14, 13), {'*': block(STEEL), 'up': plate(STEEL) + rivets()})
    b.box((5, 14, 6), (11, 15, 12), {'*': block(BRASS), 'up': plate(BRASS) + label(1, 2, 4, 2, CREAM)})
    for x0, x1 in ((1, 2), (14, 15)):  # ribs of the casting
        for z in (4, 13):
            b.box((x0, 1, z), (x1, 13, z + 1), block(STEEL, base=5))
        b.box((x0, 1, 5), (x1, 3, 13), block(STEEL, base=4.4))
    # the gear case, round the pinion on the shaft and the wheel on the axle below
    b.box((3, 3, 2), (13, 13, 4), {'*': block(RED), 'north': casing(RED, RED) + rivets()})
    b.box((5, 0, 1), (11, 3, 5), block(RED, base=4))
    b.box((6, 6, 0), (10, 10, 2), {'*': turned(BRASS, 'h'), 'north': plate(BRASS) + bolts((1, 1))})
    # the bearing at the back, and the cables
    b.box((4, 4, 14), (12, 12, 15), {'*': block(IRON), 'south': plate(IRON) + rivets()})
    b.box((6, 6, 15), (10, 10, 16), {'*': turned(BRASS, 'h'), 'south': plate(BRASS)})
    for x in (3, 11):
        b.box((x, 14, 10), (x + 2, 15, 14), block(RUBBER, base=4.4))
        b.box((x, 12, 14), (x + 2, 15, 15), block(RUBBER, base=4))
    m.save()


def contact_wire():
    """A drum of grooved copper, wider than the spools of insulated wire."""
    m = Machine('contact_wire')
    b = m.model('item/contact_wire', parent=None)
    for x in (2, 12):
        for (y0, z0, y1, z1) in ((3, 4, 13, 12), (4, 3, 12, 13)):
            e = 0.02 if y0 == 4 else 0
            b.box((x - e, y0, z0), (x + 2 + e, y1, z1), {'*': block(IRON), 'ew': plate(IRON) + inset(3, 4, 2, 2, mat=BRASS, base=3)})
    b.box((4, 4, 5), (12, 12, 11), {'sides': winding('v', mat=COPPER, sides=False), 'ends': winding('v', mat=COPPER, sides=False)})
    b.box((4, 5, 4), (12, 11, 12), {'sides': winding('v', mat=COPPER, sides=False), 'ends': winding('v', mat=COPPER, sides=False)})
    b.box((7, 12, 7), (8, 13, 14), {'*': block(COPPER, base=5), 'south': block(WIRE, base=5)})
    m.save()


if __name__ == '__main__':
    run(catenary_bracket, rail_bond, pantograph, traction_motor, contact_wire)
