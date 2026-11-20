#!/usr/bin/env python3
"""Telegraph instruments: the shaft-driven tape transmitter and the Morse register (inker),
plus the paper texture their renderer draws tape with and the tape items' icons.

Create look: casings and brass are Create's own textures by resource location; Voltaic
paints only the paper (textures/block/style/telegraph_paper.png); the item icons come from
gen_item_redraws.py.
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
import gen_item_redraws  # noqa: E402

ITEM_TEX = os.path.join(ASSETS, 'textures/item')
PAPER = ['#f2ead2', '#e9dfc2', '#ddd0ad', '#c9b98e']
SIDES = ('north', 'south', 'east', 'west')


def tex_paper():
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = PAPER[0] if (x * 3 + y * 7) % 11 else PAPER[1]
            put(im, x, y, c)
    return im


def save_item(img, name):
    os.makedirs(ITEM_TEX, exist_ok=True)
    img.save(os.path.join(ITEM_TEX, name + '.png'))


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
    for name, im in gen_item_redraws.icons().items():   # tape icons, redrawn Create-style
        if name != 'acetate_film':
            save_item(im, name)
    tape_transmitter()
    print('morse_register', morse_register())


if __name__ == '__main__':
    main()
