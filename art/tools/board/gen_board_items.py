#!/usr/bin/env python3
"""The icons of a circuit board on its way down the line, and the card that stands in the card frame.

Every stage is the same card with the same copper on it, so a chest of boards reads as one card being
made: brown paper laminate (straw coloured glass for the layered ones) with copper on it, blue-green
film, dark blue hardened film, bare traces, green mask, parts. The colours are those of the boards
placed in the world (pixels.py, BoardSurface.java).

Run from the repo root:  python3 art/tools/board/gen_board_items.py
then                     python3 art/tools/center_icons.py
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from pixels import ASSETS, BRASS, CREAM, EPOXY, RED, STEEL, TAN, Px, mix  # noqa: E402

# from light to dark
PAPER = ['#b98e5a', '#9d7446', '#825e3a', '#694a30', '#4e3726']
GLASS = ['#d3cf98', '#b9b47c', '#9f9a64', '#827d50', '#625f3e']
COPPER = ['#f3b496', '#e59677', '#d47c5e', '#c0674d', '#a5523d', '#833f30']
FILM = ['#8fd0cc', '#5fb0b0', '#3f9296', '#2f787f', '#235d67']
HARD = ['#6f8fd0', '#4a69ae', '#35508e', '#283f74', '#1e3059']
MASK = ['#4a8568', '#3b7258', '#2f604b', '#295643', '#1d3f35']
TRACE = ['#93c786', '#7db573', '#5a965e', '#417957']
HOLE = '#241a18'

X0, Y0 = 3, 1
# what is on the card: c trace, p pad with a hole, f contact finger, # bare
LAYOUT = ['##########',
          '#pccccccp#',
          '#c######c#',
          '#p###p##c#',
          '#c###c##p#',
          '#c###c####',
          '#p##ccccp#',
          '##p#c#####',
          '##c#c#ccp#',
          '##c#c#c###',
          '##c#c#c###',
          '  f#f#f#  ',
          '  f#f#f#  ']


def sheen(c, r):
    """A streak of light across a smooth face."""
    return (c - r) in (1, 2) or (c - r) == 5


def card(stage, base):
    p = Px(16, 16)
    for r, row in enumerate(LAYOUT):
        for c, what in enumerate(row):
            if what == ' ':
                continue
            edge = c in (0, 9) or r == 0        # routed off, no copper
            on = what in 'cpf'
            lit = sheen(c, r)
            grain = (c * 7 + r * 5) % 9 == 0
            bare = base[1] if lit and not edge else base[3] if grain else base[2]
            metal = COPPER[1] if lit else COPPER[3] if grain or r > 7 else COPPER[2]
            if stage in ('masked', 'assembled', 'tested'):
                x = MASK[1] if lit else MASK[3] if grain else MASK[2]
                if what == 'c':
                    x = TRACE[1] if lit else TRACE[2]
                elif what == 'p':
                    x = BRASS[1]
                elif what == 'f':
                    x = BRASS[1] if r == 11 else BRASS[2]
            elif stage == 'drilled':
                x = bare if edge or (r > 10 and not on) else HOLE if what == 'p' else metal
            elif stage in ('laminated', 'exposed'):
                x = bare if edge or (r > 10 and not on) else FILM[1] if lit else FILM[3] if grain else FILM[2]
                if stage == 'exposed' and on:
                    x = HARD[1] if lit else HARD[2]
            elif stage == 'developed':
                x = bare if edge or (r > 10 and not on) else (HARD[1] if lit else HARD[2]) if on else metal
            elif stage == 'etched':
                x = (HARD[1] if lit else HARD[2]) if on else bare
            else:                                # stripped
                x = HOLE if what == 'p' else metal if on else bare
            p.put(X0 + c, Y0 + r, x)
    if stage in ('assembled', 'tested'):
        parts(p)
    return outline(p, base[4] if stage not in ('masked', 'assembled', 'tested') else '#15302a')


# seen from above: a banded resistor, an electrolytic, a chip and the solder beside them
PARTS = ['..........',
         '..........',
         '..TRTT....',
         '.stltts.o.',
         '.....o....',
         '.AAoEEEEo.',
         'sNMeEEEEe.',
         '.nN.eeeee.',
         '......o.o.',
         '..........']
INK = {'T': TAN[0], 't': TAN[2], 'R': RED[1], 'l': RED[3], 's': STEEL[1], 'o': STEEL[2], 'A': STEEL[0], 'N': '#5a7cb4', 'M': '#3d5c94',
       'n': '#2c4470', 'E': EPOXY[1], 'e': EPOXY[3]}


def parts(p):
    for r, row in enumerate(PARTS):
        for c, k in enumerate(row):
            if k in INK:
                p.put(X0 + c, Y0 + r, INK[k])
    p.put(X0 + 4, Y0 + 5, CREAM[1])             # the chip's first leg


def sticker(p):
    """Tested: the inspector's seal."""
    for c, r, x in ((6, 8, '#f6e6a8'), (7, 8, '#f0c84e'), (8, 8, '#d9a53a'), (6, 9, '#f0c84e'), (7, 9, '#4c8f4e'), (8, 9, '#d9a53a'),
                    (6, 10, '#d9a53a'), (7, 10, '#d9a53a'), (8, 10, '#aa7630')):
        p.put(X0 + c, Y0 + r, x)
    return p


def outline(p, ink):
    """A dark edge of the board's own material round it."""
    solid = [[p.get(x, y)[3] > 0 for x in range(16)] for y in range(16)]
    for y in range(16):
        for x in range(16):
            if not solid[y][x] and any(0 <= x + a < 16 and 0 <= y + b < 16 and solid[y + b][x + a] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                p.put(x, y, ink)
    return p


def sheet(base, x0, y0, x1, y1, thick, inner=()):
    """Copper-clad laminate lying a little turned to the light, its edge towards us."""
    p = Px(16, 16)
    for y in range(y0, y1):
        for x in range(x0, x1):
            c, r = x - x0, y - y0
            t = 0 if (c, r) == (0, 0) else 1 if (c - r) in (1, 2, 5) or r == 0 or c == 0 else 3 if (c * 5 + r * 3) % 13 == 0 else 2
            p.put(x, y, COPPER[t])
    for k in range(thick):
        for x in range(x0, x1):
            p.put(x, y1 + k, COPPER[4] if k in inner else base[1] if (x * 3) % 7 else base[0])
    return outline(p, mix(base[4], '#201410', 0.25))


def frame_card(burnt):
    """What the card frame holds: the front of the card in the upper half, its edge in the lower."""
    p = Px(16, 16)
    for y in range(8):
        for x in range(16):
            p.put(x, y, MASK[1] if (x - y) in (4, 5) else MASK[3] if (x * 7 + y * 5) % 9 == 0 else MASK[2])
    for x in range(3, 13):
        p.put(x, 0, MASK[0])
    for x, y, h in ((4, 1, 6), (6, 3, 4), (8, 1, 6), (11, 2, 5)):
        for k in range(h):
            p.put(x, y + k, TRACE[2] if k else BRASS[1])
    for x in range(4, 12):
        p.put(x, 1, TRACE[2])
    for x in range(3, 13):
        p.put(x, 7, BRASS[1] if x % 2 else MASK[3])
    p.rows(2, ['      EEEE', '      eeee'], {'E': EPOXY[1], 'e': EPOXY[3]})
    for y, c in ((8, MASK[3]), (9, PAPER[1]), (10, PAPER[2]), (11, PAPER[2]), (12, MASK[1]), (13, PAPER[2]), (14, PAPER[3]), (15, MASK[4])):
        p.row(y, c)
    if burnt:
        for y in range(16):
            for x in range(16):
                near = max(0.0, 1 - ((x - 9) ** 2 + (min(y, 7) - 3) ** 2) ** 0.5 / 7)
                c = p.get(x, y)
                q = mix('#%02x%02x%02x' % c[:3], '#1c1816', 0.55 + 0.45 * near)
                p.put(x, y, q)
        for x, y, c in ((8, 3, '#0c0908'), (9, 3, '#0c0908'), (9, 2, '#120d0b'), (10, 3, '#5a2a18'), (7, 3, '#7a3a1c'), (8, 4, '#4a2214'), (9, 4, '#120d0b')):
            p.put(x, y, c)
    return p


ITEMS = {
    'blank_laminate': sheet(PAPER, 2, 3, 14, 12, 1), 'blank_circuit_card': sheet(PAPER, 3, 2, 13, 13, 1),
    'double_sided_laminate': sheet(GLASS, 2, 3, 14, 11, 3, (2,)), 'multilayer_blank': sheet(GLASS, 2, 2, 14, 10, 5, (1, 3)),
    'drilled_board': card('drilled', PAPER), 'laminated_board': card('laminated', PAPER), 'exposed_board': card('exposed', PAPER),
    'developed_board': card('developed', PAPER), 'etched_board': card('etched', PAPER), 'bare_board': card('stripped', PAPER),
    'masked_board': card('masked', PAPER), 'assembled_card': card('assembled', PAPER), 'circuit_card': sticker(card('tested', PAPER)),
    'drilled_panel': card('drilled', GLASS), 'laminated_core': card('laminated', GLASS), 'exposed_core': card('exposed', GLASS),
    'developed_core': card('developed', GLASS), 'etched_core': card('etched', GLASS), 'inner_core': card('stripped', GLASS),
}

if __name__ == '__main__':
    for name, p in ITEMS.items():
        p.im.save(os.path.join(ASSETS, 'textures/item', name + '.png'))
    for name, burnt in (('pcb_card', False), ('pcb_card_burnt', True)):
        frame_card(burnt).im.save(os.path.join(ASSETS, 'textures/block', name + '.png'))
