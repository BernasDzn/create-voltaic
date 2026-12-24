#!/usr/bin/env python3
"""Draws the README's version badges from gradle.properties, and commits them to the `badges` branch.

    .github/badges.py <out_dir> <label of the newest build>      (only draws)

The repository can be private, so badge services can't read its releases: the workflow draws these itself after
each release. The build status badge is GitHub's own.
"""
import os
import sys
from xml.sax.saxutils import escape

out, newest = sys.argv[1:3]
props = dict(line.strip().split('=', 1) for line in open('gradle.properties') if '=' in line and not line.startswith('#'))
create = props['create_version'].split('-')[0]
BADGES = {
    'newest': ('newest build', newest, '#c4502f'),
    'minecraft': ('Minecraft', props['minecraft_version'], '#4c8a34'),
    'neoforge': ('NeoForge', '.'.join(props['neo_version'].split('.')[:2]) + '.x', '#b5632b'),
    'create': ('Create', create + '+', '#a07c2c'),
    'license': ('license', 'GPL-3.0', '#3572a5'),
}
NARROW, WIDE = set("ijlt.,:;'|!()[] I-/f"), set('mwMWGOQCDN@')


def width(s):
    return round(sum(4.2 if c in NARROW else 9.2 if c in WIDE else 6.9 for c in s))


os.makedirs(out, exist_ok=True)
for name, (left, right, colour) in BADGES.items():
    a, b = width(left), width(right)
    wa, wb = a + 12, b + 12
    label = escape(f'{left}: {right}')
    text = ''.join(
        f'<text x="{x}" y="{y}" fill="{f}" textLength="{t}">{escape(s)}</text>'
        for s, x, t in ((left, wa / 2, a), (right, wa + wb / 2, b)) for y, f in ((15, '#0006'), (14, '#fff')))
    with open(os.path.join(out, name + '.svg'), 'w', encoding='utf-8') as f:
        f.write(f'<svg xmlns="http://www.w3.org/2000/svg" width="{wa + wb}" height="20" role="img" aria-label="{label}">'
                f'<title>{label}</title><clipPath id="r"><rect width="{wa + wb}" height="20" rx="3"/></clipPath>'
                f'<g clip-path="url(#r)"><rect width="{wa}" height="20" fill="#444d56"/>'
                f'<rect x="{wa}" width="{wb}" height="20" fill="{colour}"/></g>'
                f'<g text-anchor="middle" font-family="Verdana,Geneva,DejaVu Sans,sans-serif" font-size="11">{text}</g></svg>\n')
