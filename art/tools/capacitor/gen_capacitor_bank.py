#!/usr/bin/env python3
"""Generates the capacitor bank: `capacitor_bank` (all step lamps dark) and `capacitor_bank_1`
.. `capacitor_bank_4` (that many steps in: lamps lit full-bright amber, contactors pulled in).
Spec: /mnt/project-files/capacitor/art-spec.md (rack of four oil-filled cans on an angle-iron
frame, contactor panel with four step lamps on the front, binding posts on top at the back).

Writes the Java block models, the item model, the `capacitor_*` textures and Blockbench
.bbmodel sources (textures embedded), then checks its own geometry: everything inside the
block, the binding posts centred on the cable anchor (8, 16, 12) with caps flush with the top,
lamp and contactor state per step, and the strap/bus runs touching the bushings they serve.
Run art/tools/check_model.py with NO_SHAFT=1 on the output for the z-fighting check.

Run from the repo root:  python3 art/tools/capacitor/gen_capacitor_bank.py
"""
import copy, json, os, random, sys

from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
import gen_instruments as gi  # noqa: E402
from gen_instruments import cube, hexc, ramp  # noqa: E402

ASSETS, ART = gi.ASSETS, gi.ART

# ----------------------------------------------------------------- palettes
CAN_GREY = ["#3c4144", "#4b5154", "#5b6265", "#6b7376", "#7c8487", "#8e9699", "#a3aaad"]  # ANSI-70-ish paint
PORCELAIN = ["#2a140b", "#3d1d10", "#552916", "#6e361d", "#874527", "#a35a36", "#c27b55"]  # chocolate glaze
AMBER_DARK = ["#1c0d04", "#2b1406", "#3c1d08", "#4f270b", "#63320f", "#8a5420"]
AMBER_LIT = ["#d15a05", "#ec760c", "#fb9217", "#ffa92c", "#ffc04f", "#ffd57e", "#ffe7b0"]
OIL = ["#2a2116", "#3b2f1f"]


# ----------------------------------------------------------------- textures
def tex_can():
    """Grey-painted sheet steel: soft top-to-bottom falloff, a faint vertical weld seam, a few
    paint chips, and dark oil weep along the bottom rows where the can meets the bearers."""
    rnd = random.Random(301)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.56 - v / 16 * 0.16 + rnd.uniform(-0.04, 0.04)
            if u == 11:
                t -= 0.10       # seam shadow
            elif u == 12:
                t += 0.07       # seam bead highlight
            im.putpixel((u, v), ramp(CAN_GREY, t))
    for _ in range(3):          # small chips showing darker primer
        u, v = rnd.randrange(16), rnd.randrange(2, 13)
        im.putpixel((u, v), ramp(CAN_GREY, 0.3))
    for u in range(16):         # oil weep / grime at the foot
        if rnd.random() < 0.55:
            im.putpixel((u, 15), hexc(OIL[rnd.randrange(2)]))
        if rnd.random() < 0.2:
            im.putpixel((u, 14), hexc(OIL[1]))
    return im


def tex_porcelain():
    """Brown glazed porcelain: dark body with glossy streaks catching the light."""
    rnd = random.Random(302)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.5 - v / 16 * 0.15 + rnd.uniform(-0.05, 0.05)
            if (u + 2 * v) % 7 == 0:
                t += 0.3        # glaze sheen
            im.putpixel((u, v), ramp(PORCELAIN, t))
    return im


def tex_lamp(lit):
    """Jewel lens. The lamps sample the 2 x 2 texels at u, v 7..9 (front) and 7..9 x 8..9 (sides),
    so those four carry the read: a small glint on the dark lens, a hot pale corner on the lit one.
    The rest of the sheet is a matching gradient so mipmaps average to the right colour."""
    pal = AMBER_LIT if lit else AMBER_DARK
    rnd = random.Random(303 + lit)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = (0.5 if lit else 0.45) - (u + v - 15) / 60 + rnd.uniform(-0.03, 0.03)
            im.putpixel((u, v), ramp(pal, t))
    core = {(7, 7): 0.82, (8, 7): 0.58, (7, 8): 0.55, (8, 8): 0.42} if lit else \
           {(7, 7): 0.95, (8, 7): 0.5, (7, 8): 0.45, (8, 8): 0.3}
    for (u, v), t in core.items():
        im.putpixel((u, v), ramp(pal, t))
    return im


NEW_TEXTURES = {
    "block/capacitor_can": tex_can(),
    "block/capacitor_porcelain": tex_porcelain(),
    "block/capacitor_lamp": tex_lamp(False),
    "block/capacitor_lamp_on": tex_lamp(True),
}
SHARED = ["block/circuit_breaker_iron", "block/circuit_breaker_slate", "block/control_bakelite",
          "block/control_tape", "block/control_fibre", "block/control_plate", "block/knife_switch_copper",
          "block/gauge_brass", "block/pcb_parts"]

TEX = {
    "can": "voltaic:block/capacitor_can",
    "porcelain": "voltaic:block/capacitor_porcelain",
    "lamp": "voltaic:block/capacitor_lamp",
    "lamp_on": "voltaic:block/capacitor_lamp_on",
    "frame": "voltaic:block/circuit_breaker_iron",   # dark green enamel angle iron
    "slate": "voltaic:block/circuit_breaker_slate",
    "bakelite": "voltaic:block/control_bakelite",
    "tape": "voltaic:block/control_tape",
    "fibre": "voltaic:block/control_fibre",
    "plate": "voltaic:block/control_plate",
    "copper": "voltaic:block/knife_switch_copper",
    "brass": "voltaic:block/gauge_brass",
    "parts": "voltaic:block/pcb_parts",
}

ALL = gi.DIRS
GLOW = {"shade": False, "neoforge_data": {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}}

# ----------------------------------------------------------------- layout (authored facing NORTH)
ANCHOR = (8, 16, 12)                     # cable anchor, CapacitorBankBlock.portAnchor
POSTS = {"pos": ANCHOR[0] - 1.25, "neg": ANCHOR[0] + 1.25}
CANS = [2.75, 6.25, 9.75, 13.25]         # can centres in X, 3 px wide, 0.5 px apart
CAN_W = 3.0
CAN_Y = (1.5, 11.5)
CAN_Z = (4.0, 11.5)
BUSH_Z = {"front": 6.0, "back": 9.5}     # bushing centres in Z (front: to contactor, back: common bus)
STRAP_Y = (14.0, 14.25)                  # straps and the common bus pass through the brass bushing caps
PANEL = {"x": (0.5, 15.5), "y": (2.0, 9.5), "z": (2.0, 3.0)}
LAMP_Y = 8.0
STEP_ORDER = [13.25, 9.75, 6.25, 2.75]   # step 1 is the lamp on the viewer's left when facing the front
CONTACTOR_TRAVEL = 0.5


def angle_upright(name, x0, z0, sx, sz, zdepth=1.5):
    """L-section corner upright from y 0.5 to 13.5. (x0, z0) is the outer corner, sx/sz point
    inwards. One flange runs along X on the outer Z face, the other along Z on the outer X face."""
    def span(a, d, s):
        return (a, a + d) if s > 0 else (a - d, a)
    fx = span(x0, 1.5, sx); fz = span(z0, 0.5, sz)
    gx = span(x0, 0.5, sx); gz0 = z0 + 0.5 * sz; gz = span(gz0, zdepth - 0.5, sz)
    inner_x = "south" if sz > 0 else "north"
    return [
        cube(f"{name}_flange_x", [fx[0], 0.5, fz[0]], [fx[1], 13.5, fz[1]], "frame",
             [d for d in ALL if d not in ("up", "down")]),
        cube(f"{name}_flange_z", [gx[0], 0.5, gz[0]], [gx[1], 13.5, gz[1]], "frame",
             [d for d in ALL if d not in ("up", "down", "north" if sz > 0 else "south")]),
    ]


def frame():
    els = []
    # corner uprights; the front pair's Z flanges are 3 px deep and hold the panel between them
    els += angle_upright("upright_nw", 0, 0, 1, 1, zdepth=3)
    els += angle_upright("upright_ne", 16, 0, -1, 1, zdepth=3)
    els += angle_upright("upright_sw", 0, 16, 1, -1)
    els += angle_upright("upright_se", 16, 16, -1, -1)
    for lvl, (hy, vy) in (("top", ((13.5, 14), (12, 13.5))), ("bottom", ((0, 0.5), (0.5, 2)))):
        cull = ["down"] if lvl == "bottom" else []
        # front and back rails along X: horizontal flange the full width, vertical flange outside
        for side, (hz, vz) in (("front", ((0, 1.5), (0, 0.5))), ("back", ((14.5, 16), (15.5, 16)))):
            els.append(cube(f"rail_{lvl}_{side}_h", [0, hy[0], hz[0]], [16, hy[1], hz[1]], "frame", ALL, cull=cull))
            els.append(cube(f"rail_{lvl}_{side}_v", [1.5, vy[0], vz[0]], [14.5, vy[1], vz[1]], "frame",
                            ["north", "south", "down" if lvl == "top" else "up"]))
        # side rails along Z between them (vertical flange starts behind the front uprights' deep flanges)
        for side, (hx, vx) in (("west", ((0, 1.5), (0, 0.5))), ("east", ((14.5, 16), (15.5, 16)))):
            els.append(cube(f"rail_{lvl}_{side}_h", [hx[0], hy[0], 1.5], [hx[1], hy[1], 14.5], "frame",
                            ["east", "west", "up", "down"], cull=cull))
            els.append(cube(f"rail_{lvl}_{side}_v", [vx[0], vy[0], 3.0], [vx[1], vy[1], 14.5], "frame",
                            ["east", "west", "down" if lvl == "top" else "up"]))
    # two cross bearers (channel) the cans stand on
    for i, z in enumerate((5.0, 9.0)):
        els.append(cube(f"bearer_{i}", [1.5, 0, z], [14.5, 1.5, z + 1.5], "frame",
                        ["north", "south", "up", "down"], cull=["down"]))
    return els


def can(i, cx):
    x0, x1 = cx - CAN_W / 2, cx + CAN_W / 2
    els = [
        cube(f"can_{i}", [x0, CAN_Y[0], CAN_Z[0]], [x1, CAN_Y[1], CAN_Z[1]], "can",
             ["north", "east", "south", "west"]),
        cube(f"can_{i}_lid", [x0 - 0.125, CAN_Y[1], CAN_Z[0] - 0.25], [x1 + 0.125, CAN_Y[1] + 0.5, CAN_Z[1] + 0.25],
             "can", ALL),
    ]
    for where, bz in BUSH_Z.items():
        p = f"can_{i}_bushing_{where}"
        els += [
            cube(p + "_flange", [cx - 0.75, 12, bz - 0.75], [cx + 0.75, 12.25, bz + 0.75], "frame",
                 ["north", "east", "south", "west", "up"]),
            cube(p + "_body", [cx - 0.5, 12.25, bz - 0.5], [cx + 0.5, 13.75, bz + 0.5], "porcelain",
                 ["north", "east", "south", "west"]),
            cube(p + "_shed_0", [cx - 0.75, 12.5, bz - 0.75], [cx + 0.75, 12.75, bz + 0.75], "porcelain", ALL),
            cube(p + "_shed_1", [cx - 0.75, 13.0, bz - 0.75], [cx + 0.75, 13.25, bz + 0.75], "porcelain", ALL),
            cube(p + "_cap", [cx - 0.375, 13.75, bz - 0.375], [cx + 0.375, 14.75, bz + 0.375], "brass",
                 ["north", "east", "south", "west", "up"]),
        ]
    # front strap: from the front bushing cap forward, then down behind the panel to its contactor
    els.append(cube(f"can_{i}_strap_h", [cx - 0.25, STRAP_Y[0], 3.25], [cx + 0.25, STRAP_Y[1], BUSH_Z["front"]],
                    "copper", ["east", "west", "up", "down"]))
    els.append(cube(f"can_{i}_strap_v", [cx - 0.25, PANEL["y"][1], 3.0], [cx + 0.25, STRAP_Y[1], 3.25],
                    "copper", ["north", "east", "west", "up", "south"]))
    return els


def bus():
    """Common bus across the back bushings, tail to the (-) post under the terminal board, and the
    cambric-insulated feeder from the (+) post down the back into the base, where it runs to the
    contactor panel's line bar."""
    bz0, bz1 = BUSH_Z["back"] - 0.25, BUSH_Z["back"] + 0.25
    nx = POSTS["neg"]
    return [
        cube("common_bus", [CANS[0] - 0.125, STRAP_Y[0], bz0], [CANS[-1] + 0.125, STRAP_Y[1], bz1], "copper",
             ["north", "south", "up", "down"]),
        cube("common_tail", [nx - 0.25, STRAP_Y[0], bz1], [nx + 0.25, STRAP_Y[1], 11.0], "copper",
             ["east", "west", "up", "down"]),
        cube("line_feeder", [POSTS["pos"] - 0.375, 1.5, 11.75], [POSTS["pos"] + 0.375, 14.0, 12.5], "tape",
             ["north", "east", "south", "west"]),
    ]


def terminal_board():
    """Red fibre board bolted to the top back rail, carrying a red (+) and a black (-) brass binding
    post either side of the anchor, caps ending flush with the top face."""
    ax, _, az = ANCHOR
    els = [cube("terminal_board", [5, 14, 11], [11, 14.5, 15.5], "fibre", ["north", "east", "west", "up", "down"])]
    for sign, cap in (("pos", [0, 8, 2, 10]), ("neg", [2, 8, 4, 10])):
        px = POSTS[sign]
        els.append(cube(f"post_{sign}_base", [px - 0.75, 14.5, az - 0.75], [px + 0.75, 14.75, az + 0.75], "brass",
                        ["north", "east", "south", "west", "up"]))
        fs = ["north", "east", "south", "west", "up"]
        els.append(cube(f"post_{sign}_cap", [px - 0.625, 14.75, az - 0.625], [px + 0.625, 16, az + 0.625], "parts",
                        fs, uv={d: cap for d in fs}))
    return els


def panel(steps):
    els = [cube("panel", [PANEL["x"][0], PANEL["y"][0], PANEL["z"][0]], [PANEL["x"][1], PANEL["y"][1], PANEL["z"][1]],
                "slate", ["north", "south", "up", "down"])]
    for k, cx in enumerate(STEP_ORDER, start=1):
        on = k <= steps
        # step lamp: brass bezel, amber jewel
        els.append(cube(f"lamp_{k}_bezel", [cx - 1.25, LAMP_Y - 1.25, 1.5], [cx + 1.25, LAMP_Y + 1.25, 2.0], "brass",
                        ["north", "east", "west", "up", "down"]))
        jewel_uv = {d: [7, 7, 9, 9] for d in ("north", "east", "west", "up", "down")}
        for d in ("east", "west", "up", "down"):
            jewel_uv[d] = [7, 8, 9, 9]
        lamp = cube(f"lamp_{k}", [cx - 0.75, LAMP_Y - 0.75, 0.75], [cx + 0.75, LAMP_Y + 0.75, 1.5],
                    "lamp_on" if on else "lamp", ["north", "east", "west", "up", "down"], uv=jewel_uv)
        if on:
            lamp.update(copy.deepcopy(GLOW))
        els.append(lamp)
        # contactor under it: bakelite base, taped coil, fixed fingers, moving copper bridge on a stem
        p = f"contactor_{k}"
        els.append(cube(p + "_base", [cx - 1.25, 2.5, 1.5], [cx + 1.25, 6.25, 2.0], "bakelite",
                        ["north", "east", "west", "up", "down"]))
        els.append(cube(p + "_coil", [cx - 0.875, 3.0, 0.75], [cx + 0.875, 4.5, 1.5], "tape",
                        ["north", "east", "west", "up", "down"]))
        for s, (a, b) in (("l", (cx - 1.125, cx - 0.625)), ("r", (cx + 0.625, cx + 1.125))):
            els.append(cube(f"{p}_finger_{s}", [a, 4.75, 1.25], [b, 5.75, 1.5], "copper",
                            ["north", "east", "west", "up", "down"]))
        bz = 0.75 if on else 0.75 - CONTACTOR_TRAVEL
        els.append(cube(p + "_bridge", [cx - 1.125, 4.75, bz], [cx + 1.125, 5.75, bz + 0.5], "copper",
                        ["north", "east", "west", "up", "down"] + ([] if on else ["south"])))
        els.append(cube(p + "_stem", [cx - 0.25, 5.0, bz + 0.5], [cx + 0.25, 5.5, 1.5], "bakelite",
                        ["east", "west", "up", "down"]))
    return els


def nameplates():
    uv = {d: [0, 0, 16, 16] if d in ("west", "east") else [1, 1, 2, 2] for d in ALL}
    w, e = CANS[0] - CAN_W / 2, CANS[-1] + CAN_W / 2
    return [
        cube("nameplate_w", [w - 0.25, 6.5, 5.5], [w, 9.0, 10.0], "plate", ["west", "north", "south", "up", "down"], uv=uv),
        cube("nameplate_e", [e, 6.5, 5.5], [e + 0.25, 9.0, 10.0], "plate", ["east", "north", "south", "up", "down"], uv=uv),
    ]


def model(steps):
    els = frame()
    for i, cx in enumerate(CANS):
        els += can(i, cx)
    els += bus() + terminal_board() + panel(steps) + nameplates()
    used = sorted({f["texture"][1:] for e in els for f in e["faces"].values()})
    return {
        "credit": "Create: Voltaic, generated by art/tools/capacitor/gen_capacitor_bank.py",
        "parent": "block/block",
        "textures": {"particle": TEX["can"], **{k: TEX[k] for k in used}},
        "elements": els,
        "display": gi.BLOCK_DISPLAY,
    }


MODELS = {"block/capacitor_bank": model(0)}
MODELS.update({f"block/capacitor_bank_{n}": model(n) for n in range(1, 5)})
ITEM = {"parent": "voltaic:block/capacitor_bank"}


# ----------------------------------------------------------------- checks
def check():
    problems = []
    for rel, m in MODELS.items():
        name = rel.split("/")[1]
        steps = int(name.rsplit("_", 1)[1]) if name[-1].isdigit() else 0
        byname = {}
        for e in m["elements"]:
            if e["name"] in byname:
                problems.append(f"{name}: duplicate element name {e['name']}")
            byname[e["name"]] = e
            if any(c < 0 or c > 16 for c in e["from"] + e["to"]):
                problems.append(f"{name}: {e['name']} leaves the block")
            if any(e["from"][k] >= e["to"][k] for k in range(3)):
                problems.append(f"{name}: {e['name']} has no volume")
            for d, f in e["faces"].items():
                if f["texture"][1:] not in m["textures"]:
                    problems.append(f"{name}: {e['name']}.{d} uses undefined {f['texture']}")
        # binding posts centred on the anchor, caps flush with the top face
        for sign, px in POSTS.items():
            c = byname[f"post_{sign}_cap"]
            cx = (c["from"][0] + c["to"][0]) / 2; cz = (c["from"][2] + c["to"][2]) / 2
            if abs(cz - ANCHOR[2]) > 1e-6 or abs(cx - px) > 1e-6 or c["to"][1] != 16:
                problems.append(f"{name}: post_{sign} cap at ({cx}, {c['to'][1]}, {cz})")
        if abs((POSTS["pos"] + POSTS["neg"]) / 2 - ANCHOR[0]) > 1e-6:
            problems.append("posts not centred on the anchor")
        # lamps and contactors follow the step count
        for k in range(1, 5):
            lamp = byname[f"lamp_{k}"]
            lit = lamp["faces"]["north"]["texture"] == "#lamp_on"
            if lit != (k <= steps) or (lamp.get("shade") is False) != lit:
                problems.append(f"{name}: lamp_{k} lit={lit}, expected {k <= steps}")
            bridge, finger = byname[f"contactor_{k}_bridge"], byname[f"contactor_{k}_finger_l"]
            closed = abs(bridge["to"][2] - finger["from"][2]) < 1e-6
            if closed != (k <= steps):
                problems.append(f"{name}: contactor_{k} closed={closed}, expected {k <= steps}")
        # straps and the common bus actually pass through the bushing caps they serve
        for i, cx in enumerate(CANS):
            for where in ("front", "back"):
                cap = byname[f"can_{i}_bushing_{where}_cap"]
                strap = byname[f"can_{i}_strap_h"] if where == "front" else byname["common_bus"]
                ok = all(strap["from"][k] < cap["to"][k] and strap["to"][k] > cap["from"][k] for k in range(3))
                if not ok:
                    problems.append(f"{name}: can_{i} {where} strap misses its bushing cap")
    for p in problems:
        print("PROBLEM", p)
    print(f"checked {len(MODELS)} models: {len(problems)} problems")
    return problems


# ----------------------------------------------------------------- output
def bbmodel(name, m):
    bb = gi.bbmodel(name, m)
    for be, e in zip(bb["elements"], m["elements"]):
        if e.get("shade") is False:
            be["shade"] = False
            be["light_emission"] = 15
    return bb


def main():
    for rel, im in NEW_TEXTURES.items():
        im.save(os.path.join(ASSETS, "textures", rel + ".png"))
    gi.TEXTURES.clear()
    gi.TEXTURES.update(NEW_TEXTURES)
    for rel in SHARED:
        gi.TEXTURES[rel] = Image.open(os.path.join(ASSETS, "textures", rel + ".png")).convert("RGBA")
    for rel, m in MODELS.items():
        with open(os.path.join(ASSETS, "models", rel + ".json"), "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
        bb_name = rel.split("/", 1)[1]
        with open(os.path.join(ART, bb_name + ".bbmodel"), "w") as fh:
            json.dump(bbmodel(bb_name, m), fh)
    with open(os.path.join(ASSETS, "models", "item", "capacitor_bank.json"), "w") as fh:
        json.dump(ITEM, fh, indent=2)
        fh.write("\n")
    print("wrote", len(NEW_TEXTURES), "textures and", len(MODELS), "block models")
    return 1 if check() else 0


if __name__ == "__main__":
    sys.exit(main())
