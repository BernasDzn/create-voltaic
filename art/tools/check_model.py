#!/usr/bin/env python3
"""Geometry checks for a block model and its rotating partial.

  python3 art/tools/check_model.py <block.json> [<rotor.json>]
  python3 art/tools/check_model.py --bounds -16,32 --pivot 8,8,16 --hole-z 0,16 <block.json> [<rotor.json>]

--bounds sets the allowed element range (multiblocks may use -16..32), --pivot the rotor
pivot, and --hole-z the stretch of the axis that must stay clear for Create's shaft.

Set NO_SHAFT=1 for blocks without a shaft. Checks: elements inside the 0..16 cube (rotated ones sampled), the 4x4 shaft hole
(x,y in 6..10 along z) is clear, the rotor never cuts static parts at any angle
around the z axis, and no two exposed coplanar faces overlap (z-fighting).
"""
import itertools
import json
import math
import os
import sys


def load(path):
    return json.load(open(path))["elements"]


def rot_point(p, rot, inverse=False):
    if not rot:
        return p
    ax = "xyz".index(rot["axis"])
    a = math.radians(rot["angle"]) * (-1 if inverse else 1)
    o = rot["origin"]
    q = [p[i] - o[i] for i in range(3)]
    i, j = [(1, 2), (2, 0), (0, 1)][ax]
    c, s = math.cos(a), math.sin(a)
    qi, qj = q[i] * c - q[j] * s, q[i] * s + q[j] * c
    q[i], q[j] = qi, qj
    return [q[k] + o[k] for k in range(3)]


def inside(e, p, eps=1e-4):
    q = rot_point(p, e.get("rotation"), inverse=True)
    return all(e["from"][k] + eps < q[k] < e["to"][k] - eps for k in range(3))


def samples(e, step=0.25):
    rng = [[e["from"][k] + step / 2 + step * n for n in range(max(1, int((e["to"][k] - e["from"][k]) / step)))]
           for k in range(3)]
    for p in itertools.product(*rng):
        yield rot_point(list(p), e.get("rotation"))


LO, HI = 0.0, 16.0
PIVOT = [8, 8, 8]
HOLE_Z = (-1e9, 1e9)


def main(paths):
    global LO, HI, PIVOT, HOLE_Z
    while paths and paths[0].startswith("--"):
        flag, val = paths[0], [float(v) for v in paths[1].split(",")]
        paths = paths[2:]
        if flag == "--bounds":
            LO, HI = val
        elif flag == "--pivot":
            PIVOT = val
        elif flag == "--hole-z":
            HOLE_Z = tuple(val)
    problems = []
    static = load(paths[0])
    rotor = load(paths[1]) if len(paths) > 1 else []
    for e in static + rotor:
        for p in samples(e, 0.5):
            if any(c < LO - 1e-3 or c > HI + 1e-3 for c in p):
                problems.append(f"{e['name']} leaves the block at {p}")
                break
        for p in samples(e):
            if not os.environ.get("NO_SHAFT") and 6 < p[0] < 10 and 6 < p[1] < 10 and HOLE_Z[0] < p[2] < HOLE_Z[1]:
                problems.append(f"{e['name']} blocks the shaft hole at {[round(c, 2) for c in p]}")
                break
    # rotor sweep vs static
    # only static parts that reach into the cylinder the rotor sweeps can be hit
    rpts = [p for re_ in rotor for p in samples(re_, 0.5)]
    if rpts:
        rmax = max(math.hypot(p[0] - PIVOT[0], p[1] - PIVOT[1]) for p in rpts) + 0.5
        zlo, zhi = min(p[2] for p in rpts) - 0.5, max(p[2] for p in rpts) + 0.5
    near = [se for se in static if rotor and any(
        math.hypot(p[0] - PIVOT[0], p[1] - PIVOT[1]) < rmax and zlo < p[2] < zhi for p in samples(se, 0.5))]
    for re_ in rotor:
        pts = list(samples(re_))
        hit = None
        for deg in range(0, 90, 3):
            r = {"axis": "z", "angle": deg, "origin": PIVOT}
            for p in pts:
                q = rot_point(p, r)
                for se in near:
                    if inside(se, q, 0.02):
                        hit = (se["name"], deg)
                        break
                if hit:
                    break
            if hit:
                break
        if hit:
            problems.append(f"rotor {re_['name']} cuts {hit[0]} at {hit[1]} deg")
    # z-fighting: exposed faces sharing a plane and overlapping
    for model in (static, rotor):
        faces = []
        dirs = {"north": (2, -1), "south": (2, 1), "west": (0, -1), "east": (0, 1), "down": (1, -1), "up": (1, 1)}
        for e in model:
            if "rotation" in e:
                continue
            for f, (ax, s) in dirs.items():
                plane = e["to"][ax] if s > 0 else e["from"][ax]
                o = [k for k in range(3) if k != ax]
                rect = (e["from"][o[0]], e["to"][o[0]], e["from"][o[1]], e["to"][o[1]])
                faces.append((e["name"], f, ax, s, plane, o, rect))
        for a, b in itertools.combinations(faces, 2):
            if a[0] == b[0] or a[1] != b[1] or abs(a[4] - b[4]) > 1e-6:
                continue
            ra, rb = a[6], b[6]
            x0, x1 = max(ra[0], rb[0]), min(ra[1], rb[1])
            y0, y1 = max(ra[2], rb[2]), min(ra[3], rb[3])
            if x1 - x0 <= 1e-6 or y1 - y0 <= 1e-6:
                continue
            # is the overlap exposed? probe just outside the face
            exposed = False
            for tx, ty in ((0.5, 0.5), (0.2, 0.2), (0.8, 0.8)):
                p = [0, 0, 0]
                p[a[5][0]] = x0 + (x1 - x0) * tx
                p[a[5][1]] = y0 + (y1 - y0) * ty
                p[a[2]] = a[4] + a[3] * 0.01
                if not any(inside(e, p, 0) for e in model):
                    exposed = True
            if exposed:
                problems.append(f"z-fight: {a[0]}.{a[1]} and {b[0]}.{b[1]}")
    for p in problems:
        print("PROBLEM", p)
    print(f"{paths[0]}: {len(problems)} problems")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
