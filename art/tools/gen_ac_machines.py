#!/usr/bin/env python3
"""Generates the Phase 2 AC machine models (art/ac-machines group).

  - induction_motor: squirrel-cage motor, full block, shaft along z through a 4x4 hole.
    Partial induction_motor/rotor = cooling fan + rotor end ring + core, pivot (8, 8, 8) about z.
  - rectifier / rectifier_on: mercury-arc rectifier, full block, glass bulb with four anode
    arms on a steel frame. Same element layout in both; only the texture and light data differ.

For each model this writes the Blockbench source(s) in art/, the exported Java block model(s)
in models/block/, the texture atlas(es) in textures/block/ and a simple item model.

Reuses the palette, painters, packer and bbmodel writer from gen_machines.py.
Run from the repo root:  python3 art/tools/gen_ac_machines.py
"""
import base64
import json
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_machines as gm  # noqa: E402
from gen_machines import (FACES, CULL, BRASS, COPPER, STEEL, PORCELAIN, IRON,  # noqa: E402
                          add, mix, noise, bevel, box, ring, round_ring, mirror_x, chamfers)

ASSETS, ART = gm.ASSETS, gm.ART

# AC machines wear grey-blue enamel (the DC machines are green), see BRIEFS.md Phase 2.
GREYBLUE = (70, 84, 98)
MERCURY = (178, 184, 190)
GRAPHITE = (52, 52, 56)


# ---------------------------------------------------------------- extra painters
def rgb_painter(fn):
    """Adapt a gen_machines painter (no variant argument) to f(el, face, i, j, w, h, p, variant)."""
    return lambda el, face, i, j, w, h, p, v: fn(el, face, i, j, w, h, p)


def paint_ribbed(base):
    """Cast-iron rib: enamel with a bright crest along its length."""
    enamel = gm.paint_enamel(base, grain=3)

    def f(el, face, i, j, w, h, p, v):
        c = enamel(el, face, i, j, w, h, p)
        # the face pointing away from the frame catches light
        if face in ("up", el.get("crest")):
            c = add(c, 14)
        return c
    return f


def paint_bolted_side(base, bolt_face):
    enamel = gm.paint_enamel(base)

    def f(el, face, i, j, w, h, p, v):
        if face == bolt_face and w >= 4 and h >= 4:
            for bi, bj in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
                if (i, j) == (bi, bj):
                    return add(STEEL, 20)
        return enamel(el, face, i, j, w, h, p)
    return f


def paint_grille():
    """Sheet-steel cowl back plate with horizontal slots punched through (alpha 0)."""
    steel = add(GREYBLUE, -6)

    def f(el, face, i, j, w, h, p, v):
        c = add(steel, noise(el["name"], face, i, j) * 3)
        if FACES[face]["n"][0] == 2:  # the plate faces (north/south)
            x, y = p[0], p[1]
            edge = min(x - 1.5, 14.5 - x, y - 1.5, 14.5 - y)
            hole = max(abs(x - 8), abs(y - 8)) - 2
            if edge > 1 and hole > 1 and int(math.floor(y)) % 2 == 0:
                return (0, 0, 0, 0)
            if edge > 1 and hole > 1:
                return add(c, 10)
            return add(c, -8)
        return bevel(c, i, j, w, h, 0.6)
    return f


def paint_fan():
    """Cast aluminium fan blades / hub."""
    alu = (170, 172, 168)

    def f(el, face, i, j, w, h, p, v):
        c = add(alu, noise(el["name"], face, i, j) * 6)
        if FACES[face]["n"][0] == 2:
            c = add(c, 8 if face == "south" else -6)
        return bevel(c, i, j, w, h, 0.7)
    return f


def paint_cage_ring():
    """Squirrel-cage end ring: cast aluminium with bar ends showing as dots."""
    alu = (160, 162, 158)

    def f(el, face, i, j, w, h, p, v):
        c = add(alu, noise(el["name"], face, i, j) * 5)
        if FACES[face]["n"][0] == 2 and (i + j) % 3 == 0:
            c = add(COPPER, -10)
        return bevel(c, i, j, w, h, 0.6)
    return f


def paint_laminations():
    """Rotor core: stacked silicon-steel laminations, fine lines across z."""
    lam = (92, 96, 104)

    def f(el, face, i, j, w, h, p, v):
        if FACES[face]["n"][0] == 2:
            c = add(lam, -10 if (i + j) % 2 else 0)
        else:
            c = add(lam, 8 if int(math.floor(p[2] * 2)) % 2 else -8)
        return add(c, noise(el["name"], face, i, j) * 3)
    return f


def paint_glass(on_tint=(160, 140, 255)):
    """Bulb glass. Off: pale green, mostly clear. On: violet-blue glow.
    Highlights follow world position, so neighbouring bulb cells join without seams; elements
    without "seamless" (the arms) get a denser rim so their outline reads."""
    def f(el, face, i, j, w, h, p, v):
        n = noise(el["name"], face, i, j)
        edge = i == 0 or j == 0 or i == w - 1 or j == h - 1
        band = (p[0] * 0.7 + p[1] + p[2] * 0.7) % 7.0
        streak = face in ("up", "north", "west") and band < 1.0
        if v == "on":
            c, a = add(on_tint, n * 5), 120
            if streak:
                c, a = add(c, 45), 170
        else:
            c, a = add((196, 222, 216), n * 3), 115
            if streak:
                c, a = (240, 250, 248), 175
        if edge and not el.get("seamless"):
            c, a = add(c, 25), min(255, a + 70)
        return c + (a,)
    return f


def paint_glow(core=False):
    """Arc inside the bulb: invisible when off, violet-blue plasma when on."""
    def f(el, face, i, j, w, h, p, v):
        if v != "on":
            return (0, 0, 0, 0)
        n = noise(el["name"], face, i, j)
        if core:
            return add((215, 205, 255), n * 10) + (235,)
        # brighter towards the arc axis and the mercury pool
        d = math.hypot(p[0] - 8, p[2] - 8)
        t = max(0.0, 1 - d / 4)
        c = mix((90, 70, 220), (190, 170, 255), t)
        return add(c, n * 8) + (int(90 + 70 * t),)
    return f


def paint_mercury():
    def f(el, face, i, j, w, h, p, v):
        n = noise(el["name"], face, i, j)
        c = add(MERCURY, n * 10)
        if face == "up" and (i * 3 + j) % 5 == 0:
            c = add(c, 40)
        if v == "on" and face == "up":
            # the cathode spot dances on the pool
            c = mix(c, (225, 215, 255), 0.55)
        return c
    return f


def paint_anode():
    graphite = gm.paint_enamel(GRAPHITE, grain=5)

    def f(el, face, i, j, w, h, p, v):
        return graphite(el, face, i, j, w, h, p)
    return f


MATERIALS = {k: rgb_painter(fn) for k, fn in gm.MATERIALS.items()}
MATERIALS.update({
    "gb": rgb_painter(gm.paint_enamel(GREYBLUE)),
    "gb_frame": rgb_painter(gm.paint_frame(GREYBLUE, (3.25, 11.5))),
    "gb_rib": paint_ribbed(GREYBLUE),
    "gb_bolted_east": paint_bolted_side(GREYBLUE, "east"),
    "gb_bolted_up": rgb_painter(gm.paint_bolted(GREYBLUE)),
    "grille": paint_grille(),
    "fan": paint_fan(),
    "cage_ring": paint_cage_ring(),
    "laminations": paint_laminations(),
    "winding": rgb_painter(gm.paint_coil(2)),
    "glass": paint_glass(),
    "glow": paint_glow(),
    "arc": paint_glow(core=True),
    "mercury": paint_mercury(),
    "anode": paint_anode(),
    "iron_riveted": rgb_painter(gm.paint_enamel(IRON, rivets=True)),
    "black": rgb_painter(gm.paint_enamel((30, 30, 33))),
})

# materials whose faces glow (full-bright) in the "on" variant
GLOWING = {"glass", "glow", "arc", "mercury"}


# ---------------------------------------------------------------- induction motor
def end_shield(name, z0, z1, mat="gb"):
    """Octagonal plate filling the frame, 1 px cells merged into rows. Leaves the 4x4 shaft hole
    (the hub ring fills +-2..2.5) and a 2x2 vent window on each diagonal."""
    els = []
    for row in range(9):
        cy = row - 4  # cell centre offset; the cell spans 7.5+cy .. 8.5+cy
        run = None
        cells = []
        for col in range(9):
            cx = col - 4
            inside = abs(cx) + abs(cy) <= 5.5 and max(abs(cx), abs(cy)) <= 4
            shaft = abs(cx) <= 2 and abs(cy) <= 2
            vent = 2 <= abs(cx) <= 3 and 2 <= abs(cy) <= 3 and abs(cx) + abs(cy) <= 5
            cells.append(inside and not shaft and not vent)
        for col, on in enumerate(cells + [False]):
            if on and run is None:
                run = col
            elif not on and run is not None:
                els.append(box(f"{name}_{row}_{run}", (3.5 + run, 3.5 + row, z0), (3.5 + col, 4.5 + row, z1), mat))
                run = None
    return els


def induction_motor():
    s = []
    # feet and saddles (as dc_motor)
    s += [box("foot_n", (1.5, 0, 3), (14.5, 1, 6), "iron_bolted"),
          box("foot_s", (1.5, 0, 10), (14.5, 1, 13), "iron_bolted"),
          box("saddle_n", (4, 1, 3.5), (12, 2, 5.5), "iron"),
          box("saddle_s", (4, 1, 10.5), (12, 2, 12.5), "iron")]
    z0, z1 = 1.5, 12.75
    s += [box("frame_top", (4, 12.5, z0), (12, 14, z1), "gb_frame"),
          box("frame_bottom", (4, 2, z0), (12, 3.5, z1), "gb_frame"),
          box("frame_w", (2, 4, z0), (3.5, 12, z1), "gb_frame"),
          box("frame_e", (12.5, 4, z0), (14, 12, z1), "gb_frame")]
    s += chamfers(z0, z1, "gb_frame", "frame_chamfer")
    # cooling ribs along the length
    fz0, fz1 = 2, 12.5
    s += [box(f"rib_top_{k}", (x, 14, fz0), (x + 0.75, 15, fz1), "gb_rib")
          for k, x in enumerate((4.25, 5.5, 9.75, 11))]
    west = [box(f"rib_w_{k}", (1, y, fz0), (2, y + 0.75, fz1), "gb_rib", crest="west")
            for k, y in enumerate((4.5, 6.5, 8.75, 10.75))]
    s += west
    # east side: ribs clear of the terminal box (y 6.25..10.25, z 4.5..9.5)
    for k, y in enumerate((4.5, 10.75)):
        s.append(box(f"rib_e_{k}", (14, y, fz0), (15, y + 0.75, fz1), "gb_rib", crest="east"))
    for k, y in enumerate((6.5, 8.75)):
        s.append(box(f"rib_e_front_{k}", (14, y, fz0), (15, y + 0.75, 4.5), "gb_rib", crest="east"))
        s.append(box(f"rib_e_back_{k}", (14, y, 9.5), (15, y + 0.75, fz1), "gb_rib", crest="east"))
    # end shields: a cast plate with four vent windows on the diagonals (the rotor end ring and
    # the copper end windings show through them), raised ribs and a bearing hub
    for tag, a, b in (("n", 1.5, 3), ("s", 11.25, 12.75)):
        s += end_shield(f"shield_{tag}", a + 0.5, b - 0.5 if tag == "n" else b)
        s += ring(f"hub_{tag}", 2.5, 2, a, b, "iron")
        if tag == "n":
            s += [box(f"rib_{tag}_up", (7.25, 10.5, a), (8.75, 12.5, a + 0.5), "gb"),
                  box(f"rib_{tag}_down", (7.25, 3.5, a), (8.75, 5.5, a + 0.5), "gb"),
                  box(f"rib_{tag}_w", (3.5, 7.25, a), (5.5, 8.75, a + 0.5), "gb"),
                  box(f"rib_{tag}_e", (10.5, 7.25, a), (12.5, 8.75, a + 0.5), "gb")]
    # stator: laminated core with copper end windings, just clear of the rotor
    s += ring("stator_core", 4.5, 3.75, 4.75, 9.75, "laminations")
    s += ring("end_winding_n", 4.5, 3.75, 2.5, 4.75, "winding")
    s += ring("end_winding_s", 4.5, 3.75, 9.75, 11.25, "winding")
    s += ring("bearing_cap_n", 2.5, 2, 0.5, 1.5, "brass")
    s += [box("grease_cup", (7.5, 10.5, 0.75), (8.5, 11.5, 1.5), "brass")]
    # fan cowl at the back: sheet-steel walls and a slotted back plate
    c0, c1 = 12.75, 15.25
    s += [box("cowl_top", (1.5, 14, c0), (14.5, 14.5, c1), "gb"),
          box("cowl_bottom", (1.5, 1.5, c0), (14.5, 2, c1), "gb"),
          box("cowl_w", (1.5, 2, c0), (2, 14, c1), "gb"),
          box("cowl_e", (14, 2, c0), (14.5, 14, c1), "gb")]
    s += [box("grille_top", (1.5, 10, c1), (14.5, 14.5, 15.75), "grille"),
          box("grille_bottom", (1.5, 1.5, c1), (14.5, 6, 15.75), "grille"),
          box("grille_w", (1.5, 6, c1), (6, 10, 15.75), "grille"),
          box("grille_e", (10, 6, c1), (14.5, 10, 15.75), "grille")]
    # terminal box on the east side, with a brass conduit gland underneath
    s += [box("terminal_box", (14, 6.25, 4.5), (15.5, 10.25, 9.5), "gb"),
          box("terminal_lid", (15.5, 6, 4.25), (16, 10.5, 9.75), "gb_bolted_east"),
          box("conduit_gland", (14.25, 5.25, 6.25), (15.25, 6.25, 7.75), "brass")]
    # nameplate and lifting eye on top, between the ribs
    s += [box("nameplate", (6.5, 14, 4), (9.5, 14.25, 8.5), "nameplate"),
          box("lifting_eye_post", (7.5, 14, 9.5), (8.5, 14.75, 10.5), "iron"),
          box("lifting_eye", (7, 14.75, 9.75), (9, 15.75, 10.25), "iron")]

    r = []
    # squirrel-cage rotor: end ring at the front (visible between the spokes), core, back ring
    r += round_ring("end_ring_n", 2.5, 3.25, 1.25, 3.25, 4.25, "cage_ring")
    r += round_ring("core", 2.4, 3.0, 1.25, 4.25, 10.25, "laminations")
    r += round_ring("end_ring_s", 2.5, 3.25, 1.25, 10.25, 11.0, "cage_ring")
    # cooling fan inside the cowl: hub and eight radial paddles
    r += ring("fan_hub", 2.75, 2, 13, 14.25, "fan")
    hw, rin, rout, fa, fb = 0.6, 2.75, 5.5, 13.1, 14.1
    r += [box("blade_up", (8 - hw, 8 + rin, fa), (8 + hw, 8 + rout, fb), "fan"),
          box("blade_down", (8 - hw, 8 - rout, fa), (8 + hw, 8 - rin, fb), "fan"),
          box("blade_w", (8 - rout, 8 - hw, fa), (8 - rin, 8 + hw, fb), "fan"),
          box("blade_e", (8 + rin, 8 - hw, fa), (8 + rout, 8 + hw, fb), "fan")]
    # diagonal blades: the vertical blades rotated 45 degrees about the shaft
    for tag, ang in (("ne", -45), ("nw", 45)):
        r += [box(f"blade_{tag}_a", (8 - hw, 8 + rin + 0.25, fa), (8 + hw, 8 + rout, fb), "fan",
                  rot=("z", ang, [8, 8, 8])),
              box(f"blade_{tag}_b", (8 - hw, 8 - rout, fa), (8 + hw, 8 - rin - 0.25, fb), "fan",
                  rot=("z", ang, [8, 8, 8]))]
    return s, r


# ---------------------------------------------------------------- rectifier
# The bulb is built on a cell grid so that glass cells share faces exactly and the faces
# between two glass cells are dropped (no inner walls seen through the glass).
GX = [3.5, 4.5, 5.5, 7, 9, 10.5, 11.5, 12.5]  # x and z cell boundaries (centred on 8)
BULB = [  # (y0, y1, radius): a cell is glass if its centre lies within the radius
    (2.5, 3.5, 2.5),
    (3.5, 5, 4.0),
    (5, 9.5, 4.9),
    (9.5, 11, 4.0),
    (11, 12.5, 2.5),
    (12.5, 13.5, 3.0),
    (13.5, 14, 1.5),
]


def bulb_cells():
    filled = {}
    for k, (y0, y1, rad) in enumerate(BULB):
        for i in range(len(GX) - 1):
            for j in range(len(GX) - 1):
                cx, cz = (GX[i] + GX[i + 1]) / 2 - 8, (GX[j] + GX[j + 1]) / 2 - 8
                if math.hypot(cx, cz) <= rad + 1e-6:
                    filled[(i, k, j)] = (GX[i], y0, GX[j], GX[i + 1], y1, GX[j + 1])
    els = []
    nb = {"west": (-1, 0, 0), "east": (1, 0, 0), "down": (0, -1, 0), "up": (0, 1, 0),
          "north": (0, 0, -1), "south": (0, 0, 1)}
    for (i, k, j), (x0, y0, z0, x1, y1, z1) in sorted(filled.items()):
        faces = [f for f, (di, dk, dj) in nb.items() if (i + di, k + dk, j + dj) not in filled]
        if faces:
            els.append(box(f"bulb_{k}_{i}_{j}", (x0, y0, z0), (x1, y1, z1), "glass", faces=faces,
                           seamless=True))
    return els


def rectifier():
    s = []
    # steel plinth with a nameplate, four corner posts, a band clamping the bulb
    s += [box("plinth", (1, 0, 1), (15, 1.5, 15), "iron_riveted"),
          box("nameplate", (4.5, 1.5, 1.25), (11.5, 1.75, 4.25), "nameplate"),
          box("cathode_seat", (6, 1.5, 6), (10, 2, 10), "iron"),
          box("cathode_cap", (6.75, 2, 6.75), (9.25, 2.5, 9.25), "iron"),
          box("cathode_bus", (7.5, 1.5, 10), (8.5, 1.75, 15), "copper")]
    for tag, x, z in (("nw", 1, 1), ("ne", 13.5, 1), ("sw", 1, 13.5), ("se", 13.5, 13.5)):
        s.append(box(f"post_{tag}", (x, 1.5, z), (x + 1.5, 12, z + 1.5), "black"))
        s.append(box(f"insulator_{tag}", (x + 0.25, 12, z + 0.25), (x + 1.25, 13.5, z + 1.25), "porcelain"))
        s.append(box(f"terminal_{tag}", (x + 0.5, 13.5, z + 0.5), (x + 1, 14, z + 1), "brass"))
    # band at the bulb's widest point (glass reaches +-4.5 on the flats)
    by0, by1 = 6.5, 7.5
    s += [box("band_n", (3, by0, 3), (13, by1, 3.5), "steel"),
          box("band_s", (3, by0, 12.5), (13, by1, 13), "steel"),
          box("band_w", (3, by0, 3.5), (3.5, by1, 12.5), "steel"),
          box("band_e", (12.5, by0, 3.5), (13, by1, 12.5), "steel")]
    # straps from the band corners to the posts
    s += [box("strap_nw", (2.5, by0 + 0.25, 2.5), (3, by1 - 0.25, 3), "steel"),
          box("strap_ne", (13, by0 + 0.25, 2.5), (13.5, by1 - 0.25, 3), "steel"),
          box("strap_sw", (2.5, by0 + 0.25, 13), (3, by1 - 0.25, 13.5), "steel"),
          box("strap_se", (13, by0 + 0.25, 13), (13.5, by1 - 0.25, 13.5), "steel")]
    # inside the bulb: the mercury pool, the arc column and the plasma glow (invisible when off)
    s += [box("mercury_pool", (5.75, 2.75, 5.75), (10.25, 3.75, 10.25), "mercury"),
          box("arc_column", (7.5, 3.75, 7.5), (8.5, 10.5, 8.5), "arc"),
          box("plasma", (5, 4, 5), (11, 10.75, 11), "glow")]
    s += bulb_cells()
    # four anode arms tilted 45 degrees out of the bulb's shoulder, graphite anodes at the ends
    arms = (("e", "z", -45, (10.5, 10, 8)), ("w", "z", 45, (5.5, 10, 8)),
            ("s", "x", 45, (8, 10, 10.5)), ("n", "x", -45, (8, 10, 5.5)))
    for tag, ax, ang, (px, py, pz) in arms:
        rot = (ax, ang, [px, py, pz])
        s += [box(f"arm_{tag}", (px - 1, py, pz - 1), (px + 1, py + 4.5, pz + 1), "glass",
                  rot=rot, faces=["north", "south", "east", "west"]),
              box(f"anode_glow_{tag}", (px - 0.5, py + 1, pz - 0.5), (px + 0.5, py + 4.5, pz + 0.5), "arc",
                  rot=rot),
              box(f"anode_{tag}", (px - 1.25, py + 4.5, pz - 1.25), (px + 1.25, py + 5.75, pz + 1.25), "anode",
                  rot=rot),
              box(f"anode_lead_{tag}", (px - 0.375, py + 5.75, pz - 0.375), (px + 0.375, py + 6.25, pz + 0.375),
                  "copper", rot=rot)]
    return s


# ---------------------------------------------------------------- build
def build(name, groups, variants=(("", None),), render_type=None):
    """groups: {"static": [...], "<partial>": [...]}. variants: (suffix, variant-id) pairs; each
    variant gets its own atlas with the same layout and its own copy of the static model."""
    faces = []
    for g, els in groups.items():
        for idx, el in enumerate(els):
            for face in el.get("faces") or FACES:
                du, dv = gm.face_dims(el, face)
                faces.append(((g, idx, face), (max(1, round(du)), max(1, round(dv)))))
    size, regions = gm.pack(faces)
    tex_dir = os.path.join(ASSETS, "textures/block")
    os.makedirs(tex_dir, exist_ok=True)
    pngs = {}
    for suffix, var in variants:
        img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        px = img.load()
        for (g, idx, face), (x0, y0, w, h) in regions.items():
            el = groups[g][idx]
            fn = MATERIALS[el["mat"]]
            for j in range(h):
                for i in range(w):
                    p = gm.texel_world(el, face, i, j, w, h)
                    c = fn(el, face, i, j, w, h, p, var)
                    px[x0 + i, y0 + j] = c if len(c) == 4 else c + (255,)
        path = os.path.join(tex_dir, f"{name}{suffix}.png")
        img.save(path)
        pngs[suffix] = base64.b64encode(open(path, "rb").read()).decode()

    def java(g, var):
        els = []
        for idx, el in enumerate(groups[g]):
            e = {"name": el["name"], "from": gm.r4(el["from"]), "to": gm.r4(el["to"])}
            if "rot" in el:
                ax, ang, org = el["rot"]
                e["rotation"] = {"angle": ang, "axis": ax, "origin": gm.r4(org)}
            if var == "on" and el["mat"] in GLOWING:
                e["shade"] = False
                e["neoforge_data"] = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}
            fs = {}
            for face in el.get("faces") or FACES:
                x0, y0, w, h = regions[(g, idx, face)]
                sc = 16 / size
                fd = {"uv": gm.r4([x0 * sc, y0 * sc, (x0 + w) * sc, (y0 + h) * sc]), "texture": "#0"}
                ax, val = CULL[face]
                coord = el["to"][ax] if FACES[face]["n"][1] > 0 else el["from"][ax]
                if "rot" not in el and abs(coord - val) < 1e-6:
                    fd["cullface"] = face
                fs[face] = fd
            e["faces"] = fs
            els.append(e)
        return els

    for suffix, var in variants:
        tex = f"{name}{suffix}"
        for g in groups:
            m = {"credit": "Create: Voltaic, generated by art/tools/gen_ac_machines.py"}
            if g == "static":
                m["parent"] = "block/block"
            if render_type:
                m["render_type"] = render_type
            m["texture_size"] = [size, size]
            m["textures"] = {"0": f"voltaic:block/{tex}", "particle": f"voltaic:block/{tex}"}
            m["elements"] = java(g, var)
            if g == "static":
                out = os.path.join(ASSETS, "models/block", f"{tex}.json")
                title = tex
            else:
                if suffix:
                    continue  # partials are shared between variants
                out = os.path.join(ASSETS, "models/block", name, f"{g}.json")
                title = f"{name}_{g}"
            os.makedirs(os.path.dirname(out), exist_ok=True)
            gm.write_json(out, m)
            bb = gm.bbmodel(title, m, tex, size, pngs[suffix])
            # carry over what Blockbench's Java format understands beyond plain cubes
            for be, je in zip(bb["elements"], m["elements"]):
                if je.get("shade") is False:
                    be["shade"] = False
                for face in FACES:  # dropped faces: no texture, so Blockbench neither shows nor exports them
                    be["faces"].setdefault(face, {"uv": [0, 0, 0, 0], "texture": None})
            gm.write_json(os.path.join(ART, f"{title}.bbmodel"), bb)
    gm.write_json(os.path.join(ASSETS, "models/item", f"{name}.json"), {"parent": f"voltaic:block/{name}"})
    return size


if __name__ == "__main__":
    s, r = induction_motor()
    size = build("induction_motor", {"static": s, "rotor": r}, render_type="minecraft:cutout")
    print(f"induction_motor: {len(s)} static + {len(r)} rotor elements, atlas {size}x{size}")
    s = rectifier()
    size = build("rectifier", {"static": s}, variants=(("", "off"), ("_on", "on")),
                 render_type="minecraft:translucent")
    print(f"rectifier: {len(s)} elements, atlas {size}x{size} (rectifier, rectifier_on)")
