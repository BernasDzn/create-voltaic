"""Knife switch, fuse box, relay, contactor, solenoid switch, breakers, surge arrester, voltage regulator, field controller."""
from shapes import *


def back_plate(b, x0, y0, x1, y1, mat=BRASS, panel=DARKWOOD):
    """The mounting plate of the wall gear: a framed panel two pixels deep, bolted at the corners."""
    b.box((x0, y0, 14), (x1, y1, 16), {'*': block(mat), 'north': casing(mat, panel, frame=1) + rivets(0, mat=ZINC), 'south': plate(panel)})


def side_posts(b, x0, x1, *rows):
    """Terminals leaving the plate sideways: rows of (y, polarity left, polarity right)."""
    for y, a, c in rows:
        b.terminal(x0 - 1, y, 14.5, a, 'west', stem=0, base=0)
        b.terminal(x1 + 1, y, 14.5, c, 'east', stem=0, base=0)


def round_coil(b, x0, y0, z0, x1, y1, z1, flange=BAKELITE, core=IRON):
    """An upright coil on a bobbin; `y0`..`y1` includes the two flanges."""
    b.box((x0, y0, z0), (x1, y0 + 1, z1), block(flange)), b.box((x0, y1 - 1, z0), (x1, y1, z1), block(flange))
    b.box((x0 + 1, y0 + 1, z0 + 1), (x1 - 1, y1 - 1, z1 - 1), {'sides': winding('h'), 'ends': None})


def knife_switch():
    m = Machine('knife_switch')
    m.particle = 'create:block/andesite_casing'
    b = m.model('knife_switch')
    b.box((2, 0, 0), (14, 2, 16), {'*': block(ANDESITE), 'up': casing(ANDESITE, STONE, frame=1, grain='flat') + tint(-1.4, 1, 1, 10, 14)})
    for x in (5, 11):
        for z0, z1, top in ((2, 5, 6), (11, 14, 6)):  # jaws in front, hinges behind
            b.box((x - 2, 2, z0), (x + 2, 3, z1), block(COPPER))
            b.box((x - 2, 3, z0), (x - 1, top, z1), block(COPPER)), b.box((x + 1, 3, z0), (x + 2, top, z1), block(COPPER))
    for z0, z1, z in ((0, 2, 1), (14, 16, 15)):
        b.box((3, 2, z0), (13, 3, z1), block(COPPER, base=4))
        b.terminal(8, 5, z, '0', size=2, base=0)
    k = m.model('knife_switch/blade')
    for x in (5, 11):
        k.box((x - 1, 3, 2), (x + 1, 6, 14), {'*': block(COPPER, base=5), 'ew': plate(COPPER, grain='flat')})
        k.box((x - 3, 4, 12), (x + 3, 5, 13), block(BRASS))
    k.box((3, 6, 3), (13, 8, 6), block(BAKELITE))
    k.box((7, 8, 4), (9, 10, 5), block(BRASS))
    k.box((5, 10, 3), (11, 12, 6), {'*': block(RED), 'ew': block(RED)})
    b.ref(k)
    m.save()


def fuse_box():
    m = Machine('fuse_box')
    m.particle = 'create:block/andesite_casing'
    for name in ('fuse_box', 'fuse_box_blown'):
        b = m.model(name, like='fuse_box')
        wood = casing(ANDESITE, SPRUCE)
        b.box((1, 2, 8), (15, 14, 16), {'*': wood, 'ends': wood, 'north': dark(IRON, 1)})
        b.ring((1, 2, 5), (15, 14, 8), (3, 5, 13, 11), {'*': block(ANDESITE), 'north': plate(ANDESITE) + rivets(1, mat=ZINC)}, inner=block(ANDESITE, base=3))
        blown = name.endswith('blown')
        for x0, x1 in ((3, 5), (11, 13)):
            b.box((x0, 6, 5), (x1, 10, 9), {'*': block(BRASS), 'north': turned(BRASS, 'h')})
        paper = turned(CREAM, 'h', base=4.8)
        paper += band(2, 2, RED if not blown else BAKELITE, axis='v')
        if blown:
            paper += draw(1, 0, ['.##.#.', '######', '.#####', '..##..'], {'#': (BAKELITE, 0.6)}) + draw(2, 1, ['r..', '.r.'], {'r': '#ff9a3c'})
        b.box((5, 6, 5.5), (11, 10, 8.5), {'*': paper, 'up': block(CREAM), 'down': block(CREAM)})
        for y in (3, 10):
            b.box((0, y, 5), (1, y + 3, 7), block(IRON))
        b.box((13, 7, 4), (15, 9, 5), block(BRASS))
        b.terminal(8, 16, 11.5, '0', stem=0, base=1, collar=BAKELITE), b.terminal(8, 0, 11.5, '0', 'down', stem=0, base=1, collar=BAKELITE)
    m.save()


def relay():
    m = Machine('relay')
    m.particle = 'create:block/brass_casing'
    for name in ('relay', 'relay_on'):
        b = m.model(name, like='relay')
        back_plate(b, 2, 1, 14, 15)
        b.box((5, 2, 12), (11, 10, 14), block(IRON))  # yoke
        b.box((5, 2, 7), (11, 3, 12), block(IRON))
        round_coil(b, 5, 3, 7, 11, 9, 13)
        for x0, x1, s0, s1 in ((3, 5, 2, 5), (11, 13, 11, 14)):  # fixed contacts and their straps
            b.box((x0, 8, 7), (x1, 10, 14), {'*': block(COPPER), 'up': block(COPPER) + draw(0, 0, ['##', '##'], {'#': (ZINC, 6)})})
            b.box((s0, 10, 13), (s1, 14, 14), block(COPPER))
        rot = None if name.endswith('on') else ('x', 22.5, (8, 10, 13))
        b.box((6, 9.5, 7), (10, 11.5, 13), {'*': block(IRON, base=5), 'up': plate(IRON)}, rot=rot)
        b.box((3, 10, 6), (13, 12, 8), block(COPPER, base=5), rot=rot)
        b.box((7, 11.5, 8), (9, 12.5, 10), block(BRASS), rot=rot)
        side_posts(b, 2, 14, (3.5, '+', '-'), (12.5, '0', '0'))
    m.save()


@skin
def chute(c):
    """Arc chute: bakelite barriers with the dark between them."""
    for y in range(c.h):
        for x in range(c.w):
            c.set(x, y, BAKELITE, (5.4 if y == 0 else 4.4) if x % 2 == 0 else 0.8)
    for x in range(c.w):
        c.set(x, c.h - 1, BAKELITE, 2)


def contactor():
    m = Machine('contactor')
    m.particle = 'create:block/brass_casing'
    for name in ('contactor', 'contactor_on'):
        b = m.model(name, like='contactor')
        d = 1.5 if name.endswith('on') else 0  # how far the armature is drawn in
        back_plate(b, 1, 0, 15, 16)
        b.box((3, 1, 9), (4, 10, 14), {'*': block(IRON), 'ew': plate(IRON) + rivets(1)}), b.box((12, 1, 9), (13, 10, 14), {'*': block(IRON), 'ew': plate(IRON) + rivets(1)})
        b.box((4, 1, 8), (12, 2, 14), block(BAKELITE)), b.box((4, 9, 8), (12, 10, 14), block(BAKELITE))
        b.box((4, 2, 9), (12, 9, 14), {'*': winding('h'), 'ew': None})
        # fixed contacts under the chute, strapped to the line and load posts
        for x0, x1, s0, s1 in ((2, 6, 1, 4), (10, 14, 12, 15)):
            b.box((x0, 10, 9), (x1, 11, 14), block(COPPER))
            b.box((s0, 11, 12), (s1, 12, 14), block(COPPER))
        b.box((2, 12, 5), (14, 16, 12), {'*': block(BAKELITE), 'north': chute(), 'up': plate(BAKELITE) + rivets(1, mat=BRASS)})
        b.box((4, 12, 12), (12, 15, 14), block(IRON))
        # the armature with its crossbar and moving contacts
        z = 5 + d
        b.box((4, 2, z), (12, 9, z + 2), {'*': block(IRON), 'north': plate(IRON, base=4.6) + rivets(1, mat=ZINC) + label(2, 2, 4, 3)})
        b.box((2, 9, z), (14, 11, z + 2), block(BAKELITE))
        for x0 in (3, 10):
            b.box((x0, 9.5, z + 2), (x0 + 3, 10.5, z + 3), block(COPPER, base=5))
        side_posts(b, 1, 15, (2.5, '+', '-'), (13.5, '0', '0'))
    m.save()


def solenoid_switch():
    m = Machine('solenoid_switch')
    m.particle = 'create:block/brass_casing'
    for name in ('solenoid_switch', 'solenoid_switch_on'):
        b = m.model(name, like='solenoid_switch')
        on = name.endswith('on')
        back_plate(b, 3, 2, 13, 14)
        round_coil(b, 5, 3, 8, 11, 8, 14, flange=IRON)
        b.box((4, 3, 10), (5, 8, 14), block(IRON)), b.box((11, 3, 10), (12, 8, 14), block(IRON))
        for x0, x1 in ((3, 6), (10, 13)):  # fixed contacts
            b.box((x0, 9, 9), (x1, 11, 14), {'*': block(COPPER), 'up': block(COPPER) + draw(1, 1, ['#', '#'], {'#': (ZINC, 6)})})
        dy = 0 if on else 1.5
        b.box((7, 8, 10), (9, 11 + dy, 12), {'*': turned(ZINC, 'v'), 'ends': block(ZINC)})
        b.box((4, 11 + dy, 9), (12, 12 + dy, 13), block(COPPER, base=5))
        b.box((7, 12 + dy, 10), (9, 13 + dy, 12), block(BAKELITE))
        b.terminal(8, 16, 14.5, '0', stem=1, base=0), b.terminal(8, 0, 14.5, '0', 'down', stem=1, base=0)
    m.save()


def flag(state):
    """A flag window: green while the breaker is open and safe, red while it's live."""
    mat = GREEN if state else RED
    return draw(0, 0, ['ab', 'ab'], {'a': (mat, 6), 'b': (mat, 4)}, lit=True)


def circuit_breaker():
    m = Machine('circuit_breaker')
    m.particle = 'create:block/brass_casing'

    for name in ('circuit_breaker', 'circuit_breaker_tripped'):
        b = m.model(name, like='circuit_breaker')
        back_plate(b, 1, 0, 15, 16)
        face = casing(BRASS, IRON)
        trip = name.endswith('tripped')
        look = casing(BRASS, IRON) + inset(3, 3, 1, 3, mat=AMBER if trip else GREEN, grain='flat', base=6.4) + studs((9, 7), (2, 7)) + label(8, 3, 2, 3)
        b.box((2, 2, 6), (14, 11, 14), {'*': plate(IRON), 'north': look, 'ew': casing(BRASS, IRON) + vent(3, 3, 3, 2, mat=IRON)})
        b.box((6, 3, 5), (10, 7, 6), {'*': block(IRON), 'north': block(IRON, base=5)})  # the lever's bearing
        for x0 in (3, 9):  # an arc chute over each pole
            b.box((x0, 11, 6), (x0 + 4, 15, 11), {'*': block(BAKELITE), 'north': chute(), 'south': block(BAKELITE)})
        b.box((3, 11, 11), (13, 14, 14), block(COPPER))
        b.box((6, 14, 11), (10, 15, 14), block(COPPER))
        b.box((5, 1, 9), (11, 2, 14), block(COPPER))
        # trip coil on the right-hand flank, oil dashpot on the left
        b.box((14, 3, 8), (16, 4, 12), block(BAKELITE)), b.box((14, 8, 8), (16, 9, 12), block(BAKELITE))
        b.box((14, 4, 8), (16, 8, 12), {'*': winding('h'), 'ends': None})
        b.box((0, 3, 8), (2, 8, 11), {'*': turned(BRASS, 'v', bands=(1,)), 'ends': block(BRASS)}), b.box((0.5, 8, 9), (1.5, 10, 10), block(ZINC))
        b.terminal(8, 16, 12.5, '0', stem=0, base=0), b.terminal(8, 0, 10.5, '0', 'down', stem=0, base=0)
    k = m.model('circuit_breaker/lever')
    k.box((6.5, 4, 3), (9.5, 6, 5), {'*': block(BRASS), 'ew': plate(BRASS)})
    k.box((7, 6, 3), (9, 11, 5), {'*': block(IRON, base=5)})
    k.box((6.5, 11, 2.5), (9.5, 16, 5.5), {'*': block(RED), 'sides': turned(RED, 'v', base=4.4) + tint(-1.2, 0, 4, 3, 1), 'up': block(RED, base=5)})
    m.models[0].ref(k), m.models[1].ref(k)
    m.save()


def earth_leakage_breaker():
    m = Machine('earth_leakage_breaker')
    m.particle = 'create:block/brass_casing'
    for name, up, col in (('earth_leakage_breaker', True, RED), ('earth_leakage_breaker_open', False, GREEN), ('earth_leakage_breaker_tripped', False, AMBER)):
        b = m.model(name, like='earth_leakage_breaker')
        back_plate(b, 1, 0, 15, 16)
        look = casing(BRASS, PORCELAIN, grain='flat') + tint(0.8, 2, 2, 8, 7) + inset(3, 3, 3, 2, mat=col, grain='flat', base=6) + label(8, 2, 2, 3)
        b.box((2, 2, 7), (14, 13, 14), {'*': plate(BRASS), 'north': look, 'ew': casing(BRASS, DARKWOOD) + vent(2, 4, 3, 2, mat=DARKWOOD)})
        # the balance core: both lines run through one iron ring
        b.box((3, 13, 9), (13, 15, 14), {'*': winding('v'), 'ends': casing(WIRE, IRON, frame=1), 'ew': winding('v')})
        for x0 in (4, 9):
            b.box((x0 + 0.5, 15, 11), (x0 + 2.5, 15.5, 13), block(COPPER))
            b.box((x0, 1, 11), (x0 + 3, 2, 14), block(COPPER))
        for x, pol in ((5.5, '+'), (10.5, '-')):
            b.terminal(x, 16, 12.5, pol, stem=0, base=0), b.terminal(x, 0, 12.5, pol, 'down', stem=0, base=0)
        # test button and toggle
        b.box((9, 3, 6), (12, 6, 7), block(BRASS)), b.box((9.5, 3.5, 5), (11.5, 5.5, 6), block(RED, base=5))
        b.box((3, 3, 6), (7, 8, 7), {'*': block(BAKELITE), 'north': block(BAKELITE) + hole(1, 1, 2, 3, mat=BAKELITE)})
        y = 5.5 if up else 2.5
        b.box((4, y, 4), (6, y + 3, 7), block(BAKELITE, base=5))
    m.save()


@skin
def tally(c, spent=False):
    """The surge counter behind its window: three white wheels (the renderer sets the figures on them), or red ones once a stack has gone."""
    surface(c, BAKELITE, base=3)
    bevel(c, BAKELITE, hi=5, lo=1.4)
    for k in range(3):
        for y in range(6):
            for x in range(5):
                c.set(2 + 6 * k + x, 1 + y, *((RED, 5 - 0.35 * y) if spent else (CREAM, 6.4 - abs(y - 2.5) * 0.7)))


def surge_arrester():
    """Two stacks of discs in ribbed porcelain, one for each wire, on an iron base with the counter in it."""
    m = Machine('surge_arrester')
    m.particle = 'create:block/industrial_iron_block'
    for name in ('surge_arrester', 'surge_arrester_spent'):
        spent = name.endswith('spent')
        b = m.model(name, like='surge_arrester')
        back_plate(b, 1, 0, 15, 16, mat=IRON, panel=ANDESITE)
        front = casing(IRON, IRON, frame=1) + studs((1, 1), (10, 1), (1, 4), (10, 4))
        b.box((2, 0, 6), (14, 6, 14), {'*': plate(IRON), 'north': front, 'ew': plate(IRON) + rivets(1)})
        b.box((3, 1, 5.5), (13, 5, 6), {'*': block(BRASS), 'north': tally(spent)}, density=2)
        for x in (5, 11):
            b.box((x - 1.5, 6, 8.5), (x + 1.5, 14, 11.5), {'sides': turned(PORCELAIN, 'v', base=4.4), 'ends': None})
            for y in (6, 8, 10, 12):
                r = 2.5 if y % 4 == 0 else 2
                sk = {'*': block(PORCELAIN, base=5), 'down': flat(PORCELAIN, 2.2)}
                if spent and x == 5 and y in (8, 10):
                    soot = tint(-1.6, 1, 0, 3, 1)
                    sk = {'*': block(PORCELAIN, base=2.6) + soot, 'down': flat(PORCELAIN, 1)}
                b.box((x - r, y, 10 - r), (x + r, y + 1, 10 + r), sk)
            b.box((x - 2, 14, 8), (x + 2, 15, 12), {'*': block(COPPER)})
        # a strap holds the stacks to the plate
        b.box((3, 11, 12), (13, 12, 14), block(BRASS))
        b.terminal(5, 16, 10, '+', stem=0, base=0), b.terminal(11, 16, 10, '-', stem=0, base=0)
        b.terminal(1, 3, 10, 'e', 'west', stem=0, base=0)
    m.save()


def voltage_regulator():
    m = Machine('voltage_regulator')
    m.particle = 'create:block/brass_casing'
    b = m.model('voltage_regulator')
    back_plate(b, 2, 1, 14, 15)
    # the carbon pile between porcelain ends in its iron frame

    @skin
    def carbon(c):
        for y in range(c.h):
            for x in range(c.w):
                u = (x + 0.5) / c.w
                c.set(x, y, RUBBER, (5 if y % 2 == 0 else 1.6) + 1.6 * (math.cos(math.pi * (u - 0.35) * 1.3) - 0.6))
    b.box((3, 2, 8), (7, 3, 14), block(PORCELAIN)), b.box((3, 10, 8), (7, 11, 14), block(PORCELAIN))
    b.box((3, 3, 9), (7, 10, 13), {'*': carbon(), 'ends': None})
    b.box((3, 3, 13), (7, 10, 14), block(IRON))
    round_coil(b, 8, 3, 8, 13, 9, 13)
    b.box((9, 9, 9), (12, 11, 12), {'*': turned(ZINC, 'v'), 'ends': block(ZINC)})  # plunger
    b.box((8, 2, 8), (13, 3, 14), block(IRON)), b.box((8, 3, 13), (13, 10, 14), block(IRON))
    # the lever the two of them fight over, its pivot, and the setting screw
    b.box((3, 11, 9), (13, 13, 12), {'*': block(IRON, base=5), 'north': block(IRON, base=5) + studs((1, 0))})
    b.box((7, 10, 8), (8, 14, 14), block(BRASS))
    b.box((9, 11, 7), (11, 13, 9), {'*': block(BRASS), 'north': block(BRASS, base=5) + draw(0, 0, ['#'], {'#': (BAKELITE, 1)})})
    side_posts(b, 2, 14, (3.5, '+', '-'), (12.5, '0', '0'))
    m.save()


def field_controller():
    m = Machine('field_controller')
    m.particle = 'create:block/industrial_iron_block'
    for k in range(5):
        b = m.model(f'field_controller_{k}', like='field_controller_0')
        b.box((2, 0, 3), (14, 2, 13), {'*': plate(IRON) + rivets(1), 'sides': block(IRON)})
        # a cast drum case with a rounded front, bound in brass
        door = casing(IRON, IRON, frame=1) + label(2, 2, 4, 3) + vent(2, 7, 4, 2, mat=IRON)
        b.box((3, 2, 5), (13, 12, 12), {'*': plate(IRON), 'ew': plate(IRON) + rivets(1)})
        b.box((4, 2, 4), (12, 12, 5), {'*': plate(IRON), 'north': door})
        for y in (3, 10):
            b.box((3, y, 4), (4, y + 1, 5), block(BRASS)), b.box((12, y, 4), (13, y + 1, 5), block(BRASS))
        b.box((2, 12, 3), (14, 14, 13), {'*': block(BRASS), 'up': plate(BRASS, grain='flat') + notches()})
        b.box((6.5, 14, 6.5), (9.5, 15, 9.5), block(BRASS))
        angle = -45 + 22.5 * k
        rot = ('y', angle, (8, 14, 8)) if angle else None
        b.box((7, 15, 3), (9, 16, 10), block(BRASS, base=5), rot=rot)
        b.box((7, 16, 3), (9, 19, 5), {'*': turned(SPRUCE, 'v', base=4.6), 'ends': block(SPRUCE, base=5)}, rot=rot)
        b.box((4, 3, 12), (12, 11, 13), plate(BAKELITE))
        for y in (9, 5):
            b.terminal(6, y, 15, '+', 'south', stem=1, base=0), b.terminal(10, y, 15, '-', 'south', stem=1, base=0)
    m.save()


@skin
def notches(c):
    """Five notches in an arc round the spindle, on the front half of the 12 by 10 lid."""
    for x, y in ((2, 3), (3, 2), (5, 1), (6, 1), (8, 2), (9, 3)):
        c.set(x, y, BAKELITE, 1.5)


ALL = (knife_switch, fuse_box, relay, contactor, solenoid_switch, circuit_breaker, earth_leakage_breaker, surge_arrester, voltage_regulator, field_controller)
if __name__ == '__main__':
    run(*ALL)
