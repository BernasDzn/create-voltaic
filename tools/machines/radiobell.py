"""A radio call bell: press the button at the gate and the bell in the house rings, with nothing but air between them.

A quartz crystal holds the sender on 620 kHz; the receiver is a crystal set that switches a transistor.
"""
from pcb import Board
from schematic import Schematic


def sender():
    """A JFET keeps the quartz ringing while the button's charge lasts, and a transistor drives the aerial with it."""
    b = Board('Bell sender', 12, 4, ('gnd', None))
    b.part('BUTTON', ['vcc', 'key'], at=(4, 11, 0))
    b.label(4, 11, 'RING')
    b.part('RF_AMMETER', ['a', 'aer'], 1, at=(4, 4, 0))
    b.part('COIL', ['t', 'a'], '2.2m', at=(11, 4, 0))
    b.label(12, 8, 'TUNE', size=1.6)
    b.r('22', 'key', 'run')
    b.part('ELECTROLYTIC', ['run', 'gnd'], '100u')
    b.r('2.2k', 'run', 'gnd')
    b.r('470', 'run', 'd')              # (a coil here, and the transistor below goes on by itself on another wave)
    b.c('100n', 'run', 'gnd')
    b.part('JFET', {'G': 'g', 'D': 'd', 'S': 'gnd'}, 2)
    b.part('QUARTZ', ['d', 'g'], 620e3)
    b.c('100p', 'd', 'gnd')
    b.c('47p', 'g', 'gnd')
    b.r('1M', 'g', 'gnd')
    b.c('1n', 'd', 'b')
    b.r('470', 'b', 'gnd')
    b.part('NPN', {'B': 'b', 'C': 'pa', 'E': 'gnd'}, 200)
    b.part('INDUCTOR', ['vcc', 'pa'], '1m')
    b.c('10n', 'pa', 't')
    b.c('100n', 'vcc', 'gnd')
    b.led('red', 'l', 'gnd', at=(11, 12, 0))
    b.r('2.2k', 'run', 'l')
    b.pin('AERIAL', 'aer', 'AERIAL')
    b.pin('EARTH', 'gnd', 'EARTH')
    b.power()
    return b


def receiver():
    """The Crystal Carrier Receiver of the radio layouts, for 12 V: a carrier takes OUT high."""
    b = Board('Bell receiver', 12, 4, ('gnd', None))
    b.part('COIL', ['aer', 'gnd'], '350u')
    b.part('VARCAP', ['aer', 'gnd'], '500p', at=(11, 5, 0))
    b.label(12, 9, 'TUNE', size=1.6)
    b.c('10n', 'aer', 'b0')
    b.part('NPN', {'B': 'b0', 'C': 'vcc', 'E': 'e0'}, 100)
    b.r('1M', 'vcc', 'b0')
    b.r('470k', 'b0', 'gnd')
    b.r('47k', 'e0', 'gnd')
    b.r('2.2M', 'vcc', 'bias')
    b.part('NPN', {'B': 'bias', 'C': 'bias', 'E': 'gnd'}, 100)
    b.c('100n', 'bias', 'gnd')
    b.c('10n', 'e0', 'det')
    b.r('10k', 'det', 'bias')
    b.part('CRYSTAL', ['det', 'on'])
    b.c('10n', 'on', 'gnd')
    b.r('470k', 'on', 'bias')
    b.part('NPN', {'B': 'on', 'C': 'c1', 'E': 'gnd'}, 100)
    b.r('47k', 'vcc', 'c1')
    b.c('22n', 'c1', 'gnd')
    b.part('PNP', {'B': 'b2', 'C': 'ring', 'E': 'vcc'}, 100)
    b.r('100k', 'c1', 'b2')
    b.r('10k', 'ring', 'gnd')
    b.led('green', 'l', 'gnd', at=(4, 5, 1))
    b.r('2.2k', 'ring', 'l')
    b.c('100n', 'vcc', 'gnd')
    b.outs('ring')
    b.pin('AERIAL', 'aer', 'AERIAL')
    b.pin('EARTH', 'gnd', 'EARTH')
    b.power()
    return b


def machine(m):
    m.volts = 12
    m.board('sender', 'sender')
    m.board('receiver', 'receiver')
    for name in ('sender', 'receiver'):
        m.spare(f'{name}.AERIAL', f'{name}.EARTH')   # the masts and stakes are the schematic's business
    m.spare('receiver.RING')


MAST = 4


def _station(s, m, name, x0, x, cover, wall, trim, y=1, controls=None):
    """A box with the board on its front at column x; beside it, inside, the stake in its clay, and the mast on the roof."""
    s.cabinet(x0, 0, 1, x0 + 3, 2, 3, wall=wall, trim=trim)
    s.board(name, m.text(name), (x, y, 0), cover=cover, controls=controls)
    far = x0 + 1 if x == x0 + 2 else x0 + 2
    s.set(far, 0, 2, 'clay')
    s.device(f'{name} stake', 'voltaic:earth_stake', (far, 1, 2), terminals={'earth': 0}, waterlogged=False)
    for k in range(MAST):
        s.set(far, 3 + k, 2, 'voltaic:aerial_mast', waterlogged=False)
    s.device(f'{name} aerial', 'voltaic:aerial_insulator', (far, 3 + MAST, 2), terminals={'eye': 0}, facing='up', waterlogged=False)
    s.source(f'{name} supply', (x, 1, 2), m.volts, redstone=False)
    s.net(f'{name}.AERIAL', f'{name} aerial.eye')
    s.net(f'{name}.EARTH', f'{name} stake.earth')
    s.net(f'{name}.VCC', f'{name} supply.+')
    s.net(f'{name}.GND', f'{name} supply.-')


def schematic(m):
    """Two posts, seventeen blocks apart here; they may stand much further."""
    s = Schematic('radiobell', (21, 4 + MAST, 4))
    _station(s, m, 'sender', 0, 2, 'andesite', 'create:andesite_casing', 'stripped_spruce_log', controls={m.part('sender', 'TC'): 0.7})
    _station(s, m, 'receiver', 17, 18, 'copper', 'create:copper_casing', 'polished_deepslate', y=2, controls={m.part('receiver', 'VC'): 0.63})
    s.comparator((18, 2, 1), 'north')
    s.set(18, 2, 2, 'create:copper_casing')
    s.set(18, 3, 2, 'bell', attachment='floor', facing='north', powered=False)
    s.wait(60)
    s.level('receiver.RING', -1, 1, 1)
    s.state((18, 3, 2), 'powered', False, 1)
    s.key('sender', 'RING')
    s.state((18, 3, 2), 'powered', True, 40)
    s.state((18, 3, 2), 'powered', False, 80)
    return s
