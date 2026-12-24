"""A strongroom with a code lock.

Four digits in the right order open the door for a while; a wrong one starts the code over.
Three wrong ones lock the pad and sound the alarm. The code is four wires: the lock's STEP
inputs, each to the key that is right for it.
"""
from keys import pad
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')
CODE = '2580'


def keys_low():
    return pad('Vault keys 1-6', ['k1', 'k2', 'k3', 'k4', 'k5', 'k6'], '123456')


def keys_high():
    return pad('Vault keys 7-0', ['k7', 'k8', 'k9', 'star', 'k0', 'hash'], '789*0#')


def lock():
    """Counts the right digits. The selector looks at the one key that is right for this step."""
    b = Board('Vault lock', 5, 4, FOUR)
    b.part('SELECTOR_8TO1', {'/G': 'gnd', 'A': 'a', 'B': 'b', 'C': 'gnd', 'D0': 's1', 'D1': 's2', 'D2': 's3', 'D3': 's4',
                             'Y': None, '/W': 'miss'})
    b.part('COUNTER_4BIT', {'CLK': 'ck', '/CLR': 'clear', '/LOAD': '/miss', 'ENP': 'vcc', 'ENT': 'vcc',
                            'QA': 'a', 'QB': 'b', 'QC': 'all', 'QD': None, 'RCO': None})
    b.part('HEX_SCHMITT', {'1A': 'late', '1Y': '/ck', '2A': '/ck', '2Y': 'ck', '3A': 'miss', '3Y': '/miss',
                           '4A': 'stop', '4Y': 'clear', '5A': 'all', '5Y': 'open', '6Y': None})
    b.part('DUAL_FLIP_FLOP', {'D1': 'miss', 'CLK1': 'ck', 'CLR1': '/ck', 'Q1': 'wrong', '/Q1': None, 'Q2': None, '/Q2': None})
    b.r('22k', 'any', 'late')          # the key's own line has settled by the time it counts
    b.c('2.2u', 'late', 'gnd')
    b.d('opened', 'stop')
    b.d('shut', 'stop')
    b.part('ELECTROLYTIC', ['vcc', 'stop'], '22u')   # start from nothing when the power comes on
    b.r('10k', 'stop', 'gnd')
    b.ins('s1', 's2', 's3', 's4', 'any', 'opened', 'shut')
    b.outs('wrong')
    b.pin('OUT', 'open', '/ALL')
    b.power()
    return b


def guard():
    """The door's timer, the wrong tries and the alarm's timer."""
    b = Board('Vault guard', 5, 4, FOUR)
    b.part('DUAL_TIMER', {'1TRIG': '/all', '1DIS': 'c1', '1THR': 'c1', '1CTRL': 'v1', '1/RST': 'ready', '1OUT': 'opened',
                          '2TRIG': '/third', '2DIS': 'c2', '2THR': 'c2', '2CTRL': 'v2', '2/RST': 'ready', '2OUT': 'shut'})
    b.r('100k', 'vcc', 'c1')
    b.part('ELECTROLYTIC', ['c1', 'gnd'], '47u')     # five seconds of door
    b.r('100k', 'vcc', 'c2')
    b.part('ELECTROLYTIC', ['c2', 'gnd'], '100u')    # ten of alarm
    b.c('10n', 'v1', 'gnd')
    b.c('10n', 'v2', 'gnd')
    b.part('NPN', {'B': 'tb', 'C': '/third', 'E': 'gnd'}, 100)
    b.r('22k', 'third', 'tb')
    b.r('10k', 'vcc', '/third')
    b.r('47k', 'vcc', 'ready')                       # neither timer may start while the power comes on
    b.part('ELECTROLYTIC', ['ready', 'gnd'], '10u')
    b.part('JOHNSON_COUNTER', {'CLK': 'wrong', '/CE': 'gnd', 'RST': 'fresh', 'Q3': 'third', 'CO': None,
                               **{f'Q{i}': None for i in (0, 1, 2, 4, 5, 6, 7, 8, 9)}})
    b.d('opened', 'fresh')
    b.d('shut', 'fresh')
    b.c('4.7u', 'vcc', 'fresh')
    b.r('47k', 'fresh', 'gnd')
    b.ins('wrong', '/all')
    b.outs('opened', 'shut')
    b.power()
    return b


def status():
    """OPEN, LOCKED and ALARM, and the buzzer."""
    b = Board('Vault status', 5, 2)
    b.led('green', 'g', 'gnd', at=(3, 3, 0))
    b.label(10, 3, 'OPEN', size=1.9)
    b.led('yellow', 'y', 'ny', at=(3, 7, 0))
    b.label(10, 7, 'LOCKED', size=1.9)
    b.led('red', 'r', 'gnd', at=(3, 11, 0))
    b.label(10, 11, 'ALARM', size=1.9)
    b.r('330', 'opened', 'g')
    b.r('330', 'vcc', 'y')
    b.part('PNP', {'B': 'nb', 'C': 'gnd', 'E': 'ny'}, 200)     # lit while OPEN is low
    b.r('4.7k', 'opened', 'nb')
    b.r('330', 'shut', 'r')
    b.part('NPN', {'B': 'zb', 'C': 'coil', 'E': 'gnd'}, 200)
    b.r('1k', 'shut', 'zb')
    b.part('BUZZER', ['vcc', 'coil'], 5, area=(0, 12, 15, 15))
    b.d('coil', 'vcc')
    b.part('ELECTROLYTIC', ['vcc', 'gnd'], '10u')
    b.ins('opened', 'shut')
    b.power()
    return b


def machine(m):
    for n in ('keys_low', 'keys_high', 'status', 'lock', 'guard'):
        m.board(n, n)
    m.net('keys_low.ANY', 'keys_high.ANY', 'lock.ANY')
    for step, digit in enumerate(CODE, 1):
        m.net(f'lock.S{step}', f"keys_{'low' if digit in '123456' else 'high'}.K{digit}")
    m.net('lock.WRONG', 'guard.WRONG')
    m.net('lock./ALL', 'guard./ALL')
    m.net('guard.OPENED', 'lock.OPENED', 'status.OPENED')
    m.net('guard.SHUT', 'lock.SHUT', 'status.SHUT')
    m.spare(*(f"keys_{'low' if k in '123456' else 'high'}.K{k}" for k in '1234567890' if k not in CODE), 'keys_high.STAR', 'keys_high.HASH')


def schematic(m):
    """The electrics stand to the left of the door, in a case whose wall the door leans on."""
    wall = 'create:industrial_iron_block'
    s = Schematic.cased('vault', m, (('keys_low', 'status'), ('keys_high', '|'), ('', '*')), 'railway', wall, at=(4, 0, 0), size=(8, 5, 7))
    # the guard's OPENED goes through the wall to the door
    s.comparator(s.cell((5, 1, 2)), 'east')
    s.board('guard', m.text('guard'), s.cell((6, 1, 2)))
    s.stow(m)
    s.fill(0, 0, 2, 3, 4, 6, 'polished_deepslate')
    s.fill(4, 0, 4, 4, 4, 6, 'polished_deepslate')
    s.fill(1, 1, 3, 3, 3, 5, 'air')
    s.door(3, 1, 2, 'south')
    for x, y in ((0, 1), (0, 2), (0, 3), (3, 3)):
        s.set(x, y, 2, wall)
    for x, y, z, block in ((1, 1, 5, 'gold_block'), (2, 1, 5, 'gold_block'), (1, 2, 5, 'gold_block'), (1, 1, 4, 'gold_block'),
                           (3, 1, 5, 'emerald_block')):
        s.set(x, y, z, block)
    s.set(1, 1, 3, 'barrel', {'id': 'minecraft:barrel'}, facing='up', open=False)
    s.set(2, 3, 4, 'lantern', hanging=True, waterlogged=False)
    door = (3, 1, 2)

    def keys(text):
        for k in text:
            s.key('keys_low' if k in '123456' else 'keys_high', k)
            s.wait(12)
    s.use(s.lever)
    s.wait(30)
    keys(CODE)
    s.state(door, 'open', True, 40)
    s.state(door, 'open', False, 160)
    s.wait(10)
    keys(CODE[:2] + '9')
    s.wait(20)
    s.state(door, 'open', False, 1)
    keys(CODE)                       # the wrong one started it over
    s.state(door, 'open', True, 40)
    s.state(door, 'open', False, 160)
    s.wait(10)
    keys('111')
    s.level('guard.SHUT', 4, 6, 20)
    keys(CODE)                       # and now not even the right ones
    s.wait(20)
    s.state(door, 'open', False, 1)
    s.level('guard.SHUT', -1, 1, 300)
    s.wait(10)
    keys(CODE)
    s.state(door, 'open', True, 40)
    return s
