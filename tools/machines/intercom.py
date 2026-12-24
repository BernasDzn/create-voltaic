"""A gatehouse with an intercom: call from outside, talk through the wall, and let the caller in.

Both sides have the same station: a carbon microphone with a preamplifier, and a power amplifier with a volume
knob for what the other side says.
"""
from pcb import Board
from schematic import Schematic


def station():
    """The microphone goes out on SAY, what comes in on HEAR goes to the speaker."""
    b = Board('Intercom station', 12, 4, ('gnd', None))
    b.part('SPEAKER', ['sp', 'gnd'], 8, at=(3, 5, 0))
    b.part('MICROPHONE', ['m', 'gnd'], 100, at=(3, 11, 0))
    b.part('POT', ['gnd', 'vol', 'hear'], '10k', at=(11, 5, 0))
    b.label(12, 9, 'VOL', size=1.6)
    b.r('330', 'vcc', 'quiet')         # what its own speaker takes from the supply mustn't get into the microphone
    b.part('ELECTROLYTIC', ['quiet', 'gnd'], '220u')
    b.r('680', 'quiet', 'm')
    b.r('22k', 'quiet', 'half')
    b.r('22k', 'half', 'gnd')
    b.part('ELECTROLYTIC', ['half', 'gnd'], '10u')
    b.c('1u', 'm', 'in')
    b.r('1k', 'in', 'neg')
    b.r('10k', 'neg', 'pre')
    b.part('OPAMP_JFET', {'1IN+': 'half', '1IN-': 'neg', '1OUT': 'pre', '2IN+': 'half', '2IN-': 'x', '2OUT': 'x', 'V+': 'vcc', 'V-': 'gnd'})
    b.part('ELECTROLYTIC', ['pre', 'say'], '10u')
    b.r('10k', 'say', 'gnd')
    b.part('AUDIO_AMP', {'GAIN1': 'g1', 'GAIN2': 'g2', 'IN-': 'gnd', 'IN+': 'vol', 'GND': 'gnd', 'OUT': 'amp', 'VS': 'vcc', 'BYP': 'byp'})
    b.part('ELECTROLYTIC', ['g1', 'g2'], '10u')     # what is on the wire is some hundredths of a volt: 200 times that
    b.part('ELECTROLYTIC', ['byp', 'gnd'], '10u')
    b.part('ELECTROLYTIC', ['amp', 'sp'], '220u')
    b.ins('hear')
    b.outs('say')
    b.power()
    return b


def gate():
    """Outside: CALL, and a green light while the door is open."""
    b = Board('Intercom gate', 12, 1)
    b.part('BUTTON', ['vcc', 'call'], at=(7, 11, 0))
    b.label(7, 11, 'CALL')
    b.led('green', 'l', 'gnd', at=(7, 5, 1))
    b.r('1k', 'open', 'l')
    b.r('10k', 'call', 'gnd')
    b.outs('call')
    b.ins('open')
    b.power()
    return b


def lodge():
    """Inside: the caller's bell and light, and OPEN, which a capacitor remembers for a few seconds."""
    b = Board('Intercom lodge', 12, 2)
    b.part('BUTTON', ['vcc', 'key'], at=(7, 11, 0))
    b.label(7, 11, 'OPEN')
    b.part('BUZZER', ['bell', 'gnd'], 12, at=(3, 4, 0))
    b.led('yellow', 'l', 'gnd', at=(11, 5, 1))
    b.r('1k', 'bell', 'l')
    b.d('call', 'bell')
    b.r('100', 'key', 'k')
    b.d('k', 'hold')
    b.part('ELECTROLYTIC', ['hold', 'gnd'], '150u')
    b.r('47k', 'hold', 'gnd')
    b.part('DARLINGTON', {'B': 'hold', 'C': 'vcc', 'E': 'open'}, 2000)
    b.r('10k', 'open', 'gnd')
    b.pin('OUT', 'open', 'OPEN')
    b.ins('call')
    b.power()
    return b


def machine(m):
    m.volts = 12
    m.board('outside', 'station', controls={})
    m.board('inside', 'station')
    m.board('gate', 'gate')
    m.board('lodge', 'lodge')
    m.net('outside.SAY', 'inside.HEAR')
    m.net('inside.SAY', 'outside.HEAR')
    m.net('gate.CALL', 'lodge.CALL')
    m.net('lodge.OPEN', 'gate.OPEN')


def schematic(m):
    """A wall three blocks thick with the door in the middle; everything is in the wall."""
    s = Schematic('intercom', (7, 5, 5))
    s.fill(0, 0, 1, 6, 0, 3, 'polished_andesite')
    s.fill(0, 1, 1, 6, 3, 3, 'bricks')
    s.fill(0, 4, 1, 6, 4, 3, 'create:andesite_casing')
    for x in (0, 6):
        s.fill(x, 0, 1, x, 3, 1, 'polished_andesite')
        s.fill(x, 0, 3, x, 3, 3, 'polished_andesite')
    s.fill(3, 1, 1, 3, 2, 3, 'air')
    s.door(3, 1, 2, 'south')
    s.fill(4, 1, 2, 5, 3, 2, 'air')    # room for the works
    s.fill(1, 1, 2, 1, 3, 2, 'air')
    for name, y, z, facing in (('outside', 2, 0, 'north'), ('gate', 1, 0, 'north'), ('inside', 2, 4, 'south'), ('lodge', 1, 4, 'south')):
        s.board(name, m.text(name), (5, y, z), facing=facing, cover='andesite', controls=m.controls[name])
    s.comparator((5, 1, 3), 'south')   # reads OPEN off the lodge's board
    s.dust((5, 1, 2), (4, 1, 2))
    s.lever = (1, 3, 4)
    s.set(*s.lever, 'lever', face='wall', facing='south', powered=False)
    s.source('ps', (1, 3, 2), m.volts)  # over the door the wires can't be seen
    s.pilot('pilot', (1, 2, 4), 'amber', m.volts, facing='south')
    s.cells = [(x, y, 2) for y in (3, 2) for x in (5, 4)]
    s.stow(m)
    door = (3, 1, 2)
    s.use(s.lever)
    s.wait(20)
    s.state(door, 'open', False, 1)
    s.key('gate', 'CALL')
    s.level('lodge.CALL', 10, 12.5, 10)
    s.level('lodge.CALL', -1, 1, 20)
    s.key('lodge', 'OPEN')
    s.state(door, 'open', True, 20)
    s.wait(20)
    s.state(door, 'open', True, 1)
    s.state(door, 'open', False, 200)
    s.wait(60)
    s.state(door, 'open', False, 1)
    return s
