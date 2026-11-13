#!/usr/bin/env python3
"""Generates the PCB art: the card frame (empty, ok and burnt card), the drafting table, and the
blank / etched circuit card items.

Writes Java block/item model JSON, 16 px textures and Blockbench .bbmodel sources (textures
embedded), then checks its own geometry: everything inside the block, the binding posts centred
on the cable anchors the code uses, the card seated in its slot, the drafting board resting on
its front rail and struts.

Both blocks face NORTH (front towards the placer); code rotates them for the other facings.
Card frame cable anchors (pixels, north-facing model):
  signal ports 1-4: (3, 4, 0), (6, 4, 0), (10, 4, 0), (13, 4, 0) on the front face
  power port:       (8, 4, 16) on the back face, between the red (+) and black (-) posts

Run from the repo root:  python3 art/tools/pcb/gen_pcb.py
"""
import copy, json, math, os, random, sys

from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
import gen_instruments as gi  # noqa: E402
from gen_instruments import cube, hexc, ramp, BRASS, CREAM, OAK  # noqa: E402

ASSETS, ART = gi.ASSETS, gi.ART

# ----------------------------------------------------------------- palettes
PHENOLIC = ["#171a10", "#1f2414", "#282e19", "#31381e", "#3b4324", "#464e2a", "#525a31"]  # green-brown
COPPER = ["#4a200d", "#6b3416", "#8f4a20", "#b3622c", "#cf7d3d", "#e69c58", "#f5bf82"]
CHAR = ["#080706", "#100d0b", "#18130f", "#211a14", "#2c2219", "#3a2c1f", "#4c3826"]
TAN = ["#6e5233", "#8a6a44", "#a68655", "#bf9f6a", "#d3b582"]
INKBLUE = "#2f4f86"
LIGHT_OAK = ["#6d4c2a", "#7f5a33", "#916a3c", "#a27a47", "#b38a52", "#c39b60"]
ETCHANT = ["#1e0d05", "#2d1408", "#3f1d0b", "#52280f", "#663312", "#7a4016"]  # ferric chloride
SLOT = ["#050403", "#0b0907", "#14100c"]


def grain(pal, base, amp, seed, slope=0.15, rows=False):
    rnd = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        row = rnd.uniform(-amp, amp) if rows else 0
        for u in range(16):
            im.putpixel((u, v), ramp(pal, base - v / 16 * slope + row + rnd.uniform(-amp, amp) * (0.5 if rows else 1)))
    return im


# ----------------------------------------------------------------- the card face
# Card element: X 2..14, Y 8..16, front (north) face at Z 7.5. A texel at model cell (a, b),
# i.e. x a..a+1, y b..b+1, sits at u = 15 - a, v = 15 - b on the north face (and on the back,
# whose UVs are mirrored so the traces line up through the board). Rows 8..15 of the texture
# are the plain phenolic used for the card edges.
CARD_X, CARD_Y, CARD_Z = (2, 14), (8, 16), (7.5, 8.5)
SOCKET_TOP = 9.5

# copper: trace cells and pads (model cells). Components cover some pads.
TRACES = ([(a, 15) for a in range(3, 13)]                       # top bus
          + [(3, 14), (3, 13)]                                    # bus down to R1
          + [(7, b) for b in range(8, 14)]                        # R1 right lead down to a finger
          + [(9, b) for b in range(8, 12)]                        # C1
          + [(11, b) for b in range(8, 12)] + [(12, 14), (12, 13)]  # Q1 emitter / bus to collector
          + [(5, b) for b in range(8, 12)] + [(4, 11)]            # spare input
          + [(12, b) for b in range(8, 11)])
PADS = [(3, 15), (12, 15), (3, 13), (7, 13), (9, 11), (11, 11), (5, 11), (4, 11), (12, 10)]
FINGERS = [3, 5, 7, 9, 11, 12]


def tex_card(burnt=False):
    rnd = random.Random(80 + burnt)
    im = Image.new("RGBA", (16, 16))
    hot = (11.5, 12.5)   # where the burnt card failed: on the transistor
    for v in range(16):
        for u in range(16):
            t = 0.62 - v / 16 * 0.12 + rnd.uniform(-0.05, 0.05)
            im.putpixel((u, v), ramp(PHENOLIC, t))
    # edge strip rows: a slightly darker laminate with a copper line where the cladding was
    for v in range(8, 16):
        for u in range(16):
            t = 0.42 + rnd.uniform(-0.05, 0.05) + (0.12 if v % 3 == 0 else 0)
            im.putpixel((u, v), ramp(PHENOLIC, t))
    for u in range(16):
        im.putpixel((u, 12), ramp(COPPER, 0.5))
    cells = {}
    for a, b in TRACES:
        cells[(a, b)] = "trace"
    for a, b in PADS:
        cells[(a, b)] = "pad"
    for a in FINGERS:
        cells[(a, 8)] = "finger"
    for (a, b), kind in cells.items():
        u, v = 15 - a, 15 - b
        t = {"trace": 0.5, "pad": 0.78, "finger": 0.95}[kind] + rnd.uniform(-0.06, 0.06)
        im.putpixel((u, v), ramp(BRASS if kind == "finger" else COPPER, t))
    # a little silkscreen: two cream reference dots
    for a, b in ((6, 14), (10, 13)):
        im.putpixel((15 - a, 15 - b), hexc(CREAM["shade"]))
    if burnt:
        for v in range(16):
            for u in range(16):
                r, g, bb, _ = im.getpixel((u, v))
                if v < 8:
                    a, b = 15 - u, 15 - v
                    d = math.hypot(a - hot[0], (b - hot[1]) * 1.3)
                else:
                    d = 3.0 + rnd.uniform(0, 3)     # edges: charred all along
                heat = max(0.0, min(1.0, 1.25 - d / 7 + rnd.uniform(-0.12, 0.12)))
                lum = (r * 0.3 + g * 0.59 + bb * 0.11) / 255
                char = ramp(CHAR, lum * 1.4 * (1 - heat) + rnd.uniform(0, 0.12))
                # keep a hint of the original colour away from the hot spot
                k = 0.45 + heat * 0.55
                im.putpixel((u, v), tuple(int(char[i] * k + (r, g, bb)[i] * 0.35 * (1 - k)) for i in range(3)) + (255,))
        # the hole burnt through under the transistor, with an ember-brown rim
        for a, b, c in ((11, 12, "#030202"), (12, 12, "#030202"), (11, 13, "#0a0705"),
                        (10, 12, "#3a1e0c"), (13, 12, "#3a1e0c"), (11, 11, "#4a2610"), (12, 13, "#2e1809")):
            im.putpixel((15 - a, 15 - b), hexc(c))
    return im


def tex_parts():
    """Small atlas: components (row 0..3 fresh, 4..7 charred), post caps, slot floor, ink glass."""
    im = Image.new("RGBA", (16, 16), hexc("#000000"))
    rnd = random.Random(90)
    # resistor body u0..3 v0..1: tan with brown-black-red bands, end caps u3 v0
    for u, c in enumerate(["#c9a77a", "#5a3a1a", "#151110", "#a8322a"]):
        im.putpixel((u, 0), hexc(c))
    im.putpixel((0, 0), ramp(TAN, 0.7))
    im.putpixel((3, 1), ramp(TAN, 0.5))
    for u in range(4):
        im.putpixel((u, 1), ramp(TAN, 0.55 + rnd.uniform(-0.1, 0.1)))
    # capacitor sleeve u4 v0..1 (navy with a pale polarity stripe at u5), top u6 v0 (aluminium)
    im.putpixel((4, 0), hexc("#2b3c5e")); im.putpixel((4, 1), hexc("#22304c"))
    im.putpixel((5, 0), hexc("#8a9bb8")); im.putpixel((5, 1), hexc("#6f809d"))
    im.putpixel((6, 0), hexc("#b9bec4")); im.putpixel((6, 1), hexc("#8d9297"))
    # transistor can u8..9 v0..1 (black lacquer with a sheen), top u10..11 v0..1
    for u, v, c in ((8, 0, "#2a2a2c"), (9, 0, "#141416"), (8, 1, "#1c1c1e"), (9, 1, "#0d0d0f"),
                    (10, 0, "#3a3a3d"), (11, 0, "#2a2a2c"), (10, 1, "#2a2a2c"), (11, 1, "#1c1c1e")):
        im.putpixel((u, v), hexc(c))
    # ink bottle glass u12..13 v0..1, ink itself u14..15
    for u, v, c in ((12, 0, "#3b4552"), (13, 0, "#1d232b"), (12, 1, "#151a20"), (13, 1, "#0e1216"),
                    (14, 0, "#0d0f1a"), (15, 0, INKBLUE), (14, 1, "#090a12"), (15, 1, "#0d0f1a")):
        im.putpixel((u, v), hexc(c))
    # charred copies of rows 0..1 into rows 4..5
    for v in range(2):
        for u in range(12):
            r, g, b, _ = im.getpixel((u, v))
            lum = (r * 0.3 + g * 0.59 + b * 0.11) / 255
            im.putpixel((u, v + 4), ramp(CHAR, lum * 1.2 + rnd.uniform(0, 0.15)))
    im.putpixel((4, 4), hexc("#5a3a20"))  # split capacitor top: ember-brown
    # binding post caps: red u0..1 v8..9, black u2..3 v8..9
    for (u0, pal) in ((0, ["#5c1410", "#8a1f18", "#b23026", "#d65a48"]), (2, ["#08080a", "#141416", "#222226", "#3a3a40"])):
        im.putpixel((u0, 8), hexc(pal[3])); im.putpixel((u0 + 1, 8), hexc(pal[2]))
        im.putpixel((u0, 9), hexc(pal[2])); im.putpixel((u0 + 1, 9), hexc(pal[1]))
    # slot floor u4..14 v8: dark with brass contact springs every other texel
    for u in range(4, 14):
        im.putpixel((u, 8), ramp(BRASS, 0.55) if u % 2 == 0 else ramp(SLOT, 0.5))
        im.putpixel((u, 9), ramp(SLOT, 0.2))
    # pencil (u0..4 v12): yellow-ochre with a graphite tip, and its end u5
    for u in range(4):
        im.putpixel((u, 12), hexc("#c8962e" if u else "#3a3a3a"))
        im.putpixel((u, 13), hexc("#a8781f" if u else "#2a2a2a"))
    im.putpixel((5, 12), hexc("#d9c7a0"))
    return im


def tex_paper():
    """Cream graph paper with faint blue-grey rules every 4 px and a light pencil sketch of a
    circuit (a loop with a resistor and one inked node) on the area the board shows."""
    rnd = random.Random(91)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            c = hexc(CREAM["base"]) if rnd.random() > 0.1 else hexc("#e5dbbb")
            if u % 4 == 2 or v % 4 == 1:
                c = hexc("#d7d9c9")
            im.putpixel((u, v), c)
    pencil, light = hexc("#7a7c84"), hexc("#a9aaa8")
    # visible area: u 6.5..14.5, v 3..12.5
    loop = ([(u, 5) for u in range(8, 14) if u not in (10, 11)] + [(u, 10) for u in range(8, 14)]
            + [(8, v) for v in range(6, 10)] + [(13, v) for v in range(6, 10) if v != 7])
    for p in loop:
        im.putpixel(p, pencil)
    for p in ((10, 4), (11, 6)):          # resistor zigzag in the top wire
        im.putpixel(p, pencil)
    im.putpixel((13, 7), hexc(INKBLUE))   # an inked node
    for u in range(11, 14):               # title block
        im.putpixel((u, 12), light)
    return im


def tex_board_oak():
    """Lighter, varnished oak for the drawing board and shelf: long grain along X."""
    rnd = random.Random(92)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        g = rnd.uniform(-0.1, 0.1)
        for u in range(16):
            t = 0.58 + g + 0.06 * math.sin(u * 0.5 + v * 2.1) + rnd.uniform(-0.04, 0.04)
            if v % 5 == 4:
                t -= 0.18
            im.putpixel((u, v), ramp(LIGHT_OAK, t))
    return im


def tex_etchant():
    """Ferric chloride in the etching tray: dark amber-brown, a glint, and a copper card under it."""
    rnd = random.Random(93)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            im.putpixel((u, v), ramp(ETCHANT, 0.45 + rnd.uniform(-0.08, 0.08) - v / 16 * 0.1))
    for u in range(2, 5):           # submerged card, dulled by the liquid
        for v in range(8, 12):
            im.putpixel((u, v), ramp(COPPER, 0.25 + rnd.uniform(-0.05, 0.05)))
    im.putpixel((3, 8), ramp(COPPER, 0.45))
    for p in ((2, 13), (3, 13)):
        im.putpixel(p, ramp(ETCHANT, 0.98))
    return im


def tex_iron_vent():
    """Card frame side: the green cast iron with three louvred vents."""
    im = Image.open(os.path.join(ASSETS, "textures/block/circuit_breaker_iron.png")).convert("RGBA").copy()
    for v in (10, 12, 14):
        for u in range(4, 12):
            im.putpixel((u, v), hexc("#0b0f0c"))
            im.putpixel((u, v - 1), hexc("#3d5244"))
    return im


# ----------------------------------------------------------------- item textures
def outline(im, color):
    src = im.copy()
    for v in range(16):
        for u in range(16):
            if src.getpixel((u, v))[3]:
                continue
            for du, dv in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                uu, vv = u + du, v + dv
                if 0 <= uu < 16 and 0 <= vv < 16 and src.getpixel((uu, vv))[3]:
                    im.putpixel((u, v), color)
                    break
    return im


def card_item(etched):
    """An upright card, 10 x 11 px, with a gold-fingered edge tab at the bottom."""
    rnd = random.Random(94 + etched)
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    X0, X1, Y0, Y1 = 3, 13, 1, 12      # card body (exclusive end)
    for v in range(Y0, Y1):
        for u in range(X0, X1):
            t = 0.6 - (u + v) / 26 * 0.2 + rnd.uniform(-0.05, 0.05)
            im.putpixel((u, v), ramp(PHENOLIC, t))
    for v in range(Y1, Y1 + 2):     # edge tab
        for u in range(X0 + 2, X1 - 2):
            im.putpixel((u, v), ramp(PHENOLIC, 0.45))
    for u in range(X0 + 2, X1 - 2, 2):
        im.putpixel((u, Y1), ramp(BRASS, 0.85)); im.putpixel((u, Y1 + 1), ramp(BRASS, 0.6))
    if not etched:
        # copper cladding over the whole face but a 1 px phenolic margin; diagonal sheen
        for v in range(Y0 + 1, Y1 - 1):
            for u in range(X0 + 1, X1 - 1):
                d = (u - X0) - (v - Y0)
                t = 0.55 + (0.3 if d in (2, 3) else 0.18 if d in (1, 4, 8) else 0) - v / 16 * 0.15
                im.putpixel((u, v), ramp(COPPER, t + rnd.uniform(-0.04, 0.04)))
        for u, v in ((X0 + 1, Y0 + 1), (X1 - 2, Y0 + 1)):   # mounting holes
            im.putpixel((u, v), hexc("#120c06"))
    else:
        # etched: traces and pads drawn from a grid (u 3..12, v 1..11), components on top
        grid = ["##########",
                "#pccccccp#",
                "#c######c#",
                "#p1234p#c#",
                "######c#c#",
                "#AA###c#p#",
                "#CS###cQq#",
                "#CS###cqq#",
                "#pp###c#p#",
                "##c#w#c###",
                "##c#c#c###"]
        colours = {"1": "#c9a77a", "2": "#5a3a1a", "3": "#a8322a", "4": "#c9a77a", "A": "#b9bec4", "C": "#2b3c5e",
                   "S": "#7f90ad", "Q": "#45454a", "q": "#141416", "w": CREAM["shade"]}
        for j, row in enumerate(grid):
            for i, ch in enumerate(row):
                u, v = X0 + i, Y0 + j
                if ch == "c":
                    im.putpixel((u, v), ramp(COPPER, 0.55 + rnd.uniform(-0.05, 0.05)))
                elif ch == "p":
                    im.putpixel((u, v), ramp(COPPER, 0.88))
                elif ch in colours:
                    im.putpixel((u, v), hexc(colours[ch]))
    return outline(im, hexc("#141008"))


TEXTURES = {
    "block/pcb_card": tex_card(False),
    "block/pcb_card_burnt": tex_card(True),
    "block/pcb_parts": tex_parts(),
    "block/pcb_paper": tex_paper(),
    "block/pcb_board_oak": tex_board_oak(),
    "block/pcb_etchant": tex_etchant(),
    "block/pcb_iron_vent": tex_iron_vent(),
    "item/blank_circuit_card": card_item(False),
    "item/circuit_card": card_item(True),
}
SHARED = ["block/circuit_breaker_iron", "block/gauge_brass", "block/control_bakelite", "block/control_fibre",
          "block/control_plate", "block/heater_iron", "block/knife_switch_copper", "block/control_steel"]

TEX = {
    "iron": "voltaic:block/circuit_breaker_iron",
    "vent": "voltaic:block/pcb_iron_vent",
    "black_iron": "voltaic:block/heater_iron",
    "brass": "voltaic:block/gauge_brass",
    "bakelite": "voltaic:block/control_bakelite",
    "fibre": "voltaic:block/control_fibre",
    "plate": "voltaic:block/control_plate",
    "copper": "voltaic:block/knife_switch_copper",
    "steel": "voltaic:block/control_steel",
    "card": "voltaic:block/pcb_card",
    "parts": "voltaic:block/pcb_parts",
    "paper": "voltaic:block/pcb_paper",
    "oak": "voltaic:block/pcb_board_oak",
    "etchant": "voltaic:block/pcb_etchant",
}

ALL = gi.DIRS
NO_DOWN = ["north", "east", "south", "west", "up"]


def model(els, particle, extra=None, render_type=None):
    keys = sorted({f["texture"][1:] for e in els for f in e["faces"].values()})
    textures = {"particle": TEX[particle]}
    textures.update({k: TEX[k] for k in keys})
    if extra:
        textures.update(extra)
    m = {"credit": "Create: Voltaic, generated by art/tools/pcb/gen_pcb.py", "parent": "block/block"}
    if render_type:
        m["render_type"] = render_type
    m.update({"textures": textures, "elements": els, "display": gi.BLOCK_DISPLAY})
    return m


def part(name, f, t, rect, faces=ALL, tex="parts", top=None):
    """A small component textured from a pcb_parts region: rect for the sides, top for up/down."""
    uv = {d: rect for d in faces}
    if top:
        uv["up"] = top
        uv["down"] = top
    return cube(name, f, t, tex, faces, uv=uv)


# ----------------------------------------------------------------- card frame
SIGNAL_PORTS = [(3, 4, 0), (6, 4, 0), (10, 4, 0), (13, 4, 0)]
POWER_PORT = (8, 4, 16)
POWER_POSTS = {"red": 6.75, "black": 9.25}   # x of the + and - posts either side of the anchor


def binding_post_front(name, x, y):
    """Brass binding post on the front terminal strip: hex base on the strip, knurled cap to Z 0."""
    return [
        cube(f"{name}_base", [x - 0.75, y - 0.75, 0.5], [x + 0.75, y + 0.75, 0.75], "brass", ["north", "east", "west", "up", "down"]),
        cube(f"{name}_cap", [x - 0.5, y - 0.5, 0], [x + 0.5, y + 0.5, 0.5], "brass", ["north", "east", "west", "up", "down"]),
    ]


def binding_post_back(name, x, y, cap_rect):
    return [
        cube(f"{name}_base", [x - 0.75, y - 0.75, 15.25], [x + 0.75, y + 0.75, 15.5], "brass", ["south", "east", "west", "up", "down"]),
        part(f"{name}_cap", [x - 0.625, y - 0.625, 15.5], [x + 0.625, y + 0.625, 16], cap_rect,
             ["south", "east", "west", "up", "down"]),
    ]


def card_elements(state):
    card_tex = "card"
    sx0, sx1 = CARD_X
    sy0, sy1 = CARD_Y
    z0, z1 = CARD_Z
    edge = {"up": [2, 12, 14, 13], "down": [2, 12, 14, 13], "east": [0, 8, 1, 16], "west": [0, 8, 1, 16]}
    uv = {"north": [16 - sx1, 16 - sy1, 16 - sx0, 16 - sy0], "south": [16 - sx0, 16 - sy1, 16 - sx1, 16 - sy0]}
    uv.update(edge)
    els = [cube("card", [sx0, sy0, z0], [sx1, sy1, z1], card_tex, ["north", "south", "east", "west", "up"], uv=uv)]
    burnt = state == "burnt"
    row = 4 if burnt else 0
    # components on the front, between the card (Z 7.5) and Z 6.5
    els.append(part("resistor_r1", [4, 13, 6.75], [7, 14, 7.5], [0, row, 3, row + 1], ["north", "east", "west", "up", "down"],
                    top=[0, row + 1, 3, row + 2]))
    cap_h = 14.75 if burnt else 14   # the burnt one has split and swollen
    els.append(part("capacitor_c1", [9, 12, 6.25], [9.75, cap_h, 7.5], [4, row, 5, row + 2], ["north", "west", "up"],
                    top=[6, row, 7, row + 1]))
    els.append(part("capacitor_c1_stripe", [9.75, 12, 6.25], [10, cap_h, 7.5], [5, row, 6, row + 2], ["north", "east", "up"],
                    top=[6, row, 7, row + 1]))
    els.append(part("transistor_q1", [11, 12, 6.5], [13, 13.5, 7.5], [8, row, 10, row + 1.5], ["north", "east", "west", "up"],
                    top=[10, row, 12, row + 1]))
    return els


def card_frame(state):
    els = []
    # cast-iron body on a plinth; front face at Z 1 so the posts end at Z 0
    els.append(cube("plinth", [0.5, 0, 0.5], [15.5, 1, 15.5], "iron", ALL, cull=["down"]))
    els.append(cube("body", [1, 1, 1], [15, 7, 15], {"north": "iron", "south": "iron", "east": "vent", "west": "vent",
                                                     "up": "iron", "down": "iron"}, NO_DOWN))
    # front terminal strip (black bakelite) with four brass binding posts at the signal anchors
    els.append(cube("terminal_strip", [1.5, 2.5, 0.75], [14.5, 5.5, 1], "bakelite", ["north", "east", "west", "up", "down"]))
    for i, (x, y, _) in enumerate(SIGNAL_PORTS):
        els += binding_post_front(f"signal_{i + 1}", x, y)
    # back: red fibre insulating block with the red (+) and black (-) supply posts
    els.append(cube("power_block", [5, 2.5, 15], [11, 5.5, 15.25], "fibre", ["south", "east", "west", "up", "down"]))
    els += binding_post_back("power_pos", POWER_POSTS["red"], 4, [0, 8, 2, 10])
    els += binding_post_back("power_neg", POWER_POSTS["black"], 4, [2, 8, 4, 10])
    # enamel nameplate on top, in front of the socket
    els.append(cube("nameplate", [4.5, 7, 2], [11.5, 7.25, 4.75], "plate", ["north", "east", "west", "up"],
                    uv={"up": [0, 3, 16, 13], "north": [1, 1, 2, 2], "east": [1, 1, 2, 2], "west": [1, 1, 2, 2]}))
    # card socket: bakelite edge connector, a slot 1 px wide between front and back lips
    els.append(cube("socket_front", [2, 7, 6], [14, 9.5, 7.5], "bakelite", ["north", "east", "west", "up", "south"]))
    els.append(cube("socket_back", [2, 7, 8.5], [14, 9.5, 10], "bakelite", ["south", "east", "west", "up", "north"]))
    els.append(cube("socket_floor", [2, 7, 7.5], [14, 8, 8.5], {d: "parts" for d in ALL}, ["up", "east", "west"],
                    uv={"up": [4, 8, 14, 9], "east": [4, 9, 5, 10], "west": [4, 9, 5, 10]}))
    # card guides: iron uprights either side with a brass thumbscrew
    for i, (x0, x1) in enumerate(((1, 2), (14, 15))):
        els.append(cube(f"guide_{i}", [x0, 7, 6.5], [x1, 11, 9.5], "iron", NO_DOWN))
        els.append(cube(f"thumbscrew_{i}", [x0 + 0.25, 11, 7.5], [x1 - 0.25, 11.75, 8.5], "brass", NO_DOWN))
    if state != "none":
        els += card_elements(state)
    m = model(els, "iron")
    if state == "burnt":
        m["textures"]["card"] = "voltaic:block/pcb_card_burnt"
    return m


# ----------------------------------------------------------------- drafting table
BOARD_ANGLE = -22.5                 # front edge low, back edge high (vanilla step)
BOARD_ORIGIN = [10.5, 10, 2]        # front-bottom edge of the board, resting on the front rail


def drafting_table():
    els = []
    # cast-iron base: four legs with splayed feet, side stretchers, back stretcher, top apron
    for i, (x0, z0) in enumerate(((1, 1.5), (13.5, 1.5), (1, 13), (13.5, 13))):
        els.append(cube(f"foot_{i}", [x0 - 0.5, 0, z0 - 0.5], [x0 + 2, 1, z0 + 2], "black_iron", ALL, cull=["down"]))
        els.append(cube(f"leg_{i}", [x0, 1, z0], [x0 + 1.5, 9, z0 + 1.5], "black_iron", ["north", "east", "south", "west"]))
    for i, x0 in enumerate((1.25, 13.75)):
        els.append(cube(f"side_stretcher_{i}", [x0, 2.5, 3], [x0 + 1, 3.5, 13], "black_iron", ["east", "west", "up", "down"]))
    els.append(cube("back_stretcher", [2.5, 4, 13.25], [13.5, 5, 14.25], "black_iron", ["north", "south", "up", "down"]))
    els.append(cube("rail_front", [1, 9, 1.5], [15, 10, 2.5], "black_iron", ALL))
    els.append(cube("rail_back", [1, 9, 13], [15, 10, 14.5], "black_iron", ALL))
    for i, x0 in enumerate((1, 13.5)):
        els.append(cube(f"rail_side_{i}", [x0, 9, 2.5], [x0 + 1.5, 10, 13], "black_iron", ["east", "west", "up", "down"]))
    # side shelf (player's right, -X): oak top with the etching tray and the inkwell
    els.append(cube("shelf", [1, 10, 1.5], [5.5, 10.75, 14.5], "oak", ALL,
                    uv={"up": [1, 1.5, 5.5, 14.5], "down": [1, 1.5, 5.5, 14.5]}))
    # etching tray: lead-grey rim round a pool of ferric chloride with a card in it
    tray = [("tray_floor", [1.5, 10.75, 6.5], [5, 11, 13]),
            ("tray_rim_front", [1.5, 11, 6.5], [5, 11.75, 7]), ("tray_rim_back", [1.5, 11, 12.5], [5, 11.75, 13]),
            ("tray_rim_left", [1.5, 11, 7], [2, 11.75, 12.5]), ("tray_rim_right", [4.5, 11, 7], [5, 11.75, 12.5])]
    for name, f, t in tray:
        els.append(cube(name, f, t, "steel", ["north", "south", "east", "west", "up"]))
    els.append(cube("etchant", [2, 11, 7], [4.5, 11.375, 12.5], "etchant", ["up"],
                    uv={"up": [1, 4, 5, 15]}))
    # inkwell: square glass bottle of blue-black ink, brass cap
    els.append(part("inkwell", [2, 10.75, 2.5], [3.5, 12, 4], [12, 0, 14, 2], ["north", "south", "east", "west"],
                    top=[14, 0, 16, 2]))
    els.append(part("inkwell_top", [2, 12, 2.5], [3.5, 12.25, 4], [12, 0, 14, 1], ["north", "south", "east", "west", "up"],
                    top=[14, 0, 15, 1]))
    els.append(cube("inkwell_cap", [2.375, 12.25, 2.875], [3.125, 12.75, 3.625], "brass", NO_DOWN))
    # tilting drawing board: oak, a pencil ledge, graph paper, brass parallel rule on wires
    board = [
        cube("board", [5.5, 10, 2], [15.5, 11, 14.5], "oak", ALL,
             uv={"up": [5.5, 2, 15.5, 14.5], "down": [5.5, 2, 15.5, 14.5]}),
        cube("pencil_ledge", [5.5, 11, 2], [15.5, 11.75, 2.75], "oak", ["north", "south", "east", "west", "up"]),
        cube("paper", [6.5, 11, 3.5], [14.5, 11.25, 13], "paper", ["up", "north", "south", "east", "west"],
             uv={"up": [6.5, 3, 14.5, 12.5], "north": [6, 0, 14, 1], "south": [6, 0, 14, 1], "east": [6, 0, 7, 1], "west": [6, 0, 7, 1]}),
        cube("rule", [5.75, 11.25, 7.5], [15.25, 11.75, 8.5], "brass", ALL),
        cube("rule_block_l", [5.5, 11, 7.25], [6.25, 12, 8.75], "brass", ALL),
        cube("rule_block_r", [14.75, 11, 7.25], [15.5, 12, 8.75], "brass", ALL),
        cube("rule_wire_l", [5.75, 11, 2.75], [6, 11.25, 14], "steel", ["up", "east", "west"]),
        cube("rule_wire_r", [15, 11, 2.75], [15.25, 11.25, 14], "steel", ["up", "east", "west"]),
        part("pencil", [8, 11.75, 2.125], [12, 12.25, 2.625], [0, 12, 4, 13], ["north", "south", "up", "west", "east"],
             top=[0, 13, 4, 14]),
    ]
    for e in board:
        e["rotation"] = {"angle": BOARD_ANGLE, "axis": "x", "origin": BOARD_ORIGIN}
    els += board
    # two struts holding up the back of the board, with brass clamp knobs
    for i, x0 in enumerate((7, 13)):
        els.append(cube(f"strut_{i}", [x0, 10, 11.5], [x0 + 1, 13.9, 12.5], "black_iron", ["north", "south", "east", "west"]))
        els.append(cube(f"strut_knob_{i}", [x0 - 0.5 if i == 0 else x0 + 1, 11.5, 11.75],
                        [x0 if i == 0 else x0 + 1.5, 12.25, 12.25], "brass", ALL))
    return model(els, "oak")


MODELS = {
    "block/card_frame": card_frame("none"),
    "block/card_frame_ok": card_frame("ok"),
    "block/card_frame_burnt": card_frame("burnt"),
    "block/drafting_table": drafting_table(),
}
ITEM_MODELS = {
    "item/card_frame": {"parent": "voltaic:block/card_frame"},
    "item/drafting_table": {"parent": "voltaic:block/drafting_table"},
    "item/blank_circuit_card": {"parent": "minecraft:item/generated", "textures": {"layer0": "voltaic:item/blank_circuit_card"}},
    "item/circuit_card": {"parent": "minecraft:item/generated", "textures": {"layer0": "voltaic:item/circuit_card"}},
}


# ----------------------------------------------------------------- checks
def corners(e):
    f, t = e["from"], e["to"]
    pts = [[x, y, z] for x in (f[0], t[0]) for y in (f[1], t[1]) for z in (f[2], t[2])]
    r = e.get("rotation")
    if not r:
        return pts
    a = math.radians(r["angle"]); o = r["origin"]
    out = []
    for p in pts:
        y, z = p[1] - o[1], p[2] - o[2]
        out.append([p[0], o[1] + y * math.cos(a) - z * math.sin(a), o[2] + y * math.sin(a) + z * math.cos(a)])
    return out


def check():
    problems = []
    for rel, m in MODELS.items():
        name = rel.split("/")[1]
        for e in m["elements"]:
            for p in corners(e):
                if any(c < -1e-6 or c > 16 + 1e-6 for c in p):
                    problems.append(f"{name}: {e['name']} leaves the block at {[round(c, 2) for c in p]}")
                    break
            for d, f in e["faces"].items():
                if f["texture"][1:] not in m["textures"]:
                    problems.append(f"{name}: {e['name']}.{d} uses undefined texture {f['texture']}")
                u = f["uv"]
                if min(u) < 0 or max(u) > 16:
                    problems.append(f"{name}: {e['name']}.{d} uv out of range {u}")
        if name.startswith("card_frame"):
            by = {e["name"]: e for e in m["elements"]}
            for i, (x, y, z) in enumerate(SIGNAL_PORTS):
                cap = by[f"signal_{i + 1}_cap"]
                c = [(cap["from"][k] + cap["to"][k]) / 2 for k in range(2)]
                if abs(c[0] - x) > 1e-6 or abs(c[1] - y) > 1e-6 or abs(cap["from"][2] - z) > 1e-6:
                    problems.append(f"{name}: signal {i + 1} post at {c}, {cap['from'][2]}; anchor is {(x, y, z)}")
            pos, neg = by["power_pos_cap"], by["power_neg_cap"]
            mid = ((pos["from"][0] + pos["to"][0]) / 2 + (neg["from"][0] + neg["to"][0]) / 2) / 2
            if abs(mid - POWER_PORT[0]) > 1e-6 or abs(pos["to"][2] - 16) > 1e-6 or abs((pos["from"][1] + pos["to"][1]) / 2 - POWER_PORT[1]) > 1e-6:
                problems.append(f"{name}: power posts centred at x {mid}, anchor is {POWER_PORT}")
            if "card" in by:
                c, fl = by["card"], by["socket_floor"]
                if abs(c["from"][1] - fl["to"][1]) > 1e-6 or c["from"][2] != fl["from"][2] or c["to"][2] != fl["to"][2]:
                    problems.append(f"{name}: card not seated in the slot")
    # drafting board: rests on the front rail, struts just under it
    t = MODELS["block/drafting_table"]
    by = {e["name"]: e for e in t["elements"]}
    a = math.radians(-BOARD_ANGLE)
    for i in range(2):
        s = by[f"strut_{i}"]
        for z in (s["from"][2], s["to"][2]):
            under = BOARD_ORIGIN[1] + (z - BOARD_ORIGIN[2]) * math.tan(a)
            gap = under - s["to"][1]
            if gap < -1e-6 or gap > 0.5:
                problems.append(f"drafting_table: strut_{i} top {s['to'][1]} vs board underside {under:.2f} at z {z}")
    if abs(by["rail_front"]["to"][1] - BOARD_ORIGIN[1]) > 1e-6:
        problems.append("drafting_table: board does not rest on the front rail")
    for p in problems:
        print("PROBLEM", p)
    return problems


# ----------------------------------------------------------------- output
def bbmodel(name, m):
    bb = gi.bbmodel(name, m)
    for be, e in zip(bb["elements"], m["elements"]):  # gi.bbmodel ignores element rotations
        r = e.get("rotation")
        if r:
            be["origin"] = r["origin"]
            be["rotation"] = [r["angle"] if r["axis"] == ax else 0 for ax in "xyz"]
    return bb


def main():
    for rel, im in TEXTURES.items():
        p = os.path.join(ASSETS, "textures", rel + ".png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        im.save(p)
    gi.TEXTURES.clear()
    gi.TEXTURES.update(TEXTURES)
    for rel in SHARED:
        gi.TEXTURES[rel] = Image.open(os.path.join(ASSETS, "textures", rel + ".png")).convert("RGBA")
    for rel, m in list(MODELS.items()) + list(ITEM_MODELS.items()):
        p = os.path.join(ASSETS, "models", rel + ".json")
        with open(p, "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
    for rel, m in MODELS.items():
        bb_name = rel.split("/", 1)[1]
        with open(os.path.join(ART, bb_name + ".bbmodel"), "w") as fh:
            json.dump(bbmodel(bb_name, m), fh)
    print("wrote", len(TEXTURES), "textures,", len(MODELS), "block models and", len(ITEM_MODELS), "item models")
    return 1 if check() else 0


if __name__ == "__main__":
    sys.exit(main())
