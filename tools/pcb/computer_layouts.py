#!/usr/bin/env python3
"""Builds the boards of the Voltaic-4 computer (.pcb layouts) with a small maze router.

Run: python3 tools/pcb/computer_layouts.py [outdir]   (default docs/layouts/computer)

The computer is a 4-bit accumulator machine on four double-sided boards wired together:

  PROGRAM COUNTER  register (PC) <- mux (JMP ? IMM : PC + 1), adder for PC + 1
  PROGRAM MEMORY   16 x 8 PROM, addressed by PC; its word drives the other boards
  ACCUMULATOR      register (A) <- adder (IMM + (ZERO ? 0 : A)), loaded while LDA
  OUTPUT           register (OUT) <- A while OUT; four LEDs and four output pins

An instruction word is JMP LDA ZERO OUT (bits 7..4) and IMM (bits 3..0), each control
bit driving its line directly: 0x60 = load IMM into A, 0x40 = add IMM to A, 0x10 = show A,
0x80 = jump to IMM; bits combine (0xC3: add 3 and jump in the same step).

Parts are placed by hand below; traces are routed on two copper layers with vias by
negotiated congestion (PathFinder): all nets route each pass and shared copper grows dearer
until no two nets share a cell.
The checker then rebuilds the nets the way the game's Board does (traces join points on
their own layer; leads, pins and vias join every layer at their point) and asserts every
net is whole and no two nets touch. ComputerLayoutsTest simulates the files.
"""
import os
import random
import sys
from collections import deque

W = 16
DX, DY = [1, 0, -1, 0], [0, 1, 0, -1]
VIA_COST = 4

# lead names of each chip kind, in lead order (BoardDesign.Kind.leadNames)
LEADS = {
    'RG': ['NC', 'D1', 'D2', 'D3', 'D4', 'EN', 'GND', 'CLK', 'CLR', 'Q4', 'Q3', 'Q2', 'Q1', 'VCC'],
    'SR': ['SER', 'P1', 'P2', 'P3', 'P4', 'LOAD', 'GND', 'CLK', 'CLR', 'Q4', 'Q3', 'Q2', 'Q1', 'VCC'],
    'AD': ['A1', 'B1', 'A2', 'B2', 'A3', 'B3', 'A4', 'GND', 'B4', 'CIN', 'S1', 'S2', 'S3', 'S4', 'COUT', 'VCC'],
    'MX': ['SEL', 'A1', 'B1', 'Y1', 'A2', 'B2', 'Y2', 'GND', 'Y3', 'B3', 'A3', 'Y4', 'B4', 'A4', 'NC', 'VCC'],
    'PR': ['A0', 'A1', 'A2', 'A3', 'D0', 'D1', 'D2', 'GND', 'D3', 'D4', 'D5', 'D6', 'D7', 'NC', 'NC', 'VCC'],
}


from name_pins import name_pins  # noqa: E402


def point(x, y, d, along, across):
    r = (d + 1) & 3
    return (x + along * DX[d] + across * DX[r], y + along * DY[d] + across * DY[r])


def dip(n):
    half = n // 2
    return [(i, 3) for i in range(half)] + [(half - 1 - i, 0) for i in range(half)]


class Design:
    def __init__(self, name, volts=5.0, layers=2):
        self.name, self.volts, self.layers = name, volts, layers
        self.parts = []      # encoded strings
        self.pins = []       # (kind, index, x, y, net)
        self.terminals = {}  # net -> list of points
        self.blocked = {}    # point -> net (through-hole: every layer)
        self.bodies = set()  # points no hole may use (none for DIPs; parts with bodies)
        self.used = {}       # (x, y, layer) -> net, copper

    # ---- placement ----
    def hole(self, pt, net, what):
        assert 0 <= pt[0] < W and 0 <= pt[1] < W, (self.name, what, pt)
        old = self.blocked.get(pt)
        assert old is None or old == net, (self.name, what, pt, old, net)
        self.blocked[pt] = net
        for l in range(self.layers):
            self.used[(pt[0], pt[1], l)] = net
        self.terminals.setdefault(net, [])
        if pt not in self.terminals[net]:
            self.terminals[net].append(pt)

    def chip(self, code, x, y, d, nets, text=''):
        """A chip at (x, y) facing d; nets maps lead name to net (unlisted leads: no net)."""
        names = LEADS[code]
        foot = dip(len(names))
        for i, (a, c) in enumerate(foot):
            pt = point(x, y, d, a, c)
            net = nets.get(names[i])
            if names[i] in ('VCC', 'GND') and net is None:
                net = names[i]
            if net is None:
                net = f'nc:{self.name}:{code}{x},{y}:{i}'  # its own hole, on no net
            self.hole(pt, net, f'{code} {names[i]}')
        s = f'{code},{x},{y},{d},0.0'
        if text:
            s += f',0,{text}'
        self.parts.append(s)

    def two(self, code, x, y, d, value, net_a, net_b, span=1):
        a, b = (x, y), (x + DX[d] * span, y + DY[d] * span)
        self.hole(a, net_a, code)
        self.hole(b, net_b, code)
        self.parts.append(f'{code},{x},{y},{d},{float(value)!r}')

    def pin(self, kind, index, x, y, net):
        self.hole((x, y), net, f'pin {kind}{index}')
        self.pins.append((kind, index, x, y, net))

    def label(self, x, y, text):
        self.parts.append(f'LA,{x},{y},0,0.0,0,{text}')

    # ---- routing ----
    def route(self, iterations=200):
        """Negotiated-congestion routing (PathFinder): every net is routed each pass, sharing
        copper costs more each pass, until no cell carries two nets."""
        nets = [n for n, pts in self.terminals.items() if len(pts) > 1]
        nets.sort(key=lambda n: -spread(self.terminals[n]))
        hist, pfac = {}, 0.5
        for it in range(iterations):
            occ = {}
            found = {}
            for net in nets:
                r = self.route_net(net, occ, hist, pfac)
                if r is None:
                    raise AssertionError(f'{self.name}: {net} has no path at all')
                found[net] = r
                for cell in r[0]:
                    occ.setdefault(cell, set()).add(net)
            over = [c for c, s in occ.items() if len(s) > 1]
            if not over:
                for net in nets:
                    cells, traces, vias = found[net]
                    for (x, y, l, d) in traces:
                        self.parts.append(f'W,{x},{y},{d},0.0' + (f',{l}' if l else ''))
                    for (x, y) in vias:
                        self.parts.append(f'X,{x},{y},0,0.0')
                return it
            for c in over:
                hist[c] = hist.get(c, 0) + len(occ[c]) - 1
            pfac = min(pfac * 1.3, 1e4)
            # nets on congested cells go first next pass
            hot = {n for c in over for n in occ[c]}
            nets.sort(key=lambda n: (n not in hot, -spread(self.terminals[n])))
        raise AssertionError(f'{self.name}: could not route ({len(over)} shared cells left)')

    def route_net(self, net, occ, hist, pfac):
        pts = self.terminals[net]
        tree = {(x, y, l) for (x, y) in pts[:1] for l in range(self.layers)}
        todo = list(pts[1:])
        traces, vias, cells = [], [], set(tree)
        while todo:
            targets = {(x, y, l) for (x, y) in todo for l in range(self.layers)}
            path = self.search(tree, targets, net, occ, hist, pfac)
            if path is None:
                return None
            for a, b in zip(path, path[1:]):
                if a[2] != b[2]:
                    if (a[0], a[1]) not in self.blocked and (a[0], a[1]) not in vias:
                        vias.append((a[0], a[1]))
                else:
                    d = [i for i in range(4) if (a[0] + DX[i], a[1] + DY[i]) == (b[0], b[1])][0]
                    traces.append((a[0], a[1], a[2], d))
            for s in path:
                tree.add(s)
                cells.add(s)
                if (s[0], s[1]) in self.blocked or (s[0], s[1]) in vias:
                    for l in range(self.layers):
                        tree.add((s[0], s[1], l))
                        cells.add((s[0], s[1], l))
            end = path[-1]
            todo = [p for p in todo if p != (end[0], end[1])]
        return cells, traces, vias

    def cost(self, t, net, occ, hist, pfac):
        others = len(occ.get(t, ())) - (1 if net in occ.get(t, ()) else 0)
        return (1 + hist.get(t, 0)) * (1 + pfac * others)

    def search(self, tree, targets, net, occ, hist, pfac):
        import heapq
        dist, prev, heap = {}, {}, []
        for s in tree:
            dist[s] = 0
            heapq.heappush(heap, (0, s))
        while heap:
            c, s = heapq.heappop(heap)
            if c > dist.get(s, float("inf")):
                continue
            if s in targets and s not in tree:
                path = [s]
                while path[-1] in prev:
                    path.append(prev[path[-1]])
                return path[::-1]
            x, y, l = s
            moves = []
            for i in range(4):
                t = (x + DX[i], y + DY[i], l)
                if not (0 <= t[0] < W and 0 <= t[1] < W):
                    continue
                if self.blocked.get((t[0], t[1]), net) != net:
                    continue  # another net's hole
                moves.append((t, self.cost(t, net, occ, hist, pfac)))
            if self.blocked.get((x, y)) == net:
                moves += [((x, y, k), 0) for k in range(self.layers) if k != l]
            elif (x, y) not in self.blocked:
                for k in range(self.layers):
                    if k != l:
                        t = (x, y, k)
                        moves.append((t, VIA_COST + self.cost(t, net, occ, hist, pfac)))
            for t, w in moves:
                nc = c + w
                if nc < dist.get(t, float("inf")):
                    dist[t] = nc
                    prev[t] = s
                    heapq.heappush(heap, (nc, t))
        return None

    # ---- checks and output ----
    def check(self):
        parent = {}

        def find(a):
            while parent.setdefault(a, a) != a:
                parent[a] = parent[parent[a]]
                a = parent[a]
            return a

        def union(a, b):
            parent[find(a)] = find(b)

        holes = set(self.blocked)
        for s in self.parts:
            f = s.split(',')
            code, x, y, d = f[0], int(f[1]), int(f[2]), int(f[3])
            if code == 'W':
                l = int(f[5]) if len(f) > 5 else 0
                union((x, y, l), (x + DX[d], y + DY[d], l))
            elif code == 'X':
                holes.add((x, y))
        for (x, y) in holes:
            for l in range(1, self.layers):
                union((x, y, 0), (x, y, l))
        root_net = {}
        for net, pts in self.terminals.items():
            roots = {find((x, y, 0)) for (x, y) in pts}
            assert len(roots) == 1, (self.name, 'net in pieces', net, pts)
            r = roots.pop()
            assert r not in root_net, (self.name, 'nets shorted', net, root_net.get(r))
            root_net[r] = net
        return True

    def encode(self):
        pins = ';'.join(f'{k},{i},{x},{y}' for k, i, x, y, n in self.pins)
        return name_pins(f'VB2|{self.volts!r}|{self.name}|{self.layers}|{";".join(self.parts)}|{pins}')


def spread(pts):
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    return (max(xs) - min(xs)) + (max(ys) - min(ys)) + 2 * len(pts)


def bits(prefix, n=4, start=1):
    return [f'{prefix}{i}' for i in range(start, start + n)]


# ------------------------------------------------------------------ boards
def edge_pins(b, ins, outs):
    """VCC and GND in the top corners, inputs down the left edge and outputs down the right, in order."""
    b.pin('V', 1, 0, 0, 'VCC')
    b.pin('G', 1, 15, 0, 'GND')
    for i, n in enumerate(ins):
        b.pin('I', 1 + i, 0, 1 + i, n)
    for i, n in enumerate(outs):
        b.pin('O', 1 + i, 15, 1 + i, n)


def program_counter():
    """PC register, its +1 adder and the jump mux. IN: CLK, CLR, JMP, IMM0-3. OUT: PC0-3.

    Four layers: the three chips' rows of leads wall the copper off, so the PC's loop through
    adder, mux and register needs the inner layers to cross itself."""
    b = Design('Program Counter', layers=4)
    b.chip('AD', 14, 7, 1, {'A1': 'PC0', 'A2': 'PC1', 'A3': 'PC2', 'A4': 'PC3', 'B1': 'GND', 'B2': 'GND',
                            'B3': 'GND', 'B4': 'GND', 'CIN': 'VCC', 'S1': 'INC0', 'S2': 'INC1', 'S3': 'INC2',
                            'S4': 'INC3'})
    b.chip('MX', 3, 14, 3, {'SEL': 'JMP', 'A1': 'INC0', 'A2': 'INC1', 'A3': 'INC2', 'A4': 'INC3', 'B1': 'IMM0',
                            'B2': 'IMM1', 'B3': 'IMM2', 'B4': 'IMM3', 'Y1': 'NXT0', 'Y2': 'NXT1', 'Y3': 'NXT2',
                            'Y4': 'NXT3'})
    b.chip('RG', 4, 2, 0, {'D1': 'NXT0', 'D2': 'NXT1', 'D3': 'NXT2', 'D4': 'NXT3', 'EN': 'VCC', 'CLK': 'CLK',
                           'CLR': 'CLR', 'Q1': 'PC0', 'Q2': 'PC1', 'Q3': 'PC2', 'Q4': 'PC3'})
    edge_pins(b, ['CLK', 'CLR', 'JMP'] + [f'IMM{i}' for i in range(4)], [f'PC{i}' for i in range(4)])
    return b


def program_memory(program):
    """The PROM. IN: A0-3 (from PC0-3). OUT: D0-7 (D7 JMP, D6 LDA, D5 ZERO, D4 OUT, D3-0 IMM)."""
    b = Design('Program Memory')
    b.chip('PR', 4, 6, 0, {'A0': 'A0', 'A1': 'A1', 'A2': 'A2', 'A3': 'A3', **{f'D{i}': f'D{i}' for i in range(8)}},
           text=program)
    b.pin('V', 1, 0, 0, 'VCC')
    b.pin('G', 1, 15, 0, 'GND')
    for i in range(4):
        b.pin('I', 1 + i, 0, 4 + 2 * i, f'A{i}')
    for i in range(8):
        b.pin('O', 1 + i, 15, 2 + i, f'D{i}')
    b.label(1, 14, 'PROGRAM')
    return b


def accumulator():
    """A register <- IMM + (ZERO ? 0 : A) while LDA. IN: CLK, CLR, LDA, ZERO, IMM0-3. OUT: ACC0-3, CARRY.

    Four layers, for the same reason as the program counter."""
    b = Design('Accumulator', layers=4)
    b.chip('MX', 9, 14, 3, {'SEL': 'ZERO', 'A1': 'ACC0', 'A2': 'ACC1', 'A3': 'ACC2', 'A4': 'ACC3', 'B1': 'GND',
                            'B2': 'GND', 'B3': 'GND', 'B4': 'GND', 'Y1': 'X0', 'Y2': 'X1', 'Y3': 'X2', 'Y4': 'X3'})
    b.chip('AD', 2, 14, 3, {'A1': 'X0', 'A2': 'X1', 'A3': 'X2', 'A4': 'X3', 'B1': 'IMM0', 'B2': 'IMM1',
                            'B3': 'IMM2', 'B4': 'IMM3', 'CIN': 'GND', 'S1': 'SUM0', 'S2': 'SUM1', 'S3': 'SUM2',
                            'S4': 'SUM3', 'COUT': 'CARRY'})
    b.chip('RG', 5, 1, 0, {'D1': 'SUM0', 'D2': 'SUM1', 'D3': 'SUM2', 'D4': 'SUM3', 'EN': 'LDA', 'CLK': 'CLK',
                           'CLR': 'CLR', 'Q1': 'ACC0', 'Q2': 'ACC1', 'Q3': 'ACC2', 'Q4': 'ACC3'})
    edge_pins(b, ['CLK', 'CLR', 'LDA', 'ZERO'] + [f'IMM{i}' for i in range(4)],
              [f'ACC{i}' for i in range(4)] + ['CARRY'])
    return b


def output():
    """OUT register <- A while OUT, shown on four LEDs. IN: CLK, CLR, OUT, A0-3. OUT: Q0-3."""
    b = Design('Output')
    b.chip('RG', 5, 2, 0, {'D1': 'A0', 'D2': 'A1', 'D3': 'A2', 'D4': 'A3', 'EN': 'OUTEN', 'CLK': 'CLK',
                           'CLR': 'CLR', 'Q1': 'Q0', 'Q2': 'Q1', 'Q3': 'Q2', 'Q4': 'Q3'})
    # an LED and its 470 ohm resistor per bit, Q3 on the left so the number reads left to right
    for i in range(4):
        x = 3 + 3 * (3 - i)
        b.two('E', x, 9, 1, 3, f'Q{i}', f'L{i}')          # green LED, anode at the top
        b.two('R', x, 10, 1, 470, f'L{i}', 'GND', span=1)
    b.pin('V', 1, 0, 0, 'VCC')
    b.pin('G', 1, 15, 0, 'GND')
    b.pin('I', 1, 0, 15, 'CLK')
    b.pin('I', 2, 1, 15, 'CLR')
    b.pin('I', 3, 0, 1, 'OUTEN')
    for i in range(4):
        b.pin('I', 4 + i, 0, 3 + i, f'A{i}')
        b.pin('O', 1 + i, 15, 3 + i, f'Q{i}')
    b.label(4, 14, 'OUTPUT')
    return b


# the demonstration program: count up in threes and show each number
#   0: LDI 0   60      A <- 0
#   1: OUT     10      show A
#   2: ADD 3   43      A <- A + 3
#   3: JMP 1   81      back to 1
COUNT_BY_THREE = '60104381'


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else 'docs/layouts/computer'
    os.makedirs(out, exist_ok=True)
    for f in (program_counter, lambda: program_memory(COUNT_BY_THREE), accumulator, output):
        b = f()
        tries = b.route()
        b.check()
        name = b.name.lower().replace(' ', '_') + '.pcb'
        print(f'{b.name}: routed after {tries + 1} tries, {sum(p.startswith("W,") for p in b.parts)} trace segments, '
              f'{sum(p.startswith("X,") for p in b.parts)} vias')
        with open(os.path.join(out, name), 'w') as fh:
            fh.write(b.encode() + '\n')


if __name__ == '__main__':
    main()
