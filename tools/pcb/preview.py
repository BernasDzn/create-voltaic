#!/usr/bin/env python3
"""ASCII preview of a Voltaic .pcb board design: grid points are 3 columns apart."""
import sys

TWO = [(0, 0), (1, 0)]
SPAN_TWO = [(0, 0), (2, 0)]
FOUR = [(0, 0), (2, 0), (0, 1), (2, 1)]
TUBE = [(0, -1), (-1, 0), (0, 1), (1, 0), (1, 1)]
TRANSISTOR = [(-1, 0), (0, -1), (0, 1)]
THREE = [(0, 0), (1, 0), (2, 0)]
DIP8 = [(i, 3) for i in range(4)] + [(3 - i, 0) for i in range(4)]
FOOT = {'T': THREE, 'OA': DIP8, 'MI': SPAN_TWO, 'SC': SPAN_TWO, 'W': TWO, 'R': TWO, 'C': TWO, 'J': TWO, 'VC': SPAN_TWO, 'TC': SPAN_TWO, 'CP': FOUR, 'XD': SPAN_TWO,
        'HP': SPAN_TWO, 'SP': SPAN_TWO, 'RA': SPAN_TWO, 'KY': SPAN_TWO, 'SG': SPAN_TWO, 'CH': FOUR, 'TR': TUBE,
        'LA': [], 'N': TRANSISTOR, 'P': TRANSISTOR, 'Q': TRANSISTOR, 'K': TRANSISTOR,
        'F': TRANSISTOR}
DX, DY = [1, 0, -1, 0], [0, 1, 0, -1]
SX, SY = 4, 2


def leads(code, x, y, d):
    out = []
    for a, c in FOOT.get(code, TWO):
        r = (d + 1) & 3
        out.append((x + a * DX[d] + c * DX[r], y + a * DY[d] + c * DY[r]))
    return out


def main(path):
    f = open(path).read().strip().split('|')
    name, parts, pins = f[2], f[4], f[5]
    W, H = 16 * SX, 16 * SY
    g = [[' '] * W for _ in range(H)]

    def put(x, y, s):
        for i, ch in enumerate(s):
            if 0 <= y < H and 0 <= x + i < W:
                g[y][x + i] = ch

    for y in range(16):
        for x in range(16):
            put(x * SX, y * SY, '.')
    labels = []
    for p in filter(None, parts.split(';')):
        q = p.split(',')
        code, x, y, d = q[0], int(q[1]), int(q[2]), int(q[3])
        if code == 'LA':
            labels.append((x, y, q[6] if len(q) > 6 else ''))
            continue
        pts = leads(code, x, y, d)
        if code == 'J':
            span = int(round(float(q[4])))
            pts = [(x, y), (x + DX[d] * span, y + DY[d] * span)]
        if code in ('W', 'J'):
            (x0, y0), (x1, y1) = pts
            ch = '=' if code == 'J' else ('-' if y0 == y1 else '|')
            if y0 == y1:
                for cx in range(min(x0, x1) * SX + 1, max(x0, x1) * SX):
                    put(cx, y0 * SY, ch)
            else:
                for cy in range(min(y0, y1) * SY + 1, max(y0, y1) * SY):
                    put(x0 * SX, cy, ':' if code == 'J' else ch)
            for px, py in pts:
                if g[py * SY][px * SX] == '.':
                    put(px * SX, py * SY, '+')
            continue
        for i, (px, py) in enumerate(pts):
            put(px * SX, py * SY, ('gds'[i] if code in ('N', 'P', 'Q', 'K', 'F') else
                                   code[0].lower() if i else code[0]))
        if code == 'OA':
            put(sum(p[0] for p in pts) * SX // len(pts) - 1, sum(p[1] for p in pts) * SY // len(pts), 'OA')
            continue
        # the body: code between the first two leads
        (x0, y0), (x1, y1) = pts[0], pts[1]
        mx, my = (x0 + x1) * SX // 2, (y0 + y1) * SY // 2
        if code in ('VT', 'N', 'P', 'Q', 'K', 'F'):
            mx, my = x * SX, y * SY
            put(mx, my, code)
            continue
        put(mx - (len(code) - 1) // 2 if y0 == y1 or code == 'VT' else mx, my, code)
    for p in filter(None, pins.split(';')):
        q = p.split(',')
        k, i, x, y = q[0], q[1], int(q[2]), int(q[3])
        put(x * SX, y * SY, k + i)
    for x, y, t in labels:
        put(x * SX, y * SY, '"' + t)
    print(f'{name} ({path})')
    print('    ' + ''.join(f'{x:<{SX}}' for x in range(16)))
    for r, row in enumerate(g):
        print((f'{r // SY:>3} ' if r % SY == 0 else '    ') + ''.join(row).rstrip())


if __name__ == '__main__':
    for a in sys.argv[1:]:
        main(a)
