"""Battery bank partials for lead_acid_battery (brief section 7).

Generates models/block/lead_acid_battery/{busbar_east,busbar_south,gauge}.json, their textures
and the Blockbench sources art/lead_acid_battery_{busbar_east,busbar_south,gauge}.bbmodel.
Run from anywhere: python3 art/tools/battery_bank/battery_bank.py
"""
import os, sys, shutil
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'storage'))
from common import Box, Img, build, sh, MOD, REPO

os.makedirs(f'{MOD}/lead_acid_battery', exist_ok=True)
os.makedirs(f'{REPO}/art/lead_acid_battery', exist_ok=True)  # build() writes the .bbmodel here; moved below

# ---------------------------------------------------------------- textures
CU = (196, 112, 64); CUL = (232, 156, 98); CUD = (140, 72, 42); VERD = (96, 150, 120)
BRASS = (214, 166, 66); BRASSL = (240, 206, 120); BRASSD = (150, 104, 40)
STEEL = (112, 116, 124); STEELD = (72, 74, 80)

im = Img(11)
# rows 0..1: strap top (light) and strap sides (mid) running along X; row 2: side, darker
for x in range(15):
    im.px(x, 0, im.jit(CUL if x % 4 else CU, 7))
    im.px(x, 1, im.jit(CU, 7))
    im.px(x, 2, im.jit(CUD, 6))
for x in (3, 10): im.px(x, 1, im.jit(sh(VERD, 0.9), 6))  # a little verdigris
# column 15: strap top running along Z
for y in range(16):
    im.px(15, y, im.jit(CUL if y % 4 else CU, 7))
im.px(15, 7, im.jit(VERD, 6))
# 4..7: brass splice plate, edges darker; (4,4)-(6,6): steel bolt heads
for y in range(4, 8):
    for x in range(4):
        c = BRASSL if y == 4 else BRASSD if y == 7 else BRASS
        im.px(x, y, im.jit(c, 6))
for y in range(4, 6):
    for x in range(4, 6):
        im.px(x, y, im.jit(STEEL if (x + y) % 2 else STEELD, 5))
im.save('battery_busbar')

CREAM = (226, 214, 180); NAVY = (40, 52, 78); SLOT = (36, 34, 32)
im = Img(12)
# plate north face: 10 x 6 at (0,0). u runs east->west as seen from the front, v top->bottom.
for y in range(6):
    for x in range(10):
        border = y in (0, 5) or x in (0, 9)
        im.px(x, y, im.jit(NAVY if border else CREAM, 4))
for (x, y) in ((0, 0), (9, 0), (0, 5), (9, 5)):
    im.px(x, y, BRASS)                                   # corner rivets
for x in (2, 3, 4, 5, 6, 7):                             # lettering strip ("CHARGE")
    if x != 5: im.px(x, 1, im.jit(sh(NAVY, 1.2), 4))
for u in (1, 4, 7):                                      # dark slots behind the 3 segments
    for y in (2, 3):
        im.px(u, y, SLOT); im.px(u + 1, y, SLOT)
for u, c in ((1, (170, 40, 30)), (4, (190, 140, 40)), (7, (60, 130, 60))):
    im.px(u, 4, c); im.px(u + 1, 4, c)                   # printed colour key under each slot
# plate edges: (0,8) for top/bottom, column 15 for the sides; navy enamel
for y in range(8, 10):
    for x in range(10): im.px(x, y, im.jit(NAVY, 4))
for y in range(8):
    im.px(15, y, im.jit(NAVY, 4))
# lit segments at (0,12): red, amber, green, 2x2 each with a hot centre pixel
for i, (c, hot) in enumerate((((214, 52, 36), (255, 140, 110)),
                              ((236, 170, 40), (255, 226, 130)),
                              ((88, 196, 80), (180, 255, 160)))):
    x0 = i * 3
    for y in (12, 13):
        for x in (x0, x0 + 1): im.px(x, y, c)
    im.px(x0, 12, hot)
im.save('battery_gauge')

# ---------------------------------------------------------------- models
# Terminals in lead_acid_battery: caps at y 15..16, z 4..5; positive (red) cap x 4.5..5.5 (west),
# negative (black) cap x 10.5..11.5 (east). Straps run cap-to-cap and stop at the cap faces.
STRAP_Y = (15, 16)
E = dict(region=(0, 1), faces={'up': {'region': (0, 0)}})

def busbar_east():
    # series link: this block's negative cap -> east neighbour's positive cap (x 20.5 = 16 + 4.5)
    B = [Box('strap', (11.5, 15, 4), (20.5, 16, 5), 'bar', skip=('down',), **E)]
    B.append(Box('splice_plate', (15, 14.75, 3.75), (17, 16.25, 5.25), 'bar', region=(0, 4)))
    for x in (15.25, 16.25):
        B.append(Box('bolt', (x, 16.25, 4.25), (x + 0.5, 16.5, 4.75), 'bar', region=(4, 4), skip=('down',)))
    return B

def busbar_south():
    # parallel link: both caps -> the south neighbour's matching caps (z 20 = 16 + 4)
    B = []
    for tag, x in (('pos', 4.5), ('neg', 10.5)):
        B.append(Box(f'strap_{tag}', (x, 15, 5), (x + 1, 16, 20), 'bar', region=(0, 1),
                     faces={'up': {'region': (15, 0)}}, skip=('down',)))
        B.append(Box(f'splice_plate_{tag}', (x - 0.25, 14.75, 15), (x + 1.25, 16.25, 17), 'bar', region=(0, 4)))
        for z in (15.25, 16.25):
            B.append(Box(f'bolt_{tag}', (x + 0.25, 16.25, z), (x + 0.75, 16.5, z + 0.5), 'bar',
                         region=(4, 4), skip=('down',)))
    return B

GLOW = {'neoforge_data': {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}}

def gauge():
    # enamel plate screwed across the front slats, protruding 0.5 px; segments 0.25 px proud of it
    B = [Box('plate', (3, 5, -0.5), (13, 11, 0), 'gauge', region=(0, 8),
             faces={'north': {'region': (0, 0)}, 'east': {'region': (15, 0)}, 'west': {'region': (15, 0)}},
             skip=('south',))]
    # seg_0 (lowest charge, red) on the viewer's left = east (+X) when looking at the north face
    for i, x in enumerate((10, 7, 4)):
        B.append(Box(f'seg_{i}', (x, 7, -0.75), (x + 2, 9, -0.5), 'gauge', region=(i * 3, 12),
                     skip=('south',), extra=GLOW))
    return B

for part, boxes, tex in (('busbar_east', busbar_east(), {'bar': 'battery_busbar'}),
                         ('busbar_south', busbar_south(), {'bar': 'battery_busbar'}),
                         ('gauge', gauge(), {'gauge': 'battery_gauge'})):
    name = f'lead_acid_battery/{part}'
    build(name, boxes, tex, list(tex.values())[0])
    src = f'{REPO}/art/{name}.bbmodel'
    shutil.move(src, f'{REPO}/art/lead_acid_battery_{part}.bbmodel')
os.rmdir(f'{REPO}/art/lead_acid_battery')
