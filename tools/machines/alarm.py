"""A burglar alarm for a shop: a mat by the door and a cash box, each on a loop of its own.

A loop rests at half the supply. Closed by its sensor, or cut, it trips: its lamp latches, the
siren sounds and the strobe on the roof flashes until the alarm is switched off. TRIPPED stays
lit after that, power cut or not, until somebody clears it.
"""
from pcb import Board
from schematic import Schematic


def zone():
    """What stands by the sensor: a resistor, and a reed over it that closes on redstone."""
    b = Board('Alarm zone', 5, 1)
    b.r('10k', 'loop', 'gnd')
    b.part('REDSTONE_RELAY', ['loop', 'gnd'])
    b.ins('loop')
    b.pin('GND', 'gnd', 'GND')
    return b


def loops():
    """Two windows of two comparators; either side of a window pulls its trip line low."""
    b = Board('Alarm loops', 5, 2)
    b.r('10k', 'vcc', 'hi')
    b.r('20k', 'hi', 'lo')
    b.r('10k', 'lo', 'gnd')
    b.part('COMPARATOR_QUAD', {'VCC': 'vcc', 'GND': 'gnd', '1IN+': 'a', '1IN-': 'lo', '1OUT': 't1', '2IN+': 'hi', '2IN-': 'a', '2OUT': 't1',
                               '3IN+': 'c', '3IN-': 'lo', '3OUT': 't2', '4IN+': 'hi', '4IN-': 'c', '4OUT': 't2'})
    for loop, trip in (('a', 't1'), ('c', 't2')):
        b.r('10k', 'vcc', loop)
        b.c('1u', loop, 'gnd')         # a blink of the lights isn't a burglar
        b.r('10k', 'vcc', trip)
    b.pin('OUT', 'a', 'LOOP1')
    b.pin('OUT', 'c', 'LOOP2')
    b.outs('t1', 't2')
    b.power()
    return b


def arm():
    b = Board('Alarm switch', 5, 1)
    b.part('SLIDE_SWITCH', [None, 'feed', 'vcc'], at=(6, 6, 0))
    b.label(3, 10, 'OFF', size=1.8)
    b.label(12, 10, 'ON', size=1.8)
    b.label(8, 13, 'ALARM', size=2)
    b.led('green', 'a', 'gnd', at=(7, 2, 0))
    b.r('330', 'feed', 'a')
    b.outs('feed')
    b.power()
    return b


def zones():
    """A thyristor for each loop: one pulse and it holds its lamp by itself, as long as FEED lasts."""
    b = Board('Alarm lamps', 5, 2)
    for i, x in ((1, 4), (2, 11)):
        b.led('red', f'l{i}', f'a{i}', at=(x, 4, 0))
        b.r('150', 'feed', f'l{i}')
        b.part('SCR', {'G': f'g{i}', 'A': f'a{i}', 'K': 'gnd'}, '1m')
        b.r('4.7k', f'g{i}', 'gnd')
        b.part('PNP', {'B': f'b{i}', 'C': f'c{i}', 'E': 'feed'}, 200)
        b.r('10k', f't{i}', f'b{i}')
        b.r('1k', f'c{i}', f'g{i}')
        b.d('any', f'a{i}')
    b.label(4, 8, 'MAT', size=1.8)
    b.label(11, 8, 'BOX', size=1.8)
    b.part('PNP', {'B': 'ab', 'C': 'alarm', 'E': 'feed'}, 200)
    b.r('4.7k', 'any', 'ab')
    b.r('47k', 'feed', 'any')
    b.r('10k', 'alarm', 'gnd')
    b.outs('alarm')
    b.ins('t1', 't2', 'feed')
    b.pin('GND', 'gnd', 'GND')
    return b


def siren():
    """Once a second the timer gives the Darlington its base: two buzzers, and the strobe."""
    b = Board('Alarm siren', 5, 2)
    b.part('TIMER', {'TRIG': 'c', 'THR': 'c', 'DIS': 'd', 'CTRL': 'v', '/RST': 'alarm', 'OUT': 'strobe'})
    b.r('22k', 'vcc', 'd')
    b.r('47k', 'd', 'c')
    b.part('ELECTROLYTIC', ['c', 'gnd'], '10u')
    b.c('10n', 'v', 'gnd')
    b.part('DARLINGTON', {'B': 'b', 'C': 'coil', 'E': 'gnd'}, 2000)
    b.r('2.2k', 'strobe', 'b')
    b.part('BUZZER', ['vcc', 'coil'], 4, at=(2, 5, 0))
    b.part('BUZZER', ['vcc', 'coil'], 5, at=(10, 5, 0))
    b.d('coil', 'vcc')
    b.part('ELECTROLYTIC', ['vcc', 'gnd'], '22u')
    b.outs('strobe')
    b.ins('alarm')
    b.power()
    return b


def memory():
    """The one part of the alarm with a battery: Schottky diodes feed its latch from whichever is higher."""
    b = Board('Alarm memory', 5, 4, ('gnd', 'vcc'))
    b.part('COIN_CELL', ['cell', 'gnd'], 3)
    b.part('SCHOTTKY', ['cell', 'keep'])
    b.part('SCHOTTKY', ['vcc', 'keep'])
    b.part('DUAL_JK', {'VCC': 'keep', 'SET1': 'alarm', 'RST1': 'clear', 'Q1': 'q', '/Q1': None, 'Q2': None, '/Q2': None})
    b.part('BUTTON', ['keep', 'clear'], at=(7, 11, 0))
    b.label(7, 11, 'CLEAR')
    b.r('100k', 'clear', 'gnd')
    b.led('yellow', 'l', 'n', at=(3, 3, 0))
    b.label(10, 3, 'TRIPPED', size=1.6)
    b.r('330', 'vcc', 'l')
    b.part('NMOS', {'G': 'q', 'D': 'n', 'S': 'gnd'}, 1.5)
    b.ins('alarm')
    b.pin('OUT', 'q', 'TRIPPED')
    b.power()
    return b


def machine(m):
    for n in ('arm', 'zones', 'memory', 'siren', 'loops'):
        m.board(n, n)
    for i in (1, 2):
        m.board(f'zone{i}', 'zone')
        m.net(f'loops.LOOP{i}', f'zone{i}.LOOP')
        m.net(f'loops.T{i}', f'zones.T{i}')
    m.net('arm.FEED', 'zones.FEED')
    m.net('zones.ALARM', 'siren.ALARM', 'memory.ALARM')
    m.spare('siren.STROBE', 'memory.TRIPPED')


def schematic(m):
    case = 'create:andesite_casing'
    s = Schematic.cased('alarm', m, (('memory', 'siren', '*'), ('arm', 'zones', '|')), 'railway', case, at=(0, 1, 3), size=(5, 5, 7))
    s.fill(0, 0, 0, 4, 0, 6, 'polished_andesite')
    s.fill(0, 1, 0, 4, 1, 3, 'smooth_stone')
    # the sensors' boards lie under the floor, each below the block that its sensor powers
    for zone, x in (('zone1', 3), ('zone2', 1)):
        s.board(zone, m.text(zone), (x, 0, 1), face='floor')
    s.set(3, 2, 1, 'oak_pressure_plate', powered=False)
    s.set(1, 2, 1, 'trapped_chest', {'id': 'minecraft:trapped_chest'}, facing='north', type='single', waterlogged=False)
    # the strobe, on the roof over the siren
    s.comparator(s.cell((2, 3, 5)), 'north')
    s.set(*s.cell((2, 2, 5)), case)
    s.set(2, 4, 6, 'redstone_lamp', lit=False)
    s.stow(m)
    s.use(s.lever)
    s.wait(30)
    s.level('zones.ALARM', -1, 1, 1)
    s.turn_to('arm', 0, 1)
    s.wait(40)
    s.level('zones.ALARM', -1, 1, 1)
    s.drop((3, 2, 1), 'stone')
    s.level('zones.ALARM', 3, 6, 40)
    s.state((2, 4, 6), 'lit', True, 20)
    s.state((2, 4, 6), 'lit', False, 20)
    s.state((2, 4, 6), 'lit', True, 20)
    s.level('memory.TRIPPED', 3, 6, 1)
    s.turn_to('arm', 0, 0)
    s.level('zones.ALARM', -1, 1, 20)
    s.wait(20)
    s.level('memory.TRIPPED', 3, 6, 1)
    s.key('memory', 'CLEAR')
    s.level('memory.TRIPPED', -1, 1, 20)
    return s
