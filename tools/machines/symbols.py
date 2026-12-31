"""Circuit symbols, drawn in lines, for the diagrams of the machines (see diagram.py).

A symbol is measured in pixels, U of them to a step of the grid that wires run on; its pins sit on
the grid. `Symbol.strokes` are (what, role, points): what is 'l' for joined lines, 'f' for a filled
shape, 't' for a word in the middle of a point; the role says which ink.
"""
import math

U = 6
RIGHT, DOWN, LEFT, UP = range(4)
DX, DY = (1, 0, -1, 0), (0, 1, 0, -1)


def circle(x, y, r, a0=0, a1=360, n=None):
    n = n or max(6, int(abs(a1 - a0) / 360 * (10 + 2 * r)))
    return [round(v, 2) for i in range(n + 1) for a in [math.radians(a0 + (a1 - a0) * i / n)]
            for v in (x + r * math.cos(a), y + r * math.sin(a))]


class Symbol:
    """pins: {lead: (x, y, direction it points in)}, in steps. body: boxes no wire may cross, in steps, edges and all.

    turns: the ways it may stand, r + 4 when mirrored left to right first, r quarter turns clockwise after that.
    """

    def __init__(self, name, pins, body, strokes, turns=(0,), label='side'):
        self.name, self.pins, self.body, self.strokes = name, pins, body, strokes
        self.turns, self.label = turns, label


def turned(t, x, y):
    if t & 4:
        x = -x
    for _ in range(t & 3):
        x, y = -y, x
    return x, y


def aimed(t, d):
    x, y = turned(t, DX[d], DY[d])
    return next(i for i in range(4) if (DX[i], DY[i]) == (x, y))


def flip(strokes, sx=1, sy=1):
    return [(k, r, p if k == 't' else [v * (sx if i % 2 == 0 else sy) for i, v in enumerate(p)]) for k, r, p in strokes]


def leads(gap, reach=2 * U):
    return [('l', 'o', [-reach, 0, -gap, 0]), ('l', 'o', [gap, 0, reach, 0])]


ALONG = {'1': (-2, 0, LEFT), '2': (2, 0, RIGHT)}
FLAT = [(-2, 0, 2, 0)]
WIDE = [(-2, 0, 2, 0), (-1, -1, 1, 1)]
EITHER = (0, 1, 2, 3)


def two(name, strokes, gap, names=('1', '2'), body=FLAT, label='side'):
    return Symbol(name, {names[0]: ALONG['1'], names[1]: ALONG['2']}, body, leads(gap) + strokes, EITHER, label)


def zigzag(x0, x1, h=3):
    s = (x1 - x0) / 12
    pts = [x0, 0]
    for i, k in enumerate((1, 3, 5, 7, 9, 11)):
        pts += [round(x0 + k * s, 2), h if i % 2 else -h]
    return pts + [x1, 0]


def bumps(x0, x1, n, up=1):
    r = (x1 - x0) / n / 2
    return [v for i in range(n) for v in circle(x0 + r * (2 * i + 1), 0, r, 180, 180 + up * 180, 6)]


def arrow(x0, y0, x1, y1, role='o', head=3):
    a = math.atan2(y1 - y0, x1 - x0)
    tips = [(round(x1 - head * math.cos(a + s), 2), round(y1 - head * math.sin(a + s), 2)) for s in (-0.5, 0.5)]
    return [('l', role, [x0, y0, x1, y1]), ('f', role, [x1, y1, *tips[0], *tips[1]])]


def rays(x, y, role='o', out=True):
    """Two arrows of light, leaving up to the right or coming in from there."""
    s = []
    for dx in (0, 4):
        a, b = (x + dx, y), (x + dx + 4, y - 4)
        s += arrow(*a, *b, role, 2.5) if out else arrow(*b, *a, role, 2.5)
    return s


DIODE = [('f', 'o', [-3, -3, -3, 3, 3, 0]), ('l', 'o', [3, -3, 3, 3])]
CAN = [(-2, -1, 2, 1)]


def ring(r, role='o'):
    return ('l', role, circle(0, 0, r))


def tee(kind):
    """A transistor in its circle: control lead left, the way in on top, the way out below."""
    pins = {'B': (-2, 0, LEFT), 'C': (1, -2, UP), 'E': (1, 2, DOWN)}
    s = [('l', 'g', circle(1.5, 0, 9.5))]
    s += [('l', 'o', [-12, 0, -3, 0]), ('l', 'o', [-3, -5.5, -3, 5.5]), ('l', 'o', [-3, -2.5, 6, -7, 6, -12])]
    if kind == 'NPN':
        s += [('l', 'o', [-3, 2.5, 6, 7, 6, 12])] + arrow(-3, 2.5, 4.2, 6.1)[1:]
    if kind == 'PNP':
        s += [('l', 'o', [-3, 2.5, 6, 7, 6, 12])] + arrow(6, -7, -1.5, -3.2)[1:]
    if kind == 'DARLINGTON':
        s = s[:3] + [('l', 'o', [-3, -2.5, 6, -7, 6, -12]), ('l', 'o', [-3, 2.5, 0.5, 4.2]), ('l', 'o', [0.5, 1, 0.5, 7]),
                     ('l', 'o', [0.5, 2.5, 6, -1.5, 6, -7]), ('l', 'o', [0.5, 5, 6, 8, 6, 12])] + arrow(0.5, 5, 5, 7.5)[1:]
    if kind == 'IGBT':
        s = [s[0], ('l', 'o', [-12, 0, -5, 0]), ('l', 'o', [-5, -5, -5, 5]), ('l', 'o', [-2.5, -5.5, -2.5, 5.5]),
             ('l', 'o', [-2.5, -2.5, 6, -7, 6, -12]), ('l', 'o', [-2.5, 2.5, 6, 7, 6, 12])] + arrow(-2.5, 2.5, 4.2, 6.1)[1:]
    if kind in ('NMOS', 'PMOS'):
        s = [s[0], ('l', 'o', [-12, 0, -5, 0]), ('l', 'o', [-5, -5, -5, 5])]
        s += [('l', 'o', [-2.5, y - 1.6, -2.5, y + 1.6]) for y in (-5, 0, 5)]
        s += [('l', 'o', [-2.5, -5, 6, -5, 6, -12]), ('l', 'o', [-2.5, 5, 6, 5, 6, 12]), ('l', 'o', [6, 5, 6, 0, -2.5, 0])]
        s += arrow(4, 0, -1.8, 0)[1:] if kind == 'NMOS' else arrow(-2, 0, 3.5, 0)[1:]
    if kind == 'JFET':
        s = [s[0], ('l', 'o', [-12, 0, -3, 0]), ('l', 'o', [-3, -6, -3, 6]), ('l', 'o', [-3, -4, 6, -4, 6, -12]),
             ('l', 'o', [-3, 4, 6, 4, 6, 12])] + arrow(-9, 0, -3.5, 0)[1:]
    if kind in ('NMOS', 'PMOS', 'JFET'):
        pins = {'G': pins['B'], 'D': pins['C'], 'S': pins['E']}
    if kind == 'IGBT':
        pins = {'G': pins['B'], 'C': pins['C'], 'E': pins['E']}
    if kind in ('PNP', 'PMOS'):  # its current comes from above
        pins = {k: (x, -y, {UP: DOWN, DOWN: UP}.get(d, d)) for k, (x, y, d) in pins.items()}
        s = flip(s, 1, 1) if kind == 'PNP' else flip(s, 1, -1)
        if kind == 'PNP':
            pins = {'B': pins['B'], 'C': pins['C'], 'E': pins['E']}
    return Symbol(kind, pins, [(-2, 0, -1, 0), (-1, -2, 2, 2)], s, (0, 4))


def gate(kind, n):
    """n inputs on the left, the output on the right. kind: AND OR XOR NOT BUF, N in front for a bubble, S for a Schmitt input."""
    schmitt, kind = kind.startswith('S'), kind.lstrip('S')
    bubble = kind != 'NOT' and kind.startswith('N') or kind == 'NOT'
    shape = {'NAND': 'AND', 'NOR': 'OR', 'NOT': 'BUF'}.get(kind, kind)
    ys = {1: [0], 2: [-1, 1], 3: [-2, 0, 2], 4: [-3, -1, 1, 3]}[n]
    h = 9 if n > 1 else 7
    end = 9 if n > 1 else 6
    s = []
    if shape == 'AND':
        s.append(('l', 'o', [0, -h, -9, -h, -9, h, 0, h] + circle(0, 0, h, 90, -90, 14)))
    elif shape in ('OR', 'XOR'):
        back = [(-10 + 3.5 * (1 - (y / h) ** 2), y) for y in [h * k / 4 for k in range(-4, 5)]]
        top = [(-10 + 19 * t, -h * (1 - t ** 2.4)) for t in [k / 8 for k in range(9)]]
        s.append(('l', 'o', [round(v, 2) for p in top + [(x, -y) for x, y in top[::-1]][1:] + back[::-1] for v in p]))
        if shape == 'XOR':
            s.append(('l', 'o', [round(v, 2) for x, y in back for v in (x - 3, y)]))
    else:
        s.append(('l', 'o', [-7, -h, -7, h, end, 0, -7, -h]))
    tip = end
    if bubble:
        s.append(('l', 'o', circle(end + 2, 0, 2)))
        tip = end + 4
    s.append(('l', 'o', [tip, 0, 18, 0]))
    for y in ys:
        x = {'AND': -9, 'BUF': -7}.get(shape, -7 if abs(y) < 2 and n < 4 else -8.5) - (3 if shape == 'XOR' else 0)
        s.append(('l', 'o', [-18, y * U, x, y * U]))
    if n == 4 and shape == 'AND':
        s.append(('l', 'o', [-9, -20, -9, 20]))
    if n == 3 and shape == 'AND':
        s.append(('l', 'o', [-9, -13, -9, 13]))
    if schmitt:
        x = -3 if shape == 'BUF' else -1
        s.append(('l', 'g', [x - 4, 2, x + 1, 2, x + 1, -2, x + 4, -2]))
        s.append(('l', 'g', [x - 1, 2, x - 1, -2, x + 1, -2]))
    pins = {f'I{i}': (-3, y, LEFT) for i, y in enumerate(ys)}
    pins['Y'] = (3, 0, RIGHT)
    top = max(1, ys[-1])
    return Symbol(f'{"S" if schmitt else ""}{kind}{n}', pins, [(-3, -top, 3, top)], s, (0, 4), 'gate')


def amp(comparator):
    """IN+ on top; IN- under it."""
    s = [('l', 'o', [-9, -12, -9, 12, 10, 0, -9, -12]), ('l', 'o', [-18, -6, -9, -6]), ('l', 'o', [-18, 6, -9, 6]), ('l', 'o', [10, 0, 18, 0]),
         ('l', 'r', [-7, -6, -3, -6]), ('l', 'r', [-5, -8, -5, -4]), ('l', 'g', [-7, 6, -3, 6])]
    if comparator:
        s.append(('l', 'g', [-2, 2.5, 1, 2.5, 1, -2.5, 4, -2.5]))
    return Symbol('COMPARATOR' if comparator else 'OPAMP', {'IN+': (-3, -1, LEFT), 'IN-': (-3, 1, LEFT), 'OUT': (3, 0, RIGHT)},
                  [(-3, -2, 3, 2)], s, (0, 4, 2, 6), 'gate')


def meter(letter, name):
    return two(name, [ring(8), ('t', 'o', [0, 0, letter])], 8, body=CAN)


def machine(name, letter):
    """An armature and, beside it, the winding that makes its field."""
    return Symbol(name, {'a+': (0, -2, UP), 'a-': (0, 2, DOWN), 'f+': (3, -2, UP), 'f-': (3, 2, DOWN)}, [(-1, -2, 1, 2), (1, 0, 3, 0), (3, -2, 4, 2)],
                  [ring(8), ('t', 'o', [0, 0, letter]), ('l', 'o', [0, -12, 0, -8]), ('l', 'o', [0, 8, 0, 12]),
                   ('l', 'c', [18, -12, 18, -8] + [v for y in (-6, -2, 2, 6) for v in circle(18, y, 2, -90, 90, 6)] + [18, 12])], (0, 4))


SWITCH = [('l', 'o', circle(-6, 0, 1.5)), ('l', 'o', circle(6, 0, 1.5)), ('l', 'o', [-4.8, -1, 5, -6])]
OVER = [(-2, 0, 2, 0), (-1, -1, 1, 0)]


def lamp(role):
    d = 4.5
    return Symbol(f'LAMP{role}', {'+': (0, -2, UP), '-': (0, 2, DOWN)}, [(0, -2, 0, 2), (-1, -1, 1, 1)],
                  [('l', role, circle(0, 0, 6.5)), ('l', role, [-d, -d, d, d]), ('l', role, [-d, d, d, -d]),
                   ('l', 'o', [0, -12, 0, -6.5]), ('l', 'o', [0, 6.5, 0, 12])], (0,))


SINGLE = {
    'RESISTOR': two('RESISTOR', [('l', 'o', zigzag(-8, 8))], 8),
    'CAPACITOR': two('CAPACITOR', [('l', 'o', [-1.5, -5, -1.5, 5]), ('l', 'o', [1.5, -5, 1.5, 5])], 1.5, body=WIDE),
    'ELECTROLYTIC': two('ELECTROLYTIC', [('l', 'o', [-1.5, -5, -1.5, 5]), ('l', 'o', circle(9.5, 0, 8, 142, 218, 8)),
                                         ('l', 'r', [-6, -4, -3, -4]), ('l', 'r', [-4.5, -5.5, -4.5, -2.5])], 1.5, ('+', '-'), WIDE),
    'INDUCTOR': two('INDUCTOR', [('l', 'c', bumps(-8, 8, 4))], 8),
    'FERRITE': two('FERRITE', [('f', 'd', [-6, -3, 6, -3, 6, 3, -6, 3]), ('l', 'o', [-6, -3, 6, -3, 6, 3, -6, 3, -6, -3])], 6),
    'DIODE': two('DIODE', DIODE, 3, ('A', 'K')),
    'SCHOTTKY': two('SCHOTTKY', DIODE + [('l', 'o', [3, -3, 1, -3, 1, -2]), ('l', 'o', [3, 3, 5, 3, 5, 2])], 3, ('A', 'K')),
    'TVS': two('TVS', [('f', 'o', [-6, -3, -6, 3, 0, 0]), ('f', 'o', [6, -3, 6, 3, 0, 0]), ('l', 'o', [-1.5, -4, 0, -3, 0, 3, 1.5, 4])], 6),
    'CRYSTAL': two('CRYSTAL', DIODE + [('l', 'g', circle(0, 0, 6))], 3, ('A', 'K'), CAN),
    'BUTTON': two('BUTTON', [('l', 'o', circle(-6, 0, 1.5)), ('l', 'o', circle(6, 0, 1.5)), ('l', 'o', [-7, -4, 7, -4]),
                             ('l', 'o', [0, -4, 0, -8]), ('l', 'o', [-3, -8, 3, -8])], 7.5, body=[(-2, 0, 2, 0), (-1, -1, 1, 0)], label='under'),
    'REDSTONE_RELAY': two('REDSTONE_RELAY', [('l', 'o', circle(-6, 0, 1.5)), ('l', 'o', circle(6, 0, 1.5)), ('l', 'o', [-4.8, -1, 5, -6]),
                                             ('f', 'r', [-2, -9, 2, -9, 2, -6.5, -2, -6.5])], 7.5, body=[(-2, 0, 2, 0), (-1, -1, 1, 0)], label='under'),
    'KNIFE_SWITCH': two('KNIFE_SWITCH', [('l', 'o', circle(-6, 0, 1.5)), ('l', 'o', circle(6, 0, 1.5)), ('l', 'o', [-4.8, -1, 5, -6]),
                                         ('f', 'o', [4.2, -7.6, 8.4, -9.8, 9.4, -7.8, 5.2, -5.6])], 7.5, ('line', 'load'), body=[(-2, 0, 2, 0), (-1, -1, 1, 0)], label='under'),
    'BUZZER': two('BUZZER', [('l', 'o', [-6, 3, 6, 3]), ('l', 'o', circle(0, 3, 6, 180, 360, 10)), ('l', 'o', [-12, 0, -9, 0, -3, 0, -3, 3]),
                             ('l', 'o', [12, 0, 9, 0, 3, 0, 3, 3])], 9, body=CAN, label='under'),
    'SPEAKER': two('SPEAKER', [('l', 'o', [-3, -2, 3, -2, 3, 3, -3, 3, -3, -2]), ('l', 'o', [-3, -2, -7, -8, 7, -8, 3, -2])], 3, body=CAN, label='under'),
    'MICROPHONE': two('MICROPHONE', [ring(6), ('l', 'o', [-6, -7, 6, -7])], 6, body=CAN, label='under'),
    'QUARTZ': two('QUARTZ', [('l', 'o', [-4, -4, -4, 4]), ('l', 'o', [4, -4, 4, 4]), ('l', 'g', [-2, -5, 2, -5, 2, 5, -2, 5, -2, -5])], 4, body=CAN),
    'COIN_CELL': two('COIN_CELL', [('l', 'o', [-1.5, -5, -1.5, 5]), ('l', 'o', [1.5, -2.5, 1.5, 2.5]),
                                   ('l', 'r', [-6, -4, -3, -4]), ('l', 'r', [-4.5, -5.5, -4.5, -2.5])], 1.5, ('+', '-'), WIDE),
    'POLYFUSE': two('POLYFUSE', [('l', 'o', [-7, -3, 7, -3, 7, 3, -7, 3, -7, -3]), ('l', 'o', [-7, 0, 7, 0]), ('l', 'r', [-6, 5, -3, 5, 5, -5])], 7),
    'VOLTMETER': meter('V', 'VOLTMETER'),
    'RF_AMMETER': meter('A', 'RF_AMMETER'),
    'COIL': two('COIL', [('l', 'c', bumps(-8, 8, 4))] + arrow(-6, 5, 7, -7), 8, body=CAN),
    'VARCAP': two('VARCAP', [('l', 'o', [-1.5, -5, -1.5, 5]), ('l', 'o', [1.5, -5, 1.5, 5])] + arrow(-6, 6, 6, -6), 1.5, body=CAN),
    'NPN': tee('NPN'), 'PNP': tee('PNP'), 'DARLINGTON': tee('DARLINGTON'), 'IGBT': tee('IGBT'),
    'NMOS': tee('NMOS'), 'PMOS': tee('PMOS'), 'JFET': tee('JFET'),
    'PHOTOTRANSISTOR': Symbol('PHOTOTRANSISTOR', {'C': (1, -2, UP), 'E': (1, 2, DOWN)}, [(-1, -2, 2, 2)],
                              tee('NPN').strokes[:1] + tee('NPN').strokes[2:] + arrow(-14, -8, -8, -4, 'y', 2.5) + arrow(-14, -3, -8, 1, 'y', 2.5), (0, 4)),
    'SCR': Symbol('SCR', {'A': (0, -2, UP), 'K': (0, 2, DOWN), 'G': (-2, 1, LEFT)}, [(-1, -2, 1, 2), (-2, 1, 0, 1)],
                  [('l', 'o', [0, -12, 0, -4]), ('l', 'o', [0, 3, 0, 12]), ('f', 'o', [-5, -4, 5, -4, 0, 3]), ('l', 'o', [-5, 3, 5, 3]),
                   ('l', 'o', [-12, 6, -4, 6, -1, 3])], (0, 4)),
    'SHUNT_REFERENCE': Symbol('SHUNT_REFERENCE', {'K': (0, -2, UP), 'A': (0, 2, DOWN), 'REF': (-2, 0, LEFT)}, [(-1, -2, 1, 2), (-2, 0, 0, 0)],
                              [('l', 'o', [0, -12, 0, -4]), ('l', 'o', [0, 4, 0, 12]), ('f', 'o', [-5, 4, 5, 4, 0, -4]),
                               ('l', 'o', [-6, -2, -5, -4, 5, -4, 6, -6]), ('l', 'o', [-12, 0, -2.5, 0])], (0, 4)),
    'POT': Symbol('POT', {'1': (-2, 0, LEFT), '2': (2, 0, RIGHT), 'W': (0, 2, DOWN)}, [(-2, 0, 2, 0), (0, 0, 0, 2)],
                  leads(8) + [('l', 'o', zigzag(-8, 8))] + arrow(0, 12, 0, 3.5), (0, 1, 2, 3, 4, 5, 6, 7)),
    'SLIDE_SWITCH': Symbol('SLIDE_SWITCH', {'COM': (-2, 0, LEFT), '1': (2, -1, RIGHT), '2': (2, 1, RIGHT)}, [(-2, 0, 0, 0), (-1, -1, 2, 1)],
                           [('l', 'o', [-12, 0, -7.5, 0]), ('l', 'o', circle(-6, 0, 1.5)), ('l', 'o', circle(6, -6, 1.5)), ('l', 'o', circle(6, 6, 1.5)),
                            ('l', 'o', [7.5, -6, 12, -6]), ('l', 'o', [7.5, 6, 12, 6]), ('l', 'o', [-4.8, -0.8, 5, -4.8])], (0, 1, 2, 3, 4, 5, 6, 7), 'under'),
    'TRANSFORMER': Symbol('TRANSFORMER', {'P1': (-3, -2, LEFT), 'P2': (-3, 2, LEFT), 'S1': (3, -2, RIGHT), 'S2': (3, 2, RIGHT)}, [(-3, -2, 3, 2)],
                          [('l', 'c', [-18, -12, -6, -12, -6, -8] + [v for y in (-6, -2, 2, 6) for v in circle(-6, y, 2, -90, 90, 6)] + [-6, 12, -18, 12]),
                           ('l', 'c', [18, -12, 6, -12, 6, -8] + [v for y in (-6, -2, 2, 6) for v in circle(6, y, 2, 270, 90, 6)] + [6, 12, 18, 12]),
                           ('l', 'o', [-1.5, -9, -1.5, 9]), ('l', 'o', [1.5, -9, 1.5, 9])], (0, 4)),
    'OPTOCOUPLER': Symbol('OPTOCOUPLER', {'A': (-4, -1, LEFT), 'K': (-4, 1, LEFT), 'C': (4, -1, RIGHT), 'E': (4, 1, RIGHT)}, [(-4, -2, 4, 2)],
                          [('l', 'g', [-18, -12, 18, -12, 18, 12, -18, 12, -18, -12]), ('l', 'o', [-24, -6, -11, -6, -11, 6, -24, 6]),
                           ('f', 'o', [-14, -2.5, -8, -2.5, -11, 2.5]), ('l', 'o', [-14, 2.5, -8, 2.5]), ('l', 'o', [6, -5, 6, 5]),
                           ('l', 'o', [24, -6, 12, -6, 6, -2]), ('l', 'o', [6, 2, 12, 6, 24, 6])] + arrow(6, 2, 11, 5.3)[1:]
                          + arrow(-5, -2, 2, -2, 'y', 2.5) + arrow(-5, 2, 2, 2, 'y', 2.5), (0,)),
    'RGB_LED': Symbol('RGB_LED', {'R': (-3, -2, LEFT), 'G': (-3, 0, LEFT), 'B': (-3, 2, LEFT), 'K': (3, 0, RIGHT)}, [(-3, -2, 3, 2)],
                      [('l', 'g', circle(0, 0, 17))] + [s for y, role in ((-12, '1'), (0, '3'), (12, '4')) for s in (
                          ('l', 'o', [-18, y, -4, y]), ('f', role, [-4, y - 4, -4, y + 4, 4, y]), ('l', role, [4, y - 4, 4, y + 4]), ('l', 'o', [4, y, 10, y]))]
                      + [('l', 'o', [10, -12, 10, 12]), ('l', 'o', [10, 0, 18, 0])], (0, 4)),
    'SOURCE': Symbol('SOURCE', {'+': (0, -2, UP), '-': (0, 2, DOWN)}, [(0, -2, 0, 2), (-1, -1, 1, 1)],
                     [('l', 'o', [0, -12, 0, -4.5]), ('l', 'o', [-7, -4.5, 7, -4.5]), ('l', 'o', [-3.5, -1.5, 3.5, -1.5]), ('l', 'o', [-7, 1.5, 7, 1.5]),
                      ('l', 'o', [-3.5, 4.5, 3.5, 4.5]), ('l', 'o', [0, 4.5, 0, 12]), ('l', 'r', [-9, -9, -5, -9]), ('l', 'r', [-7, -11, -7, -7])], (0,)),
    'AC_SOURCE': Symbol('AC_SOURCE', {'+': (0, -2, UP), '-': (0, 2, DOWN)}, [(0, -2, 0, 2), (-1, -1, 1, 1)],
                        [ring(8), ('l', 'o', [0, -12, 0, -8]), ('l', 'o', [0, 8, 0, 12]),
                         ('l', 'g', circle(-2.5, 0, 2.5, 180, 360, 8) + circle(2.5, 0, 2.5, 180, 0, 8))], (0,)),
    'MOTOR': machine('MOTOR', 'M'),
    'DYNAMO': machine('DYNAMO', 'G'),
    'ALTERNATOR': Symbol('ALTERNATOR', {'line_a': (0, -2, UP), 'line_b': (0, 2, DOWN)}, [(0, -2, 0, 2), (-1, -1, 1, 1)],
                         [ring(8), ('l', 'o', [0, -12, 0, -8]), ('l', 'o', [0, 8, 0, 12]), ('t', 'o', [0, -2, 'G']),
                          ('l', 'g', circle(-2, 4, 2, 180, 360, 8) + circle(2, 4, 2, 180, 0, 8))], (0,)),
    # two contacts that slide over one resistance each, the opposite ways
    'FIELD_CONTROLLER': Symbol('FIELD_CONTROLLER', {'supply_pos': (-4, -1, LEFT), 'supply_neg': (-4, 1, LEFT), 'field_out_pos': (4, -1, RIGHT),
                                                    'field_out_neg': (4, 1, RIGHT)}, [(-4, -2, 4, 2)],
                               [('l', 'g', [-16, -11, 16, -11, 16, 11, -16, 11, -16, -11]), ('l', 'o', [-24, -6, -8, -6, -8, -5]), ('l', 'o', [-24, 6, -8, 6, -8, 5]),
                                ('l', 'o', [-8, -5, -5, -4, -11, -2, -5, 0, -11, 2, -5, 4, -8, 5]), ('l', 'o', [24, -6, 4, -6, 4, -3, -3, -3]),
                                ('l', 'o', [24, 6, 4, 6, 4, 3, -3, 3])] + arrow(0, -3, -5, -3) + arrow(0, 3, -5, 3), (0, 4)),
    # the magnet that holds the rod, and the motor that draws it
    'ROD_DRIVE': Symbol('ROD_DRIVE', {'magnet_a': (-2, -2, UP), 'magnet_b': (-2, 2, DOWN), 'motor_out': (2, -2, UP), 'motor_in': (2, 2, DOWN)}, [(-3, -2, 4, 2)],
                        [('l', 'c', [-12, -12, -12, -8] + [v for y in (-6, -2, 2, 6) for v in circle(-12, y, 2, -90, 90, 6)] + [-12, 12]),
                         ('l', 'o', [-6, -9, -6, 9]), ('l', 'o', circle(12, 0, 7)), ('t', 'o', [12, 0, 'M']), ('l', 'o', [12, -12, 12, -7]), ('l', 'o', [12, 7, 12, 12]),
                         ('l', 'd', [-6, 0, -3, 0]), ('l', 'd', [0, 0, 3, 0])], (0,)),
    'GAUGE': Symbol('GAUGE', {'high': (0, -2, UP), 'low': (0, 2, DOWN), 'contact': (2, 0, RIGHT)}, [(-1, -2, 2, 2)],
                    [('l', 'o', [0, -12, 0, -8, 3, -6, -3, -3.5, 3, -1, -3, 1.5, 3, 4, 0, 6, 0, 12]), ('l', 'o', circle(-9, 0, 4.5)), ('l', 'o', [-9, 0, -6.5, -2.5])]
                    + arrow(12, 0, 4, 0), (0, 4)),
    'BREAKER': two('BREAKER', SWITCH + [('l', 'o', [4, -2, 8, 2]), ('l', 'o', [4, 2, 8, -2]), ('l', 'r', [-2, -5, -2, -9, 2, -9, 2, -6])], 7.5, ('line', 'load'), OVER, 'under'),
    'SOLENOID_SWITCH': two('SOLENOID_SWITCH', SWITCH + [('f', 'r', [-2, -9, 2, -9, 2, -6.5, -2, -6.5])], 7.5, ('line', 'load'), OVER, 'under'),
    'RESISTOR_BANK': two('RESISTOR_BANK', [('l', 'o', zigzag(-8, 8))] + arrow(-6, 6, 6, -6), 8, ('line', 'load'), CAN),
    'HEATER': two('HEATER', [('l', 'o', [-8, -3, 8, -3, 8, 3, -8, 3, -8, -3])] + [('l', 'c', [x, -3, x, 3]) for x in (-4, 0, 4)], 8, ('+', '-')),
    'ELECTRODES': two('ELECTRODES', [('l', 'o', [-3, -5, -3, 5]), ('l', 'o', [3, -5, 3, 5]), ('l', 'b', [-9, -2, -9, 8, 9, 8, 9, -2])], 3, ('+', '-'), [(-2, 0, 2, 0), (-1, -1, 1, 1)]),
    'BATTERY': two('BATTERY', [('l', 'o', [-6, -5, -6, 5]), ('l', 'o', [-3, -2.5, -3, 2.5]), ('l', 'o', [3, -5, 3, 5]), ('l', 'o', [6, -2.5, 6, 2.5]),
                               ('l', 'd', [-3, 0, -1.5, 0]), ('l', 'd', [-0.7, 0, 0.7, 0]), ('l', 'd', [1.5, 0, 3, 0]), ('l', 'r', [-10.5, -4, -7.5, -4]),
                               ('l', 'r', [-9, -5.5, -9, -2.5])], 6, ('+', '-'), WIDE),
    'FUSE_BOX': two('FUSE_BOX', [('l', 'o', [-7, -3, 7, -3, 7, 3, -7, 3, -7, -3]), ('l', 'o', [-7, 0, 7, 0])], 7, ('line', 'load')),
    # two metals that meet hot on one side and cold on the other
    'THERMOPILE': two('THERMOPILE', [('l', 'o', [-8, 0, -8, -4, -5, 4]), ('l', 'c', [-5, 4, -2, -4]), ('l', 'o', [-2, -4, 1, 4]), ('l', 'c', [1, 4, 4, -4]),
                                     ('l', 'o', [4, -4, 8, 4, 8, 0]), ('l', 'r', [-10.5, -6, -7.5, -6]), ('l', 'r', [-9, -7.5, -9, -4.5])]
                      + [s for x in (-5, 1, 7) for s in arrow(x, 12, x, 6.5, 'y', 2.5)], 8, ('+', '-'), CAN),
    'PANEL_METER': two('PANEL_METER', [ring(8), ('t', 'o', [0, 0, 'V'])], 8, ('+', '-'), CAN),
    'CONTACTOR': Symbol('CONTACTOR', {'+': (-2, -2, UP), '-': (-2, 2, DOWN), 'line': (3, -2, UP), 'load': (3, 2, DOWN)}, [(-3, -2, 4, 2)],
                        [('l', 'c', [-16, -5, -8, -5, -8, 5, -16, 5, -16, -5]), ('l', 'c', [-16, 5, -8, -5]), ('l', 'o', [-12, -12, -12, -5]),
                         ('l', 'o', [-12, 5, -12, 12]), ('l', 'd', [-8, 0, -4, 0]), ('l', 'd', [-1, 0, 3, 0]), ('l', 'd', [6, 0, 12, 0]),
                         ('l', 'o', [18, -12, 18, -7]), ('l', 'o', circle(18, -5.5, 1.5)), ('l', 'o', circle(18, 5.5, 1.5)),
                         ('l', 'o', [18, 7, 18, 12]), ('l', 'o', [17, 4.3, 10, -5])], (0,)),
    'TAPE': Symbol('TAPE', {'REC': (-4, -1, LEFT), 'PLAY': (-4, 1, LEFT), 'COM': (4, 0, RIGHT)}, [(-4, -1, -1, 1), (-1, -3, 4, 1)],
                   [('l', 'o', [-24, -6, -13.5, -6]), ('l', 'o', circle(-12, -6, 1.5)), ('l', 'o', [-24, 6, -13.5, 6]), ('l', 'o', circle(-12, 6, 1.5)),
                    ('l', 'o', circle(-4, 0, 1.5)), ('l', 'o', [-5.2, 0.8, -11, 5]), ('l', 'o', [-2.5, 0, 1, 0]), ('l', 'c', bumps(1, 17, 4)),
                    ('l', 'o', [17, 0, 24, 0]), ('l', 'c', [-2, -7, 20, -7]), ('l', 'g', circle(2, -13, 4.5)), ('l', 'g', circle(16, -13, 4.5)),
                    ('l', 'g', circle(2, -13, 1)), ('l', 'g', circle(16, -13, 1))], (0,)),
    # a handset over a dial, and what the dial turns: a shaft with a wiper before its bank
    'TELEPHONE': Symbol('TELEPHONE', {'a': (-3, -1, LEFT), 'b': (-3, 1, LEFT)}, [(-3, -2, 2, 2)],
                        [('l', 'o', [-18, -6, -9, -6]), ('l', 'o', [-18, 6, -9, 6]), ('l', 'o', [-9, -5, -9, 9, 9, 9, 9, -5, -9, -5]), ('l', 'o', circle(0, 2, 5)),
                         ('l', 'o', circle(0, 2, 2)), ('f', 'o', [-11, -12, 11, -12, 11, -7, 7, -7, 7, -9, -7, -9, -7, -7, -11, -7])], (0, 4)),
    'LINE_SELECTOR': Symbol('LINE_SELECTOR', {'a': (-4, -1, LEFT), 'b': (-4, 1, LEFT), '+': (0, -3, UP), '-': (0, 3, DOWN)}, [(-4, -3, 3, 3)],
                            [('l', 'g', [-15, -13, 15, -13, 15, 13, -15, 13, -15, -13]), ('l', 'o', [-24, -6, -15, -6]), ('l', 'o', [-24, 6, -15, 6]),
                             ('l', 'o', [0, -18, 0, -13]), ('l', 'o', [0, 13, 0, 18]), ('l', 'o', [-9, 6, -9, -9]), ('l', 'o', [-9, 0, 2, -4])]
                            + [('f', 'o', circle(x, y, 1)) for x in (5, 9) for y in (-8, -4, 0, 4, 8)] + arrow(-6, 9, -6, 3, 'c', 2.5), (0, 4)),
    # a box that listens and talks on a pair of wires; the cabinet with its lamps, and the lead that feels for volts
    'OUTSTATION': Symbol('OUTSTATION', {'control_a': (-3, -1, LEFT), 'control_b': (-3, 1, LEFT), 'volts_lead': (0, 3, DOWN)}, [(-3, -2, 2, 3)],
                         [('l', 'g', [-10, -11, 10, -11, 10, 11, -10, 11, -10, -11]), ('l', 'o', [-18, -6, -10, -6]), ('l', 'o', [-18, 6, -10, 6]),
                          ('l', 'o', [0, 11, 0, 18]), ('l', 'o', circle(0, 4, 4)), ('l', 'c', [-6, -7, -4, -7, -4, -3, -1, -3, -1, -7, 2, -7, 2, -3, 4, -3, 4, -7, 6, -7])], (0, 4)),
    'CONTROL_CABINET': Symbol('CONTROL_CABINET', {'control_a': (4, -1, RIGHT), 'control_b': (4, 1, RIGHT), 'supply_pos': (0, -4, UP), 'supply_neg': (0, 4, DOWN)},
                              [(-3, -4, 4, 4)],
                              [('l', 'g', [-15, -16, 15, -16, 15, 16, -15, 16, -15, -16]), ('l', 'o', [15, -6, 24, -6]), ('l', 'o', [15, 6, 24, 6]),
                               ('l', 'o', [0, -24, 0, -16]), ('l', 'o', [0, 16, 0, 24]), ('l', 'o', [-11, -2, 11, -2])]
                              + [s for x in (-7, 0, 7) for s in (('l', 'o', circle(x, -8, 2)), ('l', 'c', [x, -2, x, 4]), ('l', 'o', circle(x, 7, 2.5)))], (0, 4)),
    'TV_CAMERA': Symbol('TV_CAMERA', {'picture_out_a': (4, -1, RIGHT), 'picture_out_b': (4, 1, RIGHT), 'mains_a': (-1, 4, DOWN), 'mains_b': (1, 4, DOWN)},
                        [(-4, -3, 4, 4)],
                        [('l', 'g', [-11, -12, 15, -12, 15, 12, -11, 12, -11, -12]), ('l', 'o', [-11, -5, -19, -9, -19, 9, -11, 5]), ('l', 'o', circle(2, 0, 7)),
                         ('l', 'o', [2, -7, 2, 7]), ('l', 'o', [15, -6, 24, -6]), ('l', 'o', [15, 6, 24, 6]), ('l', 'o', [-6, 12, -6, 24]), ('l', 'o', [6, 12, 6, 24])], (0, 4)),
    'TV_SENDER': Symbol('TV_SENDER', {'picture_in_a': (-4, -1, LEFT), 'picture_in_b': (-4, 1, LEFT), 'aerial_a': (4, -1, RIGHT), 'aerial_b': (4, 1, RIGHT),
                                      'mains_a': (-1, 4, DOWN), 'mains_b': (1, 4, DOWN)}, [(-4, -3, 4, 4)],
                        [('l', 'g', [-15, -13, 15, -13, 15, 13, -15, 13, -15, -13]), ('l', 'o', [-24, -6, -15, -6]), ('l', 'o', [-24, 6, -15, 6]),
                         ('l', 'o', [15, -6, 24, -6]), ('l', 'o', [15, 6, 24, 6]), ('l', 'o', [-6, 13, -6, 24]), ('l', 'o', [6, 13, 6, 24]),
                         ('l', 'o', [round(v, 1) for i in range(25) for v in (i - 12, -7 * math.sin(i * math.pi / 4) * math.sin(i * math.pi / 24))])], (0, 4)),
    'TV_SET': Symbol('TV_SET', {'picture_in_a': (-5, -2, LEFT), 'picture_in_b': (-5, -1, LEFT), 'aerial_a': (-5, 1, LEFT), 'aerial_b': (-5, 2, LEFT),
                                'mains_a': (-1, 4, DOWN), 'mains_b': (1, 4, DOWN)}, [(-5, -3, 4, 4)],
                     [('l', 'g', [-20, -16, 20, -16, 20, 14, -20, 14, -20, -16]), ('l', 'o', [-14, -11, 0, -13, 14, -11, 15, -1, 14, 7, 0, 9, -14, 7, -15, -1, -14, -11])]
                     + [('l', 'o', [-30, y, -20, y]) for y in (-12, -6, 6, 12)] + [('l', 'o', [x, 14, x, 24]) for x in (-6, 6)]
                     + [('l', 'c', [-11, y, 11, y]) for y in (-7, -3, 1, 5)], (0, 4)),
    'TV_MONITOR': Symbol('TV_MONITOR', {'picture_in_a': (-5, -1, LEFT), 'picture_in_b': (-5, 1, LEFT), 'mains_a': (-1, 4, DOWN), 'mains_b': (1, 4, DOWN)}, [(-5, -3, 4, 4)],
                         [('l', 'g', [-20, -16, 20, -16, 20, 14, -20, 14, -20, -16]), ('l', 'o', [-14, -11, 0, -13, 14, -11, 15, -1, 14, 7, 0, 9, -14, 7, -15, -1, -14, -11])]
                         + [('l', 'o', [-30, y, -20, y]) for y in (-6, 6)] + [('l', 'o', [x, 14, x, 24]) for x in (-6, 6)]
                         + [('l', 'c', [-11, y, 11, y]) for y in (-7, -3, 1, 5)], (0, 4)),
    'TV_AERIAL': Symbol('TV_AERIAL', {'aerial_a': (-1, 3, DOWN), 'aerial_b': (1, 3, DOWN)}, [(-2, -2, 2, 3)],
                        [('l', 'o', [-6, 18, -6, 0, -12, 0]), ('l', 'o', [6, 18, 6, 0, 12, 0]), ('l', 'o', [-12, -5, -12, 5]), ('l', 'o', [12, -5, 12, 5]),
                         ('l', 'o', [-14, -10, 14, -10])], (0,)),
    'AERIAL': Symbol('AERIAL', {'eye': (0, 2, DOWN)}, [(-1, -1, 1, 0), (0, 0, 0, 2)],
                     [('l', 'o', [0, 12, 0, -8]), ('l', 'o', [-7, -8, 0, 0, 7, -8])], (0,)),
    'EARTH': Symbol('EARTH', {'earth': (0, -2, UP)}, [(0, -2, 0, 0), (-1, 0, 1, 1)],
                    [('l', 'o', [0, -12, 0, 0]), ('l', 'o', [-7, 0, 7, 0]), ('l', 'o', [-4.5, 3, 4.5, 3]), ('l', 'o', [-2, 6, 2, 6])], (0,)),
}


def spin(strokes, cx, cy, degrees):
    a = math.radians(degrees)
    return [(k, r, [round(v, 2) for i in range(0, len(p), 2)
                    for v in (cx + p[i] * math.cos(a) - p[i + 1] * math.sin(a), cy + p[i] * math.sin(a) + p[i + 1] * math.cos(a))])
            for k, r, p in strokes]



def relay(name, sets):
    """A coil and the arms it pulls over, drawn at rest."""
    pins, strokes = {'+': (-3, -2, UP), '-': (-3, 2, DOWN)}, [('l', 'o', [-24, -5, -12, -5, -12, 5, -24, 5, -24, -5]), ('l', 'o', [-21, 5, -15, -5]),
                                                              ('l', 'o', [-18, -12, -18, -5]), ('l', 'o', [-18, 5, -18, 12])]
    for i in range(sets):
        x, n = 5 * i, str(i + 1) if sets > 1 else ''
        pins.update({'COM' + n: (x + 1, 2, DOWN), 'NC' + n: (x, -2, UP), 'NO' + n: (x + 2, -2, UP)})
        a = x * U
        strokes += [('l', 'o', [a, -12, a, -6]), ('l', 'o', [a + 12, -12, a + 12, -6]), ('l', 'o', [a + 6, 12, a + 6, 5]),
                    ('l', 'o', circle(a, -4.5, 1.5)), ('l', 'o', circle(a + 12, -4.5, 1.5)), ('l', 'o', [a + 6, 5, a + 0.5, -4])]
    end = 30 * (sets - 1) + 3
    strokes += [('l', 'g', [x, 0, min(x + 3, end), 0]) for x in range(-12, end, 5)]
    return Symbol(name, pins, [(-4, -2, 5 * sets - 3, 2)], strokes, (0, 4))


SINGLE['RELAY'], SINGLE['RELAY_DPDT'] = relay('RELAY', 1), relay('RELAY_DPDT', 2)
# current flows from either ~ up to +, and from - up to either ~
SINGLE['BRIDGE'] = Symbol(
    'BRIDGE', {'+': (0, -3, UP), '-': (0, 3, DOWN), '~1': (-3, 0, LEFT), '~2': (3, 0, RIGHT)}, [(-3, 0, 3, 0), (-2, -2, 2, 2), (0, -3, 0, 3)],
    [('l', 'o', [-14, 0, 0, -14, 14, 0, 0, 14, -14, 0]), ('l', 'o', [0, -18, 0, -14]), ('l', 'o', [0, 14, 0, 18]), ('l', 'o', [-18, 0, -14, 0]),
     ('l', 'o', [14, 0, 18, 0])] + [s for cx, cy, a in ((-7, -7, -45), (7, -7, -135), (-7, 7, -135), (7, 7, -45)) for s in spin(DIODE, cx, cy, a)])
for colour in range(1, 6):
    SINGLE[f'LED{colour}'] = two(f'LED{colour}', [(k, str(colour), p) for k, _, p in DIODE] + rays(1, -4, str(colour)), 3, ('A', 'K'),
                                 [(-2, 0, 2, 0), (0, -1, 1, 0)], 'under')
for role in ('1', '2', '3', '4', '5', 'y'):
    SINGLE[f'LAMP{role}'] = lamp(role)

GATES = {f'{k}{n}': gate(k, n) for k, n in (('NAND', 2), ('NOR', 2), ('AND', 2), ('OR', 2), ('XOR', 2), ('SNAND', 2), ('NAND', 3), ('NAND', 4),
                                            ('NOT', 1), ('SNOT', 1), ('BUF', 1))}
GATES['OPAMP'], GATES['COMPARATOR'] = amp(False), amp(True)
GATES['TRISTATE'] = Symbol('TRISTATE', {'I0': (-3, 0, LEFT), 'Y': (3, 0, RIGHT), 'E': (0, -2, UP)}, [(-3, 0, 3, 0), (-1, -2, 1, 1)],
                           [('l', 'o', [-7, -7, -7, 7, 6, 0, -7, -7]), ('l', 'o', [-18, 0, -7, 0]), ('l', 'o', [6, 0, 18, 0]),
                            ('l', 'o', circle(0, -5, 1.8)), ('l', 'o', [0, -12, 0, -6.8])], (0, 4), 'gate')
GATES['BILATERAL'] = Symbol('BILATERAL', {'A': (-3, 0, LEFT), 'B': (3, 0, RIGHT), 'C': (0, -2, UP)}, [(-3, 0, 3, 0), (-1, -2, 1, 1)],
                            [('l', 'o', [-18, 0, -7, 0]), ('l', 'o', [7, 0, 18, 0]), ('l', 'o', circle(-5.5, 0, 1.5)), ('l', 'o', circle(5.5, 0, 1.5)),
                             ('l', 'o', [-4.4, -1, 4.6, -4]), ('l', 'd', [0, -12, 0, -3]), ('l', 'g', [-9, -7, 9, -7, 9, 6, -9, 6, -9, -7])], (0, 4), 'gate')

# chips that are several of one thing: how many, which symbol, its pins by lead (# is the number)
UNITS = {
    'QUAD_NAND': (4, 'NAND2', '#A #B #Y'), 'QUAD_NOR': (4, 'NOR2', '#A #B #Y'), 'QUAD_AND': (4, 'AND2', '#A #B #Y'),
    'QUAD_OR': (4, 'OR2', '#A #B #Y'), 'QUAD_XOR': (4, 'XOR2', '#A #B #Y'), 'QUAD_SCHMITT_NAND': (4, 'SNAND2', '#A #B #Y'),
    'TRIPLE_NAND3': (3, 'NAND3', '#A #B #C #Y'), 'DUAL_NAND4': (2, 'NAND4', '#A #B #C #D #Y'),
    'HEX_INVERTER': (6, 'NOT1', '#A #Y'), 'HEX_SCHMITT': (6, 'SNOT1', '#A #Y'),
    'QUAD_BUFFER': (4, 'TRISTATE', '#A #Y #/OE'), 'ANALOG_SWITCH': (4, 'BILATERAL', '#A #B #C'),
    'OPAMP': (2, 'OPAMP', '#IN+ #IN- #OUT'), 'OPAMP_QUAD': (4, 'OPAMP', '#IN+ #IN- #OUT'), 'OPAMP_JFET': (2, 'OPAMP', '#IN+ #IN- #OUT'),
    'OPAMP_SINGLE': (1, 'OPAMP', 'IN+ IN- OUT'), 'COMPARATOR_DUAL': (2, 'COMPARATOR', '#IN+ #IN- #OUT'),
    'COMPARATOR_QUAD': (4, 'COMPARATOR', '#IN+ #IN- #OUT'),
}
# chips drawn as boxes: leads down the left, down the right; ',' leaves a gap. '|' parts the halves of a chip that is two.
BOXES = {
    'SHIFT_REGISTER': ('SER P1 P2 P3 P4 , LOAD CLK CLR', 'Q1 Q2 Q3 Q4'),
    'DUAL_FLIP_FLOP': ('D# CLK# CLR#', 'Q# /Q#'), 'DUAL_JK': ('J# K# CLK# SET# RST#', 'Q# /Q#'),
    'REGISTER': ('D1 D2 D3 D4 , EN CLK CLR', 'Q1 Q2 Q3 Q4'),
    'ADDER': ('A1 A2 A3 A4 , B1 B2 B3 B4 , CIN', 'S1 S2 S3 S4 , COUT'),
    'MUX': ('A1 A2 A3 A4 , B1 B2 B3 B4 , SEL', 'Y1 Y2 Y3 Y4'),
    'PROM': ('A0 A1 A2 A3', 'D0 D1 D2 D3 D4 D5 D6 D7'),
    'TIMER': ('/RST DIS THR TRIG CTRL', 'OUT'), 'DUAL_TIMER': ('#/RST #DIS #THR #TRIG #CTRL', '#OUT'),
    'AUDIO_AMP': ('IN+ IN- BYP', 'OUT GAIN1 GAIN2'),
    'BAR_DRIVER': ('SIG RHI RLO REF ADJ MODE', 'L1 L2 L3 L4 L5 L6 L7 L8 L9 L10'),
    'ANALOG_MUX': ('A B C INH , COM', 'Y0 Y1 Y2 Y3 Y4 Y5 Y6 Y7'),
    'DARLINGTON_ARRAY': ('1B 2B 3B 4B 5B 6B 7B', 'COM 1C 2C 3C 4C 5C 6C 7C'),
    'MOTOR_DRIVER': ('1A 2A EN12 , 3A 4A EN34', '1Y 2Y , 3Y 4Y'),
    'OCTAL_BUFFER': ('1A1 1A2 1A3 1A4 1/OE , 2A1 2A2 2A3 2A4 2/OE', '1Y1 1Y2 1Y3 1Y4 , , 2Y1 2Y2 2Y3 2Y4'),
    'BUS_TRANSCEIVER': ('A1 A2 A3 A4 A5 A6 A7 A8 , DIR /OE', 'B1 B2 B3 B4 B5 B6 B7 B8'),
    'DECODER_3TO8': ('A B C , G1 /G2A /G2B', '/Y0 /Y1 /Y2 /Y3 /Y4 /Y5 /Y6 /Y7'),
    'DUAL_DECODER_2TO4': ('#A #B #/G', '#/Y0 #/Y1 #/Y2 #/Y3'),
    'SELECTOR_8TO1': ('D0 D1 D2 D3 D4 D5 D6 D7 , A B C /G', 'Y /W'),
    'PRIORITY_ENCODER': ('/0 /1 /2 /3 /4 /5 /6 /7 /EI', '/A0 /A1 /A2 /GS /EO'),
    'MAGNITUDE_COMPARATOR': ('A0 A1 A2 A3 , B0 B1 B2 B3 , IN> IN= IN<', 'OUT> OUT= OUT<'),
    'SEGMENT_DRIVER': ('A B C D , /LT /BL LE', 'a b c d e f g'),
    'SHIFT_REGISTER_8': ('SER SRCLK RCLK /CLR /OE', "QA QB QC QD QE QF QG QH QH'"),
    'PARALLEL_LOAD_REGISTER': ('A B C D E F G H , SER CLK INH /LD', 'QH /QH'),
    'SERIAL_IN_REGISTER': ('A B CLK /CLR', 'QA QB QC QD QE QF QG QH'),
    'OCTAL_LATCH': ('D1 D2 D3 D4 D5 D6 D7 D8 , LE /OE', 'Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8'),
    'OCTAL_FLIP_FLOP': ('D1 D2 D3 D4 D5 D6 D7 D8 , CLK /OE', 'Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8'),
    'COUNTER_4BIT': ('A B C D , /LOAD ENP ENT CLK /CLR', 'QA QB QC QD RCO'),
    'DECADE_COUNTER': ('CKA CKB , R01 R02 R91 R92', 'QA QB QC QD'),
    'JOHNSON_COUNTER': ('CLK /CE RST', 'Q0 Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8 Q9 CO'),
    'RIPPLE_COUNTER': ('CLK RST', 'Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8 Q9 Q10 Q11 Q12'),
    'OSCILLATOR_COUNTER': ('RS RTC CTC RST', 'Q4 Q5 Q6 Q7 Q8 Q9 Q10 Q12 Q13 Q14'),
    'SEVEN_SEGMENT': ('a b c d e f g DP', ''),
    'PROCESSOR': ('D0 D1 D2 D3 D4 D5 D6 D7 , PHI2 /RES /IRQ /NMI', 'A0 A1 A2 A3 A4 A5 A6 A7 A8 A9 A10 A11 A12 A13 A14 A15 , R/W SYNC'),
    'RAM': ('A0 A1 A2 A3 A4 A5 A6 A7 A8 A9 A10 A11 A12 A13 A14 , /CE /WE /OE', 'D0 D1 D2 D3 D4 D5 D6 D7'),
    'EPROM': ('A0 A1 A2 A3 A4 A5 A6 A7 A8 A9 A10 A11 A12 A13 A14 , /CE /OE VPP', 'D0 D1 D2 D3 D4 D5 D6 D7'),
    'MICROCONTROLLER': ('P1 P2 P3 P4 , P5 P6', 'P7 P8 P9 P10 P11 , SPK'),
    'CLOCK': ('SET', 'OUT'), 'SERIAL_PORT': ('A0 R/W /CS PHI2 /RES , SET RX', 'D0 D1 D2 D3 D4 D5 D6 D7 , TX'),
    'RESISTOR_NETWORK': ('1 2 3 4 , COM', '5 6 7 8'),
    'REGULATOR_5V': ('IN', 'OUT'), 'REGULATOR_12V': ('IN', 'OUT'), 'REGULATOR_NEG5V': ('IN', 'OUT'), 'REGULATOR_3V3': ('IN', 'OUT'),
    'REGULATOR_ADJ': ('IN', 'OUT ADJ'), 'TEMP_SENSOR': ('', 'OUT'),
}


def segments():
    """The bars of a digit, each with its letter in it."""
    out, h = [], 5
    for name, x, y, up in (('a', 0, -30, 0), ('b', 16, -15, 1), ('c', 16, 15, 1), ('d', 0, 30, 0), ('e', -16, 15, 1), ('f', -16, -15, 1), ('g', 0, 0, 0)):
        bar = [-15, 0, -10, -h, 10, -h, 15, 0, 10, h, -10, h, -15, 0]
        out.append(('l', 'd', [v for i in range(0, len(bar), 2) for v in ((x - bar[i + 1], y + bar[i]) if up else (x + bar[i], y + bar[i + 1]))]))
        out.append(('t', 'd', [x + 0.5, y, name]))
    return out


# what is no part's symbol: the picture in a display's box, and a chip's supply apart from its gates
ART = {'SEGMENTS': segments(), 'POWER': [('l', 'd', [0, -U, 0, U])]}
HALVES = {'DUAL_FLIP_FLOP', 'DUAL_JK', 'DUAL_TIMER', 'DUAL_DECODER_2TO4'}
# leads for the supply, on top and below
SUPPLY = {'VCC': UP, 'V+': UP, 'VS': UP, 'VCC1': UP, 'VCC2': UP, 'COM+': UP, 'GND': DOWN, 'V-': DOWN, 'VEE': DOWN, 'CC': DOWN}

FONT = {**dict.fromkeys("i!.,:;|'", 2), 'l': 3, 't': 4, 'I': 4, ' ': 4, '(': 4, ')': 4, '[': 4, ']': 4, '{': 4, '}': 4, '*': 4, '"': 4,
        'f': 5, 'k': 5, '<': 5, '>': 5, '@': 7, '~': 7}


def width(text):
    """Of a text in the game's own letters, in pixels."""
    return sum(FONT.get(c, 6) for c in text) - 1 if text else 0
