"""A machine as blocks: a Create schematic with every board, block and wire in place.

Coordinates are blocks from the schematic's corner; the front faces north (z = 0), so the
viewer has +x on the left. `Schematic.row` counts columns from the viewer's left instead.
"""
import math
import os

from nbt import Ints, save
from pcb import LEADS, relabel  # noqa: F401  (LEADS: for callers that count parts)

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
SHIPPED = os.path.join(ROOT, 'mod/src/main/resources/data/voltaic/structure/machines')
SCRIPTS = os.path.join(ROOT, 'docs/layouts/machines')
DATA_VERSION = 3955

PILOT_VOLTS = (6, 12, 24, 48, 120, 240)
# terminals of the blocks that aren't boards, by name
POLES = {'+': 0, '-': 1}
TERMINALS = {
    'voltaic:relay': {'c+': 0, 'c-': 1, 'line': 2, 'load': 4},
    'voltaic:contactor': {'c+': 0, 'c-': 1, 'line': 2, 'load': 4},
}


# full blocks, by the last word of their name: what is behind them can't be seen
FULL = ('casing', 'concrete', 'block', 'bricks', 'andesite', 'deepslate', 'stone', 'sand', 'log', 'barrel', 'chassis', 'clay', 'dropper', 'packager',
        'observer', 'planks', 'door', 'clutch')

# block entities that several blocks share, by block
ENTITY = {'voltaic:contactor': 'voltaic:relay', 'voltaic:voltmeter': 'voltaic:meter', 'voltaic:ammeter': 'voltaic:meter',
          'voltaic:frequency_meter': 'voltaic:meter', 'voltaic:aerial_insulator': 'voltaic:radio_junction',
          'voltaic:earth_stake': 'voltaic:radio_junction'}


def turn(p, face, facing):
    """A point of a north-facing wall model (blocks) as Placement.SURFACE_FLAT turns a floor one."""
    x, y, z = p[0], p[2], 1 - p[1]
    if face == 'floor':
        x, y, z = x, 1 - z, y
    elif face == 'ceiling':
        x, y, z = x, z, 1 - y
    for _ in range(('north', 'east', 'south', 'west').index(facing)):
        x, z = 1 - z, x
    return x, y, z


class Schematic:
    def __init__(self, name, size):
        self.name, self.size = name, size
        self.blocks = {}   # (x, y, z): [id, props, nbt]
        self.near = {}     # the same of machines that stand beside it when it is tried
        self.named = {}    # name: (pos, {terminal name: (index, anchor)})
        self.hubs = {}     # insulators, by name: the ends whose nets go over them
        self.wires = {}    # (pos, index) of an end: what its wires lead to
        self.shown = 0.0   # blocks of wire that can be seen from outside, but for the stubs at the ends
        self.script = []   # how the machine is tried in game: lines for MachineGameTests

    # ---- blocks ----

    def set(self, x, y, z, block, nbt=None, /, **props):
        if ':' not in block:
            block = 'minecraft:' + block
        assert all(0 <= a < b for a, b in zip((x, y, z), self.size)), (self.name, x, y, z)
        assert (x, y, z) not in {p for p, _ in self.named.values()}, (self.name, x, y, z, 'is taken')
        if block == 'minecraft:air':
            self.blocks.pop((x, y, z), None)
            return
        self.blocks[x, y, z] = [block, {k.rstrip('_'): str(v).lower() for k, v in props.items()}, nbt]

    def fill(self, x0, y0, z0, x1, y1, z1, block, /, **props):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, block, **props)

    def cabinet(self, x0, y0, z0, x1, y1, z1, wall='create:andesite_casing', trim=None, floor=None, roof=None, window=None):
        """A closed case, its edges in trim. The inside is left as it is."""
        trim = trim or wall
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    sides = (x in (x0, x1)) + (y in (y0, y1)) + (z in (z0, z1))
                    if sides > 1:
                        self.set(x, y, z, trim)
                    elif sides:
                        self.set(x, y, z, floor or wall if y == y0 else roof or wall if y == y1 else wall)

    def board(self, name, text, pos, face='wall', facing='north', cover='none', controls=None):
        """A placed board. controls: {part index: position 0..1} for switches and knobs."""
        f = text.strip().split('|')
        parts = f[4].split(';')
        at = [500 if q.split(',')[0] in ('T', 'VC', 'TC', 'CP') else 0 for q in parts]  # a knob starts in the middle
        for i, v in (controls or {}).items():
            at[i] = round(v * 1000)
        self.set(*pos, 'voltaic:circuit_board', {
            'id': 'voltaic:circuit_board', 'Controls': Ints(at),
            'Card': {'id': 'voltaic:circuit_card', 'count': 1, 'components': {'voltaic:board_design': text.strip()}},
        }, face=face, facing=facing, cover=cover)
        terms, height = {}, 3.2 if cover == 'none' else 0.2
        for i, q in enumerate(filter(None, f[5].split(';'))):
            w = q.split(',')
            label = w[5] if len(w) > 5 else w[0] + w[1]
            terms[label] = (i, turn(((15.5 - int(w[2])) / 16, height / 16, (15.5 - int(w[3])) / 16), face, facing))
        self.named[name] = (tuple(pos), terms)

    def device(self, name, block, pos, nbt=None, terminals=None, **props):
        """Any other block with terminals."""
        self.set(*pos, block, nbt, **props)
        self.named[name] = (tuple(pos), {k: (i, (0.5, 0.5, 0.5)) for k, i in (terminals or TERMINALS.get(self.blocks[tuple(pos)][0], POLES)).items()})

    def source(self, name, pos, volts, redstone=True, ohms=0.01, face='floor', facing='north', hertz=0):
        """A creative supply, a sine of volts RMS if it has a frequency; on while it gets redstone, unless told otherwise."""
        settings = {'voltage_rms': float(volts), 'frequency': float(hertz), 'phase': 0.0} if hertz else {'voltage': float(volts)}
        self.device(name, f'voltaic:creative_{"ac" if hertz else "dc"}_source', pos, {
            'id': 'voltaic:creative_source', 'Powered': False,
            'Settings': {**settings, 'resistance': float(ohms), 'output': 2.0 if redstone else 0.0},
        }, face=face, facing=facing)

    def pilot(self, name, pos, color, volts, face='wall', facing='north'):
        """A pilot light rated for these volts."""
        rating = next(i for i, v in enumerate(PILOT_VOLTS) if v >= volts)
        self.device(name, 'voltaic:led_pilot_light', pos, face=face, facing=facing, color=color, light=0, lit=False, rating=rating,
                    burnt=False)
        foot = turn((0.5, 0.1, 0.5), face, facing)
        self.named[name] = (tuple(pos), {k: (i, foot) for k, i in POLES.items()})

    def deck(self, name, pos, facing='north'):
        """A tape recorder. It is printed without its reel, as whatever holds something is."""
        self.device(name, 'voltaic:tape_recorder', pos, facing=facing)
        self.named[name] = (tuple(pos), {k: (i, turn((x / 16, 4 / 16, 16.25 / 16), 'wall', facing))
                                         for k, i, x in (('REC', 0, 12), ('COM', 1, 4), ('PLAY', 2, 8))})

    def comparator(self, pos, facing):
        """Reads the board (or a block behind it) on its `facing` side and gives redstone on the other."""
        self.set(*pos, 'comparator', {'id': 'minecraft:comparator', 'OutputSignal': 0}, facing=facing, mode='compare', powered=False)

    def door(self, x, y, z, facing, block='iron_door', hinge='left'):
        for half in ('lower', 'upper'):
            self.set(x, y + (half == 'upper'), z, block, facing=facing, half=half, hinge=hinge, open=False, powered=False)

    def dust(self, *cells):
        """Redstone dust that joins these cells to each other and to whatever stands beside them."""
        for x, y, z in cells:
            self.set(x, y, z, 'redstone_wire', power=0, **{
                side: 'side' for side in ('north', 'south', 'east', 'west')})

    # ---- a cabinet ----

    @classmethod
    def cased(cls, name, m, rows, cover, wall, trim=None, at=(0, 0, 0), size=None, rack=1, power=True, window=None, **k):
        """A machine in a closed case: its front hangs on it, every other board stands on a rack inside.

        rows: the front from its top row, each from the viewer's left: a board's name, '|' for the lever that
        switches the supply on, '*' for the lamp beside it, '' for bare casing; 'name!' leaves that board
        without a cover, for one a player wires to. at: the case's corner in the schematic, for one with more
        round it. rack: how many boards stand one behind the other.
        """
        cols = max(map(len, rows))
        w, h, d = cols + 2, len(rows) + 2, 3 + rack
        x0, y0, z0 = at
        s = cls(name, size or (x0 + w, y0 + h, z0 + d))
        s.cabinet(x0, y0, z0 + 1, x0 + w - 1, y0 + h - 1, z0 + d - 1, wall=wall, trim=trim, **k)
        s.place, lever = {}, None
        for r, row in enumerate(rows):
            for c, what in enumerate(row):
                pos = (x0 + w - 2 - c, y0 + h - 2 - r, z0)
                if what == '|':
                    lever = pos
                    s.set(*pos, 'lever', face='wall', facing='north', powered=False)
                elif what == '*':
                    s.pilot('pilot', pos, 'amber', m.volts)
                elif what:
                    bare, what = what.endswith('!'), what.rstrip('!')
                    s.board(what, m.text(what), pos, cover='none' if bare else cover, controls=m.controls[what])
        s.cells = [(x, y, z) for z in range(z0 + 1 + rack, z0 + 1, -1) for y in range(y0 + h - 2, y0, -1)
                   for x in range(x0 + w - 2, x0, -1)]
        s.lever = lever
        if power:
            s.source('ps', s.cell((lever[0], lever[1], z0 + 2)), m.volts, hertz=m.hertz)
        return s

    def cell(self, at=None):
        """Takes a place inside the case."""
        return self.cells.pop(self.cells.index(at) if at else 0)

    def stow(self, m):
        """Puts the boards that hang nowhere else into the case, and wires everything."""
        inside = [b for b in m.boards if b not in self.named]
        assert len(inside) <= len(self.cells), (self.name, len(inside), 'boards for', len(self.cells), 'places')
        for name in inside:
            self.board(name, m.text(name), self.cell(), controls=m.controls[name])
        self.wire_machine(m)
        if 'pilot' in self.named:
            self.net('ps.+', 'pilot.+')
            self.net('ps.-', 'pilot.-')

    # ---- wires ----

    def end(self, e):
        b, t = e.split('.', 1)
        pos, terms = self.named[b]
        i, a = terms[t]
        return pos, i, tuple(p + q for p, q in zip(pos, a))

    def full(self):
        return {p for p, b in self.blocks.items() if b[0].split('_')[-1].split(':')[-1] in FULL or b[0].endswith('sea_lantern')}

    def open_air(self):
        """The cells that somebody outside can look into: air and thin blocks, from the edge inwards."""
        w, h, d = self.size
        full = self.full()
        seen, todo = {(-1, 0, -1)}, [(-1, 0, -1)]
        while todo:
            x, y, z = todo.pop()
            for n in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
                if n not in seen and n not in full and -1 <= n[0] <= w and 0 <= n[1] <= h and -1 <= n[2] <= d:
                    seen.add(n)
                    todo.append(n)
        return seen

    def in_sight(self, a, b):
        """How much of a straight wire between two ends can be seen from outside, in blocks, but for a stub at each."""
        n = max(1, math.ceil(math.dist(a[2], b[2]) * 8))
        at = ([p + (q - p) * (i + 0.5) / n for p, q in zip(a[2], b[2])] for i in range(n))
        return max(0, sum(tuple(map(math.floor, p)) in self.air for p in at) / 8 - 0.4)

    def tree(self, ends):
        """The wires that join the ends, the first in the middle: short ones, and 20 blocks sooner than one in sight."""
        joined, left, out, cost = [ends[0]], ends[1:], [], 0
        while left:
            c, a, b = min((math.dist(a[2], b[2]) + 20 * self.in_sight(a, b), i, j) for i, a in enumerate(joined) for j, b in enumerate(left))
            a, b = joined[a], left.pop(b)
            joined.append(b)
            out.append((a, b))
            cost += c
        return cost, out

    def hub(self, pos, *ends):
        """An insulator inside the case that the net of these ends goes over."""
        full = self.full()
        for facing, back in (('up', (0, -1, 0)), ('north', (0, 0, 1)), ('south', (0, 0, -1)), ('west', (1, 0, 0)), ('east', (-1, 0, 0))):
            if tuple(p + q for p, q in zip(pos, back)) in full:
                break
        else:
            return None
        name = f'hub{len(self.hubs)}'
        self.set(*pos, 'voltaic:wire_connector', facing=facing)
        self.named[name] = (tuple(pos), {'0': (0, tuple(0.5 - q * 0.03 for q in back))})
        self.hubs[name] = ends
        return f'{name}.0'

    def net(self, *ends, gauge='LIGHT'):
        """Joins the ends with as little wire as it takes, and none of it in sight: if need be, over an insulator inside."""
        ends = list(dict.fromkeys(ends))
        ends += [f'{h}.0' for h, over in self.hubs.items() if set(over) & set(ends)]
        self.air = self.open_air()
        cost, wires = self.tree([self.end(e) for e in ends])
        if any(self.in_sight(a, b) for a, b in wires):
            best = None
            for cell in [c for c in getattr(self, 'cells', ()) if c not in self.blocks]:
                h = self.hub(cell)
                if h:
                    c, w = self.tree([self.end(e) for e in [h, *ends]])
                    if c + 5 < cost:
                        cost, best = c + 5, cell
                    del self.hubs[h[:-2]], self.named[h[:-2]], self.blocks[cell]
            if best:
                self.cells.remove(best)
                wires = self.tree([self.end(e) for e in [self.hub(best), *ends]])[1]
        for a, b in wires:
            self.shown += self.in_sight(a, b)
            self.wire(a, b, math.dist(a[2], b[2]), gauge)

    def anchor(self, name, points):
        """Where a block's terminals are, in parts of a block from its corner, if not in its middle."""
        pos, terms = self.named[name]
        self.named[name] = pos, {t: (i, points.get(t, a)) for t, (i, a) in terms.items()}

    def taut(self, a, b, gauge='LIGHT'):
        """One wire from end to end, in sight and as straight as it goes."""
        a, b = self.end(a), self.end(b)
        self.wire(a, b, math.dist(a[2], b[2]) * 0.93, gauge)

    def wire(self, a, b, length, gauge):
        assert length < 23.5, (self.name, a, b)
        # taut wire, as from the spool: a tenth more than the span
        for p, q in ((a, b), (b, a)):
            block = self.blocks[p[0]]
            if block[2] is None:
                block[2] = {'id': ENTITY.get(block[0], block[0])}
            self.wires.setdefault(p[:2], []).append(q)
            block[2].setdefault('VoltaicWires', []).append({
                'Term': p[1], 'DX': q[0][0] - p[0][0], 'DY': q[0][1] - p[0][1], 'DZ': q[0][2] - p[0][2], 'FarTerm': q[1],
                'Gauge': gauge, 'Length': round(max(0.1, length * 1.1), 3), 'Busbar': False})

    def aerial(self, board, stake):
        """What a radio board's aerial is, as AerialScan finds it in the world: (runs of wire, the height of its earth)."""
        over = {p[0] for n, p in self.named.items() if self.blocks[p[0]][0] in ('voltaic:aerial_insulator', 'voltaic:wire_connector')}
        todo, seen, runs = [self.end(f'{board}.AERIAL')], set(), []
        for a in todo:
            seen.add(a[:2])
            for b in self.wires.get(a[:2], ()):
                if b[:2] not in seen:
                    runs.append((a[2], b[2]))
                    if b[0] in over:
                        todo.append(b)
        return runs, self.named[stake][0][1]

    def wire_machine(self, m, plus='ps.+', minus='ps.-'):
        """Everything a Machine describes, its boards already placed under the same names."""
        self.net(plus, *m.rails['vcc'])
        self.net(minus, *m.rails['gnd'])
        for n in m.nets:
            self.net(*n)

    # ---- trying it ----
    #
    # The same clicks a player makes, and what must come of them. MachineGameTests prints the
    # schematic as Create does and works through these lines.

    def where(self, name):
        p = (self.named.get(name) or self.near[name])[0] if isinstance(name, str) else name
        return ' '.join(map(str, p))

    def neighbour(self, other, x, y, z):
        """Another machine's schematic, which is printed so far from this one when this is tried. The script can name what is in it."""
        self.script.append(f'print {other.name} {x} {y} {z}')
        for name, (at, terms) in other.named.items():
            self.near[name] = tuple(p + q for p, q in zip(at, (x, y, z))), terms

    def wait(self, ticks):
        self.script.append(f'wait {ticks}')

    def use(self, at):
        """Right-clicks a block: a lever, a button."""
        self.script.append(f'use {self.where(at)}')

    def key(self, board, label):
        """Clicks the key with this label on a covered board."""
        self.script.append(f'key {self.where(board)} {label}')

    def turn_to(self, board, part, position):
        """Turns a covered board's knob, or throws its switch, to a position from 0 to 1."""
        self.script.append(f'set {self.where(board)} {part} {position}')

    def put(self, at, item, count):
        """Fills a container: Create prints them empty, whatever the schematic holds."""
        self.script.append(f'put {self.where(at)} {item if ":" in item else "minecraft:" + item} {count}')

    def press(self, deck, key):
        """Presses a tape recorder's key: RECORD, REWIND, PLAY, FORWARD or STOP."""
        self.script.append(f'press {self.where(deck)} {key}')

    def record(self, deck, seed, seconds):
        """The tape on it holds that long a piece of data from its start on, another for each seed."""
        self.script.append(f'record {self.where(deck)} {seed} {seconds}')

    def copied(self, deck, seed, seconds, ticks=100):
        """Its tape holds a copy of that."""
        self.script.append(f'copied {self.where(deck)} {seed} {seconds} {ticks}')

    def voice(self, at, seconds):
        """Somebody talks right in front of this block."""
        self.script.append(f'voice {self.where(at)} {seconds}')

    def talk(self, at, seconds):
        """The same, and the script goes on while they do."""
        self.script.append(f'talk {self.where(at)} {seconds}')

    def type_in(self, keyboard, *lines):
        """Lines on a computer's keyboard, the return key after each."""
        self.script.append(f'type {self.where(keyboard)} ' + ''.join(l + '\\r' for l in lines))

    def says(self, screen, pattern, ticks=100):
        """A computer's screen must come to show something that this regular expression finds."""
        self.script.append(f'screen {self.where(screen)} {pattern} {ticks}')

    def hear(self, board, low, high, ticks=100):
        """The board's loudspeaker must come to be this loud (RMS over a tick, of full volume)."""
        self.script.append(f'hear {self.where(board)} {low} {high} {ticks}')

    def lay(self, phone):
        """Lifts a telephone's handset and lays it beside it."""
        self.script.append(f'lay {self.where(phone)}')

    def dial(self, phone, number):
        self.script.append(f'dial {self.where(phone)} {number:02d}')

    def hang_up(self, phone):
        self.script.append(f'hangup {self.where(phone)}')

    def rings(self, phone, yes, ticks=100):
        self.script.append(f'rings {self.where(phone)} {str(yes).lower()} {ticks}')

    def ear(self, phone, low, high, ticks=100):
        """What is heard at its handset must come to be this loud."""
        self.script.append(f'ear {self.where(phone)} {low} {high} {ticks}')

    def line(self, selector, state, ticks=100):
        """A line selector must come to do this: LineSelectorDevice.State."""
        self.script.append(f'line {self.where(selector)} {state} {ticks}')

    def stands(self, tv, low, high, ticks=100):
        """How well a television's picture must come to stand: 1 for a picture, less than 0.7 for snow."""
        self.script.append(f'stands {self.where(tv)} {low} {high} {ticks}')

    def drop(self, at, item):
        """Lets an item fall into this place."""
        self.script.append(f'drop {self.where(at)} {item if ":" in item else "minecraft:" + item}')

    def digits(self, boards, text, ticks=100):
        """The seven-segment digits of these boards, left to right, must show text (_ for a dark one)."""
        self.script.append(f'digits {len(boards)} {" ".join(map(self.where, boards))} {text} {ticks}')

    def level(self, end, low, high, ticks=100):
        """A terminal must come to stand between two voltages, against the board's ground."""
        b, t = end.split('.', 1)
        self.script.append(f'level {self.where(b)} {(self.named.get(b) or self.near[b])[1][t][0]} {low} {high} {ticks}')

    def state(self, at, prop, value, ticks=100):
        """A block must come to have this block state property."""
        self.script.append(f'state {self.where(at)} {prop} {str(value).lower()} {ticks}')

    def tune(self, at, step, part=0):
        """Turns what one holds and drags on a machine."""
        self.script.append(f'tune {self.where(at)} {part} {step}')

    def reads(self, at, low, high, ticks=100):
        """A reactor's gauge or a meter must come to show this much."""
        self.script.append(f'reads {self.where(at)} {low} {high} {ticks}')

    def operate(self, lever, heat, rate, until, watts, value, ticks):
        """Works a reactor's rods by their lever so that the gauge `heat` shows about so many watts, until another shows `value`."""
        self.script.append(f'operate {self.where(lever)} {self.where(heat)} {self.where(rate)} {self.where(until)} {watts} {value} {ticks}')

    def challenge(self, at, name, ticks=100):
        """One of the guide's challenges must be met by what stands around a place."""
        self.script.append(f'challenge {self.where(at)} {name} {ticks}')

    def block(self, at, block, ticks=100):
        """A place must come to hold this block."""
        self.script.append(f'block {self.where(at)} {block if ":" in block else "minecraft:" + block} {ticks}')

    # ---- out ----

    def write(self):
        palette, blocks, seen = [], [], {}
        for pos in sorted(self.blocks, key=lambda p: (p[1], p[2], p[0])):
            block, props, nbt = self.blocks[pos]
            key = (block, tuple(sorted(props.items())))
            if key not in seen:
                seen[key] = len(palette)
                palette.append({'Name': block, **({'Properties': dict(sorted(props.items()))} if props else {})})
            blocks.append({'pos': list(pos), 'state': seen[key], **({'nbt': nbt} if nbt else {})})
        os.makedirs(SHIPPED, exist_ok=True)
        path = os.path.join(SHIPPED, self.name + '.nbt')
        save(path, {'size': list(self.size), 'entities': [], 'blocks': blocks, 'palette': palette, 'DataVersion': DATA_VERSION})
        with open(os.path.join(SCRIPTS, self.name + '.try'), 'w') as f:
            f.write('\n'.join(self.script) + '\n')
        count = {}
        for b, _, _ in self.blocks.values():
            count[b] = count.get(b, 0) + 1
        wires = sum(len((b[2] or {}).get('VoltaicWires', ())) for b in self.blocks.values()) // 2
        print(f'{self.name}: {" x ".join(map(str, self.size))}, {len(blocks)} blocks, {count.get("voltaic:circuit_board", 0)} boards, '
              f'{wires} wires ({self.shown:.1f} blocks of them in sight), {os.path.getsize(path) // 1024} KB')
        return path
