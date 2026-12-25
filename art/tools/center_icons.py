#!/usr/bin/env python3
"""Centers the inventory icons: draws every item of the mod in its slot the way the game does,
measures where the picture lands, and writes the `gui` translation that puts it in the middle.

Run it last, after any generator has written its models (and after defight.py):

    python3 art/tools/center_icons.py                   # every item of the mod
    python3 art/tools/center_icons.py --check           # only say which are off (exit 1 if any)
    python3 art/tools/center_icons.py dynamo relay      # these items only
    python3 art/tools/center_icons.py --check --sheet icons.png   # and draw them all, with guides

Of a 3D icon it touches nothing but `display.gui` in models/item: the rotation stays, and so does
the size, unless the icon is larger than ROOM and would spill over the slot's edge; then it shrinks
to fit. A model's shape, its textures and how it looks in the hand or in the world stay as they are.
A flat icon (a 16x16 sprite) that is off is moved by whole pixels within its picture.

The textures of Create and Minecraft count as solid here, as the ones these models use are. For
the sheet, REFERENCE names a folder with their unpacked `assets/` so they show; without it they
are plain grey.
"""
import glob
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from defight import FACES, turned  # noqa: E402

SLOT = 16  # px of a slot, which is also the unit of a `gui` translation
ROOM = 16.0  # px an icon may span before it is shrunk to fit
OFF = 0.25  # px from the middle that still counts as centered
FLAT_OFF = 0.5  # px for a sprite: an odd width can't be split evenly
FINE = 16  # points measured along each px
MARGIN = 8  # px drawn around the slot, to see what spills over

ASSETS = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)),
                                       '../../mod/src/main/resources/assets'))
ITEMS = os.path.join(ASSETS, 'voltaic/models/item')
REFERENCE = os.environ.get('REFERENCE', '')

# what every block inherits from minecraft:block/block
BLOCK_GUI = {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]}


def find(name, folder, ending):
    """The file of a resource like voltaic:block/relay, or None if we don't have it."""
    space, _, path = name.rpartition(':')
    for root in (ASSETS, os.path.join(REFERENCE, 'assets') if REFERENCE else None):
        file = root and os.path.join(root, space or 'minecraft', folder, path + ending)
        if file and os.path.exists(file):
            return file
    return None


def resolve(name):
    """A model with everything it inherits: elements, textures, gui display, and whether it is flat."""
    out = {'textures': {}, 'elements': None, 'gui': None, 'flat': False, 'bucket': False}
    while name:
        plain = name.split(':')[-1]
        if plain in ('item/generated', 'item/handheld'):
            out['flat'] = True
            break
        if plain == 'block/block':
            out['gui'] = out['gui'] or BLOCK_GUI
            break
        if name == 'neoforge:item/bucket':
            out['bucket'] = True  # the game's own bucket
            break
        file = find(name, 'models', '.json')
        if not file:
            raise SystemExit(f'no model {name}')
        with open(file) as fh:
            model = json.load(fh)
        for key, value in model.get('textures', {}).items():
            out['textures'].setdefault(key, value)
        if out['elements'] is None:
            out['elements'] = model.get('elements')
        out['gui'] = out['gui'] or model.get('display', {}).get('gui')
        name = model.get('parent')
    return out


PICTURES = {}


def picture(name):
    """A texture's pixels (the first frame), or solid grey for one we don't have."""
    if name not in PICTURES:
        file = find(name, 'textures', '.png')
        if file:
            im = Image.open(file).convert('RGBA')
            if os.path.exists(file + '.mcmeta'):
                im = im.crop((0, 0, im.width, im.width))
            PICTURES[name] = np.asarray(im)
        else:
            PICTURES[name] = np.full((1, 1, 4), (150, 150, 150, 255), np.uint8)
    return PICTURES[name]


def texture(model, ref):
    for _ in range(10):
        if not ref.startswith('#'):
            return picture(ref)
        ref = model['textures'].get(ref[1:], 'missing')
    raise SystemExit(f'texture {ref} goes round in circles')


def turn(degrees):
    """Minecraft's display rotation: about x, then y, then z, each about the turned axes."""
    x, y, z = (math.radians(a) for a in degrees)
    rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return rx @ ry @ rz


def default_uv(element, side):
    (x0, y0, z0), (x1, y1, z1) = element['from'], element['to']
    return {'down': [x0, 16 - z1, x1, 16 - z0], 'up': [x0, z0, x1, z1],
            'north': [16 - x1, 16 - y1, 16 - x0, 16 - y0], 'south': [x0, 16 - y1, x1, 16 - y0],
            'west': [z0, 16 - y1, z1, 16 - y0], 'east': [16 - z1, 16 - y1, 16 - z0, 16 - y0]}[side]


def quads(model, gui):
    """Each face that looks at the player: its corners in slot px (y up, 0 in the middle), depth and all."""
    r = turn(gui.get('rotation', (0, 0, 0)))
    scale = np.array(gui.get('scale', (1, 1, 1)), float)
    shift = np.array(gui.get('translation', (0, 0, 0)), float)
    for element in model['elements']:
        ends = element['from'], element['to']
        for side, face in element.get('faces', {}).items():
            normal, corners = FACES[side]
            points = np.array([turned(element, tuple(ends[c[a]][a] for a in range(3))) for c in corners], float)
            points = (points - 8) * scale @ r.T + shift
            across, down = points[3] - points[0], points[1] - points[0]
            facing = np.cross(down, across)
            if facing[2] <= 1e-6:
                continue  # seen from behind, or edge-on
            uv = face.get('uv') or default_uv(element, side)
            k = face.get('rotation', 0) // 90
            uvs = np.array([(uv[0], uv[1]), (uv[0], uv[3]), (uv[2], uv[3]), (uv[2], uv[1])], float)
            uvs = np.roll(uvs, -k, axis=0)
            n = r @ np.array(turned(element, normal, True))
            yield points, uvs, face['texture'], (1.0 if element.get('shade') is False else light(n))


def light(n):
    """Roughly how the inventory lights a side: from the top left, with some from the right."""
    a, b = np.array([-.45, .85, .55]), np.array([.55, .45, .7])
    a, b = a / np.linalg.norm(a), b / np.linalg.norm(b)
    return min(1.0, .42 + .5 * max(0, n @ a) + .3 * max(0, n @ b))


def draw(model, gui, fine):
    """The icon, `fine` points to the px, with MARGIN px around the slot."""
    size = (SLOT + 2 * MARGIN) * fine
    half = size / 2
    out = np.zeros((size, size, 4), np.uint8)
    depth = np.full((size, size), -1e9)
    for p, uvs, ref, bright in quads(model, gui):
        tex = texture(model, ref)
        x, y = half + p[:, 0] * fine, half - p[:, 1] * fine
        x0, x1 = max(0, math.floor(x.min())), min(size, math.ceil(x.max()) + 1)
        y0, y1 = max(0, math.floor(y.min())), min(size, math.ceil(y.max()) + 1)
        if x0 >= x1 or y0 >= y1:
            continue
        ax, ay, bx, by = x[3] - x[0], y[3] - y[0], x[1] - x[0], y[1] - y[0]
        det = ax * by - ay * bx
        gx, gy = np.meshgrid(np.arange(x0, x1) + .5 - x[0], np.arange(y0, y1) + .5 - y[0])
        s, t = (gx * by - gy * bx) / det, (gy * ax - gx * ay) / det
        z = p[0, 2] + s * (p[3, 2] - p[0, 2]) + t * (p[1, 2] - p[0, 2])
        uv = uvs[0] + s[..., None] * (uvs[3] - uvs[0]) + t[..., None] * (uvs[1] - uvs[0])
        h, w = tex.shape[:2]
        colour = tex[np.clip((uv[..., 1] * h / 16).astype(int), 0, h - 1),
                     np.clip((uv[..., 0] * w / 16).astype(int), 0, w - 1)]
        hit = (s >= 0) & (s < 1) & (t >= 0) & (t < 1) & (z > depth[y0:y1, x0:x1]) & (colour[..., 3] > 25)
        depth[y0:y1, x0:x1][hit] = z[hit]
        shaded = colour.copy()
        shaded[..., :3] = (colour[..., :3] * bright).astype(np.uint8)
        shaded[..., 3] = 255
        out[y0:y1, x0:x1][hit] = shaded[hit]
    return out


def flat(model, fine):
    layers = [picture(model['textures'][k]) for k in sorted(model['textures']) if k.startswith('layer')]
    side = layers[0].shape[0]
    im = Image.new('RGBA', (side, side))
    for layer in layers:
        im.alpha_composite(Image.fromarray(layer))
    out = Image.new('RGBA', ((SLOT + 2 * MARGIN) * fine,) * 2)
    out.paste(im.resize((SLOT * fine,) * 2, Image.NEAREST), (MARGIN * fine,) * 2)
    return np.asarray(out)


def bounds(drawn, fine):
    """The box the picture fills: left, right, bottom, top in px from the slot's middle."""
    half = drawn.shape[0] / 2
    ys, xs = np.where(drawn[..., 3] > 0)
    return ((xs.min() - half) / fine, (xs.max() + 1 - half) / fine,
            (half - ys.max() - 1) / fine, (half - ys.min()) / fine)


def measure(model, gui):
    """bounds() of a 3D icon, however far out of the slot it lies."""
    corners = np.concatenate([q[0] for q in quads(model, gui)])
    middle = (corners.min(0) + corners.max(0)) / 2
    span = max(np.ptp(corners[:, 0]), np.ptp(corners[:, 1]))
    small = min(1.0, (SLOT + 2 * MARGIN - 1) / span)
    moved = dict(gui, translation=[(t - m) * small for t, m in zip(gui.get('translation', (0, 0, 0)), middle)],
                 scale=[s * small for s in gui.get('scale', (1, 1, 1))])
    box = bounds(draw(model, moved, FINE), FINE)
    return tuple(b / small + middle[i // 2] for i, b in enumerate(box))


def centered(model, gui):
    """The gui display with its icon in the middle of the slot, and no larger than it."""
    gui = {'rotation': gui.get('rotation', [0, 0, 0]), 'translation': gui.get('translation', [0, 0, 0]),
           'scale': gui.get('scale', [1, 1, 1])}
    left, right, bottom, top = measure(model, gui)
    span = max(right - left, top - bottom)
    if span > ROOM + .05:
        fit = ROOM / span
        gui['scale'] = [round(s * fit, 4) for s in gui['scale']]
        gui['translation'] = [t * fit for t in gui['translation']]
        left, right, bottom, top = measure(model, gui)
    x, y, z = gui['translation']
    gui['translation'] = [round(x - (left + right) / 2, 2) + 0., round(y - (bottom + top) / 2, 2) + 0., round(z, 4)]
    return gui


def write(path, gui):
    with open(path) as fh:
        text = fh.read()
    model = json.loads(text)
    model.setdefault('display', {})['gui'] = gui
    indent = 1 if '\n "' in text else 2
    with open(path, 'w') as fh:
        fh.write(json.dumps(model, indent=indent) + ('\n' if text.endswith('\n') else ''))


def shift(model, x, y):
    """Moves a sprite's picture (every layer of it) by whole pixels, x to the right and y up."""
    for key, name in model['textures'].items():
        file = find(name, 'textures', '.png')
        if not key.startswith('layer') or not file.startswith(ASSETS):
            continue
        with Image.open(file) as im:
            old = im.convert('RGBA')
        new = Image.new('RGBA', old.size)
        new.paste(old, (x, -y))
        new.save(file)
        PICTURES.pop(name, None)


def sheet(icons, path, scale=6, columns=14):
    """All the icons in slots, with the slot's middle marked."""
    cell = (SLOT + 6) * scale
    rows = math.ceil(len(icons) / columns)
    out = Image.new('RGB', (columns * cell, rows * (cell + 14)), (198, 198, 198))
    pen = ImageDraw.Draw(out)
    for i, (name, drawn, off) in enumerate(icons):
        x, y = i % columns * cell + 3 * scale, i // columns * (cell + 14) + 3 * scale
        end = SLOT * scale
        pen.rectangle((x - 1, y - 1, x + end, y + end), fill=(139, 139, 139), outline=(85, 85, 85))
        im = Image.fromarray(drawn)
        out.paste(im, (x - MARGIN * scale, y - MARGIN * scale), im)
        pen.line((x + end // 2, y, x + end // 2, y + end), fill=(90, 200, 255))
        pen.line((x, y + end // 2, x + end, y + end // 2), fill=(90, 200, 255))
        pen.text((x - 2 * scale, y + end + 2), name[:20], fill=(170, 0, 0) if off else (40, 40, 40))
    out.save(path)


def main(args):
    check = '--check' in args
    draws = args.pop(args.index('--sheet') + 1) if '--sheet' in args else None
    names = [a for a in args if not a.startswith('--')] \
        or sorted(os.path.basename(f)[:-5] for f in glob.glob(os.path.join(ITEMS, '*.json')))
    bad, icons = 0, []
    for name in names:
        model = resolve(f'voltaic:item/{name}')
        if model['bucket']:
            continue
        if model['flat']:
            left, right, bottom, top = bounds(flat(model, 4), 4)
            allowed, gui = FLAT_OFF, None
        else:
            gui = model['gui'] or {}
            left, right, bottom, top = measure(model, gui)
            allowed = OFF
        x, y = (left + right) / 2, (bottom + top) / 2
        big = not model['flat'] and max(right - left, top - bottom) > ROOM + .05
        off = max(abs(x), abs(y)) > allowed or big
        if off:
            print(f'{name}: {x:+.2f} right, {y:+.2f} up, {right - left:.1f} x {top - bottom:.1f} px'
                  + (', spills over the slot' if big else '')
                  + ('' if check else ' -> centered'))
            if not check:
                if model['flat']:
                    shift(model, math.trunc(-x), math.trunc(-y))
                else:
                    gui = centered(model, gui)
                    write(os.path.join(ITEMS, name + '.json'), gui)
                off = False
            bad += off
        if draws:
            icons.append((name, flat(model, 6) if model['flat'] else draw(model, gui, 6), off))
    if draws:
        sheet(icons, draws)
    print(f'{len(names)} icons, {bad} off')
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
