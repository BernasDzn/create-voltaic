#!/usr/bin/env python3
"""Paints the banners that divide the creative tab into sections, one 162x18 sprite for each.

Run from the repo root:  python3 art/tools/gui/gen_creative_sections.py
Writes textures/gui/sprites/section/<id>.png. The game writes the title on the left, and the right end
carries a small drawing in circuit symbols. Four plates tell the families apart: engraved brass for what
stands in the world, a wooden radio panel, a green circuit board for parts, and a long black chip for ICs.
Everything here is painted from scratch, in the palette of art/tools/create_style/style.py.
"""
import math
import os
import random

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '../../..'))
OUT = os.path.join(ROOT, 'mod/src/main/resources/assets/voltaic/textures/gui/sprites/section')
W, H = 162, 18
MID = 9           # the line the drawings hang on
LEFT = 112        # where they may start: the title has the rest

BRASS = ['#ffeb8c', '#f7cb6c', '#e0b25f', '#cea05a', '#9e6947', '#724731']
WALNUT = ['#5e4330', '#4a3424', '#3f2c1e', '#36261a', '#2d1f15', '#1c120b']
BOARD = ['#5a965e', '#35694f', '#2f604b', '#295643', '#1d3f35']   # the mask of the boards themselves
EPOXY = ['#4c4b52', '#35343a', '#2c2b31', '#252429', '#17161a']
STEEL = ['#e8edf0', '#b9c2c8', '#7f8a92']


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


class Banner:
    def __init__(self, seed):
        self.im = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        self.rnd = random.Random(seed)
        self.ink = '#ffffff'

    def dot(self, x, y, c=None):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < W and 0 <= y < H:
            self.im.putpixel((x, y), rgb(c or self.ink))

    def rect(self, x0, y0, x1, y1, c=None):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.dot(x, y, c)

    def box(self, x0, y0, x1, y1, c=None):
        for x in range(x0, x1 + 1):
            self.dot(x, y0, c), self.dot(x, y1, c)
        for y in range(y0, y1 + 1):
            self.dot(x0, y, c), self.dot(x1, y, c)

    def line(self, x0, y0, x1, y1, c=None):
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for i in range(n + 1):
            self.dot(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, c)

    def path(self, *points, c=None):
        for a, b in zip(points, points[1:]):
            self.line(*a, *b, c)

    def ring(self, cx, cy, r, c=None, gap=None):
        """A circle round (cx, cy); gap leaves out the angles for which it is true."""
        for i in range(int(16 * r) + 8):
            a = 2 * math.pi * i / (int(16 * r) + 8)
            if gap is None or not gap(math.degrees(a)):
                self.dot(math.floor(cx + r * math.cos(a) + .5), math.floor(cy + r * math.sin(a) + .5), c)

    def grain(self, shades, x0, y0, x1, y1, long=False):
        for y in range(y0, y1 + 1):
            x = x0
            while x <= x1:
                run = self.rnd.randint(6, 26) if long else 1
                c = self.rnd.choice(shades)
                self.rect(x, y, min(x1, x + run - 1), y, c)
                x += run


# ---- the four plates ------------------------------------------------------------------------------

def brass(b):
    # brushed metal: flat, a little darker toward the foot, with two slanting gleams
    for y in range(H):
        b.rect(0, y, W - 1, y, '#e3b763' if y < 7 else '#dcad5b' if y < 13 else '#d3a258')
    for x0, wide in ((58, 7), (69, 2)):
        for y in range(H):
            b.rect(x0 + (H - y) // 2, y, x0 + (H - y) // 2 + wide, y, '#efc877')
    b.rect(0, 0, W - 1, 0, BRASS[0]), b.rect(0, 0, 0, H - 1, BRASS[0])
    b.rect(0, H - 1, W - 1, H - 1, BRASS[5]), b.rect(W - 1, 0, W - 1, H - 1, BRASS[5])
    b.rect(1, H - 2, W - 2, H - 2, BRASS[4]), b.rect(W - 2, 1, W - 2, H - 2, BRASS[4])
    for x in (3, W - 6):
        for y in (3, H - 6):
            b.rect(x, y, x + 1, y + 1, BRASS[4])
            b.dot(x, y, BRASS[0])
    b.ink = '#5a3421'


def panel(b):
    b.grain(WALNUT[1:4], 0, 0, W - 1, H - 1, long=True)
    b.box(0, 0, W - 1, H - 1, WALNUT[5])
    b.rect(1, 1, W - 2, 1, WALNUT[0])
    b.rect(1, H - 2, W - 2, H - 2, WALNUT[4])
    b.rect(2, 2, 3, H - 3, BRASS[3]), b.rect(2, 2, 2, H - 3, BRASS[1])
    b.rect(W - 4, 2, W - 3, H - 3, BRASS[3]), b.rect(W - 4, 2, W - 4, H - 3, BRASS[1])
    b.ink = BRASS[1]


def board(b):
    b.rect(0, 0, W - 1, H - 1, BOARD[2])
    b.box(0, 0, W - 1, H - 1, BOARD[4])
    b.rect(1, 1, W - 2, 1, BOARD[0])
    b.rect(1, H - 2, W - 2, H - 2, BOARD[3])
    # traces under the mask, clear of the title, and gold fingers at the right end
    b.path((8, H - 4), (84, H - 4), (94, 4), (W - 7, 4), c=BOARD[1])
    b.path((88, H - 4), (91, H - 4), (97, 7), (W - 7, 7), c=BOARD[1])
    b.path((95, H - 4), (99, 10), (W - 7, 10), c=BOARD[1])
    b.path((102, H - 4), (W - 7, H - 5), c=BOARD[1])
    for y in range(3, H - 3, 3):
        b.rect(W - 6, y, W - 3, y + 1, BRASS[1])
        b.rect(W - 6, y + 1, W - 3, y + 1, BRASS[3])
    for x, y in ((3, 3), (3, H - 5)):
        b.rect(x, y, x + 1, y + 1, BRASS[2])
        b.dot(x + 1, y + 1, BOARD[4])
    b.ink = '#eef4e6'


def chip(b):
    for x in range(5, W - 6, 9):
        for y0, y1, c in ((0, 1, 0), (H - 2, H - 1, 1)):
            b.rect(x, y0, x + 3, y1, STEEL[1])
            b.rect(x, y0, x, y1, STEEL[0])
            b.rect(x + 3, y0, x + 3, y1, STEEL[2])
    b.grain([EPOXY[2], EPOXY[2], EPOXY[2], EPOXY[1], EPOXY[3]], 0, 2, W - 1, H - 3)
    b.rect(0, 2, W - 1, 2, EPOXY[0])
    b.rect(0, H - 3, W - 1, H - 3, EPOXY[4])
    b.rect(W - 1, 3, W - 1, H - 3, EPOXY[4])
    # the notch that marks pin 1
    b.rect(0, 7, 1, 10, EPOXY[4]), b.dot(2, 8, EPOXY[4]), b.dot(2, 9, EPOXY[4])
    b.ink = '#d8dde0'


# ---- the drawings: 40 or so pixels of circuit diagram, ending at x = 151 ----------------------------

def sine(b, x0, x1, cycles, amp, y=MID - .5, grow=False):
    last = None
    for x in range(x0, x1 + 1):
        t = (x - x0) / (x1 - x0)
        a = amp * (math.sin(math.pi * t) if grow else 1)
        p = (x, int(round(y - a * math.sin(2 * math.pi * cycles * t))))
        if last:
            b.line(*last, *p)
        last = p


def square(b, x0, x1, half, hi, lo):
    x, up = x0, False
    while x < x1:
        e = min(x1, x + half)
        b.line(x, hi if up else lo, e, hi if up else lo)
        if e < x1:
            b.line(e, hi, e, lo)
        x, up = e, not up


def zigzag(b, x, y):
    b.path((x, y), (x + 1, y - 2), (x + 3, y + 2), (x + 5, y - 2), (x + 7, y + 2), (x + 9, y - 2), (x + 10, y))


def ray(b, x, y, dx, dy):
    """A short slanting arrow: light coming in or going out."""
    b.path((x, y), (x + 3 * dx, y + 3 * dy)), b.dot(x + 3 * dx, y + 2 * dy), b.dot(x + 2 * dx, y + 3 * dy)


def generators(b):
    b.line(LEFT, MID, 116, MID), b.ring(122, MID, 6), sine(b, 119, 125, 1, 2, MID)
    b.line(128, MID, 137, MID), b.ring(143, MID, 6), b.line(149, MID, 151, MID)
    b.path((141, 11), (141, 7), (143, 9), (145, 7), (145, 11))


def wiring(b):
    for x in (117, 146):
        b.line(x, 2, x, 15), b.line(x - 2, 4, x + 2, 4), b.line(x - 2, 8, x + 2, 8)
    for y in (4, 8):
        for x in range(117, 147):
            t = (x - 117) / 29
            b.dot(x, y + 14 * t * (1 - t) + .3)
        b.line(LEFT, y + 1, 114, y), b.line(149, y, 151, y + 1)


def switches(b):
    b.line(LEFT, 10, 117, 10), b.ring(118, 10, 1), b.line(119, 9, 126, 4), b.ring(127, 10, 1)
    b.line(128, 10, 132, 10), b.box(133, 7, 146, 13), b.line(133, 10, 146, 10), b.line(146, 10, 151, 10)


def loads(b):
    b.line(LEFT, MID, 115, MID), b.ring(121, MID, 6), b.line(117, 5, 125, 13), b.line(125, 5, 117, 13)
    b.line(127, MID, 131, MID)
    for x in (133, 137, 141, 145):
        b.ring(x, MID, 2, gap=lambda a: 20 < a < 160)
    b.line(147, MID, 151, MID)


def nuclear(b):
    b.path((112, 14), (112, 5), (114, 3), (126, 3), (128, 5), (128, 14), (126, 15), (114, 15), (112, 14))   # the vessel, its rods, the core
    for x in (116, 120, 124):
        b.line(x, 1, x, 7)
    for x in range(115, 126, 2):
        b.line(x, 9, x, 13)
    b.path((128, 6), (136, 6)), b.path((128, 12), (136, 12))                    # the loop
    b.box(136, 4, 151, 14), b.path((136, 6), (148, 6), (139, 9), (148, 12), (136, 12))


def railway(b):
    b.line(LEFT, 3, 151, 3)                  # the wire, a pantograph under it, the car and its rails
    b.path((127, 4), (135, 4)), b.path((131, 5), (134, 7), (131, 9))
    b.box(114, 9, 148, 13), b.ring(120, 15, 1), b.ring(142, 15, 1)
    for x in (118, 124, 136, 142):
        b.rect(x, 10, x + 2, 11)


def instruments(b):
    b.ring(120, 13, 8, gap=lambda a: 0 < a < 180), b.line(112, 13, 128, 13), b.line(120, 13, 124, 7)
    b.box(134, 3, 151, 14), sine(b, 136, 149, 2, 3)


def creative(b):
    sine(b, 112, 123, 1, 4)
    b.path((126, 13), (126, 5), (131, 5), (131, 13), (136, 13))
    b.path((139, 13), (145, 5), (151, 13))


def radio(b):
    b.line(116, 4, 116, 14), b.path((112, 4), (116, 8), (120, 4)), b.line(113, 14, 119, 14)
    for r in (5, 8, 11):
        b.ring(118, 7, r, gap=lambda a: 42 < a < 318)
    b.rect(136, 7, 137, 8), b.rect(140, 7, 145, 8), b.rect(148, 7, 149, 8)


def fabrication(b):
    for i in range(4):                       # a laminate, layer by layer
        b.path((114 + i, 13 - 3 * i), (128 + i, 13 - 3 * i))
    b.line(136, 3, 140, 3), b.line(136, 3, 136, 7), b.line(140, 3, 140, 7), b.path((136, 7), (138, 9), (140, 7))
    b.line(138, 9, 138, 11), b.line(132, 13, 137, 13), b.line(139, 13, 146, 13)


def chipmaking(b):
    b.ring(119, MID, 6)                      # a wafer and its dies, and one of them in its package
    b.line(119, 4, 119, 13), b.line(114, MID, 124, MID), b.line(116, 5, 116, 13), b.line(122, 5, 122, 13)
    b.path((128, MID), (133, MID)), b.path((131, 7), (133, MID), (131, 11))
    b.box(137, 5, 151, 12), b.rect(142, 7, 146, 10)
    for x in range(138, 152, 3):
        b.line(x, 3, x, 4), b.line(x, 13, x, 14)


def stages(b):
    for x, y in ((114, 5), (114, 12), (149, 5), (149, 12)):
        b.ring(x, y, 1.5)
    b.path((116, 5), (124, 5), (131, 12), (147, 12)), b.path((116, 12), (122, 12)), b.path((130, 5), (147, 5))
    b.ring(124, 12, 1.5), b.ring(128, 5, 1.5)


def computers(b):
    b.box(112, 2, 131, 13), b.line(117, 15, 126, 15), b.line(121, 14, 122, 14)
    b.path((115, 5), (117, 7), (115, 9)), b.rect(119, 9, 122, 9)
    for y, x0 in ((6, 136), (9, 135)):
        for x in range(x0, 152, 3):
            b.rect(x, y, x + 1, y + 1)
    b.rect(139, 12, 147, 13)


def passives(b):
    b.line(LEFT, MID, 114, MID), zigzag(b, 115, MID), b.line(125, MID, 131, MID)
    b.line(131, 5, 131, 13), b.line(134, 5, 134, 13), b.line(134, MID, 138, MID)
    for x in (140, 144, 148):
        b.ring(x, MID, 2, gap=lambda a: 20 < a < 160)


def controls(b):
    b.ring(114, 11, 1), b.ring(124, 11, 1), b.line(113, 7, 125, 7), b.line(119, 7, 119, 3), b.line(117, 3, 121, 3)
    b.box(131, 6, 139, 12), b.line(133, 12, 137, 6)
    b.ring(143, 11, 1), b.line(144, 10, 149, 5), b.ring(151, 11, 1)


def semiconductors(b):
    b.line(LEFT, MID, 116, MID), b.path((116, 5), (116, 13), (122, 9), (116, 5)), b.line(123, 5, 123, 13)
    b.line(123, MID, 134, MID), b.line(134, 5, 134, 13), b.line(135, 7, 141, 3), b.line(135, 11, 141, 15)
    b.dot(140, 12), b.dot(138, 15), b.dot(141, 13), b.ring(138, MID, 7, gap=lambda a: False)


def indicators(b):
    b.line(LEFT, 11, 116, 11), b.path((116, 7), (116, 15), (122, 11), (116, 7)), b.line(123, 7, 123, 15)
    b.line(123, 11, 128, 11)
    ray(b, 120, 5, 1, -1), ray(b, 126, 5, 1, -1)
    for x in (134, 144):
        b.rect(x + 1, 3, x + 4, 3), b.rect(x + 1, 14, x + 4, 14), b.rect(x + 1, 8, x + 4, 8)
        for y0, y1 in ((4, 7), (9, 13)):
            b.rect(x + 5, y0, x + 5, y1)
            if x == 134:
                b.rect(x, y0, x, y1)


def sensors(b):
    b.line(LEFT, 10, 116, 10), zigzag(b, 117, 10), b.line(127, 10, 131, 10)
    ray(b, 115, 2, 1, 1), ray(b, 121, 2, 1, 1)
    b.line(139, 3, 139, 10), b.line(142, 3, 142, 10), b.line(140, 2, 141, 2), b.ring(140.5, 12, 2.5)
    b.rect(140, 6, 141, 13)
    for y in (4, 6, 8):
        b.dot(145, y), b.dot(146, y)


def valves(b):
    b.ring(131, MID, 7), b.line(127, 5, 135, 5), b.line(131, 5, 131, 1)
    for x in range(126, 137, 3):
        b.line(x, 8, x + 1, 8)
    b.line(116, 8, 123, 8), b.path((128, 14), (128, 12), (134, 12), (134, 16)), b.line(LEFT, 8, 116, 8)
    b.line(139, 5, 151, 5), b.line(131, 1, 139, 1), b.line(139, 1, 139, 5)


def radio_parts(b):
    b.line(114, 3, 136, 3), b.line(114, 14, 136, 14)
    for y in (5, 8, 11):
        b.ring(114, y + .5, 1.7, gap=lambda a: 100 < a < 260)
    b.line(126, 3, 126, 7), b.line(122, 7, 130, 7), b.line(122, 10, 130, 10), b.line(126, 10, 126, 14)
    b.line(121, 12, 131, 5), b.dot(131, 6), b.dot(130, 5)
    b.path((136, 3), (142, 3)), b.path((142, 1), (142, 5), (146, 3), (142, 1)), b.line(147, 1, 147, 5)
    b.line(147, 3, 151, 3), b.line(136, 14, 151, 14)


def analog(b):
    b.path((123, 3), (123, 15), (138, 9), (123, 3))
    b.line(LEFT, 6, 123, 6), b.line(LEFT, 12, 123, 12), b.line(138, 9, 151, 9)
    b.line(125, 7, 127, 7), b.line(125, 11, 127, 11), b.line(126, 10, 126, 12)


def power(b):
    b.box(123, 4, 139, 12), b.line(LEFT, 7, 123, 7), b.line(139, 7, 151, 7), b.line(131, 12, 131, 15)
    b.line(128, 15, 134, 15)
    b.path((126, 9), (129, 6), (133, 6)), b.line(133, 6, 136, 6), b.dot(128, 9)
    b.path((146, 5), (148, 7), (146, 9)), b.path((117, 5), (119, 7), (117, 9))


def gates(b):
    b.path((119, 3), (125, 3)), b.path((119, 14), (125, 14)), b.line(119, 3, 119, 14)
    b.ring(125, 8.5, 5.5, gap=lambda a: 90 < a < 270)
    b.box(131, 7, 133, 9), b.line(134, 8, 138, 8)
    b.line(LEFT, 6, 119, 6), b.line(LEFT, 11, 119, 11)
    b.path((138, 3), (138, 13), (145, 8), (138, 3)), b.box(146, 7, 148, 9), b.line(149, 8, 151, 8)


def routing(b):
    b.path((124, 2), (124, 15), (134, 12), (134, 5), (124, 2))
    for y in (4, 7, 10, 13):
        b.line(114, y, 124, y)
    b.line(134, 8, 151, 8), b.line(129, 14, 129, 16), b.path((126, 10), (129, 8), (132, 8))


def registers(b):
    for x in (114, 126, 138):
        b.box(x, 4, x + 8, 13), b.path((x + 1, 12), (x + 2, 11), (x + 1, 10))
        b.line(x + 9, 7, x + 11, 7)
    b.line(LEFT, 7, 113, 7), b.line(149, 7, 151, 7)
    b.line(118, 6, 118, 9), b.box(129, 6, 131, 9), b.line(142, 6, 142, 9)


def counters(b):
    square(b, 113, 151, 3, 3, 6)
    square(b, 113, 151, 6, 8, 11)
    square(b, 113, 151, 12, 13, 15)


SECTIONS = [
    (brass, generators), (brass, wiring), (brass, switches), (brass, loads), (brass, nuclear), (brass, railway), (brass, instruments),
    (brass, creative), (panel, radio),
    (board, fabrication), (board, stages), (panel, computers), (board, passives), (board, semiconductors), (board, indicators),
    (board, controls), (board, sensors), (panel, valves), (panel, radio_parts),
    (chip, chipmaking), (chip, analog), (chip, power), (chip, gates), (chip, routing), (chip, registers), (chip, counters),
]

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for plate, drawing in SECTIONS:
        b = Banner(drawing.__name__)
        plate(b)
        drawing(b)
        b.im.save(os.path.join(OUT, drawing.__name__ + '.png'))
    print(len(SECTIONS), 'banners')
