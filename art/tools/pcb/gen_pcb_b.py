#!/usr/bin/env python3
"""Generates the PCB fabrication line, batch B: the process tank, screen printer, assembly bench
and test fixture (models, partials, item models, textures, .bbmodel sources), the four process
fluids (still + flowing animated textures, bucket items) and the two ink tin items.

All blocks face NORTH (front towards the placer); code rotates them for the other facings.
Anchors (pixels, north-facing model; "back" is the south face, z = 16):
  process_tank    shaft on top (8, 16, 8), vertical; heater posts on the back at (8, 3, 16)
                  fluid volume drawn by code: x 2..14, y 3..12, z 2..14 (open top, glazed front)
  screen_printer  shaft at the back (8, 8, 16); board on the platen: x 3..13, z 3..13, y 12
  assembly_bench  power posts on the back at (12, 3, 16); board in the jig: x 5..11, z 2.5..8, y 11.75
  test_fixture    power posts on the back at (8, 3, 16); board on the pins: x 4..12, z 3.5..11.5, y 8.75
Each pair of posts is a red (+) post at anchor x - 1.25 and a black (-) post at anchor x + 1.25,
caps ending at z 16, the same as the card frame.

The script checks its own geometry (bounds, post anchors, shaft clearances, fluid volume, partial
travel) and prints PROBLEM lines; exit status 1 if any.

Run from the repo root:  python3 art/tools/pcb/gen_pcb_b.py
"""
import json, math, os, random, sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
import gen_instruments as gi  # noqa: E402
from gen_instruments import cube, hexc, ramp, BRASS, CREAM  # noqa: E402
import gen_pcb  # noqa: E402  (reuses its palettes and bbmodel writer)
from gen_pcb import COPPER, PHENOLIC, LIGHT_OAK, ETCHANT, TAN  # noqa: E402

ASSETS, ART = gi.ASSETS, gi.ART
ALL = gi.DIRS
NO_DOWN = ["north", "east", "south", "west", "up"]
SIDES = ["north", "east", "south", "west"]

# ----------------------------------------------------------------- palettes
EBONITE = ["#07080a", "#0d0e11", "#131518", "#1a1d21", "#23272c", "#2e3339"]
STAVE = ["#4a3119", "#5a3c1f", "#6b4826", "#7b552d", "#8a6234", "#9a6f3c"]
EMULSION = ["#123c38", "#184b45", "#1f5a52", "#286a60", "#33796d"]
SILK = ["#a99a6e", "#bcae80", "#cdc093", "#ddd2a8"]
MASK_GREEN = ["#0f3a1c", "#164a25", "#1e5b2e", "#287038", "#348644", "#47a056"]
RUBBER = ["#24110c", "#341a12", "#45231a", "#572e22"]
SOLDER = ["#55595e", "#6c7177", "#858a90", "#a0a5ab", "#bcc1c6", "#dfe3e6"]
STEEL = ["#2b2f33", "#3a3f44", "#4b5157", "#5e646b", "#747a81", "#8d939a"]
DARK_OAK = ["#3c2814", "#4a3219", "#583c1f", "#664625", "#74502b", "#825a31"]


def noise_tex(pal, base, amp, seed, slope=0.2):
    rnd = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            im.putpixel((u, v), ramp(pal, base - v / 16 * slope + rnd.uniform(-amp, amp)))
    return im


# ----------------------------------------------------------------- process tank textures
def tex_staves():
    """Square oak vat: vertical staves 4 px wide with dark seams and long grain."""
    rnd = random.Random(201)
    im = Image.new("RGBA", (16, 16))
    tone = [rnd.uniform(-0.1, 0.1) for _ in range(4)]
    streak = {u: rnd.uniform(-0.08, 0.08) for u in range(16)}
    for v in range(16):
        for u in range(16):
            t = 0.58 + tone[u // 4] + streak[u] - v / 16 * 0.12 + rnd.uniform(-0.04, 0.04)
            if u % 4 == 3:
                t = 0.08 + rnd.uniform(0, 0.08)
            elif u % 4 == 0:
                t += 0.08
            if rnd.random() < 0.025:
                t -= 0.2
            im.putpixel((u, v), ramp(STAVE, t))
    return im


def tex_lining():
    """Acid-proof ebonite lining, glossy black with a faint sheen."""
    rnd = random.Random(202)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.42 + 0.12 * math.sin((u + v) * 0.45) + rnd.uniform(-0.06, 0.06)
            im.putpixel((u, v), ramp(EBONITE, t))
    return im


def tex_glass():
    """Cutout sight glass: clear, with two diagonal glints and a faint rim along the top."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for u in range(16):
        for d in (0, 1):
            v = 15 - u + 3 + d          # long glint
            if 0 <= v < 16 and (u + d) % 5 != 4:
                im.putpixel((u, v), hexc("#e8f2f4" if d == 0 else "#b9d0d6"))
            v2 = 15 - u + 9             # short glint
            if 0 <= v2 < 16 and d == 0 and u % 3 != 2:
                im.putpixel((u, v2), hexc("#c7dde2"))
    return im


def tex_tank_parts():
    """Atlas: thermometer face u0..2 v0..6, red valve handle u4..6 v0..1, nameplate u8..14 v0..2."""
    im = Image.new("RGBA", (16, 16), hexc("#000000"))
    rnd = random.Random(203)
    # thermometer: brass case with a glass tube, red column up to v 2, black ticks
    for v in range(6):
        im.putpixel((0, v), ramp(BRASS, 0.55 + rnd.uniform(-0.05, 0.05)))
        tube = "#d9e4e6" if v < 2 else "#b3241c"
        im.putpixel((1, v), hexc(tube))
    for v in (1, 3):
        im.putpixel((0, v), hexc("#6e4719"))
    im.putpixel((1, 5), hexc("#d0362b"))           # bulb
    # red valve handle
    for u in range(4, 7):
        im.putpixel((u, 0), hexc("#b23026")); im.putpixel((u, 1), hexc("#7e1d17"))
    return im


# ----------------------------------------------------------------- screen printer textures
STENCIL = [  # top view of the screen, row 0 = front (z 3), col 0 = west (x 3); '.' emulsion, 'o' open mesh, 'g' ink
    "..........",
    ".gggggggg.",
    "..........",
    ".oooooo.o.",
    ".o....o.o.",
    ".o.oo.o.o.",
    ".o.o..ooo.",
    ".ooo..o...",
    "......o.o.",
    "..........",
]


def tex_mesh():
    """The screen, seen from above: blue-green photo emulsion with the board's pattern open to the
    amber silk, and a bead of green mask ink along the front. Mapped 1:1 onto x 3..13, z 3..13."""
    rnd = random.Random(211)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            im.putpixel((u, v), ramp(EMULSION, 0.5 + rnd.uniform(-0.12, 0.12)))
    for j, row in enumerate(STENCIL):
        for i, ch in enumerate(row):
            u, v = 3 + i, 3 + j
            if ch == "o":
                im.putpixel((u, v), ramp(SILK, 0.55 + (0.25 if (u + v) % 2 else 0) + rnd.uniform(-0.1, 0.1)))
            elif ch == "g":
                im.putpixel((u, v), ramp(MASK_GREEN, 0.55 + rnd.uniform(-0.15, 0.2)))
    return im


def tex_platen():
    """Vacuum platen: ground steel with a grid of suction holes."""
    rnd = random.Random(212)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.62 - (u + v) / 32 * 0.2 + rnd.uniform(-0.05, 0.05)
            if u % 2 == 1 and v % 2 == 1:
                t = 0.05
            im.putpixel((u, v), ramp(STEEL, t))
    return im


def tex_printer_parts():
    """Atlas: squeegee rubber u0..16 v0..2 (ink on its lower edge), brass corner v4, emulsion edge v6."""
    rnd = random.Random(213)
    im = Image.new("RGBA", (16, 16), hexc("#000000"))
    for u in range(16):
        im.putpixel((u, 0), ramp(RUBBER, 0.6 + rnd.uniform(-0.15, 0.15)))
        im.putpixel((u, 1), ramp(MASK_GREEN, 0.35 + rnd.uniform(-0.1, 0.1)) if rnd.random() < 0.7
                    else ramp(RUBBER, 0.3))
        im.putpixel((u, 2), ramp(RUBBER, 0.4 + rnd.uniform(-0.1, 0.1)))
        im.putpixel((u, 6), ramp(EMULSION, 0.4 + rnd.uniform(-0.1, 0.1)))
    return im


# ----------------------------------------------------------------- assembly bench textures
def tex_bench_top():
    """Well-used dark oak bench top: grain along X, a few solder burns and a spilt ink spot."""
    rnd = random.Random(221)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        g = rnd.uniform(-0.1, 0.1)
        for u in range(16):
            t = 0.58 + g + 0.05 * math.sin(u * 0.55 + v * 1.9) + rnd.uniform(-0.04, 0.04)
            if v % 4 == 3:
                t -= 0.2
            im.putpixel((u, v), ramp(DARK_OAK, t))
    for (u, v) in ((6, 10), (7, 10), (11, 5), (4, 4)):          # scorch marks
        im.putpixel((u, v), hexc("#1a0f07"))
    im.putpixel((7, 11), hexc("#2a170a"))
    for (u, v) in ((9, 12), (10, 12)):                           # silver solder drops
        im.putpixel((u, v), ramp(SOLDER, 0.75))
    return im


def tex_tray():
    """Component tray seen from above (x 1.5..7.5, z 9.5..14.5): six bins of loose parts."""
    rnd = random.Random(222)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            im.putpixel((u, v), ramp(STEEL, 0.25 + rnd.uniform(-0.06, 0.06)))
    bins = {  # (u range, v range) in model x / z: contents colours
        "res": ((1, 4), (9, 12), ["#c9a77a", "#a8322a", "#5a3a1a", "#d3b582"]),
        "cap": ((4, 6), (9, 12), ["#2b3c5e", "#8a9bb8", "#22304c"]),
        "trn": ((6, 8), (9, 12), ["#1c1c1e", "#3a3a3d", "#0d0d0f"]),
        "dio": ((1, 4), (12, 15), ["#2e2a26", "#c9c3b6", "#141210"]),
        "ind": ((4, 6), (12, 15), ["#b3622c", "#8f4a20", "#cf7d3d"]),
        "mos": ((6, 8), (12, 15), ["#191919", "#8d939a", "#262626"]),
    }
    for (u0, u1), (v0, v1), cols in bins.values():
        for v in range(v0, v1):
            for u in range(u0, u1):
                if rnd.random() < 0.75:
                    im.putpixel((u, v), hexc(rnd.choice(cols)))
    return im


def tex_solder():
    """Molten solder: bright tin-grey with a skin of dross and a highlight."""
    rnd = random.Random(223)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.62 + 0.15 * math.sin(u * 0.9 - v * 0.6) + rnd.uniform(-0.08, 0.08)
            im.putpixel((u, v), ramp(SOLDER, t))
    for (u, v) in ((11, 11), (12, 11), (12, 12), (13, 13)):
        im.putpixel((u, v), hexc("#5b4f3a"))                 # dross
    for (u, v) in ((11, 13), (12, 13)):
        im.putpixel((u, v), hexc("#f3f5f6"))
    return im


def tex_bench_parts():
    """Atlas: braided cable u0..2 v0..16 (black and red cloth), iron handle oak u4..6, spool flanges u8..10,
    solder wire u10..12, copper tip u12."""
    rnd = random.Random(224)
    im = Image.new("RGBA", (16, 16), hexc("#000000"))
    for v in range(16):
        for u in range(2):
            c = "#6e1a14" if (u + v) % 3 == 0 else "#1a1716"
            im.putpixel((u, v), hexc(c))
        for u in range(4, 6):
            im.putpixel((u, v), ramp(LIGHT_OAK, 0.55 + rnd.uniform(-0.1, 0.1) + (0.15 if u == 4 else 0)))
        for u in range(8, 10):
            im.putpixel((u, v), ramp(STAVE, 0.45 + rnd.uniform(-0.1, 0.1)))
        for u in range(10, 12):
            im.putpixel((u, v), ramp(SOLDER, 0.55 + (0.2 if v % 2 else 0) + rnd.uniform(-0.05, 0.05)))
        im.putpixel((12, v), ramp(COPPER, 0.6 + rnd.uniform(-0.1, 0.1)))
    return im


# ----------------------------------------------------------------- test fixture textures
def tex_nails():
    """Bed-of-nails plate: black bakelite drilled on a 2 px grid, brass pin heads in the board area."""
    rnd = random.Random(231)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.35 + rnd.uniform(-0.05, 0.05)
            c = ramp(EBONITE, t)
            if u % 2 == 0 and v % 2 == 0 and 4 <= u < 12 and 4 <= v < 12:
                c = ramp(BRASS, 0.6 + rnd.uniform(-0.1, 0.1))
            elif u % 2 == 0 and v % 2 == 0:
                c = hexc("#030304")
            im.putpixel((u, v), c)
    return im


def tex_dial():
    """6 x 6 px dial at u0..6 v0..6: brass rim with the corners cut to the black case, cream face,
    red FAIL / green PASS arc along the top, a maker's mark."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for v in range(6):
        for u in range(6):
            edge = u in (0, 5) or v in (0, 5)
            corner = u in (0, 5) and v in (0, 5)
            if corner:
                im.putpixel((u, v), hexc("#141414"))
            elif edge:
                im.putpixel((u, v), ramp(BRASS, 0.8 - (u + v) / 14))
            else:
                im.putpixel((u, v), hexc(CREAM["base"] if v > 1 else CREAM["shade"]))
    for u, c in ((1, "#a8322a"), (2, "#c25a3a"), (3, "#5d9a4a"), (4, "#3d7a3a")):
        im.putpixel((u, 1), hexc(c))
    im.putpixel((1, 2), hexc("#c9a08a")); im.putpixel((4, 2), hexc("#9cc08a"))
    im.putpixel((2, 4), hexc(CREAM["arc"])); im.putpixel((3, 4), hexc(CREAM["arc"]))
    return im


def tex_lamps(lit=None):
    """Two jewel lamps: green PASS at u0..2, red FAIL at u4..6 (rows 0..2). lit = 'pass' / 'fail'."""
    im = Image.new("RGBA", (16, 16), hexc("#000000"))
    green_dim, green_lit = ["#0f2a12", "#1b4220", "#28582c"], ["#7dff8a", "#b8ffbf", "#effff0"]
    red_dim, red_lit = ["#2a0d0b", "#431612", "#5a201a"], ["#ff5a45", "#ff9a88", "#ffe0d8"]
    for u0, dim, lit_pal, key in ((0, green_dim, green_lit, "pass"), (4, red_dim, red_lit, "fail")):
        pal = lit_pal if lit == key else dim
        for v in range(2):
            for u in range(2):
                im.putpixel((u0 + u, v), hexc(pal[2 if (u, v) == (0, 0) else 1 if u + v == 1 else 0]))
    return im


# ----------------------------------------------------------------- fluids
FLUIDS = {
    #             palette (dark .. light)                                       alpha  shimmer
    "developer": (["#6f9fc0", "#86b3d1", "#9cc6e0", "#b3d7ec", "#cbe6f5", "#e4f3fb"], 150, 0.10),
    "etchant": (["#2a1004", "#3c1806", "#552309", "#6e310d", "#8a4313", "#a8581b"], 235, 0.12),
    "stripper": (["#b9a24a", "#c9b45b", "#d7c46e", "#e3d383", "#ede09b", "#f6edbb"], 160, 0.10),
    "spent_etchant": (["#141608", "#1d200b", "#272c0f", "#323814", "#3e4519", "#4c531f"], 240, 0.12),
}
STILL_FRAMES, FLOW_FRAMES = 32, 32


def fluid_frame(pal, alpha, size, frame, frames, flow, seed):
    """Tileable, loop-closed animation from integer-wavenumber sines: periodic in u, v and time."""
    rnd = random.Random(seed)
    waves = [(rnd.randint(1, 3), rnd.randint(1, 3) * (1 if rnd.random() < 0.5 else -1),
              rnd.uniform(0, 2 * math.pi), rnd.choice((1, -1)) * rnd.randint(1, 2), rnd.uniform(0.5, 1.0))
             for _ in range(5)]
    speck = [[rnd.uniform(-0.05, 0.05) for _ in range(size)] for _ in range(size)]
    im = Image.new("RGBA", (size, size))
    t = frame / frames
    for v in range(size):
        for u in range(size):
            if flow:   # scroll the whole pattern down one tile per loop, with stretched streaks
                vv = (v - t * size) % size
                s = sum(a * math.sin(2 * math.pi * (kx * u / size + ky * 2 * vv / size) + ph)
                        for kx, ky, ph, _, a in waves)
                sp = speck[int(vv) % size][u]
            else:      # still: each wave drifts in phase, so the surface shimmers in place
                s = sum(a * math.sin(2 * math.pi * (kx * u / size + ky * v / size + w * t) + ph)
                        for kx, ky, ph, w, a in waves)
                sp = speck[v][u]
            val = 0.5 + s / 7.5 + sp
            im.putpixel((u, v), ramp(pal, val)[:3] + (alpha,))
    return im


def fluid_strip(name, flow):
    pal, alpha, _ = FLUIDS[name]
    size, frames = (32, FLOW_FRAMES) if flow else (16, STILL_FRAMES)
    strip = Image.new("RGBA", (size, size * frames))
    seed = sum(map(ord, name)) * 7 + flow
    for f in range(frames):
        strip.paste(fluid_frame(pal, alpha, size, f, frames, flow, seed), (0, f * size))
    return strip


# ----------------------------------------------------------------- items
def outline(im, color):
    return gen_pcb.outline(im, color)


BUCKET_IRON = ["#3a3d40", "#55595d", "#6f7479", "#8c9196", "#a9aeb2", "#c8ccd0"]


def bucket_item(name):
    """An iron pail, 3/4 from above: rolled rim, tapered body with two hoops, bail handle, the
    fluid's colour showing in the mouth."""
    pal, alpha, _ = FLUIDS[name]
    rnd = random.Random(sum(map(ord, name)))
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # bail handle: an arc above the rim
    for u, v in ((3, 3), (3, 2), (4, 1), (5, 0), (6, 0), (7, 0), (8, 0), (9, 0), (10, 0), (11, 1), (12, 2), (12, 3)):
        im.putpixel((u, v), ramp(BUCKET_IRON, 0.2))
    # body: rows 6..14, half-width 6 at the top narrowing to 4
    for v in range(6, 15):
        hw = 6 - (v - 6) // 4
        for u in range(8 - hw, 8 + hw):
            t = 0.75 - (u - (8 - hw)) / (2 * hw) * 0.55 + rnd.uniform(-0.04, 0.04)
            if v in (8, 12):
                t -= 0.25        # hoops
            im.putpixel((u, v), ramp(BUCKET_IRON, t))
    for u in range(5, 11):        # base
        im.putpixel((u, 15), ramp(BUCKET_IRON, 0.15))
    # rim ellipse rows 3..6 with the fluid inside
    rim = {3: (4, 12), 4: (2, 14), 5: (2, 14), 6: (3, 13)}
    for v, (u0, u1) in rim.items():
        for u in range(u0, u1):
            inner = v in (4, 5) and 3 <= u < 13
            if inner:
                c = ramp(pal, 0.45 + (0.3 if (u, v) in ((5, 4), (6, 4)) else 0) + rnd.uniform(-0.05, 0.05))
                im.putpixel((u, v), c[:3] + (255,))
            else:
                im.putpixel((u, v), ramp(BUCKET_IRON, 0.85 if v == 3 else 0.55))
    return outline(im, hexc("#1b1c1e"))


def ink_tin(kind):
    """A small, squat round tin of screen ink with its lid on: a paper label in the ink's colour
    with a maker's stripe, and a smear of ink round the lid's edge."""
    rnd = random.Random(240 + (kind == "white"))
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    if kind == "green":
        ink, label, stripe = MASK_GREEN, MASK_GREEN[1:5], "#e8dfc4"
    else:
        ink = ["#a9a796", "#c4c2b2", "#dcdacb", "#ecebdf", "#f7f6ee"]
        label, stripe = ["#bdb7a0", "#d3cdb6", "#e6e1cc", "#f3efdf"], "#1f1b16"
    tin = ["#3f4448", "#565c61", "#6f757b", "#8a9096", "#a8aeb3", "#c8cdd1"]
    U0, U1 = 2, 14                       # body u range (exclusive end)
    for v in range(8, 14):               # body
        for u in range(U0, U1):
            shade = 0.9 - (u - U0) / (U1 - U0) * 0.7
            pal = label if 9 <= v <= 12 else tin
            im.putpixel((u, v), ramp(pal, shade + rnd.uniform(-0.04, 0.04)))
    for u in range(U0 + 1, U1 - 1):      # bottom rim
        im.putpixel((u, 14), ramp(tin, 0.15))
    for u in range(U0, U1):              # maker's stripe across the label
        if u % 3 != 2:
            im.putpixel((u, 11), hexc(stripe))
    # lid ellipse rows 4..8, a pressed ring and the ink smear on the front edge
    lid = {4: (5, 11), 5: (3, 13), 6: (2, 14), 7: (2, 14), 8: (3, 13)}
    for v, (u0, u1) in lid.items():
        for u in range(u0, u1):
            edge = u in (u0, u1 - 1) or v in (4, 8)
            t = (0.95 if v <= 5 else 0.7) - (u - 2) / 30 + rnd.uniform(-0.04, 0.04)
            im.putpixel((u, v), ramp(tin, t - (0.25 if edge else 0)))
    for u in range(5, 11):               # pressed ring
        im.putpixel((u, 5), ramp(tin, 0.55)); im.putpixel((u, 7), ramp(tin, 0.55))
    for (u, v) in ((3, 8), (4, 8), (5, 8), (3, 9), (12, 8), (6, 6)):
        im.putpixel((u, v), ramp(ink, 0.55 + rnd.uniform(-0.1, 0.1)))
    return outline(im, hexc("#141210"))


# ----------------------------------------------------------------- texture table
TEXTURES = {
    "block/process_tank_staves": tex_staves(),
    "block/process_tank_lining": tex_lining(),
    "block/process_tank_glass": tex_glass(),
    "block/process_tank_parts": tex_tank_parts(),
    "block/screen_printer_mesh": tex_mesh(),
    "block/screen_printer_platen": tex_platen(),
    "block/screen_printer_parts": tex_printer_parts(),
    "block/assembly_bench_top": tex_bench_top(),
    "block/assembly_bench_tray": tex_tray(),
    "block/assembly_bench_solder": tex_solder(),
    "block/assembly_bench_parts": tex_bench_parts(),
    "block/test_fixture_nails": tex_nails(),
    "block/test_fixture_dial": tex_dial(),
    "block/test_fixture_lamps": tex_lamps(),
    "block/test_fixture_lamps_pass": tex_lamps("pass"),
    "block/test_fixture_lamps_fail": tex_lamps("fail"),
    "item/green_mask_ink": ink_tin("green"),
    "item/white_legend_ink": ink_tin("white"),
}
for _n in FLUIDS:
    TEXTURES[f"block/fluid/{_n}_still"] = fluid_strip(_n, False)
    TEXTURES[f"block/fluid/{_n}_flow"] = fluid_strip(_n, True)
    TEXTURES[f"item/{_n}_bucket"] = bucket_item(_n)

SHARED = ["block/circuit_breaker_iron", "block/heater_iron", "block/gauge_brass", "block/control_bakelite",
          "block/control_fibre", "block/control_plate", "block/control_steel", "block/knife_switch_copper",
          "block/pcb_parts", "block/pcb_board_oak", "block/pcb_iron_vent", "block/gauge_case"]

TEX = {
    "iron": "voltaic:block/circuit_breaker_iron",
    "vent": "voltaic:block/pcb_iron_vent",
    "black_iron": "voltaic:block/heater_iron",
    "brass": "voltaic:block/gauge_brass",
    "bakelite": "voltaic:block/control_bakelite",
    "fibre": "voltaic:block/control_fibre",
    "plate": "voltaic:block/control_plate",
    "steel": "voltaic:block/control_steel",
    "copper": "voltaic:block/knife_switch_copper",
    "caps": "voltaic:block/pcb_parts",
    "oak": "voltaic:block/pcb_board_oak",
    "case": "voltaic:block/gauge_case",
    "staves": "voltaic:block/process_tank_staves",
    "lining": "voltaic:block/process_tank_lining",
    "glass": "voltaic:block/process_tank_glass",
    "tank_parts": "voltaic:block/process_tank_parts",
    "mesh": "voltaic:block/screen_printer_mesh",
    "platen": "voltaic:block/screen_printer_platen",
    "printer_parts": "voltaic:block/screen_printer_parts",
    "bench_top": "voltaic:block/assembly_bench_top",
    "tray": "voltaic:block/assembly_bench_tray",
    "solder": "voltaic:block/assembly_bench_solder",
    "bench_parts": "voltaic:block/assembly_bench_parts",
    "nails": "voltaic:block/test_fixture_nails",
    "dial": "voltaic:block/test_fixture_dial",
    "lamps": "voltaic:block/test_fixture_lamps",
}


def model(els, particle, render_type=None, extra=None):
    keys = sorted({f["texture"][1:] for e in els for f in e["faces"].values()})
    textures = {"particle": TEX[particle]}
    textures.update({k: TEX[k] for k in keys})
    if extra:
        textures.update(extra)
    m = {"credit": "Create: Voltaic, generated by art/tools/pcb/gen_pcb_b.py", "parent": "block/block"}
    if render_type:
        m["render_type"] = render_type
    m.update({"textures": textures, "elements": els, "display": gi.BLOCK_DISPLAY})
    return m


def partial(els, particle):
    keys = sorted({f["texture"][1:] for e in els for f in e["faces"].values()})
    textures = {"particle": TEX[particle]}
    textures.update({k: TEX[k] for k in keys})
    return {"credit": "Create: Voltaic, generated by art/tools/pcb/gen_pcb_b.py", "textures": textures, "elements": els}


def part(name, f, t, tex, rect, faces=ALL, top=None):
    uv = {d: rect for d in faces}
    if top:
        uv["up"] = top
        uv["down"] = top
    return cube(name, f, t, tex, faces, uv=uv)


def power_posts(anchor_x, anchor_y, block_x=(-3, 3), block_y=(-1.5, 1.5)):
    """Red fibre block on a back face at z 15, with the red (+) and black (-) brass binding posts
    either side of the anchor, knurled caps ending at z 16."""
    x, y = anchor_x, anchor_y
    els = [cube("power_block", [x + block_x[0], y + block_y[0], 15], [x + block_x[1], y + block_y[1], 15.25], "fibre",
                ["south", "east", "west", "up", "down"])]
    for nm, px, rect in (("power_pos", x - 1.25, [0, 8, 2, 10]), ("power_neg", x + 1.25, [2, 8, 4, 10])):
        els.append(cube(f"{nm}_base", [px - 0.75, y - 0.75, 15.25], [px + 0.75, y + 0.75, 15.5], "brass",
                        ["south", "east", "west", "up", "down"]))
        els.append(part(f"{nm}_cap", [px - 0.625, y - 0.625, 15.5], [px + 0.625, y + 0.625, 16], "caps", rect,
                        ["south", "east", "west", "up", "down"]))
    return els


def ring(name, axis, lo, hi, inner, outer, tex, faces=ALL):
    """Square collar round a shaft hole along `axis` ('y' or 'z'), centred on (8, 8): four bars."""
    a, b = 8 - outer, 8 + outer
    c, d = 8 - inner, 8 + inner
    out = []
    for nm, (u0, u1, w0, w1) in (("a", (a, b, a, c)), ("b", (a, b, d, b)), ("c", (a, c, c, d)), ("d", (d, b, c, d))):
        if axis == "y":
            out.append(cube(f"{name}_{nm}", [u0, lo, w0], [u1, hi, w1], tex, faces))
        else:
            out.append(cube(f"{name}_{nm}", [u0, w0, lo], [u1, w1, hi], tex, faces))
    return out


# ----------------------------------------------------------------- process tank
TANK_FLUID = ([2, 3, 2], [14, 12, 14])
TANK_SHAFT = (8, 16, 8)
TANK_POSTS = (8, 3, 16)
STIRRER_PIVOT = [8, 8, 8]   # rotates about Y through x 8, z 8


def process_tank():
    els = []
    # cast-iron stand: four legs with pads, a ring frame under the floor
    for i, (x0, z0) in enumerate(((1.25, 1.25), (13.25, 1.25), (1.25, 13.25), (13.25, 13.25))):
        els.append(cube(f"leg_{i}", [x0, 0, z0], [x0 + 1.5, 2, z0 + 1.5], "black_iron", SIDES + ["down"], cull=["down"]))
    els.append(cube("frame_n", [2.75, 1.25, 1.5], [13.25, 2, 2.25], "black_iron", ["north", "south", "down"]))
    els.append(cube("frame_s", [2.75, 1.25, 13.75], [13.25, 2, 14.5], "black_iron", ["north", "south", "down"]))
    els.append(cube("frame_w", [1.5, 1.25, 2.75], [2.25, 2, 13.25], "black_iron", ["east", "west", "down"]))
    els.append(cube("frame_e", [13.75, 1.25, 2.75], [14.5, 2, 13.25], "black_iron", ["east", "west", "down"]))
    # oak vat, ebonite-lined: floor top at y 3, walls 1 px thick, inner faces on the fluid volume
    els.append(cube("floor", [2, 2, 2], [14, 3, 14], {"up": "lining", "down": "staves"}, ["up", "down"]))
    side = lambda inner: {d: ("lining" if d in (inner, "up") else "staves") for d in ALL}  # noqa: E731
    els.append(cube("wall_w", [1, 2, 1], [2, 13, 15], side("east"), ALL))
    els.append(cube("wall_e", [14, 2, 1], [15, 13, 15], side("west"), ALL))
    els.append(cube("wall_s", [2, 2, 14], [14, 13, 15], side("north"), ["north", "south", "up", "down"]))
    # front wall with a sight glass, x 4..12, y 5..10.5
    WX0, WX1, WY0, WY1 = 4, 12, 5, 10.5
    els.append(cube("wall_n_low", [2, 2, 1], [14, WY0, 2], side("south"), ["north", "south", "up", "down"]))
    els[-1]["faces"]["up"]["texture"] = "#staves"
    els.append(cube("wall_n_high", [2, WY1, 1], [14, 13, 2], side("south"), ["north", "south", "up", "down"]))
    els[-1]["faces"]["down"]["texture"] = "#staves"
    els.append(cube("wall_n_left", [2, WY0, 1], [WX0, WY1, 2], side("south"), ["north", "south", "east"]))
    els.append(cube("wall_n_right", [WX1, WY0, 1], [14, WY1, 2], side("south"), ["north", "south", "west"]))
    els.append(cube("sight_glass", [WX0, WY0, 1.375], [WX1, WY1, 1.625], "glass", ["north", "south"],
                    uv={"north": [2, 2, 10, 7.5], "south": [2, 2, 10, 7.5]}))
    # brass window frame, proud of the staves
    els.append(cube("glass_frame_top", [WX0 - 0.5, WY1, 0.5], [WX1 + 0.5, WY1 + 0.5, 1], "brass", ["north", "east", "west", "up", "down"]))
    els.append(cube("glass_frame_bottom", [WX0 - 0.5, WY0 - 0.5, 0.5], [WX1 + 0.5, WY0, 1], "brass", ["north", "east", "west", "up", "down"]))
    els.append(cube("glass_frame_left", [WX0 - 0.5, WY0, 0.5], [WX0, WY1, 1], "brass", ["north", "east", "west"]))
    els.append(cube("glass_frame_right", [WX1, WY0, 0.5], [WX1 + 0.5, WY1, 1], "brass", ["north", "east", "west"]))
    # iron hoops (the back one is interrupted by the heater terminal block)
    for k, (y0, y1) in enumerate(((3.5, 4.5), (11.5, 12.5))):
        els.append(cube(f"hoop{k}_n", [0.75, y0, 0.75], [15.25, y1, 1], "black_iron", ["north", "east", "west", "up", "down"]))
        els.append(cube(f"hoop{k}_w", [0.75, y0, 1], [1, y1, 15], "black_iron", ["west", "up", "down"]))
        els.append(cube(f"hoop{k}_e", [15, y0, 1], [15.25, y1, 15], "black_iron", ["east", "up", "down"]))
        if k == 0:
            els.append(cube("hoop0_s_w", [0.75, y0, 15], [5, y1, 15.25], "black_iron", ["south", "east", "west", "up", "down"]))
            els.append(cube("hoop0_s_e", [11, y0, 15], [15.25, y1, 15.25], "black_iron", ["south", "east", "west", "up", "down"]))
        else:
            els.append(cube("hoop1_s", [0.75, y0, 15], [15.25, y1, 15.25], "black_iron", ["south", "east", "west", "up", "down"]))
    # heater: terminal block and posts on the back, a copper-sheathed element along the back of the floor
    els += power_posts(TANK_POSTS[0], TANK_POSTS[1], block_y=(-1, 1.5))
    els.append(cube("heater_element", [3, 3, 12.75], [13, 4, 13.75], "copper", ["north", "east", "west", "up"]))
    els.append(cube("heater_lead_pos", [6.25, 3, 13.75], [7.25, 4, 14], "copper", ["east", "west", "up"]))
    els.append(cube("heater_lead_neg", [8.75, 3, 13.75], [9.75, 4, 14], "copper", ["east", "west", "up"]))
    # drain cock at the front, bottom right
    els.append(cube("drain_pipe", [10.25, 2.25, 0], [11.25, 3.25, 1], "brass", ["north", "east", "west", "up", "down"]))
    els.append(part("drain_handle", [9.75, 3.25, 0.25], [11.75, 3.5, 0.75], "tank_parts", [4, 0, 6, 1], ALL))
    # thermometer on the east side
    els.append(part("thermometer", [15, 5, 6.5], [15.5, 11, 8.5], "tank_parts", [0, 0, 2, 6],
                    ["east", "north", "south", "up", "down"]))
    # cast-iron bridge across the top carrying the stirrer bearing; clear 4x4 bore for the shaft
    els.append(cube("bridge_n", [1, 13, 4.5], [15, 14.5, 6], "iron", ALL))
    els.append(cube("bridge_s", [1, 13, 10], [15, 14.5, 11.5], "iron", ALL))
    els.append(cube("bridge_w", [4.5, 13, 6], [6, 14.5, 10], "iron", ["east", "west", "up", "down"]))
    els.append(cube("bridge_e", [10, 13, 6], [11.5, 14.5, 10], "iron", ["east", "west", "up", "down"]))
    els += ring("bearing", "y", 14.5, 16, 2, 3, "brass")
    return model(els, "staves", render_type="minecraft:cutout")


def stirrer():
    """Partial process_tank/stirrer: spins about Y through (8, *, 8) with the shaft."""
    els = [
        cube("rod", [7.25, 4, 7.25], [8.75, 15.75, 8.75], "steel", ALL),
        cube("hub", [6.5, 7.25, 6.5], [9.5, 8, 9.5], "brass", ALL),
        cube("paddle_x", [4, 4.5, 7.75], [12, 7.25, 8.25], "lining", ALL),
        cube("paddle_z", [7.75, 4.75, 4], [8.25, 7, 12], "lining", ALL),
    ]
    return partial(els, "steel")


# ----------------------------------------------------------------- screen printer
PRINTER_SHAFT = (8, 8, 16)
PRINTER_BOARD = ([3, 12, 3], [13, 12, 13])
SCREEN_PIVOT = [8, 13, 14.75]   # hinge axis along X
SQUEEGEE_TRAVEL = 8             # px towards +Z (the back) while the screen is down


def screen_printer():
    els = []
    # cast-iron stand
    for i, (x0, z0) in enumerate(((1, 1), (13.5, 1), (1, 13.5), (13.5, 13.5))):
        els.append(cube(f"leg_{i}", [x0, 0, z0], [x0 + 1.5, 10.5, z0 + 1.5], "black_iron", SIDES + ["down"], cull=["down"]))
    for i, x0 in enumerate((1.25, 13.75)):
        els.append(cube(f"stretcher_side_{i}", [x0, 2, 2.5], [x0 + 1, 3, 13.5], "black_iron", ["east", "west", "up", "down"]))
    els.append(cube("stretcher_front", [2.5, 2, 1.25], [13.5, 3, 2.25], "black_iron", ["north", "south", "up", "down"]))
    # gearbox under the bed, with the shaft bore from the back (x, y 6..10, z 7.75..16)
    els.append(cube("gearbox_bottom", [4, 3.5, 7], [12, 6, 15], "iron", ALL))
    els.append(cube("gearbox_top", [4, 10, 7], [12, 10.5, 15], "iron", ["north", "south", "east", "west", "down"]))
    els.append(cube("gearbox_left", [4, 6, 7], [6, 10, 15], "iron", ["north", "south", "west", "east"]))
    els.append(cube("gearbox_right", [10, 6, 7], [12, 10, 15], "iron", ["north", "south", "east", "west"]))
    els.append(cube("gearbox_front", [6, 6, 7], [10, 10, 7.75], "iron", ["north", "south"]))
    els.append(cube("gearbox_plate", [5, 4, 6.75], [11, 5.5, 7], "plate", ["north", "east", "west", "up", "down"],
                    uv={"north": [0, 3, 16, 13]}))
    els += ring("bearing", "z", 15, 16, 2, 3, "brass", ["south", "east", "west", "up", "down", "north"])
    # bed and vacuum platen
    els.append(cube("bed", [1, 10.5, 1], [15, 11.75, 15], "iron", ALL))
    els.append(cube("platen", [2.5, 11.75, 2.5], [13.5, 12, 13.5], "platen", ["north", "south", "east", "west", "up"]))
    els.append(cube("nameplate", [5, 10.75, 0.75], [11, 11.5, 1], "plate", ["north", "east", "west", "up", "down"],
                    uv={"north": [0, 3, 16, 13]}))
    # register stops at the front-left corner of the board
    els.append(cube("register_x", [2.5, 12, 2.5], [6, 12.25, 3], "brass", NO_DOWN))
    els.append(cube("register_z", [2.5, 12, 3], [3, 12.25, 6], "brass", ["east", "west", "south", "up"]))
    # hinge posts at the back (the screen's knuckles sit between them)
    for i, (x0, x1) in enumerate(((3.75, 5), (11, 12.25))):
        els.append(cube(f"hinge_post_{i}", [x0, 11.75, 14.25], [x1, 13.5, 15.25], "brass", NO_DOWN))
    return model(els, "iron")


def screen():
    """Partial screen_printer/screen: the hinged frame and its mesh, modelled down (printing)."""
    els = []
    y0, y1 = 12.25, 13.25
    els.append(cube("frame_front", [1.75, y0, 1.75], [14.25, y1, 3], "oak", ALL))
    els.append(cube("frame_back", [1.75, y0, 13], [14.25, y1, 14.25], "oak", ALL))
    els.append(cube("frame_left", [1.75, y0, 3], [3, y1, 13], "oak", ["west", "east", "up", "down"]))
    els.append(cube("frame_right", [13, y0, 3], [14.25, y1, 13], "oak", ["west", "east", "up", "down"]))
    els.append(cube("mesh", [3, 12.625, 3], [13, 12.75, 13], "mesh", ["up", "down"],
                    uv={"up": [3, 3, 13, 13], "down": [3, 13, 13, 3]}))
    for i, (x, z) in enumerate(((1.75, 1.75), (13.25, 1.75))):   # brass corner plates on the front
        els.append(cube(f"corner_{i}", [x, y1, z], [x + 1, y1 + 0.25, z + 1], "brass", NO_DOWN))
    for i, (x0, x1) in enumerate(((2.25, 3.75), (12.25, 13.75))):  # hinge knuckles round the pivot
        els.append(cube(f"knuckle_{i}", [x0, 12.5, 14.25], [x1, 13.5, 15.25], "brass", ALL))
    return partial(els, "oak")


def squeegee():
    """Partial screen_printer/squeegee: rubber blade in an oak holder riding on the frame's side bars.
    Modelled at its front rest; code moves it SQUEEGEE_TRAVEL px towards +Z, and applies the screen's
    hinge rotation on top so it lifts with the frame."""
    els = [
        cube("holder", [3, 13.5, 4], [13, 14.75, 5], "oak", ALL),
        part("blade", [3.25, 12.75, 4.25], [12.75, 13.5, 4.75], "printer_parts", [0, 0, 16, 2],
             ["north", "south", "east", "west", "down"], top=[0, 0, 16, 1]),
        cube("shoe_left", [2, 13.25, 4], [3, 14.75, 5], "brass", ALL),
        cube("shoe_right", [13, 13.25, 4], [14, 14.75, 5], "brass", ALL),
        cube("grip", [6, 14.75, 4.25], [10, 15.5, 4.75], "black_iron", NO_DOWN),
    ]
    return partial(els, "oak")


# ----------------------------------------------------------------- assembly bench
BENCH_POSTS = (12, 3, 16)
BENCH_BOARD = ([5, 11.75, 2.5], [11, 11.75, 8])


def assembly_bench():
    els = []
    for i, (x0, z0) in enumerate(((1, 1), (13.5, 1), (1, 13.5), (13.5, 13.5))):
        els.append(cube(f"leg_{i}", [x0, 0, z0], [x0 + 1.5, 10, z0 + 1.5], "black_iron", SIDES + ["down"], cull=["down"]))
    els.append(cube("shelf", [1, 2, 2.5], [15, 2.75, 13.5], "oak", ALL))
    els.append(cube("back_panel", [2.5, 1, 14], [13.5, 6, 15], "black_iron", ["north", "south", "up", "down"]))
    els += power_posts(BENCH_POSTS[0], BENCH_POSTS[1], block_x=(-2.5, 2.5))
    els.append(part("cable", [11.75, 4.5, 15], [12.25, 10, 15.5], "bench_parts", [0, 0, 1, 11],
                    ["south", "east", "west", "north"]))
    # drawer cabinet under the top, on the user's right (-X)
    els.append(cube("drawer_case", [2.5, 7.75, 1.5], [9.5, 10, 12], "oak", ["north", "east", "south", "west", "down"]))
    els.append(cube("drawer_front", [3, 8, 1.25], [9, 9.75, 1.5], "oak", ["north", "east", "west", "up", "down"]))
    els.append(cube("drawer_pull", [5.25, 8.625, 1], [6.75, 9.125, 1.25], "brass", ["north", "east", "west", "up", "down"]))
    els.append(cube("top", [0.5, 10, 0.5], [15.5, 11.25, 15.5], "bench_top", ALL,
                    uv={"north": [0, 1, 15, 2.25], "south": [0, 1, 15, 2.25], "east": [0, 0, 15, 1.25], "west": [0, 0, 15, 1.25]}))
    # component tray, back left
    els.append(cube("tray_floor", [1.5, 11.25, 9.5], [7.5, 11.5, 14.5], "tray", ["up"],
                    uv={"up": [1.5, 9.5, 7.5, 14.5]}))
    for nm, f, t in (("tray_rim_n", [1.5, 11.25, 9.25], [7.75, 12.25, 9.5]), ("tray_rim_s", [1.25, 11.25, 14.5], [7.75, 12.25, 14.75]),
                     ("tray_rim_w", [1.25, 11.25, 9.25], [1.5, 12.25, 14.5]), ("tray_rim_e", [7.5, 11.25, 9.5], [7.75, 12.25, 14.5])):
        els.append(cube(nm, f, t, "steel", NO_DOWN))
    els.append(cube("tray_div_x", [1.5, 11.5, 11.875], [7.5, 12, 12.125], "steel", NO_DOWN))
    for i, x in enumerate((3.875, 5.875)):
        els.append(cube(f"tray_div_z_{i}", [x, 11.5, 9.5], [x + 0.25, 12.125, 14.5], "steel", ["east", "west", "up"]))
    # board jig, front centre: cast-iron base and two bakelite rails with brass clips
    els.append(cube("jig_base", [4, 11.25, 2], [12, 11.5, 8.5], "black_iron", NO_DOWN))
    for i, (x0, x1) in enumerate(((4, 5), (11, 12))):
        els.append(cube(f"jig_rail_{i}", [x0, 11.5, 2], [x1, 12.5, 8.5], "bakelite", NO_DOWN))
        els.append(cube(f"jig_clip_{i}", [x0 + 0.25, 12.5, 4.75], [x1 - 0.25, 12.75, 5.75], "brass", NO_DOWN))
    # electric solder pot, back right: iron heater base, pot, rim, molten solder
    els.append(cube("pot_base", [9.75, 11.25, 9.75], [14.25, 12, 14.25], "black_iron", NO_DOWN))
    els.append(cube("pot_body", [10, 12, 10], [14, 13.25, 14], {d: ("solder" if d == "up" else "black_iron") for d in ALL},
                    NO_DOWN, uv={"up": [10, 10, 14, 14]}))
    els += [cube("pot_rim_n", [9.75, 13.25, 9.75], [14.25, 13.75, 10.5], "black_iron", NO_DOWN),
            cube("pot_rim_s", [9.75, 13.25, 13.5], [14.25, 13.75, 14.25], "black_iron", NO_DOWN),
            cube("pot_rim_w", [9.75, 13.25, 10.5], [10.5, 13.75, 13.5], "black_iron", ["west", "east", "up"]),
            cube("pot_rim_e", [13.5, 13.25, 10.5], [14.25, 13.75, 13.5], "black_iron", ["west", "east", "up"])]
    els.append(cube("pot_knob", [14.25, 11.375, 11.5], [14.75, 11.875, 12.5], "bakelite", ["east", "north", "south", "up", "down"]))
    # spool of solder wire beside the tray
    els.append(part("spool", [8.25, 11.5, 11], [9.25, 12.5, 12.5], "bench_parts", [10, 0, 12, 1], SIDES))
    els.append(part("spool_top", [8, 12.5, 10.75], [9.5, 12.75, 12.75], "bench_parts", [8, 0, 10, 1], NO_DOWN,
                    top=[8, 0, 10, 2]))
    els.append(part("spool_bottom", [8, 11.25, 10.75], [9.5, 11.5, 12.75], "bench_parts", [8, 0, 10, 1], NO_DOWN,
                    top=[8, 0, 10, 2]))
    # soldering iron in its cradle on the user's right (-X), tip to the front
    els.append(cube("cradle_base", [1.25, 11.25, 1.75], [3.75, 11.5, 8], "black_iron", NO_DOWN))
    els.append(cube("cradle_front", [1.75, 11.5, 2.75], [3.25, 12.25, 3.25], "black_iron", NO_DOWN))
    els.append(cube("cradle_back", [1.75, 11.5, 6.75], [3.25, 12.25, 7.25], "black_iron", NO_DOWN))
    els.append(part("iron_tip", [2.25, 12.25, 1], [2.75, 12.75, 3], "bench_parts", [12, 0, 13, 2], ALL))
    els.append(cube("iron_shaft", [2.125, 12.125, 3], [2.875, 12.875, 5.5], "steel", ALL))
    els.append(part("iron_handle", [1.875, 12, 5.5], [3.125, 13.25, 9], "bench_parts", [4, 0, 6, 4], ALL,
                    top=[4, 0, 5.25, 3.5]))
    return model(els, "bench_top")


# ----------------------------------------------------------------- test fixture
FIXTURE_POSTS = (8, 3, 16)
FIXTURE_BOARD = ([4, 8.75, 3.5], [12, 8.75, 11.5])
PRESS_TRAVEL = 1.5                       # px down, onto the board
LEVER_PIVOT = [8, 15.625, 13.25]           # rotates about X; front end goes down for negative angles
NEEDLE_PIVOT = [11.5, 2.5, 0.5]          # rotates about Z
DIAL = (8.5, 14.5, 1, 7)                 # x0, x1, y0, y1 of the dial face


def test_fixture(lamp_state=None):
    els = []
    els.append(cube("plinth", [0.5, 0, 0.5], [15.5, 0.75, 15.5], "black_iron", ALL, cull=["down"]))
    els.append(cube("cabinet", [1, 0.75, 1], [15, 7, 15], {"north": "iron", "south": "iron", "east": "vent", "west": "vent",
                                                            "up": "iron", "down": "iron"}, NO_DOWN))
    els += power_posts(FIXTURE_POSTS[0], FIXTURE_POSTS[1])
    # front: dial (needle is a partial), two jewel lamps under an enamel nameplate
    x0, x1, y0, y1 = DIAL
    els.append(cube("dial_case", [x0 - 0.25, y0 - 0.25, 0.75], [x1 + 0.25, y1 - 0.25 + 0.25, 1], "case",
                    ["north", "east", "west", "up", "down"]))
    els.append(cube("dial", [x0, y0, 0.5], [x1, y1 - 0.25, 0.75], "dial", ["north", "east", "west", "up", "down"],
                    uv={"north": [0, 0, 6, 5.75], "east": [0, 0, 0.25, 5.75], "west": [0, 0, 0.25, 5.75],
                        "up": [0, 0, 6, 0.25], "down": [0, 5.5, 6, 5.75]}))
    els.append(cube("nameplate", [2, 4.75, 0.75], [7.5, 6.25, 1], "plate", ["north", "east", "west", "up", "down"],
                    uv={"north": [0, 3, 16, 13]}))
    for i, (cx, rect) in enumerate(((3.5, [0, 0, 2, 2]), (6, [4, 0, 6, 2]))):
        els.append(cube(f"lamp_socket_{i}", [cx - 0.875, 2, 0.75], [cx + 0.875, 3.75, 1], "brass", ["north", "east", "west", "up", "down"]))
        jewel = part(f"lamp_{'pass' if i == 0 else 'fail'}", [cx - 0.5, 2.375, 0.25], [cx + 0.5, 3.375, 0.75], "lamps", rect,
                     ["north", "east", "west", "up", "down"])
        if lamp_state == ("pass" if i == 0 else "fail"):
            jewel["shade"] = False
            for f in jewel["faces"].values():
                f["neoforge_data"] = {"block_light": 15, "sky_light": 15}
        els.append(jewel)
    # fixture plate (bed of nails), test pins, locating pins
    els.append(cube("fixture_plate", [2, 7, 2], [14, 8, 12.5], "nails", NO_DOWN,
                    uv={"up": [2, 2, 14, 12.5], "north": [2, 1, 14, 2], "east": [2, 1, 12.5, 2], "west": [2, 1, 12.5, 2],
                        "south": [2, 1, 14, 2]}))
    for i, x in enumerate((5.75, 7.25, 8.75, 10.25)):
        for j, z in enumerate((5.25, 7.25, 9.25)):
            els.append(cube(f"pin_{i}{j}", [x, 8, z], [x + 0.5, 8.75, z + 0.5], "brass", NO_DOWN))
    els.append(cube("locator_0", [3.25, 8, 3.75], [3.75, 9.5, 4.25], "steel", NO_DOWN))
    els.append(cube("locator_1", [12.25, 8, 10.75], [12.75, 9.5, 11.25], "steel", NO_DOWN))
    # guide columns and crossbar at the back, lever lugs on top
    for i, x in enumerate((2, 13)):
        els.append(cube(f"column_{i}", [x, 7, 12.75], [x + 1, 14, 13.75], "steel", SIDES))
    els.append(cube("crossbar", [1.5, 14, 12.25], [14.5, 15.25, 14.25], "iron", ALL))
    for i, x in enumerate((6.75, 8.75)):
        els.append(cube(f"lever_lug_{i}", [x, 15.25, 12.75], [x + 0.5, 16, 13.75], "black_iron", NO_DOWN))
    extra = {"lamps": "voltaic:block/test_fixture_lamps" + (f"_{lamp_state}" if lamp_state else "")}
    return model(els, "iron", extra=extra)


def press():
    """Partial test_fixture/press: the pressure plate, its hold-down fingers, the ram and the column
    bushings. Modelled up; code moves it down by up to PRESS_TRAVEL px."""
    els = [cube("plate", [3, 12, 3], [13, 13, 12], "bakelite", ALL)]
    for i, (x, z) in enumerate(((4.25, 3.75), (11, 3.75), (4.25, 10.5), (11, 10.5))):
        els.append(cube(f"finger_{i}", [x, 10.75, z], [x + 0.75, 12, z + 0.75], "bakelite", SIDES + ["down"]))
    for i, (x0, x1) in enumerate(((1.5, 3.5), (12.5, 14.5))):
        els.append(cube(f"bushing_{i}", [x0, 11.75, 12.25], [x1, 13.25, 14.25], "brass", ALL))
    els.append(cube("arm_0", [2, 12.25, 11], [3, 12.75, 12.25], "black_iron", ["north", "up", "down", "west"]))
    els.append(cube("arm_1", [13, 12.25, 11], [14, 12.75, 12.25], "black_iron", ["north", "up", "down", "east"]))
    els.append(cube("ram", [7.25, 13, 6.75], [8.75, 15.25, 8.25], "steel", SIDES + ["up"]))
    return partial(els, "bakelite")


def lever():
    """Partial test_fixture/lever: hand lever on the crossbar, modelled raised (horizontal)."""
    els = [
        cube("hub", [7.25, 15.25, 12.75], [8.75, 16, 13.75], "black_iron", ALL),
        cube("arm", [7.5, 15.25, 2.25], [8.5, 16, 12.75], "steel", ALL),
        part("knob", [7, 14.75, 0.75], [9, 16, 2.25], "caps", [0, 8, 2, 10], ALL),
    ]
    return partial(els, "steel")


def needle():
    """Partial test_fixture/needle: dial pointer, pivot NEEDLE_PIVOT, swings about Z (0 = upright)."""
    px, py, pz = NEEDLE_PIVOT
    els = [cube("needle", [px - 0.125, py, pz - 0.125], [px + 0.125, py + 3.25, pz], "black_iron", ["north", "east", "west", "up"],
                uv={d: [0, 0, 0.25, 3.25] for d in ("north", "east", "west")} | {"up": [0, 0, 0.25, 0.125]}),
           cube("needle_hub", [px - 0.375, py - 0.375, pz - 0.25], [px + 0.375, py + 0.375, pz - 0.0625], "brass", ["north", "east", "west", "up", "down"])]
    m = partial(els, "black_iron")
    return m


# ----------------------------------------------------------------- tables
def merged(name, parts, particle, render_type=None):
    """Item model: the block with its partials at rest, all in one model."""
    els = []
    for m in parts:
        els += json.loads(json.dumps(m["elements"]))
    return model(els, particle, render_type=render_type)


MODELS = {
    "block/process_tank": process_tank(),
    "block/screen_printer": screen_printer(),
    "block/assembly_bench": assembly_bench(),
    "block/test_fixture": test_fixture(),
    "block/test_fixture_pass": test_fixture("pass"),
    "block/test_fixture_fail": test_fixture("fail"),
}
PARTIALS = {
    "block/process_tank/stirrer": stirrer(),
    "block/screen_printer/screen": screen(),
    "block/screen_printer/squeegee": squeegee(),
    "block/test_fixture/press": press(),
    "block/test_fixture/lever": lever(),
    "block/test_fixture/needle": needle(),
}
ITEM_MODELS = {
    "item/process_tank": merged("process_tank", [MODELS["block/process_tank"], PARTIALS["block/process_tank/stirrer"]],
                                "staves", "minecraft:cutout"),
    "item/screen_printer": merged("screen_printer", [MODELS["block/screen_printer"], PARTIALS["block/screen_printer/screen"],
                                                     PARTIALS["block/screen_printer/squeegee"]], "iron"),
    "item/assembly_bench": {"parent": "voltaic:block/assembly_bench"},
    "item/test_fixture": merged("test_fixture", [MODELS["block/test_fixture"], PARTIALS["block/test_fixture/press"],
                                                 PARTIALS["block/test_fixture/lever"], PARTIALS["block/test_fixture/needle"]], "iron"),
    "item/green_mask_ink": {"parent": "minecraft:item/generated", "textures": {"layer0": "voltaic:item/green_mask_ink"}},
    "item/white_legend_ink": {"parent": "minecraft:item/generated", "textures": {"layer0": "voltaic:item/white_legend_ink"}},
}
for _n in FLUIDS:
    ITEM_MODELS[f"item/{_n}_bucket"] = {"parent": "minecraft:item/generated", "textures": {"layer0": f"voltaic:item/{_n}_bucket"}}
ITEM_MODELS["item/test_fixture"]["textures"]["lamps"] = "voltaic:block/test_fixture_lamps"


# ----------------------------------------------------------------- checks
def rot(p, r, sign=1):
    if not r:
        return p
    ax = "xyz".index(r["axis"]); a = math.radians(r["angle"]) * sign; o = r["origin"]
    q = [p[k] - o[k] for k in range(3)]
    i, j = [(1, 2), (2, 0), (0, 1)][ax]
    c, s = math.cos(a), math.sin(a)
    q[i], q[j] = q[i] * c - q[j] * s, q[i] * s + q[j] * c
    return [q[k] + o[k] for k in range(3)]


def box_hits(e, lo, hi, eps=1e-6):
    """True if element e's box overlaps the open box lo..hi."""
    return all(e["from"][k] < hi[k] - eps and e["to"][k] > lo[k] + eps for k in range(3))


def check():
    problems = []
    for rel, m in list(MODELS.items()) + list(PARTIALS.items()):
        name = rel.split("/", 1)[1]
        for e in m["elements"]:
            if rel in MODELS and any(c < -1e-6 or c > 16 + 1e-6 for c in e["from"] + e["to"]):
                problems.append(f"{name}: {e['name']} leaves the block")
            if any(c < -16 or c > 32 for c in e["from"] + e["to"]):
                problems.append(f"{name}: {e['name']} outside -16..32")
            if any(e["from"][k] > e["to"][k] for k in range(3)):
                problems.append(f"{name}: {e['name']} has from > to")
            for d, f in e["faces"].items():
                if f["texture"][1:] not in m["textures"]:
                    problems.append(f"{name}: {e['name']}.{d} uses undefined texture {f['texture']}")
                if min(f["uv"]) < 0 or max(f["uv"]) > 16:
                    problems.append(f"{name}: {e['name']}.{d} uv out of range {f['uv']}")

    def posts(mname, anchor):
        by = {e["name"]: e for e in MODELS[mname]["elements"]}
        pos, neg = by["power_pos_cap"], by["power_neg_cap"]
        cx = lambda e, k: (e["from"][k] + e["to"][k]) / 2  # noqa: E731
        if abs((cx(pos, 0) + cx(neg, 0)) / 2 - anchor[0]) > 1e-6 or abs(cx(pos, 1) - anchor[1]) > 1e-6 \
                or abs(pos["to"][2] - 16) > 1e-6 or abs(neg["to"][2] - 16) > 1e-6 or cx(pos, 0) > cx(neg, 0):
            problems.append(f"{mname}: power posts not centred on {anchor}")
    posts("block/process_tank", TANK_POSTS)
    posts("block/assembly_bench", BENCH_POSTS)
    for v in ("", "_pass", "_fail"):
        posts("block/test_fixture" + v, FIXTURE_POSTS)

    # process tank: fluid volume open (nothing static inside but the heater element on the floor),
    # vertical shaft bore x, z 6..10 clear for y 8..16, stirrer clear of everything static when spun
    tank = MODELS["block/process_tank"]["elements"]
    lo, hi = TANK_FLUID
    for e in tank:
        if box_hits(e, lo, hi) and not e["name"].startswith("heater_"):
            problems.append(f"process_tank: {e['name']} intrudes into the fluid volume")
        if box_hits(e, [6, 8, 6], [10, 16, 10]):
            problems.append(f"process_tank: {e['name']} blocks the shaft bore")
    for e in PARTIALS["block/process_tank/stirrer"]["elements"]:
        corners_ = [[x, y, z] for x in (e["from"][0], e["to"][0]) for y in (e["from"][1], e["to"][1]) for z in (e["from"][2], e["to"][2])]
        rmax = max(math.hypot(p[0] - 8, p[2] - 8) for p in corners_)
        ylo, yhi = e["from"][1], e["to"][1]
        for s in tank:
            if s["to"][1] <= ylo or s["from"][1] >= yhi:
                continue
            # nearest point of the static box to the axis, in the xz plane
            nx = min(max(8, s["from"][0]), s["to"][0]); nz = min(max(8, s["from"][2]), s["to"][2])
            if math.hypot(nx - 8, nz - 8) < rmax - 1e-6:
                problems.append(f"process_tank: stirrer {e['name']} sweeps into {s['name']}")
    # the window shows the fluid: glass in the front wall, fluid front face behind it
    # screen printer: half-shaft bore x, y 6..10, z 8..16 clear; board area clear above the platen
    pr = MODELS["block/screen_printer"]["elements"]
    for e in pr:
        if box_hits(e, [6, 6, 8], [10, 10, 16]):
            problems.append(f"screen_printer: {e['name']} blocks the shaft bore")
        if box_hits(e, [3, 12, 3], [13, 13, 13]):
            problems.append(f"screen_printer: {e['name']} sits on the board area")
    by = {e["name"]: e for e in pr}
    if by["platen"]["to"][1] != PRINTER_BOARD[0][1]:
        problems.append("screen_printer: platen top is not the board height")
    scr = {e["name"]: e for e in PARTIALS["block/screen_printer/screen"]["elements"]}
    if not (scr["mesh"]["from"][0] <= 3 and scr["mesh"]["to"][0] >= 13 and scr["mesh"]["from"][1] >= 12.5):
        problems.append("screen_printer: mesh does not cover the board or clear a 0.5 px board")
    sq = {e["name"]: e for e in PARTIALS["block/screen_printer/squeegee"]["elements"]}
    if abs(sq["blade"]["from"][1] - scr["mesh"]["to"][1]) > 1e-6:
        problems.append("screen_printer: squeegee blade does not ride on the mesh")
    if sq["blade"]["to"][2] + SQUEEGEE_TRAVEL > scr["frame_back"]["from"][2] + 1e-6:
        problems.append("screen_printer: squeegee travel runs into the back of the frame")
    if abs(sq["shoe_left"]["from"][1] - scr["frame_left"]["to"][1]) > 1e-6:
        problems.append("screen_printer: squeegee shoes do not ride on the frame")
    # hinge: knuckles centred on the pivot, and the screen clears the static model when lifted
    for k in ("knuckle_0", "knuckle_1"):
        e = scr[k]
        c = [(e["from"][i] + e["to"][i]) / 2 for i in (1, 2)]
        if abs(c[0] - SCREEN_PIVOT[1]) > 1e-6 or abs(c[1] - SCREEN_PIVOT[2]) > 1e-6:
            problems.append(f"screen_printer: {k} not centred on the hinge pivot")
    for ang in range(5, 80, 5):
        r = {"axis": "x", "angle": ang, "origin": SCREEN_PIVOT}
        for e in PARTIALS["block/screen_printer/screen"]["elements"]:
            if e["name"].startswith("knuckle"):
                continue
            pts = [rot([x, y, z], r) for x in (e["from"][0], e["to"][0]) for y in (e["from"][1], e["to"][1])
                   for z in (e["from"][2], e["to"][2])]
            for s in pr:
                if any(all(s["from"][k] + 0.05 < p[k] < s["to"][k] - 0.05 for k in range(3)) for p in pts):
                    problems.append(f"screen_printer: {e['name']} hits {s['name']} at {ang} deg")
    # assembly bench: board area in the jig clear
    for e in MODELS["block/assembly_bench"]["elements"]:
        if box_hits(e, [5, 11.75, 2.5], [11, 12.5, 8]):
            problems.append(f"assembly_bench: {e['name']} sits on the board area")
    # test fixture: board area clear, fingers land on the board top after PRESS_TRAVEL, lever clears ram
    fx = MODELS["block/test_fixture"]["elements"]
    blo, bhi = FIXTURE_BOARD
    for e in fx:
        if box_hits(e, [blo[0], blo[1], blo[2]], [bhi[0], blo[1] + 0.5, bhi[2]]):
            problems.append(f"test_fixture: {e['name']} sits in the board volume")
    pins = [e for e in fx if e["name"].startswith("pin_")]
    if any(abs(p["to"][1] - blo[1]) > 1e-6 for p in pins):
        problems.append("test_fixture: pin tips are not at the board's underside")
    pe = {e["name"]: e for e in PARTIALS["block/test_fixture/press"]["elements"]}
    for i in range(4):
        f = pe[f"finger_{i}"]
        if abs(f["from"][1] - PRESS_TRAVEL - (blo[1] + 0.5)) > 1e-6:
            problems.append(f"test_fixture: finger_{i} does not reach the board top")
        if not (blo[0] <= f["from"][0] and f["to"][0] <= bhi[0] and blo[2] <= f["from"][2] and f["to"][2] <= bhi[2]):
            problems.append(f"test_fixture: finger_{i} misses the board")
    for e in PARTIALS["block/test_fixture/press"]["elements"]:
        moved = dict(e, **{"from": [e["from"][0], e["from"][1] - PRESS_TRAVEL, e["from"][2]],
                          "to": [e["to"][0], e["to"][1] - PRESS_TRAVEL, e["to"][2]]})
        for s in fx:
            if s["name"].startswith("column_") and e["name"].startswith("bushing"):
                continue
            if box_hits(moved, s["from"], s["to"], 0.01):
                problems.append(f"test_fixture: press {e['name']} hits {s['name']} when down")
    ram = pe["ram"]
    arm = {e["name"]: e for e in PARTIALS["block/test_fixture/lever"]["elements"]}["arm"]
    if abs(ram["to"][1] - arm["from"][1]) > 1e-6:
        problems.append("test_fixture: ram does not touch the lever arm")
    zc = (ram["from"][2] + ram["to"][2]) / 2
    ang = math.degrees(math.asin(PRESS_TRAVEL / (LEVER_PIVOT[2] - zc)))
    print(f"test_fixture: lever angle for full press travel = {ang:.1f} deg (about X, front end down)")
    nd = PARTIALS["block/test_fixture/needle"]["elements"][0]
    x0, x1, y0, y1 = DIAL
    if not (x0 < NEEDLE_PIVOT[0] < x1 and y0 < NEEDLE_PIVOT[1] < y1 and nd["to"][1] <= y1):
        problems.append("test_fixture: needle off the dial")
    for p in problems:
        print("PROBLEM", p)
    return problems


# ----------------------------------------------------------------- previews (render checks only)
PREVIEW = os.path.join(HERE, "preview")


def write_previews():
    """Preview-only models (not game assets): each fluid as the volume the tank renderer fills, two
    thirds full, with the first frame of its still texture; and contact sheets of the fluid textures,
    buckets and ink tins in art/renders/."""
    os.makedirs(PREVIEW, exist_ok=True)
    lo, hi = TANK_FLUID
    for n in FLUIDS:
        top = lo[1] + (hi[1] - lo[1]) * 2 / 3
        m = {"render_type": "minecraft:translucent", "textures": {"f": f"voltaic:block/fluid/{n}_still"},
             "elements": [cube("fluid", lo, [hi[0], top, hi[2]], "f", ALL,
                               uv={d: [0, 0, 16, 0.5] for d in ALL})]}
        with open(os.path.join(PREVIEW, f"fluid_{n}.json"), "w") as fh:
            json.dump(m, fh, indent=1)
    # fluid sheet: per fluid, still frames 0 / 8 / 16 / 24 and flow frame 0, over a checker so alpha shows
    S = 8
    sheet = Image.new("RGBA", ((16 * 4 + 32 + 10 * 5) * S // 2, len(FLUIDS) * (32 + 8) * S // 2), hexc("#8a8f94"))
    for row, n in enumerate(FLUIDS):
        y = row * (32 + 8) * S // 2
        still = TEXTURES[f"block/fluid/{n}_still"]
        flow = TEXTURES[f"block/fluid/{n}_flow"]
        tiles = [still.crop((0, f * 16, 16, f * 16 + 16)) for f in (0, 8, 16, 24)] + [flow.crop((0, 0, 32, 32))]
        x = 0
        for t in tiles:
            w, h = t.size
            bg = Image.new("RGBA", (w, h))
            for v in range(h):
                for u in range(w):
                    bg.putpixel((u, v), hexc("#ffffff" if (u // 4 + v // 4) % 2 else "#2b2b2b"))
            bg.alpha_composite(t)
            big = bg.resize((w * S // 2, h * S // 2), Image.NEAREST)
            sheet.paste(big, (x, y))
            x += (w + 10) * S // 2
    sheet.save(os.path.join(ART, "renders", "pcb_b-fluids.png"))
    items = ["developer_bucket", "etchant_bucket", "stripper_bucket", "spent_etchant_bucket", "green_mask_ink", "white_legend_ink"]
    sheet = Image.new("RGBA", (len(items) * 20 * 8, 20 * 8 + 20 * 2), hexc("#8a8f94"))
    for i, n in enumerate(items):
        t = TEXTURES["item/" + n]
        sheet.alpha_composite(t.resize((128, 128), Image.NEAREST), (i * 160 + 16, 16))
        sheet.alpha_composite(t.resize((32, 32), Image.NEAREST), (i * 160 + 64, 152))
    sheet.save(os.path.join(ART, "renders", "pcb_b-items.png"))


# ----------------------------------------------------------------- output
MCMETA = {"still": {"animation": {"frametime": 3, "interpolate": True}},
          "flow": {"animation": {"frametime": 2}}}


def main():
    for rel, im in TEXTURES.items():
        p = os.path.join(ASSETS, "textures", rel + ".png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        im.save(p)
        if rel.startswith("block/fluid/"):
            with open(p + ".mcmeta", "w") as fh:
                json.dump(MCMETA["still" if rel.endswith("_still") else "flow"], fh, indent=2)
                fh.write("\n")
    gi.TEXTURES.clear()
    gi.TEXTURES.update({k: v for k, v in TEXTURES.items() if not k.startswith("block/fluid/")})
    for rel in SHARED:
        gi.TEXTURES[rel] = Image.open(os.path.join(ASSETS, "textures", rel + ".png")).convert("RGBA")
    for rel, m in list(MODELS.items()) + list(PARTIALS.items()) + list(ITEM_MODELS.items()):
        p = os.path.join(ASSETS, "models", rel + ".json")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
    for rel, m in list(MODELS.items()) + list(PARTIALS.items()):
        bb_name = rel.split("/", 1)[1].replace("/", "_")
        with open(os.path.join(ART, bb_name + ".bbmodel"), "w") as fh:
            json.dump(gen_pcb.bbmodel(bb_name, m), fh)
    write_previews()
    print("wrote", len(TEXTURES), "textures,", len(MODELS), "block models,", len(PARTIALS), "partials and",
          len(ITEM_MODELS), "item models")
    return 1 if check() else 0


if __name__ == "__main__":
    sys.exit(main())
