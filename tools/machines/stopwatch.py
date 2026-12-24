"""A stopwatch to 9 minutes 59.9: START and STOP on one key, LAP to hold the time while it runs on, RESET when stopped."""
from common import digit_hold  # noqa: F401
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')


def keys():
    b = Board('Stopwatch keys', 5, 1)
    for x, y, line, word in ((3, 5, 'start', 'START'), (11, 5, 'lap', 'LAP'), (7, 11, 'zero', 'RESET')):
        b.part('BUTTON', ['vcc', line], at=(x, y, 0))
        b.label(x, y, word)
        b.r('4.7k', line, 'gnd')
        b.outs(line)
    b.power()
    return b


def brain():
    """Two flip-flops that turn over at each press, and ten beats a second while the first is set."""
    b = Board('Stopwatch brain', 5, 4, FOUR)
    b.part('HEX_SCHMITT', {'1A': 's', '1Y': '/s', '2A': '/s', '2Y': 'turn', '3A': 'l', '3Y': '/l', '4A': '/l', '4Y': 'hold_it', '5Y': None, '6Y': None})
    for line, soft in (('start', 's'), ('lap', 'l')):
        b.r('22k', line, soft)
        b.c('1u', soft, 'gnd')
    b.part('DUAL_JK', {'J1': 'vcc', 'K1': 'vcc', 'CLK1': 'turn', 'RST1': 'fresh', 'Q1': 'run', '/Q1': '/run',
                       'J2': 'vcc', 'K2': 'vcc', 'CLK2': 'hold_it', 'RST2': 'clear', 'Q2': 'hold', '/Q2': None})
    b.c('4.7u', 'vcc', 'fresh')
    b.r('47k', 'fresh', 'gnd')
    b.d('fresh', 'clear')
    b.d('zeroed', 'clear')
    b.r('10k', 'clear', 'gnd')
    b.r('4.7k', 'zero', 'zeroed')
    b.d('zeroed', '/run')             # RESET means nothing while it runs
    b.part('TIMER', {'TRIG': 'c', 'THR': 'c', 'DIS': 'd', 'CTRL': 'v', '/RST': 'run', 'OUT': 'beat'})
    b.r('6.8k', 'vcc', 'd')
    b.r('75k', 'd', 'c')
    b.c('1u', 'c', 'gnd')
    b.c('10n', 'v', 'gnd')
    b.ins('start', 'lap', 'zero')
    b.outs('beat', 'clear', 'hold')
    b.power()
    return b


def low():
    """Tenths and seconds."""
    b = Board('Stopwatch seconds', 5, 4, FOUR)
    for i, clock in ((0, 'beat'), (1, 't3')):
        q = 'ts'[i]
        b.part('DECADE_COUNTER', {'CKA': clock, 'CKB': q + '0', 'R01': 'clear', 'R02': 'clear', 'R91': 'gnd', 'R92': 'gnd',
                                  'QA': q + '0', 'QB': q + '1', 'QC': q + '2', 'QD': q + '3', 'NC': None})
    b.ins('beat', 'clear')
    b.outs(*(q + str(i) for q in 'ts' for i in range(4)))
    b.power()
    return b


def high():
    """Tens of seconds, which go back at six, and minutes."""
    b = Board('Stopwatch minutes', 5, 4, FOUR)
    b.part('DECADE_COUNTER', {'CKA': 'carry', 'CKB': 'h0', 'R01': 'r1', 'R02': 'r2', 'R91': 'gnd', 'R92': 'gnd',
                              'QA': 'h0', 'QB': 'h1', 'QC': 'h2', 'QD': None, 'NC': None})
    for q, r in (('h1', 'r1'), ('h2', 'r2')):
        b.d(q, r)
        b.d('clear', r)
        b.r('10k', r, 'gnd')
    b.part('DECADE_COUNTER', {'CKA': 'h2', 'CKB': 'm0', 'R01': 'clear', 'R02': 'clear', 'R91': 'gnd', 'R92': 'gnd',
                              'QA': 'm0', 'QB': 'm1', 'QC': 'm2', 'QD': 'm3', 'NC': None})
    b.ins('carry', 'clear')
    b.outs('h0', 'h1', 'h2', 'm0', 'm1', 'm2', 'm3')
    b.power()
    return b


def machine(m):
    for q in 'mhst':
        m.board(f'digit_{q}', 'digit_hold')
    for n in ('keys', 'brain', 'low', 'high'):
        m.board(n, n)
    for k in ('START', 'LAP', 'ZERO'):
        m.net(f'keys.{k}', f'brain.{k}')
    m.net('brain.BEAT', 'low.BEAT')
    m.net('brain.CLEAR', 'low.CLEAR', 'high.CLEAR')
    m.net('low.S3', 'high.CARRY', 'digit_s.D3')
    for q, b in (('t', 'low'), ('s', 'low'), ('h', 'high'), ('m', 'high')):
        for i in range(4):
            if (q, i) not in (('s', 3), ('h', 3)):
                m.net(f'{b}.{q.upper()}{i}', f'digit_{q}.D{i}')
    m.low('digit_h.D3')
    m.net('brain.HOLD', *(f'digit_{q}.HOLD' for q in 'mhst'))
    m.high(*(f'digit_{q}.LIT' for q in 'mhst'))


def schematic(m):
    s = Schematic.cased('stopwatch', m, (('digit_m', 'digit_h', 'digit_s', 'digit_t', '*'), ('', 'keys', '', '', '|')), 'copper',
                        'create:copper_casing')
    s.stow(m)
    digits = [f'digit_{q}' for q in 'mhst']
    s.use(s.lever)
    s.digits(digits, '0000', 40)
    s.wait(10)
    s.key('keys', 'START')
    s.digits(digits, '002?', 60)
    s.key('keys', 'LAP')
    s.wait(10)
    s.digits(digits, '00[23]?', 1)
    s.wait(80)
    s.digits(digits, '00[23]?', 1)     # held, while the time runs on
    s.key('keys', 'LAP')
    s.digits(digits, '00[678]?', 10)
    s.wait(10)
    s.key('keys', 'RESET')             # not while it runs
    s.digits(digits, '010?', 100)
    s.wait(5)
    s.key('keys', 'START')
    s.wait(10)
    s.digits(digits, '01[01]?', 1)
    s.wait(30)
    s.digits(digits, '01[01]?', 1)
    s.key('keys', 'RESET')
    s.digits(digits, '0000', 20)
    return s
