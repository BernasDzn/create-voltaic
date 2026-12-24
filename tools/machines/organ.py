"""A colour organ: play its note blocks and three coloured windows light up, red for low notes, green for the
middle ones, blue for high ones, brighter the louder the sound.

A microphone hears the note and three resonant filters pick its pitch. Each filter's peaks charge a capacitor,
and a Darlington gives that voltage to the lamp behind the window.
"""
from pcb import Board
from schematic import Schematic

BANDS = (('low', '22n', '13k', '12k', '150k', '18k'), ('mid', '10n', '16k', '15k', '200k', '24k'), ('high', '10n', '10k', '9.1k', '120k', '15k'))
SCALE = (0, 2, 4, 5, 7, 9, 11, 12, 14, 16, 17, 19, 21)


def ear():
    """The microphone and its amplifier; a filter for each band, one transistor each, and a follower that gives the lamp
    the filter's peaks to live on. The cold lamp draws them down, so it can't surge."""
    b = Board('Organ ear', 15, 4, ('gnd', 'vcc'))
    b.part('MICROPHONE', ['m', 'gnd'], 100, at=(3, 5, 0))
    b.label(4, 2, 'EAR', size=1.6)
    b.part('POT', ['f', 'f', 'e2'], '1k', at=(11, 4, 0))
    b.label(12, 8, 'GAIN', size=1.6)
    b.r('680', 'vcc', 'm')
    b.c('100n', 'm', 'g')
    b.r('1M', 'g', 'gnd')
    b.part('JFET', {'G': 'g', 'D': 'd', 'S': 's'}, 2)
    b.r('3.9k', 'vcc', 'd')
    b.r('470', 's', 'gnd')
    b.part('ELECTROLYTIC', ['s', 'gnd'], '22u')
    b.c('1u', 'd', 'b')
    b.part('NPN', {'B': 'b', 'C': 'loud', 'E': 'e2'}, 200)
    b.r('470k', 'loud', 'b')
    b.r('2.2k', 'vcc', 'loud')
    b.r('47', 'f', 'gnd')
    for n, c, r1, r2, r3, rb in BANDS:
        b.r(r1, 'loud', f'{n}x')
        b.r(r2, f'{n}x', 'gnd')
        b.c(c, f'{n}x', f'{n}c')
        b.c(c, f'{n}x', f'{n}b')
        b.r(r3, f'{n}c', f'{n}b')
        b.part('NPN', {'B': f'{n}b', 'C': f'{n}c', 'E': 'gnd'}, 800)
        b.r(rb, f'{n}b', 'gnd')
        b.r('3.3k', 'vcc', f'{n}c')
        b.c('470n', f'{n}c', f'{n}d')
        b.part('SCHOTTKY', ['gnd', f'{n}d'], 40)
        b.part('SCHOTTKY', [f'{n}d', f'{n}p'], 40)
        b.c('1u', f'{n}p', 'gnd')
        b.part('DARLINGTON', {'B': f'{n}p', 'C': 'vcc', 'E': n}, '20k')
        b.outs(n)
    b.power()
    return b


def machine(m):
    m.volts = 15
    m.board('ear', 'ear')
    for n in ('LOW', 'MID', 'HIGH'):
        m.load(f'{n.lower()}lamp', 14.4)
        m.net(f'ear.{n}', f'{n.lower()}lamp.+')
        m.low(f'{n.lower()}lamp.-')


def schematic(m):
    """A keyboard of note blocks along the front, a button on each, and above it a window for every band."""
    s = Schematic.cased('organ', m, (('',) * 11, (), (), ('', '', '', '*', '', 'ear', '', '|'), (), ()), 'brass', 'create:brass_casing',
                        trim='stripped_dark_oak_log', at=(0, 0, 1), size=(13, 8, 6), rack=2)
    s.fill(0, 0, 1, 12, 0, 1, 'create:brass_casing')
    for i, note in enumerate(SCALE):
        s.set(12 - i, 1, 1, 'note_block', instrument='harp', note=note, powered=False)
        s.set(12 - i, 1, 0, 'polished_blackstone_button' if note % 12 in (0, 5, 7) else 'stone_button', face='wall', facing='north', powered=False)
    for x in range(1, 12):
        for z in (3, 4):
            if (x, z) != (s.lever[0], 3):
                s.set(x, 3, z, 'white_concrete')
    for x, colour, lamp in ((10, 'red', 'lowlamp'), (6, 'lime', 'midlamp'), (2, 'blue', 'highlamp')):
        s.fill(x - 1, 4, 2, x + 1, 6, 2, f'{colour}_stained_glass')
        s.fill(x - 1, 4, 5, x + 1, 6, 5, 'white_concrete')
        s.device(lamp, 'voltaic:incandescent_lamp', (x, 5, 4), {'id': 'voltaic:incandescent_lamp'}, facing='north', light=0, bulb='12v_10w',
                 filament='cold')
    for x in (4, 8):
        s.fill(x, 4, 3, x, 6, 4, 'white_concrete')
    # a lamp's wires hang straight down behind it, and go to the ear under the floor
    for x, lamp, z in ((10, 'lowlamp', 4), (6, 'midlamp', 4), (2, 'highlamp', 4)):
        s.hub((x, 2, z), f'{lamp}.-')
        s.hub((x, 2, z - 1), f'{lamp}.+')
    s.cells = [c for c in s.cells if c[1] < 3]
    s.stow(m)
    s.use(s.lever)
    s.wait(40)
    for i, end in ((0, 'LOW'), (6, 'MID'), (11, 'HIGH')):
        s.use((12 - i, 1, 0))
        s.level(f'ear.{end}', 3, 12, 20)
        s.level(f'ear.{end}', -1, 1, 60)
    s.wait(60)
    s.level('ear.LOW', -1, 1, 1)
    return s
