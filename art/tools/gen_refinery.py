#!/usr/bin/env python3
"""Generates the electrolytic refinery multiblock (art/refinery group, brief section 9).

Fixed multiblock, 3 long (X) x 2 tall (Y) x 2 deep (Z), facing north. The model is anchored
on the controller (middle block of the front row), so it spans X -16..32, Y 0..32, Z 0..32.

Writes:
  - art/electrolytic_refinery.bbmodel and art/electrolytic_refinery_cathodes.bbmodel
  - models/block/electrolytic_refinery.json             (static: tank, bus bars, anodes)
  - models/block/electrolytic_refinery/cathodes.json    (partial: the cathode rack, lifted by code)
  - models/item/electrolytic_refinery.json              (the whole machine shrunk into one block)
  - textures/block/electrolytic_refinery.png            (one atlas shared by all three)

The electrolyte is part of the atlas with alpha < 255, so the block model asks for
NeoForge's translucent render type. Everything else in the atlas is fully opaque.

Electrically the layout is real: anode crossbars sit on the north (+) bus bar and on a
porcelain saddle at the south end; cathode crossbars sit on the south (-) bus bar and on a
porcelain saddle at the north end. The + terminal at the front feeds the north bus directly,
the - terminal's strap runs round the east end to the south bus.

Run from the repo root:  python3 art/tools/gen_refinery.py
"""
import base64
import itertools
import json
import math
import os
import sys
import uuid

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_machines as gm  # noqa: E402  (shared palette, painters, packing, bbmodel writer)
from gen_machines import FACES, add, bevel, box, mix, noise  # noqa: E402

NAME = "electrolytic_refinery"
ASSETS, ART = gm.ASSETS, gm.ART

# ---------------------------------------------------------------- palette
BRICK = (142, 62, 46)
MORTAR = (170, 160, 146)
OAK = (126, 92, 54)
OAK_DARK = (86, 60, 34)
LEAD = (98, 104, 112)
HOOP = (58, 58, 62)
ELECTROLYTE = (52, 150, 152)
ANODE = (112, 60, 38)       # cast blister copper: dark, rough
CATHODE = (214, 124, 82)    # fresh electrolytic copper: bright salmon
BROWN_PORCELAIN = (122, 70, 40)


def fl(x):
    return int(math.floor(x + 1e-6))


def paint_brick():
    """Running-bond brickwork laid in world space (3 px courses: 2 brick + 1 mortar,
    6 px bricks), so the courses line up across faces."""
    def f(el, face, i, j, w, h, p):
        nax = FACES[face]["n"][0]
        n = noise(el["name"], face, i, j)
        ty = fl(p[1])
        if nax == 1:  # top/bottom: brick tops, 3 px wide with mortar
            k = fl(p[2])
            if k % 3 == 0:
                return add(MORTAR, -12 + n * 4)
            return add(BRICK, noise(el["name"], face, k // 3, fl(p[0]) // 6) * 12 + n * 5)
        along = fl(p[2] if nax == 0 else p[0])
        course = ty // 3
        if ty % 3 == 2:
            return add(MORTAR, n * 5)
        a = along + (3 if course % 2 else 0)
        if a % 6 == 0:
            return add(MORTAR, -8 + n * 5)
        c = add(BRICK, noise(el["name"], face, course, a // 6) * 12 + n * 6)
        if ty % 3 == 0:
            c = add(c, -12)  # shadow under the mortar line above... and the course's lower edge
        return c
    return f


def paint_oak():
    """Horizontal oak staves (4 px boards) with grain streaks."""
    def f(el, face, i, j, w, h, p):
        nax = FACES[face]["n"][0]
        n = noise(el["name"], face, i, j)
        if nax == 1:
            long_x = (el["to"][0] - el["from"][0]) >= (el["to"][2] - el["from"][2])
            along, across = (p[0], fl(p[2])) if long_x else (p[2], fl(p[0]))
            if across % 4 == 3:
                return add(OAK_DARK, n * 4)
            streak = noise(el["name"], face, across) * 10 + math.sin(along * 0.9 + across) * 4
            return add(OAK, streak + n * 4)
        ty = fl(p[1]) - 6
        board = ty // 4
        along = p[2] if nax == 0 else p[0]
        if ty % 4 == 0:
            return add(OAK_DARK, n * 4)  # seam between staves
        streak = noise(el["name"], face, ty) * 9 + math.sin(along * 0.6 + board * 3 + ty) * 5
        c = add(OAK, streak + n * 4)
        if ty % 4 == 1:
            c = add(c, -6)
        if noise("knot", el["name"], face, fl(along), ty) > 0.97:
            c = add(OAK_DARK, 10)
        return c
    return f


def paint_lead(grain=6):
    def f(el, face, i, j, w, h, p):
        c = add(LEAD, noise(el["name"], face, i, j) * grain + noise(el["name"], face, i // 3, j // 3) * 5)
        return bevel(c, i, j, w, h, 0.5)
    return f


def paint_hoop():
    """Riveted steel band."""
    def f(el, face, i, j, w, h, p):
        c = add(HOOP, noise(el["name"], face, i, j) * 4)
        long_ax = max(range(3), key=lambda a: el["to"][a] - el["from"][a])
        if FACES[face]["n"][0] != 1 and (p[long_ax] % 6) < 1:
            return add(gm.STEEL, 6)
        return c
    return f


def paint_electrolyte():
    """Blue-green copper sulphate bath, translucent, with soft ripples and highlights."""
    def f(el, face, i, j, w, h, p):
        r = math.sin(p[0] * 0.8 + p[2] * 0.3) + math.sin(p[2] * 1.1 - p[0] * 0.4)
        c = add(ELECTROLYTE, r * 6 + noise(el["name"], i, j) * 4)
        if r > 1.55:
            c = add(c, 26)
        return c + (176,)
    return f


def paint_anode():
    """Rough cast anode: dark copper with pits and a greenish crust below the liquid line."""
    def f(el, face, i, j, w, h, p):
        n = noise(el["name"], face, i, j)
        c = add(ANODE, n * 10)
        if n > 0.75:
            c = add(ANODE, -28)
        if p[1] < 22 and noise("crust", el["name"], face, i, j) > 0.55:
            c = mix(c, (70, 110, 90), 0.45)
        return bevel(c, i, j, w, h, 0.4)
    return f


def paint_cathode():
    """Smooth starter sheet, nodular deposit below the liquid line."""
    def f(el, face, i, j, w, h, p):
        n = noise(el["name"], face, i, j)
        c = add(CATHODE, n * 6)
        if p[1] < 22:
            c = add(c, -10 + (14 if n > 0.6 else 0))
        return bevel(c, i, j, w, h, 0.5)
    return f


MATERIALS = dict(gm.MATERIALS)
MATERIALS.update({
    "brick": paint_brick(),
    "oak": paint_oak(),
    "lead": paint_lead(),
    "hoop": paint_hoop(),
    "electrolyte": paint_electrolyte(),
    "anode": paint_anode(),
    "cathode": paint_cathode(),
    "brown_porcelain": gm.paint_enamel(BROWN_PORCELAIN, grain=3),
    "steel_dark": gm.paint_enamel(HOOP, grain=4),
})

# ---------------------------------------------------------------- layout constants
TANK_X = (-15, 31)
TANK_Y = (6, 26)
TANK_Z = (3, 31)
WALL = 2
LINE = 0.5
LIQUID_Y = 22
ANODES = (-11, -5, 1, 7, 13, 19, 25)
CATHODES = (-8, -2, 4, 10, 16, 22)
BUS_N = (3.5, 4.75)
BUS_S = (29.25, 30.5)
BUS_Y = (28, 29.25)
BAR_Y = (29.25, 30.25)   # crossbars rest on the bus bars
CAP_Y = (26, 26.75)


def static():
    s = []
    x0, x1 = TANK_X
    y0, y1 = TANK_Y
    z0, z1 = TANK_Z
    # brick plinths across the tank
    for tag, a, b in (("w", -14, -9), ("c", 5.5, 10.5), ("e", 25, 30)):
        s.append(box(f"plinth_{tag}", (a, 0, 3.5), (b, y0, 30.5), "brick"))
    # oak tank: bottom and four walls
    s += [box("tank_bottom", (x0, y0, z0), (x1, y0 + 2, z1), "oak"),
          box("tank_wall_n", (x0, y0 + 2, z0), (x1, y1, z0 + WALL), "oak"),
          box("tank_wall_s", (x0, y0 + 2, z1 - WALL), (x1, y1, z1), "oak"),
          box("tank_wall_w", (x0, y0 + 2, z0 + WALL), (x0 + WALL, y1, z1 - WALL), "oak"),
          box("tank_wall_e", (x1 - WALL, y0 + 2, z0 + WALL), (x1, y1, z1 - WALL), "oak")]
    # lead lining
    ix0, ix1, iz0, iz1 = x0 + WALL, x1 - WALL, z0 + WALL, z1 - WALL
    s += [box("lining_bottom", (ix0, y0 + 2, iz0), (ix1, y0 + 2 + LINE, iz1), "lead"),
          box("lining_n", (ix0, y0 + 2 + LINE, iz0), (ix1, y1, iz0 + LINE), "lead"),
          box("lining_s", (ix0, y0 + 2 + LINE, iz1 - LINE), (ix1, y1, iz1), "lead"),
          box("lining_w", (ix0, y0 + 2 + LINE, iz0 + LINE), (ix0 + LINE, y1, iz1 - LINE), "lead"),
          box("lining_e", (ix1 - LINE, y0 + 2 + LINE, iz0 + LINE), (ix1, y1, iz1 - LINE), "lead")]
    # lead coping over the rim, lipping 0.25 into the tank
    lip = LINE + 0.25
    s += [box("cap_n", (x0, CAP_Y[0], z0), (x1, CAP_Y[1], iz0 + lip), "lead"),
          box("cap_s", (x0, CAP_Y[0], iz1 - lip), (x1, CAP_Y[1], z1), "lead"),
          box("cap_w", (x0, CAP_Y[0], iz0 + lip), (ix0 + lip, CAP_Y[1], iz1 - lip), "lead"),
          box("cap_e", (ix1 - lip, CAP_Y[0], iz0 + lip), (x1, CAP_Y[1], iz1 - lip), "lead")]
    # electrolyte surface (translucent; plates are visible through it)
    liq = box("electrolyte", (ix0 + LINE, y0 + 2 + LINE, iz0 + LINE), (ix1 - LINE, LIQUID_Y, iz1 - LINE),
              "electrolyte", only=("up",))
    s.append(liq)
    # steel hoops round the tank
    for k, (ha, hb) in enumerate(((9, 10), (23.5, 24.5))):
        t = 0.25
        s += [box(f"hoop{k}_n", (x0 - t, ha, z0 - t), (x1 + t, hb, z0), "hoop"),
              box(f"hoop{k}_s", (x0 - t, ha, z1), (x1 + t, hb, z1 + t), "hoop"),
              box(f"hoop{k}_w", (x0 - t, ha, z0), (x0, hb, z1), "hoop"),
              box(f"hoop{k}_e", (x1, ha, z0), (x1 + t, hb, z1), "hoop")]
    # bus bars on porcelain blocks along both long rims (+ north, - south)
    for tag, (za, zb) in (("n", BUS_N), ("s", BUS_S)):
        s.append(box(f"bus_{tag}", (x0, BUS_Y[0], za), (x1 + 0.25, BUS_Y[1], zb), "copper"))
        for k, xi in enumerate((-13, -3.5, 14.5, 27.5)):
            s.append(box(f"bus_{tag}_insulator{k}", (xi - 0.75, CAP_Y[1], za), (xi + 0.75, BUS_Y[0], zb),
                         "brown_porcelain"))
    # anodes (static): crossbar on the + bus, porcelain saddle at the south end, plate on two straps
    for k, x in enumerate(ANODES):
        s += [box(f"anode{k}_bar", (x - 0.5, BAR_Y[0], BUS_N[0] - 0.25), (x + 0.5, BAR_Y[1], BUS_S[0] - 0.25), "copper"),
              box(f"anode{k}_saddle", (x - 0.75, CAP_Y[1], BUS_S[0] - 1.25), (x + 0.75, BAR_Y[0], BUS_S[0] - 0.25),
                  "porcelain"),
              box(f"anode{k}_plate", (x - 0.5, 10, 7.5), (x + 0.5, 27, 26.5), "anode"),
              box(f"anode{k}_strap_n", (x - 0.375, 27, 9), (x + 0.375, BAR_Y[0], 10), "copper"),
              box(f"anode{k}_strap_s", (x - 0.375, 27, 24), (x + 0.375, BAR_Y[0], 25), "copper")]
    # porcelain saddles at the north end for the cathode crossbars (the rack lifts off them)
    for k, x in enumerate(CATHODES):
        s.append(box(f"cathode{k}_saddle", (x - 0.75, CAP_Y[1], BUS_N[1]), (x + 0.75, BAR_Y[0], BUS_N[1] + 1),
                     "porcelain"))
    # front terminal post: iron shelf on two straps, two porcelain insulators with brass studs
    s += [box("shelf", (1.5, 19, 0.5), (14.5, 20, z0), "iron_bolted"),
          box("shelf_board", (2, 12, 2.25), (14, 19, z0), "slate")]
    for tag, c in (("pos", 5), ("neg", 11)):
        s += [box(f"term_{tag}_body", (c - 1, 20, 0.75), (c + 1, 25.5, 2.25), "porcelain"),
              box(f"term_{tag}_shed0", (c - 1.5, 21, 0.25), (c + 1.5, 21.75, 2.75), "porcelain"),
              box(f"term_{tag}_shed1", (c - 1.5, 23, 0.25), (c + 1.5, 23.75, 2.75), "porcelain"),
              box(f"term_{tag}_cap", (c - 0.75, 25.5, 1), (c + 0.75, 26.5, 2), "brass"),
              box(f"term_{tag}_nut", (c - 0.5, 26.5, 1.25), (c + 0.5, 27, 1.75), "brass")]
    # red/black enamel tags under the studs so the polarity reads
    s += [box("term_pos_tag", (4, 15, 2), (6, 17, 2.25), "red_enamel"),
          box("term_neg_tag", (10, 15, 2), (12, 17, 2.25), "porcelain")]
    # + lead: up from the stud, back over the rim onto the north bus
    s += [box("lead_pos_riser", (4.5, 27, 1.25), (5.5, 28.25, 2.25), "copper"),
          box("lead_pos_run", (4.5, 28.25, 1.25), (5.5, 29, BUS_N[0]), "copper")]
    # - strap: along the front, round the east end, up onto the south bus
    s += [box("lead_neg_front", (10.5, 27, 1.25), (32, 27.75, 2.25), "copper"),
          box("lead_neg_east", (31.25, 27, 2.25), (32, 27.75, BUS_S[1]), "copper"),
          box("lead_neg_up", (31.25, 27.75, BUS_S[0]), (32, BUS_Y[1], BUS_S[1]), "copper")]
    for k, xi in enumerate((19, 27)):
        s.append(box(f"standoff_front{k}", (xi - 0.5, 26, 1.25), (xi + 0.5, 27, z0), "porcelain"))
    for k, zi in enumerate((11, 21)):
        s.append(box(f"standoff_east{k}", (x1, 26, zi - 0.5), (32, 27, zi + 0.5), "porcelain"))
    # enamel nameplate and a brass drain cock on the west end
    s += [box("nameplate", (18, 13, 2.75), (27, 17, z0), "plate"),
          box("drain_body", (-16, 11, 15), (x0, 13, 17), "brass"),
          box("drain_handle", (-16, 13, 15.75), (-15.5, 14.5, 16.25), "iron")]
    return s


def cathodes():
    r = []
    for k, x in enumerate(CATHODES):
        r += [box(f"cathode{k}_bar", (x - 0.5, BAR_Y[0], BUS_N[1]), (x + 0.5, BAR_Y[1], BUS_S[1] + 0.25), "copper"),
              box(f"cathode{k}_plate", (x - 0.25, 11, 8), (x + 0.25, 26.5, 26), "cathode"),
              box(f"cathode{k}_loop_n", (x - 0.375, 26.5, 9), (x + 0.375, BAR_Y[0], 10), "copper"),
              box(f"cathode{k}_loop_s", (x - 0.375, 26.5, 24), (x + 0.375, BAR_Y[0], 25), "copper")]
    # lifting frame: two rails tying the crossbars together, with crane lugs
    xa, xb = CATHODES[0] - 1, CATHODES[-1] + 1
    for tag, za in (("n", 7), ("s", 25)):
        r.append(box(f"rail_{tag}", (xa, BAR_Y[1], za), (xb, BAR_Y[1] + 1, za + 1), "steel_dark"))
        for k, xe in enumerate((CATHODES[1] - 3, CATHODES[-2] + 3)):
            r.append(box(f"lug_{tag}{k}", (xe - 0.75, BAR_Y[1] + 1, za + 0.25), (xe + 0.75, 32, za + 0.75), "steel"))
    return r


def paint_plate():
    """Black enamel plate, brass border, cream maker's name and two lines of small print."""
    def f(el, face, i, j, w, h, p):
        if FACES[face]["n"][0] != 2:
            return add(gm.BRASS, -20)
        if i == 0 or j == 0 or i == w - 1 or j == h - 1:
            return bevel(gm.BRASS, i, j, w, h)
        if j == 1 and 1 < i < w - 2:
            return gm.CREAM if i % 2 == 0 or i == 2 else add(gm.ENAMEL_BLACK, 4)
        if j == 2 and 1 < i < w - 2 and noise("print", i) > -0.2:
            return add(gm.CREAM, -60)
        return add(gm.ENAMEL_BLACK, noise(el["name"], i, j) * 3)
    return f


def paint_slate():
    def f(el, face, i, j, w, h, p):
        c = add((58, 62, 70), noise(el["name"], face, i, j) * 4 + noise(el["name"], face, i // 2) * 3)
        return bevel(c, i, j, w, h, 0.7)
    return f


MATERIALS["plate"] = paint_plate()
MATERIALS["slate"] = paint_slate()
MATERIALS["red_enamel"] = gm.paint_enamel((150, 40, 34), grain=3)


# ---------------------------------------------------------------- build
# vanilla block/block display transforms, spelled out so the renderer and readers see them
ITEM_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
}

def faces_of(el):
    return el.get("only", tuple(FACES))


def item_elements(groups):
    """The whole machine (rack lowered) scaled by 1/3 about the footprint centre into one block."""
    out = []
    sc = 1 / 3
    off = (16 / 3, 8 / 3, 8 / 3)  # x: -16..32 -> 0..16; y and z: 0..32 -> centred 2.67..13.33
    for g in ("static", "cathodes"):
        for idx, el in enumerate(groups[g]):
            e = dict(el)
            e["from"] = [el["from"][a] * sc + off[a] for a in range(3)]
            e["to"] = [el["to"][a] * sc + off[a] for a in range(3)]
            e["src"] = (g, idx)
            out.append(e)
    return out


def build():
    st, ca = static(), cathodes()
    groups = {"static": st, "cathodes": ca}
    faces = []
    for g, els in groups.items():
        for idx, el in enumerate(els):
            for face in faces_of(el):
                du, dv = gm.face_dims(el, face)
                faces.append(((g, idx, face), (max(1, round(du)), max(1, round(dv)))))
    size, regions = gm.pack(faces)
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    for (g, idx, face), (x0, y0, w, h) in regions.items():
        el = groups[g][idx]
        fn = MATERIALS[el["mat"]]
        for j in range(h):
            for i in range(w):
                p = gm.texel_world(el, face, i, j, w, h)
                c = fn(el, face, i, j, w, h, p)
                px[x0 + i, y0 + j] = c if len(c) == 4 else c + (255,)
    tex_path = os.path.join(ASSETS, "textures/block", f"{NAME}.png")
    img.save(tex_path)
    png_b64 = base64.b64encode(open(tex_path, "rb").read()).decode()

    def java(els, src=None):
        out = []
        for idx, el in enumerate(els):
            g, i = el["src"] if "src" in el else (src, idx)
            fs = {}
            for face in faces_of(el):
                x0, y0, w, h = regions[(g, i, face)]
                k = 16 / size
                fs[face] = {"uv": gm.r4([x0 * k, y0 * k, (x0 + w) * k, (y0 + h) * k]), "texture": "#0"}
            out.append({"name": el["name"], "from": gm.r4(el["from"]), "to": gm.r4(el["to"]), "faces": fs})
        return out

    tex = {"0": f"voltaic:block/{NAME}", "particle": f"voltaic:block/{NAME}"}
    credit = "Create: Voltaic, generated by art/tools/gen_refinery.py"
    block = {"credit": credit, "parent": "block/block", "render_type": "minecraft:translucent",
             "ambientocclusion": False, "texture_size": [size, size], "textures": tex, "elements": java(st, "static")}
    partial = {"credit": credit, "render_type": "minecraft:translucent", "ambientocclusion": False,
               "texture_size": [size, size], "textures": tex, "elements": java(ca, "cathodes")}
    item = {"credit": credit, "parent": "block/block", "render_type": "minecraft:translucent",
            "texture_size": [size, size], "textures": tex, "elements": java(item_elements(groups)),
            "display": ITEM_DISPLAY}

    paths = {
        "block": os.path.join(ASSETS, "models/block", f"{NAME}.json"),
        "partial": os.path.join(ASSETS, "models/block", NAME, "cathodes.json"),
        "item": os.path.join(ASSETS, "models/item", f"{NAME}.json"),
    }
    os.makedirs(os.path.dirname(paths["partial"]), exist_ok=True)
    gm.write_json(paths["block"], block)
    gm.write_json(paths["partial"], partial)
    gm.write_json(paths["item"], item)

    gm.write_json(os.path.join(ART, f"{NAME}.bbmodel"), bbmodel(NAME, block, size, png_b64, grouping=group_static))
    gm.write_json(os.path.join(ART, f"{NAME}_cathodes.bbmodel"),
                  bbmodel(f"{NAME}_cathodes", partial, size, png_b64, grouping=lambda n: "cathodes"))
    return size, paths, st, ca


def group_static(n):
    for prefix, g in (("plinth", "plinths"), ("tank_", "tank"), ("lining", "lining"), ("cap_", "lining"),
                      ("electrolyte", "electrolyte"), ("hoop", "hoops"), ("bus_", "bus_bars"),
                      ("anode", "anodes"), ("cathode", "cathode_saddles"), ("shelf", "terminal_post"),
                      ("term_", "terminal_post"), ("lead_", "leads"), ("standoff", "leads")):
        if n.startswith(prefix):
            return g
    return "fittings"


def bbmodel(title, model, size, png_b64, grouping):
    """gm.bbmodel plus outliner groups and the render type kept as an unhandled root field."""
    bb = gm.bbmodel(title, model, NAME, size, png_b64)
    bb["ambientocclusion"] = model.get("ambientocclusion", True)
    bb["unhandled_root_fields"] = {"render_type": model["render_type"]}
    groups = {}
    for el in bb["elements"]:
        groups.setdefault(grouping(el["name"]), []).append(el["uuid"])
    bb["outliner"] = [{
        "name": g, "origin": [8, 8, 8], "color": 0, "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"voltaic/{title}/group/{g}")),
        "export": True, "mirror_uv": False, "isOpen": False, "locked": False, "visibility": True,
        "autouv": 0, "children": kids,
    } for g, kids in groups.items()]
    return bb


# ---------------------------------------------------------------- checks
def check(st, ca):
    problems = []
    for e in st + ca:
        for a in range(3):
            if e["from"][a] < -16 or e["to"][a] > 32 or e["from"][a] >= e["to"][a]:
                problems.append(f"{e['name']} out of range or empty on axis {a}")
        if e["from"][2] < 0 or e["from"][1] < 0:
            problems.append(f"{e['name']} leaves the 3x2x2 footprint")

    def overlap(a, b, eps=1e-6):
        return all(min(a["to"][k], b["to"][k]) - max(a["from"][k], b["from"][k]) > eps for k in range(3))

    allowed = {("electrolyte", n) for n in [e["name"] for e in st + ca] if "plate" in n}
    for a, b in itertools.combinations(st + ca, 2):
        if "_shed" in a["name"] + b["name"]:
            continue  # insulator sheds are rings threaded on the insulator body
        if overlap(a, b) and (a["name"], b["name"]) not in allowed and (b["name"], a["name"]) not in allowed:
            problems.append(f"overlap: {a['name']} / {b['name']}")
    # z-fighting: same-direction coplanar faces whose rectangles overlap
    dirs = {"north": (2, -1), "south": (2, 1), "west": (0, -1), "east": (0, 1), "down": (1, -1), "up": (1, 1)}
    fl_ = []
    for e in st + ca:
        for f in faces_of(e):
            ax, s = dirs[f]
            o = [k for k in range(3) if k != ax]
            fl_.append((e["name"], f, e["to"][ax] if s > 0 else e["from"][ax],
                        (e["from"][o[0]], e["to"][o[0]], e["from"][o[1]], e["to"][o[1]])))
    for a, b in itertools.combinations(fl_, 2):
        if a[1] != b[1] or abs(a[2] - b[2]) > 1e-6:
            continue
        ra, rb = a[3], b[3]
        if min(ra[1], rb[1]) - max(ra[0], rb[0]) > 1e-6 and min(ra[3], rb[3]) - max(ra[2], rb[2]) > 1e-6:
            problems.append(f"z-fight: {a[0]}.{a[1]} / {b[0]}.{b[1]}")
    # the rack must lift straight up without hitting anything static
    for c in ca:
        for s in st:
            sweep = {"from": c["from"], "to": [c["to"][0], 64, c["to"][2]]}
            if s["name"] != "electrolyte" and overlap(sweep, s):
                problems.append(f"lift: {c['name']} hits {s['name']}")
    return problems


if __name__ == "__main__":
    size, paths, st, ca = build()
    probs = check(st, ca)
    for p in probs:
        print("PROBLEM", p)
    print(f"{NAME}: {len(st)} static + {len(ca)} cathode elements, atlas {size}x{size}, {len(probs)} problems")
