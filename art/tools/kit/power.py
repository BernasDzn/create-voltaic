"""Battery, capacitor bank, resistor bank, electric heater, electrodes, thermopile, magnets."""
from shapes import *


def frame(b, y0, y1, mat=ANDESITE, size=3, lo=0, hi=16):
    """Four corner posts."""
    for x in (lo, hi - size):
        for z in (lo, hi - size):
            b.box((x, y0, z), (x + size, y1, z + size), {'sides': block(mat), 'ends': block(mat)})


# ------------------------------------------------------------------------------------------ battery
@skin
def jar(c):
    """Two glass cells side by side: lead plates standing in acid."""
    c.rect(0, 0, c.w, c.h, BAKELITE, 1)
    half = c.w // 2
    for k in (0, 1):
        x0, w = k * half, half
        for x in range(w):
            for y in range(c.h):
                if x in (0, w - 1):
                    c.set(x0 + x, y, LEAD, 6.4 if x == 0 else 2.2)
                elif y == 0:
                    c.set(x0 + x, y, LEAD, 2)
                elif y == 1:
                    c.set(x0 + x, y, PORCELAIN, 5)
                else:
                    c.set(x0 + x, y, LEAD, (5.4 if x % 2 else 2.4) - (0.8 if y == c.h - 1 else 0) + (0.7 if y == 2 else 0))


def gauge(m, b, name, mat, screws):
    """The gauge's frame across the front, with three dark windows, and the lamps that light in them."""
    b.ring((2, 5, -1), (14, 12, 1), (4, 7, 12, 10), {'*': block(mat), 'north': plate(mat) + rivets(1, mat=screws)}, inner=dark(BAKELITE, 1))
    b.box((4, 7, -0.25), (12, 10, 1), {'north': dark(BAKELITE, 1.4)})
    col = {0: ('#f06a4a', '#b02c1c'), 1: ('#f2b840', '#b07418'), 2: ('#8fdc5a', '#3f8f2c')}
    for i, x in ((0, 10), (1, 7), (2, 4)):
        s = m.model(f'{name}/seg_{i}').ref()
        s.box((x, 7, -0.5), (x + 2, 10, -0.25), {'north': glow(*col[i])}, solid=False)


def battery():
    m = Machine('lead_acid_battery')
    m.particle = 'create:block/copper_casing'
    b = m.model('lead_acid_battery')
    b.box((0, 0, 0), (16, 3, 16), {'*': block(COPPER), 'sides': block(COPPER) + rivets(1, every=0, mat=BRASS), 'down': plate(COPPER)})
    b.box((1, 3, 1), (15, 12, 15), {'sides': jar()})
    frame(b, 3, 12, COPPER)
    b.box((0, 12, 0), (16, 15, 16), {'*': block(COPPER), 'up': casing(COPPER, BAKELITE, grain='flat')})
    for z in (10, 13):
        b.box((7, 15, z - 1), (9, 16, z + 1), block(BRASS))
    for x in (2, 12):
        b.box((x, 15, 9), (x + 2, 16, 13), block(LEAD, base=5))
    b.terminal(5, 18, 4, '+'), b.terminal(11, 18, 4, '-')
    gauge(m, b, 'lead_acid_battery', BRASS, ZINC)
    bar = m.model('lead_acid_battery/busbar_south')
    for x in (4, 10):  # between this battery's posts and the next one's
        bar.box((x, 15, 6), (x + 2, 16, 18), {'*': block(COPPER, base=5), 'up': block(COPPER, base=5) + studs((0, 9), (1, 10))})
    m.save()


# -------------------------------------------------------------------------------- nickel-iron battery
@skin
def can(c):
    """The wall of a nickel-plated steel can: ribs pressed in, a rolled seam at the top."""
    for y in range(c.h):
        for x in range(c.w):
            u = (x + 0.5) / c.w
            t = 4.9 + 1.8 * (math.cos(math.pi * (u - 0.3) * 1.3) - 0.6)
            if y == 0:
                t += 1.4
            elif y == 1:
                t -= 2.2
            elif y % 2 == 0:
                t -= 1.1
            c.set(x, y, NICKEL, t)


def nickel_iron_battery():
    """Edison's cells: steel cans side by side in a wooden tray, each with its filler cap."""
    m = Machine('nickel_iron_battery')
    m.particle = 'create:block/industrial_iron_block'
    b = m.model('nickel_iron_battery')
    tray = {'*': block(SPRUCE), 'sides': block(SPRUCE) + seam(2) + rivets(1, mat=IRON), 'down': plate(SPRUCE)}
    b.box((0, 0, 0), (16, 4, 16), tray)
    for x in (1, 6, 11):
        for z in (1, 6, 11):
            b.box((x, 4, z), (x + 4, 14, z + 4), {'sides': can(), 'up': block(NICKEL, base=5.2)})
    b.box((2, 4, 2), (14, 13, 14), {'*': dark(BAKELITE, 0.6)})  # what one sees between the cans
    b.box((2, 14, 2), (14, 15, 6), {'*': block(BAKELITE), 'up': plate(BAKELITE)})  # the terminal board
    # an iron strap holds them down; filler caps on the cans behind
    b.box((0, 8, 0), (16, 10, 16), {'*': block(IRON, base=5), 'sides': block(IRON, base=5)})
    for x in (3, 8, 13):
        for z in (8, 13):
            b.box((x - 1, 14, z - 1), (x + 1, 15, z + 1), block(BRASS))
    b.terminal(5, 18, 4, '+'), b.terminal(11, 18, 4, '-')
    gauge(m, b, 'nickel_iron_battery', IRON, ZINC)
    bar = m.model('nickel_iron_battery/busbar_south')
    for x in (4, 10):
        bar.box((x, 15, 6), (x + 2, 16, 18), {'*': block(NICKEL, base=4.6), 'up': block(NICKEL, base=4.6) + studs((0, 9), (1, 10), mat=BRASS)})
    m.save()


# ------------------------------------------------------------------------------------ capacitor bank
def capacitor_bank():
    m = Machine('capacitor_bank')
    m.particle = 'create:block/copper_casing'
    for n in range(5):
        b = m.model('capacitor_bank' + (f'_{n}' if n else ''), like='capacitor_bank')
        b.box((0, 0, 0), (16, 3, 16), {'*': block(COPPER), 'up': plate(COPPER), 'down': plate(COPPER)})
        for i, (x, z) in enumerate(((1, 1), (9, 1), (1, 9), (9, 9))):  # four oil-filled cans
            can = turned(LEAD, 'v', base=4.6, depth=1.8)
            b.box((x, 3, z), (x + 6, 13, z + 6), {'sides': can + band(0, 1, LEAD, axis='h'), 'up': block(LEAD, base=5.4)})
            if z == 1:
                b.box((x + 1, 13, z + 1), (x + 5, 14, z + 5), block(PORCELAIN, base=5))
                b.box((x + 2, 14, z + 2), (x + 4, 15, z + 4), block(BRASS))
        # the strap that holds them, and the busbar over the front pair
        b.box((0, 6, 0), (16, 10, 16), {'sides': block(COPPER) + rivets(1, mat=BRASS), 'ends': block(COPPER)})
        b.box((3, 15, 3), (13, 16, 5), block(COPPER, base=5))
        for k in range(4):  # one lamp for each step that is in
            x = 12 - 3 * k
            on = k < n
            b.box((x, 7, -1), (x + 2, 9, 0), {'*': lens(LIT_AMBER, 4.2), 'north': lens(LIT_AMBER, 5.6)} if on
                  else {'*': block(BAKELITE), 'north': block(AMBER, base=0.8)}, light=12 if on else 0)
        b.terminal(4, 16, 12, '+'), b.terminal(12, 16, 12, '-')
    m.save()


# ------------------------------------------------------------------------------------- resistor bank
@skin
def coil_wire(c, hot):
    """Resistance wire wound round a porcelain tube; the axis runs across the face."""
    for y in range(c.h):
        u = (y + 0.5) / c.h
        k = 1.6 * (math.cos(math.pi * (u - 0.34) * 1.3) - 0.62)
        for x in range(c.w):
            if x < 1 or x >= c.w - 1:
                c.set(x, y, PORCELAIN, 5 + k)
            elif x % 2:
                if hot:
                    c.color(x, y, _mix((255, 190, 92), (226, 92, 30), u))
                    c.lit[y, x] = True
                else:
                    c.set(x, y, STEEL, 4.4 + k)
            else:
                c.set(x, y, FIREBRICK if hot else PORCELAIN, (2.6 if hot else 5.4) + k)


def _mix(a, b, u):
    return tuple(int(p + (q - p) * u) for p, q in zip(a, b))


def resistor_bank():
    m = Machine('resistor_bank')
    m.particle = 'create:block/andesite_casing'
    for name in ('resistor_bank', 'resistor_bank_hot'):
        b = m.model(name, like='resistor_bank')
        hot = name.endswith('hot')
        b.box((0, 0, 0), (16, 3, 16), {'*': block(ANDESITE), 'up': plate(ANDESITE) + tint(-1, 1, 1, 14, 14), 'down': plate(ANDESITE)})
        for x in (0, 14):
            b.box((x, 3, 0), (x + 2, 13, 16), {'*': block(ANDESITE), 'ew': casing(ANDESITE, SPRUCE, open='tb') + studs((3, 1), (12, 1), (3, 8), (12, 8))})
        for y in (4, 9):
            for z in (1, 6, 11):
                b.box((2, y, z), (14, y + 4, z + 4), {'*': coil_wire(hot), 'ew': None}, light=10 if hot else 0)
        b.box((0, 13, 0), (16, 16, 16), {'*': block(ANDESITE), 'up': casing(ANDESITE, ANDESITE, grain='flat') + vent(4, 3, 8, 2, mat=IRON) + vent(4, 12, 8, 2, mat=IRON)})
        b.terminal(5, 19, 8, '0'), b.terminal(11, 19, 8, '0')
    m.save()


# ------------------------------------------------------------------------------------ electric heater
HEAT = {None: None, 'heated': ((255, 206, 96), (232, 96, 28), (120, 36, 20)), 'superheated': ((214, 246, 255), (86, 188, 246), (24, 70, 130))}


@skin
def element(c, heat):
    """A heating bar: a sheathed rod, dark when cold, glowing when on."""
    for y in range(c.h):
        for x in range(c.w):
            u = (y + 0.5) / c.h
            if heat:
                c.color(x, y, _mix(heat[0], heat[1], min(1, u * 1.3) if c.h > 1 else 0.4))
                c.lit[y, x] = True
            else:
                c.set(x, y, STEEL, 6.8 - 2.6 * u)


@skin
def hob(c, heat):
    """The plate a basin stands on: cast iron with the element's spiral let into it."""
    plate.paint(c, IRON, 4.4, 'rough')
    ring = [(3, 3, 12, 3), (12, 3, 12, 12), (3, 12, 12, 12), (3, 6, 3, 12), (3, 6, 9, 6), (9, 6, 9, 9), (6, 9, 9, 9)]
    for x0, y0, x1, y1 in ring:
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                if heat:
                    c.color(x, y, heat[0] if (x + y) % 7 < 4 else heat[1])
                    c.lit[y, x] = True
                else:
                    c.set(x, y, FIREBRICK, 2.4)
                    c.add(x + 1, y + 1, 0)


def electric_heater():
    m = Machine('electric_heater')
    m.particle = 'create:block/andesite_casing'
    for key, heat in HEAT.items():
        b = m.model('electric_heater' + (f'_{key}' if key else ''), like='electric_heater')
        lum = {None: 0, 'heated': 12, 'superheated': 15}[key]
        b.box((0, 0, 0), (16, 3, 16), {'*': block(ANDESITE), 'up': dark(FIREBRICK, 2), 'down': plate(ANDESITE)})
        frame(b, 3, 13, ANDESITE)
        back = flat(FIREBRICK, 2.6) + _bricks()
        b.box((3, 3, 3), (13, 13, 13), {'sides': back})
        for y in (4, 7, 10):
            b.box((2, y, 1), (14, y + 2, 2), {'*': element(heat)}, light=lum)
            for x in (1, 14):
                b.box((x, y, 2), (x + 1, y + 2, 14), {'*': element(heat)}, light=lum)
        b.box((0, 13, 0), (16, 16, 16), {'*': block(IRON, base=4.6), 'sides': block(IRON, base=4.6) + rivets(1, mat=ZINC), 'up': hob(heat)})
        # the connection box at the back
        b.box((3, 4, 13), (13, 12, 14), {'*': block(BAKELITE), 'south': plate(BAKELITE)})
        b.terminal(5, 8, 16, '+', 'south', base=0), b.terminal(11, 8, 16, '-', 'south', base=0)
    m.save()


@skin
def _bricks(c):
    for y in range(c.h):
        for x in range(c.w):
            if y % 3 == 2 or (x + (y // 3 % 2) * 3) % 6 == 5:
                c.set(x, y, FIREBRICK, 1)
            elif y % 3 == 0:
                c.add(x, y, 0.8)


# ----------------------------------------------------------------------------------------- electrodes
def electrodes():
    m = Machine('electrodes')
    m.particle = 'create:block/copper_casing'
    b = m.model('electrodes')
    for x in (0, 13):  # two brackets that sit on the basin's rim
        b.box((x, 0, 2), (x + 3, 2, 14), block(COPPER))
        b.box((x, 2, 2), (x + 3, 7, 5), block(COPPER)), b.box((x, 2, 11), (x + 3, 7, 14), block(COPPER))
        b.box((x, 7, 2), (x + 3, 9, 14), {'*': block(COPPER), 'ew': block(COPPER) + rivets(0, mat=BRASS)})
        for z in (2, 11):
            b.box((x + 0.5, 9, z + 0.5), (x + 2.5, 10, z + 2.5), block(PORCELAIN))
    b.box((0, 10, 3), (16, 12, 5), block(BRASS)), b.box((0, 10, 11), (16, 12, 13), block(ZINC, base=4))
    for i, x in enumerate((3, 6, 9, 12)):  # carbon anodes, zinc cathodes
        x -= 0.5
        mat, bar, z = (RUBBER, BRASS, 3) if i % 2 == 0 else (ZINC, ZINC, 12)
        sk = {'*': block(mat), 'ew': plate(mat, grain='rough')}
        b.box((x, -12, 4), (x + 2, 9, 12), sk)
        b.box((x, 9, 4 if i % 2 == 0 else 11), (x + 2, 10, 5 if i % 2 == 0 else 12), block(bar))
    b.terminal(2, 15, 4, '+'), b.terminal(14, 15, 12, '-')
    m.save()


# ---------------------------------------------------------------------------------------- thermopile
@skin
def couples(c, burnt):
    """Zinc and constantan blocks by turns, mica between them."""
    for x in range(c.w):
        k = x // 2 % 2
        for y in range(c.h):
            if burnt:
                c.set(x, y, RUBBER if (x * 5 + y * 3) % 7 else FIREBRICK, 2.6 + (0.8 if x % 2 == 0 else -1))
            else:
                c.set(x, y, ZINC if k else COPPER, (5.4 if x % 2 == 0 else 3.4) - (0.9 if y == c.h - 1 else 0))


def thermopile():
    m = Machine('thermopile')
    m.particle = 'create:block/andesite_casing'
    for series in (False, True):
        for burnt in (False, True):
            b = m.model('thermopile' + ('_series' if series else '') + ('_burnt' if burnt else ''), like='thermopile')
            b.box((0, 0, 0), (16, 2, 16), {'*': block(IRON), 'ends': plate(IRON, grain='rough')})
            for i, y in enumerate((2, 5)):
                b.box((1, y, 1), (15, y + 2, 15), {'sides': couples(burnt)})
                b.box((0.5, y + 2, 0.5), (15.5, y + 3, 15.5), {'*': block(BAKELITE)}) if i == 0 else None
            b.box((0, 7, 0), (16, 9, 16), {'*': block(COPPER), 'ends': plate(COPPER)})
            for x in (1, 5, 9, 13):
                b.box((x, 9, 1), (x + 2, 14, 15), {'*': block(COPPER), 'ew': block(COPPER, grain='gloss')})
            b.box((0, 11, 3), (16, 12, 4), block(BRASS)), b.box((0, 11, 12), (16, 12, 13), block(BRASS))
            b.box((0, 12, 5), (16, 14, 11), {'*': block(BAKELITE), 'up': plate(BAKELITE)})
            links = ((7, 8),) if series else ((5, 6), (10, 11))
            for z0, z1 in links:  # the straps that put the two halves in series or side by side
                b.box((6, 14, z0 - (1 if series else 0)), (10, 15, z1 + (0 if not series else 1)), block(BRASS, base=5))
            b.terminal(3, 17, 8, '+'), b.terminal(13, 17, 8, '-')
    m.save()


# ------------------------------------------------------------------------------------------- magnets
@skin
def scorch(c):
    for y in range(c.h):
        for x in range(c.w):
            if (x * 7 + y * 5) % 11 == 0:
                c.color(x, y, (214, 92, 34))
            elif c.m[y, x] >= 0:
                c.set(x, y, RUBBER, max(0.6, c.t[y, x] - 1.8))


POLE = rings((8, IRON, 3), (7.3, IRON, 5.4), (5, COPPER, 4), (3.6, IRON, 5.6))


DISC, CORE = ((5, 7), (7, 5)), ((4, 6), (6, 4))


def electromagnet():
    m = Machine('electromagnet')
    m.particle = 'create:block/industrial_iron_block'
    for burnt in (False, True):
        tail = '_burnt' if burnt else ''
        wind = winding('h', every=0, base=4.4) + (scorch() if burnt else Skin())
        side = turned(IRON, 'v', base=4.6, depth=1.6)
        h = m.model('electromagnet' + tail, like='electromagnet')
        drum(h, 7, 0, 2, side + band(1, 1, IRON, axis='h'), rings((7, IRON, 4)), POLE_END(burnt), shape=DISC)
        drum(h, 6, 2, 6, wind, None, shape=CORE)
        drum(h, 7, 6, 9, side, rings((7, IRON, 4.4), (4, IRON, 5)), shape=DISC)
        # lifting eye and terminal box on top
        h.box((5, 9, 2), (11, 11, 9), {'*': block(IRON, base=4.8), 'up': plate(IRON) })
        h.box((6, 11, 4), (7, 14, 7), block(STEEL)), h.box((9, 11, 4), (10, 14, 7), block(STEEL))
        h.box((6, 14, 4), (10, 16, 7), block(STEEL))
        h.box((3, 9, 10), (13, 11, 14), {'*': block(BAKELITE), 'up': plate(BAKELITE)})
        h.terminal(5.5, 14, 12, '+', base=1), h.terminal(10.5, 14, 12, '-', base=1)
        f = m.model('electromagnet_floor' + tail, like='electromagnet')
        f.box((1, 0, 1), (15, 2, 15), {'*': block(IRON), 'up': plate(IRON) + rivets(2, mat=ZINC)})
        f.box((4, 2, 3), (12, 7, 10), {'*': plate(IRON)})
        f.off = np.array([0, 7, 0])
        drum(f, 7, 0, 3, side, rings((7, IRON, 4)), shape=DISC)
        drum(f, 6, 3, 7, wind, None, shape=CORE)
        drum(f, 7, 7, 9, side, POLE_END(burnt), shape=DISC)
        f.off = np.zeros(3)
        f.box((3, 2, 10), (13, 6, 14), {'*': block(BAKELITE)})
        f.terminal(5.5, 4, 16, '+', 'south', base=0), f.terminal(10.5, 4, 16, '-', 'south', base=0)
    m.save()


def POLE_END(burnt):
    return rings((8, IRON, 3), (7.3, IRON, 5.4), (5, RUBBER if burnt else COPPER, 3 if burnt else 4.4), (3.5, IRON, 5.6))


@skin
def poles(c, lit=False):
    """Steel poles with brass between them, across the lifting face."""
    for y in range(c.h):
        for x in range(c.w):
            i = x % 5
            if i == 4:
                c.set(x, y, BRASS, 3.6)
            else:
                c.set(x, y, STEEL, (6.6, 5.6, 5.4, 4)[i] + (0.6 if y == 0 else -1 if y == c.h - 1 else 0))


@skin
def flag(c, on):
    bevel(c, BRASS, hi=6.4, lo=3)
    for y in range(1, c.h - 1):
        for x in range(1, c.w - 1):
            c.set(x, y, RED if on else CREAM, 5 if y > 1 else 3.4)
    if on:
        for x in range(2, c.w - 2):
            c.set(x, c.h // 2, CREAM, 6)


def lifting_magnet():
    m = Machine('lifting_magnet')
    m.particle = 'create:block/industrial_iron_block'
    for floor in (False, True):
        for on in (False, True):
            for burnt in (False, True):
                b = m.model('lifting_magnet' + ('_floor' if floor else '') + ('_on' if on else '') + ('_burnt' if burnt else ''), like='lifting_magnet')
                case = plate(IRON, base=4.4)
                wind = winding('v', base=4.4) + (scorch() if burnt else Skin())
                body = 7 if floor else 0
                if floor:
                    b.box((1, 0, 1), (15, 2, 15), {'*': block(IRON), 'up': plate(IRON)})
                    b.box((3, 2, 3), (13, 7, 10), plate(IRON))
                y0, y1 = body, body + 9
                pole_y = (y1 - 2, y1) if floor else (0, 2)
                yoke_y = (y0, y0 + 3) if floor else (6, 9)
                coil_y = (yoke_y[1], pole_y[0]) if floor else (2, 6)
                b.box((1, pole_y[0], 1), (15, pole_y[1], 15), {'*': block(STEEL), 'up' if floor else 'down': poles()})
                b.box((2, coil_y[0], 2), (14, coil_y[1], 14), {'sides': wind})
                b.box((1, yoke_y[0], 1), (15, yoke_y[1], 15), {'*': block(IRON, base=4.6), 'ends': case})
                for x in (1, 13):  # pillars that clamp poles to yoke
                    for z in (1, 13):
                        b.box((x, coil_y[0], z), (x + 2, coil_y[1], z + 2), {'sides': block(IRON, base=4.6)})
                b.box((5, coil_y[0], 0.5), (11, coil_y[1], 2), {'*': block(BRASS), 'north': flag(on)})
                if floor:
                    b.box((1, 2, 10), (15, 6, 14), {'*': block(BAKELITE), 'south': plate(BAKELITE)})
                else:
                    b.box((4, 9, 2), (12, 11, 9), {'*': block(IRON, base=4.8), 'up': plate(IRON)})
                    for x in (5, 10):
                        b.box((x, 11, 4), (x + 1, 14, 7), block(STEEL))
                    b.box((5, 14, 4), (11, 16, 7), block(STEEL))
                    b.box((1, 9, 10), (15, 11, 14), {'*': block(BAKELITE), 'up': plate(BAKELITE)})
                for x, pol in ((2, '+'), (6, '-'), (10, '+'), (14, '-')):
                    b.terminal(x, 4, 16, pol, 'south', size=2, base=0) if floor else b.terminal(x, 13, 12, pol, size=2, base=0)
    m.save()


if __name__ == '__main__':
    run(battery, nickel_iron_battery, capacitor_bank, resistor_bank, electric_heater, electrodes, thermopile, electromagnet, lifting_magnet)
