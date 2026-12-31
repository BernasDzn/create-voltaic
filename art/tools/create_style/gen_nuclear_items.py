#!/usr/bin/env python3
"""Icons of the reactor's fuel on its way from the ore, the Geiger counter, and the specks of the ore.

Run from the repo root:  python3 art/tools/create_style/gen_nuclear_items.py
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import ASSETS, BRASS, ANDESITE, RED  # noqa: E402
from item_outline import rim  # noqa: E402
from PIL import Image  # noqa: E402

PAL = {
    # uraninite: pitch black with a yellow-green bloom on it
    'a': '#5d665d', 'b': '#434a45', 'c': '#2f3533', 'd': '#212624',
    'p': '#e6ee8a', 'q': '#bccf4e', 'r': '#8ea338', 's': '#667a2e',
    # yellowcake
    'Y': '#fff2a0', 'y': '#f6d74f', 'z': '#dcae32', 'x': '#b18225',
    # the metal: enriched is bright, depleted dull
    'M': '#f3f6ee', 'm': '#cfd8cb', 'n': '#a3b0a2', 'o': '#77867b', 'O': '#55645b',
    'T': '#a7b0b5', 't': '#808b92', 'u': '#626c74', 'v': '#474f57', 'V': '#343a42',
    # pellets, fired ceramic
    'K': '#8b8580', 'k': '#5e5955', 'l': '#443f3d', 'L': '#2f2b2a',
    # zircaloy tubes and their grids
    'Z': '#eef1ee', 'j': '#c3cac6', 'i': '#98a19e', 'h': '#6d7674',
    '1': BRASS[0], '2': BRASS[1], '3': BRASS[2], '4': BRASS[3],
    'A': ANDESITE[0], 'B': ANDESITE[1], 'C': ANDESITE[2], 'D': ANDESITE[3], 'E': ANDESITE[4],
    'P': '#f2ead2', 'Q': '#ddd0ad', 'R': RED[0], 'N': '#2b2422', 'g': '#4d4d54', 'G': '#2c2c31',
}


def paint(rows):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    assert len(rows) == 16
    for y, row in enumerate(rows):
        assert len(row) == 16, (y, row)
        for x, ch in enumerate(row):
            if ch != '.':
                h = PAL[ch].lstrip('#')
                im.putpixel((x, y), tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    return rim(im)


RAW = [
"................",
"................",
".......abb......",
".....aabbbcc....",
"....aabpqbccc...",
"...aabbqqrbccc..",
"...abpbbrsbbcc..",
"..aabqqbbbbbccd.",
"..abbqrsbbpqbcd.",
"..abbbssbbqrccd.",
"..bbpqbbbbrscdd.",
"..bbqrrbbbccddd.",
"...bbsscccccdd..",
"....cccccdddd...",
"......dddd......",
"................"]

CAKE = [
"................",
"................",
"................",
"................",
".......Yy.......",
"......YYyy......",
".....YYYyyy.....",
".....YYyyyyz....",
"....YYyYyyyz....",
"...YYYyyyzyzz...",
"...YyyyYyyyzzx..",
"..YYyyyyyyzyzx..",
"..Yyyzyyyyyzzxx.",
".yyyyyyyzyzzzxx.",
"..zzzzzzzzxxxx..",
"................"]

INGOT = [
"................",
"................",
"................",
"................",
"........123.....",
".....111223333..",
"...11122233334..",
".1111223333444..",
".1122233334445..",
".2333333344455..",
".3333344444555..",
".344444445555...",
".34444455555....",
"..445555........",
"................",
"................"]


def ingot(tones):
    return [''.join(tones[int(c) - 1] if c != '.' else '.' for c in row) for row in INGOT]


PELLETS = [
"................",
"................",
"......KKK.......",
".....KKKKk......",
".....kKKkl......",
".....kkkll......",
".....kkkll......",
"..KKK.kll.KKK...",
".KKKKk...KKKKk..",
".kKKkl...kKKkl..",
".kkkllKKKkkkll..",
".kkkllKKKKkkll..",
"..kllkKKklkll...",
".....kkklL......",
".....kkklL......",
"......llL......."]

def assembly():
    """A bundle of tubes from corner to corner, held by brass grids."""
    rows = []
    for y in range(16):
        row = ''
        for x in range(16):
            along, across = x - y, x + y - 15
            if abs(across) > 3 or abs(along) > 12:
                row += '.'
            elif abs(along) in (0, 1, 10, 11, 12) or abs(along) in (5, 6):
                row += '1223334'[across + 3]
            else:
                row += 'ZjhZjhi'[across + 3]
        rows.append(row)
    return rows


GEIGER = [
"......1111......",
".....1....2.....",
"....11....22....",
"..AAAAAAAAAAAB..",
"..ABBBBBBBBBBC..",
"..ABPPPPPPPQBC..",
"..ABPNPPPRPQBC..",
"..ABPPNPRPPQBC..",
"..ABPPPNPPPQBC..",
"..ABQQQQQQQQBC..",
"..ABBBBBBBBBBC..",
"..AB12BBBGgBBC..",
"..AB34BBBGGBBC..",
"..ABBBBBBBBBBC..",
"..BCCCCCCCCCCD..",
"................"]


def ore():
    """Only the specks: the model lays them over the game's own stone and deepslate."""
    rnd = random.Random(92)
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    ramp = ['#e6ee8a', '#a9bd45', '#6f8432', '#39403a', '#232826']
    ramp = [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,) for h in ramp]
    for cx, cy, w, h in ((4, 3, 3.2, 1.9), (11, 5, 2.8, 2.2), (6, 9, 2.6, 1.8), (13, 11, 2.2, 1.9), (4, 13.4, 2.6, 1.5), (9.5, 13, 1.8, 1.3)):
        for y in range(16):
            for x in range(16):
                dx, dy = (x + .5 - cx) / w, (y + .5 - cy) / h
                d = math.hypot(dx, dy) + rnd.uniform(-.12, .12)
                if d < 1:
                    lit = -(dx + dy) * 0.7 - d * 0.3 + rnd.uniform(-.25, .25)
                    im.putpixel((x, y), ramp[0 if lit > .55 else 1 if lit > .2 else 2 if lit > -.15 else 3 if lit > -.6 else 4])
    return im


if __name__ == '__main__':
    out = os.path.join(ASSETS, 'textures/item')
    for name, rows in (('raw_uranium', RAW), ('yellowcake', CAKE), ('enriched_uranium', ingot('MmnoO')), ('depleted_uranium', ingot('TtuvV')),
                       ('fuel_pellets', PELLETS), ('fuel_assembly', assembly()), ('geiger_counter', GEIGER)):
        paint(rows).save(os.path.join(out, name + '.png'))
    ore().save(os.path.join(ASSETS, 'textures/block/uranium_specks.png'))
