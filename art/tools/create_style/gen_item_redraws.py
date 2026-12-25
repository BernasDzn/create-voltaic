#!/usr/bin/env python3
"""Item icons redrawn in Create's item style (sprite audit, 2026-11-20).

Create's icons are chunky, lit from the top left, and edged with a darker shade of each material rather
than a black ink line (see item_outline.py). This file paints the icons that did not follow that:
the tape perforator, the paper tapes, the reel of magnetic tape, the acetate film, the wire cutter and the
scope probe. It also softens the near-black outlines of two older icons (kelp ash, photoresist roll) and
paints the strip of paper the telegraph instruments draw their tape with.

Run from the repo root:  python3 art/tools/create_style/gen_item_redraws.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import ASSETS, BRASS, ANDESITE, COPPER, RED  # noqa: E402
from item_outline import rim, create_outline  # noqa: E402
from PIL import Image  # noqa: E402

ITEM_TEX = os.path.join(ASSETS, 'textures/item')

PAPER = ['#f2ead2', '#e9dfc2', '#ddd0ad', '#c9b98e']   # paper tape
PAL = {
    'A': ANDESITE[0], 'B': ANDESITE[1], 'C': ANDESITE[2], 'D': ANDESITE[3], 'E': ANDESITE[4],
    '1': BRASS[0], '2': BRASS[1], '3': BRASS[2], '4': BRASS[3], '5': BRASS[4],
    'P': PAPER[0], 'Q': PAPER[1], 'R': PAPER[2], 'S': PAPER[3],
    'k': '#4a3f35',                                   # a punched hole
    'n': '#2c3c63',                                   # register ink
    'g': '#cfe0e6', 'h': '#b4cad3', 'i': '#98b3bf', 'j': '#e9f3f5', 'w': '#ffffff', 'e': '#6d8794',  # acetate
    'a': '#e3e6e4', 'b': '#b9bfbc', 'c': '#8b918e', 'd': '#55595a',  # tool steel
    'r': RED[0], 's': RED[1],                         # insulated grips
}


def hx(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def draw(rows, pal=PAL, edge=True):
    """Paint a 16x16 pixel map ('.' is clear), then edge it the Create way (unless the map draws its own)."""
    assert len(rows) == 16
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == 16, (y, row)
        for x, ch in enumerate(row):
            if ch != '.':
                im.putpixel((x, y), hx(pal[ch]))
    return rim(im) if edge else im


# The hand perforator: an andesite body with dot, dash and space keys, tape coming out of the side.
PUNCH = [
"................",
"................",
"................",
"................",
"...11..11..11...",
"...23..23..23...",
"..ADDAADDAADDA..",
".AAAAAAAAAAAAAA.",
".BAAAAAAAAAAAAB.",
".BBBBBBBBBBBBBB.",
".CCCCCCCCCCCCCPQ",
".CCC233332CCCRkQ",
".CCC344443CCCRQS",
".CCCCCCCCCCCCRkR",
".DDDDDDDDDDDDD..",
"..E.........E..."]

# A roll of paper tape seen end-on, the loose end curling off to the right.
ROLL = [
"................",
"................",
"....QQQQQ.......",
"..QQPPPPPQQ.....",
".QPPRRRRRPPQR...",
".QPRQQQQQRPQR...",
"QPRQPPPPPQRPQR..",
"QPRQPkkkPQRPQR..",
"QPRQPkkkPQRPQR..",
"QPRQPPPPPQRPQR..",
".QPRQQQQQRPQRR..",
".QPPRRRRRPPQRPQQ",
"..QQPPPPPQQRRQRR",
"....QQQQQRR..SSS",
"................",
"................"]

def strip(code):
    """A strip of tape lying corner to corner; code(i, x, y) marks texels along its centre line."""
    rows = [['.'] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            d = x + y - 15                       # across the strip
            if -3 <= d <= 3 and 1 <= x <= 14 and 1 <= y <= 14 and abs(x - y) <= 12:
                rows[y][x] = 'P' if d < -1 else 'Q' if d < 2 else 'R'
    for i in range(2, 14):
        cx, cy = i, 15 - i
        for x, y, ch in code(i, cx, cy):
            if 0 <= x < 16 and 0 <= y < 16 and rows[y][x] != '.':
                rows[y][x] = ch
    return [''.join(r) for r in rows]


def punched(i, cx, cy):
    """Wheatstone tape: small feed holes down the middle, a dot as two holes across, a dash as two offset."""
    out = []
    if i % 2 == 1 and i not in (5, 9, 13):
        out.append((cx, cy, 'S'))
    if i in (2, 6, 10):
        out += [(cx, cy - 1, 'k'), (cx, cy + 1, 'k')]
    if i in (4, 8, 12):
        out += [(cx, cy - 1, 'k'), (cx + 1, cy - 1, 'k')]
    return out


def inked(i, cx, cy):
    """The register's output: dots and dashes inked along the strip."""
    return [(cx, cy, 'n'), (cx, cy - 1, 'n')] if i in (2, 3, 4, 5, 8, 11, 12, 13) else []


# A sheet of clear acetate with a glint across it.
ACETATE = [
"................",
"................",
"..eeeeeeeeeee...",
"..ejjjjjjjjjge..",
"..ejwhhhhhhhgge.",
"..ejhwhhhhhhhge.",
"..ejhhwhhhhhhge.",
"..ejhhhwhhhhhge.",
"..ejhhhhhhhhhge.",
"..ejhhhhhhwhhge.",
"..ejhhhhhhhwhge.",
"..ejhhhhhhhhwie.",
"..ejhhhhhhhhhie.",
"..egiiiiiiiiiie.",
"...eeeeeeeeeeee.",
"................"]


# The wire cutter: steel jaws with the cutting edge down the middle, a brass pivot rivet, red insulated grips.
CUTTER = [
"................",
"................",
"................",
"..........abd...",
"........aabdbc..",
".......abbdbcc..",
"......abbdbbc...",
"......a12bbc....",
".....ab23cc.....",
"...rrbbccc......",
".rrrrss.rs......",
"rrrss..rrs......",
"sss...rrs.......",
"......rrs.......",
".....rrs........",
".....ss.........",
]


# a reel of recording tape: brown tape through the windows of its flange
REEL = [
"................",
".....AAAAAA.....",
"...AABBBBBBBB...",
"..ABBttttttBBC..",
"..ABBttttttBBC..",
".ABBBButtuBBBBC.",
".ABBBBBBBBBBBBC.",
".ABuBBB12BBBuBC.",
".ABttuB23ButtBC.",
".ABtttuBButttBC.",
".ABtttuBButttBC.",
"..ABttuBButtBC..",
"..BBBBBBBBBBCC.t",
"...BBBBBBBBCC.tt",
".....CCCCCC..tt.",
"...........ttt..",
]


def scope_probe():
    """A red tip and a dark ground clip on coiled leads."""
    it = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    p = it.load()
    RED_M, RED_D, RED_L = (200, 62, 52, 255), (124, 36, 32, 255), (236, 112, 96, 255)
    BLK, BLK_D = (54, 58, 70, 255), (32, 34, 42, 255)
    BR, BR_D, BR_L = (206, 160, 90, 255), (114, 71, 49, 255), (247, 203, 108, 255)
    CREAM = (243, 233, 198, 255)
    # red probe body, diagonal from (9,2) to (14,7)
    for i in range(5):
        x, y = 9 + i, 2 + i
        p[x, y] = RED_M; p[x - 1, y] = RED_L; p[x, y + 1] = RED_D
    p[8, 1] = BR_L; p[7, 0] = CREAM  # tip
    p[13, 7] = RED_D; p[14, 8] = RED_D
    # red lead coil down-left
    for x, y in [(14, 9), (13, 10), (12, 11), (11, 11), (10, 10), (9, 10), (8, 11), (7, 12), (6, 12)]:
        p[x, y] = RED_D
    # ground clip (crocodile) bottom-left
    for x, y in [(1, 9), (2, 9), (3, 9), (4, 10), (5, 11)]:
        p[x, y] = BLK
    for x, y in [(1, 11), (2, 11), (3, 11), (4, 11)]:
        p[x, y] = BLK_D
    p[1, 10] = BR_L; p[2, 10] = BR; p[3, 10] = BR_D
    for x, y in [(6, 13), (7, 14), (8, 14), (9, 13), (10, 13), (11, 14)]:
        p[x, y] = BLK
    return it


def telegraph_paper():
    """The strip the tape instruments' renderer draws: barely speckled, so it reads as paper."""
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            c = PAPER[0] if (x * 3 + y * 7) % 11 else PAPER[1]
            im.putpixel((x, y), tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (255,))
    return im


def icons():
    return {'tape_punch': draw(PUNCH), 'paper_tape': draw(ROLL), 'punched_tape': draw(strip(punched)),
            'inked_tape': draw(strip(inked)), 'acetate_film': draw(ACETATE, edge=False),
            'wire_cutter': draw(CUTTER), 'magnetic_tape': draw(REEL, {**PAL, 't': '#6b4a35', 'u': '#46301f'}),
            'scope_probe': scope_probe()}


# Older icons whose silhouette is a near-black line: recolour it the Create way.
DARK_OUTLINES = {'kelp_ash': (22, 25, 15), 'photoresist_roll': (6, 18, 15)}


def main():
    for name, im in icons().items():
        im.save(os.path.join(ITEM_TEX, name + '.png'))
    for name, ink in DARK_OUTLINES.items():
        p = os.path.join(ITEM_TEX, name + '.png')
        create_outline(Image.open(p).convert('RGBA'), {ink}).save(p)
    telegraph_paper().save(os.path.join(ASSETS, 'textures/block/style/telegraph_paper.png'))
    print('wrote', len(icons()) + len(DARK_OUTLINES), 'item icons')


if __name__ == '__main__':
    main()
