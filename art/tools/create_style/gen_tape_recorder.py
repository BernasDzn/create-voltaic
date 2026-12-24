#!/usr/bin/env python3
"""The tape recorder: an andesite case with two reels, a head and five keys on its front.

North-authored, floor-standing (Placement.HORIZONTAL): the front is at z 1.5, the shaft at the back. Drawn by
TapeRecorderRenderer, in models/block/tape_recorder/: key_* (each in place; one that is down goes 0.8 px in),
tape (from reel to reel past the head), and around the origin at their own depth: pack (what is wound on a
reel, of radius 1 px) and reel. The reels turn about (11.75, 9.75) and (4.25, 9.75).

Anchors: posts on top at z 12: record x 12, play x 8, common x 4.

Run from the repo root:  python3 art/tools/create_style/gen_tape_recorder.py
"""
import json, math, os, sys
from PIL import Image
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import FACES, OUT, Model, rgb, save, ANDESITE, BAKELITE, BRASS, CREAM, RED  # noqa: F401
from gen_item_redraws import ITEM_TEX, PAL, draw

NAME = 'tape_recorder'
SIDES = ('north', 'south', 'east', 'west')
FRONT = ('north', 'east', 'west', 'up', 'down')
TAPE = ['#6b4a35', '#573a29', '#46301f']
REELS_X, REEL_Y = (11.75, 4.25), 9.75
REEL_SIZE = 7          # px of the model across
KEYS = ('record', 'rewind', 'play', 'forward', 'stop')
KEY_X = (12.8, 10.4, 8.0, 5.6, 3.2)

ICONS = {
    'record': ['.......', '..rrr..', '..rrr..', '..rrr..', '.......'],
    'rewind': ['.......', '..d..d.', '.dd.dd.', '..d..d.', '.......'],
    'play': ['..d....', '..dd...', '..ddd..', '..dd...', '..d....'],
    'forward': ['.......', '.d..d..', '.dd.dd.', '.d..d..', '.......'],
    'stop': ['.......', '..ddd..', '..ddd..', '..ddd..', '.......'],
}


def tex_reel():
    """A pressed metal reel at four pixels to the model's one, three windows in it, hub in the middle."""
    n = REEL_SIZE * 4
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    c = n / 2
    for y in range(n):
        for x in range(n):
            dx, dy = x + 0.5 - c, y + 0.5 - c
            d, a = math.hypot(dx, dy), math.degrees(math.atan2(dy, dx)) % 120
            if d > c:
                continue
            spoke = abs(a - 60) > 33 or d < 5.2
            if not spoke and d < c - 2.6:
                continue                                      # a window: the tape shows
            col = ANDESITE[1]
            if d > c - 1.1:
                col = ANDESITE[0] if dx + dy < 0 else ANDESITE[2]   # the rim catches the light
            elif c - 2.6 <= d < c - 1.7:
                col = ANDESITE[2] if dx + dy < 0 else ANDESITE[1]
            elif d < 2.2:
                col = BAKELITE[2]
            elif d < 4:
                col = BRASS[1] if dx + dy < 0 else BRASS[2]
            elif not spoke or 5.2 > d:
                col = ANDESITE[2]
            im.putpixel((x, y), rgb(col))
    return im


def tex_tape():
    """Edges of wound tape: brown, hardly any grain."""
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), rgb(TAPE[1] if (x * 5 + y * 3) % 7 else TAPE[2]))
    return im


def tex_keys():
    """Cream key caps, 7 by 5 pixels each, one below the other."""
    im = Image.new('RGBA', (32, 32), rgb(CREAM[1]))
    for i, k in enumerate(KEYS):
        for y in range(5):
            for x in range(7):
                c = {'r': RED[1], 'd': BAKELITE[1], '.': CREAM[0] if y == 0 else CREAM[2] if y == 4 else CREAM[1]}[ICONS[k][y][x]]
                im.putpixel((x, i * 6 + y), rgb(c))
    return im


# the reel as an item: tape shows through its three windows, the loose end hangs off it
ICON = [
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


class Forward(Model):
    """Written with its front a pixel and a half nearer than it is drawn here, so that a deck let into a wall is almost flush with it."""

    def write(self):
        for el in self.elements:
            if not el['name'].startswith('post'):
                el['from'][2] -= 1.5
                if el['name'] != 'case':
                    el['to'][2] -= 1.5
        super().write()


def body():
    m = Forward(NAME, {'casing': 'create:block/andesite_casing', 'brass': 'create:block/brass_block',
                     'panel': 'voltaic:block/style/bakelite',
                     'iron': 'create:block/industrial_iron_block', 'terminal': 'voltaic:block/style/terminal'},
              'create:block/andesite_casing')
    m.box('case', (0, 0, 4), (16, 15, 16), 'casing')
    # a frame round the dark panel the reels run over
    m.box('frame_bottom', (0, 0, 3), (16, 1, 4), 'casing')
    m.box('frame_top', (0, 14, 3), (16, 15, 4), 'casing')
    m.box('frame_left', (15, 1, 3), (16, 14, 4), 'casing', faces=SIDES)
    m.box('frame_right', (0, 1, 3), (1, 14, 4), 'casing', faces=SIDES)
    m.box('panel', (1, 1, 3.5), (15, 14, 4), 'panel', faces=('north',))
    m.box('key_bed', (1.6, 1, 2.75), (14.4, 3.75, 4), 'brass', faces=FRONT)
    for x in REELS_X:
        m.box('spindle', (x - 0.4, REEL_Y - 0.4, 1.5), (x + 0.4, REEL_Y + 0.4, 3.5), 'iron', faces=FRONT)
    # the head in its brass housing, and a roller either side that the tape turns round
    m.box('head', (6.75, 4.5, 2.25), (9.25, 6.25, 3.5), 'brass', faces=FRONT, uv={f: [3, 3, 5.5, 4.75] for f in FACES})
    m.box('head_top', (7.25, 6.25, 2.5), (8.75, 6.75, 3.5), 'iron', faces=FRONT)
    for x in (13.35, 2.65):
        m.box('roller', (x - 0.5, 4.5, 2), (x + 0.5, 5.5, 3.5), 'iron', faces=FRONT)
    at = []
    for x, sign in ((12, '+'), (8, '+'), (4, '-')):
        at.append(m.post(x, 12, 15, sign, 0.5))
        if x == 8:   # what the tape gives: neither pole of a supply, so a plain brass nut
            m.elements[-1]['faces'] = {f: {'uv': [0, 0, 2, 2], 'texture': '#terminal'} for f in FACES}
    m.write()
    return m, at


def partial(name, textures):
    return Forward(f'{NAME}/{name}', textures, next(iter(textures.values())))


def parts():
    for i, k in enumerate(KEYS):
        m = partial('key_' + k, {'keys': 'voltaic:block/style/recorder_keys'})
        x, v = KEY_X[i], i * 3
        edge = [0, 15, 3.5, 15.5]                            # plain cream
        uv = {f: edge for f in FACES}
        uv['north'] = [0, v, 3.5, v + 2.5]
        m.box('key', (x - 1.05, 1.4, 1.5), (x + 1.05, 3.2, 3), 'keys', faces=FRONT, uv=uv)
        m.write()
    m = partial('tape', {'tape': 'voltaic:block/style/recorder_tape'})
    for x in (13.05, 2.95):
        m.box('strand', (x - 0.1, 5.4, 2.4), (x + 0.1, REEL_Y, 3.1), 'tape', faces=SIDES)
    for a, b in ((9.25, 13.3), (2.7, 6.75)):
        m.box('run', (a, 4.35, 2.4), (b, 4.55, 3.1), 'tape', faces=('north', 'up', 'down'))
    m.write()
    # an octagon: four bars across each other
    m = partial('pack', {'tape': 'voltaic:block/style/recorder_tape'})
    a, b = math.cos(math.pi / 8), math.sin(math.pi / 8)
    for i, (w, h, turn) in enumerate(((a, b, 0), (b, a, 0), (a, b, 45), (b, a, 45))):
        z = 2.4 + 0.01 * i
        rot = {'origin': [0, 0, 0], 'axis': 'z', 'angle': turn} if turn else None
        m.box('bar', (-w, -h, z), (w, h, 3.1), 'tape', faces=FRONT, uv={f: [0, 0, 2, 2] for f in FACES}, rot=rot)
    m.write()
    m = partial('reel', {'reel': 'voltaic:block/style/recorder_reel'})
    r = REEL_SIZE / 2
    m.box('flange', (-r, -r, 2.1), (r, r, 2.1), 'reel', faces=('north',), uv={'north': [0, 0, 14, 14]})
    m.box('back', (-r, -r, 3.2), (r, r, 3.2), 'reel', faces=('north',), uv={'north': [0, 0, 14, 14]})
    m.box('nut', (-0.75, -0.75, 1.6), (0.75, 0.75, 2.1), 'brass', faces=FRONT, uv={f: [5, 5, 6.5, 6.5] for f in FACES})
    m.textures['brass'] = 'create:block/brass_block'
    m.write()


def item(block):
    """The block as an item, with all that the renderer draws in place and half the tape on each reel."""
    whole = Model('../item/' + NAME, dict(block.textures), block.textures['particle'])
    whole.elements = list(block.elements)

    def add(name, dx=0, dy=0, scale=1):
        part = json.load(open(os.path.join(OUT, NAME, name + '.json')))
        whole.textures.update({k: v for k, v in part['textures'].items() if k != 'particle'})
        for el in part['elements']:
            for end in ('from', 'to'):
                x, y, z = el[end]
                el[end] = [round(x * scale + dx, 3), round(y * scale + dy, 3), z]
            if 'rotation' in el:
                el['rotation']['origin'] = [dx, dy, 0]
            whole.elements.append(el)
    for k in KEYS:
        add('key_' + k)
    add('tape')
    for x in REELS_X:
        add('pack', x, REEL_Y, 2.4)
        add('reel', x, REEL_Y)
    whole.write()


if __name__ == '__main__':
    save(tex_reel(), 'recorder_reel')
    save(tex_tape(), 'recorder_tape')
    save(tex_keys(), 'recorder_keys')
    draw(ICON, {**PAL, 't': TAPE[0], 'u': TAPE[2]}).save(os.path.join(ITEM_TEX, 'magnetic_tape.png'))
    parts()
    block, posts = body()
    item(block)
    print(posts)
