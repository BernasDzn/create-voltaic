"""A voice recorder: talk to it, wind back, and hear yourself.

One board does the electrics. Its microphone's amplifier rests at the current the tape recorder's head
wants for bias, and swings about it with the voice. What comes off the tape again is millivolts, stronger
the higher the note: a second amplifier makes more of the lows than of the highs, and a third drives the speaker.
"""
import math

from pcb import Board
from schematic import Schematic


def voice():
    b = Board('Voice Recorder', 12, 4, ('gnd', None))
    b.part('SPEAKER', ['sp', 'gnd'], 8, at=(3, 5, 0))
    b.part('MICROPHONE', ['m', 'gnd'], 100, at=(3, 11, 0))
    b.part('POT', ['gnd', 'vol', 'top'], '10k', at=(11, 5, 0))
    b.label(12, 9, 'VOL', size=1.6)
    # the speaker shakes the supply: this keeps that out of the microphone
    b.r('330', 'vcc', 'quiet')
    b.part('ELECTROLYTIC', ['quiet', 'gnd'], '220u')
    b.r('680', 'quiet', 'm')
    b.r('22k', 'quiet', 'half')
    b.r('22k', 'half', 'gnd')
    b.part('ELECTROLYTIC', ['half', 'gnd'], '10u')
    # recording: 47 times the voice, about 4.2 V, which through 6.8 kilohms is 0.6 mA of bias
    b.c('1u', 'm', 'in')
    b.r('1k', 'in', 'neg')
    b.r('47k', 'neg', 'pre')
    b.r('6.8k', 'pre', 'rec')
    # playing: more of the lows, which come off the tape weak, and from 1.5 kHz up none less, as the tape lost some
    b.c('100n', 'tape', 'off')
    b.r('100k', 'off', 'half')
    b.c('1u', 'low', 'gnd')
    b.r('1k', 'low', 'fb')
    b.r('330k', 'fb', 'play')
    b.c('2.2n', 'fb', 'treble')
    b.r('47k', 'treble', 'play')
    b.part('OPAMP_JFET', {'1IN+': 'half', '1IN-': 'neg', '1OUT': 'pre', '2IN+': 'off', '2IN-': 'fb', '2OUT': 'play', 'V+': 'vcc', 'V-': 'gnd'})
    b.c('1u', 'play', 'loud')
    b.r('68k', 'loud', 'top')
    b.part('AUDIO_AMP', {'GAIN1': None, 'GAIN2': None, 'IN-': 'gnd', 'IN+': 'vol', 'GND': 'gnd', 'OUT': 'amp', 'VS': 'vcc', 'BYP': 'byp'})
    b.part('ELECTROLYTIC', ['byp', 'gnd'], '10u')
    b.part('ELECTROLYTIC', ['amp', 'sp'], '220u')
    b.outs('rec')
    b.ins('tape')
    b.pin('GND', 'gnd', 'COM')
    b.power()
    return b


def machine(m):
    m.volts = 12
    m.board('voice', 'voice')
    m.deck('deck')
    m.net('voice.REC', 'deck.REC')
    m.net('voice.TAPE', 'deck.PLAY')
    m.net('voice.COM', 'deck.COM')


def schematic(m):
    """The board and the deck side by side in the front of a case, the motor that turns the reels behind them."""
    s = Schematic.cased('recorder', m, (('voice', '', '*'), ('', '', '|')), 'andesite', 'create:andesite_casing',
                        trim='create:industrial_iron_block')
    x, y, z = 2, 2, 1
    s.deck('deck', (x, y, z))
    s.set(*s.cell((x, y, z + 1)), 'create:creative_motor', {'id': 'create:creative_motor', 'ScrollValue': 64}, facing='north')
    # the posts are inside the block above: from there over insulators behind the wall, not across the deck's face
    nets, m.nets = m.nets, []
    for net, cell in zip(nets, ((3, 2, 2), (3, 1, 2), (2, 1, 2))):
        ends = [s.end(e) for e in (net[0], s.hub(s.cell(cell)), net[1])]
        for a, b in zip(ends, ends[1:]):
            s.wire(a, b, math.dist(a[2], b[2]), 'LIGHT')
    s.stow(m)
    m.nets = nets
    s.use(s.lever)
    s.put('deck', 'voltaic:magnetic_tape', 1)
    s.wait(40)
    s.press('deck', 'RECORD')
    s.voice('voice', 3)
    s.press('deck', 'REWIND')
    s.wait(20)
    s.press('deck', 'PLAY')
    s.hear('voice', 0.03, 1, 40)
    s.wait(60)
    s.hear('voice', 0, 0.01, 40)
    return s
