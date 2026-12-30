#!/usr/bin/env python3
"""Solar power: the panel in its five tilts, the sun tracker, the solar charger, and the cell they are made of.

SolarPanelBlock.PLANES and SunTrackerBlock have the same places: a panel is one pixel thick about its plane."""
from inverter import LAMPS, STRAIGHT, knob, mark, none
from shapes import *

FRAME = BRASS
SILVER = ZINC


@skin
def cells(c, burnt=False):
    """Nine dark blue cells behind glass in a thin frame, the sky mirrored across them."""
    block.paint(c, FRAME, 4.8, 'flat')
    c.rect(1, 1, c.w - 2, c.h - 2, IRON, 1.2)
    xs = [round(1 + k * (c.w - 1) / 3) for k in range(4)]
    ys = [round(1 + k * (c.h - 1) / 3) for k in range(4)]
    for j in range(3):
        for i in range(3):
            x0, x1, y0, y1 = xs[i], xs[i + 1] - 1, ys[j], ys[j + 1] - 1
            for y in range(y0, y1):
                for x in range(x0, x1):
                    t = 2.7 + 0.5 * ((i + j) % 2)
                    if (x + y) % 15 in (4, 5, 6):
                        t += 1.3
                    if y == y0:
                        t += 0.5
                    c.set(x, y, BLUE, t)
                if x1 - x0 > 3:
                    c.set((x0 + x1) // 2, y, BLUE, 4.7)  # the wire that gathers the current
            for x, y in ((x0, y0), (x1 - 1, y1 - 1)):
                c.set(x, y, IRON, 1.6)
    if burnt:
        for x, y, r in ((4, 5, 3.4), (10, 9, 2.6), (12, 3, 1.8)):
            for yy in range(1, c.h - 1):
                for xx in range(1, c.w - 1):
                    d = math.hypot(xx - x, yy - y)
                    if d < r:
                        c.set(xx, yy, BAKELITE, 1 + 0.7 * d)
                    elif d < r + 1.3:
                        c.set(xx, yy, SPRUCE, 2.6)


@skin
def back(c):
    """The white sheet behind the cells."""
    block.paint(c, FRAME, 4.2, 'flat')
    surface(c, PORCELAIN, 1, 1, c.w - 2, c.h - 2, base=4.4, grain='flat')


def slab(b, upright, y, z, half, burnt=False, rot=None):
    face, edge = cells(burnt), block(FRAME, base=4.6)
    if upright:
        b.box((0, y - half, z - 0.5), (16, y + half, z + 0.5), {'*': edge, 'north': face, 'south': back()}, rot=rot)
        b.box((6, y + half - 5, z + 0.5), (10, y + half - 2, z + 1.5), block(BAKELITE), rot=rot)
    else:
        b.box((0, y - 0.5, z - half), (16, y + 0.5, z + half), {'*': edge, 'up': face, 'down': back()}, rot=rot)
        b.box((6, y - 1.5, z + half - 5), (10, y - 0.5, z + half - 2), block(BAKELITE), rot=rot)


def posts(b, y0, y1, z0, z1):
    for x in (2, 12):
        b.box((x, y0, z0), (x + 2, y1, z1), block(ANDESITE, base=4.6))


def stand(b):
    """What it stands on: a rail in front that carries the terminals, one behind, two between."""
    b.box((0, 0, 3), (16, 4, 4), {'*': block(ANDESITE, base=4.6), 'north': plate(ANDESITE)})
    b.box((0, 0, 12), (16, 1, 14), block(ANDESITE, base=4.2))
    posts(b, 0, 1, 4, 12)
    b.terminal(3, 2, 0, '+', 'north'), b.terminal(13, 2, 0, '-', 'north')


def solar_panel():
    m = Machine('solar_panel')
    m.particle = 'create:block/andesite_casing'
    for burnt in (False, True):
        end = '_burnt' if burnt else ''
        for tilt in range(5):
            b = m.model(f'solar_panel/tilt_{tilt}{end}', like=f'solar_panel/tilt_{tilt}')
            if tilt == 4:
                b.box((0, 0, 13), (16, 3, 16), {'*': block(ANDESITE, base=4.6), 'ns': plate(ANDESITE)})
                b.terminal(3, 1.5, 11, '+', 'north', base=0), b.terminal(13, 1.5, 11, '-', 'north', base=0)
                posts(b, 3, 15, 14.5, 16)
                slab(b, True, 9.5, 14, 6.5, burnt)
                continue
            stand(b)
            if tilt == 0:
                posts(b, 1, 5, 12, 14)
                posts(b, 4, 5, 3, 4)
                slab(b, False, 5.5, 8, 8, burnt)
            elif tilt == 1:
                posts(b, 1, 9, 12, 14)
                posts(b, 4, 5, 3, 4)
                slab(b, False, 7.5, 8, 8, burnt, ('x', -22.5, (8, 7.5, 8)))
            elif tilt == 2:
                posts(b, 1, 11, 11, 13)
                slab(b, False, 9, 8, 8, burnt, ('x', -45, (8, 9, 8)))
            else:
                posts(b, 1, 12, 12, 14)
                posts(b, 10, 12, 9, 12)
                slab(b, True, 8, 8, 8, burnt, ('x', 22.5, (8, 8, 8)))
    straps(m, 'solar_panel/join', 1, 3, 1)
    straps(m, 'solar_panel/join_upright', 1, 2, 12)
    m.save()


def straps(m, name, y0, y1, z):
    """The copper from terminal to terminal of two panels in a row: each has a half of it."""
    for side, x0, x1 in (('plus', 0, 2), ('minus', 14, 16)):
        m.model(f'{name}_{side}').box((x0, y0, z), (x1, y1, z + 1), block(COPPER, open='lr'))


def tracker_base(b):
    b.box((0, 0, 2), (16, 2, 3), {'*': block(ANDESITE, base=4.6), 'north': plate(ANDESITE)})
    b.box((0, 0, 12), (16, 1, 14), block(ANDESITE, base=4.2))
    b.terminal(3, 1.5, 0, '+', 'north', base=0), b.terminal(13, 1.5, 0, '-', 'north', base=0)
    # two bearings for the axle, and the motor's gearbox between them
    for x in (1, 13):
        b.box((x, 0, 3), (x + 2, 1, 12), block(ANDESITE, base=4.2))
        b.box((x, 1, 6), (x + 2, 4, 10), block(ANDESITE, base=4.4))
        b.box((x, 4, 7), (x + 2, 9, 9), {'*': block(ANDESITE, base=4.6), 'ew': block(ANDESITE) + draw(0, 1, ['##', '##'], {'#': (IRON, 1)})})
    b.box((4, 0, 5), (12, 1, 11), block(IRON, base=3.6))
    b.box((5, 1, 6), (11, 4, 10), {'*': casing(BRASS, IRON, frame=1), 'up': casing(BRASS, IRON, frame=1) + hole(1, 1, 4, 2)})
    b.box((9, 1, 4), (11, 3, 6), {'*': turned(COPPER, 'h'), 'north': block(COPPER)})


def tracker_head(r, burnt=False, rot=None):
    """What turns: everything about the axle, x at y 8, z 8."""
    r.box((0, 7, 7), (16, 9, 9), {'ew': plate(IRON), '*': turned(ZINC, 'h')}, rot=rot)
    # the part of a cogwheel that the gearbox takes hold of
    r.box((7, 5, 5), (9, 7, 11), {'*': block(SPRUCE), 'down': draw(0, 0, ['##', '..'] * 3, {'#': (SPRUCE, 5), '.': (SPRUCE, 1.6)})}, rot=rot)
    r.box((7, 4, 6), (9, 5, 10), {'*': block(SPRUCE), 'down': draw(0, 0, ['##', '..'] * 2, {'#': (SPRUCE, 5), '.': (SPRUCE, 1.6)})}, rot=rot)
    slab(r, False, 9.5, 8, 7, burnt, rot)
    # its two photocells, back to back
    r.box((7, 10, 7), (9, 11, 9), {'*': block(BRASS, base=5), 'ns': lens(AMBER, core=1.5)}, rot=rot)


def sun_tracker():
    m = Machine('sun_tracker')
    m.particle = 'create:block/andesite_casing'
    tracker_base(m.model('sun_tracker'))
    for burnt in (False, True):
        tracker_head(m.model('sun_tracker/panel' + ('_burnt' if burnt else ''), like='sun_tracker/panel', parent=None), burnt)
    whole = m.model('sun_tracker/item')
    tracker_base(whole), tracker_head(whole, rot=('x', -22.5, (8, 8, 8)))
    straps(m, 'sun_tracker/join', 1, 2, 1)
    m.save()


SUN = ['#.#.#', '.###.', '#####', '.###.', '#.#.#']
CELL = ['.##.', '####', '#..#', '#..#', '####']


def solar_charger():
    m = Machine('solar_charger')
    m.particle = 'create:block/brass_casing'
    for lamp in LAMPS:
        b = m.model('solar_charger' + ('' if lamp == 'off' else '_' + lamp), like='solar_charger')
        b.box((0, 0, 4), (16, 1, 16), {'*': block(IRON, base=3.6), 'down': plate(IRON)})
        b.box((1, 1, 6), (15, 12, 15), {'*': block(ANDESITE), 'ew': casing(BRASS, ANDESITE), 'south': casing(BRASS, ANDESITE) + vent(3, 3, 8, 3) + rivets(1, mat=ZINC)})
        b.box((1, 1, 5), (15, 12, 6), {'*': block(BRASS), 'north': casing(BRASS, ANDESITE, frame=1) + inset(2, 1, 10, 4, mat=BAKELITE, base=1)
              + draw(1, 6, SUN, {'#': (AMBER, 6)}) + draw(9, 6, CELL, {'#': (CREAM, 5.5)})})
        b.ring((2, 6, 4), (14, 12, 5), (3, 7, 13, 11), {'*': block(BRASS), 'north': block(BRASS, base=5)}, corners=1)
        colours = LAMPS[lamp]
        b.box((7, 5, 4.5), (9, 6, 5), {'*': glow(*colours) if colours else block(LEAD, base=3)}, solid=False, light=10 if colours else 0)
        b.box((6.5, 1.5, 4), (9.5, 4.5, 5), {'*': block(BAKELITE, base=4), 'north': block(BAKELITE, base=4.6) + knob_mark()})
        b.box((0, 12, 4), (16, 13, 16), {'*': block(BRASS), 'up': casing(BRASS, IRON, grain='flat'), 'down': plate(IRON)})
        b.terminal(0, 4, 13, 'e', 'west', stem=0, base=0)
        b.terminal(13, 16, 7, '+'), b.terminal(13, 16, 12, '-')
        b.terminal(3, 16, 7, '+'), b.terminal(3, 16, 12, '-')
        for x in (5, 7, 9):  # what cools its transistors
            b.box((x, 13, 6), (x + 1, 15, 14), {'*': block(ZINC, base=4.2), 'up': block(ZINC, base=5)})
        b.box((10.5, 13, 6), (11, 15, 14), {'*': block(ZINC, base=4.2), 'up': block(ZINC, base=5)})
    m.save()


@skin
def knob_mark(c):
    bevel(c, BAKELITE, hi=6, lo=1.4)
    c.set(c.w // 2, 0, CREAM, 6)


def solar_cell():
    """The item: a wafer with its corners cut, two wires down it and fine ones across."""
    ramp = [tuple(v) for v in RAMPS[BLUE]]
    wire = [tuple(v) for v in RAMPS[ZINC]]
    im = Image.new('RGBA', (16, 16))
    for y in range(2, 14):
        for x in range(2, 14):
            i, j = x - 2, y - 2
            if min(i, 11 - i) + min(j, 11 - j) < 2:
                continue
            edge = min(i, 11 - i, j, 11 - j) == 0 or min(i, 11 - i) + min(j, 11 - j) == 2
            t = 3 + ((i + j) % 14 in (6, 7, 8)) * 1.4 + (j % 3 == 1) * 0.6
            if edge:
                t = 5.6 if i < 2 or j < 2 else 1.4
            col = ramp[int(max(0, min(8, round(t))))]
            if i in (3, 8) and not edge:
                col = wire[6 if (i + j) % 14 in (6, 7, 8) else 5]
            im.putpixel((x, y), (*col, 255))
    im.save(os.path.join(ASSETS, 'textures/item/solar_cell.png'))


if __name__ == '__main__':
    run(solar_panel, sun_tracker, solar_charger, solar_cell)
