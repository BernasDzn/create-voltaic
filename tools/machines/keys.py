"""Keypads: six keys on a board, each a line of its own and all of them together on ANY."""
from pcb import Board

AT = [(3, 4), (7, 4), (11, 4), (3, 11), (7, 11), (11, 11)]


def pad(name, lines, words, volts=5):
    b = Board(name, volts, 2)
    for (x, y), line, word in zip(AT, lines, words):
        b.part('BUTTON', ['vcc', line], at=(x, y, 0))
        b.label(x, y, word)
        b.r('10k', line, 'gnd')
        b.d(line, 'any')
    b.r('10k', 'any', 'gnd')
    b.outs(*lines, 'any')
    b.power()
    return b
