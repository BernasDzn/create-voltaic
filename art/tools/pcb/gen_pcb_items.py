#!/usr/bin/env python3
"""Generates the PCB line's flat item textures (batch C) and their item models.

Board stages, in fabrication order, all drawn on the same card silhouette and the same copper
layout, so a stack of boards reads as one card moving down the line:

  blank_laminate   copper-clad paper-phenolic sheet, uncut
  drilled_board    routed to the card outline (edge tab), holes drilled at every pad
  laminated_board  blue-green dry film rolled over the copper, holes tented
  exposed_board    the circuit shows dark blue where the UV hardened the film
  developed_board  unexposed film washed off: bright copper with dark blue traces
  etched_board     copper gone except under the film: phenolic with dark blue traces
  bare_board       film stripped: copper traces, drilled pads, copper edge fingers
  masked_board     green solder mask, white legend, bright pads, gold fingers
  assembled_card   resistor, capacitor and transistor soldered in (silver joints)
  circuit_card     (existing id, redrawn) the assembled card with a red inspection dab: tested

Components: resistor, capacitor, inductor, diode, n_mosfet, p_mosfet, jumper.
Materials: phenolic_resin, kelp_ash, soda_ash.

Run from the repo root:  python3 art/tools/pcb/gen_pcb_items.py
It also writes art/renders/pcb_items-*.png (contact sheet, progression strip, GUI-scale strip).
"""
import json, math, os, random, sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, os.path.join(HERE, "..", "create_style"))
from item_outline import create_outline  # noqa: E402  Create-style edges instead of flat black ink
from gen_instruments import hexc, ramp, BRASS, ASSETS, ART  # noqa: E402

PHENOLIC = ["#171a10", "#1f2414", "#282e19", "#31381e", "#3b4324", "#464e2a", "#525a31"]  # as gen_pcb.py
COPPER = ["#4a200d", "#6b3416", "#8f4a20", "#b3622c", "#cf7d3d", "#e69c58", "#f5bf82"]
FILM = ["#123a40", "#1a4d55", "#22616a", "#2b767e", "#378b92", "#4da3a6", "#73c0bf"]      # unexposed dry film
HARD = ["#0f1f45", "#16295a", "#1e356e", "#284483", "#345597"]                            # UV-hardened film
MASK = ["#0f2a14", "#15381b", "#1c4823", "#24592b", "#2e6b35", "#3b8042"]                 # green solder mask
TIN = ["#5d6166", "#7d838a", "#a2a8ae", "#c6cbd0", "#e6e9ec"]
OUTLINE = hexc("#141008")
HOLE = hexc("#0d0805")
LEGEND = hexc("#e9e6d6")

# ----------------------------------------------------------------- the card
# Body u 3..12, v 1..11; edge tab u 5..10, v 12..13 with fingers at u 5, 7, 9 (as circuit_card).
X0, X1, Y0, Y1 = 3, 13, 1, 12
TAB = range(5, 11)
FINGERS = (5, 7, 9)
# Copper layout on the body, cols 0..9 -> u 3..12, rows 0..10 -> v 1..11.
# c trace, p pad (drilled). Nets: supply bus (row 1, down col 1 and col 8), resistor R pads (1,3)-(5,3),
# capacitor pads (1,6)-(2,7), transistor pads (8,4) C, (8,6) B, (8,8) E; fingers: ground, input, output.
LAYOUT = ["##########",
          "#pccccccp#",
          "#c######c#",
          "#p###p##c#",
          "#c###c##p#",
          "#c###c####",
          "#p##ccccp#",
          "##p#c#####",
          "##c#c#ccp#",
          "##c#c#c###",
          "##c#c#c###"]
for row in LAYOUT:
    assert len(row) == 10
assert len(LAYOUT) == Y1 - Y0
# finger traces must line up with the fingers
for f in FINGERS:
    assert LAYOUT[-1][f - X0] == "c", f


def copper_at(u, v):
    """'c', 'p' or None for a body/tab texel; fingers count as traces."""
    if X0 <= u < X1 and Y0 <= v < Y1:
        ch = LAYOUT[v - Y0][u - X0]
        return ch if ch in "cp" else None
    if v in (Y1, Y1 + 1) and u in FINGERS:
        return "c"
    return None


def in_card(u, v):
    return (X0 <= u < X1 and Y0 <= v < Y1) or (v in (Y1, Y1 + 1) and u in TAB)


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


def sheen(u, v, x0=X0, y0=Y0):
    """Diagonal highlight streaks for flat glossy surfaces (as the blank card)."""
    d = (u - x0) - (v - y0)
    return 0.3 if d in (2, 3) else 0.18 if d in (1, 4, 8) else 0.0


def phenolic(u, v, rnd):
    return ramp(PHENOLIC, 0.6 - (u + v) / 26 * 0.2 + rnd.uniform(-0.05, 0.05))


def board(stage):
    rnd = random.Random(hash(stage) % 997 if False else sum(map(ord, stage)))
    im = blank()
    for v in range(16):
        for u in range(16):
            if not in_card(u, v):
                continue
            cu = copper_at(u, v)
            body = X0 <= u < X1 and Y0 <= v < Y1
            margin = body and (u in (X0, X1 - 1) or v == Y0)   # 1 px routed edge, no copper
            tab = not body
            if stage == "drilled":
                if margin or (tab and u not in FINGERS):
                    px = phenolic(u, v, rnd)
                elif cu == "p":
                    px = HOLE
                else:
                    px = ramp(COPPER, 0.55 + sheen(u, v) - v / 16 * 0.15 + rnd.uniform(-0.04, 0.04))
                # a little drill swarf next to two holes
                if (u, v) in ((X0 + 2, Y0 + 3), (X0 + 7, Y0 + 7)):
                    px = ramp(COPPER, 0.92)
            elif stage in ("laminated", "exposed"):
                if margin or (tab and u not in FINGERS):
                    px = phenolic(u, v, rnd)
                else:
                    t = 0.45 + sheen(u, v) * 1.2 - v / 16 * 0.15 + rnd.uniform(-0.03, 0.03)
                    px = ramp(FILM, t)
                    if stage == "exposed" and cu:
                        px = ramp(HARD, 0.45 + sheen(u, v) * 0.8 + rnd.uniform(-0.04, 0.04))
                    elif cu == "p":   # film tented over a hole
                        px = ramp(FILM, t - 0.2)
            elif stage == "developed":
                if margin or (tab and u not in FINGERS):
                    px = phenolic(u, v, rnd)
                elif cu:
                    px = ramp(HARD, 0.5 + sheen(u, v) * 0.6 + rnd.uniform(-0.04, 0.04))
                else:
                    px = ramp(COPPER, 0.6 + sheen(u, v) - v / 16 * 0.15 + rnd.uniform(-0.04, 0.04))
            elif stage == "etched":
                if cu:
                    px = ramp(HARD, 0.5 + sheen(u, v) * 0.6 + rnd.uniform(-0.04, 0.04))
                else:
                    px = ramp(PHENOLIC, 0.62 - (u + v) / 26 * 0.2 + rnd.uniform(-0.06, 0.06))  # fresh, slightly paler
            elif stage == "bare":
                if cu == "p":
                    px = HOLE
                elif cu:
                    px = ramp(COPPER, 0.62 + sheen(u, v) * 0.7 + rnd.uniform(-0.05, 0.05))
                else:
                    px = phenolic(u, v, rnd)
            else:   # masked / assembled / tested
                if cu == "p":
                    px = ramp(COPPER, 0.9)
                elif tab and u in FINGERS:
                    px = ramp(BRASS, 0.85 if v == Y1 else 0.6)
                elif cu:
                    px = ramp(MASK, 0.7 + (0.17 if sheen(u, v) > 0.2 else 0))    # copper under the mask: lighter green
                elif tab:
                    px = ramp(MASK, 0.3)
                else:
                    px = ramp(MASK, 0.42 + (0.17 if sheen(u, v) > 0.2 else 0) - v / 16 * 0.1)
            im.putpixel((u, v), px)
    if stage in ("masked", "assembled", "tested"):
        legend(im)
    if stage in ("assembled", "tested"):
        components(im)
    if stage == "tested":
        im.putpixel((X0 + 7, Y0 + 9), hexc("#b0302a"))   # inspector's red lacquer dab
        im.putpixel((X0 + 8, Y0 + 9), hexc("#d4483c"))
        im.putpixel((X0 + 8, Y0 + 10), hexc("#8a2420"))
    return outline(im)


def cell(c, r):
    return X0 + c, Y0 + r


# white silkscreen: resistor outline ends, capacitor "+", transistor flat
LEGEND_CELLS = [(2, 2), (3, 2), (4, 2), (2, 4), (3, 4), (4, 4),   # R1 box (top and bottom sides)
                (0, 6),                                          # C1 "+" beside the positive pad
                (6, 4), (7, 4), (5, 7)]                          # Q1 bracket
# components (top view): R1 over row 3 cols 2..4, C1 can over cols 2..3 rows 5..6, Q1 body cols 6..7 rows 5..7
COMPONENTS = {
    (2, 2): "#e3c89e", (3, 2): "#d4584a", (4, 2): "#e3c89e",                 # carbon resistor across its
    (2, 3): "#c9a77a", (3, 3): "#a8322a", (4, 3): "#c9a77a",                 # footprint, red band, lit
    (2, 4): "#8a6a44", (3, 4): "#6e1d18", (4, 4): "#8a6a44",                 # from the top
    (2, 5): "#c3c8ce", (3, 5): "#8a929b", (2, 6): "#2b3c5e", (3, 6): "#7f90ad",  # can: alu top, navy sleeve + stripe
    (6, 5): "#45454a", (7, 5): "#2a2a2e", (6, 6): "#2a2a2e", (7, 6): "#141416",
    (6, 7): "#1f1f22", (7, 7): "#141416",                                    # transistor
}


def legend(im):
    for c, r in LEGEND_CELLS:
        im.putpixel(cell(c, r), LEGEND)


def components(im):
    for (c, r), col in COMPONENTS.items():
        im.putpixel(cell(c, r), hexc(col))
    for r, row in enumerate(LAYOUT):        # solder fillets on every pad
        for c, ch in enumerate(row):
            if ch == "p":
                im.putpixel(cell(c, r), ramp(TIN, 0.8 if (c + r) % 2 else 0.6))


def blank_laminate():
    """An uncut copper-clad sheet, 12 x 11 px with its phenolic edge showing at the bottom/right."""
    rnd = random.Random(301)
    im = blank()
    x0, x1, y0, y1 = 2, 13, 2, 13          # copper face
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            if u == x1 or v == y1:          # sheet thickness (offset 1 px down-right)
                if u > x0 and v > y0:
                    im.putpixel((u, v), ramp(PHENOLIC, 0.5 if v == y1 else 0.35))
                continue
            t = 0.55 + sheen(u, v, x0, y0) - (v - y0) / 16 * 0.2 + rnd.uniform(-0.04, 0.04)
            im.putpixel((u, v), ramp(COPPER, t))
    for u, v in ((10, 9), (11, 10), (4, 10)):   # a few tarnish spots
        im.putpixel((u, v), ramp(COPPER, 0.32))
    im.putpixel((x0, y0), ramp(COPPER, 0.95))    # bright sheared corner
    return outline(im)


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


# ----------------------------------------------------------------- output
STAGES = ["blank_laminate", "drilled_board", "laminated_board", "exposed_board", "developed_board",
          "etched_board", "bare_board", "masked_board", "assembled_card", "circuit_card"]
TEXTURES = {
    "blank_laminate": blank_laminate(),
    "drilled_board": board("drilled"),
    "laminated_board": board("laminated"),
    "exposed_board": board("exposed"),
    "developed_board": board("developed"),
    "etched_board": board("etched"),
    "bare_board": board("bare"),
    "masked_board": board("masked"),
    "assembled_card": board("assembled"),
    "circuit_card": board("tested"),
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
MATERIAL_IDS = ["phenolic_resin", "kelp_ash", "soda_ash"]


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
    # each stage must differ from the one before it
    for a, b in zip(STAGES, STAGES[1:]):
        if TEXTURES[a].tobytes() == TEXTURES[b].tobytes():
            print("identical stages", a, b); bad += 1
    return bad


def font_label(draw, xy, text, fill):
    draw.text(xy, text, fill=fill)


def renders():
    out = os.path.join(ART, "renders")
    bg, fg = (139, 139, 139, 255), (40, 40, 40, 255)
    # 1. contact sheet: every texture at 8x, labelled, in three rows
    rows = [STAGES, COMPONENT_IDS, MATERIAL_IDS]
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
        names = STAGES + COMPONENT_IDS + MATERIAL_IDS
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
