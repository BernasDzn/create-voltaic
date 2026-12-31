"""A computer centre: three Voltaic-65s on one cable. From the door, where one looks south, there are in the wall

    the grid desk (station 2) | the store (station 1) with its drum | the works desk (station 3)

and behind it, through a doorway at either end, the plant they look after: two dynamos, a slow one for the computers, and four
machines. The cable runs along the top of the wall, for all to see. The desks have no program of their own: they fetch it from the
drum (tools/computer/desks.py fills it).

Under the floor is room for the wires.
"""
import os

import voltaic65
from factory import on_bus, plate
from voltaic65 import KEYS, NET, PORT, SCREEN, clock, memory, plaque, processor, regulators  # noqa: F401
from works import Works, item

F = 2                           # the layer one walks on
WIDE, LONG = 25, 17
NORTH, CARDS, BACK, SOUTH = 2, 8, 10, 16    # walls (z): with the door, with the desks (backplanes behind it), of the plant, the last
TOP = F + 6                     # the uppermost layer of the rooms
BOARD = BACK + 1                # where the switchgear hangs (z)
GROUND = 15                     # where the machines stand (z)
GRID, STORE, WORKS = 19, 12, 5  # the middles of the desks (x)
GATES = (1, WIDE - 2)           # the ways to the plant (x)
IRON, DARK, STONE = 'create:industrial_iron_block', 'create:polished_cut_deepslate', 'create:cut_deepslate_bricks'
PANEL, GLASS, WINDOW = 'create:andesite_casing', 'create:framed_glass', 'create:industrial_iron_window'
LIGHT, WALK = 'ochre_froglight', 'create:polished_cut_andesite'
FAMILY = 'create:electron_tube'
DESKS = {'grid': (GRID, 2), 'store': (STORE, 1), 'works': (WORKS, 3)}
VOLTS, FIRST, SECOND = 1, 2, 3  # the lines of the grid desk's Meter Port
LAMPS, FAN, MILL, HEATER = 1, 2, 3, 4   # the channels of the works desk's Link Port


def terminal():
    return voltaic65.program('TERMINAL')


def store():
    return voltaic65.program('STORE')


def machine(m):
    for desk in DESKS:
        for name in ('power', 'clock', 'processor', 'memory', 'program'):
            m.board(f'{desk} {name}', {'power': 'regulators', 'program': 'store' if desk == 'store' else 'terminal'}.get(name, name))
        m.controls[f'{desk} clock'] = {m.part(f'{desk} clock', 'T'): 0.8}
        more = {'grid': {'keys': KEYS, 'meter': PORT}, 'store': {'drum': PORT}, 'works': {'keys': KEYS, 'link': PORT}}[desk]
        m.bus(*(b for b in m.boards if b.startswith(desk)), **{f'{desk} {k}': v for k, v in {'screen': SCREEN, 'net': NET, **more}.items()})
        m.spare(f'{desk} power.RAW', f'{desk} processor./NMI')
    for r in m.rails.values():
        r.clear()               # (they have it from the slow dynamo)
    m.spare(*(f'{desk} power.{p}' for desk in DESKS for p in ('VCC', 'GND')))


def slot(desk, column, row):
    """A place in a desk's wall: column 0 to 4 from the left, row 0 the uppermost, with the network port."""
    return DESKS[desk][0] + 2 - column, F + 5 - row, CARDS


def desk(s, m, name):
    middle, station = DESKS[name]
    for column in range(5):
        for row in range(5):
            x, y, z = slot(name, column, row)
            s.set(x, y, z, PANEL)
            s.set(x, y, z + 1, 'voltaic:backplane' if row < 4 else IRON)
    for what, *at in (('memory', 0, 1), ('processor', 0, 2), ('power', 0, 3), ('program', 4, 1), ('clock', 4, 2)):
        s.board(f'{name} {what}', m.text(f'{name} {what}'), slot(name, *at), controls=m.controls[f'{name} {what}'])
    for column in (1, 2, 3):
        for row in (1, 2):
            s.set(*slot(name, column, row), 'voltaic:led_screen', facing='north', top=row == 1, bottom=row == 2, left=column == 1, right=column == 3)
    on_bus(s, f'{name} screen', slot(name, 2, 2), SCREEN)
    s.gear(f'{name} net', 'network_port', slot(name, 2, 0), {'Station': station}, facing='north')
    on_bus(s, f'{name} net', slot(name, 2, 0), NET, 2)
    title = {'grid': ('GRID', 'DESK'), 'store': ('STORE', ''), 'works': ('WORKS', 'DESK')}[name]
    x, y, z = slot(name, 1, 0)
    plate(s, *title, (x, y, z - 1), 'north')
    x, y, z = slot(name, 3, 0)
    plate(s, 'STATION', str(station), (x, y, z - 1), 'north')
    if name != 'store':
        s.device(f'{name} keys', 'voltaic:keyboard', slot(name, 2, 3), terminals={w: i for i, w in enumerate(KEYS)}, facing='north')
        s.set(middle, F + 1, CARDS - 1, 'create:red_seat', waterlogged=False)
    port = {'grid': ('meter', None), 'works': ('link', {'Filter': item(FAMILY), 'FilterAmount': 64, 'UpTo': True})}.get(name)
    if port:
        kind, nbt = port
        at = s.port[kind] = slot(name, 1, 3)
        s.set(*at, f'voltaic:{kind}_port', {'id': f'voltaic:{kind}_port', **nbt} if nbt else None, facing='north')
        on_bus(s, f'{name} {kind}', at, PORT)
    # its volts come up inside the wall
    x, _, z = slot(name, 0, 3)
    s.post(f'{name} raw', (x, 1, z))
    s.lay(f'{name} raw.+', f'{name} power.RAW', gauge='MEDIUM')
    s.lay(f'{name} raw.-', f'{name} power.GND', gauge='MEDIUM')


def drum(s):
    """The store's drum, with a motor of its own beside it."""
    with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../computer/desks/drum.bin'), 'rb') as f:
        skin = f.read()
    at = slot('store', 2, 3)
    s.set(*at, 'voltaic:magnetic_drum', {'id': 'voltaic:magnetic_drum', 'Skin': skin}, facing='north')
    on_bus(s, 'store drum', at, PORT)
    s.gear('drum motor', 'dc_motor', slot('store', 3, 3), facing='east')
    s.post('drum post', (STORE - 1, 1, CARDS))
    s.pair('drum post', 'drum motor.a*')


def panel(s, name, x, channel, amps, ohms=None):
    """A machine's breaker, under it the switch that the works desk throws, and for a motor a resistor bank that lets it start gently.
    Its wires come up inside the wall and go down at its foot, to the post `name` out: + is the switch's end, - the bank's."""
    s.gear(f'{name} breaker', 'circuit_breaker', (x, F + 2, BOARD), {'VoltaicSettings': {'Rating': float(amps)}}, face='wall', facing='south',
           open=False, tripped=False)
    s.gear(f'{name} switch', 'solenoid_switch', (x, F + 1, BOARD), face='wall', facing='south', powered=False)
    s.link((x + 1, F + 1, BOARD), channel, hears=True, facing='south')
    s.post(f'{name} in', (x, 1, BACK))
    s.lay(f'house{1 if x < 15 else 2}.+', f'{name} in.+', f'{name} breaker.line', gauge='MEDIUM')
    s.lay(f'{name} breaker.load', f'{name} switch.line', gauge='MEDIUM')
    s.post(f'{name} out', (x, 1, BOARD))
    s.lay(f'{name} switch.load', f'{name} out.+', gauge='MEDIUM')
    if ohms:
        s.gear(f'{name} starter', 'resistor_bank', (x + 2, F + 1, BOARD), {'Setting': float(ohms)}, facing='south', hot=False)
        s.lay(f'{name} switch.load', f'{name} starter.line', gauge='MEDIUM')
        s.lay(f'{name} starter.load', f'{name} out.-', gauge='MEDIUM')
    plate(s, name.upper(), '', (x, F + 3, BOARD), 'south')


def dynamo(s, name, x, rpm):
    """A dynamo and what turns it, with a post under the floor beside it."""
    s.set(x, F + 1, GROUND, 'create:creative_motor', {'id': 'create:creative_motor', 'ScrollValue': rpm}, facing='east')
    s.gear(name, 'dynamo', (x + 1, F + 1, GROUND), facing='east')
    s.post(f'{name} post', (x + 2, 1, GROUND))
    s.pair(f'{name}.a*', f'{name} post', gauge='HEAVY')


def plant(s):
    y, z = F + 1, GROUND
    for i, x in enumerate((6, 12, 18, 21)):
        s.post(f'house{i}', (x, 1, BOARD + 1))
    s.pair('house0', 'house1', 'house2', 'house3', gauge='HEAVY')
    # the grid: two dynamos side by side, each behind its breaker, and what the grid desk reads of them
    for i, (x, line) in enumerate(((3, FIRST), (7, SECOND)), 1):
        name = f'dynamo{i}'
        dynamo(s, name, x, 128)
        s.gear(f'{name} breaker', 'circuit_breaker', (x + 1, F + 2, BOARD), {'VoltaicSettings': {'Rating': 40.0}}, face='wall', facing='south',
               open=False, tripped=False)
        s.post(f'{name} in', (x + 1, 1, BACK))
        s.post(f'{name} out', (x + 1, 1, BOARD))
        s.lay(f'{name} post.+', f'{name} in.+', f'{name} breaker.line', gauge='HEAVY')
        s.lay(f'{name} breaker.load', f'{name} out.+', 'house0.+', gauge='HEAVY')
        s.lay(f'{name} post.-', 'house0.-', gauge='HEAVY')
        s.shows((x + 1, F + 3, BOARD), line, 'voltaic:current', facing='up')
        plate(s, 'DYNAMO', str(i), (x + 1, F + 4, BOARD), 'south')
    s.gear('house volts', 'voltmeter', (6, F + 2, BOARD), face='wall', facing='south')
    s.post('volts in', (6, 1, BACK))
    s.pair('house volts', 'volts in', 'house0')
    s.shows((6, F + 3, BOARD), VOLTS, 'voltaic:voltage', facing='up')
    plate(s, 'GRID', '120 V', (6, F + 4, BOARD), 'south')
    # the slow one, whose field the others feed: twelve volts for the computers
    dynamo(s, 'low dynamo', 11, 12)
    s.post('field', (13, 1, GROUND - 1))
    s.pair('low dynamo.f*', 'field', 'house1')
    s.pair('low dynamo post', 'store raw', gauge='HEAVY')
    s.pair('store raw', 'grid raw', gauge='HEAVY')
    s.pair('store raw', 'works raw', gauge='HEAVY')
    s.pair('house1', 'drum post')
    # the machines, along the wall over against their switches
    panel(s, 'lamps', 10, LAMPS, 15)
    panel(s, 'fan', 12, FAN, 30, 5)
    panel(s, 'mill', 15, MILL, 30, 5)
    panel(s, 'heater', 18, HEATER, 30)
    for name, x, block, props in (('fan', 15, 'create:encased_fan', dict(facing='up')), ('mill', 17, 'create:millstone', {})):
        s.gear(f'{name} motor', 'dc_motor', (x, y, z), facing='up')
        s.set(x, y + 1, z, block, **props)
        s.post(f'{name} foot', (x, 1, z + 1))
        s.post(f'{name} return', (x, 1, z))
        s.lay(f'{name} out.+', f'{name} foot.+', f'{name} motor.f+')
        s.lay(f'{name} out.-', f'{name} foot.-', f'{name} motor.a+', gauge='MEDIUM')
        s.lay(f'{name} motor.f-', f'{name} motor.a-')
        s.lay(f'{name} motor.a-', f'{name} return.-', 'house2.-', gauge='MEDIUM')
    for name, x, top, props in (('heater', 19, 'create:basin', dict(facing='north')), ('kettle', 21, 'water_cauldron', dict(level=3))):
        s.gear(name, 'electric_heater', (x, y, z), facing='north')
        s.set(x, y + 1, z, top, **props)
        s.post(f'{name} foot', (x, 1, z + 1))
        s.pair(name, f'{name} foot', gauge='MEDIUM')
        s.lay(f'{name} foot.-', 'house3.-', gauge='MEDIUM')
    s.lay('heater out.+', 'heater foot.+', gauge='MEDIUM')
    # the kettle is one that no desk has a say in: whoever wants tea throws its switch, in the hall
    s.gear('tea', 'knife_switch', (22, F + 2, CARDS - 1), face='wall', facing='north', open=True)
    plate(s, 'TEA', '17 A', (22, F + 3, CARDS - 1), 'north')
    s.post('tea in', (22, 1, CARDS + 1))
    s.post('tea out', (22, 1, CARDS))
    s.lay('house3.+', 'tea in.+', 'tea.line', gauge='MEDIUM')
    s.lay('tea.load', 'tea out.+', 'kettle foot.+', gauge='MEDIUM')
    # the lamps of the hall: up inside the wall, and along the ceiling
    s.post('lamps foot', (8, 1, CARDS + 1))
    s.post('lamps top', (8, TOP, CARDS + 1), facing='down')
    s.lay('lamps out.+', 'lamps foot.+')
    s.lay('house1.-', 'lamps foot.-')
    row = [f'lamp{i}' for i in range(4)]
    for name, x in zip(row, (8, 3, 16, 21)):
        s.gear(name, 'incandescent_lamp', (x, TOP, 5), facing='down', bulb='120v_100w')
    s.pair('lamps foot', 'lamps top', 'lamp0', 'lamp1')
    s.pair('lamp0', 'lamp2', 'lamp3')


def cable(s):
    """Two wires from port to port, over insulators on top of the wall."""
    for name, x in (('left', 15), ('right', 9)):
        s.post(name, (x, TOP, CARDS))
    for a, b in (('line_a', '-'), ('line_b', '+')):
        s.lay(f'grid net.{a}', f'left.{b}', f'store net.{a}', f'right.{b}', f'works net.{a}')


def shell(s):
    taken = set(s.blocks) | {p for p, _ in s.named.values()}

    def put(x, y, z, block, **props):
        if (x, y, z) not in taken:
            s.set(x, y, z, block, **props)

    middle = WIDE // 2
    for x in range(WIDE):
        for z in range(NORTH, LONG):
            side, end = x in (0, WIDE - 1), z in (NORTH, SOUTH)
            put(x, 0, z, STONE)
            if side or end:
                post = side and end or end and x % 6 == 0 or side and z in (CARDS, BACK)
                door = z == NORTH and abs(x - middle) < 2
                for y in range(1, TOP + 1):
                    if door and F < y < F + 4:
                        continue
                    glass = y in (F + 2, F + 3, F + 4) and (x % 6 in (2, 3, 4) and not door if end else z not in (CARDS - 1, CARDS, CARDS + 1, BACK, BACK + 1))
                    put(x, y, z, STONE if y <= F else IRON if post or y == TOP else WINDOW if glass and not post else PANEL)
            else:
                put(x, F, z, DARK if z in (CARDS - 1, CARDS, CARDS + 1, BACK) and x not in GATES else WALK)
            edge = side or end
            sky = not edge and x % 6 not in (0,) and (z in (4, 6) or z in (12, 13))
            put(x, TOP + 1, z, GLASS if sky else LIGHT if x % 6 == 0 and z in (5, 13) and not edge else STONE)
            if edge:
                put(x, TOP + 2, z, 'create:cut_deepslate_brick_slab', type='bottom', waterlogged=False)
    for x in range(middle - 1, middle + 2):
        for z in range(NORTH):
            s.fill(x, 0, z, x, z, z, STONE)
            s.set(x, z + 1, z, 'create:cut_deepslate_brick_stairs', facing='south', half='bottom', shape='straight', waterlogged=False)
    # between the desks, and between them and the plant; over the desks it is open, and lit from behind
    for x in range(1, WIDE - 1):
        gate = x in GATES
        for y in range(F + 1, TOP + 1):
            if gate and y < F + 4:
                continue
            for z in (CARDS, CARDS + 1, BACK):
                if y < TOP or z == BACK:
                    put(x, y, z, IRON if x in (2, 8, 9, 15, 16, 22) or z == CARDS + 1 or gate else PANEL)
            if y == TOP:
                put(x, y, CARDS + 1, LIGHT if x % 3 == 0 else IRON)
    s.board('name plate', plaque((5, 2.0, 'COMPUTER'), (10, 2.0, 'CENTRE')), (middle, F + 5, NORTH - 1), facing='north', cover='brass')


def schematic(m):
    s = Works('network', (WIDE, TOP + 3, LONG), FAMILY)
    for name in DESKS:
        desk(s, m, name)
    drum(s)
    plant(s)
    cable(s)
    s.connect_links()
    s.signs = {'dynamo1 breaker.load': ('+120V', 'up'), 'dynamo1.a-': ('0V', 'down'), 'low dynamo.a+': ('+12V', 'up'),
               'grid net.line_a': ('LINE A', 'up'), 'grid net.line_b': ('LINE B', 'down')}
    s.beside = [('dynamo2', 'dynamo1'), ('house volts', 'dynamo1'), ('low dynamo', 'dynamo1')]
    shell(s)

    s.says('store screen', 'LOADS DESK2', 2400)
    s.says('grid screen', 'THE GRID DESK IS OPEN', 6000)
    s.says('works screen', r'4 +HEATER +RUNS', 4000)
    s.use('tea')
    s.says('grid screen', 'TOO MUCH', 1200)
    s.says('works screen', r'4 +HEATER +WAITS', 1200)
    s.use('tea')
    s.says('works screen', r'4 +HEATER +RUNS', 1200)
    return s
