#!/usr/bin/env python3
"""Looks for dead links, missing pictures and leftovers in a made wiki: python3 tools/wiki/check.py <clone of the wiki>"""
import re, sys
from pathlib import Path

out = Path(sys.argv[1])
pages = {f.stem: f.read_text() for f in out.glob('*.md')}


def anchor(h):
    h = re.sub(r'\[([^]]*)\]\([^)]*\)', r'\1', h).replace('*', '').replace('`', '').lower()
    return re.sub(r'[^\w\- ]', '', h).strip().replace(' ', '-')


bad, linked = [], set()
anchors = {n: {anchor(h) for h in re.findall(r'^#+ (.*)$', re.sub(r'```.*?```', '', t, flags=re.S), re.M)} for n, t in pages.items()}
for n, t in pages.items():
    plain = re.sub(r'`[^`\n]*`', '', re.sub(r'```.*?```', '', t, flags=re.S))
    for to in re.findall(r'\]\(([^)\s]*)\)', plain):
        if to.startswith('http'):
            continue
        page, _, at = to.partition('#')
        page = page or n
        linked.add(page)
        if page not in pages:
            bad.append(f'{n}: no page {page}')
        elif at and at not in anchors[page]:
            bad.append(f'{n}: {page} has no heading #{at}')
    for src in re.findall(r'<img src="([^"]*)"', t):
        if not (out / 'images' / src.rsplit('/', 1)[1]).exists():
            bad.append(f'{n}: no picture {src.rsplit("/", 1)[1]}')
    for left in re.findall(r'\]\((?:guide|item|term|key):|(?:fluid|item|block)\.voltaic\.\w+|\{(?:picture|photo|chapters)', plain):
        bad.append(f'{n}: left over {left}')
    if t.count('<details>') != t.count('</details>'):
        bad.append(f'{n}: a fold is not closed')
for n in pages:
    if n not in linked and not n.startswith('_') and n != 'Home':
        bad.append(f'{n}: nothing leads to it')
print('\n'.join(bad) or f'{len(pages)} pages, {len(list((out / "images").iterdir()))} pictures, nothing wrong')
sys.exit(bool(bad))
