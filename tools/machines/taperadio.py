"""Two radio stations that pass on what is on a tape: whatever one plays, the other records.

Both are the same, and take turns on one frequency. The tape recorder's keys work the station: with play
down it sends, with record down it waits for the other one's carrier. A board feels which key it is by the
head on its wires, and holds the tape still, with a clutch, until there is something for it to do.
"""
import math

from pcb import Board
from schematic import Schematic


def sender():
    """A JFET keeps the quartz swinging and a transistor drives the aerial with it. That one's supply is MOD, which swings with
    the sound: amplitude modulation. At rest the relay has the aerial, and the supply, off it."""
    b = Board('Tape Sender', 12, 4, ('gnd', None))
    b.part('RELAY_DPDT', ['vcc', 'coil', 'aer', 'a', None, 'vcc', 'on', None], 12)
    b.part('NPN', {'B': 'kb', 'C': 'coil', 'E': 'gnd'}, 200)
    b.r('10k', 'send', 'kb')
    b.d('coil', 'vcc')
    b.r('470', 'on', 'd')
    b.part('JFET', {'G': 'g', 'D': 'd', 'S': 'gnd'}, 2)
    b.part('QUARTZ', ['d', 'g'], 620e3)
    b.c('100p', 'd', 'gnd')
    b.c('47p', 'g', 'gnd')
    b.r('1M', 'g', 'gnd')
    b.c('1n', 'd', 'b')
    b.r('470', 'b', 'gnd')
    b.part('NPN', {'B': 'b', 'C': 'pa', 'E': 'gnd'}, 200)
    b.part('INDUCTOR', ['mod', 'pa'], '1m')
    b.c('10n', 'mod', 'gnd')
    b.c('100n', 'on', 'gnd')
    b.c('100n', 'vcc', 'gnd')        # (a carrier finds no way out through a pin: without this it goes round)
    b.c('10n', 'pa', 't')
    b.part('COIL', ['t', 'm'], '2.2m', at=(11, 4, 0))
    b.label(12, 8, 'TUNE', size=1.6)
    b.r('27', 'm', 'wide')           # without it the aerial rings on for so long that the treble is lost
    b.part('RF_AMMETER', ['wide', 'a'], 1, at=(4, 4, 0))
    b.led('red', 'on', 'l', at=(4, 11, 0))
    b.r('2.2k', 'l', 'gnd')
    b.ins('mod', 'send')
    b.pin('AERIAL', 'aer', 'AERIAL')
    b.pin('EARTH', 'gnd', 'EARTH')
    b.power()
    return b


def receiver():
    """A tuned circuit, one stage of gain and two crystals. DET falls below REF by as much as the carrier is strong, and with it
    goes the sound. The stronger that gets, the more of the signal a JFET takes off to the side. While the station sends, the
    relay keeps its own carrier out."""
    b = Board('Tape Receiver', 12, 4, ('gnd', None))
    b.part('RELAY', ['vcc', 'coil', 'aer', None, 'a'], 12)
    b.part('NPN', {'B': 'kb', 'C': 'coil', 'E': 'gnd'}, 200)
    b.r('10k', 'send', 'kb')
    b.d('coil', 'vcc')
    b.part('INDUCTOR', ['a', 'gnd'], '350u')
    b.part('VARCAP', ['a', 'gnd'], '500p', at=(11, 5, 0))
    b.label(12, 9, 'TUNE', size=1.6)
    b.r('68k', 'a', 'gnd')           # (broad enough for the whole of the sound, and for a hand to find)
    # the stronger the signal, the more of the tuned circuit's swing this one lets out to the side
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
    b.r('1M', 'd', 'slow')           # (so that one far too strong doesn't get to hold the gate down through it)
    b.c('100p', 'slow', 'half')
    b.r('100k', 'half', 'pe')
    b.part('PNP', {'B': 'slow', 'C': 'gate', 'E': 'pe'}, 200)
    b.r('470k', 'gate', 'gnd')
    b.c('1u', 'gate', 'gnd')
    # two followers that are alike: what one loses, the other loses too
    b.part('NPN', {'B': 'd', 'C': 'vcc', 'E': 'det'}, 200)
    b.r('10k', 'det', 'gnd')
    b.r('10k', 'half', 'h')
    b.part('NPN', {'B': 'h', 'C': 'vcc', 'E': 'ref'}, 200)
    b.r('10k', 'ref', 'gnd')
    b.c('100n', 'vcc', 'gnd')
    b.ins('send')
    b.outs('det', 'ref')
    b.pin('AERIAL', 'aer', 'AERIAL')
    b.pin('EARTH', 'gnd', 'EARTH')
    b.power()
    return b


def sound():
    """What the recorder's head needs: an amplifier for what it plays, and one with its bias for what it records."""
    b = Board('Tape Amplifier', 12, 4, ('gnd', None))
    b.r('100', 'vcc', 'quiet')
    b.part('ELECTROLYTIC', ['quiet', 'gnd'], '220u')
    # playing: the head gives how fast the tape's magnetism changes. This adds it up again: an octave higher, half as much
    b.r('22k', 'quiet', 'half')
    b.r('22k', 'half', 'gnd')
    b.part('ELECTROLYTIC', ['half', 'gnd'], '10u')
    b.c('100n', 'play', 'off')
    b.r('100k', 'off', 'half')
    b.part('ELECTROLYTIC', ['low', 'half'], '10u')
    b.r('1k', 'low', 'fb')
    b.r('150k', 'fb', 'sound')
    b.c('2.2n', 'fb', 'sound')
    # receiving: a JFET takes away the more of the signal the stronger it is, so that the carrier is always the same 2.5 V
    b.r('22k', 'det', 'j')
    b.part('JFET', {'G': 'gate', 'D': 'j', 'S': 'ref'}, 2.5)
    b.r('1M', 'gate', 'j')
    b.r('1M', 'gate', 'level')
    b.r('1k', 'ref', 'n')
    b.r('220', 'ref', 'high')        # more of the treble, which the head's 0.75 H lets less of through
    b.c('1u', 'high', 'n')
    b.r('47k', 'n', 'out')
    b.r('1k', 'out', 'gnd')        # (it lets go of its load for a moment where it would go from giving current to taking it)
    b.r('470k', 'out', 'mean')
    b.c('1u', 'mean', 'level')
    b.r('10k', 'quiet', 'aim')
    b.r('4.7k', 'aim', 'gnd')
    b.r('100k', 'det', 'dc')
    b.c('100n', 'dc', 'gnd')
    b.r('1k', 'ref', 'under')
    b.r('100k', 'under', 'gnd')      # 60 mV below REF
    b.part('NPN', {'B': 'sound', 'C': 'vcc', 'E': 'mod'}, 200)     # the modulator: some 50 mA
    b.part('OPAMP_QUAD', {'1IN+': 'off', '1IN-': 'fb', '1OUT': 'sound', '2IN+': 'j', '2IN-': 'n', '2OUT': 'out',
                          '3IN+': 'aim', '3IN-': 'mean', '3OUT': 'level', '4IN+': 'under', '4IN-': 'dc', '4OUT': 'heard', 'VCC': 'vcc'})
    b.part('ELECTROLYTIC', ['out', 'w'], '10u')
    b.r('1k', 'w', 'rec')
    b.r('20k', 'quiet', 'rec')       # 0.6 mA of bias
    b.outs('rec', 'mod', 'heard')
    b.ins('play', 'det', 'ref')
    b.pin('GND', 'gnd', 'COM')
    b.power()
    return b


def switch():
    """Which key is down? The head's 320 ohms pull the wire it is on to the ground. HOLD stops the tape while play is down
    and the station isn't on the air yet, and while record is down and nobody sends."""
    b = Board('Tape Switch', 12, 4, ('gnd', 'vcc'))
    b.r('220k', 'vcc', 'play')
    b.r('10k', 'vcc', 'few')
    b.r('330', 'few', 'gnd')         # 0.4 V
    b.r('100k', 'play', 'p')
    b.c('100n', 'p', 'gnd')
    b.r('100k', 'rec', 'q')
    b.c('100n', 'q', 'gnd')
    b.part('COMPARATOR_QUAD', {
        '1IN+': 'few', '1IN-': 'p', '1OUT': 'playing',
        '2IN+': 'q', '2IN-': 'few', '2OUT': 'free',       # low: record is down, and nothing heard
        '3IN+': 'since', '3IN-': 'soon', '3OUT': 'free',  # low: play is down, and it isn't yet on the air
        '4IN+': 'clear', '4IN-': 'few', '4OUT': 'send'})  # play is down, and nobody else sends
    b.r('10k', 'vcc', 'playing')
    b.d('heard', 'q')
    b.r('10k', 'playing', 'clear')
    b.r('1k', 'vcc', 'send')
    b.r('100k', 'heard', 'busy')
    b.part('NPN', {'B': 'busy', 'C': 'clear', 'E': 'gnd'}, 200)
    b.r('330k', 'send', 'since')
    b.part('ELECTROLYTIC', ['since', 'gnd'], '4.7u')
    b.r('10M', 'vcc', 'since')
    b.r('100k', 'playing', 'soon')
    b.r('100k', 'soon', 'gnd')
    b.r('10k', 'vcc', 'free')
    b.r('22k', 'free', 'h')
    b.part('NPN', {'B': 'h', 'C': 'hold', 'E': 'gnd'}, 200)
    b.r('1k', 'vcc', 'hold')
    b.led('green', 'heard', 'lh', at=(4, 14, 0))
    b.r('2.2k', 'lh', 'gnd')
    b.outs('hold', 'send')
    b.ins('play', 'rec', 'heard')
    b.power()
    return b


def machine(m):
    m.volts = 12
    for n in ('a', 'b'):
        for b in ('sender', 'receiver', 'sound', 'switch'):
            m.board(f'{n}_{b}', b)
        m.deck(f'{n}_deck')
        m.net(f'{n}_sound.COM', f'{n}_deck.COM')
        m.net(f'{n}_deck.REC', f'{n}_sound.REC', f'{n}_switch.REC')
        m.net(f'{n}_deck.PLAY', f'{n}_sound.PLAY', f'{n}_switch.PLAY')
        for p in ('DET', 'REF'):
            m.net(f'{n}_receiver.{p}', f'{n}_sound.{p}')
        m.net(f'{n}_sound.HEARD', f'{n}_switch.HEARD')
        m.net(f'{n}_sound.MOD', f'{n}_sender.MOD')
        m.net(f'{n}_switch.SEND', f'{n}_sender.SEND', f'{n}_receiver.SEND')
        m.spare(f'{n}_switch.HOLD', *(f'{n}_{b}.{p}' for b in ('sender', 'receiver') for p in ('AERIAL', 'EARTH')))
