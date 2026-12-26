"""A hut with a small Voltaic-65 in it, for a far place: it starts by itself, tells station 1 by radio what changes on its wires, and
switches what it is told to. The boards are the hall's (voltaic65.py, radio65.py), but for the program, and one supply of twelve volts
feeds them all.

Seen from the door, where one looks south; the screen with the keyboard under it is in the middle of the wall:

    memory     program  |                |  receiver  sender
    processor  clock    |     screen     |  radio     supply
    outputs    inputs   |  lever  keys   |  power     stake
"""
import voltaic65
from radio65 import MAST, aerial, radio, radio_boards, radio_wires, receiver, sender  # noqa: F401
from schematic import Schematic
from voltaic65 import (DARK, GLASS, IRON, KEYS, LIGHT, PANEL, SCREEN, STONE, WINDOW, clock, inputs, memory, outputs, plaque,  # noqa: F401
                       processor, regulators)


def program():
    return voltaic65.program('OUTPOST')


def computer(m, *cards):
    """The boards of a hut, and these besides."""
    m.volts = 12
    for name, drawing in (('power', 'regulators'), ('clock', 'clock'), ('processor', 'processor'), ('memory', 'memory'),
                          ('program', 'program'), *((c, c) for c in cards), ('radio', 'radio')):
        m.board(name, drawing)
    m.controls['clock'] = {m.part('clock', 'T'): 0.8}
    m.bus(*m.boards, screen=SCREEN, keys=KEYS)
    radio_boards(m, SEND_AT, HEAR_AT)
    m.rails['vcc'].remove('power.VCC')
    m.high('power.RAW')


def machine(m):
    computer(m, 'inputs', 'outputs')
    m.spare(*(f'outputs.OUT {i}' for i in range(1, 9)), *(f'inputs.IN {i}' for i in range(1, 9)))


WIDE, LONG = 11, 8
CARDS = 5                       # the wall with the boards in it (z); behind it the backplanes, and behind them the outer wall
WEST, EAST = 1, 9               # the side walls (x)
ROOF = 5
SEND_AT, HEAR_AT = 0.50, 0.437      # where the knobs of the two radio boards are in tune with this aerial


def slot(column, row):
    """A place in the wall: column 0 to 6 from the left, row 0 the uppermost."""
    return EAST - 1 - column, ROOF - 1 - row, CARDS


def hut(s, sign):
    s.fill(WEST, 0, 1, EAST, 0, LONG - 1, STONE)
    s.fill(WEST + 1, 0, 2, EAST - 1, 0, CARDS - 1, DARK)
    for x in range(WEST, EAST + 1):
        for z in range(1, LONG):
            side, end = x in (WEST, EAST), z in (1, LONG - 1)
            if side or end:
                post = side and end or x in (4, 6) and z == 1 or side and z == CARDS
                window = z == 1 and x in (2, 3, 7, 8) or side and z in (2, 3, 4)
                for y in range(1, ROOF):
                    s.set(x, y, z, IRON if post else WINDOW if window and y in (2, 3) else PANEL)
            edge = side or z in (1, LONG - 1)
            s.set(x, ROOF, z, IRON if edge or z >= CARDS else LIGHT if z == 3 and x in (3, 5, 7) else PANEL)
            if edge:
                s.set(x, ROOF + 1, z, 'create:polished_cut_deepslate_slab', type='bottom', waterlogged=False)
    s.fill(5, 1, 1, 5, 3, 1, 'air')
    for x in (4, 5, 6):
        s.set(x, 0, 0, 'create:polished_cut_deepslate_stairs', facing='south', half='bottom', shape='straight', waterlogged=False)
    s.board('name', plaque((7, 2.4, sign)), (5, 4, 0), cover='brass')


def build(m, name='outpost', sign='OUTPOST'):
    s = Schematic(name, (WIDE, ROOF + 2 + MAST, LONG))
    hut(s, sign)
    wires = 'outputs' in m.boards
    free = {slot(5, 0), slot(6, 0), slot(6, 1), slot(6, 2)} | (set() if wires else {slot(0, 2), slot(1, 2)})     # what isn't on the bus
    for column in range(7):
        for row in range(4):
            x, y, z = slot(column, row)
            s.set(x, y, z + 1, 'voltaic:backplane' if row < 3 and (x, y, z) not in free else IRON)
            if row == 3 or (column, row) == (4, 2) or not wires and row == 2 and column < 2:
                s.set(x, y, z, PANEL)
    for name, *at in (('memory', 0, 0), ('program', 1, 0), ('processor', 0, 1), ('clock', 1, 1),
                      *((('outputs', 0, 2), ('inputs', 1, 2)) if wires else ()), ('receiver', 5, 0), ('sender', 6, 0), ('radio', 5, 1), ('power', 5, 2)):
        s.board(name, m.text(name), slot(*at), controls=m.controls[name])
    for column in (2, 3, 4):
        for row in (0, 1):
            s.set(*slot(column, row), 'voltaic:led_screen', facing='north', top=row == 0, bottom=row == 1, left=column == 2, right=column == 4)
    s.named['screen'] = slot(3, 1), {w: (i, (0.5, 0.5, 0.5)) for i, w in enumerate(SCREEN)}
    s.device('keys', 'voltaic:keyboard', slot(3, 2), terminals={w: i for i, w in enumerate(KEYS)}, facing='north')
    x, y, z = slot(3, 3)
    s.set(x, y, z - 1, 'create:red_seat', waterlogged=False)

    # its volts, and the stake in clay
    s.source('ps', slot(6, 1), m.volts, redstone=False)
    s.anchor('ps', {'+': (0.25, 0.81, 0.25), '-': (0.75, 0.81, 0.25)})
    s.taut('ps.+', 'power.RAW')
    s.taut('ps.-', 'power.GND')
    x, y, z = slot(6, 3)
    s.set(x, y, z, 'clay')
    s.device('stake', 'voltaic:earth_stake', slot(6, 2), terminals={'earth': 0}, waterlogged=False)
    s.set(x + 1, ROOF + 1, CARDS, 'air')
    aerial(s, x, ROOF + 1, CARDS, (x + 1, ROOF + 1, CARDS), 'up')
    radio_wires(s, 'ps.+', 'ps.-')
    return s


def lamp_and_lever(s):
    """The first of the outputs lights a lamp outside, a lever closes the last of the inputs."""
    x, y, z = slot(0, 2)
    s.comparator((x + 1, y, z), 'west')
    lamp, lever = (x + 2, y, z), slot(2, 2)
    s.set(*lamp, 'redstone_lamp', lit=False)
    s.fill(x + 2, 0, z, x + 2, y - 1, z, IRON)
    s.set(*lever, 'lever', face='wall', facing='north', powered=False)
    s.lamp, s.lever = lamp, lever
    return s


def schematic(m):
    s = lamp_and_lever(build(m))
    s.says('screen', r'STATION 2\s+ORDERS', 200)
    return s
