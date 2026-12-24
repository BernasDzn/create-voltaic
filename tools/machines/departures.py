"""A departure board for four platforms, and the desk that sets it from across the station, over eight data wires used both ways.

At the desk the number of a train is made with two keys. SET, then a platform's key, sends it up the wires
into that platform's register; at LOOK the same key has the register send its number back down them, and the
desk shows what stands on the board.
"""
from common import digit, digit_yellow, plate  # noqa: F401
from keys import pad
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')


def desk():
    return pad('Departures desk', ('t', 'u', 'p1', 'p2', 'p3', 'p4'), ('10+', '1+', '1', '2', '3', '4'))


def mode():
    b = Board('Departures mode', 5, 1)
    b.part('SLIDE_SWITCH', [None, 'look', 'vcc'], at=(6, 5, 0))
    b.label(2, 5, 'SET', size=1.5)
    b.label(13, 5, 'LOOK', size=1.5)
    b.label(7, 11, 'TRAIN', size=2.2)
    b.r('10k', 'look', 'gnd')
    b.outs('look')
    b.power()
    return b


def entry():
    """The number made at the desk, on the wires except while something is looked up."""
    b = Board('Departures entry', 5, 4, FOUR)
    for n, key in (('u', 'u'), ('t', 't')):
        b.part('DECADE_COUNTER', {'CKA': key, 'CKB': f'{n}0', **{f'Q{c}': f'{n}{i}' for i, c in enumerate('ABCD')}, 'NC': None,
                                  'R01': 'on', 'R02': 'on', 'R91': 'gnd', 'R92': 'gnd'})
    b.part('OCTAL_BUFFER', {'1/OE': 'look', '2/OE': 'look', **{f'{k}A{i + 1}': f'{n}{i}' for k, n in ((1, 'u'), (2, 't')) for i in range(4)},
                            **{f'{k}Y{i + 1}': f'd{i + j}' for k, j in ((1, 0), (2, 4)) for i in range(4)}})
    b.part('RESISTOR_NETWORK', {'COM': 'gnd', **{f'{i + 1}': f'd{i}' for i in range(8)}}, '10k')  # nobody on the wires: 00
    b.c('4.7u', 'vcc', 'on')
    b.r('47k', 'on', 'gnd')
    b.ins('t', 'u', 'look')
    b.outs(*(f'd{i}' for i in range(8)))
    b.power()
    return b


def select():
    """Which platform, and whether to write it (as its key is let go) or read it (while it is held)."""
    b = Board('Departures select', 5, 4, FOUR)
    for i in range(4):
        for bit in range(2):
            if i >> bit & 1:
                b.d(f'p{i + 1}', f'a{bit}')
        b.d(f'p{i + 1}', 'any')
    for n in ('a0', 'a1', 'any'):
        b.r('10k', n, 'gnd')
    b.part('QUAD_NAND', {'1A': 'look', '1B': 'vcc', '1Y': 'set', '2A': 'any', '2B': 'set', '2Y': '/w', '3A': 'any', '3B': 'look', '3Y': '/r',
                         '4A': 'gnd', '4B': 'gnd', '4Y': None})
    b.part('DUAL_DECODER_2TO4', {'1/G': '/w', '2/G': '/r', '1A': 'a0', '1B': 'a1', '2A': 'a0', '2B': 'a1',
                                 **{f'1/Y{i}': f'/w{i + 1}' for i in range(4)}, **{f'2/Y{i}': f'/r{i + 1}' for i in range(4)}})
    b.ins('p1', 'p2', 'p3', 'p4', 'look')
    b.outs(*(f'/{k}{i}' for k in 'wr' for i in range(1, 5)))
    b.power()
    return b


def platform():
    """Keeps its number when /W comes back up, and answers with it while /R is low."""
    b = Board('Departures platform', 5, 4, FOUR)
    b.part('OCTAL_FLIP_FLOP', {'/OE': 'gnd', 'CLK': '/w', **{f'D{i + 1}': f'd{i}' for i in range(8)}, **{f'Q{i + 1}': f'q{i}' for i in range(8)}})
    b.part('BUS_TRANSCEIVER', {'DIR': 'vcc', '/OE': '/r', **{f'A{i + 1}': f'q{i}' for i in range(8)}, **{f'B{i + 1}': f'd{i}' for i in range(8)}})
    b.ins('/w', '/r')
    b.outs(*(f'q{i}' for i in range(8)), *(f'd{i}' for i in range(8)))
    b.power()
    return b


def machine(m):
    m.board('desk', 'desk')
    m.board('mode', 'mode')
    m.board('entry', 'entry')
    m.board('select', 'select')
    m.board('tens', 'digit')
    m.board('units', 'digit')
    m.net('desk.T', 'entry.T')
    m.net('desk.U', 'entry.U')
    m.net('mode.LOOK', 'entry.LOOK', 'select.LOOK')
    for i in range(1, 5):
        m.net(f'desk.P{i}', f'select.P{i}')
        m.board(f'platform{i}', 'platform')
        m.board(f'name{i}', 'plate', [(8, 6, 0, 1.5, f'PLATFORM {i}')])
        m.board(f'tens{i}', 'digit_yellow')
        m.board(f'units{i}', 'digit_yellow')
        m.net(f'select./W{i}', f'platform{i}./W')
        m.net(f'select./R{i}', f'platform{i}./R')
        for bit in range(4):
            m.net(f'platform{i}.Q{bit}', f'units{i}.D{bit}')
            m.net(f'platform{i}.Q{bit + 4}', f'tens{i}.D{bit}')
        m.high(f'tens{i}.LIT', f'units{i}.LIT')
    m.high('tens.LIT', 'units.LIT')
    for bit in range(8):
        m.net(f'entry.D{bit}', f'{("units", "tens")[bit // 4]}.D{bit % 4}', *(f'platform{i}.D{bit}' for i in range(1, 5)))
    m.spare('desk.ANY')


def schematic(m):
    """The desk, and the board on its girders across the station."""
    brass = 'create:brass_casing'
    s = Schematic.cased('departures', m, (('*', 'tens', 'units'), ('|', 'desk', 'mode')), 'brass', brass, at=(13, 0, 0), size=(18, 8, 4))
    s.board('entry', m.text('entry'), s.cell())
    s.board('select', m.text('select'), s.cell())
    s.cabinet(0, 2, 1, 4, 7, 3, wall=brass)
    for x in (0, 4):
        s.fill(x, 0, 2, x, 1, 2, 'create:metal_girder', axis='y', bottom=True, top=True, x=False, z=False, waterlogged=False)
    for i in range(1, 5):
        for x, what in ((3, 'name'), (2, 'tens'), (1, 'units')):
            s.board(f'{what}{i}', m.text(f'{what}{i}'), (x, 7 - i, 0), cover='brass')
        s.board(f'platform{i}', m.text(f'platform{i}'), (2, 7 - i, 2))
    s.wire_machine(m)
    s.net('ps.+', 'pilot.+')
    s.net('ps.-', 'pilot.-')

    def shows(i, number):
        s.digits([f'tens{i}', f'units{i}'], number, 60)

    def keys(*names):
        for k in names:
            s.key('desk', k)
            s.wait(10)
    s.use(s.lever)
    s.wait(30)
    s.digits(['tens', 'units'], '00', 20)
    keys('10+', '10+', '1+', '1+', '1+', '1')
    shows(1, '23')
    keys('10+', '1+', '1+', '3')
    shows(3, '35')
    shows(1, '23')
    keys('10+', '2')
    shows(2, '45')
    slide = m.part('mode', 'SL')
    s.turn_to('mode', slide, 1)
    s.digits(['tens', 'units'], '00', 20)
    s.key('desk', '1')
    s.digits(['tens', 'units'], '23', 10)
    s.digits(['tens', 'units'], '00', 20)
    s.key('desk', '3')
    s.digits(['tens', 'units'], '35', 10)
    s.wait(10)
    s.turn_to('mode', slide, 0)
    s.digits(['tens', 'units'], '45', 20)
    for i, number in enumerate(('23', '45', '35', '(00|__)'), 1):
        shows(i, number)
    return s
