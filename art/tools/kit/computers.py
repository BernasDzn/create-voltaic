"""What a computer is built of: backplane, bus duct, LED screen and keyboard, and their block states."""
import json

from shapes import *

MASK = ('#1d3f35', '#295643', '#2f604b', '#35694f')  # the boards' own mask, dark to light


@skin
def sockets(c, x=2, y=2, w=12, rows=3):
    """The board of a backplane with long connectors on it, two rows of gold in each."""
    for j in range(12):
        for i in range(w):
            e = 0 if i == 0 or j == 0 else 3 if (i * 7 + j * 5) % 11 == 0 else 1 if (i + 3 * j) % 7 == 0 else 2
            c.color(x + i, y + j, _hex(MASK[e]))
    for k in range(rows):
        top = y + 4 * k
        for i in range(1, w - 1):
            for j, tone in enumerate((5.2, 2.2, 3.4)):
                c.set(x + i, top + j + (1 if k else 0) - (1 if k == rows - 1 and rows > 2 else 0), BAKELITE, tone)
            if 1 < i < w - 2 and i % 2 == 0:
                c.set(x + i, top + 1 + (1 if k else 0) - (1 if k == rows - 1 and rows > 2 else 0), BRASS, 6.4)


def backplane():
    m = Machine('backplane')
    b = m.model('backplane')
    b.box((0, 0, 0), (16, 16, 16), {'*': casing(BRASS, DARKWOOD) + sockets() + rivets(0)})
    m.save()


# ---------------------------------------------------------------------------------------- bus duct
@skin
def ribbon(c, along='h', base=4.6):
    """A side of a duct: a flat cable between two brass rails, its first wire red."""
    n = c.h if along == 'h' else c.w
    length = c.w if along == 'h' else c.h
    for i in range(n):
        for k in range(length):
            x, y = (k, i) if along == 'h' else (i, k)
            if i in (0, n - 1):
                c.set(x, y, BRASS, 6.2 if i == 0 else 3.2)
            elif i == 1:
                c.set(x, y, RED, 4.2)
            else:
                c.set(x, y, ZINC, base + (0.7 if i % 2 else -1.3))


SIDES = {'north': (2, -1), 'south': (2, 1), 'west': (0, -1), 'east': (0, 1), 'down': (1, -1), 'up': (1, 1)}
LOW, HIGH = 5, 11


def along(axis):
    """The skins of a piece of duct that lies along `axis`: which way its wires run on each face."""
    runs = {'north': 'h' if axis == 0 else 'v', 'up': 'h' if axis == 0 else 'v', 'east': 'h' if axis == 2 else 'v'}
    table = {'north': ribbon(runs['north']), 'south': ribbon(runs['north']), 'up': ribbon(runs['up']), 'down': ribbon(runs['up']),
             'east': ribbon(runs['east']), 'west': ribbon(runs['east'])}
    for fc, (a, _) in SIDES.items():
        if a == axis:
            table[fc] = dark(BAKELITE, 1)
    return table


def bus_duct():
    m = Machine('bus_duct')
    joint = m.model('bus_duct/joint')
    joint.box((4, 4, 4), (12, 12, 12), {'*': casing(BRASS, DARKWOOD, frame=1) + rivets(0)})
    for axis, name in enumerate('xyz'):
        b = m.model(f'bus_duct/straight_{name}')
        lo, hi = [LOW] * 3, [HIGH] * 3
        b.box(lo, hi, along(axis))
        lo, hi = [LOW - 0.5] * 3, [HIGH + 0.5] * 3
        lo[axis], hi[axis] = 7, 9
        b.box(lo, hi, {'*': block(BRASS, base=4.8)})  # a strap that holds the wires in
    for side, (axis, sign) in SIDES.items():
        b = m.model(f'bus_duct/{side}')
        lo, hi = [LOW] * 3, [HIGH] * 3
        lo[axis], hi[axis] = (HIGH, 16) if sign > 0 else (0, LOW)
        b.box(lo, hi, along(axis))
    item = m.model('item/bus_duct')
    item.box((0, LOW, LOW), (16, HIGH, HIGH), along(0))
    for x in (0, 14):
        item.box((x, 4, 4), (x + 2, 12, 12), {'*': block(BRASS), 'ew': casing(BRASS, BAKELITE, frame=1)})
    m.save()

    parts = []
    names = list(SIDES)
    for side in names:
        parts.append({'when': {side: 'true'}, 'apply': {'model': f'voltaic:block/bus_duct/{side}'}})
    pairs = {'x': ('west', 'east'), 'y': ('down', 'up'), 'z': ('north', 'south')}
    for axis, two in pairs.items():
        parts.append({'when': {s: str(s in two).lower() for s in names}, 'apply': {'model': f'voltaic:block/bus_duct/straight_{axis}'}})
    bends = [{a: 'true', b: 'true'} for i, a in enumerate(names) for b in names[i + 1:] if (a, b) not in (('north', 'south'), ('west', 'east'), ('down', 'up'))]
    ends = [{s: str(s == one).lower() for s in names} for one in names + [None]]
    parts.append({'when': {'OR': bends + ends}, 'apply': {'model': 'voltaic:block/bus_duct/joint'}})
    states('bus_duct', {'multipart': parts})


# -------------------------------------------------------------------------------------- LED screen
@skin
def matrix(c):
    """LEDs that are out: a dark face with a hint of their rows."""
    for y in range(c.h):
        for x in range(c.w):
            c.color(x, y, _hex(('#15171c', '#121318', '#101116')[(x % 2) + (y % 2)]))


def led_screen():
    m = Machine('led_screen')
    shell = casing(BRASS, DARKWOOD)
    back = shell + vent(4, 5, 8, 3, mat=DARKWOOD)
    whole = m.model('item/led_screen')
    body = m.model('led_screen/body')
    for b in (whole, body):
        b.box((0, 0, 1), (16, 16, 16), {'*': shell, 'south': back, 'north': matrix()})
    strip = {'*': block(BRASS, base=5), 'south': None}
    # the frame, one strip at a time: it goes round the whole screen, not round each block
    frame = {
        'top': (((0, 15, 0), (16, 16, 1)), {'top': 'true'}), 'bottom': (((0, 0, 0), (16, 1, 1)), {'bottom': 'true'}),
        'left': (((15, 1, 0), (16, 15, 1)), {'left': 'true'}), 'right': (((0, 1, 0), (1, 15, 1)), {'right': 'true'}),
        'left_high': (((15, 15, 0), (16, 16, 1)), {'left': 'true', 'top': 'false'}), 'left_low': (((15, 0, 0), (16, 1, 1)), {'left': 'true', 'bottom': 'false'}),
        'right_high': (((0, 15, 0), (1, 16, 1)), {'right': 'true', 'top': 'false'}), 'right_low': (((0, 0, 0), (1, 1, 1)), {'right': 'true', 'bottom': 'false'}),
    }
    parts = []
    for turn, facing in enumerate(('north', 'east', 'south', 'west')):
        def put(name, when):
            apply = {'model': f'voltaic:block/led_screen/{name}'}
            if turn:
                apply['y'] = 90 * turn
            parts.append({'when': {'facing': facing, **when}, 'apply': apply})
        put('body', {})
        for name, (_, when) in frame.items():
            put(name, when)
    for name, ((lo, hi), _) in frame.items():
        b = m.model(f'led_screen/{name}')
        b.box(lo, hi, strip)
        if '_' not in name:
            whole.box(lo, hi, strip)
    whole.box((1, 8, 0.98), (15, 15, 1), {'north': picture()}, solid=False)
    m.save()
    states('led_screen', {'multipart': parts})


@skin
def picture(c):
    """What the item shows: a prompt and a curve."""
    for y in range(c.h):
        for x in range(c.w):
            c.color(x, y, _hex('#15171c'))
    draw.paint(c, 1, 1, ['ggg.gg.......', '.............', '.....yy......', '..yyy..yy...y', '.y.......yyy.'], {'g': '#5fe07a', 'y': '#ffc24a'}, True)


# ----------------------------------------------------------------------------------------- keyboard
@skin
def keycaps(c, wide=(3,), mat=CREAM, odd=None):
    """A row of keys seen from above, two texels to a pixel: each lit on its top and left, a gap between."""
    x, k = 0, 0
    while x < c.w:
        w = wide[k % len(wide)]
        mt = odd.get(k, mat) if odd else mat
        for i in range(w):
            for y in range(c.h):
                if x + i < c.w:
                    t = 6.6 if y == 0 or i == 0 else 5.4
                    c.set(x + i, y, mt, 3.4 if y == c.h - 1 else t)
        if x + w < c.w:
            for y in range(c.h):
                c.set(x + w, y, BAKELITE, 1)
        x += w + 1
        k += 1


def keyboard():
    m = Machine('keyboard')
    b = m.model('keyboard')
    case = {'*': block(BRASS), 'ew': casing(BRASS, DARKWOOD, frame=1), 'up': plate(BAKELITE)}
    b.box((0, 0, 2), (16, 1, 14), {'*': block(BRASS)})
    b.box((0, 1, 2), (16, 2, 14), {'*': block(DARKWOOD), 'up': plate(DARKWOOD)})
    b.box((0, 2, 5), (16, 3, 14), {'*': block(DARKWOOD), 'up': plate(DARKWOOD)})
    b.box((0, 3, 8), (16, 4, 14), {'*': block(DARKWOOD), 'up': plate(DARKWOOD)})
    b.box((0, 4, 11), (16, 5, 14), {'*': casing(BRASS, DARKWOOD, frame=1), 'up': plate(BRASS) + label(3, 1, 7, 1, BAKELITE, rows=[]) + rivets(0)})
    b.box((13, 5, 12), (14, 5.5, 13), {'*': lens(LIT_RED, 4.6)}, light=15)

    def row(x0, x1, y, z, **k):
        front = keycaps(**k) + tint(-1.4)
        b.box((x0, y, z), (x1, y + 1, z + 2), {'up': keycaps(**k), 'north': front, 'south': flat(CREAM, 2.6), 'ew': flat(CREAM, 3.4)}, density=2)
    row(4, 12, 2, 2.5, wide=(16,))
    row(1, 3, 2, 2.5, wide=(4,), mat=PORCELAIN)
    row(13, 15, 2, 2.5, wide=(4,), mat=PORCELAIN)
    row(1, 15, 3, 5.5)
    row(1, 15, 4, 8.5, odd={0: RED, 6: BLUE})
    m.save()
    states('keyboard', {'variants': {f'facing={f}': {'model': 'voltaic:block/keyboard', **({'y': 90 * i} if i else {})}
                                     for i, f in enumerate(('north', 'east', 'south', 'west'))}})


# -------------------------------------------------------------------------------------------- ports
def port(name, front):
    """A case with the bus at its back and sides, and at the front what it is for."""
    m = Machine(name)
    b = m.model(name)
    shell = casing(BRASS, DARKWOOD)
    side = shell + sockets(4, 5, 8, 1) + rivets(0)
    b.box((0, 0, 1), (16, 16, 16), {'*': side, 'north': shell, 'up': shell + rivets(0), 'down': shell + rivets(0)})
    front(b)
    m.save()
    states(name, {'variants': {f'facing={f}': {'model': f'voltaic:block/{name}', **({'y': 90 * i} if i else {})}
                               for i, f in enumerate(('north', 'east', 'south', 'west'))}})


@skin
def readings(c):
    """Lines of figures in a dark window: what each is, and how much."""
    for y in range(c.h):
        for x in range(c.w):
            c.color(x, y, _hex('#1b1410' if 0 < x < c.w - 1 and 0 < y < c.h - 1 else '#120c0a'))
    for k, (words, figures) in enumerate((((1, 2, 3), (6, 7, 9)), ((1, 2), (7, 9)), ((1, 2, 3, 4), (6, 8, 9)), ((1, 3), (7, 8, 9)))):
        for x in words:
            c.color(x, 1 + 2 * k, _hex('#9a7b56'))
        for x in figures:
            c.color(x, 1 + 2 * k, _hex('#ffb547'))


def meter_port():
    def front(b):
        b.box((0, 0, 0), (16, 2, 1), {'*': block(BRASS)})
        b.box((0, 14, 0), (16, 16, 1), {'*': block(BRASS)})
        for x in (0, 14):
            b.box((x, 2, 0), (x + 2, 14, 1), {'*': block(BRASS)})
        b.box((2.5, 4.5, 0.5), (13.5, 13.5, 1), {'*': dark(), 'north': readings()}, light=9)
        b.box((3, 2.5, 0.5), (13, 3.5, 1), {'*': block(PORCELAIN)})
    port('meter_port', front)


DYES = ('#f9fffe', '#f9801d', '#c74ebd', '#3ab3da', '#fed83d', '#80c71f', '#f38baa', '#474f52', '#9d9d97', '#169c9c', '#8932b8', '#3c44aa',
        '#835432', '#5e7c16', '#b02e26', '#1d1d21')


@skin
def channels(c):
    """A lamp for each dye, four by four, the first at the top left."""
    for y in range(c.h):
        for x in range(c.w):
            c.set(x, y, BAKELITE, 1.4)
    for k, dye in enumerate(DYES):
        r, g, b = _hex(dye)
        for i in range(2):
            c.color(1 + 3 * (k % 4) + i, 1 + 2 * (k // 4), tuple(min(255, max(0, int(v * (1.0 if i else 0.8)))) for v in (r, g, b)))


def link_port():
    def front(b):
        b.box((0, 0, 0), (16, 1, 1), {'*': block(BRASS)})
        b.box((0, 15, 0), (16, 16, 1), {'*': block(BRASS)})
        for x in (0, 14):
            b.box((x, 1, 0), (x + 2, 15, 1), {'*': block(BRASS)})
        b.box((2, 8, 0), (14, 15, 1), {'*': block(BRASS), 'north': channels()})
        b.box((4, 0.5, 0.25), (12, 8, 1), {'*': block(BRASS), 'north': plate(BRASS) + inset(1, 1, 6, 6, DARKWOOD)})
    port('link_port', front)


@skin
def parcel(c):
    """A cardboard box with tape over it."""
    for y in range(c.h):
        for x in range(c.w):
            edge = 5.4 if y == 0 or x == 0 else 2.6 if y == c.h - 1 or x == c.w - 1 else 4.4
            c.color(x, y, _hex({5.4: '#d9ab73', 2.6: '#8a5f3a', 4.4: '#b98754'}[edge]))
    for y in range(c.h):
        c.color(c.w // 2 - 1, y, _hex('#efe0bd'))
        c.color(c.w // 2, y, _hex('#d6c296'))


def stock_port():
    def front(b):
        b.box((0, 0, 0), (16, 3, 1), {'*': block(BRASS), 'north': plate(BRASS) + label(5, 0, 6, 2, PORCELAIN, rows=[])})
        b.box((0, 13, 0), (16, 16, 1), {'*': block(BRASS), 'north': plate(BRASS) + rivets(1)})
        for x in (0, 14):
            b.box((x, 3, 0), (x + 2, 13, 1), {'*': block(BRASS)})
        b.box((2, 3, 0.9), (14, 13, 1), {'*': dark()})
        b.box((3, 3, 0.3), (9, 9, 1), {'*': parcel()})
        b.box((9.5, 3, 0.4), (13, 6, 1), {'*': parcel()})
        b.box((11, 14, -0.25), (13, 15, 0), {'*': lens(LIT_GREEN, 4.6)}, light=15)
    port('stock_port', front)


def states(name, table):
    with open(os.path.join(ASSETS, 'blockstates', name + '.json'), 'w') as f:
        json.dump(table, f, indent=2)
        f.write('\n')


def _hex(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


if __name__ == '__main__':
    states('backplane', {'variants': {'': {'model': 'voltaic:block/backplane'}}})
    run(backplane, bus_duct, led_screen, keyboard, meter_port, link_port, stock_port)
