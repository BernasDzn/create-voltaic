"""Hands on what two voice radios say to each other that are too far apart: the red one and the green one (voiceradio_green.py).

It hears each of them on the frequency that one sends on, and says it again on another, which the other one listens to. A station can't
do that on one frequency: it would hear nothing but itself. Who isn't there isn't passed on either: that sender falls silent.
"""
import make
from pcb import Board
from schematic import Schematic
from voiceradio import blue_receiver, blue_sender, receiver, sender  # noqa: F401  (what the red station talks with)
from voiceradio_green import GREEN, ONWARD


def onward():
    """From a receiver to a sender: an amplifier, whose output rests at half the supply, because it is the sender's supply too. While
    there is no carrier a transistor holds that down, and the sender sends nothing."""
    b = Board('Voice Relay', 12, 4, ('gnd', None))
    b.r('330', 'vcc', 'quiet')
    b.part('ELECTROLYTIC', ['quiet', 'gnd'], '220u')
    b.r('15k', 'quiet', 'half')
    b.r('15k', 'half', 'gnd')
    b.part('ELECTROLYTIC', ['half', 'gnd'], '10u')
    b.c('1u', 'det', 'in')
    b.r('10k', 'in', 'neg')
    b.r('180k', 'neg', 'full')
    b.c('120p', 'neg', 'full')
    # however loud it is, a part of the supply that SAY stands for is left
    b.r('1k', 'full', 'say')
    b.r('3.3k', 'say', 'swing')
    b.part('ELECTROLYTIC', ['swing', 'gnd'], '22u')
    # is there a carrier? DET rises above REF by as much as it is strong
    b.r('47k', 'det', 'dc')
    b.r('2.2M', 'dc', 'gnd')
    b.c('220n', 'dc', 'gnd')
    b.r('47k', 'ref', 'rest')
    b.r('10M', 'rest', 'alone')
    b.part('OPAMP_JFET', {'1IN+': 'half', '1IN-': 'neg', '1OUT': 'full', '2IN+': 'rest', '2IN-': 'dc', '2OUT': 'alone', 'V+': 'vcc', 'V-': 'gnd'})
    b.r('2.2k', 'vcc', 'l')
    b.led('green', 'l', 'alone', at=(8, 10, 0))
    b.label(9, 13, 'HEARD', size=1.6)
    b.r('47k', 'alone', 'mute')      # (the op-amp's low is still three volts and more when a carrier is strong)
    b.r('6.8k', 'mute', 'gnd')
    b.part('NPN', {'B': 'mute', 'C': 'say', 'E': 'gnd'}, 200)
    b.outs('say')
    b.ins('det', 'ref')
    b.power()
    return b


def green_receiver():
    return receiver('Relay Receiver', GREEN, '3.9u', '10')    # (at such a frequency a mast gives less)


def green_sender():
    return sender('Relay Sender', ONWARD, '22u')


def machine(m):
    m.volts = 12
    for way, hears, says in (('out', 'blue_receiver', 'green_sender'), ('back', 'green_receiver', 'blue_sender')):
        m.board(f'{way}_receiver', hears)
        m.board(f'{way}_relay', 'onward')
        m.board(f'{way}_sender', says)
        for p in ('DET', 'REF'):
            m.net(f'{way}_receiver.{p}', f'{way}_relay.{p}')
        m.net(f'{way}_relay.SAY', f'{way}_sender.SAY')
        for b in ('sender', 'receiver'):
            m.spare(f'{way}_{b}.AERIAL', f'{way}_{b}.EARTH')


MAST = 12       # blocks of each of the four masts
TUNE = {'out': 0.43, 'back': 0.26}       # where the senders' knobs are in tune with them


def build(m, n=''):
    """A house with a mast on each corner: the senders and their amplifiers on its front, the receivers inside, and a stake in clay.
    What is for the green station is on the green side."""
    s = Schematic('voicerelay', (7, 5 + MAST, 7))
    s.cabinet(0, 0, 1, 6, 3, 6, wall='create:copper_casing', trim='polished_deepslate')
    for x in range(7):
        for z in range(1, 7):
            if x in (0, 6) or z in (1, 6):
                s.set(x, 3, z, 'red_concrete' if x > 3 else 'green_concrete' if x < 3 else 'polished_deepslate')
    for x in range(1, 6):
        for z in range(2, 6):
            s.set(x, 0, z, 'clay')
    for way, x in (('back', 5), ('out', 1)):
        beside = 4 if x == 5 else 2
        s.board(f'{way}_sender', m.text(f'{way}_sender'), (x, 2, 0), cover='copper', controls={m.part(f'{way}_sender', 'TC'): TUNE[way]})
        s.board(f'{way}_relay', m.text(f'{way}_relay'), (beside, 2, 0), cover='copper')
        # (what it hears for this side comes from the other)
        s.board(f'{way}_receiver', m.text(f'{way}_receiver'), (6 - x, 1, 4))
        for what, at, z in (('sender', x, 2), ('receiver', 6 - x, 5)):
            for k in range(MAST):
                s.set(at, 4 + k, z, 'voltaic:aerial_mast', waterlogged=False)
            s.device(f'{way}_{what}_aerial', 'voltaic:aerial_insulator', (at, 4 + MAST, z), terminals={'eye': 0}, facing='up', waterlogged=False)
    s.pilot('pilot', (3, 2, 0), 'amber', m.volts)
    s.set(3, 1, 0, 'lever', face='wall', facing='north', powered=False)
    s.source('ps', (3, 1, 2), m.volts)
    s.device('stake', 'voltaic:earth_stake', (3, 1, 4), terminals={'earth': 0}, waterlogged=False)
    s.cells = [(x, y, z) for x in range(1, 6) for y in (1, 2) for z in range(2, 6) if (x, y, z) not in s.blocks]
    s.net('ps.+', 'pilot.+', *m.rails['vcc'])
    s.net('ps.-', 'pilot.-', *m.rails['gnd'])
    for net in m.nets:
        s.net(*net)
    for way in ('out', 'back'):
        for what in ('sender', 'receiver'):
            s.net(f'{way}_{what}_aerial.eye', f'{way}_{what}.AERIAL')
    s.net('stake.earth', *(f'{way}_{what}.EARTH' for way in ('out', 'back') for what in ('sender', 'receiver')))
    s.lever = 3, 1, 0
    return s


def schematic(m):
    s = build(m)
    # tried with a station of each colour, so near that red and green would hear each other if they could
    import voiceradio
    levers = []
    for n, x in (('red', 20), ('green', 40)):
        o = Schematic(f'voiceradio_{n}', (5, 5 + MAST, 5))
        at = voiceradio.station(o, make.load(o.name), n, 0)
        s.neighbour(o, x, 0, 0)
        levers.append(tuple(p + q for p, q in zip(at, (x, 0, 0))))
    s.use(levers[1])
    s.use(s.lever)
    s.wait(60)
    # who isn't there isn't passed on: that sender says nothing
    s.level('out_sender.SAY', 0, 0.5)
    s.level('back_sender.SAY', 5, 6.5)
    s.hear('green_voice', 0, 0.002)
    s.use(levers[0])
    s.level('out_sender.SAY', 5, 6.5)
    s.wait(60)
    s.talk('red_voice', 5)
    s.wait(20)
    s.hear('green_voice', 0.03, 1)
    s.wait(100)
    s.talk('green_voice', 5)
    s.wait(20)
    s.hear('red_voice', 0.03, 1)
    s.wait(100)
    s.use(s.lever)
    s.wait(40)
    s.hear('red_voice', 0, 0.002)
    s.hear('green_voice', 0, 0.002)
    return s
