#!/usr/bin/env python3
"""Builds the logic .pcb layouts (CMOS gates and a 4-bit register) and checks them.

Run: python3 tools/pcb/logic_layouts.py [outdir]   (default docs/layouts/logic)
Each design is drawn with a few helpers; the checker refuses a lead or trace on a
transistor's body, two parts on one spot, and points off the 16x16 board, then prints
every net so the wiring can be read back. LogicLayoutsTest simulates the files.
"""
import os
import sys

DX, DY = [1, 0, -1, 0], [0, 1, 0, -1]
TRANSISTOR = [(-1, 0), (0, -1), (0, 1)]  # gate, drain, source as {along, across}
W = 16


def rot(x, y, d, a, c):
    r = (d + 1) & 3
    return (x + a * DX[d] + c * DX[r], y + a * DY[d] + c * DY[r])


class Board:
    def __init__(self, name, volts=5.0):
        self.name, self.volts = name, volts
        self.parts = []   # (code, x, y, dir, value, text, tag, leads, body)
        self.pins = []    # (kind, index, x, y, tag)

    def _add(self, code, x, y, d, value, leads, body, tag, text=''):
        self.parts.append((code, x, y, d, value, text, tag, leads, body))

    def wire(self, *pts):
        """Traces through the given corner points (each leg straight)."""
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            assert x0 == x1 or y0 == y1, (x0, y0, x1, y1)
            d = 0 if x1 > x0 else 1 if y1 > y0 else 2 if x1 < x0 else 3
            x, y = x0, y0
            while (x, y) != (x1, y1):
                self._add('W', x, y, d, 0.0, [(x, y), (x + DX[d], y + DY[d])], None, 'w')
                x, y = x + DX[d], y + DY[d]

    def fet(self, code, x, y, d, beta, tag):
        self._add(code, x, y, d, beta, [rot(x, y, d, a, c) for a, c in TRANSISTOR], (x, y), tag)

    def nmos(self, x, y, d, tag, beta=None):
        self.fet('N', x, y, d, beta or self.beta, tag)

    def pmos(self, x, y, d, tag, beta=None):
        self.fet('P', x, y, d, beta or self.beta, tag)

    def two(self, code, x, y, d, value, tag):
        self._add(code, x, y, d, value, [(x, y), (x + DX[d], y + DY[d])], None, tag)

    def jumper(self, x, y, d, span, tag='jumper'):
        self._add('J', x, y, d, float(span), [(x, y), (x + DX[d] * span, y + DY[d] * span)], None, tag)

    def label(self, x, y, text):
        self._add('LA', x, y, 0, 0.0, [], None, 'label', text)

    def pin(self, kind, index, x, y, tag):
        self.pins.append((kind, index, x, y, tag))

    # ---- checks ----
    def check(self):
        bodies, leads, segs = {}, {}, set()
        for p in self.parts:
            code, x, y, d, v, text, tag, ls, body = p
            for pt in ls + ([body] if body else []):
                assert 0 <= pt[0] < W and 0 <= pt[1] < W, (self.name, tag, pt)
            if body:
                assert body not in bodies, (self.name, 'two bodies', tag, body)
                bodies[body] = tag
            for pt in ls:
                leads.setdefault(pt, []).append(tag)
            if code in ('W', 'R', 'E', 'C'):
                s = frozenset(ls)
                assert s not in segs, (self.name, 'two parts on one segment', tag, ls)
                segs.add(s)
        for pt, tag in bodies.items():
            assert pt not in leads, (self.name, 'lead on the body of', tag, pt, leads[pt])
            for k, i, x, y, t in self.pins:
                assert (x, y) != pt, (self.name, 'pin on the body of', tag)
        seen = set()
        for k, i, x, y, t in self.pins:
            assert (x, y) not in seen, (self.name, 'two pins at', x, y)
            seen.add((x, y))

    def nets(self):
        parent = {}

        def find(a):
            while parent.setdefault(a, a) != a:
                parent[a] = parent[parent[a]]
                a = parent[a]
            return a

        for code, x, y, d, v, text, tag, ls, body in self.parts:
            if code in ('W', 'J'):
                parent[find(ls[0])] = find(ls[1])
            for pt in ls:
                find(pt)
        for k, i, x, y, t in self.pins:
            find((x, y))
        members = {}
        for code, x, y, d, v, text, tag, ls, body in self.parts:
            if code in ('W', 'J'):
                continue
            names = ['g', 'd', 's'] if code in ('N', 'P') else ['a', 'b']
            for n, pt in zip(names, ls):
                members.setdefault(find(pt), []).append(f'{tag}.{n}')
        for k, i, x, y, t in self.pins:
            members.setdefault(find((x, y)), []).insert(0, f'[{t}]')
        return sorted(' '.join(sorted(m)) for m in members.values())

    def encode(self):
        ps = []
        for code, x, y, d, v, text, tag, ls, body in self.parts:
            s = f'{code},{x},{y},{d},{float(v)!r}'
            if text:
                s += f',0,{text}'
            ps.append(s)
        pins = ';'.join(f'{k},{i},{x},{y}' for k, i, x, y, t in self.pins)
        return f'VB2|{self.volts!r}|{self.name}|1|{";".join(ps)}|{pins}'


# ------------------------------------------------------------------ gates
# Every gate: 5 V, VCC pin top left, GND pin below it, inputs on the left, output on the
# right with a red LED (through 220 ohms) that lights while the output is high.
BETA = 5e-3


def frame(b, vcc_row, gnd_row, right):
    b.pin('V', 1, 1, vcc_row, 'VCC')
    b.wire((1, vcc_row), (right, vcc_row))
    b.pin('G', 1, 1, gnd_row, 'GND')
    b.wire((1, gnd_row), (right, gnd_row))


def inverter(b, x, top, bottom, tag):
    """PMOS under the VCC rail at row top, NMOS over the GND rail at row bottom, in column
    x; gates joined down column x-1, output down column x."""
    b.pmos(x, top + 1, 0, tag + '.p')
    b.nmos(x, bottom - 1, 0, tag + '.n')
    b.wire((x - 1, top + 1), (x - 1, bottom - 1))
    if bottom - top > 4:
        b.wire((x, top + 2), (x, bottom - 2))


def output(b, x, y, gnd_row):
    """From (x,y) right to the OUT pin at (14,y), with the LED dropping to the GND rail."""
    b.wire((x, y), (14, y))
    b.pin('O', 1, 14, y, 'OUT')
    b.two('E', 13, y, 1, 1.0, 'led')
    b.wire((13, y + 1), (13, gnd_row - 1)) if gnd_row - y > 2 else None
    b.two('R', 13, gnd_row - 1, 1, 220.0, 'r_led')


def gate_not():
    b = Board('NOT Gate')
    b.beta = BETA
    frame(b, 3, 9, 13)
    inverter(b, 7, 3, 9, 'inv')
    b.pin('I', 1, 1, 6, 'IN')
    b.wire((1, 6), (6, 6))
    output(b, 7, 6, 9)
    b.label(1, 13, 'NOT')
    return b


def nand_core(b):
    """NAND of IN 1 (row 5) and IN 2 (row 7), its output brought out at (9,6)."""
    b.pmos(5, 4, 0, 'p1')            # g (4,4)  VCC (5,3)  out (5,5)
    b.nmos(5, 6, 0, 'n1')            # g (4,6)  out (5,5)  x (5,7)
    b.nmos(5, 8, 2, 'n2')            # g (6,8)  GND (5,9)  x (5,7)
    b.pmos(7, 4, 2, 'p2')            # g (8,4)  out (7,5)  VCC (7,3)
    b.wire((4, 4), (4, 6))           # A gates
    b.pin('I', 1, 1, 5, 'A')
    b.wire((1, 5), (4, 5))
    b.pin('I', 2, 1, 7, 'B')
    b.wire((1, 7), (4, 7))
    b.jumper(4, 7, 0, 2)             # B over the n1-n2 joint
    b.wire((6, 7), (6, 8), (8, 8), (8, 4))
    b.wire((5, 5), (7, 5), (7, 6))
    b.jumper(7, 6, 0, 2)             # out over B
    return 9, 6


def gate_nand():
    b = Board('NAND Gate')
    b.beta = BETA
    frame(b, 3, 9, 13)
    x, y = nand_core(b)
    output(b, x, y, 9)
    b.label(1, 13, 'NAND')
    return b


def gate_and():
    b = Board('AND Gate')
    b.beta = BETA
    frame(b, 3, 9, 13)
    x, y = nand_core(b)
    b.wire((x, y), (10, y))
    inverter(b, 11, 3, 9, 'inv')
    output(b, 11, 6, 9)
    b.label(1, 13, 'AND')
    return b


def nor_core(b):
    """NOR of IN 1 (row 5) and IN 2 (row 7), its output brought out at (9,7)."""
    b.pmos(5, 4, 0, "p1", 4 * BETA)   # g (4,4)  VCC (5,3)  y (5,5)
    b.pmos(5, 6, 2, "p2", 4 * BETA)   # g (6,6)  y (5,5)  out (5,7); series PMOS made wider
    b.nmos(5, 8, 0, 'n1')            # g (4,8)  out (5,7)  GND (5,9)
    b.nmos(7, 8, 2, 'n2')            # g (8,8)  GND (7,9)  out (7,7)
    b.wire((4, 4), (4, 8))           # A gates
    b.pin('I', 2, 1, 7, 'A')
    b.wire((1, 7), (4, 7))
    b.pin('I', 1, 1, 5, 'B')
    b.wire((1, 5), (2, 5))
    b.jumper(2, 5, 0, 4)             # B over A and the p1-p2 joint
    b.wire((6, 5), (6, 6), (8, 6), (8, 8))
    b.wire((5, 7), (7, 7))
    b.jumper(7, 7, 0, 2)             # out over B
    return 9, 7


def gate_nor():
    b = Board('NOR Gate')
    b.beta = BETA
    frame(b, 3, 9, 13)
    x, y = nor_core(b)
    output(b, x, y, 9)
    b.label(1, 13, 'NOR')
    return b


def gate_or():
    b = Board('OR Gate')
    b.beta = BETA
    frame(b, 3, 9, 13)
    x, y = nor_core(b)
    b.wire((x, y), (10, y))
    inverter(b, 11, 3, 9, 'inv')
    output(b, 11, 6, 9)
    b.label(1, 13, 'OR')
    return b


def xor_board(name, xnor):
    """Transmission-gate XOR: an inverter makes A' from A; a transmission gate passes B to
    X while A is high, and a PMOS from A' and an NMOS from A (both gated by B) give B'
    while A is low, so X is A XNOR B, and the output inverter makes XOR. Swapping the four
    middle transistors N for P turns X into XOR and the board into XNOR."""
    b = Board(name)
    b.beta = BETA
    n, p = (b.pmos, b.nmos) if xnor else (b.nmos, b.pmos)
    b.pin('V', 1, 1, 2, 'VCC')
    b.wire((1, 2), (12, 2))
    b.pin('G', 1, 1, 12, 'GND')
    b.wire((1, 12), (13, 12))
    inverter(b, 3, 2, 12, 'inv_a')        # A down column 2, A' down column 3
    inverter(b, 12, 2, 12, 'inv_out')     # X down column 11, out down column 12
    b.pin('I', 1, 1, 4, 'A')
    b.wire((1, 4), (2, 4))
    b.pin('I', 2, 1, 9, 'B')
    b.wire((1, 5), (1, 10))               # B bus down column 1
    for y in (5, 8, 10):
        b.jumper(1, y, 0, 3)              # B over A and A'
    b.jumper(2, 7, 0, 2)                  # A over A'
    # row 4: from A' through a PMOS (gate B, below) to X
    p(6, 4, 3, 'pp')
    b.wire((3, 4), (5, 4))
    b.wire((7, 4), (11, 4))
    b.wire((4, 5), (8, 5))                # row 5: B to both gates
    # row 6: from A through an NMOS (gate B, above) to X
    n(8, 6, 1, 'nn')
    b.wire((4, 7), (4, 6), (7, 6))
    b.wire((9, 6), (11, 6))
    b.wire((4, 7), (6, 7))                # row 7: A to the pass NMOS's gate
    # row 8: from B through the pass NMOS (gate A, above) to X
    n(6, 8, 1, 'nt')
    b.wire((4, 8), (5, 8))
    b.wire((7, 8), (11, 8))
    b.wire((3, 9), (8, 9))                # row 9: A' to the pass PMOS's gate
    # row 10: from B through the pass PMOS (gate A', above) to X
    p(8, 10, 1, 'pt')
    b.wire((4, 10), (7, 10))
    b.wire((9, 10), (11, 10))
    output(b, 12, 7, 12)
    b.label(1, 14, name.split()[0])
    return b


def gate_xor():
    return xor_board('XOR Gate', False)


def gate_xnor():
    return xor_board('XNOR Gate', True)


def register():
    """Four D latches sharing a LOAD line: while LOAD is high each Q follows its D, and
    when LOAD drops each holds what it had. Per bit (5 V): D -> inverter -> NMOS pass gate
    (LOAD) -> node A -> inverter -> Q, with a weak inverter from Q back to A that holds
    the bit and gives way to the pass gate when loading, and 1 nF on A. Two bits share each strip; the
    lower strip is the upper one mirrored about the GND rail, and LOAD runs round the
    right-hand edge to jumpers over the VCC rails."""
    b = Board('4-Bit Register')
    b.beta = BETA
    keep = 1e-4
    b.pin('V', 1, 0, 1, 'VCC')
    b.wire((0, 1), (14, 1))
    b.wire((0, 1), (0, 9), (14, 9))
    b.pin('G', 1, 1, 5, 'GND')
    b.wire((1, 5), (14, 5))
    b.pin('I', 5, 15, 5, 'LOAD')
    b.wire((3, 0), (15, 0), (15, 10), (3, 10))
    bit = 0
    for top, s in ((1, 1), (9, -1)):     # rail row, direction towards the GND rail
        sig = top + 2 * s
        for c in (1, 8):
            bit += 1
            tag = f'b{bit}'
            # input inverter: gates down column c, output at (c+1, sig)
            for col, beta, name in ((c + 1, None, 'in'), (c + 4, None, 'q'), (c + 6, keep, 'keep')):
                b.pmos(col, top + s, 0, f'{tag}.{name}.p', beta)
                b.nmos(col, sig + s, 0, f'{tag}.{name}.n', beta)
                b.wire((col - 1, top + s), (col - 1, sig + s))
            b.pin('I', bit, c, sig, f'D{bit}')
            # pass gate from the input inverter to A, gate towards the VCC rail
            b.nmos(c + 2, sig, 1 if s > 0 else 3, f'{tag}.pass')
            b.jumper(c + 2, top - s, 1 if s > 0 else 3, 2)   # LOAD over VCC
            b.wire((c + 4, sig), (c + 5, sig))               # Q to the keeper's gates
            b.jumper(c + 3, sig, 0, 3)                       # keeper back to A, over Q
            b.pin('O', bit, c + 5, sig + s, f'Q{bit}')
            # 1 nF from A to the GND rail: the node's charge carries the bit across the
            # instant LOAD drops, as a real latch's gate capacitance does
            b.two('C', c + 3, sig + s, 1 if s > 0 else 3, 1e-9, f'{tag}.hold')
    b.label(1, 13, '4-BIT REGISTER')
    return b


GATES = [gate_not, gate_and, gate_or, gate_nand, gate_nor, gate_xor, gate_xnor]


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else 'docs/layouts/logic'
    os.makedirs(out, exist_ok=True)
    for f in GATES + [register]:
        b = f()
        b.check()
        print(b.name)
        for n in b.nets():
            print('   ', n)
        name = b.name.lower().replace(' ', '_') + '.pcb'
        with open(os.path.join(out, name), 'w') as fh:
            fh.write(b.encode() + '\n')


if __name__ == '__main__':
    main()
