"""The Voltaic-65: a home computer that is switched on and programmed in BASIC.

Its cards stand side by side in a rack, whose wires join their pins by name, so all of them are one circuit: a processor of the
65C02's kind, 32 KB of memory from $0000, 24 KB of programs from $A000, a clock with a knob, and eight wires out to the world
and eight in ($8200). The screen ($8000) and the keyboard ($8100) stand against the rack and are on the same wires.

A card's right edge is its front: what sits there can be seen and turned with the card in the rack.
"""
from pcb import Board

A = [f'a{i}' for i in range(16)]
D = [f'd{i}' for i in range(8)]


def card(name):
    b = Board(name, 5, 4, ('gnd', 'vcc'))
    b.c('100n', 'vcc', 'gnd')
    return b


def bus(b, *nets, address=()):
    """Pins on the rack's wires."""
    for n in [A[i] for i in address] + list(nets):
        b.pin('IN', n, {'res': '/RES', 'irq': '/IRQ', 'nmi': '/NMI', 'io': '/IO'}.get(n))
    b.power()


def processor():
    b = card('Processor Card')
    chip = {f'A{i}': A[i] for i in range(16)} | {f'D{i}': D[i] for i in range(8)}
    b.part('PROCESSOR', chip | {'R/W': 'rw', 'PHI2': 'phi2', 'SYNC': 'sync', '/IRQ': 'irq', '/NMI': 'nmi', '/RES': 'res'})
    # whoever wants the processor pulls /IRQ down
    b.r('10k', 'irq', 'vcc')
    b.r('10k', 'nmi', 'vcc')
    b.r('470', 'vcc', 'on')
    b.led('green', 'on', 'gnd', at=(15, 1, 1))
    for n in A + D:
        b.pin('OUT', n)
    b.pin('OUT', 'rw')
    b.pin('OUT', 'sync')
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


def program():
    """The upper 24 KB of the program memory from $A000, shown while the processor reads. It also pulls /IO low for $8000 to $9FFF,
    where all that isn't memory is."""
    b = card('Program Card')
    b.part('EPROM', {f'A{i}': A[i] for i in range(15)} | {f'D{i}': D[i] for i in range(8)} | {'VPP': 'vcc', '/CE': 'ce', '/OE': 'oe'},
           text='BASIC')
    b.part('QUAD_NAND', {'1A': 'a15', '1B': 'io', '1Y': 'ce', '2A': 'rw', '2B': 'rw', '2Y': 'oe', '3Y': None, '4Y': None})
    b.r('470', 'vcc', 'on')
    b.led('green', 'on', 'gnd', at=(15, 1, 1))
    b.part('DECODER_3TO8', {'A': 'a13', 'B': 'a14', 'C': 'a15', 'G1': 'vcc', '/G2A': 'gnd', '/G2B': 'gnd', '/Y4': 'io'}
           | {f'/Y{i}': None for i in (0, 1, 2, 3, 5, 6, 7)})
    b.pin('OUT', 'io', '/IO')
    bus(b, *D, 'rw', address=range(16))
    return b


def clock():
    """The beat, 4 to 20 thousand a second by the knob, and the reset: at power on and by the button."""
    b = card('Clock Card')
    b.part('CLOCK', {'SET': 'set', 'OUT': 'phi2'})
    b.r('10k', 'set', 'slow')
    b.part('POT', ['gnd', 'gnd', 'slow'], '47k', at=(15, 5, 1))
    b.r('10k', 'vcc', 'rc')
    b.part('ELECTROLYTIC', ['rc', 'gnd'], '1u')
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
    """Eight wires from the world, read at $8200."""
    b = card('Input Card')
    b.part('DECODER_3TO8', {'A': 'rw', 'B': 'a9', 'C': 'phi2', 'G1': 'vcc', '/G2A': 'io', '/G2B': 'a8', '/Y7': 'show'}
           | {f'/Y{i}': None for i in range(7)})
    names = ['1A1', '1A2', '1A3', '1A4', '2A1', '2A2', '2A3', '2A4']
    b.part('OCTAL_BUFFER', {n: f'in{i}' for i, n in enumerate(names)} | {n.replace('A', 'Y'): D[i] for i, n in enumerate(names)}
           | {'1/OE': 'show', '2/OE': 'show'})
    for i in range(8):
        b.pin('IN', f'in{i}', f'IN {i + 1}')
    b.r('470', 'vcc', 'on')
    b.led('green', 'on', 'gnd', at=(15, 1, 1))
    for n in D:
        b.pin('OUT', n)
    bus(b, 'rw', 'phi2', 'io', address=(8, 9))
    return b


CARDS = {'processor': processor, 'memory': memory, 'program': program, 'clock': clock, 'outputs': outputs, 'inputs': inputs}

if __name__ == '__main__':
    import os
    import sys
    for n in sys.argv[1:] or CARDS:
        f = CARDS[n]
        f().write(os.path.join(os.path.dirname(os.path.abspath(__file__)), f'../../docs/layouts/voltaic65/{n}.pcb'), 40)
