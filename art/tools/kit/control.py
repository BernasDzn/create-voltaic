#!/usr/bin/env python3
"""The grid control room: outstation, control cabinet and mimic board.

The outstation's arm is a part of its own, one for each side its machine can be on. The mimic board's face is bare: the game
draws the network on it (client/control/MimicBoardRenderer), 8 pixels behind the front of its block."""
from inverter import mark, none
from shapes import *

LAMPS = {'off': None, 'lonely': ('#ffe2a0', '#f0a030'), 'running': ('#c8ffb0', '#3fc25a'), 'alarm': ('#ffb090', '#e8402c')}


@skin
def relays(c):
    """Rows of small relays behind glass, painted at two texels a pixel: coils in their yokes, contacts under them."""
    c.rect(0, 0, c.w, c.h, BAKELITE, 0.9)
    for y in range(0, c.h, 4):
        for x in range(0, c.w, 4):
            for i in range(3):
                c.set(x + i, y, ZINC, 5.2 if i == 0 else 4.2)
                c.set(x + i, y + 1, WIRE, 5.6 - i)
                c.set(x + i, y + 2, WIRE, 4.4 - i)


@skin
def dial(c):
    """The face of a small instrument at two texels a pixel: marks along the top, a needle."""
    c.rect(0, 0, c.w, c.h, PAPER, 6.2)
    for x in range(c.w):
        c.set(x, 0, PAPER, 3 if x % 2 else 1.6)
    for i in range(c.h - 1):
        c.set(c.w // 2 + 1 - i // 2, c.h - 1 - i, RED, 3.6)


@skin
def tiles(c):
    """Dark enamel in small tiles."""
    for y in range(c.h):
        for x in range(c.w):
            t = 2.0 + 0.22 * ((x // 8 + y // 8) % 2)
            if x % 8 == 7 or y % 8 == 7:
                t = 1.1
            elif x % 8 == 0 and y % 8 == 0:
                t += 0.5
            c.set(x, y, SLATE, t)


SLATE = STEEL


def outstation():
    m = Machine('outstation')
    m.particle = 'create:block/brass_casing'
    for lit in (False, True):
        b = m.model('outstation/box' + ('_lit' if lit else ''), like='outstation/box')
        b.box((4, 3, 15), (12, 12, 16), block(IRON, base=3.4))
        b.box((3, 2, 11), (13, 13, 15), {'*': block(STEEL), 'ew': plate(STEEL) + rivets(1), 'up': plate(STEEL), 'down': plate(STEEL)})
        # its lid: brass round a window with the relays behind it, an instrument and the lamp
        b.box((3, 2, 10), (13, 13, 11), {'*': block(BRASS), 'north': plate(BRASS, base=4.8)})
        b.ring((4, 6, 9), (12, 12, 10), (5, 7, 11, 11), {'*': block(BRASS), 'north': block(BRASS, base=5.2)}, corners=0)
        b.box((5, 7, 9.9), (11, 11, 10), {'north': relays()}, solid=False, density=2)
        b.box((4, 3, 9.5), (8, 5, 10), {'*': block(BAKELITE), 'north': dial()}, density=2)
        b.box((10, 3, 9.25), (12, 5, 10), {'*': glow('#ffe2a0', '#f0a030') if lit else lens(AMBER, base=2.6)}, solid=False, light=11 if lit else 0)
        for x in (10.5, 5.5):
            b.terminal(x, 15, 12.5, '0', size=2, base=0)
        b.terminal(8, 0, 12.5, '0', 'down', size=2, base=0, collar=BAKELITE)
    pipe = {'*': turned(BRASS, 'h'), 'ew': block(BRASS)}
    flange = plate(BRASS, base=4.8)
    a = m.model('outstation/arm_left')
    a.box((13, 6, 12), (14, 10, 15), {'*': block(BRASS), 'ns': flange}), a.box((14, 7, 12.5), (17, 9, 14.5), pipe)
    a = m.model('outstation/arm_right')
    a.box((2, 6, 12), (3, 10, 15), {'*': block(BRASS), 'ns': flange}), a.box((-1, 7, 12.5), (2, 9, 14.5), pipe)
    up = {'*': turned(BRASS, 'v'), 'ends': block(BRASS)}
    a = m.model('outstation/arm_up')
    a.box((7, 13, 14), (9, 17, 16), up)
    a = m.model('outstation/arm_down')
    a.box((10, -1, 13), (12, 2, 15), up)
    a = m.model('outstation/arm_back')
    a.box((5, 4, 15.5), (11, 11, 17), block(BRASS, base=4))
    item = m.model('outstation/item', like='outstation/box')
    item.boxes = list(m.models[0].boxes)
    m.save()


def control_cabinet():
    m = Machine('control_cabinet')
    m.particle = 'create:block/brass_casing'
    for lamp in LAMPS:
        b = m.model('control_cabinet' + ('' if lamp == 'off' else '_' + lamp), like='control_cabinet')
        b.box((0, 0, 5), (16, 1, 16), {'*': block(IRON, base=3.6), 'down': plate(IRON)})
        b.box((1, 1, 6), (15, 15, 16), {'*': block(STEEL), 'ew': casing(BRASS, STEEL) + vent(3, 3, 4, 3), 'south': casing(BRASS, STEEL) + vent(3, 3, 10, 4) + rivets(1, mat=ZINC)})
        b.box((1, 1, 5), (15, 15, 6), {'*': block(BRASS), 'north': casing(BRASS, STEEL, frame=1)})
        b.box((0, 15, 5), (16, 16, 16), {'*': block(BRASS), 'up': casing(BRASS, IRON, grain='flat')})
        # two rows of relays behind glass
        b.ring((1, 8, 4), (15, 14, 5), (2, 9, 14, 13), {'*': block(BRASS), 'north': block(BRASS, base=5)})
        b.box((2, 9, 4.9), (14, 13, 5), {'north': relays()}, solid=False, density=2)
        b.box((7.5, 9, 4), (8.5, 13, 5), block(BRASS, base=4.6))
        # an instrument for its line and one for its supply, three keys, the lamp and the bell
        for x in (11, 7):
            b.box((x, 4, 4.25), (x + 4, 7, 5), {'*': block(BAKELITE), 'north': block(BAKELITE, base=3)})
            b.box((x + 0.5, 4.5, 4), (x + 3.5, 6.5, 4.5), {'*': block(BAKELITE), 'north': dial()}, solid=False, density=2)
        for x, mat in ((13, GREEN), (11, RED), (9, CREAM)):
            b.box((x, 2, 4.25), (x + 1, 3, 5), {'*': block(mat, base=4.8)})
        colours = LAMPS[lamp]
        b.box((3, 5, 4), (5, 7, 5), {'*': glow(*colours) if colours else block(LEAD, base=3)}, solid=False, light=12 if colours else 0)
        b.box((2, 2, 4.5), (6, 4, 5), {'*': block(BRASS), 'north': block(BRASS, base=5.6)}), b.box((3, 1.5, 4.5), (5, 4.5, 5), {'*': block(BRASS), 'north': block(BRASS, base=5.6)})
        b.box((3.5, 2.5, 4), (4.5, 3.5, 4.5), block(IRON, base=5))
        for y in (6, 3):
            b.terminal(16, y, 12, '0', 'east', size=2, stem=0, base=0)
        b.terminal(0, 6, 12, '+', 'west', size=2, stem=0, base=0), b.terminal(0, 3, 12, '-', 'west', size=2, stem=0, base=0)
    m.save()


BRIGHT, BLUE_, GREY = '#ffb23c', '#62cfe6', '#626a70'


@skin
def sample(c):
    """What the board in one's hand shows."""
    def line(x0, y0, x1, y1, h):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                c.color(x, y, tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,))
    line(3, 4, 12, 4, BRIGHT)
    line(8, 1, 8, 3, BRIGHT)
    for x, h, on in ((4, BRIGHT, True), (8, GREY, False), (11, BLUE_, True)):
        line(x, 5, x, 6, BRIGHT), line(x, 10, x, 13, h), line(x - 1, 14, x + 1, 14, h)
        line(x - 1, 7, x + 1, 9, '#b88b4a')
        line(x, 7, x, 9, '#9fe38c') if on else line(x - 1, 8, x + 1, 8, '#ff4a34')


def mimic_board():
    m = Machine('mimic_board')
    m.particle = 'create:block/brass_casing'
    b = m.model('mimic_board/body')
    b.box((0, 0, 8), (16, 16, 9), {'north': tiles(), '*': block(IRON, base=3.6)})
    b.box((0, 0, 9), (16, 16, 16), {'*': block(STEEL, base=4), 'south': casing(IRON, STEEL, frame=1) + vent(4, 4, 8, 4) + rivets(1, mat=ZINC)})
    for name, x0, x1 in (('left', 15, 16), ('right', 0, 1)):
        m.model('mimic_board/' + name).box((x0, 0, 6.98), (x1, 16, 8), {'*': block(BRASS, base=5, open='tb'), 'ends': block(BRASS)})
    for name, y0, y1 in (('top', 15, 16), ('bottom', 0, 1)):
        m.model('mimic_board/' + name).box((0, y0, 7), (16, y1, 8), {'*': block(BRASS, base=5, open='lr'), 'ew': None})
    item = m.model('mimic_board/item', like='mimic_board/body')
    item.boxes = [q for x in m.models[:5] for q in x.boxes]
    item.box((0, 0, 7.98), (16, 16, 8), {'north': sample()}, solid=False)
    item.layer = 'cutout'
    m.save()


# ------------------------------------------------------------------------------------ states and items
TURNS = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def write(path, what):
    f = os.path.join(ASSETS, path)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    if '/item/' in path and os.path.exists(f):
        old = json.load(open(f))
        what = {**what, **({'display': old['display']} if 'display' in old else {})}
    with open(f, 'w') as fh:
        json.dump(what, fh, indent=2)
        fh.write('\n')


def turned_model(name, x=0, y=0):
    out = {'model': 'voltaic:block/' + name}
    if x:
        out['x'] = x
    if y:
        out['y'] = y
    return out


def states():
    v = {f'facing={f},lamp={l}': turned_model('control_cabinet' + ('' if l == 'off' else '_' + l), 0, y) for l in LAMPS for f, y in TURNS.items()}
    write('blockstates/control_cabinet.json', {'variants': v})
    parts = []
    for f, y in TURNS.items():
        parts.append({'when': {'facing': f}, 'apply': turned_model('mimic_board/body', 0, y)})
        for side in ('left', 'right', 'top', 'bottom'):
            parts.append({'when': {'facing': f, side: 'true'}, 'apply': turned_model('mimic_board/' + side, 0, y)})
    write('blockstates/mimic_board.json', {'multipart': parts})
    # as the other things that hang on a surface: the same turns as the circuit breaker's
    seen, parts = {}, []
    for key, model in json.load(open(os.path.join(ASSETS, 'blockstates/circuit_breaker.json')))['variants'].items():
        k = dict(p.split('=') for p in key.split(','))
        if k.get('turn', '0') != '0':
            continue  # (turns.py adds those)
        seen[k['face'], k['facing']] = (model.get('x', 0), model.get('y', 0))
    for (face, facing), (x, y) in seen.items():
        at = {'face': face, 'facing': facing}
        for lit in ('false', 'true'):
            parts.append({'when': {**at, 'lit': lit}, 'apply': turned_model('outstation/box' + ('_lit' if lit == 'true' else ''), x, y)})
        for arm in ('back', 'left', 'right', 'up', 'down'):
            parts.append({'when': {**at, 'arm': arm}, 'apply': turned_model('outstation/arm_' + arm, x, y)})
    write('blockstates/outstation.json', {'multipart': parts})
    for name, model in (('outstation', 'outstation/item'), ('control_cabinet', 'control_cabinet'), ('mimic_board', 'mimic_board/item')):
        write(f'models/item/{name}.json', {'parent': 'voltaic:block/' + model})


if __name__ == '__main__':
    run(outstation, control_cabinet, mimic_board)
    states()
