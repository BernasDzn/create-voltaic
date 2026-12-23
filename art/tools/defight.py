#!/usr/bin/env python3
"""Pulls apart the faces of a block model that lie in the same plane and overlap, which shimmer
in game (the two textures fight for the same depth).

Run it last, after any generator has written its models:

    python3 art/tools/defight.py            # every block and item model of the mod
    python3 art/tools/defight.py --check    # only say which models need it (exit 1 if any)
    python3 art/tools/defight.py file.json ...

Of two such faces the smaller one (a plate on a case, a band on a coil) comes to the top by
STEP pixels, too little to see; of two the same size, neighbours take turns. A model without
such faces is left as it is, so running it twice changes nothing.
"""
import glob
import json
import math
import os
import sys

STEP = 0.03  # px: clear of the depth buffer's grain out to about forty blocks
MIN_AREA = 0.05  # px²: a smaller overlap is a sliver where two corners meet
LOW, HIGH = -16.0, 32.0  # what Minecraft lets a model element span
MODELS = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                      '../../mod/src/main/resources/assets/voltaic/models')

# each face: its outward normal and its corners, as from (0) or to (1) on x, y, z
FACES = {
    'north': ((0, 0, -1), [(1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)]),
    'south': ((0, 0, 1), [(0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)]),
    'west': ((-1, 0, 0), [(0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)]),
    'east': ((1, 0, 0), [(1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)]),
    'up': ((0, 1, 0), [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)]),
    'down': ((0, -1, 0), [(0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)]),
}


def dot(a, b):
    return sum(x * y for x, y in zip(a, b))


def turned(element, p, direction=False):
    """A point (or a direction) of the element, after its rotation."""
    r = element.get('rotation')
    if not r or not r.get('angle'):
        return p
    axis = 'xyz'.index(r['axis'])
    i, j = [(1, 2), (2, 0), (0, 1)][axis]
    origin = (0, 0, 0) if direction else r['origin']
    c, s = math.cos(math.radians(r['angle'])), math.sin(math.radians(r['angle']))
    q = [p[k] - origin[k] for k in range(3)]
    grow = 1 / c if r.get('rescale') and not direction else 1
    a, b = q[i], q[j]
    q[i], q[j] = (a * c - b * s) * grow, (a * s + b * c) * grow
    return tuple(q[k] + origin[k] for k in range(3))


def faces(model):
    """(element, face name, normal, distance of its plane, corners) of every face."""
    out = []
    for k, element in enumerate(model.get('elements', [])):
        ends = element['from'], element['to']
        for name in element.get('faces', {}):
            normal, corners = FACES[name]
            points = [turned(element, tuple(ends[c[a]][a] for a in range(3))) for c in corners]
            n = turned(element, normal, True)
            out.append((k, name, n, dot(n, points[0]), points))
    return out


def area(polygon):
    return .5 * sum(polygon[i - 1][0] * polygon[i][1] - polygon[i][0] * polygon[i - 1][1]
                    for i in range(len(polygon)))


def common(p, q):
    """The overlap of two convex polygons, both anticlockwise."""
    for i in range(len(q)):
        a, b = q[i - 1], q[i]

        def side(c):
            return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])

        cut = []
        for k in range(len(p)):
            c, d = p[k - 1], p[k]
            sc, sd = side(c), side(d)
            if (sc >= 0) != (sd >= 0):
                t = sc / (sc - sd)
                cut.append((c[0] + t * (d[0] - c[0]), c[1] + t * (d[1] - c[1])))
            if sd >= 0:
                cut.append(d)
        p = cut
        if not p:
            break
    return p


def fights(model):
    """The pairs of faces that overlap in one plane: ((element, face), area) twice."""
    planes = {}
    for f in faces(model):
        # a plane is keyed by where it is, and looked up in the keys beside it too, so faces
        # that differ by a rounding error still meet
        key = tuple(round(x, 2) for x in f[2])
        planes.setdefault(key, []).append(f)
    out = []
    for group in planes.values():
        group.sort(key=lambda f: f[3])
        n = group[0][2]
        u = (1, 0, 0) if abs(n[0]) < .6 else (0, 1, 0)
        u = tuple(u[k] - dot(u, n) * n[k] for k in range(3))
        v = (n[1] * u[2] - n[2] * u[1], n[2] * u[0] - n[0] * u[2], n[0] * u[1] - n[1] * u[0])
        size = dot(u, u)
        flat = []
        for f in group:
            p = [(dot(c, u) / size, dot(c, v)) for c in f[4]]
            flat.append(p if area(p) >= 0 else p[::-1])
        for i, f in enumerate(group):
            for j in range(i + 1, len(group)):
                g = group[j]
                if g[3] - f[3] > STEP * .4:
                    break
                if f[0] == g[0]:
                    continue
                shared = common(flat[i], flat[j])
                if len(shared) > 2 and area(shared) * size ** .5 > MIN_AREA:
                    out.append(((f[:2], area(flat[i])), (g[:2], area(flat[j]))))
    return out


def groups(beside):
    """The faces that overlap, directly or through others, together."""
    left = set(beside)
    while left:
        group, queue = set(), [left.pop()]
        while queue:
            f = queue.pop()
            group.add(f)
            more = beside[f] & left
            left -= more
            queue.extend(more)
        yield group


def spread(model):
    """Moves overlapping faces apart. Returns how many overlaps there were."""
    first = None
    for _ in range(12):
        pairs = fights(model)
        if first is None:
            first = len(pairs)
        if not pairs:
            return first
        size, beside = {}, {}
        for (f, a), (g, b) in pairs:
            size[f], size[g] = a, b
            beside.setdefault(f, set()).add(g)
            beside.setdefault(g, set()).add(f)
        level = {}
        for f in sorted(size, key=lambda f: (-round(size[f], 1), f[0])):
            under = [g for g in beside[f] if g in level]
            floor = max((level[g] + 1 for g in under if size[g] > size[f] * 1.05), default=0)
            taken = {level[g] for g in under}
            while floor in taken:
                floor += 1
            level[f] = floor
        for together in groups(beside):
            moves = []
            for f in together:
                normal = FACES[f[1]][0]
                axis = next(a for a in range(3) if normal[a])
                moves.append((model['elements'][f[0]]['to' if normal[axis] > 0 else 'from'],
                              axis, normal[axis], level[f]))
            top = max(up for _, _, _, up in moves)
            # at the edge of what a model may span there is no room outside: the others go in
            full = any(not LOW <= end[axis] + way * STEP * up <= HIGH for end, axis, way, up in moves)
            for end, axis, way, up in moves:
                end[axis] = round(end[axis] + way * STEP * (up - top if full else up), 4)
    raise SystemExit(f'{len(fights(model))} overlaps would not come apart')


def main(args):
    check = '--check' in args
    files = [a for a in args if not a.startswith('--')] \
        or sorted(glob.glob(os.path.join(MODELS, '**/*.json'), recursive=True))
    bad = 0
    for path in files:
        with open(path) as fh:
            text = fh.read()
        model = json.loads(text)
        n = len(fights(model)) if check else spread(model)
        if not n:
            continue
        bad += 1
        print(f'{os.path.relpath(path, MODELS)}: {n} overlapping faces' + ('' if check else ' moved apart'))
        if not check:
            indent = 1 if '\n "' in text else 2
            with open(path, 'w') as fh:
                fh.write(json.dumps(model, indent=indent) + ('\n' if text.endswith('\n') else ''))
    return 1 if check and bad else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
