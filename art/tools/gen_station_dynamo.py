#!/usr/bin/env python3
"""Generates the station dynamo multiblock (art/station-dynamo group, brief section 8).

A fixed 3 (X) x 3 (Y) x 2 (Z) multiblock facing north. The controller is the middle block of the
north face, so the single model anchored on it spans X -16..32, Y -16..32, Z 0..32. Create's shaft
enters the controller along Z through a clear 4x4 hole at X 6..10, Y 6..10.

Writes:
  - art/station_dynamo.bbmodel and art/station_dynamo_rotor.bbmodel (texture embedded)
  - models/block/station_dynamo.json            static frame, yoke, poles, brush gear, terminal board
  - models/block/station_dynamo/rotor.json      armature + commutator, pivot (8, 8, 16), spins about Z
  - models/item/station_dynamo.json             the block model shrunk to one block via display transforms
  - textures/block/station_dynamo.png           one atlas shared by the block and the rotor

Reuses the painters, atlas packer and .bbmodel writer from gen_machines.py, so it matches the
small dynamo's materials. Run from the repo root:  python3 art/tools/gen_station_dynamo.py
"""
import base64
import json
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_machines as gm  # noqa: E402
from gen_machines import (BRASS, COPPER, FACES, GREEN, IRON, STEEL, add, bevel, box, noise,  # noqa: E402
                          pack, r4, ring, round_ring, texel_world, face_dims, write_json)

NAME = "station_dynamo"
CX, CY = 8.0, 8.0          # shaft axis (controller block centre in X and Y)
PIVOT = [8, 8, 16]         # rotor pivot: centre of the 2-deep machine
SLATE = (60, 64, 70)
T225 = math.tan(math.radians(22.5))


# ---------------------------------------------------------------- extra materials
def paint_riveted_rows(base, pitch=3):
    """Enamel plate with a row of rivets just inside every edge, as on a built-up yoke."""
    enamel = gm.paint_enamel(base)

    def f(el, face, i, j, w, h, p):
        c = enamel(el, face, i, j, w, h, p)
        if w >= 5 and h >= 5:
            on_row = (j in (1, h - 2) and 1 <= i <= w - 2 and (i - 1) % pitch == 0) or \
                     (i in (1, w - 2) and 1 <= j <= h - 2 and (j - 1) % pitch == 0)
            if on_row:
                return add(base, 30)
            shadow = (j in (2, h - 1) and 1 <= i <= w - 2 and (i - 1) % pitch == 0) or \
                     (i in (2, w - 1) and 1 <= j <= h - 2 and (j - 1) % pitch == 0)
            if shadow and 0 < i < w - 1 and 0 < j < h - 1:
                return add(base, -16)
        return c
    return f


def paint_slate():
    def f(el, face, i, j, w, h, p):
        c = add(SLATE, noise(el["name"], face, i, j) * 5 + (3 if (i * 7 + j * 3) % 11 == 0 else 0))
        return bevel(c, i, j, w, h, 0.7)
    return f


def paint_bed():
    """Black cast-iron bedplate: rivets along edges plus anchor-bolt heads on the top face."""
    rows = paint_riveted_rows(IRON, 4)

    def f(el, face, i, j, w, h, p):
        if face == "up" and w > 12 and h > 12:
            for bi in (2, w - 3):
                for bj in (2, h // 2, h - 3):
                    if (i, j) == (bi, bj):
                        return add(STEEL, 24)
                    if (i, j) in ((bi + 1, bj), (bi, bj + 1), (bi + 1, bj + 1)):
                        return add(STEEL, -10)
        return rows(el, face, i, j, w, h, p)
    return f


gm.MATERIALS.update({
    "yoke": paint_riveted_rows(GREEN),
    "bed": paint_bed(),
    "slate": paint_slate(),
    "coil_y": gm.paint_coil(1),
    "iron_flange": paint_riveted_rows(IRON, 4),
})


# ---------------------------------------------------------------- helpers
def zrot(el, angle):
    """Rotate an element about the shaft axis by +-45 degrees (Minecraft allows one axis, +-45 max)."""
    el["rot"] = ("z", angle, [CX, CY, (el["from"][2] + el["to"][2]) / 2])
    return el


def radial(name, r0, r1, half_w, z0, z1, mat, side, **kw):
    """A box between radius r0 and r1 from the axis, half_w wide, on side n/s/e/w."""
    if side == "e":
        return box(name, (CX + r0, CY - half_w, z0), (CX + r1, CY + half_w, z1), mat, **kw)
    if side == "w":
        return box(name, (CX - r1, CY - half_w, z0), (CX - r0, CY + half_w, z1), mat, **kw)
    if side == "n":   # up
        return box(name, (CX - half_w, CY + r0, z0), (CX + half_w, CY + r1, z1), mat, **kw)
    return box(name, (CX - half_w, CY - r1, z0), (CX + half_w, CY - r0, z1), mat, **kw)


def octagon(name, r0, r1, half_w, z0, z1, mat, mat_y=None, **kw):
    """Eight radial pieces around the axis: four straight, four made from E/W pieces turned 45 deg."""
    out = [radial(f"{name}_e", r0, r1, half_w, z0, z1, mat, "e", **kw),
           radial(f"{name}_w", r0, r1, half_w, z0, z1, mat, "w", **kw),
           radial(f"{name}_up", r0, r1, half_w, z0, z1, mat_y or mat, "n", **kw),
           radial(f"{name}_down", r0, r1, half_w, z0, z1, mat_y or mat, "s", **kw)]
    for tag, side, ang in (("ne", "e", 45), ("se", "e", -45), ("sw", "w", 45), ("nw", "w", -45)):
        out.append(zrot(radial(f"{name}_{tag}", r0, r1, half_w, z0, z1, mat, side, **kw), ang))
    return out


def octa_ring(name, r0, r1, z0, z1, mat, mat_y=None):
    """An octagonal annulus; each side is just long enough for the outer corners to meet."""
    return octagon(name, r0, r1, r1 * T225 + 0.05, z0, z1, mat, mat_y)


def pedestal(tag, z0, z1, cheek_in, cap_y):
    """Pillow-block bearing standing on the bedplate, bore around the shaft axis."""
    return [box(f"pedestal_{tag}_foot", (1, -14, z0 - 0.5), (15, -10, z1 + 0.5), "iron"),
            box(f"pedestal_{tag}_column", (4.5, -10, z0), (11.5, CY - cheek_in, z1), "iron"),
            box(f"bearing_{tag}_cheek_w", (3.5, CY - cheek_in, z0), (CX - cheek_in, cap_y, z1), "iron"),
            box(f"bearing_{tag}_cheek_e", (CX + cheek_in, CY - cheek_in, z0), (12.5, cap_y, z1), "iron"),
            box(f"bearing_{tag}_cap", (3.5, cap_y, z0), (12.5, cap_y + 1.5, z1), "brass"),
            box(f"bearing_{tag}_oiler", (7.25, cap_y + 1.5, z0 + 0.5), (8.75, cap_y + 3, z1 - 0.5), "brass")]


# ---------------------------------------------------------------- model
def station_dynamo():
    s = []
    # Riveted bedplate over the whole 3x2 footprint, inset half a pixel so it reads as a casting.
    s += [box("bedplate", (-15.5, -16, 0.5), (31.5, -14, 31.5), "bed")]

    # Front and rear pillow-block bearings. Front bore is the 4x4 shaft hole (6..10).
    s += pedestal("front", 0.5, 2.5, 2.0, 10.0)
    s += pedestal("rear", 28, 31, 2.5, 10.5)
    s += [box("bearing_rear_end_cap", (CX - 2.5, CY - 2.5, 30.25), (CX + 2.5, CY + 2.5, 31.5), "brass")]

    # Field yoke: an octagonal green shell with black riveted flanges at both ends, cast feet.
    s += octa_ring("yoke", 17, 21, 7, 25, "yoke")
    s += octa_ring("flange_front", 19.25, 21.75, 5, 7, "iron_flange")
    s += octa_ring("flange_rear", 19.25, 21.75, 25, 27, "iron_flange")
    s += [box("yoke_foot_w", (-14, -14, 7.5), (-3, -9, 24.5), "iron"),
          box("yoke_foot_e", (19, -14, 7.5), (30, -9, 24.5), "iron")]

    # Eight field poles: copper field coil on the yoke, laminated pole shoe facing the armature.
    s += octagon("field_coil", 12.5, 17, 4.5, 9, 23, "coil_x", mat_y="coil_y")
    s += octagon("pole_shoe", 10.5, 12.5, 4.0, 8.5, 23.5, "iron")

    # Brush rocker: a black ring round the commutator carrying eight brass brush holders
    # whose carbon brushes face inward; it stands on a post from the bedplate.
    s += octa_ring("rocker", 8.25, 9.75, 3.25, 4.75, "iron")
    s += [box("rocker_post", (6.5, -14, 3.5), (9.5, CY - 9.6, 4.5), "iron")]
    s += octagon("brush", 5.95, 7.0, 0.75, 3.5, 6.0, "carbon")
    s += octagon("brush_holder", 7.0, 8.4, 1.0, 3.4, 6.1, "brass")

    # Main leads: copper straps from the rocker up the front and over the top to the terminal board.
    for tag, x0 in (("pos", 4.0), ("neg", 11.0)):
        s += [box(f"lead_{tag}_riser", (x0, CY + 9.6, 3.5), (x0 + 1, 31, 4.5), "copper"),
              box(f"lead_{tag}_run", (x0, 30, 4.5), (x0 + 1, 31, 12.5), "copper")]

    # Terminal board on top: slate panel on an iron frame with four porcelain bushings
    # (main terminals at the front, shunt-field terminals behind).
    s += [box("terminal_frame", (-1.5, 28.5, 9.5), (17.5, 29.5, 22.5), "iron"),
          box("terminal_board", (-1, 29.5, 10), (17, 30, 22), "slate")]
    for tag, x, z in (("pos", 4.5, 13.5), ("neg", 11.5, 13.5), ("field_a", 4.5, 19), ("field_b", 11.5, 19)):
        s += [box(f"bushing_{tag}_skirt", (x - 1.5, 30, z - 1.5), (x + 1.5, 30.75, z + 1.5), "porcelain"),
              box(f"bushing_{tag}_body", (x - 1, 30.75, z - 1), (x + 1, 31.5, z + 1), "porcelain"),
              box(f"bushing_{tag}_stud", (x - 0.5, 31.5, z - 0.5), (x + 0.5, 32, z + 0.5), "brass")]
    s += [box("lifting_lug", (7, 29, 23.25), (9, 30.75, 24.75), "iron"),
          box("nameplate", (-13.25, 5.5, 11), (-13, 10.5, 21), "nameplate")]

    r = []
    r += round_ring("commutator", 4.0, 5.5, 2.0, 2.75, 7.0, "commutator")
    r += ring("riser", 6.0, 2, 7.0, 8.0, "copper")
    r += round_ring("armature", 7.0, 9.5, 4.0, 8.0, 24.0, "armature")
    r += round_ring("end_turns", 6.0, 8.5, 3.5, 24.0, 25.5, "copper")
    r += [box("shaft_stub", (6.5, 6.5, 25.5), (9.5, 9.5, 30.25), "steel")]
    return s, r


# ---------------------------------------------------------------- export
def item_display():
    """Display transforms that shrink the 48-unit model to one block and re-centre it.

    Minecraft applies translate, rotate (XYZ), scale, then shifts the model by -0.5 blocks.
    The model's centre is (8, 8, 16), half a block behind a normal block's centre, so each
    translation adds  -R * S * (0, 0, 0.5)  (in 1/16 units) to cancel that offset.
    """
    def rot_xyz(v, deg):
        x, y, z = [math.radians(a) for a in deg]
        def rx(p):
            return [p[0], p[1] * math.cos(x) - p[2] * math.sin(x), p[1] * math.sin(x) + p[2] * math.cos(x)]
        def ry(p):
            return [p[0] * math.cos(y) + p[2] * math.sin(y), p[1], -p[0] * math.sin(y) + p[2] * math.cos(y)]
        def rz(p):
            return [p[0] * math.cos(z) - p[1] * math.sin(z), p[0] * math.sin(z) + p[1] * math.cos(z), p[2]]
        return rx(ry(rz(v)))   # R = Rx * Ry * Rz

    base = {  # vanilla block/block values, scale divided by 3 for a 3-block machine
        "gui": ([30, 225, 0], [0, 0, 0], 0.625),
        "ground": ([0, 0, 0], [0, 3, 0], 0.25),
        "fixed": ([0, 0, 0], [0, 0, 0], 0.5),
        "thirdperson_righthand": ([75, 45, 0], [0, 2.5, 0], 0.375),
        "firstperson_righthand": ([0, 45, 0], [0, 0, 0], 0.40),
        "firstperson_lefthand": ([0, 225, 0], [0, 0, 0], 0.40),
    }
    out = {}
    for k, (rot, tr, sc) in base.items():
        s = sc / 3
        off = rot_xyz([0, 0, 0.5 * s * 16], rot)
        out[k] = {"rotation": rot, "translation": r4([tr[i] - off[i] for i in range(3)]), "scale": [round(s, 4)] * 3}
    return out


def build(static, rotor):
    groups = {"static": static, "rotor": rotor}
    faces = []
    for g, els in groups.items():
        for idx, el in enumerate(els):
            for face in FACES:
                du, dv = face_dims(el, face)
                faces.append(((g, idx, face), (max(1, round(du)), max(1, round(dv)))))
    size, regions = pack(faces)
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    for (g, idx, face), (x0, y0, w, h) in regions.items():
        el = groups[g][idx]
        fn = gm.MATERIALS[el["mat"]]
        for j in range(h):
            for i in range(w):
                px[x0 + i, y0 + j] = fn(el, face, i, j, w, h, texel_world(el, face, i, j, w, h)) + (255,)
    tex_path = os.path.join(gm.ASSETS, "textures/block", f"{NAME}.png")
    img.save(tex_path, optimize=True)
    png_b64 = base64.b64encode(open(tex_path, "rb").read()).decode()

    def java(g):
        els = []
        for idx, el in enumerate(groups[g]):
            e = {"name": el["name"], "from": r4(el["from"]), "to": r4(el["to"])}
            if "rot" in el:
                ax, ang, org = el["rot"]
                e["rotation"] = {"angle": ang, "axis": ax, "origin": r4(org)}
            sc = 16 / size
            # No cullface anywhere: the neighbours are the structure's own invisible blocks.
            e["faces"] = {face: {"uv": r4([regions[(g, idx, face)][0] * sc, regions[(g, idx, face)][1] * sc,
                                           (regions[(g, idx, face)][0] + regions[(g, idx, face)][2]) * sc,
                                           (regions[(g, idx, face)][1] + regions[(g, idx, face)][3]) * sc]),
                                  "texture": "#0"} for face in FACES}
            els.append(e)
        return els

    def model_json(g):
        m = {"credit": "Create: Voltaic, generated by art/tools/gen_station_dynamo.py", "texture_size": [size, size]}
        if g == "static":
            m["ambientocclusion"] = False  # most faces lie outside the controller's cell; AO there is wrong
        m["textures"] = {"0": f"voltaic:block/{NAME}", "particle": f"voltaic:block/{NAME}"}
        m["elements"] = java(g)
        return m

    write_json(os.path.join(gm.ASSETS, "models/block", f"{NAME}.json"), model_json("static"))
    os.makedirs(os.path.join(gm.ASSETS, "models/block", NAME), exist_ok=True)
    write_json(os.path.join(gm.ASSETS, "models/block", NAME, "rotor.json"), model_json("rotor"))
    write_json(os.path.join(gm.ASSETS, "models/item", f"{NAME}.json"),
               {"parent": f"voltaic:block/{NAME}", "display": item_display()})

    for g, title in (("static", NAME), ("rotor", f"{NAME}_rotor")):
        bb = gm.bbmodel(title, model_json(g), NAME, size, png_b64)
        if g == "static":
            bb["ambientocclusion"] = False
            bb["display"] = item_display()
        else:
            for e in bb["elements"]:
                if "rotation" not in e or not any(e["rotation"]):
                    e["origin"] = list(PIVOT)
        write_json(os.path.join(gm.ART, f"{title}.bbmodel"), bb)
    return size


if __name__ == "__main__":
    s, r = station_dynamo()
    size = build(s, r)
    print(f"{NAME}: {len(s)} static + {len(r)} rotor elements, atlas {size}x{size}")
