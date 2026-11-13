#!/usr/bin/env python3
"""Generates the switchgear art group: knife switch (+ blade partial), fuse box
(+ blown variant) and the fuse item.

Outputs, relative to the repo root:
  art/<name>.bbmodel                                     Blockbench sources
  mod/src/main/resources/assets/voltaic/models/...       exported Java models
  mod/src/main/resources/assets/voltaic/textures/...     16 px textures

The models are kept as data here so they can be regenerated deterministically;
the .bbmodel files open and edit normally in Blockbench (Java Block/Item).

Run: python3 art/tools/switchgear/gen_switchgear.py
"""
import base64
import io
import json
import os
import random
import uuid

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
ASSETS = os.path.join(ROOT, "mod/src/main/resources/assets/voltaic")
NS = "voltaic"


# --------------------------------------------------------------------------
# Texture helpers
# --------------------------------------------------------------------------

def hx(c):
    c = c.lstrip("#")
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def shade(c, d):
    return tuple(max(0, min(255, v + d)) for v in c[:3]) + (c[3],)


def mix(a, b, t):
    return tuple(int(round(a[i] * (1 - t) + b[i] * t)) for i in range(4))


class Tex:
    def __init__(self, name, folder="block", seed=0):
        self.name = name
        self.folder = folder
        self.img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        self.px = self.img.load()
        self.rng = random.Random(f"{name}:{seed}")

    def fill(self, x0, y0, x1, y1, c, noise=0):
        for y in range(y0, y1):
            for x in range(x0, x1):
                d = self.rng.randint(-noise, noise) if noise else 0
                self.px[x, y] = shade(c, d)

    def set(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.px[x, y] = c

    def get(self, x, y):
        return self.px[x, y]

    def hline(self, x0, x1, y, c):
        for x in range(x0, x1):
            self.set(x, y, c)

    def vline(self, x, y0, y1, c):
        for y in range(y0, y1):
            self.set(x, y, c)

    def bevel(self, x0, y0, x1, y1, hi, lo):
        """Light top/left, dark bottom/right edge of a rectangle (exclusive end)."""
        self.hline(x0, x1, y0, hi)
        self.vline(x0, y0, y1, hi)
        self.hline(x0, x1, y1 - 1, lo)
        self.vline(x1 - 1, y0, y1, lo)
        self.set(x1 - 1, y0, mix(hi, lo, .5))
        self.set(x0, y1 - 1, mix(hi, lo, .5))

    def rivet(self, x, y, base):
        self.set(x, y, shade(base, 38))
        self.set(x + 1, y, shade(base, 5))
        self.set(x, y + 1, shade(base, 5))
        self.set(x + 1, y + 1, shade(base, -18))

    @property
    def ref(self):
        return f"{NS}:{self.folder}/{self.name}"

    def save(self):
        d = os.path.join(ASSETS, "textures", self.folder)
        os.makedirs(d, exist_ok=True)
        self.img.save(os.path.join(d, self.name + ".png"))

    def b64(self):
        buf = io.BytesIO()
        self.img.save(buf, "PNG")
        return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()


# Palette (early industrial: green enamel cast iron, copper, brass, porcelain, slate)
SLATE = hx("3c4249")
COPPER = hx("b8693d")
BRASS = hx("c49a45")
PORCELAIN = hx("e6e1d4")
FIBRE = hx("5b3823")
IRON_GREEN = hx("33503c")
IRON_DARK = hx("1f2a24")
BOARD = hx("2a2826")       # black asbestos / slate panel behind the fuse
ENAMEL = hx("e9e2c8")
ENAMEL_BLUE = hx("23406e")
ENAMEL_RED = hx("a8302a")
FUSE_TUBE = hx("c9b07a")   # vulcanised-fibre cartridge body


def tex_slate():
    t = Tex("knife_switch_slate")
    t.fill(0, 0, 16, 16, SLATE, 4)
    # faint veining
    for x, y in [(4, 4), (5, 5), (6, 5), (7, 6), (10, 9), (11, 9), (12, 10), (3, 11), (4, 11)]:
        t.set(x, y, shade(SLATE, 9))
    # countersunk mounting screws (brass) near the corners of the 12 px top
    for x, y in [(3, 1), (12, 1), (3, 14), (12, 14)]:
        t.set(x, y, shade(BRASS, -10))
    # polished chamfer along the long edges of the 12 px wide top (cols 2 and 13)
    t.vline(2, 0, 16, shade(SLATE, 14))
    t.vline(13, 0, 16, shade(SLATE, -10))
    # rows 0-1 of cols 0,1,14,15 unused; side strips use cols 0-1 / 14-15 rotated
    for x in (0, 1, 14, 15):
        for y in range(16):
            t.set(x, y, shade(SLATE, (-6 if x in (1, 14) else 6) + t.rng.randint(-3, 3)))
    return t


def tex_metal(name, base, hi_amt=40, lo_amt=-38, folder="block"):
    t = Tex(name, folder)
    t.fill(0, 0, 16, 16, base, 5)
    # diagonal polish streaks
    for i in range(16):
        t.set(i, (i + 3) % 16, shade(base, hi_amt // 2))
        t.set(i, (i + 11) % 16, shade(base, hi_amt // 3))
    for y in range(16):
        for x in range(16):
            if (x + y) % 7 == 0 and t.rng.random() < .5:
                t.set(x, y, shade(base, lo_amt // 3))
    return t


def tex_copper():
    t = tex_metal("knife_switch_copper", COPPER)
    # rows 0-1 lighter: top faces of thin parts
    for x in range(16):
        t.set(x, 0, shade(COPPER, 28))
    return t


def tex_handle():
    """Porcelain handle + fibre crossbar atlas for the blade partial."""
    t = Tex("knife_switch_handle")
    # porcelain: cols 0..8
    t.fill(0, 0, 8, 16, PORCELAIN, 3)
    for y in range(16):
        t.set(0, y, shade(PORCELAIN, -20))
        t.set(1, y, shade(PORCELAIN, 12))
        t.set(6, y, shade(PORCELAIN, -18))
        t.set(7, y, shade(PORCELAIN, -32))
    # glossy knob top region 0..4, 0..4
    t.set(1, 1, (255, 255, 255, 255)); t.set(2, 1, shade(PORCELAIN, 20))
    # brass terminal screw: cols 4..8 rows 12..16 (top = 4x4 head, sides = rows 12..13)
    t.fill(4, 12, 8, 16, BRASS, 4)
    t.hline(4, 8, 12, shade(BRASS, 30))
    t.set(5, 14, shade(BRASS, -45)); t.set(6, 14, shade(BRASS, -45))   # screw slot
    t.set(5, 13, shade(BRASS, 40)); t.vline(7, 12, 16, shade(BRASS, -28))
    # fibre: cols 8..16
    t.fill(8, 0, 16, 16, FIBRE, 4)
    for x in range(8, 16):
        t.set(x, 0, shade(FIBRE, 22))
        t.set(x, 15, shade(FIBRE, -18))
    for x, y in [(10, 4), (13, 9), (11, 12), (14, 3)]:
        t.set(x, y, shade(FIBRE, 14))
    return t


def tex_iron_side(name, body=IRON_GREEN, knockout=False):
    """Cast iron box side: enamel green with a cast border and corner bolts."""
    t = Tex(name)
    t.fill(0, 0, 16, 16, body, 3)
    t.bevel(0, 0, 16, 16, shade(body, 18), shade(body, -26))
    t.bevel(1, 1, 15, 15, shade(body, -14), shade(body, 10))
    for x, y in [(2, 2), (12, 2), (2, 12), (12, 12)]:
        t.rivet(x, y, body)
    # light wear on the enamel
    for x, y in [(5, 9), (9, 4), (10, 11)]:
        t.set(x, y, shade(body, -12))
    for x, y in [(7, 7), (11, 6)]:
        t.set(x, y, shade(body, 9))
    if knockout:
        # conduit knockout: a ring in the middle
        ring = [(6, 5), (7, 5), (8, 5), (9, 5), (5, 6), (10, 6), (5, 7), (10, 7), (5, 8), (10, 8),
                (5, 9), (10, 9), (6, 10), (7, 10), (8, 10), (9, 10)]
        for x, y in ring:
            t.set(x, y, shade(body, -22))
        t.fill(6, 6, 10, 10, shade(body, 6), 2)
        t.set(6, 6, shade(body, 20))
        t.set(9, 9, shade(body, -12))
    return t


def tex_fuse_box_door():
    t = Tex("fuse_box_door")
    body = shade(IRON_GREEN, 6)
    t.fill(0, 0, 16, 16, body, 3)
    # door spans x 1..15 / y 1..15 of the block -> cols 1..15, rows 1..15 (north face mirrors u)
    t.bevel(1, 1, 15, 15, shade(body, 22), shade(body, -28))
    # inner moulding around the window (window: block x 4..12 -> cols 4..12, y 5..12 -> rows 4..11)
    t.bevel(3, 3, 13, 12, shade(body, -18), shade(body, 14))
    # paint drips/wear
    for x, y in [(2, 13), (13, 6), (11, 13)]:
        t.set(x, y, shade(body, -12))
    return t


def tex_fuse_box_front(blown=False):
    t = Tex("fuse_box_front_blown" if blown else "fuse_box_front")
    # rim (visible as a 1 px frame around the door) is cast iron
    t.fill(0, 0, 16, 16, shade(IRON_GREEN, -6), 3)
    # backplate inside the window: black slate panel with two mounting screws
    t.fill(1, 1, 15, 15, BOARD, 3)
    # window region (cols 4..12, rows 4..11): show a little bevel shadow from the door
    t.hline(4, 12, 4, shade(BOARD, -12))
    t.vline(11, 4, 11, shade(BOARD, -10))
    t.set(5, 5, shade(BRASS, -20)); t.set(10, 10, shade(BRASS, -20))
    # a white chalk/enamel rating strip above the fuse (rows 5..6 cols 6..10)
    t.hline(6, 10, 5, shade(ENAMEL, -40))
    if blown:
        soot = hx("0f0e0d")
        for (x, y, a) in [(7, 7, .9), (8, 7, .9), (6, 6, .6), (9, 6, .6), (7, 6, .8), (8, 6, .8),
                          (6, 8, .5), (9, 8, .7), (7, 9, .4), (10, 7, .5), (5, 7, .4), (8, 5, .5),
                          (7, 5, .35), (9, 9, .35)]:
            t.set(x, y, mix(t.get(x, y), soot, a))
    return t


def tex_fuse_box_parts():
    """Label, hinge, latch atlas."""
    t = Tex("fuse_box_parts")
    # enamel label: cols 0..8, rows 0..3 = the 8x3 face. Blue header band with
    # cream lettering, cream body with dark "text", red rating mark.
    t.fill(0, 0, 8, 1, ENAMEL_BLUE, 2)
    for x in (2, 3, 5):
        t.set(x, 0, shade(ENAMEL, -25))
    t.fill(0, 1, 8, 3, ENAMEL, 2)
    for x in (1, 2, 4):
        t.set(x, 1, shade(ENAMEL, -38))
    t.set(5, 2, ENAMEL_RED); t.set(6, 2, ENAMEL_RED)
    t.set(1, 2, shade(ENAMEL, -30)); t.set(2, 2, shade(ENAMEL, -30))
    for y in range(3):
        t.set(0, y, shade(t.get(0, y), -35)); t.set(7, y, shade(t.get(7, y), -35))
    # label edge (row 3)
    t.fill(0, 3, 8, 4, shade(ENAMEL, -45), 2)
    # brass latch / handle: cols 8..16 rows 0..8
    t.fill(8, 0, 16, 8, BRASS, 5)
    t.hline(8, 16, 0, shade(BRASS, 40))
    t.vline(8, 0, 8, shade(BRASS, 25))
    t.vline(15, 0, 8, shade(BRASS, -35))
    t.hline(8, 16, 7, shade(BRASS, -35))
    # hinge knuckles: dark iron cols 0..8 rows 8..16
    t.fill(0, 8, 8, 16, IRON_DARK, 4)
    t.hline(0, 8, 8, shade(IRON_DARK, 25))
    t.hline(0, 8, 11, shade(IRON_DARK, -12))
    t.hline(0, 8, 12, shade(IRON_DARK, 18))
    t.hline(0, 8, 15, shade(IRON_DARK, -12))
    # fuse clips (brass, darker): cols 8..16 rows 8..16
    t.fill(8, 8, 16, 16, shade(BRASS, -25), 4)
    t.hline(8, 16, 8, shade(BRASS, 15))
    return t


def tex_fuse_cartridge(name, folder="block", blown=False):
    """Cartridge fuse atlas.
    rows 0..4  : tube body (side, wraps)   cols 0..8 (8 long)
    rows 4..6  : tube end caps area
    cols 8..16 : brass ferrules
    """
    t = Tex(name, folder)
    tube = FUSE_TUBE
    t.fill(0, 0, 8, 6, tube, 3)
    # highlight / shadow down the tube length (rows 0 lit, row 3 dark)
    t.hline(0, 8, 0, shade(tube, 18))
    t.hline(0, 8, 3, shade(tube, -22))
    # printed red rating band in the middle + maker text dots
    t.vline(3, 0, 4, ENAMEL_RED)
    t.vline(4, 0, 4, shade(ENAMEL_RED, -15))
    t.set(1, 1, shade(tube, -16)); t.set(6, 2, shade(tube, -16)); t.set(6, 1, shade(tube, -16))
    # ferrules
    t.fill(8, 0, 16, 8, BRASS, 5)
    t.hline(8, 16, 0, shade(BRASS, 45))
    t.hline(8, 16, 1, shade(BRASS, 20))
    t.hline(8, 16, 5, shade(BRASS, -25))
    t.hline(8, 16, 6, shade(BRASS, -38))
    t.vline(8, 0, 8, shade(BRASS, -30))   # crimp groove
    # ferrule end face (cols 8..12 rows 8..12): brass disc with centre rivet
    t.fill(8, 8, 12, 12, shade(BRASS, -5), 3)
    t.bevel(8, 8, 12, 12, shade(BRASS, 30), shade(BRASS, -35))
    t.set(9, 9, shade(BRASS, 50))
    # large ferrule end (item, 12..16 / 8..12)
    t.fill(12, 8, 16, 12, shade(BRASS, -5), 3)
    t.bevel(12, 8, 16, 12, shade(BRASS, 30), shade(BRASS, -35))
    t.set(13, 9, shade(BRASS, 50)); t.set(14, 10, shade(BRASS, -45))
    if blown:
        soot = hx("141210")
        burn = hx("3a2a1a")
        for y in range(0, 6):
            for x in range(0, 8):
                d = abs(x - 3.5)
                a = max(0.0, 1 - d / 4.5) * .95
                t.set(x, y, mix(t.get(x, y), burn if d > 1.6 else soot, a))
        # ruptured centre: hole showing blown element
        t.set(3, 1, hx("ff9a3a")); t.set(4, 2, hx("6b3b1e")); t.set(3, 2, hx("0a0908"))
        # tarnished ferrules near the tube
        for y in range(0, 8):
            t.set(8, y, mix(t.get(8, y), soot, .6))
            t.set(9, y, mix(t.get(9, y), soot, .35))
    return t


def tex_fuse_item():
    return tex_fuse_cartridge("fuse", folder="item")


# --------------------------------------------------------------------------
# Model helpers
# --------------------------------------------------------------------------

FACES = ("north", "east", "south", "west", "up", "down")


def auto_uv(face, f, t):
    x1, y1, z1 = f
    x2, y2, z2 = t
    return {
        "north": [16 - x2, 16 - y2, 16 - x1, 16 - y1],
        "south": [x1, 16 - y2, x2, 16 - y1],
        "east": [16 - z2, 16 - y2, 16 - z1, 16 - y1],
        "west": [z1, 16 - y2, z2, 16 - y1],
        "up": [x1, z1, x2, z2],
        "down": [x1, 16 - z2, x2, 16 - z1],
    }[face]


def el(name, f, t, tex, uv=None, skip=(), cull=None, rot=None, frot=None):
    """uv: dict face -> [u1,v1,u2,v2] overrides, or a callable(face)->uv.
    cull: dict face -> cullface. rot: (axis, angle, origin). frot: face -> rotation."""
    faces = {}
    for fc in FACES:
        if fc in skip:
            continue
        if isinstance(tex, dict):
            tx = tex.get(fc, tex.get("*"))
        else:
            tx = tex
        u = None
        if callable(uv):
            u = uv(fc)
        elif uv:
            u = uv.get(fc)
        if u is None:
            u = auto_uv(fc, f, t)
        face = {"uv": [round(v, 4) for v in u], "texture": "#" + tx}
        if cull and fc in cull:
            face["cullface"] = cull[fc]
        if frot and fc in frot:
            face["rotation"] = frot[fc]
        faces[fc] = face
    e = {"name": name, "from": list(f), "to": list(t), "faces": faces}
    if rot:
        e["rotation"] = {"angle": rot[1], "axis": rot[0], "origin": list(rot[2])}
    return e


def box_uv(u0, v0, w, h):
    """uv callable: every face maps to the same rect (for tiny parts)."""
    return lambda fc: [u0, v0, u0 + w, v0 + h]


DISPLAY_ITEM_SMALL = {
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.6, 0.6, 0.6]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.6, 0.6, 0.6]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.7, 0.7, 0.7]},
    "firstperson_lefthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.7, 0.7, 0.7]},
    "ground": {"translation": [0, 2, 0], "scale": [0.6, 0.6, 0.6]},
    "gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [1.1, 1.1, 1.1]},
    "head": {"translation": [0, 13, 0], "scale": [1, 1, 1]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, -3], "scale": [1, 1, 1]},
}


def java_model(textures, elements, parent=None, display=None, ao=True):
    m = {}
    if parent:
        m["parent"] = parent
    if not ao:
        m["ambientocclusion"] = False
    m["textures"] = textures
    if elements is not None:
        m["elements"] = elements
    if display:
        m["display"] = display
    return m


def write_json(rel, obj):
    p = os.path.join(ASSETS, "models", rel + ".json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as fh:
        json.dump(obj, fh, indent="\t")
        fh.write("\n")


def bbmodel(name, groups, texlist, parent="", display=None, model_format="java_block"):
    """groups: list of (group_name, origin, elements). texlist: list of (key, Tex).
    Builds a Blockbench 4.x project. Texture keys map to texture indices."""
    keymap = {}
    btex = []
    particle = dict(texlist).get("particle")
    for key, t in texlist:
        if key == "particle":
            continue
        i = len(btex)
        keymap[key] = i
        btex.append({
            "path": "", "name": t.name + ".png", "folder": t.folder, "namespace": NS,
            "id": key, "group": "", "width": 16, "height": 16, "uv_width": 16, "uv_height": 16,
            "particle": t is particle and all(b["particle"] is False for b in btex), "use_as_default": False, "layers_enabled": False,
            "sync_to_project": "", "render_mode": "default", "render_sides": "auto",
            "frame_time": 1, "frame_order_type": "loop", "frame_order": "", "frame_interpolate": False,
            "visible": True, "internal": True, "saved": True,
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"{name}/tex/{key}")),
            "relative_path": f"../mod/src/main/resources/assets/voltaic/textures/{t.folder}/{t.name}.png",
            "source": t.b64(),
        })
    elements, outliner = [], []
    for gname, gorigin, els in groups:
        children = []
        for e in els:
            uid = str(uuid.uuid5(uuid.NAMESPACE_URL, f"{name}/{gname}/{e['name']}/{e['from']}"))
            faces = {}
            for fc in FACES:
                if fc in e["faces"]:
                    src = e["faces"][fc]
                    face = {"uv": src["uv"], "texture": keymap[src["texture"][1:]]}
                    if "cullface" in src:
                        face["cullface"] = src["cullface"]
                    if "rotation" in src:
                        face["rotation"] = src["rotation"]
                else:
                    face = {"uv": [0, 0, 0, 0], "texture": None}
                faces[fc] = face
            be = {
                "name": e["name"], "box_uv": False, "rescale": False, "locked": False,
                "light_emission": 0, "render_order": "default", "allow_mirror_modeling": True,
                "from": e["from"], "to": e["to"], "autouv": 0, "color": len(elements) % 8,
                "origin": e.get("rotation", {}).get("origin", [8, 8, 8]),
                "faces": faces, "type": "cube", "uuid": uid,
            }
            if "rotation" in e:
                r = [0, 0, 0]
                r["xyz".index(e["rotation"]["axis"])] = e["rotation"]["angle"]
                be["rotation"] = r
            elements.append(be)
            children.append(uid)
        outliner.append({
            "name": gname, "origin": list(gorigin), "color": 0,
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"{name}/group/{gname}")),
            "export": True, "mirror_uv": False, "isOpen": True, "locked": False,
            "visibility": True, "autouv": 0, "children": children,
        })
    proj = {
        "meta": {"format_version": "4.10", "model_format": model_format, "box_uv": False},
        "name": name, "parent": parent or "", "ambientocclusion": True, "front_gui_light": False,
        "visible_box": [1, 1, 0], "variable_placeholders": "", "variable_placeholder_buttons": [],
        "timeline_setups": [], "unhandled_root_fields": {},
        "resolution": {"width": 16, "height": 16},
        "elements": elements, "outliner": outliner, "textures": btex,
    }
    if display:
        proj["display"] = display
    p = os.path.join(ROOT, "art", name + ".bbmodel")
    with open(p, "w") as fh:
        json.dump(proj, fh, indent="\t")
        fh.write("\n")


# --------------------------------------------------------------------------
# Knife switch
# --------------------------------------------------------------------------
# Footprint 12 x 16 on the floor, facing north. Double-pole switch: the jaws sit
# at the north end, the hinges at the south end. The blade partial is modelled
# closed (lying in the jaws) and pivots about the hinge pin:
#   pivot = (8, 4.5, 13.5), axis X. Opening = rotating so the north end lifts.

KS_PIVOT = (8, 4.5, 13.5)
POLES = (4.5, 10.5)   # x of the left edge of each 1 px blade -> blades at x 4.5..5.5 / 10.5..11.5


def knife_switch_static():
    els = []
    s = "slate"
    side_u = {  # 2 px tall slate sides -> use the edge columns, rotated 90
        "north": [14, 2, 16, 14], "south": [0, 2, 2, 14],
        "east": [14, 0, 16, 16], "west": [0, 0, 2, 16],
    }
    els.append(el("slate_base", (2, 0, 0), (14, 2, 16), s,
                  uv={**side_u, "up": [2, 0, 14, 16], "down": [2, 0, 14, 16]},
                  frot={"north": 90, "south": 90, "east": 90, "west": 90},
                  cull={"down": "down"}))
    for i, bx in enumerate(POLES):
        c = "copper"
        x0 = bx - 1.5  # 4 px wide footprint per pole, centred on the blade
        # jaw: base plate, two spring cheeks with a 1 px slot for the blade
        els.append(el(f"jaw_plate_{i}", (x0, 2, 1), (x0 + 4, 2.5, 5), c))
        els.append(el(f"jaw_cheek_l_{i}", (bx - 1, 2.5, 2), (bx, 6, 4), c))
        els.append(el(f"jaw_cheek_r_{i}", (bx + 1, 2.5, 2), (bx + 2, 6, 4), c))
        # hinge: base plate, two cheeks around the pin
        els.append(el(f"hinge_plate_{i}", (x0, 2, 11), (x0 + 4, 2.5, 15.5), c))
        els.append(el(f"hinge_cheek_l_{i}", (bx - 1, 2.5, 12.5), (bx, 5.5, 14.5), c))
        els.append(el(f"hinge_cheek_r_{i}", (bx + 1, 2.5, 12.5), (bx + 2, 5.5, 14.5), c))
        # brass terminal screws just outside the plates, one at each end
        scr = lambda fc: [4, 13, 8, 16] if fc == "up" else [4, 12, 6, 13]
        els.append(el(f"terminal_n_{i}", (bx - 0.5, 2, 0), (bx + 1.5, 3, 1), "fittings", uv=scr, skip=("down",)))
        els.append(el(f"terminal_s_{i}", (bx - 0.5, 2, 15.5), (bx + 1.5, 3, 16), "fittings", uv=scr, skip=("down",)))
    return els


def knife_switch_blade():
    els = []
    for i, bx in enumerate(POLES):
        # blade: 1 px thick copper strap, 3 px tall, from the hinge pin to past the jaws
        els.append(el(f"blade_{i}", (bx, 3, 2), (bx + 1, 5.5, 14), "copper",
                      uv={"up": [bx, 2, bx + 1, 14], "down": [bx, 2, bx + 1, 14]}))
        # hinge pin boss
        els.append(el(f"pin_{i}", (bx - 1.25, 4, 13), (bx + 2.25, 5, 14), "copper",
                      uv=lambda fc: [12, 12, 13, 13] if fc in ("east", "west") else [12, 12, 15.5, 13]))
    # fibre crossbar tying the two blades together near the free end
    els.append(el("crossbar", (4, 5.5, 4), (12, 6.5, 6), "handle",
                  uv=lambda fc: {"north": [8, 0, 16, 1], "south": [8, 0, 16, 1],
                                 "up": [8, 2, 16, 4], "down": [8, 12, 16, 14],
                                 "east": [8, 0, 10, 1], "west": [8, 0, 10, 1]}[fc]))
    # porcelain handle: stem and knob
    els.append(el("handle_stem", (7, 6.5, 4.25), (9, 9, 5.75), "handle",
                  uv=lambda fc: [1, 4, 3, 6.5] if fc not in ("up", "down") else [1, 4, 3, 5.5]))
    els.append(el("handle_knob", (6.5, 9, 3.5), (9.5, 11, 6.5), "handle",
                  uv=lambda fc: [0, 0, 3, 3] if fc in ("up", "down") else [1, 0, 4, 2]))
    return els


# --------------------------------------------------------------------------
# Fuse box
# --------------------------------------------------------------------------
# Full block. Cast iron body z 3..16, a proud door z 1..3 with an inspection
# window (x 4..12, y 5..12). Behind the window, on a black panel, a cartridge
# fuse sits in brass clips. Hinges on the west (block x 0) edge, brass latch on
# the east edge, enamel label below the window.

def fuse_box_elements():
    els = []
    side = "side"
    els.append(el("body", (0, 0, 3), (16, 16, 16), {"*": side, "north": "front", "up": "top", "down": "top"},
                  cull={"south": "south", "east": "east", "west": "west", "up": "up", "down": "down"}))
    d = "door"
    # door frame around the window (x 4..12, y 5..12)
    els.append(el("door_bottom", (1, 1, 1), (15, 5, 3), d))
    els.append(el("door_top", (1, 12, 1), (15, 15, 3), d))
    els.append(el("door_left", (1, 5, 1), (4, 12, 3), d))
    els.append(el("door_right", (12, 5, 1), (15, 12, 3), d))
    p = "parts"
    # hinges (west edge, block x ~0..1)
    for hn, y0 in (("lower", 2.5), ("upper", 10.5)):
        els.append(el(f"hinge_{hn}", (0.25, y0, 1.25), (1.25, y0 + 3, 2.75), p,
                      uv=lambda fc: [0, 8, 1, 11] if fc not in ("up", "down") else [0, 8, 1, 9.5]))
    # latch handle (east edge, mirrored on the north face: block x 13 is near the left of the face texture)
    els.append(el("latch_base", (12.75, 7, 0.5), (14.25, 10, 1), p, skip=("south",),
                  uv=lambda fc: [8, 0, 9.5, 3] if fc in ("north", "south") else [8, 0, 9, 3]))
    els.append(el("latch_grip", (13, 7.5, -0.5), (14, 9.5, 0.5), p,
                  uv=lambda fc: [9, 1, 10, 3] if fc in ("north", "south", "east", "west") else [9, 1, 10, 2]))
    # enamel label
    els.append(el("label", (4, 1.5, 0.5), (12, 4.5, 1), p, skip=("south",),
                  uv=lambda fc: {"north": [0, 0, 8, 3], "up": [0, 3, 8, 3.5],
                                 "down": [0, 3, 8, 3.5]}.get(fc, [0, 3, 0.5, 4])))
    # fuse clips on the backplate
    for cn, x0 in (("w", 4.5), ("e", 10.5)):
        els.append(el(f"clip_{cn}", (x0, 6.5, 2), (x0 + 1, 10.5, 3), p,
                      uv=lambda fc: [8, 8, 9, 12] if fc not in ("up", "down") else [8, 8, 9, 9]))
    # cartridge fuse: tube + two ferrules, axis along X
    f = "fuse"
    tube = lambda fc: {"north": [1, 0.5, 6, 2.5], "south": [1, 2, 6, 4],
                       "up": [1, 0, 6, 1.5], "down": [1, 2.5, 6, 4]}.get(fc, [0, 4, 2, 6])
    els.append(el("fuse_tube", (5.5, 7.5, 1.25), (10.5, 9.5, 2.75), f, uv=tube, skip=("east", "west")))
    fer = lambda fc: [8, 8, 10.5, 10.5] if fc in ("east", "west") else [8, 0, 9.5, 2.5]
    els.append(el("ferrule_w", (4.25, 7.25, 1), (5.5, 9.75, 3), f, uv=fer, skip=("south",)))
    els.append(el("ferrule_e", (10.5, 7.25, 1), (11.75, 9.75, 3), f, uv=fer, skip=("south",)))
    return els


# --------------------------------------------------------------------------
# Fuse item (3D cartridge)
# --------------------------------------------------------------------------

def fuse_item_elements():
    f = "fuse"
    tube = lambda fc: [0, 0, 8, 4] if fc in ("north", "south", "up", "down") else [0, 4, 3, 6]
    fer = lambda fc: [12, 8, 16, 12] if fc in ("east", "west") else [8, 0, 10, 7]
    return [
        el("tube", (4, 6.5, 6.5), (12, 9.5, 9.5), f, uv=tube, skip=("east", "west")),
        el("ferrule_w", (2, 6, 6), (4, 10, 10), f, uv=fer),
        el("ferrule_e", (12, 6, 6), (14, 10, 10), f, uv=fer),
        # small contact rivets on the ends
        el("cap_w", (1.5, 7.5, 7.5), (2, 8.5, 8.5), f, uv=lambda fc: [9, 9, 10, 10]),
        el("cap_e", (14, 7.5, 7.5), (14.5, 8.5, 8.5), f, uv=lambda fc: [9, 9, 10, 10]),
    ]


def main():
    # ---------------- textures
    slate, copper, handle = tex_slate(), tex_copper(), tex_handle()
    side, top = tex_iron_side("fuse_box_side"), tex_iron_side("fuse_box_top", knockout=True)
    door, front, front_b = tex_fuse_box_door(), tex_fuse_box_front(), tex_fuse_box_front(blown=True)
    parts = tex_fuse_box_parts()
    cart, cart_b = tex_fuse_cartridge("fuse_cartridge"), tex_fuse_cartridge("fuse_cartridge_blown", blown=True)
    item = tex_fuse_item()
    for t in (slate, copper, handle, side, top, door, front, front_b, parts, cart, cart_b, item):
        t.save()

    # ---------------- knife switch
    ks_static = knife_switch_static()
    ks_tex = {"particle": slate.ref, "slate": slate.ref, "copper": copper.ref, "fittings": handle.ref}
    write_json("block/knife_switch", java_model(ks_tex, ks_static, parent="block/block"))
    blade = knife_switch_blade()
    write_json("block/knife_switch/blade",
               java_model({"particle": copper.ref, "copper": copper.ref, "handle": handle.ref}, blade))
    bbmodel("knife_switch", [("base", (8, 0, 8), ks_static)],
            [("particle", slate), ("slate", slate), ("copper", copper), ("fittings", handle)],
            parent="block/block")
    bbmodel("knife_switch_blade", [("blade", KS_PIVOT, blade)],
            [("particle", copper), ("copper", copper), ("handle", handle)])

    # ---------------- fuse box (+ blown child model)
    fb = fuse_box_elements()
    fb_tex = {"particle": side.ref, "side": side.ref, "top": top.ref, "front": front.ref,
              "door": door.ref, "parts": parts.ref, "fuse": cart.ref}
    write_json("block/fuse_box", java_model(fb_tex, fb, parent="block/block"))
    write_json("block/fuse_box_blown", {"parent": f"{NS}:block/fuse_box",
                                        "textures": {"front": front_b.ref, "fuse": cart_b.ref}})
    fb_list = [("particle", side), ("side", side), ("top", top), ("front", front), ("door", door),
               ("parts", parts), ("fuse", cart)]
    bbmodel("fuse_box", [("fuse_box", (8, 8, 8), fb)], fb_list, parent="block/block")
    fbb_list = [(k, {"front": front_b, "fuse": cart_b}.get(k, t)) for k, t in fb_list]
    bbmodel("fuse_box_blown", [("fuse_box", (8, 8, 8), fb)], fbb_list, parent="block/block")

    # ---------------- fuse item
    fi = fuse_item_elements()
    write_json("item/fuse", java_model({"particle": item.ref, "fuse": item.ref}, fi,
                                       display=DISPLAY_ITEM_SMALL))
    bbmodel("fuse", [("fuse", (8, 8, 8), fi)], [("particle", item), ("fuse", item)],
            display=DISPLAY_ITEM_SMALL, model_format="java_block")
    print("ok")


if __name__ == "__main__":
    main()
