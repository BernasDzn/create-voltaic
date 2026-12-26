"""Two radio stations that pass on what is on a tape: whatever one plays, the other records.

Both are the same, and take turns on one frequency. The tape recorder's keys work the station: with play
down it sends, with record down it waits for the other one's carrier. A board feels which key it is by the
head on its wires, and holds the tape still, with a clutch, until there is something for it to do.
"""
import math

from pcb import Board
from schematic import Schematic


def sender():
    """A JFET keeps the quartz swinging and a transistor drives the aerial with it. That one gets its supply through another,
    whose base swings with what the recorder's head plays: amplitude modulation. At rest the relay has the aerial, and the
    supply, off it."""
    b = Board('Tape Sender', 12, 4, ('gnd', None))
    b.part('RELAY_DPDT', ['vcc', 'coil', 'aer', 'a', None, 'vcc', 'on', None], 12)
    b.part('NPN', {'B': 'kb', 'C': 'coil', 'E': 'gnd'}, 200)
    b.r('10k', 'send', 'kb')
    b.d('coil', 'vcc')
    b.r('470', 'on', 'd')
    b.part('JFET', {'G': 'g', 'D': 'd', 'S': 'gnd'}, 2)
    b.part('QUARTZ', ['d', 'g'], 1.8e6)
    b.c('100p', 'd', 'gnd')
    b.c('47p', 'g', 'gnd')
    b.r('1M', 'g', 'gnd')
    b.c('1n', 'd', 'b')
    b.r('470', 'b', 'gnd')
    b.part('NPN', {'B': 'b', 'C': 'pa', 'E': 'gnd'}, 200)
    b.part('INDUCTOR', ['mod', 'pa'], '330u')
    b.c('10n', 'mod', 'gnd')
    b.part('NPN', {'B': 'sound', 'C': 'on', 'E': 'mod'}, 200)      # some 50 mA
    b.c('100n', 'on', 'gnd')
    b.c('100n', 'vcc', 'gnd')        # (a carrier finds no way out through a pin: without this it goes round)
    b.c('2.2n', 'pa', 't')
    b.r('1k', 't', 'gnd')            # (keeps the sound itself, which the aerial has no use for, off it)
    b.part('COIL', ['t', 'm'], '150u', at=(11, 4, 0))
    b.label(12, 8, 'TUNE', size=1.6)
    b.r('27', 'm', 'wide')           # without it the aerial rings on for so long that the treble is lost
    b.part('RF_AMMETER', ['wide', 'a'], 1, at=(4, 4, 0))
    b.led('red', 'on', 'l', at=(4, 10, 0))
    b.label(5, 13, 'ON AIR', size=1.6)
    b.r('2.2k', 'l', 'gnd')
    b.ins('sound', 'send')
    b.pin('AERIAL', 'aer', 'AERIAL')
    b.pin('EARTH', 'gnd', 'EARTH')
    b.power()
    return b


def receiver():
    """A tuned circuit, one stage of gain and two crystals. DET falls below REF by as much as the carrier is strong, and with it
    goes the sound. The stronger that gets, the more of the signal a JFET takes off to the side. While the station sends, the
    relay has the tuned circuit off the aerial and on the ground, or its own carrier would get in over the open contact."""
    b = Board('Tape Receiver', 12, 4, ('gnd', None))
    b.part('RELAY', ['vcc', 'coil', 'a', 'gnd', 'aer'], 12)
    b.part('NPN', {'B': 'kb', 'C': 'coil', 'E': 'gnd'}, 200)
    b.r('10k', 'send', 'kb')
    b.d('coil', 'vcc')
    b.part('INDUCTOR', ['a', 'gnd'], '27u')
    b.part('VARCAP', ['a', 'gnd'], '500p', at=(11, 5, 0))
    b.label(11, 9, 'TUNE', size=1.6)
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
    b.r('1M', 'half', 'gate')        # (at rest just short of opening it: a gate all the way down there would have to be let up so
    b.r('1M', 'gate', 'gnd')         # fast in between that the sound's own bass moved it)
    b.part('ELECTROLYTIC', ['gate', 'gnd'], '2.2u')
    # two followers that are alike: what one loses, the other loses too
    b.part('NPN', {'B': 'd', 'C': 'vcc', 'E': 'det'}, 200)
    b.r('10k', 'det', 'gnd')
    b.r('4.7k', 'det', 'dout')
    b.r('10k', 'half', 'h')
    b.part('NPN', {'B': 'h', 'C': 'vcc', 'E': 'ref'}, 200)
    b.r('10k', 'ref', 'gnd')
    b.r('4.7k', 'ref', 'rout')
    b.c('100n', 'vcc', 'gnd')
    b.ins('send')
    b.pin('OUT', 'dout', 'DET')
    b.pin('OUT', 'rout', 'REF')
    b.pin('AERIAL', 'aer', 'AERIAL')
    b.pin('EARTH', 'gnd', 'EARTH')
    b.power()
    return b


def sound():
    """What the recorder's head needs to record: an amplifier, and the steady current that tape records best with. And whoever
    has to know hears of a carrier from here."""
    b = Board('Tape Amplifier', 12, 4, ('gnd', None))
    b.r('100', 'vcc', 'quiet')
    b.part('ELECTROLYTIC', ['quiet', 'gnd'], '220u')
    # playing: the head, with next to nothing on it, gives how fast the tape's magnetism changes. The 4.7 n adds that up again
    b.part('ELECTROLYTIC', ['off', 'play'], '10u')
    b.part('NPN', {'B': 'off', 'C': 'change', 'E': 'oe'}, 200)
    b.r('1M', 'change', 'off')
    b.r('10k', 'quiet', 'change')
    b.r('1k', 'oe', 'gnd')
    b.c('1u', 'change', 'by')
    b.r('4.7k', 'by', 'p')
    b.part('NPN', {'B': 'p', 'C': 'loud', 'E': 'pe'}, 200)
    b.r('22', 'pe', 'gnd')
    b.r('4.7k', 'quiet', 'loud')
    b.r('1M', 'loud', 'p')
    b.c('4.7n', 'loud', 'z')
    b.r('8.2k', 'z', 'p')            # (and gives back some of the treble that the way there takes)
    b.r('1k', 'loud', 'sound')
    # recording: more of the treble, which the head's 0.75 H lets less of through, and so much of it all that loud passages
    # take the tape to its limits: the bits of a program come out as square as they went in
    b.c('1u', 'det', 'faint')
    b.r('150k', 'quiet', 'faint')
    b.r('22k', 'faint', 'gnd')
    b.part('NPN', {'B': 'faint', 'C': 'more', 'E': 'fe'}, 200)
    b.r('10k', 'quiet', 'more')
    b.r('1.5k', 'fe', 'gnd')
    b.c('1u', 'more', 'limit')
    b.r('4.7k', 'limit', 'lim')
    b.part('DIODE', ['lim', 'gnd'])   # no more than this, both ways alike
    b.part('DIODE', ['gnd', 'lim'])
    b.c('1u', 'lim', 'r')
    b.r('150k', 'quiet', 'r')
    b.r('39k', 'r', 'gnd')
    b.part('NPN', {'B': 'r', 'C': 'out', 'E': 're'}, 200)
    b.r('1.5k', 'quiet', 'out')
    b.r('470', 're', 'gnd')
    b.r('220', 're', 'high')
    b.c('560n', 'high', 'gnd')
    b.part('ELECTROLYTIC', ['out', 'rec'], '10u')
    b.r('20k', 'quiet', 'rec')       # 0.6 mA of bias
    # is there a carrier? One of two transistors has the current: the one whose base is higher
    b.r('22k', 'det', 'dc')
    b.r('270k', 'dc', 'gnd')         # 0.4 V below DET, so that a carrier from 3,000 blocks away is one too
    b.c('470n', 'dc', 'gnd')
    b.r('1k', 'ref', 'under')
    b.r('47k', 'under', 'gnd')       # 0.1 V below REF
    b.part('NPN', {'B': 'dc', 'C': 'quiet', 'E': 'tail'}, 200)
    b.part('NPN', {'B': 'under', 'C': 'lit', 'E': 'tail'}, 200)
    b.r('22k', 'tail', 'gnd')
    b.r('10k', 'quiet', 'lit')      # (the PNP opens all the way, for whatever hangs on HEARD)
    b.part('PNP', {'B': 'lit', 'C': 'heard', 'E': 'quiet'}, 200)
    b.r('10k', 'heard', 'gnd')
    b.outs('rec', 'sound', 'heard')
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
    # (once on the air it stays there until the key comes up, whatever its own carrier makes the receiver say)
    b.r('100k', 'send', 'on')
    b.part('NPN', {'B': 'on', 'C': 'busy', 'E': 'gnd'}, 200)
    b.r('330k', 'send', 'since')
    b.part('ELECTROLYTIC', ['since', 'gnd'], '4.7u')
    b.r('10M', 'vcc', 'since')
    b.r('100k', 'playing', 'soon')
    b.r('100k', 'soon', 'gnd')
    b.r('10k', 'vcc', 'free')
    b.r('22k', 'free', 'h')
    b.part('NPN', {'B': 'h', 'C': 'hold', 'E': 'gnd'}, 200)
    b.r('1k', 'vcc', 'hold')
    b.led('green', 'heard', 'lh', at=(8, 6, 0))
    b.label(8, 9, 'HEARD', size=1.6)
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
        m.net(f'{n}_sound.SOUND', f'{n}_sender.SOUND')
        for p in ('DET', 'REF'):
            m.net(f'{n}_receiver.{p}', f'{n}_sound.{p}')
        m.net(f'{n}_sound.HEARD', f'{n}_switch.HEARD')
        m.net(f'{n}_switch.SEND', f'{n}_sender.SEND', f'{n}_receiver.SEND')
        m.spare(f'{n}_switch.HOLD', *(f'{n}_{b}.{p}' for b in ('sender', 'receiver') for p in ('AERIAL', 'EARTH')))


MAST = 12       # blocks of mast on the roof


def _station(s, m, n, x0, wall, trim):
    """A cabinet with the two radio boards on its front, under them the recorder and the board that watches its keys. Inside are
    the motor and the clutch, the amplifier, and a stake in clay; the mast that both radio boards share stands on the roof."""
    s.cabinet(x0, 0, 1, x0 + 4, 4, 4, wall=wall, trim=trim)
    for x in (x0 + 1, x0 + 2, x0 + 3):
        s.set(x, 0, 2, 'clay')
        s.set(x, 0, 3, 'clay')
    left, mid, right = x0 + 3, x0 + 2, x0 + 1
    s.board(f'{n}_sender', m.text(f'{n}_sender'), (left, 3, 0), cover=COVER, controls={m.part(f'{n}_sender', 'TC'): SEND_AT})
    s.pilot(f'{n}_pilot', (mid, 3, 0), 'amber', m.volts)
    s.board(f'{n}_receiver', m.text(f'{n}_receiver'), (right, 3, 0), cover=COVER, controls={m.part(f'{n}_receiver', 'VC'): HEAR_AT})
    s.board(f'{n}_switch', m.text(f'{n}_switch'), (mid, 2, 0), cover=COVER)
    s.set(right, 2, 0, 'lever', face='wall', facing='north', powered=False)
    # HOLD, as redstone, parts the clutch between the motor and the reels
    s.deck(f'{n}_deck', (left, 2, 1))
    s.set(left, 2, 2, 'create:clutch', axis='z', powered=False)
    s.set(left, 2, 3, 'create:creative_motor', {'id': 'create:creative_motor', 'ScrollValue': 64}, facing='north')
    s.comparator((mid, 2, 1), 'north')
    s.set(mid, 2, 2, wall)
    s.source(f'{n}_ps', (right, 2, 2), m.volts)
    s.board(f'{n}_sound', m.text(f'{n}_sound'), (mid, 1, 3))
    s.device(f'{n}_stake', 'voltaic:earth_stake', (right, 1, 3), terminals={'earth': 0}, waterlogged=False)
    for k in range(MAST):
        s.set(right, 5 + k, 3, 'voltaic:aerial_mast', waterlogged=False)
    s.device(f'{n}_aerial', 'voltaic:aerial_insulator', (right, 5 + MAST, 3), terminals={'eye': 0}, facing='up', waterlogged=False)
    s.cells = [(x, y, z) for x in (right, mid, left) for y in (1, 2, 3) for z in (2, 3) if (x, y, z) not in s.blocks]
    own = [[e for e in net if e.startswith(f'{n}_')] for net in (m.rails['vcc'], m.rails['gnd'], *m.nets)]
    s.net(f'{n}_ps.+', f'{n}_pilot.+', *own[0])
    s.net(f'{n}_ps.-', f'{n}_pilot.-', *own[1])
    for net in filter(None, own[2:]):
        s.net(*net)
    s.net(f'{n}_aerial.eye', f'{n}_sender.AERIAL', f'{n}_receiver.AERIAL')
    s.net(f'{n}_stake.earth', f'{n}_sender.EARTH', f'{n}_receiver.EARTH')
    return right, 2, 0


COVER = 'copper'
SEND_AT, HEAR_AT = 0.41, 0.28      # where the knobs of the two stations are in tune with a mast like theirs


def clutch(n):
    return 3 if n == 'a' else 20, 2, 2


def schematic(m):
    """Two stations, seventeen blocks apart here; they may stand much further."""
    s = Schematic('taperadio', (22, 6 + MAST, 5))
    a = _station(s, m, 'a', 0, 'create:copper_casing', 'polished_deepslate')
    b = _station(s, m, 'b', 17, 'create:copper_casing', 'polished_deepslate')
    s.use(a)
    s.use(b)
    s.put('a_deck', 'voltaic:magnetic_tape', 1)
    s.put('b_deck', 'voltaic:magnetic_tape', 1)
    s.wait(40)
    # a tape of data goes over: the reels stand still over there until it comes
    s.record('a_deck', 1, 4)
    s.press('b_deck', 'RECORD')
    s.state(clutch('b'), 'powered', 'true')
    s.wait(20)
    s.press('a_deck', 'PLAY')
    s.state(clutch('b'), 'powered', 'false', 60)
    s.copied('b_deck', 1, 4, 200)
    # and another comes back, as soon as the first is through: only one can talk at a time
    s.press('b_deck', 'STOP')
    s.press('b_deck', 'REWIND')
    s.wait(60)
    s.record('b_deck', 2, 4)
    s.press('b_deck', 'STOP')
    s.press('a_deck', 'STOP')
    s.wait(20)
    s.press('a_deck', 'REWIND')
    s.wait(60)
    s.press('a_deck', 'STOP')
    s.press('a_deck', 'PLAY')
    s.wait(20)
    s.press('b_deck', 'PLAY')
    s.wait(20)
    s.state(clutch('b'), 'powered', 'true')
    s.press('a_deck', 'STOP')
    s.state(clutch('b'), 'powered', 'false', 60)
    s.press('a_deck', 'RECORD')
    s.copied('a_deck', 2, 4, 200)
    return s
