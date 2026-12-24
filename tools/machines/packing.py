"""A packing line: a belt fills a box, the counter stops it when the box is full, and a Packager wraps it.

The number of items to a box is set with a key. A Content Observer over the funnel gives a pulse for every
item that goes into the box; a comparator behind the lamp stops the belt's clutch and works the Packager.
The motor hangs on a contactor of its own, 120 V, which a transistor closes through an optocoupler.
"""
from common import digit, digit_green, digit_yellow  # noqa: F401
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')


def counter():
    """Counts the observer's pulses up to the box size, then says FULL for two seconds, deaf meanwhile, and starts again."""
    b = Board('Packing counter', 5, 4, FOUR)
    b.part('REDSTONE_RELAY', ['vcc', 'item'])
    b.r('10k', 'item', 'gnd')
    b.part('QUAD_SCHMITT_NAND', {'1A': 'item', '1B': '/full', '1Y': 'step', '2A': 'full', '2B': 'late', '2Y': '/done',
                                 '3A': '/done', '3B': 'on', '3Y': 'clear', '4A': 'full', '4B': 'vcc', '4Y': '/full'})
    b.part('DECADE_COUNTER', {'CKA': 'step', 'CKB': 'q0', 'QA': 'q0', 'QB': 'q1', 'QC': 'q2', 'QD': 'q3', 'NC': None,
                              'R01': 'clear', 'R02': 'clear', 'R91': 'gnd', 'R92': 'gnd'})
    b.part('MAGNITUDE_COMPARATOR', {**{f'A{i}': f'q{i}' for i in range(4)}, **{f'B{i}': f's{i}' for i in range(4)}, 'IN=': 'vcc',
                                    'IN<': 'gnd', 'IN>': 'gnd', 'OUT=': 'full', 'OUT<': None, 'OUT>': None})
    b.r('100k', 'full', 'late')
    b.d('late', 'full')
    b.part('ELECTROLYTIC', ['late', 'gnd'], '22u')
    b.r('100k', 'vcc', 'on')
    b.part('ELECTROLYTIC', ['on', 'gnd'], '4.7u')
    for i in range(4):
        b.d(f'q{i}', 'some')
    b.r('10k', 'some', 'gnd')
    b.outs('full', 'q0', 'q1', 'q2', 'q3', 'some')
    b.ins('s0', 's1', 's2', 's3')
    b.power()
    return b


def size():
    """How many to a box, 1 to 9. At 0, as it wakes up, the line stands still."""
    b = Board('Packing size', 5, 4, FOUR)
    b.part('BUTTON', ['vcc', 'key'], at=(7, 5, 0))
    b.label(7, 5, '+')
    b.label(8, 12, 'PER BOX', size=1.9)
    b.r('10k', 'key', 'gnd')
    b.part('COUNTER_4BIT', {'CLK': 'key', '/CLR': 'on', '/LOAD': '/nine', 'ENP': 'vcc', 'ENT': 'vcc', **{c: 'gnd' for c in 'ABCD'},
                            'QA': 's0', 'QB': 's1', 'QC': 's2', 'QD': 's3', 'RCO': None})
    b.part('TRIPLE_NAND3', {'1A': 's0', '1B': 's3', '1C': 'vcc', '1Y': '/nine', '2A': 'gnd', '2B': 'gnd', '2C': 'gnd', '2Y': None,
                            '3A': 'gnd', '3B': 'gnd', '3C': 'gnd', '3Y': None})
    b.r('100k', 'vcc', 'on')
    b.part('ELECTROLYTIC', ['on', 'gnd'], '4.7u')
    b.outs('s0', 's1', 's2', 's3')
    b.power()
    return b


def packed():
    """Boxes sent, to 99: one for every time the count goes back to nothing."""
    b = Board('Packing total', 5, 4, FOUR)
    b.part('BUTTON', ['vcc', 'clear'], at=(7, 5, 0))
    b.label(7, 5, 'CLEAR')
    b.label(8, 12, 'BOXES', size=2)
    b.part('ELECTROLYTIC', ['vcc', 'clear'], '10u')
    b.r('47k', 'clear', 'gnd')
    for n, clock in (('u', 'some'), ('t', 'u3')):
        b.part('DECADE_COUNTER', {'CKA': clock, 'CKB': f'{n}0', **{f'Q{c}': f'{n}{i}' for i, c in enumerate('ABCD')}, 'NC': None,
                                  'R01': 'clear', 'R02': 'clear', 'R91': 'gnd', 'R92': 'gnd'})
        b.outs(*(f'{n}{i}' for i in range(4)))
    b.ins('some')
    b.power()
    return b


def light():
    """Green while the belt runs, red while a box is changed; the comparator behind it reads HALT."""
    b = Board('Packing light', 5, 2)
    b.part('QUAD_BUFFER', {'1/OE': 'gnd', '1A': 'full', '1Y': 'halt', '2/OE': 'gnd', '2A': 'full', '2Y': 'r',
                           '3/OE': 'full', '3A': 'vcc', '3Y': 'g', '4/OE': 'vcc', '4A': 'gnd', '4Y': None})
    b.led('green', 'lg', 'gnd', at=(4, 4, 0))
    b.led('red', 'lr', 'gnd', at=(10, 4, 0))
    b.label(4, 9, 'RUN', size=1.6)
    b.label(10, 9, 'FULL', size=1.6)
    b.r('330', 'g', 'lg')
    b.r('330', 'r', 'lr')
    b.outs('halt')
    b.ins('full')
    b.power()
    return b


def drive():
    """Closes the motor's contactor while the five volts are there. Light is all that crosses to the 120 V side."""
    b = Board('Packing drive', 120, 2)
    b.part('OPTOCOUPLER', {'A': 'a', 'K': 'gnd', 'C': 'v15', 'E': 'gate'}, 100)
    b.r('330', 'on', 'a')
    b.r('100k', 'vcc', 'v15')
    b.part('TVS', ['v15', 'gnd'], 15)
    b.r('100k', 'gate', 'gnd')
    b.part('IGBT', {'G': 'gate', 'C': 'coil', 'E': 'gnd'}, 5)
    b.d('coil', 'vcc')
    b.pin('IN', 'on', 'ON')
    b.outs('coil')
    b.power()
    return b


def machine(m):
    for n in ('counter', 'size', 'packed', 'light', 'drive'):
        m.board(n, n)
    m.board('count', 'digit')
    m.board('per', 'digit_green')
    m.board('tens', 'digit_yellow')
    m.board('units', 'digit_yellow')
    for i in range(4):
        m.net(f'counter.Q{i}', f'count.D{i}')
        m.net(f'size.S{i}', f'counter.S{i}', f'per.D{i}')
        m.net(f'packed.U{i}', f'units.D{i}')
        m.net(f'packed.T{i}', f'tens.D{i}')
    m.net('counter.SOME', 'packed.SOME')
    m.net('counter.FULL', 'light.FULL')
    m.high('count.LIT', 'per.LIT', 'tens.LIT', 'units.LIT', 'drive.ON')
    m.spare('light.HALT')
    m.other('mains', 120)
    m.rails['vcc'].remove('drive.VCC')
    m.low('mains.-')
    m.load('coil', 480)
    m.net('mains.+', 'drive.VCC', 'coil.+')
    m.net('drive.COIL', 'coil.-')


def schematic(m):
    """The line runs in a niche above the counter's panel: barrel, funnel, belt, funnel, box, Packager, hopper, barrel."""
    case, trim = 'create:andesite_casing', 'create:industrial_iron_block'
    s = Schematic('packing', (10, 7, 7))
    s.cabinet(0, 0, 1, 9, 6, 6, wall=case, trim=trim)
    # the way of the goods, right to left as the machine sees it
    s.set(8, 4, 1, 'barrel', facing='north', open=False)
    for x in range(3, 8):
        s.set(x, 3, 1, 'create:belt', facing='west', part={7: 'start', 3: 'end'}.get(x, 'middle'), slope='horizontal', casing=False,
              waterlogged=False)
        s.set(x, 4, 1, 'air')
        s.fill(x, 3, 2, x, 4, 2, case)
    s.set(7, 4, 1, 'create:andesite_belt_funnel', facing='west', shape='retracted', powered=False, waterlogged=False)
    s.set(3, 4, 1, 'create:andesite_belt_funnel', facing='east', shape='retracted', powered=False, waterlogged=False)
    s.set(2, 4, 1, 'barrel', facing='north', open=False)
    s.set(2, 3, 1, 'create:packager', facing='down', linked=False, powered=False)
    s.set(2, 2, 1, 'hopper', facing='down', enabled=True)
    s.set(2, 1, 1, 'barrel', facing='north', open=False)
    s.set(3, 5, 1, 'create:content_observer', facing='north', target='floor', powered=False)
    s.board('counter', m.text('counter'), (3, 5, 2))
    # the light, and what the comparator behind it works: a block between the Packager and the clutch
    s.board('light', m.text('light'), (1, 4, 0), cover='andesite')
    s.comparator((1, 4, 2), 'north')
    s.fill(1, 3, 2, 1, 3, 4, case)
    s.set(1, 4, 3, case)
    s.fill(2, 2, 2, 2, 2, 4, case)
    s.dust((1, 4, 4), (2, 3, 4), (2, 3, 3))
    s.set(2, 3, 2, case)
    # a quarter of the motor's speed, through the clutch, to the belt's last pulley
    s.set(3, 3, 2, 'create:clutch', axis='z', powered=False)
    s.set(3, 3, 3, 'create:large_cogwheel', axis='z', waterlogged=False)
    s.set(4, 4, 3, 'create:cogwheel', axis='z', waterlogged=False)
    s.set(4, 4, 4, 'create:large_cogwheel', axis='z', waterlogged=False)
    s.set(5, 3, 4, 'create:cogwheel', axis='z', waterlogged=False)
    s.device('motor', 'voltaic:dc_motor', (5, 3, 5), facing='north', terminals={'a+': 0, 'a-': 1, 'f+': 2, 'f-': 3})
    # the panel
    s.pilot('pilot', (8, 2, 0), 'amber', m.volts)
    lever = (8, 1, 0)
    s.set(*lever, 'lever', face='wall', facing='north', powered=False)
    for name, x, y in (('count', 7, 2), ('per', 6, 2), ('size', 5, 2), ('tens', 7, 1), ('units', 6, 1), ('packed', 5, 1)):
        s.board(name, m.text(name), (x, y, 0), cover='andesite')
    s.source('ps', (8, 1, 2), m.volts)
    s.source('mains', (7, 1, 5), 120, redstone=False)
    s.source('armature', (6, 1, 5), 120, redstone=False, ohms=1.5)  # soft: the motor starts at 60 A instead of 400
    s.device('coil', 'voltaic:contactor', (5, 1, 5), face='wall', facing='north', powered=False, normally_closed=False,
             terminals={'+': 0, '-': 1, 'line': 2, 'load': 4})
    s.board('drive', m.text('drive'), (4, 1, 5))
    s.cells = [(x, y, z) for z in (2, 3, 4) for y in (1, 2) for x in range(7, 2, -1)]
    s.wire_machine(m)
    s.net('ps.+', 'pilot.+')
    s.net('ps.-', 'pilot.-')
    s.net('armature.+', 'coil.line', gauge='MEDIUM')
    s.net('coil.load', 'motor.a-', gauge='MEDIUM')  # crossed, which turns it the way the belt runs
    s.net('motor.a+', 'armature.-', gauge='MEDIUM')
    s.net('mains.+', 'motor.f+')
    s.net('mains.-', 'motor.f-', 'armature.-')

    s.use(lever)
    s.digits(['count', 'per'], '00', 60)
    s.digits(['tens', 'units'], '00', 60)
    s.put((8, 4, 1), 'apple', 64)
    s.wait(40)
    for n in range(1, 4):
        s.key('size', '+')
        s.digits(['per'], str(n), 40)
        s.wait(8)
    s.digits(['count'], '3', 400)
    s.state((3, 3, 2), 'powered', True, 10)
    s.digits(['units'], '1', 100)
    s.digits(['count'], '3', 400)
    s.digits(['units'], '2', 100)
    return s
