"""The station of the voice radio that hears the red one by way of the relay (voicerelay.py), on two frequencies of its own."""
from schematic import Schematic
from voiceradio import MAST, TUNE, half, receiver, sender, station, voice  # noqa: F401

GREEN, ONWARD = 5.2e6, 4.2e6        # Hz: what it sends on, and what the relay sends to it on


def green_sender():
    return sender('Green Sender', GREEN, '12u')


def green_receiver():
    return receiver('Green Receiver', ONWARD, '8.2u', '22')


def machine(m):
    half(m, 'green')


def schematic(m):
    s = Schematic('voiceradio_green', (5, 5 + MAST, 5))
    lever = station(s, m, 'green', 0)
    s.use(lever)
    s.wait(60)
    s.level('green_sender.SAY', 5, 6)
    s.hear('green_voice', 0, 0.002)
    return s
