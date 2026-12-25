"""Dynamo, DC motor and induction motor: one block each, the shaft runs north-south through (8, 8)."""
from shapes import *


def rotor(m, name, com, arm, like=None):
    r = m.model(name, parent=None)
    for (z0, z1, rad, sk) in ((*com, 3, commutator), (*arm, 4, armature)):
        t = bar_skins(sk)
        end = turned(COPPER if rad == 3 else IRON, base=4) if rad == 3 else block(IRON, base=3.6)
        a = rad - 1
        r.box((8 - rad, 8 - a, z0), (8 + rad, 8 + a, z1), {**t, 'ns': end})
        r.box((8 - a, 8 + a, z0), (8 + a, 8 + rad, z1), {**t, 'ns': end, 'down': None})
        r.box((8 - a, 8 - rad, z0), (8 + a, 8 - a, z1), {**t, 'ns': end, 'up': None})
    return r


def bell(b, z0, z1, top=14, mat=ANDESITE, panel=SPRUCE, x0=2, x1=14, y0=3, shoulder=2, boss=IRON, front=True):
    """An end bell: a cased plate with cut shoulders, and a turned bearing boss a pixel proud of it round the bore."""
    face = casing(mat, panel)
    cut = top - shoulder
    b.ring((x0 - 1, y0, z0), (x1 + 1, cut, z1), (5, 5, 11, 11),
           {'*': block(mat), 'ns': part_open(face, x1 - x0 + 2, top - y0, 0, shoulder)}, corners=1)
    b.box((x0, cut, z0), (x1, top, z1), {'*': block(mat), 'ns': part_open(face, x1 - x0 + 2, top - y0, 1, 0), 'down': None})
    d0, d1 = (z0 - 1, z0) if front else (z1, z1 + 1)
    b.ring((4, 4, d0), (12, 12, d1), (5, 5, 11, 11), {'*': block(boss), 'ns': block(boss, base=4.8)}, corners=1, chamfer=1)


def part_open(sk, W, H, ox, oy):
    return part_of(sk, W, H, ox, oy, 7)


def dynamo():
    m = Machine('dynamo')
    m.particle = 'create:block/andesite_casing'
    b = m.model('dynamo')
    # bed, with a foot at each corner
    b.box((0, 0, 0), (16, 1, 16), block(IRON, base=3.6))
    b.box((1, 1, 1), (15, 3, 15), {'*': plate(IRON), 'sides': block(IRON, base=4.4)})
    for x in (0, 13):
        for z in (0, 13):
            b.box((x, 1, z), (x + 3, 2, z + 3), {'*': block(ANDESITE), 'up': block(ANDESITE) + studs((1, 1))})
    bell(b, 1, 3)
    bell(b, 13, 15, front=False)
    # field limbs: a coil between two iron flanges on each side
    for x0, x1 in ((0, 3), (13, 16)):
        b.box((x0, 3, 4), (x1, 4, 13), block(IRON, base=4.6))
        b.box((x0, 4, 5), (x1, 11, 12), {'sides': winding('h'), 'ends': None})
        b.box((x0, 11, 4), (x1, 12, 13), block(IRON, base=4.6))
    # yoke across the top
    b.box((0, 12, 4), (16, 14, 13), {'*': plate(ANDESITE) + rivets(2), 'sides': block(ANDESITE)})
    b.box((2, 14, 5), (14, 15, 12), {'*': block(ANDESITE), 'up': plate(ANDESITE) + label(3, 4, 6, 2, BRASS)})
    # brushes on the commutator
    for x0, x1 in ((3, 5), (11, 13)):
        b.box((x0, 7, 3), (x1, 9, 5), block(BRASS))
    # terminals
    b.box((3, 14, 0), (13, 16, 4), {'*': block(BAKELITE, base=4)})
    b.terminal(5.5, 18, 2.5, '+', collar=BAKELITE, base=0)
    b.terminal(10.5, 18, 2.5, '-', collar=BAKELITE, base=0)
    b.box((4, 15, 5), (12, 16, 8), block(BAKELITE))
    b.terminal(6, 17, 6.5, '+', size=2, stem=0, base=0)
    b.terminal(10, 17, 6.5, '-', size=2, stem=0, base=0)
    r = rotor(m, 'dynamo/rotor', (3, 5), (5, 12))
    b.ref(r)
    m.save()


def motor_bed(b, mat, h=2):
    b.box((0, 0, 0), (16, 1, 16), block(IRON, base=3.6))
    b.box((1, 1, 1), (15, h, 15), {'*': plate(IRON), 'sides': block(IRON, base=4.4)})
    for x in (0, 13):
        for z in (0, 13):
            b.box((x, 1, z), (x + 3, 2, z + 3), {'*': block(mat), 'up': block(mat) + studs((1, 1))})


def dc_motor():
    m = Machine('dc_motor')
    m.particle = 'create:block/andesite_casing'
    b = m.model('dc_motor')
    motor_bed(b, ANDESITE)
    bell(b, 1, 3, top=15, y0=2, x0=2, x1=14)
    bell(b, 13, 15, top=15, y0=2, x0=2, x1=14, front=False)
    # the finned barrel, banded in brass, open at the commutator end
    barrel(b, 7, 6, 13, ribs(ANDESITE, 'v'), ribs(ANDESITE, 'h'), casing(IRON, IRON) + hole(3, 3, 8, 8, mat=IRON))
    for x0, x1 in ((0, 1), (15, 16)):
        b.box((x0, 6, 7), (x1, 10, 12), {'*': block(BRASS), 'ew': block(BRASS, grain='flat') + label(0, 0, 5, 4)})
    b.box((3, 2, 6), (13, 4, 13), block(ANDESITE, base=4))
    for x0, x1 in ((3, 5), (11, 13)):
        b.box((x0, 7, 3), (x1, 9, 6), block(BRASS))
    for x0, x1 in ((2, 4), (12, 14)):  # tie bars across the opening
        b.box((x0, 12, 3), (x1, 13, 6), block(IRON, base=4.6))
        b.box((x0, 3, 3), (x1, 4, 6), block(IRON, base=4.6))
    b.box((3, 15, 5), (13, 16, 13), {'*': block(BAKELITE, base=4)})
    b.terminal(5.5, 18, 7.5, '+', base=0)
    b.terminal(10.5, 18, 7.5, '-', base=0)
    b.terminal(6, 17, 11, '+', size=2, stem=0, base=0)
    b.terminal(10, 17, 11, '-', size=2, stem=0, base=0)
    r = rotor(m, 'dc_motor/rotor', (3, 5), (5, 12))
    b.ref(r)
    m.save()


def induction_motor():
    m = Machine('induction_motor')
    m.particle = 'create:block/copper_casing'
    b = m.model('induction_motor')
    motor_bed(b, COPPER)
    bell(b, 1, 3, top=15, y0=2, x0=2, x1=14, mat=COPPER, panel=STEEL)
    barrel(b, 7, 3, 12, ribs(COPPER, 'v'), ribs(COPPER, 'h'), plate(COPPER))
    b.box((3, 2, 4), (13, 4, 11), block(IRON, base=4))
    # the fan's cowl at the back
    cowl = casing(COPPER, STEEL, grain='flat')
    b.ring((1, 2, 12), (15, 15, 15), (3, 3, 13, 13), {'*': block(COPPER), 'ns': cowl}, inner=dark(STEEL, 1.4), corners=2)
    for y in (5, 10):
        b.box((3, y, 14), (13, y + 1, 15), block(IRON, base=5))
    for x in (5, 10):
        b.box((x, 3, 14), (x + 1, 13, 15), block(IRON, base=5))
    b.box((4, 15, 4), (12, 17, 9), {'*': block(IRON, base=4.4), 'up': plate(IRON), 'ew': block(IRON) , 'north': block(IRON) + label(2, 0, 4, 2, BRASS)})
    b.terminal(5.5, 19, 6.5, '+', base=0)
    b.terminal(10.5, 19, 6.5, '-', base=0)
    r = m.model('induction_motor/rotor', parent=None)
    turnedv, turnedh = turned(ZINC, 'v'), turned(ZINC, 'h')
    r.box((5, 6, 12), (11, 10, 14), {'up': turned(IRON, 'v'), 'down': turned(IRON, 'v'), 'ew': turned(IRON, 'h'), 'ns': plate(IRON)})
    r.box((6, 10, 12), (10, 11, 14), {'*': block(IRON), 'down': None})
    r.box((6, 5, 12), (10, 6, 14), {'*': block(IRON), 'up': None})
    for ang in (0, 45):
        rot = ('z', ang, (8, 8, 8)) if ang else None
        r.box((7, 11, 12), (9, 13, 14), block(ZINC), rot=rot)
        r.box((7, 3, 12), (9, 5, 14), block(ZINC), rot=rot)
        r.box((3, 7, 12), (5, 9, 14), block(ZINC), rot=rot)
        r.box((11, 7, 12), (13, 9, 14), block(ZINC), rot=rot)
    b.ref(r)
    m.save()


def bedplate(b, mat, z1=32):
    """The bed of the machines that fill 3 x 3 x 2 blocks: a girder frame with a sunk deck."""
    b.box((-16, -16, 0), (32, -15, z1), block(mat, base=3.4))
    b.box((-15, -15, 1), (31, -13, z1 - 1), {'*': plate(mat) + rivets(3, every=8), 'sides': block(mat, base=4.4) + rivets(1, every=6, bottom=False)})
    feet(b, -16, 0, 32, z1, -15, mat, size=4)


def pedestal(b, mat, trim, z0, z1, top=13, cx=8):
    """A bearing pedestal: a flared foot, a pillar, and a split bearing with its cap bolted on."""
    b.box((cx - 8, -13, z0), (cx + 8, -10, z1), {'*': plate(mat), 'ns': block(mat) + rivets(1)})
    b.box((cx - 6, -10, z0), (cx + 6, -6, z1), {'*': block(mat), 'ends': plate(mat)})
    b.box((cx - 5, -6, z0), (cx + 5, 3, z1), {'*': block(mat), 'ns': casing(mat, mat) + label(3, 2, 4, 3, trim)})
    b.ring((cx - 5, 3, z0), (cx + 5, top, z1), (cx - 3, 5, cx + 3, 11), {'*': block(mat), 'ns': plate(mat) + rivets(1)}, corners=1)
    for x0 in (cx - 6, cx + 5):  # the cap's flange and nuts
        b.box((x0, 7, z0 + 1), (x0 + 1, 9, z1 - 1), block(trim))


def alternator():
    m = Machine('alternator')
    m.particle = 'create:block/copper_casing'
    b = m.model('alternator', parent=None)
    bedplate(b, IRON)
    # stator frame: finned copper segments between two rims, on two feet
    skin_out = ribs(COPPER, 'h', period=3)
    for z0, z1 in ((11, 14), (27, 30)):
        octagon(b, 20, 5, z0, z1, plate(COPPER) , block(COPPER, base=3), plate(COPPER) + rivets(1, every=7), sink=0.02)
    octagon(b, 19, 4, 14, 27, ribs(COPPER, 'h', period=2, ends=False), dark(IRON, 1.4), plate(COPPER), sink=0)
    for x0, x1 in ((-14, -5), (21, 30)):
        b.box((x0, -13, 11), (x1, -9, 30), {'*': plate(IRON), 'ns': plate(IRON) + rivets(1)})
        b.box((x0 + 2, -9, 12), (x1 - 2, -4, 29), {'*': plate(IRON), 'ew': casing(IRON, STEEL, frame=2)})
    # the stator winding's end turns, bulging out of both ends of the core
    octagon(b, 15, 3, 9, 13, winding('v'), winding('v'), winding('v'), sink=0.02, length=12)
    # back cover with its louvres and bearing
    barrel(b, 15, 28, 30, block(IRON), block(IRON), plate(IRON) + vents_round(15), step=3)
    barrel(b, 5, 30, 32, block(COPPER), block(COPPER), plate(COPPER) + rivets(3))
    pedestal(b, IRON, BRASS, 1, 6)
    # brush gear on the slip rings
    for x0, x1 in ((0, 4), (12, 16)):
        b.box((x0, 6, 6), (x1, 10, 9), {'*': block(BRASS), 'ends': plate(BRASS)})
    b.box((-1, -13, 6), (1, 11, 8), block(IRON)), b.box((15, -13, 6), (17, 11, 8), block(IRON))
    # maker's plates on the flanks
    for x0, x1 in ((-13, -11), (27, 29)):
        b.box((x0, 3, 15), (x1, 13, 26), {'*': block(BRASS), 'ew': plate(BRASS, grain='flat') + draw(3, 2, SINE, {'#': (BAKELITE, 2)}) + label(2, 6, 7, 3)})
    # terminal box
    b.box((1, 27, 16), (15, 29, 30), {'*': plate(IRON), 'sides': block(IRON), 'up': casing(COPPER, STEEL, grain='flat')})
    b.terminal(5.5, 32, 21.5, '+'), b.terminal(10.5, 32, 21.5, '-')
    b.terminal(6, 31, 27, '+', size=2, stem=0, base=1), b.terminal(10, 31, 27, '-', size=2, stem=0, base=1)
    # lifting eyes
    for x0 in (-3, 17):
        b.box((x0, 26, 12), (x0 + 2, 29, 13), block(IRON, base=5))
    r = m.model('alternator/rotor', parent=None)
    r.box((6, 6, 16), (10, 10, 31), {'*': block(ANDESITE)})
    barrel(r, 4, 6, 10, turned_rings(), turned_rings('h'), plate(BRASS))
    barrel(r, 7, 12, 27, ribs(IRON, 'h', period=3), ribs(IRON, 'v', period=3), plate(IRON) + rivets(3))
    for ang, side in spokes():
        radial(r, ang, side, 6, 10, 2, 13, 26, {'out': block(WIRE), 'face': winding('v' if side in 'tb' else 'h', sides=False), 'flank': winding('h' if side in 'tb' else 'v', sides=False)})
        radial(r, ang, side, 10, 12, 4, 12, 27, {'out': block(ZINC, base=3.6), 'in': dark(IRON, 2), 'face': block(ZINC, base=3.8), 'flank': block(ZINC, base=3)})
    b.ref(r)
    m.save()


SINE = ['.#...', '#.#.#', '...#.']


@skin
def turned_rings(c, axis='v'):
    """Three slip rings with fibre between them; the shaft runs along the canvas' height."""
    n = c.h if axis == 'v' else c.w
    for k in range(n):
        for i in range(c.w if axis == 'v' else c.h):
            x, y = (i, k) if axis == 'v' else (k, i)
            c.set(x, y, *((BRASS, 5.6 - (i % 3 == 2)) if k % 2 == 0 else (BAKELITE, 3)))


@skin
def vents_round(c, r):
    """Louvres in three groups round a round cover."""
    for y in range(4, c.h - 4, 2):
        for x in range(3, c.w - 3):
            dx, dy = x + 0.5 - r, y + 0.5 - r
            d = math.hypot(dx, dy)
            if 7 < d < r - 2 and abs(dx) > 2:
                c.set(x, y, IRON, 0.8)
                c.set(x, y + 1, IRON, 6)


@skin
def nameplate(c, lines, mat=BRASS):
    plate.paint(c, mat, grain='flat')
    y = (c.h - 6 * len(lines) + 1) // 2
    for s in lines:
        text.paint(c, (c.w - text_width(s) + 1) // 2, y, s, BAKELITE, 2)
        y += 6


def station_dynamo():
    m = Machine('station_dynamo')
    m.particle = 'create:block/industrial_iron_block'
    b = m.model('station_dynamo')
    bedplate(b, STEEL)
    # the yoke: a heavy cast ring with brass-bound rims
    for z0, z1 in ((9, 12), (26, 29)):
        octagon(b, 20, 4, z0, z1, plate(BRASS), block(BRASS, base=3), plate(BRASS) + rivets(1, every=7), sink=0.02)
    octagon(b, 19, 4, 12, 26, plate(IRON) + rivets(2, every=5), dark(IRON, 1.4), plate(IRON), sink=0)
    for x0, x1 in ((-14, -5), (21, 30)):
        b.box((x0, -13, 9), (x1, -9, 29), {'*': plate(STEEL), 'ns': plate(STEEL) + rivets(1)})
        b.box((x0 + 2, -9, 10), (x1 - 2, -4, 28), {'*': plate(STEEL), 'ew': casing(STEEL, IRON, frame=2)})
    # field poles: a coil and a shoe on each of the four mains, a thin interpole between them
    for ang, side in spokes():
        main = not ang
        face = winding('v' if side in 'tb' else 'h', sides=False)
        flank = winding('h' if side in 'tb' else 'v', sides=False)
        if main:
            radial(b, ang, side, 12, 16, 5, 10, 28, {'out': None, 'in': None, 'face': face, 'flank': flank})
            radial(b, ang, side, 10, 12, 4, 11, 27, {'out': block(IRON), 'in': dark(IRON, 1), 'face': block(IRON, base=4.6), 'flank': block(IRON)})
        else:
            radial(b, ang, side, 12, 16, 2, 12, 26, {'out': None, 'in': None, 'face': face, 'flank': flank})
            radial(b, ang, side, 11, 12, 1, 12, 26, {'out': None, 'in': dark(IRON, 1), 'face': block(IRON), 'flank': block(IRON)})
    pedestal(b, STEEL, BRASS, 1, 6)
    # brush rocker: brass holders at three and nine o'clock, on iron arms from the bed
    for x0, x1, a0, a1 in ((-1, 3, -2, 0), (13, 17, 16, 18)):
        b.box((x0, 5, 6), (x1, 11, 9), {'*': block(BRASS), 'ends': plate(BRASS)})
        b.box((a0, -13, 6), (a1, 12, 9), block(IRON))
    # back plate: a spider that carries the rear bearing
    barrel(b, 6, 29, 31, block(STEEL), block(STEEL), plate(STEEL) + rivets(4))
    arm = {'*': block(STEEL), 'ns': plate(STEEL) + rivets(2)}
    b.box((-12, 5, 29), (2, 11, 30), arm), b.box((14, 5, 29), (28, 11, 30), arm)
    b.box((5, 14, 29), (11, 28, 30), arm), b.box((5, -13, 29), (11, 2, 30), arm)
    # maker's plates
    for x0, x1 in ((-13, -11), (27, 29)):
        b.box((x0, 3, 14), (x1, 13, 25), {'*': block(BRASS), 'ew': plate(BRASS, grain='flat') + draw(3, 2, ['#####', '.....', '#.#.#'], {'#': (BAKELITE, 2)}) + label(2, 6, 7, 3)})
    # terminal board
    b.box((1, 27, 11), (15, 29, 22), {'*': plate(BAKELITE), 'sides': block(BAKELITE)})
    b.terminal(4.5, 32, 14.5, '+'), b.terminal(11.5, 32, 14.5, '-')
    b.terminal(5, 31, 19, '+', size=2, stem=0, base=1), b.terminal(11, 31, 19, '-', size=2, stem=0, base=1)
    for x0 in (-3, 17):
        b.box((x0, 26, 11), (x0 + 2, 29, 12), block(IRON, base=5))
    r = m.model('station_dynamo/rotor')
    r.box((6, 6, 16), (10, 10, 30), {'*': block(ANDESITE)})
    barrel(r, 5, 6, 11, commutator('v'), commutator('h'), plate(COPPER))
    barrel(r, 7, 11, 12, block(WIRE), block(WIRE), plate(WIRE) + rivets(3, mat=BRASS))
    barrel(r, 9, 12, 27, armature('v'), armature('h'), plate(IRON) + rivets(4))
    b.ref(r)
    m.save()


if __name__ == '__main__':
    run(dynamo, dc_motor, induction_motor, alternator, station_dynamo)
