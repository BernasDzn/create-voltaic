#!/usr/bin/env python3
"""Flat item textures and item models for the logic chips (14-lead DIPs).

Shift register, dual D flip-flop, register, adder, mux and PROM: a black epoxy package seen from above at a slight
tilt, seven tinned legs down each long side, the notch and pin-1 dot at the top, and a
coloured type band so they are told apart at a glance (blue shift register, amber
flip-flops, green register, red adder, violet mux, silver PROM); the 16-lead ones are longer. Same palettes, outline and lighting as gen_pcb_parts2.py.

Run from the repo root:  python3 art/tools/pcb/gen_logic_chips.py
"""
import json, os, sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, ".."))
from gen_instruments import hexc, ramp, ASSETS, ART  # noqa: E402
from gen_pcb_items import create_outline, blank, outline, TIN  # noqa: E402
from gen_pcb_parts2 import put, EPOXY  # noqa: E402

BLUE = ["#14284a", "#1e3c6e", "#2c5694", "#4474b8"]
AMBER = ["#4a2a08", "#6e420e", "#9a6016", "#c88424"]


def chip(band, legs=7):
    im = blank()
    x0, x1, y0, y1 = (4, 11, 1, 14) if legs == 7 else (4, 11, 0, 15)
    # legs: seven or eight a side, two texels out from the body, tinned
    for k in range(legs):
        v = y0 + 1 + 2 * k - (0 if legs == 7 else 0)
        for u, t in ((x0 - 2, 0.35), (x0 - 1, 0.7), (x1 + 1, 0.55), (x1 + 2, 0.25)):
            put(im, u, v, ramp(TIN, t))
    # the body, lit from the top left
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            t = 0.55 - (u - x0) / (x1 - x0) * 0.35 - (v - y0) / (y1 - y0) * 0.15
            if u == x0:
                t += 0.25
            if v == y0:
                t += 0.2
            im.putpixel((u, v), ramp(EPOXY, t))
    # notch at the top, pin-1 dot below it on the left
    for u in (7, 8):
        put(im, u, y0, ramp(EPOXY, 0.0))
    put(im, x0 + 1, y0 + 2, hexc("#c8c8c0"))
    # type band across the middle, and a few marking texels under it
    for v in (7, 8):
        for u in range(x0 + 1, x1):
            put(im, u, v, ramp(band, 0.75 if v == 7 else 0.4))
    for u in (x0 + 2, x0 + 3, x0 + 5):
        put(im, u, 11, hexc("#8c8c86"))
    outline(im)
    return im


GREEN = ["#123a1a", "#1c5426", "#2a7436", "#3c964a"]
RED = ["#4a1010", "#6e1a18", "#9a2a24", "#c43e34"]
VIOLET = ["#2c1446", "#401e66", "#5a2c8c", "#7840b0"]
SILVERY = ["#5a5e64", "#80868c", "#aab0b6", "#d4d8dc"]

TEXTURES = {
    "shift_register_chip": chip(BLUE),
    "flip_flop_chip": chip(AMBER),
    "register_chip": chip(GREEN),
    "adder_chip": chip(RED, 8),
    "mux_chip": chip(VIOLET, 8),
    "prom_chip": chip(SILVERY, 8),
}


def main():
    for name, im in TEXTURES.items():
        create_outline(im).save(os.path.join(ASSETS, "textures", "item", name + ".png"))
        m = {"parent": "minecraft:item/generated", "textures": {"layer0": f"voltaic:item/{name}"}}
        with open(os.path.join(ASSETS, "models", "item", name + ".json"), "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
    S = 128
    sheet = Image.new("RGBA", (len(TEXTURES) * (S + 16) + 16, S + 40), (139, 139, 139, 255))
    d = ImageDraw.Draw(sheet)
    for k, (name, im) in enumerate(TEXTURES.items()):
        x = 16 + k * (S + 16)
        sheet.alpha_composite(im.resize((S, S), Image.NEAREST), (x, 16))
        d.text((x, S + 20), name, fill=(40, 40, 40, 255))
    sheet.save(os.path.join(ART, "renders", "logic_chips-sheet.png"))
    print("wrote", len(TEXTURES), "chip textures")


if __name__ == "__main__":
    main()
