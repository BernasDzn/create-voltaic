"""What a factory is put together from: kinetics, belts, Create's logistics, and electrical gear with its terminals.

Schematic's helpers are for a case with boards in it; these are for a building full of machines. Terminals come from
terminals.json, which the game itself wrote (GameTest toolsKnowTheTerminals).
"""
import json
import math
import os

from nbt import Ints
from schematic import HERE, Schematic

with open(os.path.join(HERE, 'terminals.json')) as f:
    TERMINALS = json.load(f)
# by what the game calls them
SHORT = {'armature_pos': 'a+', 'armature_neg': 'a-', 'field_pos': 'f+', 'field_neg': 'f-', 'frame': 'earth', 'coil_pos': '+', 'coil_neg': '-',
         'sense_pos': 's+', 'sense_neg': 's-', 'pile_a': 'p1', 'pile_b': 'p2', 'line_positive': 'line+', 'line_negative': 'line-',
         'load_positive': 'load+', 'load_negative': 'load-'}
# the reach of a span, in blocks, with some left for the tenth that a wire is longer than it
SPAN = 21
NETWORK = Ints([0x766F6C74, 0x61694D61, 0x4B657357, 0x6F726B73])  # of the warehouse's Stock Link and whoever orders there
OTHER = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east', 'up': 'down', 'down': 'up'}
STEP = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}
DYES = ('white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan', 'purple', 'blue', 'brown', 'green',
        'red', 'black')


def item(name, count=1, **components):
    return {'id': name if ':' in name else 'minecraft:' + name, 'count': count,
            **({'components': {k.replace('__', ':'): v for k, v in components.items()}} if components else {})}


class Works(Schematic):
    """family: the item that the links of this factory have in common."""

    def __init__(self, name, size, family='create:precision_mechanism'):
        super().__init__(name, size)
        self.family = family
        self.port = {}   # 'meter', 'link', 'stock': where the computer's ports stand, for the links
        # for the circuit diagram: {an end of a net that goes everywhere: (what its signs say, up or down)}, and [(what, beside what)]
        self.signs, self.beside = {}, []

    # ---- electrical gear ----

    def gear(self, name, block, pos, nbt=None, /, **props):
        """A block with terminals, which are where the game has them."""
        block = block if ':' in block else 'voltaic:' + block
        self.set(*pos, block, {'id': self.entity(block), **nbt} if nbt else None, **props)
        table = TERMINALS[block]
        way = ','.join(str(props[k]) for k in ('face', 'facing', 'axis') if k in props)
        ends = {}
        for i, label, *at in table[way]:
            names = [t[0] for t in table[way] if not t[1]]
            ends[SHORT.get(label, label) or (('line' if i == 0 else 'load') if names == [0, 2] else '+-'[i])] = (i, tuple(at))
        self.named[name] = tuple(pos), ends

    @staticmethod
    def entity(block):
        from schematic import ENTITY
        return ENTITY.get(block, block)

    def post(self, name, pos, facing='up'):
        """A connector: both wires of a line go over it, as ends + and -."""
        self.gear(name, 'wire_connector', pos, facing=facing)
        self.hubs[name] = ()

    def lay(self, *ends, gauge='LIGHT', slack=1.0):
        """Wires from end to end, one after the other."""
        for a, b in zip(ends, ends[1:]):
            a, b = self.end(a), self.end(b)
            d = math.dist(a[2], b[2])
            assert d < SPAN, (self.name, a, b, 'is too far', d)
            self.wire(a, b, d * slack, gauge)

    def pair(self, *names, gauge='LIGHT'):
        """Both wires of a line, from + to + and from - to -."""
        for pole in '+-':
            self.lay(*(n if '.' in n else f'{n}.{pole}' for n in (n.replace('*', pole) for n in names)), gauge=gauge)

    # ---- redstone from and to the computer ----

    def link(self, pos, channel, hears, facing='north'):
        """A Redstone Link on a channel of the Link Port. facing: away from what it stands on."""
        self.set(*pos, 'create:redstone_link', {
            'id': 'create:redstone_link', 'Transmitter': not hears, 'FrequencyFirst': item(self.family),
            'FrequencyLast': item(DYES[channel - 1] + '_dye'),
        }, facing=facing, receiver=hears, powered=False)

    def shows(self, pos, line, source, facing='north', **config):
        """A Display Link that writes what stands on its foot's side on a line of the Meter Port."""
        self.set(*pos, 'create:display_link', facing=facing, powered=False)
        self.waiting = getattr(self, 'waiting', []) + [(pos, line, source, config)]

    def connect_links(self):
        x, y, z = self.port['meter']
        for pos, line, source, config in self.waiting:
            self.blocks[pos][2] = {'id': 'create:display_link', 'TargetOffset': Ints([x - pos[0], y - pos[1], z - pos[2]]),
                                   'TargetLine': line - 1, 'Source': {'Id': source, **config}}

    # ---- kinetics ----

    def shaft(self, a, b=None, axis=None, cased=False):
        """A straight line of shafts, or a single one along `axis`. cased: in blocks one can walk over."""
        b = b or a
        axis = axis or next(n for n, p, q in zip('xyz', a, b) if p != q)
        for x in range(min(a[0], b[0]), max(a[0], b[0]) + 1):
            for y in range(min(a[1], b[1]), max(a[1], b[1]) + 1):
                for z in range(min(a[2], b[2]), max(a[2], b[2]) + 1):
                    if (x, y, z) not in self.blocks:
                        if cased:
                            self.set(x, y, z, 'create:andesite_encased_shaft', axis=axis)
                        else:
                            self.set(x, y, z, 'create:shaft', axis=axis, waterlogged=False)

    def cog(self, pos, axis, large=False):
        self.set(*pos, 'create:large_cogwheel' if large else 'create:cogwheel', axis=axis, waterlogged=False)

    def belt(self, a, b, casing=True):
        """A level belt that carries from a to b."""
        (x0, y, z0), (x1, _, z1) = a, b
        facing = 'east' if x1 > x0 else 'west' if x1 < x0 else 'south' if z1 > z0 else 'north'
        dx, _, dz = STEP[facing]
        n = abs(x1 - x0) + abs(z1 - z0)
        assert 1 <= n < 20, (a, b)
        for i in range(n + 1):
            self.set(x0 + dx * i, y, z0 + dz * i, 'create:belt', facing=facing, part={0: 'start', n: 'end'}.get(i, 'middle'), slope='horizontal',
                     casing=False, waterlogged=False)

    # ---- water ----

    def pipe(self, *corners, ends=()):
        """Fluid pipes from corner to corner. ends: what lies beyond the first and the last of them, a machine or water."""
        path = [corners[0]]
        for a, b in zip(corners, corners[1:]):
            step = tuple((q > p) - (q < p) for p, q in zip(a, b))
            while path[-1] != b:
                path.append(tuple(p + d for p, d in zip(path[-1], step)))
        beyond = {}
        for end, at in zip((path[0], path[-1]), ends):
            beyond.setdefault(end, []).append(at)
        for i, at in enumerate(path):
            near = path[max(0, i - 1):i] + path[i + 1:i + 2] + beyond.get(at, [])
            way = {tuple(q - p for p, q in zip(at, n)) for n in near}
            self.set(*at, 'create:fluid_pipe', waterlogged=False, **{k: v in way for k, v in STEP.items()})

    def trough(self, pos):
        """Three water sources in a row (along z) in a tub: what is pumped out of the middle one comes back by itself."""
        x, y, z = pos
        self.fill(x - 1, y - 1, z - 2, x + 1, y, z + 2, 'create:cut_deepslate_bricks')
        self.fill(x, y, z - 1, x, y, z + 1, 'water', level=0)

    # ---- goods ----

    def funnel(self, pos, facing, shape='pulling', address=None, brass=None):
        """A funnel on a belt, its back to the inventory on the other side of `facing`. address: only packages for it."""
        brass = address is not None if brass is None else brass
        nbt = None
        if address is not None:
            nbt = {'id': 'create:funnel', 'Filter': item('create:package_filter', create__package_address=address), 'FilterAmount': 64, 'UpTo': True}
        self.set(*pos, f'create:{"brass" if brass else "andesite"}_belt_funnel', nbt, facing=facing, shape=shape, powered=False, waterlogged=False)

    def packager(self, pos, inventory, linked=False):
        """inventory: on which side of it."""
        self.set(*pos, 'create:packager', facing=OTHER[inventory], linked=linked, powered=False)

    def store(self, pos, facing='up'):
        self.set(*pos, 'barrel', facing=facing, open=False)

    def busy(self, comparator, reads, channel, link):
        """A comparator on something that holds goods, and a link that tells the computer when it does."""
        self.comparator(comparator, reads)
        self.link(link, channel, hears=False, facing='up')
