#!/usr/bin/env python3
"""Builds the sensor .pcb layouts (thermostat, daylight switch, speed governor, sound trigger,
metal detector) and routes them.

Run: python3 tools/pcb/sensor_layouts.py [outdir [file.pcb ...]]   (default docs/layouts/sensors)

Each board is a netlist (SPEC below: parts with the nets on their leads) plus the position of
every part (POS). planner.Plan routes the nets (deterministic, so a rerun gives the same
files). The positions were found by `python3 tools/pcb/sensor_layouts.py --search NAME SEED
ITERATIONS`, a simulated-annealing search that moves parts about and keeps what routes with the
fewest jumpers; it prints a POS entry to paste back in. Labels are put in the free space left
afterwards. SensorLayoutsTest simulates each file from disk.

Every board runs on 12 V and has a LABEL, named pins and one copper layer. The setpoint pots all
start at the middle of their travel and the reference chains put the design value (60 C, 20 lux,
half speed, ...) there, so a board works as drawn and a click or two of the pot trims it.
"""
import json
import math
import os
import random
import sys
import time

from planner import DX, DY, Plan, best, point

SUPPLY = 12.0
OPAMP = ['1OUT', '1IN-', '1IN+', 'GND', '2IN+', '2IN-', '2OUT', 'VCC']
PIN_CODE = {'VCC': 'V', 'GND': 'G', 'IN': 'I', 'OUT': 'O'}


def dip8():
    return [(i, 3) for i in range(4)] + [(3 - i, 0) for i in range(4)]


class SPlan(Plan):
    """Plan plus the sensor parts: op-amp, potentiometer, labels, named pins, and a jumper that
    only hops over bare points and traces (never over a part's lead or body)."""

    def __init__(self, name):
        super().__init__(name)
        self.labels = []   # (x, y, text)

    def opamp(self, x, y, d, nets, comment='U1'):
        """Dual op-amp (VT358). Leads not in nets float on their own net. The cells between the two
        lead rows stay free of copper."""
        leads = []
        for (a, c), nm in zip(dip8(), OPAMP):
            cell = point(x, y, d, a, c)
            net = nets.get(nm, f'{comment}.{nm}')
            self._claim(cell, net, f'{comment}.{nm}')
            leads.append((cell, net))
        for a in range(4):
            for c in (1, 2):
                cell = point(x, y, d, a, c)
                assert cell not in self.cell, ('under the chip', cell)
                self.blocked.add(cell)
        self.parts.append(('OA', x, y, d, 0, comment, leads, None))

    def pot(self, x, y, d, value, a, w, b, comment='pot'):
        """Track from a at (x, y) to b two steps along d; the wiper on the point between."""
        cells = [(x, y), (x + DX[d], y + DY[d]), (x + 2 * DX[d], y + 2 * DY[d])]
        for c, n in zip(cells, (a, w, b)):
            self._claim(c, n, comment)
        self.parts.append(('T', x, y, d, value, comment, list(zip(cells, (a, w, b))), None))

    def _hop_ok(self, a, b):
        leads = {c for part in self.parts for c, n in part[6]} | {(x, y) for k, i, x, y, n, nm in self.pins}
        dx = (b[0] > a[0]) - (b[0] < a[0])
        dy = (b[1] > a[1]) - (b[1] < a[1])
        c = (a[0] + dx, a[1] + dy)
        while c != b:
            if c in self.blocked or c in leads:
                return False
            c = (c[0] + dx, c[1] + dy)
        return True

    def _search(self, net, tree, targets, jump_cost, avoid, bend=0.6):
        import heapq
        start = [(c, -1) for c in tree]
        dist = {st: 0 for st in start}
        prev = {}
        pq = [(0, st) for st in start]
        heapq.heapify(pq)
        while pq:
            dd, st = heapq.heappop(pq)
            if dd > dist[st]:
                continue
            c, h = st
            if c in targets:
                path = []
                while st in prev:
                    pr, kind = prev[st]
                    path.append((kind, pr[0], st[0]))
                    st = pr
                return path[::-1]
            for d in range(4):
                n = (c[0] + DX[d], c[1] + DY[d])
                if self._free(n, net) and frozenset((c, n)) not in self.segset:
                    cost = 1 + (bend if h not in (-1, d) else 0) + (5 if n in avoid else 0)
                    ns = (n, d)
                    if dd + cost < dist.get(ns, 1e9):
                        dist[ns] = dd + cost
                        prev[ns] = (st, 'w')
                        heapq.heappush(pq, (dd + cost, ns))
                for span in range(2, 6):
                    n = (c[0] + DX[d] * span, c[1] + DY[d] * span)
                    if self._free(n, net) and self._hop_ok(c, n):
                        cost = jump_cost + span
                        ns = (n, -1)
                        if dd + cost < dist.get(ns, 1e9):
                            dist[ns] = dd + cost
                            prev[ns] = (st, 'j')
                            heapq.heappush(pq, (dd + cost, ns))
        return None

    # ---- labels: put in the free space left once everything is routed ----
    def occupied(self):
        occ = set(self.cell) | self.blocked
        for a, b, n in self.segs:
            occ.add(a)
            occ.add(b)
        for x, y, d, s, n in self.jumps:
            for k in range(s + 1):
                occ.add((x + DX[d] * k, y + DY[d] * k))
        for kind, x, y, d, *rest in self.parts:
            if kind in ('SC', 'MI'):  # a ring and a capsule wider than their leads: a text beside them is hidden
                cx, cy = x + DX[d], y + DY[d]
                occ |= {(cx + i, cy + j) for i in (-1, 0, 1) for j in (-1, 0, 1)}
        return occ

    @staticmethod
    def label_width(text):
        """How many points a label covers: about 0.6 of one a character, from its own point on."""
        return max(1, math.ceil(0.6 * len(text)))

    def label_spots(self, text):
        """Where the text fits on free points without running off the board."""
        occ = self.occupied()
        for x, y, t in self.labels:
            occ |= {(x + k, y) for k in range(self.label_width(t))}
        width = self.label_width(text)
        return [(x, y) for y in range(1, 15) for x in range(0, 16 - width)
                if all((x + k, y) not in occ for k in range(width))]

    def label_near(self, text, near=None):
        """Puts text on the free run of points nearest {@code near}, or the first free run from the
        bottom of the board. A label of two words that fits nowhere whole goes on two lines, or
        with the second word further along: always in reading order, and close together."""
        ref = near or (8, 14)

        def cost(at):
            return abs(at[0] - ref[0]) + 1.5 * abs(at[1] - ref[1])

        spots = self.label_spots(text)
        if spots:
            x, y = min(spots, key=lambda at: (cost(at), at))
            self.labels.append((x, y, text))
            return
        assert ' ' in text, ('no room for the label', text)
        first, second = text.split(' ', 1)
        pairs = []
        for a in self.label_spots(first):
            for b in self.label_spots(second):
                gap = b[0] - a[0] - self.label_width(first)
                if b[1] == a[1] and gap >= 0:
                    apart = gap
                elif 0 < b[1] - a[1] <= 2:
                    apart = 4 * (b[1] - a[1] - 1) + abs(b[0] - a[0])
                else:
                    continue
                pairs.append((3 * apart + min(cost(a), cost(b)), a, b))
        assert pairs, ('no room for the label', text)
        _, a, b = min(pairs)
        self.labels += [(*a, first), (*b, second)]

    def check_pins(self):
        for k, i, x, y, n, name in self.pins:
            assert len(name) <= 12, name
        for x, y, text in self.labels:
            assert 0 <= x < 16 and 0 <= y < 16
            assert ',' not in text and ';' not in text and '|' not in text, text

    def encode(self, volts=SUPPLY):
        ps = []
        for code, x, y, d, v, cm, leads, body in self.parts:
            ps.append(f'{code},{x},{y},{d},{float(v)!r}')
        for a, b, n in self.segs:
            d = 0 if b[0] > a[0] else 1 if b[1] > a[1] else 2 if b[0] < a[0] else 3
            ps.append(f'W,{a[0]},{a[1]},{d},0.0')
        for x, y, d, s, n in self.jumps:
            ps.append(f'J,{x},{y},{d},{float(s)!r}')
        for x, y, text in self.labels:
            ps.append(f'LA,{x},{y},0,0.0,0,{text}')
        pins = ';'.join(f'{PIN_CODE[k]},{i},{x},{y},0.0,{name}' for k, i, x, y, n, name in self.pins)
        return f'VB2|{float(volts)!r}|{self.name}|1|{";".join(ps)}|{pins}\n'


# ---------------------------------------------------------------- netlists
class Spec:
    """A board as a netlist: parts by name with the nets on their leads, pins, and where the chip goes."""

    def __init__(self, name, caption, opamp, nets, pins, mrail=None, notes=()):
        self.name, self.caption, self.opamp, self.nets, self.pins = name, caption, opamp, nets, pins
        self.mrail = mrail
        self.parts = {}   # name -> (shape, code, value, nets...)
        self.notes = notes   # (text, near part name)

    def two(self, name, code, value, a, b):
        self.parts[name] = ('two', code, value, a, b)

    def r(self, name, value, a, b):
        self.two(name, 'R', value, a, b)

    def c(self, name, value, a, b):
        self.two(name, 'C', value, a, b)

    def d(self, name, a, b, volts=0):
        self.two(name, 'D', volts, a, b)

    def led(self, name, a, b):
        self.two(name, 'E', 1.0, a, b)

    def span(self, name, code, value, a, b):
        self.parts[name] = ('span', code, value, a, b)

    def pot(self, name, value, a, w, b):
        self.parts[name] = ('pot', 'T', value, a, w, b)


def build(spec, pos, partial=False):
    """The routed-or-not plan for a spec with every part at pos[name] = (x, y, direction)."""
    p = SPlan(spec.name)
    p.wire('VCC', (0, 0), (15, 0))
    p.wire('GND', (0, 15), (15, 15))
    if spec.mrail is not None:
        p.wire('M', (0, spec.mrail), (15, spec.mrail))
    for kind, idx, label, net, where in spec.pins:
        x, y = pos.get('pin ' + label, where if isinstance(where, tuple) else (0 if where == 'L' else 15, 8))
        p.pin(kind, idx, x, y, net, label)
    x, y, d = pos['U']
    p.opamp(x, y, d, spec.opamp)
    for name, part in spec.parts.items():
        if partial and name not in pos:
            continue
        x, y, d = pos[name]
        if part[0] == 'two':
            p.two(part[1], x, y, d, part[2], part[3], part[4], name)
        elif part[0] == 'span':
            p.span(part[1], x, y, d, part[2], part[3], part[4], name)
        else:
            p.pot(x, y, d, part[2], part[3], part[4], part[5], name)
    return p


def route_all(p, nets):
    """Routes every net in order; returns the number that could not be."""
    failed = 0
    for n in nets:
        try:
            p.route(n)
        except AssertionError:
            failed += 1
    return failed


def evaluate(spec, pos, jump_weight=25):
    try:
        p = build(spec, pos)
    except AssertionError:
        return None
    failed = route_all(p, spec.nets)
    if not failed:
        try:
            put_labels(spec, pos, p)
        except AssertionError:
            failed = 0.5   # routes, but leaves no room for the lettering
    return failed * 1000 + len(p.jumps) * jump_weight + len(p.segs), failed, p


def finish(spec, pos):
    """The routed plan with its labels, trying net orders for the fewest jumpers."""
    top = None
    rnd = random.Random(1)
    for t in range(60):
        p = build(spec, pos)
        order = list(spec.nets)
        if t:
            rnd.shuffle(order)
        if route_all(p, order) or p.check():
            continue
        try:
            put_labels(spec, pos, p)
        except AssertionError:
            continue
        score = len(p.jumps) * 25 + len(p.segs)
        if top is None or score < top[0]:
            top = (score, p)
    assert top, (spec.name, 'no routing')
    p = top[1]
    p.check_pins()
    return p


def put_labels(spec, pos, p):
    if os.environ.get('SKIP_LABELS'):
        return
    p.label_near(spec.caption)
    for text, near in spec.notes:
        x, y, d = pos[near]
        p.label_near(text, (x + 1, y))


def random_move(spec, pos, rnd):
    q = dict(pos)
    names = [k for k in q if k != 'U']
    for _ in range(rnd.choice([1, 1, 2])):
        n = rnd.choice(names)
        if n.startswith('pin '):
            kind, idx, label, net, where = [pn for pn in spec.pins if 'pin ' + pn[2] == n][0]
            if where in ('L', 'R'):
                q[n] = (0 if where == 'L' else 15, rnd.randrange(1, 15))
            continue
        x, y, d = q[n]
        if rnd.random() < 0.25:
            d = rnd.randrange(4)
        else:
            x += rnd.choice([-2, -1, 0, 1, 2])
            y += rnd.choice([-2, -1, 0, 1, 2])
        q[n] = (max(0, min(15, x)), max(1, min(14, y)), d)
    return q


def fill_missing(spec, pos, rnd):
    """Gives parts without a position (after a netlist edit) a random free one."""
    pos = dict(pos)
    for name in spec.parts:
        tries = 0
        while name not in pos:
            trial = dict(pos)
            trial[name] = (rnd.randrange(0, 16), rnd.randrange(1, 15), rnd.randrange(4))
            tries += 1
            try:
                build(spec, trial, partial=True)
            except AssertionError:
                assert tries < 2000, ('no room for', name)
                continue
            pos = trial
    return pos


def search(spec, pos, seed, iterations, jump_weight=100):
    """Simulated annealing over the positions; prints the best POS entry found."""
    rnd = random.Random(seed)
    pos = fill_missing(spec, pos, rnd)
    r = evaluate(spec, pos, jump_weight)
    cur, cur_s = pos, r[0] if r else 1e9
    best_pos, best_s = cur, cur_s
    t0 = time.time()
    for it in range(iterations):
        q = random_move(spec, cur, rnd)
        r = evaluate(spec, q, jump_weight)
        if r is None:
            continue
        s = r[0]
        temp = 60 * (1 - it / iterations) + 1
        if s <= cur_s or rnd.random() < math.exp(-(s - cur_s) / temp):
            cur, cur_s = q, s
            if s < best_s:
                best_pos, best_s = q, s
                print(f'# {it}: score {s} failed {r[1]} jumpers {len(r[2].jumps)} ({time.time() - t0:.0f} s)', flush=True)
    print(json.dumps({k: list(v) for k, v in best_pos.items()}))
    return best_pos


def vcc_gnd():
    return [('VCC', 1, '12V', 'VCC', (0, 0)), ('GND', 1, 'GND', 'GND', (0, 15))]


# ---------------------------------------------------------------- thermostat and daylight switch
#  Both are the same board: a divider (a fixed resistor above, the sensor below) gives S, a pot chain
#  gives REF, and op-amp A compares S (IN+, with a resistor from OUT for hysteresis) against REF
#  (IN-). A thermistor or photocell at the bottom makes S high when it is cold / dark, so OUT goes
#  high (and the LED lights) then. B is unused and tied off. The pot chain puts the trip point at
#  the middle of the pot's travel.


def sensor_comparator(name, caption, sensor, rsensor, r_top, ra, rb, rf):
    s = Spec(name, caption, {'VCC': 'VCC', 'GND': 'GND', '1OUT': 'OUT', '1IN-': 'REF', '1IN+': 'S',
                             '2IN+': 'GND', '2IN-': 'B', '2OUT': 'B'},
             ['GND', 'VCC', 'OUT', 'S', 'REF', 'B', 'ra', 'rb', 'led'],
             vcc_gnd() + [('OUT', 1, 'OUT', 'OUT', 'R')], notes=[('SET', 'POT')])
    s.r('Rtop', r_top, 'VCC', 'S')
    s.two('SENSOR', sensor, rsensor, 'S', 'GND')
    s.r('Rf', rf, 'OUT', 'S')
    s.r('Ra', ra, 'VCC', 'ra')
    s.pot('POT', 10e3, 'ra', 'REF', 'rb')
    s.r('Rb', rb, 'rb', 'GND')
    s.r('Rled', 680.0, 'OUT', 'led')
    s.led('LED', 'led', 'GND')
    return s


# 12V - 10k - S - thermistor 10k - GND. The bead is 2.5k at 60 C, so S = 2.4 V there; the chain
# 12V - 27k - [10k pot] - 2.7k - GND gives REF = 2.3 V at mid travel (the trip, a little above
# 60 C with the hysteresis); 100k of hysteresis is about 3.5 C.
THERMOSTAT = sensor_comparator('Thermostat', 'Thermostat', 'TH', 10e3, 10e3, 27e3, 2.7e3, 100e3)
# S falls as the light rises; REF is 6 V at mid travel; S crosses it with the cell at about 10k
# (about 20 lux) going dark, and 47k of hysteresis puts the other trip at about 33 lux.
DAYLIGHT = sensor_comparator('Daylight Switch', 'Daylight Switch', 'LD', 20e3, 10e3, 3.3e3, 3.3e3, 47e3)

STD_POS = {'U': (6, 6, 0), 'Rtop': (5, 5, 2), 'SENSOR': (1, 8, 1), 'Rf': (5, 8, 3), 'Ra': (11, 1, 1),
          'POT': (12, 3, 2), 'Rb': (7, 2, 0), 'Rled': (11, 13, 1), 'LED': (9, 14, 3),
          'pin OUT': (15, 14)}


# ---------------------------------------------------------------- speed governor
#  TACHO (0-24 V from a tacho dynamo on the motor shaft) -> 30k/10k divider -> T4 (0-6 V).
#  A (non-inverting): IN+ = T4, IN- = G, with Rg 100k from the set-point SETB to G and the feedback
#  Rf 910k + Cf 1 uF (in series, so no DC path) from OUT to G:
#       OUT = SETB + (T4 - SETB) * (1 + (Rf + 1/sCf) / Rg)
#  that is proportional gain 10 plus an integrator (time constant Rg * Cf * 10, about 1 s), and OUT
#  rises when the shaft is too fast. B follows the pot wiper, so the 100k does not load it.
#  The chain 12V - 13k - [10k pot] - 1k - GND puts SETB at 3.0 V at mid travel: half speed.
GOVERNOR = Spec('Speed Governor', 'Speed Governor',
                {'VCC': 'VCC', 'GND': 'GND', '1OUT': 'OUT', '1IN-': 'G', '1IN+': 'T4',
                 '2IN+': 'W', '2IN-': 'SETB', '2OUT': 'SETB'},
                ['GND', 'VCC', 'OUT', 'T4', 'G', 'SETB', 'W', 'fb', 'ra', 'rb', 'led', 'TACHO'],
                vcc_gnd() + [('IN', 1, 'TACHO', 'TACHO', 'L'), ('OUT', 1, 'OUT', 'OUT', 'R')], notes=[('SET', 'POT')])
GOVERNOR.r('Rt1', 30e3, 'TACHO', 'T4')
GOVERNOR.r('Rt2', 10e3, 'T4', 'GND')
GOVERNOR.r('Rg', 100e3, 'SETB', 'G')
GOVERNOR.r('Rf', 910e3, 'OUT', 'fb')
GOVERNOR.c('Cf', 1e-6, 'fb', 'G')
GOVERNOR.r('Ra', 13e3, 'VCC', 'ra')
GOVERNOR.pot('POT', 10e3, 'ra', 'W', 'rb')
GOVERNOR.r('Rb', 1e3, 'rb', 'GND')
GOVERNOR.r('Rled', 2200.0, 'OUT', 'led')
GOVERNOR.led('LED', 'led', 'GND')


# ---------------------------------------------------------------- sound trigger
#  The carbon microphone sits in series with 560 from 12 V (11 mA); sound modulates its resistance
#  and so the voltage at MIC. 1 uF couples MIC into IN+ of A, which is held at mid-rail M (two 100k
#  and 4.7 uF) through 100k. A is a non-inverting amplifier of gain 101 (Rf 100k, Rg 1k) with Rg
#  returned to M through 10 uF, so its DC gain is 1 and its output sits at M. A diode charges 1 uF
#  (P) from A's output and a 1M from P to M lets it go again (1 s time constant: 2 to 3 s above the
#  threshold). B compares P (IN+) with the pot's REF (IN-, 6.25 to 6.9 V) and lights the LED.
SOUND = Spec('Sound Trigger', 'Sound Trigger',
             {'VCC': 'VCC', 'GND': 'GND', '1OUT': 'AOUT', '1IN-': 'AN', '1IN+': 'AP',
              '2IN+': 'P', '2IN-': 'REF', '2OUT': 'OUT'},
             ['GND', 'VCC', 'OUT', 'M', 'MIC', 'AP', 'AN', 'AOUT', 'gx', 'P', 'REF', 'ra', 'rb', 'led'],
             vcc_gnd() + [('OUT', 1, 'OUT', 'OUT', 'R')], notes=[('SENS', 'POT')])
SOUND.r('Rmic', 560.0, 'VCC', 'MIC')
SOUND.span('MIC', 'MI', 500.0, 'MIC', 'GND')
SOUND.c('C1', 1e-6, 'MIC', 'AP')
SOUND.r('Rbias', 100e3, 'AP', 'M')
SOUND.r('Rm1', 100e3, 'VCC', 'M')
SOUND.r('Rm2', 100e3, 'M', 'GND')
SOUND.c('Cm', 4.7e-6, 'M', 'GND')
SOUND.r('Rf', 100e3, 'AOUT', 'AN')
SOUND.r('Rg', 1e3, 'AN', 'gx')
SOUND.c('Cg', 10e-6, 'gx', 'M')
SOUND.d('D1', 'AOUT', 'P')
SOUND.c('Cp', 1e-6, 'P', 'GND')
SOUND.r('Rp', 1e6, 'P', 'M')
SOUND.r('Ra', 82e3, 'VCC', 'ra')
SOUND.pot('POT', 10e3, 'ra', 'REF', 'rb')
SOUND.r('Rb', 100e3, 'rb', 'GND')
SOUND.r('Rled', 680.0, 'OUT', 'led')
SOUND.led('LED', 'led', 'GND')


# ---------------------------------------------------------------- metal detector
#  A is a Wien-bridge oscillator at 100 Hz (16k and 100 nF) round the mid-rail M: IN+ takes the
#  series RC / parallel RC network from OSC, IN- the gain divider Rg to M and Rf1 + (Rf2 across two
#  antiparallel diodes) from OSC, so the gain is a little over 3 until the diodes conduct and take the
#  amplitude down to where it holds, well inside what the output can swing. Rpd keeps a few mA in the
#  output's upper transistor, so it never hands over to the lower one in mid wave (a VT358 clicks
#  there); that and the low frequency keep the board cheap to simulate.
#  OSC feeds two arms of a bridge. One is Rdrv into the search coil (1 H, 63 ohm of wire) in parallel
#  with Ct: the tank is tuned a little above the oscillator, on the steep side of its resonance, so
#  iron, which raises the coil's inductance, brings it closer and the tank's voltage rises (copper
#  does the opposite). The other is the divider Ra - NULL pot - Rb. A diode, 220k and 4.7 uF take the
#  peak of each, DET and REF, and B compares them and lights the LED when DET is above. Supply,
#  oscillator level and diode drop move both alike, so the null holds from 11 to 13 V. An iron block
#  beside the board moves DET by about 100 mV; the pot at mid travel wants 50.
def metal_detector(ct=2.2e-6, ra=3.6e3, rb=3.9e3):
    s = Spec('Metal Detector', 'Detector',
             {'VCC': 'VCC', 'GND': 'GND', '1OUT': 'OSC', '1IN-': 'NG', '1IN+': 'WP',
              '2IN+': 'DET', '2IN-': 'REF', '2OUT': 'OUT'},
             ['GND', 'VCC', 'M', 'OSC', 'WP', 'NG', 'n1', 'f1', 'T', 'DET', 'REF', 'OUT', 'W', 'ra', 'rb', 'led'],
             vcc_gnd() + [('OUT', 1, 'OUT', 'OUT', 'R')], notes=[('NULL', 'POT')])
    s.r('Rm1', 2.2e3, 'VCC', 'M')
    s.r('Rm2', 2.2e3, 'M', 'GND')
    s.c('Cm', 47e-6, 'M', 'GND')
    s.r('Rpd', 1e3, 'OSC', 'GND')
    s.r('Rws', 16e3, 'OSC', 'n1')
    s.c('Cws', 100e-9, 'n1', 'WP')
    s.r('Rwp', 16e3, 'WP', 'M')
    s.c('Cwp', 100e-9, 'WP', 'M')
    s.r('Rg', 10e3, 'NG', 'M')
    s.r('Rf1', 15e3, 'OSC', 'f1')
    s.r('Rf2', 22e3, 'f1', 'NG')
    s.d('Dp', 'f1', 'NG')
    s.d('Dn', 'NG', 'f1')
    s.r('Rdrv', 4.7e3, 'OSC', 'T')
    s.span('SC', 'SC', 1.0, 'T', 'M')
    s.c('Ct', ct, 'T', 'M')
    s.d('Dd', 'T', 'DET')
    s.r('Rdet', 220e3, 'DET', 'M')
    s.c('Cdet', 4.7e-6, 'DET', 'M')
    s.r('Ra', ra, 'OSC', 'ra')
    s.pot('POT', 500.0, 'ra', 'W', 'rb')
    s.r('Rb', rb, 'rb', 'M')
    s.d('Dr', 'W', 'REF')
    s.r('Rref', 220e3, 'REF', 'M')
    s.c('Cref', 4.7e-6, 'REF', 'M')
    s.r('Rled', 680.0, 'OUT', 'led')
    s.led('LED', 'led', 'GND')
    return s


METAL = metal_detector()

# ---------------------------------------------------------------- positions (see --search)
POS = {
    'Thermostat': STD_POS,
    'Daylight Switch': STD_POS,
    'Speed Governor': {'U': (6, 6, 0), 'Rt1': (4, 11, 1), 'Rt2': (2, 6, 1), 'Rg': (5, 9, 1), 'Rf': (15, 11, 2),
        'Cf': (12, 12, 3), 'Ra': (11, 1, 0), 'POT': (12, 3, 1), 'Rb': (10, 5, 1),
        'Rled': (15, 12, 1), 'LED': (14, 14, 1), 'pin TACHO': (0, 5), 'pin OUT': (15, 7)},
    'Sound Trigger': {'U': (6, 6, 0), 'Rmic': (0, 3, 1), 'MIC': (2, 14, 2), 'C1': (2, 12, 0), 'Rbias': (2, 1, 1), 'Rm1': (5, 4, 1), 'Rm2': (3, 7, 3), 'Cm': (3, 7, 3), 'Rf': (6, 11, 0), 'Rg': (10, 12, 2), 'Cg': (8, 12, 2), 'D1': (7, 14, 0), 'Cp': (11, 8, 0), 'Rp': (8, 14, 3), 'Ra': (13, 1, 2), 'POT': (9, 2, 1), 'Rb': (10, 9, 2), 'Rled': (12, 6, 2), 'LED': (12, 7, 1), 'pin OUT': (15, 6)},
    'Metal Detector': {'U': (6, 5, 0), 'Rm1': (0, 1, 1), 'Rm2': (0, 8, 0), 'Cm': (0, 9, 0), 'Rws': (8, 11, 0),
        'Cws': (9, 11, 3), 'Rwp': (9, 10, 2), 'Cwp': (9, 10, 2), 'Rg': (7, 9, 1), 'Rpd': (3, 6, 2),
        'Rf1': (5, 7, 2), 'Rf2': (4, 13, 3), 'Dp': (2, 8, 0), 'Dn': (3, 8, 2), 'Rdrv': (7, 11, 1),
        'Ct': (5, 13, 3), 'Dd': (8, 13, 1), 'Rdet': (11, 12, 1), 'Cdet': (9, 1, 1), 'Rled': (13, 6, 0),
        'LED': (15, 9, 1), 'SC': (9, 13, 0), 'pin OUT': (15, 2), 'Ra': (3, 4, 2), 'POT': (2, 1, 1),
        'Rb': (3, 1, 0), 'Dr': (8, 1, 1), 'Rref': (9, 3, 0), 'Cref': (8, 2, 0)},
}

SPECS = {
    'thermostat.pcb': THERMOSTAT,
    'daylight_switch.pcb': DAYLIGHT,
    'speed_governor.pcb': GOVERNOR,
    'sound_trigger.pcb': SOUND,
    'metal_detector.pcb': METAL,
}


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    if len(sys.argv) > 1 and sys.argv[1] == '--search':
        spec = next(s for s in SPECS.values() if s.name == sys.argv[2])
        pos = {k: tuple(v) for k, v in POS[spec.name].items()}
        search(spec, pos, int(sys.argv[3]), int(sys.argv[4]), float(sys.argv[5]) if len(sys.argv) > 5 else 100)
        return
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(here, '..', '..', 'docs', 'layouts', 'sensors')
    only = sys.argv[2:]
    os.makedirs(out, exist_ok=True)
    for fname, spec in SPECS.items():
        if only and fname not in only:
            continue
        if not POS[spec.name]:
            print('no positions for', fname)
            continue
        pos = {k: tuple(v) for k, v in POS[spec.name].items()}
        p = finish(spec, pos)
        print(fname, 'jumpers', len(p.jumps))
        print(p.ascii())
        with open(os.path.join(out, fname), 'w') as f:
            f.write(p.encode())


if __name__ == '__main__':
    main()
