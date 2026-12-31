"""The Voltaic-65: a home computer that is switched on and programmed in BASIC, in a hall one walks about in.

Its boards are plugged into one bus, whose wires join their pins by name, so all of them are one circuit: a processor of the
65C02's kind, 32 KB of memory from $0000, 24 KB of programs from $A000, a clock with a knob, eight wires out to the world
and eight in ($8200), and a serial port with a tape recorder on it ($8300). The screen ($8000) and the keyboard ($8100) are
plugged into the bus as well, and so are lamps that show what is on it.
"""
from pcb import Board, lettering
from schematic import Schematic

A = [f'a{i}' for i in range(16)]
D = [f'd{i}' for i in range(8)]


# what a screen and a keyboard use of the bus, in the game's order (BusPads.java)
SCREEN = ['VCC', 'GND', 'A0', 'A1', 'A8', 'A9', '/IO', 'PHI2', 'RW'] + [f'D{i}' for i in range(8)]
KEYS = SCREEN + ['/RES', '/IRQ', '/NMI']
PORT = ['VCC', 'GND'] + [f'A{i}' for i in range(12) if i != 7] + ['/EXT', 'PHI2', 'RW'] + [f'D{i}' for i in range(8)]
NET = PORT[:2] + ['A7', '/IRQ', '/RES'] + PORT[2:]        # a network port


def card(name):
    b = Board(name, 5, 4, ('gnd', 'vcc'))
    b.c('100n', 'vcc', 'gnd')
    return b


def bus(b, *nets, address=()):
    """Pins on the bus's wires."""
    for n in [A[i] for i in address] + list(nets):
        b.pin('IN', n, {'res': '/RES', 'irq': '/IRQ', 'nmi': '/NMI', 'io': '/IO'}.get(n))
    b.power()


def supply():
    """Where the bus gets its five volts, with a store for when much is wanted at once, and a meter."""
    b = card('Power Card')
    b.part('ELECTROLYTIC', ['vcc', 'gnd'], '220u')
    b.part('ELECTROLYTIC', ['vcc', 'gnd'], '220u')
    b.part('TVS', ['vcc', 'gnd'], 6)
    b.part('VOLTMETER', ['vcc', 'gnd'], 10, at=(6, 4, 0))
    b.r('470', 'vcc', 'on')
    b.led('green', 'on', 'gnd', at=(15, 1, 1))
    b.pin('GND', 'gnd', 'GND', at=(5, 14))
    b.pin('VCC', 'vcc', 'VCC', at=(10, 14))
    return b


def regulators():
    """The power card for a rough supply, 8 to 15 volts from a dynamo that turns slowly: three regulators side by side make the
    bus's five. A warm regulator gives a little more than a cold one, so without a resistor behind each the warmest takes all of
    the load, until it is so hot that it switches itself off. A dynamo's armature won't have its current change at once: when the
    whole screen turns white the large capacitor gives the ten amperes until it has."""
    b = card('Regulator Card')
    b.part('ELECTROLYTIC', ['raw', 'gnd'], '22m')
    b.part('ELECTROLYTIC', ['vcc', 'gnd'], '220u')
    b.part('ELECTROLYTIC', ['vcc', 'gnd'], '220u')
    b.part('TVS', ['raw', 'gnd'], 18)
    for i in range(3):
        b.part('REGULATOR_5V', {'IN': 'raw', 'GND': 'gnd', 'OUT': f'five{i}'})
        b.r('0.22', f'five{i}', 'vcc')
    b.part('VOLTMETER', ['vcc', 'gnd'], 10, at=(6, 4, 0))
    b.r('470', 'vcc', 'on')
    b.led('green', 'on', 'gnd', at=(15, 1, 1))
    b.pin('GND', 'gnd', 'GND', at=(5, 14))
    b.pin('VCC', 'vcc', 'VCC', at=(10, 14))
    b.pin('VCC', 'raw', 'RAW', at=(14, 14), volts=15)
    return b


def lamps(name, bits, colour, beats=False):
    """Eight lamps for eight wires of the bus. They show how those stood when SHOW last went up: an eye can't follow twelve
    thousand cycles a second, but it can six of them, one in 2048. One of the cards counts."""
    b = card(name)
    b.part('OCTAL_FLIP_FLOP', {f'D{i + 1}': n for i, n in enumerate(bits)} | {f'Q{i + 1}': f'q{i}' for i in range(8)}
           | {'/OE': 'gnd', 'CLK': 'show'})
    b.part('RESISTOR_NETWORK', ['gnd'] + [f'k{i}' for i in range(8)], 330)
    for i in range(8):
        b.led(colour, f'q{i}', f'k{i}', at=(14 - 2 * i, 2, 1))
    if beats:
        b.part('RIPPLE_COUNTER', {'CLK': 'phi2', 'Q11': 'show'} | {f'Q{i}': None for i in range(1, 13) if i != 11})
        b.pin('IN', 'phi2')
    b.pin('OUT' if beats else 'IN', 'show')
    bus(b, *bits)
    return b


def lamps_high():
    return lamps('Address Lamps A15-A8', A[8:], 'red')


def lamps_low():
    return lamps('Address Lamps A7-A0', A[:8], 'red')


def lamps_data():
    return lamps('Data Lamps D7-D0', D, 'yellow', beats=True)


def processor():
    b = card('Processor Card')
    chip = {f'A{i}': A[i] for i in range(16)} | {f'D{i}': D[i] for i in range(8)}
    b.part('PROCESSOR', chip | {'R/W': 'rw', 'PHI2': 'phi2', 'SYNC': None, '/IRQ': 'irq', '/NMI': 'nmi', '/RES': 'res'})
    # whoever wants the processor pulls /IRQ down
    b.r('10k', 'irq', 'vcc')
    b.r('10k', 'nmi', 'vcc')
    b.r('470', 'vcc', 'on')
    b.led('green', 'on', 'gnd', at=(15, 1, 1))
    for n in A + D:
        b.pin('OUT', n)
    b.pin('OUT', 'rw')
    bus(b, 'phi2', 'res', 'irq', 'nmi')
    return b


def memory():
    """32 KB from $0000: chosen while PHI2 is high and A15 low."""
    b = card('Memory Card')
    b.part('RAM', {f'A{i}': A[i] for i in range(15)} | {f'D{i}': D[i] for i in range(8)} | {'/CE': 'ce', '/OE': 'gnd', '/WE': 'rw'})
    b.part('QUAD_NAND', {'1A': 'a15', '1B': 'a15', '1Y': 'low', '2A': 'low', '2B': 'phi2', '2Y': 'ce', '3Y': None, '4Y': None})
    b.r('470', 'vcc', 'on')
    b.led('green', 'on', 'gnd', at=(15, 1, 1))
    bus(b, *D, 'rw', 'phi2', address=range(16))
    return b


def program(text='BASIC'):
    """The upper 24 KB of the program memory from $A000, shown while the processor reads. The board also tells the others when they are
    meant: /IO is low for $8000 to $8FFF, where all that isn't memory is, and /EXT for $9000 to $9FFF, which is left to whoever
    adds a board."""
    b = card('Program Card')
    b.part('EPROM', {f'A{i}': A[i] for i in range(15)} | {f'D{i}': D[i] for i in range(8)} | {'VPP': 'vcc', '/CE': 'ce', '/OE': 'oe'},
           text=text)
    b.part('DECODER_3TO8', {'A': 'a12', 'B': 'a13', 'C': 'a14', 'G1': 'a15', '/G2A': 'gnd', '/G2B': 'gnd', '/Y0': 'io', '/Y1': 'ext'}
           | {f'/Y{i}': None for i in range(2, 8)})
    b.part('TRIPLE_NAND3', {'1A': 'a15', '1B': 'io', '1C': 'ext', '1Y': 'ce', '2A': 'rw', '2B': 'rw', '2C': 'rw', '2Y': 'oe', '3Y': None})
    b.r('470', 'vcc', 'on')
    b.led('green', 'on', 'gnd', at=(15, 1, 1))
    b.pin('OUT', 'io', '/IO')
    b.pin('OUT', 'ext', '/EXT')
    bus(b, *D, 'rw', address=range(16))
    return b


def clock():
    """The beat, 4 to 20 thousand a second by the knob, and the reset: by the button, and for as long as the bus has less than
    4.2 volts. Then the Zener diode lets nothing through, the first transistor is off and the second keeps the capacitor empty."""
    b = card('Clock Card')
    b.part('CLOCK', {'SET': 'set', 'OUT': 'phi2'})
    b.r('10k', 'set', 'slow')
    b.part('POT', ['gnd', 'gnd', 'slow'], '47k', at=(15, 5, 1))  # (part 2: see machine)
    b.r('10k', 'vcc', 'rc')
    b.part('ELECTROLYTIC', ['rc', 'gnd'], '10u')
    b.part('DIODE', ['sense', 'vcc'], 3.6)
    b.r('10k', 'sense', 'gnd')
    b.r('10k', 'sense', 'enough')
    b.part('NPN', {'B': 'enough', 'C': 'low', 'E': 'gnd'}, 200)
    b.r('10k', 'vcc', 'low')
    b.part('NPN', {'B': 'low', 'C': 'push', 'E': 'gnd'}, 200)
    b.r('100', 'rc', 'push')
    b.part('BUTTON', ['push', 'gnd'], at=(15, 11, 1))
    b.part('HEX_SCHMITT', {'1A': 'rc', '1Y': 'in_reset', '2A': 'in_reset', '2Y': 'res'} | {f'{i}Y': None for i in range(3, 7)})
    b.r('470', 'vcc', 'on')
    b.led('green', 'on', 'gnd', at=(15, 1, 1))
    b.label(8, 3, 'CLOCK', size=1.6)
    b.label(12, 10, 'RESET', size=1.6)
    b.pin('OUT', 'phi2')
    b.pin('OUT', 'res', '/RES')
    b.power()
    return b


def outputs():
    """Eight wires to the world: what was last written at $8200, with a light for each."""
    b = card('Output Card')
    # low while PHI2 is high in a cycle that writes there; as it ends the flip-flops take the byte
    b.part('DECODER_3TO8', {'A': 'a8', 'B': 'a9', 'C': 'phi2', 'G1': 'vcc', '/G2A': 'io', '/G2B': 'rw', '/Y6': 'take'}
           | {f'/Y{i}': None for i in (0, 1, 2, 3, 4, 5, 7)})
    b.part('OCTAL_FLIP_FLOP', {f'D{i + 1}': D[i] for i in range(8)} | {f'Q{i + 1}': f'q{i}' for i in range(8)} | {'/OE': 'gnd', 'CLK': 'take'})
    for i in range(8):
        b.r('470', f'k{i}', 'gnd', at=(14, 2 * i + 1, 2))
        b.led('red', f'q{i}', f'k{i}', at=(15, 2 * i, 1))
        b.pin('OUT', f'q{i}', f'OUT {i + 1}')
    bus(b, *D, 'rw', 'phi2', 'io', address=(8, 9))
    return b


def inputs():
    """Eight wires from the world, read at $8200, a switch for each on the board, and a reed for the eighth that closes while the
    board gets redstone."""
    b = card('Input Card')
    b.part('DECODER_3TO8', {'A': 'rw', 'B': 'a9', 'C': 'phi2', 'G1': 'vcc', '/G2A': 'io', '/G2B': 'a8', '/Y7': 'show'}
           | {f'/Y{i}': None for i in range(7)})
    names = ['1A1', '1A2', '1A3', '1A4', '2A1', '2A2', '2A3', '2A4']
    b.part('OCTAL_BUFFER', {n: f'in{i}' for i, n in enumerate(names)} | {n.replace('A', 'Y'): D[i] for i, n in enumerate(names)}
           | {'1/OE': 'show', '2/OE': 'show'})
    # through a kilohm: whatever is wired to the pin has the last word
    b.part('RESISTOR_NETWORK', ['vcc'] + [f'h{i}' for i in range(8)], '1k')
    for i in range(8):
        b.part('SLIDE_SWITCH', [None, f'in{i}', f'h{i}'], at=(2 * i, 3, 3))
        b.pin('IN', f'in{i}', f'IN {i + 1}')
    b.part('REDSTONE_RELAY', ['h7', 'in7'])
    for n in D:
        b.pin('OUT', n)
    bus(b, 'rw', 'phi2', 'io', address=(8, 9))
    return b


def tape():
    """The serial port at $8300, with what it takes to have a tape recorder's head on it. Going out, 1.2 mA or nothing leaves the
    tape magnetised all one way or all the other. Coming in, the coil gives a pulse of some 35 mV each time that changes, up or
    down: a transistor makes volts of it, and the port's own input, which takes a volt and a half to change its mind, the levels."""
    b = card('Tape Card')
    b.part('SERIAL_PORT', {f'D{i}': D[i] for i in range(8)}
           | {'A0': 'a0', 'R/W': 'rw', '/CS': 'cs', 'PHI2': 'phi2', '/RES': 'res', 'SET': 'set', 'RX': 'rx', 'TX': 'tx'})
    b.r('39k', 'set', 'gnd')
    b.part('DECODER_3TO8', {'A': 'a8', 'B': 'a9', 'C': 'vcc', 'G1': 'vcc', '/G2A': 'io', '/G2B': 'io', '/Y7': 'cs'}
           | {f'/Y{i}': None for i in range(7)})
    b.r('3.9k', 'tx', 'rec')
    b.c('1u', 'play', 'in')
    b.r('680k', 'rx', 'in')
    b.r('4.7k', 'vcc', 'rx')
    b.part('NPN', {'B': 'in', 'C': 'rx', 'E': 'e'}, 200)
    b.r('47', 'e', 'gnd')
    b.c('22n', 'rx', 'gnd')
    b.r('470', 'on', 'gnd')
    b.led('yellow', 'tx', 'on', at=(15, 1, 1))
    # by the names of the recorder's posts, in their order
    b.pin('OUT', 'rec', 'REC', at=(4, 15))
    b.pin('IN', 'play', 'PLAY', at=(8, 15))
    b.pin('GND', 'gnd', 'COM', at=(12, 15))
    for n in D:
        b.pin('OUT', n)
    bus(b, 'rw', 'phi2', 'io', 'res', address=(0, 8, 9))
    return b


def own():
    """No part of the machine: what a board of one's own begins with. A byte written from $9000 to $97FF stays on X1 to X8, and one
    read there is what Y1 to Y8 are at. The ports have the addresses from $9800 on."""
    b = card('Card of Your Own')
    b.part('DECODER_3TO8', {'A': 'rw', 'B': 'gnd', 'C': 'gnd', 'G1': 'phi2', '/G2A': 'ext', '/G2B': 'a11', '/Y0': 'take', '/Y1': 'show'}
           | {f'/Y{i}': None for i in range(2, 8)})
    b.part('OCTAL_FLIP_FLOP', {f'D{i + 1}': D[i] for i in range(8)} | {f'Q{i + 1}': f'x{i + 1}' for i in range(8)} | {'/OE': 'gnd', 'CLK': 'take'})
    names = ['1A1', '1A2', '1A3', '1A4', '2A1', '2A2', '2A3', '2A4']
    b.part('OCTAL_BUFFER', {n: f'y{i + 1}' for i, n in enumerate(names)} | {n.replace('A', 'Y'): D[i] for i, n in enumerate(names)}
           | {'1/OE': 'show', '2/OE': 'show'})
    for i in range(1, 9):
        b.pin('OUT', f'x{i}', f'X{i}')
        b.pin('IN', f'y{i}', f'Y{i}')
    b.pin('IN', 'ext', '/EXT')
    bus(b, *D, 'rw', 'phi2', address=(11,))
    return b


def computer(m):
    """The boards in the hall, not yet on their bus."""
    for name, drawing in (('power', 'supply'), ('clock', 'clock'), ('high', 'lamps_high'), ('low', 'lamps_low'), ('data', 'lamps_data'),
                          ('processor', 'processor'), ('memory', 'memory'), ('program', 'program'),
                          ('tape', 'tape'), ('inputs', 'inputs'), ('outputs', 'outputs')):
        m.board(name, drawing)
    # two thirds of the way up: twelve thousand beats a second or so
    m.controls['clock'] = {m.part('clock', 'T'): 0.8}
    m.deck('deck')
    for post in ('REC', 'PLAY', 'COM'):
        m.net(f'tape.{post}', f'deck.{post}')
    m.spare(*(f'outputs.OUT {i}' for i in range(1, 9)), *(f'inputs.IN {i}' for i in range(1, 9)))


def machine(m):
    m.design('own')     # (these two for the drafting table's saved layouts)
    m.design('regulators')
    computer(m)
    m.bus(*m.boards, screen=SCREEN, keys=KEYS)
    m.spare('program./EXT')


# ---- the hall -----------------------------------------------------------------------
#
# One comes in from the north, up three steps, onto a floor with the bus under glass: a duct down the middle and a branch to
# every cabinet. The cabinets are niches three boards wide and two high, their backs all backplane, with a name over each:
# to the left what makes it run, to the right how it meets the world. The desk with the screen is at the far end.

WIDE, HIGH, LONG = 13, 11, 25
FLOOR = 2                       # the layer one walks on
BAYS = (6, 10, 14, 18)          # the middles of the cabinets
POSTS = (4, 8, 12, 16, 20)      # what stands between them
IRON, DARK, STONE = 'create:industrial_iron_block', 'create:polished_cut_deepslate', 'create:cut_deepslate_bricks'
PANEL, GLASS, WINDOW = 'create:andesite_casing', 'create:framed_glass', 'create:industrial_iron_window'
LIGHT = 'ochre_froglight'


def plaque(*words):
    """A plate with nothing but words on it: (height, size, text)."""
    return 'VB2|5.0|Plaque|1|' + ';'.join(lettering((7, y, 0, float(size), text)) for y, size, text in words) + '|'


class Side:
    """One side of the aisle: cells by how far they are from its middle, and cabinets."""

    def __init__(self, s, way):
        self.s, self.way = s, way
        self.facing, self.back = ('west', 'east') if way > 0 else ('east', 'west')

    def x(self, out):
        return 6 + self.way * out

    def slot(self, bay, column, row):
        """A cabinet's place for a card: column 0 to 2 from the viewer's left, row 0 the upper one."""
        return self.x(3), FLOOR + 3 - row, bay + self.way * (column - 1)

    def point(self, across, up, out):
        """A place in a block, from its lower corner to the viewer's left, `out` in from the side that looks at the aisle."""
        return (out, up, across) if self.way > 0 else (1 - out, up, 1 - across)

    def card(self, m, name, bay, column, row):
        self.s.board(name, m.text(name), self.slot(bay, column, row), facing=self.facing, controls=m.controls[name])


def shell(s):
    """The building: a plinth with the bus's channel in it, walls with a post between every two cabinets, a nave with windows
    over them, and a roof with a skylight."""
    s.fill(0, 0, 3, WIDE - 1, FLOOR, LONG - 1, STONE)
    s.fill(3, FLOOR, 4, 9, FLOOR, LONG - 2, DARK)
    for x in (0, 1, 11, 12):
        for z in range(3, LONG):
            post = z in (3, *POSTS, LONG - 1)
            if x in (1, 11):
                s.fill(x, FLOOR + 1, z, x, 7, z, IRON if post else PANEL)
            elif post:
                s.fill(x, FLOOR + 1, z, x, 7, z, IRON)
    # the ends
    for z in (3, LONG - 1):
        s.fill(2, FLOOR + 1, z, 10, 9, z, PANEL)
        for x in (2, 4, 8, 10):
            s.fill(x, FLOOR + 1, z, x, 7, z, IRON)
        s.fill(0, 7, z, 12, 7, z, IRON)
        s.fill(3, 8, z, 9, 9, z, IRON)
        s.fill(4, 8, z, 8, 9, z, WINDOW)
        for x in (2, 10):
            s.fill(x, 8, z, x, 9, z, 'air')
    # over the cabinets a low roof, in the middle a high one
    for z in range(3, LONG):
        for x in (0, 1, 2, 10, 11, 12):
            s.set(x, 8, z, 'create:polished_cut_deepslate_slab', type='bottom', waterlogged=False)
        for x in (3, 9):
            if z not in (3, LONG - 1):
                s.fill(x, 8, z, x, 9, z, IRON if z in POSTS else WINDOW)
        for x in range(2, 11):
            s.set(x, 10, z, IRON if x in (3, 4, 8, 9) else GLASS if 5 <= x <= 7 and z not in (3, *POSTS, LONG - 1) else IRON)
        for x in (2, 10):
            s.set(x, 10, z, 'create:polished_cut_deepslate_slab', type='bottom', waterlogged=False)
    for z in POSTS:
        for x in range(4, 9):
            s.set(x, 9, z, 'create:metal_girder', axis='x', x=True, z=False, top=False, bottom=False, waterlogged=False)
    # the way in
    s.fill(5, FLOOR + 1, 3, 7, FLOOR + 3, 3, 'air')
    for z in range(3):
        for x in range(4, 9):
            s.fill(x, 0, z, x, z, z, STONE)
            s.set(x, z, z, 'create:polished_cut_deepslate_stairs', facing='south', half='bottom', shape='straight', waterlogged=False)
        for x in (3, 9):
            s.fill(x, 0, z, x, z, z, IRON)
            if z == 2:
                s.set(x, 3, z, 'lantern', hanging=False, waterlogged=False)
    for i, letter in enumerate('VOLTAIC65'):
        s.board(f'letter{i}', plaque((7, 11, letter)), (10 - i, 7, 2), cover='brass')


def channel(s):
    """The bus: down the middle under the floor, and out to each cabinet and up behind it."""
    ducts = [(6, 1, z) for z in range(BAYS[0], LONG - 1)]
    for z in BAYS:
        for way in (1, -1):
            ducts += [(6 + way * out, 1, z) for out in (1, 2, 3, 4)] + [(6 + way * 4, y, z) for y in (2, 3)]
    ducts += [(6, y, LONG - 2) for y in (2, 3, 4)]
    for x, y, z in ducts:
        s.set(x, y, z, 'voltaic:bus_duct')
        if y == 1:
            s.set(x, 0, z, 'sea_lantern' if z % 2 == 0 or abs(x - 6) in (2, ) else DARK)
        if y == 1 and abs(x - 6) < 3:
            s.set(x, FLOOR, z, GLASS)
    return ducts


def cabinet(s, side, bay, title, under=''):
    """A niche with backplanes behind it, its name over it and a pane in its foot where the bus comes up."""
    x3, x4 = side.x(3), side.x(4)
    for z in range(bay - 2, bay + 3):
        post = abs(z - bay) == 2
        for y in range(FLOOR + 1, 8):
            niche = y in (FLOOR + 2, FLOOR + 3) and not post
            if not niche:
                s.set(x3, y, z, IRON if post else PANEL)
            if s.blocks.get((x4, y, z), [''])[0] != 'voltaic:bus_duct':
                s.set(x4, y, z, 'voltaic:backplane' if niche else LIGHT if y == FLOOR + 1 and abs(z - bay) == 1 else IRON)
        if not post:
            s.set(x3, 7, z, WINDOW)
            s.set(x4, 7, z, LIGHT)
    s.set(x3, FLOOR + 1, bay, WINDOW)
    s.board(f'{title} plate', plaque((6 if under else 7, 2.4, title), *([(10, 1.4, under)] if under else [])),
            (side.x(2), 6, bay), facing=side.facing, cover='brass')


def join(s):
    """Lets every duct go on to whatever has the bus beside it."""
    sides = {'west': (-1, 0, 0), 'east': (1, 0, 0), 'down': (0, -1, 0), 'up': (0, 1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1)}
    against = {'west': 'east', 'east': 'west', 'north': 'south', 'south': 'north', 'up': 'down', 'down': 'up'}

    def has(block, props, side):
        return (block in ('voltaic:bus_duct', 'voltaic:backplane') or block == 'voltaic:led_screen' and side != props['facing']
                or block == 'voltaic:keyboard' and side != 'up')

    for (x, y, z), b in s.blocks.items():
        if b[0] == 'voltaic:bus_duct':
            for side, (dx, dy, dz) in sides.items():
                n = s.blocks.get((x + dx, y + dy, z + dz))
                b[1][side] = str(bool(n) and has(n[0], n[1], against[side])).lower()


def hall(s, m, free='FREE SLOTS'):
    """The hall and all that stands in it. free: what is written over the first cabinet on the right. Gives back the lamp and the lever."""
    shell(s)
    channel(s)
    left, right = Side(s, 1), Side(s, -1)
    for side, titles in ((left, (('POWER', '5 VOLTS'), ('CLOCK', ''), ('PROCESSOR', 'VT65C02'), ('MEMORY', '32 + 24 KB'))),
                         (right, ((free, ''), ('OUTPUTS', '$8200'), ('INPUTS', '$8200'), ('TAPE', '$8300')))):
        for bay, (title, under) in zip(BAYS, titles):
            cabinet(s, side, bay, title, under)
    power, beat, brain, store = BAYS
    _, out, into, tape = BAYS
    left.card(m, 'power', power, 1, 0)
    left.card(m, 'clock', beat, 1, 0)
    for i, name in enumerate(('high', 'low', 'data')):
        left.card(m, name, brain, i, 0)
    left.card(m, 'processor', brain, 1, 1)
    left.card(m, 'memory', store, 0, 0)
    left.card(m, 'program', store, 2, 0)
    right.card(m, 'outputs', out, 1, 1)
    right.card(m, 'inputs', into, 1, 0)
    right.card(m, 'tape', tape, 1, 0)

    # power: a supply, a switch, and short wires up to the card
    s.source('ps', left.slot(power, 1, 1), 5, redstone=False, facing='west')
    s.anchor('ps', {'+': left.point(0.75, 0.81, 0.25), '-': left.point(0.25, 0.81, 0.25)})
    s.device('main', 'voltaic:knife_switch', left.slot(power, 2, 1), terminals={'line': 0, 'load': 2}, face='wall', facing='west')
    s.anchor('main', {'line': left.point(0.5, 0.94, 0.69), 'load': left.point(0.5, 0.06, 0.69)})
    for ends in (('ps.+', 'main.load'), ('main.line', 'power.VCC'), ('ps.-', 'power.GND')):
        s.taut(*ends)

    # the first of the outputs lights a lamp, a lever closes the last of the inputs
    x, y, z = right.slot(out, 1, 1)
    s.comparator((x, y, z + 1), 'north')
    lamp, lever = (x, y, z + 2), right.slot(into, 0, 0)
    s.set(*lamp, 'redstone_lamp', lit=False)
    s.set(*lever, 'lever', face='wall', facing='east', powered=False)

    # tape: the recorder under its card, a motor behind it, and the duct goes round that
    x, y, z = right.slot(tape, 1, 1)
    s.deck('deck', (x, y, z), facing='east')
    s.set(x - 1, y, z, 'create:creative_motor', {'id': 'create:creative_motor', 'ScrollValue': 64}, facing='east')
    s.set(x - 1, y - 1, z + 1, 'voltaic:bus_duct')
    for post in ('REC', 'PLAY', 'COM'):
        s.taut(f'tape.{post}', f'deck.{post}')

    # the desk, lights on both sides of the screen, and shelves for tapes
    z = LONG - 2
    s.fill(3, FLOOR + 1, z - 1, 9, FLOOR + 1, z - 1, PANEL)
    for x in (4, 8):
        for y in (5, 6):
            s.set(x, y, z, WINDOW)
            s.set(x, y, z + 1, LIGHT)
    for side in (left, right):
        for y in (FLOOR + 1, FLOOR + 2):
            s.set(side.x(3), y, z - 2, 'barrel', facing=side.facing, open=False)
    for x in range(3, 10):
        for y in range(FLOOR + 1, 8):
            if (x, y, z) not in s.blocks:
                s.set(x, y, z, IRON)
    for x in (5, 6, 7):
        for y in (5, 6):
            s.set(x, y, z, 'voltaic:led_screen', facing='north', top=y == 6, bottom=y == 5, left=x == 7, right=x == 5)
    s.named['screen'] = (6, 5, z), {w: (i, (0.5, 0.5, 0.5)) for i, w in enumerate(SCREEN)}
    s.device('keys', 'voltaic:keyboard', (6, FLOOR + 2, z - 1), terminals={w: i for i, w in enumerate(KEYS)}, facing='north')
    s.set(6, FLOOR + 1, z - 2, 'create:red_seat', waterlogged=False)
    join(s)
    return lamp, lever


def schematic(m):
    s = Schematic('voltaic65', (WIDE, HIGH, LONG))
    lamp, lever = hall(s, m)
    s.use('main')
    s.says('screen', r'READY\.', 200)
    s.type_in('keys', 'print 6*7')
    s.says('screen', r'42\s+READY', 100)
    s.type_in('keys', 'out 1')
    s.state(lamp, 'lit', True)
    s.use(lever)
    s.type_in('keys', 'print in(0)+1000')
    s.says('screen', r'1128\s+READY', 100)
    s.put('deck', 'voltaic:magnetic_tape', 1)
    s.type_in('keys', '10 print "hi there"', 'save "hi"')
    s.says('screen', 'PRESS RECORD', 100)
    s.press('deck', 'RECORD')
    s.wait(10)
    s.type_in('keys', '')
    s.says('screen', r'PRESS STOP\s+READY', 200)
    s.press('deck', 'REWIND')
    s.wait(60)
    s.press('deck', 'STOP')
    s.type_in('keys', 'new', 'load tape')
    s.says('screen', 'PRESS PLAY', 100)
    s.press('deck', 'PLAY')
    s.says('screen', r'FOUND HI\s+READING\.*\s+LOADING\.*\s+READY', 300)
    s.type_in('keys', 'run')
    s.says('screen', r'RUN\s+HI THERE\s+READY', 100)
    return s
