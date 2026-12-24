#!/usr/bin/env python3
"""Textures for the placed circuit board (original art, Create-like palette).

parts.png is a 64x64 sheet of 8x8 material swatches, one material per cell, used by the
board's static model (the plate) and by its renderer (components and pin terminals):
cell i sits at column i % 8, row i // 8. Keep CELLS in step with BoardSwatch.java.

Run from the repo root: python3 art/tools/circuit_board/gen_circuit_board.py
"""
from PIL import Image

OUT = "mod/src/main/resources/assets/voltaic/textures/"

CELLS = [
    ("mask", (46, 112, 64)),        # 0 green solder mask
    ("pad", (206, 200, 178)),       # 1 tinned copper pad
    ("resistor", (205, 178, 128)),  # 2 resistor body, beige
    ("band", (120, 52, 36)),        # 3 colour band
    ("cap_blue", (44, 82, 150)),    # 4 electrolytic can
    ("cap_top", (190, 196, 204)),   # 5 can top, aluminium
    ("epoxy", (34, 34, 38)),        # 6 black epoxy (transistors, diodes)
    ("silver", (210, 214, 220)),    # 7 cathode band, via ring
    ("winding", (184, 104, 52)),    # 8 enamelled copper winding
    ("ferrite", (70, 70, 76)),      # 9 ferrite / dark metal
    ("brass", (214, 170, 82)),      # 10 brass terminal posts (Create's brass tone)
    ("red", (186, 44, 38)),         # 11 positive cap
    ("blue", (40, 74, 168)),        # 12 negative cap
    ("bakelite", (58, 42, 34)),     # 13 terminal strip, switch bodies
    ("steel", (150, 154, 160)),     # 14 switch lever, pot shaft
    ("knob", (226, 214, 186)),      # 15 pot knob, cream
    ("trace", (68, 140, 80)),       # 16 copper trace seen through the mask
    ("silk", (236, 236, 228)),      # 17 silkscreen white
    ("char", (24, 20, 18)),         # 18 burnt
    ("lead_red", (200, 50, 40)),    # 19 flying lead, VCC
    ("lead_black", (40, 40, 44)),   # 20 flying lead, GND
    ("lead_blue", (50, 100, 200)),  # 21 flying lead, input
    ("lead_yellow", (226, 186, 52)),# 22 flying lead, output / jumper
    ("fr2", (178, 132, 76)),        # 23 FR-2 paper phenolic edge
    ("trimmer", (52, 92, 170)),     # 24 trimmer pot body
    ("pmos", (64, 56, 52)),         # 25 P-channel package, brown-black
    ("glass", (200, 222, 230)),     # 26 tube and bulb glass (drawn translucent)
    ("led_red", (214, 40, 36)),     # 27 LED lenses, by colour
    ("led_yellow", (236, 196, 40)), # 28
    ("led_green", (60, 200, 70)),   # 29
    ("led_blue", (50, 110, 236)),   # 30
    ("led_white", (236, 240, 246)), # 31
    ("neon", (255, 120, 40)),       # 32 neon glow, orange
    ("violet", (170, 110, 255)),    # 33 regulator / thyratron discharge glow
    ("dial", (236, 228, 204)),      # 34 meter dial face, cream
    ("needle", (30, 26, 24)),       # 35 meter needle
    ("relay_case", (120, 170, 220)),# 36 clear relay cover (drawn translucent)
    ("anode", (96, 98, 104)),       # 37 tube anode, dull nickel
    ("heater", (255, 150, 60)),     # 38 hot heater / filament glow
    ("mov", (46, 96, 160)),         # 39 varistor disc, blue epoxy (as its item)
    ("warm", (255, 226, 150)),      # 40 bulb glow, warm white
    ("ember", (255, 70, 30)),       # 41 red heat: barretter wire, overloaded anode
    ("redstone", (170, 18, 12)),    # 42 redstone band on the reed relay
    ("wheel", (246, 244, 236)),     # 43 digit wheel window
    ("ochre", (204, 146, 42)),      # 44 dipped epoxy: resistor network, resettable fuse
    ("white_epoxy", (222, 218, 204)),# 45 optocoupler package
    ("tape", (228, 178, 62)),       # 46 yellow winding tape on a transformer
    ("sleeve", (44, 54, 68)),       # 47 electrolytic's plastic sleeve, slate
    ("schottky", (52, 72, 104)),    # 48 Schottky and TVS bodies, blue-slate
    ("smoke", (58, 44, 86)),        # 49 a phototransistor's dark violet lens
    ("milky", (226, 230, 232)),     # 50 a diffused lens, unlit
    ("dark_segment", (66, 46, 46)), # 51 an unlit segment of a display
]


def parts():
    img = Image.new("RGBA", (64, 64), (255, 0, 255, 255))
    for i, (name, base) in enumerate(CELLS):
        ox, oy = (i % 8) * 8, (i // 8) * 8
        for y in range(8):
            for x in range(8):
                c = base  # flat fills, as Create paints its materials (no per-texel noise)
                if name in ("brass", "steel", "silver", "pad", "cap_top", "anode"):
                    # metal: a highlight down the top-left, darker bottom-right
                    k = 14 - 4 * (x + y) // 2
                    c = tuple(max(0, min(255, v + k)) for v in c)
                if name == "winding" and y % 2 == 0:
                    c = tuple(int(v * 0.8) for v in c)
                if name == "mask" and (x + 2 * y) % 5 == 0:
                    c = tuple(int(v * 0.93) for v in c)  # glass weave under the mask
                img.putpixel((ox + x, oy + y), c + (255,))
    img.save(OUT + "block/circuit_board/parts.png")


def plate_top():
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = (46, 112, 64)
            if (x + 2 * y) % 5 == 0:
                c = tuple(int(v * 0.93) for v in c)
            if x in (0, 15) or y in (0, 15):
                c = tuple(int(v * 0.85) for v in c)
            img.putpixel((x, y), c + (255,))
    img.save(OUT + "block/circuit_board/plate_top.png")


def plate_side():
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = (178, 132, 76) if y % 4 else (164, 120, 68)   # FR-2 paper layers
            if y % 16 == 0:
                c = (46, 112, 64)   # mask over the top edge
            if y % 16 == 15:
                c = (150, 110, 64)
            img.putpixel((x, y), c + (255,))
    img.save(OUT + "block/circuit_board/plate_side.png")


def plate_bottom():
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = (158, 116, 66) if x in (0, 15) or y in (0, 15) else (170, 126, 72)
            img.putpixel((x, y), c + (255,))
    img.save(OUT + "block/circuit_board/plate_bottom.png")


if __name__ == "__main__":
    import os
    os.makedirs(OUT + "block/circuit_board", exist_ok=True)
    parts()
    plate_top()
    plate_side()
    plate_bottom()
    # the toggle switch, push button and potentiometer items are drawn with the other
    # board parts in art/tools/pcb/gen_pcb_parts2.py


# ---- static block model: the plate ----------------------------------------------------------
# Floor-authored (Placement.SURFACE_FLAT). Everything on the plate, the pin terminals
# included, is drawn by CircuitBoardRenderer from the board's design, since each board's
# pins sit wherever its design puts them.


def cell_uv(name):
    i = [c[0] for c in CELLS].index(name)
    u, v = (i % 8) * 2, (i // 8) * 2
    return [u + 0.25, v + 0.25, u + 1.75, v + 1.75]


def box(frm, to, tex, cell=None):
    faces = {}
    for f in ("north", "south", "east", "west", "up", "down"):
        face = {"texture": tex}
        if cell:
            face["uv"] = cell_uv(cell)
        faces[f] = face
    return {"from": frm, "to": to, "faces": faces}


def model():
    import json
    els = []
    plate = {"from": [0, 0, 0], "to": [16, 1, 16], "faces": {
        "up": {"uv": [0, 0, 16, 16], "texture": "#top"},
        "down": {"uv": [0, 0, 16, 16], "texture": "#bottom"},
        "north": {"uv": [0, 15, 16, 16], "texture": "#side"},
        "south": {"uv": [0, 15, 16, 16], "texture": "#side"},
        "east": {"uv": [0, 15, 16, 16], "texture": "#side"},
        "west": {"uv": [0, 15, 16, 16], "texture": "#side"}}}
    plate["faces"]["north"]["uv"] = [0, 0, 16, 1]
    for f in ("south", "east", "west"):
        plate["faces"][f]["uv"] = [0, 0, 16, 1]
    els.append(plate)
    m = {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": "voltaic:block/circuit_board/plate_top",
            "top": "voltaic:block/circuit_board/plate_top",
            "side": "voltaic:block/circuit_board/plate_side",
            "bottom": "voltaic:block/circuit_board/plate_bottom",
            "parts": "voltaic:block/circuit_board/parts",
        },
        "elements": els,
    }
    with open("mod/src/main/resources/assets/voltaic/models/block/circuit_board.json", "w") as f:
        json.dump(m, f, indent=2)
    variants = {}
    for face, x in (("floor", 0), ("wall", 90), ("ceiling", 180)):
        for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            v = {"model": "voltaic:block/circuit_board"}
            if y:
                v["y"] = y
            if x:
                v["x"] = x
            variants[f"face={face},facing={facing}"] = v
    with open("mod/src/main/resources/assets/voltaic/blockstates/circuit_board.json", "w") as f:
        json.dump({"variants": variants}, f, indent=2)
    for name in ("toggle_switch", "push_button", "potentiometer"):
        with open(f"mod/src/main/resources/assets/voltaic/models/item/{name}.json", "w") as f:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"voltaic:item/{name}"}}, f, indent=2)


if __name__ == "__main__":
    model()
