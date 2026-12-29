#!/usr/bin/env python3
"""Power electronics: the inverter (mains from a battery), the motor drive, and the three-phase motor it runs.

Both cabinets have DC on the reader's left and AC on the right, a window whose figures the game draws
(client/render/ConverterRenderer), and a lamp under it."""
from shapes import *

LAMPS = {'off': None, 'ready': ('#ffe2a0', '#f0a030'), 'on': ('#c8ffb0', '#3fc25a'), 'fault': ('#ffb090', '#e8402c')}


@skin
def none(c):
    pass


@skin
def knob_face(c):
    """A knob seen from the front, its pointer up."""
    bevel(c, BAKELITE, hi=6, lo=1.4)
    c.set(c.w // 2, 0, CREAM, 6)
    c.set(c.w // 2, 1, CREAM, 5)


def knob(b, x, y, size):
    b.box((x, y, 0), (x + size, y + size, 1), {'*': block(BAKELITE, base=4), 'north': block(BAKELITE, base=4.6) + knob_face()})


def cabinet(b, frame, panel, lamp, east, west, lamp_x=7, door=None):
    """The case, its door with window and lamp, louvres at the back."""
    b.box((0, 0, 0), (16, 1, 16), {'*': block(IRON, base=3.6), 'down': plate(IRON)})
    b.box((1, 1, 1), (15, 2, 15), block(frame, base=3.8))
    b.box((1, 2, 2), (15, 12, 15), {'*': block(panel), 'east': casing(frame, panel) + east, 'west': casing(frame, panel) + west,
          'south': casing(frame, panel) + vent(3, 3, 8, 3) + rivets(1, mat=ZINC)})
    b.box((1, 2, 1), (15, 13, 2), {'*': block(frame), 'north': casing(frame, panel, frame=1) + inset(2, 1, 10, 4, mat=BAKELITE, base=1) + (door or none())})
    b.ring((2, 7, 0), (14, 13, 1), (3, 8, 13, 12), {'*': block(frame), 'north': block(frame, base=5)}, corners=1)
    colours = LAMPS[lamp]
    skin_ = glow(*colours) if colours else block(LEAD, base=3)
    b.box((lamp_x, 4, 0.5), (lamp_x + 2, 6, 1), {'*': skin_}, solid=False, light=10 if colours else 0)
    b.box((0, 12, 1), (16, 13, 16), {'*': block(frame), 'up': casing(frame, IRON, grain='flat'), 'down': plate(IRON)})
    b.terminal(0, 4, 13, 'e', 'west', stem=0, base=0)


STRAIGHT = ['######', '......', '######']
WAVE = ['.##...', '####.#', '#.####', '...##.']
BOTH_WAYS = ['..#....', '.######', '..#....', '.......', '....#..', '######.', '....#..']


def mark(rows, x, y):
    return draw(x, y, rows, {'#': (CREAM, 6)})


def inverter():
    m = Machine('inverter')
    m.particle = 'create:block/copper_casing'
    for lamp in LAMPS:
        b = m.model('inverter' + ('' if lamp == 'off' else '_' + lamp), like='inverter')
        cabinet(b, COPPER, STEEL, lamp, mark(STRAIGHT, 3, 3), mark(WAVE, 3, 3))
        knob(b, 3, 3, 3), knob(b, 10, 3, 3)
        b.terminal(13, 16, 5, '+'), b.terminal(13, 16, 11, '-')
        b.terminal(3, 16, 5, '0'), b.terminal(3, 16, 11, '0')
        # the choke that makes sine waves of the switches' chopping, on its core
        b.box((5, 13, 3), (11, 14, 14), block(IRON, base=3.8))
        b.box((6, 14, 4), (10, 15, 13), {'*': block(IRON), 'up': plate(IRON)})
        for z in (5, 9):
            b.box((5, 14, z), (11, 16, z + 3), {'*': winding('v'), 'ew': winding('v', sides=False), 'up': winding('v', sides=False)})
    m.save()


@skin
def scale(c):
    """The marks round the speed knob: stop at the top, full speed at both ends."""
    for x, y in ((4, 9), (4, 7), (9, 7), (9, 9)):
        c.set(x, y, CREAM, 5.5)


def motor_drive():
    m = Machine('motor_drive')
    m.particle = 'create:block/brass_casing'
    for lamp in LAMPS:
        b = m.model('motor_drive' + ('' if lamp == 'off' else '_' + lamp), like='motor_drive')
        cabinet(b, BRASS, STEEL, lamp, mark(STRAIGHT, 3, 3), mark(BOTH_WAYS, 3, 2), lamp_x=11, door=scale())
        knob(b, 6, 3, 4)
        b.terminal(13, 16, 5, '+'), b.terminal(13, 16, 11, '-')
        for z, pole in ((3, '+'), (8, 'L2'), (13, 'L3')):
            b.terminal(3, 16, z, pole)
        # what cools the transistors: fins from front to back, and a fan that blows through them
        b.box((5, 13, 2), (11, 14, 15), block(IRON, base=3.4))
        for x in (5, 7, 9):
            b.box((x, 14, 2), (x + 1, 16, 10), {'*': block(ZINC, base=4.2), 'up': block(ZINC, base=5)})
        b.box((10.5, 14, 2), (11, 16, 10), {'*': block(ZINC, base=4.2), 'up': block(ZINC, base=5)})
        b.box((5, 14, 10), (11, 16, 15), {'*': block(BAKELITE), 'up': block(BAKELITE) + hole(1, 0, 4, 4, mat=IRON) + draw(1, 0, ['#..#', '.##.', '.##.', '#..#'], {'#': (ZINC, 4)})})
    m.save()


def three_phase_motor():
    m = Machine('three_phase_motor')
    m.particle = 'create:block/copper_casing'
    b = m.model('three_phase_motor')
    # broad feet, cast with the frame
    b.box((0, 0, 0), (16, 1, 16), block(IRON, base=3.6))
    for x0, x1 in ((0, 4), (12, 16)):
        b.box((x0, 1, 2), (x1, 3, 14), {'*': block(STEEL), 'up': plate(STEEL) + studs((1, 1), (2, 10)), 'ns': plate(STEEL)})
    b.box((4, 1, 3), (12, 4, 13), block(IRON, base=3))
    # cooling fins the length of the frame, between two copper end bells
    barrel(b, 8, 3, 12, ribs(ZINC, 'v', base=3.4), ribs(ZINC, 'h', base=3.4), plate(ZINC))
    bell(b, 1, 3, top=15, y0=2, x0=2, x1=14, mat=COPPER, panel=STEEL)
    cowl = casing(COPPER, IRON, grain='flat')
    b.ring((1, 1.02, 12), (15, 15, 15), (3, 3, 13, 13), {'*': block(COPPER), 'ns': cowl}, inner=dark(IRON, 1.4), corners=2)
    for y in (4, 6, 9, 11):
        b.box((3, y, 14), (13, y + 1, 15), block(IRON, base=5))
    b.box((7, 11, 14), (9, 13, 15), block(IRON, base=5)), b.box((7, 3, 14), (9, 5, 15), block(IRON, base=5))
    # the terminal box, and the three lines on it
    b.box((2, 15, 4), (14, 16, 11), block(COPPER, base=4))
    b.box((2, 16, 4), (14, 17, 11), {'*': block(IRON, base=4.4), 'up': plate(IRON), 'north': block(IRON)})
    for x, pole in ((12, '+'), (8, 'L2'), (4, 'L3')):
        b.terminal(x, 19, 7.5, pole, size=2, base=0)
    b.terminal(0, 1, 13, 'e', 'west', size=2, stem=0, base=0)
    # its fan, on the shaft behind the cowl
    r = m.model('three_phase_motor/rotor', parent=None)
    r.box((5, 6, 12), (11, 10, 14), {'up': turned(IRON, 'v'), 'down': turned(IRON, 'v'), 'ew': turned(IRON, 'h'), 'ns': plate(IRON)})
    r.box((6, 10, 12), (10, 11, 14), {'*': block(IRON), 'down': None})
    r.box((6, 5, 12), (10, 6, 14), {'*': block(IRON), 'up': None})
    for ang in (0, 45):
        rot = ('z', ang, (8, 8, 8)) if ang else None
        for f, t in (((7, 11, 12), (9, 13, 14)), ((7, 3, 12), (9, 5, 14)), ((3, 7, 12), (5, 9, 14)), ((11, 7, 12), (13, 9, 14))):
            r.box(f, t, block(ZINC), rot=rot)
    b.ref(r)
    m.save()


if __name__ == '__main__':
    from rotating import bell
    run(inverter, motor_drive, three_phase_motor)
