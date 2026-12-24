"""A lighthouse: its lamp comes on at dusk and flashes a pattern of eight beats, set by eight switches.

An op-amp compares the daylight with a knob. While it is dark a timer beats, a ripple counter counts, and a
selector looks at the switches one after the other.
"""
from packing import drive  # noqa: F401  (light carries the signal over to the 120 V side here too)
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')


def eye():
    """A diode makes the light a logarithm. The op-amp says dark once that falls below the knob."""
    b = Board('Lighthouse eye', 12, 2)
    b.part('PHOTOTRANSISTOR', ['sun', 'day'], at=(4, 4, 0))
    b.label(4, 7, 'SKY', size=1.6)
    b.part('POT', ['hi', 'set', 'lo'], '10k', at=(10, 4, 0))
    b.label(11, 8, 'DUSK', size=1.6)
    b.r('22k', 'vcc', 'sun')
    b.r('100k', 'day', 'low')
    b.d('day', 'x')
    b.d('x', 'low')
    b.r('2.2k', 'vcc', 'low')           # the op-amp wants its inputs well off the ground
    b.r('1k', 'low', 'gnd')
    b.c('10u', 'low', 'gnd')
    b.r('30k', 'vcc', 'hi')
    b.r('16k', 'lo', 'gnd')
    b.r('10k', 'set', 'ref')
    b.r('1M', 'out', 'ref')
    b.part('OPAMP_SINGLE', {'IN+': 'ref', 'IN-': 'day', 'OUT': 'out', 'V+': 'vcc', 'V-': 'gnd', 'NUL1': None, 'NUL2': None, 'NC': None})
    b.d('out', 'y')                    # its lowest is a volt: two diodes make that nothing
    b.d('y', 'dark')
    b.r('10k', 'dark', 'gnd')
    b.led('yellow', 'l', 'gnd', at=(4, 13, 0))
    b.r('2.2k', 'dark', 'l')
    b.outs('dark')
    b.power()
    return b


def beats():
    """Four of the switches."""
    b = Board('Lighthouse beats', 12, 1)
    for i in range(4):
        b.part('SLIDE_SWITCH', [None, f'd{i}', 'vcc'], at=(2 + 4 * i, 5, 3))
        b.r('10k', f'd{i}', 'gnd')
        b.outs(f'd{i}')
    b.power()
    return b


def pattern():
    """While it is dark a timer beats; the selector is let through for the first half of each beat."""
    b = Board('Lighthouse pattern', 12, 4, FOUR)
    b.part('TIMER', {'TRIG': 'c', 'THR': 'c', 'DIS': 'd', 'CTRL': None, '/RST': 'dark', 'OUT': 'ck'})
    b.r('10k', 'vcc', 'd')
    b.r('47k', 'd', 'c')
    b.part('ELECTROLYTIC', ['c', 'gnd'], '10u')
    b.part('NPN', {'B': 'b', 'C': 'day', 'E': 'gnd'}, 200)
    b.r('47k', 'dark', 'b')
    b.r('10k', 'vcc', 'day')
    b.part('RIPPLE_COUNTER', {'CLK': 'ck', 'RST': 'day', 'Q1': 'q1', 'Q2': 'q2', 'Q3': 'q3', **{f'Q{i}': None for i in range(4, 13)}})
    b.part('SELECTOR_8TO1', {'A': 'q1', 'B': 'q2', 'C': 'q3', '/G': 'shut', 'Y': 'now', '/W': None, **{f'D{i}': f'd{i}' for i in range(8)}})
    b.d('ck', 'shut')
    b.d('day', 'shut')
    b.r('100k', 'shut', 'gnd')
    b.r('1k', 'now', 'flash')          # all that two optocouplers' lamps need
    b.ins('dark', *(f'd{i}' for i in range(8)))
    b.outs('flash')
    b.power()
    return b


def machine(m):
    m.volts = 12
    m.board('eye', 'eye')
    m.board('early', 'beats', controls={})
    m.board('late', 'beats')
    m.board('pattern', 'pattern')
    m.net('eye.DARK', 'pattern.DARK')
    for i in range(4):
        m.net(f'early.D{i}', f'pattern.D{i}')
        m.net(f'late.D{i}', f'pattern.D{i + 4}')
    m.other('mains', 120)
    m.low('mains.-')
    for i in (1, 2):                   # a transistor each: a cold lamp draws ten amps as it lights
        m.board(f'drive{i}', 'drive')
        m.rails['vcc'].remove(f'drive{i}.VCC')
        m.load(f'lamp{i}', 144)
        m.net(f'drive{i}.COIL', f'lamp{i}.-')
    m.net('pattern.FLASH', 'drive1.ON', 'drive2.ON')
    m.net('mains.+', 'drive1.VCC', 'drive2.VCC', 'lamp1.+', 'lamp2.+')


def schematic(m):
    """The works in the base, a white tower with a red band, and the lantern behind glass on top."""
    s = Schematic.cased('lighthouse', m, (('eye', '*', '|'), ('early', 'late', '')), 'copper', 'create:copper_casing', size=(5, 13, 5), rack=2)
    s.fill(1, 4, 1, 3, 8, 3, 'white_concrete')
    s.fill(1, 6, 1, 3, 6, 3, 'red_concrete')
    s.fill(2, 4, 2, 2, 8, 2, 'air')    # the wires' way up
    s.fill(0, 9, 0, 4, 9, 4, 'create:copper_casing')
    s.set(2, 9, 2, 'air')
    for x in range(5):
        for z in range(5):
            if x in (0, 4) or z in (0, 4):
                s.set(x, 10, z, 'iron_bars', north=z > 0 and x in (0, 4), south=z < 4 and x in (0, 4), west=x > 0 and z in (0, 4),
                      east=x < 4 and z in (0, 4), waterlogged=False)
            elif (x, z) != (2, 2):
                s.fill(x, 10, z, x, 11, z, 'create:framed_glass')
    for name, y, facing in (('lamp1', 10, 'down'), ('lamp2', 11, 'up')):
        s.device(name, 'voltaic:incandescent_lamp', (2, y, 2), {'id': 'voltaic:incandescent_lamp'}, facing=facing, light=0, bulb='120v_100w',
                 filament='cold')
    s.fill(1, 12, 1, 3, 12, 3, 'create:copper_casing')
    s.source('mains', s.cell(), 120, redstone=False)
    s.stow(m)

    knob = m.part('eye', 'T')
    for name, i in (('early', 0), ('early', 1), ('late', 0)):
        s.turn_to(name, m.part(name, 'SL', i), 1)
    s.turn_to('eye', knob, 1)
    s.use(s.lever)
    s.wait(40)
    s.level('eye.DARK', -1, 1, 20)
    s.turn_to('eye', knob, 0)          # by day too, with the knob right down
    s.level('eye.DARK', 9, 12, 20)
    for lit in (True, False, True, False, True, False, True, False):
        s.state('lamp1', 'filament', 'lit' if lit else 'cold', 100)
    s.turn_to('eye', knob, 1)
    s.level('eye.DARK', -1, 1, 20)
    s.state('lamp1', 'filament', 'cold', 60)
    s.wait(60)
    s.state('lamp1', 'filament', 'cold', 1)
    return s
