#!/usr/bin/env python3
"""Gives the pins of the ready-made layouts their names (shown in game as "CLK (IN 1)").

Run from the repository root: python3 tools/pcb/name_pins.py
It rewrites docs/layouts/*/*.pcb in place; names never change how a board works.
Keys are pin kind letter + number: I1 = IN 1, O2 = OUT 2, V2 = VCC 2, A1 = AERIAL, E1 = EARTH.
"""
import glob
import sys


def seq(prefix, n, start=0):
    return [f'{prefix}{i}' for i in range(start, start + n)]


def io(ins, outs, **extra):
    names = {f'I{i + 1}': n for i, n in enumerate(ins)}
    names.update({f'O{i + 1}': n for i, n in enumerate(outs)})
    names.update(extra)
    return names


VALVE = {'V1': 'B+ 90V', 'V2': 'Heater 6.3V', 'A1': 'Aerial', 'E1': 'Earth'}
RX = {'V1': 'B+ 22.5V', 'V2': 'Heater 6.3V', 'A1': 'Aerial', 'E1': 'Earth'}

NAMES = {
    'Program Counter': io(['CLK', 'CLR', 'JMP'] + seq('IMM', 4), seq('PC', 4)),
    'Program Memory': io(seq('A', 4), seq('D', 8)),
    'Accumulator': io(['CLK', 'CLR', 'LDA', 'ZERO'] + seq('IMM', 4), seq('A', 4) + ['CARRY']),
    'Output': io(['CLK', 'CLR', 'OUTEN'] + seq('A', 4), seq('Q', 4)),
    'Relay Driver': io(seq('Q', 4), seq('COIL', 4), V1='COIL+ 120V'),
    'Data Sender': io(seq('BIT', 4, 1) + ['SEND'], ['LINE']),
    'Data Receiver': io(['TONE'], seq('BIT', 4, 1) + ['READY']),
    'Tone Detector': io(['AUDIO'], ['TONE']),
    'Crystal Carrier Receiver': io([], ['CARRIER'], A1='Aerial', E1='Earth', V1='VCC 5V'),
    'Audio Amplifier': io(['AUDIO'], ['SPEAKER']),
    'Keyed Valve Transmitter': dict(VALVE, I1='KEY'),
    'Valve Morse Transmitter': dict(VALVE),
    'One-Valve Receiver': dict(RX, O1='AUDIO'),
    'Loop Receiver': dict(RX, O1='AUDIO'),
}


def name_pins(text):
    f = text.strip().split('|')
    names = NAMES.get(f[2])
    if names is None or not f[5]:
        return text
    pins = []
    for p in f[5].split(';'):
        a = p.split(',')
        name = names.get(a[0] + a[1])
        if name:
            volts = a[4] if len(a) > 4 else '0.0'
            a = a[:4] + [volts, name]
        pins.append(','.join(a))
    f[5] = ';'.join(pins)
    return '|'.join(f) + '\n'


def main():
    for path in sorted(glob.glob(sys.argv[1] if len(sys.argv) > 1 else 'docs/layouts/*/*.pcb')):
        with open(path) as fh:
            text = fh.read()
        named = name_pins(text)
        if named != text:
            with open(path, 'w') as fh:
                fh.write(named)
            print('named', path)


if __name__ == '__main__':
    main()
