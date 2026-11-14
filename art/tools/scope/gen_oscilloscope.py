#!/usr/bin/env python3
"""Generates the oscilloscope's block model, its parts texture and the scope probe item texture.

Brass tier (art/CREATE_STYLE.md): the shell references create:block/brass_casing and the
trim create:block/brass_block, world-aligned UVs. Only the tube, knob faces and channel
jacks are Voltaic's own pixels. Run from the repository root.
"""
import json, os
from PIL import Image

RES = "mod/src/main/resources/assets/voltaic"

def auto_uv(face, f, t):
    x0, y0, z0 = f; x1, y1, z1 = t
    if face in ("north", "south"):
        u = (16 - x1, 16 - x0) if face == "north" else (x0, x1)
        return [u[0], 16 - y1, u[1], 16 - y0]
    if face in ("east", "west"):
        u = (16 - z1, 16 - z0) if face == "east" else (z0, z1)
        return [u[0], 16 - y1, u[1], 16 - y0]
    return [x0, z0, x1, z1]

def box(name, f, t, tex, faces=("north", "south", "east", "west", "up", "down"), uv=None):
    return {"name": name, "from": f, "to": t,
            "faces": {fc: {"uv": (uv or auto_uv(fc, f, t)), "texture": tex} for fc in faces}}

els = []
# shell
els.append(box("case", [1, 0, 3], [15, 12, 16], "#casing"))
# brass bezel round the tube (screen x 5..14, y 3..10.2)
els.append(box("bezel_top", [4, 10.2, 2], [15, 11.2, 3], "#trim"))
els.append(box("bezel_bottom", [4, 2, 2], [15, 3, 3], "#trim"))
els.append(box("bezel_left", [14, 3, 2], [15, 10.2, 3], "#trim"))
els.append(box("bezel_right", [4, 3, 2], [5, 10.2, 3], "#trim"))
# corner bolts
for i, (x, y) in enumerate([(4.25, 2.25), (14.25, 2.25), (4.25, 10.45), (14.25, 10.45)]):
    els.append(box(f"bolt_{i}", [x, y, 1.75], [x + 0.5, y + 0.5, 2], "#parts",
                   faces=("north", "east", "west", "up", "down"), uv=[12, 12, 13, 13]))
# the tube face, recessed half a pixel behind the bezel
els.append(box("tube", [5, 3, 2.5], [14, 10.2, 3], "#parts", faces=("north",), uv=[0, 0, 8, 6.4]))
# control strip on the viewer's right: three knobs
for i, y in enumerate([8, 5.5, 3]):
    els.append(box(f"knob_{i}", [1.75, y, 2], [3.5, y + 1.75, 3], "#parts", uv=[8, 4, 11.5, 7.5]))
    els.append(box(f"knob_mark_{i}", [2.5, y + 1.0, 1.95], [2.75, y + 1.6, 2], "#parts",
                   faces=("north",), uv=[12, 4, 12.5, 5]))
# four channel jacks under the tube, CH1 on the viewer's left (high x)
for i, x in enumerate([12.5, 10.25, 8.0, 5.75]):
    els.append(box(f"jack_{i + 1}", [x, 0.6, 2.25], [x + 1.25, 1.85, 3], "#parts",
                   faces=("north", "east", "west", "up", "down"), uv=[8 + 2 * i, 0, 9.5 + 2 * i, 1.5]))
# carrying handle
els.append(box("handle_post_l", [3, 12, 8.5], [4, 14, 9.5], "#trim"))
els.append(box("handle_post_r", [12, 12, 8.5], [13, 14, 9.5], "#trim"))
els.append(box("handle_bar", [3, 14, 8.5], [13, 15, 9.5], "#trim"))

model = {
    "credit": "Create: Voltaic",
    "parent": "block/block",
    "textures": {
        "particle": "create:block/brass_casing",
        "casing": "create:block/brass_casing",
        "trim": "create:block/brass_block",
        "parts": "voltaic:block/oscilloscope_parts",
    },
    "elements": els,
    "display": {
        "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    },
}
os.makedirs(f"{RES}/models/block", exist_ok=True)
json.dump(model, open(f"{RES}/models/block/oscilloscope.json", "w"), indent=2)
json.dump({"parent": "voltaic:block/oscilloscope"}, open(f"{RES}/models/item/oscilloscope.json", "w"), indent=2)
json.dump({"variants": {f"facing={d}": ({"model": "voltaic:block/oscilloscope"} | ({"y": r} if r else {}))
                        for d, r in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]}},
          open(f"{RES}/blockstates/oscilloscope.json", "w"), indent=2)

# ---- parts texture -------------------------------------------------------------------
img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
px = img.load()
# tube: deep phosphor green, a touch lighter in the middle (0..8 x 0..6.4 -> pixels 0..8, 0..7)
for x in range(8):
    for y in range(7):
        d = ((x - 3.5) ** 2 / 16 + (y - 3) ** 2 / 9)
        k = max(0.0, 1 - d)
        px[x, y] = (int(14 + 8 * k), int(26 + 16 * k), int(22 + 10 * k), 255)
# jacks: brass ring look, channel colour inside (CH1 amber, CH2 cyan, CH3 rose, CH4 green)
cols = [(247, 203, 108), (111, 214, 224), (229, 138, 184), (143, 224, 122)]
for i, c in enumerate(cols):
    for x in range(2):
        for y in range(2):
            px[8 + 2 * i + x, y] = c + (255,)
    px[8 + 2 * i + 1, 1] = tuple(int(v * 0.7) for v in c) + (255,)
# knob face: dark bakelite with a light top-left edge
for x in range(8, 12):
    for y in range(4, 8):
        px[x, y] = (58, 44, 36, 255)
for x in range(8, 12):
    px[x, 4] = (92, 72, 58, 255)
for y in range(4, 8):
    px[8, y] = (92, 72, 58, 255)
for x in range(8, 12):
    px[x, 7] = (36, 26, 20, 255)
px[12, 4] = (243, 233, 198, 255)  # knob pointer
px[12, 12] = (247, 203, 108, 255)  # bolt head
os.makedirs(f"{RES}/textures/block", exist_ok=True)
img.save(f"{RES}/textures/block/oscilloscope_parts.png")

# ---- scope probe item: a red tip and a dark ground clip on coiled leads ---------------
it = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
p = it.load()
RED, RED_D, RED_L = (200, 62, 52, 255), (124, 36, 32, 255), (236, 112, 96, 255)
BLK, BLK_D = (54, 58, 70, 255), (32, 34, 42, 255)
BR, BR_D, BR_L = (206, 160, 90, 255), (114, 71, 49, 255), (247, 203, 108, 255)
CREAM = (243, 233, 198, 255)
# red probe body, diagonal from (9,2) to (14,7)
for i in range(5):
    x, y = 9 + i, 2 + i
    p[x, y] = RED; p[x - 1, y] = RED_L; p[x, y + 1] = RED_D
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
os.makedirs(f"{RES}/textures/item", exist_ok=True)
it.save(f"{RES}/textures/item/scope_probe.png")
json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "voltaic:item/scope_probe"}},
          open(f"{RES}/models/item/scope_probe.json", "w"), indent=2)
print("ok")
