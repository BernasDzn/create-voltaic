"""Quiz podiums: four buzzers, and whoever presses first locks the others out.

The winner's lamp lights, the host's desk shows the number and the horn sounds. The host's
RESET opens the next round.
"""
from common import digit  # noqa: F401
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')


def podium():
    """A buzzer and the lamp over it. Both lines are low when they mean something."""
    b = Board('Quiz podium', 5, 1)
    b.part('BUTTON', ['gnd', 'press'], at=(7, 11, 0))
    b.label(7, 11, 'BUZZ')
    b.r('10k', 'vcc', 'press')
    b.led('red', 'a', 'won', at=(5, 4, 0))
    b.r('220', 'vcc', 'a')
    b.outs('press')
    b.ins('won')
    b.power()
    return b


def first():
    """An octal latch that shuts itself the moment one of its inputs is low."""
    b = Board('Quiz latch', 5, 4, FOUR)
    b.part('OCTAL_LATCH', {'/OE': 'gnd', 'LE': 'open', **{f'D{i}': f'p{i}' for i in range(1, 5)}, **{f'Q{i}': f'w{i}' for i in range(1, 5)},
                           'Q5': None, 'Q6': None, 'Q7': None, 'Q8': None})
    b.part('DUAL_NAND4', {'1A': 'w1', '1B': 'w2', '1C': 'w3', '1D': 'w4', '1Y': 'any',
                          '2A': 'any', '2B': 'vcc', '2C': 'vcc', '2D': 'go', '2Y': 'open'})   # RESET pulls GO low
    b.r('10k', 'vcc', 'go')        # low for a moment when the power comes on, too
    b.part('ELECTROLYTIC', ['go', 'gnd'], '47u')
    b.ins('p1', 'p2', 'p3', 'p4', 'go')
    b.outs('any', 'w1', 'w2', 'w3', 'w4')
    b.power()
    return b


def number():
    """The winner's number for the desk: the highest line that is low, as three bits."""
    b = Board('Quiz number', 5, 4, FOUR)
    b.part('PRIORITY_ENCODER', {'/EI': 'gnd', '/0': 'vcc', '/1': 'w1', '/2': 'w2', '/3': 'w3', '/4': 'w4', '/5': 'vcc', '/6': 'vcc', '/7': 'vcc',
                                '/A0': 'n0', '/A1': 'n1', '/A2': 'n2', '/GS': 'none', '/EO': None})
    b.part('HEX_INVERTER', {'1A': 'n0', '1Y': 'd0', '2A': 'n1', '2Y': 'd1', '3A': 'n2', '3Y': 'd2', '4A': 'none', '4Y': 'lit', '5Y': None, '6Y': None})
    b.ins('w1', 'w2', 'w3', 'w4')
    b.outs('d0', 'd1', 'd2', 'lit')
    b.power()
    return b


def horn():
    """Three beeps each time somebody wins: one timer for how long, the other for the beeps."""
    b = Board('Quiz horn', 5, 2)
    b.part('DUAL_TIMER', {'1TRIG': 'hit', '1DIS': 'long', '1THR': 'long', '1CTRL': 'c1', '1/RST': 'vcc', '1OUT': 'on',
                          '2TRIG': 'n', '2THR': 'n', '2DIS': 'nd', '2CTRL': 'c2', '2/RST': 'on', '2OUT': 'beep'})
    b.part('NPN', {'B': 'base', 'C': 'fall', 'E': 'gnd'}, 100)   # ANY turned over: its edge starts the first timer
    b.r('10k', 'any', 'base')
    b.r('10k', 'vcc', 'fall')
    b.c('4.7u', 'fall', 'hit')      # a level from another board takes a tick to change: a slow edge
    b.r('47k', 'vcc', 'hit')
    b.d('hit', 'vcc')
    b.r('680k', 'vcc', 'long')
    b.c('1u', 'long', 'gnd')
    b.c('10n', 'c1', 'gnd')
    b.c('10n', 'c2', 'gnd')
    b.r('47k', 'vcc', 'nd')
    b.r('47k', 'nd', 'n')
    b.c('2.2u', 'n', 'gnd')
    b.part('NPN', {'B': 'drive', 'C': 'coil', 'E': 'gnd'}, 200)
    b.r('1k', 'beep', 'drive')
    b.part('BUZZER', ['vcc', 'coil'], 5, at=(6, 4, 0))
    b.d('coil', 'vcc')
    b.part('ELECTROLYTIC', ['vcc', 'gnd'], '10u')
    b.ins('any')
    b.power()
    return b


def desk():
    """The host's key."""
    b = Board('Quiz desk', 5, 1)
    b.part('BUTTON', ['gnd', 'go'], at=(7, 10, 0))
    b.label(7, 10, 'NEXT')
    b.label(8, 3, 'QUIZ', size=3)
    b.outs('go')
    b.pin('GND', 'gnd', 'GND')
    return b


def machine(m):
    for i in range(1, 5):
        m.board(f'podium{i}', 'podium', [(7, 11, 0, 0, 'BUZZ'), (11, 4, 0, 4, str(i))])
    for n in ('desk', 'digit', 'horn', 'first', 'number'):
        m.board(n, n)
    for i in range(1, 5):
        m.net(f'podium{i}.PRESS', f'first.P{i}')
        m.net(f'first.W{i}', f'podium{i}.WON', f'number.W{i}')
    m.net('desk.GO', 'first.GO')
    m.net('first.ANY', 'horn.ANY')
    for i in range(3):
        m.net(f'number.D{i}', f'digit.D{i}')
    m.net('number.LIT', 'digit.LIT')
    m.low('digit.D3')


def schematic(m):
    s = Schematic.cased('quiz', m, (('podium1', 'podium2', 'podium3', 'podium4', 'digit', 'desk', '*'),
                                    ('', '', '', '', 'horn', '', '|')), 'brass', 'create:brass_casing')
    s.stow(m)
    s.use(s.lever)
    s.digits(['digit'], '_', 40)
    s.wait(10)
    for first, late in ((3, 1), (1, 4)):
        s.key(f'podium{first}', 'BUZZ')
        s.digits(['digit'], str(first), 40)
        s.level(f'podium{first}.WON', -1, 1, 10)
        s.wait(20)
        s.key(f'podium{late}', 'BUZZ')
        s.wait(20)
        s.level(f'podium{late}.WON', 4, 6, 1)
        s.digits(['digit'], str(first), 1)
        s.key('desk', 'NEXT')
        s.digits(['digit'], '_', 40)
        s.wait(10)
    return s
