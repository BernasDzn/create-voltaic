#!/usr/bin/env python3
"""Generates the dynamo and DC motor models (art/machines group).

For each model this writes:
  - a Blockbench project  art/<name>.bbmodel  and  art/<name>_rotor.bbmodel
  - the exported Java block models  models/block/<name>.json  and  models/block/<name>/rotor.json
  - one texture atlas  textures/block/<name>.png  shared by the block and its rotor partial

Every face gets its own region of the atlas at 16 texels per block, painted for its
material, so UVs can never be stretched or point at the wrong material.

Run from the repo root:  python3 art/tools/gen_machines.py
"""
import base64
import hashlib
import io
import json
import math
import os
import random
import uuid

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "mod/src/main/resources/assets/voltaic")
ART = os.path.join(ROOT, "art")

# ---------------------------------------------------------------- palette
GREEN = (50, 77, 60)         # dark green enamel on cast iron
IRON = (46, 46, 50)          # black-enamelled cast iron
BRASS = (196, 156, 74)
COPPER = (190, 106, 60)
STEEL = (128, 132, 138)
PORCELAIN = (228, 223, 208)
CARBON = (44, 42, 42)
MICA = (78, 50, 32)
CREAM = (226, 214, 176)
ENAMEL_BLACK = (24, 24, 26)


def clamp(c):
    return tuple(max(0, min(255, int(round(v)))) for v in c)


def add(c, d):
    return clamp((c[0] + d, c[1] + d, c[2] + d))


def mix(a, b, t):
    return clamp(tuple(a[i] * (1 - t) + b[i] * t for i in range(3)))


def noise(*key):
    h = hashlib.md5(repr(key).encode()).digest()
    return (h[0] / 255.0) * 2 - 1


# ---------------------------------------------------------------- faces
# For each face: normal axis, the world axis and sign that u and v follow (same as
# Minecraft's automatic UVs, so a texture painted here appears upright in game).
FACES = {
    "north": dict(n=(2, -1), u=(0, -1), v=(1, -1)),
    "south": dict(n=(2, 1), u=(0, 1), v=(1, -1)),
    "west": dict(n=(0, -1), u=(2, 1), v=(1, -1)),
    "east": dict(n=(0, 1), u=(2, -1), v=(1, -1)),
    "up": dict(n=(1, 1), u=(0, 1), v=(2, 1)),
    "down": dict(n=(1, -1), u=(0, 1), v=(2, -1)),
}
CULL = {"north": (2, 0), "south": (2, 16), "west": (0, 0), "east": (0, 16), "down": (1, 0), "up": (1, 16)}


def face_dims(el, face):
    f = FACES[face]
    a = el["from"]
    b = el["to"]
    du = b[f["u"][0]] - a[f["u"][0]]
    dv = b[f["v"][0]] - a[f["v"][0]]
    return du, dv


def texel_world(el, face, i, j, w, h):
    """World position of the centre of texel (i, j) on a face region of w x h texels."""
    f = FACES[face]
    a, b = el["from"], el["to"]
    p = [0.0, 0.0, 0.0]
    nax, ns = f["n"]
    p[nax] = b[nax] if ns > 0 else a[nax]
    for (ax, s), t in ((f["u"], (i + 0.5) / w), (f["v"], (j + 0.5) / h)):
        lo, hi = a[ax], b[ax]
        p[ax] = lo + (hi - lo) * t if s > 0 else hi - (hi - lo) * t
    return p


# ---------------------------------------------------------------- materials
def bevel(c, i, j, w, h, strength=1.0):
    d = 0
    if w >= 3 and h >= 3:
        if j == 0:
            d += 14
        elif j == h - 1:
            d -= 16
        if i == 0:
            d += 7
        elif i == w - 1:
            d -= 9
    elif h >= 2:
        if j == 0:
            d += 8
        elif j == h - 1:
            d -= 8
    return add(c, d * strength)


def paint_enamel(base, rivets=False, grain=4):
    def f(el, face, i, j, w, h, p):
        c = add(base, noise(el["name"], face, i, j) * grain)
        c = bevel(c, i, j, w, h)
        if rivets and w >= 6 and h >= 6:
            for ri, rj in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
                if (i, j) == (ri, rj):
                    return add(base, 34)
                if (i, j) == (ri + 1, rj + 1) or (i, j) == (ri, rj + 1):
                    return add(base, -14)
        return c
    return f


def paint_metal(base, grain=6):
    def f(el, face, i, j, w, h, p):
        c = add(base, noise(el["name"], face, i, j) * grain)
        # soft vertical sheen like polished brass
        if w >= 3:
            t = i / max(1, w - 1)
            c = add(c, 14 * math.exp(-((t - 0.3) ** 2) / 0.02) - 6)
        return bevel(c, i, j, w, h, 0.8)
    return f


def paint_coil(axis):
    """Copper winding. Turns go around `axis`, so stripes vary along it."""
    light, dark = COPPER, add(COPPER, -38)

    def f(el, face, i, j, w, h, p):
        if FACES[face]["n"][0] == axis:
            ring = min(i, j, w - 1 - i, h - 1 - j)
            c = light if ring % 2 == 0 else dark
            if ring == 0:
                c = add(c, -10)
        else:
            k = int(math.floor(p[axis] * 1.0 + 1e-6))
            c = light if k % 2 == 0 else add(light, -22)
            if (p[axis] % 4) < 1:
                c = dark
        c = add(c, noise(el["name"], face, i, j) * 5)
        return bevel(c, i, j, w, h, 0.6)
    return f


def paint_commutator():
    """Brass bars running along the shaft (z), separated by dark mica."""
    def f(el, face, i, j, w, h, p):
        nax = FACES[face]["n"][0]
        if nax == 2:
            ring = min(i, j, w - 1 - i, h - 1 - j)
            c = add(BRASS, -20) if ring == 0 else BRASS
        else:
            across = FACES[face]["u"][0] if FACES[face]["u"][0] != 2 else FACES[face]["v"][0]
            k = int(math.floor(p[across] * 1.0 + 1e-6))
            c = MICA if k % 3 == 2 else add(BRASS, 8 if k % 3 == 0 else -6)
        c = add(c, noise(el["name"], face, i, j) * 5)
        return bevel(c, i, j, w, h, 0.6)
    return f


def paint_armature():
    """Laminated iron teeth with copper conductors in axial slots; copper end turns."""
    tooth = (92, 96, 104)

    def f(el, face, i, j, w, h, p):
        nax = FACES[face]["n"][0]
        if nax == 2:
            ring = min(i, j, w - 1 - i, h - 1 - j)
            c = COPPER if (i + j) % 2 == 0 else add(COPPER, -30)
            if ring == 0:
                c = add(COPPER, -50)
        else:
            across = FACES[face]["u"][0] if FACES[face]["u"][0] != 2 else FACES[face]["v"][0]
            k = int(math.floor(p[across] + 1e-6))
            if k % 3 == 1:
                c = add(COPPER, -8)
            else:
                c = add(tooth, 6 if int(math.floor(p[2] * 2)) % 2 else -6)
        c = add(c, noise(el["name"], face, i, j) * 4)
        return bevel(c, i, j, w, h, 0.5)
    return f


def paint_nameplate():
    rng = random.Random(7)
    dots = {(x, y) for x in range(32) for y in range(32) if rng.random() < 0.55}

    def f(el, face, i, j, w, h, p):
        if i == 0 or j == 0 or i == w - 1 or j == h - 1:
            return bevel(BRASS, i, j, w, h)
        if w >= 5 and h >= 3 and FACES[face]["n"][0] in (0, 2, 1):
            # two lines of "lettering"
            if j in (1, h - 2) and 1 < i < w - 2 and (i, j) in dots:
                return CREAM
            if h >= 5 and j == h // 2 and 1 < i < w - 2 and (i, j) in dots:
                return add(CREAM, -40)
        return add(ENAMEL_BLACK, noise(el["name"], i, j) * 3)
    return f


def paint_porcelain():
    def f(el, face, i, j, w, h, p):
        c = add(PORCELAIN, noise(el["name"], face, i, j) * 3)
        if i == 0 and j == 0:
            c = add(c, 18)
        return bevel(c, i, j, w, h, 0.6)
    return f


def paint_brush_holder():
    """Brass box; the face towards the commutator shows the carbon brush."""
    brass = paint_metal(BRASS)

    def f(el, face, i, j, w, h, p):
        if face == el.get("carbon_face"):
            return add(CARBON, noise(el["name"], i, j) * 6)
        return brass(el, face, i, j, w, h, p)
    return f


def paint_bolted(base):
    """Enamel with steel bolt heads in the corners of top faces."""
    enamel = paint_enamel(base)

    def f(el, face, i, j, w, h, p):
        if face == "up" and w >= 4 and h >= 4:
            for bi, bj in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
                if (i, j) == (bi, bj):
                    return add(STEEL, 20)
        return enamel(el, face, i, j, w, h, p)
    return f


def paint_frame(base, seams):
    """Enamelled frame with dark joint lines where the end shields bolt on."""
    enamel = paint_enamel(base)

    def f(el, face, i, j, w, h, p):
        c = enamel(el, face, i, j, w, h, p)
        if FACES[face]["n"][0] != 2:
            for z in seams:
                if z - 0.5 <= p[2] < z + 0.5:
                    across = FACES[face]["u"][0] if FACES[face]["u"][0] != 2 else FACES[face]["v"][0]
                    if int(math.floor(p[across])) % 3 == 1:
                        return add(STEEL, 10)
                    return add(base, -22)
        return c
    return f


MATERIALS = {
    "motor_frame": paint_frame(GREEN, (3.5, 12.5)),
    "green": paint_enamel(GREEN),
    "green_riveted": paint_enamel(GREEN, rivets=True),
    "green_bolted": paint_bolted(GREEN),
    "iron": paint_enamel(IRON),
    "iron_bolted": paint_bolted(IRON),
    "brass": paint_metal(BRASS),
    "copper": paint_metal(COPPER),
    "steel": paint_metal(STEEL, 4),
    "coil_x": paint_coil(0),
    "commutator": paint_commutator(),
    "armature": paint_armature(),
    "nameplate": paint_nameplate(),
    "porcelain": paint_porcelain(),
    "brush": paint_brush_holder(),
    "carbon": paint_enamel(CARBON),
}


# ---------------------------------------------------------------- element helpers
def box(name, frm, to, mat, rot=None, **kw):
    e = dict(name=name, **{"from": list(frm), "to": list(to)}, mat=mat)
    if rot:
        e["rot"] = rot  # (axis, angle, origin)
    e.update(kw)
    return e


def ring(name, half_out, half_in, z0, z1, mat, cx=8.0, cy=8.0, rot=None):
    """A square ring around the shaft axis (z), made of 4 boxes, leaving a hole."""
    o, i = half_out, half_in
    return [
        box(name + "_top", (cx - o, cy + i, z0), (cx + o, cy + o, z1), mat, rot),
        box(name + "_bottom", (cx - o, cy - o, z0), (cx + o, cy - i, z1), mat, rot),
        box(name + "_west", (cx - o, cy - i, z0), (cx - i, cy + i, z1), mat, rot),
        box(name + "_east", (cx + i, cy - i, z0), (cx + o, cy + i, z1), mat, rot),
    ]


def round_ring(name, core, slab_out, slab_hw, z0, z1, mat):
    """A rounder ring: square core ring plus a slab on each side (a 12-sided profile)."""
    c = 8.0
    return ring(name, core, 2, z0, z1, mat) + [
        box(name + "_slab_top", (c - slab_hw, c + core, z0), (c + slab_hw, c + slab_out, z1), mat),
        box(name + "_slab_bottom", (c - slab_hw, c - slab_out, z0), (c + slab_hw, c - core, z1), mat),
        box(name + "_slab_west", (c - slab_out, c - slab_hw, z0), (c - core, c + slab_hw, z1), mat),
        box(name + "_slab_east", (c + core, c - slab_hw, z0), (c + slab_out, c + slab_hw, z1), mat),
    ]


def mirror_x(elements, suffix=("_w", "_e")):
    out = []
    for e in elements:
        m = json.loads(json.dumps(e))
        m["from"][0], m["to"][0] = 16 - e["to"][0], 16 - e["from"][0]
        m["name"] = e["name"].replace(suffix[0], suffix[1])
        if "rot" in e:
            ax, ang, org = e["rot"]
            org = [16 - org[0], org[1], org[2]]
            if ax in ("y", "z"):
                ang = -ang
            m["rot"] = (ax, ang, org)
        if e.get("carbon_face") == "east":
            m["carbon_face"] = "west"
        elif e.get("carbon_face") == "west":
            m["carbon_face"] = "east"
        out.append(m)
    return out


# ---------------------------------------------------------------- models
def dynamo():
    s = []
    # bedplate and feet
    s += [box("foot_n", (0, 0, 2), (16, 1, 4.5), "iron_bolted"),
          box("foot_s", (0, 0, 11.5), (16, 1, 14), "iron_bolted"),
          box("bed", (1.5, 1, 1), (14.5, 3, 15), "iron")]
    # pillow-block bearings at both ends (shaft hole 6..10)
    for tag, z0, z1 in (("n", 0, 2), ("s", 14, 16)):
        s += [box(f"bearing_{tag}_base", (4.5, 3, z0), (11.5, 6, z1), "iron"),
              box(f"bearing_{tag}_cheek_w", (4.5, 6, z0), (6, 10, z1), "iron"),
              box(f"bearing_{tag}_cheek_e", (10, 6, z0), (11.5, 10, z1), "iron"),
              box(f"bearing_{tag}_cap", (4.5, 10, z0), (11.5, 11.5, z1), "brass"),
              box(f"bearing_{tag}_oiler", (7.5, 11.5, z0 + 0.5), (8.5, 12.5, z1 - 0.5), "brass")]
    # field yoke: top plate, end ribs, side yoke plates with field coils and pole shoes
    s += [box("yoke_top", (0.5, 13, 4.5), (15.5, 15, 13.5), "green_riveted")]
    west = [box("rib_front_w", (0.5, 3, 4.5), (2.5, 13, 6.5), "green"),
            box("rib_back_w", (0.5, 3, 11.5), (2.5, 13, 13.5), "green"),
            box("yoke_side_w", (0.75, 3, 6.5), (2.25, 13, 11.5), "green"),
            box("field_coil_w", (0, 4, 6.5), (2.5, 12, 11.5), "coil_x"),
            box("pole_shoe_w", (2.25, 4.5, 5.25), (2.95, 11.5, 12.75), "iron"),
            # brush rocker: post on the bed, brass holder, carbon brush facing the commutator
            box("brush_post_w", (2.5, 3, 2.75), (3.25, 7, 3.75), "iron"),
            box("brush_holder_w", (2.5, 7, 2.5), (4, 8.75, 4), "brush", carbon_face="east"),
            box("brush_spring_w", (2.75, 8.75, 3), (3.5, 10, 3.5), "steel"),
            box("brush_lead_w", (3.25, 10, 3), (3.75, 13, 3.5), "copper")]
    s += west + mirror_x(west)
    # top fittings: lifting lug, output terminals on porcelain, nameplate
    s += [box("lifting_lug", (7, 15, 7.5), (9, 16, 9.5), "iron"),
          box("terminal_base_w", (2.5, 15, 5), (4.5, 15.5, 7), "porcelain"),
          box("terminal_post_w", (3, 15.5, 5.5), (4, 16, 6.5), "brass"),
          box("terminal_base_e", (11.5, 15, 5), (13.5, 15.5, 7), "porcelain"),
          box("terminal_post_e", (12, 15.5, 5.5), (13, 16, 6.5), "brass"),
          box("nameplate", (5, 15, 10.5), (11, 15.25, 12.5), "nameplate")]

    r = []
    r += round_ring("commutator", 2.6, 3.1, 1.25, 2.25, 4.5, "commutator")
    r += ring("riser", 3.0, 2, 4.5, 5, "copper")
    r += round_ring("armature", 3.25, 4.25, 1.75, 5, 13, "armature")
    return s, r


def chamfers(z0, z1, mat, prefix):
    out = []
    off, half_len, half_t = 4.47, 1.6, 0.75
    for sx, sy, tag in ((-1, -1, "sw"), (1, -1, "se"), (-1, 1, "nw"), (1, 1, "ne")):
        cx, cy = 8 + sx * off, 8 + sy * off
        ang = -45 if sx * sy > 0 else 45
        out.append(box(f"{prefix}_{tag}", (cx - half_len, cy - half_t, z0), (cx + half_len, cy + half_t, z1),
                       mat, rot=("z", ang, [cx, cy, (z0 + z1) / 2])))
    return out


def dc_motor():
    s = []
    s += [box("foot_n", (1.5, 0, 3), (14.5, 1, 6), "iron_bolted"),
          box("foot_s", (1.5, 0, 10), (14.5, 1, 13), "iron_bolted"),
          box("saddle_n", (4, 1, 3.5), (12, 2, 5.5), "iron"),
          box("saddle_s", (4, 1, 10.5), (12, 2, 12.5), "iron")]
    # frame: four walls and chamfered corners from end shield to end shield
    s += [box("frame_top", (4, 12.5, 2), (12, 14, 14), "motor_frame"),
          box("frame_bottom", (4, 2, 2), (12, 3.5, 14), "motor_frame"),
          box("frame_w", (2, 4, 2), (3.5, 12, 14), "motor_frame"),
          box("frame_e", (12.5, 4, 2), (14, 12, 14), "motor_frame")]
    s += chamfers(2, 14, "motor_frame", "frame_chamfer")
    # end shields: hub, spokes, brass bearing caps
    for tag, z0, z1, c0, c1 in (("n", 2, 3.5, 1, 2), ("s", 12.5, 14, 14, 15)):
        s += ring(f"hub_{tag}", 2.5, 2, z0, z1, "iron")
        s += [box(f"spoke_{tag}_up", (7.25, 10.5, z0 + 0.25), (8.75, 12.5, z1 - 0.25), "green"),
              box(f"spoke_{tag}_down", (7.25, 3.5, z0 + 0.25), (8.75, 5.5, z1 - 0.25), "green"),
              box(f"spoke_{tag}_w", (3.5, 7.25, z0 + 0.25), (5.5, 8.75, z1 - 0.25), "green"),
              box(f"spoke_{tag}_e", (10.5, 7.25, z0 + 0.25), (12.5, 8.75, z1 - 0.25), "green")]
        s += ring(f"bearing_cap_{tag}", 2.5, 2, c0, c1, "brass")
    # cooling fins on both sides
    fins = [box(f"fin_{k}_w", (1.25, y, 3.5), (2, y + 0.75, 12.5), "green")
            for k, y in enumerate((5, 7, 9, 11))]
    s += fins + mirror_x(fins)
    # terminal box on top
    s += [box("terminal_box", (5, 14, 6), (11, 15.5, 11), "green"),
          box("terminal_lid", (4.75, 15.5, 5.75), (11.25, 16, 11.25), "green_bolted"),
          box("conduit_gland", (11, 14.25, 7.5), (12.25, 15.25, 9.5), "brass"),
          box("nameplate", (5.5, 14.25, 5.75), (10.5, 15.25, 6), "nameplate")]

    r = []
    r += round_ring("commutator", 2.6, 3.1, 1.25, 3.6, 5.2, "commutator")
    r += round_ring("armature", 2.9, 3.75, 1.5, 5.5, 12.4, "armature")
    return s, r


# ---------------------------------------------------------------- atlas packing
def pack(all_faces):
    """Shelf-pack face regions (w, h in texels) into the smallest square power-of-two atlas."""
    size = 16
    while True:
        x = y = shelf = 0
        placed = []
        ok = True
        for key, (w, h) in sorted(all_faces, key=lambda kv: (-kv[1][1], -kv[1][0])):
            if x + w > size:
                x, y, shelf = 0, y + shelf, 0
            if y + h > size or w > size:
                ok = False
                break
            placed.append((key, (x, y, w, h)))
            x += w
            shelf = max(shelf, h)
        if ok:
            return size, dict(placed)
        size *= 2


def build(name, static, rotor):
    groups = {"static": static, "rotor": rotor}
    faces = []
    for g, els in groups.items():
        for idx, el in enumerate(els):
            for face in FACES:
                du, dv = face_dims(el, face)
                w, h = max(1, round(du)), max(1, round(dv))
                faces.append(((g, idx, face), (w, h)))
    size, regions = pack(faces)
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    for (g, idx, face), (x0, y0, w, h) in regions.items():
        el = groups[g][idx]
        fn = MATERIALS[el["mat"]]
        for j in range(h):
            for i in range(w):
                p = texel_world(el, face, i, j, w, h)
                px[x0 + i, y0 + j] = fn(el, face, i, j, w, h, p) + (255,)
    tex_dir = os.path.join(ASSETS, "textures/block")
    os.makedirs(tex_dir, exist_ok=True)
    tex_path = os.path.join(tex_dir, f"{name}.png")
    img.save(tex_path)
    png_b64 = base64.b64encode(open(tex_path, "rb").read()).decode()

    def java(g):
        els = []
        for idx, el in enumerate(groups[g]):
            e = {"name": el["name"], "from": r4(el["from"]), "to": r4(el["to"])}
            if "rot" in el:
                ax, ang, org = el["rot"]
                e["rotation"] = {"angle": ang, "axis": ax, "origin": r4(org)}
            fs = {}
            for face in FACES:
                x0, y0, w, h = regions[(g, idx, face)]
                sc = 16 / size
                fd = {"uv": r4([x0 * sc, y0 * sc, (x0 + w) * sc, (y0 + h) * sc]), "texture": "#0"}
                ax, val = CULL[face]
                coord = el["to"][ax] if FACES[face]["n"][1] > 0 else el["from"][ax]
                if "rot" not in el and abs(coord - val) < 1e-6:
                    fd["cullface"] = face
                fs[face] = fd
            e["faces"] = fs
            els.append(e)
        return els

    def model_json(g):
        m = {"credit": "Create: Voltaic, generated by art/tools/gen_machines.py", "texture_size": [size, size]}
        if g == "static":
            m["parent"] = "block/block"
        m["textures"] = {"0": f"voltaic:block/{name}", "particle": f"voltaic:block/{name}"}
        m["elements"] = java(g)
        return m

    out_static = os.path.join(ASSETS, "models/block", f"{name}.json")
    out_rotor = os.path.join(ASSETS, "models/block", name, "rotor.json")
    os.makedirs(os.path.dirname(out_rotor), exist_ok=True)
    write_json(out_static, model_json("static"))
    write_json(out_rotor, model_json("rotor"))

    for g, path in (("static", f"{name}.bbmodel"), ("rotor", f"{name}_rotor.bbmodel")):
        write_json(os.path.join(ART, path), bbmodel(f"{name}" if g == "static" else f"{name}_rotor",
                                                    model_json(g), name, size, png_b64))
    return size


def r4(v):
    return [round(x, 4) for x in v]


def write_json(path, data):
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def bbmodel(title, model, texname, size, png_b64):
    tex_uuid = str(uuid.uuid5(uuid.NAMESPACE_URL, "voltaic/tex/" + texname))
    elements, outliner = [], []
    sc = size / 16
    for e in model["elements"]:
        uid = str(uuid.uuid5(uuid.NAMESPACE_URL, f"voltaic/{title}/{e['name']}"))
        rot = [0, 0, 0]
        origin = [8, 8, 8]
        if "rotation" in e:
            rot["xyz".index(e["rotation"]["axis"])] = e["rotation"]["angle"]
            origin = e["rotation"]["origin"]
        faces = {}
        for fn, fd in e["faces"].items():
            faces[fn] = {"uv": [round(x * sc, 4) for x in fd["uv"]], "texture": 0}
            if "cullface" in fd:
                faces[fn]["cullface"] = fd["cullface"]
        elements.append({
            "name": e["name"], "box_uv": False, "rescale": False, "locked": False,
            "render_order": "default", "allow_mirror_modeling": True,
            "from": e["from"], "to": e["to"], "autouv": 0, "color": 0,
            "origin": origin, "rotation": rot, "faces": faces, "type": "cube", "uuid": uid,
        })
        outliner.append(uid)
    return {
        "meta": {"format_version": "4.10", "model_format": "java_block", "box_uv": False},
        "name": title,
        "parent": model.get("parent", ""),
        "ambientocclusion": True,
        "front_gui_light": False,
        "visible_box": [1, 1, 0],
        "variable_placeholders": "",
        "variable_placeholder_buttons": [],
        "unhandled_root_fields": {},
        "resolution": {"width": size, "height": size},
        "elements": elements,
        "outliner": outliner,
        "textures": [{
            "path": "", "name": f"{texname}.png", "folder": "block", "namespace": "voltaic",
            "id": "0", "group": "", "width": size, "height": size, "uv_width": size, "uv_height": size,
            "particle": True, "use_as_default": False, "layers_enabled": False, "sync_to_project": "",
            "render_mode": "default", "render_sides": "auto", "frame_time": 1, "frame_order_type": "loop",
            "frame_order": "", "frame_interpolate": False, "visible": True, "internal": True,
            "saved": True, "uuid": tex_uuid, "relative_path": f"../mod/src/main/resources/assets/voltaic/textures/block/{texname}.png",
            "source": "data:image/png;base64," + png_b64,
        }],
    }


if __name__ == "__main__":
    for name, fn in (("dynamo", dynamo), ("dc_motor", dc_motor)):
        s, r = fn()
        size = build(name, s, r)
        print(f"{name}: {len(s)} static + {len(r)} rotor elements, atlas {size}x{size}")
