"""A weather station: warmth and daylight as two bars, and one lamp that says how it is.

The sensors sit on the front, so they feel the air and the light of the place it is built in.
"""
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')


def sensors():
    """The thermometer, and light as the logarithm that a diode makes of a phototransistor's current."""
    b = Board('Weather sensors', 12, 2)
    b.part('TEMP_SENSOR', {'VS': 'vcc', 'OUT': 't', 'GND': 'gnd'})
    b.part('PHOTOTRANSISTOR', ['sun', 'l'], at=(7, 5, 0))
    b.r('1k', 'vcc', 'sun')            # full sun would make it a short
    b.d('l', 'gnd')
    b.r('100k', 'l', 'gnd')
    b.label(8, 11, 'SENSOR', size=2)
    b.part('OPAMP_QUAD', {'VCC': 'vcc', 'GND': 'gnd', '1IN+': 't', '1IN-': 'ta', '1OUT': 'warm', '2IN+': 'l', '2IN-': 'la', '2OUT': 'light',
                          '3IN+': 'gnd', '3IN-': 'n3', '3OUT': 'n3', '4IN+': 'gnd', '4IN-': 'n4', '4OUT': 'n4'})
    b.r('90k', 'warm', 'ta')           # ten times: a tenth of a volt a degree
    b.r('10k', 'ta', 'gnd')
    b.r('30k', 'light', 'la')          # four times
    b.r('10k', 'la', 'gnd')
    b.outs('warm', 'light')
    b.power()
    return b


def _bar(name, colours, top, bottom, word):
    """Ten lamps; REF makes 1.25 V over ADJ, and dividers set where the bar starts and ends."""
    b = Board(name, 12, 4, FOUR)
    for i, c in enumerate(colours, 1):
        b.led(c, 'vcc', f'l{i}', at=(2 + i, 4, 1))
    b.label(8, 10, word, size=2.4)
    b.part('BAR_DRIVER', {**{f'L{i}': f'l{i}' for i in range(1, 11)}, 'V+': 'vcc', 'V-': 'gnd', 'SIG': 'sig', 'RLO': 'lo', 'RHI': 'hi',
                          'REF': 'ref', 'ADJ': 'gnd', 'MODE': 'vcc'})
    b.r('1.5k', 'ref', 'gnd')
    for net, volts in (('hi', top), ('lo', bottom)):
        if volts == 0:
            b.r('10', net, 'gnd')
            continue
        r = 1000                       # stiff beside the driver's own chain
        b.r(round(r * (12 - volts) / volts), 'vcc', net)
        b.r(r, net, 'gnd')
    b.ins('sig')
    b.power()
    return b


def bar_warm():
    return _bar('Weather warmth', ['blue'] * 3 + ['green'] * 4 + ['red'] * 3, 4.0, 0, 'WARMTH')


def bar_light():
    return _bar('Weather daylight', ['yellow'] * 10, 2.4, 1.5, 'DAYLIGHT')


def comfort():
    """Blue under 10 degrees, red over 30, green between. The fourth comparator gives NIGHT to redstone."""
    b = Board('Weather comfort', 12, 2)
    b.part('RGB_LED', ['r', 'gnd', 'g', 'b'], at=(6, 4, 0))
    b.label(8, 10, 'WEATHER', size=2.2)
    b.part('COMPARATOR_QUAD', {'VCC': 'vcc', 'GND': 'gnd', '1IN+': 'warm', '1IN-': 'hot', '1OUT': 'r1', '2IN+': 'cold', '2IN-': 'warm', '2OUT': 'b1',
                               '3IN+': 'warm', '3IN-': 'cold', '3OUT': 'g1', '4IN+': 'dusk', '4IN-': 'light', '4OUT': 'night'})
    b.r('9.1k', 'vcc', 'hot')
    b.r('2k', 'hot', 'cold')
    b.r('1k', 'cold', 'gnd')
    b.r('10k', 'vcc', 'x')
    b.r('1.5k', 'x', 'dusk')
    b.r('1.5k', 'dusk', 'gnd')
    b.r('470k', 'night', 'dusk')       # a little hysteresis, so dusk doesn't flicker
    for c in 'rgb':
        b.r('1k', 'vcc', c + '1')
        b.d(c + '1', c)
    b.r('4.7k', 'vcc', 'night')
    b.part('NPN', {'B': 'rb', 'C': 'g1', 'E': 'gnd'}, 100)
    b.r('10k', 'r1', 'rb')             # green goes out while it is hot
    b.outs('night')
    b.ins('warm', 'light')
    b.power()
    return b


def machine(m):
    m.volts = 12
    for n in ('sensors', 'comfort', 'bar_warm', 'bar_light'):
        m.board(n, n)
    m.net('sensors.WARM', 'bar_warm.SIG', 'comfort.WARM')
    m.net('sensors.LIGHT', 'bar_light.SIG', 'comfort.LIGHT')
    m.spare('comfort.NIGHT')


def schematic(m):
    """NIGHT works a lamp on the roof: a comparator reads the board on the front through the wall."""
    s = Schematic.cased('weather', m, (('comfort', 'sensors', '*'), ('bar_warm', 'bar_light', '|')), 'copper', 'create:copper_casing')
    x = s.named['comfort'][0][0]
    s.comparator(s.cell((x, 2, 2)), 'north')
    s.set(*s.cell((x, 1, 2)), 'create:copper_casing')
    s.set(x, 3, 3, 'redstone_lamp', lit=False)
    s.stow(m)
    s.use(s.lever)
    s.level('sensors.WARM', 0.5, 5, 100)
    s.level('bar_warm.SIG', 0.5, 5, 20)
    s.wait(40)
    return s
