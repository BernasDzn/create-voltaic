"""Two radio telephones: both sides talk and hear at the same time.

Each station sends without a pause on a quartz frequency of its own, and hears the other's through a quartz of that one.
That is all that keeps the two apart, so nobody has to press a key to talk.
"""
from pcb import Board
from schematic import Schematic

RED, BLUE = 2.8e6, 3.4e6      # Hz: what the red station sends on and the blue one listens to, and the other way round


def voice():
    """A microphone, a loudspeaker, and the amplifiers for both. SAY rests at half the supply, because it is the sender's supply too."""
    b = Board('Voice Radio', 12, 4, ('gnd', None))
    b.part('SPEAKER', ['sp', 'gnd'], 8, at=(3, 5, 0))
    b.part('MICROPHONE', ['m', 'gnd'], 100, at=(3, 11, 0))
    b.part('POT', ['gnd', 'vol', 'top'], '10k', at=(11, 5, 0))
    b.label(12, 9, 'VOL', size=1.6)
    b.r('330', 'vcc', 'quiet')         # what its own speaker takes from the supply mustn't get into the microphone
    b.part('ELECTROLYTIC', ['quiet', 'gnd'], '220u')
    b.r('680', 'quiet', 'm')
    b.r('15k', 'quiet', 'half')        # (the microphone's own 11 mA leave 8.4 V there)
    b.r('33k', 'half', 'gnd')
    b.part('ELECTROLYTIC', ['half', 'gnd'], '10u')
    b.c('1u', 'm', 'in')
    b.r('1k', 'in', 'neg')
    b.c('100n', 'in', 'treble')        # (more of the treble, for what the way there takes from it)
    b.r('220', 'treble', 'neg')
    b.r('100k', 'neg', 'full')
    b.c('220p', 'neg', 'full')
    # however loud a shout, a part of the supply that SAY stands for is left: a carrier that goes out in the middle of a word
    # takes the word with it
    b.r('1k', 'full', 'say')
    b.r('3.3k', 'say', 'swing')
    b.part('ELECTROLYTIC', ['swing', 'gnd'], '22u')
    # is the other one there? DET rises above REF by as much as its carrier is strong
    b.r('47k', 'det', 'dc')
    b.r('2.2M', 'dc', 'gnd')           # an eighth of a volt less than DET: a carrier from 5,000 blocks away is worth it
    b.c('220n', 'dc', 'gnd')
    b.r('47k', 'ref', 'rest')
    b.r('10M', 'rest', 'alone')
    b.part('OPAMP_JFET', {'1IN+': 'half', '1IN-': 'neg', '1OUT': 'full', '2IN+': 'rest', '2IN-': 'dc', '2OUT': 'alone', 'V+': 'vcc', 'V-': 'gnd'})
    b.r('2.2k', 'vcc', 'l')
    b.led('green', 'l', 'alone', at=(8, 10, 0))
    b.label(9, 13, 'HEARD', size=1.6)
    # while it isn't, a transistor holds the hiss down
    b.c('1u', 'det', 'faint')
    b.r('15k', 'faint', 'top')
    b.d('alone', 'wait')               # at once when it goes, a second after it comes or the power does: none is a thump
    b.r('100k', 'alone', 'wait')
    b.part('ELECTROLYTIC', ['vcc', 'wait'], '10u')
    b.r('47k', 'wait', 'mute')
    b.r('22k', 'mute', 'gnd')
    b.part('NPN', {'B': 'mute', 'C': 'top', 'E': 'gnd'}, 200)
    b.part('AUDIO_AMP', {'GAIN1': None, 'GAIN2': None, 'IN-': 'gnd', 'IN+': 'vol', 'GND': 'gnd', 'OUT': 'amp', 'VS': 'vcc', 'BYP': 'byp'})
    b.part('ELECTROLYTIC', ['byp', 'gnd'], '10u')
    b.part('ELECTROLYTIC', ['amp', 'sp'], '220u')
    b.outs('say')
    b.ins('det', 'ref')
    b.power()
    return b


def sender(name, hertz, coil):
    """A JFET keeps the quartz swinging and a transistor drives the aerial with it. That one gets its supply through another,
    whose base swings with the voice: amplitude modulation."""
    b = Board(name, 12, 4, ('gnd', None))
    b.r('470', 'vcc', 'd')
    b.part('JFET', {'G': 'g', 'D': 'd', 'S': 'gnd'}, 2)
    b.part('QUARTZ', ['d', 'g'], hertz)
    b.c('100p', 'd', 'gnd')
    b.c('47p', 'g', 'gnd')
    b.r('1M', 'g', 'gnd')
    b.c('1n', 'd', 'b')
    b.r('470', 'b', 'gnd')
    b.part('NPN', {'B': 'b', 'C': 'pa', 'E': 'gnd'}, 200)
    b.part('INDUCTOR', ['mod', 'pa'], '220u')
    b.c('10n', 'mod', 'gnd')
    b.part('NPN', {'B': 'say', 'C': 'vcc', 'E': 'mod'}, 200)
    b.c('100n', 'vcc', 'gnd')        # (a carrier finds no way out through a pin: without this it goes round)
    b.c('2.2n', 'pa', 't')
    b.r('1k', 't', 'gnd')            # (keeps the sound itself, which the aerial has no use for, off it)
    b.part('COIL', ['t', 'm'], coil, at=(11, 4, 0))
    b.label(12, 8, 'TUNE', size=1.6)
    b.r('27', 'm', 'wide')           # without it the aerial rings on for so long that the treble is lost
    b.part('RF_AMMETER', ['wide', 'aer'], 1, at=(4, 4, 0))
    b.led('red', 'vcc', 'l', at=(4, 10, 0))
    b.label(5, 13, 'ON AIR', size=1.6)
    b.r('2.2k', 'l', 'gnd')
    b.ins('say')
    b.pin('AERIAL', 'aer', 'AERIAL')
    b.pin('EARTH', 'gnd', 'EARTH')
    b.power()
    return b


def receiver(name, hertz, coil, less='47'):
    """The quartz lets one station through, and nothing of the own one a few blocks away. Two crystals take the sound off the
    carrier: DET rises above REF by as much as that is strong. The stronger it gets, the more of it a JFET takes off to the side."""
    b = Board(name, 12, 4, ('gnd', None))
    b.part('INDUCTOR', ['aer', 'gnd'], coil)    # with what the mast itself has for a capacitor, about in tune
    b.r('15k', 'aer', 'gnd')
    b.c('1n', 'aer', 'j')
    b.r('1M', 'j', 'high')
    b.part('JFET', {'G': 'gate', 'D': 'j', 'S': 'high'}, 2.5)
    # both ways up: what gets past the quartz over its own 5 pF comes over the other 5 turned round, and is gone
    b.part('JFET', {'G': 'aer', 'D': 'up', 'S': 'down'}, 2)
    b.r('2.2k', 'vcc', 'up')
    b.r('2.2k', 'down', 'gnd')
    b.c('1n', 'up', 'u')
    b.r('6.8k', 'u', 'q')            # (the less the quartz is loaded, the less of the treble it lets through)
    b.r('1M', 'q', 'high')
    b.part('JFET', {'G': 'gate', 'D': 'q', 'S': 'high'}, 2.5)
    b.part('QUARTZ', ['q', 'f'], hertz)
    b.c('5p', 'down', 'f')
    # twenty times more of it
    b.r('330k', 'vcc', 'f')
    b.r('82k', 'f', 'gnd')
    b.part('NPN', {'B': 'f', 'C': 'c', 'E': 'e'}, 200)
    b.r('2.2k', 'vcc', 'c')
    b.r(less, 'e', 's')
    b.r('1k', 's', 'gnd')
    b.c('100n', 's', 'gnd')
    b.c('1n', 'c', 'x')
    b.part('CRYSTAL', ['half', 'x'])
    b.part('CRYSTAL', ['x', 'd'])
    b.c('470p', 'd', 'half')
    b.r('47k', 'd', 'half')
    b.r('4.7k', 'vcc', 'high')
    b.r('4.7k', 'high', 'half')
    b.r('10k', 'half', 'gnd')
    b.part('ELECTROLYTIC', ['half', 'gnd'], '100u')
    b.c('100n', 'half', 'gnd')
    b.c('100n', 'high', 'gnd')
    # at rest these two have their gate 2.8 V below: just shut. The carrier itself opens them
    b.r('220k', 'd', 'gate')
    b.r('1.5M', 'gate', 'gnd')
    b.part('ELECTROLYTIC', ['gate', 'gnd'], '2.2u')
    # two followers that are alike: what one loses, the other loses too
    b.part('NPN', {'B': 'd', 'C': 'vcc', 'E': 'de'}, 200)
    b.r('10k', 'de', 'gnd')
    b.r('4.7k', 'de', 'det')
    b.r('47k', 'half', 'h')
    b.part('NPN', {'B': 'h', 'C': 'vcc', 'E': 're'}, 200)
    b.r('10k', 're', 'gnd')
    b.r('4.7k', 're', 'ref')
    b.c('100n', 'vcc', 'gnd')
    b.outs('det', 'ref')
    b.pin('AERIAL', 'aer', 'AERIAL')
    b.pin('EARTH', 'gnd', 'EARTH')
    b.power()
    return b


def red_sender():
    return sender('Red Sender', RED, '100u')


def blue_sender():
    return sender('Blue Sender', BLUE, '68u')


def red_receiver():
    return receiver('Red Receiver', BLUE, '22u')


def blue_receiver():
    return receiver('Blue Receiver', RED, '36u')


def half(m, n):
    m.volts = 12
    m.board(f'{n}_voice', 'voice')
    for b in ('sender', 'receiver'):
        m.board(f'{n}_{b}', f'{n}_{b}')
        m.spare(f'{n}_{b}.AERIAL', f'{n}_{b}.EARTH')
    m.net(f'{n}_voice.SAY', f'{n}_sender.SAY')
    for p in ('DET', 'REF'):
        m.net(f'{n}_receiver.{p}', f'{n}_voice.{p}')


def machine(m):
    half(m, 'red')
    half(m, 'blue')


MAST = 12       # blocks of mast on the roof, each two of them
TUNE = {'red': 0.30, 'blue': 0.26, 'green': 0.22}      # where a sender's knob is in tune with a mast like that
BESIDE = {'red': 0.40, 'blue': 0.36}    # and where it is turned down, for one right beside it, who would hear it hoarse
APART = 17


def station(s, m, n, x0, tune=TUNE):
    """A case with the sender, the voice and the switch on its front. The receiver is inside, and a stake in clay. One mast talks and
    the other listens, on the roof."""
    s.cabinet(x0, 0, 1, x0 + 4, 3, 4, wall='create:copper_casing', trim='polished_deepslate')
    for x in range(x0, x0 + 5):
        for z in (range(1, 5) if x in (x0, x0 + 4) else (1, 4)):
            s.set(x, 3, z, f'{n}_concrete')     # one sees from afar which it is
    left, mid, right = x0 + 3, x0 + 2, x0 + 1
    for x in (left, mid, right):
        s.set(x, 0, 2, 'clay')
        s.set(x, 0, 3, 'clay')
    s.board(f'{n}_sender', m.text(f'{n}_sender'), (left, 2, 0), cover='copper', controls={m.part(f'{n}_sender', 'TC'): tune[n]})
    s.board(f'{n}_voice', m.text(f'{n}_voice'), (mid, 2, 0), cover='copper')
    s.pilot(f'{n}_pilot', (right, 2, 0), 'amber', m.volts)
    s.set(right, 1, 0, 'lever', face='wall', facing='north', powered=False)
    s.source(f'{n}_ps', (right, 1, 2), m.volts)
    s.board(f'{n}_receiver', m.text(f'{n}_receiver'), (right, 1, 3))
    s.device(f'{n}_stake', 'voltaic:earth_stake', (left, 1, 3), terminals={'earth': 0}, waterlogged=False)
    for what, x in (('sender', left), ('receiver', right)):
        for k in range(MAST):
            s.set(x, 4 + k, 3, 'voltaic:aerial_mast', waterlogged=False)
        s.device(f'{n}_{what}_aerial', 'voltaic:aerial_insulator', (x, 4 + MAST, 3), terminals={'eye': 0}, facing='up', waterlogged=False)
    s.cells = [(x, y, z) for x in (right, mid, left) for y in (1, 2) for z in (2, 3) if (x, y, z) not in s.blocks]
    own = [[e for e in net if e.startswith(f'{n}_')] for net in (m.rails['vcc'], m.rails['gnd'], *m.nets)]
    s.net(f'{n}_ps.+', f'{n}_pilot.+', *own[0])
    s.net(f'{n}_ps.-', f'{n}_pilot.-', *own[1])
    for net in filter(None, own[2:]):
        s.net(*net)
    for what in ('sender', 'receiver'):
        s.net(f'{n}_{what}_aerial.eye', f'{n}_{what}.AERIAL')
    s.net(f'{n}_stake.earth', f'{n}_sender.EARTH', f'{n}_receiver.EARTH')
    return right, 1, 0


def schematic(m):
    """Both, to try them; voiceradio_red and voiceradio_blue are one each, to put where one wants them."""
    s = Schematic('voiceradio', (APART + 5, 5 + MAST, 5))
    red, blue = (station(s, m, n, x, BESIDE) for n, x in (('red', 0), ('blue', APART)))
    s.use(red)
    s.wait(60)
    s.hear('red_voice', 0, 0.002)       # nobody there: not even a hiss
    s.use(blue)
    s.wait(60)
    s.talk('red_voice', 3)
    s.wait(20)
    s.hear('blue_voice', 0.03, 1)
    s.hear('red_voice', 0, 0.02)        # (it does hear a little of itself, from the other side's microphone)
    s.wait(80)
    s.hear('blue_voice', 0, 0.01)
    s.talk('red_voice', 5)
    s.talk('blue_voice', 5)
    s.wait(20)
    for _ in range(3):
        s.hear('blue_voice', 0.03, 1)
        s.hear('red_voice', 0.03, 1)
    s.wait(100)
    s.use(blue)
    s.wait(40)
    s.hear('red_voice', 0, 0.002)
    return s
