"""A telephone exchange for eight lines, with a telephone of its own and two booths some way off.

It has no boards. What connects the calls stands behind the glass of its front: a line selector for every line, whose relays and
shaft follow the dial at the other end of the wire. The other five lines end on the roof, for telephones the player puts up.
"""
from schematic import Schematic

VOLTS = 48
# lines by the column they stand in, from the viewer's left; the second row goes on where the first ends
COLUMNS = (14, 13, 12, 11)


def telephone(s, name, pos, face='floor'):
    s.device(name, 'voltaic:telephone', pos, terminals={'a': 0, 'b': 1}, face=face, facing='north')
    s.anchor(name, {'a': (3 / 16, 14 / 16, 13 / 16), 'b': (13 / 16, 14 / 16, 13 / 16)})


def insulator(s, name, pos):
    s.device(name, 'voltaic:wire_connector', pos, terminals={'0': 0}, facing='up')
    s.anchor(name, {'0': (0.5, 0.47, 0.5)})


def booth(s, name, x, z):
    """Red, with a lamp over the telephone; open to the north. Its line ends on two insulators on the roof."""
    s.fill(x, 0, z + 3, x + 2, 3, z + 3, 'red_concrete')
    for side in (x, x + 2):
        s.fill(side, 0, z, side, 3, z, 'red_concrete')
        for k in (1, 2):
            s.set(side, 0, z + k, 'red_concrete')
            s.set(side, 3, z + k, 'red_concrete')
            for y in (1, 2):
                s.set(side, y, z + k, 'glass_pane', north=True, south=True, east=False, west=False, waterlogged=False)
    s.fill(x + 1, 3, z, x + 1, 3, z + 2, 'red_concrete')
    s.set(x + 1, 0, z + 2, 'create:brass_casing')
    s.set(x + 1, 2, z + 2, 'sea_lantern')
    telephone(s, name, (x + 1, 1, z + 2))
    insulator(s, f'{name}_a', (x + 1, 4, z + 1))
    insulator(s, f'{name}_b', (x + 1, 4, z + 2))
    s.net(f'{name}.a', f'{name}_a.0')
    s.net(f'{name}.b', f'{name}_b.0')


def schematic(m):
    s = Schematic('exchange', (26, 5, 7))
    s.cabinet(8, 0, 1, 15, 3, 6, wall='bricks', trim='polished_deepslate')
    for k in range(8):
        n, x = 11 + k, COLUMNS[k % 4]
        y, back = (2, 2) if k < 4 else (1, 4)
        s.device(f'line{n}', 'voltaic:line_selector', (x, y, 1), {'id': 'voltaic:line_selector', 'VoltaicSettings': {'Number': n}},
                 terminals={'a': 0, 'b': 1, '+': 2, '-': 3}, facing='north')
        s.anchor(f'line{n}', {'a': (11 / 16, 11 / 16, 1), 'b': (5 / 16, 11 / 16, 1), '+': (11 / 16, 5 / 16, 1), '-': (5 / 16, 5 / 16, 1)})
        insulator(s, f'{n}_a', (x, 4, back))
        insulator(s, f'{n}_b', (x, 4, back + 1))
    s.pilot('pilot', (10, 2, 0), 'amber', VOLTS)
    s.set(10, 1, 0, 'lever', face='wall', facing='north', powered=False)
    s.source('ps', (10, 1, 2), VOLTS)
    telephone(s, 'desk', (9, 1, 0), 'wall')
    s.cells = [(x, y, z) for z in range(2, 6) for y in (2, 1) for x in range(9, 15) if (x, y, z) not in s.blocks]
    # one of them is enough: they pass it on to each other
    s.net('ps.+', 'pilot.+', 'line14.+')
    s.net('ps.-', 'pilot.-', 'line14.-')
    for n in range(11, 19):
        for t in 'ab':
            s.net(f'line{n}.{t}', f'{n}_{t}.0', *([f'desk.{t}'] if n == 18 else []))
    for name, n, x in (('left', 11, 23), ('right', 14, 0)):
        booth(s, name, x, 1)
        for t in 'ab':
            s.taut(f'{n}_{t}.0', f'{name}_{t}.0')
    s.beside = [('line11', f'line{n}') for n in range(12, 19)]
    s.hubs.update((name, ()) for name in s.named if name[-2:] in ('_a', '_b'))      # (a wire goes over them, no more)

    s.use((10, 1, 0))
    s.wait(20)
    for n in range(11, 19):
        s.line(f'line{n}', 'idle')
    # from one booth to the other
    s.lay('left')
    s.line('line11', 'dialling')
    s.ear('left', 0.002, 1)
    s.dial('left', 14)
    s.line('line14', 'called')
    s.rings('right', True)
    s.lay('right')
    s.line('line11', 'talking')
    s.wait(20)
    s.talk('left', 4)
    s.wait(10)
    s.ear('right', 0.01, 1)
    s.wait(90)
    s.talk('right', 4)
    s.wait(10)
    s.ear('left', 0.01, 1)
    s.wait(90)
    # a third gets the engaged tone meanwhile, and the desk when nobody is on it
    s.lay('desk')
    s.line('line18', 'dialling')
    s.dial('desk', 11)
    s.line('line18', 'engaged')
    s.hang_up('desk')
    s.hang_up('right')
    s.line('line11', 'engaged')
    s.hang_up('left')
    for n in (11, 14, 18):
        s.line(f'line{n}', 'idle')
    s.wait(5)
    s.rings('desk', False, 0)
    s.lay('right')
    s.line('line14', 'dialling')
    s.dial('right', 18)
    s.wait(3)
    s.rings('desk', False, 0)
    s.rings('desk', True)
    s.hang_up('right')
    s.rings('desk', False)
    s.use((10, 1, 0))
    return s
