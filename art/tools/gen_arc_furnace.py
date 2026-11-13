#!/usr/bin/env python3
"""Generates the arc furnace multiblock (art/arc-furnace group, brief section 14).

Fixed multiblock, 3 wide (X) x 2 tall (Y) x 2 deep (Z), facing north. The model is anchored on
the controller (bottom-middle-front block), so it spans X -16..32, Y 0..32, Z 0..32.

A 1910s Heroult-type furnace: a riveted steel shell on two rockers (it tilts forward to pour
through the tapping spout at the front), water-cooled upper shell panels and roof, a firebrick
"delta" in the centre of the roof, three graphite electrodes in a triangle held by copper clamp
heads on steel arms, the arms riding on three mast columns on the east plinth, and thick
flexible cables dropping from the arm ends into a terminal box. Slag door and operator's
platform on the west side.

Writes:
  - art/arc_furnace.bbmodel, art/arc_furnace_electrodes.bbmodel, art/arc_furnace_glow.bbmodel
  - models/block/arc_furnace.json               (static body)
  - models/block/arc_furnace/electrodes.json    (partial: electrodes, clamp arms, mast sleeves,
                                                 upper cable runs; code translates it along -Y)
  - models/block/arc_furnace/glow.json          (partial: full-bright glow, drawn while working)
  - models/item/arc_furnace.json                (the whole machine shrunk into one block)
  - textures/block/arc_furnace.png              (one atlas shared by all of them)

Element coordinates must stay inside -16..32 on every axis, partials included (vanilla's model
loader rejects anything outside, and Create bakes partials through it). So the electrodes
partial is modelled RAISED (idle), with the electrode tops at Y 32, and code lowers it by up
to ELECTRODE_TRAVEL px while the furnace works.

Run from the repo root:  python3 art/tools/gen_arc_furnace.py
"""
import base64
import itertools
import math
import os
import sys
import uuid

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_machines as gm  # noqa: E402  (shared palette, painters, packing, bbmodel writer)
from gen_machines import FACES, add, bevel, box, mix, noise  # noqa: E402

NAME = "arc_furnace"
ASSETS, ART = gm.ASSETS, gm.ART

# ---------------------------------------------------------------- palette
SHELL = (64, 64, 68)          # soot-darkened riveted boiler plate
PANEL = (58, 80, 70)          # water-cooled panels in the mod's dark green enamel
SEAL = (84, 72, 58)           # sand seal between shell and roof
FIREBRICK = (196, 174, 136)   # refractory (magnesite/silica brick)
GRAPHITE = (58, 58, 62)
RUBBER = (34, 32, 32)
CONCRETE = (148, 146, 138)
CHECKER = (92, 94, 98)
GLOW_HOT = (255, 238, 196)
GLOW_ORANGE = (255, 150, 48)

ELECTRODE_TRAVEL = 4          # px the code lowers the electrodes partial while working
CX, CZ = 8.0, 17.0            # furnace axis
ELECTRODES = {"e1": (12.0, 17.0), "e2": (6.0, 13.5), "e3": (6.0, 20.5)}  # triangle, apex east
EL_HALF = 1.5                 # electrodes are 3x3 px
COLLAR_IN, COLLAR_OUT = 2.0, 2.75
CLAMP_HALF = 2.0
MAST_X = (25.0, 27.0)
CABLE_X = (29.0, 30.75)


def fl(x):
    return int(math.floor(x + 1e-6))


def q(x):
    return round(x * 4) / 4


# ---------------------------------------------------------------- painters
def paint_shell():
    """Riveted plate: a horizontal seam with a rivet row at Y 7.5, vertical butt straps every
    6 px with rivets, a little heat tint towards the top."""
    def f(el, face, i, j, w, h, p):
        n = noise(el["name"], face, i, j)
        c = add(SHELL, n * 3 + noise(el["name"], face, i // 4, j // 3) * 2)
        nax = FACES[face]["n"][0]
        along = fl(p[2] if nax == 0 else p[0])
        y = fl(p[1])
        if nax != 1:
            if y == 7:
                c = add(SHELL, 16 if along % 2 == 0 else -8)
            elif along % 6 == 0:
                c = add(SHELL, 16 if y % 2 == 1 else 6)
            elif along % 6 == 1:
                c = add(c, -8)
            if p[1] > 8:
                c = mix(c, (92, 66, 52), 0.18)
        return bevel(c, i, j, w, h, 0.4)
    return f


def paint_panel():
    """Water-cooled panel: rows of 1 px pipe (lit top, shaded underside), headers every 8 px."""
    def f(el, face, i, j, w, h, p):
        nax = FACES[face]["n"][0]
        n = noise(el["name"], face, i, j)
        if nax == 1:
            row, along = fl(p[2]), fl(p[0])
        else:
            row, along = fl(p[1] * 2), fl(p[2] if nax == 0 else p[0])
        c = add(PANEL, n * 2 + (9 if row % 2 == 0 else -9))
        if along % 8 == 4:
            c = add(PANEL, -18 + n * 2)  # header pipe / panel joint
        return c
    return f


def paint_firebrick():
    """Refractory brick in world space: 3 px courses, 5 px bricks, thin dark joints, scorching."""
    def f(el, face, i, j, w, h, p):
        nax = FACES[face]["n"][0]
        n = noise(el["name"], face, i, j)
        if nax == 1:
            row, along = fl(p[2] * 1.0), p[0]
            course = row // 2
            if row % 2 == 1 and fl(p[2] * 2) % 4 == 3:
                return add(FIREBRICK, -50)
        else:
            row, along = fl(p[1] * 2), (p[2] if nax == 0 else p[0])
            course = row // 3
            if row % 3 == 2:
                return add(FIREBRICK, -48)
        a = along + (2.5 if course % 2 else 0)
        if fl(a * 2) % 10 == 0:
            return add(FIREBRICK, -44)
        c = add(FIREBRICK, noise(el["name"], face, course, fl(a / 5)) * 12 + n * 5)
        if noise("scorch", el["name"], face, i // 2, j // 2) > 0.45:
            c = mix(c, (110, 84, 64), 0.35)
        return c
    return f


def paint_graphite():
    """Machined graphite: dull grey sheen, threaded nipple joints every 9 px."""
    def f(el, face, i, j, w, h, p):
        n = noise(el["name"], face, i, j)
        c = add(GRAPHITE, n * 4)
        if FACES[face]["n"][0] != 1:
            t = i / max(1, w - 1)
            c = add(c, 12 * math.exp(-((t - 0.35) ** 2) / 0.03) - 3)
            if abs((p[1] - 25.0) % 9) < 0.35 or abs((p[1] - 25.0) % 9 - 9) < 0.35:
                c = add(GRAPHITE, -18)
            if p[1] < 23:  # tip glazed by the arc
                c = mix(c, (96, 74, 62), 0.25)
        else:
            c = add(c, 6)
        return c
    return f


def paint_rubber():
    """Braided rubber-covered flexible cable: diagonal braid, brass ferrule bands."""
    def f(el, face, i, j, w, h, p):
        n = noise(el["name"], face, i, j)
        y = p[1]
        if (y % 6) < 0.6 and FACES[face]["n"][0] != 1:
            return bevel(add(gm.BRASS, -10 + n * 5), i, j, w, h, 0.3)
        braid = (fl(y * 2) + i) % 3
        c = add(RUBBER, (8 if braid == 0 else -2) + n * 4)
        return bevel(c, i, j, w, h, 0.5)
    return f


def paint_concrete():
    def f(el, face, i, j, w, h, p):
        c = add(CONCRETE, noise(el["name"], face, i, j) * 7 + noise(el["name"], face, i // 3, j // 3) * 6)
        if noise("stain", fl(p[0]), fl(p[2])) > 0.8:
            c = add(c, -16)
        return bevel(c, i, j, w, h, 0.6)
    return f


def paint_checker():
    """Steel checker plate: raised diagonal lugs in a 2 px grid."""
    def f(el, face, i, j, w, h, p):
        c = add(CHECKER, noise(el["name"], face, i, j) * 4)
        if FACES[face]["n"][0] == 1:
            a, b = fl(p[0] * 2), fl(p[2] * 2)
            if (a + b) % 4 == 0 and (a % 2 == 0):
                c = add(c, 18)
            elif (a - b) % 4 == 0 and (a % 2 == 1):
                c = add(c, 12)
        return bevel(c, i, j, w, h, 0.6)
    return f


def paint_glow():
    """Arc light: white-hot core fading to orange, a little flicker texture."""
    def f(el, face, i, j, w, h, p):
        n = noise(el["name"], face, i, j)
        t = 0.5 + 0.5 * math.sin(p[0] * 1.3 + p[2] * 0.9 + p[1] * 2.1)
        c = mix(GLOW_ORANGE, GLOW_HOT, 0.25 + 0.6 * t)
        return add(c, n * 8)
    return f


def paint_plate():
    """Black enamel plate, brass border, cream maker's name and a line of small print."""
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


MATERIALS = dict(gm.MATERIALS)
MATERIALS.update({
    "shell": paint_shell(),
    "panel": paint_panel(),
    "seal": gm.paint_enamel(SEAL, grain=6),
    "firebrick": paint_firebrick(),
    "graphite": paint_graphite(),
    "rubber": paint_rubber(),
    "concrete": paint_concrete(),
    "checker": paint_checker(),
    "glow": paint_glow(),
    "plate": paint_plate(),
    "rail": gm.paint_metal((104, 100, 98), 5),
})


# ---------------------------------------------------------------- shapes
SIDES = ("north", "south", "west", "east")


def disc(name, r, y0, y1, mat, top=True, bottom=False, cx=CX, cz=CZ, grow=0.0, **kw):
    """A 12-sided round slab from five non-overlapping boxes: a centre square of half-size
    0.85 r plus a slab on each side reaching r, 0.5 r wide. Inner faces are dropped, so no
    two faces in the same direction share a plane (no z-fighting on the top)."""
    m, s = q(r * 0.85) + grow, q(r * 0.5) + grow
    r = r + grow
    vert = tuple(f for f, on in (("up", top), ("down", bottom)) if on)
    out = [box(f"{name}_c", (cx - m, y0, cz - m), (cx + m, y1, cz + m), mat, only=SIDES + vert, **kw),
           box(f"{name}_n", (cx - s, y0, cz - r), (cx + s, y1, cz - m), mat,
               only=("north", "west", "east") + vert, **kw),
           box(f"{name}_s", (cx - s, y0, cz + m), (cx + s, y1, cz + r), mat,
               only=("south", "west", "east") + vert, **kw),
           box(f"{name}_w", (cx - r, y0, cz - s), (cx - m, y1, cz + s), mat,
               only=("west", "north", "south") + vert, **kw),
           box(f"{name}_e", (cx + m, y0, cz - s), (cx + r, y1, cz + s), mat,
               only=("east", "north", "south") + vert, **kw)]
    return out


def square_ring(name, cx, cz, half_out, half_in, y0, y1, mat, **kw):
    o, i = half_out, half_in
    return [box(f"{name}_n", (cx - o, y0, cz - o), (cx + o, y1, cz - i), mat, **kw),
            box(f"{name}_s", (cx - o, y0, cz + i), (cx + o, y1, cz + o), mat, **kw),
            box(f"{name}_w", (cx - o, y0, cz - i), (cx - i, y1, cz + i), mat, **kw),
            box(f"{name}_e", (cx + i, y0, cz - i), (cx + o, y1, cz + i), mat, **kw)]


# ---------------------------------------------------------------- layout (Y levels)
RAIL_Y = (0, 1)
ROCKER_Y = (1, 3)
HEARTH_Y = (3, 5)
LOWER_Y = (5, 10)
BAND_Y = (9.5, 10.5)
UPPER_Y = (10, 16)
FLANGE_Y = (16, 17)
SEAL_Y = (17, 18)
RING_Y = (18, 19.25)
TIER_Y = (19.25, 20.25)
DELTA_Y = (20.25, 21.25)
COLLAR_Y = (21.25, 22.25)
ARM_Y = (26.75, 28.25)
CLAMP_Y = (26.5, 28.75)
SLEEVE_Y = (25.25, 29.75)
SHELL_R = 13.5


def static():
    s = []
    # rails and rockers (the furnace tilts forward on the rockers to pour)
    for tag, xa in (("w", 0.0), ("e", 13.5)):
        s.append(box(f"rail_{tag}", (xa - 0.5, RAIL_Y[0], 1), (xa + 3, RAIL_Y[1], 31), "rail"))
        s += [box(f"rocker_{tag}_mid", (xa, ROCKER_Y[0], 9), (xa + 2.5, ROCKER_Y[1], 25), "iron"),
              box(f"rocker_{tag}_n", (xa, ROCKER_Y[0] + 0.75, 5.5), (xa + 2.5, ROCKER_Y[1], 9), "iron"),
              box(f"rocker_{tag}_s", (xa, ROCKER_Y[0] + 0.75, 25), (xa + 2.5, ROCKER_Y[1], 28.5), "iron")]
    # shell: dished hearth, riveted lower shell, stiffener band, water-cooled upper shell, flange
    s += disc("hearth", 11, *HEARTH_Y, "shell", top=False, bottom=True)
    s += disc("lower_shell", SHELL_R, *LOWER_Y, "shell", top=False, bottom=True)
    s += disc("band", 14, *BAND_Y, "iron_bolted", top=True, bottom=True)
    s += disc("upper_shell", SHELL_R, *UPPER_Y, "panel", top=False)
    s += disc("flange", 14.5, *FLANGE_Y, "iron_bolted", top=True, bottom=True)
    s += disc("seal", 13, *SEAL_Y, "seal", top=False)
    # domed roof: water-cooled ring, second tier, firebrick delta, electrode collars
    s += disc("roof_ring", 14, *RING_Y, "panel", top=True, bottom=True)
    s += disc("roof_tier", 11, *TIER_Y, "panel", top=True)
    s += disc("delta", 7.5, *DELTA_Y, "firebrick", top=True)
    for k, (ex, ez) in ELECTRODES.items():
        s += square_ring(f"collar_{k}", ex, ez, COLLAR_OUT, COLLAR_IN, *COLLAR_Y, "copper")
    # cooling-water ribs on the roof ring (N, S, W; the arms pass over the east side)
    rib = (RING_Y[1], RING_Y[1] + 0.75)
    s += [box("rib_n", (CX - 0.5, rib[0], CZ - 14), (CX + 0.5, rib[1], CZ - 11), "steel"),
          box("rib_s", (CX - 0.5, rib[0], CZ + 11), (CX + 0.5, rib[1], CZ + 14), "steel"),
          box("rib_w", (CX - 14, rib[0], CZ - 0.5), (CX - 11, rib[1], CZ + 0.5), "steel"),
          box("rib_e", (CX + 11, rib[0], CZ - 0.5), (CX + 14, rib[1], CZ + 0.5), "steel")]
    # lifting lugs on the roof ring
    for k, (lx, lz) in enumerate(((CX - 10.5, CZ - 10.5), (CX + 10.5, CZ - 10.5), (CX - 10.5, CZ + 10.5), (CX + 10.5, CZ + 10.5))):
        s.append(box(f"roof_lug{k}", (lx - 0.5, rib[0], lz - 0.5), (lx + 0.5, rib[1] + 0.75, lz + 0.5), "iron"))

    # tapping spout at the front: steel trough, firebrick channel, pouring lip, bracket
    z_sh = CZ - SHELL_R  # 3.5, front of the shell
    s += [box("spout_floor", (4.5, 11, 0.5), (11.5, 12.5, z_sh), "shell"),
          box("spout_channel", (5.5, 12.5, 0.5), (10.5, 13, z_sh), "firebrick"),
          box("spout_wall_w", (4.5, 12.5, 0.5), (5.5, 14.5, z_sh), "shell"),
          box("spout_wall_e", (10.5, 12.5, 0.5), (11.5, 14.5, z_sh), "shell"),
          box("spout_lip", (6, 11.75, 0), (10, 12.75, 0.5), "iron"),
          box("spout_bracket", (7, 9, 1.5), (9, 11, z_sh - 0.25), "iron")]
    # enamel nameplate on the lower shell (front)
    s.append(box("nameplate", (3, 6, z_sh - 0.25), (13, 9, z_sh), "plate", only=("north", "west", "east", "up", "down")))

    # slag door on the west side: water-cooled copper frame, iron door, glowing slit above it
    xw = CX - SHELL_R  # -5.5
    s += [box("door_lintel", (xw - 1.5, 13, 12.5), (xw, 14, 21.5), "copper"),
          box("door_sill", (xw - 1.5, 5.5, 12.5), (xw, 6.5, 21.5), "copper"),
          box("door_jamb_n", (xw - 1.5, 6.5, 12.5), (xw, 13, 13.5), "copper"),
          box("door_jamb_s", (xw - 1.5, 6.5, 20.5), (xw, 13, 21.5), "copper"),
          box("door", (xw - 1, 6.5, 13.5), (xw - 0.5, 12, 20.5), "iron_bolted"),
          box("door_handle", (xw - 1.5, 9, 15.5), (xw - 1, 9.5, 18.5), "brass"),
          box("door_slit", (xw - 0.06, 12, 13.5), (xw - 0.02, 13, 20.5), "firebrick", only=("west",))]
    # operator's platform (checker plate on a steel frame) west of the furnace
    s += [box("platform", (-16, 0, 2), (xw - 2, 1.5, 32), "checker"),
          box("platform_step", (-16, 1.5, 12), (-12, 2, 22), "checker")]
    for k, z in enumerate((2.5, 31)):
        s.append(box(f"rail_post{k}", (-15.75, 1.5, z - 0.5), (-15.25, 9, z + 0.5), "iron"))
    s.append(box("handrail", (-15.75, 9, 2), (-15.25, 9.5, 31.5), "iron"))
    # cooling water: two risers from a manifold on the platform up into the roof ring
    s.append(box("manifold", (-12, 1.5, 6), (-10.5, 3, 28), "steel"))
    for k, z in enumerate((7.5, 26.5)):
        s += [box(f"riser{k}", (-10, 3, z - 0.5), (-9, 18, z + 0.5), "steel"),
              box(f"riser{k}_foot", (-10.5, 1.5, z - 0.5), (-9, 3, z + 0.5), "steel"),
              box(f"riser{k}_hose", (-10, 18, z - 0.5), (CX - 12, 19, z + 0.5), "rubber")]

    # east plinth: concrete, three mast columns with caps, terminal box with bushings
    s.append(box("plinth", (23, 0, 8.5), (32, 3.5, 25.5), "concrete"))
    for k, (_, ez) in zip(("m1", "m2", "m3"), sorted(ELECTRODES.values(), key=lambda v: v[1])):
        s += [box(f"mast_{k}", (MAST_X[0], 4.5, ez - 1), (MAST_X[1], 31, ez + 1), "green", only=SIDES + ("up",)),
              box(f"mast_{k}_cap", (MAST_X[0] - 0.25, 31, ez - 1.25), (MAST_X[1] + 0.25, 32, ez + 1.25), "steel"),
              box(f"mast_{k}_foot", (MAST_X[0] - 0.75, 3.5, ez - 1.5), (MAST_X[1] + 0.75, 4.5, ez + 1.5), "iron_bolted")]
    s += [box("mast_brace0", (MAST_X[0] + 0.5, 14, 14.5), (MAST_X[1] - 0.5, 15, 16), "iron"),
          box("mast_brace1", (MAST_X[0] + 0.5, 14, 18), (MAST_X[1] - 0.5, 15, 19.5), "iron")]
    s.append(box("term_box", (28, 3.5, 10.5), (32, 9, 23.5), "green_bolted"))
    for k, ez in enumerate(sorted(z for _, z in ELECTRODES.values())):
        cx_ = (CABLE_X[0] + CABLE_X[1]) / 2
        s += [box(f"bushing{k}", (cx_ - 1.25, 9, ez - 1.25), (cx_ + 1.25, 10.5, ez + 1.25), "porcelain"),
              box(f"bushing{k}_shed", (cx_ - 1.5, 9.5, ez - 1.5), (cx_ + 1.5, 10, ez + 1.5), "porcelain"),
              box(f"cable{k}_low", (CABLE_X[0] - 0.125, 10.5, ez - 1), (CABLE_X[1] + 0.125, 17, ez + 1), "rubber")]
    return s


def electrodes():
    r = []
    arm_end = CABLE_X[1]
    for k, (ex, ez) in ELECTRODES.items():
        h = CLAMP_HALF
        r += [box(f"{k}_electrode", (ex - EL_HALF, 19, ez - EL_HALF), (ex + EL_HALF, 32, ez + EL_HALF), "graphite"),
              box(f"{k}_clamp", (ex - h, CLAMP_Y[0], ez - h), (ex + h, CLAMP_Y[1], ez + h), "copper"),
              box(f"{k}_clamp_band", (ex - h - 0.25, CLAMP_Y[0] + 0.5, ez - h - 0.25),
                  (ex + h + 0.25, CLAMP_Y[0] + 1.5, ez + h + 0.25), "steel"),
              box(f"{k}_arm", (ex + h, ARM_Y[0], ez - 1.25), (arm_end, ARM_Y[1], ez + 1.25), "green"),
              box(f"{k}_bus", (ex + h, ARM_Y[1], ez - 0.75), (CABLE_X[0] - 0.25, ARM_Y[1] + 0.75, ez + 0.75), "copper"),
              box(f"{k}_sleeve", (MAST_X[0] - 0.5, SLEEVE_Y[0], ez - 1.5), (MAST_X[1] + 0.5, SLEEVE_Y[1], ez + 1.5),
                  "iron_bolted"),
              box(f"{k}_cable_lug", (CABLE_X[0] - 0.25, ARM_Y[1], ez - 1.25), (CABLE_X[1] + 0.25, ARM_Y[1] + 1, ez + 1.25),
                  "brass"),
              box(f"{k}_cable", (CABLE_X[0], 13, ez - 0.875), (CABLE_X[1], ARM_Y[0], ez + 0.875), "rubber",
                  only=SIDES)]
    return r


def glow():
    """Full-bright pieces, drawn only while working: the arc light leaking through the sand
    seal under the roof, round the electrodes in the roof collars, and through the slag-door
    slit. The tapping spout stays dark: metal only runs while code tips the furnace."""
    g = disc("glow_seal", 13, SEAL_Y[0] + 0.05, SEAL_Y[1] - 0.05, "glow", top=False, grow=0.05)
    for k, (ex, ez) in ELECTRODES.items():
        g.append(box(f"glow_port_{k}", (ex - COLLAR_IN, COLLAR_Y[1] - 0.3, ez - COLLAR_IN),
                     (ex + COLLAR_IN, COLLAR_Y[1] - 0.25, ez + COLLAR_IN), "glow", only=("up",)))
    xw = CX - SHELL_R
    g.append(box("glow_door_slit", (xw - 0.1, 12, 13.5), (xw - 0.08, 13, 20.5), "glow", only=("west",)))
    return g


# ---------------------------------------------------------------- build
ITEM_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
}
FULL_BRIGHT = {"shade": False, "neoforge_data": {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}}


def faces_of(el):
    return el.get("only", tuple(FACES))


def item_elements(groups):
    """The whole machine (electrodes raised, no glow) scaled by 1/3 about the footprint centre."""
    out = []
    sc = 1 / 3
    off = (16 / 3, 8 / 3, 8 / 3)  # x: -16..32 -> 0..16; y and z: 0..32 -> centred 2.67..13.33
    for g in ("static", "electrodes"):
        for idx, el in enumerate(groups[g]):
            e = dict(el)
            e["from"] = [el["from"][a] * sc + off[a] for a in range(3)]
            e["to"] = [el["to"][a] * sc + off[a] for a in range(3)]
            e["src"] = (g, idx)
            out.append(e)
    return out


def build():
    st, el_, gl = static(), electrodes(), glow()
    groups = {"static": st, "electrodes": el_, "glow": gl}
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

    def java(els, src=None, bright=False):
        out = []
        for idx, el in enumerate(els):
            g, i = el["src"] if "src" in el else (src, idx)
            fs = {}
            for face in faces_of(el):
                x0, y0, w, h = regions[(g, i, face)]
                k = 16 / size
                fs[face] = {"uv": gm.r4([x0 * k, y0 * k, (x0 + w) * k, (y0 + h) * k]), "texture": "#0"}
            e = {"name": el["name"], "from": gm.r4(el["from"]), "to": gm.r4(el["to"])}
            if bright:
                e.update(FULL_BRIGHT)
            e["faces"] = fs
            out.append(e)
        return out

    tex = {"0": f"voltaic:block/{NAME}", "particle": f"voltaic:block/{NAME}"}
    credit = "Create: Voltaic, generated by art/tools/gen_arc_furnace.py"
    block = {"credit": credit, "parent": "block/block", "ambientocclusion": False,
             "texture_size": [size, size], "textures": tex, "elements": java(st, "static")}
    p_el = {"credit": credit, "ambientocclusion": False,
            "texture_size": [size, size], "textures": tex, "elements": java(el_, "electrodes")}
    p_gl = {"credit": credit, "ambientocclusion": False,
            "texture_size": [size, size], "textures": tex, "elements": java(gl, "glow", bright=True)}
    item = {"credit": credit, "parent": "block/block",
            "texture_size": [size, size], "textures": tex, "elements": java(item_elements(groups)),
            "display": ITEM_DISPLAY}

    paths = {
        "block": os.path.join(ASSETS, "models/block", f"{NAME}.json"),
        "electrodes": os.path.join(ASSETS, "models/block", NAME, "electrodes.json"),
        "glow": os.path.join(ASSETS, "models/block", NAME, "glow.json"),
        "item": os.path.join(ASSETS, "models/item", f"{NAME}.json"),
    }
    os.makedirs(os.path.dirname(paths["electrodes"]), exist_ok=True)
    gm.write_json(paths["block"], block)
    gm.write_json(paths["electrodes"], p_el)
    gm.write_json(paths["glow"], p_gl)
    gm.write_json(paths["item"], item)

    gm.write_json(os.path.join(ART, f"{NAME}.bbmodel"), bbmodel(NAME, block, size, png_b64, group_static))
    gm.write_json(os.path.join(ART, f"{NAME}_electrodes.bbmodel"),
                  bbmodel(f"{NAME}_electrodes", p_el, size, png_b64, lambda n: n.split("_")[0]))
    gm.write_json(os.path.join(ART, f"{NAME}_glow.bbmodel"),
                  bbmodel(f"{NAME}_glow", p_gl, size, png_b64, lambda n: "glow"))
    return size, paths, groups


def group_static(n):
    for prefix, g in (("rail_post", "platform"), ("handrail", "platform"), ("rail", "cradle"),
                      ("rocker", "cradle"), ("hearth", "shell"), ("lower_shell", "shell"),
                      ("band", "shell"), ("upper_shell", "shell"), ("flange", "shell"), ("seal", "roof"),
                      ("roof", "roof"), ("delta", "roof"), ("collar", "roof"), ("rib", "roof"),
                      ("spout", "spout"), ("nameplate", "shell"), ("door", "slag_door"),
                      ("platform", "platform"), ("manifold", "cooling_water"), ("riser", "cooling_water"),
                      ("plinth", "mast"), ("mast", "mast"), ("term", "cable_terminal"),
                      ("bushing", "cable_terminal"), ("cable", "cable_terminal")):
        if n.startswith(prefix):
            return g
    return "fittings"


def bbmodel(title, model, size, png_b64, grouping):
    """gm.bbmodel plus outliner groups; neoforge_data kept per element is not a Blockbench
    feature, so the glow model's full-bright flag is noted in the NOTES and re-added on export."""
    bb = gm.bbmodel(title, model, NAME, size, png_b64)
    bb["ambientocclusion"] = model.get("ambientocclusion", True)
    for e, src in zip(bb["elements"], model["elements"]):
        if src.get("shade") is False:
            e["shade"] = False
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
ALLOWED_OVERLAP_PREFIXES = ("band_",)  # the stiffener band clamps round both shell courses


def check(groups):
    st, el_, gl = groups["static"], groups["electrodes"], groups["glow"]
    problems = []
    for e in st + el_ + gl:
        for a in range(3):
            if e["from"][a] < -16 or e["to"][a] > 32 or e["from"][a] > e["to"][a]:
                problems.append(f"{e['name']} out of range or inverted on axis {a}")
        if e["from"][2] < 0 or e["from"][1] < 0:
            problems.append(f"{e['name']} leaves the 3x2x2 footprint")

    def overlap(a, b, eps=1e-6):
        return all(min(a["to"][k], b["to"][k]) - max(a["from"][k], b["from"][k]) > eps for k in range(3))

    for a, b in itertools.combinations(st, 2):
        if a["name"].startswith(ALLOWED_OVERLAP_PREFIXES) or b["name"].startswith(ALLOWED_OVERLAP_PREFIXES):
            continue
        if "_shed" in a["name"] + b["name"]:
            continue
        if overlap(a, b):
            problems.append(f"overlap: {a['name']} / {b['name']}")

    dirs = {"north": (2, -1), "south": (2, 1), "west": (0, -1), "east": (0, 1), "down": (1, -1), "up": (1, 1)}

    def zfight(els, label):
        fl_ = []
        for e in els:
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
                problems.append(f"z-fight ({label}): {a[0]}.{a[1]} / {b[0]}.{b[1]}")

    def shifted(els, dy):
        return [dict(e, **{"from": [e["from"][0], e["from"][1] + dy, e["from"][2]],
                           "to": [e["to"][0], e["to"][1] + dy, e["to"][2]]}) for e in els]

    for dy in (0, -ELECTRODE_TRAVEL / 2, -ELECTRODE_TRAVEL):
        zfight(st + shifted(el_, dy) + gl, f"electrodes {dy:+g}")
    # the moving parts must never hit the roof, the collars or the masts' caps/feet
    solid = [s for s in st if s["name"].startswith(("roof", "delta", "collar", "rib", "mast_m1_cap", "mast_m2_cap",
                                                     "mast_m3_cap", "mast_brace", "term_box", "bushing"))]
    for dy in [-x * 0.25 for x in range(int(ELECTRODE_TRAVEL * 4) + 1)]:
        for c in shifted(el_, dy):
            if c["name"].endswith(("_electrode", "_cable")):
                continue  # electrodes pass through the collar holes; cables slide into the lower run
            for s in solid:
                if overlap(c, s):
                    problems.append(f"travel {dy}: {c['name']} hits {s['name']}")
    # electrodes must clear their collar holes
    for c in el_:
        if c["name"].endswith("_electrode"):
            for s in st:
                if s["name"].startswith("collar") and overlap(c, s):
                    problems.append(f"{c['name']} rubs {s['name']}")
    return sorted(set(problems))


if __name__ == "__main__":
    size, paths, groups = build()
    probs = check(groups)
    for p in probs:
        print("PROBLEM", p)
    print(f"{NAME}: {len(groups['static'])} static + {len(groups['electrodes'])} electrode + "
          f"{len(groups['glow'])} glow elements, atlas {size}x{size}, {len(probs)} problems")
