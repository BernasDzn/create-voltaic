"""One more booth for the telephone exchange (exchange.py), to put wherever a line reaches."""
from exchange import booth
from schematic import Schematic


def schematic(m):
    s = Schematic('phonebooth', (3, 5, 4))
    booth(s, 'phone', 0, 0)
    s.hubs.update((name, ()) for name in ('phone_a', 'phone_b'))
    s.lay('phone')
    s.wait(10)
    s.rings('phone', False)
    s.hang_up('phone')
    return s
