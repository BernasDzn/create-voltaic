#!/usr/bin/env python3
"""Finds faces on whole boards that would flicker: two that look the same way, one over the other, with less
than CLEAR between them. The depth buffer can't tell such faces apart from a few blocks off.

    java -cp ... BoardPreview scene.json --on docs/layouts/*/*.pcb      (and again with --covered: see README.md)
    python3 art/tools/board/fights.py scene.json                        (exit 1 if there are any)

defight.py finds them within one model; here they are between the models that meet on a board: a lit lens over a
dark one, a needle over its dial, two parts side by side.
"""
import collections
import json
import os
import sys

import numpy as np

CLEAR = 0.03      # model pixels, as STEP in defight.py
LEAST = 0.02      # square pixels: a smaller overlap is a sliver
MODELS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../mod/src/main/resources/assets/voltaic/models')
SIDES = {'west': (0, 0), 'east': (0, 1), 'down': (1, 0), 'up': (1, 1), 'north': (2, 0), 'south': (2, 1)}
known = {}


def faces(name):
    """Each face of a model as its middle's normal and four corners, from the model's own point."""
    if name not in known:
        path = name if name.startswith('block/') else 'block/board/' + name
        at = np.array([0, 0, 0] if name.startswith('block/') else [8, 0, 8])
        out = []
        for e in json.load(open(os.path.join(MODELS, path + '.json')))['elements']:
            box = np.array([e['from'], e['to']], float)
            turn = np.eye(3)
            r = e.get('rotation')
            pivot = np.array(r['origin'], float) if r else np.zeros(3)
            if r and r['angle']:
                a = np.radians(r['angle'])
                i, j = [(1, 2), (2, 0), (0, 1)]['xyz'.index(r['axis'])]
                turn[i, i] = turn[j, j] = np.cos(a)
                turn[i, j], turn[j, i] = -np.sin(a), np.sin(a)
            for side in e['faces']:
                axis, end = SIDES[side]
                u, v = [k for k in range(3) if k != axis]
                c = np.empty((4, 3))
                c[:, axis] = box[end, axis]
                c[:, u] = box[[0, 1, 1, 0], u]
                c[:, v] = box[[0, 0, 1, 1], v]
                n = np.zeros(3)
                n[axis] = 2 * end - 1
                out.append((side, turn @ n, (c - pivot) @ turn.T + pivot - at))
        known[name] = out
    return known[name]


def overlap(a, b):
    """The area two convex outlines share."""
    def turned(p):
        x, y = p[:, 0], p[:, 1]
        return p if np.dot(x, np.roll(y, -1)) > np.dot(y, np.roll(x, -1)) else p[::-1]
    p, q = [tuple(v) for v in turned(a)], turned(b)
    for (x0, y0), (x1, y1) in zip(q, np.roll(q, -1, axis=0)):
        side = [(x1 - x0) * (y - y0) - (y1 - y0) * (x - x0) for x, y in p]
        cut = []
        for i, (v, s) in enumerate(zip(p, side)):
            w, t = p[i - 1], side[i - 1]
            if (s >= 0) != (t >= 0):
                f = t / (t - s)
                cut.append((w[0] + f * (v[0] - w[0]), w[1] + f * (v[1] - w[1])))
            if s >= 0:
                cut.append(v)
        p = cut
        if len(p) < 3:
            return 0
    return abs(sum(p[i - 1][0] * p[i][1] - p[i][0] * p[i - 1][1] for i in range(len(p)))) / 2


def main(path):
    scene = json.load(open(path))
    planes = collections.defaultdict(list)
    for i, t in enumerate(scene['things']):
        m = np.array(t['at']).reshape(4, 4).T
        spin = np.linalg.inv(m[:3, :3]).T
        for side, n, c in faces(t['model']):
            n = spin @ n
            n /= np.linalg.norm(n)
            c = c @ m[:3, :3].T + m[:3, 3]
            # glass and what shines are drawn with an offset towards the eye: they only mustn't be under the rest
            planes[tuple(np.round(n, 3) + 0.0)].append((float(c[0] @ n), i, side, c, bool(t.get('lit') or t.get('glass'))))
    for i, p in enumerate(scene['planes']):     # a board's painted face, offset too but over the plate alone
        for quad in p['quads']:
            c = np.array(quad[:12], float).reshape(4, 3)
            c[:, 1] = 1.5
            planes[(0.0, 1.0, 0.0)].append((1.5, -1 - i, 'up', c, False))
    found = collections.Counter()
    where = {}
    for n, all_ in planes.items():
        all_.sort(key=lambda f: f[0])
        k = int(np.argmax(np.abs(n)))
        flat = [a for a in range(3) if a != k]
        lo = np.array([f[3].min(0) for f in all_])[:, flat]
        hi = np.array([f[3].max(0) for f in all_])[:, flat]
        d = np.array([f[0] for f in all_])
        for i, a in enumerate(all_):
            end = np.searchsorted(d, d[i] + CLEAR - 1e-3)
            near = np.arange(i + 1, end)
            near = near[np.all((np.minimum(hi[near], hi[i]) - np.maximum(lo[near], lo[i])) > 0.01, axis=1)]
            for j in near:
                b = all_[j]
                if a[4] and b[4] or b[4] or a[4] and d[j] < d[i] + 1e-4 or -1 in (np.sign(a[1]), np.sign(b[1])) and 'block/circuit_board' in (
                        name(scene, a), name(scene, b)):
                    continue
                area = overlap(a[3][:, flat], b[3][:, flat])
                if area > LEAST:
                    pair = tuple(sorted((name(scene, a) + ' ' + a[2], name(scene, b) + ' ' + b[2])))
                    key = pair + (round(d[j] - d[i], 3),)
                    found[key] += 1
                    where.setdefault(key, (a[3].mean(0).round(1).tolist(), round(area, 2)))
    for (a, b, gap), count in sorted(found.items(), key=lambda e: (e[0][2], -e[1])):
        print(f'{gap:5.3f} px  {count:4} x  {a}  /  {b}   at {where[a, b, gap][0]}, {where[a, b, gap][1]} px2')
    return found


def name(scene, face):
    return 'face' if face[1] < 0 else scene['things'][face[1]]['model']


if __name__ == '__main__':
    sys.exit(1 if main(sys.argv[1]) else 0)
