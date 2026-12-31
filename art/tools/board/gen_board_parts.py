#!/usr/bin/env python3
"""The parts, chips and pins that stand on a placed circuit board: models and textures (original art).

Writes assets/voltaic/models/block/board/*.json and textures/block/board/*.png. BoardScene.java says
which model stands where and what moves or lights; it knows them by these names. See pixels.py for how
a model is put together, art/CREATE_STYLE.md for the look, and art/tools/board/README.md for previews.

Run from the repo root:  python3 art/tools/board/gen_board_parts.py
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixels import *  # noqa: E402,F401,F403

SMALL, CHIPS, LARGE, LIGHT = Sheet('small', 128), Sheet('chips', 128), Sheet('large', 128), Sheet('light', 64, '#ffffff')
COMPUTER = Sheet('computer', 128)
GLASS_T = Sheet('glass', 64, '#9ab4bc')

INK = '#e4dcc2'         # printed on a package
FAINT = '#a9a695'


# ---- odds and ends ------------------------------------------------------------------------------------------------

def leg(p, x, z, y, r=STEEL, w=0.25):
    """A wire straight down into its hole at (x, z) from height y."""
    return p.box(x - w / 2, 0, z - w / 2, x + w / 2, y, z + w / 2, upright(r, False))


def axial_leads(p, x0, x1, y=0.5, z=0.0):
    """Wires out of the ends of a lying body (x0..x1), bent down into their holes."""
    for a, b in ((x0 - 0.25, x0), (x1, x1 + 0.25)):
        p.box(a, 0, z - 0.125, b, y + 0.125, z + 0.125, lambda w, h, f: Px(w, h, STEEL[1] if f == 'up' else STEEL[2]).row(-1, STEEL[3]))
    return p


def strap(p, x0, z0, x1, z1, y=0.25):
    """A flat tinned lead lying on the board."""
    return p.box(x0, 0, z0, x1, y, z1, lambda w, h, f: Px(w, h, STEEL[1] if f == 'up' else STEEL[3]))


def letters(paint, s, x, y, c, shadow=None):
    """A face with something printed on it."""
    def f(w, h, face):
        return paint(w, h, face).text(s, x, y, c, shadow)
    return f


def on_top(side, top):
    return {'u': top, '*': side}


def ring_top(outer, inner, hole=None):
    """The lid of a round part: a rim, a face, and maybe a hole in the middle."""
    def paint(w, h, face):
        p = Px(w, h)
        widths = ROUND[w]
        for y in range(h):
            i = (w - widths[y]) // 2
            for x in range(i, w - i):
                edge = x == i or x == w - i - 1 or y in (0, h - 1) or not (
                    (w - widths[y - 1]) // 2 <= x < (w + widths[y - 1]) // 2 and (w - widths[y + 1]) // 2 <= x < (w + widths[y + 1]) // 2)
                lit = x + y < w - 1
                p.put(x, y, (outer[0] if lit else outer[2]) if edge else (inner[1] if x + y < w * 0.8 else inner[2]))
        if hole:
            m = (w - 1) // 2
            for y in range(m, w - m):
                for x in range(m, w - m):
                    p.put(x, y, hole)
        return p
    return paint


# ---- pins ------------------------------------------------------------------------------------------------------------
# a binding post: a brass foot soldered to its pad, a coloured collar, and a knurled brass nut the wire goes under

def pin(name, r):
    p = Part('pin_' + name, SMALL)
    p.box(-0.5, 0, -0.5, 0.5, 0.25, 0.5, solid(BRASS, False))
    p.box(-0.25, 0.25, -0.25, 0.25, 1.0, 0.25, solid(BRASS, False))
    # the pins of a row stand a pixel apart: this leaves a gap between their collars
    p.box(-0.375, 0.75, -0.375, 0.375, 1.75, 0.375, solid(r, False))
    p.box(-0.25, 1.75, -0.25, 0.25, 2.0, 0.25, solid(BRASS, False))


pin('vcc', RED)
pin('gnd', NIGHT)
pin('in', SKY)
pin('out', YELLOW)
pin('aerial', COPPER)
pin('earth', GREEN)

p = Part('screw', SMALL)   # holds a board down at a free corner
p.box(-0.5, 0, -0.5, 0.5, 0.25, 0.5, {
    'u': lambda w, h, f: Px(w, h, BRASS[1]).rows(0, ['aabb', 'adDb', 'bDdc', 'bccd'],
                                               {'a': BRASS[0], 'b': BRASS[1], 'c': BRASS[2], 'd': BRASS[3], 'D': BRASS[4]}),
    '*': lambda w, h, f: Px(w, h, BRASS[3])})


# ---- small things on two leads a pixel apart: the body's middle is at x = 0.5 --------------------------------------------

def small_axial(name, r, bands=(), length=1.25):
    p = Part(name, SMALL)
    a, b = 0.5 - length / 2, 0.5 + length / 2
    axial_leads(p, a, b)
    p.box(a, 0.125, -0.375, b, 0.875, 0.375, {'*': lying(r, bands), 'e': solid(r, False), 'w': solid(r, False)})
    return p


small_axial('resistor', TAN)
p = Part('band', SMALL)    # a colour ring round a resistor, tinted by the renderer
p.box(-0.125, 0.08, -0.42, 0.125, 0.92, 0.42, {
    'u': lambda w, h, f: Px(w, h, '#e4e4e4').put(0, 1, '#ffffff'),
    '*': lambda w, h, f: Px(w, h, '#d0d0d0').put(0, 0, '#f4f4f4').put(0, h - 1, '#9a9a9a')}, 'uns')
small_axial('diode', EPOXY, [(3, STEEL)])
small_axial('schottky', SLATE, [(3, STEEL)])
small_axial('tvs', SLATE, [(2, BLUE)])
p = small_axial('ferrite', IRON, length=1.0)
p.box(-0.125, 0.0, -0.5, 1.125, 1.0, 0.5, solid(IRON))

p = Part('capacitor', SMALL)
leg(p, 0, 0, 0.25)
leg(p, 1, 0, 0.25)
p.can(0.5, 0, 1.0, 0.25, 0.5, upright(STEEL, False), open_top=True)
p.can(0.5, 0, 1.0, 0.5, 1.5, upright(BLUE, False), open_top=True)
p.can(0.5, 0, 1.0, 1.5, 1.75, upright(STEEL, False), ring_top(STEEL, STEEL))


def electrolytic(w, h, face):
    r = SLATE
    q = upright(r, False)(w, h, face)
    q.row(0, STEEL[2]).row(-1, r[4])
    return q


p = Part('electrolytic', SMALL)
p.can(0.5, 0, 1.25, 0.25, 2.25, electrolytic,
      lambda w, h, f: ring_top(STEEL, STEEL)(w, h, f).put(2, 1, STEEL[3]).put(2, 2, STEEL[4]).put(2, 3, STEEL[3]).put(1, 2, STEEL[3]).put(3, 2, STEEL[3]))
# the pale stripe down the negative side, minus signs in it
p.box(1.0, 0.25, -0.375, 1.17, 2.0, 0.375, {'e': lambda w, h, f: Px(w, h, CREAM[1]).col(0, CREAM[0]).col(-1, CREAM[2])
      .put(1, 1, SLATE[3]).put(1, 4, SLATE[3])}, 'e')
leg(p, 0, 0, 0.25)
leg(p, 1, 0, 0.25)

c = {'a': COPPER[0], 'b': COPPER[1], 'c': COPPER[2], 'd': COPPER[3], 'e': COPPER[4], 'k': IRON[4]}
p = Part('inductor', SMALL)   # a toroid stood up on its leads
p.cutout(0.5, 0.125, 0, Px(7, 7).rows(0, ['..aba..', '.adbdb.', 'bd...dc', 'ab...cd', 'bd...dc', '.cdcdc.', '..cdd..'], c), 0.75)
leg(p, 0, 0, 0.5)
leg(p, 1, 0, 0.5)


def disc(r, mark=None):
    keys = {'a': r[0], 'b': r[1], 'c': r[2], 'd': r[3], 'e': r[4]}
    return Px(6, 6).rows(0, ['.babb.', 'baabcc', 'babccc', 'bbcccd', 'bcccdd', '.cddd.'], keys)


for name, r in (('varistor', BLUE), ('polyfuse', OCHRE)):
    p = Part(name, SMALL)
    p.cutout(0.5, 0.25, 0, disc(r) if name == 'varistor' else Px(6, 6).rows(
        0, ['aabbbb', 'abbbbc', 'bbbccc', 'bbcccc', 'bccccd', 'bcccdd'], {'a': r[0], 'b': r[1], 'c': r[2], 'd': r[3]}), 0.5)
    leg(p, 0, 0, 0.375)
    leg(p, 1, 0, 0.375)

p = Part('neon', SMALL)
axial_leads(p, -0.25, 1.25, 0.375)
p.box(0.0, 0.25, -0.125, 0.375, 0.5, 0.125, solid(STEEL, False))
p.box(0.625, 0.25, -0.125, 1.0, 0.5, 0.125, solid(STEEL, False))


def glass(w, h, face):
    """Clear glass the way the game draws it: a pale rim, a streak or two, next to nothing between."""
    q = Px(w, h)
    q.rect(0, 0, w - 1, h - 1, '#cfe6e8', 34)
    if w > 2 and h > 2:
        q.rect(0, 0, w - 1, 0, '#f2fcfa', 150).rect(0, 0, 0, h - 1, '#e6f6f4', 130)
        q.rect(w - 1, 1, w - 1, h - 1, '#7fa2ac', 120).rect(1, h - 1, w - 1, h - 1, '#7fa2ac', 90)
        for y in range(1, h - 1):           # a slanting streak of light
            x = (h - 2 - y) // 2 + 1
            if 1 <= y <= h * 0.6 and x < w - 1:
                q.put(x, y, '#ffffff', 170)
        if w > 4 and h > 6:
            for y in range(h - 4, h - 1):
                q.put(w - 3, y, '#ffffff', 90)
    return q


p = Part('neon_glass', GLASS_T)
p.box(-0.125, 0.125, -0.375, 1.125, 0.875, 0.375, glass)

p = Part('reed_relay', SMALL)
axial_leads(p, -0.25, 1.25, 0.375)
p.box(-0.25, 0.25, -0.125, 1.25, 0.5, 0.125, solid(STEEL, False))
p.box(0.125, 0.0, -0.4375, 0.875, 0.9375, 0.4375, {'*': lying(RED, [(1, [RED[1], RED[2], RED[3], RED[4], RED[4]])]), 'e': solid(RED, False), 'w': solid(RED, False)})
p = Part('reed_relay_glass', GLASS_T)
p.box(-0.25, 0.125, -0.3125, 1.25, 0.75, 0.3125, glass)

p = Part('thermistor', SMALL)
leg(p, 0.125, 0, 0.5)
leg(p, 0.875, 0, 0.5)
p.cutout(0.5, 0.375, 0, Px(5, 5).rows(0, ['.aab.', 'awbbc', 'abkkc', 'bbkkd', '.ccd.'],
                                      {'a': TEAL[0], 'w': '#ffffff', 'b': TEAL[1], 'c': TEAL[2], 'd': TEAL[3], 'k': EPOXY[3]}), 0.625)

p = Part('photocell', SMALL)
leg(p, 0, 0, 0.5)
leg(p, 1, 0, 0.5)
p.can(0.5, 0, 1.75, 0.375, 0.75, upright(CREAM, False), lambda w, h, f: ring_top(CREAM, CREAM)(w, h, f).rows(1, [
    '.......', '.ooooo.', '.....o.', '.ooooo.', '.o.....', '.ooooo.'][1:], {'o': RED[2], '.': None}))

p = Part('photodiode', SMALL)
leg(p, -0.125, 0, 0.25)
leg(p, 1.125, 0, 0.25)
p.box(-0.25, 0.125, -0.625, 1.25, 0.75, 0.625, on_top(solid(EPOXY, False), lambda w, h, f: solid(EPOXY, False)(w, h, f).rows(
    1, ['.bBnk.', '.Bnnk.', '.nnnk.'], {'b': BLUE[0], 'B': BLUE[1], 'n': BLUE[3], 'k': STEEL[2]})))

# the lens of an LED that isn't lit
LENSES = {name: [mix(q, EPOXY[3], 0.28) for q in r]
          for name, r in (('red', RED), ('yellow', YELLOW), ('green', GREEN), ('blue', BLUE), ('white', WHITE))}
for name, dull in LENSES.items():
    p = Part('led_' + name, SMALL)
    p.can(0.5, 0, 1.0, 0, 0.25, lambda w, h, f, d=dull: Px(w, h, d[3]).put(0, 0, d[2]), open_top=True)
    p.box(0.125, 0.25, -0.375, 0.875, 1.0, 0.375, lambda w, h, f, d=dull: solid(d, False)(w, h, f))
    p.box(0.0, 0.0, -0.5, 1.0, 0.25, 0.5, {'u': lambda w, h, f, d=dull: Px(w, h, d[2]).row(0, d[1]).col(0, d[1]).row(-1, d[3]).clear(0, 0).clear(3, 0).clear(0, 3).clear(3, 3)}, 'u')
    p.box(0.25, 1.0, -0.25, 0.75, 1.25, 0.25, lambda w, h, f, d=dull: solid(d, False)(w, h, f))

# a pilot lamp, for an LED that looks out of a casing: a jewel in a steel ring, its middle at the origin
p = Part('lamp', SMALL)
p.can(0, 0, 2.5, 0, 0.375, upright(STEEL, False),
      lambda w, h, f: solid(STEEL, False)(w, h, f).rect(1, 1, 8, 8, STEEL[2]).rect(2, 2, 7, 7, EPOXY[3]))
for name, dull in LENSES.items():
    p = Part('lamp_' + name, SMALL)
    p.can(0, 0, 1.75, 0.25, 0.75, upright(dull, False), solid(dull, False))
    p.can(0, 0, 1.25, 0.75, 1.0, upright(dull, False), lambda w, h, f, d=dull: solid(d, False)(w, h, f).put(1, 1, '#ffffff'))

# the same lenses alight, drawn over the dark ones: white to be tinted, shaded as a lamp is and paler at the heart
hot = ['#ffffff', '#f6f6f6', '#dedede', '#bcbcbc', '#a0a0a0']
p = Part('led_lit', LIGHT)
p.box(0.0, 0.0, -0.5, 1.0, 0.25, 0.5, lambda w, h, f: solid(hot, False)(w, h, f) if f == 'up' else Px(w, h, hot[3]))
p.box(0.125, 0.25, -0.375, 0.875, 1.0, 0.375, lambda w, h, f: solid(hot, False)(w, h, f).put(1, 1, hot[0]))
p.box(0.25, 1.0, -0.25, 0.75, 1.25, 0.25, lambda w, h, f: Px(w, h, hot[0] if f == 'up' else hot[1]))
p.over(0.5, 0)
p = Part('lamp_lit', LIGHT)
p.can(0, 0, 1.75, 0.375, 0.75, upright(hot, False), solid(hot, False))
p.can(0, 0, 1.25, 0.75, 1.0, upright(hot, False), lambda w, h, f: solid(hot, False)(w, h, f).rect(1, 1, 2, 2, hot[0]))
p.over(0, 0, 1.06)

p = Part('phototransistor', SMALL)
p.can(0.5, 0, 1.0, 0, 0.25, lambda w, h, f: Px(w, h, SMOKE[3]), lambda w, h, f: Px(w, h, SMOKE[2]).row(0, SMOKE[1]))
p.box(0.125, 0.25, -0.375, 0.875, 1.0, 0.375, solid(SMOKE, False))
p.box(0.25, 1.0, -0.25, 0.75, 1.25, 0.25, lambda w, h, f: solid(SMOKE, False)(w, h, f).put(1, 1, YELLOW[2]))

for span in range(2, 6):      # a wire link, a staple in a yellow sleeve
    p = Part(f'jumper_{span}', SMALL)
    for x in (0, span):
        p.box(x - 0.125, 0, -0.125, x + 0.125, 0.25, 0.125, lambda w, h, f: Px(w, h, STEEL[2]), 'ewns')
    p.box(-0.25, 0.25, -0.25, span + 0.25, 0.75, 0.25, {
        'u': lambda w, h, f: Px(w, h, YELLOW[1]).row(0, YELLOW[0]).col(0, YELLOW[2]).col(-1, YELLOW[2]),
        '*': lambda w, h, f: Px(w, h, YELLOW[2]).row(-1, YELLOW[3])})


# ---- transistors: the body is at the point, the leads left (gate, base), up (drain, collector) and down (source, emitter) ----

MINI = {
    'N': ['#..#', '##.#', '#.##', '#..#'], 'P': ['###', '#.#', '###', '#..'], 'J': ['..#', '..#', '#.#', '###'],
    'D': ['##.', '#.#', '#.#', '##.'], 'G': ['###', '#..', '#.#', '###'],
    'S': ['.##', '#..', '..#', '##.'], 'T': ['###', '.#.', '.#.', '.#.'],
}


def printed(paint, glyph, x, y, c):
    def f(w, h, face):
        q = paint(w, h, face)
        for j, row in enumerate(MINI[glyph]):
            for i, ch in enumerate(row):
                if ch == '#':
                    q.put(x + i, y + j, c)
        return q
    return f


def small_signal(name, glyph, ink):
    """A small standing package, flat towards its base lead, seen by its lid."""
    p = Part(name, SMALL)
    strap(p, -1.125, -0.125, -0.5, 0.125)
    strap(p, -0.125, -1.125, 0.125, -0.5)
    strap(p, -0.125, 0.5, 0.125, 1.125)
    p.box(-0.75, 0.25, -0.75, 0.5, 1.25, 0.75, on_top(solid(EPOXY, False), None), 'ewns')
    p.box(0.5, 0.25, -0.5, 0.75, 1.25, 0.5, on_top(solid(EPOXY, False), None), 'ens')
    q = printed(solid(EPOXY, False), glyph, 1, 1, ink)(6, 6, 'up')
    q.clear(5, 0).clear(5, 5)
    p.box(-0.75, 1.24, -0.75, 0.75, 1.25, 0.75, {'u': q}, 'u')


COLD, WARM_INK = '#b4d2ee', '#f2b884'
small_signal('npn', 'N', COLD)
small_signal('pnp', 'P', WARM_INK)
small_signal('jfet', 'J', INK)


def flat_pack(name, glyph, ink, half=0.75, tall=0.75):
    """A power package lying on the board, its metal tab soldered down over the far lead."""
    p = Part(name, SMALL)
    strap(p, -1.125, -0.125, -half, 0.125)
    strap(p, -0.125, half, 0.125, 1.125)
    p.box(-half, 0, -1.25, half, 0.25, -0.5, {'u': lambda w, h, f: solid(STEEL, False)(w, h, f).put(w // 2, 1, EPOXY[3]).put(w // 2 - 1, 1, EPOXY[2]),
                                              '*': lambda w, h, f: Px(w, h, STEEL[3])}, 'uewn')
    p.box(-half, 0.125, -0.625, half, 0.125 + tall, 0.75, on_top(solid(EPOXY, False), printed(solid(EPOXY, False), glyph, 2 if half > 0.8 else 1, 1, ink)))


flat_pack('nmos', 'N', COLD)
flat_pack('pmos', 'P', WARM_INK)
flat_pack('darlington', 'D', INK, 0.875)
flat_pack('igbt', 'G', INK, 0.875, 1.0)
flat_pack('scr', 'S', INK, 0.875)
flat_pack('triac', 'T', INK, 0.875)

p = Part('vfet', SMALL)
strap(p, -1.125, -0.125, -0.5, 0.125)
strap(p, -0.125, -1.125, 0.125, -0.5)
strap(p, -0.125, 0.5, 0.125, 1.125)
p.can(0, 0, 1.5, 0.125, 0.375, upright(STEEL, False), ring_top(STEEL, STEEL))
p.can(0, 0, 1.25, 0.375, 1.25, upright(STEEL), ring_top(STEEL, STEEL))
p.box(-0.875, 0.125, -0.875, -0.5, 0.375, -0.5, solid(STEEL, False), 'uwn')


# ---- chips ----------------------------------------------------------------------------------------------------------------
# a dual in-line package. Its point is the first lead of the far row; leads a pixel apart, rows three apart.

FAMILY = {'logic': BLUE, 'decoders': PURPLE, 'registers': GREEN, 'counters': OCHRE, 'analog': COPPER, 'power': RED, 'sensors': TEAL}


def leg_strip(w, h, face):
    """The shoulders ('up') or feet of a row of legs, holes between them."""
    q = Px(w, h)
    for i in range(0, w, 4):
        for y in range(h):
            if face == 'up':
                q.put(i, y, STEEL[1]).put(i + 1, y, STEEL[2] if y else STEEL[1])
            else:
                q.put(i, y, STEEL[[1, 2, 3][min(2, y)]]).put(i + 1, y, STEEL[[2, 3, 3][min(2, y)]])
    return q


def leg_side(near):
    """A leg from its side: the shoulder out of the body and the foot at its end."""
    q = Px(3, 3)
    x = 2 if near else 0
    q.rect(0, 0, 2, 0, STEEL[2]).put(x, 1, STEEL[3]).put(x, 2, STEEL[3])
    return q


def dip(name, half, r, ink, text, stripe, sheet=CHIPS, finish=None):
    p = Part(name, sheet)
    x1 = half - 1 + 0.25
    # legs, a whole row to a picture
    for z0, z1, foot, near in ((-0.25, 0.5, 'n', False), (2.5, 3.25, 's', True)):
        p.box(-0.25, 0, z0, x1, 0.75, z1, {'u': leg_strip, foot: leg_strip}, 'u' + foot)
        for i in range(half):
            p.box(i - 0.25, 0, z0, i + 0.25, 0.75, z1, {'w': leg_side(near), 'e': cut_flip(leg_side(near))}, 'ew')

    def lid(w, h, face):
        q = Px(w, h, mix(r[1], r[2], 0.75))
        q.row(0, r[0]).row(-1, r[3]).col(0, r[1], 1).col(-1, r[3], 1)
        q.put(w - 1, h - 1, r[4])
        q.put(0, 3, r[4]).put(0, 4, r[4]).put(1, 3, r[4]).put(1, 4, r[3])      # the notch
        if finish:
            return finish(q, w, h)
        for s in (text, text.lstrip('VT') if text.startswith('VT') else text):
            if text_width(s) <= w - 4:
                break
        x = max(2, (w - text_width(s) + 1) // 2 + (1 if text_width(s) < w - 5 else 0))
        q.text(s, x, 1, ink)
        if stripe:
            q.rect(2, 6, w - 2, 6, stripe[2]).put(2, 6, stripe[1])
        return q

    def side(w, h, face):
        q = Px(w, h, r[2])
        return q.row(0, r[1]).row(1, r[2]).row(2, r[3]).row(3, r[4])
    p.box(-0.25, 0.25, 0.5, x1, 1.25, 2.5, on_top(side, lid))


def cut_flip(q):
    out = Px(q.w, q.h)
    out.im = q.im.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    return out


CHIP = """
shift_register 14 registers VT4194|dual_flip_flop 14 registers VT4074|register 14 registers VT4173|adder 16 decoders VT4283
mux 16 decoders VT4157|prom 16 decoders VT7416|opamp 8 analog VT358|timer 8 analog VT555|dual_timer 14 analog VT556
opamp_single 8 analog VT741|opamp_quad 14 analog VT324|opamp_jfet 8 analog VT072|comparator_dual 8 analog VT393
comparator_quad 14 analog VT339|audio_amp 8 analog VT386|bar_driver 18 analog VT3914|analog_switch 14 analog VT14066
analog_mux 16 analog VT14051|darlington_array 16 power VT2003|motor_driver 16 power VT293|quad_nand 14 logic VT4000
quad_nor 14 logic VT4002|hex_inverter 14 logic VT4004|quad_and 14 logic VT4008|triple_nand3 14 logic VT4010
hex_schmitt 14 logic VT4014|dual_nand4 14 logic VT4020|quad_or 14 logic VT4032|quad_xor 14 logic VT4086
quad_schmitt_nand 14 logic VT4132|quad_buffer 14 logic VT4125|octal_buffer 20 logic VT4244|bus_transceiver 20 logic VT4245
decoder_3to8 16 decoders VT4138|dual_decoder_2to4 16 decoders VT4139|selector_8to1 16 decoders VT4151
priority_encoder 16 decoders VT4148|magnitude_comparator 16 decoders VT4085|segment_driver 16 decoders VT14511
shift_register_8 16 registers VT4595|parallel_load_register 16 registers VT4165|serial_in_register 14 registers VT4164
octal_latch 20 registers VT4373|octal_flip_flop 20 registers VT4374|dual_jk 16 registers VT14027|counter_4bit 16 counters VT4161
decade_counter 14 counters VT4090|johnson_counter 16 counters VT14017|ripple_counter 16 counters VT14040
oscillator_counter 16 counters VT14060"""
for line in CHIP.strip().replace('\n', '|').split('|'):
    name, leads, family, text = line.split()
    dip(name, int(leads) // 2, EPOXY, INK, text, FAMILY[family])


# the big ones of a computer: rows six apart, each as it was in its day

def wide(name, half, r, lid):
    p = Part(name, COMPUTER)
    x1 = half - 1 + 0.25
    for z0, z1, foot, near in ((-0.25, 0.5, 'n', False), (5.5, 6.25, 's', True)):
        p.box(-0.25, 0, z0, x1, 0.75, z1, {'u': leg_strip, foot: leg_strip}, 'u' + foot)
        for i in range(half):
            p.box(i - 0.25, 0, z0, i + 0.25, 0.75, z1, {'w': leg_side(near), 'e': cut_flip(leg_side(near))}, 'ew')

    def side(w, h, face):
        return Px(w, h, r[2]).row(0, r[1]).row(2, r[3]).row(3, r[4])

    def top(w, h, face):
        q = solid(r)(w, h, face)
        for y in (8, 9, 10, 11):                                                # the notch
            q.put(0, y, r[4]).put(1, y, r[3] if y in (8, 11) else r[4])
        return lid(q, w, h)
    p.box(-0.25, 0.25, 0.5, x1, 1.25, 5.5, on_top(side, top))
    return p


def gold_lid(q, w, h):
    """White ceramic with a gold lid over the die, and gold run into the first corner."""
    q.rect(21, 3, 40, 16, BRASS[2]).rect(21, 3, 39, 3, BRASS[0]).rect(21, 3, 21, 15, BRASS[1])
    q.rect(22, 4, 39, 15, mix(BRASS[1], BRASS[2], 0.5)).rect(21, 16, 40, 16, BRASS[3]).rect(40, 4, 40, 16, BRASS[3])
    for i in range(9):
        q.put(25 + i, 13 - i, BRASS[0]).put(26 + i, 13 - i, BRASS[0])
    q.rect(3, 14, 20, 14, BRASS[1]).rect(3, 15, 3, 17, BRASS[1])
    return q.text('65', 6, 7, NAVY).text('C02', 45, 7, NAVY)


def memory_lid(q, w, h):
    return q.text('VT62256', 8, 5, INK).rect(8, 13, w - 5, 13, CREAM[2]).rect(8, 14, w - 5, 14, CREAM[3])


def window_lid(q, w, h):
    """The die shows through a round window of quartz."""
    wide_at = [6, 8, 10, 12, 12, 14, 14, 14, 14, 14, 14, 12, 12, 10, 8, 6]
    for j, n in enumerate(wide_at):
        x = 27 - n // 2
        q.rect(x, 2 + j, x + n - 1, 2 + j, WHITE[2] if j < 8 else WHITE[3])
    for j, n in enumerate(wide_at[2:-2]):
        n -= 2
        q.rect(27 - n // 2, 4 + j, 27 + n // 2 - 1, 4 + j, SMOKE[4])
    q.rect(23, 6, 30, 13, TEAL[2]).rect(24, 7, 26, 9, BRASS[2]).rect(28, 7, 29, 12, TEAL[1]).rect(24, 11, 26, 12, PURPLE[2])
    q.put(23, 5, SKY[0]).put(24, 5, SKY[0]).put(22, 6, SKY[0]).put(22, 7, SKY[1])
    return q.text('VT', 7, 7, INK).text('256', 40, 7, INK)


NAVY = BLUE[4]
wide('processor', 16, WHITE, gold_lid)
wide('ram', 14, EPOXY, memory_lid)
wide('eprom', 14, SLATE, window_lid)
dip('serial_port', 9, EPOXY, INK, 'VT6850', BRASS, COMPUTER)
dip('microcontroller', 7, EPOXY, INK, 'VT430', BRASS, COMPUTER)



def own_lid(q, w, h):
    """A player's own chip: its die under a gold lid, on which the game writes its name; gold runs out to the first lead."""
    inset = 3 if w < 20 else 4 if h < 10 else 8
    x0, x1, y0, y1 = inset, w - 1 - inset + (inset > 3), 1 if h < 10 else 3, h - 2 if h < 10 else h - 4
    q.rect(x0, y0, x1, y1, mix(BRASS[1], BRASS[2], 0.5)).rect(x0, y0, x1, y0, BRASS[0]).rect(x0, y0, x0, y1, BRASS[1])
    q.rect(x0, y1, x1, y1, BRASS[3]).rect(x1, y0 + 1, x1, y1, BRASS[3])
    return q.rect(1, h - 2, x0 - 1, h - 2, BRASS[2]).put(1, h - 3, BRASS[2])


for n in (8, 14, 20):
    dip('custom_%d' % n, n // 2, SMOKE, INK, '', None, COMPUTER, own_lid)
wide('custom_28', 14, SMOKE, own_lid)

p = Part('clock', COMPUTER)          # an oscillator in its can, on four leads in a row
for x in range(4):
    leg(p, x, 0, 0.25)
p.box(-0.5, 0.125, -0.875, 3.5, 0.25, 0.875, lambda w, h, f: Px(w, h, STEEL[1] if f == 'up' else STEEL[3]))
p.box(-0.375, 0.25, -0.75, 3.375, 1.25, 0.75, on_top(solid(STEEL, False), lambda w, h, f: solid(STEEL, False)(w, h, f)
      .text('1799', (w - text_width('1799')) // 2, 1, BLUE[4]).put(1, h - 2, EPOXY[3])))


def opto():
    p = Part('optocoupler', CHIPS)
    r = WHITE
    for z0, z1, foot, near in ((-0.25, 0.5, 'n', False), (2.5, 3.25, 's', True)):
        p.box(-0.25, 0, z0, 1.25, 0.75, z1, {'u': leg_strip, foot: leg_strip}, 'u' + foot)
        for i in range(2):
            p.box(i - 0.25, 0, z0, i + 0.25, 0.75, z1, {'w': leg_side(near), 'e': cut_flip(leg_side(near))}, 'ew')
    p.box(-0.375, 0.25, 0.5, 1.375, 1.25, 2.5, on_top(solid(r, False), lambda w, h, f: solid(r, False)(w, h, f).rows(
        2, ['.rR....', '.RR.kk.', '.rR.kk.', '....kk.'], {'r': RED[1], 'R': RED[2], 'k': EPOXY[2]}).put(1, 6, r[4])))


opto()


# ---- three leads in a row: middle at x = 1 --------------------------------------------------------------------------------

def regulator(name, text):
    """A power package standing behind its leads, its cooling tab over the top."""
    p = Part(name, SMALL)
    for x in (0, 1, 2):
        leg(p, x, 0, 0.5, w=0.375)
    p.box(-0.5, 0.375, -0.375, 2.5, 2.125, 0.375, {
        's': lambda w, h, f: solid(EPOXY, False)(w, h, f).text(text, (w - text_width(text)) // 2, 1, INK),
        '*': solid(EPOXY, False)}, 'uews')
    p.box(-0.5, 0.375, -0.625, 2.5, 3.0, -0.375, {
        's': lambda w, h, f: solid(STEEL, False)(w, h, f).rect(5, 1, 6, 2, EPOXY[4]).put(6, 2, EPOXY[2]).rect(1, 4, 10, 9, STEEL[4]),
        'n': solid(STEEL), '*': lambda w, h, f: solid(STEEL, False)(w, h, f)})


regulator('regulator_5v', '05')
regulator('regulator_12v', '12')
regulator('regulator_neg5v', '-05')
regulator('regulator_adj', '317')
regulator('regulator_3v3', '3.3')


def three_lead(name, text, stripe):
    p = Part(name, SMALL)
    for x in (0, 1, 2):
        leg(p, x, 0, 0.375)
    q = Px(11, 7, mix(EPOXY[1], EPOXY[2], 0.7)).row(0, EPOXY[0]).col(0, EPOXY[1], 1).col(-1, EPOXY[3], 1).row(-1, stripe[2])
    q.text(text, (11 - text_width(text) + 1) // 2, 1, INK)
    p.box(-0.375, 0.25, -0.875, 2.375, 1.25, 0.875, on_top(lambda w, h, f: solid(EPOXY, False)(w, h, f), q))


three_lead('temp_sensor', '35', TEAL)
three_lead('shunt_reference', '431', RED)

p = Part('pot', SMALL)
p.box(0.125, 0, -0.875, 1.875, 0.75, 0.875, on_top(solid(BLUE, False), lambda w, h, f: solid(BLUE, False)(w, h, f)
      .put(1, 1, STEEL[1]).put(5, 1, STEEL[1]).put(1, 5, STEEL[1]).put(5, 5, STEEL[2])))
p = Part('pot_knob', SMALL)      # about the point it turns on; points at +z
p.can(0, 0, 1.25, 0, 0.75, lambda w, h, f: upright(CREAM)(w, h, f), lambda w, h, f: ring_top(CREAM, CREAM)(w, h, f)
      .put(2, 4, RED[2]).put(2, 3, RED[2]).put(2, 2, RED[3]))

p = Part('slide_switch', SMALL)
p.box(-0.375, 0, -0.5, 2.375, 0.75, 0.5, on_top(solid(STEEL, False), lambda w, h, f: solid(STEEL, False)(w, h, f)
      .rect(2, 1, w - 3, h - 2, EPOXY[4])))
p = Part('slide_nub', SMALL)
p.box(-0.375, 0, -0.25, 0.375, 0.625, 0.25, on_top(solid(EPOXY, False), lambda w, h, f: Px(w, h, EPOXY[1]).col(0, EPOXY[0]).col(-1, EPOXY[2])))

p = Part('rgb_led', SMALL)
for x in range(4):
    leg(p, x, 0, 0.25)
p.can(1.5, 0, 1.75, 0.125, 0.375, upright(WHITE, False), ring_top(WHITE, WHITE))
p.can(1.5, 0, 1.25, 0.375, 1.5, upright(WHITE), ring_top(WHITE, WHITE))
p.box(1.25, 1.5, -0.25, 1.75, 1.75, 0.25, lambda w, h, f: Px(w, h, WHITE[0]).put(0, 0, RED[1]).put(w - 1, 0, GREEN[1]).put(0, h - 1, BLUE[1]))
p = Part('rgb_lit', LIGHT)
p.can(1.5, 0, 1.25, 0.375, 1.5, upright(hot), ring_top(hot, hot))
p.box(1.25, 1.5, -0.25, 1.75, 1.75, 0.25, lambda w, h, f: Px(w, h, hot[0] if f == 'up' else hot[1]))
p.over(1.5, 0)


# ---- hand controls ------------------------------------------------------------------------------------------------------------

p = Part('switch', SMALL)
p.box(-0.25, 0, -0.5, 1.25, 0.625, 0.5, solid(BAKELITE, False))
p.box(-0.125, 0.625, -0.375, 1.125, 0.75, 0.375, on_top(lambda w, h, f: Px(w, h, STEEL[3]), lambda w, h, f: solid(STEEL, False)(w, h, f)
      .rect(1, 1, 3, 1, EPOXY[4])))
p = Part('switch_lever', SMALL)     # from the point it tips about
p.box(-0.125, 0, -0.125, 0.125, 1.0, 0.125, solid(STEEL, False))
p.box(-0.1875, 0.875, -0.1875, 0.1875, 1.25, 0.1875, lambda w, h, f: solid(STEEL, False)(w, h, f) if f != 'up' else Px(w, h, STEEL[0]))

p = Part('button', SMALL)
p.box(0.0, 0, -0.5, 1.0, 0.5, 0.5, on_top(solid(EPOXY, False), lambda w, h, f: solid(STEEL, False)(w, h, f)))
p = Part('button_cap', SMALL)
p.box(-0.375, 0, -0.375, 0.375, 0.5, 0.375, solid(RED, False))

p = Part('key', LARGE)
p.box(-0.5, 0, -0.75, 2.75, 0.375, 0.75, solid(BAKELITE))
for z in (-0.5, 0.25):
    p.box(-0.125, 0.375, z, 0.375, 1.25, z + 0.25, solid(BRASS, False))
p.box(1.25, 0.375, -0.25, 1.75, 0.625, 0.25, solid(STEEL, False))
p = Part('key_lever', LARGE)        # from its pivot at the first post, along +x
p.box(-0.375, -0.125, -0.25, 2.0, 0.125, 0.25, solid(BRASS, False))
p.can(1.875, 0, 1.0, 0.125, 0.5, upright(EPOXY, False), ring_top(EPOXY, EPOXY))


# ---- glass: tubes and lamps ------------------------------------------------------------------------------------------------------

def plates(w, h, face):
    """An anode: grey nickel, ribbed, a seam down it."""
    r = ['#a8aca8', '#868b8b', '#686e72', '#4e545a', '#383d44']
    q = solid(r, False)(w, h, face)
    if face != 'up' and h > 3:
        q.row(2, r[3], 1, w - 2)
        q.row(h - 3, r[3], 1, w - 2)
        q.row(3, r[1], 1, w - 2)
    return q


def silvered(w, h, face):
    q = upright(STEEL)(w, h, face)
    return q


def tube(name, h, d=1.5, base=BAKELITE):
    """A valve: a bakelite foot, the works on their mica, a silvered tip where the getter fired."""
    p = Part(name, LARGE)
    p.can(0, 0, d, 0, 0.5, upright(base), ring_top(base, base))
    a = d / 2 - 0.375
    p.box(-a, 0.75, -a, a, 0.875, a, lambda w, h, f: Px(w, h, CREAM[1] if f == 'up' else CREAM[3]))
    p.box(-a + 0.125, 0.875, -0.25, a - 0.125, h - 1.0, 0.25, plates)
    p.box(-a, h - 1.0, -a, a, h - 0.875, a, lambda w, h, f: Px(w, h, CREAM[0] if f == 'up' else CREAM[2]))
    p.can(0, 0, d - 0.5, h - 0.375, h, silvered, ring_top(STEEL, STEEL))
    g = Part(name + '_glass', GLASS_T)
    g.can(0, 0, d, 0.5, h - 0.25, glass, lambda w, h, f: Px(w, h).rect(0, 0, w - 1, h - 1, '#d8ecee', 70))


tube('triode', 3.5)
tube('pentode', 4.25)
tube('thyratron', 3.75, base=EPOXY)
p = Part('regulator', LARGE)
p.can(0.5, 0, 1.25, 0, 0.5, upright(BAKELITE), ring_top(BAKELITE, BAKELITE))
p.box(0.25, 0.75, -0.25, 0.75, 2.5, 0.25, plates)
p.can(0.5, 0, 0.75, 2.875, 3.125, silvered, solid(STEEL, False))
p = Part('regulator_glass', GLASS_T)
p.can(0.5, 0, 1.25, 0.5, 2.875, glass, lambda w, h, f: Px(w, h).rect(0, 0, w - 1, h - 1, '#d8ecee', 70))
p = Part('barretter', LARGE)
p.can(1, 0, 1.5, 0, 0.5, upright(EPOXY), ring_top(EPOXY, EPOXY))
p.box(0.875, 0.5, -0.125, 1.125, 2.625, 0.125, solid(STEEL, False))
for i, y in enumerate((0.75, 1.25, 1.75, 2.25)):
    p.box(0.625, y, -0.0625, 1.375, y + 0.125, 0.0625, lambda w, h, f: Px(w, h, IRON[1]))
p.can(1, 0, 1.0, 3.0, 3.25, silvered, ring_top(STEEL, STEEL))
p = Part('barretter_glass', GLASS_T)
p.can(1, 0, 1.5, 0.5, 3.0, glass, lambda w, h, f: Px(w, h).rect(0, 0, w - 1, h - 1, '#d8ecee', 70))
p = Part('bulb', LARGE)
p.can(1, 0, 1.0, 0, 0.75, lambda w, h, f: upright(BRASS)(w, h, f).row(1, BRASS[3]), ring_top(BRASS, BRASS))
p.box(0.8125, 0.75, -0.0625, 0.9375, 1.375, 0.0625, lambda w, h, f: Px(w, h, STEEL[3]))
p.box(1.0625, 0.75, -0.0625, 1.1875, 1.375, 0.0625, lambda w, h, f: Px(w, h, STEEL[3]))
p.box(0.75, 1.375, -0.125, 1.25, 1.5, 0.125, lambda w, h, f: Px(w, h, STEEL[1]))
p = Part('bulb_glass', GLASS_T)
p.can(1, 0, 1.5, 0.75, 2.0, glass, lambda w, h, f: Px(w, h).rect(0, 0, w - 1, h - 1, '#d8ecee', 50).rect(1, 1, 2, 1, '#ffffff', 170))
p.can(1, 0, 1.0, 2.0, 2.25, glass, lambda w, h, f: Px(w, h).rect(0, 0, w - 1, h - 1, '#eef8f8', 90))

p = Part('fuse', SMALL)
for x in (0.0, 2.0):
    p.box(x - 0.25, 0, -0.5, x + 0.25, 0.25, 0.5, solid(STEEL, False))
    p.box(x - 0.25, 0.25, -0.375, x + 0.25, 1.0, 0.375, solid(BRASS, False))
p = Part('fuse_wire', SMALL)
p.box(0.25, 0.5625, -0.0625, 1.75, 0.6875, 0.0625, lambda w, h, f: Px(w, h, STEEL[1]))
p = Part('fuse_blown', SMALL)
p.box(0.25, 0.5, -0.0625, 0.625, 0.6875, 0.0625, lambda w, h, f: Px(w, h, CHAR[1]))
p.box(1.375, 0.5, -0.0625, 1.75, 0.6875, 0.0625, lambda w, h, f: Px(w, h, CHAR[1]))
p.box(0.75, 0.3125, -0.1875, 1.25, 0.8125, 0.1875, solid(CHAR, False))
p = Part('fuse_glass', GLASS_T)
p.box(0.25, 0.3125, -0.3125, 1.75, 0.9375, 0.3125, glass)


# ---- relays ----------------------------------------------------------------------------------------------------------------------------

def winding(r=COPPER, tape=None):
    """Turns of enamelled wire, side by side across the face's width."""
    def paint(w, h, face):
        q = Px(w, h)
        for x in range(w):
            k = [1, 2, 3][x % 3] if face != 'up' else [0, 1, 3][x % 3]
            for y in range(h):
                q.put(x, y, r[min(4, k + (1 if y == h - 1 and face != 'up' else 0))])
        return q
    return paint


def turns(r=COPPER):
    """The same, stacked up the face's height: a coil standing on end."""
    def paint(w, h, face):
        q = Px(w, h)
        for y in range(h):
            for x, k in enumerate(tones(w)):
                q.put(x, y, r[min(4, k + (0 if y % 2 else 1))])
        return q
    return paint


def relay(name, x1, poles):
    p = Part(name, LARGE)
    p.box(-1.375, 0, -1.375, x1, 0.5, 1.375, solid(EPOXY, False))
    p.can(-0.5, 0, 1.25, 0.5, 1.75, turns(), ring_top(IRON, IRON))
    for i in range(poles):
        p.box(0.75 + i, 0.5, -0.875, 1.0 + i, 1.75, -0.625, solid(BRASS, False))
        p.box(0.75 + i, 0.5, 0.625, 1.0 + i, 1.375, 0.875, solid(BRASS, False))
    g = Part(name + '_glass', GLASS_T)
    g.box(-1.25, 0.5, -1.25, x1 - 0.125, 2.5, 1.25, lambda w, h, f: case(w, h, f))


def case(w, h, face):
    """A clear plastic cover, bluish, brighter along its edges."""
    q = Px(w, h).rect(0, 0, w - 1, h - 1, '#a8c8dc', 44)
    q.rect(0, 0, w - 1, 0, '#eef8fc', 170).rect(0, 0, 0, h - 1, '#d8ecf4', 130).rect(w - 1, 1, w - 1, h - 1, '#6c8ea4', 130)
    if face != 'up':
        q.rect(0, h - 1, w - 1, h - 1, '#5c7c94', 140)
    else:
        q.rect(1, h - 1, w - 1, h - 1, '#6c8ea4', 130)
    for k in range(min(w, h) - 3):
        if 2 + k < w - 1:
            q.put(2 + k, max(1, h // 2 - k), '#ffffff', 110)
    return q


relay('relay', 1.375, 1)
relay('relay_dpdt', 2.375, 2)
for name, x1 in (('relay_armature', 1.125), ('relay_dpdt_armature', 2.125)):
    p = Part(name, LARGE)       # rests on the coil's core when pulled
    p.box(-1.125, 0, -0.375, 0.5, 0.25, 0.375, solid(STEEL, False))
    p.box(0.5, 0.0, -0.875, x1, 0.1875, 0.875, solid(BRASS, False))


# ---- meters: the dial's top is towards the first lead --------------------------------------------------------------------------------

def dial(letter, ink, r=BRASS):
    """9 x 9: a brass bezel round a cream face, a scale of ticks, red at its end; turned so that up is -x."""
    q = solid(r, False)(9, 9, 'up')
    q.rect(1, 1, 7, 7, CREAM[1]).row(1, CREAM[3], 1, 7).col(1, CREAM[2], 2, 7)
    for x, y in ((1, 4), (2, 3), (3, 2), (4, 2), (5, 2)):
        q.put(x, y, BAKELITE[3])
    q.put(6, 3, RED[2]).put(7, 4, RED[2])
    q.rect(3, 7, 5, 7, ink)
    out = Px(9, 9)
    out.im = q.im.transpose(Image.Transpose.ROTATE_90)
    return out


for name, ink, body in (('voltmeter', RED[2], BAKELITE), ('ammeter', BLUE[2], BAKELITE), ('rf_ammeter', PURPLE[2], EPOXY)):
    p = Part(name, LARGE)
    p.box(-0.125, 0, -1.125, 2.125, 0.75, 1.125, solid(body, False), 'ewns')
    p.box(-0.125, 0.75, -1.125, 2.125, 1.125, 1.125, {'u': dial(name[0], ink, BRASS if name != 'rf_ammeter' else STEEL),
                                                       '*': solid(BRASS if name != 'rf_ammeter' else STEEL, False)})
p = Part('meter_needle', LARGE)     # from its pivot, along -x
p.box(-1.125, 0, -0.0625, 0.0, 0.0625, 0.0625, lambda w, h, f: Px(w, h, '#241c1a'), 'uewns')
p.can(0, 0, 0.75, 0, 0.125, upright(BAKELITE, False), solid(BAKELITE, False))
p = Part('meter_glass', GLASS_T)
p.box(0.125, 0.875, -0.875, 1.875, 1.3125, 0.875, {'u': lambda w, h, f: Px(w, h).rect(0, 0, w - 1, h - 1, '#e0f0f4', 26)
      .put(1, 3, '#ffffff', 150).put(2, 2, '#ffffff', 150).put(3, 1, '#ffffff', 150).put(1, 4, '#ffffff', 80).put(4, 1, '#ffffff', 80)}, 'u')

p = Part('display', LARGE)          # a stepping digit wheel; its window is where digit_* goes
p.box(-0.625, 0, -1.125, 1.375, 1.5, 1.125, on_top(solid(BAKELITE, False), lambda w, h, f: solid(BAKELITE, False)(w, h, f)
      .rect(1, 0, 7, 8, BRASS[2]).rect(1, 0, 6, 0, BRASS[0]).rect(1, 0, 1, 7, BRASS[1]).rect(2, 1, 6, 7, BAKELITE[4])))
for n in range(10):
    p = Part(f'digit_{n}', LARGE)   # lies in the window, reading along +x; the point is its middle
    p.box(-0.625, 0, -0.875, 0.625, 0.03, 0.875, {'u': lambda w, h, f: Px(w, h, CREAM[1]).row(0, CREAM[3]).row(-1, CREAM[3])
          .row(1, CREAM[2]).row(-2, CREAM[2]).col(0, CREAM[2]).text(str(n), 1, 1, '#2c211c')}, 'u')


# ---- things that make or take sound -------------------------------------------------------------------------------------------------------

p = Part('buzzer', LARGE)
p.can(1, 0, 2.25, 0, 1.375, upright(EPOXY), lambda w, h, f: ring_top(EPOXY, EPOXY)(w, h, f).rect(3, 3, 5, 5, EPOXY[1])
      .rect(4, 4, 4, 4, '#0e0e12').put(3, 3, EPOXY[0]).put(5, 5, EPOXY[3]).put(2, 6, CREAM[1]).put(1, 6, CREAM[1]).put(3, 6, CREAM[1]).put(2, 5, CREAM[1]).put(2, 7, CREAM[1]))

def grille(n):
    q = ring_top(STEEL, EPOXY)(n, n, 'up')
    for y in range(2, n - 2):
        for x in range(2, n - 2):
            if (x + y) % 2 == 0:
                q.put(x, y, STEEL[2])
    return q


p = Part('microphone', LARGE)
p.can(1, 0, 2.25, 0, 1.0, upright(STEEL), lambda w, h, f: grille(w))


p = Part('speaker', LARGE)
p.box(-0.25, 0, -1.25, 2.25, 0.5, 1.25, lambda w, h, f: solid(IRON, False)(w, h, f), 'ewns')
q = solid(STEEL, False)(10, 10, 'up')
for x, y in ((0, 0), (9, 0), (0, 9), (9, 9)):
    q.put(x, y, STEEL[3])
q.rect(1, 1, 8, 8, IRON[3])
p.box(-0.25, 0.5, -1.25, 2.25, 0.625, 1.25, {'u': q, '*': lambda w, h, f: Px(w, h, STEEL[2])})
p = Part('speaker_cone', LARGE)     # its middle is the point; it moves with what it plays


def cone(w, h, face):
    q = Px(w, h)
    for y in range(h):
        for x in range(w):
            d = math.hypot(x - 3.5, y - 3.5)
            lit = (x - 3.5) + (y - 3.5) < 0
            q.put(x, y, PAPER[4] if d > 3.4 else PAPER[2 if lit else 1] if d > 2.4 else PAPER[3 if lit else 2] if d > 1.5 else (EPOXY[1] if lit else EPOXY[3]))
            if d > 4.4:
                q.clear(x, y)
    return q


p.box(-1.0, 0, -1.0, 1.0, 0.125, 1.0, {'u': cone, '*': None}, 'u')
p.box(-0.25, 0.125, -0.25, 0.25, 0.25, 0.25, solid(EPOXY, False))

p = Part('headphones', LARGE)
for x in (0.0, 2.0):
    p.can(x, 0, 1.25, 0, 0.75, upright(EPOXY), ring_top(BAKELITE, EPOXY, EPOXY[4]))
for x0, x1, y0, y1 in ((-0.125, 0.125, 0.75, 1.25), (1.875, 2.125, 0.75, 1.25), (0.125, 0.375, 1.25, 1.5), (1.625, 1.875, 1.25, 1.5), (0.375, 1.625, 1.5, 1.75)):
    p.box(x0, y0, -0.25, x1, y1, 0.25, lambda w, h, f: solid(STEEL, False)(w, h, f))


# ---- the radio bench --------------------------------------------------------------------------------------------------------------------------

def vane(w, h, face):
    return Px(w, h, BRASS[1] if face == 'up' else BRASS[3]).put(0, 0, BRASS[0])


p = Part('varcap', LARGE)
p.box(-0.25, 0, -0.875, 2.25, 0.25, 0.875, solid(BAKELITE, False))
for x in (-0.25, 2.0):
    p.box(x, 0.25, -0.75, x + 0.25, 1.75, 0.75, solid(BRASS, False))
for i in range(4):
    p.box(0.125, 0.5 + 0.3125 * i, -0.75, 1.875, 0.5625 + 0.3125 * i, 0.0, vane)
p = Part('varcap_rotor', LARGE)     # turns about its point
p.box(-0.125, 0.25, -0.125, 0.125, 2.0, 0.125, solid(STEEL, False))
for i in range(3):
    p.box(-0.75, 0.65 + 0.3125 * i, 0, 0.75, 0.7125 + 0.3125 * i, 0.75, lambda w, h, f: Px(w, h, STEEL[1] if f == 'up' else STEEL[3]))
p.can(0, 0, 1.0, 2.0, 2.5, upright(BAKELITE), lambda w, h, f: ring_top(BAKELITE, BAKELITE)(w, h, f).put(1, 3, CREAM[0]).put(1, 2, CREAM[0]))

p = Part('coil', LARGE)
p.box(0.0, 0.375, -0.625, 2.0, 1.625, 0.625, {'u': winding(), '*': winding()}, 'uns')
for x in (-0.25, 2.0):
    p.box(x, 0, -0.75, x + 0.25, 2.0, 0.75, solid(BAKELITE, False))
p.box(-0.25, 2.0, -0.125, 2.25, 2.25, 0.125, solid(BRASS, False))
p = Part('coil_slider', LARGE)
p.box(-0.25, 1.625, -0.25, 0.25, 2.375, 0.25, solid(BRASS, False))
p.box(-0.125, 2.375, -0.125, 0.125, 2.75, 0.125, solid(CREAM, False))

p = Part('coupler', LARGE)
p.box(-0.25, 0, -0.5, 2.25, 0.25, 1.5, solid(BAKELITE, False))
for x in (0.0, 1.5):
    p.box(x, 0.25, -0.375, x + 0.5, 2.0, 1.375, {'*': turns(), 'n': winding(), 's': winding(), 'u': winding()})
p = Part('coupler_rotor', LARGE)
p.box(-0.125, 0.25, -0.125, 0.125, 2.25, 0.125, solid(STEEL, False))
p.box(-0.5, 0.625, -0.25, 0.5, 1.75, 0.25, {'*': turns(OCHRE)})
p.can(0, 0, 1.0, 2.25, 2.75, upright(BAKELITE), lambda w, h, f: ring_top(BAKELITE, BAKELITE)(w, h, f).put(1, 3, CREAM[0]).put(1, 2, CREAM[0]))

p = Part('crystal', LARGE)
p.box(-0.25, 0, -0.5, 2.25, 0.25, 0.5, solid(BAKELITE, False))
p.can(1.625, 0, 1.0, 0.25, 0.75, upright(BRASS), ring_top(BRASS, EPOXY))
p.box(1.375, 0.625, -0.25, 1.875, 1.0, 0.25, lambda w, h, f: Px(w, h, STEEL[3]).put(0, 0, STEEL[0]).put(w - 1, h - 1, STEEL[4]).put(w - 1, 0, STEEL[2]))
p.box(0.0, 0.25, -0.1875, 0.375, 1.5, 0.1875, solid(BRASS, False))
p.box(0.375, 1.25, -0.0625, 1.375, 1.375, 0.0625, lambda w, h, f: Px(w, h, STEEL[1]))
p.box(1.375, 1.0, -0.0625, 1.5, 1.375, 0.0625, lambda w, h, f: Px(w, h, STEEL[1]))
p.box(-0.375, 1.1875, -0.1875, 0.0, 1.5625, 0.1875, solid(CREAM, False))

p = Part('spark_gap', LARGE)
p.box(-0.5, 0, -0.5, 2.5, 0.25, 0.5, solid(BAKELITE, False))
for s in (-1, 1):
    x = 1 + s * 0.875
    p.box(x - 0.25, 0.25, -0.25, x + 0.25, 1.25, 0.25, lambda w, h, f: Px(w, h, WHITE[1]).row(1, WHITE[3]).row(3, WHITE[3]).col(0, WHITE[0], 0, 0))
    p.box(x - 0.25, 1.25, -0.25, x + 0.25, 1.75, 0.25, solid(BRASS, False))
    a, b = sorted((1 + s * 0.625, 1 + s * 0.1875))
    p.box(a, 1.3125, -0.1875, b, 1.6875, 0.1875, solid(BRASS, False))

p = Part('coherer', LARGE)
p.box(-0.25, 0, -0.375, 2.25, 0.25, 1.375, solid(BAKELITE, False))
for x in (-0.125, 1.75):
    p.box(x, 0.25, -0.25, x + 0.375, 0.75, 0.25, solid(BRASS, False))
p.box(0.25, 0.4375, -0.125, 0.75, 0.625, 0.125, solid(STEEL, False))
p.box(1.25, 0.4375, -0.125, 1.75, 0.625, 0.125, solid(STEEL, False))
p.box(0.75, 0.375, -0.125, 1.25, 0.5, 0.125, lambda w, h, f: Px(w, h, IRON[2]).put(0, 0, IRON[0]))
p.can(1, 1, 0.75, 0.25, 1.25, turns(), solid(IRON, False))
p = Part('coherer_glass', GLASS_T)
p.box(0.125, 0.25, -0.25, 1.875, 0.75, 0.25, glass)
p = Part('coherer_hammer', LARGE)
p.box(0.875, 1.25, -0.125, 1.125, 1.375, 1.25, solid(STEEL, False))
p.box(0.8125, 1.0, -0.1875, 1.1875, 1.25, 0.1875, solid(BRASS, False), 'uewns')

p = Part('search_coil', LARGE)
q = Px(9, 9)
for y in range(9):
    for x in range(9):
        if ROUND[9][y] > 0 and (9 - ROUND[9][y]) // 2 <= x < (9 + ROUND[9][y]) // 2 and not (2 < x < 6 and 2 < y < 6) and not (
                x in (2, 6) and 3 <= y <= 5) and not (y in (2, 6) and 3 <= x <= 5):
            q.put(x, y, COPPER[(x + 2 * y) % 3 + (1 if x + y > 9 else 0)])
rings = Px(9, 2).row(0, COPPER[1]).row(1, COPPER[3])
p.box(-0.125, 0, -1.125, 2.125, 0.5, 1.125, {'u': q}, 'u')
for i, (x0, z0, x1, z1) in enumerate(((0.375, -1.125, 1.625, -1.125), (0.375, 1.125, 1.625, 1.125))):
    p.box(x0, 0, z0 - 0.001, x1, 0.5, z0 + 0.001, turns(COPPER), 'n' if i == 0 else 's')
for x, f in ((-0.125, 'w'), (2.125, 'e')):
    p.box(x - 0.001, 0, -0.625, x + 0.001, 0.5, 0.625, turns(COPPER), f)
for x0, z0, fs in ((0.125, -0.875, 'wn'), (0.125, 0.625, 'ws'), (1.625, -0.875, 'en'), (1.625, 0.625, 'es')):
    p.box(x0, 0, z0, x0 + 0.25, 0.5, z0 + 0.25, turns(COPPER), fs)
p.box(0.125, 0, -0.125, 0.5, 0.25, 0.125, solid(STEEL, False))
p.box(1.5, 0, -0.125, 1.875, 0.25, 0.125, solid(STEEL, False))


# ---- larger blocks --------------------------------------------------------------------------------------------------------------------------------

p = Part('resistor_network', LARGE)
for x in range(9):
    leg(p, x, 0, 0.25)
p.box(-0.375, 0.25, -0.375, 8.375, 1.5, 0.375, {
    'u': lambda w, h, f: solid(OCHRE, False)(w, h, f).put(1, 1, WHITE[0]),
    '*': lambda w, h, f: solid(OCHRE, False)(w, h, f) if f in ('east', 'west') else
    solid(OCHRE)(w, h, f).put(2, 2, WHITE[0]).put(3, 2, WHITE[1])})


def laminated(w, h, face):
    q = solid(IRON, False)(w, h, face)
    for y in range(1, h - 1):
        if y % 2:
            q.row(y, IRON[3], 1, w - 2)
    return q


p = Part('transformer', LARGE)       # leads at x 0 and 3, z 0 and 2
p.box(-0.25, 0, -0.5, 3.25, 0.375, 2.5, solid(BAKELITE, False))
p.box(0.0, 0.375, -0.25, 3.0, 0.875, 2.25, laminated)
p.box(0.0, 1.875, -0.25, 3.0, 2.375, 2.25, {'*': laminated, 'u': lambda w, h, f: solid(IRON)(w, h, f).put(1, 1, BRASS[1]).put(w - 2, 1, BRASS[1])
      .put(1, h - 2, BRASS[1]).put(w - 2, h - 2, BRASS[1])})
for x in (0.0, 2.5):
    p.box(x, 0.875, -0.25, x + 0.5, 1.875, 2.25, laminated, 'ewns')
p.box(0.5, 0.875, -0.375, 2.5, 1.875, 2.375, lambda w, h, f: solid(TAPE, False)(w, h, f).row(1, TAPE[1]), 'ns')

p = Part('quartz', LARGE)
leg(p, 0, 0, 0.25)
leg(p, 2, 0, 0.25)
p.box(-0.25, 0.125, -0.5, 2.25, 0.25, 0.5, lambda w, h, f: Px(w, h, STEEL[1] if f == 'up' else STEEL[3]))
p.box(-0.125, 0.25, -0.375, 2.125, 1.125, 0.375, {'*': solid(STEEL, False), 's': lambda w, h, f: solid(STEEL, False)(w, h, f).rect(2, 1, 6, 1, STEEL[4])})

p = Part('bridge', LARGE)            # leads at x 0 and 2, z 0 and 2
for x in (0, 2):
    for z in (0, 2):
        leg(p, x, z, 0.375)
p.box(-0.25, 0.375, -0.25, 2.25, 1.375, 2.25, on_top(solid(EPOXY, False), lambda w, h, f: solid(EPOXY, False)(w, h, f).rows(
    1, ['..r....w..', '.rrr..w.w.', '..r...    ', '', '', '', '.w.....   ', 'w.w...bbb.'], {'r': RED[1], 'w': FAINT, 'b': BLUE[1]})))


# A digit of seven bars, 19 x 23 texels; BoardScene.SEGMENTS says where each bar's middle is.
SEGMENTS = [(5, 4, 7, 2), (12, 6, 2, 5), (12, 13, 2, 5), (5, 18, 7, 2), (3, 13, 2, 5), (3, 6, 2, 5), (5, 11, 7, 2), (15, 18, 2, 2)]
q = solid(EPOXY, False)(19, 23, 'up').rect(1, 1, 17, 21, '#1d1c22')
for x, y, w, h in SEGMENTS:
    q.rect(x, y, x + w - 1, y + h - 1, '#3a2c31').rect(x, y, x + w - 1, y, '#46363a')
p = Part('seven_segment', LARGE)
for x in range(5):
    for z in (0, 5):
        leg(p, x, z, 0.25)
p.box(-0.375, 0.25, -0.375, 4.375, 1.5, 5.375, on_top(solid(EPOXY, False), q))
for name, w, h in (('segment_across', 7, 2), ('segment_down', 2, 5), ('segment_dot', 2, 2)):
    p = Part(name, LIGHT)     # a lit bar, to be tinted; its middle is the point
    r = Px(w, h, '#ffffff')
    if w > 2:
        r.col(0, '#d8d8d8').col(-1, '#d8d8d8')
    if h > 2:
        r.row(0, '#d8d8d8').row(-1, '#d8d8d8')
    p.box(-w / 8, 0, -h / 8, w / 8, 0.03, h / 8, {'u': r}, 'u')

p = Part('coin_cell', LARGE)         # leads at x 0 and 3
p.box(-0.25, 0, -1.5, 3.25, 0.5, 1.5, solid(EPOXY, False))
p.can(1.5, 0, 3.0, 0.5, 0.875, upright(STEEL, False), lambda w, h, f: ring_top(STEEL, STEEL)(w, h, f).rect(7, 5, 9, 5, STEEL[4]).rect(8, 4, 8, 6, STEEL[4]))
p.box(-0.25, 0.5, -0.375, 1.0, 1.0, 0.375, solid(BRASS, False))


# ---- light --------------------------------------------------------------------------------------------------------------------

def pool(n, power=1.6):
    """A round patch of light, fading in steps to nothing."""
    q = Px(n, n)
    m = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            d = math.hypot(x - m, y - m) / (n / 2)
            a = max(0.0, 1 - d) ** power
            q.put(x, y, '#ffffff', round(255 * round(a * 8) / 8))
    return q


p = Part('glow', LIGHT)              # light falling on the board round something lit: 4 x 4 pixels, tinted
p.box(-2, 0, -2, 2, 0.02, 2, {'u': pool(16)}, 'u')
p = Part('ember', LIGHT)             # a hot thing half a pixel across, to be tinted
p.box(-0.25, 0, -0.25, 0.25, 0.5, 0.25, lambda w, h, f: Px(w, h, '#ffffff').put(w - 1, h - 1, '#d8d8d8'))


def haze(w, h, face):
    q = Px(w, h)
    for y in range(h):
        for x in range(w):
            e = min(x, w - 1 - x) / max(1, (w - 1) / 2)
            q.put(x, y, '#ffffff', round((0.35 + 0.65 * e) * 200))
    return q


p = Part('haze', LIGHT)              # light filling a tube: a pixel square and high, scaled to fit
p.box(-0.5, 0, -0.5, 0.5, 1.0, 0.5, haze)

p = Part('plain', LIGHT)             # a white pixel cube, to be stretched and tinted: key caps
p.box(-0.5, 0, -0.5, 0.5, 1.0, 0.5, flat('#ffffff'))

if __name__ == '__main__':
    write_all()
