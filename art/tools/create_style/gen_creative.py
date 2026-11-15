#!/usr/bin/env python3
"""Creative test instruments: function generator (5 wave screens), DC / AC / three-phase supplies,
current source, electronic load, RF signal generator.

Creative tier look, like Create's creative motor: the case is Create's own creative casing
(referenced, never copied), a dark violet front panel painted from the casing's palette, a
recessed screen showing what the instrument does (lit, like a scope tube), brass bezel, and the
shared binding posts standing out of the front panel.

Wall-authored (Placement.SURFACE): back at z 16 against the wall, front panel facing north.
Case x 1-15, y 1-15, z 6-16. Posts stand out of the panel (z 5.5) to z 3.75 at y 4; the cap's
outer centre is the terminal anchor (CreativeSourceBlock.terminalAnchor).

Run from the repo root:  python3 art/tools/create_style/gen_creative.py
"""
import json, math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from style import *  # noqa: F401,F403
from style import ORIG, ASSETS, FACES, canvas, put, save, rgb  # noqa: F401

# palette sampled from Create's creative casing / creative motor
VIOLET = ['#9f5d9f', '#5d3569', '#44284f', '#321b3c', '#1e1b2f']
PINK = ['#ce57c7', '#b33aa9', '#870f7d']
SCREEN_BG = ['#0e1a16', '#13241e', '#1c3a30']
TRACE = '#f7cb6c'      # the oscilloscope's CH1 amber
TRACE_DIM = '#9a7a3c'
PHASES = ['#ff5a4a', '#f2d226', '#e8e8e8']
YELLOW = ['#f7e15a', '#d9b92a', '#8f7414']
WHITE = ['#f4f4f4', '#d6d6d6', '#8e8e8e']

BLOCKSTATES = os.path.join(ASSETS, 'blockstates')
ITEM_MODELS = os.path.join(ASSETS, 'models/item')
LOOT = os.path.abspath(os.path.join(ASSETS, '../../data/voltaic/loot_table/blocks'))
DISPLAY_FROM = os.path.join(ORIG, 'ammeter.json')


# ---------------------------------------------------------------- textures
def tex_panel():
    """Front panel: dark violet, 1 px light top-left edge and dark bottom-right, faint brushed rows."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = VIOLET[2] if y % 4 else VIOLET[3]
            if (x * 7 + y * 3) % 13 == 0:
                c = VIOLET[3]
            if x == 0 or y == 0:
                c = VIOLET[1]
            if x == 15 or y == 15:
                c = VIOLET[4]
            put(im, x, y, c)
    return im


def tex_terminal_phase():
    """Extra cap colours for the three-phase supply: x 0-3 yellow (L2), x 4-7 white (L3)."""
    im = canvas()
    for y in range(16):
        for x in range(8):
            pal = YELLOW if x < 4 else WHITE
            c = pal[0] if y < 4 else pal[1]
            if x % 4 == 3:
                c = pal[2]
            put(im, x, y, c)
    return im


def screen_base():
    """Screen tube: the content sits in rows 3-12 (mapped onto the 9 x 4.5 px glass)."""
    im = canvas()
    for y in range(16):
        for x in range(16):
            c = SCREEN_BG[0]
            if y in (7, 8) or x in (4, 8, 12):
                c = SCREEN_BG[1]          # graticule
            put(im, x, y, c)
    return im


def plot(im, f, color=TRACE, y0=4, y1=11):
    """Draws f(u) for u in [0, 1) across the 16 columns, -1 at y1 and +1 at y0, joining columns."""
    prev = None
    for x in range(16):
        ys = []
        for k in range(4):
            u = (x + k / 4) / 16
            v = f(u)
            ys.append(round(y1 - (v + 1) / 2 * (y1 - y0)))
        lo, hi = min(ys), max(ys)
        if prev is not None:
            lo, hi = min(lo, prev), max(hi, prev)
        for y in range(lo, hi + 1):
            put(im, x, y, color)
        prev = ys[-1]
    return im


def frac(u):
    return u - math.floor(u)


WAVES = {
    'sine': lambda u: math.sin(2 * math.pi * 1.5 * u),
    'square': lambda u: 1 if frac(1.5 * u + 0.1) < 0.5 else -1,
    'triangle': lambda u: 1 - 4 * abs(frac(1.5 * u + 0.25) - 0.5),
    'sawtooth': lambda u: 2 * frac(1.5 * u + 0.5) - 1,
    'pulse': lambda u: 1 if frac(1.5 * u + 0.1) < 0.2 else -1,
}


def screen_wave(name):
    return plot(screen_base(), WAVES[name])


def screen_dc():
    im = screen_base()
    for x in range(2, 14):
        put(im, x, 6, TRACE)                       # the DC symbol: a line...
        if x % 3 != 1:
            put(im, x, 9, TRACE)                   # ...over a dashed one
    return im


def screen_ac():
    return plot(screen_base(), lambda u: math.sin(2 * math.pi * u))


def screen_three_phase():
    """Three small sines stacked, each a third of a cycle behind the one above: L1, L2, L3."""
    im = screen_base()
    for k in range(3):
        y0 = 3 + 3 * k
        plot(im, lambda u, k=k: math.sin(2 * math.pi * (1.5 * u - k / 3)), PHASES[k], y0, y0 + 2)
    return im


def screen_current():
    """The current-source symbol: a circle with an arrow through it, pointing right (out of +)."""
    im = screen_base()
    cx, cy, r = 7.5, 7.5, 3.6
    for a in range(0, 360, 8):
        put(im, round(cx + r * math.cos(math.radians(a))), round(cy + r * math.sin(math.radians(a))), TRACE)
    for x in range(5, 11):
        put(im, x, 7, TRACE)
    for d in (1, 2):
        put(im, 10 - d, 7 - d, TRACE)
        put(im, 10 - d, 7 + d, TRACE)
    for x in (0, 1, 14, 15):
        put(im, x, 7, TRACE_DIM)
    return im


def screen_load():
    """A resistor zigzag between two leads."""
    im = screen_base()
    pts = [(0, 8), (3, 8), (4, 6), (6, 10), (8, 6), (10, 10), (12, 6), (13, 8), (15, 8)]
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        n = max(abs(x1 - x0), abs(y1 - y0)) * 2
        for i in range(n + 1):
            put(im, round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), TRACE)
    return im


def screen_rf():
    """An AM'd carrier: dense cycles inside a slow envelope."""
    im = screen_base()
    for x in range(16):
        env = 0.55 + 0.4 * math.sin(2 * math.pi * x / 16)
        top, bot = round(7.5 - env * 4), round(7.5 + env * 4)
        for y in range(top, bot + 1):
            put(im, x, y, TRACE if x % 2 == 0 else TRACE_DIM)
    return im


SCREENS = {f'creative_screen_{w}': (lambda w=w: screen_wave(w)) for w in WAVES}
SCREENS.update({
    'creative_screen_dc': screen_dc,
    'creative_screen_ac': screen_ac,
    'creative_screen_three_phase': screen_three_phase,
    'creative_screen_current': screen_current,
    'creative_screen_load': screen_load,
    'creative_screen_rf': screen_rf,
})


def write_textures():
    save(tex_panel(), 'creative_panel')
    save(tex_terminal_phase(), 'creative_terminal')
    for name, fn in SCREENS.items():
        save(fn(), name)


# ---------------------------------------------------------------- model
LIT = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}
POST_Y = 4
PANEL_Z = 5.5
TIP_Z = 3.75


def front_post(m, x, y, cap_tex, cap_uv, label):
    """A binding post standing out of the front panel towards -z; returns the anchor (cap's outer centre)."""
    m.box(f'post_{label}_stem', (x - 1, y - 1, TIP_Z + 0.75), (x + 1, y + 1, PANEL_Z), 'terminal',
          faces=('east', 'west', 'up', 'down'), uv={fc: [0, 0, 2, 1] for fc in FACES})
    m.box(f'post_{label}_cap', (x - 1.25, y - 1.25, TIP_Z), (x + 1.25, y + 1.25, TIP_Z + 0.75), cap_tex,
          uv={fc: cap_uv for fc in FACES})
    return (x, y, TIP_Z)


PLUS = ('terminal', [8, 0, 10, 2])
MINUS = ('terminal', [12, 0, 14, 2])
L2 = ('phase', [0, 0, 2, 2])
L3 = ('phase', [4, 0, 6, 2])


def instrument(name, screen, posts, knob=True):
    """posts: [(x, (texture, uv), label)], left to right as seen from the front."""
    m = Model(name, {
        'casing': 'create:block/creative_casing',
        'brass': 'create:block/brass_block',
        'panel': 'voltaic:block/style/creative_panel',
        'screen': f'voltaic:block/style/{screen}',
        'bakelite': 'voltaic:block/style/bakelite',
        'terminal': 'voltaic:block/style/terminal',
        'phase': 'voltaic:block/style/creative_terminal',
    }, 'create:block/creative_casing')
    # the case: creative casing, its frame showing on every face like Create's casings
    m.box('case', (1, 1, 6), (15, 15, 16), 'casing', cull=('south',),
          uv={'north': [0, 0, 16, 16], 'south': [0, 0, 16, 16], 'east': [0, 0, 16, 16], 'west': [0, 0, 16, 16],
              'up': [0, 0, 16, 16], 'down': [0, 0, 16, 16]})
    m.box('panel', (2.5, 2.5, PANEL_Z), (13.5, 13.5, 6), 'panel', faces=('north', 'east', 'west', 'up', 'down'))
    # recessed lit screen in a brass bezel
    el = m.box('screen', (3.5, 8, 5.0), (12.5, 12.5, PANEL_Z), {'north': 'screen', 'south': None, 'east': None,
                                                                 'west': None, 'up': None, 'down': None},
               uv={'north': [0, 3, 16, 13]})
    el['faces']['north']['neoforge_data'] = dict(LIT)
    for nm, f, t in (('bezel_t', (3, 12.5, 4.75), (13, 13, PANEL_Z)), ('bezel_b', (3, 7.5, 4.75), (13, 8, PANEL_Z)),
                     ('bezel_l', (12.5, 8, 4.75), (13, 12.5, PANEL_Z)),
                     ('bezel_r', (3, 8, 4.75), (3.5, 12.5, PANEL_Z))):
        m.box(nm, f, t, 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    if knob:
        m.box('knob', (7, 3, 4.5), (9, 5, PANEL_Z), 'bakelite', faces=('north', 'east', 'west', 'up', 'down'))
        m.box('knob_mark', (7.75, 4.25, 4.4), (8.25, 5, 4.5), 'brass', faces=('north', 'east', 'west', 'up', 'down'))
    anchors = []
    for x, (tex, uv), label in posts:
        anchors.append(front_post(m, x, POST_Y, tex, uv, label))
    m.write(DISPLAY_FROM)
    return anchors


def child(name, parent, screen):
    with open(os.path.join(ORIG, name + '.json'), 'w') as fh:
        json.dump({'credit': 'Create: Voltaic, generated by art/tools/create_style/gen_creative.py',
                   'parent': f'voltaic:block/{parent}',
                   'textures': {'screen': f'voltaic:block/style/{screen}'}}, fh, indent=2)


# ---------------------------------------------------------------- blockstates, items, loot
FACE_X = {'wall': 0, 'floor': 270, 'ceiling': 90}
FACING_Y = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def variant(model, face, facing):
    v = {'model': f'voltaic:block/{model}'}
    if FACE_X[face]:
        v['x'] = FACE_X[face]
    if FACING_Y[facing]:
        v['y'] = FACING_Y[facing]
    return v


def blockstate(name, wave_models=None):
    variants = {}
    for face in FACE_X:
        for facing in FACING_Y:
            if wave_models:
                for i, model in enumerate(wave_models):
                    variants[f'face={face},facing={facing},wave={i}'] = variant(model, face, facing)
            else:
                variants[f'face={face},facing={facing}'] = variant(name, face, facing)
    with open(os.path.join(BLOCKSTATES, name + '.json'), 'w') as fh:
        json.dump({'variants': variants}, fh, indent=2)
    with open(os.path.join(ITEM_MODELS, name + '.json'), 'w') as fh:
        json.dump({'parent': f'voltaic:block/{name}'}, fh, indent=2)
    loot = {'type': 'minecraft:block', 'pools': [{'rolls': 1.0, 'bonus_rolls': 0.0, 'entries': [
        {'type': 'minecraft:item', 'name': f'voltaic:{name}'}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
        'random_sequence': f'voltaic:blocks/{name}'}
    with open(os.path.join(LOOT, name + '.json'), 'w') as fh:
        json.dump(loot, fh, indent=2)


TWO = [(4, PLUS, '+'), (12, MINUS, '-')]
# read left to right from the front: L1, L2, L3, N (model x runs right to left seen from the front)
THREE = [(12.5, PLUS, 'l1'), (9.5, L2, 'l2'), (6.5, L3, 'l3'), (3.5, MINUS, 'n')]


def main():
    write_textures()
    anchors = {}
    fg = 'creative_function_generator'
    anchors[fg] = instrument(fg, 'creative_screen_sine', TWO)
    wave_models = [fg]
    for w in ('square', 'triangle', 'sawtooth', 'pulse'):
        child(f'{fg}_{w}', fg, f'creative_screen_{w}')
        wave_models.append(f'{fg}_{w}')
    blockstate(fg, wave_models)
    for name, screen, posts, knob in (
            ('creative_dc_source', 'creative_screen_dc', TWO, True),
            ('creative_ac_source', 'creative_screen_ac', TWO, True),
            ('creative_three_phase_source', 'creative_screen_three_phase', THREE, False),
            ('creative_current_source', 'creative_screen_current', TWO, True),
            ('creative_electronic_load', 'creative_screen_load', TWO, True),
            ('creative_rf_generator', 'creative_screen_rf', TWO, True)):
        anchors[name] = instrument(name, screen, posts, knob)
        blockstate(name)
    for k, v in anchors.items():
        print(k, v)


if __name__ == '__main__':
    main()
