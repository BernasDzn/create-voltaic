#!/usr/bin/env python3
"""Flat item textures and item models for the second wave of circuit-board parts.

LED, NPN / PNP transistors, VFET, triode, pentode, thyratron, neon bulb, regulator tube,
barretter, miniature bulb, varistor, glass fuse, signal relay, DPDT relay, reed relay,
panel voltmeter, panel ammeter, digit stepper and buzzer; and the toggle switch, push
button and potentiometer, redrawn here so every board part shares one style. Same palettes, outline and lighting as
gen_pcb_items.py (light from the top left, dark outline, opaque texels only).

Run from the repo root:  python3 art/tools/pcb/gen_pcb_parts2.py
It also writes art/renders/pcb_parts2-sheet.png and art/renders/pcb_parts2-gui3x.png.
"""
import json, math, os, sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, ".."))
from gen_instruments import hexc, ramp, BRASS, CREAM, ASSETS, ART  # noqa: E402
from gen_pcb_items import create_outline, blank, outline, axial, shade3, SHADE, WIRE, TIN, COPPER, LETTERS  # noqa: E402

GLASS = ["#4d6466", "#6f8d8f", "#93b1b2", "#b9d2d2", "#dcecec", "#f4fbfb"]
EPOXY = ["#0e0e10", "#18181b", "#222226", "#303036", "#46464e"]
BAKELITE = ["#1c120b", "#2b1c11", "#3d2918", "#523822", "#6a4a2e"]
MICA = ["#3a3a3c", "#555558", "#77777b", "#9a9a9f"]
INK = hexc("#e8e4d8")
GLYPHS = dict(LETTERS)
GLYPHS.update({"V": ["#..#", "#..#", "#..#", ".##.", ".##."],
               "A": [".##.", "#..#", "####", "#..#", "#..#"],
               "3": ["###", "..#", ".##", "..#", "###"],
               "v": ["#.#", "#.#", ".#."],
               "a": [".#.", "###", "#.#"]})


def put(im, u, v, c):
    if 0 <= u < 16 and 0 <= v < 16:
        im.putpixel((u, v), c)


def legs(im, us, top, bottom=15, shorter=()):
    for u in us:
        for v in range(top, bottom + 1 - (1 if u in shorter else 0)):
            put(im, u, v, hexc(WIRE[2] if v == top else WIRE[1]))


def glyph(im, ch, u0, v0, color=INK):
    for j, row in enumerate(GLYPHS[ch]):
        for i, c in enumerate(row):
            if c == "#":
                put(im, u0 + i, v0 + j, color)


def envelope(im, x0, x1, y0, y1, inside=None):
    """A glass bulb, dome-topped: texels inside are glass unless inside(u, v) gives a colour.
    Lit from the top left: a bright streak one texel in from the left edge."""
    w = x1 - x0
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            if v == y0 and u in (x0, x0 + 1, x1 - 1, x1) and w >= 4:
                continue
            if v == y0 + 1 and u in (x0, x1) and w >= 4:
                continue
            c = inside(u, v) if inside else None
            if c is None:
                edge = u in (x0, x1)
                t = 0.45 if edge else 0.6
                if u == x0 + 1 and y0 + 1 < v < y1 - 1:
                    t = 0.95                      # highlight streak
                elif u == x1 - 1:
                    t = 0.3
                c = ramp(GLASS, t)
            im.putpixel((u, v), c)


def base(im, x0, x1, y0, y1, pal=BAKELITE):
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            t = 0.55 - (u - x0) / max(1, x1 - x0) * 0.35 + (0.15 if v == y0 else 0)
            im.putpixel((u, v), ramp(pal, t))


# ----------------------------------------------------------------- semiconductors
def led():
    """A 5 mm red LED: domed epoxy, flat rim, the die and its cup visible inside, one long leg."""
    im = blank()
    RED = ["#4a0d0b", "#7a1712", "#a8231b", "#d23a2a", "#ee6a52", "#ffb3a0"]
    cx = 7.5
    for v in range(2, 11):
        for u in range(4, 12):
            dx = u - cx
            if v < 5 and (dx * dx + (v - 5) ** 2 * 1.4) > 13:
                continue
            t = 0.55 - dx * 0.06 - (0.1 if v > 7 else 0)
            if u == 5 and 3 <= v <= 8:
                t = 0.95
            if v == 7 and u in (7, 8):
                t = 0.2                            # the die in its reflector cup
            if v == 8 and u in (7, 8, 9):
                t = 0.35
            im.putpixel((u, v), ramp(RED, t))
    for u in range(3, 13):                         # rim
        im.putpixel((u, 11), ramp(RED, 0.5 - (u - 3) * 0.04))
    im.putpixel((12, 11), (0, 0, 0, 0))            # flat on the cathode side
    outline(im)
    legs(im, (6, 9), 12, 15, shorter=(9,))
    return im


def to92(letter):
    """A TO-92 small-signal transistor: black half-round epoxy with the flat face front, three legs."""
    im = blank()
    for v in range(2, 11):
        for u in range(4, 12):
            if v == 2 and u in (4, 11):
                continue
            t = 0.4 + (0.3 if u == 5 else 0) + (0.15 if v == 2 else 0) - (0.2 if u == 11 or v == 10 else 0)
            im.putpixel((u, v), ramp(EPOXY, t))
    glyph(im, letter, 6, 4)
    outline(im)
    for i, u in enumerate((5, 8, 10)):
        legs(im, (u,), 11)
    return im


def vfet():
    """A power VFET in a TO-39 metal can, as the placed board draws it: a tinned cylinder
    with a flat top, the orientation tab at the lower left, three legs."""
    im = blank()
    x0, x1, top, bottom = 4, 11, 2, 11
    for v in range(top, bottom + 1):
        for u in range(x0, x1 + 1):
            if v in (top, bottom) and u in (x0, x1):
                continue                           # rounded corners
            if v <= top + 2:                       # the top face, seen from above
                t = 0.85 - (u - x0) * 0.04 - (v - top) * 0.06
            else:                                  # the side: lit down the left, shadowed right
                t = {x0: 0.35, x0 + 1: 0.8, x0 + 2: 0.65}.get(u, 0.5 - (u - x0 - 3) * 0.05)
                if v == top + 3:
                    t -= 0.25                      # the lip under the top
            im.putpixel((u, v), ramp(TIN, t))
    for u in range(x0 - 1, x1 + 2):                # the flange at the foot
        im.putpixel((u, bottom + 1), ramp(TIN, 0.55 - (u - x0) * 0.04))
    for u, v in ((x0 - 2, bottom + 1), (x0 - 2, bottom), (x0 - 1, bottom)):
        im.putpixel((u, v), ramp(TIN, 0.75))       # the tab
    outline(im)
    legs(im, (5, 8, 10), bottom + 2)
    return im


# ----------------------------------------------------------------- controls
def toggle_switch():
    """A bat-lever toggle switch: brown bakelite body, a tinned bushing and nut, the steel bat tipped over."""
    im = blank()
    for v in range(8, 13):                         # body, top face lighter
        for u in range(3, 13):
            if v == 12 and u in (3, 12):
                continue
            t = 0.75 if v == 8 else 0.55 - (u - 3) * 0.035 - (0.15 if v == 12 else 0)
            if u == 4 and v > 8:
                t = 0.8
            im.putpixel((u, v), ramp(BAKELITE, t))
    for v in range(6, 8):                          # nut and bushing
        for u in range(5, 11):
            if v == 6 and u in (5, 10):
                continue
            im.putpixel((u, v), ramp(TIN, (0.8 if v == 6 else 0.5) - (u - 5) * 0.05))
    bat = [(7, 5), (8, 5), (8, 4), (9, 4), (9, 3), (10, 3), (10, 2), (11, 2), (11, 1), (12, 1)]
    for k, (u, v) in enumerate(bat):               # the bat, lit along its upper edge
        im.putpixel((u, v), ramp(TIN, 0.9 if k % 2 else 0.6))
        if im.getpixel((u, v + 1))[3] == 0:
            put(im, u, v + 1, ramp(TIN, 0.35))
    outline(im)
    legs(im, (5, 10), 13)
    return im


def push_button():
    """A push button: a red cap on a tinned collar, over a square bakelite body."""
    im = blank()
    RED = ["#4a0d0b", "#7a1712", "#a8231b", "#c8352a", "#e05a48", "#f28c78"]
    for v in range(8, 13):
        for u in range(3, 13):
            if v == 12 and u in (3, 12):
                continue
            t = 0.75 if v == 8 else 0.55 - (u - 3) * 0.035 - (0.15 if v == 12 else 0)
            if u == 4 and v > 8:
                t = 0.8
            im.putpixel((u, v), ramp(BAKELITE, t))
    for u in range(4, 12):                         # the collar
        im.putpixel((u, 7), ramp(TIN, 0.75 - (u - 4) * 0.06))
    for v in range(2, 7):                          # the cap, domed
        for u in range(5, 11):
            if v == 2 and u in (5, 10):
                continue
            t = 0.5 - (u - 5) * 0.06 + (0.25 if v == 2 else 0) - (0.15 if v == 6 else 0)
            if u == 6 and 3 <= v <= 5:
                t = 0.9
            im.putpixel((u, v), ramp(RED, t))
    outline(im)
    legs(im, (5, 10), 13)
    return im


def potentiometer():
    """A trimmer potentiometer: blue body, a cream knob with its pointer slot, three legs."""
    im = blank()
    BLUE = ["#0e2240", "#16345e", "#20497e", "#2e60a0", "#4a80c0", "#7aa8dc"]
    for v in range(8, 13):
        for u in range(2, 14):
            if v == 12 and u in (2, 13):
                continue
            t = 0.8 if v == 8 else 0.55 - (u - 2) * 0.03 - (0.15 if v == 12 else 0)
            if u == 3 and v > 8:
                t = 0.85
            im.putpixel((u, v), ramp(BLUE, t))
    KNOB = [hexc(CREAM["deep"]), hexc(CREAM["shade"]), hexc(CREAM["base"]), hexc("#fbf5e2")]
    for v in range(2, 9):                          # the knob, round, lit from the top left
        for u in range(4, 12):
            d = (u - 7.5) ** 2 + (v - 5.0) ** 2 * 1.2
            if d > 13:
                continue
            t = 0.6 - (u - 7.5) * 0.07 - (v - 5) * 0.07
            im.putpixel((u, v), KNOB[int(max(0, min(0.999, t)) * len(KNOB))])
    for v in range(3, 7):                          # the pointer slot
        im.putpixel((8, v), hexc(CREAM["arc"]))
    outline(im)
    legs(im, (4, 8, 11), 13)
    return im


# ----------------------------------------------------------------- valves
def tube(kind):
    """A miniature valve: glass envelope over its electrodes on a Bakelite base with pins."""
    im = blank()
    x0, x1, y0, y1 = 4, 11, 0, 11
    if kind == "pentode":
        x0, x1 = 3, 12

    def inside(u, v):
        if v <= 2 and x0 + 2 <= u <= x1 - 2:
            return ramp(TIN, 0.75 - (u - x0) * 0.04)    # silver getter flash
        if kind == "triode" and 4 <= v <= 9 and u in (6, 9):
            return ramp(MICA, 0.55 if u == 6 else 0.3)  # two grey anode plates
        if kind == "triode" and 4 <= v <= 9 and u in (7, 8):
            return hexc("#d9732e") if v in (6, 7) else ramp(MICA, 0.15)   # cathode, warm
        if kind == "pentode" and 3 <= v <= 9 and x0 + 2 <= u <= x1 - 2:
            if u in (x0 + 2, x1 - 2):
                return ramp(EPOXY, 0.6)                    # blackened anode
            if u in (7, 8) and v in (5, 6, 7):
                return hexc("#e0823a")
            return ramp(MICA, 0.2 + (0.25 if (u + v) % 2 else 0))   # grid wires
        if kind == "thyratron" and 4 <= v <= 9 and x0 + 2 <= u <= x1 - 2:
            if u in (x0 + 2, x1 - 2):
                return ramp(MICA, 0.4)
            return ramp(["#3a2a8a", "#5a48c4", "#8c7cf0", "#c4bbff"], 0.35 + (0.4 if u in (7, 8) else 0))
        return None
    envelope(im, x0, x1, y0, y1, inside)
    base(im, x0, x1, 12, 13)
    outline(im)
    legs(im, range(x0 + 1, x1, 2), 14)
    return im


def neon_bulb():
    """An NE-2 neon lamp: a small glass capsule, two parallel electrodes, a faint orange glow."""
    im = blank()
    GLOW = ["#7a2a08", "#c4480e", "#f07a2a", "#ffb070"]

    def inside(u, v):
        if u in (6, 9) and 4 <= v <= 9:
            return ramp(GLOW, 0.75 if v < 8 else 0.4)
        if u in (7, 8) and 4 <= v <= 8:
            return ramp(GLOW, 0.2)
        return None
    envelope(im, 5, 10, 1, 11, inside)
    put(im, 7, 0, ramp(GLASS, 0.4))                # the sealing tip
    outline(im)
    legs(im, (6, 9), 12)
    return im


def regulator_tube():
    """A voltage-regulator tube: tall glass, a cylindrical cathode and the violet glow of argon."""
    im = blank()
    GLOW = ["#2a1450", "#4a2a8a", "#7a52c8", "#b49af0", "#e2d6ff"]

    def inside(u, v):
        if 3 <= v <= 9 and u in (6, 9):
            return ramp(MICA, 0.5)
        if 3 <= v <= 9 and u in (7, 8):
            return ramp(GLOW, 0.85 if 5 <= v <= 7 else 0.5)
        if 3 <= v <= 9 and u in (5, 10):
            return ramp(GLOW, 0.3)
        return None
    envelope(im, 4, 11, 0, 11, inside)
    base(im, 4, 11, 12, 13)
    outline(im)
    legs(im, (5, 7, 8, 10), 14)
    return im


def barretter():
    """A ballast barretter: a long glass tube with an iron-wire coil in hydrogen, capped both ends."""
    im = blank()

    def inside(u, v):
        if 3 <= v <= 11 and u in (7, 8):
            return ramp(TIN, 0.6 if (v + u) % 2 else 0.25)   # the iron coil
        return None
    envelope(im, 5, 10, 1, 12, inside)
    for v in (13, 14):                             # nickel cap
        for u in range(5, 11):
            put(im, u, v, ramp(TIN, 0.7 - (u - 5) * 0.08))
    outline(im)
    legs(im, (7,), 15)
    put(im, 8, 15, hexc(WIRE[1]))
    return im


def miniature_bulb():
    """A screw-base miniature lamp: round glass bulb, tungsten filament on two supports, brass screw."""
    im = blank()
    for v in range(1, 10):
        for u in range(3, 13):
            if (u - 7.5) ** 2 + (v - 5.0) ** 2 > 19:
                continue
            t = 0.6
            if u == 5 and 3 <= v <= 6:
                t = 0.97
            elif (u - 7.5) > 3:
                t = 0.3
            im.putpixel((u, v), ramp(GLASS, t))
    for u, v in ((6, 7), (6, 6), (9, 7), (9, 6)):  # supports
        im.putpixel((u, v), ramp(TIN, 0.4))
    for u in range(6, 10):                          # filament
        im.putpixel((u, 5), hexc("#5a4a3a") if u % 2 else hexc("#8a7660"))
    for v in range(10, 14):                         # brass screw base
        for u in range(5, 11):
            t = 0.75 - (u - 5) * 0.08 - (0.3 if v % 2 else 0)
            im.putpixel((u, v), ramp(BRASS, t))
    for u in (7, 8):
        im.putpixel((u, 14), ramp(BAKELITE, 0.5))
    outline(im)
    put(im, 7, 15, ramp(BRASS, 0.6))
    put(im, 8, 15, ramp(BRASS, 0.4))
    return im


# ----------------------------------------------------------------- protection
def varistor():
    """A metal-oxide varistor: a blue epoxy-dipped disc on two legs."""
    im = blank()
    BLUE = ["#0e2240", "#16345e", "#20497e", "#2e60a0", "#4a80c0", "#7aa8dc"]
    for v in range(1, 12):
        for u in range(2, 14):
            if (u - 7.5) ** 2 / 30 + (v - 6.0) ** 2 / 25 > 1:
                continue
            t = 0.55 - (u - 7.5) * 0.04 - (v - 6) * 0.04
            if (u - 5) ** 2 + (v - 3.5) ** 2 < 2.5:
                t = 0.95
            im.putpixel((u, v), ramp(BLUE, t))
    for u, v in ((6, 6), (7, 6), (8, 6), (9, 6), (6, 8), (7, 8), (8, 8)):   # printed rating
        im.putpixel((u, v), ramp(BLUE, 0.98))
    outline(im)
    legs(im, (6, 9), 12)
    return im


def glass_fuse():
    """A glass cartridge fuse lying diagonally: nickel end caps, the thin element across the tube."""
    def spec(a, p):
        if abs(a) >= 4:
            return ramp(TIN, 0.5 + SHADE[p])
        if p == 15:
            return ramp(TIN, 0.25) if a % 2 else ramp(TIN, 0.45)   # the fuse wire
        return shade3(GLASS, p, 0.55)
    return axial(spec, 6)


# ----------------------------------------------------------------- relays and meters
def relay(kind):
    """A small relay: clear case over a copper coil, the armature and its contact springs."""
    im = blank()
    x0, x1, y0, y1 = 2, 13, 2, 12
    if kind == "dpdt":
        x0, x1, y0 = 1, 14, 1
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            t = 0.55 + (0.35 if u == x0 + 1 or v == y0 + 1 else 0) - (0.25 if u == x1 or v == y1 else 0)
            im.putpixel((u, v), ramp(GLASS, t))
    cu = (x0 + 2, x0 + 5)                           # coil, wound copper
    for v in range(y0 + 3, y1 - 1):
        for u in range(cu[0], cu[1] + 1):
            im.putpixel((u, v), ramp(COPPER, 0.6 if v % 2 else 0.4))
    for u in range(cu[0], cu[1] + 1):
        im.putpixel((u, y0 + 2), ramp(TIN, 0.4))     # yoke
    for u in range(cu[1] + 1, x1 - 1):
        im.putpixel((u, y0 + 2), ramp(TIN, 0.6))     # armature
    springs = (x1 - 4, x1 - 2) if kind != "dpdt" else (x1 - 6, x1 - 4, x1 - 2)
    for u in springs:
        for v in range(y0 + 3, y1 - 1):
            im.putpixel((u, v), ramp(BRASS, 0.7 if v != y0 + 5 else 0.95))
    if kind == "dpdt":
        glyph(im, "P", cu[0], y1 - 6, ramp(COPPER, 0.95))
    outline(im)
    pins = (x0 + 1, x0 + 4, x1 - 4, x1 - 2, x1) if kind == "dpdt" else (x0 + 1, x0 + 4, x1 - 3, x1 - 1)
    legs(im, pins, y1 + 1)
    return im


def reed_relay():
    """A reed relay for redstone: a glass reed capsule in a red-enamelled coil, two contact leads."""
    im = blank()
    RED = ["#3a0806", "#6a100a", "#9a1a10", "#c8281a", "#ee4a2e"]
    for v in range(3, 12):                         # the redstone-enamelled coil
        for u in range(3, 13):
            t = 0.55 - (v - 3) * 0.05 + (0.2 if u % 2 else 0)
            if u in (3, 12):
                t -= 0.25
            im.putpixel((u, v), ramp(RED, t))
    for v in range(6, 9):                          # the reed capsule showing through the bobbin end
        for u in range(1, 15):
            if 3 <= u <= 12 and v != 7:
                continue
            im.putpixel((u, v), ramp(GLASS, 0.8 if v == 6 else 0.5))
    for u in range(5, 11):
        im.putpixel((u, 7), ramp(TIN, 0.85 if u in (7, 8) else 0.55))   # the reeds overlapping
    outline(im)
    legs(im, (5, 10), 12)
    return im


def panel_meter(letter):
    """A small panel meter: brass bezel, cream dial with a scale arc, black needle, V or A legend."""
    im = blank()
    for v in range(1, 14):
        for u in range(1, 15):
            corner = (u in (1, 14)) and (v in (1, 13))
            if corner:
                continue
            if u in (1, 14) or v in (1, 13) or u in (2, 13) and v in (2, 12):
                t = 0.75 - (u - 1) * 0.03 - (v - 1) * 0.03
                im.putpixel((u, v), ramp(BRASS, t))
            else:
                im.putpixel((u, v), hexc(CREAM["base"] if v < 9 else CREAM["shade"]))
    for k in range(0, 9):                          # scale arc and ticks
        a = math.radians(160 - k * 17.5)
        u, v = round(7.0 + 5.0 * math.cos(a)), round(10.0 - 5.0 * math.sin(a))
        put(im, u, v, hexc(CREAM["red"] if k >= 7 else CREAM["ink"]))
    for u, v in ((7, 10), (7, 9), (8, 8), (8, 7), (9, 6)):   # needle at two thirds of scale
        put(im, u, v, hexc("#111111"))
    put(im, 6, 11, ramp(BRASS, 0.5))
    put(im, 7, 11, ramp(BRASS, 0.3))
    glyph(im, letter.lower(), 10, 9, hexc(CREAM["arc"]))
    outline(im)
    legs(im, (5, 10), 14)
    return im


def digit_stepper():
    """A digit stepper: a white-figured drum behind a window in a black case, a ratchet on the side."""
    im = blank()
    for v in range(2, 13):
        for u in range(2, 14):
            t = 0.4 + (0.3 if u == 3 or v == 3 else 0) - (0.2 if u == 13 or v == 12 else 0)
            im.putpixel((u, v), ramp(EPOXY, t))
    for v in range(4, 11):                          # window onto the drum
        for u in range(4, 10):
            t = 0.8 if 5 <= v <= 9 else 0.35
            im.putpixel((u, v), ramp(["#5a5a50", "#8a8a7c", "#c8c6b4", "#ecebdc"], t))
    glyph(im, "3", 5, 5, hexc("#141414"))
    for v in range(4, 11):                          # ratchet wheel
        for u in range(10, 14):
            if (u - 11.5) ** 2 + (v - 7) ** 2 > 5:
                continue
            im.putpixel((u, v), ramp(BRASS, 0.75 if (u + v) % 2 else 0.4))
    outline(im)
    legs(im, (4, 7, 11), 13)
    return im


def buzzer():
    """A magnetic buzzer: a round black can, its sound hole and a white + mark, two legs."""
    im = blank()
    for v in range(2, 13):
        for u in range(2, 14):
            d = (u - 7.5) ** 2 + (v - 7.0) ** 2
            if d > 30:
                continue
            t = 0.45 - (u - 7.5) * 0.03 - (v - 7.0) * 0.03
            if d > 24:
                t -= 0.15                      # the rim
            if (u - 5.5) ** 2 + (v - 4.5) ** 2 < 2:
                t = 0.95                       # highlight
            im.putpixel((u, v), ramp(EPOXY, t))
    for u, v in ((7, 6), (8, 6), (7, 7), (8, 7)):
        im.putpixel((u, v), hexc("#050505"))   # the sound hole
    for u, v in ((11, 4), (10, 5), (11, 5), (12, 5), (11, 6)):
        im.putpixel((u, v), INK)               # + marking
    outline(im)
    legs(im, (6, 9), 13, shorter=(9,))
    return im


TEXTURES = {
    "led": led(),
    "npn_transistor": to92("N"),
    "pnp_transistor": to92("P"),
    "vfet": vfet(),
    "triode": tube("triode"),
    "pentode": tube("pentode"),
    "thyratron": tube("thyratron"),
    "neon_bulb": neon_bulb(),
    "regulator_tube": regulator_tube(),
    "barretter": barretter(),
    "miniature_bulb": miniature_bulb(),
    "varistor": varistor(),
    "glass_fuse": glass_fuse(),
    "signal_relay": relay("spdt"),
    "dpdt_relay": relay("dpdt"),
    "reed_relay": reed_relay(),
    "panel_voltmeter": panel_meter("V"),
    "panel_ammeter": panel_meter("A"),
    "digit_stepper": digit_stepper(),
    "buzzer": buzzer(),
    "toggle_switch": toggle_switch(),
    "push_button": push_button(),
    "potentiometer": potentiometer(),
}


def check():
    bad = 0
    for name, im in TEXTURES.items():
        alpha = {im.getpixel((u, v))[3] for u in range(16) for v in range(16)}
        if im.size != (16, 16) or not alpha <= {0, 255} or 255 not in alpha:
            print("bad texture", name, im.size, alpha)
            bad += 1
    return bad


def renders():
    out = os.path.join(ART, "renders")
    names = list(TEXTURES)
    S, PAD, LAB = 128, 16, 18
    cols = 7
    rows = (len(names) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * (S + PAD) + PAD, rows * (S + PAD + LAB) + PAD), (139, 139, 139, 255))
    d = ImageDraw.Draw(sheet)
    for k, name in enumerate(names):
        x, y = PAD + (k % cols) * (S + PAD), PAD + (k // cols) * (S + PAD + LAB)
        sheet.alpha_composite(TEXTURES[name].resize((S, S), Image.NEAREST), (x, y))
        d.text((x, y + S + 3), name, fill=(40, 40, 40, 255))
    sheet.save(os.path.join(out, "pcb_parts2-sheet.png"))
    scale, slot = 3, 54
    strip = Image.new("RGBA", (10 * slot + 6, 2 * slot + 6), (198, 198, 198, 255))
    sd = ImageDraw.Draw(strip)
    for k, name in enumerate(names):
        x, y = scale + (k % 10) * slot, scale + (k // 10) * slot
        sd.rectangle([x, y, x + slot - 1, y + slot - 1], fill=(139, 139, 139, 255))
        strip.alpha_composite(TEXTURES[name].resize((48, 48), Image.NEAREST), (x + scale, y + scale))
    strip.save(os.path.join(out, "pcb_parts2-gui3x.png"))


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
