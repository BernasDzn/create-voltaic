#!/usr/bin/env python3
"""Single-sided 16x16 board planner: place parts with named nets, then a maze router
(bend-aware, with jumpers) wires each net, a checker refuses shorts and opens, and
encode() writes the .pcb. best() tries net orders and keeps the layout with the fewest
jumpers and the least copper. Used by data_link_layouts.py."""
import heapq
import sys

DX, DY = [1, 0, -1, 0], [0, 1, 0, -1]
W = 16
JAVA = {'R': 'RESISTOR', 'C': 'CAPACITOR', 'D': 'DIODE', 'E': 'LED', 'Q': 'NPN', 'K': 'PNP',
        'TC': 'COIL', 'VC': 'VARCAP', 'XD': 'CRYSTAL',
        'SR': 'SHIFT_REGISTER', 'FF': 'DUAL_FLIP_FLOP', 'J': 'JUMPER', 'W': 'WIRE'}
SR_LEADS = ["SER", "P1", "P2", "P3", "P4", "LOAD", "GND", "CLK", "CLR", "Q4", "Q3", "Q2", "Q1", "VCC"]
FF_LEADS = ["CLR1", "D1", "CLK1", "NC", "Q1", "/Q1", "GND", "/Q2", "Q2", "NC", "CLK2", "D2", "CLR2", "VCC"]


def point(x, y, d, a, c):
    r = (d + 1) & 3
    return (x + a * DX[d] + c * DX[r], y + a * DY[d] + c * DY[r])


def dip():
    f = []
    for i in range(7):
        f.append((i, 3))
    for i in range(7):
        f.append((6 - i, 0))
    return f


class Plan:
    def __init__(self, name):
        self.name = name
        self.parts = []   # (code, x, y, d, value, comment, leads[(cell, net)], body)
        self.pins = []    # (kind, idx, x, y, net, comment)
        self.cell = {}    # cell -> net
        self.blocked = set()
        self.segs = []    # (cell, cell) traces
        self.jumps = []   # (x, y, d, span)
        self.segset = set()

    def _claim(self, c, net, what):
        assert 0 <= c[0] < W and 0 <= c[1] < W, (what, c)
        assert c not in self.blocked, (what, 'on a body', c)
        old = self.cell.get(c)
        assert old is None or old == net, (what, c, 'is', old, 'not', net)
        self.cell[c] = net

    def two(self, code, x, y, d, value, a, b, comment=''):
        p0, p1 = (x, y), (x + DX[d], y + DY[d])
        self._claim(p0, a, comment or code)
        self._claim(p1, b, comment or code)
        self.segset.add(frozenset((p0, p1)))
        self.parts.append((code, x, y, d, value, comment, [(p0, a), (p1, b)], None))

    def span(self, code, x, y, d, value, a, b, comment=''):
        """A part whose leads are two cells apart (coil, tuning capacitor, crystal), its body between."""
        mid, p1 = (x + DX[d], y + DY[d]), (x + 2 * DX[d], y + 2 * DY[d])
        assert mid not in self.cell, ('body on a lead', mid)
        self.blocked.add(mid)
        self._claim((x, y), a, comment or code)
        self._claim(p1, b, comment or code)
        self.parts.append((code, x, y, d, value, comment, [((x, y), a), (p1, b)], mid))

    def npn(self, x, y, d, b, c, e, comment='', beta=100, code='Q'):
        assert (x, y) not in self.cell, ('body on a lead', x, y)
        self.blocked.add((x, y))
        leads = [(point(x, y, d, -1, 0), b), (point(x, y, d, 0, -1), c), (point(x, y, d, 0, 1), e)]
        for cc, n in leads:
            self._claim(cc, n, comment)
        self.parts.append((code, x, y, d, beta, comment, leads, (x, y)))

    def chip(self, code, x, y, d, nets, comment=''):
        names = SR_LEADS if code == 'SR' else FF_LEADS
        assert set(nets) <= set(names), ('unknown leads', set(nets) - set(names))
        leads = []
        for (a, c), nm in zip(dip(), names):
            cc = point(x, y, d, a, c)
            n = nets.get(nm, f'{comment}.{nm}' if nm != 'NC' else f'{comment}.NC{cc}')
            self._claim(cc, n, f'{comment}.{nm}')
            leads.append((cc, n))
        self.parts.append((code, x, y, d, 0, comment, leads, None))

    def pin(self, kind, idx, x, y, net, comment=''):
        self._claim((x, y), net, f'pin {kind}{idx}')
        self.pins.append((kind, idx, x, y, net, comment))

    def wire(self, net, *pts):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            assert x0 == x1 or y0 == y1
            d = 0 if x1 > x0 else 1 if y1 > y0 else 2 if x1 < x0 else 3
            x, y = x0, y0
            self._claim((x, y), net, f'wire {net}')
            while (x, y) != (x1, y1):
                nx, ny = x + DX[d], y + DY[d]
                self._claim((nx, ny), net, f'wire {net}')
                s = frozenset(((x, y), (nx, ny)))
                assert s not in self.segset, ('segment taken', (x, y), (nx, ny))
                self.segset.add(s)
                self.segs.append(((x, y), (nx, ny), net))
                x, y = nx, ny

    def jump(self, net, x, y, d, span):
        a, b = (x, y), (x + DX[d] * span, y + DY[d] * span)
        self._claim(a, net, 'jumper')
        self._claim(b, net, 'jumper')
        self.jumps.append((x, y, d, span, net))

    # ---- routing ----
    def route(self, net, jump_cost=12, avoid=()):
        """Connects every cell of the net into one tree (maze routing, Steiner-ish)."""
        cells = [c for c, n in self.cell.items() if n == net]
        assert cells, net
        comps = self.components(net)
        while len(comps) > 1:
            tree = comps[0]
            targets = set().union(*comps[1:])
            path = self._search(net, tree, targets, jump_cost, avoid)
            assert path, ('cannot route', net, sorted(tree)[:3], sorted(targets)[:3])
            for kind, a, b in path:
                if kind == 'w':
                    self.wire(net, a, b)
                else:
                    d = 0 if b[0] > a[0] else 1 if b[1] > a[1] else 2 if b[0] < a[0] else 3
                    self.jump(net, a[0], a[1], d, abs(b[0] - a[0]) + abs(b[1] - a[1]))
            comps = self.components(net)

    def _free(self, c, net):
        return 0 <= c[0] < W and 0 <= c[1] < W and c not in self.blocked and self.cell.get(c, net) == net

    def _search(self, net, tree, targets, jump_cost, avoid, bend=0.6):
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
                    p, kind = prev[st]
                    path.append((kind, p[0], st[0]))
                    st = p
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
                    if self._free(n, net):
                        cost = jump_cost + span
                        ns = (n, -1)
                        if dd + cost < dist.get(ns, 1e9):
                            dist[ns] = dd + cost
                            prev[ns] = (st, 'j')
                            heapq.heappush(pq, (dd + cost, ns))
        return None

    def components(self, net):
        parent = {}

        def find(a):
            parent.setdefault(a, a)
            while parent[a] != a:
                parent[a] = parent[parent[a]]
                a = parent[a]
            return a
        for c, n in self.cell.items():
            if n == net:
                find(c)
        for a, b, n in self.segs:
            if n == net:
                parent[find(a)] = find(b)
        for x, y, d, s, n in self.jumps:
            if n == net:
                parent[find((x, y))] = find((x + DX[d] * s, y + DY[d] * s))
        groups = {}
        for c in list(parent):
            groups.setdefault(find(c), set()).add(c)
        return sorted(groups.values(), key=lambda g: -len(g))

    def check(self):
        """Every net with two or more leads is one piece; report floating leads."""
        nets = {}
        for p in self.parts:
            for c, n in p[6]:
                nets.setdefault(n, []).append(c)
        for k, i, x, y, n, cm in self.pins:
            nets.setdefault(n, []).append((x, y))
        bad = []
        for n, cs in nets.items():
            if len(set(cs)) > 1 and len(self.components(n)) > 1:
                bad.append(n)
        return bad

    # ---- output ----
    def ascii(self):
        g = [['  .'] * W for _ in range(W)]
        for c in self.blocked:
            g[c[1]][c[0]] = '  #'
        for p in self.parts:
            code = p[0]
            for i, (c, n) in enumerate(p[6]):
                g[c[1]][c[0]] = f'{code:>2}{i if code not in ("SR", "FF") else ""}'[-3:]
            if code in ('SR', 'FF'):
                for i, (c, n) in enumerate(p[6]):
                    nm = (SR_LEADS if code == 'SR' else FF_LEADS)[i]
                    g[c[1]][c[0]] = f'{nm[:3]:>3}'
        for a, b, n in self.segs:
            for c in (a, b):
                if g[c[1]][c[0]] == '  .':
                    g[c[1]][c[0]] = '  +'
        for x, y, d, s, n in self.jumps:
            g[y][x] = '  J'
            g[y + DY[d] * s][x + DX[d] * s] = '  J'
        for k, i, x, y, n, cm in self.pins:
            g[y][x] = f'{k[0]}{i}'.rjust(3, '[')
        rows = ['    ' + ''.join(f'{x:>3}' for x in range(W))]
        for y in range(W):
            rows.append(f'{y:>3} ' + ''.join(g[y]))
        return '\n'.join(rows)

    def java(self):
        out = []
        for code, x, y, d, v, cm, leads, body in self.parts:
            kind = JAVA[code]
            val = repr(v) if isinstance(v, float) else str(v)
            out.append(f'        d.addPart(new Part(Kind.{kind}, {x}, {y}, {d}, {val}));' + (f' // {cm}' if cm else ''))
        # merge straight runs per net
        runs = []
        segs = list(self.segs)
        used = set()
        adj = {}
        for i, (a, b, n) in enumerate(segs):
            adj.setdefault(a, []).append(i)
            adj.setdefault(b, []).append(i)
        for i, (a, b, n) in enumerate(segs):
            if i in used:
                continue
            used.add(i)
            horiz = a[1] == b[1]
            lo, hi = min(a, b), max(a, b)
            grown = True
            while grown:
                grown = False
                for end, sign in ((lo, -1), (hi, 1)):
                    for j in adj.get(end, []):
                        if j in used:
                            continue
                        c, e, _ = segs[j]
                        if (c[1] == e[1]) == horiz:
                            other = e if c == end else c
                            if (other < end) == (sign < 0):
                                used.add(j)
                                if sign < 0:
                                    lo = other
                                else:
                                    hi = other
                                grown = True
                                break
            runs.append((lo, hi, n))
        for lo, hi, n in sorted(runs, key=lambda r: (r[2], r[0])):
            out.append(f'        trace(d, {lo[0]}, {lo[1]}, {hi[0]}, {hi[1]}); // {n}')
        for x, y, d, s, n in self.jumps:
            out.append(f'        d.addPart(new Part(Kind.JUMPER, {x}, {y}, {d}, {s})); // {n}')
        for k, i, x, y, n, cm in self.pins:
            out.append(f'        d.addPin(new Pin(PinKind.{k}, {i}, {x}, {y})); // {n}' + (f' {cm}' if cm else ''))
        return '\n'.join(out)


def best(build, nets, tries=400, seed=1, jump_cost=12):
    import random, copy
    rnd = random.Random(seed)
    top = None
    for t in range(tries):
        p = build()
        order = list(nets)
        if t:
            rnd.shuffle(order)
        ok = True
        for n in order:
            try:
                p.route(n, jump_cost=jump_cost)
            except AssertionError:
                ok = False
                break
        if not ok or p.check():
            continue
        score = len(p.jumps) * 25 + len(p.segs)
        if top is None or score < top[0]:
            top = (score, p, order)
    return top


PIN_CODE = {'VCC': 'V', 'GND': 'G', 'IN': 'I', 'OUT': 'O', 'AERIAL': 'A', 'EARTH': 'E'}


def encode(p, volts):
    ps = []
    for code, x, y, d, v, cm, leads, body in p.parts:
        ps.append(f'{code},{x},{y},{d},{float(v)!r}')
    for a, b, n in p.segs:
        d = 0 if b[0] > a[0] else 1 if b[1] > a[1] else 2 if b[0] < a[0] else 3
        ps.append(f'W,{a[0]},{a[1]},{d},0.0')
    for x, y, d, s, n in p.jumps:
        ps.append(f'J,{x},{y},{d},{float(s)!r}')
    pins = ';'.join(f'{PIN_CODE[k]},{i},{x},{y}' for k, i, x, y, n, cm in p.pins)
    return f'VB2|{float(volts)!r}|{p.name}|1|{";".join(ps)}|{pins}'
