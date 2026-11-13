#!/usr/bin/env python3
"""Generates the art/instruments models (ammeter, voltmeter, gauge needle, multimeter).

Writes Java block/item model JSON, 16 px textures, and Blockbench .bbmodel sources
(textures embedded) so the models can be opened and edited in Blockbench.

Run from the repo root:  python3 art/tools/gen_instruments.py
"""
import base64, io, json, math, os, random, uuid

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "mod/src/main/resources/assets/voltaic")
ART = os.path.join(ROOT, "art")

# ----------------------------------------------------------------- palettes
BRASS = ["#4a2e12", "#6e4719", "#93632a", "#b98535", "#d6a645", "#ecc664", "#fbe39a"]
ENAMEL = ["#0d110f", "#131915", "#19211c", "#212b25", "#2b3730", "#3a483f"]
CREAM = {"base": "#ece2c2", "shade": "#d8cba4", "deep": "#c4b48a",
         "ink": "#2a1e14", "arc": "#5b4632", "red": "#a8322a"}
OAK = ["#5a3e22", "#6b4a29", "#7c5731", "#8d6439", "#9c7042", "#a97b4a"]
LEATHER = ["#2e1b0f", "#432816", "#5a3720", "#74492a", "#8b5a35"]


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def ramp(pal, t):
    t = max(0.0, min(0.999, t))
    return hexc(pal[int(t * len(pal))])


# ----------------------------------------------------------------- textures
def tex_brass(seed=1):
    """Polished brass, lit from the top left, with slight tarnish speckle."""
    rnd = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.78 - (u + v) / 30 * 0.42 + rnd.uniform(-0.07, 0.07)
            if rnd.random() < 0.05:
                t -= 0.18
            im.putpixel((u, v), ramp(BRASS, t))
    return im


def tex_enamel(seed=2):
    """Black enamel with a faint green cast, softly lit from above."""
    rnd = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.62 - v / 16 * 0.35 + rnd.uniform(-0.08, 0.08)
            if rnd.random() < 0.04:
                t += 0.2
            im.putpixel((u, v), ramp(ENAMEL, t))
    return im


def tex_needle():
    im = Image.new("RGBA", (16, 16), hexc("#141414"))
    for v in range(16):
        im.putpixel((7, v), hexc("#2e2e2e"))
        im.putpixel((8, v), hexc("#0a0a0a"))
    # a red tip region (v 0-3) used by the needle tip element
    for v in range(0, 4):
        for u in range(16):
            im.putpixel((u, v), hexc("#b1322a" if u % 2 else "#8e261f"))
    return im


A_GLYPH = [".#.", "#.#", "###", "#.#"]
V_GLYPH = ["#.#", "#.#", "#.#", ".#."]

# Hand-placed scale (front-view pixels): a thin arc over the pivot with end and centre ticks.
DIAL_ARC = [(6, 4), (7, 4), (8, 4), (9, 4), (5, 5), (10, 5), (4, 6), (11, 6)]
DIAL_TICKS = [(7, 5), (8, 5), (4, 7), (11, 7)]
DIAL_MINOR = [(5, 6), (10, 6)]


def disk_mask(cx, cy, rows):
    """rows: list of half-widths per row, top to bottom, centred at cx; returns
    set of (u, v) image pixels."""
    s = set()
    v0 = cy - len(rows) // 2
    for i, hw in enumerate(rows):
        for u in range(cx - hw, cx + hw):
            s.add((u, v0 + i))
    return s


DIAL_ROWS = [3, 4, 5, 5, 5, 5, 5, 5, 4, 3]  # 10 px round dial
CASE_ROWS = [4, 5, 6, 6, 6, 6, 6, 6, 6, 6, 5, 4]  # 12 px round case


def tex_dial(glyph, red=()):
    """Front-view dial, 16x16, dial centred on the needle pivot (8, 8)."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    mask = disk_mask(8, 8, DIAL_ROWS)
    for (u, v) in mask:
        c = CREAM["base"]
        # bezel shadow along the top and left inner rim
        if (u, v - 1) not in mask or (u - 1, v) not in mask:
            c = CREAM["shade"]
        if (u, v - 1) not in mask and (u - 1, v) not in mask:
            c = CREAM["deep"]
        im.putpixel((u, v), hexc(c))
    for px in DIAL_ARC:
        im.putpixel(px, hexc(CREAM["red"] if px in red else CREAM["arc"]))
    for px in DIAL_MINOR:
        im.putpixel(px, hexc(CREAM["red"] if px in red else "#9c8763"))
    for px in DIAL_TICKS:
        im.putpixel(px, hexc(CREAM["red"] if px in red else CREAM["ink"]))
    for j, row in enumerate(glyph):
        for i, ch in enumerate(row):
            if ch == "#":
                im.putpixel((7 + i, 9 + j), hexc(CREAM["ink"]))
    return im


def tex_oak(seed=5):
    """Varnished oak case with horizontal grain and brass corner caps."""
    rnd = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        grain = rnd.uniform(-0.1, 0.1)
        for u in range(16):
            t = 0.6 + grain * 0.8 + 0.06 * math.sin(u * 0.7 + v * 1.3) + rnd.uniform(-0.04, 0.04)
            if v % 4 == 3:
                t -= 0.14
            if rnd.random() < 0.03:
                t -= 0.15
            im.putpixel((u, v), ramp(OAK, t))
    return im


def tex_panel():
    """Bakelite front panel of the multimeter: knob scale marks and screws."""
    rnd = random.Random(7)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            t = 0.55 - v / 16 * 0.2 + rnd.uniform(-0.07, 0.07)
            im.putpixel((u, v), ramp(["#2a1b12", "#331f15", "#3d2619", "#472d1e", "#523524"], t))
    # range marks around the selector knob (knob centred at u=8, v=13)
    for (u, v) in [(5, 12), (10, 12)]:
        im.putpixel((u, v), hexc("#e8dcb8"))
    # corner screws
    for (u, v) in [(4, 4), (11, 4)]:
        im.putpixel((u, v), hexc(BRASS[4]))
    return im


def tex_parts():
    """Small parts atlas: leather (top half), red cap, black cap, cream."""
    rnd = random.Random(9)
    im = Image.new("RGBA", (16, 16))
    for v in range(16):
        for u in range(16):
            if v < 8:
                t = 0.55 + rnd.uniform(-0.12, 0.12) - (0.2 if v in (0, 7) else 0)
                im.putpixel((u, v), ramp(LEATHER, t))
            elif u < 8:
                im.putpixel((u, v), ramp(["#5e1612", "#7d1f18", "#9d2a20", "#bd3b2c"], 0.6 + rnd.uniform(-0.15, 0.15)))
            else:
                im.putpixel((u, v), ramp(["#0b0b0b", "#151515", "#1f1f1f", "#2b2b2b"], 0.5 + rnd.uniform(-0.15, 0.15)))
    return im


def tex_mm_dial():
    """Multimeter dial: 6 px cream dial with a static needle, front view."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    mask = disk_mask(8, 8, [2, 3, 3, 3, 3, 2])
    for (u, v) in mask:
        c = CREAM["shade"] if (u, v - 1) not in mask else CREAM["base"]
        im.putpixel((u, v), hexc(c))
    for (u, v) in [(5, 7), (6, 6), (7, 6), (10, 7)]:
        im.putpixel((u, v), hexc(CREAM["arc"]))
    for (u, v) in [(8, 7), (9, 6)]:  # needle leaning to the right
        im.putpixel((u, v), hexc(CREAM["ink"]))
    im.putpixel((8, 8), hexc(CREAM["ink"]))
    im.putpixel((7, 8), hexc(BRASS[3]))
    return im


# ----------------------------------------------------------------- geometry
DIRS = ["north", "east", "south", "west", "up", "down"]


def auto_uv(d, f, t):
    x1, y1, z1 = f
    x2, y2, z2 = t
    return {
        "north": [16 - x2, 16 - y2, 16 - x1, 16 - y1],
        "south": [x1, 16 - y2, x2, 16 - y1],
        "east": [16 - z2, 16 - y2, 16 - z1, 16 - y1],
        "west": [z1, 16 - y2, z2, 16 - y1],
        "up": [x1, z1, x2, z2],
        "down": [x1, 16 - z2, x2, 16 - z1],
    }[d]


def r4(a):
    return [round(x, 4) for x in a]


def cube(name, f, t, tex, faces=DIRS, uv=None, cull=None):
    """uv: optional dict dir -> uv rect (else auto, i.e. 1:1 projection)."""
    fs = {}
    for d in faces:
        face = {"uv": r4((uv or {}).get(d, auto_uv(d, f, t))), "texture": "#" + (tex[d] if isinstance(tex, dict) else tex)}
        if cull and d in cull:
            face["cullface"] = d
        fs[d] = face
    return {"name": name, "from": r4(f), "to": r4(t), "faces": fs}


def mask_rects(mask):
    """Greedy split of an image-space pixel mask into rectangles (u1,v1,u2,v2)."""
    rows = {}
    for (u, v) in mask:
        rows.setdefault(v, []).append(u)
    runs = []
    for v in sorted(rows):
        us = sorted(rows[v])
        start = prev = us[0]
        for u in us[1:] + [None]:
            if u is None or u != prev + 1:
                runs.append((start, v, prev + 1, v + 1))
                if u is not None:
                    start = u
            if u is not None:
                prev = u
    # merge vertically
    merged = []
    for r in runs:
        for i, m in enumerate(merged):
            if m[0] == r[0] and m[2] == r[2] and m[3] == r[1]:
                merged[i] = (m[0], m[1], m[2], r[3])
                break
        else:
            merged.append(r)
    return merged


def extrude(name, mask, z1, z2, tex, faces=DIRS, cull=None):
    """Extrude a front-view image mask (u right = model -x) between z1 and z2."""
    out = []
    for i, (u1, v1, u2, v2) in enumerate(mask_rects(mask)):
        f = [16 - u2, 16 - v2, z1]
        t = [16 - u1, 16 - v1, z2]
        # skip side faces that touch another cell of the same mask along their whole edge
        fs = []
        for d in faces:
            if d == "up" and all((u, v1 - 1) in mask for u in range(u1, u2)):
                continue
            if d == "down" and all((u, v2) in mask for u in range(u1, u2)):
                continue
            if d == "west" and all((u2, v) in mask for v in range(v1, v2)):
                continue  # west = -x = image right
            if d == "east" and all((u1 - 1, v) in mask for v in range(v1, v2)):
                continue
            fs.append(d)
        out.append(cube(f"{name}_{i}", f, t, tex, fs, cull=cull))
    return out


# ----------------------------------------------------------------- models
BLOCK_DISPLAY = {
    "gui": {"rotation": [20, 160, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, -3], "scale": [0.6, 0.6, 0.6]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [75, 225, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "thirdperson_lefthand": {"rotation": [75, 225, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 200, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 160, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
}

HELD_DISPLAY = {
    "gui": {"rotation": [20, 160, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [0, 180, 0], "translation": [0, 1, -1], "scale": [0.55, 0.55, 0.55]},
    "thirdperson_lefthand": {"rotation": [0, 180, 0], "translation": [0, 1, -1], "scale": [0.55, 0.55, 0.55]},
    "firstperson_righthand": {"rotation": [-10, 160, 0], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [-10, 200, 0], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
}


def panel_meter(dial_tex):
    case = disk_mask(8, 8, CASE_ROWS)
    dial = disk_mask(8, 8, DIAL_ROWS)
    ring = case - dial
    els = []
    els += extrude("case", case, 13, 16, "case", ["east", "west", "up", "down", "south"], cull=["south"])
    els += extrude("bezel", ring, 11.5, 13, "brass", ["north", "east", "west", "up", "down"])
    els += extrude("dial", dial, 12.5, 13, "dial", ["north"])
    for i, x in enumerate((4.5, 10)):
        els.append(cube(f"terminal_{i}", [x, 0.5, 13.75], [x + 1.5, 2, 15.25], "brass", ["north", "east", "west", "down", "south"]))
    # mounting lugs either side, screwed to the wall
    for i, x in enumerate((0.5, 14)):
        els.append(cube(f"lug_{i}", [x, 7, 15], [x + 1.5, 9, 16], "case", ["north", "east", "west", "up", "down"]))
        els.append(cube(f"screw_{i}", [x + 0.25, 7.5, 14.75], [x + 1.25, 8.5, 15], "brass", ["north", "east", "west", "up", "down"]))
    return {
        "credit": "Create: Voltaic",
        "parent": "block/block",
        "textures": {"particle": "voltaic:block/gauge_case", "case": "voltaic:block/gauge_case",
                     "brass": "voltaic:block/gauge_brass", "dial": dial_tex},
        "elements": els,
        "display": BLOCK_DISPLAY,
    }


def needle():
    return {
        "credit": "Create: Voltaic",
        "textures": {"particle": "voltaic:block/gauge_needle", "needle": "voltaic:block/gauge_needle",
                     "brass": "voltaic:block/gauge_brass"},
        "elements": [
            cube("needle", [7.75, 8, 12.1], [8.25, 11.5, 12.35], "needle", ["north", "east", "west", "up", "south"],
                 uv={"north": [7.75, 4, 8.25, 7.5], "south": [7.75, 4, 8.25, 7.5]}),
            cube("tip", [7.75, 11.5, 12.1], [8.25, 12.25, 12.35], "needle", ["north", "east", "west", "up", "south"],
                 uv={d: [4, 1, 4.5, 1.75] for d in DIRS}),
            cube("hub", [7.5, 7.5, 11.85], [8.5, 8.5, 12.5], "brass", ["north", "east", "west", "up", "down"]),
        ],
    }


def multimeter():
    els = []
    # oak case
    els.append(cube("case", [3, 1, 6], [13, 13, 10.5], "wood"))
    # bakelite front panel, slightly proud
    els.append(cube("panel", [3.5, 1.5, 5.5], [12.5, 12.5, 6], "panel", ["north", "east", "west", "up", "down"]))
    # meter: brass bezel ring round a 6 px dial (centre 8, 8 in front view)
    dial = disk_mask(8, 8, [2, 3, 3, 3, 3, 2])
    ring_outer = disk_mask(8, 8, [2, 3, 4, 4, 4, 4, 3, 2])
    els += extrude("bezel", ring_outer - dial, 4.75, 5.5, "brass", ["north", "east", "west", "up", "down"])
    els += extrude("dial", dial, 5.25, 5.5, "dial", ["north"])
    # range selector knob below the meter
    els.append(cube("knob", [7, 1.75, 4.5], [9, 3.75, 5.5], "black", ["north", "east", "west", "up", "down"],
                    uv={d: [9, 9, 11, 11] for d in DIRS}))
    els.append(cube("knob_pointer", [7.75, 3, 4.4], [8.25, 3.75, 4.5], "brass", ["north"]))
    # binding posts, red (+) and black (-)
    for i, (x, uv) in enumerate(((4.25, [1, 9, 3, 11]), (10.25, [9, 9, 11, 11]))):
        els.append(cube(f"post_{i}", [x + 0.25, 2.25, 5], [x + 1.25, 3.25, 5.5], "brass", ["east", "west", "up", "down"]))
        els.append(cube(f"cap_{i}", [x, 2, 4.25], [x + 1.5, 3.5, 5], "parts", ["north", "east", "west", "up", "down"],
                        uv={d: uv for d in DIRS}))
    # leather carry strap with brass loops
    for i, x in enumerate((4.5, 10.5)):
        els.append(cube(f"loop_{i}", [x, 13, 7.5], [x + 1, 14, 9], "brass", ["north", "east", "west", "south", "up"]))
        els.append(cube(f"strap_side_{i}", [x, 14, 7.75], [x + 1, 15, 8.75], "parts", ["north", "east", "west", "south"],
                        uv={d: [1, 2, 2, 3] for d in DIRS}))
    els.append(cube("strap_top", [4.5, 15, 7.75], [11.5, 16, 8.75], "parts",
                    uv={d: [2, 1, 9, 2] if d in ("north", "south", "up", "down") else [2, 1, 3, 2] for d in DIRS}))
    # brass corner caps on the front edges of the case
    for i, (x, y) in enumerate(((3, 1), (12, 1), (3, 12), (12, 12))):
        els.append(cube(f"corner_{i}", [x - 0.1, y - 0.1, 5.9], [x + 1.1, y + 1.1, 7], "brass"))
    return {
        "credit": "Create: Voltaic",
        "textures": {"particle": "voltaic:item/multimeter_case", "wood": "voltaic:item/multimeter_case",
                     "panel": "voltaic:item/multimeter_panel", "dial": "voltaic:item/multimeter_dial",
                     "parts": "voltaic:item/multimeter_parts", "black": "voltaic:item/multimeter_parts",
                     "brass": "voltaic:block/gauge_brass"},
        "elements": els,
        "display": HELD_DISPLAY,
    }


# ----------------------------------------------------------------- output
TEXTURES = {
    "block/gauge_brass": tex_brass(),
    "block/gauge_case": tex_enamel(),
    "block/gauge_needle": tex_needle(),
    "block/ammeter_dial": tex_dial(A_GLYPH, red=[(10, 5), (11, 6), (11, 7), (10, 6)]),
    "block/voltmeter_dial": tex_dial(V_GLYPH),
    "item/multimeter_case": tex_oak(),
    "item/multimeter_panel": tex_panel(),
    "item/multimeter_parts": tex_parts(),
    "item/multimeter_dial": tex_mm_dial(),
}

MODELS = {
    "block/ammeter": panel_meter("voltaic:block/ammeter_dial"),
    "block/voltmeter": panel_meter("voltaic:block/voltmeter_dial"),
    "block/gauge/needle": needle(),
    "item/multimeter": multimeter(),
}


def png_b64(im):
    b = io.BytesIO()
    im.save(b, "PNG")
    return "data:image/png;base64," + base64.b64encode(b.getvalue()).decode()


def bbmodel(name, model):
    """Blockbench 4.x 'java_block' project with embedded textures."""
    keys = [k for k in model["textures"] if k != "particle"]
    paths = [model["textures"][k] for k in keys]
    uniq = list(dict.fromkeys(paths))
    textures = []
    for i, p in enumerate(uniq):
        ns, rest = p.split(":")
        folder, fname = rest.rsplit("/", 1)
        textures.append({
            "path": "", "name": fname + ".png", "folder": folder, "namespace": ns, "id": str(i),
            "group": "", "width": 16, "height": 16, "uv_width": 16, "uv_height": 16,
            "particle": p == model["textures"]["particle"], "use_as_default": False,
            "layers_enabled": False, "sync_to_project": "", "render_mode": "default",
            "render_sides": "auto", "frame_time": 1, "frame_order_type": "loop", "frame_order": "",
            "frame_interpolate": False, "visible": True, "internal": True, "saved": True,
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, name + p)), "source": png_b64(TEXTURES[rest]),
        })
    key_idx = {k: uniq.index(model["textures"][k]) for k in keys}
    elements = []
    for j, e in enumerate(model["elements"]):
        faces = {}
        for d in DIRS:
            if d in e["faces"]:
                f = e["faces"][d]
                faces[d] = {"uv": f["uv"], "texture": key_idx[f["texture"][1:]]}
                if "cullface" in f:
                    faces[d]["cullface"] = f["cullface"]
            else:
                faces[d] = {"uv": [0, 0, 0, 0], "texture": None}
        elements.append({
            "name": e["name"], "box_uv": False, "rescale": False, "locked": False,
            "light_emission": 0, "render_order": "default", "allow_mirror_modeling": True,
            "from": e["from"], "to": e["to"], "autouv": 0, "color": j % 8,
            "origin": [8, 8, 8], "faces": faces, "type": "cube",
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"{name}/{j}")),
        })
    out = {
        "meta": {"format_version": "4.10", "model_format": "java_block", "box_uv": False},
        "name": name, "parent": model.get("parent", ""), "ambientocclusion": True,
        "front_gui_light": False, "visible_box": [1, 1, 0], "variable_placeholders": "",
        "variable_placeholder_buttons": [], "timeline_setups": [], "unhandled_root_fields": {},
        "resolution": {"width": 16, "height": 16}, "elements": elements,
        "outliner": [e["uuid"] for e in elements], "textures": textures,
    }
    if "display" in model:
        out["display"] = model["display"]
    return out


def main():
    for rel, im in TEXTURES.items():
        p = os.path.join(ASSETS, "textures", rel + ".png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        im.save(p)
    for rel, m in MODELS.items():
        p = os.path.join(ASSETS, "models", rel + ".json")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
        bb_name = rel.split("/", 1)[1].replace("/", "_")
        with open(os.path.join(ART, bb_name + ".bbmodel"), "w") as fh:
            json.dump(bbmodel(bb_name, m), fh)
    print("wrote", len(TEXTURES), "textures and", len(MODELS), "models")


if __name__ == "__main__":
    main()
