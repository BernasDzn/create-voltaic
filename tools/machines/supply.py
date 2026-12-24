"""A workshop power supply: 120 V AC in, and on the front +12, +5, +3.3, -5 and a voltage of your choice.

Two transformers with a bridge and an electrolytic each make a rough 17 V either side of
ground, which is the mains' neutral; regulators cut that to size. The terminals are the pins of the
bare board on the front.
"""
from pcb import Board
from schematic import Schematic


def _rectifier(name, top, low):
    """Mains to about 17 V: the fuse that heals, the transformer, the bridge, and what keeps spikes and hum out."""
    b = Board(name, 120, 2)
    b.part('POLYFUSE', ['live', 'p'], 0.1)
    b.part('TRANSFORMER', {'P1': 'p', 'P2': 'gnd', 'S1': 's1', 'S2': 's2'}, 8)
    b.part('BRIDGE', [top, 's1', 's2', low])
    b.part('ELECTROLYTIC', [top, low], '2200u')
    b.part('ELECTROLYTIC', [top, low], '2200u')
    b.part('TVS', [top, low], 27)
    b.part('FERRITE', ['rough', 'raw'], 600)
    b.ins('live')
    b.pin('GND', 'gnd', 'GND')
    return b


def plus():
    b = _rectifier('Supply plus', 'rough', 'gnd')
    b.outs('raw')
    return b


def minus():
    """The other half, with its bridge's + on ground."""
    b = _rectifier('Supply minus', 'gnd', 'rough')
    b.outs('raw')
    return b


def regulators():
    """+12 and +5 from the upper half, +3.3 from the five, -5 from the lower half."""
    b = Board('Supply regulators', 17, 2)
    b.part('REGULATOR_12V', {'IN': 'raw', 'GND': 'gnd', 'OUT': 'v12'})
    b.part('REGULATOR_5V', {'IN': 'raw', 'GND': 'gnd', 'OUT': 'v5'})
    b.part('REGULATOR_3V3', {'IN': 'v5', 'GND': 'gnd', 'OUT': 'v33'})
    b.part('REGULATOR_NEG5V', {'IN': 'neg', 'GND': 'gnd', 'OUT': 'n5'})
    for n in ('v12', 'v5', 'v33'):
        b.part('ELECTROLYTIC', [n, 'gnd'], '10u')
    b.part('ELECTROLYTIC', ['gnd', 'n5'], '10u')
    b.pin('VCC', 'raw', 'RAW')
    b.pin('VCC', 'neg', 'NEG', volts=17)
    b.pin('GND', 'gnd', 'GND')
    b.outs('v12', 'v5', 'v33', 'n5')
    return b


def adjust():
    """The voltage of your choice: 1.25 V and up, by the knob, with a meter on it."""
    b = Board('Supply adjust', 17, 2)
    b.part('REGULATOR_ADJ', {'IN': 'raw', 'ADJ': 'adj', 'OUT': 'out'})
    b.r('240', 'out', 'adj')
    b.part('POT', ['adj', 'gnd', 'gnd'], '2.5k', at=(6, 12, 0))
    b.part('VOLTMETER', ['out', 'gnd'], 15, at=(6, 5, 0))
    b.part('ELECTROLYTIC', ['out', 'gnd'], '10u')
    b.pin('VCC', 'raw', 'RAW')
    b.pin('GND', 'gnd', 'GND')
    b.outs('out')
    return b


def posts():
    """What you wire to, each with a lamp. OK lights by an exact reference when the five volts are really there."""
    b = Board('Supply posts', 12, 2)
    rails = (('v12', 'V12', 'red', '1.5k', 1, '+12'), ('v5', 'V5', 'yellow', '470', 4, '+5'), ('v3', 'V33', 'green', '220', 7, '+3.3'),
             ('m5', 'N5', 'blue', '470', 10, '-5'), ('adj', 'ADJ', 'white', '1.5k', 13, 'ADJ'))
    for net, _, colour, ohms, x, word in rails:
        if net == 'm5':
            b.led(colour, 'gnd', f'l{net}', at=(x, 5, 1))
        else:
            b.led(colour, f'l{net}', 'gnd', at=(x, 5, 1))
        b.r(ohms, net, f'l{net}')
        b.label(x, 9, word, d=3)
    b.part('SHUNT_REFERENCE', {'REF': 'ref', 'A': 'gnd', 'K': 'k'})
    b.r('8.2k', 'v5', 'ref')
    b.r('10k', 'ref', 'gnd')
    b.led('green', 'a', 'k', area=(0, 10, 15, 15))
    b.r('220', 'v5', 'a')
    b.pin('VCC', 'v12', 'V12', volts=12, at=(1, 1))
    for net, name, _, _, x, volts in rails[1:]:
        b.pin('VCC', net, name, volts=17 if net == 'adj' else abs(float(volts)), at=(x, 1))
    b.pin('GND', 'gnd', 'GND', at=(15, 1))
    return b


def machine(m):
    m.volts, m.hertz = 120, 50
    m.board('adjust', 'adjust')
    m.board('posts', 'posts')
    m.board('plus', 'plus')
    m.board('minus', 'minus')
    m.high('plus.LIVE', 'minus.LIVE')
    m.board('regulators', 'regulators')
    m.net('plus.RAW', 'regulators.RAW', 'adjust.RAW')
    m.net('minus.RAW', 'regulators.NEG')
    for v in ('V12', 'V5', 'V33', 'N5'):
        m.net(f'regulators.{v}', f'posts.{v}')
    m.net('adjust.OUT', 'posts.ADJ')


def schematic(m):
    """The posts stay bare: their pins are where the workshop's wires go."""
    s = Schematic.cased('supply', m, (('adjust', '*'), ('posts!', '|')), 'andesite', 'create:andesite_casing')
    s.stow(m)
    s.use(s.lever)
    for pin, low, high in (('V12', 11.5, 12.5), ('V5', 4.8, 5.2), ('V33', 3.2, 3.4), ('N5', -5.2, -4.8), ('ADJ', 7.4, 8.3)):
        s.level(f'posts.{pin}', low, high, 100)
    knob = m.part('adjust', 'T')
    s.turn_to('adjust', knob, 0)
    s.level('posts.ADJ', 1.1, 1.4, 60)
    s.turn_to('adjust', knob, 1)
    s.level('posts.ADJ', 12.5, 15, 60)
    s.wait(60)
    s.level('posts.V12', 11.5, 12.5, 1)
    return s
