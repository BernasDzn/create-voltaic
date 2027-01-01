#!/usr/bin/env python3
"""Paints the sprites of every menu but the guide: cases, front plates, keys, knobs, windows, lamps.

Run from the repo root:  python3 art/tools/gui/gen_panels.py
Writes textures/gui/sprites/panel/*.png (with the .mcmeta that says how to stretch each) and the
sheets textures/gui/panel/knob*.png and digits.png, which client/gui draws a cell at a time.

A menu is the front of its machine, so everything is painted on the colour ramps of the machine
kit (art/tools/kit/paint.py), lit from the top left. See section 8 of art/CREATE_STYLE.md.
"""
import json
import math
import os
import random
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '../kit'))
from paint import (AMBER, BAKELITE, BRASS, CREAM, DARKWOOD, IRON, PAPER, RAMPS, RUBBER, SPRUCE, VIOLET, VOID, YELLOW)  # noqa: E402

ROOT = os.path.abspath(os.path.join(HERE, '../../..'))
GUI = os.path.join(ROOT, 'mod/src/main/resources/assets/voltaic/textures/gui')
SPRITES = os.path.join(GUI, 'sprites/panel')
SHEETS = os.path.join(GUI, 'panel')


def tone(mat, t, alpha=255):
    """A colour between two of a ramp's nine tones: large flat faces need finer steps than a machine's texels."""
    ramp = RAMPS[mat]
    t = min(8, max(0, t))
    i = min(7, int(t))
    a, b = ramp[i], ramp[i + 1]
    return tuple(round(a[k] + (b[k] - a[k]) * (t - i)) for k in range(3)) + (alpha,)


class Art:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.px = np.zeros((h, w, 4), np.uint8)

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y, x] = c

    def rect(self, x, y, w, h, c):
        self.px[max(y, 0):y + h, max(x, 0):x + w] = c

    def ring(self, i, tl, br):
        """A one-pixel ring `i` in from the edge: `tl` on the lit sides, `br` on the others."""
        w, h = self.w - 2 * i, self.h - 2 * i
        self.rect(i, i, w, 1, tl), self.rect(i, i, 1, h, tl)
        self.rect(i, i + h - 1, w, 1, br), self.rect(i + w - 1, i, 1, h, br)

    def cut(self, n=1):
        """Takes the corners off."""
        for k in range(n):
            for j in range(n - k):
                for x, y in ((j, k), (self.w - 1 - j, k), (j, self.h - 1 - k), (self.w - 1 - j, self.h - 1 - k)):
                    self.px[y, x] = 0

    def paste(self, other, x, y):
        for j in range(other.h):
            for i in range(other.w):
                a = other.px[j, i, 3] / 255
                if a and 0 <= x + i < self.w and 0 <= y + j < self.h:
                    under = self.px[y + j, x + i]
                    out = a + under[3] / 255 * (1 - a)
                    rgb = (other.px[j, i, :3] * a + under[:3] * (under[3] / 255) * (1 - a)) / out
                    self.px[y + j, x + i] = tuple(np.round(rgb)) + (round(out * 255),)

    def save(self, name, border=None, tile=False, folder=SPRITES):
        os.makedirs(folder, exist_ok=True)
        path = os.path.join(folder, name + '.png')
        Image.fromarray(self.px).save(path)
        if border is None and not tile:
            if os.path.exists(path + '.mcmeta'):
                os.remove(path + '.mcmeta')
            return
        scaling = {'type': 'tile' if tile else 'nine_slice', 'width': self.w, 'height': self.h}
        if border is not None:
            scaling['border'] = border
        with open(path + '.mcmeta', 'w') as f:
            json.dump({'gui': {'scaling': scaling}}, f, indent=2)
            f.write('\n')


# ------------------------------------------------------------------------------------- surfaces
def planks(a, mat, base, seed, x0=0, y0=0, w=None, h=None, amp=0.5, board=8, upright=False):
    """Wood: long streaks, and a gap between boards."""
    rnd = random.Random(seed)
    w, h = a.w - x0 if w is None else w, a.h - y0 if h is None else h
    long, across = (h, w) if upright else (w, h)
    for s in range(across):
        gap = board and s % board == board - 1
        i = -rnd.randrange(12)
        while i < long:
            run, d = rnd.randrange(6, 18), rnd.choice((-1, 0, 0, 0, 1)) * amp
            for k in range(max(0, i), min(long, i + run)):
                x, y = (x0 + s, y0 + k) if upright else (x0 + k, y0 + s)
                a.set(x, y, tone(mat, base - 1.1 if gap else base + d))
            i += run


def brushed(a, mat, base, seed, x0=0, y0=0, w=None, h=None, amp=0.16):
    """Metal brushed from side to side: long, very faint lines."""
    planks(a, mat, base, seed, x0, y0, w, h, amp, 0)


def screw(mat=BRASS, turn=0):
    a = Art(6, 6)
    for y in range(6):
        for x in range(6):
            d = math.hypot(x - 2.5, y - 2.5)
            if d < 3.1:
                a.set(x, y, tone(mat, 1.2 if d > 2.3 else 5.6 - (x + y - 5) * 0.5))
    slot = [((1, 4), (2, 3), (3, 2), (4, 1)), ((1, 2), (2, 2), (3, 3), (4, 3)), ((2, 1), (2, 2), (3, 3), (3, 4))][turn]
    for x, y in slot:
        a.set(x, y, tone(mat, 1.6))
    return a


# ------------------------------------------------------------------------------------- cases
def case(name, frame, body, base, corner=BRASS):
    """The box a front plate sits in: a metal rail, the body's material inside it, strapped corners."""
    a = Art(64, 64)
    if body == VOID:
        a.rect(0, 0, 64, 64, tone(VOID, base))
        for y in range(64):
            for x in range(64):
                if (x + y) % 4 == 0:
                    a.set(x, y, tone(VOID, base + 1.5))
                elif (x - y) % 4 == 0:
                    a.set(x, y, tone(VOID, base + 0.7))
    else:
        planks(a, body, base, 5, board=0)
    a.ring(0, tone(frame, 1.2), tone(frame, 0.4))
    a.ring(1, tone(frame, 6.8), tone(frame, 3.6))
    a.ring(2, tone(frame, 4.8), tone(frame, 4.0))
    a.ring(3, tone(frame, 1.8), tone(frame, 5.4))
    a.ring(4, tone(body, base - 1.8), tone(body, base + 0.8))
    for k, (x, y) in enumerate(((1, 1), (52, 1), (1, 52), (52, 52))):
        p = Art(11, 11)
        p.rect(0, 0, 11, 11, tone(corner, 4.6))
        p.ring(0, tone(corner, 7), tone(corner, 2.4))
        p.ring(1, tone(corner, 5.4), tone(corner, 3.8))
        a.paste(p, x, y)
        a.paste(screw(corner, k % 3), x + 3, y + 3)
        # its shadow on the body
        for i in range(11):
            if y == 1:
                a.set(x + i, 12, tone(body, base - 1.4))
            if x == 1:
                a.set(12, y + i, tone(body, base - 1.4))
    a.save(name, 14)


def plate(name, mat, base, seed=3, amp=0.16):
    """A front plate: brushed metal with a bright rim, laid on the case."""
    a = Art(64, 64)
    brushed(a, mat, base, seed, amp=amp)
    a.ring(0, tone(mat, 1.4), tone(mat, 0.6))
    a.ring(1, tone(mat, base + 2.4), tone(mat, base - 1.3))
    a.ring(2, tone(mat, base + 0.5), tone(mat, base - 0.4))
    a.cut()
    a.save(name, 5)


def group(name, mat, base):
    """A shallow tray milled into a plate, to hold the controls of one thing together."""
    a = Art(32, 32)
    brushed(a, mat, base - 0.55, 9, amp=0.12)
    a.ring(0, tone(mat, base - 1.7), tone(mat, base + 1.5))
    a.save(name, 3)


def well(name, mat, dark):
    """A hole cut through a plate: what lies in it is dark and in the shade of the edge."""
    a = Art(16, 16)
    a.rect(0, 0, 16, 16, dark)
    a.ring(0, tone(mat, 1.4), tone(mat, 6.4))
    a.ring(1, tone(BAKELITE, 0), tone(BAKELITE, 1.2))
    a.save(name, 3)


def windows():
    """Where numbers stand: smoked glass behind a cut in the plate."""
    for name, mat in (('window', BRASS), ('window_violet', VIOLET)):
        for hot in (False, True):
            a = Art(16, 16)
            for y in range(16):
                a.rect(0, y, 16, 1, tone(BAKELITE, (1.5 if hot else 0.9) - 0.03 * y))
            a.ring(0, tone(mat, 0.8), tone(mat, 6.6 if hot else 5.8))
            a.ring(1, tone(BAKELITE, 0), tone(BAKELITE, 1.6 if hot else 1.2))
            a.save(name + ('_hot' if hot else ''), 3)
    a = Art(16, 16)
    a.rect(0, 0, 16, 16, tone(BAKELITE, 0.6))
    a.ring(0, tone(AMBER, 4.4), tone(AMBER, 4.4))
    a.ring(1, tone(BAKELITE, 0), tone(BAKELITE, 1.2))
    a.save('window_edit', 3)


def screens():
    """A picture tube: glass with dark corners, a gleam across it, and the brass hood it sits in."""
    n = 48
    a = Art(n, n)
    for y in range(n):
        for x in range(n):
            e = min(x, y, n - 1 - x, n - 1 - y)
            a.set(x, y, (2, 8, 7, round(max(0, 120 * (1 - e / 9) ** 2)) if e < 9 else 0))
    for i in range(n):
        for k, al in ((0, 40), (1, 18)):
            a.set(i, n - 1 - k, (150, 220, 200, al))
    a.save('glass', 12)

    a = Art(40, 24)  # the gleam: two slanting bars, top left
    for y in range(24):
        for x in range(40):
            k = x + y
            if 14 <= k < 26 or 29 <= k < 32:
                a.set(x, y, (220, 255, 245, max(0, round(15 * (1 - k / 44)))))
    a.save('gleam')

    for name, mat in (('hood', BRASS),):
        a = Art(48, 48)
        r = 7
        for i in range(r):
            hi = (1.2, 7.2, 5.6, 5.0, 3.4, 0.9, 0.3)[i]
            lo = (0.4, 2.6, 3.4, 4.2, 5.6, 1.8, 0.8)[i]
            m = mat if i < 5 else RUBBER
            a.ring(i, tone(m, hi), tone(m, lo))
        # the glass has round corners: rubber fills them
        for k, run in enumerate((3, 1, 1)):
            for j in range(run):
                for x, y in ((r + j, r + k), (47 - r - j, r + k), (r + j, 47 - r - k), (47 - r - j, 47 - r - k)):
                    a.set(x, y, tone(RUBBER, 0.6))
        a.cut(2)
        for x, y in ((1, 1), (46, 1), (1, 46), (46, 46)):
            a.set(x, y, tone(mat, 1.2 if y == 1 else 0.6))
        a.save(name, 12)


# ------------------------------------------------------------------------------------- controls
def keys():
    """A key stands proud of the plate: a lit top edge, and a lip below it that goes when it is pressed."""
    def key(name, mat, face, up=True, edge=None):
        a = Art(18, 18)
        rim = tone(RUBBER, 0.6) if edge is None else edge
        a.rect(0, 0, 18, 18, rim)
        top, foot = (1, 3) if up else (2, 1)
        h = 18 - 1 - top - foot + (0 if up else 0)
        for y in range(h):
            a.rect(1, top + y, 16, 1, tone(mat, face + 0.35 - 0.7 * y / h))
        a.rect(1, top, 16, 1, tone(mat, face + (2.0 if up else 0.7)))
        a.rect(1, top, 1, h, tone(mat, face + (1.1 if up else 0.3)))
        a.rect(16, top + 1, 1, h - 1, tone(mat, face - 0.9))
        if up:
            a.rect(1, top + h, 16, foot - 1, tone(mat, face - 1.8))
            a.rect(1, top + h + foot - 1, 16, 1, tone(mat, face - 2.6))
        else:
            a.rect(1, 1, 16, 1, tone(RUBBER, 0.2))
        a.cut()
        a.save(name, 5)

    key('key', BAKELITE, 3.6), key('key_hot', BAKELITE, 4.6), key('key_down', BAKELITE, 2.7, up=False)
    key('key_lit', AMBER, 1.3, up=False), key('key_lit_hot', AMBER, 1.9, up=False)
    key('key_cream', CREAM, 4.4), key('key_cream_hot', CREAM, 5.4), key('key_cream_down', CREAM, 3.4, up=False)
    # one in grey, for a key in the colour of its channel
    for name, face, up in (('cap', 170, True), ('cap_hot', 200, True), ('cap_down', 130, False)):
        a = Art(18, 18)
        a.rect(0, 0, 18, 18, (20, 18, 18, 255))
        top, foot = (1, 3) if up else (2, 1)
        h = 17 - top - foot
        g = lambda v: (max(0, min(255, round(v))),) * 3 + (255,)  # noqa: E731
        for y in range(h):
            a.rect(1, top + y, 16, 1, g(face + 14 - 28 * y / h))
        a.rect(1, top, 16, 1, g(face + (55 if up else 16)))
        a.rect(1, top, 1, h, g(face + (30 if up else 8)))
        a.rect(16, top + 1, 1, h - 1, g(face - 30))
        if up:
            a.rect(1, top + h, 16, foot - 1, g(face - 62)), a.rect(1, top + h + foot - 1, 16, 1, g(face - 90))
        else:
            a.rect(1, 1, 16, 1, (10, 9, 9, 255))
        a.cut()
        a.save(name, 5)


def tabs():
    """Index tabs: brass, standing on the plate below them."""
    for name, base, h0 in (('tab', 2.4, 1), ('tab_hot', 3.2, 1), ('tab_on', 4.4, 0)):
        a = Art(20, 18)
        a.rect(0, h0, 20, 18 - h0, tone(BRASS, base))
        a.rect(0, h0, 20, 1, tone(BRASS, 1.2)), a.rect(0, h0, 1, 18, tone(BRASS, 1.2)), a.rect(19, h0, 1, 18, tone(BRASS, 0.6))
        a.rect(1, h0 + 1, 18, 1, tone(BRASS, base + 2)), a.rect(1, h0 + 1, 1, 17, tone(BRASS, base + 1.4))
        a.rect(18, h0 + 2, 1, 16, tone(BRASS, base - 1))
        if name != 'tab_on':
            a.rect(0, 17, 20, 1, tone(BRASS, 1.2))
        for x in (0, 19):
            a.set(x, h0, (0, 0, 0, 0))
        a.save(name, 5)


def bars():
    """Scroll bars, sliders and the brass rule."""
    a = Art(8, 16)
    a.rect(0, 0, 8, 16, tone(BAKELITE, 0.8))
    a.ring(0, tone(BAKELITE, 0), tone(BAKELITE, 2.4))
    a.save('track', 2)
    for name, base in (('thumb', 4.2), ('thumb_hot', 5.2)):
        a = Art(8, 16)
        a.rect(0, 0, 8, 16, tone(BRASS, base))
        a.ring(0, tone(BRASS, 0.8), tone(BRASS, 0.4))
        a.rect(1, 1, 6, 1, tone(BRASS, base + 2.4)), a.rect(1, 1, 1, 14, tone(BRASS, base + 1.4))
        a.rect(6, 2, 1, 13, tone(BRASS, base - 1.6)), a.rect(1, 14, 6, 1, tone(BRASS, base - 1.8))
        a.save(name, 3)
    # the ruler along the drafting table's sheet: a tick a point, a long one every fourth
    a = Art(48, 9)
    brushed(a, BRASS, 5, 4)
    a.rect(0, 0, 48, 1, tone(BRASS, 7.2)), a.rect(0, 8, 48, 1, tone(BRASS, 2))
    a.save('ruler', tile=True)
    a = Art(9, 48)
    for x in range(9):
        a.rect(x, 0, 1, 48, tone(BRASS, 5 + (0.2 if x % 3 else -0.1)))
    a.rect(0, 0, 1, 48, tone(BRASS, 7.2)), a.rect(8, 0, 1, 48, tone(BRASS, 2))
    a.save('ruler_up', tile=True)


def papers():
    """Paper: a sheet with a shadow, a note, and a slip stuck on the desk."""
    a = Art(32, 32)
    rnd = random.Random(8)
    for y in range(32):
        for x in range(32):
            a.set(x, y, tone(PAPER, 4.6 + (0.25 if rnd.random() < 0.07 else 0)))
    a.ring(0, tone(PAPER, 6.4), tone(PAPER, 2.4))
    a.ring(1, tone(PAPER, 5.2), tone(PAPER, 4.0))
    a.save('paper', 3)
    a = Art(16, 16)  # a note about the thing under the mouse
    a.rect(0, 0, 16, 16, tone(BAKELITE, 1.5))
    a.ring(0, tone(BAKELITE, 0.2), tone(BAKELITE, 0))
    a.ring(1, tone(BRASS, 4.2), tone(BRASS, 2.6))
    a.ring(2, tone(BAKELITE, 0.7), tone(BAKELITE, 2.0))
    a.cut()
    a.save('note', 4)
    a = Art(24, 24)
    a.rect(0, 0, 24, 24, (0, 0, 0, 0))
    for i, al in ((0, 28), (1, 58), (2, 88), (3, 110)):
        a.rect(i, i, 24 - 2 * i, 24 - 2 * i, (10, 6, 3, al))
    a.save('shadow', 6)


def knobs():
    """Turning knobs, painted once for each of 40 ways they can point: the light stays put, the pointer goes round."""
    n, cols, rows = 40, 8, 5
    for name, size, r, teeth in (('knob', 26, 11.6, 18), ('knob_small', 18, 7.6, 14)):
        for hot in (False, True):
            sheet = Art(size * cols, size * rows)
            for f in range(n):
                th = 2 * math.pi * f / n  # 0 is straight up, clockwise
                a = Art(size, size)
                m = (size - 1) / 2
                for y in range(size):
                    for x in range(size):
                        dx, dy = x - m, y - m
                        d = math.hypot(dx, dy)
                        lit = -(dx + dy) / max(d, 0.6) / math.sqrt(2)  # 1 towards the light
                        shade = math.hypot(dx - 1, dy - 2)
                        if d > r + 0.5:
                            if shade < r + 0.9:
                                a.set(x, y, (12, 6, 3, 105))
                            continue
                        side = r * 0.74
                        up = 0.5 if hot else 0
                        if d > r - 0.6:
                            t = 0.4 + 0.5 * max(0, lit)
                        elif d > side:  # the grip: ribs that turn with it
                            ang = math.atan2(dx, -dy) - th
                            rib = math.cos(ang * teeth)
                            t = 2.4 + 2.0 * lit + (0.8 if rib > 0.1 else -0.9) + up
                        elif d > side - 1.1:
                            t = 3.2 - 1.6 * lit + up
                        else:  # the top is hollowed a little: lit on the far side
                            t = 3.5 - 0.9 * lit * (d / side) + up
                        a.set(x, y, tone(BAKELITE, t))
                        along = dx * math.sin(th) - dy * math.cos(th)
                        off = abs(dx * math.cos(th) + dy * math.sin(th))
                        if off < (1.0 if size > 20 else 0.8) and r * 0.18 < along < r * 0.93:
                            a.set(x, y, tone(CREAM, 7 if hot else 6))
                cx, cy = f % cols * size, f // cols * size
                sheet.px[cy:cy + size, cx:cx + size] = a.px
            sheet.save(name + ('_hot' if hot else ''), folder=SHEETS)


SEGMENTS = {'0': 'abcdef', '1': 'bc', '2': 'abged', '3': 'abgcd', '4': 'fgbc', '5': 'afgcd', '6': 'afgedc', '7': 'abc',
            '8': 'abcdefg', '9': 'abcdfg', '-': 'g', ' ': '', 'E': 'afged', 'r': 'eg', 'L': 'fed', 'H': 'fbgec',
            'A': 'abcefg', 'B': 'cdefg', 'C': 'adef', 'D': 'bcdeg', 'F': 'aefg', '~': 'abcdefg'}


def digits():
    """Seven-segment figures, white for tinting: `0-9 - blank E r L H A-F` and, last, every segment (the unlit ghost)."""
    w, h = 8, 14

    def bar(y0, y1):
        return [(x, y0) for x in range(1, 7)] + [(x, y1) for x in range(2, 6)]

    def post(x0, x1, y0, y1, inner):
        return [(x0, y) for y in range(y0, y1)] + [(x1, y) for y in range(*inner)]
    at = {'a': bar(0, 1), 'd': bar(13, 12), 'g': [(x, y) for x in range(2, 6) for y in (6, 7)],
          'f': post(0, 1, 1, 6, (2, 6)), 'b': post(7, 6, 1, 6, (2, 6)),
          'e': post(0, 1, 8, 13, (8, 12)), 'c': post(7, 6, 8, 13, (8, 12))}
    small = {'a': [(x, 0) for x in range(1, 5)], 'g': [(x, 4) for x in range(1, 5)], 'd': [(x, 9) for x in range(1, 5)],
             'f': [(0, y) for y in range(1, 4)], 'b': [(5, y) for y in range(1, 4)],
             'e': [(0, y) for y in range(5, 9)], 'c': [(5, y) for y in range(5, 9)]}
    order = '0123456789- ErLHABCDF~'
    for name, w, h, at in (('digits', 8, 14, at), ('digits_small', 6, 10, small)):
        a = Art(w * len(order), h)
        for i, ch in enumerate(order):
            for s in SEGMENTS[ch]:
                for x, y in at[s]:
                    a.set(i * w + x, y, (255, 255, 255, 255))
        a.save(name, folder=SHEETS)


def lamps():
    colours = {'red': 'lit red', 'green': 'lit green', 'amber': 'lit amber', 'blue': 'lit blue', 'violet': 'lit violet'}
    n = 9
    for name, mat in list(colours.items()) + [('off', None)]:
        a = Art(n, n)
        for y in range(n):
            for x in range(n):
                dx, dy = x - 4, y - 4
                d = math.hypot(dx, dy)
                if d > 4.4:
                    continue
                if d > 3.3:
                    lit = -(dx + dy) / d / 1.42
                    a.set(x, y, tone(BRASS, 3.0 - 1.6 * lit if d < 4 else 1.4 + lit))
                elif mat:
                    a.set(x, y, tone(mat, 6.4 - 0.8 * math.hypot(dx + 0.8, dy + 0.8)))
                else:
                    a.set(x, y, tone(BAKELITE, 3.4 - 0.7 * math.hypot(dx + 1, dy + 1)))
        a.set(3, 2, (255, 255, 255, 230 if mat else 90)), a.set(2, 3, (255, 255, 255, 150 if mat else 50))
        a.save('lamp_' + name)
    n = 25
    a = Art(n, n)
    for y in range(n):
        for x in range(n):
            d = math.hypot(x - 12, y - 12) / 12.5
            a.set(x, y, (255, 255, 255, round(120 * max(0, 1 - d) ** 2)))
    a.save('glow')


def jacks():
    """A socket for a lead: a brass ring round a hole, and the ring in a channel's colour (white, tinted when drawn)."""
    n = 13
    ring, hole = Art(n, n), Art(n, n)
    for y in range(n):
        for x in range(n):
            dx, dy = x - 6, y - 6
            d = math.hypot(dx, dy)
            lit = -(dx + dy) / max(d, 0.5) / 1.42
            if d <= 6.3 and d > 4.0:
                v = 190 + 60 * lit if d < 5.4 else 60 + 30 * lit
                ring.set(x, y, (round(v),) * 3 + (255,))
            if d <= 4.2:
                hole.set(x, y, tone(BRASS, 4.4 - 2 * lit) if d > 2.6 else tone(BAKELITE, 0.2))
    ring.save('jack_ring'), hole.save('jack')


def slots():
    """Drawers for parts, and the light that lies on the row under the mouse."""
    a = Art(20, 20)
    planks(a, DARKWOOD, 2.4, 6, board=0, amp=0.3)
    a.ring(0, tone(DARKWOOD, 0.4), tone(DARKWOOD, 5.2))
    a.save('drawer', 2)
    a = Art(20, 20)
    planks(a, DARKWOOD, 3.6, 6, board=0, amp=0.3)
    a.ring(0, tone(BRASS, 3.4), tone(BRASS, 5.4))
    a.save('drawer_hot', 2)
    a = Art(20, 20)
    a.rect(0, 0, 20, 20, tone(BRASS, 2.2))
    a.ring(0, tone(BRASS, 5.4), tone(BRASS, 7.4))
    a.ring(1, tone(BRASS, 1.2), tone(BRASS, 2.8))
    a.save('drawer_on', 3)
    a = Art(8, 8)
    a.rect(0, 0, 8, 8, (255, 240, 200, 26))
    a.save('light', 2)
    a = Art(32, 32)
    planks(a, DARKWOOD, 2.6, 12, board=0, amp=0.35)
    a.save('wood', tile=True)


def meters():
    """What is held up at the edge of the screen. The multimeter: a bakelite body in a brass band, and the brow over its dial."""
    a = Art(32, 32)
    a.rect(0, 0, 32, 32, tone(RUBBER, 0.4))
    a.rect(1, 1, 30, 30, tone(BRASS, 3.8))
    a.ring(1, tone(BRASS, 6.6), tone(BRASS, 1.8))
    a.ring(2, tone(BRASS, 1.6), tone(BRASS, 5.0))
    brushed(a, BAKELITE, 3.2, 5, 3, 3, 26, 26, 0.12)
    a.rect(3, 3, 26, 1, tone(BAKELITE, 1.6)), a.rect(3, 3, 1, 26, tone(BAKELITE, 1.8))
    a.rect(4, 4, 24, 1, tone(BAKELITE, 4.6))
    a.cut(2)
    a.save('meter', 7)
    a = Art(32, 32)
    a.ring(0, tone(RUBBER, 0.4), tone(BAKELITE, 5.0))
    for k in range(3):  # the shade the rim throws on the paper
        a.rect(1, 1 + k, 30, 1, (20, 12, 8, 90 - 30 * k))
    a.rect(1, 27, 30, 1, tone(RUBBER, 0.6)), a.rect(1, 28, 30, 1, tone(BRASS, 6.4))
    a.rect(1, 29, 30, 1, tone(BRASS, 4.2)), a.rect(1, 30, 30, 1, tone(BRASS, 2.4))
    a.save('meter_brow', 5)
    # the Geiger counter's: enamelled sheet, its edges rolled over, and an iron bezel
    a = Art(32, 32)
    a.rect(0, 0, 32, 32, tone(RUBBER, 0.4))
    a.rect(1, 1, 30, 30, tone(YELLOW, 4.7))
    a.ring(1, tone(YELLOW, 6.8), tone(YELLOW, 1.8))
    a.ring(2, tone(YELLOW, 5.6), tone(YELLOW, 3.2))
    for x, y in ((4, 4), (26, 4), (4, 26), (26, 26)):
        a.rect(x, y, 2, 2, tone(IRON, 3.4)), a.set(x, y, tone(IRON, 6.6))
    a.cut(2)
    a.save('geiger', 7)
    a = Art(32, 32)
    a.ring(0, tone(IRON, 1.2), tone(IRON, 0.8))
    a.ring(1, tone(IRON, 5.6), tone(IRON, 3.2))
    for k in range(3):
        a.rect(2, 2 + k, 28, 1, (20, 12, 8, 90 - 30 * k))
    a.save('geiger_brow', 5)
    sign = ['..##...##..', '.###...###.', '#####.#####', '#####.#####', '###..#..###', '....###....',
            '.....#.....', '...........', '....###....', '...#####...', '...#####...']
    a = Art(11, 11)  # the sign on its case
    for y, row in enumerate(sign):
        for x, ch in enumerate(row):
            if ch == '#':
                a.set(x, y, tone(BAKELITE, 1.4))
    a.save('trefoil')


def bits():
    """A bit of a memory: a small push button of glass with a lamp behind it."""
    for name, mat, face in (('bit', BAKELITE, 2.6), ('bit_hot', BAKELITE, 3.8), ('bit_on', 'lit amber', 5.2), ('bit_on_hot', 'lit amber', 6.0)):
        a = Art(12, 13)
        a.rect(0, 0, 12, 13, tone(RUBBER, 0.5))
        for y in range(10):
            for x in range(10):
                d = math.hypot(x - 4.5, y - 4.5) / 6.4
                a.set(1 + x, 1 + y, tone(mat, face + (0.8 - 2.6 * d * d if 'on' in name else 0.3 - 0.06 * y)))
        a.rect(1, 1, 10, 1, tone(mat, face + 1.6)), a.rect(1, 1, 1, 10, tone(mat, face + 0.8))
        a.rect(1, 11, 10, 1, tone(mat, face - 2.2))
        a.cut()
        a.save(name)


def tape_parts():
    """The paper tape of the telegraph and what works on it."""
    a = Art(48, 30)
    rnd = random.Random(3)
    for y in range(30):
        for x in range(48):
            a.set(x, y, tone(PAPER, 5.0 + (0.3 if rnd.random() < 0.05 else 0) - (0.5 if y > 26 else 0)))
    a.rect(0, 0, 48, 1, tone(PAPER, 7)), a.rect(0, 29, 48, 1, tone(PAPER, 2.4)), a.rect(0, 28, 48, 1, tone(PAPER, 3.6))
    a.save('tape', tile=True)
    a = Art(7, 7)
    for y in range(7):
        for x in range(7):
            d = math.hypot(x - 3, y - 3)
            if d <= 3.3:
                a.set(x, y, tone(BAKELITE, 0.3) if d <= 2.4 else tone(PAPER, 2.2 if x + y < 6 else 7))
    a.save('tape_hole')
    a = Art(4, 4)
    for y in range(4):
        for x in range(4):
            if math.hypot(x - 1.5, y - 1.5) < 2:
                a.set(x, y, tone(PAPER, 2.6 if x + y < 3 else 1.4))
    a.save('tape_feed')
    # the punch: a brass block over the tape, with a pin above and below the row of feed holes
    for name, down in (('punch', 0), ('punch_down', 1)):
        a = Art(24, 46)
        brushed(a, BRASS, 4.0 - 0.3 * down, 8)
        a.ring(0, tone(BRASS, 1.0), tone(BRASS, 0.4))
        a.ring(1, tone(BRASS, 6.6 - down), tone(BRASS, 2.2))
        for cy in (14, 31):
            for y in range(46):
                for x in range(24):
                    d = math.hypot(x - 11.5, y - cy)
                    lit = -((x - 11.5) + (y - cy)) / max(d, 0.5) / 1.42
                    if d < 6.2 and d >= 5:
                        a.set(x, y, tone(BRASS, 2.6 - 1.8 * lit))
                    elif d < 5:
                        a.set(x, y, tone(IRON, (2.6 if down else 5.0) + (0.9 if down else 1.8) * lit * (d > 3) - 0.6 * down))
        for x, y in ((3, 3), (15, 3), (3, 37), (15, 37)):
            a.paste(screw(BRASS, (x + y) % 3), x, y)
        a.cut(2)
        a.save(name)


# ------------------------------------------------------------------------------------- icons
ICONS = open(os.path.join(HERE, 'icons.txt'), encoding='utf-8').read()


def icons():
    """12 by 12, white with a one-pixel shadow: tinted when drawn. The pictures are in icons.txt."""
    name, rows = None, []
    for line in ICONS.splitlines() + ['=end']:
        if line.startswith('='):
            if name:
                assert len(rows) == 12 and all(len(r) == 12 for r in rows), (name, len(rows), [len(r) for r in rows])
                a = Art(13, 13)
                for y, r in enumerate(rows):
                    for x, c in enumerate(r):
                        if c == '#':
                            a.set(x + 1, y + 1, (0, 0, 0, 110))
                for y, r in enumerate(rows):
                    for x, c in enumerate(r):
                        if c == '#':
                            a.set(x, y, (255, 255, 255, 255))
                        elif c == '+':  # the fainter part of an icon
                            a.set(x, y, (255, 255, 255, 120))
                a.save('icon_' + name)
            name, rows = line[1:].strip(), []
        elif line and not line.startswith(';'):
            rows.append(line)


if __name__ == '__main__':
    case('case_brass', BRASS, DARKWOOD, 3.0)
    case('case_spruce', SPRUCE, SPRUCE, 3.6)
    case('case_violet', VIOLET, VOID, 2.0)
    plate('plate_brass', BRASS, 4.2), plate('plate_violet', VIOLET, 3.0), plate('plate_wood', DARKWOOD, 3.6, amp=0.35)
    group('group_brass', BRASS, 4.2), group('group_violet', VIOLET, 3.0), group('group_wood', DARKWOOD, 3.6)
    well('well', BRASS, tone(BAKELITE, 0.8)), well('well_violet', VIOLET, tone(VOID, 0.8)), well('well_wood', DARKWOOD, tone(BAKELITE, 0.6))
    for k in range(3):
        screw(BRASS, k).save('screw_brass_%d' % k), screw(IRON, k).save('screw_iron_%d' % k)
    windows(), screens(), keys(), tabs(), bars(), papers(), knobs(), digits(), lamps(), jacks(), slots(), meters(), bits(), tape_parts(), icons()
