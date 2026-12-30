#!/usr/bin/env python3
"""Flat item textures and item models for the everyday board parts and every chip.

Twenty components (electrolytic, resistor network, bridge, triac, seven-segment display ...),
each drawn as the part it is; three-lead power and small-signal packages; and the dual in-line
chips. A chip lies on its side so that the last digits of its type number read across its
back, as they do on a real one, over a band in the colour of its family (blue gates, violet
decoders, green registers, amber counters, copper analog, red power). The big ones of a computer
look as they did in their day: white ceramic with a gold lid, a window over the die, a can.

Same palettes and lighting as gen_pcb_parts2.py: light from the top left, Create-style edges
(create_outline: a darker shade of the material, never black ink), opaque texels only.

Run from the repo root:  python3 art/tools/pcb/gen_common_parts.py
It also writes art/renders/common_parts-sheet.png.
"""
import json, os, sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, ".."))
from gen_instruments import hexc, ramp, ASSETS, ART  # noqa: E402
from gen_pcb_items import create_outline, blank, outline, axial, shade3, SHADE, TIN, COPPER, WIRE  # noqa: E402
from gen_pcb_parts2 import put, legs, EPOXY, BAKELITE  # noqa: E402
from gen_radio_parts import disc, lit, SILVER, STEEL  # noqa: E402

INK = hexc("#e8e4d8")
SILK = hexc("#cfcdc2")

FAMILY = {
    "logic": ["#1e3c6e", "#2c5694", "#4474b8", "#6a98d4"],
    "decoders": ["#401e66", "#5a2c8c", "#7840b0", "#9c6ccc"],
    "registers": ["#1c5426", "#2a7436", "#3c964a", "#62b86a"],
    "counters": ["#6e420e", "#9a6016", "#c88424", "#e4ac50"],
    "analog": ["#6b3416", "#8f4a20", "#b3622c", "#cf7d3d"],
    "power": ["#6e1a18", "#9a2a24", "#c43e34", "#dc6a5c"],
    "sensors": ["#1a5a5e", "#26787c", "#3a9a9c", "#66bcba"],
    "computer": ["#8a775a", "#b5a27c", "#d9caa0", "#efe3bf"],
}

DIGITS = {
    "0": ["###", "#.#", "#.#", "#.#", "###"], "1": ["#", "#", "#", "#", "#"],
    "2": ["###", "..#", "###", "#..", "###"], "3": ["###", "..#", ".##", "..#", "###"],
    "4": ["#.#", "#.#", "###", "..#", "..#"], "5": ["###", "#..", "###", "..#", "###"],
    "6": ["###", "#..", "###", "#.#", "###"], "7": ["###", "..#", "..#", "..#", "..#"],
    "8": ["###", "#.#", "###", "#.#", "###"], "9": ["###", "#.#", "###", "..#", "###"],
    "-": ["..", "..", "##", "..", ".."], ".": [".", ".", ".", ".", "#"],
    "J": [".##", "..#", "..#", "#.#", ".#."], "D": ["##.", "#.#", "#.#", "#.#", "##."],
}


def width(text):
    return sum(len(DIGITS[c][0]) for c in text) + len(text) - 1


def write(im, text, u, v, color=SILK):
    for c in text:
        for j, row in enumerate(DIGITS[c]):
            for i, ch in enumerate(row):
                if ch == "#":
                    put(im, u + i, v + j, color)
        u += len(DIGITS[c][0]) + 1


def epoxy(im, x0, x1, y0, y1, pal=EPOXY, corners=()):
    """A moulded block: the top and left edges catch the light, the bottom and right ones fall off."""
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            if (u, v) in corners:
                continue
            t = 0.5 - (u - x0) / max(1, x1 - x0) * 0.22 - (v - y0) / max(1, y1 - y0) * 0.12
            t += 0.24 if v == y0 else 0
            t += 0.16 if u == x0 else 0
            put(im, u, v, ramp(pal, t))


# ---- chips -------------------------------------------------------------------------------------

def chip(text, family, leads):
    """A dual in-line package on its side: four legs a side for an 8-lead one, seven for the rest;
    the 18 and 20-lead ones have a deeper body."""
    im = blank()
    y0, y1 = (3, 12) if leads >= 18 else (4, 11)
    for u in ((2, 6, 9, 13) if leads == 8 else (1, 3, 5, 7, 9, 11, 13) if leads < 16 else (0, 2, 4, 6, 8, 10, 12, 14)):
        u += 0 if leads == 8 else 1
        for v, t in ((y0 - 2, 0.95), (y0 - 1, 0.7), (y1 + 1, 0.55), (y1 + 2, 0.3)):
            put(im, u, v, ramp(TIN, t))
    epoxy(im, 1, 14, y0, y1)
    band = FAMILY[family]
    for u in range(1, 15):
        t = 0.85 - (u - 1) / 13 * 0.4
        put(im, u, y1 - 1, ramp(band, t))
        if leads >= 18:
            put(im, u, y1 - 2, ramp(band, min(0.99, t + 0.2)))
    text_v = y0 + 1
    write(im, text, 8 - (width(text) + 1) // 2, text_v)
    for v in (y0 + 3, y0 + 4) if leads < 18 else (y0 + 4, y0 + 5):   # the notch at pin 1's end
        put(im, 0, v, (0, 0, 0, 0))
        put(im, 1, v, ramp(EPOXY, 0.0))
    # the epoxy's own edge, and none round the legs: they are bright against the slot as they are
    for v in range(y0, y1 + 1):
        for u in (0, 15):
            if not im.getpixel((u, v))[3]:
                put(im, u, v, hexc("#141008"))
    for u in range(1, 15):
        for v in (y0 - 1, y1 + 1):
            if not im.getpixel((u, v))[3]:
                put(im, u, v, hexc("#141008"))
    return im


def big_chip(pal):
    """A chip as wide as the slot, legs above and below: what its package shows is drawn on top."""
    im = blank()
    for u in range(1, 15, 2):
        for v, t in ((1, 0.95), (2, 0.7), (13, 0.55), (14, 0.3)):
            put(im, u, v, ramp(TIN, t))
    epoxy(im, 0, 15, 3, 12, pal)
    for v in (7, 8):   # the notch at pin 1's end
        put(im, 0, v, ramp(EPOXY, 0.0))
    return im


CERAMIC = ["#8d897f", "#b5b1a4", "#d6d2c5", "#f3f0e6"]
CERDIP = ["#2b3346", "#414e63", "#58677d", "#7c8ba0"]
GOLD = ["#8a5a2c", "#b98a45", "#e6bb64", "#ffe695"]


def processor():
    im = big_chip(CERAMIC)
    epoxy(im, 5, 11, 5, 10, GOLD)
    for k in range(4):
        put(im, 6 + k, 9 - k, hexc("#fff3bf"))
    for u in (2, 3, 4):
        put(im, u, 11, ramp(GOLD, 0.6))
    return im


def eprom():
    im = big_chip(CERDIP)
    for v, (a, b) in zip(range(4, 12), ((6, 9), (5, 10), (4, 11), (4, 11), (4, 11), (4, 11), (5, 10), (6, 9))):
        for u in range(a, b + 1):
            edge = u in (a, b) or v in (4, 11)
            put(im, u, v, hexc("#cfcbbd" if edge else "#2a686e"))
    for u, v, c in ((6, 6, "#d0a055"), (7, 6, "#d0a055"), (6, 7, "#d0a055"), (9, 7, "#5cb4ac"), (9, 8, "#5cb4ac"), (7, 9, "#7748ac"),
                    (8, 9, "#7748ac"), (8, 5, "#c2f0f2"), (9, 5, "#c2f0f2")):
        put(im, u, v, hexc(c))
    return im


def clock_can():
    im = blank()
    for u in (2, 6, 9, 13):
        for v, t in ((10, 0.8), (11, 0.7), (12, 0.55), (13, 0.4)):
            put(im, u, v, ramp(TIN, t))
    epoxy(im, 0, 15, 8, 9, TIN)
    epoxy(im, 1, 14, 2, 8, SILVER)
    for u, v in ((4, 6), (5, 6), (5, 5), (5, 4), (6, 4), (7, 4), (7, 5), (7, 6), (8, 6), (9, 6), (9, 5), (9, 4), (10, 4), (11, 4)):
        put(im, u, v, hexc("#304c84"))
    return im


def power(text=None, family=None, art=None):
    """A TO-220 power package: a tinned tab with its bolt hole, a black body, three legs."""
    im = blank()
    x0, x1 = 2, 13
    for v in range(1, 5):
        for u in range(x0 + 1, x1):
            if v == 1 and u in (x0 + 1, x1 - 1):
                continue
            im.putpixel((u, v), ramp(TIN, 0.78 - (u - x0) * 0.045 - (v - 1) * 0.05))
    for u in (7, 8):
        im.putpixel((u, 2), ramp(TIN, 0.2))
        im.putpixel((u, 3), ramp(TIN, 0.05))
    epoxy(im, x0, x1, 5, 12)
    if text:
        write(im, text, 8 - (width(text) + 1) // 2, 6, INK)
        for u in range(x0, x1 + 1):
            put(im, u, 12, ramp(FAMILY[family], 0.8 - (u - x0) * 0.03))
    else:
        for j, row in enumerate(art):
            for i, ch in enumerate(row):
                if ch == "#":
                    put(im, 4 + i, 6 + j, INK)
    outline(im)
    legs(im, (4, 8, 11), 13)
    return im


def small(text, family=None):
    """A TO-92 small-signal package, flat face front."""
    im = blank()
    w = max(8, width(text) + 1)
    x0 = 8 - w // 2
    x1 = x0 + w - 1
    epoxy(im, x0, x1, 2, 10, corners=((x0, 2), (x1, 2)))
    write(im, text, 8 - (width(text) + 1) // 2, 4, INK)
    if family:
        for u in range(x0, x1 + 1):
            put(im, u, 10, ramp(FAMILY[family], 0.8 - (u - x0) * 0.04))
    outline(im)
    legs(im, (5, 8, 10), 11)
    return im


# ---- components ----------------------------------------------------------------------------------

def electrolytic():
    """A big aluminium electrolytic: charcoal sleeve with a pale stripe of minus signs, the
    scored vent on top."""
    im = blank()
    SLEEVE = ["#15191f", "#222932", "#323c48", "#47545f", "#64737c"]
    x0, x1, y0, y1 = 3, 12, 1, 12
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            if u in (x0, x1) and v in (y0, y1):
                continue
            if v <= y0 + 2:
                px = ramp(TIN, 0.85 - (u - x0) * 0.05 - (v - y0) * 0.06)
                if (u + v) in (9, 10) and v == y0 + 1 or (v == y0 + 1 and u in (6, 7, 8, 9)) or (u in (7, 8) and v < y0 + 3):
                    px = ramp(TIN, 0.3)                     # the scored cross that lets it vent
            elif v == y1:
                px = ramp(SLEEVE, 0.1)
            elif u in (x1 - 2, x1 - 1):
                px = ramp(TIN, 0.75 if u == x1 - 2 else 0.55) if v % 3 != 1 else ramp(SLEEVE, 0.1)
            else:
                t = {x0: 0.25, x0 + 1: 0.85, x0 + 2: 0.65, x0 + 3: 0.5}.get(u, 0.38)
                px = ramp(SLEEVE, t)
            im.putpixel((u, v), px)
    outline(im)
    legs(im, (5, 10), y1 + 1, shorter=(10,))
    return im


def resistor_network():
    """Eight resistors in one ochre-dipped slab, nine leads in a line, a dot at the common one."""
    im = blank()
    OCHRE = ["#5a3c10", "#8a5e18", "#b88228", "#d8a440", "#f0c86c"]
    x0, x1, y0, y1 = 1, 14, 4, 10
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            if (u, v) in ((x0, y0), (x1, y0)):
                continue
            t = 0.62 - (u - x0) * 0.018 - (v - y0) * 0.05 + (0.22 if v == y0 else 0)
            im.putpixel((u, v), ramp(OCHRE, t))
    for u, v in ((2, 8), (3, 8), (2, 9), (3, 9)):
        put(im, u, v, ramp(OCHRE, 0.05))
    for u in (6, 7, 9, 10, 12):                               # printing
        put(im, u, 7, ramp(OCHRE, 0.12))
    outline(im)
    legs(im, range(1, 15, 2), y1 + 1, 14)
    return im


def ferrite_bead():
    """A dull grey ferrite cylinder threaded on a wire."""
    IRON = ["#26262a", "#3a3a40", "#52525a", "#6e6e78", "#92929c"]

    def spec(a, p):
        return ramp(IRON, 0.48 + SHADE[p] * 0.9 - (0.25 if a in (-4, 4) else 0) + (0.04 if (a * 7 + p) % 5 == 0 else 0))
    im = axial(spec, 5)
    for u, v in ((10, 5), (5, 10)):                           # the hole each end of it
        put(im, u, v, ramp(IRON, 0.02))
    return im


def transformer():
    """A little mains transformer: a stack of steel laminations round a coil under yellow tape."""
    im = blank()
    TAPE = ["#6a4a10", "#96701c", "#c49a30", "#e4c058", "#f6dc8c"]
    for v in range(2, 13):
        for u in range(1, 15):
            t = 0.62 - (u - 1) * 0.025 - (v - 2) * 0.02
            t += -0.14 if v % 2 else 0.04                     # the laminations' edges
            t += 0.15 if v == 2 or u == 1 else 0
            im.putpixel((u, v), ramp(STEEL, t))
    for v in range(4, 11):
        for u in range(4, 12):
            if v in (4, 10):
                px = ramp(COPPER, 0.55 if u % 2 else 0.8)     # turns showing past the tape
            else:
                px = ramp(TAPE, 0.8 - (u - 4) * 0.06 - (v - 5) * 0.04)
            im.putpixel((u, v), px)
    for u, v in ((6, 6), (6, 8), (7, 6), (7, 7), (7, 8), (9, 6), (9, 8)):
        put(im, u, v, ramp(TAPE, 0.12))
    outline(im)
    legs(im, (3, 5, 10, 12), 13)
    return im


def quartz():
    """A quartz crystal in its pressed steel can, frequency stamped on its flank."""
    im = blank()
    x0, x1, y0, y1 = 2, 13, 3, 10
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            if (u, v) in ((x0, y0), (x1, y0), (x0, y0 + 1), (x1, y0 + 1)) and v == y0:
                continue
            t = 0.7 - (u - x0) * 0.035 - (v - y0) * 0.045 + (0.2 if v == y0 else 0) + (0.12 if u == x0 + 1 else 0)
            im.putpixel((u, v), ramp(SILVER, t))
    for u in range(1, 15):                                     # the rolled seam
        put(im, u, 11, ramp(SILVER, 0.85 - (u - 1) * 0.045))
    for u in (5, 6, 7, 9, 10):                                 # its frequency, stamped too small to read
        put(im, u, 6, ramp(STEEL, 0.45))
    for u in (5, 6, 8, 9):
        put(im, u, 8, ramp(STEEL, 0.45))
    outline(im)
    legs(im, (5, 10), 12)
    return im


def schottky():
    """A Schottky rectifier: a fat slate body with a broad silver cathode band."""
    SLATE = ["#141c28", "#1f2c3e", "#304258", "#486078", "#6a849c"]

    def spec(a, p):
        if a in (2, 3, 4):
            return ramp(SILVER, 0.62 + SHADE[p])
        return shade3(SLATE, p, 0.5)
    return axial(spec, 6)


def tvs():
    """A two-way transient suppressor: a plain black body with one blue band round its middle."""
    BLUE = ["#142e58", "#20497e", "#2e60a0", "#4a80c0", "#7aa8dc"]
    DARK = ["#101012", "#1c1c20", "#2e2e34", "#4c4c56", "#6e6e7a"]

    def spec(a, p):
        return ramp(BLUE, 0.55 + SHADE[p]) if a in (-1, 0, 1) else shade3(DARK, p, 0.45)
    return axial(spec, 6)


def bridge():
    """Four diodes in a square black block, a corner cut off at +, the polarities moulded in."""
    im = blank()
    x0, x1, y0, y1 = 2, 13, 1, 11
    epoxy(im, x0, x1, y0, y1, corners=((x1, y0), (x1 - 1, y0), (x1, y0 + 1)))
    for u, v in ((10, 4), (9, 4), (11, 4), (10, 3), (10, 5)):  # +
        put(im, u, v, INK)
    for u in (4, 5, 6):                                        # -
        put(im, u, 4, INK)
    for x in (4, 9):                                           # ~
        for u, v in ((x, 9), (x + 1, 8), (x + 2, 9), (x + 3, 8)):
            if u < x1:
                put(im, u, v, ramp(TIN, 0.7))
    outline(im)
    legs(im, (3, 6, 9, 12), 12)
    return im


def igbt():
    """A TO-247 power package: a big black slab with a hole through its top, three broad legs."""
    im = blank()
    epoxy(im, 2, 13, 0, 11)
    for u, v in ((7, 2), (8, 2), (7, 3), (8, 3)):
        put(im, u, v, (0, 0, 0, 0))
    for u, v in ((6, 2), (6, 3), (7, 1), (8, 1)):
        put(im, u, v, ramp(EPOXY, 0.05))
    # an insulated gate beside a bipolar's emitter arrow
    for u, v in ((4, 6), (4, 7), (4, 8), (4, 9), (6, 5), (6, 6), (6, 7), (6, 8), (6, 9), (3, 8),
                 (7, 6), (8, 5), (9, 5), (7, 8), (8, 9), (9, 9), (9, 8), (8, 10)):
        put(im, u, v, INK)
    outline(im)
    for u in (3, 4, 7, 8, 11, 12):
        legs(im, (u,), 12)
    return im


def polyfuse():
    """A resettable fuse: a flat square of polymer dipped in yellow, on two legs."""
    im = blank()
    YELLOW = ["#6a4a08", "#a0720e", "#d09a1c", "#ecc040", "#fae080"]
    x0, x1, y0, y1 = 2, 13, 1, 11
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            if (u in (x0, x1)) and (v in (y0, y1)):
                continue
            t = 0.7 - (u - x0) * 0.03 - (v - y0) * 0.03 + (0.15 if v == y0 or u == x0 else 0)
            im.putpixel((u, v), ramp(YELLOW, t))
    for u, v in ((5, 6), (6, 5), (6, 6), (7, 5), (8, 6), (8, 7), (9, 7), (10, 6), (10, 7), (4, 6), (11, 6)):
        put(im, u, v, ramp(YELLOW, 0.1))                       # a fuse's curl
    outline(im)
    legs(im, (5, 10), 12)
    return im


def optocoupler():
    """An optocoupler in a white four-lead package: a light on one side, an eye on the other."""
    im = blank()
    WHITE = ["#8c887c", "#b4b0a4", "#d2cfc4", "#e8e6dd", "#f8f7f2"]
    for u in (4, 11):
        for v, t in ((1, 0.95), (2, 0.7), (13, 0.55), (14, 0.3)):
            put(im, u, v, ramp(TIN, t))
    x0, x1, y0, y1 = 2, 13, 3, 12
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            t = 0.75 - (u - x0) * 0.025 - (v - y0) * 0.035 + (0.15 if v == y0 else 0)
            im.putpixel((u, v), ramp(WHITE, t))
    RED = ["#7a1712", "#a8231b", "#d23a2a", "#ee6a52"]
    for u, v in ((4, 6), (4, 7), (4, 8), (4, 9), (5, 7), (5, 8)):
        put(im, u, v, ramp(RED, 0.6))
    for u in (7, 8):
        put(im, u, 7, ramp(RED, 0.9))
        put(im, u + 0, 9, ramp(RED, 0.9))
    for v in range(5, 11):
        put(im, 10, v, ramp(EPOXY, 0.4))
    for u, v in ((11, 6), (12, 5), (11, 9), (12, 10)):
        put(im, u, v, ramp(EPOXY, 0.4))
    put(im, 3, 4, ramp(EPOXY, 0.6))
    outline(im)
    return im


def dome(pal, spots=(), leads=(6, 9), shorter=(9,)):
    """A 5 mm lens: domed resin, a flat rim, whatever sits inside it, its leads."""
    im = blank()
    cx = 7.5
    for v in range(2, 11):
        for u in range(4, 12):
            dx = u - cx
            if v < 5 and (dx * dx + (v - 5) ** 2 * 1.4) > 13:
                continue
            t = 0.55 - dx * 0.06 - (0.1 if v > 7 else 0)
            if u == 5 and 3 <= v <= 8:
                t = 0.95
            im.putpixel((u, v), ramp(pal, t))
    for u in range(3, 13):
        im.putpixel((u, 11), ramp(pal, 0.5 - (u - 3) * 0.04))
    im.putpixel((12, 11), (0, 0, 0, 0))
    for u, v, c in spots:
        put(im, u, v, hexc(c))
    outline(im)
    legs(im, leads, 12, 15, shorter=shorter)
    return im


def phototransistor():
    SMOKE = ["#120c1c", "#1e1630", "#2e2448", "#443662", "#6a5a8c", "#a496c4"]
    return dome(SMOKE, ((7, 7, "#c89a3c"), (8, 7, "#e8c468"), (7, 8, "#8a6420"), (8, 8, "#b08430")))


def rgb_led():
    MILK = ["#8e9298", "#b0b4ba", "#ccd0d6", "#e2e5ea", "#f2f4f8", "#ffffff"]
    return dome(MILK, ((6, 7, "#e0382c"), (6, 8, "#b02418"), (7, 6, "#40c04c"), (8, 6, "#40c04c"), (7, 5, "#7ce080"),
                       (9, 7, "#3c70e8"), (9, 8, "#2850b8"), (7, 8, "#a0a4aa"), (8, 8, "#a0a4aa")),
                leads=(4, 6, 9, 11), shorter=(4, 9, 11))


def seven_segment():
    """A one-digit display showing 8: lit red bars and the point in a black face."""
    im = blank()
    epoxy(im, 2, 13, 1, 14, pal=["#141416", "#1e1e22", "#2a2a30", "#3a3a42", "#54545e"])
    LIT = ["#a81c14", "#e03024", "#ff5a44", "#ff9a80"]
    for u in range(5, 10):
        for v, t in ((3, 0.8), (7, 0.6), (11, 0.5)):
            put(im, u, v, ramp(LIT, t))
    for v in (4, 5, 6, 8, 9, 10):
        put(im, 4, v, ramp(LIT, 0.75 if v < 7 else 0.55))
        put(im, 10, v, ramp(LIT, 0.65 if v < 7 else 0.45))
    put(im, 12, 12, ramp(LIT, 0.6))
    outline(im)
    for u in range(3, 13, 2):
        put(im, u, 0, ramp(TIN, 0.75))
        put(im, u, 15, ramp(TIN, 0.4))
    return im


def slide_switch():
    """A slide switch: a pressed steel frame, a black slider at one end of its slot."""
    im = blank()
    x0, x1, y0, y1 = 1, 14, 5, 11
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            t = 0.72 - (u - x0) * 0.025 - (v - y0) * 0.05 + (0.18 if v == y0 else 0)
            im.putpixel((u, v), ramp(SILVER, t))
    for v in (7, 8):
        for u in range(3, 13):
            put(im, u, v, ramp(EPOXY, 0.05 if v == 7 else 0.2))
    for v in range(2, 9):                                       # the knob, standing up out of the slot
        for u in range(4, 8):
            put(im, u, v, ramp(EPOXY, 0.85 if v == 2 else 0.7 if u == 4 else 0.35 if u % 2 else 0.15))
    outline(im)
    legs(im, (3, 7, 11), 12)
    return im


def wafer(face, street):
    """A processed wafer: a polished disc ruled into dies, its flat at the bottom, a sheen across it."""
    im = blank()
    for v in range(16):
        for u in range(16):
            r = ((u - 7.5) ** 2 + (v - 7.5) ** 2) ** 0.5
            if r > 7.3 or v > 13:
                continue
            t = 0.62 - (u + v - 15) / 30 * 0.5
            t += 0.2 if abs(u + v - 11) < 1.5 else 0  # the sheen
            rim = r > 6.3 or v == 13
            put(im, u, v, ramp(SILVER, 0.5 - (u + v - 15) / 30 * 0.6) if rim
                else ramp(street if u % 3 == 0 or v % 3 == 0 else face, t))
    return im


def cmos_wafer():
    return wafer(["#241c5c", "#3c3490", "#5a5cc4", "#7c9ce4", "#a8dcf4"], ["#161038", "#241c5c", "#3a3488", "#5058b0"])


def bipolar_wafer():
    return wafer(["#5c2410", "#94441c", "#c8702c", "#e8a044", "#f8d888"], ["#3a140a", "#5c2410", "#88401c", "#b06428"])


def coin_cell():
    """A lithium coin cell, + face up."""
    im = blank()
    cx, cy, r = 7.5, 7.0, 6.6
    for u, v in disc(cx, cy + 1.6, r, 0.86):                    # the can's side, showing below the face
        im.putpixel((u, v), ramp(STEEL, 0.45 - (u - cx) * 0.03))
    for u, v in disc(cx, cy, r, 0.86):
        im.putpixel((u, v), ramp(SILVER, 0.68 + lit(u, v, cx, cy, r, 0.05)))
    rim = set(disc(cx, cy, r, 0.86)) - set(disc(cx, cy, r - 1.1, 0.86))
    for u, v in rim:
        im.putpixel((u, v), ramp(SILVER, 0.5 + lit(u, v, cx, cy, r, 0.09)))
    for u, v in ((7, 4), (8, 4), (7, 5), (8, 5), (5, 6), (6, 6), (7, 6), (8, 6), (9, 6), (10, 6), (5, 7), (6, 7), (7, 7),
                 (8, 7), (9, 7), (10, 7), (7, 8), (8, 8), (7, 9), (8, 9)):
        put(im, u, v, ramp(STEEL, 0.25 if v in (5, 7, 9) else 0.35))
    outline(im)
    return im


SCR = ["..#...#.",
       "..##..#.",
       "########",
       "..##..#.",
       "..#..##.",
       ".....#.."]
TRIAC = ["#..#..#.",
         "#.##..##",
         "####.###",
         "#.##..##",
         "#..#..#.",
         ".....#.."]

COMPONENTS = {
    "electrolytic_capacitor": electrolytic,
    "resistor_network": resistor_network,
    "ferrite_bead": ferrite_bead,
    "board_transformer": transformer,
    "quartz_crystal": quartz,
    "schottky_diode": schottky,
    "bridge_rectifier": bridge,
    "jfet": lambda: small("J"),
    "darlington_transistor": lambda: power("D", "power"),
    "igbt": igbt,
    "thyristor": lambda: power(art=SCR),
    "triac": lambda: power(art=TRIAC),
    "tvs_diode": tvs,
    "resettable_fuse": polyfuse,
    "optocoupler": optocoupler,
    "phototransistor": phototransistor,
    "rgb_led": rgb_led,
    "seven_segment_display": seven_segment,
    "slide_switch": slide_switch,
    "coin_cell": coin_cell,
    "processor_chip": processor,
    "eprom_chip": eprom,
    "clock_chip": clock_can,
}

PACKAGES = {
    "temperature_sensor": lambda: small("35", "sensors"),
    "regulator_5v": lambda: power("05", "power"),
    "regulator_12v": lambda: power("12", "power"),
    "regulator_neg5v": lambda: power("-05", "power"),
    "regulator_adjustable": lambda: power("317", "power"),
    "regulator_3v3": lambda: power("3.3", "power"),
    "shunt_reference": lambda: small("431", "power"),
}

# item: digits, family, leads
CHIPS = {
    "timer_chip": ("555", "analog", 8), "dual_timer_chip": ("556", "analog", 14),
    "op_amp": ("741", "analog", 8), "dual_op_amp": ("358", "analog", 8), "quad_op_amp": ("324", "analog", 14),
    "jfet_op_amp": ("072", "analog", 8), "dual_comparator": ("393", "analog", 8),
    "quad_comparator": ("339", "analog", 14), "audio_amplifier": ("386", "analog", 8),
    "bar_driver": ("914", "analog", 18), "analog_switch": ("066", "analog", 14),
    "analog_selector": ("051", "analog", 16),
    "darlington_array": ("003", "power", 16), "motor_driver": ("293", "power", 16),
    "quad_nand_chip": ("000", "logic", 14), "quad_nor_chip": ("002", "logic", 14),
    "hex_inverter_chip": ("004", "logic", 14), "quad_and_chip": ("008", "logic", 14),
    "triple_nand3_chip": ("010", "logic", 14), "hex_schmitt_chip": ("014", "logic", 14),
    "dual_nand4_chip": ("020", "logic", 14), "quad_or_chip": ("032", "logic", 14),
    "quad_xor_chip": ("086", "logic", 14), "quad_schmitt_nand_chip": ("132", "logic", 14),
    "quad_buffer_chip": ("125", "logic", 14), "octal_buffer_chip": ("244", "logic", 20),
    "bus_transceiver_chip": ("245", "logic", 20),
    "decoder_3to8_chip": ("138", "decoders", 16), "dual_decoder_2to4_chip": ("139", "decoders", 16),
    "selector_8to1_chip": ("151", "decoders", 16), "priority_encoder_chip": ("148", "decoders", 16),
    "magnitude_comparator_chip": ("085", "decoders", 16), "segment_driver_chip": ("511", "decoders", 16),
    "adder_chip": ("283", "decoders", 16), "mux_chip": ("157", "decoders", 16), "prom_chip": ("416", "decoders", 16),
    "shift_register_8_chip": ("595", "registers", 16), "parallel_load_register_chip": ("165", "registers", 16),
    "serial_in_register_chip": ("164", "registers", 14), "octal_latch_chip": ("373", "registers", 20),
    "octal_flip_flop_chip": ("374", "registers", 20), "dual_jk_chip": ("027", "registers", 16),
    "shift_register_chip": ("194", "registers", 14), "flip_flop_chip": ("074", "registers", 14),
    "register_chip": ("173", "registers", 14),
    "counter_4bit_chip": ("161", "counters", 16), "decade_counter_chip": ("090", "counters", 14),
    "johnson_counter_chip": ("017", "counters", 16), "ripple_counter_chip": ("040", "counters", 16),
    "oscillator_counter_chip": ("060", "counters", 16),
    "ram_chip": ("256", "computer", 28), "serial_chip": ("850", "computer", 18),
    "microcontroller_chip": ("430", "computer", 14),
}

WAFERS = {"cmos_wafer": cmos_wafer, "bipolar_wafer": bipolar_wafer}

TEXTURES = {name: draw() for name, draw in {**COMPONENTS, **PACKAGES, **WAFERS}.items()}
TEXTURES.update({name: chip(*spec) for name, spec in CHIPS.items()})


def check():
    bad = 0
    for name, im in TEXTURES.items():
        alpha = {im.getpixel((u, v))[3] for u in range(16) for v in range(16)}
        if im.size != (16, 16) or not alpha <= {0, 255} or 255 not in alpha:
            print("bad texture", name, im.size, alpha)
            bad += 1
    if len({im.tobytes() for im in TEXTURES.values()}) != len(TEXTURES):
        print("two textures are the same")
        bad += 1
    return bad


def main():
    for name, im in TEXTURES.items():
        create_outline(im).save(os.path.join(ASSETS, "textures", "item", name + ".png"))
        with open(os.path.join(ASSETS, "models", "item", name + ".json"), "w") as fh:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"voltaic:item/{name}"}}, fh, indent=2)
            fh.write("\n")
    size, cols = 64, 11
    rows = (len(TEXTURES) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * (size + 8) + 8, rows * (size + 8) + 8), (139, 139, 139, 255))
    for k, im in enumerate(TEXTURES.values()):
        sheet.alpha_composite(im.resize((size, size), Image.NEAREST), (8 + k % cols * (size + 8), 8 + k // cols * (size + 8)))
    sheet.save(os.path.join(ART, "renders", "common_parts-sheet.png"))
    print("wrote", len(TEXTURES), "item textures and models")
    return 1 if check() else 0


if __name__ == "__main__":
    sys.exit(main())
