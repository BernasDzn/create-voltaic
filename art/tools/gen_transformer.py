#!/usr/bin/env python3
"""Generates the oil-filled power transformer multiblock (art/transformer group, brief section 11).

A fixed 2 (X) x 2 (Y) x 2 (Z) multiblock facing north. The controller is the bottom-front-left
block, so the single model anchored on it spans X 0..32, Y 0..32, Z 0..32.

Writes:
  - art/power_transformer.bbmodel, art/power_transformer_hot.bbmodel,
    art/power_transformer_tap_handle.bbmodel                    (textures embedded)
  - models/block/power_transformer.json          tank, radiators, conservator, bushings, tap dial
  - models/block/power_transformer_hot.json      same model, scorched radiator texture (#1 swapped)
  - models/block/power_transformer/tap_handle.json  the tap-changer handle, pivot (12.5, 11.5, 1.75)
  - models/item/power_transformer.json           the block model shrunk to one block
  - textures/block/power_transformer.png             main atlas (tank, fittings, handle)
  - textures/block/power_transformer_radiator.png    radiator atlas (fins and headers)
  - textures/block/power_transformer_radiator_hot.png  the same atlas, overload paint

The radiators have their own atlas so the hot variant is a pure texture swap: the hot model just
parents the normal one and overrides texture "1".

Reuses the painters, atlas packer and face helpers from gen_machines.py, so it matches the other
machines. Run from the repo root:  python3 art/tools/gen_transformer.py
"""
import base64
import json
import math
import os
import sys
import uuid

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_machines as gm  # noqa: E402
from gen_machines import (BRASS, COPPER, CREAM, ENAMEL_BLACK, FACES, GREEN, IRON, PORCELAIN,  # noqa: E402
                          STEEL, add, bevel, box, face_dims, mix, noise, pack, r4, texel_world, write_json)

NAME = "power_transformer"
HUB = (12.5, 11.5)                 # tap handle hub on the front of the tank (x, y)
PIVOT = [12.5, 11.5, 1.75]         # tap handle pivot: hub centre
ARM0 = 22.5                        # handle angle at tap position 0 (deg, about +Z, X towards Y)
TAP_STEP = 30                      # 5 positions: 0, 30, 60, 90, 120 deg
BROWN_PORCELAIN = (122, 70, 40)
GLASS = (150, 170, 160)
OIL = (150, 112, 40)
OAK = (112, 80, 46)
TANK_GREEN = add(GREEN, -4)


# ---------------------------------------------------------------- materials
def paint_riveted(base, pitch=3):
    """Enamel plate with a row of bolt heads just inside every edge (bolted lid, base flange)."""
    enamel = gm.paint_enamel(base)

    def f(el, face, i, j, w, h, p):
        c = enamel(el, face, i, j, w, h, p)
        if face in ("up", "down") and w >= 6 and h >= 6:
            row = (j in (1, h - 2) and 1 <= i <= w - 2 and (i - 1) % pitch == 0) or \
                  (i in (1, w - 2) and 1 <= j <= h - 2 and (j - 1) % pitch == 0)
            if row:
                return add(STEEL, 18 if face == "up" else -10)
        return c
    return f


def paint_tank():
    """Boiler-plate steel tank in green enamel with a horizontal plate seam."""
    enamel = gm.paint_enamel(TANK_GREEN, grain=3)

    def f(el, face, i, j, w, h, p):
        c = enamel(el, face, i, j, w, h, p)
        if FACES[face]["n"][0] != 1:
            if abs(p[1] - 12.5) < 0.5:              # horizontal plate seam
                return add(TANK_GREEN, -14)
        return c
    return f


def paint_radiator(hot):
    """Pressed-steel corrugated radiator element: vertical channels across the big faces.

    Hot: paint scorched brown-black, blistered, with an orange heat tint growing towards the top
    header (hot oil rises) and a wavy shimmer band, so the overloaded state reads at a glance.
    """
    base = (60, 86, 68)                     # a shade lighter than the tank, so fins catch light
    scorch = (58, 44, 34)

    def f(el, face, i, j, w, h, p):
        nax = FACES[face]["n"][0]
        if nax == 2 and w >= 3:                     # big fin faces: vertical corrugations
            k = int(math.floor(p[0] * 2 + 1e-6))
            c = add(base, (10, 2, -8, -14)[k % 4])
        elif nax == 0 and el.get("fin"):            # fin edge seen from the side: dark crease
            c = add(base, -22 if (j % 2) else -14)
        else:
            c = add(base, 0)
        c = add(c, noise(el["name"], face, i, j) * 4)
        if hot:
            heat = max(0.0, min(1.0, (p[1] - 3) / 18))          # 0 at the bottom header, 1 at the top
            c = mix(c, scorch, 0.55 + 0.25 * heat)
            wave = math.sin(p[1] * 1.7 + 0.9 * math.sin(p[2] * 0.8 + p[0] * 0.5))
            glow = heat ** 1.4 * (0.30 + 0.16 * wave)
            c = mix(c, (214, 98, 30), max(0.0, glow))
            if noise("blister", el["name"], face, i, j) > 0.86:   # blistered paint
                c = add(c, -26)
            elif noise("flake", el["name"], face, i, j) > 0.93:
                c = mix(c, (150, 120, 96), 0.5)
        return bevel(c, i, j, w, h, 0.5)
    return f


def paint_porcelain_glaze(base):
    def f(el, face, i, j, w, h, p):
        c = add(base, noise(el["name"], face, i, j) * 3)
        if FACES[face]["n"][0] != 1 and h >= 2 and j == 0:
            c = add(c, 16)                          # glaze highlight on the shed lip
        return bevel(c, i, j, w, h, 0.5)
    return f


def paint_rating_plate():
    """Cream enamel rating plate: black border, red title band, rows of 'lettering', brass screws."""
    def f(el, face, i, j, w, h, p):
        if face != "north":
            return add(BRASS, -20)
        if (i, j) in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
            return add(BRASS, 10)
        if i == 0 or j == 0 or i == w - 1 or j == h - 1:
            return ENAMEL_BLACK
        if j == 1:
            return (138, 36, 30)
        if j % 2 == 1 and noise("plate", i, j) > -0.3:
            return add(ENAMEL_BLACK, 40)
        return add(CREAM, noise(i, j) * 3)
    return f


def paint_glass():
    def f(el, face, i, j, w, h, p):
        if face == "west":
            c = OIL if j >= h // 2 else GLASS       # oil half way up the sight glass
            return add(c, 20) if i == 0 else c
        return add(BRASS, -10)
    return f


def paint_dial():
    """Brass tap-position plate."""
    metal = gm.paint_metal(BRASS)

    def f(el, face, i, j, w, h, p):
        return metal(el, face, i, j, w, h, p)
    return f


gm.MATERIALS.update({
    "tank": paint_tank(),
    "lid": paint_riveted(TANK_GREEN),
    "housing": gm.paint_enamel(TANK_GREEN, rivets=True),
    "flange": paint_riveted(IRON, 4),
    "radiator": paint_radiator(False),
    "radiator_hot": paint_radiator(True),
    "porcelain_hv": paint_porcelain_glaze(PORCELAIN),
    "porcelain_lv": paint_porcelain_glaze(BROWN_PORCELAIN),
    "rating": paint_rating_plate(),
    "glass": paint_glass(),
    "dial": paint_dial(),
    "mark": gm.paint_enamel(ENAMEL_BLACK),
    "oak": gm.paint_enamel(OAK, grain=8),
    "red": gm.paint_enamel((150, 36, 30)),
})
RADIATOR_MATS = {"radiator"}


# ---------------------------------------------------------------- shape helpers
T225 = math.tan(math.radians(22.5))


def _octa(name, axis, c, half, a0, a1, mat, **kw):
    """Regular octagonal prism along `axis` (apothem `half`): two crossed slabs plus the same two
    turned 45 deg. Each later slab is a hair shorter so no two caps share a plane (no z-fighting)."""
    t = half * T225
    out = []
    for k, (hu, hv, ang) in enumerate(((half, t, 0), (t, half, 0), (half, t, 45), (t, half, 45))):
        e = 0.02 * k
        if axis == "y":
            x, z = c
            frm, to = (x - hu, a0 + e, z - hv), (x + hu, a1 - e, z + hv)
            org = [x, (a0 + a1) / 2, z]
        else:  # x
            y, z = c
            frm, to = (a0 + e, y - hu, z - hv), (a1 - e, y + hu, z + hv)
            org = [(a0 + a1) / 2, y, z]
        kw2 = dict(kw)
        if ang:
            kw2["rot"] = (axis, ang, org)
        out.append(box(f"{name}_{k}", frm, to, mat, **kw2))
    return out


def octa_y(name, x, z, half, y0, y1, mat, **kw):
    return _octa(name, "y", (x, z), half, y0, y1, mat, **kw)


def octa_x(name, y, z, half, x0, x1, mat):
    return _octa(name, "x", (y, z), half, x0, x1, mat)


def radiator(side):
    """One radiator bank: ten pressed-steel fins between a top and bottom header, on the W or E side."""
    out = []
    xa, xb = (1.0, 7.5) if side == "w" else (24.5, 31.0)
    for k, z in enumerate(range(6, 26, 2)):
        out.append(box(f"fin_{side}_{k}", (xa, 4.5, z), (xb, 19.5, z + 1), "radiator", fin=True))
    hx0, hx1 = (2.5, 6.0) if side == "w" else (26.0, 29.5)
    px0, px1 = (6.0, 7.5) if side == "w" else (24.5, 26.0)
    for tag, y0, y1 in (("top", 19.5, 21.0), ("bottom", 3.0, 4.5)):
        out += [box(f"header_{side}_{tag}", (hx0, y0, 5.5), (hx1, y1, 26.5), "radiator"),
                box(f"header_{side}_{tag}_pipe", (px0, y0 + 0.25, 15), (px1, y1 - 0.25, 17), "radiator"),
                box(f"header_{side}_{tag}_cap_n", (hx0 + 0.25, y0 + 0.25, 5.0), (hx1 - 0.25, y1 - 0.25, 5.5),
                    "radiator"),
                box(f"header_{side}_{tag}_cap_s", (hx0 + 0.25, y0 + 0.25, 26.5), (hx1 - 0.25, y1 - 0.25, 27.0),
                    "radiator")]
    return out


def hv_bushing(tag, x, z):
    """Tall high-voltage bushing: iron flange, glazed porcelain core with four rain sheds, brass cap."""
    s = [box(f"hv_{tag}_flange", (x - 1.75, 23.5, z - 1.75), (x + 1.75, 24.25, z + 1.75), "iron")]
    s += octa_y(f"hv_{tag}_core", x, z, 0.9, 24.25, 30.5, "porcelain_hv")
    for k, y in enumerate((25.0, 26.5, 28.0, 29.5)):
        s += octa_y(f"hv_{tag}_shed{k}", x, z, 1.8, y, y + 0.6, "porcelain_hv")
    s += octa_y(f"hv_{tag}_cap", x, z, 1.05, 30.5, 31.5, "brass")
    s += [box(f"hv_{tag}_stud", (x - 0.4, 31.5, z - 0.4), (x + 0.4, 32, z + 0.4), "copper")]
    return s


def lv_bushing(tag, x, z):
    """Short low-voltage bushing in brown porcelain with a heavy copper stud for the busbar."""
    s = [box(f"lv_{tag}_flange", (x - 1.5, 23.5, z - 1.5), (x + 1.5, 24.0, z + 1.5), "iron")]
    s += octa_y(f"lv_{tag}_body", x, z, 1.1, 24.0, 26.5, "porcelain_lv")
    s += octa_y(f"lv_{tag}_shed", x, z, 1.55, 24.75, 25.35, "porcelain_lv")
    s += [box(f"lv_{tag}_stud", (x - 0.5, 26.5, z - 0.5), (x + 0.5, 28.0, z + 0.5), "copper"),
          box(f"lv_{tag}_nut", (x - 0.75, 26.5, z - 0.75), (x + 0.75, 27.0, z + 0.75), "brass")]
    return s


# ---------------------------------------------------------------- model
def power_transformer():
    s = []
    # Skid: two black I-beam runners under the tank (along X), with the bolted base flange on top.
    for tag, z0 in (("front", 5.0), ("rear", 24.0)):
        s += [box(f"skid_{tag}", (0.5, 0, z0), (31.5, 0.75, z0 + 3), "iron"),
              box(f"skid_{tag}_web", (0.5, 0.75, z0 + 1.1), (31.5, 1.5, z0 + 1.9), "iron"),
              box(f"skid_{tag}_top", (0.5, 1.5, z0 + 0.25), (31.5, 2.0, z0 + 2.75), "iron")]
    s += [box("base_flange", (7.0, 2.0, 3.5), (25.0, 3.0, 28.5), "flange")]

    # Tank: welded boiler plate, oil-tight lid bolted all round, stiffener ribs on the back.
    s += [box("tank", (7.5, 3.0, 4.0), (24.5, 22.0, 28.0), "tank"),
          box("lid", (7.0, 22.0, 3.5), (25.0, 23.5, 28.5), "lid")]
    for k, x in enumerate((10.5, 15.5, 20.5)):
        s += [box(f"rib_rear_{k}", (x, 3.0, 28.0), (x + 1, 22.0, 29.0), "tank")]
    for tag, x0, z0 in (("nw", 6.25, 4.25), ("ne", 24.75, 4.25), ("sw", 6.25, 26.75), ("se", 24.75, 26.75)):
        s += [box(f"lifting_lug_{tag}", (x0, 20.5, z0), (x0 + 1.0, 23.0, z0 + 1.0), "iron")]

    # Radiators on both sides.
    s += radiator("w") + radiator("e")

    # Lid fittings: three short LV bushings at the front, three tall HV bushings in the middle,
    # the conservator drum at the back on two saddles with a Buchholz relay in its feed pipe.
    for k, x in enumerate((11.0, 16.0, 21.0)):
        s += lv_bushing(str(k), x, 6.75)
    for k, x in enumerate((10.0, 16.0, 22.0)):
        s += hv_bushing(str(k), x, 14.0)
    for tag, x in (("w", 10.0), ("e", 22.0)):
        s += [box(f"conservator_saddle_{tag}", (x - 1, 23.5, 22.0), (x + 1, 25.75, 26.0), "iron")]
    s += octa_x("conservator", 28.25, 24.0, 3.0, 8.5, 23.5, "green")
    s += octa_x("conservator_band_w", 28.25, 24.0, 3.2, 10.25, 11.0, "iron")
    s += octa_x("conservator_band_e", 28.25, 24.0, 3.2, 21.0, 21.75, "iron")
    s += [box("conservator_sight_glass", (8.0, 27.0, 23.0), (8.5, 29.5, 25.0), "glass"),
          box("conservator_filler", (19.0, 31.0, 23.25), (20.5, 31.75, 24.75), "brass"),
          box("buchholz_pipe", (15.0, 23.5, 23.5), (17.0, 25.5, 24.5), "iron"),
          box("buchholz_relay", (14.75, 23.5, 22.25), (17.25, 25.0, 25.75), "iron"),
          box("buchholz_window", (15.25, 24.0, 22.0), (16.75, 24.75, 22.25), "glass_e")]
    # Silica-gel breather hanging off the east end of the drum.
    s += [box("breather_pipe", (23.5, 27.5, 23.5), (25.0, 28.5, 24.5), "iron"),
          box("breather_drop", (24.0, 23.5, 23.5), (25.0, 27.5, 24.5), "iron"),
          box("breather_jar", (23.75, 24.5, 23.25), (25.25, 26.75, 24.75), "glass_e")]

    # Front: tap-changer housing with a brass position plate and five marks, rating plate,
    # brass drain valve and earth terminal at the bottom.
    hx, hy = HUB
    s += [box("tap_housing", (7.75, 7.5, 2.75), (17.25, 17.5, 4.0), "housing"),
          box("tap_dial", (8.25, 10.75, 2.5), (16.75, 16.75, 2.75), "dial"),
          box("tap_boss", (hx - 1.75, hy - 1.75, 2.25), (hx + 1.75, hy + 1.75, 2.5), "iron")]
    for k in range(5):
        a = math.radians(ARM0 + TAP_STEP * k)
        mx, my = hx + 3.9 * math.cos(a), hy + 3.9 * math.sin(a)
        s += [box(f"tap_mark_{k}", (mx - 0.4, my - 0.4, 2.25), (mx + 0.4, my + 0.4, 2.5), "red" if k == 4 else "mark")]
    s += [box("rating_plate", (17.5, 12.0, 3.75), (24.0, 19.0, 4.0), "rating"),
          box("drain_valve_body", (19.5, 3.5, 2.5), (21.5, 5.5, 4.0), "brass"),
          box("drain_valve_wheel", (18.75, 4.0, 1.75), (22.25, 5.0, 2.5), "red"),
          box("drain_valve_spout", (20.0, 3.0, 2.75), (21.0, 3.5, 3.75), "brass"),
          box("earth_terminal", (9.0, 3.5, 3.25), (10.5, 5.0, 4.0), "copper")]

    # Tap handle partial: brass hub, iron lever, oak grip. Built at tap position 0 (ARM0 deg).
    h = [box("hub", (hx - 1.25, hy - 1.25, 1.0), (hx + 1.25, hy + 1.25, 2.5), "brass"),
         box("hub_cap", (hx - 0.75, hy - 0.75, 0.5), (hx + 0.75, hy + 0.75, 1.0), "brass")]
    rot = ("z", ARM0, list(PIVOT))
    h += [box("lever", (hx + 1.0, hy - 0.4, 1.25), (hx + 3.8, hy + 0.4, 2.0), "iron", rot=rot),
          box("grip", (hx + 3.6, hy - 0.75, 0.25), (hx + 5.6, hy + 0.75, 2.0), "oak", rot=rot),
          box("pointer", (hx + 2.4, hy - 0.25, 2.0), (hx + 4.2, hy + 0.25, 2.25), "brass", rot=rot)]
    return s, h


gm.MATERIALS["glass_e"] = (lambda g: (lambda el, face, i, j, w, h, p:
                                      g(el, "west" if face in ("east", "north", "south", "west") else face,
                                        i, j, w, h, p)))(paint_glass())


# ---------------------------------------------------------------- checks
def check(static, handle):
    """Bounds (0..32), max Y 32, and the handle clearing every static part at all 5 tap positions."""
    def corners(e, ang_extra=0):
        a, b = e["from"], e["to"]
        pts = [[x, y, z] for x in (a[0], b[0]) for y in (a[1], b[1]) for z in (a[2], b[2])]
        pts += [[(a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2]]
        out = []
        for p in pts:
            if "rot" in e:
                p = rot_pt(p, *e["rot"])
            if ang_extra:
                p = rot_pt(p, "z", ang_extra, PIVOT)
            out.append(p)
        return out

    problems = []
    for e in static + handle:
        for p in corners(e):
            if any(c < -1e-6 or c > 32 + 1e-6 for c in p):
                problems.append(f"{e['name']} leaves 0..32 at {r4(p)}")
                break
    for k in range(5):
        for he in handle:
            for p in corners(he, TAP_STEP * k):
                for se in static:
                    a, b = se["from"], se["to"]
                    if "rot" in se:
                        continue
                    if all(a[i] + 0.01 < p[i] < b[i] - 0.01 for i in range(3)):
                        problems.append(f"handle {he['name']} at {TAP_STEP * k} deg cuts {se['name']}")
    return problems


def rot_pt(p, axis, ang, org):
    i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[axis]
    a = math.radians(ang)
    q = list(p)
    qi, qj = p[i] - org[i], p[j] - org[j]
    q[i] = org[i] + qi * math.cos(a) - qj * math.sin(a)
    q[j] = org[j] + qi * math.sin(a) + qj * math.cos(a)
    return q


# ---------------------------------------------------------------- export
def item_display():
    """Display transforms that shrink the 32-unit model to one block and re-centre it.

    The model's centre is (16, 16, 16), half a block off a normal block's centre on every axis,
    so each translation subtracts  R * S * (8, 8, 8)  (in 1/16 units)."""
    def rot_xyz(v, deg):
        x, y, z = [math.radians(a) for a in deg]
        def rx(p):
            return [p[0], p[1] * math.cos(x) - p[2] * math.sin(x), p[1] * math.sin(x) + p[2] * math.cos(x)]
        def ry(p):
            return [p[0] * math.cos(y) + p[2] * math.sin(y), p[1], -p[0] * math.sin(y) + p[2] * math.cos(y)]
        def rz(p):
            return [p[0] * math.cos(z) - p[1] * math.sin(z), p[0] * math.sin(z) + p[1] * math.cos(z), p[2]]
        return rx(ry(rz(v)))

    base = {  # vanilla block/block values, scale halved for a 2-block machine
        "gui": ([30, 225, 0], [0, 0, 0], 0.625),
        "ground": ([0, 0, 0], [0, 3, 0], 0.25),
        "fixed": ([0, 0, 0], [0, 0, 0], 0.5),
        "thirdperson_righthand": ([75, 45, 0], [0, 2.5, 0], 0.375),
        "firstperson_righthand": ([0, 45, 0], [0, 0, 0], 0.40),
        "firstperson_lefthand": ([0, 225, 0], [0, 0, 0], 0.40),
    }
    out = {}
    for k, (rot, tr, sc) in base.items():
        s = sc / 2
        off = rot_xyz([8 * s, 8 * s, 8 * s], rot)
        out[k] = {"rotation": rot, "translation": r4([tr[i] - off[i] for i in range(3)]), "scale": [round(s, 4)] * 3}
    return out


def paint_atlas(entries, mat_override=None):
    """entries: list of (key, element). Returns (size, regions, Image)."""
    faces = []
    for key, el in entries:
        for face in FACES:
            du, dv = face_dims(el, face)
            faces.append(((key, face), (max(1, round(du)), max(1, round(dv)))))
    size, regions = pack(faces)
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    els = dict(entries)
    for (key, face), (x0, y0, w, h) in regions.items():
        el = els[key]
        mat = (mat_override or {}).get(el["mat"], el["mat"])
        fn = gm.MATERIALS[mat]
        for j in range(h):
            for i in range(w):
                px[x0 + i, y0 + j] = fn(el, face, i, j, w, h, texel_world(el, face, i, j, w, h)) + (255,)
    return size, regions, img


def build(static, handle):
    tex_dir = os.path.join(gm.ASSETS, "textures/block")
    main = [(("s", i), e) for i, e in enumerate(static) if e["mat"] not in RADIATOR_MATS] + \
           [(("h", i), e) for i, e in enumerate(handle)]
    rad = [(("s", i), e) for i, e in enumerate(static) if e["mat"] in RADIATOR_MATS]
    size0, reg0, img0 = paint_atlas(main)
    size1, reg1, img1 = paint_atlas(rad)
    _, _, img1h = paint_atlas(rad, {"radiator": "radiator_hot"})
    paths = {
        "main": os.path.join(tex_dir, f"{NAME}.png"),
        "rad": os.path.join(tex_dir, f"{NAME}_radiator.png"),
        "rad_hot": os.path.join(tex_dir, f"{NAME}_radiator_hot.png"),
    }
    img0.save(paths["main"], optimize=True)
    img1.save(paths["rad"], optimize=True)
    img1h.save(paths["rad_hot"], optimize=True)

    def java(group, els):
        out = []
        for idx, el in enumerate(els):
            e = {"name": el["name"], "from": r4(el["from"]), "to": r4(el["to"])}
            if "rot" in el:
                ax, ang, org = el["rot"]
                e["rotation"] = {"angle": ang, "axis": ax, "origin": r4(org)}
            on_rad = el["mat"] in RADIATOR_MATS
            reg, size, tex = (reg1, size1, "#1") if on_rad else (reg0, size0, "#0")
            sc = 16 / size
            # No cullface anywhere: the neighbours are the structure's own invisible blocks.
            fs = {}
            for face in FACES:
                x0, y0, w, h = reg[((group, idx), face)]
                fs[face] = {"uv": r4([x0 * sc, y0 * sc, (x0 + w) * sc, (y0 + h) * sc]), "texture": tex}
            e["faces"] = fs
            out.append(e)
        return out

    credit = "Create: Voltaic, generated by art/tools/gen_transformer.py"
    static_model = {
        "credit": credit, "ambientocclusion": False,
        "textures": {"0": f"voltaic:block/{NAME}", "1": f"voltaic:block/{NAME}_radiator",
                     "particle": f"voltaic:block/{NAME}"},
        "elements": java("s", static),
    }
    hot_model = {"credit": credit, "parent": f"voltaic:block/{NAME}",
                 "textures": {"1": f"voltaic:block/{NAME}_radiator_hot"}}
    handle_model = {"credit": credit, "texture_size": [size0, size0],
                    "textures": {"0": f"voltaic:block/{NAME}", "particle": f"voltaic:block/{NAME}"},
                    "elements": java("h", handle)}
    mdir = os.path.join(gm.ASSETS, "models/block")
    os.makedirs(os.path.join(mdir, NAME), exist_ok=True)
    write_json(os.path.join(mdir, f"{NAME}.json"), static_model)
    write_json(os.path.join(mdir, f"{NAME}_hot.json"), hot_model)
    write_json(os.path.join(mdir, NAME, "tap_handle.json"), handle_model)
    write_json(os.path.join(gm.ASSETS, "models/item", f"{NAME}.json"),
               {"parent": f"voltaic:block/{NAME}", "display": item_display()})

    tex_main = ("0", NAME, size0, paths["main"])
    tex_rad = ("1", f"{NAME}_radiator", size1, paths["rad"])
    tex_hot = ("1", f"{NAME}_radiator_hot", size1, paths["rad_hot"])
    for title, model, texs, origin in ((NAME, static_model, [tex_main, tex_rad], None),
                                       (f"{NAME}_hot", static_model, [tex_main, tex_hot], None),
                                       (f"{NAME}_tap_handle", handle_model, [tex_main], PIVOT)):
        bb = bbmodel(title, model, texs, origin)
        if title != f"{NAME}_tap_handle":
            bb["display"] = item_display()
        write_json(os.path.join(gm.ART, f"{title}.bbmodel"), bb)
    return size0, size1


def bbmodel(title, model, texs, pivot=None):
    """Blockbench 4.10 Java Block project with one or more embedded textures (per-texture UV size)."""
    tex_index = {f"#{tid}": n for n, (tid, _, _, _) in enumerate(texs)}
    tex_size = {f"#{tid}": size for tid, _, size, _ in texs}
    elements, outliner = [], []
    for e in model["elements"]:
        uid = str(uuid.uuid5(uuid.NAMESPACE_URL, f"voltaic/{title}/{e['name']}"))
        rot = [0, 0, 0]
        origin = list(pivot) if pivot else [8, 8, 8]
        if "rotation" in e:
            rot["xyz".index(e["rotation"]["axis"])] = e["rotation"]["angle"]
            origin = e["rotation"]["origin"]
        faces = {}
        for fn, fd in e["faces"].items():
            sc = tex_size[fd["texture"]] / 16
            faces[fn] = {"uv": [round(x * sc, 4) for x in fd["uv"]], "texture": tex_index[fd["texture"]]}
        elements.append({
            "name": e["name"], "box_uv": False, "rescale": False, "locked": False,
            "render_order": "default", "allow_mirror_modeling": True,
            "from": e["from"], "to": e["to"], "autouv": 0, "color": 0,
            "origin": origin, "rotation": rot, "faces": faces, "type": "cube", "uuid": uid,
        })
        outliner.append(uid)
    textures = []
    for tid, name, size, path in texs:
        textures.append({
            "path": "", "name": f"{name}.png", "folder": "block", "namespace": "voltaic",
            "id": tid, "group": "", "width": size, "height": size, "uv_width": size, "uv_height": size,
            "particle": tid == "0", "use_as_default": False, "layers_enabled": False, "sync_to_project": "",
            "render_mode": "default", "render_sides": "auto", "frame_time": 1, "frame_order_type": "loop",
            "frame_order": "", "frame_interpolate": False, "visible": True, "internal": True, "saved": True,
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "voltaic/tex/" + name)),
            "relative_path": f"../mod/src/main/resources/assets/voltaic/textures/block/{name}.png",
            "source": "data:image/png;base64," + base64.b64encode(open(path, "rb").read()).decode(),
        })
    return {
        "meta": {"format_version": "4.10", "model_format": "java_block", "box_uv": False},
        "name": title, "parent": "", "ambientocclusion": False, "front_gui_light": False,
        "visible_box": [2, 2, 1], "variable_placeholders": "", "variable_placeholder_buttons": [],
        "unhandled_root_fields": {},
        "resolution": {"width": texs[0][2], "height": texs[0][2]},
        "elements": elements, "outliner": outliner, "textures": textures,
    }


if __name__ == "__main__":
    s, h = power_transformer()
    probs = check(s, h)
    for p in probs:
        print("PROBLEM:", p)
    size0, size1 = build(s, h)
    print(f"{NAME}: {len(s)} static + {len(h)} handle elements, atlases {size0}x{size0} and {size1}x{size1}"
          f"{'' if not probs else f', {len(probs)} problems'}")
