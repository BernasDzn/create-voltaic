#!/usr/bin/env python3
"""Paints the guide's GUI sprites: the walnut and brass frame, buttons, cards, and its icons.

Run from the repo root:  python3 art/tools/gui/gen_guide.py
Writes textures/gui/sprites/guide/*.png with the .mcmeta that tells Minecraft how to stretch each.
Everything here is painted from scratch, in the palette of art/tools/create_style/style.py.
"""
import json
import os
import random

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '../../..'))
OUT = os.path.join(ROOT, 'mod/src/main/resources/assets/voltaic/textures/gui/sprites/guide')

BRASS = ['#ffeb8c', '#f7cb6c', '#cea05a', '#9e6947', '#724731']
WALNUT = ['#4a3424', '#3f2c1e', '#36261a', '#2d1f15', '#241810']
SLATE = ['#2b3b49', '#22303c', '#1c2833', '#17212b', '#121a22']
INK = '#140e09'


def rgba(h, a=255):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def image(w, h):
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))


def rect(im, x0, y0, x1, y1, c):
    """Fills x0..x1, y0..y1, both ends in."""
    c = rgba(c) if isinstance(c, str) else c
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            im.putpixel((x, y), c)


def ring(im, inset, c):
    w, h = im.size
    rect(im, inset, inset, w - 1 - inset, inset, c)
    rect(im, inset, h - 1 - inset, w - 1 - inset, h - 1 - inset, c)
    rect(im, inset, inset, inset, h - 1 - inset, c)
    rect(im, w - 1 - inset, inset, w - 1 - inset, h - 1 - inset, c)


def bevel(im, inset, light, dark):
    """A one-pixel ring lit from the top left."""
    w, h = im.size
    rect(im, inset, inset, w - 2 - inset, inset, light)
    rect(im, inset, inset, inset, h - 2 - inset, light)
    rect(im, inset + 1, h - 1 - inset, w - 1 - inset, h - 1 - inset, dark)
    rect(im, w - 1 - inset, inset + 1, w - 1 - inset, h - 1 - inset, dark)


def save(im, name, border=None, tile=False, inner=False):
    os.makedirs(OUT, exist_ok=True)
    im.save(os.path.join(OUT, name + '.png'))
    meta = os.path.join(OUT, name + '.png.mcmeta')
    if border is None and not tile:
        if os.path.exists(meta):
            os.remove(meta)
        return
    scaling = {'type': 'tile' if tile else 'nine_slice', 'width': im.width, 'height': im.height}
    if border is not None:
        scaling['border'] = border
    with open(meta, 'w') as f:
        json.dump({'gui': {'scaling': scaling}}, f, indent=2)
        f.write('\n')


def grain(im, x0, y0, x1, y1, pal, seed, upright=False):
    """Walnut: long streaks along the plank."""
    rnd = random.Random(seed)
    long, short = (y1 - y0 + 1, x1 - x0 + 1) if upright else (x1 - x0 + 1, y1 - y0 + 1)
    for s in range(short):
        i, c = 0, rnd.randrange(1, 4)
        while i < long:
            run = rnd.randrange(5, 15)
            for k in range(i, min(long, i + run)):
                x, y = (x0 + s, y0 + k) if upright else (x0 + k, y0 + s)
                im.putpixel((x, y), rgba(pal[c]))
            i += run
            c = max(0, min(4, c + rnd.choice((-1, 0, 0, 1))))


def window():
    """The case: ink outline, a brass rail, walnut inside it, and an inner ink line."""
    im = image(64, 64)
    grain(im, 0, 0, 63, 63, WALNUT, 7)
    ring(im, 0, INK)
    ring(im, 1, BRASS[3])
    bevel(im, 1, BRASS[1], BRASS[4])
    ring(im, 2, BRASS[2])
    bevel(im, 3, BRASS[4], BRASS[3])
    # corner plates with a screw each
    for cx, cy in ((1, 1), (53, 1), (1, 53), (53, 53)):
        rect(im, cx, cy, cx + 9, cy + 9, BRASS[2])
        rect(im, cx, cy, cx + 9, cy, BRASS[1])
        rect(im, cx, cy, cx, cy + 9, BRASS[1])
        rect(im, cx, cy + 9, cx + 9, cy + 9, BRASS[4])
        rect(im, cx + 9, cy, cx + 9, cy + 9, BRASS[4])
        for x in range(cx + 3, cx + 7):
            for y in range(cy + 3, cy + 7):
                if (x - cx - 4.5) ** 2 + (y - cy - 4.5) ** 2 < 4:
                    im.putpixel((x, y), rgba(BRASS[3]))
        rect(im, cx + 3, cy + 3, cx + 6, cy + 3, BRASS[4])
        for k in range(3, 7):
            im.putpixel((cx + k, cy + 9 - k), rgba(BRASS[4]))
        im.putpixel((cx + 6, cy + 6), rgba(BRASS[0]))
    save(im, 'window', 12)


def panel(name, pal, lit=None, sunk=True):
    """A flat field set into the wood (sunk) or standing on it."""
    im = image(16, 16)
    rect(im, 0, 0, 15, 15, pal[2])
    ring(im, 0, INK)
    if sunk:
        bevel(im, 1, pal[4], pal[1])
    else:
        bevel(im, 1, lit or pal[0], pal[4])
    save(im, name, 3)


def paper():
    """Drafting paper: slate blue with a faint grid, darker every fourth line."""
    im = image(48, 48)
    rect(im, 0, 0, 47, 47, '#1b2630')
    for k in range(0, 48, 12):
        c = '#1e2a35' if k else '#22303c'
        rect(im, k, 0, k, 47, c)
        rect(im, 0, k, 47, k, c)
    rect(im, 0, 0, 0, 47, '#22303c')
    rect(im, 0, 0, 47, 0, '#22303c')
    save(im, 'paper', tile=True)


def leather():
    im = image(32, 32)
    grain(im, 0, 0, 31, 31, ['#33241a', '#2f2118', '#2b1e16', '#281c14', '#251a12'], 21, upright=True)
    save(im, 'wood', tile=True)


def button(name, face, light, dark, edge=INK):
    im = image(16, 16)
    rect(im, 0, 0, 15, 15, face)
    ring(im, 0, edge)
    bevel(im, 1, light, dark)
    for c in ((0, 0), (15, 0), (0, 15), (15, 15)):
        im.putpixel(c, (0, 0, 0, 0))
    save(im, name, 3)


def knob():
    im = image(7, 11)
    rect(im, 0, 0, 6, 10, INK)
    rect(im, 1, 1, 5, 9, BRASS[2])
    rect(im, 1, 1, 5, 1, BRASS[0])
    rect(im, 1, 1, 1, 9, BRASS[1])
    rect(im, 5, 2, 5, 9, BRASS[4])
    rect(im, 1, 9, 5, 9, BRASS[4])
    rect(im, 3, 3, 3, 7, BRASS[4])
    save(im, 'knob')
    hot = im.copy()
    rect(hot, 2, 2, 4, 8, BRASS[1])
    rect(hot, 3, 3, 3, 7, BRASS[3])
    save(hot, 'knob_hot')


ICONS = {
    'back': '''
............
....#.......
...##.......
..###.......
.##########.
###########.
.##########.
..###.......
...##.......
....#.......
............
............''',
    'home': '''
............
.....##.....
....####....
...######...
..########..
.##########.
...######...
...##..##...
...##..##...
...##..##...
............
............''',
    'search': '''
............
...####.....
..#....#....
.#......#...
.#......#...
.#......#...
..#....#....
...######...
.......###..
........###.
.........#..
............''',
    'close': '''
............
............
..##....##..
..###..###..
...######...
....####....
....####....
...######...
..###..###..
..##....##..
............
............''',
    'pin': '''
............
....####....
....####....
....####....
....####....
...######...
..########..
.....##.....
.....##.....
.....##.....
......#.....
............''',
    'play': '''
............
...##.......
...####.....
...######...
...########.
...#########
...########.
...######...
...####.....
...##.......
............
............''',
    'pause': '''
............
..###..###..
..###..###..
..###..###..
..###..###..
..###..###..
..###..###..
..###..###..
..###..###..
..###..###..
............
............''',
    'reset': '''
............
....####.#..
...######...
..##...###..
.##...####..
.##.........
.##......##.
.##......##.
..##....##..
...######...
....####....
............''',
    'ponder': '''
............
...######...
..#......#..
.#..####..#.
.#.##..##.#.
.#.....##.#.
.#....##..#.
..#...#..#..
...##...#...
....#.##....
....#.#.....
.....#......''',
    'smaller': '''
............
............
............
...##.......
..####......
.##..##.....
.######.....
.##..##.###.
.##..##.....
.##..##.....
............
............''',
    'bigger': '''
............
............
............
...##.......
..####...#..
.##..##..#..
.######.###.
.##..##..#..
.##..##..#..
.##..##.....
............
............''',
    'check': '''
............
............
..........#.
.........##.
........##..
.#.....##...
.##...##....
..##.##.....
...###......
....#.......
............
............''',
    'todo': '''
............
...######...
..#......#..
.#........#.
.#........#.
.#........#.
.#........#.
.#........#.
.#........#.
..#......#..
...######...
............''',
    'right': '''
............
....#.......
....##......
....###.....
....####....
....#####...
....####....
....###.....
....##......
....#.......
............
............''',
    'down': '''
............
............
............
.#########..
..#######...
...#####....
....###.....
.....#......
............
............
............
............''',
    'note': '''
............
...######...
..########..
.####..####.
.##########.
.####..####.
.####..####.
.####..####.
.####..####.
..########..
...######...
............''',
    'tip': '''
....####....
...#....#...
..#......#..
..#..##..#..
..#.#..#.#..
..#.#..#.#..
...#.##.#...
....####....
....#..#....
....####....
.....##.....
............''',
    'important': '''
............
.##########.
.##########.
.####..####.
.####..####.
.####..####.
.##########.
.####..####.
.##########.
....###.....
....##......
....#.......''',
    'warning': '''
............
.....##.....
....####....
....#..#....
...##..##...
...##..##...
..###..###..
..########..
.####..####.
.##########.
............
............''',
    'danger': '''
......###...
.....###....
....###.....
...###......
..#######...
.#######....
....###.....
...###......
...##.......
..##........
..#.........
............''',
    'turn': '''
............
....####....
..##....##..
.#........#.
#..........#
#..........#
.#........#.
..##..#.##..
....###.....
......##....
......#.....
............''',
    'out': '''
............
.......####.
........###.
.####..####.
.#....##.##.
.#...##.....
.#..##...#..
.#.......#..
.#.......#..
.#.......#..
.#########..
............''',
    'case': '''
............
............
.....##.....
....#..#....
.##########.
.#........#.
.#........#.
.####..####.
.#...##...#.
.#........#.
.##########.
............''',
}


def icons():
    """White, with a one-pixel shadow: tinted when drawn."""
    for name, art in ICONS.items():
        rows = art.strip('\n').split('\n')
        assert len(rows) == 12 and all(len(r) == 12 for r in rows), name
        im = image(13, 13)
        for y, r in enumerate(rows):
            for x, c in enumerate(r):
                if c == '#':
                    im.putpixel((x + 1, y + 1), (20, 14, 9, 110))
        for y, r in enumerate(rows):
            for x, c in enumerate(r):
                if c == '#':
                    im.putpixel((x, y), (255, 255, 255, 255))
        save(im, 'icon_' + name)
    fwd = Image.open(os.path.join(OUT, 'icon_back.png'))
    rows = ICONS['back'].strip('\n').split('\n')
    im = image(13, 13)
    for dx, col in ((1, (20, 14, 9, 110)), (0, (255, 255, 255, 255))):
        for y, r in enumerate(rows):
            for x, c in enumerate(reversed(r)):
                if c == '#':
                    im.putpixel((x + dx, y + dx), col)
    save(im, 'icon_forward')
    fwd.close()


if __name__ == '__main__':
    window()
    paper()
    leather()
    panel('field', SLATE)
    panel('well', ['#3c4f5f', '#22303c', '#141d26', '#0f171e', '#0c1218'])
    panel('card', ['#4a6072', '#2f4150', '#24333f', '#1b2731', '#141d25'], sunk=False)
    panel('card_hot', ['#f7cb6c', '#3a5062', '#2d3f4d', '#22313d', '#9e6947'], sunk=False)
    panel('slot', ['#53636f', '#3a4853', '#18222b', '#10171d', '#0c1217'])
    button('button', '#5a4130', '#7a5b44', '#3a281b')
    button('button_hot', '#74553d', BRASS[1], '#4a3424')
    button('button_on', BRASS[2], BRASS[0], BRASS[4])
    button('button_off', '#3a2c21', '#463629', '#2c2119')
    button('thumb', BRASS[3], BRASS[2], BRASS[4])
    button('thumb_hot', BRASS[2], BRASS[0], BRASS[4])
    knob()
    icons()
    print('wrote', len(os.listdir(OUT)), 'files to', OUT)
