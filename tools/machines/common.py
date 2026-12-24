"""Boards that several machines have."""
from pcb import Board

FOUR = ('gnd', 'vcc')
LAMP_OHMS = {5: '330', 9: '680', 12: '1k', 24: '2.2k'}


def _digit(volts, colour, hold=False):
    b = Board(f'Digit {volts}V {colour}{" hold" if hold else ""}', volts, 4, FOUR)
    b.part('SEVEN_SEGMENT', {**{s: 's' + s for s in 'abcdefg'}, 'CC': 'gnd'}, colour, at=(5, 5, 0))
    b.part('SEGMENT_DRIVER', {**{l: f'd{i}' for i, l in enumerate('ABCD')}, '/LT': 'vcc', '/BL': 'lit', 'LE': 'hold' if hold else 'gnd',
                              **{s: s for s in 'abcdefg'}})
    for s in 'abcdefg':
        b.r(LAMP_OHMS[volts], s, 's' + s)
    b.ins('d0', 'd1', 'd2', 'd3', 'lit', *(['hold'] if hold else []))
    b.power()
    return b


def digit():
    """One big seven-segment digit that shows the number on D0-3 while LIT is high; blank from ten up."""
    return _digit(5, 'red')


def digit_green():
    return _digit(5, 'green')


def digit_hold():
    """Keeps the number it shows while HOLD is high."""
    return _digit(5, 'yellow', True)


def digit_yellow():
    return _digit(5, 'yellow')


def _lamp(volts, colour):
    b = Board(f'Lamp {volts}V {colour}', volts, 1)
    b.led(colour, 'a', 'gnd', at=(7, 4, 0))
    b.r(LAMP_OHMS[volts], 'in', 'a')
    b.pin('IN', 'in', 'IN')
    b.pin('GND', 'gnd', 'GND')
    return b


def lamp():
    """A name with a lamp over it, lit while IN is high: the machine writes the name on."""
    return _lamp(5, 'green')


def lamp_red():
    return _lamp(5, 'red')


def lamp_yellow():
    return _lamp(5, 'yellow')


def lamp_blue():
    return _lamp(5, 'blue')


def lamp_white():
    return _lamp(5, 'white')


def _plate(volts):
    b = Board(f'Name plate {volts}V', volts, 1)
    b.led('yellow', 'a', 'gnd', at=(7, 12, 0))
    b.r(LAMP_OHMS[volts], 'vcc', 'a')
    b.power()
    return b


def plate():
    """A name plate: a lamp that shows the machine is on, and room over it for its name."""
    return _plate(5)


def plate_12():
    return _plate(12)
