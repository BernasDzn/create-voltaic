#!/usr/bin/env python3
"""Generates the art/switchboard models: circuit breaker (+ tripped variant, lever partial),
synchroscope (+ 360 deg needle partial) and frequency meter.

Writes Java block model JSON, 16 px textures and Blockbench .bbmodel sources (textures
embedded). The meters reuse the ammeter case geometry from gen_instruments.py.

Run from the repo root:  python3 art/tools/switchboard/gen_switchboard.py
"""
import json, os, random, sys

from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
import gen_instruments as gi  # noqa: E402
from gen_instruments import cube, disk_mask, hexc, ramp, DIAL_ROWS, CREAM, BRASS, ENAMEL  # noqa: E402

ASSETS, ART = gi.ASSETS, gi.ART

# ----------------------------------------------------------------- palettes
GREEN = ["#141f18", "#1b2a20", "#223428", "#2a4031", "#334c3a", "#3f5b46", "#4d6b53"]
SLATE = ["#1d2124", "#24292d", "#2b3135", "#33393e", "#3c4348", "#474e54"]
ASBESTOS = ["#5c5850", "#6b665c", "#7a7468", "#888275", "#969082", "#a49d8e"]
COPPER = ["#5a2a14", "#7a3a1c", "#9a4f27", "#b8693d", "#d08452", "#e6a06c"]
FIBRE = ["#3a2216", "#4a2d1d", "#5b3823", "#6b442b", "#7b5034"]
BAKELITE = ["#0c0a09", "#141110", "#1c1816", "#26201d", "#302924"]


def noise(pal, base, amp, seed, size=16):
    rnd = random.Random(seed)
    im = Image.new("RGBA", (size, size))
    for v in range(size):
        for u in range(size):
            im.putpixel((u, v), ramp(pal, base - v / 16 * 0.15 + rnd.uniform(-amp, amp)))
    return im


def bevel(im, pal, u1, v1, u2, v2, hi=0.92, lo=0.08):
    for u in range(u1, u2):
        im.putpixel((u, v1), ramp(pal, hi))
        im.putpixel((u, v2 - 1), ramp(pal, lo))
    for v in range(v1, v2):
        im.putpixel((u1, v), ramp(pal, hi - 0.1))
        im.putpixel((u2 - 1, v), ramp(pal, lo + 0.1))


def bolt(im, u, v):
    im.putpixel((u, v), hexc(BRASS[5]))


# ----------------------------------------------------------------- breaker textures
def tex_slate():
    im = noise(SLATE, 0.55, 0.07, 21)
    rnd = random.Random(22)
    for _ in range(9):  # faint veins
        u, v = rnd.randrange(2, 14), rnd.randrange(2, 14)
        im.putpixel((u, v), ramp(SLATE, 0.85))
        im.putpixel((u + 1, v + 1), ramp(SLATE, 0.8))
    bevel(im, SLATE, 0, 0, 16, 16, 0.98, 0.0)
    for (u, v) in [(1, 1), (14, 1), (1, 14), (14, 14)]:  # countersunk brass screws
        bolt(im, u, v)
    return im


def tex_iron():
    im = noise(GREEN, 0.55, 0.06, 23)
    rnd = random.Random(24)
    for _ in range(6):
        im.putpixel((rnd.randrange(16), rnd.randrange(16)), ramp(GREEN, 0.25))
    return im


def tex_front():
    """Front of the breaker body, painted in front view: body spans u 3..13, v 5..14."""
    im = tex_iron()
    bevel(im, GREEN, 3, 5, 13, 14, 0.98, 0.02)
    for (u, v) in [(4, 6), (11, 6), (4, 12), (11, 12)]:
        bolt(im, u, v)
    # dark recess behind the flag window (u 10..12.5, v 6..8 -> covered by the flag)
    for u in range(9, 13):
        for v in range(5, 9):
            if 9 < u < 13 and 5 < v < 9:
                im.putpixel((u, v), hexc("#0c0f0d"))
    # raised boss around the lever pivot (pivot at u 8, v 11)
    for (u, v) in [(7, 10), (8, 10), (7, 11), (8, 11), (6, 11), (9, 11), (7, 12), (8, 12)]:
        im.putpixel((u, v), ramp(GREEN, 0.85 if v == 10 else 0.4))
    return im


def tex_flag(color):
    im = Image.new("RGBA", (16, 16))
    pal = {"green": ["#0f3b1c", "#165226", "#1f6b32", "#2c8a42", "#46a85a"],
           "red": ["#4a0e0b", "#6e1611", "#962119", "#bb3024", "#dc4a37"]}[color]
    rnd = random.Random(31)
    for v in range(16):
        for u in range(16):
            im.putpixel((u, v), ramp(pal, 0.7 - v / 16 * 0.35 + rnd.uniform(-0.05, 0.05)))
    for u in range(16):  # glass glint along the top
        im.putpixel((u, 0), ramp(pal, 0.99))
    return im


def tex_chute():
    """Asbestos-board arc chute: vertical slots every other pixel, dark throat at the top."""
    im = noise(ASBESTOS, 0.6, 0.06, 41)
    for u in range(16):
        for v in range(16):
            if u % 2 == 1:
                im.putpixel((u, v), ramp(ASBESTOS, 0.12 + random.Random(u * 31 + v).uniform(0, 0.1)))
    for u in range(16):
        im.putpixel((u, 0), ramp(ASBESTOS, 0.95))
    return im


def tex_parts():
    """Atlas: black bakelite (0..8, 0..8), copper coil windings (8..16, 0..8),
    fibre (0..8, 8..16), cream enamel nameplate (8..16, 8..16)."""
    rnd = random.Random(51)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            j = rnd.uniform(-0.08, 0.08)
            if v < 8 and u < 8:
                c = ramp(BAKELITE, 0.5 + j + (0.35 if u == 1 else 0))
            elif v < 8:
                c = ramp(COPPER, (0.75 if v % 2 == 0 else 0.35) + j)
            elif u < 8:
                c = ramp(FIBRE, 0.55 + j)
            else:
                c = hexc(CREAM["base"] if v not in (8, 15) else CREAM["deep"])
            im.putpixel((u, v), c)
    for (u, v) in [(10, 10), (11, 10), (12, 10), (13, 10), (10, 12), (11, 12), (12, 12)]:
        im.putpixel((u, v), hexc(CREAM["ink"]))  # nameplate text lines
    im.putpixel((9, 11), hexc(BRASS[4])); im.putpixel((14, 11), hexc(BRASS[4]))
    return im


# ----------------------------------------------------------------- meter dials
def dial_base():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    mask = disk_mask(8, 8, DIAL_ROWS)
    for (u, v) in mask:
        c = CREAM["base"]
        if (u, v - 1) not in mask or (u - 1, v) not in mask:
            c = CREAM["shade"]
        if (u, v - 1) not in mask and (u - 1, v) not in mask:
            c = CREAM["deep"]
        im.putpixel((u, v), hexc(c))
    return im, mask


HZ_GLYPH = ["#.#.###", "###...#", "#.#..#.", "#.#.###"]


def put_glyph(im, glyph, u0, v0, col):
    for j, row in enumerate(glyph):
        for i, ch in enumerate(row):
            if ch == "#":
                im.putpixel((u0 + i, v0 + j), hexc(col))


def tex_synchro_dial():
    """Full-circle dial: one red mark at 12 o'clock, FAST arrow clockwise on the right,
    SLOW arrow anticlockwise on the left (front view)."""
    im, mask = dial_base()
    ink, red = CREAM["ink"], CREAM["red"]
    # sync mark: a red wedge at 12 o'clock, minor dots round the rim
    for px in [(7, 3), (8, 3), (7, 4), (8, 4)]:
        im.putpixel(px, hexc(red))
    for px in [(3, 9), (12, 9), (4, 11), (11, 11), (7, 12), (8, 12)]:
        im.putpixel(px, hexc("#9c8763"))
    # FAST: arc arrow from the mark down the right side, head pointing clockwise; "+" below
    for px in [(9, 4), (10, 5), (10, 6), (11, 6), (12, 6), (11, 7)]:
        im.putpixel(px, hexc(ink))
    for px in [(10, 9), (9, 10), (10, 10), (11, 10), (10, 11)]:
        im.putpixel(px, hexc(ink))
    # SLOW: mirror image on the left, head pointing anticlockwise; "-" below
    for px in [(6, 4), (5, 5), (5, 6), (4, 6), (3, 6), (4, 7)]:
        im.putpixel(px, hexc(ink))
    for px in [(4, 10), (5, 10), (6, 10)]:
        im.putpixel(px, hexc(ink))
    # clip anything painted off the dial back to transparent
    for v in range(16):
        for u in range(16):
            if (u, v) not in mask:
                im.putpixel((u, v), (0, 0, 0, 0))
    return im


def tex_freq_dial():
    """45-55 Hz scale over the same arc as the ammeter; 50 Hz centre mark in red, Hz legend."""
    im, mask = dial_base()
    for px in gi.DIAL_ARC:
        im.putpixel(px, hexc(CREAM["arc"]))
    for px in [(6, 5), (9, 5), (5, 6), (10, 6)]:  # minor ticks (47, 48 / 52, 53 Hz)
        im.putpixel(px, hexc("#9c8763"))
    for px in [(4, 7), (11, 7)]:  # 45 and 55 Hz end ticks
        im.putpixel(px, hexc(CREAM["ink"]))
    for px in [(7, 5), (8, 5), (7, 3), (8, 3)]:  # 50 Hz: red, long tick reaching over the arc
        im.putpixel(px, hexc(CREAM["red"]))
    put_glyph(im, HZ_GLYPH, 5, 9, CREAM["ink"])
    return im


# ----------------------------------------------------------------- models
def breaker(flag_tex):
    els = []
    # slate panel, the full back of the block
    els.append(cube("slate_panel", [0, 0, 12], [16, 16, 16], "slate",
                    cull=["south", "east", "west", "up", "down"]))
    # cast-iron breaker body
    els.append(cube("body", [3, 2, 6], [13, 11, 12], {"north": "front", "east": "iron", "west": "iron",
                                                      "up": "iron", "down": "iron"},
                    ["north", "east", "west", "up", "down"]))
    # two arc chutes (one per pole) on top
    for i, x in enumerate((3.5, 8.5)):
        els.append(cube(f"arc_chute_{i}", [x, 11, 6.5], [x + 4, 15.5, 11.5], "chute",
                        ["north", "east", "west", "up"]))
        # copper line terminal behind the chute, bolted to the slate
        els.append(cube(f"line_bus_{i}", [x + 1.25, 15.5, 9.5], [x + 2.75, 16, 12], "copper",
                        ["north", "east", "west", "up"], cull=["up"]))
    # copper load bus bars leaving the bottom of the body through the panel edge
    for i, x in enumerate((4.5, 9.5)):
        els.append(cube(f"load_bus_{i}", [x, 0, 8], [x + 2, 2, 11.5], "copper",
                        ["north", "east", "west", "down"], cull=["down"]))
    # flag window: brass bezel and the flag behind its glass (the only thing the tripped variant changes)
    els.append(cube("flag", [3.5, 8, 5.75], [6.5, 10, 6], "flag", ["north"], uv={"north": [6, 6, 9, 8]}))
    for name, f, t in [("bezel_top", [3, 10, 5.5], [7, 10.5, 6]), ("bezel_bottom", [3, 7.5, 5.5], [7, 8, 6]),
                       ("bezel_left", [6.5, 8, 5.5], [7, 10, 6]), ("bezel_right", [3, 8, 5.5], [3.5, 10, 6])]:
        els.append(cube(name, f, t, "brass", ["north", "east", "west", "up", "down"]))
    # enamel nameplate
    els.append(cube("nameplate", [9.5, 8, 5.75], [12.5, 9.5, 6], "parts", ["north", "up", "down", "east", "west"],
                    uv={d: [9.5, 9.5, 14.5, 12.5] if d == "north" else [9, 9, 10, 10] for d in gi.DIRS}))
    # trip coil on the right (+X): copper winding between fibre cheeks, linked to the body
    els.append(cube("trip_coil", [13.5, 3, 8.5], [15.5, 8, 11.5], "parts", ["north", "east", "west"],
                    uv={d: [8, 0, 11, 5] for d in gi.DIRS}))
    for i, y in enumerate((2.5, 8)):
        els.append(cube(f"coil_cheek_{i}", [13.25, y, 8.25], [15.75, y + 0.5, 11.75], "parts",
                        ["north", "east", "west", "up", "down"], uv={d: [1, 9, 4, 12] for d in gi.DIRS}))
    els.append(cube("trip_link", [13, 5, 9.25], [13.5, 6, 10.25], "brass", ["north", "up", "down"]))
    # time-lag dashpot on the left (-X): brass cylinder with a plunger
    els.append(cube("dashpot", [0.75, 3, 8.5], [2.75, 7, 11], "brass", ["north", "east", "west", "up", "down"]))
    els.append(cube("dashpot_rod", [1.5, 7, 9.5], [2, 9, 10], "case", ["north", "east", "west", "up"]))
    els.append(cube("dashpot_link", [2, 8.5, 9.5], [3, 9, 10], "case", ["north", "up", "down"]))
    return {
        "credit": "Create: Voltaic",
        "parent": "block/block",
        "textures": {"particle": "voltaic:block/circuit_breaker_slate", "slate": "voltaic:block/circuit_breaker_slate",
                     "iron": "voltaic:block/circuit_breaker_iron", "front": "voltaic:block/circuit_breaker_front",
                     "chute": "voltaic:block/circuit_breaker_chute", "parts": "voltaic:block/circuit_breaker_parts",
                     "flag": flag_tex, "copper": "voltaic:block/knife_switch_copper",
                     "brass": "voltaic:block/gauge_brass", "case": "voltaic:block/gauge_case"},
        "elements": els,
        "display": gi.BLOCK_DISPLAY,
    }


LEVER_PIVOT = [8, 5, 5.25]


def lever():
    """Operating handle. Pivot (8, 5, 5.25), rotates about X. 0 deg = closed (handle up)."""
    return {
        "credit": "Create: Voltaic",
        "textures": {"particle": "voltaic:block/circuit_breaker_parts", "parts": "voltaic:block/circuit_breaker_parts",
                     "brass": "voltaic:block/gauge_brass", "case": "voltaic:block/gauge_case"},
        "elements": [
            cube("hub", [6.5, 4, 4.5], [9.5, 6, 6], "brass", ["north", "east", "west", "up", "down"]),
            cube("arm", [7.25, 6, 4.75], [8.75, 12, 5.75], "case", ["north", "east", "west", "south"]),
            cube("ferrule", [7, 12, 4.5], [9, 12.5, 6], "brass", ["north", "east", "west", "south", "down"]),
            cube("grip", [6.75, 12.5, 4.25], [9.25, 15, 6.25], "parts", ["north", "east", "west", "south", "up", "down"],
                 uv={d: [0.5, 0.5, 3, 3] for d in gi.DIRS}),
        ],
    }


def synchro_needle():
    """Synchroscope pointer with a counterweight tail. Pivot (8, 8, 12.5), any angle about Z."""
    return {
        "credit": "Create: Voltaic",
        "textures": {"particle": "voltaic:block/gauge_needle", "needle": "voltaic:block/gauge_needle",
                     "brass": "voltaic:block/gauge_brass"},
        "elements": [
            cube("needle", [7.75, 8.5, 12.1], [8.25, 11.75, 12.35], "needle", ["north", "east", "west", "south"],
                 uv={"north": [7.75, 4, 8.25, 7.25], "south": [7.75, 4, 8.25, 7.25]}),
            cube("tip", [7.75, 11.75, 12.1], [8.25, 12.5, 12.35], "needle", ["north", "east", "west", "up", "south"],
                 uv={d: [4, 1, 4.5, 1.75] for d in gi.DIRS}),
            cube("tail", [7.75, 6, 12.1], [8.25, 7.5, 12.35], "needle", ["north", "east", "west", "south"],
                 uv={"north": [7.75, 8, 8.25, 9.5], "south": [7.75, 8, 8.25, 9.5]}),
            cube("counterweight", [7.5, 5.25, 12.05], [8.5, 6, 12.4], "needle", ["north", "east", "west", "down", "south"],
                 uv={d: [8, 10, 9, 10.75] for d in gi.DIRS}),
            cube("hub", [7.5, 7.5, 11.85], [8.5, 8.5, 12.5], "brass", ["north", "east", "west", "up", "down"]),
        ],
    }


# ----------------------------------------------------------------- output
NEW_TEXTURES = {
    "block/circuit_breaker_slate": tex_slate(),
    "block/circuit_breaker_iron": tex_iron(),
    "block/circuit_breaker_front": tex_front(),
    "block/circuit_breaker_chute": tex_chute(),
    "block/circuit_breaker_parts": tex_parts(),
    "block/circuit_breaker_flag": tex_flag("green"),
    "block/circuit_breaker_flag_tripped": tex_flag("red"),
    "block/synchroscope_dial": tex_synchro_dial(),
    "block/frequency_meter_dial": tex_freq_dial(),
}
SHARED = ["block/knife_switch_copper", "block/gauge_brass", "block/gauge_case", "block/gauge_needle"]

MODELS = {
    "block/circuit_breaker": breaker("voltaic:block/circuit_breaker_flag"),
    "block/circuit_breaker_tripped": breaker("voltaic:block/circuit_breaker_flag_tripped"),
    "block/circuit_breaker/lever": lever(),
    "block/synchroscope": gi.panel_meter("voltaic:block/synchroscope_dial"),
    "block/synchroscope/needle": synchro_needle(),
    "block/frequency_meter": gi.panel_meter("voltaic:block/frequency_meter_dial"),
}


def main():
    for rel, im in NEW_TEXTURES.items():
        im.save(os.path.join(ASSETS, "textures", rel + ".png"))
    gi.TEXTURES.clear()
    gi.TEXTURES.update(NEW_TEXTURES)
    for rel in SHARED:
        gi.TEXTURES[rel] = Image.open(os.path.join(ASSETS, "textures", rel + ".png")).convert("RGBA")
    for rel, m in MODELS.items():
        p = os.path.join(ASSETS, "models", rel + ".json")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
        bb_name = rel.split("/", 1)[1].replace("/", "_")
        with open(os.path.join(ART, bb_name + ".bbmodel"), "w") as fh:
            json.dump(gi.bbmodel(bb_name, m), fh)
    print("wrote", len(NEW_TEXTURES), "textures and", len(MODELS), "models")


if __name__ == "__main__":
    main()
