"""A slot machine. SPIN sets three reels going, and they stop one after another.

Two neighbours alike pay one coin, three alike a stream of them, from the dropper under the reels.
"""
from common import digit  # noqa: F401
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')


def handle():
    b = Board('Slots handle', 5, 1)
    b.part('BUTTON', ['vcc', 'spin'], at=(7, 9, 0))
    b.label(7, 9, 'SPIN')
    b.r('470', 'spin', 'gnd')
    b.outs('spin')
    b.power()
    return b


def winner():
    """Fired by a win, its lamps stay lit by themselves until the next spin takes their current away."""
    b = Board('Slots winner', 5, 2)
    for i, (x, colour) in enumerate(((3, 'red'), (7, 'yellow'), (11, 'green'))):
        b.led(colour, f'l{i}', 'an', at=(x, 5, 0))
        b.r('220', 'feed', f'l{i}')
    b.label(8, 11, 'WINNER', size=2.4)
    b.part('PNP', {'B': 'b', 'C': 'feed', 'E': 'vcc'}, 200)
    b.r('22k', 'spin', 'b')
    b.part('SCR', {'G': 'g', 'A': 'an', 'K': 'gnd'}, '2m')
    b.r('1k', 'win', 'g')
    b.r('10k', 'g', 'gnd')
    b.ins('spin', 'win')
    b.power()
    return b


def times():
    """One press keeps the reels running, each for a time of its own, from one and a half to five seconds.

    How long depends on when the key was pressed: a slow oscillator goes up and down all the while, and what
    it stands at is where the three capacitors drain to. That is the machine's only chance.
    """
    b = Board('Slots times', 5, 2)
    b.part('HEX_SCHMITT', {'1A': 'c1', '1Y': 'stop1', '2A': 'c2', '2Y': 'stop2', '3A': 'c3', '3Y': 'stop3', '4A': 'sway', '4Y': 'turn',
                           '5Y': None, '6Y': None})
    b.r('220k', 'turn', 'sway')
    b.part('ELECTROLYTIC', ['sway', 'gnd'], '33u')
    b.part('NPN', {'B': 'sway', 'C': 'vcc', 'E': 'follow'}, 300)
    b.r('4.7k', 'follow', 'drain')
    b.r('15k', 'drain', 'gnd')
    for i, r in ((1, '100k'), (2, '150k'), (3, '220k')):
        b.d('spin', f'c{i}')
        b.part('ELECTROLYTIC', [f'c{i}', 'gnd'], '10u')
        b.r(r, f'c{i}', 'drain')
        b.outs(f'stop{i}')
    b.ins('spin')
    b.power()
    return b


def _reel(n, ohms):
    """An oscillator, stopped while STOP is high, and the counter it turns."""
    b = Board(f'Slots reel {n}', 5, 4, FOUR)
    b.part('HEX_SCHMITT', {'1A': 'x', '1Y': 'y', '2A': 'y', '2Y': 'ck', '3Y': None, '4Y': None, '5Y': None, '6Y': None})
    b.r(ohms, 'y', 'x')
    b.c('1u', 'x', 'gnd')
    b.d('stop', 'x')
    b.part('DECADE_COUNTER', {'CKA': 'ck', 'CKB': 'q0', 'QA': 'q0', 'QB': 'q1', 'QC': 'q2', 'QD': 'q3', 'NC': None})
    b.ins('stop')
    b.outs('q0', 'q1', 'q2', 'q3')
    b.power()
    return b


def reel1():
    return _reel(1, '220k')


def reel2():
    return _reel(2, '180k')


def reel3():
    return _reel(3, '270k')


def judge():
    """Compares the first reel with the second, and the second with the third."""
    b = Board('Slots judge', 5, 4, FOUR)
    for x, y, n in (('a', 'b', 'e1'), ('b', 'c', 'e2')):
        b.part('MAGNITUDE_COMPARATOR', {'IN=': 'vcc', **{f'A{i}': f'{x}{i}' for i in range(4)}, **{f'B{i}': f'{y}{i}' for i in range(4)},
                                        'OUT=': n, 'OUT>': None, 'OUT<': None})
    b.d('e1', 'pair')
    b.d('e2', 'pair')
    b.r('4.7k', 'pair', 'gnd')
    b.d('three', 'e1')
    b.d('three', 'e2')
    b.r('4.7k', 'vcc', 'three')
    b.ins(*(f'{r}{i}' for r in 'abc' for i in range(4)))
    b.outs('pair', 'three')
    b.power()
    return b


def cashier():
    """Once the last reel stands still: how long to pay, and the coins one by one."""
    b = Board('Slots cashier', 5, 4, FOUR)
    b.part('TRIPLE_NAND3', {'1A': 'still', '1B': 'pair', '1C': 'armed', '1Y': '/win', '2A': 'still', '2B': 'three', '2C': 'armed', '2Y': '/jack',
                            '3A': '/win', '3B': 'vcc', '3C': 'vcc', '3Y': 'win'})
    b.r('100k', 'stop3', 'still')      # the reels' last numbers get here first
    b.part('ELECTROLYTIC', ['still', 'gnd'], '10u')
    b.d('still', 'stop3')
    b.part('PNP', {'B': 'rb', 'C': 'arm', 'E': 'vcc'}, 200)
    b.r('22k', 'stop3', 'rb')
    b.r('47k', 'arm', 'armed')         # nothing to pay unless the reels have turned for a while
    b.part('ELECTROLYTIC', ['armed', 'gnd'], '10u')
    b.r('1M', 'armed', 'gnd')
    b.part('DUAL_TIMER', {'1TRIG': 'go', '1DIS': 'c1', '1THR': 'c1', '1CTRL': 'v1', '1/RST': 'vcc', '1OUT': 'pay',
                          '2TRIG': 'c2', '2THR': 'c2', '2DIS': 'd2', '2CTRL': 'v2', '2/RST': 'pay', '2OUT': 'coin'})
    b.c('1u', '/win', 'go')
    b.r('47k', 'vcc', 'go')
    b.d('go', 'vcc')
    b.r('390k', 'vcc', 'c1')
    b.part('ELECTROLYTIC', ['c1', 'gnd'], '10u')
    b.r('22k', '/jack', 'hurry')       # two alike: only one coin's time
    b.d('hurry', 'c1')
    b.r('47k', 'vcc', 'd2')
    b.r('47k', 'd2', 'c2')
    b.c('4.7u', 'c2', 'gnd')
    b.c('10n', 'v1', 'gnd')
    b.c('10n', 'v2', 'gnd')
    b.outs('coin', 'win')
    b.ins('stop3', 'pair', 'three')
    b.power()
    return b


def machine(m):
    for i in (1, 2, 3):
        m.board(f'digit{i}', 'digit')
    for n in ('winner', 'handle', 'times', 'reel1', 'reel2', 'reel3', 'judge', 'cashier'):
        m.board(n, n)
    m.net('handle.SPIN', 'times.SPIN', 'winner.SPIN')
    for i, r in ((1, 'A'), (2, 'B'), (3, 'C')):
        m.net(f'times.STOP{i}', f'reel{i}.STOP', *(['cashier.STOP3'] if i == 3 else []))
        for k in range(4):
            m.net(f'reel{i}.Q{k}', f'digit{i}.D{k}', f'judge.{r}{k}')
        m.high(f'digit{i}.LIT')
    m.net('judge.PAIR', 'cashier.PAIR')
    m.net('judge.THREE', 'cashier.THREE')
    m.net('cashier.WIN', 'winner.WIN')
    m.spare('cashier.COIN')


def schematic(m):
    """The coins fall from a dropper under the reels, worked by the cashier through a comparator."""
    s = Schematic.cased('slots', m, (('', 'winner', ''), ('digit1', 'digit2', 'digit3'), ('*', 'handle', '|'), ('', '', '')), 'brass',
                        'create:brass_casing', trim='red_concrete', rack=2, power=False)
    x, y = 2, 1                        # the dropper, in the bottom row's middle
    nuggets = [{'Slot': i, 'id': 'minecraft:gold_nugget', 'count': 64} for i in range(9)]
    s.set(x, y, 1, 'dropper', {'id': 'minecraft:dropper', 'Items': nuggets}, facing='north', triggered=False)
    s.comparator(s.cell((x, y, 2)), 'south')
    s.board('cashier', m.text('cashier'), s.cell((x, y, 3)))
    s.source('ps', s.cell((1, 2, 2)), m.volts)
    s.stow(m)
    s.use(s.lever)
    s.digits(['digit1', 'digit2', 'digit3'], '[0-9]' * 3, 40)
    s.wait(20)
    for _ in range(3):
        s.key('handle', 'SPIN')
        s.level('times.STOP3', -1, 1, 20)
        s.level('times.STOP3', 4, 6, 120)
        s.wait(15)
        s.digits(['digit1', 'digit2', 'digit3'], '[0-9]' * 3, 1)
        s.wait(30)
    s.level('cashier.COIN', -1, 1, 160)
    return s
