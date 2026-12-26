"""The hut of outpost.py with another program: what one Voltaic-65 says by radio it says again, for those too far away to have heard
it, and hands back their answers. It starts by itself and needs no wires but its own."""
import make
import outpost
import voltaic65
from outpost import clock, memory, processor, radio, receiver, regulators, sender  # noqa: F401  (its boards)


FAR = 40, 0, 8


def program():
    return voltaic65.program('RELAY')


def machine(m):
    outpost.computer(m)


def schematic(m):
    s = outpost.build(m, 'relay65', 'RELAY')
    # tried with an outpost at some distance, which has something to tell to somebody who isn't there
    o = outpost.lamp_and_lever(outpost.build(make.load('outpost')))
    lever = tuple(p + q for p, q in zip(o.lever, FAR))
    s.says('screen', r'RELAY: IT SAYS AGAIN WHAT IT', 200)
    s.neighbour(o, *FAR)
    s.says(tuple(p + q for p, q in zip(o.named['screen'][0], FAR)), r'STATION 2\s+ORDERS', 100)
    s.wait(40)      # (it looks at its wires once before it tells what changes there)
    s.use(lever)
    s.says('screen', '2: IN 8 IS ON', 200)
    return s
