"""What puts a Voltaic-65 on the air: a card for its bus, and a sender and a receiver that share an aerial.

The card has a second serial port at $9000, and what it says goes out as the strength of a carrier: all of it, or a quarter. So what
the computers of one frequency send reaches all the others, one at a time. When a carrier comes up the card calls the processor
(/IRQ), which leaves what it does, listens, and goes on.

    $9000, $9001   the serial port (serial.v)
    $9002          written, bit 0 has the sender on the air; and the call is over
"""
import make
import voltaic65
from pcb import Board
from schematic import Schematic
from voltaic65 import (BAYS, D, IRON, KEYS, LONG, SCREEN, WIDE, Side, bus, clock, inputs, lamps_data, lamps_high, lamps_low, memory,  # noqa: F401
                       outputs, processor, program, supply, tape)

HERTZ = 2.25e6


def radio():
    """On the bus: the port, whose bits come from the receiver and go to the sender, and the flip-flops that hold SEND and the call."""
    b = Board('Radio Card', 5, 4, ('gnd', None))
    b.c('100n', 'vcc', 'gnd')
    # the first half finds out who is meant below $9800, the second what is to be done at $9002
    b.part('DUAL_DECODER_2TO4', {'1/G': 'ext', '1A': 'a1', '1B': 'a11', '1/Y0': 'cs', '1/Y1': 'ours', '1/Y2': None, '1/Y3': None,
                                 '2/G': 'ours', '2A': 'rw', '2B': 'phi2', '2/Y0': None, '2/Y1': None, '2/Y2': 'take', '2/Y3': None})
    b.part('SERIAL_PORT', {f'D{i}': D[i] for i in range(8)}
           | {'A0': 'a0', 'R/W': 'rw', '/CS': 'cs', 'PHI2': 'phi2', '/RES': 'res', 'SET': 'set', 'RX': 'sound', 'TX': 'tx'})
    b.r('56k', 'set', 'gnd')         # 450 bits a second
    b.part('DUAL_FLIP_FLOP', {'D1': 'd0', 'CLK1': 'take', 'Q1': 'send', '/Q1': None,
                              'CLR2': 'done', 'D2': 'vcc', 'CLK2': 'heard', 'Q2': 'call', '/Q2': None})
    b.part('NMOS', {'G': 'take', 'D': 'done', 'S': 'gnd'}, 0.5)
    b.r('10k', 'vcc', 'done')
    b.part('NMOS', {'G': 'call', 'D': 'irq', 'S': 'gnd'}, 0.5)
    b.r('470', 'on', 'gnd')
    b.led('red', 'send', 'on', at=(15, 1, 1))
    b.r('4.7k', 'yes', 'gnd')
    b.led('yellow', 'heard', 'yes', at=(12, 1, 1))
    # to the receiver, which hangs over it, and the sender to the right of that
    b.pin('OUT', 'send', 'HUSH', at=(3, 0))
    b.pin('IN', 'sound', 'SOUND', at=(6, 0))
    b.pin('IN', 'heard', 'HEARD', at=(9, 0))
    b.pin('OUT', 'send', 'SEND', at=(12, 0))
    b.pin('OUT', 'tx', 'TALK', at=(14, 0))
    for n in D:
        b.pin('OUT', n)
    b.pin('OUT', 'irq', '/IRQ')
    b.pin('IN', 'ext', '/EXT')
    bus(b, 'rw', 'phi2', 'res', address=(0, 1, 11))
    return b


def sender():
    """A JFET keeps the quartz swinging and a transistor drives the aerial with it. That one gets its supply through another, whose
    base stands at ten volts, or at three while TALK is up. While SEND is down a relay has the aerial, and the supply, off it."""
    b = Board('Radio Sender', 12, 4, ('gnd', None))
    b.part('RELAY_DPDT', ['vcc', 'coil', 'aer', 'a', None, 'vcc', 'on', None], 12)
    b.part('NPN', {'B': 'kb', 'C': 'coil', 'E': 'gnd'}, 200)
    b.r('4.7k', 'send', 'kb')
    b.d('coil', 'vcc')
    b.r('470', 'on', 'd')
    b.part('JFET', {'G': 'g', 'D': 'd', 'S': 'gnd'}, 2)
    b.part('QUARTZ', ['d', 'g'], HERTZ)
    b.c('100p', 'd', 'gnd')
    b.c('47p', 'g', 'gnd')
    b.r('1M', 'g', 'gnd')
    b.c('1n', 'd', 'b')
    b.r('470', 'b', 'gnd')
    b.part('NPN', {'B': 'b', 'C': 'pa', 'E': 'gnd'}, 200)
    b.part('INDUCTOR', ['mod', 'pa'], '330u')
    b.c('10n', 'mod', 'gnd')
    b.part('NPN', {'B': 'level', 'C': 'on', 'E': 'mod'}, 200)
    b.r('1.8k', 'on', 'level')
    b.r('10k', 'level', 'gnd')
    b.c('22n', 'level', 'gnd')       # (an edge that takes a twentieth of a millisecond is no less clear and stays on its own frequency)
    b.r('680', 'level', 'less')
    b.part('NPN', {'B': 'tb', 'C': 'less', 'E': 'gnd'}, 200)
    b.r('10k', 'talk', 'tb')
    b.r('3.3k', 'tb', 'gnd')         # (changes over half way between nothing and five volts, so that both come out as long as they went in)
    b.c('100n', 'on', 'gnd')
    b.c('100n', 'vcc', 'gnd')
    b.c('2.2n', 'pa', 't')
    b.r('1k', 't', 'gnd')
    b.part('COIL', ['t', 'm'], '100u', at=(11, 4, 0))
    b.label(12, 8, 'TUNE', size=1.6)
    b.r('27', 'm', 'wide')
    b.part('RF_AMMETER', ['wide', 'a'], 1, at=(4, 4, 0))
    b.led('red', 'on', 'l', at=(4, 10, 0))
    b.label(5, 13, 'ON AIR', size=1.6)
    b.r('2.2k', 'l', 'gnd')
    b.pin('IN', 'send', 'SEND', at=(1, 15))
    b.pin('IN', 'talk', 'TALK', at=(3, 15))
    b.pin('VCC', 'vcc', 'VCC', at=(8, 15))
    b.pin('GND', 'gnd', 'GND', at=(11, 15))
    b.pin('AERIAL', 'aer', 'AERIAL', at=(8, 0))
    b.pin('EARTH', 'gnd', 'EARTH', at=(15, 6))
    return b


def receiver():
    """A tuned circuit, one stage of gain and two crystals. The voltage they give falls by as much as the carrier is strong, and with it
    goes what the carrier says; the stronger that gets, the more of the signal a JFET takes off to the side. With a carrier there HEARD
    goes to five volts and SOUND is let out. While the station sends, the relay has the tuned circuit on the ground."""
    b = Board('Radio Receiver', 12, 4, ('gnd', None))
    b.part('RELAY', ['vcc', 'coil', 'a', 'gnd', 'aer'], 12)
    b.part('NPN', {'B': 'kb', 'C': 'coil', 'E': 'gnd'}, 200)
    b.r('4.7k', 'send', 'kb')
    b.d('coil', 'vcc')
    b.part('INDUCTOR', ['a', 'gnd'], '15u')
    b.part('VARCAP', ['a', 'gnd'], '500p', at=(11, 5, 0))
    b.label(11, 9, 'TUNE', size=1.6)
    b.r('47k', 'a', 'gnd')           # (broad enough for a hand to find)
    b.c('1n', 'a', 'j')
    b.r('1M', 'j', 'half')
    b.part('JFET', {'G': 'gate', 'D': 'j', 'S': 'half'}, 2.5)
    b.part('JFET', {'G': 'a', 'D': 'c', 'S': 's'}, 2)
    b.r('4.7k', 'vcc', 'c')
    b.r('1.5k', 's', 'gnd')
    b.c('100n', 's', 'gnd')
    b.c('1n', 'c', 'x')
    b.part('CRYSTAL', ['x', 'half'])
    b.part('CRYSTAL', ['d', 'x'])
    b.c('1n', 'd', 'half')
    b.r('47k', 'd', 'half')
    b.r('4.7k', 'vcc', 'half')
    b.r('4.7k', 'half', 'gnd')
    b.part('ELECTROLYTIC', ['half', 'gnd'], '100u')
    b.c('100n', 'half', 'gnd')
    # past 0.6 V the carrier itself opens the JFET
    b.r('1M', 'd', 'slow')
    b.c('100p', 'slow', 'half')
    b.r('100k', 'half', 'pe')
    b.part('PNP', {'B': 'slow', 'C': 'gate', 'E': 'pe'}, 200)
    b.r('1M', 'half', 'gate')
    b.r('1M', 'gate', 'gnd')
    b.part('ELECTROLYTIC', ['gate', 'gnd'], '2.2u')
    # is there a carrier? One of two transistors has the current: the one whose base is higher
    b.r('47k', 'd', 'dc')
    b.c('220n', 'dc', 'gnd')
    b.r('4.7k', 'half', 'under')
    b.r('220k', 'under', 'gnd')      # 0.13 V below what d is at without one,
    b.r('1M', 'yes', 'under')        # and a little less once there is one, so that it can make up its mind
    b.part('NPN', {'B': 'dc', 'C': 'vcc', 'E': 'tail'}, 200)
    b.part('NPN', {'B': 'under', 'C': 'lit', 'E': 'tail'}, 200)
    b.r('100k', 'tail', 'gnd')
    b.r('47k', 'vcc', 'lit')
    b.part('PNP', {'B': 'lit', 'C': 'yes', 'E': 'vcc'}, 200)
    b.r('4.7k', 'yes', 'heard')
    b.r('3.3k', 'heard', 'gnd')
    # the last transistor lives on what the carrier switches on, so that nothing but a carrier is let out
    b.part('NPN', {'B': 'd', 'C': 'vcc', 'E': 'det'}, 200)
    b.r('10k', 'det', 'gnd')
    b.c('1u', 'det', 'more')
    b.r('27k', 'more', 'in')
    b.r('330k', 'loud', 'in')       # made large, for a port that takes a volt and a half to change its mind
    b.r('4.7k', 'yes', 'loud')
    b.r('3.3k', 'loud', 'gnd')
    b.part('NPN', {'B': 'in', 'C': 'loud', 'E': 'gnd'}, 200)
    b.c('10n', 'loud', 'gnd')
    b.r('4.7k', 'loud', 'sound')
    b.c('100n', 'vcc', 'gnd')
    b.pin('IN', 'send', 'HUSH', area=(0, 14, 5, 15))
    b.pin('OUT', 'sound', 'SOUND', area=(3, 14, 9, 15))
    b.pin('OUT', 'heard', 'HEARD', area=(7, 14, 13, 15))
    b.pin('VCC', 'vcc', 'VCC', area=(14, 8, 15, 15))
    b.pin('GND', 'gnd', 'GND', area=(14, 8, 15, 15))
    b.pin('AERIAL', 'aer', 'AERIAL', area=(3, 0, 13, 1))
    b.pin('EARTH', 'gnd', 'EARTH', area=(14, 0, 15, 8))
    return b


# ---- the machine: the hall of the Voltaic-65, with a radio where its free slots are -----------------

MAST = 12                           # blocks of mast on the roof
SEND_AT, HEAR_AT = 0.34, 0.345      # where the knobs of the two radio boards are in tune with the hall's aerial


def radio_boards(m, send_at, hear_at):
    """The two boards that aren't on the bus, where their knobs stand, and what joins them to the card on it."""
    m.board('receiver', 'receiver')
    m.board('sender', 'sender')
    m.controls['receiver'] = {m.part('receiver', 'VC'): hear_at}
    m.controls['sender'] = {m.part('sender', 'TC'): send_at}
    for post in ('HUSH', 'SOUND', 'HEARD'):
        m.net(f'radio.{post}', f'receiver.{post}')
    for post in ('SEND', 'TALK'):
        m.net(f'radio.{post}', f'sender.{post}')
    m.spare(*(f'{b}.{p}' for b in ('receiver', 'sender') for p in ('AERIAL', 'EARTH')))


def machine(m):
    voltaic65.computer(m)
    m.board('radio', 'radio')
    m.bus(*m.boards, screen=SCREEN, keys=KEYS)
    radio_boards(m, SEND_AT, HEAR_AT)
    m.other('air', 12)
    m.net('air.+', 'sender.VCC', 'receiver.VCC')
    m.rails['vcc'] = [e for e in m.rails['vcc'] if e.split('.')[0] not in ('sender', 'receiver')]
    m.low('air.-')


def aerial(s, x, y, z, lead, facing):
    """A mast from here on, and an insulator on top of it, whose eye holds the wire. Another one, at `lead`, is where that comes to the
    boards: from there on each has its own."""
    for k in range(MAST):
        s.set(x, y + k, z, 'voltaic:aerial_mast', waterlogged=False)
    s.device('aerial', 'voltaic:aerial_insulator', (x, y + MAST, z), terminals={'eye': 0}, facing='up', waterlogged=False)
    s.device('lead', 'voltaic:wire_connector', lead, terminals={'0': 0}, facing=facing)
    s.hubs['lead'] = ()


def radio_wires(s, plus, minus):
    """What hangs between the two boards, the card under them, the supply and the stake; and the aerial."""
    for post in ('HUSH', 'SOUND', 'HEARD'):
        s.taut(f'radio.{post}', f'receiver.{post}')
    for post in ('SEND', 'TALK'):
        s.taut(f'radio.{post}', f'sender.{post}')
    for ends in ((plus, 'sender.VCC'), (minus, 'sender.GND'), ('sender.VCC', 'receiver.VCC'), ('sender.GND', 'receiver.GND'),
                 ('aerial.eye', 'lead.0')):
        s.taut(*ends)
    for b in ('sender', 'receiver'):
        s.taut('stake.earth', f'{b}.EARTH')
        s.taut('lead.0', f'{b}.AERIAL')


def schematic(m):
    s = Schematic('radio65', (WIDE, voltaic65.HIGH + MAST + 1, LONG))
    voltaic65.hall(s, m, free='RADIO')
    right, bay = Side(s, -1), BAYS[0]
    for name, *at in (('receiver', 0, 0), ('sender', 1, 0), ('radio', 0, 1)):
        right.card(m, name, bay, *at)
    # twelve volts for the two that aren't on the bus, and a stake in clay under the last slot
    s.source('air', right.slot(bay, 1, 1), 12, redstone=False, facing='east')
    s.anchor('air', {'+': right.point(0.75, 0.81, 0.25), '-': right.point(0.25, 0.81, 0.25)})
    x, y, z = right.slot(bay, 2, 1)
    s.set(x, y - 1, z, 'clay')
    s.device('stake', 'voltaic:earth_stake', (x, y, z), terminals={'earth': 0}, waterlogged=False)
    s.set(x, 7, bay, IRON)
    aerial(s, x, voltaic65.HIGH, bay, (x + 1, 7, bay), 'east')
    s.taut('air.-', 'radio.GND')
    radio_wires(s, 'air.+', 'air.-')

    # tried with an outpost at some distance
    import outpost
    o = outpost.lamp_and_lever(outpost.build(make.load('outpost')))
    far = 40, 0, 8

    def there(name):
        return tuple(p + q for p, q in zip(far, o.named[name][0] if isinstance(name, str) else name))

    s.script.append('print outpost ' + ' '.join(map(str, far)))
    s.use('main')
    s.says('screen', r'READY\.', 200)
    s.says(there('screen'), 'STATION 2', 100)
    s.type_in('keys', 'load radio', 'run', '1')
    s.says('screen', 'CALLS ALL', 200)
    s.type_in('keys', '2status')
    s.says('screen', r'2: OUT IN\s', 200)
    s.type_in('keys', '2on 1')
    s.says('screen', '2: OUT 1 IN', 200)
    s.state(there(o.lamp), 'lit', True)
    s.use(there(o.lever))
    s.says('screen', '2: IN 8 IS ON', 200)
    return s
