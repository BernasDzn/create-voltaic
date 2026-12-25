"""Textures for the materials of layered boards: the bonding sheet and the copper plating bath
(bucket and fluid). The boards themselves: art/tools/board/gen_board_items.py. Run from the repo root."""
import colorsys
from PIL import Image

T = 'mod/src/main/resources/assets/voltaic/textures/'


def load(n):
    return Image.open(T + n + '.png').convert('RGBA')


def recolour(im, f):
    out = im.copy()
    px = out.load()
    for y in range(im.height):
        for x in range(im.width):
            px[x, y] = f(px[x, y])
    return out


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


bonding_sheet().save(T + 'item/bonding_sheet.png')
recolour(load('item/etchant_bucket'), lambda p: to_blue(p, warm)).save(T + 'item/plating_bath_bucket.png')
for kind in ('still', 'flow'):
    recolour(load('block/fluid/etchant_' + kind), to_blue).save(T + 'block/fluid/plating_bath_' + kind + '.png')
