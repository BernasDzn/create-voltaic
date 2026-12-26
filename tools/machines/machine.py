"""A machine: which boards and blocks it has, and what is wired to what.

Boards come from the module that draws them (each function there returns a pcb.Board), laid
out once and kept in docs/layouts/machines/. The same description drives the solver bench
and, with places for everything, the schematic.
"""
import importlib
import os

from bench import Bench
from pcb import relabel

HERE = os.path.dirname(os.path.abspath(__file__))
LAYOUTS = os.path.join(os.path.dirname(os.path.dirname(HERE)), 'docs/layouts/machines')


class Machine:
    def __init__(self, module, volts=5, seconds=60):
        self.module, self.volts, self.seconds = module, volts, seconds
        self.source = importlib.import_module(module)
        self.hertz = 0      # of the supply; 0 for DC
        self.designs = {}   # drawing: .pcb text
        self.boards = {}    # name: drawing
        self.words = {}     # name: labels of its own, for a board whose drawing others share
        self.controls = {}  # name: {part: position}, for switches and knobs that aren't at rest
        self.nets = []      # lists of 'name.PIN'
        self.rails = {'vcc': [], 'gnd': []}
        self.spares = set()  # pins nobody needs
        self.others = {}    # supplies besides 'ps', always on: {name: volts}
        self.decks = []     # tape recorders
        self.buses = []     # what is on one bus, which joins pins by name: (boards, {screen or keyboard: the wires it uses})
        self.loads = {}     # lamps, motors and coils by name, with ends '+' and '-': what the bench puts there, in ohms

    def design(self, drawing):
        if drawing not in self.designs:
            draw = getattr(self.source, drawing)
            # a drawing from common.py is laid out once for every machine that has it
            path = os.path.join(LAYOUTS, f'{self.module if draw.__module__ == self.module else draw.__module__}_{drawing}.pcb')
            self.designs[drawing] = draw().write(path, self.seconds)
        return self.designs[drawing]

    def text(self, name):
        """A board's .pcb text, its own words on it."""
        text = self.design(self.boards[name])
        return relabel(text, self.words[name]) if name in self.words else text

    def part(self, name, code, nth=0):
        """Which part of a board's design has this code: how switches and knobs are named to the game."""
        return [i for i, q in enumerate(self.design(self.boards[name]).split('|')[4].split(';')) if q.split(',')[0] == code][nth]

    def pins(self, name):
        """[(kind, label, name)] of a board's pins."""
        out = []
        for q in self.design(self.boards[name]).split('|')[5].split(';'):
            f = q.split(',')
            out.append((f[0], f[1], f[5] if len(f) > 5 else ''))
        return out

    def has(self, name, pin):
        return any(p == pin for _, _, p in self.pins(name))

    def board(self, name, drawing, words=None, controls=None):
        self.boards[name] = drawing
        self.controls[name] = controls or {}
        if words is not None:
            self.words[name] = words
        for kind, _, pin in self.pins(name):
            if kind == 'V' and pin == 'VCC':
                self.rails['vcc'].append(f'{name}.VCC')
            elif kind == 'G':
                self.rails['gnd'].append(f'{name}.{pin}')

    def net(self, *ends):
        for e in ends:
            b, p = e.split('.', 1)
            if b in self.boards:
                assert self.has(b, p), f'{e}: no such pin'
        self.nets.append(list(ends))

    def bus(self, *names, **fittings):
        """These boards are plugged into one bus. The supply goes to the first. fittings: a screen or a keyboard, and its wires."""
        self.buses.append((list(names), fittings))
        for r in self.rails.values():
            r[:] = [e for e in r if e.split('.')[0] not in names[1:]]

    def plugged(self):
        """{wire: [the 'name.PIN' that a bus joins]}, for each bus."""
        out = []
        for names, fittings in self.buses:
            by = {}
            for b in names:
                for kind, _, p in self.pins(b):
                    # (a supply of other volts than the bus's is a wire of its own)
                    by.setdefault('GND' if kind == 'G' else 'VCC' if kind == 'V' and p != 'RAW' else p, []).append(f'{b}.{p}')
            for f, wires in fittings.items():
                for p in wires:
                    by.setdefault(p, []).append(f'{f}.{p}')
            out.append({p: e for p, e in by.items() if len(e) > 1})
        return out

    def high(self, *ends):
        self.rails['vcc'] += ends

    def low(self, *ends):
        self.rails['gnd'] += ends

    def load(self, name, ohms):
        """Something that isn't a board; the schematic places the real thing under the same name."""
        self.loads[name] = ohms

    def deck(self, name):
        """A tape recorder, with ends REC, PLAY and COM."""
        self.decks.append(name)

    def other(self, name, volts):
        """A second supply, with ends '+' and '-'; the schematic places it under the same name."""
        self.others[name] = volts

    def spare(self, *ends):
        """Pins that are meant to stay open."""
        self.spares |= set(ends)

    def unwired(self):
        wired = self.spares | {e for bus in self.plugged() for ends in bus.values() for e in ends} | {e for n in self.nets for e in n} | {e for r in self.rails.values() for e in r}
        return [f'{b}.{p}' for b in self.boards for k, _, p in self.pins(b) if f'{b}.{p}' not in wired]

    def bench(self, **k):
        """The machine on the solver bench, its supply on, nothing run yet."""
        m = Bench(**k)
        for name in self.boards:
            m.board(name, self.text(name))
            for part, at in self.controls[name].items():
                m.control(name, part, at)
        if self.hertz:
            m.ac('ps', self.volts, self.hertz)
        else:
            m.source('ps', self.volts)
        for name, volts in self.others.items():
            m.source(name, volts)
        for name, ohms in self.loads.items():
            m.resistor(name, ohms)

        for name in self.decks:
            m.deck(name)

        def end(e):
            b, t = e.split('.', 1)
            return (f"{b}.{'+-'.index(t) + 1}" if b in self.loads else f"{b}.{('REC', 'COM', 'PLAY').index(t) + 1}" if b in self.decks
                    else e)
        m.net('ps.+', *map(end, self.rails['vcc']))
        m.net('ps.-', *map(end, self.rails['gnd']))
        for n in self.nets:
            m.net(*map(end, n))
        return m
