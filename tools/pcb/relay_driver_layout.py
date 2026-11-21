#!/usr/bin/env python3
"""Builds the Relay Driver board: four NPN low-side switches that let a 5 V logic output
work a 120 V relay coil. Each channel: IN -> 2.2k -> base, emitter to GND, collector to OUT
(the coil's - post), and a diode from the collector to VCC (the coil supply, 120 V) that
catches the coil's kick when the transistor lets go, with a 4.7k resistor beside it: the
grid trades with a board a tick at a time, and until the diode's turn comes the resistor is
the path the coil's current takes (its kick stays under 120 V more).

Run: python3 tools/pcb/relay_driver_layout.py [outdir]   (default docs/layouts/computer)
planner.best() routes it (deterministic). RelayDriverLayoutTest simulates it.
"""
import os
import sys

from name_pins import name_pins
from planner import Plan, best, encode

ROWS = (2, 6, 10, 14)


def driver():
    p = Plan('Relay Driver')
    p.pin('VCC', 1, 15, 0, 'VCC')
    p.pin('GND', 1, 0, 0, 'GND')
    for k, y in enumerate(ROWS):
        i, b, c = f'IN{k + 1}', f'B{k + 1}', f'C{k + 1}'
        p.pin('IN', k + 1, 0, y, i)
        p.two('R', 2, y, 0, 2.2e3, i, b, f'Rb{k + 1}')
        p.npn(5, y, 0, b, c, 'GND', f'Q{k + 1}')
        p.two('D', 8, y - 1, 0, 0, c, 'VCC', f'D{k + 1}')  # anode first; 0: no reverse breakdown
        p.two('R', 8, y + 1, 0, 4.7e3, c, 'VCC', f'Rs{k + 1}')
        p.pin('OUT', k + 1, 15, y - 1 if y > 2 else y, c)
    return p


NETS = ['GND', 'VCC'] + [f'{n}{k}' for k in range(1, 5) for n in ('IN', 'B', 'C')]


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..', 'docs', 'layouts', 'computer')
    r = best(driver, NETS, tries=200)
    assert r, 'no routing'
    print('jumpers', len(r[1].jumps))
    print(r[1].ascii())
    with open(os.path.join(out, 'relay_driver.pcb'), 'w') as f:
        f.write(name_pins(encode(r[1], 120)))


if __name__ == '__main__':
    main()
