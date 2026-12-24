"""Traffic lights with a pedestrian crossing.

Cars have green until somebody presses the key. Then the lights go round once: amber, red,
a green for walking, and red with amber before the cars' green again.
"""
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')


def clock():
    """Seconds, and the request: set by the key, cleared as the walking starts."""
    b = Board('Crossing clock', 12, 2)
    b.part('TIMER', {'DIS': 'd', 'THR': 'c', 'TRIG': 'c', 'CTRL': 'ct', '/RST': 'vcc', 'OUT': 'ck'})
    b.r('10k', 'vcc', 'd')
    b.r('82k', 'd', 'c')
    b.part('ELECTROLYTIC', ['c', 'gnd'], '10u')
    b.c('10n', 'ct', 'gnd')
    b.part('DUAL_JK', {'SET1': 'ask', 'RST1': 'off', 'Q1': 'wait', '/Q1': 'idle', 'Q2': None, '/Q2': None})
    b.d('served', 'off')
    b.c('1u', 'vcc', 'off')        # nobody is waiting when the power comes on
    b.r('100k', 'off', 'gnd')
    b.part('QUAD_AND', {'1A': 'idle', '1B': 'rest', '1Y': 'hold', '2Y': None, '3Y': None, '4Y': None})
    b.ins('ask', 'served', 'rest')
    b.outs('ck', 'hold', 'wait')
    b.power()
    return b


def steps():
    """Ten steps, and what each means."""
    b = Board('Crossing steps', 12, 4, FOUR)
    b.part('JOHNSON_COUNTER', {'CLK': 'ck', '/CE': 'hold', 'RST': 'fresh', 'CO': None, 'Q0': 'q0', 'Q1': 'q1', 'Q2': 'q2', 'Q3': None,
                               'Q4': 'q4', 'Q5': 'q5', 'Q6': 'q6', 'Q7': None, 'Q8': None, 'Q9': 'q9'})
    b.c('1u', 'vcc', 'fresh')
    b.r('470k', 'fresh', 'gnd')     # held at the start until HOLD has come round
    b.part('QUAD_OR', {'1A': 'q0', '1B': 'q1', '1Y': 'go', '2A': 'q2', '2B': 'q9', '2Y': 'amber',
                       '3A': 'q4', '3B': 'q5', '3Y': 'w', '4A': 'w', '4B': 'q6', '4Y': 'walk'})
    b.ins('ck', 'hold')
    b.outs('go', 'amber', 'walk')
    b.pin('OUT', 'q0', 'REST')
    b.pin('OUT', 'q2', 'LAST')
    b.pin('OUT', 'q4', 'SERVED')
    b.power()
    return b


def lamps():
    """Seven switches to ground for the lamps; red is whenever neither green nor the first amber is on."""
    b = Board('Crossing lamps', 12, 4, FOUR)
    b.part('QUAD_NOR', {'1A': 'go', '1B': 'last', '1Y': 'stop', '2A': 'walk', '2B': 'walk', '2Y': 'dont', '3Y': None, '4Y': None})
    b.part('DARLINGTON_ARRAY', {'1B': 'go', '2B': 'amber', '3B': 'stop', '4B': 'walk', '5B': 'dont', '6B': 'gnd', '7B': 'gnd',
                                '1C': 'green', '2C': 'yellow', '3C': 'red', '4C': 'walk_on', '5C': 'dont_on', '6C': None, '7C': None,
                                'COM': 'vcc'})
    b.ins('go', 'last', 'amber', 'walk')
    b.outs('green', 'yellow', 'red', 'walk_on', 'dont_on')
    b.power()
    return b


def button():
    """The key at the kerb, and its WAIT lamp."""
    b = Board('Crossing key', 12, 1)
    b.part('BUTTON', ['vcc', 'ask'], at=(7, 10, 0))
    b.label(7, 10, 'PRESS')
    b.label(8, 14, 'TO CROSS', size=1.7)
    b.r('10k', 'ask', 'gnd')
    b.led('yellow', 'a', 'gnd', at=(4, 4, 0))
    b.label(10, 4, 'WAIT', size=1.9)
    b.r('1k', 'wait', 'a')
    b.outs('ask')
    b.ins('wait')
    b.power()
    return b


LIGHTS = {'red': (3, 6, 'red', 'RED'), 'amber': (3, 5, 'amber', 'YELLOW'), 'green': (3, 4, 'green', 'GREEN'),
          'dont': (1, 5, 'red', 'DONT_ON'), 'walk': (1, 4, 'green', 'WALK_ON')}


def machine(m):
    m.volts = 12
    for n in ('button', 'clock', 'steps', 'lamps'):
        m.board(n, n)
    m.net('button.ASK', 'clock.ASK')
    m.net('clock.WAIT', 'button.WAIT')
    m.net('clock.CK', 'steps.CK')
    m.net('clock.HOLD', 'steps.HOLD')
    m.net('steps.REST', 'clock.REST')
    m.net('steps.SERVED', 'clock.SERVED')
    m.net('steps.GO', 'lamps.GO')
    m.net('steps.LAST', 'lamps.LAST')
    m.net('steps.AMBER', 'lamps.AMBER')
    m.net('steps.WALK', 'lamps.WALK')
    for lamp, (_, _, _, pin) in LIGHTS.items():
        m.load(lamp, 600)
        m.high(f'{lamp}.+')
        m.net(f'{lamp}.-', f'lamps.{pin}')


def schematic(m):
    s = Schematic.cased('crossing', m, (('button', '*'), ('', '|')), 'railway', 'create:railway_casing', size=(5, 7, 4), at=(0, 0, 0))
    for x, y, color, pin in LIGHTS.values():
        s.fill(x, y, 1, x, y, 2, 'black_concrete')
    for name, (x, y, color, pin) in LIGHTS.items():
        s.pilot(name, (x, y, 0), color, 12)
    s.board('lamps', m.text('lamps'), s.cell((2, 2, 2)))   # where its wires go straight up into the posts
    s.stow(m)

    def shows(ticks, **k):
        for n, on in k.items():
            s.state(n, 'lit', bool(on), ticks)
    s.use(s.lever)
    shows(60, green=1, red=0, amber=0, dont=1, walk=0)
    s.wait(40)
    shows(1, green=1, dont=1)
    s.key('button', 'PRESS')
    shows(80, amber=1, green=0, dont=1, walk=0)
    shows(60, red=1, amber=0)
    shows(60, walk=1, dont=0, red=1)
    shows(100, walk=0, dont=1, red=1)
    shows(100, amber=1, red=1)
    shows(60, green=1, red=0, amber=0)
    s.wait(60)
    shows(1, green=1, dont=1)
    return s
