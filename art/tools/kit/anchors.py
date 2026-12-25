#!/usr/bin/env python3
"""Lists where each block model has its terminal caps: the outer middle of every cap, in model pixels, which is
what the block's terminalAnchor has to say. `python3 anchors.py [name...]`"""
import glob
import json
import os
import sys

from kit import ASSETS

root = os.path.join(ASSETS, 'models/block/')
for f in sorted(glob.glob(root + '*.json')):
    name = os.path.basename(f)[:-5]
    if sys.argv[1:] and name not in sys.argv[1:]:
        continue
    model = json.load(open(f))
    boxes = [(e['from'], e['to']) for e in model.get('elements', [])]
    caps = []
    for e in model.get('elements', []):
        if not e.get('name', '').startswith('terminal_'):
            continue
        a, b = e['from'], e['to']
        size = [q - p for p, q in zip(a, b)]
        k = size.index(min(size))
        at = [(p + q) / 2 for p, q in zip(a, b)]
        # the stem or the plate behind the cap tells which of its two faces is the outer one
        behind = {s: any(all(p[i] < at[i] < q[i] for i in range(3) if i != k) and p[k] - 0.01 <= w <= q[k] + 0.01 and (p, q) != (a, b)
                         for p, q in boxes) for s, w in ((-1, a[k]), (1, b[k]))}
        at[k] = b[k] if behind[-1] else a[k]
        caps.append(e['name'][9:] + ' (' + ', '.join(f'{v:g}' for v in at) + ') ' + ('+' if behind[-1] else '-') + 'xyz'[k])
    if caps:
        print(f'{name:36}', '; '.join(caps))
