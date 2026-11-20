#!/usr/bin/env python3
"""Flat item textures and item models for the radio board parts.

Variable capacitor, tuning coil, RF coupler (variometer), crystal detector, headphones,
board loudspeaker, RF ammeter, telegraph key, spark gap and coherer. Same palettes,
outline and lighting as gen_pcb_parts2.py (light from the top left, dark outline,
opaque texels only, legs below the body).

Run from the repo root:  python3 art/tools/pcb/gen_radio_parts.py
It also writes art/renders/radio_parts-sheet.png and art/renders/radio_parts-gui3x.png.
"""
import json, math, os, sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, ".."))
from gen_instruments import hexc, ramp, BRASS, CREAM, OAK, ASSETS, ART  # noqa: E402
from gen_pcb_items import create_outline, blank, outline, WIRE, TIN, COPPER  # noqa: E402
from gen_pcb_parts2 import put, legs, GLASS, EPOXY, BAKELITE  # noqa: E402

STEEL = ["#2a2e33", "#3d434a", "#545b63", "#6e767e", "#8b939a", "#aab1b7", "#cdd3d8", "#eef2f5"]
PORCELAIN = ["#8a8576", "#b4ae9c", "#d4cfbe", "#ebe7da", "#f8f6ef"]
PAPER = ["#4a3a26", "#6a5436", "#8a704a", "#a88c60", "#c4a87a", "#dcc69a"]
GALENA = ["#26282c", "#3a3e44", "#585e66", "#8a929c", "#c6ccd4"]
CLOTH = ["#3a1a12", "#5a2a1a", "#7a3c24", "#9a5232"]
SILVER = ["#6a6e74", "#9aa0a6", "#c8ccd2", "#eef0f2"]
SPARK = ["#4a5cc8", "#8aa0ff", "#d0dcff", "#ffffff"]


def disc(cx, cy, r, sq=1.0):
    """Texels whose centres lie inside an ellipse of radius r (vertical radius r * sq)."""
    out = []
    for v in range(16):
        for u in range(16):
            if ((u - cx) / r) ** 2 + ((v - cy) / (r * sq)) ** 2 <= 1.0:
                out.append((u, v))
    return out


def lit(u, v, cx, cy, r, k=0.08):
    """A brightness offset for a round body lit from the top left."""
    return -((u - cx) + (v - cy)) * k / max(1.0, r / 4)


def plinth(im, x0, x1, y0, y1, pal=BAKELITE):
    """A small base block: the top row catches the light, left edge lit, right edge shaded."""
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            if v == y1 and u in (x0, x1):
                continue
            t = 0.55 - (u - x0) / max(1, x1 - x0) * 0.3
            if v == y0:
                t += 0.25
            elif u == x0 + 1:
                t += 0.2
            if v == y1:
                t -= 0.15
            im.putpixel((u, v), ramp(pal, t))


# ----------------------------------------------------------------- tuning parts
def variable_capacitor():
    """An air-spaced variable capacitor from the side: the half-moon rotor vanes hang from the
    spindle and mesh between the fixed stator vanes, in a brass frame; a bakelite knob on the spindle."""
    im = blank()
    for v in range(3, 13):                       # end plate
        im.putpixel((1, v), ramp(BRASS, 0.8))
        im.putpixel((2, v), ramp(BRASS, 0.5))
    for u in range(1, 12):                       # bottom bar and the stator tie rod
        im.putpixel((u, 12), ramp(BRASS, 0.55 - (u - 1) * 0.02))
    for v in range(5, 12):                       # the shadowed space behind the vanes
        for u in range(3, 11):
            im.putpixel((u, v), ramp(BRASS, 0.12))
    for u in range(3, 11):                       # vanes: rotor (bright) and stator (dark) alternate
        rotor = u % 2 == 0
        top, bot = (5, 9) if rotor else (7, 11)
        if not rotor and u in (3, 10):
            top = 8
        for v in range(top, bot + 1):
            t = (0.85 if v < 7 else 0.7) if rotor else 0.42 - (v - top) * 0.02
            im.putpixel((u, v), ramp(BRASS, t))
    for u in range(1, 12):                       # spindle
        im.putpixel((u, 4), ramp(TIN, 0.85 - (u - 1) * 0.03))
    for v in range(1, 8):                        # knob: a round bakelite knob on the end
        for u in range(11, 16):
            if (u - 13) ** 2 / 6.0 + (v - 4) ** 2 / 9.5 > 1:
                continue
            t = 0.5 - (u - 11) * 0.06 - (v - 1) * 0.03
            if u == 12 and v in (2, 3):
                t = 0.95
            im.putpixel((u, v), ramp(BAKELITE, t))
    for v in (3, 4, 5):                          # its knurled grip lines
        put(im, 14, v, ramp(BAKELITE, 0.15)) if v != 4 else None
    put(im, 13, 1, INK)                          # pointer
    outline(im)
    legs(im, (3, 10), 13)
    return im


INK = hexc("#e8e4d8")


def tuning_coil():
    """A single-layer coil of enamelled copper on a bakelite former, the brass slider bar across
    the top with its contact block and knob."""
    im = blank()
    for v in range(4, 12):                       # end cheeks
        for u in (1, 2, 13, 14):
            t = 0.6 - (0.25 if u in (2, 14) else 0) - (v - 4) * 0.02
            im.putpixel((u, v), ramp(BAKELITE, t))
    for v in range(5, 11):                       # the winding, a cylinder lit from above
        for u in range(3, 13):
            t = {5: 0.75, 6: 0.65, 7: 0.55, 8: 0.45, 9: 0.35, 10: 0.25}[v]
            if u % 2:
                t -= 0.15                        # turn boundaries
            if v == 6 and u % 2 == 0:
                t = 0.9                          # bright track the slider has scraped
            im.putpixel((u, v), ramp(COPPER, t))
    for u in range(1, 15):                       # slider bar
        im.putpixel((u, 3), ramp(BRASS, 0.85 - (u - 1) * 0.03))
    for v in (2, 3):                             # the bar's end posts poke up
        for u in (1, 14):
            im.putpixel((u, v), ramp(BRASS, 0.6 if u == 1 else 0.35))
    for v in range(2, 6):                        # the slider block riding the bar
        for u in (8, 9):
            im.putpixel((u, v), ramp(BRASS, 0.95 if u == 8 else 0.55))
    for u, v in ((8, 1), (9, 1), (8, 0), (9, 0)):   # its knob
        im.putpixel((u, v), ramp(BAKELITE, 0.8 if u == 8 else 0.4))
    outline(im)
    legs(im, (2, 13), 12)
    return im


def rf_coupler():
    """A variometer: a fixed outer coil ring with a smaller coil inside, turned on its spindle,
    a pointer knob on top."""
    im = blank()
    cx, cy = 7.5, 8.5
    for u, v in disc(cx, cy, 5.8):
        d = math.hypot(u - cx, v - cy)
        if d < 3.8:
            im.putpixel((u, v), ramp(BAKELITE, 0.2))     # the dark inside of the former
            continue
        ang = math.atan2(v - cy, u - cx)
        t = 0.6 + lit(u, v, cx, cy, 6, 0.06)
        if int((ang + math.pi) / (2 * math.pi) * 20) % 2:
            t -= 0.15                            # turns
        if d > 5.0:
            t -= 0.1
        im.putpixel((u, v), ramp(COPPER, t))
    for u, v in disc(cx, cy, 3.0, 1.0):          # inner coil seen turned: an ellipse rim, narrow
        x, y = (u - cx), (v - cy)
        e = (x / 1.9) ** 2 + (y / 3.0) ** 2
        if 0.35 < e <= 1.0:
            im.putpixel((u, v), ramp(COPPER, 0.85 if x < 0 else 0.5))
    for v in range(0, 3):                        # spindle and knob
        put(im, 7, v + 2, ramp(TIN, 0.8)) if v == 0 else None
    for u, v in ((6, 0), (7, 0), (8, 0), (6, 1), (7, 1), (8, 1), (9, 1), (9, 0)):
        im.putpixel((u, v), ramp(BAKELITE, 0.8 if u <= 7 and v == 0 else 0.45))
    im.putpixel((7, 2), ramp(TIN, 0.8))
    im.putpixel((8, 2), ramp(TIN, 0.45))
    put(im, 10, 1, ramp(BAKELITE, 0.4))          # pointer
    put(im, 11, 1, INK)
    outline(im)
    legs(im, (5, 10), 15)
    return im


# ----------------------------------------------------------------- detection and listening
def crystal_detector():
    """A cat's-whisker detector: galena in a brass cup, a fine spring whisker on an arm that
    swings from a brass pillar, a bakelite handle, on a small base."""
    im = blank()
    plinth(im, 1, 14, 11, 12)
    for v in range(8, 11):                       # the cup
        for u in range(2, 8):
            if v == 10 and u in (2, 7):
                continue
            t = 0.75 - (u - 2) * 0.07 - (v - 8) * 0.05
            im.putpixel((u, v), ramp(BRASS, t))
    for u, v in ((3, 7), (4, 7), (5, 7), (6, 7), (4, 6), (5, 6)):   # the crystal, glinting
        t = 0.45 + (0.45 if (u, v) in ((4, 6), (3, 7)) else 0) - (0.2 if u == 6 else 0)
        im.putpixel((u, v), ramp(GALENA, t))
    for v in range(4, 11):                       # pillar
        im.putpixel((11, v), ramp(BRASS, 0.8))
        im.putpixel((12, v), ramp(BRASS, 0.45))
    for u, v in ((10, 3), (11, 3), (12, 3), (11, 2), (10, 2), (12, 2)):   # ball joint
        im.putpixel((u, v), ramp(BRASS, 0.9 if (u, v) in ((10, 2), (11, 2)) else 0.55))
    for u in range(5, 10):                       # the arm reaching over the cup
        im.putpixel((u, 3), ramp(BRASS, 0.85 - (u - 5) * 0.04))
    for u, v in ((13, 2), (14, 1), (13, 1), (14, 2)):   # handle behind the joint
        im.putpixel((u, v), ramp(BAKELITE, 0.75 if v == 1 else 0.4))
    for u, v in ((5, 4), (4, 5), (5, 5)):        # the whisker, a little spring
        im.putpixel((u, v), ramp(WIRE, 0.95 if v == 4 else 0.7))
    outline(im)
    legs(im, (3, 12), 13)
    return im


def headphones():
    """A pair of black telephone receivers on a steel headband, a cloth-covered cord."""
    im = blank()
    for u in range(3, 13):                       # headband arc
        a = (u - 7.5) / 5.0
        v = round(1 + 2.6 * a * a)
        im.putpixel((u, v), ramp(STEEL, 0.85 - (u - 3) * 0.04))
        put(im, u, v + 1, ramp(STEEL, 0.4))
    for u in (2, 13):                            # the sliders down to the receivers
        for v in range(4, 7):
            im.putpixel((u, v), ramp(STEEL, 0.75 if u == 2 else 0.35))
    for cx in (3.0, 12.0):                       # receivers, seen a little from the front
        for u, v in disc(cx, 8.5, 2.6, 1.15):
            t = 0.45 + lit(u, v, cx, 8.5, 2.6, 0.12)
            if math.hypot(u - cx, (v - 8.5) / 1.15) < 1.2:
                t = 0.25                         # the earpiece hole
            if (u, v) == (round(cx) - 1, 7):
                t = 0.95
            im.putpixel((u, v), ramp(EPOXY, t))
    cord = [(4, 11), (5, 12), (6, 12), (7, 13), (11, 11), (10, 12), (9, 12), (8, 13)]
    for k, (u, v) in enumerate(cord):
        im.putpixel((u, v), ramp(CLOTH, 0.75 if k % 2 else 0.4))
    outline(im)
    put(im, 7, 14, ramp(CLOTH, 0.55))            # cord ends in two tags
    put(im, 8, 14, ramp(CLOTH, 0.35))
    legs(im, (7, 8), 15)
    return im


def board_speaker():
    """A small paper-cone loudspeaker in a pressed steel frame with corner holes."""
    im = blank()
    x0, x1, y0, y1 = 1, 14, 1, 13
    for v in range(y0, y1 + 1):                  # the frame
        for u in range(x0, x1 + 1):
            if (u in (x0, x1)) and (v in (y0, y1)):
                continue
            t = 0.55 - (u - x0) * 0.02 - (v - y0) * 0.02
            if u == x0 + 1 or v == y0 + 1:
                t += 0.2
            if u == x1 or v == y1:
                t -= 0.2
            im.putpixel((u, v), ramp(STEEL, t))
    for u, v in ((2, 2), (13, 2), (2, 12), (13, 12)):
        im.putpixel((u, v), ramp(STEEL, 0.05))   # mounting holes
    cx, cy = 7.5, 7.0
    for u, v in disc(cx, cy, 5.4):              # the cone: rings darkening to the centre
        d = math.hypot(u - cx, v - cy)
        if d > 4.6:
            t = 0.35                             # surround
        else:
            t = 0.45 + d * 0.08 + lit(u, v, cx, cy, 5, 0.03)
            if 2.5 < d < 3.3:
                t -= 0.15                        # moulded ring
        if d < 1.6:
            t = 0.25                             # dust cap
            if (u, v) == (7, 6):
                t = 0.5
        im.putpixel((u, v), ramp(PAPER, t))
    outline(im)
    legs(im, (5, 10), 14)
    return im


def rf_ammeter():
    """A round thermocouple ammeter: black bezel, cream dial with a crowded square-law scale,
    the needle and a red RF legend."""
    im = blank()
    cx, cy = 7.5, 7.5
    for u, v in disc(cx, cy, 6.6):
        d = math.hypot(u - cx, v - cy)
        if d > 5.6:
            t = 0.45 + lit(u, v, cx, cy, 6, 0.06)
            if (u - cx) + (v - cy) < -5.5:
                t = 0.95                         # bezel highlight
            im.putpixel((u, v), ramp(EPOXY, t))
        else:
            im.putpixel((u, v), hexc(CREAM["base"] if v < 10 else CREAM["shade"]))
    red = hexc(CREAM["red"])                     # the RF legend across the top of the dial
    R = ["##.", "#.#", "##.", "#.#"]
    F = ["###", "#..", "##.", "#.."]
    for rows, u0 in ((R, 4), (F, 8)):
        for j, row in enumerate(rows):
            for i, c in enumerate(row):
                if c == "#":
                    put(im, u0 + i, 3 + j, red)
    px, py = 7.5, 12.0                           # needle pivot, low on the dial
    for k in range(13):                          # the scale arc
        a = math.radians(152 - k * 10)
        put(im, round(px + 3.8 * math.cos(a)), round(py - 3.8 * math.sin(a)), hexc(CREAM["arc"]))
    for k in (3, 4):                             # its top end in red
        a = math.radians(30 + k * 2)
        put(im, round(px + 3.8 * math.cos(a)), round(py - 3.8 * math.sin(a)), red)
    for u, v in ((8, 11), (8, 10), (9, 9), (9, 8)):   # needle, past half scale
        put(im, u, v, hexc("#111111"))
    put(im, 7, 12, ramp(EPOXY, 0.6))             # pivot boss
    put(im, 8, 12, ramp(EPOXY, 0.3))
    outline(im)
    legs(im, (5, 10), 15)
    return im


# ----------------------------------------------------------------- keying and spark
def telegraph_key():
    """A brass Morse key from the side: the lever on its trunnion, a black knob with a skirt,
    the contact and spring screws, on an oak base."""
    im = blank()
    plinth(im, 1, 14, 11, 13, OAK)
    for v in range(8, 11):                       # trunnion pillars
        for u in (6, 7, 8):
            im.putpixel((u, v), ramp(BRASS, {6: 0.8, 7: 0.6, 8: 0.35}[u]))
    for u in range(1, 13):                       # lever
        im.putpixel((u, 6), ramp(BRASS, 0.92 - (u - 1) * 0.03))
        im.putpixel((u, 7), ramp(BRASS, 0.45))
    im.putpixel((7, 7), ramp(TIN, 0.85))         # pivot screw
    for v in (4, 5):                             # adjusting screw at the back
        im.putpixel((2, v), ramp(TIN, 0.8 if v == 4 else 0.5))
    for v in range(8, 11):                       # contact under the back of the lever
        im.putpixel((3, v), ramp(TIN, 0.75 if v % 2 else 0.45))
    for v in range(8, 11):                       # spring under the front
        im.putpixel((10, v), ramp(WIRE, 0.85 if v % 2 else 0.45))
    for u in range(8, 16):                       # the skirt, a thin black disc
        put(im, u, 5, ramp(EPOXY, 0.65 - (u - 8) * 0.05))
    for v in range(1, 5):                        # the knob, domed
        for u in range(9, 15):
            if v == 1 and u in (9, 14):
                continue
            t = 0.5 - (u - 9) * 0.05 + (0.25 if v == 1 else 0)
            if u == 10 and v in (2, 3):
                t = 0.95
            im.putpixel((u, v), ramp(EPOXY, t))
    outline(im)
    legs(im, (3, 12), 14)
    return im


def spark_gap():
    """Two polished brass balls facing across a short gap on brass rods, each on a porcelain
    pillar, on a bakelite base; a small blue spark between them."""
    im = blank()
    plinth(im, 1, 14, 11, 12)
    for v in range(5, 11):                       # porcelain pillars with skirts
        for u in (2, 3, 12, 13):
            t = 0.75 if u in (2, 12) else 0.4
            if v in (6, 8):
                t += 0.15
            im.putpixel((u, v), ramp(PORCELAIN, t))
    for u in (1, 4, 11, 14):
        im.putpixel((u, 7), ramp(PORCELAIN, 0.5))
    for u in range(2, 14):                       # rods
        if 5 <= u <= 10:
            continue
        im.putpixel((u, 4), ramp(BRASS, 0.85 - (u - 2) * 0.03))
    for cx in (5.5, 10.0):                       # balls
        for u, v in disc(cx, 4.0, 1.9):
            t = 0.6 + lit(u, v, cx, 4.0, 1.9, 0.18)
            im.putpixel((u, v), ramp(BRASS, t))
        put(im, round(cx - 0.6), 3, ramp(BRASS, 0.98))
    for u, v in ((7, 4), (8, 3), (8, 5)):        # spark
        if im.getpixel((u, v))[3] == 0:
            im.putpixel((u, v), ramp(SPARK, 0.9 if v == 4 else 0.5))
    outline(im)
    legs(im, (3, 12), 13)
    return im


def coherer():
    """A Branly coherer: a glass tube with nickel filings between two silver plugs, held in
    brass clips, and the electric tapper's coil and hammer beside it."""
    im = blank()
    plinth(im, 1, 14, 12, 13)
    for v in range(7, 10):                       # glass tube, three texels thick
        for u in range(1, 15):
            t = {7: 0.9, 8: 0.55, 9: 0.25}[v]
            im.putpixel((u, v), ramp(GLASS, t))
    for u in list(range(2, 6)) + list(range(10, 14)):   # silver plugs filling the bore
        im.putpixel((u, 8), ramp(SILVER, 0.9 if u in (2, 10) else 0.55))
    im.putpixel((5, 8), ramp(SILVER, 0.3))
    im.putpixel((13, 8), ramp(SILVER, 0.3))
    for u, v in ((6, 8), (7, 8), (8, 8), (9, 8)):        # filings in the gap
        im.putpixel((u, v), ramp(TIN, 0.2 if u % 2 else 0.6))
    for u in (3, 11):                            # clips down to the base
        for v in (10, 11):
            im.putpixel((u, v), ramp(BRASS, 0.8))
            im.putpixel((u + 1, v), ramp(BRASS, 0.4))
    for v in range(1, 6):                        # tapper: coil on a post
        for u in range(10, 14):
            t = (0.65 if v % 2 else 0.4) - (0.2 if u == 13 else 0) + (0.15 if u == 10 else 0)
            im.putpixel((u, v), ramp(COPPER, t))
    for u in range(5, 10):                       # armature arm
        im.putpixel((u, 3), ramp(TIN, 0.85 - (u - 5) * 0.06))
    for u, v in ((6, 4), (7, 4), (6, 5), (7, 5)):        # hammer head resting just over the tube
        im.putpixel((u, v), ramp(BRASS, 0.9 if (u, v) == (6, 4) else 0.5))
    outline(im)
    legs(im, (3, 12), 14)
    return im


TEXTURES = {
    "variable_capacitor": variable_capacitor(),
    "tuning_coil": tuning_coil(),
    "rf_coupler": rf_coupler(),
    "crystal_detector": crystal_detector(),
    "headphones": headphones(),
    "board_speaker": board_speaker(),
    "rf_ammeter": rf_ammeter(),
    "telegraph_key": telegraph_key(),
    "spark_gap": spark_gap(),
    "coherer": coherer(),
}


def check():
    bad = 0
    for name, im in TEXTURES.items():
        alpha = {im.getpixel((u, v))[3] for u in range(16) for v in range(16)}
        if im.size != (16, 16) or not alpha <= {0, 255} or 255 not in alpha:
            print("bad texture", name, im.size, alpha)
            bad += 1
    return bad


def renders(out=None):
    out = out or os.path.join(ART, "renders")
    names = list(TEXTURES)
    S, PAD, LAB = 128, 16, 18
    cols = 5
    rows = (len(names) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * (S + PAD) + PAD, rows * (S + PAD + LAB) + PAD), (139, 139, 139, 255))
    d = ImageDraw.Draw(sheet)
    for k, name in enumerate(names):
        x, y = PAD + (k % cols) * (S + PAD), PAD + (k // cols) * (S + PAD + LAB)
        sheet.alpha_composite(TEXTURES[name].resize((S, S), Image.NEAREST), (x, y))
        d.text((x, y + S + 3), name, fill=(40, 40, 40, 255))
    sheet.save(os.path.join(out, "radio_parts-sheet.png"))
    scale, slot = 3, 54
    strip = Image.new("RGBA", (len(names) * slot + 6, slot + 6), (198, 198, 198, 255))
    for k, name in enumerate(names):
        x, y = scale + k * slot, scale
        ImageDraw.Draw(strip).rectangle([x, y, x + slot - 1, y + slot - 1], fill=(139, 139, 139, 255))
        strip.alpha_composite(TEXTURES[name].resize((48, 48), Image.NEAREST), (x + scale, y + scale))
    strip.save(os.path.join(out, "radio_parts-gui3x.png"))


def main():
    for name, im in TEXTURES.items():
        create_outline(im).save(os.path.join(ASSETS, "textures", "item", name + ".png"))
        m = {"parent": "minecraft:item/generated", "textures": {"layer0": f"voltaic:item/{name}"}}
        with open(os.path.join(ASSETS, "models", "item", name + ".json"), "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
    renders()
    print("wrote", len(TEXTURES), "item textures and models")
    return 1 if check() else 0


if __name__ == "__main__":
    sys.exit(main())
