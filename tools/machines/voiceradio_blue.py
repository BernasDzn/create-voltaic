"""The blue one of the two stations of voiceradio.py, by itself."""
from schematic import Schematic
from voiceradio import MAST, half, station, voice, blue_receiver, blue_sender  # noqa: F401  (its boards)


def machine(m):
    half(m, 'blue')


def schematic(m):
    s = Schematic('voiceradio_blue', (5, 5 + MAST, 5))
    lever = station(s, m, 'blue', 0)
    s.use(lever)
    s.wait(60)
    s.level('blue_sender.SAY', 5, 6)
    s.hear('blue_voice', 0, 0.002)
    return s
