"""Lamps, pilot lights, connectors, aerials, loudspeaker, telegraph and tape gear, creative sources, and the
items that have a model of their own."""
from shapes import *

# --------------------------------------------------------------------------------------------- lamps
LIT = {'lit': ('#fffbe2', '#ffe9a0', '#ffd060'), 'dim': ('#ffc76a', '#f29a3c', '#c46a22')}


def incandescent_lamp():
    """Hangs from the ceiling; the bulb's own models are drawn over it."""
    m = Machine('incandescent_lamp')
    m.particle = 'create:block/andesite_casing'
    b = m.model('incandescent_lamp')
    b.box((2, 14, 2), (14, 16, 14), {'*': block(ANDESITE), 'ends': casing(ANDESITE, SPRUCE)})
    b.box((6, 11, 6), (10, 14, 10), {'sides': turned(BRASS, 'v') + band(1, 1, BRASS, axis='h')})
    b.box((4, 10, 4), (12, 11, 12), {'*': block(IRON, base=4.8), 'up': plate(IRON)})
    b.ring((3, 9, 3), (13, 10, 13), (4, 4, 12, 12), {'*': block(IRON, base=5)}, axis='y', inner=block(IRON, base=3.6))
    b.box((4, 9.9, 4), (12, 10, 12), {'down': plate(CREAM, base=5.6)}, solid=False)
    for x in (3, 12):
        for z in (3, 12):
            b.box((x, 3, z), (x + 1, 9, z + 1), {'sides': block(IRON, base=5)})
    for y in (3,):  # the guard
        b.ring((3, y, 3), (13, y + 1, 13), (4, 4, 12, 12), {'*': block(IRON, base=5)}, axis='y', inner=block(IRON, base=3.6), corners=0)
    b.terminal(3.5, 12, 8, '+', 'down', base=0), b.terminal(12.5, 12, 8, '-', 'down', base=0)
    m.save()


BULBS = {'small': ((6.5, 6, 9.5), (7, 9)), 'standard': ((6, 5, 10), (7, 9)), 'large': ((5, 4, 11), (6, 10))}


@skin
def globe(c, state):
    """Glass of a bulb: clear when cold, glowing when lit, smoked when burnt out."""
    if state in LIT:
        cols, body = LIT[state], 0.95 if state == 'lit' else 0.65
        for y in range(c.h):
            for x in range(c.w):
                e = min(x, y, c.w - 1 - x, c.h - 1 - y)
                h = cols[max(0, 1 - e)].lstrip('#')
                k = 1 if e else 1.05 if x == 0 or y == 0 else 0.88  # a rim with a light and a dark side
                c.color(x, y, [min(255, int(k * int(h[i:i + 2], 16))) for i in (0, 2, 4)] + [int(255 * (body if e else body - 0.12))])
                c.lit[y, x] = True
    elif state == 'burnt':
        glass.paint(c, '#4a423c', body=0.6, rim=0.8)
    else:
        glass.paint(c, '#d6e6e4', body=0.25, rim=0.55)


def bulbs():
    m = Machine('bulb')
    for size, ((a, y0, z), (n0, n1)) in BULBS.items():
        for state in ('cold', 'dim', 'lit', 'burnt'):
            lum = {'lit': 15, 'dim': 9}.get(state, 0)
            g = m.model(f'bulb_{size}_glass_{state}', like=f'bulb_{size}', layer='translucent')
            g.box((a, y0, a), (z, 9, z), {'*': globe(state)}, light=lum, solid=False)
            g.box((n0, 9, n0), (n1, 10, n1), {'sides': globe(state)}, light=lum, solid=False)
            f = m.model(f'bulb_{size}_filament_{state}', like=f'bulb_{size}_f')
            wire_ = {'lit': glow('#ffffff', '#fff2c0'), 'dim': glow('#ffb050', '#ff8a30')}.get(state, block(RUBBER if state == 'burnt' else STEEL))
            top = 7 if size == 'small' else 6.5
            f.box((7.5, top + 1, 7.5), (8.5, 10, 8.5), {'*': block(BRASS if state != 'burnt' else RUBBER)})
            if state == 'burnt':  # broken in the middle
                f.box((6.8, top, 7.5), (7.6, top + 1, 8.5), wire_), f.box((8.6, top - 0.5, 7.5), (9.2, top + 0.5, 8.5), wire_)
            else:
                f.box((6.8, top, 7.5), (9.2, top + 1, 8.5), wire_, light=lum)
    m.save()


# ------------------------------------------------------------------------------------- pilot lights
JEWEL = {'red': (RED, LIT_RED), 'green': (GREEN, LIT_GREEN), 'amber': (AMBER, LIT_AMBER), 'blue': (BLUE, LIT_BLUE), 'white': (PORCELAIN, LIT_WHITE)}


def led_pilot_light():
    m = Machine('led_pilot_light')
    m.particle = 'create:block/brass_casing'
    for name, (mat, lit) in JEWEL.items():
        for on in (False, True):
            b = m.model(f'led_pilot_light_{name}' + ('_on' if on else ''), like='led_pilot_light')
            b.box((3, 3, 14), (13, 13, 16), {'*': block(BRASS), 'north': casing(BRASS, DARKWOOD, frame=1) + rivets(0, mat=ZINC)})
            b.ring((4, 4, 11), (12, 12, 14), (5, 5, 11, 11), {'*': block(BRASS, base=4.8), 'north': block(BRASS, base=5)}, inner=block(BRASS, base=3.4), chamfer=1, corners=1)
            tone = 2.6 if mat != PORCELAIN else 3.4
            foot = {'*': lens(lit, 3.6)} if on else {'*': block(mat, base=tone), 'north': block(mat, base=tone + 0.6)}
            dome = {'*': lens(lit, 4.4), 'north': lens(lit, 4.6, core=2.0)} if on else foot
            b.box((5, 5, 11), (11, 11, 13), foot, light=15 if on else 0)
            b.box((6, 6, 10), (10, 10, 11), dome, light=15 if on else 0)
            b.terminal(2, 8, 14.5, '+', 'west', stem=0, base=0), b.terminal(14, 8, 14.5, '-', 'east', stem=0, base=0)
    m.save()


# --------------------------------------------------------------------------- connector, aerial, earth
def shed(b, r, y0, y1, c=8):
    b.box((c - r, y0, c - r), (c + r, y1, c + r), {'*': block(PORCELAIN, base=5), 'down': flat(PORCELAIN, 2)})


def wire_connector():
    m = Machine('wire_connector')
    m.particle = 'create:block/andesite_casing'
    b = m.model('wire_connector')
    # a pair of insulators on one foot: it carries both wires of a line
    b.box((4, 0, 6), (12, 2, 10), {'*': block(ANDESITE), 'up': plate(ANDESITE)})
    for x, sign in ((5.5, '+'), (10.5, '-')):
        b.box((x - 1.5, 2, 6.5), (x + 1.5, 8, 9.5), {'sides': turned(PORCELAIN, 'v', base=4.6), 'up': block(PORCELAIN)})
        for y in (3, 6):
            b.box((x - 2, y, 6), (x + 2, y + 1, 10), {'*': block(PORCELAIN), 'down': block(PORCELAIN, base=3)})
        b.terminal(x, 10, 8, sign, base=0)
    m.save()


def aerial_insulator():
    m = Machine('aerial_insulator')
    m.particle = 'minecraft:block/quartz_block_top'
    b = m.model('aerial_insulator')
    b.box((5, 0, 5), (11, 1, 11), {'*': block(IRON), 'up': plate(IRON)})
    b.box((6, 1, 6), (10, 10, 10), {'sides': turned(PORCELAIN, 'v', base=4.6), 'up': block(PORCELAIN)})
    shed(b, 4, 2, 4), shed(b, 4, 5, 7), shed(b, 3, 8, 9)
    b.box((6, 10, 6), (10, 11, 10), block(IRON, base=4.8))
    b.ring((6, 11, 7), (10, 15, 9), (7, 12, 9, 14), block(IRON, base=5), inner=block(IRON, base=3))
    m.save()


def aerial_mast():
    m = Machine('aerial_mast')
    m.particle = 'minecraft:block/spruce_log'
    b = m.model('aerial_mast')
    b.box((6, 0, 6), (10, 16, 10), {'sides': turned(DARKWOOD, 'v', base=4.6) + grain(), 'ends': block(SPRUCE, base=5)})
    for y in (2, 10):
        b.box((5, y, 5), (11, y + 2, 11), {'*': block(IRON, base=4.8), 'sides': block(IRON, base=4.8) + studs((1, 0), (4, 0))})
    b.box((3, 6, 7), (6, 8, 9), block(IRON, base=5)), b.box((10, 14, 7), (13, 16, 9), block(IRON, base=5))
    m.save()


@skin
def grain(c):
    for x in range(c.w):
        y = c.rng.randrange(4)
        while y < c.h:
            n = c.rng.randint(2, 5)
            d = c.rng.choice((-1, 0, 0.7))
            for k in range(y, min(y + n, c.h)):
                c.add(x, k, d)
            y += n


def earth_stake():
    m = Machine('earth_stake')
    m.particle = 'minecraft:block/copper_block'
    b = m.model('earth_stake')
    b.box((7, 0, 7), (9, 3, 9), {'sides': turned(COPPER, 'v')})
    b.box((6, 0, 6), (10, 1, 10), {'*': block(COPPER)})
    b.box((5, 3, 6), (11, 6, 10), {'*': block(BRASS), 'ns': block(BRASS) + studs((1, 1), (4, 1))})
    b.terminal(8, 8, 8, 'e', base=0)
    m.save()


# -------------------------------------------------------------------------------------- horn speaker
def horn_speaker():
    m = Machine('horn_speaker')
    m.particle = 'create:block/andesite_casing'
    for tail in ('', '_wall', '_ceiling'):
        b = m.model('horn_speaker' + tail, like='horn_speaker')
        lining = block(BRASS, base=3.4)
        horn = {'*': block(BRASS), 'north': block(BRASS, base=5)}
        b.ring((1, 1, 0), (15, 15, 2), (2, 2, 14, 14), {'*': block(BRASS, base=4.8), 'north': plate(BRASS, base=5)}, inner=lining, corners=1)
        b.ring((2, 2, 2), (14, 14, 5), (3, 3, 13, 13), horn, inner=lining, corners=1)
        b.ring((3, 3, 5), (13, 13, 8), (5, 5, 11, 11), horn, inner=lining)
        b.box((5, 5, 7.9), (11, 11, 8), {'north': dark(DARKWOOD, 0.6) + inset(1, 1, 4, 4, mat=VOID, base=1)})
        b.box((5, 4, 8), (11, 10, 10), {'*': block(BRASS)})
        b.box((3, 2, 10), (13, 12, 15), {'*': casing(ANDESITE, SPRUCE), 'ns': plate(ANDESITE)})
        b.terminal(5, 14, 13, '+', base=0), b.terminal(11, 14, 13, '-', base=0)
        if not tail:
            b.box((2, 0, 3), (14, 1, 15), {'*': block(SPRUCE), 'up': plate(SPRUCE)})
            b.box((4, 1, 10), (12, 2, 15), block(IRON)), b.box((5, 1, 3), (11, 2, 6), block(IRON))
        elif tail == '_wall':
            b.box((4, 3, 15), (12, 11, 16), {'*': block(IRON)})
        else:
            b.box((7, 12, 11), (9, 15, 13), block(IRON)), b.box((6, 15, 10), (10, 16, 14), block(IRON, base=4.8))
    m.save()


# --------------------------------------------------------------------------------------- loop aerial
@skin
def compass(c):
    """The bearing ring the pointer runs round."""
    plate.paint(c, CREAM, 5)
    n = c.w
    for x, y, m in ((n // 2, 1, RED), (n // 2 - 1, 1, RED), (n // 2, n - 2, BAKELITE), (n // 2 - 1, n - 2, BAKELITE), (1, n // 2, BAKELITE),
                    (1, n // 2 - 1, BAKELITE), (n - 2, n // 2, BAKELITE), (n - 2, n // 2 - 1, BAKELITE)):
        c.set(x, y, m, 3)


def loop_aerial():
    m = Machine('loop_aerial')
    m.particle = 'create:block/brass_casing'
    b, f = m.model('loop_aerial'), m.model('loop_aerial_frame')
    b.box((1, 0, 1), (15, 2, 15), {'*': block(BRASS), 'up': casing(BRASS, DARKWOOD)})
    b.box((4, 2, 4), (12, 3, 12), {'*': block(BRASS), 'up': compass()})
    b.terminal(4, 5, 2.5, '+', size=2), b.terminal(12, 5, 2.5, '-', size=2)
    f.box((7, 3, 7), (9, 6, 9), {'sides': turned(BRASS, 'v')})
    f.box((7.5, 3.05, 5), (8.5, 4, 7), block(RED))
    for y in (6, 29):  # the wooden frame
        f.box((1, y, 6), (15, y + 2, 10), {'*': block(SPRUCE), 'ns': plate(SPRUCE, grain='h')})
    for x in (1, 13):
        f.box((x, 8, 7), (x + 2, 29, 9), {'*': block(SPRUCE)})
    f.box((7, 8, 7), (9, 29, 9), {'*': block(SPRUCE)})
    f.box((3, 17, 7), (13, 19, 9), {'*': block(SPRUCE)})
    for i in (0, 1):  # the winding
        k = 2 * i
        f.ring((3.5 + k, 9 + k, 7.5), (12.5 - k, 28 - k, 8.5), (4.5 + k, 10 + k, 11.5 - k, 27 - k), {'*': block(WIRE, base=5)}, inner=block(WIRE, base=3.6))
    f.box((7, 31, 7), (9, 32, 9), block(BRASS))
    item = m.model('item/loop_aerial', like='loop_aerial')
    item.boxes = b.boxes + f.boxes
    m.save()


# ------------------------------------------------------------------------------------ telegraph gear
def morse_register():
    m = Machine('morse_register')
    m.particle = 'create:block/andesite_casing'
    b = m.model('morse_register')
    b.box((0, 0, 1), (16, 4, 16), {'*': casing(ANDESITE, SPRUCE, frame=1), 'up': plate(SPRUCE, grain='h'), 'down': plate(SPRUCE)})
    b.box((1, 4, 2), (15, 7, 5), {'*': block(BRASS), 'north': plate(BRASS)})  # the paper runs along its top
    b.box((1, 4, 5), (7, 12, 11), {'*': casing(BRASS, IRON, frame=1), 'west': casing(BRASS, IRON, frame=1) + bolts((2, 3))})
    b.box((3, 12, 7), (5, 13, 9), block(IRON)), b.box((2, 13, 7), (6, 14, 9), block(BRASS))
    for x in (8, 11):  # the magnet that pulls the pen down
        b.box((x, 4, 7), (x + 3, 9, 10), {'*': winding('h'), 'ends': block(BAKELITE)})
    b.box((7, 9, 7), (15, 11, 10), {'*': block(IRON, base=4.8)}), b.box((10, 9, 4), (12, 10, 7), block(BRASS))
    b.terminal(3, 7, 14, '+'), b.terminal(13, 7, 14, '-')
    b.box((6, 4, 12), (10, 8, 16), {'*': turned(PAPER, 'v', base=5), 'up': rings((3, PAPER, 5), (1, SPRUCE, 4))})
    m.save()


def tape_transmitter():
    m = Machine('tape_transmitter')
    m.particle = 'create:block/andesite_casing'
    b = m.model('tape_transmitter')
    b.box((0, 0, 1), (16, 5, 14), {'*': casing(ANDESITE, SPRUCE, frame=1), 'ends': plate(SPRUCE)})
    b.box((1, 5, 3), (15, 10, 8), {'*': block(BRASS), 'north': plate(BRASS) + label(2, 1, 4, 2), 'up': plate(BRASS)})
    b.box((2, 5, 8), (14, 13, 14), {'*': casing(ANDESITE, SPRUCE, frame=1), 'up': plate(ANDESITE)})
    b.ring((2, 0, 14), (14, 13, 16), (5, 5, 11, 11), {'*': block(ANDESITE), 'south': plate(ANDESITE) + rivets(1, mat=ZINC)}, inner=dark(IRON, 1), corners=1)
    b.box((5, 5, 14), (11, 11, 14.1), {'south': dark(IRON, 0.5)}, solid=False)
    for z0, z1 in ((2, 4), (7, 9)):  # the reader over the tape
        b.box((6, 9, z0), (10, 12, z1), block(IRON, base=4.8))
    b.box((6, 12, 2), (10, 14, 9), {'*': block(BAKELITE), 'up': plate(BAKELITE)})
    for x in (1, 13):
        b.box((x, 10, 3), (x + 2, 11, 4), block(ZINC)), b.box((x, 10, 7), (x + 2, 11, 8), block(ZINC))
    m.save()


# ------------------------------------------------------------------------------------- tape recorder
ICONS = {'record': ['.oo.', 'oooo', 'oooo', '.oo.'], 'rewind': ['.i.i', 'iiii', 'iiii', '.i.i'], 'play': ['i...', 'iii.', 'iii.', 'i...'],
         'forward': ['i.i.', 'iiii', 'iiii', 'i.i.'], 'stop': ['iiii', 'iiii', 'iiii', 'iiii']}
KEYS = ('record', 'rewind', 'play', 'forward', 'stop')
LEFT_X, RIGHT_X, REEL_Y, FULL, HUB = 11.75, 4.25, 9.75, 3.2, 1.2


@skin
def spool(c):
    """A reel's front flange: a rim, three spokes, daylight between them."""
    n = c.w
    k = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            d, a = math.hypot(x - k, y - k), math.degrees(math.atan2(y - k, x - k)) % 120
            if d > k + 0.35:
                continue
            if d > k - 1.2 or d < k * 0.36 or 36 < a < 84:
                c.set(x, y, ZINC, 5.4 - (x + y - 2 * k) * 0.22)


def reel(b, x=0, y=0):
    b.box((x - 3.5, y - 3.5, 0.6), (x + 3.5, y + 3.5, 0.6), {'ns': spool()}, density=2, solid=False)
    b.box((x - 3.5, y - 3.5, 1.7), (x + 3.5, y + 3.5, 1.7), {'ns': spool()}, density=2, solid=False)
    b.box((x - 0.75, y - 0.75, 0.1), (x + 0.75, y + 0.75, 0.6), {'*': block(BRASS)}, solid=False)


def pack(b, x=0, y=0, r=1):
    for rot in (None, ('z', 45, (x, y, 0))):
        for w, h in ((0.924, 0.383), (0.383, 0.924)):
            z = 0.9 + (0.02 if rot else 0) + (0.01 if h > w else 0)
            b.box((x - w * r, y - h * r, z), (x + w * r, y + h * r, 1.6), {'*': flat(BAKELITE, 5)}, rot=rot, solid=False)


def tape(b):
    brown = {'*': flat(BAKELITE, 6)}
    for f, t in (((12.95, 5.4), (13.15, 9.75)), ((2.85, 5.4), (3.05, 9.75)), ((9.25, 4.35), (13.3, 4.55)), ((2.7, 4.35), (6.75, 4.55))):
        b.box((*f, 0.9), (*t, 1.6), brown, solid=False)


def key(b, i, name):
    x = 14 - (i + 0.5) * 2.4
    mat, ink = (RED, CREAM) if name == 'record' else (CREAM, BAKELITE)
    face = block(mat, base=5) if name != 'record' else block(mat, base=4.4)
    b.box((x - 1.05, 1.4, 0), (x + 1.05, 3.4, 1.5), {'*': block(mat, base=4.2 if name == 'record' else 5), 'north': face + icon(name, ink)}, density=3, solid=False)


@skin
def icon(c, name, ink):
    rows = ICONS[name]
    x0, y0 = (c.w - len(rows[0])) // 2, (c.h - len(rows)) // 2
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.':
                c.set(x0 + x, y0 + y, ink, 6 if ink == CREAM else 1.6)


def tape_recorder():
    m = Machine('tape_recorder')
    m.particle = 'create:block/andesite_casing'
    b = m.model('tape_recorder')
    b.box((0, 0, 2), (16, 15, 15), {'*': casing(ANDESITE, SPRUCE), 'north': casing(ANDESITE, BAKELITE, frame=1), 'south': dark(IRON, 1.6)})
    # the back stands 1 px behind the case, so that the shaft ends in an opening and not in a face
    b.ring((0, 0, 15), (16, 15, 16), (5, 5, 11, 11), {'*': block(ANDESITE), 'south': casing(ANDESITE, SPRUCE)}, inner=dark(IRON, 2))
    b.box((1, 1, 1), (15, 4, 2), {'*': block(BRASS)})
    for x in (LEFT_X, RIGHT_X):
        b.box((x - 0.5, REEL_Y - 0.5, 0), (x + 0.5, REEL_Y + 0.5, 2), block(IRON, base=5))
    b.box((7, 4.6, 0.5), (9, 7, 2), {'*': block(BRASS), 'north': block(BRASS, base=5)})
    for x in (13.35, 2.65):
        b.box((x - 0.5, 4.6, 0.5), (x + 0.5, 5.6, 2), block(ZINC))
    for x, pol in ((12, '+'), (8, '0'), (4, '-')):
        b.terminal(x, 17, 12, pol, size=2, base=0)
    item = m.model('item/tape_recorder', like='tape_recorder')
    item.boxes = list(b.boxes)
    r = m.model('tape_recorder/reel', layer='cutout')
    reel(r)
    pack(m.model('tape_recorder/pack')), tape(m.model('tape_recorder/tape'))
    for i, name in enumerate(KEYS):
        key(m.model('tape_recorder/key_' + name), i, name), key(item, i, name)
    item.layer = 'cutout'
    pack(item, LEFT_X, REEL_Y, FULL), pack(item, RIGHT_X, REEL_Y, HUB)
    reel(item, LEFT_X, REEL_Y), reel(item, RIGHT_X, REEL_Y), tape(item)
    m.save()


# ----------------------------------------------------------------------------------- creative sources
def trace(fn, w=20, h=10, amp=3.4):
    """A waveform as an oscilloscope draws it: no gaps where it is steep."""
    pts, last = set(), None
    for x in range(1, w - 1):
        y = int(round(h / 2 - 0.5 - amp * fn((x - 1) / (w - 2))))
        if last is not None:
            step = 1 if y > last else -1
            for k in range(last, y, step):
                pts.add((x, k))
        pts.add((x, y))
        last = y
    return pts


TAU = 2 * math.pi
WAVES = {
    'creative_ac_source': [(AMBER, lambda u: math.sin(TAU * u * 1.5))],
    'creative_dc_source': [(AMBER, lambda u: 0.45)],
    'creative_current_source': [(AMBER, lambda u: max(-1, min(1, 6 * u - 1.5)))],
    'creative_three_phase_source': [(RED, lambda u: math.sin(TAU * u)), (AMBER, lambda u: math.sin(TAU * u - TAU / 3)), (CREAM, lambda u: math.sin(TAU * u + TAU / 3))],
    'creative_electronic_load': [(AMBER, lambda u: 0 if u < 0.2 or u > 0.82 else (1 if int((u - 0.2) * 10) % 2 else -1))],
    'creative_rf_generator': [(AMBER, lambda u: math.sin(TAU * u * 4.5) * (0.35 + 0.7 * math.sin(TAU * u * 0.5) ** 2))],
    'creative_function_generator': [(AMBER, lambda u: math.sin(TAU * u * 1.5))],
    'creative_function_generator_square': [(AMBER, lambda u: 1 if u * 1.5 % 1 < 0.5 else -1)],
    'creative_function_generator_triangle': [(AMBER, lambda u: 1 - 4 * abs((u * 1.5 + 0.25) % 1 - 0.5))],
    'creative_function_generator_sawtooth': [(AMBER, lambda u: 2 * (u * 2 % 1) - 1)],
    'creative_function_generator_pulse': [(AMBER, lambda u: 1 if u * 2 % 1 < 0.22 else -0.8)],
}


@skin
def screen(c, waves):
    for y in range(c.h):
        for x in range(c.w):
            e = min(x, y, c.w - 1 - x, c.h - 1 - y)
            c.set(x, y, PHOSPHOR, 0.6 if e == 0 else 1.6 if x % 5 == 4 or y % 5 == 4 else 1)
    for mat, fn in waves:
        for x, y in trace(fn, c.w, c.h):
            c.set(x, y, mat, 6)
            c.lit[y, x] = True


def creative_sources():
    m = Machine('creative_source')
    m.particle = 'create:block/creative_casing'
    for name, waves in WAVES.items():
        b = m.model(name, like='creative_source')
        shell = casing(VIOLET, VOID, grain='flat') + weave()
        b.box((1, 1, 6), (15, 15, 16), {'*': shell, 'north': plate(VIOLET, base=3.6)})
        b.ring((2, 7, 4), (14, 14, 6), (3, 8, 13, 13), {'*': block(BRASS), 'north': block(BRASS, base=5)}, inner=dark(BAKELITE, 1))
        b.box((3, 8, 5), (13, 13, 6), {'north': screen(waves)}, density=2, light=8)
        if name == 'creative_three_phase_source':
            for x, pol in ((14, '+'), (10, 'L2'), (6, 'L3'), (2, '-')):
                b.terminal(x, 4, 3, pol, 'north', size=2)
        else:
            b.box((7, 2, 5), (9, 4, 6), {'*': block(BAKELITE)}), b.box((7, 3, 4), (9, 5, 6), {'*': block(BAKELITE), 'north': block(BAKELITE) + draw(1, 0, ['#'], {'#': (CREAM, 6)})})
            b.terminal(4, 4, 3, '+', 'north'), b.terminal(12, 4, 3, '-', 'north')
    m.save()


@skin
def weave(c):
    for y in range(3, c.h - 3):
        for x in range(3, c.w - 3):
            if (x + y) % 4 == 0:
                c.add(x, y, 1.6)
            elif (x - y) % 4 == 0:
                c.add(x, y, 0.8)


# --------------------------------------------------------------------------------- items with a model
def wire_spools():
    for name, mat, r in (('light', WIRE, 3), ('medium', COPPER, 4), ('heavy', RUBBER, 4)):
        m = Machine('copper_wire_' + name)
        b = m.model('item/copper_wire_' + name, parent=None)
        for x in (3, 11):
            for (y0, z0, y1, z1) in ((3, 4, 13, 12), (4, 3, 12, 13)):
                e = 0.02 if y0 == 4 else 0
                b.box((x - e, y0, z0), (x + 2 + e, y1, z1), {'*': block(SPRUCE), 'ew': plate(SPRUCE) + inset(3, 4, 2, 2, mat=BAKELITE, base=1.4)})
        b.box((5, 8 - r, 8 - r + 1), (11, 8 + r, 8 + r - 1), {'sides': winding('v', mat=mat, sides=False), 'ends': winding('v', mat=mat, sides=False)})
        b.box((5, 8 - r + 1, 8 - r), (11, 8 + r - 1, 8 + r), {'sides': winding('v', mat=mat, sides=False), 'ends': winding('v', mat=mat, sides=False)})
        b.box((7, 8 + r, 7), (8, 9 + r, 14), {'*': block(mat, base=5), 'south': block(WIRE, base=5)})
        m.save()


def fuse():
    m = Machine('fuse')
    b = m.model('item/fuse', parent=None)
    tube = turned(CREAM, 'h', base=5) + band(3, 2, RED, axis='v')
    b.box((4, 6, 6), (12, 10, 10), {'*': tube, 'ends': block(CREAM, base=5) + band(3, 2, RED, axis='v')})
    for x0, x1 in ((2, 5), (11, 14)):
        b.box((x0, 5.5, 5.5), (x1, 10.5, 10.5), {'*': block(BRASS), 'ns': turned(BRASS, 'h'), 'ew': block(BRASS, base=5)})
    b.box((1, 7, 7), (2, 9, 9), block(BRASS)), b.box((14, 7, 7), (15, 9, 9), block(BRASS))
    m.save()


@skin
def scale(c):
    """A meter's face: the arc of its scale, and the needle a third of the way up it."""
    c.rect(0, 0, c.w, c.h, CREAM, 6)
    draw(0, 0, ['.bbbbrr.', 'b.....nr', '.....n..', '....n...', '...bb...'], {'b': (BAKELITE, 1.6), 'r': (RED, 4), 'n': (BAKELITE, 0.8)})(c)


def multimeter():
    m = Machine('multimeter')
    b = m.model('item/multimeter', parent=None)
    b.box((3, 1, 6), (13, 13, 11), {'*': casing(BRASS, DARKWOOD, frame=1), 'north': plate(BAKELITE)})
    b.ring((3, 6, 5), (13, 13, 6), (4, 7, 12, 12), {'*': block(BRASS), 'north': block(BRASS, base=5)}, inner=block(BRASS, base=3))
    b.box((4, 7, 5.5), (12, 12, 6), {'north': scale()})
    b.box((6.5, 2.5, 4.5), (9.5, 5.5, 6), {'*': block(IRON), 'north': block(IRON, base=5) + draw(1, 0, ['#'], {'#': (CREAM, 6)})})
    for x, mat in ((4, RED), (10, RUBBER)):
        b.box((x, 2, 5), (x + 2, 4, 6), {'*': block(mat)})
    for x in (4, 11):
        b.box((x, 13, 8), (x + 1, 15, 9), block(BRASS))
    b.box((3, 15, 7.5), (13, 16, 9.5), {'*': block(BAKELITE, base=5)})
    m.save()


# ----------------------------------------------------------------------------------- Geiger counter
@skin
def rate_scale(c):
    """From harmless to deadly, and the needle where it mostly is."""
    c.rect(0, 0, c.w, c.h, CREAM, 6)
    draw(0, 0, ['.ggyyr.', 'g.....r', '.n.....', '..nn...', '...bb..'],
         {'g': (GREEN, 4.6), 'y': (AMBER, 4), 'r': (RED, 4), 'n': (BAKELITE, 0.8), 'b': (BAKELITE, 1.6)})(c)


TREFOIL = ['##...##', '###.###', '.##.##.', '...#...', '..###..', '.#####.']


def round_bar(b, x0, x1, y, z, along, end):
    """A round bar lying along x, four pixels thick, its middle at (y, z)."""
    mid = part_of(along, x1 - x0, 4, 0, 1, 1)
    b.box((x0, y - 1, z - 2), (x1, y + 1, z + 2), {'ns': mid, 'ends': along, 'ew': end})
    b.box((x0, y - 2, z - 1), (x1, y + 2, z + 1), {'ns': along, 'ends': mid, 'ew': end})


def geiger_counter():
    """An enamelled case one carries by its probe: the tube shows through the probe's slot, and a curly lead runs down to the case."""
    m = Machine('geiger_counter')
    b = m.model('item/geiger_counter', parent=None)
    enamel = block(YELLOW, base=4.8)
    b.box((3, 1, 5), (15, 9, 12), {'*': enamel, 'east': enamel + vent(2, 2, 3, 3),
                                   'south': enamel + draw(3, 1, TREFOIL, {'#': (BAKELITE, 1.4)})})
    b.box((3, 0, 5), (15, 1, 12), {'*': block(RUBBER)})
    b.ring((6, 2, 4), (15, 9, 5), (7, 3, 14, 8), {'*': block(IRON), 'north': block(IRON, base=4.6)}, inner=block(IRON, base=2.6))
    b.box((7, 3, 4.5), (14, 8, 5), {'north': rate_scale()})
    b.box((3.5, 2, 3.5), (5.5, 4, 5), {'*': block(BAKELITE), 'north': block(BAKELITE, base=5) + draw(0, 0, ['#'], {'#': (CREAM, 6)})})
    b.box((4, 6, 4), (5, 7, 5), {'*': lens(LIT_RED, 5)}, light=10)
    # the probe in its clips
    y, z, metal = 12, 9, block(ZINC, base=4.6)
    for x in (5, 12):
        b.box((x, 9, 7), (x + 1, 11, 11), {'*': block(BRASS)})
    for x in (8, 14):
        round_bar(b, x, x + 1, y, z, metal, metal)
    for lo, hi in (((y + 1, z - 1), (y + 2, z + 1)), ((y - 2, z - 1), (y - 1, z + 1)), ((y - 1, z + 1), (y + 1, z + 2))):
        b.box((9, *lo), (14, *hi), metal)
    b.box((9, y - 1, z - 1), (14, y + 1, z + 1), {'*': turned(COPPER, 'h', base=5)})
    round_bar(b, 3, 8, y, z, turned(RUBBER, 'h', base=4.6, bands=()), block(RUBBER))
    # its lead
    b.box((1, y - 0.5, z - 0.5), (3, y + 0.5, z + 0.5), block(RUBBER))
    b.box((1.5, 4, z - 0.5), (2.5, y - 0.5, z + 0.5), block(RUBBER))
    for k in (4, 6, 8, 10):
        b.box((1, k, z - 1), (3, k + 1, z + 1), block(RUBBER, base=5))
    b.box((2, 2, z - 1), (3, 4, z + 1), block(BRASS))
    m.save()


if __name__ == '__main__':
    run(incandescent_lamp, bulbs, led_pilot_light, wire_connector, aerial_insulator, aerial_mast, earth_stake, horn_speaker, loop_aerial,
        morse_register, tape_transmitter, tape_recorder, creative_sources, wire_spools, fuse, multimeter, geiger_counter)
