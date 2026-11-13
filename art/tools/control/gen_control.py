#!/usr/bin/env python3
"""Generates the art/control models: relay, contactor and solenoid switch, each with an
`_on` (energised) variant. Brief: art/BRIEFS.md section 15.

Writes Java block model JSON, 16 px textures and Blockbench .bbmodel sources (textures
embedded), then runs geometry checks of its own (outline box, stud positions, moving parts
clear of the glass, travel between the two variants).

All three hang on a wall: back face at Z 16, front facing north. The outline boxes and stud
centres come from the brief and from RelayBlock / SolenoidSwitchBlock, which anchor cables there.

Run from the repo root:  python3 art/tools/control/gen_control.py
"""
import copy, json, math, os, random, sys

from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
import gen_instruments as gi  # noqa: E402
from gen_instruments import cube, hexc, ramp, BRASS, CREAM  # noqa: E402

ASSETS, ART = gi.ASSETS, gi.ART

# ----------------------------------------------------------------- palettes
COPPER_WIRE = ["#4a1f0e", "#6a2f15", "#8a421f", "#a8562b", "#c2703c", "#d98d55", "#eaa974"]
TAPE = ["#140d08", "#1e140d", "#2a1c12", "#382618", "#47311f", "#573d27"]  # varnished cambric
STEEL = ["#2c3033", "#3a3f43", "#4a5054", "#5b6266", "#6e7579", "#82898d", "#99a0a3"]
SLATE = ["#1d2124", "#24292d", "#2b3135", "#33393e", "#3c4348", "#474e54"]
FIBRE = ["#3a1712", "#4f2019", "#652a20", "#7a3528", "#8e4232"]  # red vulcanised fibre
BAKELITE = ["#0c0a09", "#141110", "#1c1816", "#26201d", "#302924", "#3b322c"]


def noise(pal, base, amp, seed, slope=0.15):
    rnd = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            im.putpixel((u, v), ramp(pal, base - v / 16 * slope + rnd.uniform(-amp, amp)))
    return im


# ----------------------------------------------------------------- textures
def tex_coil():
    """Enamelled copper wire wound round a vertical axis: one turn per pixel row, with a
    highlight on every other row and the odd darker turn."""
    rnd = random.Random(61)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        row = 0.72 if v % 2 == 0 else 0.38
        if rnd.random() < 0.15:
            row -= 0.12
        for u in range(16):
            t = row + rnd.uniform(-0.06, 0.06) - abs(u - 7.5) / 7.5 * 0.08
            im.putpixel((u, v), ramp(COPPER_WIRE, t))
    return im


def tex_tape():
    """Contactor coil wrapped in black varnished cambric tape: diagonal overlap seams and a
    faint sheen, so it reads the same on every face whatever the coil axis."""
    rnd = random.Random(62)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.5 - v / 16 * 0.15 + rnd.uniform(-0.06, 0.06)
            k = (u + v) % 5
            if k == 0:
                t = 0.12          # seam shadow
            elif k == 1:
                t += 0.32         # lapped edge catching the light
            im.putpixel((u, v), ramp(TAPE, t))
    return im


def tex_steel():
    """Bare soft iron (armatures, pole faces, plungers): grey with fine horizontal grinding marks."""
    rnd = random.Random(63)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        row = rnd.uniform(-0.05, 0.05)
        for u in range(16):
            t = 0.58 - (u + v) / 30 * 0.2 + row + rnd.uniform(-0.03, 0.03)
            if rnd.random() < 0.02:
                t -= 0.15        # pitting
            im.putpixel((u, v), ramp(STEEL, t))
    return im


def tex_brass_aged():
    """Dull, darkened brass for the relay's cover frame, so it doesn't outshine the terminals."""
    rnd = random.Random(69)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.5 - (u + v) / 30 * 0.3 + rnd.uniform(-0.06, 0.06)
            im.putpixel((u, v), ramp(BRASS, t))
    return im


def tex_fibre():
    return noise(FIBRE, 0.6, 0.07, 64)


def tex_bakelite():
    im = noise(BAKELITE, 0.55, 0.06, 65)
    rnd = random.Random(66)
    for _ in range(5):
        im.putpixel((rnd.randrange(16), rnd.randrange(16)), ramp(BAKELITE, 0.95))
    return im


def tex_glass():
    """Cutout glass: clear, with two diagonal glints and a few specks, like vanilla glass but
    sparser so the mechanism behind stays readable."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    glint, faint = hexc("#d3dfe4"), hexc("#9fb2bc")
    for i in range(4):
        im.putpixel((3 + i, 6 - i), glint if i in (1, 2) else faint)
    for i in range(2):
        im.putpixel((11 + i, 13 - i), faint)
    return im


def tex_chute():
    """Slate arc chute: splitter slots every other pixel, dark throat at the bottom edge."""
    rnd = random.Random(67)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            if u % 2 == 1:
                t = 0.1 + rnd.uniform(0, 0.08)
            else:
                t = 0.62 - v / 16 * 0.2 + rnd.uniform(-0.06, 0.06)
            im.putpixel((u, v), ramp(SLATE, t))
    for u in range(16):
        im.putpixel((u, 0), ramp(SLATE, 0.95))
    return im


def tex_plate():
    """Cream enamel nameplate with two lines of lettering (contactor)."""
    im = Image.new("RGBA", (16, 16), hexc(CREAM["base"]))
    for u in range(16):
        im.putpixel((u, 0), hexc(CREAM["deep"]))
        im.putpixel((u, 15), hexc(CREAM["deep"]))
    rnd = random.Random(68)
    for v in (4, 6, 9, 11):
        for u in range(2, 14):
            if rnd.random() < 0.7:
                im.putpixel((u, v), hexc(CREAM["ink"]))
    for u in range(3, 13):
        im.putpixel((u, 13), hexc(CREAM["red"]))
    return im


NEW_TEXTURES = {
    "block/control_coil": tex_coil(),
    "block/control_tape": tex_tape(),
    "block/control_steel": tex_steel(),
    "block/control_fibre": tex_fibre(),
    "block/control_bakelite": tex_bakelite(),
    "block/control_glass": tex_glass(),
    "block/control_chute": tex_chute(),
    "block/control_plate": tex_plate(),
    "block/control_brass_aged": tex_brass_aged(),
}
SHARED = ["block/knife_switch_copper", "block/gauge_brass", "block/circuit_breaker_slate",
          "block/circuit_breaker_iron"]

TEX = {
    "slate": "voltaic:block/circuit_breaker_slate",
    "iron": "voltaic:block/circuit_breaker_iron",
    "copper": "voltaic:block/knife_switch_copper",
    "brass": "voltaic:block/gauge_brass",
    "coil": "voltaic:block/control_coil",
    "tape": "voltaic:block/control_tape",
    "steel": "voltaic:block/control_steel",
    "fibre": "voltaic:block/control_fibre",
    "bakelite": "voltaic:block/control_bakelite",
    "glass": "voltaic:block/control_glass",
    "chute": "voltaic:block/control_chute",
    "plate": "voltaic:block/control_plate",
    "frame": "voltaic:block/control_brass_aged",
}

ALL = gi.DIRS
FRONT5 = ["north", "east", "west", "up", "down"]  # everything but the side against the plate


def model(els, keys, render_type=None):
    used = {"particle": TEX["slate"]}
    used.update({k: TEX[k] for k in keys})
    m = {"credit": "Create: Voltaic, generated by art/tools/control/gen_control.py", "parent": "block/block"}
    if render_type:
        m["render_type"] = render_type
    m.update({"textures": used, "elements": els, "display": gi.BLOCK_DISPLAY})
    return m


def stud(name, x, y, z_tip, washer=2.0, nut=1.5, tex="brass"):
    """Terminal: brass washer on the plate (z 13.5..14), hex nut, copper screw tip in front.
    Centred on (x, y); the tip reaches z_tip."""
    w, n = washer / 2, nut / 2
    return [
        cube(f"{name}_washer", [x - w, y - w, 13.5], [x + w, y + w, 14], tex, FRONT5),
        cube(f"{name}_nut", [x - n, y - n, z_tip + 0.5], [x + n, y + n, 13.5], tex, FRONT5),
        cube(f"{name}_tip", [x - 0.25, y - 0.25, z_tip], [x + 0.25, y + 0.25, z_tip + 0.5], "copper", FRONT5),
    ]


def screw(name, x, y, s=0.75):
    return cube(name, [x, y, 13.75], [x + s, y + s, 14], "brass", FRONT5)


def shift(els, dy=0.0, dz=0.0):
    out = copy.deepcopy(els)
    for e in out:
        e["from"][1] += dy; e["to"][1] += dy
        e["from"][2] += dz; e["to"][2] += dz
        e["from"] = gi.r4(e["from"]); e["to"] = gi.r4(e["to"])
        for d, f in e["faces"].items():
            if "uv" in f and not f.get("_fixed"):
                f["uv"] = gi.r4(gi.auto_uv(d, e["from"], e["to"]))
    return out


def rotate(els, angle, origin):
    out = copy.deepcopy(els)
    for e in out:
        e["rotation"] = {"angle": angle, "axis": "x", "origin": origin}
    return out


# ----------------------------------------------------------------- relay
RELAY_HINGE = [8, 9.75, 13.5]   # armature pivot: bottom-back edge, on top of the yoke
RELAY_OPEN_ANGLE = 22.5          # vanilla element rotations come in 22.5 deg steps


def relay(on):
    els = [cube("slate_plate", [2, 1, 14], [14, 15, 16], "slate", ALL, cull=["south"])]
    els += [screw("screw_bl", 2.5, 1.5), screw("screw_br", 12.75, 1.5), screw("screw_top", 7.625, 13.5)]
    # cover base (black bakelite) the mechanism and glass sit on
    els.append(cube("cover_base", [3, 3.25, 13.5], [13, 12.75, 14], "bakelite", FRONT5))
    # magnet: L-shaped soft-iron yoke, vertical coil between fibre cheeks, pole face on top
    els.append(cube("yoke_back", [6, 4, 12.75], [10, 9.75, 13.5], "steel", FRONT5))
    els.append(cube("yoke_foot", [6, 4, 9.75], [10, 4.75, 12.75], "steel", ["north", "east", "west", "up", "down"]))
    els.append(cube("coil_cheek_bottom", [6.25, 4.75, 9.75], [9.75, 5.25, 12.75], "fibre", FRONT5))
    els.append(cube("coil", [6.5, 5.25, 10], [9.5, 8.75, 12.5], "coil", ["north", "east", "west"]))
    els.append(cube("coil_cheek_top", [6.25, 8.75, 9.75], [9.75, 9.25, 12.75], "fibre", FRONT5))
    els.append(cube("pole_face", [7, 9.25, 10.5], [9, 9.75, 12], "steel", ["north", "east", "west", "up"]))
    # hinge knuckles either side of the armature
    for i, x in enumerate((5.5, 10)):
        els.append(cube(f"hinge_{i}", [x, 9.5, 12.75], [x + 0.5, 10.75, 13.5], "brass", FRONT5))
    # fixed contacts on brass brackets from the base, either side of the coil
    for side, x in (("l", 4), ("r", 10.5)):
        els.append(cube(f"fixed_contact_{side}", [x, 7, 9], [x + 1.5, 7.75, 9.75], "brass", FRONT5))
        els.append(cube(f"contact_bracket_{side}", [x + 0.25, 7, 9.75], [x + 1.25, 7.75, 13.5], "brass",
                        ["east", "west", "up", "down"]))
    # moving part: armature, fibre lifter hanging from its nose, copper contact blade under it.
    # Modelled closed (on); the open variant swings it up about RELAY_HINGE.
    moving = [
        cube("armature", [6, 9.75, 9], [10, 10.5, 13.5], "steel", ["north", "east", "west", "up", "down"]),
        cube("lifter", [7, 8.25, 9], [9, 9.75, 9.75], "fibre", ["north", "east", "west", "down", "south"]),
        cube("contact_blade", [4, 7.75, 9], [12, 8.25, 9.75], "copper", ALL),
    ]
    els += moving if on else rotate(moving, RELAY_OPEN_ANGLE, RELAY_HINGE)
    # terminals: coil pair at the bottom, line and load at the top (outside the cover)
    els += stud("stud_coil_a", 6.5, 2, 12)
    els += stud("stud_coil_b", 9.5, 2, 12)
    els += stud("stud_line", 3.75, 14, 12)
    els += stud("stud_load", 12.25, 14, 12)
    # glass cover: brass front bezel and corner posts, cutout glass box
    for name, f, t in [("bezel_top", [3, 12.25, 8], [13, 12.75, 8.5]), ("bezel_bottom", [3, 3.25, 8], [13, 3.75, 8.5]),
                       ("bezel_left", [12.5, 3.75, 8], [13, 12.25, 8.5]), ("bezel_right", [3, 3.75, 8], [3.5, 12.25, 8.5])]:
        els.append(cube(name, f, t, "frame", FRONT5))
    for i, (x, y) in enumerate([(3, 3.25), (12.5, 3.25), (3, 12.25), (12.5, 12.25)]):
        els.append(cube(f"cover_post_{i}", [x, y, 8.5], [x + 0.5, y + 0.5, 13.5], "frame", ["east", "west", "up", "down"]))
    els.append(cube("glass", [3.25, 3.5, 8.25], [12.75, 12.5, 13.5], "glass", FRONT5))
    return model(els, ["slate", "copper", "brass", "coil", "steel", "fibre", "bakelite", "glass", "frame"],
                 render_type="minecraft:cutout")


# ----------------------------------------------------------------- contactor
CONTACTOR_TRAVEL = 1.5  # px the carrier moves back towards the panel when energised


def contactor(on):
    els = [cube("slate_panel", [1, 0, 14], [15, 16, 16], "slate", ALL, cull=["south", "up", "down"])]
    els += [screw("screw_bl", 1.5, 0.75), screw("screw_br", 13.75, 0.75),
            screw("screw_tl", 1.5, 14.5), screw("screw_tr", 13.75, 14.5)]
    els.append(cube("nameplate", [10, 0.5, 13.75], [13.5, 2.25, 14], "plate", FRONT5,
                    uv={d: [0, 0, 16, 16] if d == "north" else [1, 1, 2, 2] for d in FRONT5}))
    # cast-iron magnet frame: back plate and two cheeks
    els.append(cube("frame_back", [3, 2.5, 13], [13, 10.5, 14], "iron", FRONT5))
    for i, x in enumerate((3, 12)):
        els.append(cube(f"frame_cheek_{i}", [x, 2.5, 9.25], [x + 1, 10.5, 13], "iron", FRONT5))
    # big taped coil, axis along Z, red fibre front flange, soft-iron pole face
    els.append(cube("coil", [4.5, 3.25, 9.5], [11.5, 9.75, 13], "tape", ["east", "west", "up", "down"]))
    els.append(cube("coil_flange", [4.25, 3, 9], [11.75, 10, 9.5], "fibre", FRONT5))
    els.append(cube("pole_face", [6.25, 5, 8.75], [9.75, 8, 9], "steel", FRONT5))
    # fixed contacts: four copper fingers on studs through the slate, two per bridge
    for i, x in enumerate((3, 6, 9, 12)):
        els.append(cube(f"fixed_contact_{i}", [x, 10.5, 9.5], [x + 1, 12.5, 14], "copper", FRONT5))
    # straps: line and load studs down to the outer fingers, link between the inner pair
    els.append(cube("strap_line", [3, 12.5, 13.25], [4, 14, 14], "copper", ["north", "east", "west"]))
    els.append(cube("strap_load", [12, 12.5, 13.25], [13, 14, 14], "copper", ["north", "east", "west"]))
    els.append(cube("link_inner", [7, 11.25, 12], [9, 11.75, 13], "copper", ["north", "up", "down"]))
    # slate arc chute above the contacts on two iron brackets
    els.append(cube("arc_chute", [2, 13, 7.5], [14, 15.5, 11.5], {"north": "chute", "up": "chute", "east": "slate",
                                                                  "west": "slate", "down": "slate", "south": "slate"},
                    ALL))
    for i, x in enumerate((5, 9.5)):
        els.append(cube(f"chute_bracket_{i}", [x, 13.25, 11.5], [x + 1.5, 14.75, 14], "iron", ["east", "west", "up", "down"]))
    # moving carrier: soft-iron armature, bakelite arm and crossbar, two copper bridges that show
    # above the crossbar. Modelled closed (on, armature on the pole face); the open variant sits
    # CONTACTOR_TRAVEL forward.
    moving = [
        cube("armature", [5.5, 3.5, 7.75], [10.5, 9.5, 8.75], "steel", ALL),
        cube("armature_bolt", [7.5, 6, 7.5], [8.5, 7, 7.75], "brass", FRONT5),
        cube("carrier_arm", [7.25, 9.5, 7.75], [8.75, 10.75, 8.75], "bakelite", ["north", "east", "west", "south"]),
        cube("crossbar", [2.5, 10.75, 7.75], [13.5, 11.5, 8.75], "bakelite", ALL),
        cube("bridge_l", [3, 10.75, 8.75], [7, 12.25, 9.5], "copper", ["north", "east", "west", "up", "down", "south"]),
        cube("bridge_r", [9, 10.75, 8.75], [13, 12.25, 9.5], "copper", ["north", "east", "west", "up", "down", "south"]),
    ]
    els += moving if on else shift(moving, dz=-CONTACTOR_TRAVEL)
    els += stud("stud_line", 3.75, 15, 11.5)
    els += stud("stud_load", 12.25, 15, 11.5)
    els += stud("stud_coil", 8, 1, 11.5)
    return model(els, ["slate", "iron", "copper", "brass", "tape", "steel", "fibre", "bakelite", "chute", "plate"])


# ----------------------------------------------------------------- solenoid switch
SOLENOID_TRAVEL = 1.5  # px the plunger and blade drop when energised


def solenoid_switch(on):
    els = [cube("slate_plate", [4, 2, 14], [12, 14, 16], "slate", ALL, cull=["south"])]
    els += [screw("screw_tl", 4.5, 12.75), screw("screw_tr", 10.75, 12.75),
            screw("screw_bl", 4.5, 2.25), screw("screw_br", 10.75, 2.25)]
    # iron frame: foot and two side bars holding the solenoid off the plate
    els.append(cube("frame_foot", [5, 4, 11.25], [11, 4.5, 14], "iron", FRONT5))
    for i, x in enumerate((5, 10.5)):
        els.append(cube(f"frame_bar_{i}", [x, 4.5, 12.5], [x + 0.5, 9, 14], "iron", FRONT5))
    # solenoid: copper winding between fibre cheeks, vertical axis
    els.append(cube("coil_cheek_bottom", [5.75, 4.5, 11.25], [10.25, 5, 13.75], "fibre", FRONT5))
    els.append(cube("coil", [6, 5, 11.5], [10, 8, 13.5], "coil", ["north", "east", "west"]))
    els.append(cube("coil_cheek_top", [5.75, 8, 11.25], [10.25, 8.5, 13.75], "fibre", FRONT5))
    # brass fixed contacts either side of the plunger; strap from the right one to the load stud
    els.append(cube("fixed_contact_l", [5.25, 9.25, 11.75], [6.5, 10, 14], "brass", FRONT5))
    els.append(cube("fixed_contact_r", [9.5, 9.25, 11.75], [10.75, 10, 14], "brass", FRONT5))
    els.append(cube("strap_top", [10.75, 9.25, 13.5], [11.75, 10, 14], "copper", ["north", "east", "up", "down"]))
    els.append(cube("strap_side", [11, 3.5, 13.5], [11.75, 9.25, 14], "copper", ["north", "east", "west"]))
    els.append(cube("strap_foot", [9, 3, 13.5], [11.75, 3.5, 14], "copper", ["north", "east", "up", "down"]))
    # moving part: plunger, fibre head, copper blade, and the braid up to the line stud.
    # Modelled open (off); the on variant drops it SOLENOID_TRAVEL px onto the contacts.
    moving = [
        cube("plunger", [7.25, 7.5, 11.75], [8.75, 10.75, 13.25], "steel", ["north", "east", "west"]),
        cube("plunger_head", [7, 10.75, 11.5], [9, 11.5, 13.5], "fibre", FRONT5),
        cube("blade", [5, 11.5, 11.75], [11, 12, 12.75], "copper", ALL),
    ]
    els += shift(moving, dy=-SOLENOID_TRAVEL) if on else moving
    # flexible braid from the blade up to the line stud: stretches when the blade drops
    by = 12 - (SOLENOID_TRAVEL if on else 0)
    els.append(cube("braid", [7.5, by, 12.75], [8.5, 12.5, 13.5], "copper", ["north", "east", "west"]))
    els += stud("stud_line", 8, 13.25, 12, washer=1.5, nut=1.0)
    els += stud("stud_load", 8, 3, 12)
    return model(els, ["slate", "iron", "copper", "brass", "coil", "steel", "fibre"])


MODELS = {
    "block/relay": relay(False),
    "block/relay_on": relay(True),
    "block/contactor": contactor(False),
    "block/contactor_on": contactor(True),
    "block/solenoid_switch": solenoid_switch(False),
    "block/solenoid_switch_on": solenoid_switch(True),
}

# ----------------------------------------------------------------- checks
OUTLINE = {"relay": ([2, 1, 8], [14, 15, 16]), "contactor": ([1, 0, 6], [15, 16, 16]),
           "solenoid_switch": ([4, 2, 11], [12, 14, 16])}
# stud centres the code anchors cables at (x, y), and the anchor z from RelayBlock / SolenoidSwitchBlock
STUDS = {"relay": [("stud_coil_a", 6.5, 2), ("stud_coil_b", 9.5, 2), ("stud_line", 3.75, 14), ("stud_load", 12.25, 14)],
         "contactor": [("stud_line", 3.75, 15), ("stud_load", 12.25, 15), ("stud_coil", 8, 1)],
         "solenoid_switch": [("stud_line", 8, 13.25), ("stud_load", 8, 3)]}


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
        base = name.replace("_on", "")
        lo, hi = OUTLINE[base]
        for e in m["elements"]:
            for p in corners(e):
                if any(p[k] < lo[k] - 1e-6 or p[k] > hi[k] + 1e-6 for k in range(3)):
                    problems.append(f"{name}: {e['name']} leaves the outline at {[round(c, 2) for c in p]}")
                    break
            for d, f in e["faces"].items():
                if f["texture"][1:] not in m["textures"]:
                    problems.append(f"{name}: {e['name']}.{d} uses undefined texture {f['texture']}")
        byname = {e["name"]: e for e in m["elements"]}
        for sname, x, y in STUDS[base]:
            nut = byname[sname + "_nut"]
            cx = (nut["from"][0] + nut["to"][0]) / 2
            cy = (nut["from"][1] + nut["to"][1]) / 2
            if abs(cx - x) > 1e-6 or abs(cy - y) > 1e-6:
                problems.append(f"{name}: {sname} centred at ({cx}, {cy}), brief says ({x}, {y})")
        if base == "relay":  # the swinging blade must stay behind the glass front (z 8.25)
            for e in m["elements"]:
                if e.get("rotation") and min(p[2] for p in corners(e)) < 8.25:
                    problems.append(f"{name}: {e['name']} pokes through the glass")
    # contact made in the on variants, a visible gap in the off ones
    def el(n, e):
        return next(x for x in MODELS["block/" + n]["elements"] if x["name"] == e)
    gap_relay = min(p[1] for p in corners(el("relay", "contact_blade"))) - el("relay", "fixed_contact_l")["to"][1]
    if abs(el("relay_on", "contact_blade")["from"][1] - el("relay_on", "fixed_contact_l")["to"][1]) > 1e-6:
        problems.append("relay_on: blade not on the fixed contacts")
    if abs(el("contactor_on", "bridge_l")["to"][2] - el("contactor_on", "fixed_contact_0")["from"][2]) > 1e-6:
        problems.append("contactor_on: bridges not on the fixed contacts")
    if abs(el("contactor_on", "armature")["to"][2] - el("contactor_on", "pole_face")["from"][2]) > 1e-6:
        problems.append("contactor_on: armature not on the pole face")
    if abs(el("solenoid_switch_on", "blade")["from"][1] - el("solenoid_switch_on", "fixed_contact_l")["to"][1]) > 1e-6:
        problems.append("solenoid_switch_on: blade not on the contacts")
    print(f"relay open gap {gap_relay:.2f} px, contactor gap {CONTACTOR_TRAVEL} px, solenoid gap {SOLENOID_TRAVEL} px")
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
    if m.get("render_type"):
        bb["unhandled_root_fields"] = {"render_type": m["render_type"]}
    return bb


def main():
    for rel, im in NEW_TEXTURES.items():
        im.save(os.path.join(ASSETS, "textures", rel + ".png"))
    gi.TEXTURES.clear()
    gi.TEXTURES.update(NEW_TEXTURES)
    for rel in SHARED:
        gi.TEXTURES[rel] = Image.open(os.path.join(ASSETS, "textures", rel + ".png")).convert("RGBA")
    for rel, m in MODELS.items():
        p = os.path.join(ASSETS, "models", rel + ".json")
        with open(p, "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
        bb_name = rel.split("/", 1)[1]
        with open(os.path.join(ART, bb_name + ".bbmodel"), "w") as fh:
            json.dump(bbmodel(bb_name, m), fh)
    print("wrote", len(NEW_TEXTURES), "textures and", len(MODELS), "models")
    return 1 if check() else 0


if __name__ == "__main__":
    sys.exit(main())
