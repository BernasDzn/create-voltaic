"""Machines out in the world that want repairing: builds their structures, and says what can go wrong with them.

    python3 tools/machines/jobs.py [name ...]     write structures, jobs and how each fault is mended (for the GameTests)

Each job is a module job_<name>.py with schematic(m), as a machine has, that returns a Site. The village jobs are built
once for each kind of village, of what its houses are built of. See content/repair in the mod for what reads this.
"""
import json
import os
import sys

from machine import Machine
from nbt import Float, save
from schematic import DATA_VERSION, ROOT
from works import Works

DATA = os.path.join(ROOT, 'mod/src/main/resources/data/voltaic')
FIXES = os.path.join(ROOT, 'docs/layouts/jobs')
VILLAGE = ('lamps', 'pump', 'bell')
RUINS = ('line', 'mill', 'beacon')

# what each village builds of: the ground, a path, what stands on the ground, walls, corners, roofs, posts
PALETTES = {
    'plains': dict(ground='grass_block', path='dirt_path', base='cobblestone', wall='oak_planks', post='oak_log', roof='oak_planks',
                   slab='oak_slab', stairs='oak_stairs', fence='oak_fence', stone='cobblestone'),
    'desert': dict(ground='sandstone', path='smooth_sandstone', base='cut_sandstone', wall='smooth_sandstone', post='chiseled_sandstone',
                   roof='cut_sandstone', slab='smooth_sandstone_slab', stairs='smooth_sandstone_stairs', fence='sandstone_wall', stone='cut_sandstone'),
    'savanna': dict(ground='grass_block', path='dirt_path', base='acacia_planks', wall='yellow_terracotta', post='acacia_log', roof='acacia_planks',
                    slab='acacia_slab', stairs='acacia_stairs', fence='acacia_fence', stone='smooth_stone'),
    'snowy': dict(ground='snow_block', path='dirt_path', base='stripped_spruce_log', wall='spruce_planks', post='stripped_spruce_log', roof='spruce_planks',
                  slab='spruce_slab', stairs='spruce_stairs', fence='spruce_fence', stone='stone_bricks'),
    'taiga': dict(ground='grass_block', path='dirt_path', base='mossy_cobblestone', wall='spruce_planks', post='spruce_log', roof='spruce_planks',
                  slab='spruce_slab', stairs='spruce_stairs', fence='spruce_fence', stone='cobblestone'),
    'ruin': dict(ground='grass_block', path='dirt_path', base='stone_bricks', wall='cobblestone', post='stone_bricks', roof='spruce_planks',
                 slab='spruce_slab', stairs='spruce_stairs', fence='spruce_fence', stone='stone_bricks'),
}


class Site(Works):
    """grade: 1 to 3. The first words of a block may be a name of the palette, as 'wall'."""

    def __init__(self, m, size, grade, xp):
        self.job = m.module.removeprefix('job_')
        self.kind = getattr(m, 'kind', 'plains' if self.job in VILLAGE else 'ruin')
        super().__init__(self.job, size)
        self.palette = PALETTES[self.kind]
        self.grade, self.xp = grade, xp
        self.order = None
        self.strung, self.checks, self.faults, self.after = [], [], {}, []
        self.shop = {}      # other blocks that a job speaks of, by name

    def set(self, x, y, z, block, nbt=None, /, **props):
        block = self.palette.get(block, block)
        if block == 'dirt_path' and self.kind == 'desert':
            block = 'smooth_sandstone'
        if block.endswith('_log') and not props:
            props = {'axis': 'y'}
        super().set(x, y, z, block, nbt, **props)

    # ---- what every site has ----

    def ground(self, *box):
        """The ground, over all of it or a box x0, z0, x1, z1."""
        x0, z0, x1, z1 = box or (0, 0, self.size[0] - 1, self.size[2] - 1)
        self.fill(x0, 0, z0, x1, 0, z1, 'ground')

    def notice(self, pos):
        """The repair order, on a wall behind it."""
        self.order = tuple(pos)
        self.set(*pos, 'voltaic:repair_order', {'id': 'voltaic:repair_order', 'Job': f'voltaic:{self.job}'}, facing='north', stage='open')

    def tools(self, pos, facing='up'):
        """What the last one who worked here left: a barrel with the spares that the job can take."""
        self.set(*pos, 'barrel', {'id': 'minecraft:barrel', 'LootTable': f'voltaic:chests/repair/{self.job}'}, facing=facing, open=False)

    def entrance(self, x):
        """Where a village's street comes to the plot, on its north side."""
        for z in range(2):
            self.blocks.pop((x, 0, z), None)
            self.set(x, 0, z, 'path')
        self.set(x, 1, 0, 'jigsaw', {'id': 'minecraft:jigsaw', 'name': 'minecraft:building_entrance', 'target': 'minecraft:building_entrance',
                                     'pool': 'minecraft:empty', 'joint': 'aligned', 'final_state': 'minecraft:air',
                                     'placement_priority': 0, 'selection_priority': 0}, orientation='north_up')

    def battery(self, name, pos, facing='north', charge=0.9):
        self.gear(name, 'lead_acid_battery', pos, {'Charge': charge, 'Water': 0.95, 'Pending': True}, facing=facing)

    def fuse(self, name, pos, amps, face='wall', facing='north'):
        self.gear(name, 'fuse_box', pos, {'VoltaicSettings': {'Rating': Float(amps)}}, face=face, facing=facing, blown=False)

    def switch(self, name, pos, face='wall', facing='north', open_=False):
        self.gear(name, 'knife_switch', pos, face=face, facing=facing, open=open_)

    def bulb(self, name, pos, facing, bulb='120v_60w'):
        self.gear(name, 'incandescent_lamp', pos, facing=facing, bulb=bulb, light=0, filament='cold')

    def pile(self, name, pos, facing):
        """A thermopile over a campfire that has burnt for long."""
        x, y, z = pos
        self.set(x, y - 1, z, 'campfire', facing=facing, lit=True, signal_fire=False, waterlogged=False)
        self.part('fire', (x, y - 1, z))
        self.gear(name, 'thermopile', pos, {'Hot': 305.0, 'Cold': 100.0}, facing=facing, series=False, burnt=False)

    def pole(self, x, z, height, block='fence', y=1):
        for i in range(height):
            self.set(x, y + i, z, block)

    # ---- the job ----

    def wire(self, a, b, length, gauge):
        super().wire(a, b, length, gauge)
        self.strung.append((self.called(a), self.called(b)))

    def called(self, end):
        """'battery.+' of an end's place."""
        return next(f'{n}.{t}' for n, (pos, terms) in self.named.items() if pos == end[0] for t, (i, _) in terms.items() if i == end[1])

    def part(self, name, pos):
        """A block without terminals that the job speaks of."""
        self.shop[name] = tuple(pos)

    def check(self, id_, read, part, low=None, high=None, seen=0, index=0):
        self.checks.append({'id': id_, 'read': read, 'part': part, **({'index': index} if index else {}),
                            **({} if low is None else {'min': low}), **({} if high is None else {'max': high}), **({'seen': seen} if seen else {})})

    def fault(self, id_, *acts, fix, weight=2):
        """acts: (what, on, amount or {state}); on is a part, or 'a.+ b.+' for a wire. fix: what a player does, see JobGameTests."""
        out = []
        for what, on, *more in acts:
            a = {'do': what, 'on': on.split(' ')}
            for v in more:
                a['state' if isinstance(v, dict) else 'amount'] = v
            if what in ('corrode', 'part', 'cut'):
                assert tuple(a['on']) in self.strung or tuple(a['on'][::-1]) in self.strung, (self.job, id_, on, 'no such wire')
            out.append(a)
        self.faults[id_] = {'weight': weight, 'acts': out, 'fix': [fix] if isinstance(fix, str) else fix}

    # ---- out ----

    def write(self):
        """The structure. Air is written out over the ground it brings, so that nothing of the hill stays in the house."""
        palette, blocks, seen = [], [], {}
        cells = dict(self.blocks)
        for x, y, z in [p for p in self.blocks if p[1] == 0]:
            for h in range(1, self.size[1]):
                cells.setdefault((x, h, z), ['minecraft:air', {}, None])
        for pos in sorted(cells, key=lambda p: (p[1], p[2], p[0])):
            block, props, nbt = cells[pos]
            key = (block, tuple(sorted(props.items())))
            if key not in seen:
                seen[key] = len(palette)
                palette.append({'Name': block, **({'Properties': dict(sorted(props.items()))} if props else {})})
            blocks.append({'pos': list(pos), 'state': seen[key], **({'nbt': nbt} if nbt else {})})
        name = self.job + (f'_{self.kind}' if self.job in VILLAGE else '')
        path = os.path.join(DATA, 'structure/jobs', name + '.nbt')
        os.makedirs(os.path.dirname(path), exist_ok=True)
        save(path, {'size': list(self.size), 'entities': [], 'blocks': blocks, 'palette': palette, 'DataVersion': DATA_VERSION})
        print(f'{name}: {" x ".join(map(str, self.size))}, {len(self.strung)} wires, {len(self.faults)} faults, {os.path.getsize(path) // 1024} KB')

    def describe(self):
        """What the mod knows of the job, and what the tests do about each fault."""
        def at(pos):
            return [p - q for p, q in zip(pos, self.order)]
        parts = {n: {'at': at(pos), 'ends': {t: i for t, (i, _) in terms.items()}} for n, (pos, terms) in self.named.items()}
        parts.update({n: {'at': at(pos)} for n, pos in self.shop.items()})
        out = {'grade': self.grade, 'facing': 'north', 'pay': f'voltaic:gameplay/repair_{self.grade}', 'xp': self.xp, 'parts': parts,
               'wires': [list(w) for w in self.strung], 'checks': self.checks,
               'faults': [{'id': i, 'weight': f['weight'], 'acts': f['acts']} for i, f in self.faults.items()]}
        dump(os.path.join(DATA, 'repair_job', self.job + '.json'), out)
        dump(os.path.join(FIXES, self.job + '.json'), {'after': self.after, 'fixes': {i: f['fix'] for i, f in self.faults.items()}})


def dump(path, what):
    """JSON with one line for each entry of what is in it."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    lines = []
    for k, v in what.items():
        if isinstance(v, (dict, list)) and v:
            inner = [f'{json.dumps(a)}: {json.dumps(b)}' for a, b in v.items()] if isinstance(v, dict) else [json.dumps(a) for a in v]
            o, c = '{}' if isinstance(v, dict) else '[]'
            lines.append(f'  {json.dumps(k)}: {o}\n    ' + ',\n    '.join(inner) + f'\n  {c}')
        else:
            lines.append(f'  {json.dumps(k)}: {json.dumps(v)}')
    with open(path, 'w') as f:
        f.write('{\n' + ',\n'.join(lines) + '\n}\n')


def load(name, kind=None):
    m = Machine('job_' + name)
    if kind:
        m.kind = kind
    if hasattr(m.source, 'machine'):
        m.source.machine(m)
    return m


if __name__ == '__main__':
    for n in sys.argv[1:] or VILLAGE + RUINS:
        for k in [q for q in PALETTES if q != 'ruin'] if n in VILLAGE else [None]:
            job = load(n, k)
            s = job.source.schematic(job)
            s.write()
        s.describe()
