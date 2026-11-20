#!/usr/bin/env python3
"""Telegraph instruments: the shaft-driven tape transmitter and the Morse register (inker),
plus the paper texture their renderer draws tape with and the tape items' icons.

Create look: casings and brass are Create's own textures by resource location; Voltaic
paints only the paper (textures/block/style/telegraph_paper.png) and the item icons.
North-authored, floor-standing (Placement.HORIZONTAL / facing the placer).

Anchors (model pixels):
  tape_transmitter  tape on the reader bed at y 10, z 4-7, pins at x 8; shaft at the back
                    on the block's axis (Create's half shaft, drawn by the renderer)
  morse_register    + post top (3, 6.25, 13), - post top (13, 6.25, 13); paper on the
                    platen at y 7, z 2.5-4.5; inking wheel at x 11

Run from the repo root:  python3 art/tools/create_style/gen_telegraph.py
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ASSETS, FACES, canvas, put, save, rgb, Model, BRASS, ANDESITE, COPPER  # noqa: F401
from PIL import Image

ITEM_TEX = os.path.join(ASSETS, 'textures/item')
PAPER = ['#f2ead2', '#e9dfc2', '#ddd0ad', '#c9b98e']
INK = ['#1d2a4a', '#2c3c63']
DARK = ['#2a2420', '#3a322b']
SIDES = ('north', 'south', 'east', 'west')


def tex_paper():
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = PAPER[0] if (x * 3 + y * 7) % 11 else PAPER[1]
            put(im, x, y, c)
    return im


def item_canvas():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))


def save_item(img, name):
    os.makedirs(ITEM_TEX, exist_ok=True)
    img.save(os.path.join(ITEM_TEX, name + '.png'))


def icon_paper_tape():
    """A roll of narrow paper tape seen end-on, its tail curling off to the right."""
    im = item_canvas()
    for y in range(16):
        for x in range(16):
            r = ((x - 6.5) ** 2 + (y - 8.5) ** 2) ** 0.5
            if r <= 5.6:
                c = PAPER[2] if r > 4.6 else (PAPER[0] if int(r) % 2 else PAPER[1])
                if r < 1.6:
                    c = DARK[1]
                put(im, x, y, c)
    for x in range(10, 16):                               # the tail
        put(im, x, 13, PAPER[1])
        put(im, x, 14, PAPER[3])
    return im


def icon_tape(inked):
    """A diagonal strip of tape: feed holes down its middle and the code holes, or inked marks."""
    im = item_canvas()
    for i in range(16):
        for w in range(-2, 3):
            x, y = i, 15 - i + w
            if 0 <= y < 16:
                put(im, x, y, PAPER[0] if abs(w) < 2 else PAPER[3])
    for i in range(1, 15):
        x, y = i, 15 - i
        if inked:
            if i in (3, 4, 5, 6, 9, 12, 13, 14):
                put(im, x, y - 1, INK[0])
        else:
            if i % 2 == 0:
                put(im, x, y, DARK[1])                      # feed hole
            if i in (2, 6, 10):
                put(im, x - 1, y - 2 + 1, DARK[0])
                put(im, x + 1, y + 2 - 1, DARK[0])
            if i in (4, 12):
                put(im, x, y - 2 + 1, DARK[0])
                put(im, x + 1, y + 1, DARK[0])
    return im


def icon_punch():
    """The hand perforator: an iron body with three key buttons and the tape coming out."""
    im = item_canvas()
    for y in range(6, 14):
        for x in range(2, 14):
            c = ANDESITE[1] if y > 7 else ANDESITE[0]
            if x in (2, 13) or y == 13:
                c = ANDESITE[3]
            put(im, x, y, c)
    for i, kx in enumerate((4, 7, 10)):                  # dot, dash, space keys
        for y in range(3, 6):
            for x in range(kx, kx + 2 + (1 if i == 2 else 0)):
                put(im, x, y, BRASS[1] if y == 3 else BRASS[2])
    for x in range(13, 16):                              # tape out of the side
        put(im, x, 10, PAPER[0])
        put(im, x, 11, PAPER[2])
    put(im, 14, 10, DARK[0])
    return im


def model(name, textures, particle):
    t = {'terminal': 'voltaic:block/style/terminal'}
    t.update(textures)
    return Model(name, t, particle)


def tape_transmitter():
    m = model('tape_transmitter', {'casing': 'create:block/andesite_casing', 'brass': 'create:block/brass_block',
                                   'brass_casing': 'create:block/brass_casing',
                                   'iron': 'create:block/industrial_iron_block'}, 'create:block/andesite_casing')
    m.box('base', (1, 0, 1), (15, 6, 15), 'casing')
    m.box('gearbox', (2, 6, 9), (14, 12, 15), 'casing', faces=SIDES + ('up',))
    m.box('bed', (1, 6, 3), (15, 10, 8), 'brass', faces=SIDES + ('up',))
    # the reader head bridging the tape at x 8: two cheeks and a cap with the contact springs
    m.box('cheek_front', (6, 10, 2.5), (10, 12.5, 3.5), 'brass_casing')
    m.box('cheek_back', (6, 10, 7.5), (10, 12.5, 8.5), 'brass_casing')
    m.box('cap', (6, 12.5, 2.5), (10, 13.5, 8.5), 'brass_casing')
    # the star wheel feeding the tape, and the guide rollers at the ends
    m.box('star_wheel', (10.5, 10, 4.25), (12.5, 11.25, 6.75), 'iron')
    m.box('guide_l', (1, 10, 3.25), (2, 11, 7.75), 'iron')
    m.box('guide_r', (14, 10, 3.25), (15, 11, 7.75), 'iron')
    m.write()


def morse_register():
    m = model('morse_register', {'casing': 'create:block/andesite_casing', 'brass': 'create:block/brass_block',
                                 'coil': 'voltaic:block/style/coil', 'paper': 'voltaic:block/style/telegraph_paper',
                                 'iron': 'create:block/industrial_iron_block'}, 'create:block/andesite_casing')
    m.box('base', (1, 0, 1), (15, 4, 15), 'casing')
    m.box('platen', (1, 4, 2), (15, 7, 5), 'brass', faces=SIDES + ('up',))
    m.box('clockwork', (1, 4, 6), (5, 10, 12), 'casing', faces=SIDES + ('up',))
    m.box('winder', (2.5, 10, 8.5), (3.5, 11.5, 9.5), 'iron')
    m.box('roll', (11, 4, 6), (15, 8, 9), 'paper', faces=SIDES + ('up',))
    m.box('roll_hub', (10.5, 5.5, 7), (11, 6.5, 8), 'iron')
    m.box('coil_l', (6, 4, 9), (8, 9, 11), 'coil', faces=SIDES + ('up',))
    m.box('coil_r', (8.5, 4, 9), (10.5, 9, 11), 'coil', faces=SIDES + ('up',))
    m.box('armature', (5.5, 9, 6), (12, 10, 11.5), 'brass')
    m.box('pen_arm', (10.5, 7.5, 3), (11.5, 9, 6), 'brass')
    plus = m.post(3, 13, 4, '+', 1.5)
    minus = m.post(13, 13, 4, '-', 1.5)
    m.write()
    return {'+': plus, '-': minus}


def main():
    save(tex_paper(), 'telegraph_paper')
    save_item(icon_paper_tape(), 'paper_tape')
    save_item(icon_tape(False), 'punched_tape')
    save_item(icon_tape(True), 'inked_tape')
    save_item(icon_punch(), 'tape_punch')
    tape_transmitter()
    print('morse_register', morse_register())


if __name__ == '__main__':
    main()
