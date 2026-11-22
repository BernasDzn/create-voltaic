"""Textures for the layered-board materials, derived from the single-sided ones so the
style matches: double-sided laminate, multilayer blank, bonding sheet, and the copper
plating bath (bucket and fluid). Run from the repo root."""
import colorsys
from PIL import Image

T = 'mod/src/main/resources/assets/voltaic/textures/'


def load(n):
    return Image.open(T + n + '.png').convert('RGBA')


def is_olive(p):
    r, g, b, a = p
    return a > 0 and g >= r and g >= b and max(r, g, b) < 110


def is_copper(p):
    r, g, b, a = p
    return a > 0 and r > g > b and r > 120


def fr4(p):
    # glass-epoxy: a pale yellow-green, keeping the shading of the substrate it replaces
    r, g, b, a = p
    l = (r + g + b) / 3 / 90
    return (int(min(255, 84 + 60 * l)), int(min(255, 92 + 58 * l)), int(min(255, 34 + 22 * l)), a)


def recolour(im, f):
    out = im.copy()
    px = out.load()
    for y in range(im.height):
        for x in range(im.width):
            px[x, y] = f(px[x, y])
    return out


def laminate(stripes):
    im = recolour(load('item/blank_circuit_card'), lambda p: fr4(p) if is_olive(p) else p)
    px = im.load()
    # copper on the back shows along the bottom edge; inner layers as stripes above it
    bottom = max(y for y in range(16) for x in range(16) if px[x, y][3] > 0)
    for x in range(16):
        if px[x, bottom][3] > 0:
            px[x, bottom] = (196, 112, 58, 255)
    if stripes:
        # the inner copper shows as lines in the board's edges
        for y in range(16):
            row = [x for x in range(16) if px[x, y][3] > 0]
            if row and y % 3 == 1 and y < bottom - 3:
                for x in (row[0], row[-1]):
                    px[x, y] = (214, 128, 66, 255)
    return im


def bonding_sheet():
    im = load('item/acetate_film')
    px = im.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            l = (r + g + b) / 3 / 255
            if x + y > 17:  # copper foil laid over the lower corner
                px[x, y] = (int(150 + 90 * l), int(80 + 60 * l), int(40 + 30 * l), a)
            else:  # prepreg: glass cloth soaked in resin, amber
                px[x, y] = (int(150 + 80 * l), int(130 + 70 * l), int(60 + 40 * l), a)
    return im


def to_blue(p, only=None):
    r, g, b, a = p
    if a == 0 or (only and not only(p)):
        return p
    h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    r2, g2, b2 = colorsys.hls_to_rgb(0.58, min(0.85, l * 1.15 + 0.05), max(0.55, s))
    return (int(r2 * 255), int(g2 * 255), int(b2 * 255), a)


def warm(p):
    r, g, b, a = p
    return a > 0 and r > b + 25


laminate(0).save(T + 'item/double_sided_laminate.png')
laminate(2).save(T + 'item/multilayer_blank.png')
bonding_sheet().save(T + 'item/bonding_sheet.png')
recolour(load('item/etchant_bucket'), lambda p: to_blue(p, warm)).save(T + 'item/plating_bath_bucket.png')
for kind in ('still', 'flow'):
    recolour(load('block/fluid/etchant_' + kind), to_blue).save(T + 'block/fluid/plating_bath_' + kind + '.png')

# a layered board's stages that differ from the single-sided ones: the same artwork on
# FR-4 (the drilled panel before plating, and the inner core's own stages)
for src, dst in (('drilled_board', 'drilled_panel'), ('laminated_board', 'laminated_core'),
                 ('exposed_board', 'exposed_core'), ('developed_board', 'developed_core'),
                 ('etched_board', 'etched_core'), ('bare_board', 'inner_core')):
    recolour(load('item/' + src), lambda p: fr4(p) if is_olive(p) else p).save(T + 'item/' + dst + '.png')
