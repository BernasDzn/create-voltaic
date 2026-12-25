"""The Voltaic-16: a desk calculator of four decimal digits (16 bits), + - x and /.

Registers: A (result), X (entry) and Q (multiplier, then quotient and remainder), a digit
in four bits. A and Q make a ring that shifts left a digit at a time. One adder adds X to A
or takes it away; a 16-step microprogram in two PROMs works everything:

    add, subtract   A +/- X; a result below zero is turned round by taking it from nothing
    multiply        A goes into Q, then for each digit of Q: add X that many times, shift
    divide          A goes into Q, then shift a digit back and take X away while it goes in

Decimal by excess six: the operand boards hand the adder X + 6 to add, 15 - X to subtract.
Then a digit's carry out is the decimal carry either way, and a digit that gave none is
six too high, which the PROM behind each adder puts right.
"""
from common import digit, lamp  # noqa: F401  (drawings of the front)
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')  # the planes of a four-layer board
FASTEST = '130k'       # beside the clock's knob: at three and a half ticks a beat the carries still come in time



def bus(name, n=4):
    return [f'{name}{i}' for i in range(n)]


def by(leads, nets):
    return dict(zip(leads.split(), nets))


def result_register():
    """Two digits of A: each takes the sum, or with /SH low the digit to its right."""
    b = Board('V16 Result', 5, 4, FOUR)
    low = bus('l')
    b.ins(*low)
    for i in range(2):
        q, r, m = bus(f'a{i}'), bus(f'r{i}'), bus(f'm{i}')
        b.part('MUX', {'SEL': '/sh', **by('A1 A2 A3 A4', low), **by('B1 B2 B3 B4', r), **by('Y1 Y2 Y3 Y4', m)})
        b.part('REGISTER', {**by('D1 D2 D3 D4', m), **by('Q1 Q2 Q3 Q4', q), 'EN': 'vcc', 'CLK': 'clk', 'CLR': 'clr'})
        b.ins(*r)
        b.outs(*q)
        low = q
    b.ins('/sh', 'clk', 'clr')
    b.power()
    return b


def entry_register():
    """Two digits of X: each clock shifts one in from the right, while XEN lets it: the key pressed, or, to turn a
    result round, A's top digit. The upper two take theirs from the lower two."""
    b = Board('V16 Entry', 5, 4, FOUR)
    low = bus('m')
    b.part('MUX', {'SEL': 'busy', **by('A1 A2 A3 A4', bus('k')), **by('B1 B2 B3 B4', bus('t')), **by('Y1 Y2 Y3 Y4', low)})
    for n in bus('k'):
        b.r('100k', n, 'gnd')
    b.ins('busy', *bus('k'), *bus('t'))
    for i in range(2):
        q = bus(f'x{i}')
        b.part('REGISTER', {**by('D1 D2 D3 D4', low), **by('Q1 Q2 Q3 Q4', q), 'EN': 'xen', 'CLK': 'tick', 'CLR': 'clr'})
        b.outs(*q)
        low = q
    b.d('clk', 'tick')     # A's clock, to turn a result round
    b.d('kclk', 'tick')    # a digit key's
    b.r('10k', 'tick', 'gnd')
    b.ins('xen', 'clk', 'kclk', 'clr')
    b.power()
    return b


def operand():
    """Two digits of X as the adder wants them: X + 6 to add, 15 - X on SUB."""
    b = Board('V16 Operand', 5, 4, FOUR)
    for i in range(2):
        x, d, y = bus(f'x{i}'), bus(f'd{i}', 8), bus(f'b{i}')
        b.prom(x, {d[k]: [((x + 6) | (15 - x) << 4 & 240) >> k & 1 if k > 3 else (x + 6) >> k & 1 for x in range(16)]
                   for k in range(8)})
        b.part('MUX', {'SEL': 'sub', **by('A1 A2 A3 A4', d[:4]), **by('B1 B2 B3 B4', d[4:]), **by('Y1 Y2 Y3 Y4', y)})
        b.ins(*x)
        b.outs(*y)
    b.ins('sub')
    b.power()
    return b


def adder():
    """Two decimal digits: R = A + B + CIN, a digit with no carry out put back by six."""
    b = Board('V16 Adder', 5, 4, FOUR)
    for i in range(2):
        a, y, s = bus(f'a{i}'), bus(f'b{i}'), [f'r{i}0', f's{i}1', f's{i}2', f's{i}3']
        r = bus(f'r{i}')
        carry = 'half' if i == 0 else 'cout'
        b.part('ADDER', {**by('A1 A2 A3 A4', a), **by('B1 B2 B3 B4', y), 'CIN': 'cin' if i == 0 else 'half',
                         **by('S1 S2 S3 S4', s), 'COUT': carry})
        # bit 0 is right already: from sum bits 1..3 and the carry come result bits 1..3
        b.prom(s[1:] + [carry], {r[k + 1]: [(v if v >= 8 else v - 3) >> k & 1 for v in range(16)] for k in range(3)})
        b.ins(*a, *y)
        b.outs(*r)
    b.ins('cin')
    b.outs('cout')
    b.power()
    return b


def quotient_low():
    """Q's lower three digits. Digit 0 counts up on CLK while INC is high and SH is not."""
    b = Board('V16 Quotient', 5, 4, FOUR)
    low = bus('l')
    b.ins(*low)
    for i in range(3):
        q = bus(f'q{i}')
        b.part('COUNTER_4BIT', {**by('A B C D', low), **by('QA QB QC QD', q), 'ENP': 'inc' if i == 0 else 'gnd', 'ENT': 'vcc',
                                '/LOAD': '/sh', 'CLK': 'clk', '/CLR': '/clr', 'RCO': None})
        b.outs(*q)
        low = q
    b.ins('/sh', 'clk', '/clr', 'inc')
    b.power()
    return b


def quotient_high():
    """Q's top digit, kept as its complement so that counting up counts the digit down. SKIP says when X has gone in
    often enough: the digit is spent, or in a divide, X no longer goes into A."""
    b = Board('V16 Multiplier', 5, 4, FOUR)
    low, n, q, o = bus('l'), bus('n'), bus('c'), bus('q')
    b.ins(*low)
    b.part('HEX_INVERTER', {**by('1A 2A 3A 4A 5A 6A', low + q[:2]), **by('1Y 2Y 3Y 4Y 5Y 6Y', n + o[:2])})
    b.part('QUAD_NAND', {'1A': q[2], '1B': 'vcc', '1Y': o[2], '2A': q[3], '2B': 'vcc', '2Y': o[3],
                         '3A': 'c', '3B': 'vcc', '3Y': '/c', '4Y': None})
    b.part('COUNTER_4BIT', {**by('A B C D', n), **by('QA QB QC QD', q), 'ENP': 'dec', 'ENT': 'vcc', '/LOAD': '/sh',
                            'CLK': 'clk', '/CLR': 'vcc', 'RCO': 'spent'})
    b.part('MUX', {'SEL': 'dec', 'A1': '/c', 'B1': 'spent', 'Y1': 'skip', 'Y2': None, 'Y3': None, 'Y4': None})
    b.outs(*o, 'skip')
    b.ins('/sh', 'clk', 'dec', 'c')
    b.power()
    return b


# ---- the microprogram ------------------------------------------------------------

GA, SH, XEN, BEGIN, ZA, FLIP, COUNT0, BUSY, LSH = (1 << i for i in range(9))
TRUE, MD, MORE, LAST, SKIP, MUL, PLAIN, IDLE = range(8)
# state: (what it does, the condition it looks at, where it goes when that is so; else on to the next)
PROGRAM = [
    (XEN, IDLE, 0),                       # 0  at rest, until an operator key starts the clock; it takes a beat more to stop
    (BUSY | BEGIN | COUNT0, MD, 7),       # 1  A <- 0 first when the entry is only taken over
    (BUSY, TRUE, 4),                      # 2  let the adder settle
    (BUSY, TRUE, 9),                      # 3  wait once more: the carry crosses five boards
    (BUSY | GA, PLAIN, 0),                # 4  A <- A +/- X; done unless it went below zero
    (BUSY | GA | SH | XEN, MORE, 5),      # 5  below zero: move A into X
    (BUSY | ZA | FLIP, TRUE, 2),          # 6  A <- 0, the other sign, and take X from it
    (BUSY | GA | SH, MORE, 7),            # 7  times, divide: move A into Q
    (BUSY | ZA | COUNT0, TRUE, 11),       # 8  A <- 0
    (BUSY, SKIP, 12),                     # 9  X again? else to the next digit; a divide finds nothing to take from yet
    (BUSY | GA, MUL, 9),                  # 10 A <- A +/- X, counted in Q
    (BUSY, TRUE, 3),                      # 11 wait for the carry, and for the end of clearing A before a shift
    (BUSY, LAST, 14),                     # 12 was that the last digit?
    (BUSY | GA | SH | LSH, TRUE, 11),     # 13 shift A and Q
    (BUSY | COUNT0, MUL, 0),              # 14 a product is ready
    (BUSY | GA | SH, MORE, 15),           # 15 a quotient moves from Q to A, the remainder to Q
]


def sequencer():
    """The microprogram's counter, its two PROMs and the condition it branches on.

    The state changes as STEP rises; CLK, for the registers, rises half a beat later with
    LATE, and only in states that say so.
    """
    b = Board('V16 Sequencer', 5, 4)  # no planes: it needs all four layers for signals
    pc, j, sel = bus('pc'), bus('j'), bus('sel', 3)
    b.part('COUNTER_4BIT', {**by('A B C D', j), **by('QA QB QC QD', pc), 'ENP': 'vcc', 'ENT': 'vcc', '/LOAD': '/jump',
                            'CLK': 'step', '/CLR': '/reset', 'RCO': None})
    # SH, ZA and COUNT0 leave upside down, as the chips they go to want them
    code = {n: [int(bool(w & bit) != (n[0] == '/')) for w, _, _ in PROGRAM]
            for n, bit in (('ga', GA), ('/sh', SH), ('xen', XEN), ('begin', BEGIN), ('/za', ZA), ('flip', FLIP),
                           ('/cnt0', COUNT0), ('busy', BUSY), ('lsh', LSH))}
    code.update({n: [to >> i & 1 for _, _, to in PROGRAM] for i, n in enumerate(j)})
    names = list(code) + sel
    proms = [b.prom(pc, {n: code.get(n, [0] * 16) for n in names[i:i + 8]}) for i in (0, 8)]
    conditions = {'vcc': TRUE, 'md': MD, 'more': MORE, 'last': LAST, 'skip': SKIP, 'mul': MUL, 'plain': PLAIN, 'idle': IDLE}
    choose = b.part('SELECTOR_8TO1', {**by('D0 D1 D2 D3 D4 D5 D6 D7', conditions), **by('A B C', sel), '/W': '/jump', 'Y': None})
    b.any_order([(p, f'D{n}') for p in proms for n in range(8)])
    b.any_order([(choose, f'D{n}') for n in range(8)])

    def pick(b):
        # each condition's number is the lead it ended up on
        lead = {conditions[b.net(choose, f'D{n}')]: n for n in range(8)}
        code.update({n: [lead[on] >> i & 1 for _, on, _ in PROGRAM] for i, n in enumerate(sel)})
        for p in proms:
            b.proms[p] = (pc, code)
    b.settled.append(pick)
    b.part('NMOS', ['step', 'late', 'gnd'], '10m')
    b.r('4.7k', 'vcc', 'late')
    b.r('2.2k', 'vcc', 'clk')      # LATE and GA
    b.d('clk', 'late')
    b.d('clk', 'ga')
    b.ins('step', '/reset', 'md', 'more', 'last', 'skip', 'mul', 'plain', 'idle')
    b.outs('clk', 'late', '/sh', 'xen', 'begin', '/za', 'flip', '/cnt0', 'busy', 'lsh')
    b.power()
    return b


def drive():
    """Counts the shifts, and clears A and the sign when the microprogram or the C key says so.

    A divide shifts five times and starts from 15: three is the LAST, and 15 is not. The count goes up with the
    STEP that ends a shift, so MORE has a whole beat to reach the sequencer, however long a beat is.
    """
    b = Board('V16 Drive', 5, 4, FOUR)
    b.part('COUNTER_4BIT', {'A': 'from', 'B': 'from', 'C': 'from', 'D': 'from', 'QA': 'n0', 'QB': 'n1', 'QC': 'n2', 'QD': None,
                            'ENP': 'sh', 'ENT': 'vcc', '/LOAD': '/cnt0', 'CLK': 'step', '/CLR': 'vcc', 'RCO': None})
    b.part('QUAD_NAND', {'1A': 'n0', '1B': 'n1', '1Y': 'more', '2A': 'begin', '2B': 'load', '2Y': 'keep',
                         '3A': '/za', '3B': 'keep', '3Y': 'wipe', '4A': 'wipe', '4B': 'vcc', '4Y': '/wipe'})
    b.part('QUAD_NAND', {'1A': '/ck', '1B': '/wipe', '1Y': 'clra', '2A': '/ck', '2B': 'keep', '2Y': 'clrs',
                         '3Y': None, '4A': '/sh', '4B': 'vcc', '4Y': 'sh'})
    b.part('QUAD_NOR', {'1A': '/div', '1B': '/za', '1Y': 'from', '2Y': None,
                        '3A': 'ck', '3B': 'gnd', '3Y': '/ck', '4A': 'more', '4B': 'n2', '4Y': 'last'})
    b.ins('step', '/sh', 'begin', '/za', '/cnt0', 'load', '/div', 'ck')
    b.outs('more', 'last', 'clra', 'clrs', '/ck')
    b.power()
    return b


def sign():
    """The result's sign, and from it whether the adder adds or takes away (SUB).

    PLAIN looks at the carry as it stood half a beat before A takes the sum: the sum changes it.

    The clock's BEAT comes through here on its way to the two boards that count it. It rises at any moment of a
    tick, and near the middle of one the two could see it a tick apart; what leaves a board keeps to the ticks.
    """
    b = Board('V16 Sign', 5, 4, FOUR)
    b.part('DUAL_JK', {'J1': 'flip', 'K1': 'flip', 'CLK1': 'late', 'RST1': 'clrs', 'Q1': 's', '/Q1': None,
                       'J2': 'flip', 'K2': 'gnd', 'CLK2': 'late', 'RST2': 'idle', 'Q2': None, '/Q2': '/turn'})
    b.part('HEX_INVERTER', {'1A': 'busy', '1Y': 'idle', '2A': 'md', '2Y': '/md', '3A': '/minus', '3Y': 'minus',
                            '4A': 'beat', '4Y': '/beat', '5A': '/beat', '5Y': 'step', '6Y': None})
    # below zero, adding takes away and taking away adds; times and divide leave the sign out of it
    b.part('MUX', {'SEL': 'b1', 'A1': '/minus', 'B1': 'minus', 'Y1': '/takes', 'Y2': None, 'Y3': None, 'Y4': None})
    b.part('DUAL_FLIP_FLOP', {'D1': 'c', 'CLK1': 'late', 'CLR1': 'gnd', 'Q1': None, '/Q1': '/was', '/Q2': None, 'Q2': None})
    b.part('TRIPLE_NAND3', {'1A': 's', '1B': '/md', '1C': 'vcc', '1Y': '/minus', '2A': '/turn', '2B': '/takes', '2C': 'vcc',
                            '2Y': 'sub', '3A': 'sub', '3B': '/was', '3C': '/turn', '3Y': 'plain'})
    b.ins('beat', 'late', 'flip', 'busy', 'clrs', 'b1', 'md', 'c')
    b.outs('step', 's', 'sub', 'plain')
    b.power()
    return b


def errors():
    """ERR, which latches when a sum or a product needs a fifth digit, or a divide by nothing would never end."""
    b = Board('V16 Errors', 5, 4, FOUR)
    b.part('TRIPLE_NAND3', {'1A': 'c', '1B': '/sub', '1C': '/sh', '1Y': '/over', '2A': 'lsh', '2B': 'top', '2C': 'vcc', '2Y': '/lost',
                            '3A': 'qb', '3B': 'qd', '3C': 'vcc', '3Y': '/ten'})
    b.part('DUAL_NAND4', {'1A': '/err', '1B': '/over', '1C': '/lost', '1D': '/ten', '1Y': 'wrong',
                          '2A': 'sub', '2B': 'vcc', '2C': 'vcc', '2D': 'vcc', '2Y': '/sub'})
    b.part('DUAL_FLIP_FLOP', {'D1': 'wrong', 'CLK1': 'clk', 'CLR1': 'ck', 'Q1': 'err', '/Q1': '/err',
                              'D2': 'div', 'CLK2': '/sh', 'CLR2': 'begin', 'Q2': 'rest', '/Q2': None})  # REST: Q holds a remainder
    b.part('NPN', ['base', '/reset', 'gnd'], 100)
    b.r('4.7k', 'vcc', '/reset')
    b.r('22k', 'err', 'base')
    b.r('22k', 'ck', 'base')
    b.ins('clk', 'c', 'sub', '/sh', 'lsh', 'top', 'qb', 'qd', 'ck', 'div', 'begin')
    b.outs('err', '/reset', 'rest')
    b.power()
    return b


def operation():
    """The operator to come and the one being worked, told apart: 1 add, 3 subtract, 5 times, 7 divide, 0 take over."""
    b = Board('V16 Operation', 5, 4, FOUR)
    o, n, w = bus('o', 3), bus('n', 3), ['b0', 'b1', 'md']
    b.part('REGISTER', {**by('D1 D2 D3', o), 'D4': 'gnd', **by('Q1 Q2 Q3', n), 'Q4': None, 'EN': 'vcc', 'CLK': 'key', 'CLR': 'ck'})
    b.part('REGISTER', {**by('D1 D2 D3', n), 'D4': 'gnd', **by('Q1 Q2 Q3', w), 'Q4': None, 'EN': 'vcc', 'CLK': 'next', 'CLR': 'ck'})
    b.part('DECODER_3TO8', {**by('A B C', w), 'G1': 'vcc', '/Y0': '/load', '/Y1': '/add', '/Y3': '/subt', '/Y5': '/mul',
                            '/Y7': '/div'})
    b.part('HEX_INVERTER', {'1A': '/load', '1Y': 'load', '2A': '/mul', '2Y': 'mul', '3A': '/div', '3Y': 'div',
                            '4Y': None, '5Y': None, '6Y': None})
    b.ins(*o, 'key', 'next', 'ck')
    b.outs('b1', 'md', 'load', 'mul', 'div', '/add', '/subt', '/mul', '/div')
    b.power()
    return b


def keys():
    """Makes clean pulses of the keys, and starts the work when an operator follows a number."""
    b = Board('V16 Keys', 5, 4, FOUR)
    b.part('HEX_SCHMITT', {'1A': 'd1', '1Y': '/dig', '2A': '/dig', '2Y': 'kclk', '3A': 'op1', '3Y': '/op', '4A': '/op', '4Y': 'key',
                           '5A': 'quiet', '5Y': 'ck', '6A': 'was', '6Y': '/was'})
    for line, late in (('kd', 'd1'), ('ko', 'op1')):
        b.r('10k', line, 'gnd')
        b.r('22k', line, late)     # a tick or two for the key's own code to arrive first
        b.c('2.2u', late, 'gnd')
        b.d(late, line)            # and ready again as soon as the key is up
    b.r('10k', 'vcc', 'quiet')     # power on, or C: everything clear for a quarter of a second
    b.c('22u', 'quiet', 'gnd')
    b.part('DUAL_FLIP_FLOP', {'D1': 'vcc', 'CLK1': 'kclk', 'CLR1': 'drop', 'Q1': 'typed', '/Q1': None,
                              'D2': 'typed', 'CLK2': 'key', 'CLR2': 'drop', 'Q2': 'start', '/Q2': 'idle'})
    for n in ('busy', 'err', 'ck'):
        b.d(n, 'drop')
    b.r('10k', 'drop', 'gnd')
    b.r('47k', 'busy', 'was')      # for a moment after the work the entry is cleared, ready for the next
    b.c('4.7u', 'was', 'gnd')
    b.d('done', 'clrx')
    b.d('ck', 'clrx')
    b.r('10k', 'clrx', 'gnd')
    b.d('busy', 'going')
    b.d('start', 'going')
    b.r('10k', 'going', 'gnd')
    b.part('QUAD_NOR', {'1A': 'busy', '1B': 'err', '1Y': 'ready', '2A': 'busy', '2B': '/was', '2Y': 'done',
                        '3Y': None, '4A': 'going', '4B': 'key', '4Y': 'next'})
    b.ins('kd', 'ko', 'quiet', 'busy', 'err')
    b.outs('ready', 'kclk', 'clrx', 'typed', 'start', 'idle', 'key', 'next', 'ck')
    b.power()
    return b


def holds():
    """Whether A holds anything (ANY), and whether its top digit does (TOP)."""
    b = Board('V16 Zero', 5, 2)
    for i in range(4):
        for n in bus(f'a{i}'):
            b.d(n, 'top' if i == 3 else 'any')
            b.pin('IN', n)
    b.d('top', 'any')
    b.r('47k', 'top', 'gnd')
    b.r('47k', 'any', 'gnd')
    b.outs('top', 'any')
    b.pin('GND', 'gnd', 'GND')
    return b


# ---- the front ---------------------------------------------------------------------

KEYS = {  # the four key boards: a 2 x 2 of keys, (label, what it puts out)
    'keys_789': (('7', 7), ('8', 8), ('4', 4), ('5', 5)),
    'keys_96': (('9', 9), ('/', 'o0 o1 o2'), ('6', 6), ('x', 'o0 o2')),
    'keys_120': (('1', 1), ('2', 2), ('C', None), ('0', 0)),
    'keys_3': (('3', 3), ('-', 'o0 o1'), ('=', ''), ('+', 'o0')),
}
CORNERS = ((3, 3), (11, 3), (3, 12), (11, 12))


def key_board(which):
    """Four keys. A digit puts its bits on K0-3 and KD high, an operator its code on O0-2 and KO; C clears."""
    b = Board('V16 ' + which.replace('_', ' ').title(), 5, 2)
    used = set()
    for (label, does), (x, y) in zip(KEYS[which], CORNERS):
        if does is None:
            b.part('BUTTON', ['quiet', 'low'], at=(x, y, 0))
            b.r('100', 'low', 'gnd')
            used |= {'quiet', 'gnd'}
        else:
            lines = ([f'k{i}' for i in range(4) if does >> i & 1] + ['kd']) if isinstance(does, int) else does.split() + ['ko']
            b.part('BUTTON', ['ready', 'n' + label], at=(x, y, 0))
            for l in lines:
                b.d('n' + label, l)
            used |= {'ready', *lines}
        b.label(x, y, label)       # the key's cap takes the label over it
    if which == 'keys_3':
        for i in range(3):
            b.r('100k', f'o{i}', 'gnd')
        used |= {'o0', 'o1', 'o2', 'gnd'}
    for n in sorted(used - {'gnd', 'quiet'}):
        b.pin('IN' if n == 'ready' else 'OUT', n)
    if 'quiet' in used:
        b.pin('IN', 'quiet')
    b.pin('GND', 'gnd', 'GND')
    if 'gnd' not in used:
        b.r('100k', 'kd', 'gnd')   # something of the board has to hang on its ground
    return b


for _k in KEYS:
    globals()[_k] = (lambda which: lambda: key_board(which))(_k)


def minus():
    """The result's sign: the middle bar of a digit of its own."""
    b = Board('V16 Sign lamp', 5, 1)
    b.part('SEVEN_SEGMENT', {'g': 'bar', 'CC': 'gnd'}, 'red', at=(5, 2, 0))
    b.r('330', 'neg', 'bar')
    b.ins('neg')
    b.pin('GND', 'gnd', 'GND')
    return b


def status():
    """Lamps: the operator at work, ERROR and BUSY. NEG goes to the display's minus when the result is below nothing."""
    b = Board('V16 Status', 5, 2)
    for i, (n, sign) in enumerate((('/add', '+'), ('/subt', '-'), ('/mul', 'x'), ('/div', '/'))):
        x = (2, 6, 9, 13)[i]
        b.led('green', f'r{i}', n, at=(x, 2, 1))
        b.r('330', 'vcc', f'r{i}')
        b.label(x, 6, sign, size=2.6)
        b.pin('IN', n)
    for n, colour, x in (('err', 'red', 4), ('busy', 'yellow', 11)):
        b.led(colour, 'l' + n, 'gnd', at=(x, 9, 1))
        b.r('330', n, 'l' + n)
        b.label(x, 13, {'err': 'ERROR', 'busy': 'BUSY'}[n], size=1.4)
        b.pin('IN', n)
    b.d('neg', 's')            # NEG = S and ANY
    b.d('neg', 'any')
    b.r('1k', 'vcc', 'neg')
    b.ins('s', 'any')
    b.outs('neg')
    b.power()
    return b


def clock():
    """The name plate, with a lamp that says the supply is on, and the clock: a beat from START until the program is
    through, one to five a second as the knob says."""
    b = Board('V16 Clock', 5, 4, FOUR)
    b.label(7, 2, 'VOLTAIC', size=2.1)
    b.label(7, 6, '16', size=3.4)
    b.led('green', 'on', 'gnd', at=(2, 6, 0))
    b.r('330', 'vcc', 'on')
    b.led('yellow', 'tick', 'gnd', at=(12, 6, 0))
    b.r('330', 'beat', 'tick')
    b.part('POT', ['rc', 'rc', 'slow'], '500k', at=(6, 10, 0))
    b.label(7, 14, 'CLOCK', size=1.7)
    b.part('TIMER', {'/RST': 'run', 'TRIG': 'rc', 'THR': 'rc', 'DIS': 'mid', 'OUT': 'beat', 'CTRL': None})
    b.r('2.2k', 'vcc', 'mid')
    b.r(FASTEST, 'mid', 'slow')
    b.c('1u', 'rc', 'gnd')
    b.d('busy', 'run')
    b.d('start', 'run')
    b.r('47k', 'run', 'gnd')
    b.ins('start', 'busy')
    b.outs('beat')
    b.power()
    return b


def machine(m):
    """Every board, and what is wired to what."""
    for n in ('errors', 'drive', 'sign', 'operation', 'keys', 'holds', 'sequencer', 'status', 'clock', *KEYS):
        m.board(n, n)
    m.controls['clock'][m.part('clock', 'T')] = 1  # full speed
    m.board('quotient', 'quotient_low')
    m.board('multiplier', 'quotient_high')
    m.board('sign_entry', 'lamp', [(7, 9, 0, 2, 'ENTRY')])
    m.board('sign_result', 'minus', [(7, 13, 0, 1.8, 'RESULT')])
    m.board('sign_rest', 'lamp', [(7, 9, 0, 1.6, 'REMAINDER')])
    for row in ('entry', 'result', 'rest'):
        for i in range(4):
            m.board(f'{row}{i}', 'digit')
    for p in ('lo', 'hi'):
        m.board(f'entry_{p}', 'entry_register')
        m.board(f'result_{p}', 'result_register')
        m.board(f'operand_{p}', 'operand')
        m.board(f'adder_{p}', 'adder')
    seq, drv, kb, op, sg, er, zr = 'sequencer', 'drive', 'keys', 'operation', 'sign', 'errors', 'holds'
    # numbers
    for i in range(4):
        half, p = i % 2, ('lo', 'hi')[i // 2]
        for k in range(4):
            a = [f'result_{p}.A{half}{k}', f'adder_{p}.A{half}{k}', f'result{i}.D{k}', f'{zr}.A{i}{k}']
            if i == 1:
                a.append(f'result_hi.L{k}')
            if i == 3:
                a += [f'quotient.L{k}', f'entry_lo.T{k}']
            m.net(*a)
            m.net(f'entry_{p}.X{half}{k}', f'operand_{p}.X{half}{k}', f'entry{i}.D{k}', *([f'entry_hi.K{k}'] if i == 1 else []))
            m.net(f'operand_{p}.B{half}{k}', f'adder_{p}.B{half}{k}')
            m.net(f'adder_{p}.R{half}{k}', f'result_{p}.R{half}{k}')
            q = [f'quotient.Q{i}{k}' if i < 3 else f'multiplier.Q{k}', f'rest{i}.D{k}']
            if i == 2:
                q.append(f'multiplier.L{k}')
            if i == 3:
                q.append(f'result_lo.L{k}')
            if i == 0 and k in (1, 3):
                q.append(f'{er}.Q' + 'BD'[k // 2])
            m.net(*q)
    for k in range(4):
        m.net(f'entry_lo.K{k}', *(f'{b}.K{k}' for b in KEYS if m.has(b, f'K{k}')))
    m.net('adder_lo.COUT', 'adder_hi.CIN')
    m.net('adder_hi.COUT', f'{sg}.C', f'{er}.C', 'multiplier.C')
    # clock and program
    m.net('clock.BEAT', f'{sg}.BEAT')
    m.net(f'{sg}.STEP', f'{seq}.STEP', f'{drv}.STEP')
    m.net(f'{seq}.CLK', 'result_lo.CLK', 'result_hi.CLK', 'quotient.CLK', 'multiplier.CLK', 'entry_lo.CLK', 'entry_hi.CLK', f'{er}.CLK')
    m.net(f'{seq}.LATE', f'{sg}.LATE')
    m.net(f'{seq}./SH', 'result_lo./SH', 'result_hi./SH', 'quotient./SH', 'multiplier./SH', f'{drv}./SH', f'{er}./SH')
    m.net(f'{seq}.XEN', 'entry_lo.XEN', 'entry_hi.XEN')
    m.net(f'{seq}.BEGIN', f'{drv}.BEGIN', f'{er}.BEGIN')
    m.net(f'{seq}./ZA', f'{drv}./ZA')
    m.net(f'{seq}.FLIP', f'{sg}.FLIP')
    m.net(f'{seq}./CNT0', f'{drv}./CNT0')
    m.net(f'{seq}.BUSY', 'status.BUSY', f'{kb}.BUSY', 'entry_lo.BUSY', f'{sg}.BUSY', 'clock.BUSY')
    m.net(f'{seq}.LSH', f'{er}.LSH')
    m.net(f'{drv}.MORE', f'{seq}.MORE')
    m.net(f'{drv}.LAST', f'{seq}.LAST')
    m.net(f'{drv}.CLRA', 'result_lo.CLR', 'result_hi.CLR')
    m.net(f'{drv}.CLRS', f'{sg}.CLRS')
    m.net(f'{drv}./CK', 'quotient./CLR')
    m.net(f'{er}./RESET', f'{seq}./RESET')
    m.net(f'{er}.ERR', f'{kb}.ERR', 'status.ERR')
    m.net(f'{zr}.TOP', f'{er}.TOP')
    m.net(f'{zr}.ANY', 'status.ANY')
    # the operator
    for i in range(3):
        m.net(f'{op}.O{i}', *(f'{b}.O{i}' for b in KEYS if m.has(b, f'O{i}')))
    m.net(f'{kb}.KEY', f'{op}.KEY')
    m.net(f'{kb}.NEXT', f'{op}.NEXT')
    m.net(f'{op}.B1', f'{sg}.B1')
    m.net(f'{op}.MD', f'{sg}.MD', f'{seq}.MD')
    m.net(f'{op}.LOAD', f'{drv}.LOAD')
    m.net(f'{op}.MUL', f'{seq}.MUL', 'multiplier.DEC')
    m.net(f'{op}.DIV', 'quotient.INC', f'{er}.DIV')
    m.net(f'{er}.REST', 'sign_rest.IN', *(f'rest{i}.LIT' for i in range(4)))
    m.net(f'{op}./DIV', f'{drv}./DIV', 'status./DIV')
    for n in ('/ADD', '/SUBT', '/MUL'):
        m.net(f'{op}.{n}', f'status.{n}')
    # the sign
    m.net(f'{sg}.SUB', 'operand_lo.SUB', 'operand_hi.SUB', 'adder_lo.CIN', f'{er}.SUB')
    m.net(f'{sg}.S', 'status.S')
    m.net('status.NEG', 'sign_result.NEG')
    m.net('multiplier.SKIP', f'{seq}.SKIP')
    m.net(f'{sg}.PLAIN', f'{seq}.PLAIN')
    # the keys
    m.net(f'{kb}.READY', *(f'{b}.READY' for b in KEYS))
    m.net(f'{kb}.KD', *(f'{b}.KD' for b in KEYS))
    m.net(f'{kb}.KO', *(f'{b}.KO' for b in KEYS if m.has(b, 'KO')))
    m.net(f'{kb}.QUIET', 'keys_120.QUIET')
    m.net(f'{kb}.KCLK', 'entry_lo.KCLK', 'entry_hi.KCLK')
    m.net(f'{kb}.CLRX', 'entry_lo.CLR', 'entry_hi.CLR')
    m.net(f'{kb}.TYPED', 'sign_entry.IN', *(f'entry{i}.LIT' for i in range(4)))
    m.net(f'{kb}.START', 'clock.START')
    m.net(f'{kb}.IDLE', f'{seq}.IDLE')
    m.net(f'{kb}.CK', f'{op}.CK', f'{drv}.CK', f'{er}.CK')
    m.spare('entry_hi.BUSY', *(f'entry_hi.T{k}' for k in range(4)))  # it only ever takes its lower neighbour's digit
    m.high(*(f'result{i}.LIT' for i in range(4)))


# ---- the cabinet ---------------------------------------------------------------------

# the front, from the viewer's left
FRONT = (('sign_entry', 'entry3', 'entry2', 'entry1', 'entry0', 'status', 'clock'),
         ('sign_result', 'result3', 'result2', 'result1', 'result0', 'keys_789', 'keys_96'),
         ('sign_rest', 'rest3', 'rest2', 'rest1', 'rest0', 'keys_120', 'keys_3'))


def schematic(m):
    """Ten wide, five high: the front hangs on the case, a rack of boards stands inside."""
    s = Schematic('voltaic16', (10, 5, 4))
    s.cabinet(0, 0, 1, 9, 4, 3, wall='create:brass_casing')
    for r, row in enumerate(FRONT):
        for c, name in enumerate(row):
            s.board(name, m.text(name), (8 - c, 3 - r, 0), cover='railway', controls=m.controls[name])
    inside = [b for b in m.boards if b not in s.named]
    cells = [(x, y, 2) for y in (3, 2, 1) for x in range(8, 0, -1) if (x, y) != (1, 1)]
    assert len(inside) <= len(cells)
    for name, at in zip(inside, cells):
        s.board(name, m.text(name), at)
    s.cells = cells[len(inside):]
    s.source('ps', (1, 1, 2), m.volts)
    s.set(1, 1, 0, 'lever', face='wall', facing='north', powered=False)
    s.device('lamp', 'voltaic:led_pilot_light', (1, 3, 0), face='wall', facing='north', color='amber', light=0, lit=False, rating=0,
             burnt=False)
    s.wire_machine(m)
    s.net('ps.+', 'lamp.+')
    s.net('ps.-', 'lamp.-')

    def row(name, text, ticks=100):
        s.digits([f'{name}{i}' for i in (3, 2, 1, 0)], text, ticks)

    def sum_(keys, result, seconds, rest=None, starts=3):
        for k in keys:
            s.key(next(b for b, ks in KEYS.items() if any(l == k for l, _ in ks)), k)
            s.wait(8)
            if k in '+-x/':
                s.level('sequencer.BUSY', 4, 6, 20)
                s.level('sequencer.BUSY', -1, 1, starts * 20)
                s.wait(6)          # the entry clears
        row('result', result, seconds * 20)
        if rest:
            row('rest', rest, 5)
        s.level('sequencer.BUSY', -1, 1, 40)
        s.wait(6)
    s.use((1, 1, 0))
    row('result', '0000')
    s.wait(10)
    sum_('12+34=', '0046', 10)
    sum_('5-7=', '0002', 10)
    s.level('status.NEG', 2, 5, 20)
    sum_('12x34=', '0408', 20)
    sum_('99/7=', '0014', 25, '0001')
    sum_('9876/7=', '1410', 25, '0006')
    sum_('1234/5=', '0246', 25, '0004')
    s.turn_to('clock', m.part('clock', 'T'), 0)      # and as slowly as it goes
    sum_('9876/7=', '1410', 80, '0006', 7)
    sum_('5-7=', '0002', 15, None, 7)
    s.turn_to('clock', m.part('clock', 'T'), 1)
    sum_('9999+1=', '0000', 10)
    s.level('errors.ERR', 4, 6, 20)
    s.key('keys_120', 'C')
    s.level('errors.ERR', -1, 1, 20)
    return s
