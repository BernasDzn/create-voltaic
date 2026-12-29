"""The PCB workshop: tables, bench, router, exposure unit, test fixture, and the machines only old worlds hold."""
from shapes import *


@skin
def lines(c, rows, mat, tone):
    """Horizontal runs: (x, y, length)."""
    for x, y, n in rows:
        for i in range(n):
            c.set(x + i, y, mat, tone)


@skin
def drawing(c):
    """A sheet of paper with a circuit half drawn on it."""
    surface(c, PAPER, base=5, grain='flat')
    bevel(c, PAPER, hi=6.6, lo=3)
    pts = draw(2, 2, ['bbbb..bbbb', 'b..b..b..b', 'b..bbbb..b', 'b........b', 'bbb.rr.bbb', '..b.rr.b..', '..b....b..', '..bbbbbb..'],
               {'b': (BLUE, 4.6), 'r': (RED, 4.6)})
    pts(c)


@skin
def copper_art(c):
    """The same sheet as a finished board."""
    surface(c, GREEN, base=3.6, grain='flat')
    bevel(c, GREEN, hi=5.4, lo=1.6)
    draw(2, 2, ['cccc..cccc', 'c..c..c..c', 'c..cccc..c', 'g........g', 'ccc.kk.ccc', '..c.kk.c..', '..c....c..', '..cccccc..'],
         {'c': (COPPER, 5.4), 'g': (BRASS, 6.6), 'k': (BAKELITE, 1)})(c)


def table(name, frame_mat, panel, sheet, knob):
    m = Machine(name)
    m.particle = 'create:block/brass_casing' if name == 'drafting_table' else 'minecraft:block/obsidian'
    b = m.model(name)
    b.box((1, 0, 4), (15, 9, 15), {'*': casing(frame_mat, panel), 'north': drawers(frame_mat, panel, knob, 2), 'south': casing(frame_mat, panel)})
    for x in (0, 13):
        b.box((x, 0, 1), (x + 3, 9, 4), {'*': block(frame_mat), 'sides': block(frame_mat)})
    b.box((0, 9, 0), (16, 11, 16), {'*': block(frame_mat), 'up': plate(panel, grain='v'), 'down': plate(frame_mat)})
    rot = ('x', -22.5, (8, 11, 1))
    b.box((3, 11, 10), (13, 14, 15), {'*': block(frame_mat)})
    b.box((1, 11, 1), (15, 13, 16), {'*': block(frame_mat), 'up': board_face(frame_mat, sheet)}, rot=rot)
    b.box((1, 13, 1), (15, 14, 2), block(BRASS), rot=rot)
    b.box((0, 13, 8), (16, 14, 10), {'*': block(BRASS), 'up': block(BRASS) + ticks()}, rot=rot)
    b.box((4, 14, 1), (9, 15, 2), {'*': block(AMBER), 'west': block(PAPER), 'east': block(RED)}, rot=rot)
    m.save()


@skin
def ticks(c):
    for x in range(2, c.w - 1, 2):
        c.set(x, 1, BAKELITE, 2)


@skin
def board_face(c, frame_mat, sheet):
    block.paint(c, frame_mat)
    x, y, w, h = 1, 1, c.w - 2, c.h - 2
    q = Canvas(w, h, 3, 'up')
    sheet(q)
    for k in ('m', 't', 'raw', 'lit'):
        getattr(c, k)[y:y + h, x:x + w] = getattr(q, k)


@skin
def drawers(c, frame_mat, panel, knob, n):
    """A chest's front: `n` drawers, each with a pull."""
    casing.paint(c, frame_mat, panel, frame=1)
    h = (c.h - 2) // n
    for k in range(n):
        y = 1 + k * h
        surface(c, panel, 1, y, c.w - 2, h, base=4.4, grain='h')
        bevel(c, panel, 1, y, c.w - 2, h, hi=6, lo=1.6)
        for i in range(3):
            c.set(c.w // 2 - 2 + i, y + h // 2, knob, 6.4 - i)
            c.add(c.w // 2 - 2 + i, y + h // 2 + 1, -1)


def drafting_table():
    table('drafting_table', SPRUCE, SPRUCE, drawing(), BRASS)


def creative_pcb_table():
    table('creative_pcb_table', VIOLET, VOID, copper_art(), BRASS)


# ----------------------------------------------------------------------------------- assembly bench
@skin
def bins(c):
    """Compartments with resistors, capacitors, chips and lamps in them."""
    c.rect(0, 0, c.w, c.h, BAKELITE, 1.4)
    kinds = ((CREAM, RED), (BLUE, ZINC), (BAKELITE, ZINC), (AMBER, COPPER), (GREEN, BRASS), (RED, ZINC))
    k = 0
    for y in range(0, c.h, 2):
        for x in range(c.w):
            if x % 3 == 2:
                c.set(x, y, BRASS, 5), c.set(x, y + 1, BRASS, 3.6)
            else:
                a, d = kinds[(x // 3 + y) % len(kinds)]
                c.set(x, y, a, 5 if x % 3 == 0 else 4), c.set(x, y + 1, d if x % 3 == 0 else a, 4)


def back_posts(b, y=4, x0=5.5, x1=10.5):
    b.terminal(x0, y, 16, '+', 'south', base=0), b.terminal(x1, y, 16, '-', 'south', base=0)


def assembly_bench():
    m = Machine('assembly_bench')
    m.particle = 'create:block/brass_casing'
    b = m.model('assembly_bench')
    for x in (0, 13):
        for z in (0, 11):
            b.box((x, 0, z), (x + 3, 9, z + 3), block(SPRUCE))
    b.box((8, 1, 2), (15, 9, 13), {'*': plate(SPRUCE), 'north': drawers(BRASS, SPRUCE, BRASS, 2)})
    b.box((1, 1, 1), (8, 3, 13), {'*': block(SPRUCE), 'up': plate(SPRUCE)})
    b.box((2, 3, 5), (7, 6, 11), {'*': casing(BRASS, BAKELITE, frame=1)})
    b.box((2, 1, 13), (14, 8, 14), {'*': block(BAKELITE), 'south': plate(BAKELITE)})
    b.box((0, 9, 0), (16, 11, 16), {'*': block(SPRUCE), 'sides': block(SPRUCE), 'up': plate(SPRUCE, grain='h') + rivets(1, mat=BRASS)})
    # the jig the board lies in, the parts tray, the solder pot, the iron in its rest
    b.box((4, 11, 1), (12, 12, 9), {'*': block(IRON), 'up': plate(IRON)})
    b.box((4, 12, 3), (5, 13, 7), block(BRASS)), b.box((11, 12, 3), (12, 13, 7), block(BRASS))
    b.ring((0, 11, 10), (9, 13, 16), (1, 11, 8, 15), {'*': block(BRASS, base=4.8)}, axis='y', inner=block(BRASS, base=3))
    b.box((1, 11, 11), (8, 12, 15), {'up': bins()})
    b.box((10, 11, 10), (15, 12, 15), block(BAKELITE))
    b.ring((10, 12, 10), (15, 15, 15), (11, 11, 14, 14), {'*': block(IRON, base=4.8)}, axis='y', inner=dark(IRON, 1))
    b.box((11, 12, 11), (14, 14, 14), {'up': block(ZINC, base=6)})
    b.box((1, 11, 2), (3, 12, 3), block(BRASS)), b.box((1, 11, 7), (3, 12, 8), block(BRASS))
    b.box((1, 12, 5), (3, 14, 10), {'*': block(RED), 'ns': block(RED)}), b.box((1.5, 12.5, 1), (2.5, 13.5, 5), block(ZINC))
    back_posts(b, 4)
    m.save()


# --------------------------------------------------------------------------------------- CNC router
@skin
def slots(c):
    """A machine bed with T-slots."""
    plate.paint(c, STEEL, 4.6, 'v')
    for x in range(2, c.w - 2, 3):
        for y in range(1, c.h - 1):
            c.set(x, y, STEEL, 1), c.set(x + 1, y, STEEL, 6)


def cnc_router():
    m = Machine('cnc_router')
    m.particle = 'create:block/brass_casing'
    b, gantry, spindle, shaft = (m.model(n) for n in ('cnc_router', 'cnc_router_gantry', 'cnc_router_spindle', 'cnc_router_shaft'))
    b.box((0, 0, 0), (16, 2, 16), {'*': block(IRON), 'ends': plate(IRON)})
    b.box((2, 2, 1), (14, 8, 14), {'north': casing(BRASS, DARKWOOD, frame=1) + label(2, 2, 5, 3)})
    b.box((2, 7, 1), (14, 9, 14), {'*': block(STEEL), 'up': slots()})
    for x in (0, 14):  # side walls with the ways the gantry runs on
        out = 'west' if x == 0 else 'east'
        b.box((x, 2, 0), (x + 2, 10, 16), {'*': block(BRASS), out: casing(BRASS, DARKWOOD) + vent(4, 3, 8, 1, mat=DARKWOOD)})
        b.box((x + (0 if x else 1), 10, 0), (x + (1 if x else 2), 11, 16), {'*': block(ZINC)})
        b.box((x + (1 if x else 0), 10, 0), (x + (2 if x else 1), 11, 16), {'*': block(BRASS)})
    b.box((3, 4, 0), (5, 6, 1), block(RED))
    # the drive case at the back, open for the shaft
    b.ring((2, 2, 14), (14, 13, 16), (5, 5, 11, 11), {'*': block(BRASS), 'south': plate(BRASS) + rivets(1, mat=ZINC), 'north': plate(BRASS)}, axis='z', corners=1)
    b.box((5, 5, 14), (11, 11, 14.1), {'south': dark(IRON, 0.5)}, solid=False)
    for x in (0, 14):
        gantry.box((x, 11, 9), (x + 2, 16, 12), {'*': block(IRON, base=4.8), 'ew': block(IRON, base=4.8) + studs((1, 1), (1, 3))})
    gantry.box((2, 12, 9), (14, 16, 12), {'*': block(IRON, base=4.8), 'north': block(IRON, base=4.8) + band(1, 1, ZINC, axis='h')})
    spindle.box((6, 11, 5), (10, 16, 9), {'*': block(BRASS), 'north': plate(BRASS, open='') + vent(1, 1, 2, 1, mat=BAKELITE), 'up': block(BRASS) + studs((1, 1))})
    spindle.box((7, 10, 6), (9, 11, 8), block(IRON)), spindle.box((7.5, 9.5, 6.5), (8.5, 10, 7.5), block(ZINC))
    shaft.box((6, 6, 13), (10, 10, 16), {'sides': fins(ANDESITE, 'v'), 'ends': fins(ANDESITE, 'v'), 'ns': block(ANDESITE) + studs()})
    item = m.model('item/cnc_router', like='cnc_router')
    item.boxes = b.boxes + gantry.boxes + spindle.boxes + shaft.boxes
    gantry.ref(spindle), spindle.ref(gantry), b.ref()
    m.save()


# ------------------------------------------------------------------------------------- UV exposure
@skin
def tubes(c, on):
    """The lamps seen through the glass: four tubes over a reflector."""
    c.rect(0, 0, c.w, c.h, ZINC, 3)
    for y in range(c.h):
        k = y % 3
        for x in range(c.w):
            end = x in (0, c.w - 1)
            if k == 2:
                c.set(x, y, ZINC, 2)
            elif end:
                c.set(x, y, BAKELITE, 3)
            elif on:
                c.color(x, y, (238, 224, 255) if k == 0 else (178, 120, 255))
                c.lit[y, x] = True
            else:
                c.set(x, y, VIOLET, 7 if k == 0 else 5)


def uv_exposure_unit():
    m = Machine('uv_exposure_unit')
    m.particle = 'create:block/brass_casing'
    for tail in ('', '_on', '_open'):
        b = m.model('uv_exposure_unit' + tail, like='uv_exposure_unit', layer='translucent')
        on = tail == '_on'
        case = casing(BRASS, DARKWOOD, frame=1)
        b.box((0, 0, 0), (16, 1, 16), {'*': block(IRON), 'down': plate(IRON)})
        b.ring((0, 1, 0), (16, 6, 14), (2, 2, 14, 12), {'*': case, 'up': plate(BRASS)}, axis='y', inner=dark(ZINC, 3))
        b.box((2, 1, 2), (14, 3, 12), {'up': tubes(on)}, light=15 if on else 0)
        b.box((2, 4, 2), (14, 5, 12), {'up': glass('#c79bff' if on else '#cfe8ea', body=0.45 if on else 0.2)}, solid=False, light=12 if on else 0)
        # timer, switch and pilot lamp on the front
        b.box((10, 2, -1), (13, 5, 0), {'*': block(BRASS), 'north': block(CREAM, base=5) + studs((1, 0), mat=BAKELITE) + draw(1, 1, ['r'], {'r': (RED, 4)})})
        b.box((6, 3, -1), (8, 5, 0), {'*': block(BAKELITE), 'north': lens(LIT_VIOLET, 5.8) if on else block(VIOLET, base=2.4)}, light=12 if on else 0)
        b.box((3, 2, -1), (4, 4, 0), block(RED))
        rot = ('x', 45, (8, 6, 14)) if tail == '_open' else None
        b.ring((0, 6, 0), (16, 8, 14), (2, 2, 14, 12), {'*': block(BRASS), 'up': plate(BRASS) + rivets(1, mat=ZINC)}, axis='y', inner=block(BRASS, base=3), rot=rot)
        b.box((2, 7, 2), (14, 7.5, 12), {'ends': glass('#c79bff' if on else '#cfe8ea', body=0.35)}, solid=False, rot=rot)
        b.box((6, 7, -1), (10, 8, 0), block(BAKELITE), rot=rot)
        b.box((3, 1, 14), (13, 6, 14.01), {'south': plate(BAKELITE)}, solid=False)
        b.terminal(5.5, 3, 16, '+', 'south', base=0), b.terminal(10.5, 3, 16, '-', 'south', base=0)
    m.save()


# ------------------------------------------------------------------------------------- test fixture
@skin
def nails(c):
    plate.paint(c, BAKELITE, 4)
    for y in range(2, c.h - 2, 2):
        for x in range(2 + y // 2 % 2, c.w - 2, 2):
            c.set(x, y, BRASS, 7)


@skin
def pass_dial(c):
    """The verdict: red on one side, green on the other."""
    block.paint(c, CREAM, 5)
    for x in range(1, c.w - 1):
        c.set(x, 1, RED if x < c.w / 2 - 0.5 else GREEN, 5)
    c.set(1, 2, RED, 5), c.set(c.w - 2, 2, GREEN, 5)


def test_fixture():
    m = Machine('test_fixture')
    m.particle = 'create:block/brass_casing'
    press, lever, needle = (m.model('test_fixture/' + n) for n in ('press', 'lever', 'needle'))
    needle.box((11, 2, 0.4), (12, 5, 0.6), block(BAKELITE, base=2)), needle.box((10.5, 1.5, 0.3), (12.5, 3.5, 0.6), block(BRASS))
    press.box((3, 12, 2), (13, 13, 12), {'*': block(BAKELITE), 'ends': plate(BAKELITE) + rivets(1, mat=BRASS)})
    for x in (4, 11):
        for z in (3, 10):
            press.box((x, 10.5, z), (x + 1, 12, z + 1), block(BRASS))
    for x in (1, 13):
        press.box((x, 11, 11), (x + 2, 14, 14), block(BRASS))
    press.box((7, 13, 6), (9, 16, 8), block(ZINC))
    lever.box((7, 15, 12), (9, 17, 14), block(BRASS)), lever.box((7.5, 15.5, 2), (8.5, 16.5, 12), block(IRON, base=5))
    lever.box((6.5, 14.5, 0), (9.5, 17.5, 3), block(RED))
    main = {}
    for tail in ('', '_pass', '_fail'):
        b = main[tail] = m.model('test_fixture' + tail, like='test_fixture')
        b.box((0, 0, 0), (16, 2, 14), {'*': block(IRON), 'ends': plate(IRON)})
        b.box((0, 2, 1), (16, 8, 14), {'*': casing(BRASS, DARKWOOD, frame=1), 'up': plate(BRASS)})
        b.box((2, 8, 1), (14, 8.6, 12), {'*': block(BAKELITE), 'up': nails()}, solid=False)
        b.box((8, 1, 0.6), (15, 8, 1), {'*': block(BRASS), 'north': casing(BRASS, CREAM, frame=1) + verdict()})
        b.box((1, 5, 0), (7, 7, 1), {'*': block(BRASS), 'north': label(0, 0, 6, 2)})
        for x, on, lit, mat in ((2, tail == '_pass', LIT_GREEN, GREEN), (5, tail == '_fail', LIT_RED, RED)):
            b.box((x - 1, 2, 0), (x + 1, 4, 1), {'*': lens(lit, 4.2), 'north': lens(lit, 5.6)} if on else {'*': block(mat, base=2.4)}, light=14 if on else 0)
        for x in (1, 13):
            b.box((x, 8, 12), (x + 2, 16, 14), {'*': block(ZINC, base=4.4)})
        b.box((0, 14, 11), (7, 16, 14), {'*': block(BRASS)}), b.box((9, 14, 11), (16, 16, 14), {'*': block(BRASS)})
        b.box((5, 14, 14), (11, 16, 15), block(BRASS))
        b.box((3, 2, 13.99), (13, 7, 14.01), {'south': plate(BAKELITE)}, solid=False)
        b.terminal(5.5, 4, 16, '+', 'south', base=0), b.terminal(10.5, 4, 16, '-', 'south', base=0)
    item = m.model('item/test_fixture', like='test_fixture')
    item.boxes = main[''].boxes + press.boxes + lever.boxes + needle.boxes
    m.save()


@skin
def verdict(c):
    for x in range(1, c.w - 1):
        c.set(x, 1, RED if x < c.w / 2 else GREEN, 5)  # the needle swings to the right for a pass
    c.set(1, 2, RED, 5), c.set(c.w - 2, 2, GREEN, 5)


# --------------------------------------------------- machines that only old worlds hold
def laminator():
    m = Machine('laminator')
    m.particle = 'create:block/brass_casing'
    b = m.model('laminator')
    b.box((0, 0, 0), (16, 4, 16), {'*': casing(BRASS, DARKWOOD, frame=1), 'ends': plate(BRASS)})
    for z0, z1 in ((0, 3), (13, 16)):
        b.box((1, 4, z0), (15, 15, z1), {'*': block(BRASS), 'ns': casing(BRASS, IRON)})
    for y in (5, 10):  # two rollers, the board goes between them
        b.box((4, y, 3), (12, y + 4, 13), {'*': turned(STEEL if y == 5 else RUBBER, 'v', base=4.8), 'ew': turned(STEEL if y == 5 else RUBBER, 'h', base=4.6)})
        b.box((5, y + 0.5, 3), (11, y + 3.5, 13), {'*': block(STEEL)}, solid=False)
    b.box((0, 9, 3), (4, 10, 13), block(ZINC)), b.box((12, 9, 3), (16, 10, 13), block(ZINC))
    b.box((6, 15, 0), (10, 16, 16), block(BRASS))
    b.box((3, 4, 15.99), (13, 9, 16), {'south': plate(BAKELITE)}, solid=False)
    m.save()


def process_tank():
    m = Machine('process_tank')
    m.particle = 'create:block/brass_casing'
    b = m.model('process_tank', layer='translucent')
    for x in (1, 12):
        for z in (1, 12):
            b.box((x, 0, z), (x + 3, 2, z + 3), block(IRON))
    b.box((0, 2, 0), (16, 4, 16), {'*': block(BRASS)})
    for f, t, out in (((0, 4, 14), (16, 13, 16), 'south'), ((0, 4, 2), (2, 13, 14), 'west'), ((14, 4, 2), (16, 13, 14), 'east')):
        b.box(f, t, {out: casing(BRASS, DARKWOOD, frame=1), '*': flat(DARKWOOD, 3)})
    b.ring((0, 4, 0), (16, 13, 2), (3, 5, 13, 11), {'*': block(BRASS), 'north': plate(BRASS) + rivets(1, mat=ZINC)}, inner=block(BRASS, base=3))
    b.box((3, 5, 1), (13, 11, 1.5), {'ns': glass()}, solid=False)
    b.box((2, 4, 2), (14, 5, 14), {'up': dark(BAKELITE, 1.4)})
    b.ring((0, 13, 0), (16, 15, 16), (3, 3, 13, 13), {'*': block(BRASS), 'up': plate(BRASS)}, axis='y', inner=dark(BAKELITE, 1.4))
    m.save()


def screen_printer():
    m = Machine('screen_printer')
    m.particle = 'create:block/brass_casing'
    b = m.model('screen_printer')
    b.box((1, 0, 1), (15, 9, 15), {'*': casing(BRASS, DARKWOOD), 'north': drawers(BRASS, DARKWOOD, BRASS, 2)})
    b.box((0, 9, 0), (16, 11, 16), {'*': block(BRASS), 'up': plate(BRASS)})
    b.ring((1, 11, 1), (15, 13, 15), (3, 3, 13, 13), block(SPRUCE), axis='y', inner=block(SPRUCE, base=3))
    b.box((3, 11, 3), (13, 12, 13), {'up': mesh()})
    b.box((3, 12, 6), (13, 14, 8), {'*': block(SPRUCE), 'down': block(RUBBER)})
    m.save()


@skin
def mesh(c):
    for y in range(c.h):
        for x in range(c.w):
            c.set(x, y, CREAM if (x + y) % 2 else PAPER, 4.4 if (x + y) % 2 else 5)
    draw(2, 2, ['gg..gg', 'g.gg.g', 'g....g', 'gggggg'], {'g': (GREEN, 4)})(c)


def card_frame():
    m = Machine('card_frame')
    m.particle = 'create:block/brass_casing'
    for tail in ('', '_ok', '_burnt'):
        b = m.model('card_frame' + tail, like='card_frame')
        b.box((0, 0, 0), (16, 2, 16), {'*': block(IRON), 'ends': plate(IRON)})
        b.box((1, 2, 1), (15, 7, 15), {'*': casing(BRASS, DARKWOOD, frame=1), 'up': plate(BRASS) + rivets(1, mat=ZINC)})
        b.box((2, 7, 6), (14, 9, 10), {'*': block(BAKELITE)})
        for x in (0, 14):
            b.box((x, 7, 6), (x + 2, 12, 10), block(BRASS))
        for x in (3, 6, 10, 13):
            b.terminal(x, 4, 0, '0', 'north', size=2, stem=0, base=0)
        b.terminal(5.5, 4, 16, '+', 'south', stem=0, base=0), b.terminal(10.5, 4, 16, '-', 'south', stem=0, base=0)
        if tail:
            face = casing(GREEN if tail == '_ok' else RUBBER, GREEN if tail == '_ok' else RUBBER, frame=1, grain='flat')
            art = draw(1, 1, ['cc.kk.cccc', '.c.kk.c..c', '.cccccc.zc'], {'c': (COPPER, 5 if tail == '_ok' else 1.6), 'k': (BAKELITE, 1), 'z': (ZINC, 6)})
            b.box((2, 9, 7), (14, 15, 9), {'*': face, 'ns': face + art})
    m.save()


# ----------------------------------------------------------------------------------- repair order
@skin
def order_sheet(c, stage):
    """What is asked, the boxes, and once it is paid the stamp."""
    surface(c, PAPER, base=5.4, grain='flat')
    bevel(c, PAPER, hi=6.8, lo=3.6)
    for x, y, n in ((1, 2, 6), (1, 4, 8), (1, 5, 5)):
        for i in range(n):
            c.set(x + i, y, BAKELITE, 3)
    for k, n in enumerate((5, 3, 4)):
        y = 7 + 2 * k
        c.set(1, y, *((GREEN, 4) if stage != 'open' else (RED, 4.4)))
        for i in range(n):
            c.set(3 + i, y, BAKELITE, 3)
    if stage == 'paid':
        for x, y in ((3, 10), (4, 10), (5, 9), (6, 9), (7, 8), (8, 8), (4, 12), (5, 12), (6, 11), (7, 11), (8, 10), (3, 11), (9, 9)):
            c.set(x, y, RED, 4.6)


def repair_order():
    """A clipboard; its pay hangs from it in a linen bag until it is taken."""
    m = Machine('repair_order')
    m.particle = 'minecraft:block/spruce_planks'
    for stage in ('open', 'works', 'paid'):
        b = m.model('repair_order' if stage == 'open' else 'repair_order_' + stage)
        b.box((2, 1, 15), (14, 15, 16), {'*': block(SPRUCE), 'north': plate(SPRUCE, grain='v')})
        b.box((3, 2, 14.5), (13, 14, 15), {'*': block(PAPER), 'north': order_sheet(stage)}, name='paper')
        b.box((5, 13, 14), (11, 15, 15), {'*': block(BRASS), 'north': plate(BRASS)})
        b.box((7, 15, 14.25), (9, 16, 15), block(BRASS))
        if stage != 'paid':
            b.box((9.5, 1, 13), (12.5, 4, 14.5), {'*': block(CREAM), 'north': block(CREAM) + studs((1, 1), mat=BRASS)})
            b.box((10, 4, 13.25), (12, 5, 14.5), block(CREAM))
    m.save()


if __name__ == '__main__':
    run(repair_order, drafting_table, creative_pcb_table, assembly_bench, cnc_router, uv_exposure_unit, test_fixture, laminator,
        process_tank, screen_printer, card_frame)
