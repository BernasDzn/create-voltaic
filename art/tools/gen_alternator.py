#!/usr/bin/env python3
"""Generates the three-phase alternator multiblock (art/alternator group, brief section 10).

A fixed 3 (X) x 3 (Y) x 2 (Z) multiblock facing north, laid out like the station dynamo: the
controller is the middle block of the north face, so the single model anchored on it spans
X -16..32, Y -16..32, Z 0..32, and Create's shaft enters the controller along Z through a clear
4x4 hole at X 6..10, Y 6..10.

Front to back along the shaft: outboard pedestal bearing, a small exciter dynamo (its own
commutator and brushes), two slip rings feeding the field, then the main machine: a grey-blue
stator frame round a laminated core with the three-phase winding's end turns showing, and inside
it a sixteen-pole salient pole wheel. Three tall porcelain bushings (one per phase) stand on a
terminal box on top, and enamel nameplates on both flanks read "3~ 2400 V" / "50 Hz".

Writes:
  - art/alternator.bbmodel and art/alternator_rotor.bbmodel (texture embedded)
  - models/block/alternator.json           static parts
  - models/block/alternator/rotor.json     pole wheel + slip rings + exciter armature, pivot (8, 8, 16)
  - models/item/alternator.json            the block model shrunk to one block via display transforms
  - textures/block/alternator.png          one atlas shared by the block and the rotor

Run from the repo root:  python3 art/tools/gen_alternator.py
"""
import base64
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_machines as gm  # noqa: E402
from gen_machines import (BRASS, COPPER, CREAM, ENAMEL_BLACK, FACES, IRON, MICA, STEEL, add, bevel,  # noqa: E402
                          box, noise, pack, r4, ring, round_ring, texel_world, face_dims, write_json)

NAME = "alternator"
CX, CY = 8.0, 8.0          # shaft axis
PIVOT = [8, 8, 16]
GREY_BLUE = (76, 92, 110)  # grey-blue enamel, the AC-era livery
LAM = (96, 100, 108)       # laminated electrical steel
T225 = math.tan(math.radians(22.5))
T1125 = math.tan(math.radians(11.25))
PLATE_DENSITY = 4          # nameplate faces are painted at 4x texel density so the rating is legible


# ---------------------------------------------------------------- materials
def paint_riveted_rows(base, pitch=3):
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


def paint_frame():
    """Grey-blue stator frame: riveted edges plus dark axial ventilation louvres on the sides."""
    rows = paint_riveted_rows(GREY_BLUE, 3)

    def f(el, face, i, j, w, h, p):
        c = rows(el, face, i, j, w, h, p)
        if FACES[face]["n"][0] != 2 and w >= 9 and h >= 5:
            # louvres: short dark slots between the rivet rows, every 3 texels along the long axis
            along_u = FACES[face]["u"][0] == 2
            a, b = (i, j) if along_u else (j, i)
            la, lb = (w, h) if along_u else (h, w)
            if 3 <= a <= la - 4 and 2 <= b <= lb - 3 and b % 3 == 0:
                return add(ENAMEL_BLACK, 8 + noise(el["name"], i, j) * 3)
            if 3 <= a <= la - 4 and 2 <= b <= lb - 3 and b % 3 == 1:
                return add(GREY_BLUE, 18)
        return c
    return f


def paint_laminations():
    """Stator core: thin lamination lines across the shaft, with slot mouths on the bore."""
    def f(el, face, i, j, w, h, p):
        nax = FACES[face]["n"][0]
        if nax == 2:
            ring_ = min(i, j, w - 1 - i, h - 1 - j)
            c = add(LAM, -8 if ring_ == 0 else 4)
            if (i + j) % 4 == 0:
                c = add(c, -14)
        else:
            c = add(LAM, 8 if int(math.floor(p[2] * 2)) % 2 else -8)
        c = add(c, noise(el["name"], face, i, j) * 4)
        return bevel(c, i, j, w, h, 0.5)
    return f


def paint_end_turns():
    """Three-phase winding overhang: copper with phase-coloured tape every few texels."""
    tapes = [(150, 40, 34), (196, 160, 52), (40, 70, 140)]

    def f(el, face, i, j, w, h, p):
        ang = math.degrees(math.atan2(p[1] - CY, p[0] - CX)) % 360
        k = int(ang // 15)
        c = COPPER if k % 2 == 0 else add(COPPER, -26)
        if FACES[face]["n"][0] == 2 and int(ang // 7.5) % 6 == 0:
            c = tapes[(k // 2) % 3]
        c = add(c, noise(el["name"], face, i, j) * 5)
        return bevel(c, i, j, w, h, 0.5)
    return f


def paint_slip_ring():
    def f(el, face, i, j, w, h, p):
        c = add(BRASS, noise(el["name"], face, i, j) * 4)
        if FACES[face]["n"][0] != 2:
            # bright running track worn by the brushes
            t = (p[2] % 1.0)
            c = add(c, 22 if 0.25 < t < 0.75 else -4)
        return bevel(c, i, j, w, h, 0.6)
    return f


def paint_mica():
    def f(el, face, i, j, w, h, p):
        return bevel(add(MICA, noise(el["name"], face, i, j) * 6), i, j, w, h, 0.6)
    return f


def paint_pole():
    """Salient pole body: laminated iron, darker than the shoe."""
    def f(el, face, i, j, w, h, p):
        c = add(LAM, -18 + (6 if int(math.floor(p[2] * 2)) % 2 else -6) + noise(el["name"], face, i, j) * 4)
        return bevel(c, i, j, w, h, 0.5)
    return f


def paint_field_coil():
    """Field winding wrapped round each pole: copper turns with a varnished insulation edge."""
    def f(el, face, i, j, w, h, p):
        if FACES[face]["n"][0] == 2:
            ring_ = min(i, j, w - 1 - i, h - 1 - j)
            c = COPPER if ring_ % 2 == 0 else add(COPPER, -34)
            if ring_ == 0:
                c = (92, 58, 30)   # varnished cotton tape
        else:
            c = (92, 58, 30) if int(math.floor(p[2])) % 3 == 0 else add(COPPER, -10 if j % 2 else 6)
        return bevel(add(c, noise(el["name"], face, i, j) * 5), i, j, w, h, 0.5)
    return f


def paint_hv_bushing():
    """Glazed brown porcelain with sheds, darker on the undersides."""
    glaze = (120, 70, 42)

    def f(el, face, i, j, w, h, p):
        c = add(glaze, noise(el["name"], face, i, j) * 4)
        if face == "down":
            c = add(c, -20)
        if face == "up":
            c = add(c, 12)
        if FACES[face]["n"][0] != 1 and w >= 2:
            t = i / max(1, w - 1)
            c = add(c, 26 * math.exp(-((t - 0.3) ** 2) / 0.03) - 6)   # glaze highlight
        return bevel(c, i, j, w, h, 0.5)
    return f


# 3x5 pixel font for the rating plate
GLYPHS = {
    "3": ["111", "001", "011", "001", "111"], "2": ["111", "001", "111", "100", "111"],
    "4": ["101", "101", "111", "001", "001"], "0": ["111", "101", "101", "101", "111"],
    "5": ["111", "100", "111", "001", "111"], "V": ["101", "101", "101", "101", "010"],
    "H": ["101", "101", "111", "101", "101"], "z": ["111", "001", "010", "100", "111"],
    "~": ["0000", "0000", "0101", "1010", "0000"], " ": ["00"] * 5,
}


def text_pixels(lines, w, h):
    """Set of (i, j) texels lit by the text lines, each line centred, 1 texel letter spacing."""
    lit = set()
    total_h = len(lines) * 5 + (len(lines) - 1) * 2
    y0 = (h - total_h) // 2
    for n, line in enumerate(lines):
        lw = sum(len(GLYPHS[ch][0]) + 1 for ch in line) - 1
        x = (w - lw) // 2
        for ch in line:
            for gy, row in enumerate(GLYPHS[ch]):
                for gx, bit in enumerate(row):
                    if bit == "1":
                        lit.add((x + gx, y0 + n * 7 + gy))
            x += len(GLYPHS[ch][0]) + 1
    return lit


def paint_rating_plate():
    cache = {}

    def f(el, face, i, j, w, h, p):
        if face != el.get("plate_face"):
            return bevel(add(BRASS, noise(el["name"], face, i, j) * 4), i, j, w, h, 0.6)
        if (w, h) not in cache:
            cache[(w, h)] = text_pixels(["3~ 2400 V", "50 Hz"], w, h)
        if i < 2 or j < 2 or i >= w - 2 or j >= h - 2:
            c = add(BRASS, 10 if (i < 2 or j < 2) else -18)
            if (i, j) in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)):
                return add(STEEL, 20)
            return add(c, noise(el["name"], i, j) * 4)
        if (i, j) in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)):
            return add(STEEL, 20)      # corner screws
        if (i, j) in cache[(w, h)]:
            return CREAM
        return add(ENAMEL_BLACK, noise(el["name"], i, j) * 3)
    return f


def paint_bed():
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
    "frame": paint_frame(),
    "blue": gm.paint_enamel(GREY_BLUE),
    "blue_riveted": paint_riveted_rows(GREY_BLUE, 3),
    "iron_flange": paint_riveted_rows(IRON, 4),
    "bed": paint_bed(),
    "lam": paint_laminations(),
    "end_turns": paint_end_turns(),
    "slip_ring": paint_slip_ring(),
    "mica": paint_mica(),
    "pole": paint_pole(),
    "field_coil": paint_field_coil(),
    "hv_bushing": paint_hv_bushing(),
    "rating": paint_rating_plate(),
})


# ---------------------------------------------------------------- helpers
def radial(name, r0, r1, half_w, z0, z1, mat, side, angle=0, **kw):
    """A box between radius r0 and r1 on side e/w/n/s, optionally turned about the shaft axis."""
    if side == "e":
        el = box(name, (CX + r0, CY - half_w, z0), (CX + r1, CY + half_w, z1), mat, **kw)
    elif side == "w":
        el = box(name, (CX - r1, CY - half_w, z0), (CX - r0, CY + half_w, z1), mat, **kw)
    elif side == "n":
        el = box(name, (CX - half_w, CY + r0, z0), (CX + half_w, CY + r1, z1), mat, **kw)
    else:
        el = box(name, (CX - half_w, CY - r1, z0), (CX + half_w, CY - r0, z1), mat, **kw)
    if angle:
        el["rot"] = ("z", angle, [CX, CY, (z0 + z1) / 2])
    return el


# Minecraft rotations are limited to 0, +-22.5 and +-45, which is still enough for 16 evenly
# spaced spokes: E and W turned 0/+-22.5/+-45, N and S turned 0/+-22.5.
DIRS16 = [("e", 0), ("e", 22.5), ("e", 45), ("n", -22.5), ("n", 0), ("n", 22.5), ("w", -45), ("w", -22.5),
          ("w", 0), ("w", 22.5), ("w", 45), ("s", -22.5), ("s", 0), ("s", 22.5), ("e", -45), ("e", -22.5)]
DIRS8 = [("e", 0), ("e", 45), ("n", 0), ("w", -45), ("w", 0), ("w", 45), ("s", 0), ("e", -45)]


def spokes(name, dirs, r0, r1, half_w, z0, z1, mat):
    return [radial(f"{name}_{k:02d}", r0, r1, half_w, z0, z1, mat, side, ang) for k, (side, ang) in enumerate(dirs)]


def poly_ring(name, dirs, r0, r1, z0, z1, mat, tan_half):
    """A regular 8- or 16-sided annulus, each side just long enough for the outer corners to meet."""
    return spokes(name, dirs, r0, r1, r1 * tan_half + 0.05, z0, z1, mat)


def pedestal(tag, z0, z1, cheek_in, cap_y):
    return [box(f"pedestal_{tag}_foot", (1, -14, z0 - 0.5), (15, -10, z1 + 0.5), "iron"),
            box(f"pedestal_{tag}_column", (5.5, -10, z0), (10.5, CY - cheek_in, z1), "iron"),
            box(f"bearing_{tag}_cheek_w", (3.5, CY - cheek_in, z0), (CX - cheek_in, cap_y, z1), "iron"),
            box(f"bearing_{tag}_cheek_e", (CX + cheek_in, CY - cheek_in, z0), (12.5, cap_y, z1), "iron"),
            box(f"bearing_{tag}_cap", (3.5, cap_y, z0), (12.5, cap_y + 1.5, z1), "brass"),
            box(f"bearing_{tag}_oiler", (7.25, cap_y + 1.5, z0 + 0.5), (8.75, cap_y + 3, z1 - 0.5), "brass")]


def slip_ring(name, z0, z1):
    """Like round_ring, but its bore (2.5) sits inside the mica sleeve so no faces coincide."""
    c, core, out, hw = 8.0, 3.0, 4.5, 1.75
    return ring(name, core, 2.5, z0, z1, "slip_ring") + [
        box(name + "_slab_top", (c - hw, c + core, z0), (c + hw, c + out, z1), "slip_ring"),
        box(name + "_slab_bottom", (c - hw, c - out, z0), (c + hw, c - core, z1), "slip_ring"),
        box(name + "_slab_west", (c - out, c - hw, z0), (c - core, c + hw, z1), "slip_ring"),
        box(name + "_slab_east", (c + core, c - hw, z0), (c + out, c + hw, z1), "slip_ring"),
    ]


# ---------------------------------------------------------------- model
def alternator():
    s = []
    # Riveted black bedplate over the 3x2 footprint.
    s += [box("bedplate", (-15.5, -16, 0.5), (31.5, -14, 31.5), "bed")]

    # Outboard bearing at the very front, rear bearing behind the stator.
    s += pedestal("front", 0.5, 2.5, 2.0, 10.0)
    s += pedestal("rear", 30, 31.5, 2.5, 10.5)
    s += [box("bearing_rear_end_cap", (CX - 2.5, CY - 2.5, 31.5), (CX + 2.5, CY + 2.5, 31.75), "brass")]

    # Exciter: a small four-pole dynamo overhung on the front of the shaft.
    s += poly_ring("exciter_yoke", DIRS8, 6.5, 8.5, 4.25, 9.75, "blue", T225)
    s += poly_ring("exciter_flange", DIRS8, 7.5, 9.0, 3.75, 4.25, "iron", T225)
    s += spokes("exciter_pole", [("e", 45), ("w", -45), ("w", 45), ("e", -45)], 5.85, 6.6, 1.5, 4.75, 9.25, "iron")
    s += [box("exciter_foot", (2.5, -14, 4.5), (13.5, CY - 8.6, 9.5), "iron")]
    # Exciter brushes on the commutator (east and west), on a small rocker arm.
    for side in ("e", "w"):
        s += [radial(f"exciter_brush_{side}", 4.45, 5.1, 0.6, 2.85, 3.85, "carbon", side),
              radial(f"exciter_brush_holder_{side}", 5.1, 6.2, 0.85, 2.75, 3.95, "brass", side)]
    s += [box("exciter_rocker", (CX - 6.8, CY - 0.5, 3.0), (CX - 6.2, CY + 0.5, 3.75), "iron"),
          box("exciter_rocker_e", (CX + 6.2, CY - 0.5, 3.0), (CX + 6.8, CY + 0.5, 3.75), "iron")]

    # Slip-ring brush gear: a post on the east side carrying an insulated bar over both rings.
    s += [box("brush_post", (14.25, -14, 10.75), (15.0, 14.5, 12.25), "iron"),
          box("brush_bar", (6.0, 14.0, 10.5), (15.25, 15.0, 12.5), "iron")]
    for tag, z0, z1 in (("a", 10.25, 11.25), ("b", 11.75, 12.75)):
        s += [box(f"slip_brush_{tag}", (7.4, 13.0, z0 + 0.15), (8.6, 13.6, z1 - 0.15), "carbon"),
              box(f"slip_brush_holder_{tag}", (7.1, 13.6, z0), (8.9, 14.0, z1), "brass")]
    # Field leads: copper straps from the exciter brush rocker up to the slip-ring brush bar.
    s += [box("field_lead_riser", (13.0, CY + 0.5, 3.0), (13.75, 14.0, 3.75), "copper"),
          box("field_lead_run", (13.0, 13.25, 3.75), (13.75, 14.0, 11.0), "copper"),
          box("field_lead_tie", (13.0, CY - 0.25, 3.0), (CX + 6.8, CY + 0.5, 3.75), "copper")]

    # Main machine: grey-blue octagonal stator frame with black riveted end rings, laminated
    # sixteen-sided core, and the three-phase end turns sticking out of the core at both ends.
    s += poly_ring("stator_frame", DIRS8, 15.75, 18.5, 15.0, 29.0, "frame", T225)
    s += poly_ring("frame_ring_front", DIRS8, 16.75, 19.0, 14.25, 15.0, "iron_flange", T225)
    s += poly_ring("frame_ring_rear", DIRS8, 16.75, 19.0, 29.0, 29.75, "iron_flange", T225)
    s += poly_ring("stator_core", DIRS16, 13.25, 15.7, 16.0, 28.0, "lam", T1125)
    s += poly_ring("end_turns_front", DIRS16, 13.5, 15.5, 14.75, 16.0, "end_turns", T1125)
    s += poly_ring("end_turns_rear", DIRS16, 13.5, 15.5, 28.0, 29.25, "end_turns", T1125)
    s += [box("stator_foot_w", (-13.5, -14, 15.5), (-4, -6, 28.5), "blue_riveted"),
          box("stator_foot_e", (20, -14, 15.5), (29.5, -6, 28.5), "blue_riveted")]
    # Rear end shield: three arms from the frame to the rear bearing hub.
    s += [radial("rear_arm_e", 3.0, 16.0, 1.25, 29.75, 30.5, "iron", "e"),
          radial("rear_arm_w", 3.0, 16.0, 1.25, 29.75, 30.5, "iron", "w"),
          radial("rear_arm_n", 3.0, 16.0, 1.25, 29.75, 30.5, "iron", "n"),
         ] + ring("rear_hub", 3.0, 2.25, 29.75, 30.0, "iron")

    # Terminal box on top with three tall high-voltage bushings, one per phase, and the cable
    # lugs bolted on top. They're twice as tall as the station dynamo's low-voltage bushings.
    s += [box("terminal_box", (-0.5, 25.5, 17.0), (16.5, 28.0, 27.0), "blue_riveted"),
          box("terminal_box_lid", (-1.0, 28.0, 16.5), (17.0, 28.5, 27.5), "iron")]
    for tag, x in (("u", 2.5), ("v", 8.0), ("w", 13.5)):
        z = 22.0
        s += [box(f"bushing_{tag}_flange", (x - 1.75, 28.5, z - 1.75), (x + 1.75, 29.0, z + 1.75), "iron"),
              box(f"bushing_{tag}_core", (x - 0.9, 29.0, z - 0.9), (x + 0.9, 31.25, z + 0.9), "hv_bushing")]
        for n, y in enumerate((29.25, 30.0, 30.75)):
            hw = 1.6 - 0.2 * n
            s += [box(f"bushing_{tag}_shed_{n}", (x - hw, y, z - hw), (x + hw, y + 0.4, z + hw), "hv_bushing")]
        s += [box(f"bushing_{tag}_stud", (x - 0.4, 31.25, z - 0.4), (x + 0.4, 32.0, z + 0.4), "brass")]
    s += [box("lifting_lug_front", (7, 25.5, 15.25), (9, 27.5, 16.5), "iron")]

    # Enamel rating plates on both flanks of the frame ("3~ 2400 V / 50 Hz").
    s += [box("nameplate_w", (-10.75, 4.0, 16.25), (-10.5, 9.0, 27.75), "rating", plate_face="west"),
          box("nameplate_e", (26.5, 4.0, 16.25), (26.75, 9.0, 27.75), "rating", plate_face="east")]

    r = []
    # Exciter armature and its commutator.
    r += round_ring("exciter_commutator", 3.0, 3.5, 1.5, 2.75, 4.0, "commutator")
    r += round_ring("exciter_armature", 4.0, 5.0, 2.0, 4.5, 9.5, "armature")
    # Two slip rings on a mica sleeve, feeding the field.
    r += round_ring("slip_sleeve", 2.75, 3.25, 1.25, 9.75, 13.25, "mica")
    r += slip_ring("slip_ring_a", 10.25, 11.25)
    r += slip_ring("slip_ring_b", 11.75, 12.75)
    r += round_ring("shaft_collar", 3.0, 3.5, 1.5, 13.25, 16.0, "steel")
    # Pole wheel: a solid hub behind the controller cell, an octagonal rim and sixteen salient poles.
    r += [box("hub", (CX - 3.5, CY - 3.5, 16.0), (CX + 3.5, CY + 3.5, 28.5), "steel")]
    r += poly_ring("rim", DIRS8, 3.5, 7.5, 16.25, 28.0, "iron", T225)
    r += spokes("pole", DIRS16, 7.4, 11.75, 0.9, 16.75, 27.5, "pole")
    r += spokes("field_coil", DIRS16, 8.0, 11.0, 1.45, 17.25, 27.0, "field_coil")
    r += spokes("pole_shoe", DIRS16, 11.75, 12.75, 1.95, 16.5, 27.75, "lam")
    r += [box("shaft_stub", (6.5, 6.5, 28.5), (9.5, 9.5, 31.25), "steel")]
    return s, r


# ---------------------------------------------------------------- export
def item_display():
    def rot_xyz(v, deg):
        x, y, z = [math.radians(a) for a in deg]
        def rx(p):
            return [p[0], p[1] * math.cos(x) - p[2] * math.sin(x), p[1] * math.sin(x) + p[2] * math.cos(x)]
        def ry(p):
            return [p[0] * math.cos(y) + p[2] * math.sin(y), p[1], -p[0] * math.sin(y) + p[2] * math.cos(y)]
        def rz(p):
            return [p[0] * math.cos(z) - p[1] * math.sin(z), p[0] * math.sin(z) + p[1] * math.cos(z), p[2]]
        return rx(ry(rz(v)))

    base = {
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
                k = PLATE_DENSITY if face == el.get("plate_face") else 1
                faces.append(((g, idx, face), (max(1, round(du * k)), max(1, round(dv * k)))))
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
        sc = 16 / size
        for idx, el in enumerate(groups[g]):
            e = {"name": el["name"], "from": r4(el["from"]), "to": r4(el["to"])}
            if "rot" in el:
                ax, ang, org = el["rot"]
                e["rotation"] = {"angle": ang, "axis": ax, "origin": r4(org)}
            e["faces"] = {}
            for face in FACES:
                x0, y0, w, h = regions[(g, idx, face)]
                e["faces"][face] = {"uv": r4([x0 * sc, y0 * sc, (x0 + w) * sc, (y0 + h) * sc]), "texture": "#0"}
            els.append(e)
        return els

    def model_json(g):
        m = {"credit": "Create: Voltaic, generated by art/tools/gen_alternator.py", "texture_size": [size, size]}
        if g == "static":
            m["ambientocclusion"] = False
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
                if not any(e["rotation"]):
                    e["origin"] = list(PIVOT)
        write_json(os.path.join(gm.ART, f"{title}.bbmodel"), bb)
    return size


if __name__ == "__main__":
    s, r = alternator()
    size = build(s, r)
    print(f"{NAME}: {len(s)} static + {len(r)} rotor elements, atlas {size}x{size}")
