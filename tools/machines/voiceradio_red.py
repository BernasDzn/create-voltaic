"""The red one of the two stations of voiceradio.py, by itself."""
from schematic import Schematic
from voiceradio import MAST, half, station, voice, red_receiver, red_sender  # noqa: F401  (its boards)


def machine(m):
    half(m, 'red')


def schematic(m):
    s = Schematic('voiceradio_red', (5, 5 + MAST, 5))
    lever = station(s, m, 'red', 0)
    s.use(lever)
    s.wait(60)
    s.level('red_sender.SAY', 5, 6)
    s.hear('red_voice', 0, 0.002)
    return s
