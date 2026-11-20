"""Create-style item outlines.

Create's item icons have no flat black ink line: each edge is a darker shade of the material it bounds
(a brass part gets a dark brass edge, glass a slate-blue one). Voltaic's first item icons were drawn with
a uniform near-black outline, which reads as a different mod in the inventory. `create_outline` repaints
every texel of the given ink colours with a darkened shade of the neighbouring material.

Generators call it from their outline() helpers; it can also fix finished PNGs in place:
    python3 art/tools/create_style/item_outline.py path/to/item.png ...
It is idempotent: once recoloured, a texture has no ink texels left.
"""
import colorsys
import sys
from collections import Counter

from PIL import Image

# The flat ink colours the older generators used (gen_pcb, gen_pcb_items, gen_pcb_b).
INKS = {(20, 16, 8), (27, 28, 30), (20, 18, 16)}


def edge_shade(rgb):
    """The dark edge Create would give a material of this colour: same hue, a little more saturated."""
    h, l, s = colorsys.rgb_to_hls(*(v / 255 for v in rgb))
    l2 = max(0.10, min(0.27, l * 0.45))
    # Near-greys (porcelain, tin, white paper) keep a neutral, slightly warm edge rather than a tinted one.
    s2 = min(1.0, s * 1.1 + 0.04) if s > 0.2 else min(0.12, s)
    if s <= 0.2 and l > 0.6:
        h = 0.08
    r, g, b = colorsys.hls_to_rgb(h, l2, s2)
    return round(r * 255), round(g * 255), round(b * 255)


def create_outline(im, inks=INKS):
    """Recolour the ink texels of an RGBA image in place and return it."""
    inks = {tuple(c[:3]) for c in inks}
    w, h = im.size
    src = im.copy().load()
    dst = im.load()

    def ink(c):
        return c[3] and c[:3] in inks

    for y in range(h):
        for x in range(w):
            c = src[x, y]
            if not ink(c):
                continue
            votes = Counter()
            for rad in (1, 2, 3):
                for dy in range(-rad, rad + 1):
                    for dx in range(-rad, rad + 1):
                        if max(abs(dx), abs(dy)) != rad:
                            continue
                        xx, yy = x + dx, y + dy
                        if 0 <= xx < w and 0 <= yy < h:
                            n = src[xx, yy]
                            if n[3] >= 128 and not ink(n):
                                votes[n[:3]] += 2 if dx == 0 or dy == 0 else 1
                if votes:
                    break
            if not votes:
                dst[x, y] = (38, 33, 30, c[3])
                continue
            # The edge belongs to the body, not to a highlight on it: favour the darker, commoner neighbour.
            body = max(votes, key=lambda k: votes[k] * (1.25 - sum(k) / 765) ** 2)
            dst[x, y] = edge_shade(body) + (c[3],)
    return im


if __name__ == "__main__":
    for path in sys.argv[1:]:
        img = Image.open(path).convert("RGBA")
        create_outline(img).save(path)


def rim(im, light_edges=True):
    """Create's way of edging a freshly painted icon: every texel on the silhouette becomes a darker shade of
    itself, and (optionally) the texel just inside a top or left edge is lifted a little, as Create's icons
    are lit from the top left. Call it after painting the fills."""
    w, h = im.size
    src = im.copy().load()
    dst = im.load()

    def clear(x, y):
        return not (0 <= x < w and 0 <= y < h) or src[x, y][3] == 0

    for y in range(h):
        for x in range(w):
            c = src[x, y]
            if not c[3]:
                continue
            if any(clear(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                dst[x, y] = edge_shade(c[:3]) + (c[3],)
            elif light_edges and (clear(x, y - 2) or clear(x - 2, y)) and not (clear(x + 2, y) or clear(x, y + 2)):
                r, g, b = c[:3]
                dst[x, y] = (min(255, r + 18), min(255, g + 18), min(255, b + 14), c[3])
    return im
