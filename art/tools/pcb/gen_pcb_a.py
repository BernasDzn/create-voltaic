#!/usr/bin/env python3
"""Generates the PCB fabrication line art, batch A: the CNC router (with its gantry, spindle and
shaft-stub partials), the laminator (with two roller partials), the UV exposure unit (closed,
open, lit), the creative PCB table, and the photomask / acetate film / photoresist roll items.

Writes Java block/item model JSON, 16 px textures and Blockbench .bbmodel sources (textures
embedded), then checks its own geometry: everything inside the block, the binding posts centred
on the cable anchors the code uses, the shaft openings clear, the CNC bed flat at y 9 with the
board volume above it empty, the gantry and spindle free over their whole travel, and the
laminator rollers never touching each other or the frame at any angle.

Every block faces NORTH (front towards the placer); code rotates for the other facings.
"Back" is the south face, z = 16.

  cnc_router:          shaft (8, 8, 16) on the back. Board drawn by a renderer on the bed,
                       x 3..13, z 3..13, resting on y 9.
  laminator:           shaft (8, 8, 16) on the back, power posts (12, 3, 16).
  uv_exposure_unit:    power posts (8, 3, 16).

Run from the repo root:  python3 art/tools/pcb/gen_pcb_a.py
"""
import copy, json, math, os, random, sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
import gen_instruments as gi  # noqa: E402
from gen_instruments import cube, hexc, ramp, BRASS, CREAM  # noqa: E402
import gen_pcb as gp  # noqa: E402
from gen_pcb import PHENOLIC, COPPER, SLOT, outline  # noqa: E402

ASSETS, ART = gi.ASSETS, gi.ART
ALL = gi.DIRS
NO_DOWN = ["north", "east", "south", "west", "up"]

# ----------------------------------------------------------------- palettes
MACHINED = ["#1a1d20", "#24282c", "#2f3438", "#3b4146", "#495055", "#585f65", "#6a7278", "#7f878d"]
STEEL = ["#2a2e33", "#3d434a", "#545b63", "#6e767e", "#8b939a", "#aab1b7", "#cdd3d8", "#eef2f5"]
FILM = ["#0b2624", "#103936", "#164d48", "#1d635c", "#267a71", "#349389", "#4fada2", "#7ccabf"]
CARD_TAN = ["#6b5235", "#8a6c48", "#a78a5e", "#c2a576"]
LILAC = ["#3d3450", "#5a4d77", "#7c6aa3", "#a08ccb", "#c3b4e6", "#e2d8f7"]
VIOLET_ON = ["#4a2a8a", "#6b3fd0", "#9466ff", "#b996ff", "#dcc8ff", "#f6efff"]
PURPLE = ["#120a1c", "#1c0f2b", "#28163d", "#361f52", "#452868", "#55327f", "#673e96"]
GOLD = ["#5a3a08", "#86590d", "#b07c12", "#d39f22", "#ecc03c", "#f8dc6c", "#fff2b0"]
PURPLE_WOOD = ["#25132b", "#33193b", "#41204b", "#50295c", "#5f326d", "#6f3c7e"]


def lum(px):
    r, g, b = px[:3]
    return (r * 0.3 + g * 0.59 + b * 0.11) / 255


def recolour(path, pal, gain=1.0, bias=0.0):
    """A shared texture re-mapped by luminance onto another palette (keeps its structure)."""
    src = Image.open(os.path.join(ASSETS, "textures", path + ".png")).convert("RGBA")
    lo = min(lum(src.getpixel((u, v))) for u in range(16) for v in range(16))
    hi = max(lum(src.getpixel((u, v))) for u in range(16) for v in range(16))
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            p = src.getpixel((u, v))
            t = (lum(p) - lo) / max(1e-6, hi - lo)
            im.putpixel((u, v), ramp(pal, t * gain + bias)[:3] + (p[3],))
    return im


# ----------------------------------------------------------------- textures
def tex_bed():
    """Machined cast-iron table with three T-slots running along Z (columns u 5, 8, 11).
    The plate's sides use rows 7..8, so the slots show as notches on its edges."""
    rnd = random.Random(201)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.55 + rnd.uniform(-0.06, 0.06) + (0.05 if (u + v * 3) % 7 == 0 else 0)  # fly-cut marks
            im.putpixel((u, v), ramp(MACHINED, t))
    for u in (5, 8, 11):
        for v in range(16):
            im.putpixel((u, v), hexc("#15181b"))
            im.putpixel((u - 1, v), ramp(MACHINED, 0.68 + rnd.uniform(-0.03, 0.03)))  # bright slot lip
            im.putpixel((u + 1, v), ramp(MACHINED, 0.45))
    return im


def tex_roller():
    """Polished steel roller: rows 0..5 are the barrel shading across its width (bright band in
    the middle, so a square section still reads round), rows 8..13 the end cap with a boss."""
    rnd = random.Random(202)
    im = Image.new("RGBA", (16, 16), hexc("#1a1c1f"))
    shade = [0.3, 0.55, 0.85, 0.97, 0.7, 0.42]
    for v, t in enumerate(shade):
        for u in range(16):
            tt = t + rnd.uniform(-0.03, 0.03) - (0.08 if u % 5 == 0 else 0)
            im.putpixel((u, v), ramp(STEEL, tt))
    for v in range(8, 14):
        for u in range(0, 6):
            d = max(abs(u - 2.5), abs(v - 10.5))
            t = 0.35 if d > 2 else 0.6 if d > 1 else 0.9
            im.putpixel((u, v), ramp(STEEL, t + rnd.uniform(-0.03, 0.03)))
    return im


def tex_film():
    """Photoresist dry film (blue-green). Rows 0..7: the roll's wound surface along its length,
    with layer lines; rows 8..15 (u 0..8): the roll end, concentric layers on a card core."""
    rnd = random.Random(203)
    im = Image.new("RGBA", (16, 16), hexc("#000000"))
    rows = [0.35, 0.55, 0.72, 0.88, 0.8, 0.62, 0.45, 0.3]
    for v, t in enumerate(rows):
        for u in range(16):
            im.putpixel((u, v), ramp(FILM, t + rnd.uniform(-0.04, 0.04)))
    for u in range(16):           # a faint edge of the wrapped sheet
        im.putpixel((u, 5), ramp(FILM, 0.5))
    cx, cy = 3.5, 11.5
    for v in range(8, 16):
        for u in range(0, 8):
            r = math.hypot(u + 0.0 - cx, v + 0.0 - cy)
            if r < 1.0:
                c = hexc("#1b1510")                              # hollow core
            elif r < 1.9:
                c = ramp(CARD_TAN, 0.55 + rnd.uniform(-0.1, 0.1))  # card core tube
            else:
                c = ramp(FILM, (0.62 if int(r * 2) % 2 else 0.45) + rnd.uniform(-0.04, 0.04))
            im.putpixel((u, v), c)
    # flat sheet colour (unrolled film), u 8..16 rows 8..15
    for v in range(8, 16):
        for u in range(8, 16):
            im.putpixel((u, v), ramp(FILM, 0.68 + rnd.uniform(-0.04, 0.04) + (0.12 if u - v == -2 else 0)))
    return im


def tex_machine_parts():
    """Atlas: timer dial (u0..4 v0..4), thermometer dial (u4..8 v0..4), drill bit (u8..9 v0..4),
    collet knurl (u9..12 v0..4), dark bore (u12..16 v0..4), spindle motor side with cooling fins
    (u0..8 v8..16), motor top (u8..12 v8..12), red handle (u12..14 v8..10)."""
    rnd = random.Random(204)
    im = Image.new("RGBA", (16, 16), hexc("#101214"))
    # small round cream dials: shaded corners, a black needle and a red mark
    for u0, mark in ((0, "timer"), (4, "thermo")):
        for v in range(4):
            for u in range(4):
                corner = (u in (0, 3)) and (v in (0, 3))
                im.putpixel((u0 + u, v), hexc(CREAM["deep"]) if corner else hexc(CREAM["base"] if v < 2 else CREAM["shade"]))
        if mark == "timer":
            im.putpixel((u0 + 2, 1), hexc("#1a1a1a")); im.putpixel((u0 + 1, 2), hexc("#a8322a"))
        else:
            im.putpixel((u0 + 1, 1), hexc("#1a1a1a")); im.putpixel((u0 + 2, 2), hexc("#a8322a"))
    # drill bit: bright steel with a darker flute spiral
    for v in range(4):
        im.putpixel((8, v), ramp(STEEL, 0.85 if v % 2 else 0.5))
    # collet knurl (brass)
    for v in range(4):
        for u in range(9, 12):
            im.putpixel((u, v), ramp(BRASS, 0.75 if (u + v) % 2 else 0.5))
    for v in range(4):
        for u in range(12, 16):
            im.putpixel((u, v), ramp(SLOT, 0.3 + rnd.uniform(-0.1, 0.1)))
    # motor side: black enamel with horizontal fins, a brass maker's band
    for v in range(8, 16):
        for u in range(8):
            t = 0.2 if v % 2 == 0 else 0.55
            im.putpixel((u, v), ramp(MACHINED, t + rnd.uniform(-0.04, 0.04)))
    for u in range(8):
        im.putpixel((u, 12), ramp(BRASS, 0.7 + rnd.uniform(-0.05, 0.05)))
    for v in range(8, 12):
        for u in range(8, 12):
            edge = u in (8, 11) or v in (8, 11)
            im.putpixel((u, v), ramp(MACHINED, 0.5 if edge else 0.25 if (u + v) % 2 else 0.35))
    for v in range(8, 10):
        for u in range(12, 14):
            im.putpixel((u, v), hexc("#b23026" if (u + v) % 2 else "#8a1f18"))
    return im


def tex_uv(on):
    """UV exposure unit atlas. Row 0: mercury lamp tube (electrodes at both ends); u0..2 v2..4:
    pilot jewel; u2..14 v4..16: the polished reflector under the lamps (troughs along X).
    The lit version is a violet-white tube, a lit jewel and a violet wash on the reflector."""
    rnd = random.Random(205)
    im = Image.new("RGBA", (16, 16), hexc("#101014"))
    pal = VIOLET_ON if on else LILAC
    for u in range(16):
        end = u < 1 or u > 14
        im.putpixel((u, 0), hexc("#4a4552") if end else ramp(pal, (0.9 if on else 0.62) + rnd.uniform(-0.04, 0.04)))
        im.putpixel((u, 1), hexc("#3a3542") if end else ramp(pal, (0.75 if on else 0.45) + rnd.uniform(-0.04, 0.04)))
    for v in range(2, 4):
        for u in range(2):
            im.putpixel((u, v), ramp(pal, (0.85 if on else 0.3) + (0.1 if (u + v) % 2 else 0)))
    for v in range(4, 16):
        for u in range(2, 14):
            trough = (v - 4) % 6               # lamps sit over troughs every 6 px of z
            t = [0.85, 0.65, 0.45, 0.35, 0.45, 0.65][trough] + rnd.uniform(-0.03, 0.03)
            if on:
                c = ramp(VIOLET_ON, 0.25 + t * 0.55)
            else:
                c = ramp(STEEL, 0.35 + t * 0.5)
            im.putpixel((u, v), c)
    return im


def tex_creative_paper():
    """A finished board layout on the creative table: green-brown laminate, copper traces, gold
    pads and fingers (shows on u 6.5..14.5, v 3..12.5, like the drafting table's paper)."""
    rnd = random.Random(206)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            im.putpixel((u, v), ramp(PHENOLIC, 0.5 + rnd.uniform(-0.05, 0.05)))
    traces = ([(u, 5) for u in range(7, 14)] + [(u, 10) for u in range(7, 14)] + [(7, v) for v in range(5, 11)]
              + [(10, v) for v in range(5, 9)] + [(13, v) for v in range(6, 10)] + [(11, 8), (12, 8)])
    for p in traces:
        im.putpixel(p, ramp(COPPER, 0.55 + rnd.uniform(-0.05, 0.05)))
    for p in ((7, 5), (13, 5), (10, 8), (13, 10), (7, 10)):
        im.putpixel(p, ramp(GOLD, 0.8))
    for u in range(8, 14, 2):
        im.putpixel((u, 12), ramp(GOLD, 0.9))
    for p in ((9, 7), (11, 6), (12, 9)):     # white legend marks
        im.putpixel(p, hexc("#e6e2d4"))
    return im


def tex_creative_tray():
    """The tray holds a stack of finished boards instead of etchant (uv 1..5 x 4..15)."""
    rnd = random.Random(207)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            im.putpixel((u, v), ramp(PHENOLIC, 0.55 + rnd.uniform(-0.05, 0.05)))
    for v in range(5, 15):
        im.putpixel((2, v), ramp(COPPER, 0.6)); im.putpixel((4, v), ramp(COPPER, 0.5))
    for v in (6, 9, 12):
        im.putpixel((3, v), ramp(GOLD, 0.85))
    for u in range(1, 5):
        im.putpixel((u, 14), ramp(GOLD, 0.95 if u % 2 else 0.7))
    return im


# ----------------------------------------------------------------- item textures
PHOTOMASK = [
    "................",
    "................",
    "..eeeeeeeeeeee..",
    "..ekkkkkkkkkkr..",
    "..ekpcccccpkke..",
    "..ekkkkkkkckke..",
    "..ekpkpkpkckke..",
    "..ekckkkkkckke..",
    "..ekckkkkkckke..",
    "..ekpkpkpkpkke..",
    "..ekckkkckkkke..",
    "..ekcccccpkkke..",
    "..erkkkkkkkkke..",
    "..eeeeeeeeeeee..",
    "................",
    "................",
]


def item_photomask():
    """Developed photomask: black film with the circuit left clear (pale, partly see-through):
    an IC footprint, traces and pads, two registration marks in opposite corners."""
    rnd = random.Random(210)
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for v, row in enumerate(PHOTOMASK):
        for u, ch in enumerate(row):
            if ch == "k":
                im.putpixel((u, v), ramp(["#0b0c0f", "#121419", "#1a1d24"], 0.5 + rnd.uniform(-0.3, 0.3)))
            elif ch == "e":
                im.putpixel((u, v), ramp(["#1d2129", "#2a2f39"], 0.5 + rnd.uniform(-0.5, 0.5)))
            elif ch == "c":
                im.putpixel((u, v), (196, 220, 232, 150))
            elif ch == "p":
                im.putpixel((u, v), (236, 248, 252, 200))
            elif ch == "r":
                im.putpixel((u, v), (226, 140, 120, 220))   # red registration dots
    return outline(im, (34, 38, 46, 255))


def item_acetate():
    """A clear acetate sheet: barely-there fill, a grey rim, a diagonal glare and a curled corner."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for v in range(2, 14):
        for u in range(2, 14):
            if u + (13 - v) > 22:     # curled-up corner at the top right
                continue
            im.putpixel((u, v), (214, 230, 236, 70))
    for v in range(2, 14):
        for u in range(2, 14):
            d = u - (13 - v)
            if d in (-3, -2) and im.getpixel((u, v))[3]:
                im.putpixel((u, v), (255, 255, 255, 190 if d == -3 else 120))
    for p in ((12, 3), (13, 4), (12, 4), (11, 3), (13, 5)):   # the curl
        im.putpixel(p, (236, 244, 247, 200))
    return outline(im, (140, 164, 175, 230))


def item_photoresist_roll():
    """A roll of blue-green dry film lying on its side: the wound body, its end showing the layers
    round a card core."""
    rnd = random.Random(212)
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    shade = [0.45, 0.62, 0.8, 0.95, 0.85, 0.66, 0.5, 0.36]
    for v in range(4, 12):
        for u in range(6, 14):
            if u == 13 and v in (4, 11):
                continue                    # rounded far end
            im.putpixel((u, v), ramp(FILM, shade[v - 4] + rnd.uniform(-0.03, 0.03)))
    for v in range(4, 12):                  # loose edge of the wound sheet
        im.putpixel((10, v), ramp(FILM, shade[v - 4] - 0.12))
    cx, cy, rx, ry = 6.0, 8.0, 2.6, 4.0
    for v in range(3, 13):
        for u in range(2, 10):
            dx, dy = (u + 0.5 - cx) / rx, (v + 0.5 - cy) / ry
            r = math.hypot(dx, dy)
            if r > 1:
                continue
            if r < 0.24:
                c = hexc("#1b1510")
            elif r < 0.5:
                c = ramp(CARD_TAN, 0.75 - dy * 0.2)
            elif r > 0.85:
                c = ramp(FILM, 0.9)
            else:
                c = ramp(FILM, 0.72 if int(r * 8) % 2 else 0.6)
            im.putpixel((u, v), c)
    return outline(im, hexc("#06120f"))


TEXTURES = {
    "block/pcb_bed": tex_bed(),
    "block/pcb_roller": tex_roller(),
    "block/pcb_film": tex_film(),
    "block/pcb_machine_parts": tex_machine_parts(),
    "block/pcb_uv": tex_uv(False),
    "block/pcb_uv_on": tex_uv(True),
    "block/pcb_creative_iron": recolour("block/heater_iron", PURPLE, 0.85, 0.08),
    "block/pcb_creative_gold": recolour("block/gauge_brass", GOLD, 0.8, 0.18),
    "block/pcb_creative_board": recolour("block/pcb_board_oak", PURPLE_WOOD, 0.9, 0.05),
    "block/pcb_creative_paper": tex_creative_paper(),
    "block/pcb_creative_tray": tex_creative_tray(),
    "item/photomask": item_photomask(),
    "item/acetate_film": item_acetate(),
    "item/photoresist_roll": item_photoresist_roll(),
}
SHARED = ["block/circuit_breaker_iron", "block/heater_iron", "block/gauge_brass", "block/control_bakelite",
          "block/control_fibre", "block/control_plate", "block/control_steel", "block/control_glass",
          "block/pcb_iron_vent", "block/pcb_parts", "block/pcb_paper", "block/pcb_board_oak", "block/pcb_etchant",
          "block/knife_switch_copper"]

TEX = dict(gp.TEX)
TEX.update({
    "bed": "voltaic:block/pcb_bed",
    "roller": "voltaic:block/pcb_roller",
    "film": "voltaic:block/pcb_film",
    "mparts": "voltaic:block/pcb_machine_parts",
    "uv": "voltaic:block/pcb_uv",
    "glass": "voltaic:block/control_glass",
})


def model(els, particle, render_type=None, credit="gen_pcb_a.py"):
    keys = sorted({f["texture"][1:] for e in els for f in e["faces"].values()})
    textures = {"particle": TEX[particle]}
    textures.update({k: TEX[k] for k in keys})
    m = {"credit": f"Create: Voltaic, generated by art/tools/pcb/{credit}", "parent": "block/block"}
    if render_type:
        m["render_type"] = render_type
    m.update({"textures": textures, "elements": els, "display": gi.BLOCK_DISPLAY})
    return m


def part(name, f, t, rect, faces=ALL, tex="mparts", top=None):
    uv = {d: rect for d in faces}
    if top:
        uv["up"] = top
        uv["down"] = top
    return cube(name, f, t, tex, faces, uv=uv)


def back_posts(prefix, x, y, base_z, holder=None):
    """A red (+) and a black (-) brass binding post either side of the anchor (x, y, 16):
    posts at x - 1.25 and x + 1.25, caps ending flush with the back face. holder = (x0, x1, y0, y1)
    of the red fibre insulating block they stand on, whose back face is at base_z."""
    els = []
    if holder:
        x0, x1, y0, y1 = holder
        els.append(cube(f"{prefix}_block", [x0, y0, base_z - 0.25], [x1, y1, base_z], "fibre",
                        ["south", "east", "west", "up", "down"]))
    for sign, (dx, cap) in (("pos", (-1.25, [0, 8, 2, 10])), ("neg", (1.25, [2, 8, 4, 10]))):
        px = x + dx
        els.append(cube(f"{prefix}_{sign}_base", [px - 0.75, y - 0.75, base_z], [px + 0.75, y + 0.75, base_z + 0.25],
                        "brass", ["south", "east", "west", "up", "down"]))
        els.append(part(f"{prefix}_{sign}_cap", [px - 0.625, y - 0.625, base_z + 0.25], [px + 0.625, y + 0.625, 16], cap,
                        ["south", "east", "west", "up", "down"], tex="parts"))
    return els


def ring(prefix, cx, cy, z0, z1, inner, outer, tex, faces_out, inner_tex=None, chamfer=True):
    """A square frame with a square opening `inner` wide centred on (cx, cy), between z0 and z1,
    plus small corner fillets so the opening reads round. faces_out: the outward faces to emit
    besides the ones lining the opening."""
    hi, ho = inner / 2, outer / 2
    it = inner_tex or tex
    els = [
        cube(f"{prefix}_top", [cx - ho, cy + hi, z0], [cx + ho, cy + ho, z1], {**{d: tex for d in ALL}, "down": it},
             list(dict.fromkeys(faces_out + ["down", "east", "west"]))),
        cube(f"{prefix}_bottom", [cx - ho, cy - ho, z0], [cx + ho, cy - hi, z1], {**{d: tex for d in ALL}, "up": it},
             list(dict.fromkeys(faces_out + ["up", "east", "west"]))),
        cube(f"{prefix}_left", [cx - ho, cy - hi, z0], [cx - hi, cy + hi, z1], {**{d: tex for d in ALL}, "east": it},
             [d for d in faces_out if d not in ("up", "down")] + ["east", "west"]),
        cube(f"{prefix}_right", [cx + hi, cy - hi, z0], [cx + ho, cy + hi, z1], {**{d: tex for d in ALL}, "west": it},
             [d for d in faces_out if d not in ("up", "down")] + ["east", "west"]),
    ]
    if chamfer:
        c = 0.5
        for i, (sx, sy) in enumerate(((-1, -1), (1, -1), (-1, 1), (1, 1))):
            x0 = cx - hi if sx < 0 else cx + hi - c
            y0 = cy - hi if sy < 0 else cy + hi - c
            fs = [d for d in faces_out if d in ("north", "south")] + ["east" if sx < 0 else "west", "up" if sy < 0 else "down"]
            els.append(cube(f"{prefix}_fillet_{i}", [x0, y0, z0], [x0 + c, y0 + c, z1], tex, fs))
    return els


def axis_box(name, f, t, tex, length_rect, end_rect, half, ends=("north", "south")):
    """A box running along Z textured like a barrel: the four long faces take `length_rect`
    (length along u, width along v), the ends take `end_rect`."""
    uv = {"east": length_rect, "west": length_rect, "up": length_rect, "down": length_rect}
    for d in ends:
        uv[d] = end_rect
    e = cube(name, f, t, tex, ["east", "west", "up", "down"] + list(ends), uv=uv)
    for d in ("up", "down"):
        e["faces"][d]["rotation"] = 90
    return e


# ----------------------------------------------------------------- CNC router
BED = {"x": (3, 13), "z": (3, 13), "y": 9}
SHAFT = (8, 8, 16)
CNC_TRAVEL = 4.5          # spindle travel either side of centre in X and Z (bit centre stays over the board)
OPEN = 5                  # shaft openings are 5 x 5 px, Create's 4 x 4 shaft runs through with 0.5 px clearance


def cnc_router():
    els = []
    els.append(cube("plinth", [0.5, 0, 0.5], [15.5, 1, 15.5], "black_iron", ALL, cull=["down"]))
    # bed casting under the table plate; its sides are hidden by the rail walls
    els.append(cube("bed_body", [2.5, 1, 1.5], [13.5, 8, 12], "iron", ["north", "up", "south"]))
    els.append(cube("bed_plate", [BED["x"][0], 8, BED["z"][0]], [BED["x"][1], BED["y"], BED["z"][1]], "bed",
                    ["north", "east", "south", "west", "up"]))
    # front: enamel maker's plate and a red stop handle
    els.append(cube("nameplate", [5, 3.5, 1.25], [11, 6.5, 1.5], "plate", ["north", "east", "west", "up", "down"],
                    uv={"north": [0, 3, 16, 13], "east": [1, 1, 2, 2], "west": [1, 1, 2, 2], "up": [1, 1, 2, 2], "down": [1, 1, 2, 2]}))
    els.append(cube("stop_boss", [11.75, 4.25, 1], [12.75, 5.25, 1.5], "brass", ["north", "east", "west", "up", "down"]))
    els.append(part("stop_handle", [12, 4.5, 0], [12.5, 7, 1], [12, 8, 14, 10], ["north", "east", "west", "up", "down", "south"]))
    # side rail walls (louvred castings) carrying the gantry's steel ways
    for i, (x0, x1) in enumerate(((0.5, 2.5), (13.5, 15.5))):
        outer = "west" if i == 0 else "east"
        els.append(cube(f"rail_wall_{i}", [x0, 1, 1], [x1, 11, 15],
                        {**{d: "iron" for d in ALL}, outer: "vent"}, NO_DOWN))
        els.append(cube(f"way_{i}", [x0 + 0.5, 11, 1.5], [x1 - 0.5, 11.5, 14.5], "steel", NO_DOWN))
    # back: gearbox the shaft drives (it feeds the leadscrews), round bearing opening at (8, 8)
    gx0, gx1, gy0, gy1, gz0, gz1 = 4.5, 11.5, 3.5, 11, 13.25, 15.5
    h = OPEN / 2
    els.append(cube("gearbox_top", [gx0, SHAFT[1] + h, gz0], [gx1, gy1, gz1], "iron", ["north", "east", "west", "up", "south"]))
    els.append(cube("gearbox_bottom", [gx0, gy0, gz0], [gx1, SHAFT[1] - h, gz1], "iron", ["north", "east", "west", "south"]))
    els.append(cube("gearbox_left", [gx0, SHAFT[1] - h, gz0], [SHAFT[0] - h, SHAFT[1] + h, gz1], "iron", ["north", "west", "south"]))
    els.append(cube("gearbox_right", [SHAFT[0] + h, SHAFT[1] - h, gz0], [gx1, SHAFT[1] + h, gz1], "iron", ["north", "east", "south"]))
    els += ring("bearing", SHAFT[0], SHAFT[1], gz1, 16, OPEN, 6.5, "brass", ["south"], inner_tex="black_iron")
    # cover over the front of the gearbox above the bed, so the bore doesn't show from the front
    els.append(cube("gearbox_face", [gx0, BED["y"], BED["z"][1]], [gx1, gy1, gz0], "iron", ["north", "east", "west", "up"]))
    # bore lining (dark), visible down the opening
    # leadscrew covers running from the gearbox up both walls' inner sides
    for i, x0 in enumerate((2.5, 12.75)):
        els.append(cube(f"screw_cover_{i}", [x0, 9, 13], [x0 + 0.75, 10.5, 15], "black_iron", ["north", "east", "west", "up", "south"]))
    return model(els, "iron")


def cnc_gantry():
    """Gantry (moves along Z on the ways): two uprights and a cross beam with a steel way on its
    front face for the spindle carriage. Authored centred (spindle bit over z 8)."""
    els = []
    for i, (x0, x1) in enumerate(((0.75, 2.25), (13.75, 15.25))):
        els.append(cube(f"upright_{i}", [x0, 12.5, 10.125], [x1, 15.5, 11.375], "iron", ["north", "south", "east", "west", "up"]))
        els.append(cube(f"saddle_{i}", [x0 - 0.25, 11.5, 10], [x1 + 0.25, 12.5, 11.5], "black_iron", ["north", "south", "east", "west", "up"]))
    els.append(cube("beam", [2.25, 13.5, 10], [13.75, 15.5, 11.5], "iron", ["north", "south", "up", "down"]))
    els.append(cube("beam_way", [2.25, 14.5, 9.75], [13.75, 15.25, 10], "steel", ["north", "up", "down"]))
    els.append(cube("beam_screw", [2.25, 13.75, 9.75], [13.75, 14.25, 10], "brass", ["north", "up", "down"]))
    return els


def cnc_spindle():
    """Carriage, belt-driven spindle head, collet and bit. Bit axis at x 8, z 8, tip at y 10."""
    els = []
    els.append(cube("carriage", [6.5, 12, 9.25], [9.5, 15.75, 9.75], "black_iron", ALL))
    els.append(part("head", [6.5, 12.5, 6.75], [9.5, 15, 9.25], [0, 10, 3, 12.5], ["north", "east", "west", "down"],
                    top=[8, 8, 11, 10.5]))
    els[-1]["faces"]["east"]["uv"] = [0, 10, 2.5, 12.5]
    els[-1]["faces"]["west"]["uv"] = [0, 10, 2.5, 12.5]
    els.append(part("head_cap", [6.75, 15, 7], [9.25, 15.25, 9], [8, 8, 10.5, 10], ["north", "east", "west", "up"], top=[8, 8, 10.5, 10]))
    els.append(cube("pulley", [7.25, 15.25, 7.25], [8.75, 15.75, 8.75], "brass", NO_DOWN))
    els.append(cube("nose", [7, 12, 7], [9, 12.5, 9], "steel", ["north", "east", "south", "west", "down"]))
    els.append(part("collet", [7.375, 11.25, 7.375], [8.625, 12, 8.625], [9, 0, 11.5, 1.5], ["north", "east", "south", "west", "down"]))
    els.append(part("bit", [7.75, 10, 7.75], [8.25, 11.25, 8.25], [8, 0, 8.5, 2.5], ["north", "east", "south", "west", "down"]))
    return els


def cnc_shaft_stub():
    """A short shaft for the back opening (Create's half-shaft is 8 px long and would come up
    through the bed plate). Uses Create's own shaft textures; code spins it about Z like a shaft."""
    f, t = [6, 6, 13.25], [10, 10, 16]
    faces = {}
    for d in ("east", "west", "up", "down"):
        faces[d] = {"uv": [13.25, 6, 16, 10], "texture": "#axis", "rotation": 90 if d in ("east", "west") else 0}
    for d in ("north", "south"):
        faces[d] = {"uv": [6, 6, 10, 10], "texture": "#axis_top"}
    faces["south"]["cullface"] = "south"
    return {"credit": "Create: Voltaic, generated by art/tools/pcb/gen_pcb_a.py", "parent": "block/block",
            "textures": {"particle": "create:block/axis", "axis": "create:block/axis", "axis_top": "create:block/axis_top"},
            "elements": [{"name": "shaft_stub", "from": f, "to": t, "faces": faces}]}


# ----------------------------------------------------------------- laminator
LAM_POWER = (12, 3, 16)
ROLL_LO = {"c": (8, 8), "half": 2.2, "z": (3, 13)}     # coaxial with the shaft, hides it
ROLL_HI = {"c": (8, 14), "half": 2.0, "z": (3, 13)}
FILM_ROLL_C = (2.75, 13.75)


def roller(which):
    r = ROLL_LO if which == "bottom" else ROLL_HI
    (cx, cy), h, (z0, z1) = r["c"], r["half"], r["z"]
    w = 2 * h
    # long faces: u along the barrel (10 px), v across it on the 6-row shading; ends: the end cap
    els = [axis_box(f"roller_{which}", [cx - h, cy - h, z0], [cx + h, cy + h, z1], "roller",
                    [3, 0, 3 + (z1 - z0), 6], [0, 8, 5, 13], h)]
    # journals into the side frames
    for i, (a, b) in enumerate(((z0 - 0.5, z0), (z1, z1 + 0.5))):
        els.append(cube(f"journal_{which}_{i}", [cx - 1, cy - 1, a], [cx + 1, cy + 1, b], "steel", ["east", "west", "up", "down"]))
    return els


def laminator_static():
    els = []
    els.append(cube("plinth", [0.5, 0, 0.5], [15.5, 1, 15.5], "black_iron", ALL, cull=["down"]))
    els.append(cube("base", [1, 1, 1.5], [15, 4, 14.5], "iron", NO_DOWN))
    # two roll stands (front and back), like a small rolling mill: posts, a crosshead, and bearing
    # chocks holding the roller journals; the nip shows through the window between the chocks
    h = OPEN / 2
    for side, (z0, z1) in (("front", (1.5, 2.5)), ("back", (13.5, 14.5))):
        out = "north" if side == "front" else "south"
        inn = "south" if side == "front" else "north"
        for i, (x0, x1) in enumerate(((2, 4), (12, 14))):
            els.append(cube(f"{side}_post_{i}", [x0, 4, z0], [x1, 15, z1], "iron", [out, inn, "east", "west"]))
        els.append(cube(f"{side}_crosshead", [2, 15, z0], [14, 16, z1], "iron", NO_DOWN))
        els.append(cube(f"{side}_top_chock", [4, 12, z0], [12, 15, z1], "black_iron", [out, inn, "down"]))
        els.append(cube(f"{side}_cap_screw", [7.25, 15.25, z0 - 0.25 if side == "front" else z1],
                        [8.75, 15.75, z0 if side == "front" else z1 + 0.25], "brass", [out, "east", "west", "up", "down"]))
        if side == "front":
            els.append(cube("front_bottom_chock", [4, 5.5, z0], [12, 10.5, z1], "black_iron", [out, inn, "up"]))
            for name, cy in (("bottom", ROLL_LO["c"][1]), ("top", ROLL_HI["c"][1] - 0.25)):
                els.append(cube(f"front_bearing_cap_{name}", [6.75, cy - 1.25, z0 - 0.25], [9.25, cy + 1.25, z0], "brass",
                                ["north", "east", "west", "up", "down"]))
        else:
            # back bottom chock carries the drive: the round shaft opening at (8, 8) through it
            cx, cy = SHAFT[0], SHAFT[1]
            els.append(cube("back_chock_top", [4, cy + h, z0], [12, cy + h + 0.5, z1], "black_iron", ["north", "south", "up", "down"]))
            els.append(cube("back_chock_bottom", [4, cy - h - 0.5, z0], [12, cy - h, z1], "black_iron", ["north", "south", "up", "down"]))
            els.append(cube("back_chock_left", [4, cy - h, z0], [cx - h, cy + h, z1], "black_iron", ["north", "south", "east"]))
            els.append(cube("back_chock_right", [cx + h, cy - h, z0], [12, cy + h, z1], "black_iron", ["north", "south", "west"]))
            els += ring("bearing", cx, cy, z1, 15.25, OPEN, 7, "brass", ["south", "north"], inner_tex="black_iron")
    # heater power posts on the back of the base, on a red fibre block
    els += back_posts("power", LAM_POWER[0], LAM_POWER[1], 15, holder=(9.5, 14.5, 1.75, 4.25))
    # roller thermometer and the maker's plate on the front of the base
    els.append(cube("thermo_bezel", [10.75, 1.25, 1.25], [13.75, 3.75, 1.5], "brass", ["north", "east", "west", "up", "down"]))
    els.append(part("thermo_dial", [11, 1.5, 1.125], [13.5, 3.5, 1.25], [4, 0, 8, 4], ["north"]))
    els.append(cube("nameplate", [2.5, 1.75, 1.25], [10, 3.25, 1.5], "plate", ["north", "east", "west", "up", "down"],
                    uv={"north": [0, 3, 16, 13], "east": [1, 1, 2, 2], "west": [1, 1, 2, 2], "up": [1, 1, 2, 2], "down": [1, 1, 2, 2]}))
    # roll of photoresist film on the infeed (west) side, above the board path
    cx, cy = FILM_ROLL_C
    for name, (hx, hy), inset in (("film_roll_a", (2.25, 1.5), 0), ("film_roll_b", (1.5, 2.25), 0.125)):
        f, t = [cx - hx, cy - hy, 3.5 + inset], [cx + hx, cy + hy, 12.5 - inset]
        e = cube(name, f, t, "film", ["north", "south", "east", "west", "up", "down"])
        for d in ("east", "west", "up", "down"):
            e["faces"][d]["uv"] = [3.5, 0, 12.5, 8]
            if d in ("up", "down"):
                e["faces"][d]["rotation"] = 90
        # ends: the ring texture centred on (3.5, 11.5) -> same rings for both boxes
        e["faces"]["north"]["uv"] = [3.5 - hx, 11.5 - hy, 3.5 + hx, 11.5 + hy]
        e["faces"]["south"]["uv"] = [3.5 - hx, 11.5 - hy, 3.5 + hx, 11.5 + hy]
        els.append(e)
    els.append(cube("film_spindle", [cx - 0.5, cy - 0.5, 2.5], [cx + 0.5, cy + 0.5, 3.5], "steel", ["east", "west", "up", "down"]))
    els.append(cube("film_spindle_back", [cx - 0.5, cy - 0.5, 12.5], [cx + 0.5, cy + 0.5, 13.5], "steel", ["east", "west", "up", "down"]))
    # the film running off the bottom of the roll into the nip
    els.append(cube("film_web", [3.5, 11.3, 3.75], [6.6, 11.5, 12.25], "film", ["up", "down", "east"],
                    uv={"up": [8, 8, 11.1, 16], "down": [8, 8, 11.1, 16], "east": [8, 8, 16, 8.2]}))
    # infeed and outfeed tables (steel), on brackets from the frames
    for i, (x0, x1) in enumerate(((0, 5.5), (10.5, 16))):
        els.append(cube(f"table_{i}", [x0, 10, 3.25], [x1, 10.25, 12.75], "steel", ["north", "south", "east" if i else "west", "up", "down"]))
        xa = x0 + 0.5 if i == 0 else x1 - 1.5
        for j, (z0, z1) in enumerate(((2.5, 3.25), (12.75, 13.5))):
            els.append(cube(f"table_bracket_{i}_{j}", [xa, 8.5, z0], [xa + 1, 10.25, z1], "black_iron", ["north", "south", "east", "west", "up", "down"]))
    return model(els, "iron")


# ----------------------------------------------------------------- UV exposure unit
UV_POWER = (8, 3, 16)
LID_HINGE = [8, 5, 15]
LID_OPEN = 45.0


def uv_unit(state):
    on = state == "on"
    els = []
    # hollow steel box, walls 1 px, louvred sides
    els.append(cube("wall_front", [1, 0.5, 1], [15, 5, 2], "iron", ["north", "south", "east", "west", "up"], cull=None))
    els.append(cube("wall_back", [1, 0.5, 14], [15, 5, 15], "iron", ["north", "south", "east", "west", "up"]))
    els.append(cube("wall_left", [1, 0.5, 2], [2, 5, 14], {**{d: "iron" for d in ALL}, "west": "vent"}, ["east", "west", "up"]))
    els.append(cube("wall_right", [14, 0.5, 2], [15, 5, 14], {**{d: "iron" for d in ALL}, "east": "vent"}, ["east", "west", "up"]))
    els.append(cube("bottom", [1, 0, 1], [15, 0.5, 15], "iron", ["down"], cull=["down"]))
    refl = cube("reflector", [2, 0.5, 2], [14, 1, 14], "uv", ["up"], uv={"up": [2, 4, 14, 16]})
    if on:
        refl["shade"] = False
        refl["faces"]["up"]["neoforge_data"] = {"block_light": 15, "sky_light": 15}
    els.append(refl)
    # three mercury lamp tubes along X with bakelite sockets at both ends
    for i, z in enumerate((4.5, 8, 11.5)):
        tube = cube(f"lamp_{i}", [3, 2, z - 0.5], [13, 3, z + 0.5], "uv", ["north", "south", "up", "down"],
                    uv={"north": [3, 0, 13, 1], "south": [3, 0, 13, 1], "up": [3, 0, 13, 1], "down": [3, 1, 13, 2]})
        if on:
            tube["shade"] = False
            for f in tube["faces"].values():
                f["neoforge_data"] = {"block_light": 15, "sky_light": 15}
        els.append(tube)
        for j, (x0, x1) in enumerate(((2, 3), (13, 14))):
            els.append(cube(f"socket_{i}_{j}", [x0, 1, z - 0.75], [x1, 3.5, z + 0.75], "bakelite", ["north", "south", "up", "east" if j == 0 else "west"]))
    # front control panel: exposure timer, toggle switch, pilot jewel
    els.append(cube("timer_bezel", [9.5, 1, 0.75], [13, 4.5, 1], "brass", ["north", "east", "west", "up", "down"]))
    els.append(part("timer_dial", [9.75, 1.25, 0.625], [12.75, 4.25, 0.75], [0, 0, 4, 4], ["north"]))
    els.append(cube("switch_plate", [3, 1.5, 0.75], [5, 4, 1], "bakelite", ["north", "east", "west", "up", "down"]))
    els.append(cube("switch_lever", [3.75, 2.5, 0], [4.25, 3, 0.75], "brass", ["north", "east", "west", "up", "down"]))
    jewel = part("pilot_jewel", [6.25, 2, 0.5], [7.75, 3.5, 1], [0, 2, 2, 4], ["north", "east", "west", "up", "down"], tex="uv")
    if on:
        jewel["shade"] = False
        for f in jewel["faces"].values():
            f["neoforge_data"] = {"block_light": 15, "sky_light": 15}
    els.append(jewel)
    # power posts on the back
    els += back_posts("power", UV_POWER[0], UV_POWER[1], 15.25, holder=(5, 11, 1.75, 4.25))
    # hinge knuckles fixed to the back wall
    for i, x0 in enumerate((3, 11)):
        els.append(cube(f"hinge_leaf_{i}", [x0, 4, 15], [x0 + 2, 5, 15.25], "brass", ["south", "east", "west", "down"]))
        els.append(cube(f"hinge_barrel_{i}", [x0 - 0.25, 4.5, 15.25], [x0 + 2.25, 5.5, 15.75], "brass", ALL))
    # the lid: iron frame round a glass pane, handle at the front
    lid = [
        cube("lid_front", [1, 5, 1], [15, 6, 2], "iron", ALL),
        cube("lid_back", [1, 5, 14], [15, 6, 15], "iron", ALL),
        cube("lid_left", [1, 5, 2], [2, 6, 14], "iron", ["east", "west", "up", "down"]),
        cube("lid_right", [14, 5, 2], [15, 6, 14], "iron", ["east", "west", "up", "down"]),
        cube("lid_glass", [2, 5.375, 2], [14, 5.625, 14], "glass", ["up", "down"]),
        cube("lid_handle", [6, 5.25, 0.25], [10, 5.75, 0.75], "brass", ALL),
        cube("lid_handle_post_l", [6, 5.25, 0.75], [6.75, 5.75, 1], "brass", ["east", "west", "up", "down"]),
        cube("lid_handle_post_r", [9.25, 5.25, 0.75], [10, 5.75, 1], "brass", ["east", "west", "up", "down"]),
    ]
    if state == "open":
        for e in lid:
            e["rotation"] = {"angle": LID_OPEN, "axis": "x", "origin": LID_HINGE}
    els += lid
    m = model(els, "iron", render_type="minecraft:cutout")
    if on:
        m["textures"]["uv"] = "voltaic:block/pcb_uv_on"
    return m


# ----------------------------------------------------------------- creative PCB table
CREATIVE_SWAP = {
    "black_iron": "voltaic:block/pcb_creative_iron",
    "brass": "voltaic:block/pcb_creative_gold",
    "oak": "voltaic:block/pcb_creative_board",
    "paper": "voltaic:block/pcb_creative_paper",
    "etchant": "voltaic:block/pcb_creative_tray",
}


def creative_pcb_table():
    m = copy.deepcopy(gp.MODELS["block/drafting_table"])
    for k, v in CREATIVE_SWAP.items():
        if k in m["textures"]:
            m["textures"][k] = v
    m["textures"]["particle"] = CREATIVE_SWAP["black_iron"]
    m["credit"] = "Create: Voltaic, generated by art/tools/pcb/gen_pcb_a.py (drafting table shape, creative trim)"
    return m


# ----------------------------------------------------------------- assemble
def standalone(els, particle, render_type=None):
    return model(els, particle, render_type)


GANTRY, SPINDLE = cnc_gantry(), cnc_spindle()
MODELS = {
    "block/cnc_router": cnc_router(),
    "block/cnc_router_gantry": standalone(GANTRY, "iron"),
    "block/cnc_router_spindle": standalone(SPINDLE, "black_iron"),
    "block/laminator": laminator_static(),
    "block/laminator_roller_bottom": standalone(roller("bottom"), "roller"),
    "block/laminator_roller_top": standalone(roller("top"), "roller"),
    "block/uv_exposure_unit": uv_unit("closed"),
    "block/uv_exposure_unit_open": uv_unit("open"),
    "block/uv_exposure_unit_on": uv_unit("on"),
    "block/creative_pcb_table": creative_pcb_table(),
}
for k in ("block/cnc_router_gantry", "block/cnc_router_spindle", "block/laminator_roller_bottom", "block/laminator_roller_top"):
    MODELS[k].pop("display")
RAW_MODELS = {"block/cnc_router_shaft": cnc_shaft_stub()}   # Create textures: no .bbmodel embedding


def combined(name, parts):
    """Item model: the static block plus its partials at rest, as one model."""
    els, tex = [], {}
    for p in parts:
        m = MODELS[p]
        els += copy.deepcopy(m["elements"])
        tex.update({k: v for k, v in m["textures"].items() if k != "particle"})
    base = MODELS[parts[0]]
    out = {"credit": base["credit"], "parent": "block/block", "textures": {"particle": base["textures"]["particle"], **tex},
           "elements": els, "display": gi.BLOCK_DISPLAY}
    return out


ITEM_MODELS = {
    "item/cnc_router": combined("cnc_router", ["block/cnc_router", "block/cnc_router_gantry", "block/cnc_router_spindle"]),
    "item/laminator": combined("laminator", ["block/laminator", "block/laminator_roller_bottom", "block/laminator_roller_top"]),
    "item/uv_exposure_unit": {"parent": "voltaic:block/uv_exposure_unit"},
    "item/creative_pcb_table": {"parent": "voltaic:block/creative_pcb_table"},
    "item/photomask": {"parent": "minecraft:item/generated", "textures": {"layer0": "voltaic:item/photomask"}},
    "item/acetate_film": {"parent": "minecraft:item/generated", "textures": {"layer0": "voltaic:item/acetate_film"}},
    "item/photoresist_roll": {"parent": "minecraft:item/generated", "textures": {"layer0": "voltaic:item/photoresist_roll"}},
}


# ----------------------------------------------------------------- checks
def rot_pt(p, r, angle=None):
    if not r:
        return list(p)
    a = math.radians(r["angle"] if angle is None else angle)
    o = r["origin"]
    ax = "xyz".index(r["axis"])
    i, j = [(1, 2), (2, 0), (0, 1)][ax]
    q = [p[k] - o[k] for k in range(3)]
    qi, qj = q[i] * math.cos(a) - q[j] * math.sin(a), q[i] * math.sin(a) + q[j] * math.cos(a)
    q[i], q[j] = qi, qj
    return [q[k] + o[k] for k in range(3)]


def corners(e):
    f, t = e["from"], e["to"]
    return [rot_pt([x, y, z], e.get("rotation")) for x in (f[0], t[0]) for y in (f[1], t[1]) for z in (f[2], t[2])]


def samples(e, step=0.25, offset=(0, 0, 0), spin=None):
    """Interior sample points of an element (after its own rotation, an optional spin about Z
    through a pivot, and an offset)."""
    f, t = e["from"], e["to"]
    rng = [[f[k] + step / 2 + step * n for n in range(max(1, int(round((t[k] - f[k]) / step))))] for k in range(3)]
    for x in rng[0]:
        for y in rng[1]:
            for z in rng[2]:
                p = rot_pt([x, y, z], e.get("rotation"))
                if spin:
                    p = rot_pt(p, {"axis": "z", "origin": spin[0], "angle": spin[1]})
                yield [p[k] + offset[k] for k in range(3)]


def inside(e, p, eps=1e-6):
    r = e.get("rotation")
    q = p
    if r:
        q = rot_pt(p, r, angle=-r["angle"])
    return all(e["from"][k] + eps < q[k] < e["to"][k] - eps for k in range(3))


def clash(els_a, els_b, step=0.25, off_a=(0, 0, 0), spin_a=None):
    for a in els_a:
        for p in samples(a, step, off_a, spin_a):
            for b in els_b:
                if inside(b, p):
                    return a["name"], b["name"], [round(c, 2) for c in p]
    return None


def check():
    problems = []
    for rel, m in MODELS.items():
        name = rel.split("/")[1]
        moving = name in ("cnc_router_gantry", "cnc_router_spindle", "laminator_roller_bottom", "laminator_roller_top")
        names = [e["name"] for e in m["elements"]]
        if len(names) != len(set(names)):
            problems.append(f"{name}: duplicate element names")
        for e in m["elements"]:
            if not moving:
                for p in corners(e):
                    if any(c < -1e-6 or c > 16 + 1e-6 for c in p):
                        problems.append(f"{name}: {e['name']} leaves the block at {[round(c, 2) for c in p]}")
                        break
            for d, f in e["faces"].items():
                if f["texture"][1:] not in m["textures"]:
                    problems.append(f"{name}: {e['name']}.{d} uses undefined texture {f['texture']}")
                if min(f["uv"]) < 0 or max(f["uv"]) > 16:
                    problems.append(f"{name}: {e['name']}.{d} uv out of range {f['uv']}")
            r = e.get("rotation")
            if r and r["angle"] not in (-45, -22.5, 0, 22.5, 45):
                problems.append(f"{name}: {e['name']} rotation {r['angle']} is not a vanilla step")

    def anchor(m, prefix, a):
        by = {e["name"]: e for e in m["elements"]}
        pos, neg = by[f"{prefix}_pos_cap"], by[f"{prefix}_neg_cap"]
        cx = [(pos["from"][0] + pos["to"][0]) / 2, (neg["from"][0] + neg["to"][0]) / 2]
        cy = [(pos["from"][1] + pos["to"][1]) / 2, (neg["from"][1] + neg["to"][1]) / 2]
        mid = (cx[0] + cx[1]) / 2
        if abs(mid - a[0]) > 1e-6 or any(abs(c - a[1]) > 1e-6 for c in cy) or pos["to"][2] != 16 or neg["to"][2] != 16 \
                or cx[0] > cx[1]:
            return f"posts centred at ({mid}, {cy}), anchor {a}; red must be on -x"
        return None

    for name, a in (("laminator", LAM_POWER), ("uv_exposure_unit", UV_POWER), ("uv_exposure_unit_open", UV_POWER),
                    ("uv_exposure_unit_on", UV_POWER)):
        err = anchor(MODELS["block/" + name], "power", a)
        if err:
            problems.append(f"{name}: {err}")

    # shaft openings: Create's 4x4 shaft must have room from the back face inwards
    def shaft_clear(name, els, z0):
        for e in els:
            for p in samples(e, 0.25):
                if 6 - 1e-6 < p[0] < 10 + 1e-6 and 6 - 1e-6 < p[1] < 10 + 1e-6 and z0 < p[2] < 16:
                    return f"{name}: {e['name']} is in the shaft's way at {[round(c, 2) for c in p]}"
        return None

    for name, z0 in (("cnc_router", 13.25), ("laminator", 8)):
        err = shaft_clear(name, MODELS["block/" + name]["elements"], z0)
        if err:
            problems.append(err)

    # CNC: bed flat at y 9 over the board area, nothing static in the board volume above it
    cnc = MODELS["block/cnc_router"]["elements"]
    plate = next(e for e in cnc if e["name"] == "bed_plate")
    if plate["to"][1] != BED["y"] or [plate["from"][0], plate["to"][0]] != list(BED["x"]) or [plate["from"][2], plate["to"][2]] != list(BED["z"]):
        problems.append("cnc_router: bed plate is not x 3..13, z 3..13 with its top at y 9")
    board_vol = {"name": "board_volume", "from": [BED["x"][0], BED["y"], BED["z"][0]], "to": [BED["x"][1], BED["y"] + 1, BED["z"][1]]}
    hit = clash(cnc, [board_vol])
    if hit:
        problems.append(f"cnc_router: {hit[0]} intrudes into the board volume at {hit[2]}")
    # gantry and spindle over their whole travel: inside the block, clear of the static model and the board
    for dz in (-CNC_TRAVEL, 0, CNC_TRAVEL):
        for e in GANTRY:
            for p in corners(e):
                if p[2] + dz < -1e-6 or p[2] + dz > 16 + 1e-6:
                    problems.append(f"cnc_router_gantry: {e['name']} leaves the block at dz {dz}")
        hit = clash(GANTRY, cnc, 0.5, (0, 0, dz))
        if hit:
            problems.append(f"cnc_router_gantry at dz {dz}: {hit[0]} hits {hit[1]} at {hit[2]}")
        for dx in (-CNC_TRAVEL, 0, CNC_TRAVEL):
            for e in SPINDLE:
                for p in corners(e):
                    q = [p[0] + dx, p[1], p[2] + dz]
                    if any(c < -1e-6 or c > 16 + 1e-6 for c in q):
                        problems.append(f"cnc_router_spindle: {e['name']} leaves the block at dx {dx} dz {dz}")
                        break
            hit = clash(SPINDLE, cnc + [board_vol], 0.25, (dx, 0, dz))
            if hit:
                problems.append(f"cnc_router_spindle at dx {dx} dz {dz}: {hit[0]} hits {hit[1]} at {hit[2]}")
            hit = clash(SPINDLE, [dict(e, **{"from": [e["from"][0], e["from"][1], e["from"][2] + dz],
                                              "to": [e["to"][0], e["to"][1], e["to"][2] + dz]}) for e in GANTRY], 0.25, (dx, 0, dz))
            if hit:
                problems.append(f"cnc_router_spindle at dx {dx} dz {dz}: {hit[0]} hits gantry {hit[1]} at {hit[2]}")
    bit = next(e for e in SPINDLE if e["name"] == "bit")
    if abs((bit["from"][0] + bit["to"][0]) / 2 - 8) > 1e-6 or abs((bit["from"][2] + bit["to"][2]) / 2 - 8) > 1e-6 or bit["from"][1] != BED["y"] + 1:
        problems.append("cnc_router_spindle: bit is not at x 8, z 8 with its tip at y 10")

    # laminator: the bottom roller hides the shaft (coaxial, wider); rollers clear of each other
    # and the frame at every angle (checked for all angle pairs, so any gearing works)
    lam = MODELS["block/laminator"]["elements"]
    lo, hi = MODELS["block/laminator_roller_bottom"]["elements"], MODELS["block/laminator_roller_top"]["elements"]
    if ROLL_LO["c"] != SHAFT[:2] or ROLL_LO["half"] <= 2:
        problems.append("laminator: bottom roller must be coaxial with the shaft and wider than it")
    angles = range(0, 90, 15)
    for rl, piv, label in ((lo, [*ROLL_LO["c"], 8], "bottom"), (hi, [*ROLL_HI["c"], 8], "top")):
        for a in angles:
            hit = clash(rl, lam, 0.25, (0, 0, 0), (piv, a))
            if hit:
                problems.append(f"laminator_roller_{label} at {a} deg: {hit[0]} hits {hit[1]} at {hit[2]}")
                break
    for a in angles:
        for b in angles:
            pts_hit = None
            for e in hi:
                for p in samples(e, 0.25, (0, 0, 0), ([*ROLL_HI["c"], 8], a)):
                    q = rot_pt(p, {"axis": "z", "origin": [*ROLL_LO["c"], 8], "angle": -b})
                    if any(inside(l, q) for l in lo):
                        pts_hit = p
                        break
                if pts_hit:
                    break
            if pts_hit:
                problems.append(f"laminator rollers touch at top {a} / bottom {b} deg near {[round(c, 2) for c in pts_hit]}")
                break
    for p in problems:
        print("PROBLEM", p)
    return problems


# ----------------------------------------------------------------- output
def bbmodel(name, m):
    """gen_pcb's exporter (element rotations) plus face rotations, shade and full-bright faces."""
    bb = gp.bbmodel(name, m)
    for be, e in zip(bb["elements"], m["elements"]):
        for d, f in e["faces"].items():
            if "rotation" in f:
                be["faces"][d]["rotation"] = f["rotation"]
        if e.get("shade") is False:
            be["shade"] = False
        if any("neoforge_data" in f for f in e["faces"].values()):
            be["light_emission"] = 15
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
    for rel, m in list(MODELS.items()) + list(RAW_MODELS.items()) + list(ITEM_MODELS.items()):
        p = os.path.join(ASSETS, "models", rel + ".json")
        with open(p, "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
    for rel, m in MODELS.items():
        bb_name = rel.split("/", 1)[1]
        with open(os.path.join(ART, bb_name + ".bbmodel"), "w") as fh:
            json.dump(bbmodel(bb_name, m), fh)
    print("wrote", len(TEXTURES), "textures,", len(MODELS) + len(RAW_MODELS), "block models and", len(ITEM_MODELS), "item models")
    return 1 if check() else 0


if __name__ == "__main__":
    sys.exit(main())
