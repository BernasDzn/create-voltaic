"""Boards that several machines have on their fronts."""
from pcb import Board

FOUR = ('gnd', 'vcc')


def digit(colour='red', volts=5):
    """One big seven-segment digit that shows the number on D0-3 while LIT is high; blank from ten up."""
    b = Board('Digit', volts, 4, FOUR)
    b.part('SEVEN_SEGMENT', {**{s: 's' + s for s in 'abcdefg'}, 'CC': 'gnd'}, colour, at=(5, 5, 0))
    b.part('SEGMENT_DRIVER', {**{l: f'd{i}' for i, l in enumerate('ABCD')}, '/LT': 'vcc', '/BL': 'lit', 'LE': 'gnd',
                              **{s: s for s in 'abcdefg'}})
    for s in 'abcdefg':
        b.r('330' if volts == 5 else '1k', s, 's' + s)
    b.ins('d0', 'd1', 'd2', 'd3', 'lit')
    b.power()
    return b


def lamp(colour='green', volts=5):
    """A name with a lamp over it, lit while IN is high: the machine writes the name on."""
    b = Board('Lamp', volts, 1)
    b.led(colour, 'a', 'gnd', at=(7, 4, 0))
    b.r({5: '330', 12: '1k', 24: '2.2k'}[volts], 'in', 'a')
    b.pin('IN', 'in', 'IN')
    b.pin('GND', 'gnd', 'GND')
    return b
