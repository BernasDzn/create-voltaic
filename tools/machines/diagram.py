"""The circuit diagram of a machine: a sheet with every board of it, part by part, and what is wired to what.

    python3 tools/machines/diagram.py [name ...]     draw what changed

The circuits are those of the boards as they are built (their leads where the layout put them), the
wires between them those of the schematic. draftsman places the symbols and draws the wires.
"""
import hashlib
import json
import math
import os
import random
import re
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from functools import lru_cache
from threading import Semaphore

import symbols as Y
from captions import CAPTIONS, blocks, caption
from kinds import LEADS
from make import JOBS, MACHINES, load
from pcb import OUTPUTS, value
from symbols import DOWN, LEFT, RIGHT, U, UP, aimed, turned, width

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
LANG = os.path.join(ROOT, 'mod/src/main/resources/assets/voltaic/lang/en_us.json')
DRAWN = os.path.join(HERE, 'drawn')
OUT = os.path.join(ROOT, 'mod/src/main/resources/assets/voltaic/guide/diagrams')

LETTER = {'RESISTOR': 'R', 'CAPACITOR': 'C', 'ELECTROLYTIC': 'C', 'VARCAP': 'C', 'INDUCTOR': 'L', 'COIL': 'L', 'FERRITE': 'L',
          'DIODE': 'D', 'SCHOTTKY': 'D', 'LED': 'D', 'RGB_LED': 'D', 'TVS': 'D', 'CRYSTAL': 'D', 'BRIDGE': 'D',
          'NPN': 'Q', 'PNP': 'Q', 'NMOS': 'Q', 'PMOS': 'Q', 'JFET': 'Q', 'DARLINGTON': 'Q', 'IGBT': 'Q', 'SCR': 'Q', 'PHOTOTRANSISTOR': 'Q',
          'BUTTON': 'S', 'SLIDE_SWITCH': 'S', 'REDSTONE_RELAY': 'S', 'RELAY': 'K', 'RELAY_DPDT': 'K', 'POT': 'R', 'TRANSFORMER': 'T', 'QUARTZ': 'X', 'COIN_CELL': 'B',
          'POLYFUSE': 'F', 'VOLTMETER': 'M', 'RF_AMMETER': 'M', 'BUZZER': 'B', 'SPEAKER': 'B', 'MICROPHONE': 'B', 'SEVEN_SEGMENT': 'D',
          'DYNAMO': 'G', 'BREAKER': 'Q', 'SOLENOID_SWITCH': 'S', 'RESISTOR_BANK': 'R', 'HEATER': 'R', 'ELECTRODES': 'E', 'BATTERY': 'B', 'PANEL_METER': 'M',
          'SOURCE': 'V', 'AC_SOURCE': 'V', 'MOTOR': 'M', 'TAPE': 'P', 'CONTACTOR': 'K', 'AERIAL': 'A', 'EARTH': 'E', 'LAMP': 'H', 'KNIFE_SWITCH': 'S', 'FUSE_BOX': 'F', 'THERMOPILE': 'B',
          'TELEPHONE': 'T', 'LINE_SELECTOR': 'S', 'ALTERNATOR': 'G', 'FIELD_CONTROLLER': 'R', 'ROD_DRIVE': 'Y', 'GAUGE': 'R', 'OUTSTATION': 'A', 'CONTROL_CABINET': 'A'}
WITH_VALUE = {'RESISTOR', 'CAPACITOR', 'ELECTROLYTIC', 'INDUCTOR', 'POT', 'VARCAP', 'COIL', 'RESISTOR_NETWORK'}


def compact(v):
    """4700 as 4.7k."""
    if not v:
        return ''
    for k, p in ((1e6, 'M'), (1e3, 'k'), (1, ''), (1e-3, 'm'), (1e-6, 'µ'), (1e-9, 'n'), (1e-12, 'p')):
        if v >= k * 0.9999:
            return f'{v / k:.3g}{p}'
    return f'{v:g}'


def flag(rail, x, y, d, free):
    """A supply's sign at a pin: (steps of wire, where the sign stands, what it covers), or None where it has no room.

    free: whether nothing else needs a box of points.
    """
    up = rail[1]
    if d == up:
        return [], (x, y, up), (x - 1, y + (1 if up == DOWN else -2), x + 1, y + (2 if up == DOWN else -1))
    if d in (LEFT, RIGHT):
        sx = x + Y.DX[d]
        box = (sx - 1 if d == LEFT else sx, y if up == DOWN else y - 2, sx if d == LEFT else sx + 1, y + 2 if up == DOWN else y)
        if free(box):
            return [(x, y, sx, y)], (sx, y, up), box
    return None


class Shape:
    """One symbol of a circuit with all the ways it may stand."""

    def __init__(self, **k):
        self.part = k        # what the sheet will hold of it
        self.type = 0
        self.ways = []       # {'rects': [(what it is: 0 words, 1 lines, 2 a sign that only words have to keep off, box)], 'pins': [(lead, x, y, d, net)], 'cost', 'turn', 'flags', 'words'}

    def way(self, **k):
        self.ways.append({'rects': [], 'pins': [], 'cost': 0, 'turn': 0, 'flags': [], 'ties': [], 'none': [], 'words': [], **k})
        return self.ways[-1]


def lines_of(x, top, w, n=1):
    """The points that n lines of words cover, or are less than half a step away from."""
    return math.floor((x + 1) / U), math.floor((top - 3) / U) + 1, math.ceil((x + w - 1) / U), math.ceil((top + 9 * n + 2) / U) - 1


def words_beside(way, ref, val, side, body, past=None):
    """Puts a part's name and value next to it. side: which way from the body. past: the lead over it that they have to stay right of."""
    lines = [t for t in (ref, val) if t]
    if not lines:
        return
    x0, y0, x1, y1 = body
    if side in (UP, DOWN):
        text = ' '.join(lines)
        w = width(text)
        cx = (x0 + x1) / 2 * U if past is None else past * U + 7 + w / 2
        top = y0 * U - 11 if side == UP else y1 * U + 5
        way['words'].append((round(cx - w / 2), top, text))
        x = (cx - w / 2) / U, (cx + w / 2) / U
        way['rects'].append((0, lines_of(cx - w / 2, top, w)))
    else:
        w = max(map(width, lines))
        x = x1 * U + 5 if side == RIGHT else x0 * U - 5
        cy = (y0 + y1) / 2 * U
        for i, t in enumerate(lines):
            way['words'].append((round(x if side == RIGHT else x - width(t)), round(cy - 4.5 * len(lines) + 9 * i + 1), t))
        way['rects'].append((0, lines_of(x if side == RIGHT else x - w, cy - 4.5 * len(lines) + 1, w, len(lines))))


def stand(symbol, nets, rails, ref, val, **part):
    """The ways a drawn symbol may stand in its circuit, its supplies' signs on it."""
    s = Shape(ref=ref, val=val, d=symbol.name, **part)
    for strict in (True, False):
        for t in symbol.turns:
            pins = [(lead, *turned(t, x, y), aimed(t, d), nets.get(lead)) for lead, (x, y, d) in symbol.pins.items()]
            body = []
            for x0, y0, x1, y1 in symbol.body:
                a, b = turned(t, x0, y0), turned(t, x1, y1)
                body.append((min(a[0], b[0]), min(a[1], b[1]), max(a[0], b[0]), max(a[1], b[1])))
            whole = (min(b[0] for b in body), min(b[1] for b in body), max(b[2] for b in body), max(b[3] for b in body))
            flags, ties, boxes, none, ok, bad = [], [], [], [], True, 0
            for lead, x, y, d, n in pins:
                if n is None:
                    none.append((x, y))
                elif n in rails:
                    def free(box):
                        return not any(box[0] <= p[1] + Y.DX[p[3]] <= box[2] and box[1] <= p[2] + Y.DY[p[3]] <= box[3]
                                       for p in pins if p[0] != lead) and not any(
                            box[0] <= b[2] and b[0] <= box[2] and box[1] <= b[3] and b[1] <= box[3] for b in boxes)
                    f = flag(rails[n], x, y, d, free)
                    if f and f[0] and len(symbol.pins) == 2:
                        f = None  # a resistor to a supply stands on it, or hangs from it
                    if f is None:
                        ok = False
                        # the sign lies on its side
                        f = [], (x, y, d), (min(x, x + 2 * Y.DX[d]), min(y, y + 2 * Y.DY[d]), max(x, x + 2 * Y.DX[d]), max(y, y + 2 * Y.DY[d]))
                    ties += [(*w, n) for w in f[0]]
                    flags.append((*f[1], n))
                    boxes.append(f[2])
            if not ok and strict:
                continue
            upright = whole[3] - whole[1] > whole[2] - whole[0]
            if symbol.label == 'gate':
                sides = [UP]
            elif len(symbol.pins) == 2 and not upright:
                sides = [UP, DOWN] if symbol.label == 'side' else [DOWN]
                if symbol.label == 'under' and t & 3 == 2:  # what is over it is under it now
                    sides = [UP]
            else:
                sides = [RIGHT, LEFT]
            for i, side in enumerate(sides):
                if any(d == side and not (n in rails) for _, _, _, d, n in pins) and len(symbol.pins) > 2 and symbol.label != 'gate':
                    continue
                w = s.way(turn=t, flags=flags, ties=ties, none=none, cost=0.5 * i + (3 if t & 4 and symbol.label == 'gate' else 0) + (0 if ok else 30))
                w['leads'] = pins
                w['pins'] = [p for p in pins if p[4] is not None and p[4] not in rails]
                w['rects'] = [(1, b) for b in body] + [(1, b) for b in boxes]
                words_beside(w, ref, val, side, whole if symbol.label != 'gate' else (whole[0] + 1, whole[1] - 0.5 * (symbol.name[0] != 'N' or 1), whole[2] - 1, whole[3]),
                             next((x for _, x, _, d, _ in pins if d == side == UP), None))
                a = w['rects'][-1][1]
                if not w['rects'][-1][0] and any(a[0] < b[2] and b[0] < a[2] and a[1] < b[3] and b[1] < a[3] for b in boxes):
                    w['cost'] += 10  # they would lie on its own signs
            if not s.ways:
                w = s.way(turn=t, flags=flags, ties=ties, none=none, cost=5)
                w['leads'] = pins
                w['pins'] = [p for p in pins if p[4] is not None and p[4] not in rails]
                w['rects'] = [(1, b) for b in body] + [(1, b) for b in boxes]
                words_beside(w, ref, val, UP, whole, next((x for _, x, _, d, _ in pins if d == UP), None))
        if s.ways:
            break
    return s


def box(kind, nets, rails, ref, name, left, right, pitch=2, **part):
    """A chip as a box: its leads in the order of `left` and `right`, those tied to a supply together at the ends."""
    s = Shape(ref=ref, val=name, d='', kind=kind, **part)

    def side(leads):
        """[(lead or None for a gap)] with the ties to supplies above taken to the top, those to ground to the bottom."""
        up = [l for l in leads if l != ',' and nets.get(l) in rails and rails[nets[l]][1] == UP]
        down = [l for l in leads if l != ',' and nets.get(l) in rails and rails[nets[l]][1] == DOWN]
        mid, gap = [], False
        for l in leads:
            if l == ',':
                gap = bool(mid)
            elif l not in up and l not in down:
                if gap:
                    mid.append(None)
                gap = False
                mid.append(l)
        return up + ([None] if up and mid else []) + mid + ([None] if down and (mid or up) else []) + down
    L, R = side(left), side(right)
    top = [l for l in nets if Y.SUPPLY.get(l) == UP]
    bottom = [l for l in nets if Y.SUPPLY.get(l) == DOWN]
    rows = max(len(L), len(R), 1)
    wl, wr = max([width(l) for l in L if l] + [0]), max([width(l) for l in R if l] + [0])
    w = max(4, math.ceil((wl + wr + 18) / U), 2 * max(len(top), len(bottom)) + 2)
    if kind == 'SEVEN_SEGMENT':
        w = 12
    # its name goes over it, left of the signs of its supply
    text = f'{ref} {name}'
    if len(top) and width(text) > w * U - 12 * len(top) + 2 and width(text) <= w * U + 20:
        w = math.ceil((width(text) + 12 * len(top) - 2) / U)
    w += w % 2
    h = pitch * rows + (0 if pitch == 2 else -1)
    for mirrored in (False, True):
        a, b = (R, L) if mirrored else (L, R)
        way = s.way(cost=14 if mirrored else 0, box=(0, 0, w, h))
        rects = [(0, 0, w, h)]
        for leads, x, d in ((a, 0, LEFT), (b, w, RIGHT)):
            y0 = 1
            out, run = x + Y.DX[d], {}
            for i, l in enumerate(leads):
                if l is None:
                    continue
                y, n = y0 + pitch * i, nets.get(l)
                way['pins'].append((l, x, y, d, n))
                if n is None:
                    way['none'].append((x, y))
                elif n in rails:
                    way['ties'].append((x, y, out, y, n))
                    run.setdefault(n, []).append(y)
            last = {}
            for n, ys in run.items():
                up = rails[n][1]
                if len(ys) > 1:
                    way['ties'].append((out, min(ys), out, max(ys), n))
                end = min(ys) if up == UP else max(ys)
                k = last.get(up, 0)
                last[up] = k + 1
                way['flags'].append((out, end, up, n))
                rects.append((min(x, out - 1), min(ys) - (2 if up == UP else 0), max(x, out + 1), max(ys) + (2 if up == DOWN else 0)))
        for leads, y, d in ((top, 0, UP), (bottom, h, DOWN)):
            for i, l in enumerate(leads):
                x, n = w - 1 - 2 * i if d == UP else w // 2 + 2 * i - (len(leads) - 1), nets.get(l)
                way['pins'].append((l, x, y, d, n))
                if n is None:
                    way['none'].append((x, y))
                elif n in rails:
                    rail = rails[n]
                    if rail[1] == d:
                        way['flags'].append((x, y, d, n))
                        rects.append((x - 1, y - 2 if d == UP else y, x + 1, y if d == UP else y + 2))
                    else:
                        way['flags'].append((x, y, d, n))
                        rects.append((x - 1, y - 2 if d == UP else y, x + 1, y if d == UP else y + 2))
        way['leads'] = list(way['pins'])
        way['pins'] = sorted(p for p in way['pins'] if p[4] is not None and p[4] not in rails)
        way['rects'] = [(1, r) for r in rects]
        free = min([p[1] for p in way['leads'] if p[3] == UP] + [w + 99]) * U - 5
        if width(text) <= free or not top:
            way['words'].append((0, -11, text))
            way['rects'].append((0, lines_of(0, -11, width(text))))
        else:
            way['words'].append((0, -11, ref))
            way['rects'].append((0, lines_of(0, -11, width(ref))))
            for i, line in enumerate(reversed(wrap(name, w * U))):
                way['words'].append((0, -23 - 9 * i, line))
                way['rects'].append((0, lines_of(0, -23 - 9 * i, width(line))))
    return s


def names():
    if not hasattr(names, 'lang'):
        with open(LANG) as f:
            names.lang = json.load(f)
    return names.lang


@lru_cache(None)
def called(kind):
    """What a chip's item says it is, without the number in brackets: 'Decade Counter'."""
    with open(os.path.join(ROOT, 'mod/src/main/java/io/github/bernasdzn/voltaic/VoltaicItems.java')) as f:
        item = re.search(rf'case {kind} -> "(\w+)"', f.read())
    for q in ([item[1]] if item else []) + [kind.lower(), kind.lower() + '_chip']:
        if f'item.voltaic.{q}' in names():
            return names()[f'item.voltaic.{q}'].split(' (')[0]
    return kind.replace('_', ' ').capitalize()


def shapes(board, rails, words):
    """The symbols of a board's parts. words: {part index: what the panel calls it}."""
    out, count, notes = [], {}, []

    def ref(letter):
        count[letter] = count.get(letter, 0) + 1
        return f'{letter}{count[letter]}'
    small = {}
    for p in board.parts:
        if len(p.nets) == 2:
            for n in p.nets:
                small[n] = small.get(n, 0) + 1

    def pitch(nets, side):
        """Leads stand further apart where a row of resistors hangs on them, with their values between them."""
        return 3 if sum(nets.get(l) in small and nets[l] not in rails for l in side) >= 3 else 2
    for i, p in enumerate(board.parts):
        names_ = [n for _, _, n in LEADS[p.kind]]
        nets, seen = {}, {}
        for lead, n in zip(names_, p.nets):
            if names_.count(lead) > 1 and (lead == '~' or p.kind == 'RELAY_DPDT'):
                seen[lead] = seen.get(lead, 0) + 1
                lead += str(seen[lead])
            if lead in nets and lead != 'NC':
                assert nets[lead] == n or n is None or nets[lead] is None, (board.name, p.kind, lead)
                n = nets[lead] if n is None else n
            nets[lead] = n
        if p.kind != 'RELAY':  # (there it is a contact, on chips a lead to nowhere)
            nets.pop('NC', None)
        r = ref(LETTER.get(p.kind, 'U'))
        val = compact(value(p.val)) if p.kind in WITH_VALUE else ''
        if i in words:
            val = words[i]
        if p.kind in Y.UNITS:
            n, unit, form = Y.UNITS[p.kind]
            pins = [q for q in Y.GATES[unit].pins]
            unused = []
            for u in range(1, n + 1):
                lead = dict(zip(pins if unit in ('TRISTATE', 'BILATERAL') or 'IN+' in pins else [*pins], form.replace('#', str(u)).split()))
                at = {q: nets[l] for q, l in lead.items()}
                outs = [q for q in ('Y', 'OUT') if q in at]
                if outs and at[outs[0]] is None or unit == 'BILATERAL' and (at['A'] is None and at['B'] is None):
                    unused.append(u)
                    continue
                s = stand(Y.GATES[unit], at, rails, r + (chr(96 + u) if n > 1 else ''), '', part=i, kind=p.kind, lead=lead)
                out.append(s)
            power = {l: nets[l] for l in nets if l in Y.SUPPLY}
            a, b = [l for l in power if Y.SUPPLY[l] == UP], [l for l in power if Y.SUPPLY[l] == DOWN]
            s = Shape(ref=r, val=called(p.kind), d='POWER', part=i, kind=p.kind, lead={'+': a[0], '-': b[0]}, unused=unused)
            w = s.way()
            pins = [('+', 0, -1, UP, power[a[0]]), ('-', 0, 1, DOWN, power[b[0]])]
            w['rects'] = [(1, (0, -1, 0, 1))]
            for q, x, y, d, m in pins:
                if m in rails:
                    w['flags'].append((x, y, d, m))
                    w['rects'].append((1, (-1, y - 2 if d == UP else y, 1, y if d == UP else y + 2)))
            w['leads'] = pins
            w['pins'] = [q for q in pins if q[4] not in rails]
            words_beside(w, r, called(p.kind), RIGHT, (0, -1, 0, 1))
            out.append(s)
        elif p.kind in Y.HALVES:
            left, right = Y.BOXES[p.kind]
            for u in '12':
                l, q = left.replace('#', u).split(), right.replace('#', u).split()
                if all(nets.get(k) is None for k in q):
                    continue
                own = {k: nets[k] for k in l + q}
                if u == '1' or all(nets.get(k) is None for k in right.replace('#', '1').split()):
                    own.update({k: v for k, v in nets.items() if k in Y.SUPPLY})
                name = {'DUAL_FLIP_FLOP': 'D flip-flop', 'DUAL_JK': 'J-K flip-flop', 'DUAL_TIMER': 'Timer', 'DUAL_DECODER_2TO4': 'Decoder'}[p.kind]
                out.append(box(p.kind, own, rails, r + 'ab'[int(u) - 1], name, l, q, part=i))
        elif p.kind in Y.BOXES:
            left, right = Y.BOXES[p.kind]
            left, right = left.split(), right.split()
            known = {l for l in left + right} | set(Y.SUPPLY)
            assert set(nets) <= known, (p.kind, set(nets) - known)
            out.append(box(p.kind, nets, rails, r, ' '.join(filter(None, (called(p.kind), val))), left, right, pitch=max(pitch(nets, left), pitch(nets, right)), part=i))
        else:
            name = p.kind + (str(int(value(p.val))) if p.kind == 'LED' else '')
            out.append(stand(Y.SINGLE[name], nets, rails, r, val, part=i, kind=p.kind))
    return out


def port(side, pins):
    """Pins of the board on the edge of its frame, one under the other. pins: [(index, name, net)]."""
    s = Shape(ref='', val='', d='PORT', ports=[p[0] for p in pins], names=[p[1] for p in pins], side=side)
    s.type = 1 if side == LEFT else 2
    way = s.way(cost=0)
    for i, (_, name, net) in enumerate(pins):
        w = tag(name)
        x0, x1 = (0, w) if side == LEFT else (-w, 0)
        way['rects'] += [(1, (x0, 2 * i, x1, 2 * i)), (2, (x0, 2 * i - 1, x1, 2 * i + 1))]
        way['pins'].append((name, w if side == LEFT else -w, 2 * i, RIGHT if side == LEFT else LEFT, net))
    return s


def tag(name):
    """How many steps the name of a pin takes on the edge."""
    return math.ceil((width(name) + 9) / U)


def power(ports):
    """The supply pins of a board, one over the other on its left edge. ports: [(index, name, UP or DOWN, net)]."""
    s = Shape(ref='', val='', d='POWER_PINS', ports=[p[0] for p in ports], names=[p[1] for p in ports])
    s.type = 1
    w = max(tag(p[1]) for p in ports)
    way = s.way()
    ports = sorted(ports, key=lambda p: p[2] == DOWN)
    s.part['ports'], s.part['names'] = [p[0] for p in ports], [p[1] for p in ports]
    for i, (_, name, up, net) in enumerate(ports):
        y = 2 * i
        way['ties'].append((w, y, w + 2, y, net))
        way['flags'].append((w + 2, y, up, net))
        way['rects'] += [(1, (0, y, w + 2, y)), (2, (0, y - 1, w, y + 1)), (1, (w + 1, y - 2 if up == UP else y, w + 3, y if up == UP else y + 2))]
    return s


def draftsman():
    source = os.path.join(HERE, 'draftsman.cpp')
    with open(source, 'rb') as f:
        tag = hashlib.md5(f.read()).hexdigest()[:10]
    tool = os.path.join(tempfile.gettempdir(), f'draftsman-{tag}')
    if not os.path.exists(tool):
        subprocess.run(['g++', '-O3', '-march=native', '-std=c++17', '-o', tool, source], check=True)
    return tool


AGAIN = False       # to lay out once more what is there already, and keep the better one
CORES = Semaphore(os.cpu_count() or 4)


def attempt(tool, problem, seed, seconds, wide, tall):
    with CORES:
        return subprocess.run([tool, str(seed), str(seconds), str(wide), str(tall)], input=problem, capture_output=True, text=True)


def place(shapes_, gap=2, seconds=10, runs=4, wide=2.0, tall=1.3, said=''):
    """Has the draftsman lay the shapes out, unless it has already. Returns [(way, x, y)] and {net: [(x, y, down)]}."""
    ids = {}
    for s in shapes_:
        for w in s.ways:
            for p in w['pins']:
                ids.setdefault(p[4], len(ids))
    out = [f'{gap} {len(shapes_)} {len(ids)}']
    for s in shapes_:
        out.append(f'{s.type} {len(s.ways)}')
        for w in s.ways:
            out.append(f"{len(w['rects'])} " + ' '.join(f'{h} {a} {b} {c} {d}' for h, (a, b, c, d) in w['rects']) + f" {len(w['pins'])} "
                       + ' '.join(f'{x} {y} {d} {ids[n]}' for _, x, y, d, n in w['pins']) + f" {w['cost']}")
    problem = '\n'.join(out) + '\n'
    kept = os.path.join(DRAWN, said + '.txt')
    key = hashlib.md5((problem if tall == 1.3 else f'{tall} {problem}').encode()).hexdigest()
    best = None
    if os.path.exists(kept):
        with open(kept) as f:
            old = f.read()
        if old.startswith(key):
            text = old.split('\n', 1)[1]
            if not AGAIN:
                return answer(text, ids)
            best = float(text.split(maxsplit=2)[1]), text, 'as it was'
    tool = draftsman()
    with ThreadPoolExecutor(runs) as pool:
        done = list(pool.map(lambda i: attempt(tool, problem, i, seconds, wide, tall), random.sample(range(1, 10000), runs) if AGAIN else range(1, runs + 1)))
    for q in done:
        text, why = q.stdout, q.stderr
        if q.returncode:
            print('   ', said, why.strip().replace('\n', '; '))
            continue
        cost = float(text.split('\n', 1)[0].split()[1])
        if best is None or cost < best[0]:
            best = (cost, text, why.strip())
    assert best, f'{said}: no way to draw it'
    print('   ', said, best[2])
    os.makedirs(DRAWN, exist_ok=True)
    with open(kept, 'w') as f:
        f.write(key + '\n' + best[1])
    return answer(best[1], ids)


def answer(text, ids):
    at, wires, back = [], {}, {v: k for k, v in ids.items()}
    for line in text.splitlines():
        w = line.split()
        if w[0] == 'S':
            at.append(tuple(map(int, w[2:])))
        elif w[0] == 'W':
            wires.setdefault(back[int(w[1])], []).append(tuple(map(int, w[2:])))
    return at, wires


# ---- one board --------------------------------------------------------------------------

PAD = 2
# {(drawing, pins): side}: a bus that goes both ways, and where the chip that it is for has it
BOTH_WAYS = {('departures_platform', 'D'): LEFT, ('voltaic65_processor', 'D'): LEFT, ('voltaic65_memory', 'D'): RIGHT, ('voltaic65_program', 'D'): RIGHT}


class Drawing:
    """A circuit laid out. Steps count from its corner; what is said about it goes on top, see Frame."""

    def __init__(self, name, circuit, seconds, least=0):
        self.name, self.shapes = name, circuit
        self.at, self.wires = place(circuit, seconds=max(1, min(2 * seconds, 0.05 * seconds * len(circuit) ** 1.2)), said=name)
        boxes = [(a + x, b + y, c + x, d + y) for (w, x, y), s in zip(self.at, circuit) for _, (a, b, c, d) in s.ways[w]['rects']]
        boxes += [(x, y, x + 1 - d, y + d) for v in self.wires.values() for x, y, d in v]
        x0, y0, x1, y1 = (f(b[i] for b in boxes) for i, f in enumerate((min, min, max, max)))
        left = [x for (_, x, _), s in zip(self.at, circuit) if s.type == 1]
        right = [x for (_, x, _), s in zip(self.at, circuit) if s.type == 2]
        x0 = left[0] if left else x0 - PAD
        x1 = right[0] if right else x1 + PAD
        if x1 - x0 < least:  # to make room for the title, the ports on the right move out
            for i, ((w, x, y), s) in enumerate(zip(self.at, circuit)):
                if s.type == 2:
                    self.at[i] = (w, x0 + least, y)
                    for _, px, py, _, net in s.ways[w]['pins']:
                        self.wires.setdefault(net, []).extend((k, y + py, 0) for k in range(x + px, x + px + x0 + least - x1))
            if not left and not right:
                x0 -= (least - x1 + x0) // 2
            x1 = x0 + least
        self.w, self.h = x1 - x0, y1 - y0 + PAD
        self.at = [(w, x - x0, y - y0) for w, x, y in self.at]
        self.wires = {n: [(x - x0, y - y0, d) for x, y, d in v] for n, v in self.wires.items()}

    def ports(self):
        """{pin index: (name, side, y)}"""
        out = {}
        for (w, x, y), s in zip(self.at, self.shapes):
            if s.part['d'] in ('PORT', 'POWER_PINS'):
                for i, (q, name) in enumerate(zip(s.part['ports'], s.part['names'])):
                    out[q] = (name, s.part.get('side', LEFT), y + 2 * i)
        return out


class Frame:
    """A drawing on the sheet, with its title and what it does. at: the block it is of."""

    def __init__(self, drawing, title, text, at=None):
        self.drawing, self.title, self.at = drawing, title, at
        self.lines = wrap(text, drawing.w * U - 14)
        self.head = math.ceil((8 + 18 + 9 * len(self.lines) + (4 if at else 10)) / U)  # supplies have a name over their signs
        self.w, self.h = drawing.w, drawing.h + self.head
        self.pins = {}      # {the board's pin: Net}


def room(says):
    """How wide a frame has to be for its (title, text)."""
    w = 24
    while any(2 * width(title) + 16 > w * U or len(wrap(text, w * U - 14)) > 4 for title, text in says):
        w += 1
    return w


def wrap(text, w):
    lines = []
    for word in text.split():
        if lines and width(lines[-1] + ' ' + word) <= w:
            lines[-1] += ' ' + word
        else:
            lines.append(word)
    return lines


def board_drawing(m, drawing, seconds=6, least=0):
    """Of a board of machine m, by the name of its drawing."""
    draw = getattr(m.source, drawing)
    b = draw()
    b.write(os.path.join(ROOT, 'docs/layouts/machines', f'{draw.__module__}_{drawing}.pcb'))
    rails = {'vcc': ('', UP), 'gnd': ('', DOWN)}
    words = {i: t for x, y, _, _, t in b.labels for i, p in enumerate(b.parts) if p.at and tuple(p.at[:2]) == (x, y)}
    circuit = shapes(b, rails, words)
    supply = [(i, name, rails[net][1], net) for i, (_, net, name, _, _, _) in enumerate(b.pins) if net in rails]
    if supply:
        circuit.append(power(supply))
    pins = {name: (i, name, net) for i, (_, net, name, _, _, _) in enumerate(b.pins) if net not in rails}
    side = {name: LEFT if kind == 'IN' else RIGHT for kind, _, name, _, _, _ in b.pins}
    for names_ in bundles().get((draw.__module__, drawing), []):   # those that leave as a bus stay together
        way = BOTH_WAYS.get((f'{draw.__module__}_{drawing}', names_[0].rstrip('0123456789')), side[names_[0]])
        circuit.append(port(way, [pins.pop(n) for n in names_]))
    for name in pins:
        circuit.append(port(side[name], [pins[name]]))
    d = Drawing(f'{draw.__module__}_{drawing}', circuit, seconds, least)
    d.board, d.rails = b, rails
    return d


# ---- the whole machine -------------------------------------------------------------------

LAMPS = {'red': '1', 'yellow': '2', 'amber': '2', 'green': '3', 'blue': '4', 'white': '5'}
DEVICES = {'creative_dc_source': 'SOURCE', 'creative_ac_source': 'AC_SOURCE', 'dc_motor': 'MOTOR', 'tape_recorder': 'TAPE', 'contactor': 'CONTACTOR',
           'aerial_insulator': 'AERIAL', 'earth_stake': 'EARTH', 'knife_switch': 'KNIFE_SWITCH', 'dynamo': 'DYNAMO', 'station_dynamo': 'DYNAMO',
           'circuit_breaker': 'BREAKER', 'solenoid_switch': 'SOLENOID_SWITCH', 'resistor_bank': 'RESISTOR_BANK', 'electric_heater': 'HEATER',
           'electrodes': 'ELECTRODES', 'lead_acid_battery': 'BATTERY', 'voltmeter': 'PANEL_METER',
           'fuse_box': 'FUSE_BOX', 'thermopile': 'THERMOPILE', 'relay': 'CONTACTOR',
           'telephone': 'TELEPHONE', 'line_selector': 'LINE_SELECTOR', 'television_camera': 'TV_CAMERA', 'television_transmitter': 'TV_SENDER',
           'outstation': 'OUTSTATION', 'control_cabinet': 'CONTROL_CABINET', 'television_set': 'TV_SET', 'television_aerial': 'TV_AERIAL',
           'alternator': 'ALTERNATOR', 'field_controller': 'FIELD_CONTROLLER', 'rod_drive': 'ROD_DRIVE', 'reactor_gauge': 'GAUGE'}
# what is plugged into a bus and is no board: what it is called, and its leads left and right
FITTINGS = {'led_screen': 'LED Screen', 'keyboard': 'Keyboard', 'meter_port': 'Meter Port', 'link_port': 'Link Port', 'stock_port': 'Stock Port',
            'network_port': 'Network Port', 'magnetic_drum': 'Magnetic Drum'}


class Net:
    def __init__(self):
        self.ends = []      # (block's name, terminal's name)
        self.rail = None
        self.bus = False    # whether a bus joins these, not wires
        self.apart = False  # whether what it joins may stand in frames of its own


def nets_of(s):
    """[Net] of a schematic: what its wires join, hubs left out."""
    parent = {}

    def find(a):
        parent.setdefault(a, a)
        while parent[a] != a:
            a = parent[a]
        return a
    for pos, (_, _, nbt) in s.blocks.items():
        for w in (nbt or {}).get('VoltaicWires', ()):
            far = tuple(p + w[q] for p, q in zip(pos, ('DX', 'DY', 'DZ')))
            parent[find((pos, w['Term']))] = find((far, w['FarTerm']))
    out, seen = {}, set()
    for name, (pos, terms) in s.named.items():
        if name in s.hubs:
            continue
        for t, (i, _) in terms.items():
            if (pos, i) in parent and (pos, i) not in seen:
                seen.add((pos, i))
                out.setdefault(find((pos, i)), Net()).ends.append((name, t))
    return list(out.values())


@lru_cache(None)
def wiring(m):
    """A machine's schematic, its nets, and its blocks that are no boards: {name: (position, block, properties, nbt)}."""
    s = m.source.schematic(m)
    nets = nets_of(s)
    for (first, *_), plugged in zip((b[0] for b in m.buses), m.plugged()):
        whose = ' ' + first.split()[0].upper() if len(m.buses) > 1 else ''      # (each bus has volts of its own)
        for wire, ends in plugged.items():
            n = Net()
            n.ends, n.bus = [tuple(e.split('.', 1)) for e in ends], True
            for old in [o for o in nets if set(o.ends) & set(n.ends)]:     # what is wired to a board on the bus
                n.ends += [e for e in old.ends if e not in n.ends]
                nets.remove(old)
            if wire in ('VCC', 'GND'):
                n.rail = (f'+{m.volts}V{whose}', UP) if wire == 'VCC' else ('GND', DOWN)
            nets.append(n)
    nets = [n for n in nets if len(n.ends) > 1]
    for end, sign in getattr(s, 'signs', {}).items():
        n = next(n for n in nets if tuple(end.split('.', 1)) in n.ends)
        n.rail, n.apart = (sign[0], UP if sign[1] == 'up' else DOWN), True
    devices = {}
    for name, (pos, _) in s.named.items():
        block, props, nbt = s.blocks[pos]
        block = block.split(':')[1]
        if block != 'circuit_board' and name not in s.hubs and pos not in [d[0] for d in devices.values()]:
            devices[name] = (pos, block, props, nbt)
    # nets that a supply feeds are not drawn from board to board: a sign stands for them
    for name in sorted((n for n, d in devices.items() if 'source' in d[1]), key=lambda n: n != 'ps'):
        v = devices[name][3]['Settings']
        ac = 'voltage_rms' in v
        volts = f"{v['voltage_rms'] if ac else v['voltage']:g}V"
        for n in nets:
            for pole in '+-':
                if (name, pole) in n.ends and not n.rail and not m.buses and (name == 'ps' or len(n.ends) > 3):
                    first = name == 'ps'
                    if name.endswith('_ps'):    # one of several that are alike and have nothing to do with each other: a_ps
                        n.rail = (('+' + volts if pole == '+' else 'GND') + ' ' + name[:-3].upper(), UP if pole == '+' else DOWN)
                        continue
                    n.rail = ((volts + '~' if ac else '+' + volts) if pole == '+' else ('0V~' if ac else 'GND') if first else f'0V ({volts})',
                              UP if pole == '+' else DOWN)
    return s, nets, devices


def digit(m, pin):
    """(what goes before its number, its number) of a pin that is one of a row; None if it is none. On a machine's bus the
    wires go past 9; elsewhere two digits are two numbers."""
    q = re.fullmatch(r'(\D+)(\d+)' if m.buses else r'(.*?)(\d)', pin)
    return q and (q[1], int(q[2]))


class Bus:
    """Nets that go the same way with numbers for names, drawn as one thick line. digits: what each net is called by."""

    def __init__(self, nets, digits):
        self.nets, self.digits = nets, digits


def buses(m):
    """[Bus] of a machine: three or more nets that share two places at least where their pins are numbered."""
    _, nets, _ = wiring(m)
    nets = [n for n in nets if not n.rail]

    def numbered(n):
        ends = [(name, digit(m, t)) for name, t in n.ends if name in m.boards or n.bus]
        return {(name, q[0]): q[1] for name, q in ends if q}
    at = {id(n): numbered(n) for n in nets}
    out, rest = [], [n for n in nets if at[id(n)]]
    while rest:
        group = [rest.pop(0)]
        for a in group:
            for b in [b for b in rest if len(at[id(a)].keys() & at[id(b)].keys()) > 1]:
                group.append(b)
                rest.remove(b)
        if len(group) < 3:
            continue
        places = {}
        for n in group:
            for k, d in at[id(n)].items():
                places.setdefault(k, []).append((d, n))
        most = max(places.values(), key=len)
        group = [n for _, n in sorted(most, key=lambda q: q[0])]
        ranks = {id(n): i for i, n in enumerate(group)}
        if any([ranks[id(n)] for _, n in sorted(v, key=lambda q: q[0])] != sorted(ranks[id(n)] for _, n in v) for v in places.values()):
            continue
        ways = [tuple(d for d, _ in sorted(v, key=lambda q: q[0])) for v in places.values() if len(v) == len(group)]
        out.append(Bus(group, max(ways, key=ways.count)))
    return out


@lru_cache(None)
def bundles():
    """{(module, drawing): [[names of pins that some machine takes away as a bus]]}."""
    out = {}
    for q in MACHINES:
        m = load(q)
        for bus in buses(m):
            for n in bus.nets:
                for name, t in n.ends:
                    if name in m.boards and digit(m, t):
                        draw = getattr(m.source, m.boards[name])
                        kind = next(p[0] for p in draw().pins if p[2] == t) == 'IN'
                        out.setdefault((draw.__module__, m.boards[name]), {}).setdefault((digit(m, t)[0], kind), set()).add((digit(m, t)[1], t))
    return {k: [[t for _, t in sorted(v)] for v in q.values() if len(v) > 1] for k, q in out.items()}


def sheet(m, seconds):
    s, nets, devices = wiring(m)
    # what is wired together, even through a board or a supply, shares a frame for its blocks
    group = {name: name for name in s.named}

    def of(a):
        while group[a] != a:
            a = group[a]
        return a
    for n in nets:
        for e in n.ends[1:] if not n.bus and not n.apart else ():
            group[of(e[0])] = of(n.ends[0][0])
    for a, b in getattr(s, 'beside', ()):
        group[of(a)] = of(b)
    frames, drawings = [], {}
    where = {}                  # (block's name, terminal's name): Net
    for n in nets:
        for e in n.ends:
            where[e] = n
    said = {name: caption(m, name) for name in m.boards}
    says = {}
    for name, drawing in m.boards.items():
        says.setdefault(drawing, []).append(said[name])
    draftsman(), bundles()      # both are asked for by all threads below
    with ThreadPoolExecutor(8) as pool:
        drawings.update(zip(says, pool.map(lambda k: board_drawing(m, k, seconds, room(says[k])), says)))
    for name in m.boards:
        frame = Frame(drawings[m.boards[name]], *said[name], s.named[name][0])
        frame.pins = {i: where.get((name, label)) for label, (i, _) in s.named[name][1].items()}
        frames.append(frame)
    for g in dict.fromkeys(of(n) for n in devices):
        frames.append(world(m, s, g, {n: d for n, d in devices.items() if of(n) == g}, where, seconds))
    return nets, frames


def world(m, s, g, devices, where, seconds):
    """The frame of the blocks that aren't boards: supplies, lamps, motors."""
    count, circuit, rails, ports = {}, [], {}, []
    inside = {n for n, *_ in devices.items()}
    for name, (pos, block, props, nbt) in devices.items():
        terms = {t: where.get((name, t)) for t in s.named[name][1]}
        nets = {t: id(n) if n else None for t, n in terms.items()}
        for n in terms.values():
            if n and n.rail:
                rails[id(n)] = n.rail
            elif n and any(e[0] not in inside for e in n.ends) and n not in ports:
                ports.append(n)
        if block in FITTINGS:
            data = [t for t in nets if re.fullmatch(r'D\d', t)]
            circuit.append(box('voltaic:' + block, nets, rails, name.upper(), '', [t for t in nets if t not in data and t not in ('VCC', 'GND')],
                               data, block=pos, terms={t: i for t, (i, _) in s.named[name][1].items()}))
            continue
        if block in ('led_pilot_light', 'incandescent_lamp'):
            symbol = Y.SINGLE['LAMP' + (LAMPS[props['color']] if 'color' in props else 'y')]
        else:
            symbol = Y.SINGLE[DEVICES[block]]
        if symbol.name == 'TV_SET' and not nets.get('aerial_a'):
            symbol = Y.SINGLE['TV_MONITOR']
        nets = {t: n for t, n in nets.items() if n or t in symbol.pins}     # (few machines have their frame earthed)
        letter = LETTER.get(symbol.name, 'H')
        count[letter] = count.get(letter, 0) + 1
        said = '' if name[-1].isdigit() else 'ON' if name == 'pilot' else name.upper().removesuffix('LAMP')
        if 'source' in block:
            v = nbt['Settings']
            said = f"{v['voltage_rms']:g} V {v['frequency']:g} Hz" if 'voltage_rms' in v else f"{v['voltage']:g} V"
        elif block in ('earth_stake', 'aerial_insulator', 'tape_recorder', 'outstation', 'control_cabinet'):
            said = ''
        elif block in ('circuit_breaker', 'fuse_box'):
            said = f"{nbt['VoltaicSettings']['Rating']:g} A"
        elif block == 'line_selector':
            said = str(nbt['VoltaicSettings']['Number'])
        elif block == 'resistor_bank':
            said = f"{nbt['Setting']:g}"
        circuit.append(stand(symbol, nets, rails, f'{letter}{count[letter]}', said, block=pos, kind='voltaic:' + block,
                             terms={t: i for t, (i, _) in s.named[name][1].items()}))
    for shape in circuit:
        name_signs(shape, rails)
    pins, rows = {}, {}
    for i, n in enumerate(ports):
        label = next(e for e in n.ends if e[0] not in inside)
        # what sources and lamps it hangs on tells the side: a supply's wires leave on the right
        out = any('source' in devices[e[0]][1] for e in n.ends if e[0] in inside) or n.bus and digit(m, label[1]) and label[1][0] == 'D'
        row = digit(m, label[1]) if n.bus else None
        rows.setdefault((RIGHT if out else LEFT, row[0] if row else i), []).append((row[1] if row else 0, i, label[1], id(n)))
        pins[i] = n
    for (side, _), row in rows.items():
        circuit.append(port(side, [q[1:] for q in sorted(row)]))
    title, text = blocks(m, devices)
    d = Drawing(f'{m.module}_blocks' + (f'_{g.split()[0]}' if ' ' in g or m.buses else ''), circuit, seconds, room([(title, text)]))
    d.board, d.rails = None, rails
    frame = Frame(d, title, text)
    frame.pins = pins
    return frame


def name_signs(shape, rails):
    """Writes on a supply's signs which one it is; ground needs no name."""
    for w in shape.ways:
        for x, y, d, n in w['flags']:
            name = rails[n][0]
            if name != 'GND':
                wide = width(name)
                top = y * U - 16 if d == UP else y * U + 13
                w['words'].append((round(x * U - wide / 2), top, name))
                w['rects'].append((0, lines_of(x * U - wide / 2, top, wide)))


REACH = 2   # how far from its frame a bus stands


def assemble(m, seconds=6, sheet_seconds=20):
    nets, frames = sheet(m, seconds)
    bundled = buses(m)
    ids = {id(n): (i, k) for i, bus in enumerate(bundled) for k, n in enumerate(bus.nets)}
    lines = [(b.nets, b.digits) for b in bundled]
    outside = {id(n) for f in frames for n in f.pins.values()}
    for n in nets:
        if id(n) in outside and not n.rail and id(n) not in ids:
            ids[id(n)] = len(lines), None
            lines.append(([n], None))
    big, bars = [], {}      # {line: [(frame, x, y0, y1)]}, the bars of buses along the frames
    for k, f in enumerate(frames):
        shape = Shape(ref='', val='', d='FRAME')
        w = shape.way()
        w['rects'] = [(1, (0, 0, f.w, f.h))]
        taps = []
        for i, (name, side, y) in f.drawing.ports().items():
            n, y = f.pins.get(i), y + f.head
            if n is None:
                continue
            if n.rail:
                reach = 2 + (0 if n.rail[0] == 'GND' else math.ceil((width(n.rail[0]) + 4) / U))
                w['rects'].append((1, (-reach, y, 0, y) if side == LEFT else (f.w, y, f.w + reach, y)))
            elif ids[id(n)][1] is None:
                w['pins'].append((f'{i}', 0 if side == LEFT else f.w, y, side, ids[id(n)][0]))
            else:
                taps.append((side, ids[id(n)][0], y))
        taps.sort()
        while taps:     # pins of a bus next to each other share a bar
            side, line, y0 = taps.pop(0)
            y1 = y0
            while taps and taps[0] == (side, line, y1 + 2):
                y1 = taps.pop(0)[2]
            x = -REACH if side == LEFT else f.w + REACH
            w['rects'].append((1, (min(x, 0), y0 - 1, max(x, 0), y1)))
            w['pins'].append((f'bus{y0}', x, (y0 + y1) // 2 - 1, side, line))
            bars.setdefault(line, []).append((k, x, y0 - 1, y1 - 1))
        big.append(shape)
    at, wires = place(big, gap=4, seconds=sheet_seconds, wide=5.0, tall=1.7, said=f'{m.module}_sheet')
    for line, v in bars.items():
        for k, x, y0, y1 in v:
            wires.setdefault(line, []).extend((at[k][1] + x, y, 1) for y in range(at[k][2] + y0, at[k][2] + y1))
    return pack(m, frames, at, wires, lines, ids)


def runs(steps):
    """Steps of wire as straight lines, and the points where three meet."""
    lines, arms = [], {}
    for x, y, d in steps:
        for q in ((x, y), (x + 1 - d, y + d)):
            arms[q] = arms.get(q, 0) + 1
    have = set(steps)
    for x, y, d in sorted(have):
        dx, dy = 1 - d, d
        if (x - dx, y - dy, d) in have:
            continue
        n = 1
        while (x + n * dx, y + n * dy, d) in have:
            n += 1
        lines += [x, y, x + n * dx, y + n * dy]
    return lines, [v for q, n in sorted(arms.items()) if n > 2 for v in q]


def pack(m, frames, at, wires, lines, ids):
    """All of it as the game reads it."""
    boxes = [(x, y, x, y) for v in wires.values() for x, y, _ in v]
    boxes += [(x - 8, y, x + f.w + 8, y + f.h) for (_, x, y), f in zip(at, frames)]
    x0, y0, x1, y1 = (f(b[i] for b in boxes) for i, f in enumerate((min, min, max, max)))
    title, text = CAPTIONS[m.module]['']
    short = 90 - (x1 - x0 - 8)
    if short > 0:       # a sheet as wide as its heading
        x0, x1 = x0 - short // 2, x1 + short - short // 2
    says = wrap(text, min(max(x1 - x0 - 8, 90), 130) * U)
    head = 9 + math.ceil((9 * len(says) + 4) / U)       # the machine's name and how to follow it
    x0, y0, x1, y1 = x0 - 4, y0 - 4 - head, x1 + 4, y1 + 4
    out = {'w': x1 - x0, 'h': y1 - y0, 'title': title, 'text': says, 'drawings': [], 'boards': [], 'nets': [], 'signs': []}
    index = {}
    for i, ((_, x, y), f) in enumerate(zip(at, frames)):
        if id(f.drawing) not in index:
            index[id(f.drawing)] = len(out['drawings'])
            out['drawings'].append(packed(f.drawing))
        out['boards'].append({'d': index[id(f.drawing)], 'x': x - x0, 'y': y - y0, 'head': f.head, 'title': f.title, 'text': f.lines,
                              **({'at': list(f.at)} if f.at else {})})
        out['signs'] += [[i, p, n.rail[0], int(n.rail[1] == UP)] for p, n in f.pins.items() if n and n.rail]
    ends = {}
    for i, f in enumerate(frames):
        for p, n in f.pins.items():
            if n and not n.rail:
                line, bit = ids[id(n)]
                ends.setdefault(line, []).append([i, p] + ([bit] if bit is not None else []))
    for line, (_, digits) in enumerate(lines):
        w, dots = runs([(x - x0, y - y0, d) for x, y, d in wires.get(line, [])])
        out['nets'].append({'w': w, 'd': dots, 'ends': ends[line], **({'bus': digits} if digits else {})})
    return out


def packed(d):
    ways = [s.ways[w] for (w, _, _), s in zip(d.at, d.shapes)]
    names_ = list(dict.fromkeys(n for w in ways for n in [q[4] for q in w.get('leads', w['pins'])] + [f[3] for f in w['flags']] if n is not None))
    ids = {n: i for i, n in enumerate(names_)}
    out = {'name': d.board.name if d.board else '', 'w': d.w, 'h': d.h, 'parts': [], 'ports': [], 'nets': []}
    for (w, x, y), s in zip(d.at, d.shapes):
        way, p = s.ways[w], s.part
        if p['d'] == 'PORT':
            for q, (name, px, py, _, n) in zip(p['ports'], way['pins']):
                out['ports'].append([q, name, int(p['side'] == LEFT), y + py, ids[n], x + px])
            continue
        if p['d'] == 'POWER_PINS':
            for i, (q, name) in enumerate(zip(p['ports'], p['names'])):
                out['ports'].append([q, name, 1, y + 2 * i, ids[way['flags'][i][3]], x + way['ties'][i][0]])
            part = {}
        else:
            part = {'k': p['kind'], 'n': p['ref'], 's': p['d'], 't': way['turn'], 'x': x, 'y': y}
            if 'part' in p:
                part['i'] = p['part']
            if 'block' in p:
                part['at'] = list(p['block'])
                part['terms'] = [p['terms'][q[0]] for q in way['leads']]
            if p.get('unused'):
                part['unused'] = p['unused']
            if 'box' in way:
                part['box'] = way['box'][2:]
                if p['kind'] == 'SEVEN_SEGMENT':
                    part['art'] = ['SEGMENTS', x + way['box'][2] / 2 + 1, y + way['box'][3] / 2]
            # every lead: its name on the part, where it ends, which way, its net or -1
            lead = p.get('lead', {})
            part['pins'] = [[lead.get(l, l), px + x, py + y, pd, -1 if n is None else ids[n]] for l, px, py, pd, n in way['leads']]
            part['words'] = [[wx + x * U, wy + y * U, t] for wx, wy, t in way['words']]
            out['parts'].append(part)
        for a, b, c, e, n in way['ties']:
            out['nets'].append((ids[n], [a + x, b + y, c + x, e + y]))
        for a, b, e, n in way['flags']:
            out.setdefault('signs', []).append([a + x, b + y, e, int(d.rails[n][1] == UP), ids[n]])
    lines = [[] for _ in names_]
    dots = [[] for _ in names_]
    for i, l in out['nets']:
        lines[i] += l
    for n, v in d.wires.items():
        w, q = runs(v)
        lines[ids[n]] += w
        dots[ids[n]] += q
    out['nets'] = [{'w': w, 'd': q, **({'rail': d.rails[n][0]} if n in d.rails else {})}
                   for n, w, q in zip(names_, lines, dots)]
    return out


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    symbols_ = {n: [[k, r, p] for k, r, p in q.strokes] for n, q in {**Y.SINGLE, **Y.GATES}.items()} | {n: [list(q) for q in v] for n, v in Y.ART.items()}
    with open(os.path.join(OUT, 'symbols.json'), 'w') as f:
        json.dump(symbols_, f, separators=(',', ':'))
    args = sys.argv[1:]
    # more time for the draftsman makes a better sheet: python3 diagram.py --again --seconds 60 voltaic16
    seconds = float(args.pop(args.index('--seconds') + 1)) if '--seconds' in args else 20
    AGAIN = '--again' in args
    for q in [a for a in args if a[0] != '-'] or MACHINES + JOBS:
        data = assemble(load(q), sheet_seconds=seconds)
        path = os.path.join(OUT, q + '.json')
        with open(path, 'w') as f:
            json.dump(data, f, separators=(',', ':'), ensure_ascii=False)
        print(f"{q}: {data['w']} x {data['h']} steps, {len(data['boards'])} frames, {os.path.getsize(path) // 1024} KB")
