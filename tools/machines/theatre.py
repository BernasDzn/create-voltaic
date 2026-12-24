"""A theatre's sign: lights that run round its edge, or sparkle, at the pace of a knob.

Seven channels work four lights each. Running, a register passes one bit along and takes in a new one when
the last has left; sparkling, it takes in the opposite of its last two bits' difference, which looks like
chance and repeats after 127 steps.
"""
from common import LAMP_OHMS
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')
WIDE, HIGH = 11, 5
NAME = 'VOLTAIC'


def control():
    b = Board('Theatre control', 12, 2)
    b.part('POT', ['x', 'c', 'c'], '100k', at=(6, 5, 0))
    b.label(8, 9, 'SPEED', size=1.6)
    b.part('SLIDE_SWITCH', [None, 'mode', 'vcc'], at=(6, 13, 0))
    b.label(2, 13, 'RUN', size=1.2)
    b.label(13, 13, 'SPARKLE', size=1.2)
    b.r('10k', 'mode', 'gnd')
    b.part('TIMER', {'TRIG': 'c', 'THR': 'c', 'DIS': 'd', 'CTRL': 'v', '/RST': 'vcc', 'OUT': 'step'})
    b.r('10k', 'vcc', 'd')
    b.r('22k', 'd', 'x')
    b.part('ELECTROLYTIC', ['c', 'gnd'], '4.7u')
    b.c('10n', 'v', 'gnd')
    b.outs('step', 'mode')
    b.power()
    return b


def sequence():
    b = Board('Theatre sequence', 12, 4, FOUR)
    b.part('SERIAL_IN_REGISTER', {'A': 'next', 'B': 'vcc', 'CLK': 'step', '/CLR': 'on', 'QH': None,
                                  **{f'Q{c}': f'q{i}' for i, c in enumerate('ABCDEFG')}})
    b.part('QUAD_XOR', {'1A': 'q5', '1B': 'q6', '1Y': 'odd', '2A': 'odd', '2B': 'vcc', '2Y': 'sparkle',
                        '3A': 'mode', '3B': 'vcc', '3Y': 'run', '4A': 'some', '4B': 'vcc', '4Y': 'empty'})
    b.part('ANALOG_SWITCH', {'1A': 'empty', '1B': 'next', '1C': 'run', '2A': 'sparkle', '2B': 'next', '2C': 'mode',
                             '3A': 'gnd', '3B': None, '3C': 'gnd', '4A': 'gnd', '4B': None, '4C': 'gnd'})
    for i in range(6):
        b.d(f'q{i}', 'some')
    b.r('10k', 'some', 'gnd')
    b.r('100k', 'vcc', 'on')
    b.part('ELECTROLYTIC', ['on', 'gnd'], '2.2u')
    b.ins('step', 'mode')
    b.outs(*(f'q{i}' for i in range(7)))
    b.power()
    return b


def lights():
    b = Board('Theatre lights', 12, 2)
    b.part('DARLINGTON_ARRAY', {'COM': 'vcc', **{f'{i + 1}B': f'q{i}' for i in range(7)}, **{f'{i + 1}C': f'l{i}' for i in range(7)}})
    b.ins(*(f'q{i}' for i in range(7)))
    b.outs(*(f'l{i}' for i in range(7)))
    b.power()
    return b


def letter():
    b = Board('Theatre letter', 12, 1)
    for x in (3, 11):
        b.led('white', f'a{x}', 'gnd', at=(x, 13, 0))
        b.r(LAMP_OHMS[12], 'vcc', f'a{x}')
    b.power()
    return b


def machine(m):
    m.volts = 12
    m.board('control', 'control')
    m.board('sequence', 'sequence')
    m.board('lights', 'lights')
    for i, c in enumerate(NAME):
        m.board(f'letter{i}', 'letter', [(8, 6, 0, 5, c)])
    m.net('control.STEP', 'sequence.STEP')
    m.net('control.MODE', 'sequence.MODE')
    for i in range(7):
        m.net(f'sequence.Q{i}', f'lights.Q{i}')
        for k in range(4):
            m.load(f'bulb{i + 7 * k}', 1000)


def schematic(m):
    """A sign on a ticket box: 28 bulbs round the name, the works in the box and behind the name."""
    s = Schematic.cased('theatre', m, (('control', '*'), ('', '|')), 'copper', 'create:copper_casing', at=(4, 0, 0), size=(WIDE + 1, 4 + HIGH, 4))
    left, low = WIDE - 1, 4  # the viewer's left end of the sign, and its lowest row
    s.cabinet(0, low, 1, left, low + HIGH - 1, 3, wall='minecraft:red_concrete', trim='create:copper_casing')
    s.board('lights', m.text('lights'), (left // 2, low + 2, 2))   # hollow, with the switches of its bulbs inside
    edge = ([(left - c, low + HIGH - 1) for c in range(WIDE)] + [(0, low + r) for r in range(HIGH - 2, -1, -1)]
            + [(c, low) for c in range(1, WIDE)] + [(left, low + r) for r in range(1, HIGH - 1)])
    for i, (x, y) in enumerate(edge):
        s.pilot(f'bulb{i}', (x, y, 0), 'amber', 12)
    for i in range(len(NAME)):
        s.board(f'letter{i}', m.text(f'letter{i}'), (left - 2 - i, low + 2, 0), cover='copper')
    s.cells.append((left // 2 - 1, low + 2, 2))
    s.stow(m)
    s.net('ps.+', *(f'bulb{i}.+' for i in range(28)))
    for i in range(7):
        s.net(f'lights.L{i}', *(f'bulb{i + 7 * k}.-' for k in range(4)))

    s.use(s.lever)
    for i in range(7):  # one light in seven runs round
        s.state(f'bulb{i}', 'lit', True, 120 if i == 0 else 30)
        s.state(f'bulb{i + 21}', 'lit', True, 1)
        s.state(f'bulb{(i + 3) % 7}', 'lit', False, 1)
    s.state('bulb0', 'lit', True, 30)
    s.turn_to('control', m.part('control', 'SL'), 1)
    s.turn_to('control', m.part('control', 'T'), 0)
    for lit in (True, False, True):  # and in this mode they sparkle
        s.state('bulb3', 'lit', lit, 200)
        s.state('bulb6', 'lit', lit, 200)
    return s
