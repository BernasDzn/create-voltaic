#!/usr/bin/env python3
"""Generates the art/wiring models: wire_connector, three wire spool items and
incandescent_lamp (+ _on).

For every model this writes
  * the Blockbench project   art/<name>.bbmodel  (textures embedded)
  * the Java model JSON      mod/src/main/resources/assets/voltaic/models/{block,item}/<name>.json
  * the texture atlas PNG     mod/src/main/resources/assets/voltaic/textures/{block,item}/<name>.png

Textures are painted procedurally, texel by texel, from the world position of
each texel, so wire turns, wood grain and glaze highlights stay continuous
across faces. Each face gets its own patch in a 64x64 atlas at 1 texel per
model pixel (16 px per block face), except where `density` asks for more.

Run from the repository root:  python3 art/tools/wiring/gen_wiring.py
"""
import base64, io, json, math, os, random, uuid
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
ASSETS = os.path.join(ROOT, "mod", "src", "main", "resources", "assets", "voltaic")
ATLAS = 64

DIRS = ["north", "east", "south", "west", "up", "down"]
NORMAL = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0),
          "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def face_corners(d, f, t):
    """Corners TL, TR, BR, BL of a face as Minecraft maps uv onto it."""
    x1, y1, z1 = f
    x2, y2, z2 = t
    return {
        "north": [(x2, y2, z1), (x1, y2, z1), (x1, y1, z1), (x2, y1, z1)],
        "south": [(x1, y2, z2), (x2, y2, z2), (x2, y1, z2), (x1, y1, z2)],
        "west":  [(x1, y2, z1), (x1, y2, z2), (x1, y1, z2), (x1, y1, z1)],
        "east":  [(x2, y2, z2), (x2, y2, z1), (x2, y1, z1), (x2, y1, z2)],
        "up":    [(x1, y2, z1), (x2, y2, z1), (x2, y2, z2), (x1, y2, z2)],
        "down":  [(x1, y1, z2), (x2, y1, z2), (x2, y1, z1), (x1, y1, z1)],
    }[d]


def face_size(d, f, t):
    dx, dy, dz = (t[i] - f[i] for i in range(3))
    return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy),
            "up": (dx, dz), "down": (dx, dz)}[d]


# ---------------------------------------------------------------- colours

def mix(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(len(a)))


def shade(c, k):
    return tuple(max(0, min(255, c[i] * k)) for i in range(3)) + tuple(c[3:])


def ramp(stops, t):
    """stops: list of colours, t in [0,1]."""
    t = max(0.0, min(1.0, t))
    n = len(stops) - 1
    i = min(int(t * n), n - 1)
    return mix(stops[i], stops[i + 1], t * n - i)


def hnoise(*k):
    """Deterministic hash noise in [-1, 1]."""
    h = 2166136261
    for v in k:
        h = ((h ^ (int(math.floor(v * 16)) & 0xffffffff)) * 16777619) & 0xffffffff
    h ^= h >> 13
    h = (h * 1274126177) & 0xffffffff
    return ((h & 0xffff) / 32767.5) - 1.0


PORCELAIN = [(150, 146, 134), (196, 191, 176), (226, 222, 208), (246, 244, 236)]
ENAMEL = [(24, 30, 26), (40, 50, 42), (56, 70, 58), (80, 98, 82)]      # dark green-black enamel
GALV = [(70, 72, 74), (104, 108, 110), (140, 144, 146), (176, 180, 182)]
COPPER = [(96, 46, 26), (150, 78, 42), (198, 114, 64), (236, 160, 104)]
BRASS = [(70, 46, 18), (132, 92, 38), (184, 140, 62), (228, 192, 112)]
IRON = [(22, 22, 24), (40, 40, 44), (62, 62, 66), (92, 92, 96)]
OAK = [(98, 70, 40), (128, 94, 56), (158, 120, 76), (184, 146, 96)]
CLOTH_RED = [(58, 22, 18), (92, 36, 28), (126, 52, 38), (156, 74, 54)]
CLOTH_BLACK = [(16, 15, 15), (30, 28, 27), (46, 43, 41), (66, 62, 58)]
BAND = [(40, 42, 44), (70, 72, 76), (104, 106, 110), (140, 142, 146)]


def bevel(ctx):
    """Create-style soft bevel: lighter top/left edge, darker bottom/right edge."""
    w, h, i, j = ctx["pw"], ctx["ph"], ctx["i"], ctx["j"]
    if w < 3 or h < 2:
        return 0.0
    k = 0.0
    if j == 0:
        k += 0.10
    if i == 0:
        k += 0.05
    if j == h - 1:
        k -= 0.14
    if i == w - 1:
        k -= 0.08
    return k


def side_light(ctx):
    """Gentle vertical gradient on side faces, flat on top/bottom."""
    if ctx["dir"] in ("up", "down"):
        return 0.0
    return 0.10 * (0.5 - ctx["fv"])


# --------------------------------------------------------------- materials
# Each material returns RGBA for a texel given ctx:
#   pos (world xyz of texel centre), dir, i, j (texel in patch), pw, ph,
#   fu, fv (0..1 position on the face), el (element dict)


def m_porcelain(ctx):
    x, y, z = ctx["pos"]
    t = 0.66 + side_light(ctx) + bevel(ctx) + 0.025 * hnoise(x, y, z)
    # glaze highlight: a bright vertical streak on the left third of each side
    if ctx["dir"] not in ("up", "down") and ctx["pw"] >= 3 and ctx["i"] == max(1, ctx["pw"] // 3 - 0):
        t += 0.22
    if ctx["dir"] == "down":
        t -= 0.22
    if ctx["dir"] == "up" and ctx["pw"] >= 3:
        cx, cz = ctx["fu"] - 0.35, ctx["fv"] - 0.35
        if cx * cx + cz * cz < 0.03:
            t += 0.2
    return ramp(PORCELAIN, t) + (255,)


def m_porcelain_groove(ctx):
    x, y, z = ctx["pos"]
    t = 0.42 + side_light(ctx) + 0.03 * hnoise(x, y, z)
    return ramp(PORCELAIN, t) + (255,)


def m_enamel(ctx):
    x, y, z = ctx["pos"]
    t = 0.55 + side_light(ctx) + bevel(ctx) * 1.2 + 0.04 * hnoise(x, y, z)
    c = ramp(ENAMEL, t)
    # bolt heads on the top of the base plate
    b = ctx["el"].get("bolts")
    if b and ctx["dir"] == "up":
        for bx, bz in b:
            dx, dz = x - bx, z - bz
            if abs(dx) < 0.4 and abs(dz) < 0.4:
                c = ramp(BRASS, 0.7)
    # chipped enamel showing steel near edges
    if hnoise(x * 3.1, y * 2.3, z * 1.7) > 0.93:
        c = ramp(GALV, 0.35)
    return c + (255,)


def m_galv(ctx):
    x, y, z = ctx["pos"]
    t = 0.55 + side_light(ctx) + bevel(ctx) + 0.05 * hnoise(x, y, z)
    if ctx["dir"] not in ("up", "down") and ctx["i"] == 0:
        t += 0.15
    return ramp(GALV, t) + (255,)


def m_copper(ctx):
    x, y, z = ctx["pos"]
    t = 0.62 + side_light(ctx) * 1.5 + 0.05 * hnoise(x, y, z)
    # tie wire wound round the neck: alternate turns
    if ctx["dir"] not in ("up", "down"):
        t += 0.12 if (ctx["j"] % 2 == 0) else -0.12
    c = ramp(COPPER, t)
    # a little verdigris
    if hnoise(x * 1.7, y * 2.9, z * 2.3) > 0.88:
        c = mix(c, (86, 150, 120), 0.5)
    return c + (255,)


def m_brass(ctx):
    x, y, z = ctx["pos"]
    t = 0.55 + side_light(ctx) * 1.4 + bevel(ctx) * 1.3 + 0.05 * hnoise(x, y, z)
    # canopy screws
    for sx, sz in ctx["el"].get("screws", ()):
        if ctx["dir"] == "down" and abs(x - sx) < 0.5 and abs(z - sz) < 0.5:
            return ramp(IRON, 0.7) + (255,)
    if ctx["dir"] not in ("up", "down") and ctx["pw"] >= 2 and ctx["i"] == 1:
        t += 0.2
    if ctx["el"].get("ribbed") and ctx["dir"] not in ("up", "down"):
        t += 0.1 if (ctx["j"] % 2 == 0) else -0.12
    if ctx["dir"] == "down":
        t -= 0.15
    return ramp(BRASS, t) + (255,)


def m_post(ctx):
    """Brass binding post; the polarity is marked by a red or black lacquer band on the down face."""
    x, y, z = ctx["pos"]
    t = 0.6 + side_light(ctx) * 1.4 + 0.05 * hnoise(x, y, z)
    if ctx["dir"] == "down":
        return ((150, 34, 26) if ctx["el"].get("pol") == "+" else (28, 26, 26)) + (255,)
    if ctx["dir"] not in ("up", "down") and y < 13.75:
        return ((132, 30, 24) if ctx["el"].get("pol") == "+" else (34, 32, 32)) + (255,)
    return ramp(BRASS, t) + (255,)


def m_iron_wire(ctx):
    x, y, z = ctx["pos"]
    t = 0.58 + 0.1 * hnoise(x, y, z) + (0.15 if ctx["dir"] == "up" else 0)
    return ramp(IRON, t) + (255,)


def m_oak(ctx):
    x, y, z = ctx["pos"]
    # end grain rings on the flange faces (normal along x), plank grain elsewhere
    if ctx["dir"] in ("east", "west"):
        r = math.hypot(y - 8, z - 8)
        g = 0.5 + 0.5 * math.sin(r * 2.2)
        t = 0.48 + 0.16 * g + bevel(ctx) + 0.03 * hnoise(x, y, z)
        # axle hole
        if r < 1.05:
            return ramp(OAK, 0.05) + (255,)
        # nail heads holding the flange planks
        for ny, nz in ((8, 4), (8, 12), (4, 8), (12, 8)):
            if abs(y - ny) < 0.5 and abs(z - nz) < 0.5:
                return ramp(IRON, 0.55) + (255,)
    else:
        g = hnoise(0, y * 0.7, z * 0.7)
        t = 0.5 + 0.1 * g + bevel(ctx) + side_light(ctx)
    return ramp(OAK, t) + (255,)


def make_winding(stops, turn_px, cloth):
    """Wire wound around the x axis; each turn is `turn_px` texels wide."""
    profile = {1: [0.62], 2: [0.72, 0.38], 3: [0.42, 0.78, 0.30]}[turn_px]

    def m(ctx):
        x, y, z = ctx["pos"]
        col = int(math.floor(x))                 # texel column along the axis
        turn, k = divmod(col, turn_px)
        t = profile[k]
        if turn_px == 1:
            t += 0.14 if turn % 2 == 0 else -0.06
        t += 0.06 * hnoise(turn, 1.5)            # each turn a touch different
        if cloth:
            # braided cotton cover: a diagonal weave that walks round the turn
            along = ctx["j"] if ctx["dir"] not in ("up", "down") else ctx["j"] + 7
            if (along + turn) % 2 == 0:
                t += 0.07
            t += 0.03 * hnoise(x, y, z)
        else:
            t += 0.04 * hnoise(x, y, z)
        t += side_light(ctx) * 0.8
        if ctx["dir"] == "down":
            t -= 0.15
        return ramp(stops, t) + (255,)
    return m


def make_wire_end(stops):
    def m(ctx):
        t = 0.6 + side_light(ctx) + (0.15 if ctx["i"] == 0 else 0)
        return ramp(stops, t) + (255,)
    return m


def m_glass(on):
    def m(ctx):
        x, y, z = ctx["pos"]
        edge = min(ctx["fu"], 1 - ctx["fu"])
        if ctx["dir"] in ("up", "down"):
            edge = min(edge, ctx["fv"], 1 - ctx["fv"])
        rim = edge < 0.2
        if on:
            c = (255, 236, 168)
            a = 150
            core = (1 - abs(ctx["fu"] - 0.5) * 2)
            c = mix(c, (255, 252, 226), core * 0.8)
            a += int(70 * core)
            if rim:
                c, a = (255, 206, 112), 190
        else:
            c, a = (214, 228, 222), 60
            if rim:
                c, a = (176, 198, 192), 150
        # specular streak
        if ctx["dir"] not in ("up", "down") and ctx["pw"] >= 3 and ctx["i"] == 1 and 0.15 < ctx["fv"] < 0.75:
            c, a = ((255, 255, 250), 230) if on else ((250, 254, 252), 200)
        return tuple(int(v) for v in c) + (a,)
    return m


def m_filament(on):
    """Drawn in plane coords: a loop filament on a glass stem with two lead-in wires."""
    def m(ctx):
        u, v = ctx["fu"], ctx["fv"]      # u across, v down
        W, H = ctx["pw"], ctx["ph"]
        px, py = u * W, v * H            # texel coords
        wire = (34, 28, 24, 255) if not on else (255, 255, 236, 255)
        glow = None if not on else (255, 196, 90, 210)
        lead = (126, 120, 112, 255) if not on else (255, 222, 150, 255)
        stem = (200, 214, 210, 120) if not on else (255, 236, 190, 200)
        cx = W / 2
        # glass stem from the neck down to the top of the loop
        if abs(px - cx) < 1.0 and py < H * 0.32:
            return stem
        # two lead-in wires
        if py < H * 0.36 and (abs(px - (cx - 2.5)) < 0.5 or abs(px - (cx + 2.5)) < 0.5):
            return lead
        # the filament: a hairpin / W loop between the two leads
        d = 99
        for k in range(200):
            s = k / 199
            fx = cx - 2.5 + 5.0 * s
            fy = H * 0.36 + H * 0.48 * abs(math.sin(s * math.pi * 1.5))
            d = min(d, math.hypot(px - fx, py - fy))
        if d < 0.95:
            return wire
        if glow and d < 1.7:
            return glow
        return (0, 0, 0, 0)
    return m


# ------------------------------------------------------------------ models

def el(name, f, t, mat, faces=None, rot=None, density=1, **kw):
    e = {"name": name, "from": list(f), "to": list(t), "mat": mat,
         "faces": faces or DIRS, "rot": rot, "density": density}
    e.update(kw)
    return e


def wire_connector():
    P, G, C, S, E = "porcelain", "groove", "copper", "galv", "enamel"
    els = [
        el("base_plate", (5, 0, 5), (11, 1, 11), E,
           bolts=[(5.5, 5.5), (10.5, 5.5), (5.5, 10.5), (10.5, 10.5)]),
        el("pin", (7, 1, 7), (9, 3, 9), S, faces=["north", "east", "south", "west"]),
        el("lower_skirt", (5, 3, 5), (11, 4.5, 11), P),
        el("body", (6, 4.5, 6), (10, 8, 10), P, faces=["north", "east", "south", "west"]),
        el("upper_skirt", (5.5, 6, 5.5), (10.5, 7, 10.5), P),
        el("neck", (6.5, 8, 6.5), (9.5, 9, 9.5), G, faces=["north", "east", "south", "west"]),
        el("tie_wire", (6.25, 8.25, 6.25), (9.75, 8.75, 9.75), C),
        el("cap", (6, 9, 6), (10, 10, 10), P),
    ]
    mats = {P: m_porcelain, G: m_porcelain_groove, C: m_copper, S: m_galv, E: m_enamel}
    return els, mats


def spool(kind):
    # turn width (texels), winding radius, flange half-size, flange x positions
    if kind == "light":
        wstops, pitch, cloth, r, fl, xa, xb = COPPER, 1, False, 3.0, 5.0, 4, 12
    elif kind == "medium":
        wstops, pitch, cloth, r, fl, xa, xb = CLOTH_RED, 2, True, 4.0, 6.0, 3, 13
    else:
        wstops, pitch, cloth, r, fl, xa, xb = CLOTH_BLACK, 3, True, 5.0, 7.0, 1, 15
    O, W = "oak", "winding"
    lo, hi = 8 - fl, 8 + fl
    ft = 1 if kind != "heavy" else 2                 # flange thickness
    ci = 2 if kind != "light" else 1.5               # corner cut
    wa, wb = xa + ft, xb - ft
    els = [
        el("flange_w_a", (xa, lo + ci, lo), (wa, hi - ci, hi), O),
        el("flange_w_b", (xa, lo, lo + ci), (wa, hi, hi - ci), O),
        el("flange_e_a", (wb, lo + ci, lo), (xb, hi - ci, hi), O),
        el("flange_e_b", (wb, lo, lo + ci), (xb, hi, hi - ci), O),
        el("winding_a", (wa, 8 - r + 1, 8 - r), (wb, 8 + r - 1, 8 + r), W,
           faces=["north", "south", "up", "down"]),
        el("winding_b", (wa, 8 - r, 8 - r + 1), (wb, 8 + r, 8 + r - 1), W,
           faces=["north", "south", "up", "down"]),
    ]
    mats = {O: m_oak, W: make_winding(wstops, pitch, cloth)}
    # loose wire end leading off the top of the winding
    th = {"light": 0.5, "medium": 1.0, "heavy": 1.5}[kind]
    ex = wa + 2 * pitch
    els.append(el("wire_end", (ex, 8 + r, 8 - th / 2), (ex + th, 8 + r + th, min(15.5, 8 + fl + 1.5)), "wire_end"))
    mats["wire_end"] = make_wire_end(wstops)
    return els, mats


def lamp(on):
    BR, GL, FI, IR = "brass", "glass", "filament", "iron"
    lit = {"shade": False, "light": 15} if on else {}
    PO, PB = "porcelain", "post_brass"
    els = [
        # porcelain ceiling rose with two brass binding posts: the twin flex lands
        # one conductor on each post (+ at low x, - at high x, see LampBlock)
        el("rose", (3.5, 15, 3.5), (12.5, 16, 12.5), PO),
        el("rose_dome", (5, 14, 5), (11, 15, 11), PO, faces=["north", "east", "south", "west", "down"]),
        el("post_pos", (3.75, 13, 7.25), (5.25, 15, 8.75), PB, faces=["north", "east", "south", "west", "down"], pol="+"),
        el("post_neg", (10.75, 13, 7.25), (12.25, 15, 8.75), PB, faces=["north", "east", "south", "west", "down"], pol="-"),
        el("nut_pos", (3.5, 13.5, 7), (5.5, 14.25, 9), BR, faces=["north", "east", "south", "west", "down"]),
        el("nut_neg", (10.5, 13.5, 7), (12.5, 14.25, 9), BR, faces=["north", "east", "south", "west", "down"]),
        el("stem", (7.5, 12, 7.5), (8.5, 14, 8.5), BR, faces=["north", "east", "south", "west"]),
        el("socket", (6.5, 10.5, 6.5), (9.5, 12, 9.5), BR, ribbed=True),
        el("collar", (6, 9.5, 6), (10, 10.5, 10), BR),
        # glass bulb
        el("bulb_neck", (7, 9, 7), (9, 9.5, 9), GL, faces=["north", "east", "south", "west"], **lit),
        el("bulb_shoulder", (6.5, 8, 6.5), (9.5, 9, 9.5), GL, faces=["north", "east", "south", "west", "up"], **lit),
        el("bulb_body", (6, 5.5, 6), (10, 8, 10), GL, **lit),
        el("bulb_bottom", (6.5, 4.75, 6.5), (9.5, 5.5, 9.5), GL, faces=["north", "east", "south", "west", "down"], **lit),
        el("bulb_tip", (7.75, 4.25, 7.75), (8.25, 4.75, 8.25), GL, faces=["north", "east", "south", "west", "down"], **lit),
        # filament: two crossed planes on the bulb axis
        el("filament_a", (8, 5.25, 6.5), (8, 9, 9.5), FI, faces=["east", "west"],
           rot={"angle": 45, "axis": "y", "origin": [8, 8, 8]}, density=4, **lit),
        el("filament_b", (6.5, 5.25, 8), (9.5, 9, 8), FI, faces=["north", "south"],
           rot={"angle": 45, "axis": "y", "origin": [8, 8, 8]}, density=4, **lit),
    ]
    # wire guard cage, 8 x 5.5 px round the bulb
    q = 0.5
    for (x, z) in [(7.75, 4), (7.75, 11.5), (4, 7.75), (11.5, 7.75)]:
        els.append(el(f"cage_post_{x}_{z}", (x, 4, z), (x + q, 9.5, z + q), IR,
                      faces=["north", "east", "south", "west", "down"]))
    i = 0.125
    for y in (4.0, 6.75, 9.0):
        els += [
            el(f"cage_ring_n_{y}", (4 + i, y, 4 + i), (12 - i, y + q, 4 + i + q), IR, faces=["north", "south", "up", "down"]),
            el(f"cage_ring_s_{y}", (4 + i, y, 12 - i - q), (12 - i, y + q, 12 - i), IR, faces=["north", "south", "up", "down"]),
            el(f"cage_ring_w_{y}", (4 + i, y, 4 + i + q), (4 + i + q, y + q, 12 - i - q), IR, faces=["east", "west", "up", "down"]),
            el(f"cage_ring_e_{y}", (12 - i - q, y, 4 + i + q), (12 - i, y + q, 12 - i - q), IR, faces=["east", "west", "up", "down"]),
        ]
    els += [
        el("cage_cross_x", (4.625, 4.0625, 7.75), (11.375, 4.4375, 8.25), IR, faces=["north", "south", "up", "down"]),
        el("cage_cross_z", (7.75, 4.1, 4.625), (8.25, 4.4, 11.375), IR, faces=["east", "west", "up", "down"]),
        el("cage_spoke_n", (7.75, 9.05, 4.625), (8.25, 9.45, 6), IR, faces=["east", "west", "up", "down"]),
        el("cage_spoke_s", (7.75, 9.05, 10), (8.25, 9.45, 11.375), IR, faces=["east", "west", "up", "down"]),
        el("cage_spoke_w", (4.625, 9.05, 7.75), (6, 9.45, 8.25), IR, faces=["north", "south", "up", "down"]),
        el("cage_spoke_e", (10, 9.05, 7.75), (11.375, 9.45, 8.25), IR, faces=["north", "south", "up", "down"]),
    ]
    mats = {BR: m_brass, GL: m_glass(on), FI: m_filament(on), IR: m_iron_wire, PO: m_porcelain, PB: m_post}
    return els, mats


# ------------------------------------------------------------- baking

class Packer:
    def __init__(self, size):
        self.size, self.x, self.y, self.row = size, 0, 0, 0

    def alloc(self, w, h):
        if self.x + w > self.size:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        if self.y + h > self.size:
            raise RuntimeError("atlas full")
        p = (self.x, self.y)
        self.x += w
        self.row = max(self.row, h)
        return p


def bake(els, mats):
    img = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
    px = img.load()
    pk = Packer(ATLAS)
    # allocate biggest faces first for a tidy atlas
    jobs = []
    for e in els:
        for d in e["faces"]:
            w, h = face_size(d, e["from"], e["to"])
            pw = max(1, int(math.ceil(w * e["density"] - 1e-6)))
            ph = max(1, int(math.ceil(h * e["density"] - 1e-6)))
            jobs.append((ph, pw, e, d))
    jobs.sort(key=lambda j: (-j[0], -j[1]))
    for ph, pw, e, d in jobs:
        ox, oy = pk.alloc(pw, ph)
        tl, tr, br, bl = face_corners(d, e["from"], e["to"])
        mat = mats[e["mat"]]
        for j in range(ph):
            for i in range(pw):
                fu, fv = (i + 0.5) / pw, (j + 0.5) / ph
                top = mix(tl, tr, fu)
                bot = mix(bl, br, fu)
                pos = mix(top, bot, fv)
                ctx = {"pos": pos, "dir": d, "i": i, "j": j, "pw": pw, "ph": ph,
                       "fu": fu, "fv": fv, "el": e}
                c = mat(ctx)
                px[ox + i, oy + j] = tuple(int(round(v)) for v in c)
        s = 16 / ATLAS
        e.setdefault("uv", {})[d] = [ox * s, oy * s, (ox + pw) * s, (oy + ph) * s]
    return img


def r4(v):
    return round(v, 4)


def model_json(els, tex, display, render_type=None, ao=True):
    out = {"credit": "Create: Voltaic - art/wiring (generated by art/tools/wiring/gen_wiring.py)"}
    if render_type:
        out["render_type"] = render_type
    if not ao:
        out["ambientocclusion"] = False
    out["textures"] = {"0": tex, "particle": tex}
    out["elements"] = []
    for e in els:
        j = {"name": e["name"], "from": [r4(v) for v in e["from"]], "to": [r4(v) for v in e["to"]]}
        if e.get("shade") is False:
            j["shade"] = False
        if e.get("light"):
            j["neoforge_data"] = {"block_light": e["light"], "sky_light": e["light"], "ambient_occlusion": False}
        if e["rot"]:
            j["rotation"] = dict(e["rot"])
        j["faces"] = {d: {"uv": [r4(v) for v in e["uv"][d]], "texture": "#0"} for d in DIRS if d in e["faces"]}
        out["elements"].append(j)
    if display:
        out["display"] = display
    return out


def bbmodel(name, els, img, tex_folder, display):
    buf = io.BytesIO()
    img.save(buf, "PNG")
    src = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()
    ns = uuid.uuid5(uuid.NAMESPACE_URL, "voltaic/" + name)
    k = ATLAS / 16
    elements = []
    for idx, e in enumerate(els):
        rot = [0, 0, 0]
        origin = [8, 8, 8]
        if e["rot"]:
            rot["xyz".index(e["rot"]["axis"])] = e["rot"]["angle"]
            origin = e["rot"]["origin"]
        elements.append({
            "name": e["name"], "box_uv": False, "rescale": False, "locked": False,
            "light_emission": e.get("light", 0), "render_order": "default", "allow_mirror_modeling": True,
            "shade": e.get("shade", True),
            "from": e["from"], "to": e["to"], "autouv": 0, "color": idx % 8,
            "origin": origin, "rotation": rot,
            "faces": {d: ({"uv": [v * k for v in e["uv"][d]], "texture": 0} if d in e["faces"]
                          else {"uv": [0, 0, 0, 0], "texture": None}) for d in DIRS},
            "type": "cube", "uuid": str(uuid.uuid5(ns, e["name"])),
        })
    return {
        "meta": {"format_version": "4.10", "model_format": "java_block", "box_uv": False},
        "name": name, "parent": "", "ambientocclusion": True, "front_gui_light": False,
        "visible_box": [1, 1, 0], "variable_placeholders": "", "variable_placeholder_buttons": [],
        "unhandled_root_fields": {},
        "resolution": {"width": ATLAS, "height": ATLAS},
        "elements": elements,
        "outliner": [e["uuid"] for e in elements],
        "textures": [{
            "path": "", "name": name + ".png", "folder": tex_folder, "namespace": "voltaic",
            "id": "0", "group": "", "width": ATLAS, "height": ATLAS, "uv_width": ATLAS, "uv_height": ATLAS,
            "particle": True, "use_as_default": False, "layers_enabled": False, "sync_to_project": "",
            "render_mode": "default", "render_sides": "auto", "frame_time": 1, "frame_order_type": "loop",
            "frame_order": "", "frame_interpolate": False, "visible": True, "internal": True, "saved": True,
            "uuid": str(uuid.uuid5(ns, "texture")),
            "relative_path": f"../mod/src/main/resources/assets/voltaic/textures/{tex_folder}/{name}.png",
            "source": src,
        }],
        "display": display or {},
    }


BLOCK_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
}
CONNECTOR_DISPLAY = dict(BLOCK_DISPLAY, gui={"rotation": [30, 225, 0], "translation": [0, 2, 0], "scale": [0.9, 0.9, 0.9]})
LAMP_DISPLAY = dict(BLOCK_DISPLAY, gui={"rotation": [30, 225, 0], "translation": [0, -1.5, 0], "scale": [0.8, 0.8, 0.8]})
SPOOL_DISPLAY = {
    "gui": {"rotation": [25, -40, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
    "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
    "head": {"rotation": [0, 90, 0], "translation": [0, 5, 0], "scale": [0.8, 0.8, 0.8]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.45, 0.45, 0.45]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.45, 0.45, 0.45]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 1, 0], "scale": [0.5, 0.5, 0.5]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 1, 0], "scale": [0.5, 0.5, 0.5]},
}


def emit(name, kind, els, mats, display, render_type=None):
    img = bake(els, mats)
    folder = "block" if kind == "block" else "item"
    tdir = os.path.join(ASSETS, "textures", folder)
    mdir = os.path.join(ASSETS, "models", folder)
    os.makedirs(tdir, exist_ok=True)
    os.makedirs(mdir, exist_ok=True)
    img.save(os.path.join(tdir, name + ".png"))
    with open(os.path.join(mdir, name + ".json"), "w") as f:
        json.dump(model_json(els, f"voltaic:{folder}/{name}", display, render_type), f, indent=2)
        f.write("\n")
    with open(os.path.join(ROOT, "art", name + ".bbmodel"), "w") as f:
        json.dump(bbmodel(name, els, img, folder, display), f)
    print("wrote", name)


def main():
    random.seed(1)
    els, mats = wire_connector()
    emit("wire_connector", "block", els, mats, CONNECTOR_DISPLAY)
    for k in ("light", "medium", "heavy"):
        els, mats = spool(k)
        emit(f"copper_wire_{k}", "item", els, mats, SPOOL_DISPLAY)
    for on in (False, True):
        els, mats = lamp(on)
        emit("incandescent_lamp" + ("_on" if on else ""), "block", els, mats, LAMP_DISPLAY,
             "minecraft:translucent")


if __name__ == "__main__":
    main()
