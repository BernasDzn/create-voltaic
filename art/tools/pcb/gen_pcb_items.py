#!/usr/bin/env python3
"""Generates the first circuit parts' and materials' flat item textures and their item models. The boards
these go on are drawn by art/tools/board/gen_board_items.py.

Components: resistor, capacitor, inductor, diode, n_mosfet, p_mosfet, jumper.
Materials: phenolic_resin, kelp_ash, soda_ash.

Run from the repo root:  python3 art/tools/pcb/gen_pcb_items.py
It also writes art/renders/pcb_items-*.png (contact sheet, GUI-scale strip).
"""
import json, math, os, random, sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, os.path.join(HERE, "..", "create_style"))
from item_outline import create_outline  # noqa: E402  Create-style edges instead of flat black ink
from gen_instruments import hexc, ramp, BRASS, ASSETS, ART  # noqa: E402

COPPER = ["#4a200d", "#6b3416", "#8f4a20", "#b3622c", "#cf7d3d", "#e69c58", "#f5bf82"]
TIN = ["#5d6166", "#7d838a", "#a2a8ae", "#c6cbd0", "#e6e9ec"]
OUTLINE = hexc("#141008")


def blank(n=16):
    return Image.new("RGBA", (n, n), (0, 0, 0, 0))


def outline(im, color=OUTLINE):
    src = im.copy()
    w, h = im.size
    for v in range(h):
        for u in range(w):
            if src.getpixel((u, v))[3]:
                continue
            for du, dv in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                uu, vv = u + du, v + dv
                if 0 <= uu < w and 0 <= vv < h and src.getpixel((uu, vv))[3]:
                    im.putpixel((u, v), color)
                    break
    return im


# ----------------------------------------------------------------- components
WIRE = ["#4f5459", "#7a8087", "#a9afb5", "#d2d6da"]


def axial(spec, length):
    """An axial part lying diagonally (bottom-left to top-right). Along-axis coordinate a = u - v,
    across-axis p = u + v; the body is the 3 px band p 14..16 for |a| <= length, rounded at the ends;
    spec(a, p) returns the body colour; the leads run along p = 15 to the corners."""
    im = blank()
    for v in range(16):
        for u in range(16):
            a, p = u - v, u + v
            if 13 <= p <= 17 and abs(a) <= length and not (abs(a) >= length - 1 and p in (13, 17)) \
                    and not (abs(a) == length and p != 15):
                im.putpixel((u, v), spec(a, p))
    outline(im)
    for v in range(16):
        for u in range(16):
            a, p = u - v, u + v
            if p == 15 and length < abs(a) and 1 <= u <= 14:
                im.putpixel((u, v), hexc(WIRE[2] if a > 0 else WIRE[1]))
            elif p == 16 and length + 1 < abs(a) and 2 <= u <= 14:
                im.putpixel((u, v), hexc(WIRE[0]))   # shadow side of the lead
    return im


SHADE = {13: 0.4, 14: 0.25, 15: 0.05, 16: -0.15, 17: -0.35}


def shade3(pal, p, base=0.5):
    return ramp(pal, base + SHADE[p])


def resistor():
    BODY = ["#5e4428", "#8a6a44", "#a8875a", "#c9a77a", "#e3c89e"]
    bands = {(-4, -3): ["#2b1a0c", "#4a2e16", "#6e4a28"],  # brown
             (-1, 0): ["#0c0a08", "#1a1612", "#3a332b"],    # black
             (2, 3): ["#6e1d18", "#a8322a", "#d4584a"],     # red    -> 10 x 10^2 = 1 kohm
             (5,): ["#6e4719", "#b98535", "#ecc664"]}       # gold   (5 %)

    def spec(a, p):
        for k, pal in bands.items():
            if a in k:
                return ramp(pal, 0.45 + SHADE[p])
        return shade3(BODY, p, 0.55)
    return axial(spec, 6)


def diode():
    BODY = ["#0e0e10", "#1a1a1e", "#2c2c32", "#4a4a54", "#6c6c78"]

    def spec(a, p):
        if a in (2, 3):
            return ramp(TIN, 0.6 + SHADE[p])   # cathode band
        return shade3(BODY, p, 0.45)
    return axial(spec, 4)


def capacitor():
    """A radial electrolytic can standing up, leads down."""
    im = blank()
    NAVY = ["#141d33", "#1e2b4a", "#2b3c5e", "#3b5079", "#56709c"]
    x0, x1, y0, y1 = 5, 11, 2, 11
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            if (u in (x0, x1)) and v in (y0, y1):
                continue   # rounded corners
            if v <= y0 + 1:                     # aluminium top with a stamped vent
                t = 0.75 - (u - x0) * 0.06 + (0.15 if v == y0 else 0)
                px = ramp(TIN, t)
                if v == y0 + 1 and u in (7, 8, 9):
                    px = ramp(TIN, 0.35)
            elif v == y1:                        # rubber bung
                px = hexc("#2a2622")
            elif u == x1 - 1:                    # polarity stripe with "-" marks
                px = ramp(TIN, 0.55 if v % 3 else 0.2)
            else:
                t = {x0: 0.15, x0 + 1: 0.75, x0 + 2: 0.55}.get(u, 0.4)
                px = ramp(NAVY, t)
            im.putpixel((u, v), px)
    outline(im)
    for v in range(y1 + 1, 16):                  # leads; the negative one (right) is shorter
        im.putpixel((6, v), hexc(WIRE[2]))
        if v < 15:
            im.putpixel((10, v), hexc(WIRE[1]))
    return im


def inductor():
    """A toroidal choke: copper turns round a dark core ring, two tails trailing down."""
    im = blank()
    cx, cy, ro, ri = 7.5, 7.0, 6.2, 2.6
    for v in range(16):
        for u in range(16):
            dx, dy = u - cx, v - cy
            r = math.hypot(dx, dy)
            if ri <= r <= ro:
                ang = math.atan2(dy, dx)
                turn = (ang / (2 * math.pi) * 14) % 1.0          # 14 turns
                light = 0.5 - dy / ro * 0.25 - dx / ro * 0.1    # lit from the top left
                if turn < 0.22:
                    px = ramp(COPPER, light - 0.35)               # gap between turns
                else:
                    px = ramp(COPPER, light + 0.15 + (0.12 if 0.45 < turn < 0.65 else 0))
                if r > ro - 0.8 or r < ri + 0.7:
                    px = ramp(COPPER, light - 0.15)
                im.putpixel((u, v), px)
    outline(im)
    for u, v in ((5, 13), (5, 14), (4, 15)):
        im.putpixel((u, v), ramp(COPPER, 0.7))
    for u, v in ((10, 13), (10, 14), (11, 15)):
        im.putpixel((u, v), ramp(COPPER, 0.55))
    return im


LETTERS = {"N": ["#..#", "##.#", "#.##", "#..#", "#..#"],
           "P": ["###.", "#..#", "###.", "#...", "#..."]}


def mosfet(kind):
    """A TO-220 power transistor: tinned tab with its bolt hole, black body stamped N or P, three legs."""
    im = blank()
    x0, x1 = 4, 11
    for v in range(1, 6):                      # tab
        for u in range(x0, x1 + 1):
            if v == 1 and u in (x0, x1):
                continue
            t = 0.7 - (u - x0) * 0.05 - (v - 1) * 0.05
            im.putpixel((u, v), ramp(TIN, t))
    for u, v in ((7, 3), (8, 3)):              # bolt hole
        im.putpixel((u, v), (0, 0, 0, 0))
    for u in (7, 8):
        im.putpixel((u, 2), ramp(TIN, 0.25))
    for v in range(6, 13):                     # epoxy body
        for u in range(x0, x1 + 1):
            t = 0.35 + (0.25 if u == x0 or v == 6 else 0) - (0.2 if u == x1 or v == 12 else 0)
            im.putpixel((u, v), ramp(["#0e0e10", "#18181b", "#222226", "#303036", "#46464e"], t))
    glyph = LETTERS[kind]
    for j, row in enumerate(glyph):
        for i, ch in enumerate(row):
            if ch == "#":
                im.putpixel((6 + i, 7 + j), hexc("#e8e4d8"))
    outline(im)
    for u in (5, 8, 10):                       # legs
        for v in range(13, 16):
            im.putpixel((u, v), hexc(WIRE[2] if v == 13 else WIRE[1]))
    return im


def jumper():
    """A tinned-copper wire link bent into a staple, with a cloth sleeve, for hopping over a trace."""
    im = blank()
    pts = [(u, 5) for u in range(4, 12)] + [(4, v) for v in range(6, 14)] + [(11, v) for v in range(6, 14)]
    for u, v in pts:
        im.putpixel((u, v), ramp(TIN, 0.75 if v == 5 or u == 4 else 0.5))
        im.putpixel((u + (1 if u == 11 else 0) if v > 5 else u, v + 1 if v == 5 else v), ramp(TIN, 0.3))
    # make the legs 2 px: inner shadow
    for v in range(6, 14):
        im.putpixel((5, v), ramp(TIN, 0.45))
        im.putpixel((12, v), ramp(TIN, 0.3))
    im.putpixel((12, 5), ramp(TIN, 0.6))
    im.putpixel((5, 6), ramp(TIN, 0.3))
    for u in range(4, 13):                      # 2 px bar
        im.putpixel((u, 6), ramp(TIN, 0.4))
    SLEEVE = ["#5a3f12", "#7f5a1b", "#a67a28", "#c99a3c", "#e2bb5e"]
    for v in range(4, 8):                       # cloth sleeve over the bar
        for u in range(6, 11):
            t = {4: 0.85, 5: 0.6, 6: 0.45, 7: 0.15}[v] + (0.1 if (u + v) % 2 else 0)
            im.putpixel((u, v), ramp(SLEEVE, t))
    outline(im)
    for u in (4, 5, 11, 12):                    # cut ends shine
        im.putpixel((u, 14), ramp(TIN, 0.9))
    return im


# ----------------------------------------------------------------- materials
def blobs(circles, pal, seed, light=(-0.6, -0.8), gloss=True, speck=None):
    rnd = random.Random(seed)
    im = blank()
    lx, ly = light
    for v in range(16):
        for u in range(16):
            best = None
            for cx, cy, r in circles:
                d = math.hypot(u + 0.5 - cx, v + 0.5 - cy)
                if d <= r and (best is None or d / r < best[0]):
                    best = (d / r, (u + 0.5 - cx) / r, (v + 0.5 - cy) / r)
            if not best:
                continue
            _, nx, ny = best
            t = 0.5 - (nx * lx + ny * ly) * 0.45 + rnd.uniform(-0.05, 0.05)
            px = ramp(pal, t)
            if speck and rnd.random() < speck[0]:
                px = hexc(rnd.choice(speck[1]))
            im.putpixel((u, v), px)
    if gloss:
        for cx, cy, r in circles:
            u, v = int(cx - r * 0.45), int(cy - r * 0.5)
            if im.getpixel((u, v))[3]:
                im.putpixel((u, v), hexc(pal[-1]))
                if r > 3 and im.getpixel((u + 1, v))[3]:
                    im.putpixel((u + 1, v), ramp(pal, 0.85))
    return outline(im, hexc(pal[0]))


def phenolic_resin():
    AMBER = ["#2e1404", "#4f2507", "#74380b", "#9a5112", "#c06f1c", "#e0952e", "#f6c56a", "#fde6ae"]
    return blobs([(6.5, 9.0, 4.6), (10.5, 6.0, 3.4), (11.5, 11.5, 2.6)], AMBER, 401)


def heap(pal, seed, specks, shape):
    """A powder heap: a low mound with a few loose crumbs, as vanilla dusts."""
    rnd = random.Random(seed)
    im = blank()
    for v in range(16):
        for u in range(16):
            x = (u + 0.5 - 8) / shape[0]
            y = (v + 0.5 - shape[2]) / shape[1]
            top = -max(0.0, 1 - x * x) ** 0.6 + 0.08 * math.sin(u * 2.3 + seed)
            if y >= top and y <= 0.3 and abs(x) < 1:
                t = 0.7 - (y - top) * 0.3 - x * 0.22 + rnd.uniform(-0.1, 0.1)
                px = ramp(pal, t)
                if rnd.random() < 0.12:
                    px = hexc(rnd.choice(specks))
                im.putpixel((u, v), px)
    for _ in range(9):
        u, v = rnd.randint(1, 14), rnd.randint(int(shape[2]) - 1, 14)
        if not im.getpixel((u, v))[3]:
            im.putpixel((u, v), ramp(pal, 0.4))
    return outline(im, hexc(pal[0]))


def kelp_ash():
    ASH = ["#16190f", "#272b1d", "#3a3f2c", "#4f5540", "#686d56", "#83876d"]
    return heap(ASH, 17, ["#9a9a8a", "#1e2a14", "#56603a"], (7.0, 5.5, 12.0))


def soda_ash():
    SODA = ["#59616b", "#8a939c", "#b4bcc3", "#d4d9dd", "#eceef0", "#fbfcfd"]
    return heap(SODA, 23, ["#ffffff", "#9aa3ac"], (6.0, 6.5, 12.5))


NICKEL = ["#3a352f", "#6b645a", "#8d867a", "#aea799", "#cbc5b6", "#e3ded0", "#f7f4ea"]


def drawn(rows, pal):
    """A sprite from rows of digits, each a tone of the palette; '.' is empty."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for v, row in enumerate(rows):
        for u, k in enumerate(row):
            if k != ".":
                im.putpixel((u, v), hexc(pal[int(k)]))
    return im


def nickel_ingot():
    """A cast bar seen from a corner: bright top, the end towards us lit, the long side in shade."""
    return drawn([
        "................",
        "................",
        "................",
        "........1221....",
        "......12666521..",
        "....1266555541..",
        "..12665555554210",
        "1266555555443210",
        "1555555544332210",
        "145554433322210.",
        "13444333222100..",
        "133343222100....",
        ".12332210.......",
        "...1110.........",
        "................",
        "................"], NICKEL)


def nickel_nugget():
    return drawn([
        "................",
        "................",
        "................",
        "................",
        "................",
        "......1221......",
        ".....165541.....",
        "....15655430....",
        "....14554320....",
        "....13443210....",
        ".....132210.....",
        "......1000......",
        "................",
        "................",
        "................",
        "................"], NICKEL)


# ----------------------------------------------------------------- output
TEXTURES = {
    "nickel_ingot": nickel_ingot(),
    "nickel_nugget": nickel_nugget(),
    "resistor": resistor(),
    "capacitor": capacitor(),
    "inductor": inductor(),
    "diode": diode(),
    "n_mosfet": mosfet("N"),
    "p_mosfet": mosfet("P"),
    "jumper": jumper(),
    "phenolic_resin": phenolic_resin(),
    "kelp_ash": kelp_ash(),
    "soda_ash": soda_ash(),
}
COMPONENT_IDS = ["resistor", "capacitor", "inductor", "diode", "n_mosfet", "p_mosfet", "jumper"]
MATERIAL_IDS = ["phenolic_resin", "kelp_ash", "soda_ash", "nickel_ingot", "nickel_nugget"]


def check():
    bad = 0
    for name, im in TEXTURES.items():
        if im.size != (16, 16) or im.mode != "RGBA":
            print("bad size/mode", name); bad += 1
        alpha = {im.getpixel((u, v))[3] for u in range(16) for v in range(16)}
        if not alpha <= {0, 255}:
            print("semi-transparent texels in", name, alpha); bad += 1
        if 255 not in alpha:
            print("empty", name); bad += 1
    return bad


def font_label(draw, xy, text, fill):
    draw.text(xy, text, fill=fill)


def renders():
    out = os.path.join(ART, "renders")
    bg, fg = (139, 139, 139, 255), (40, 40, 40, 255)
    # 1. contact sheet: every texture at 8x, labelled, in two rows
    rows = [COMPONENT_IDS, MATERIAL_IDS]
    S, PAD, LAB = 128, 16, 18
    W = max(len(r) for r in rows) * (S + PAD) + PAD
    H = len(rows) * (S + PAD + LAB) + PAD
    sheet = Image.new("RGBA", (W, H), bg)
    d = ImageDraw.Draw(sheet)
    for j, r in enumerate(rows):
        for i, name in enumerate(r):
            x, y = PAD + i * (S + PAD), PAD + j * (S + PAD + LAB)
            sheet.alpha_composite(TEXTURES[name].resize((S, S), Image.NEAREST), (x, y))
            font_label(d, (x, y + S + 3), name, fg)
    sheet.save(os.path.join(out, "pcb_items-sheet.png"))
    # 2. GUI scale: a vanilla-style inventory row at 2x and 3x GUI scale (32 / 48 px slots)
    for scale in (2, 3):
        slot = 18 * scale
        names = COMPONENT_IDS + MATERIAL_IDS
        cols = 10
        strip = Image.new("RGBA", (cols * slot + 2 * scale, ((len(names) + cols - 1) // cols) * slot + 2 * scale),
                          (198, 198, 198, 255))
        sd = ImageDraw.Draw(strip)
        for k, name in enumerate(names):
            x, y = scale + (k % cols) * slot, scale + (k // cols) * slot
            sd.rectangle([x, y, x + slot - 1, y + slot - 1], fill=(139, 139, 139, 255))
            sd.line([x, y, x + slot - 1, y], fill=(55, 55, 55, 255), width=scale)
            sd.line([x, y, x, y + slot - 1], fill=(55, 55, 55, 255), width=scale)
            sd.line([x, y + slot - scale, x + slot - 1, y + slot - scale], fill=(255, 255, 255, 255), width=scale)
            sd.line([x + slot - scale, y, x + slot - scale, y + slot - 1], fill=(255, 255, 255, 255), width=scale)
            strip.alpha_composite(TEXTURES[name].resize((16 * scale, 16 * scale), Image.NEAREST),
                                  (x + scale, y + scale))
        strip.save(os.path.join(out, f"pcb_items-gui{scale}x.png"))


def main():
    for name, im in TEXTURES.items():
        p = os.path.join(ASSETS, "textures", "item", name + ".png")
        create_outline(im).save(p)
        m = {"parent": "minecraft:item/generated", "textures": {"layer0": f"voltaic:item/{name}"}}
        with open(os.path.join(ASSETS, "models", "item", name + ".json"), "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
    renders()
    print("wrote", len(TEXTURES), "item textures and models")
    return 1 if check() else 0


if __name__ == "__main__":
    sys.exit(main())
