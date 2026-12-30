"""Circuits as netlists, laid out by boardsmith and written as .pcb designs.

A Board lists parts by the nets on their leads; nothing says where a part goes unless it
belongs on the panel (a button, a digit), when `at` fixes it. `write()` keeps the .pcb
that is already there when its copper still wires this very netlist, else lays the board
out afresh.
"""
import hashlib
import os
import subprocess
import tempfile

from kinds import CODE, KIND_OF, LEADS

HERE = os.path.dirname(os.path.abspath(__file__))
DX, DY = (1, 0, -1, 0), (0, 1, 0, -1)
SIZE = 16
PREFIX = {'p': 1e-12, 'n': 1e-9, 'u': 1e-6, 'm': 1e-3, 'k': 1e3, 'M': 1e6}
COLOURS = {'red': 1, 'yellow': 2, 'green': 3, 'blue': 4, 'white': 5}

# leads a chip drives; every other lead has to be wired or is tied to ground
OUTPUTS = {
    'SHIFT_REGISTER': 'Q1 Q2 Q3 Q4', 'DUAL_FLIP_FLOP': 'NC Q1 /Q1 Q2 /Q2', 'REGISTER': 'NC Q1 Q2 Q3 Q4',
    'ADDER': 'S1 S2 S3 S4 COUT', 'MUX': 'NC Y1 Y2 Y3 Y4', 'PROM': 'NC D0 D1 D2 D3 D4 D5 D6 D7',
    'QUAD_NAND': '1Y 2Y 3Y 4Y', 'QUAD_NOR': '1Y 2Y 3Y 4Y', 'QUAD_AND': '1Y 2Y 3Y 4Y', 'QUAD_OR': '1Y 2Y 3Y 4Y',
    'QUAD_XOR': '1Y 2Y 3Y 4Y', 'QUAD_SCHMITT_NAND': '1Y 2Y 3Y 4Y', 'HEX_INVERTER': '1Y 2Y 3Y 4Y 5Y 6Y',
    'HEX_SCHMITT': '1Y 2Y 3Y 4Y 5Y 6Y', 'TRIPLE_NAND3': '1Y 2Y 3Y', 'DUAL_NAND4': '1Y 2Y NC', 'QUAD_BUFFER': '1Y 2Y 3Y 4Y',
    'OCTAL_BUFFER': '1Y1 1Y2 1Y3 1Y4 2Y1 2Y2 2Y3 2Y4', 'BUS_TRANSCEIVER': '',
    'DECODER_3TO8': '/Y0 /Y1 /Y2 /Y3 /Y4 /Y5 /Y6 /Y7',
    'DUAL_DECODER_2TO4': '1/Y0 1/Y1 1/Y2 1/Y3 2/Y0 2/Y1 2/Y2 2/Y3', 'SELECTOR_8TO1': 'Y /W',
    'PRIORITY_ENCODER': '/A0 /A1 /A2 /GS /EO', 'MAGNITUDE_COMPARATOR': 'OUT> OUT= OUT<',
    'SEGMENT_DRIVER': 'a b c d e f g', 'SHIFT_REGISTER_8': "QA QB QC QD QE QF QG QH QH'",
    'PARALLEL_LOAD_REGISTER': 'QH /QH', 'SERIAL_IN_REGISTER': 'QA QB QC QD QE QF QG QH',
    'OCTAL_LATCH': 'Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8', 'OCTAL_FLIP_FLOP': 'Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8', 'DUAL_JK': 'Q1 /Q1 Q2 /Q2',
    'COUNTER_4BIT': 'QA QB QC QD RCO', 'DECADE_COUNTER': 'QA QB QC QD NC',
    'JOHNSON_COUNTER': 'Q0 Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8 Q9 CO',
    'RIPPLE_COUNTER': 'Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8 Q9 Q10 Q11 Q12',
    'OSCILLATOR_COUNTER': 'Q4 Q5 Q6 Q7 Q8 Q9 Q10 Q12 Q13 Q14 RTC CTC',
    'PROCESSOR': 'A0 A1 A2 A3 A4 A5 A6 A7 A8 A9 A10 A11 A12 A13 A14 A15 D0 D1 D2 D3 D4 D5 D6 D7 R/W SYNC',
    'RAM': 'D0 D1 D2 D3 D4 D5 D6 D7', 'EPROM': 'D0 D1 D2 D3 D4 D5 D6 D7', 'CLOCK': 'SET OUT',
    'SERIAL_PORT': 'D0 D1 D2 D3 D4 D5 D6 D7 SET TX', 'MICROCONTROLLER': 'P1 P2 P3 P4 P5 P6 P7 P8 P9 P10 P11 SPK',
}
# leads that may trade places without changing the circuit, slots of a swap parted by spaces
def _gates(n, shape):
    return ' '.join(shape.replace('#', str(i + 1)) for i in range(n))


SWAPS = {
    **{k: [_gates(4, '#A,#B,#Y')] + [f'{i}A {i}B' for i in range(1, 5)]
       for k in ('QUAD_NAND', 'QUAD_NOR', 'QUAD_AND', 'QUAD_OR', 'QUAD_XOR', 'QUAD_SCHMITT_NAND')},
    **{k: [_gates(6, '#A,#Y')] for k in ('HEX_INVERTER', 'HEX_SCHMITT')},
    'TRIPLE_NAND3': [_gates(3, '#A,#B,#C,#Y')] + [f'{i}A {i}B {i}C' for i in range(1, 4)],
    'DUAL_NAND4': [_gates(2, '#A,#B,#C,#D,#Y')] + [f'{i}A {i}B {i}C {i}D' for i in range(1, 3)],
    'QUAD_BUFFER': [_gates(4, '#/OE,#A,#Y')], 'ANALOG_SWITCH': [_gates(4, '#A,#B,#C')] + [f'{i}A {i}B' for i in range(1, 5)],
    'MUX': [_gates(4, 'A#,B#,Y#')], 'REGISTER': [_gates(4, 'D#,Q#')], 'ADDER': [f'A{i} B{i}' for i in range(1, 5)],
    'OCTAL_FLIP_FLOP': [_gates(8, 'D#,Q#')], 'OCTAL_LATCH': [_gates(8, 'D#,Q#')], 'BUS_TRANSCEIVER': [_gates(8, 'A#,B#')],
    'OCTAL_BUFFER': [_gates(4, '1A#,1Y#'), _gates(4, '2A#,2Y#')],
    'DUAL_FLIP_FLOP': [_gates(2, 'CLR#,D#,CLK#,Q#,/Q#')], 'DUAL_JK': [_gates(2, 'Q#,/Q#,CLK#,RST#,K#,J#,SET#')],
    'DUAL_DECODER_2TO4': [_gates(2, '#/G,#A,#B,#/Y0,#/Y1,#/Y2,#/Y3')],
    'DARLINGTON_ARRAY': [_gates(7, '#B,#C')], 'RESISTOR_NETWORK': [_gates(8, '#')],
    'OPAMP_QUAD': [_gates(4, '#OUT,#IN-,#IN+')], 'COMPARATOR_QUAD': [_gates(4, '#OUT,#IN-,#IN+')],
    'OPAMP': [_gates(2, '#OUT,#IN-,#IN+')], 'OPAMP_JFET': [_gates(2, '#OUT,#IN-,#IN+')],
    'COMPARATOR_DUAL': [_gates(2, '#OUT,#IN-,#IN+')],
    'RESISTOR': ['1 2'], 'CAPACITOR': ['1 2'], 'INDUCTOR': ['1 2'],
}
POWER = {'VCC': 'vcc', 'GND': 'gnd', 'VEE': 'gnd'}


def value(v):
    """'4.7k' to 4700, a colour to its number."""
    if v in (None, ''):
        return 0.0
    if isinstance(v, (int, float)):
        return float(v)
    if v in COLOURS:
        return float(COLOURS[v])
    return float(v[:-1]) * PREFIX[v[-1]] if v[-1] in PREFIX else float(v)


def body(kind):
    """Points a part covers, in its own frame."""
    leads = LEADS[kind]
    along, across = [a for a, _, _ in leads], [c for _, c, _ in leads]

    def rect(a0, a1, c0, c1):
        return [(a, c) for a in range(a0, a1 + 1) for c in range(c0, c1 + 1)]
    if kind == 'COIN_CELL':
        return rect(0, 3, -2, 2)
    if kind == 'SPEAKER':
        return rect(0, 2, -1, 1)
    if kind.startswith('REGULATOR_') or kind in ('TEMP_SENSOR', 'SHUNT_REFERENCE'):
        return rect(0, 2, -1, 0)
    if kind in ('DARLINGTON', 'IGBT', 'SCR', 'TRIAC', 'JFET', 'NPN', 'PNP', 'NMOS', 'PMOS'):
        return [(a, c) for a, c, _ in leads] + [(0, 0), (1, 0)]
    return rect(min(along), max(along), min(across), max(across))


def turn(x, y, d, a, c):
    r = (d + 1) & 3
    return x + a * DX[d] + c * DX[r], y + a * DY[d] + c * DY[r]


class Part:
    def __init__(self, kind, nets, val, at, text, dirs, area, name):
        self.kind, self.nets, self.val, self.at, self.text = kind, nets, val, at, text
        self.dirs, self.area, self.name = dirs, area, name


class Board:
    """volts: the supply its VCC pin expects. layers: 1, 2 or 4. planes: nets poured on the inner layers of four."""

    def __init__(self, name, volts=5, layers=2, planes=()):
        self.name, self.volts, self.layers = name, volts, layers
        self.planes = {l + 1: n for l, n in enumerate(planes)}
        assert not planes or layers == 4
        self.parts, self.pins, self.labels = [], [], []
        self.lightly = {'vcc': 0.5, 'gnd': 0.5}
        self.swaps = []   # besides those of the kinds: lists of slots, a slot a list of (part, lead name)
        self.proms = {}   # part: (address nets, {data net: its 16 bits}), filled in once the leads are known
        self.settled = []  # called with the board when the leads are known, before its PROMs are written

    # ---- the netlist ----

    def part(self, kind, nets, val=None, at=None, text='', dirs=None, area=(0, 0, 15, 15), name=''):
        """nets: a list in lead order, or a dict by lead name (chips: unnamed inputs go to ground)."""
        kind = KIND_OF.get(kind, kind)
        names = [n for _, _, n in LEADS[kind]]
        if isinstance(nets, dict):
            unknown = set(nets) - set(names)
            assert not unknown, (self.name, kind, unknown)
            chip = kind in OUTPUTS
            driven = OUTPUTS.get(kind, '').split()
            full = []
            for n in names:
                if n in nets:
                    full.append(nets[n])
                elif n in POWER:
                    full.append(POWER[n])
                else:
                    full.append('gnd' if chip and n not in driven else None)
            nets = full
        assert len(nets) == len(names), (self.name, kind, nets)
        self.parts.append(Part(kind, list(nets), val, at, text, dirs, area, name))
        return len(self.parts) - 1

    def r(self, val, a, b, **k):
        return self.part('RESISTOR', [a, b], val, **k)

    def c(self, val, a, b, **k):
        return self.part('CAPACITOR', [a, b], val, **k)

    def d(self, a, k_, **k):
        return self.part('DIODE', [a, k_], 0, **k)

    def led(self, colour, a, k_, **k):
        return self.part('LED', [a, k_], colour, **k)

    def label(self, x, y, text, d=0, size=0.0):
        """Lettering. size: the letters' height in pixels on a covered board, the words then centred on (x, y)."""
        self.labels.append((x, y, d, float(size), text))

    def pin(self, kind, net, name=None, volts=0, at=None, area=(0, 0, 15, 15)):
        self.pins.append((kind, net, (net.upper() if name is None else name)[:12], volts, at, area))

    def ins(self, *nets, **k):
        for n in nets:
            self.pin('IN', n, **k)

    def outs(self, *nets, **k):
        for n in nets:
            self.pin('OUT', n, **k)

    def power(self):
        self.pin('VCC', 'vcc', 'VCC')
        self.pin('GND', 'gnd', 'GND')

    def prom(self, address, data, **k):
        """A PROM by what its outputs do: address nets lowest first, and each data net's 16 bits by address."""
        i = self.part('PROM', {**dict(zip(('A0', 'A1', 'A2', 'A3'), address)), **{f'D{n}': d for n, d in enumerate(data)}}, **k)
        self.proms[i] = (list(address), dict(data))
        return i

    def any_order(self, slots):
        """Leads that may trade nets: each slot a (part, lead name) or a list of them."""
        self.swaps.append([[s] if isinstance(s, tuple) else s for s in slots])

    # ---- layout ----

    def swap_groups(self):
        out = []
        for i, p in enumerate(self.parts):
            for group in SWAPS.get(p.kind, ()):
                out.append([[(i, n) for n in slot.split(',')] for slot in group.split()])
            if i in self.proms:
                out.append([[(i, f'A{n}')] for n in range(4)])
                out.append([[(i, f'D{n}')] for n in range(8)])
        out += self.swaps
        index = {k: {n: j for j, (_, _, n) in enumerate(l)} for k, l in LEADS.items()}
        return [[[(i, index[self.parts[i].kind][n]) for i, n in slot] for slot in g] for g in out]

    def net(self, part, lead):
        return self.parts[part].nets[[n for _, _, n in LEADS[self.parts[part].kind]].index(lead)]

    def write_proms(self):
        for f in self.settled:
            f(self)
        for i, (address, data) in self.proms.items():
            at = [address.index(self.net(i, f'A{n}')) for n in range(4)]
            words = []
            for w in range(16):
                logical = sum((w >> n & 1) << at[n] for n in range(4))
                words.append(sum(data[d][logical] << n for n in range(8) if (d := self.net(i, f'D{n}')) in data))
            self.parts[i].text = ''.join(f'{w:02X}' for w in words)

    def nets(self):
        seen = {}
        for p in self.parts:
            for n in p.nets:
                if n is not None:
                    seen[n] = seen.get(n, 0) + 1
        for p in self.pins:
            seen[p[1]] = seen.get(p[1], 0) + 1
        return seen

    def check(self):
        for n, k in self.nets().items():
            if k < 2:
                print(f'  {self.name}: net {n} has one end')

    def problem(self):
        self.check()
        ids = {n: i for i, n in enumerate(self.nets())}
        plane_nets = set(self.planes.values())
        signal = self.layers - len(self.planes)
        out = [f'{signal} {len(ids)} {len(self.parts) + len(self.pins)}']
        out.append(' '.join('0' if n in plane_nets else str(self.lightly.get(n, 1)) for n in ids))
        for p in self.parts:
            many = len(LEADS[p.kind]) > 4
            dirs = p.dirs or 15
            x, y, d = p.at or (0, 0, 0)
            leads = ' '.join(f'{a} {c} {-1 if n is None else ids[n]}' for (a, c, _), n in zip(LEADS[p.kind], p.nets))
            cells = body(p.kind)
            out.append(f'{dirs} {int(p.at is not None)} {x} {y} {d} {len(p.nets)} {leads} {len(cells)} '
                       + ' '.join(f'{a} {c}' for a, c in cells) + ' ' + ' '.join(map(str, p.area)))
        for kind, net, name, volts, at, area in self.pins:
            x, y = at or (0, 0)
            out.append(f'1 {int(at is not None)} {x} {y} 0 1 0 0 {ids[net]} 1 0 0 ' + ' '.join(map(str, area)))
        groups = self.swap_groups()
        out.append(str(len(groups)))
        for g in groups:
            out.append(f'{len(g)} {len(g[0])} ' + ' '.join(f'{i} {l}' for slot in g for i, l in slot))
        return '\n'.join(out) + '\n'

    def encode(self, layout):
        """The .pcb text of boardsmith's answer."""
        signal = [l for l in range(self.layers) if l not in self.planes]
        place, wires, vias = {}, [], []
        names = list(self.nets())
        for line in layout.splitlines():
            w = line.split()
            if w[0] == 'S':
                i, l, n = map(int, w[1:])
                self.parts[i].nets[l] = None if n < 0 else names[n]
            elif w[0] == 'P':
                place[int(w[1])] = tuple(map(int, w[2:]))
            elif w[0] == 'W':
                wires.append((signal[int(w[1])], int(w[2]), int(w[3]), int(w[4])))
            elif w[0] == 'V':
                vias.append((int(w[1]), int(w[2])))
        self.write_proms()
        parts, ties = [], []
        layer_of = {n: l for l, n in self.planes.items() if n is not None}
        for i, p in enumerate(self.parts):
            x, y, d = place[i]
            text = f',0,{p.text}' if p.text else ''
            parts.append(f'{CODE[p.kind]},{x},{y},{d},{value(p.val)}{text}')
            for (a, c, _), n in zip(LEADS[p.kind], p.nets):
                if n in layer_of:
                    ties.append((*turn(x, y, d, a, c), layer_of[n]))
        pins, count = [], {}
        for i, (kind, net, name, volts, at, area) in enumerate(self.pins):
            x, y, _ = place[len(self.parts) + i]
            count[kind] = count.get(kind, 0) + 1
            pins.append(f"{kind[0]},{count[kind]},{x},{y},{float(volts)}{',' + name if name else ''}")
            if net in layer_of:
                ties.append((x, y, layer_of[net]))
        parts += map(lettering, self.labels)
        for l, x, y, d in sorted(wires):
            parts.append(f'W,{x},{y},{d},0.0' + (f',{l}' if l else ''))
        for x, y in vias:
            parts.append(f'X,{x},{y},0,0.0')
        for x, y, l in sorted(set(ties)):
            parts.append(f'XT,{x},{y},0,0.0,{l}')
        mask = sum(1 << l for l in self.planes)
        return f"VB2|{float(self.volts)}|{self.name}|{self.layers}{'/' + str(mask) if mask else ''}|{';'.join(parts)}|{';'.join(pins)}"

    def wired_by(self, text):
        """Whether a .pcb's parts and copper are this netlist, no more and no less."""
        f = text.strip().split('|')
        if len(f) != 6 or f[0] != 'VB2' or float(f[1]) != self.volts or f[2] != self.name:
            return False
        stack = f[3].split('/')
        planes = int(stack[1]) if len(stack) > 1 else 0
        if int(stack[0]) != self.layers or planes != sum(1 << l for l in self.planes):
            return False
        items = [q.split(',') for q in f[4].split(';')]
        if len(items) < len(self.parts):
            return False
        parent = {}

        def find(a):
            parent.setdefault(a, a)
            while parent[a] != a:
                parent[a] = parent[parent[a]]
                a = parent[a]
            return a

        def hole(x, y):
            for l in range(1, self.layers):
                if not planes >> l & 1:
                    parent[find((l, x, y))] = find((0, x, y))
        want = []
        for p, q in zip(self.parts, items):
            if q[0] != CODE[p.kind] or abs(float(q[4]) - value(p.val)) > 1e-12 or (q[6] if len(q) > 6 else '') != p.text:
                return False
            x, y, d = map(int, q[1:4])
            if p.at is not None and p.at != (x, y, d):
                return False
            for (a, c, _), n in zip(LEADS[p.kind], p.nets):
                xy = turn(x, y, d, a, c)
                hole(*xy)
                want.append((n, xy))
        labels = []
        for q in items[len(self.parts):]:
            x, y, d = map(int, q[1:4])
            layer = int(q[5]) if len(q) > 5 else 0
            if q[0] == 'W':
                parent[find((layer, x, y))] = find((layer, x + DX[d], y + DY[d]))
            elif q[0] == 'X':
                hole(x, y)
            elif q[0] == 'XT':
                hole(x, y)
                parent[find((0, x, y))] = find(('plane', layer))
            elif q[0] == 'LA':
                labels.append((x, y, d, float(q[4]), q[6]))
            else:
                return False
        if labels != self.labels:
            return False
        pins = [q.split(',') for q in f[5].split(';')]
        if len(pins) != len(self.pins):
            return False
        for (kind, net, name, volts, at, area), q in zip(self.pins, pins):
            xy = (int(q[2]), int(q[3]))
            if q[0] != kind[0] or float(q[4]) != volts or (q[5] if len(q) > 5 else '') != name or (at is not None and at != xy):
                return False
            hole(*xy)
            want.append((net, xy))
        copper = {}
        for i, (n, xy) in enumerate(want):
            got = find((0, *xy))
            if n is None:
                if any(find((0, *q)) == got for m, q in want[:i] + want[i + 1:]):
                    return False
            elif copper.setdefault(n, got) != got:
                return False
        return len(set(copper.values())) == len(copper)

    def solve(self, seconds=60, threads=4):
        tool = boardsmith()
        text = self.problem()
        runs = [subprocess.Popen([tool, str(i + 1), str(seconds)], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                 stderr=subprocess.PIPE, text=True) for i in range(threads)]
        for r in runs:
            r.stdin.write(text)
            r.stdin.close()
        best, why = None, []
        pending = list(runs)
        import time
        done_at = None
        while pending:
            for r in list(pending):
                if r.poll() is None:
                    continue
                pending.remove(r)
                out, err = r.stdout.read(), r.stderr.read()
                if out.startswith('P'):
                    copper = float(err.strip().rsplit(' ', 1)[1])
                    if best is None or copper < best[0]:
                        best = (copper, out, err.strip())
                    done_at = done_at or time.time()
                else:
                    why.append(out.strip() or err.strip())
            if done_at and time.time() - done_at > 1.5:
                for r in pending:
                    r.kill()
                    r.wait()
                break
            time.sleep(0.05)
        if best is None:
            raise RuntimeError(f'{self.name}: no layout found: {why}')
        print(f'  {self.name}: {best[2]}')
        return self.encode(best[1])

    def write(self, path, seconds=60, threads=4):
        drawn = [list(p.nets) for p in self.parts]
        key = hashlib.md5(self.problem().encode()).hexdigest()
        swapped = os.path.join(HERE, 'swapped', os.path.basename(path)[:-4] + '.txt')
        if os.path.exists(path) and os.path.exists(swapped):
            with open(path) as f:
                old = f.read()
            with open(swapped) as f:
                lines = f.read().split('\n')
            if lines[0] == key:
                # where the swaps left each net, when this board was laid out
                for p, l in zip(self.parts, lines[1:]):
                    p.nets = [None if n == '-' else n for n in l.split()]
                self.write_proms()
                new = relabel(old, self.labels)  # words are no part of the netlist: they may change
                if self.wired_by(new):
                    if new != old:
                        with open(path, 'w') as f:
                            f.write(new)
                    return new.strip()
                for p, n in zip(self.parts, drawn):
                    p.nets = n
        text = self.solve(seconds, threads)
        assert self.wired_by(text), f'{self.name}: the copper does not match the netlist'
        for f in (path, swapped):
            os.makedirs(os.path.dirname(f), exist_ok=True)
        with open(path, 'w') as f:
            f.write(text + '\n')
        with open(swapped, 'w') as f:
            f.write('\n'.join([key] + [' '.join('-' if n is None else n for n in p.nets) for p in self.parts]) + '\n')
        return text


def lettering(label):
    x, y, d, size, text = label
    return f'LA,{x},{y},{d},{size},0,{text}'


def relabel(text, labels):
    """A .pcb with these labels in place of its own."""
    f = text.split('|')
    parts = [q for q in f[4].split(';') if not q.startswith('LA,')]
    at = next((i for i, q in enumerate(parts) if q.split(',')[0] in ('W', 'X', 'XT')), len(parts))
    f[4] = ';'.join(parts[:at] + [lettering(l) for l in labels] + parts[at:])
    return '|'.join(f)


def boardsmith():
    """The place-and-route program, built on first use."""
    source = os.path.join(HERE, 'boardsmith.cpp')
    with open(source, 'rb') as f:
        tag = hashlib.md5(f.read()).hexdigest()[:10]
    tool = os.path.join(tempfile.gettempdir(), f'boardsmith-{tag}')
    if not os.path.exists(tool):
        subprocess.run(['g++', '-O3', '-march=native', '-std=c++17', '-o', tool, source], check=True)
    return tool
