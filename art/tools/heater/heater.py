#!/usr/bin/env python3
"""Electric heater: models, textures and Blockbench sources (art brief section 6).

  python3 art/tools/heater/heater.py      (from the repo root)

Writes electric_heater{,_heated,_superheated}.json, the item model, the heater_* textures
and art/electric_heater*.bbmodel. If you edit a model in Blockbench instead, export over the
JSON and stop using this script for that model. Blockbench drops `neoforge_data`, so re-add
the full-bright block on the coil elements by hand after a Blockbench export.
"""
import json, os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'storage'))
from common import Box, Img, build, sh, REPO

ITEM = f'{REPO}/mod/src/main/resources/assets/voltaic/models/item'

# palette, matched to the dynamo (green enamel, black cast iron) and the resistor bank
GREEN = (50, 77, 60); GREEN_L = (66, 98, 78); GREEN_D = (34, 54, 42)
IRON = (46, 46, 50); IRON_L = (70, 70, 76); IRON_D = (30, 30, 33)
BRASS = (214, 170, 80); BRASS_D = (164, 120, 48); BRASS_L = (240, 206, 120)
PORC = (236, 232, 220); PORC_D = (198, 194, 182)
STEA = (196, 180, 150); STEA_D = (158, 142, 116)   # steatite (coil formers, bushings)

# ---------------------------------------------------------------- textures
def iron():
    im = Img(21)
    for y in range(16):
        for x in range(16):
            c = IRON
            if y == 0 or x == 0: c = IRON_L
            elif y == 15 or x == 15: c = IRON_D
            im.px(x, y, im.jit(c, 4))
    im.save('heater_iron')

def enamel():
    im = Img(22)
    for y in range(16):
        for x in range(16):
            c = GREEN
            if y == 0 or x == 0: c = GREEN_L
            elif y == 15 or x == 15: c = GREEN_D
            im.px(x, y, im.jit(c, 4))
    # rivet line along the top band (plate sides are 2 px tall: rows 0..1)
    for x in (1, 5, 10, 14):
        im.px(x, 1, (120, 128, 112)); im.px(x + 1, 1, GREEN_D)
    im.save('heater_enamel')

def top(name, heat):
    """Flat cast-iron hot plate with a raised rim and a cross of ribs; heat tints the middle
    (texture only, not full-bright)."""
    im = Img(23)
    for y in range(16):
        for x in range(16):
            rim = x in (0, 15) or y in (0, 15)
            rib = x in (7, 8) or y in (7, 8)
            c = IRON_L if rim else (IRON if rib else (40, 40, 44))
            d = max(abs(x - 7.5), abs(y - 7.5))
            if heat and not rim and d < 6.5:
                k = (6.5 - d) / 6.5
                hot = (150, 52, 26) if heat == 1 else (210, 110, 40)
                c = tuple(int(c[i] + (hot[i] - c[i]) * k * (0.75 if heat == 1 else 0.9)) for i in range(3))
            im.px(x, y, im.jit(c, 3))
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
        im.px(x, y, (110, 112, 116))
    im.save(name)

def grille():
    """Perforated green-enamel sheet. Faces map the 10x12 region at (0,0); 2x2 punched holes
    (transparent, cutout render type) show the coil behind."""
    im = Img(24)
    holes = set()
    # punched 1 px holes on a 2 px pitch, alternate rows offset by one: a dense perforated sheet
    for y in range(2, 11, 2):
        for x in range(2 if (y // 2) % 2 else 1, 9, 2):
            holes.add((x, y))
    for y in range(12):
        for x in range(10):
            if (x, y) in holes: continue
            c = GREEN
            if x == 0 or y == 0: c = GREEN_L
            elif x == 9 or y == 11: c = GREEN_D
            elif (x, y - 1) in holes: c = sh(GREEN, 0.8)   # lip shadow under each hole
            im.px(x, y, im.jit(c, 4))
    im.save('heater_grille')

def coil(name, wire, wire_d, core, core_d):
    """Nichrome winding on a ceramic former. Region A (0,0 8x2): turns across u, for faces
    whose long axis runs along u. Region B (0,4 2x8): turns across v."""
    im = Img(25)
    for x in range(8):
        for y in range(2):
            w = x % 2 == 0
            c = (wire if y == 0 else wire_d) if w else (core if y == 0 else core_d)
            im.px(x, y, im.jit(c, 3))
    for y in range(4, 12):
        for x in range(2):
            w = y % 2 == 0
            c = (wire if x == 0 else wire_d) if w else (core if x == 0 else core_d)
            im.px(x, y, im.jit(c, 3))
    im.save(name)

def parts():
    """(0,0) porcelain 4x4, (4,0) brass 4x4, (8,0) enamel nameplate 6x2, (0,4) dark iron 4x4."""
    im = Img(26)
    for y in range(4):
        for x in range(4):
            im.px(x, y, im.jit(STEA if (x < 3 and y < 3) else STEA_D, 3))
            im.px(4 + x, y, im.jit(BRASS_L if (x == 0 or y == 0) else (BRASS if x < 3 and y < 3 else BRASS_D), 4))
            im.px(x, 4 + y, im.jit(IRON_D if (x == 3 or y == 3) else IRON, 3))
    # cream enamel nameplate with a navy stripe (as on the resistor bank), brass screw heads
    for x in range(6):
        im.px(8 + x, 0, (232, 226, 204)); im.px(8 + x, 1, (34, 44, 92))
    for x in (9, 10, 12):
        im.px(x, 0, (70, 66, 60))
    for y in range(2):
        im.px(8, y, BRASS_D); im.px(13, y, BRASS_D)
    im.save('heater_parts')

iron(); enamel(); grille(); parts()
top('heater_top', 0); top('heater_top_heated', 1); top('heater_top_superheated', 2)
coil('heater_coil', (96, 88, 84), (72, 66, 64), (176, 170, 158), (140, 134, 124))
coil('heater_coil_heated', (255, 132, 40), (214, 88, 28), (178, 74, 34), (140, 52, 26))
coil('heater_coil_superheated', (255, 248, 214), (255, 222, 140), (255, 176, 80), (226, 132, 52))

# ---------------------------------------------------------------- geometry
ALL = ('north', 'east', 'south', 'west', 'up', 'down')
def only(*keep): return tuple(d for d in ALL if d not in keep)

def boxes(glow):
    B = []
    # cast-iron plinth with a 0.5 px step
    B.append(Box('plinth', (0, 0, 0), (16, 1, 16), 'iron'))
    B.append(Box('plinth_step', (0.5, 1, 0.5), (15.5, 2, 15.5), 'iron', skip=('down',)))
    # cast-iron corner posts
    for x in (1, 13):
        for z in (1, 13):
            B.append(Box('post', (x, 2, z), (x + 2, 14, z + 2), 'iron', skip=('up', 'down')))
    # hot plate, flat top at y = 16 for a basin or boiler
    B.append(Box('hot_plate', (0, 14, 0), (16, 16, 16), 'enamel', faces={'up': 'top', 'down': 'iron'}))
    # perforated grilles on north, west and east (zero thickness, both sides drawn)
    g = {'region': (0, 0)}
    B.append(Box('grille_n', (3, 2, 1.5), (13, 14, 1.5), 'grille', faces={'north': g, 'south': g}, skip=only('north', 'south')))
    B.append(Box('grille_w', (1.5, 2, 3), (1.5, 14, 13), 'grille', faces={'west': g, 'east': g}, skip=only('west', 'east')))
    B.append(Box('grille_e', (14.5, 2, 3), (14.5, 14, 13), 'grille', faces={'west': g, 'east': g}, skip=only('west', 'east')))
    # solid back panel carrying the terminal board
    B.append(Box('back_panel', (3, 2, 13.5), (13, 14, 14.5), 'enamel', skip=('up', 'down')))
    # ceramic coil formers: four porcelain posts on the inner corners
    for x in (3, 11):
        for z in (3, 11):
            B.append(Box('former', (x, 2, z), (x + 2, 14, z + 2), 'parts', faces={d: {'uv': [0, 0, 2, 4]} for d in ALL}, skip=('up', 'down')))
    # nichrome coil: a ring of four runs between the formers at three levels
    hot = {'shade': False, 'neoforge_data': {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}} if glow else None
    A = {'region': (0, 0)}; Bv = {'region': (0, 4)}
    for y in (3.5, 7.25, 11):
        for z in (3.25, 11.25):     # runs along X
            B.append(Box('coil', (5, y, z), (11, y + 1.5, z + 1.5), 'coil',
                         faces={'north': A, 'south': A, 'up': A, 'down': A}, skip=('east', 'west'), extra=hot))
        for x in (3.25, 11.25):     # runs along Z
            B.append(Box('coil', (x, y, 5), (x + 1.5, y + 1.5, 11), 'coil',
                         faces={'east': A, 'west': A, 'up': Bv, 'down': Bv}, skip=('north', 'south'), extra=hot))
    # terminal board on the back (south): porcelain bushings with brass studs and nuts
    for x in (4, 10):
        B.append(Box('bushing', (x, 7, 14.5), (x + 2, 9, 15.25), 'parts', region=(0, 0), skip=('north',)))
        B.append(Box('nut', (x + 0.25, 7.25, 15.25), (x + 1.75, 8.75, 15.5), 'parts', region=(4, 0), skip=('north',)))
        B.append(Box('stud', (x + 0.6, 7.6, 15.5), (x + 1.4, 8.4, 16), 'parts', region=(4, 0), skip=('north',)))
    # cast-iron rain hood over the terminals
    B.append(Box('terminal_hood', (3.5, 10, 14.5), (12.5, 11, 15.75), 'parts', region=(0, 4), skip=('north',)))
    # enamel nameplate on the front grille
    B.append(Box('nameplate', (5, 11.5, 1.25), (11, 13.5, 1.5), 'parts',
                 faces={'north': {'uv': [8, 0, 14, 2]}, 'up': {'uv': [8, 0, 14, 0.25]}, 'down': {'uv': [8, 1.75, 14, 2]},
                        'east': {'uv': [13, 0, 13.25, 2]}, 'west': {'uv': [8, 0, 8.25, 2]}}, skip=('south',)))
    return B

T = {'iron': 'heater_iron', 'enamel': 'heater_enamel', 'top': 'heater_top', 'grille': 'heater_grille',
     'parts': 'heater_parts', 'coil': 'heater_coil'}
build('electric_heater', boxes(False), T, 'heater_iron', 'minecraft:cutout')
build('electric_heater_heated', boxes(True), {**T, 'top': 'heater_top_heated', 'coil': 'heater_coil_heated'}, 'heater_iron', 'minecraft:cutout')
build('electric_heater_superheated', boxes(True), {**T, 'top': 'heater_top_superheated', 'coil': 'heater_coil_superheated'}, 'heater_iron', 'minecraft:cutout')
os.makedirs(ITEM, exist_ok=True)
with open(f'{ITEM}/electric_heater.json', 'w') as fh:
    json.dump({'parent': 'voltaic:block/electric_heater'}, fh, indent=2); fh.write('\n')
print('wrote item electric_heater')
