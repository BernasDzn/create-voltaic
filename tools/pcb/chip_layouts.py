"""The boards of docs/layouts/chip: a microcontroller with each of the programs it comes with, ready to put on the table.

    python3 tools/pcb/chip_layouts.py [name ...]

The programs are solver/src/main/resources/.../board/chip/*.bas; ChipBoardsTest sees to it that they are the ones on the boards
and that the boards do what they are for.
"""
import base64
import os
import sys
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'machines'))
from pcb import Board  # noqa: E402

ROOT = os.path.join(HERE, '..', '..')
PROGRAMS = os.path.join(ROOT, 'solver/src/main/resources/io/github/bernasdzn/voltaic/solver/board/chip')


def packed(name):
    """A program as ChipProgram.pack puts it into the chip."""
    with open(os.path.join(PROGRAMS, name + '.bas')) as f:
        c = zlib.compressobj(9, zlib.DEFLATED, -15)
        return base64.urlsafe_b64encode(c.compress(f.read().rstrip().encode()) + c.flush()).decode().rstrip('=')


def board(title, program, pins, layers=2):
    b = Board(title, 12, layers)
    b.part('MICROCONTROLLER', pins, text=packed(program), dirs=1)
    # (along the edges, so that no wire lies over the chip)
    b.pin('VCC', 'vcc', 'VCC', area=(0, 0, 0, 10))
    b.pin('GND', 'gnd', 'GND', area=(0, 0, 0, 10))
    return b


def outs(b, *nets):
    b.outs(*nets, area=(4, 15, 15, 15))


def lamp(b, colour, pin, at, r='1k'):
    b.led(colour, pin, pin + '_r', at=at)
    b.r(r, pin + '_r', 'gnd')


def speaker(b):
    """Steady current would only warm its coil: the capacitor keeps that away."""
    b.c('10u', 'spk', 'coil')
    b.part('SPEAKER', ['coil', 'gnd'], 500)


def blink():
    b = board('Blinking light', 'blink', {'P7': 'lamp'}, 1)
    lamp(b, 'red', 'lamp', (12, 7, 0))
    outs(b, 'lamp')
    return b


def night_light():
    b = board('Night light', 'night_light', {'P1': 'eye', 'P7': 'lamp'}, 1)
    b.part('PHOTOCELL', ['vcc', 'eye'], '20k', at=(2, 3, 0))
    b.r('10k', 'eye', 'gnd')
    lamp(b, 'white', 'lamp', (12, 7, 0))
    outs(b, 'lamp')
    return b


def traffic_light():
    b = board('Traffic light', 'traffic_light', {'P2': 'walk', 'P5': 'red', 'P6': 'amber', 'P7': 'green', 'SPK': 'spk'})
    for i, (c, n) in enumerate((('red', 'red'), ('yellow', 'amber'), ('green', 'green'))):
        lamp(b, c, n, (13, 3 + 3 * i, 0))
    b.part('BUTTON', ['vcc', 'walk'], at=(3, 12, 0))
    b.label(3, 14, 'WALK', size=1.9)
    speaker(b)
    outs(b, 'red', 'amber', 'green')
    return b


def doorbell():
    b = board('Doorbell', 'doorbell', {'P2': 'push', 'SPK': 'spk'})
    b.part('BUTTON', ['vcc', 'push'], at=(3, 12, 0))
    b.label(3, 14, 'RING', size=1.9)
    speaker(b)
    b.pin('IN', 'door', 'PUSH', area=(0, 0, 0, 15))            # a push button at the door, from here to the supply
    b.r('10k', 'door', 'push')  # (whatever it brings, the one on the board can ring)
    return b


def dice():
    b = board('Dice', 'dice', {'P2': 'throw', 'SPK': 'spk', **{f'P{i}': f'd{i}' for i in range(5, 12)}})
    for i, (x, y) in {5: (8, 1), 6: (8, 4), 7: (8, 7), 8: (14, 7), 9: (14, 1), 10: (14, 4), 11: (11, 4)}.items():
        lamp(b, 'white', f'd{i}', (x, y, 0))
    b.part('BUTTON', ['vcc', 'throw'], at=(2, 4, 0))
    b.label(3, 6, 'THROW', size=1.9)
    speaker(b)
    return b


def lock():
    b = board('Code lock', 'lock', {'P2': 'k1', 'P3': 'k2', 'P4': 'k3', 'P7': 'open', 'SPK': 'spk'})
    for i in range(3):
        b.part('BUTTON', ['vcc', f'k{i + 1}'], at=(3 + 4 * i, 12, 0))
        b.label(3 + 4 * i, 14, str(i + 2), size=2.2)
    lamp(b, 'green', 'open', (13, 3, 0))
    speaker(b)
    outs(b, 'open')
    return b


if __name__ == '__main__':
    for n in sys.argv[1:] or ('blink', 'night_light', 'traffic_light', 'doorbell', 'dice', 'lock'):
        globals()[n]().write(os.path.join(ROOT, 'docs/layouts/chip', n + '.pcb'), seconds=60)
