#!/usr/bin/env python3
"""Builds the Crystal Carrier Receiver board and routes it.

Run: python3 tools/pcb/crystal_receiver_layout.py [outdir]   (default docs/layouts/radio)

A short-range carrier-operated receiver for the radio data link: it answers the carrier
itself, so it needs no beat note, no audio amplifier and no tone detector, and gives a
logic level straight to a Data Receiver.

A tuned aerial circuit and an emitter follower that barely loads it. A diode-connected
transistor fed through 1M holds a bias node at its own base-emitter drop; the crystal
detector's anode is held there through 10k and fed the carrier from the follower, and
it rectifies onto 10 nF (bled back to the bias node through 470k, about 5 ms). The switch
transistor's base sits on that. With no carrier the switch is a current mirror of the bias transistor
and passes a few microamps; each 60 mV the carrier adds multiplies that by ten, so a
tenth of a volt of carrier saturates it. An inverter then takes OUT 1 high while a
carrier is on (its base fed through 220k + 22k, so it saturates against a Data
Receiver's input when off: through 470k it sat half on at 1.3 V), and a third transistor lights the LED. There is no RF amplifier, so the
atmospheric hiss stays millivolts and costs the solver nothing, and the range is that of
a crystal set: about 60 blocks from a valve transmitter. 5 V on VCC 1.
CrystalReceiverLayoutTest simulates it over the air.
"""
import os
import sys

from name_pins import name_pins
from planner import Plan, best, encode


def crystal_receiver():
    p = Plan('Crystal Carrier Receiver')
    p.wire('GND', (0, 15), (15, 15))
    p.pin('VCC', 1, 0, 0, 'VCC')
    p.pin('GND', 1, 0, 15, 'GND')
    p.two('C', 0, 12, 1, 100e-9, 'VCC', 'GND', 'Cv')
    # the tuned aerial circuit
    p.pin('AERIAL', 1, 1, 1, 'AER')
    p.span('TC', 1, 3, 1, 350e-6, 'AER', 'GND', 'L')
    p.span('VC', 3, 3, 1, 500e-12, 'AER', 'GND', 'tune')
    p.pin('EARTH', 1, 0, 9, 'GND')
    # emitter follower: a crystal straight across the tank would load it to a tenth of
    # its voltage; the follower takes about 100k from it and drives the crystal from 1k
    p.two('C', 4, 2, 1, 10e-9, 'AER', 'b0', 'Cin')
    p.npn(6, 4, 0, 'b0', 'VCC', 'e0', 'Q0')
    p.two('R', 4, 5, 1, 470e3, 'VCC', 'b0', 'Rb0')
    p.two('R', 5, 6, 1, 470e3, 'b0', 'GND', 'Rg0')
    p.two('R', 6, 6, 1, 47e3, 'e0', 'GND', 'Re0')
    # the bias: a diode-connected transistor on 1M, bypassed
    p.two('R', 9, 7, 1, 1e6, 'VCC', 'B0', 'Rbias')
    p.npn(9, 10, 0, 'B0', 'B0', 'GND', 'Qd')
    p.two('C', 7, 10, 1, 100e-9, 'B0', 'GND', 'Cb')
    # the crystal detector, its anode held at the bias node, onto 10 nF bled back to it
    p.two('C', 7, 4, 0, 10e-9, 'e0', 'A', 'Cc')
    p.two('R', 8, 5, 1, 10e3, 'A', 'B0', 'Ra')
    p.span('XD', 8, 3, 0, 0, 'A', 'D', 'detector')
    p.two('C', 10, 4, 1, 10e-9, 'D', 'GND', 'Cd')
    p.two('R', 11, 6, 1, 470e3, 'D', 'B0', 'Rbl')
    # the switch (a mirror of the bias transistor until the carrier lifts its base)
    p.npn(12, 4, 0, 'D', 'C1', 'GND', 'Q1')
    p.two('R', 12, 1, 1, 220e3, 'VCC', 'C1', 'Rc1')
    p.two('C', 10, 1, 1, 22e-9, 'C1', 'GND', 'Cf')
    # the inverter to OUT, and the LED driver
    p.two('R', 13, 2, 1, 22e3, 'C1', 'b2', 'Rb2')
    p.npn(14, 3, 0, 'b2', 'OUT', 'GND', 'Q2')
    p.two('R', 14, 0, 1, 22e3, 'VCC', 'OUT', 'Rc2')
    p.pin('OUT', 1, 15, 2, 'OUT', 'carrier')
    p.two('R', 12, 10, 0, 47e3, 'OUT', 'b3', 'Rb3')
    p.npn(14, 10, 0, 'b3', 'lk', 'GND', 'Q3')
    p.two('E', 14, 7, 1, 1, 'la', 'lk', 'LED')
    p.two('R', 14, 5, 1, 1000, 'VCC', 'la', 'Rled')
    return p


NETS = ['GND', 'VCC', 'AER', 'b0', 'e0', 'A', 'B0', 'D', 'C1', 'b2', 'OUT', 'b3', 'lk', 'la']


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..', 'docs', 'layouts', 'radio')
    r = best(crystal_receiver, NETS, tries=300)
    assert r, 'no routing'
    print('crystal_receiver.pcb jumpers', len(r[1].jumps))
    print(r[1].ascii())
    with open(os.path.join(out, 'crystal_receiver.pcb'), 'w') as f:
        f.write(name_pins(encode(r[1], 5)))


if __name__ == '__main__':
    main()
