#!/usr/bin/env python3
"""Builds the radio data link boards (data sender, data receiver) and routes them.

Run: python3 tools/pcb/data_link_layouts.py [outdir]   (default docs/layouts/radio)
The parts are placed by hand below; planner.best() routes the nets (deterministic, so a
rerun gives the same files). DataLinkLayoutsTest simulates the results, by wire and over
the air.
"""
import os
import sys

from name_pins import name_pins
from planner import Plan, best, encode

def astable(p, rb, rc, cap, cap2=None, run='VCC'):
    p.npn(2, 5, 0, 'b1', 'c1', 'GND', 'Q1')
    p.npn(5, 5, 0, 'b2', 'c2', 'GND', 'Q2')
    p.two('R', 1, 2, 1, rb, 'VCC', 'b1', 'Rb1')
    p.wire('b1', (1, 3), (1, 5))
    p.wire('VCC', (1, 0), (1, 2))
    p.two('R', 2, 2, 1, rc, 'VCC', 'c1', 'Rc1')
    p.wire('c1', (2, 3), (2, 4))
    p.wire('VCC', (2, 0), (2, 2))
    p.two('C', 3, 4, 0, cap, 'c1', 'b2', 'C1')
    p.wire('c1', (2, 4), (3, 4))
    p.two('R', 4, 2, 1, rb, run, 'b2', 'Rb2')
    p.wire('b2', (4, 3), (4, 5))
    if run == 'VCC':
        p.wire('VCC', (4, 0), (4, 2))
    p.two('R', 5, 2, 1, rc, 'VCC', 'c2', 'Rc2')
    p.wire('c2', (5, 3), (5, 4))
    p.wire('VCC', (5, 0), (5, 2))
    p.wire('VCC', (0, 0), (7, 0))
    # c2 drives its timing capacitor through a diode, which the capacitor's own resistor
    # charges: c2 itself then rises as fast as it falls, a clean edge for the chips
    p.wire('c2', (5, 4), (6, 4))
    p.two('D', 6, 5, 3, 0, 'x2', 'c2', 'Dq')
    p.two('R', 7, 5, 2, rc, 'VCC', 'x2', 'Rx2')
    p.wire('x2', (6, 5), (6, 7))
    p.two('C', 6, 7, 2, cap2 or cap, 'x2', 'b1', 'C2')
    p.wire('b1', (5, 7), (1, 7), (1, 5))
    p.wire('GND', (2, 6), (5, 6))
    p.jump('GND', 3, 6, 1, 2)
    p.wire('c2', (5, 3), (6, 3))
    p.two('C', 1, 7, 1, 100e-9, 'b1', 'GND', 'Cstart')

def schmitt(p):
    # two-transistor Schmitt trigger squaring c2 into clk (thresholds about 2.0 V up, 1.0 V
    # down): the astable's collector edge takes a microsecond, and a chip's flip-flops race
    # on an edge that slow
    p.npn(2, 12, 0, 'sb', 'sa', 'GND', 'Qa')
    p.npn(4, 12, 0, 'bb', 'clk', 'GND', 'Qb')
    p.two('R', 3, 11, 1, 10e3, 'sa', 'bb', 'Rab')
    p.two('R', 2, 9, 1, 4.7e3, 'VCC', 'sa', 'Rca')
    p.two('R', 4, 9, 1, 4.7e3, 'VCC', 'clk', 'Rcb')
    p.two('R', 0, 11, 0, 47e3, 'c2', 'sb', 'Rin')
    p.two('R', 1, 13, 1, 22e3, 'sb', 'GND', 'Rbg')
    p.two('R', 0, 12, 1, 220e3, 'sb', 'clk', 'Rf')
    # a little capacitance at the input transistor's base: the loop then flips in a few
    # nanoseconds instead of in no time at all (where no step can follow it)
    p.two('C', 3, 13, 1, 100e-12, 'sb', 'GND', 'Csb')

def sender():
    p = Plan('Data Sender')
    astable(p, 150e3, 4.7e3, 2.2e-6, 2.0e-6)
    schmitt(p)
    p.wire('GND', (0, 15), (15, 15))
    p.pin('VCC', 1, 0, 0, 'VCC')
    p.pin('GND', 1, 0, 15, 'GND')
    p.chip('FF', 9, 2, 0, {'CLR1': 'GND', 'D1': 'SEND', 'CLK1': 'clk', 'Q1': 'f1', 'GND': 'GND', '/Q2': 'f2n',
                           'CLK2': 'clk', 'D2': 'f1', 'CLR2': 'GND', 'VCC': 'VCC'}, 'FF')
    p.chip('SR', 9, 10, 0, {'SER': 'GND', 'P1': 'IN4', 'P2': 'IN3', 'P3': 'IN2', 'P4': 'IN1', 'LOAD': 'LOAD', 'GND': 'GND',
                            'CLK': 'clk', 'CLR': 'GND', 'Q4': 'q4', 'VCC': 'VCC'}, 'SR')
    p.two('D', 13, 7, 3, 100, 'LOAD', 'f1', 'Da')
    p.two('D', 14, 7, 0, 100, 'LOAD', 'f2n', 'Db')
    p.two('D', 12, 7, 1, 100, 'LOAD', 'LINE', 'Dc')
    p.two('D', 13, 9, 3, 100, 'q4', 'LINE', 'Dd')
    p.two('R', 11, 7, 0, 1000, 'VCC', 'LOAD', 'Rp')
    p.two('R', 12, 8, 1, 10e3, 'LINE', 'GND', 'Rpd')
    p.pin('OUT', 1, 15, 8, 'LINE', 'line out')
    for i, x in enumerate((13, 12, 11, 10)):
        p.pin('IN', i + 1, x, 14, f'IN{i+1}')
    p.pin('IN', 5, 10, 7, 'SEND')
    return p


def receiver():
    p = Plan('Data Receiver')
    astable(p, 150e3, 4.7e3, 2.2e-6, 2.0e-6, run='RUN')
    schmitt(p)
    p.wire('GND', (0, 15), (15, 15))
    p.pin('VCC', 1, 0, 0, 'VCC')
    p.pin('GND', 1, 0, 15, 'GND')
    # Q2's base resistor hangs from /READY: once a word is in, Q2 starves, CLK stays high
    p.chip('FF', 9, 2, 0, {'CLR1': 'X', 'D1': 'q4', 'CLK1': 'clk', 'Q1': 'f1', 'GND': 'GND', 'Q2': 'READY', '/Q2': 'RUN',
                           'CLK2': 'clk', 'D2': 'f1', 'CLR2': 'Y', 'VCC': 'VCC'}, 'FF')
    p.chip('SR', 9, 10, 0, {'SER': 'LINE', 'P1': 'GND', 'P2': 'GND', 'P3': 'GND', 'P4': 'GND', 'LOAD': 'GND',
                            'GND': 'GND', 'CLK': 'clk', 'CLR': 'X', 'Q4': 'q4', 'Q3': 'q3', 'Q2': 'q2', 'VCC': 'VCC'}, 'SR')
    p.wire('GND', (10, 13), (15, 13), (15, 15))
    # a start bit while READY: clear (LINE AND READY, stretched on X; FF2 clears last, through Y)
    p.two('R', 7, 9, 1, 10e3, 'VCC', 'A', 'Ra')
    p.two('D', 7, 10, 0, 100, 'A', 'LINE', 'Dl')
    p.two('D', 6, 10, 2, 100, 'A', 'READY', 'Dr')
    p.two('D', 7, 11, 1, 100, 'A', 'X', 'Dx')
    p.two('C', 7, 12, 1, 100e-9, 'X', 'GND', 'Cx')
    p.two('R', 6, 12, 1, 100e3, 'X', 'GND', 'Rx')
    p.two('R', 6, 11, 2, 100e3, 'X', 'Y', 'Ry')
    p.two('C', 5, 11, 1, 10e-9, 'Y', 'GND', 'Cy')
    p.pin('IN', 1, 8, 14, 'LINE', 'line in')
    p.pin('OUT', 1, 13, 6, 'f1', 'D1')
    p.pin('OUT', 2, 13, 9, 'q4', 'D2')
    p.pin('OUT', 3, 12, 9, 'q3', 'D3')
    p.pin('OUT', 4, 11, 9, 'q2', 'D4')
    # OUT 5 is READY a moment late (4.7k into 47 uF, about 0.15 s to rise): a register clocked by
    # it takes a word that has settled on OUT 1-4 a tick or more before. The diode drops it at
    # once when READY falls: a slow falling clock would let a register's flip-flops race
    p.two('R', 13, 1, 2, 4.7e3, 'READY', 'RDY', 'Rd')
    p.two('D', 12, 0, 0, 100, 'RDY', 'READY', 'Dd')
    p.two('C', 11, 1, 3, 47e-6, 'RDY', 'GND', 'Cd')
    p.pin('OUT', 5, 10, 1, 'RDY', 'ready')
    return p


SENDER_NETS = ['GND', 'VCC', 'c2', 'clk', 'sb', 'sa', 'bb', 'x2', 'LOAD', 'f1', 'f2n', 'q4', 'LINE', 'SEND', 'IN1', 'IN2', 'IN3', 'IN4']
RECEIVER_NETS = ['GND', 'VCC', 'RDY', 'c2', 'clk', 'sb', 'sa', 'bb', 'x2', 'RUN', 'READY', 'X', 'Y', 'A', 'LINE', 'f1', 'q4', 'q3', 'q2']


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..', '..', 'docs', 'layouts', 'radio')
    for build, nets, name in ((sender, SENDER_NETS, 'data_sender.pcb'), (receiver, RECEIVER_NETS, 'data_receiver.pcb')):
        r = best(build, nets, tries=120)
        assert r, 'no routing for ' + name
        print(name, 'jumpers', len(r[1].jumps))
        print(r[1].ascii())
        with open(os.path.join(out, name), 'w') as f:
            f.write(name_pins(encode(r[1], 5)))


if __name__ == '__main__':
    main()
