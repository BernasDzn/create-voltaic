#!/usr/bin/env python3
"""Item textures and models for a player's own chips: sand to silicon, the wafer at each step, the die and the packaged chip.

Run from the repo root:  python3 art/tools/pcb/gen_own_chips.py
"""
import json, os, sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, ".."))
from gen_instruments import hexc, ramp, ASSETS, ART  # noqa: E402
from gen_pcb_items import create_outline, blank, outline, heap, blobs, TIN  # noqa: E402
from gen_pcb_parts2 import put  # noqa: E402

SILICON = ["#23262e", "#3b404c", "#5a6170", "#818999", "#aab2be", "#d6dce2"]
SAND = ["#8a7448", "#b49a62", "#d6c088", "#ece0b0", "#fbf5d8"]
RESIST = ["#5a2016", "#8a3422", "#b5502e", "#d67a44", "#f0ac70"]
OXIDE = ["#1e2a5c", "#30468e", "#4a70bc", "#74a4dc", "#b4dcf4"]
JUNCTION = ["#2c1c52", "#4a3084", "#7050b4", "#9c80d4", "#d0bcf0"]
GOLD = ["#6a3e2b", "#996142", "#d0a055", "#f0c56d", "#ffe695"]
CERAMIC = ["#251c3a", "#352950", "#4a3a6c", "#66528c", "#9c86c0"]


def silica_charge():
    """Pale sand with coal through it."""
    return heap(SAND, 11, ["#2a2826", "#4a4642", "#1c1a18"], (7.0, 6.5, 12.3))


def raw_silicon():
    """A broken lump: flat faces that shine, dark cracks between them."""
    rows = ["................", "......4555......", "....34554433....", "...3445543322...", "..344554432212..", "..34455433221...",
            ".2334443322112..", ".12233332211223.", ".11122221123343.", ".01111111234432.", "..0011122344321.", "...01223344321..",
            "....112233211...", ".....0011100....", "................", "................"]
    im = blank()
    for v, row in enumerate(rows):
        for u, c in enumerate(row):
            if c != ".":
                put(im, u, v, hexc(SILICON[int(c)]))
    outline(im)
    return im


def silicon_boule():
    """The crystal as it was drawn from the melt: a round bar standing askew, its neck at the top."""
    im = blank()
    for v in range(16):
        for u in range(16):
            along, across = (u + (15 - v)) / 2 ** 0.5, (u - (15 - v)) / 2 ** 0.5
            half = 3.4 if along < 15.5 else 3.4 - (along - 15.5) * 1.4 if along < 17.4 else 0.75
            if 2.6 <= along <= 20 and abs(across) <= half:
                t = 0.62 - across / 3.4 * 0.42
                t += 0.3 if abs(across + 1.5) < 0.5 else 0
                t -= 0.12 if int(along) % 4 == 0 else 0
                if along < 4.2:
                    t = 0.35
                put(im, u, v, ramp(SILICON, max(0, min(1, t))))
    outline(im)
    return im


def wafer(face, lines=None, blotches=None, sheen=True):
    """A polished disc, its flat at the bottom; {@code lines}: the grid between its dies; {@code blotches}: how a die looks."""
    im = blank()
    for v in range(16):
        for u in range(16):
            r = ((u - 7.5) ** 2 + (v - 7.5) ** 2) ** 0.5
            if r > 7.3 or v > 13:
                continue
            t = 0.6 - (u + v - 15) / 30 * 0.6
            t += 0.25 if sheen and abs(u + v - 11) < 1.5 else 0
            rim = r > 6.3 or v == 13
            if rim:
                c = ramp(SILICON, min(1, 0.72 - (u + v - 15) / 30 * 0.7))
            elif lines and (u % 4 == 3 or v % 4 == 3):
                c = ramp(lines, max(0, min(1, t - 0.1)))
            else:
                c = ramp(face, max(0, min(1, t)))
                if blotches:
                    k = (u % 4, v % 4)
                    c = blotches.get(k) and ramp(blotches[k], max(0, min(1, t))) or c
            put(im, u, v, c)
    return im


def chip_die():
    """One die, seen near: gold pads round the edge, blocks of circuit within."""
    rows = ["................", "................", "..eeeeeeeeeeee..", "..egaagaagaage..", "..eabbbccccdae..", "..egbbbccccdge..",
            "..eabbbccccdae..", "..eaaaaaaaadae..", "..egddffffadge..", "..eaddfggfadae..", "..eaddfggfadae..", "..egddffffadge..",
            "..eagaagaagaae..", "..eeeeeeeeeeee..", "................", "................"]
    ink = {"e": SILICON[3], "a": OXIDE[0], "b": JUNCTION[2], "c": OXIDE[2], "d": OXIDE[3], "f": JUNCTION[3], "g": GOLD[3]}
    im = blank()
    for v, row in enumerate(rows):
        for u, c in enumerate(row):
            if c != ".":
                col = hexc(ink[c])
                if u + v < 12 and c in "bcdf":
                    col = ramp([ink[c], "#ffffff"], 0.18)
                put(im, u, v, col)
    outline(im)
    return im


def custom_chip():
    """A ceramic package with a gold lid over the die."""
    im = blank()
    y0, y1 = 4, 11
    for u in (2, 4, 6, 8, 10, 12, 14):
        for v, t in ((y0 - 2, 0.95), (y0 - 1, 0.7), (y1 + 1, 0.55), (y1 + 2, 0.3)):
            put(im, u, v, ramp(TIN, t))
    for v in range(y0, y1 + 1):
        for u in range(1, 16 - 1):
            t = 0.62 - (u - 1) / 13 * 0.25 - (v - y0) / 7 * 0.15 + (0.25 if v == y0 else 0) + (0.12 if u == 1 else 0)
            put(im, u, v, ramp(CERAMIC, t))
    for v in range(5, 11):
        for u in range(5, 12):
            put(im, u, v, ramp(GOLD, 0.95 if v == 5 else 0.85 if u == 5 else 0.3 if v == 10 or u == 11 else 0.62))
    for i in range(3):
        put(im, 9 - i, 6 + i, hexc("#fff4c8"))
    for v in (7, 8):
        put(im, 1, v, hexc(CERAMIC[0]))
    put(im, 3, 10, hexc(GOLD[3]))
    outline(im)
    return im


TEXTURES = {
    "silica_charge": silica_charge(),
    "raw_silicon": raw_silicon(),
    "silicon_boule": silicon_boule(),
    "silicon_wafer": wafer(SILICON[1:]),
    "coated_wafer": wafer(RESIST),
    "exposed_wafer": wafer(RESIST, ["#7a2c1c", "#a04428", "#c86a3c", "#e8a060"], {(1, 1): RESIST[2:], (0, 1): RESIST[2:], (1, 2): RESIST[2:]}, False),
    "etched_wafer": wafer(OXIDE[1:], SILICON[1:4], {(0, 0): SILICON[2:], (1, 1): SILICON[1:4]}),
    "doped_wafer": wafer(OXIDE[1:], SILICON[1:4], {(0, 0): JUNCTION[1:], (1, 1): JUNCTION[2:], (2, 0): JUNCTION[1:], (0, 2): JUNCTION[1:]}),
    "chip_wafer": wafer(OXIDE[1:], ["#14182e", "#242c50", "#3a4676"],
                        {(0, 0): JUNCTION[2:], (1, 1): GOLD[2:], (2, 0): GOLD[1:], (0, 2): GOLD[1:], (2, 2): JUNCTION[1:]}),
    "chip_die": chip_die(),
    "custom_chip": custom_chip(),
}


def main():
    for name, im in TEXTURES.items():
        create_outline(im).save(os.path.join(ASSETS, "textures", "item", name + ".png"))
        with open(os.path.join(ASSETS, "models", "item", name + ".json"), "w") as fh:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"voltaic:item/{name}"}}, fh, indent=2)
            fh.write("\n")
    size = 96
    sheet = Image.new("RGBA", (len(TEXTURES) * (size + 8) + 8, size + 16), (139, 139, 139, 255))
    for k, im in enumerate(TEXTURES.values()):
        sheet.alpha_composite(im.resize((size, size), Image.NEAREST), (8 + k * (size + 8), 8))
    sheet.save(os.path.join(ART, "renders", "own_chips-sheet.png"))
    print("wrote", len(TEXTURES), "item textures and models")


if __name__ == "__main__":
    main()
