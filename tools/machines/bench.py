"""Runs a machine's boards together in the mod's own solver (MachineBench), without the game.

    m = Bench()
    m.board('adder', text)            # text: a .pcb design
    m.net('adder.A0', 'reg.Q0', ...)  # a wire from the first to each of the others
    m.press('keys', 3); m.run(1.0)    # seconds
    m.digit('display', 4)
"""
import glob
import os
import subprocess

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
GLYPHS = {'abcdef': '0', 'bc': '1', 'abdeg': '2', 'abcdg': '3', 'bcfg': '4', 'acdfg': '5', 'acdefg': '6', 'abc': '7',
          'abcdefg': '8', 'abcdfg': '9', '': ' ', 'cdefg': '6', 'abcfg': '9', 'g': '-'}


class Bench:
    def __init__(self, budget_ms=None):
        """budget_ms: the wall time a tick's boards and grid get, as on a busy server; without it, all they need."""
        nanos = int(budget_ms * 1e6) if budget_ms else 1000000000000
        out = os.path.join(ROOT, 'solver/build/classes/java')
        path = [os.path.join(out, 'test'), os.path.join(out, 'main')]
        path += glob.glob(os.path.expanduser('~/.gradle/caches/modules-2/files-2.1/org.jetbrains/annotations/*/*/*.jar'))
        self.proc = subprocess.Popen(
            ['java', f'-Dvoltaic.grid.budgetNanos={nanos}', f'-Dvoltaic.board.budgetNanos={nanos}', '-Xmx2g',
             '-cp', os.pathsep.join(path), 'io.github.bernasdzn.voltaic.solver.board.MachineBench'],
            stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True)
        self.boards = {}

    def ask(self, line):
        self.proc.stdin.write(line + '\n')
        self.proc.stdin.flush()
        a = self.proc.stdout.readline().strip()
        if a.startswith('error') or not a and self.proc.poll() is not None:
            raise RuntimeError(f'{line[:80]}: {a}')
        return a

    def board(self, name, text):
        self.ask(f'board {name} {text}')
        self.boards[name] = text.split('|')[4].split(';')

    def source(self, name, volts, ohms=0.01):
        self.ask(f'source {name} {volts} {ohms}')

    def ac(self, name, volts, hertz=50, ohms=0.01):
        self.ask(f'ac {name} {volts} {hertz} {ohms}')

    def resistor(self, name, ohms):
        self.ask(f'resistor {name} {ohms}')

    def switch(self, name):
        self.ask(f'switch {name}')

    def net(self, first, *others):
        for o in others:
            self.ask(f'wire {first} {o}')

    def set(self, name, volts):
        self.ask(f'set {name} {volts}')

    def live(self, name, on=True):
        """Whether a source is connected at all."""
        self.ask(f'live {name} {int(on)}')

    def close(self, name, on=True):
        self.ask(f'close {name} {int(on)}')

    def control(self, board, part, x):
        self.ask(f'control {board} {part} {x}')

    def redstone(self, board, on):
        self.ask(f'redstone {board} {int(on)}')

    def air(self, board, celsius, lux):
        self.ask(f'air {board} {celsius} {lux}')

    def sound(self, board, pascal, hertz):
        self.ask(f'sound {board} {pascal} {hertz}')

    def say(self, board, path):
        """A voice at its microphones from now on: a file of 32-bit floats, pascals at 8 kHz."""
        self.ask(f'say {board} {path}')

    def listen(self, board, part):
        self.ask(f'listen {board} {part}')

    def heard(self, board, part, path):
        """Writes what a speaker has played since listen(), or since this was last asked: floats, -1..1 at 8 kHz."""
        self.ask(f'heard {board} {part} {path}')

    def deck(self, name):
        """A tape recorder with a fresh tape. Its ends: 1 records, 2 plays, 3 is common."""
        self.ask(f'deck {name}')

    def tape(self, name, state):
        """Works it from the start of the tape: stop, record or play."""
        self.ask(f'tape {name} {state}')

    def shaft(self, name, turns):
        """Stops a recorder's tape where it is, or has it go on from there."""
        self.ask(f'shaft {name} {int(turns)}')

    def place(self, name):
        return int(self.ask(f'place {name}'))

    def cells(self, name, way, path):
        """What is on a recorder's tape, to 'put' there or to 'get': a file of 32-bit floats, -1..1, 8,000 a second."""
        self.ask(f'cells {name} {way} {path}')

    def trace(self, board, part, lead, carrier=False):
        """Keeps the volts at a part's lead from now on, at every step of the board's own, or those of the carrier there."""
        self.ask(f'trace {board} {part} {lead}' + ' carrier' * carrier)

    def traced(self, board, part, lead, path):
        """Writes them to a file: pairs of 64-bit floats, seconds and volts."""
        self.ask(f'traced {board} {part} {lead} {path}')

    def mast(self, board, x, height):
        """An aerial on a radio board, x blocks along a line, and an earth of 25 ohms."""
        self.ask(f'mast {board} {x} {height}')

    def aerial(self, board, runs, ground=0, x=0):
        """One of these runs of wire, ((x, y, z), (x, y, z)) each, the first from the board, x blocks along the line: see
        Schematic.aerial for those of a machine."""
        self.ask(f'aerial {board} {ground} ' + ' '.join(f'{p[0] + x} {p[1]} {p[2]}' for run in runs for p in run))

    def band(self, board):
        """How a radio board is doing: its carrier, the steps it took in the last tick, what its aerial hears."""
        return self.ask(f'band {board}')

    def wave(self, board, part, lead):
        """How much of its carrier a radio board has at a part's lead, in volts peak."""
        return float(self.ask(f'wave {board} {part} {lead}'))

    def run(self, seconds):
        self.ask(f'run {max(1, round(seconds * 20))}')

    def until(self, board, seconds):
        """Runs until the board has lived so long: longer than that, on a busy server. Says how much longer."""
        n = max(1, round(seconds * 20))
        return int(self.ask(f'until {board} {n}')) / n

    def press(self, board, part, after=0.0):
        """Presses a key of a covered board as a click does: it stays down a quarter of a second of the board's time."""
        self.control(board, part, 1)
        self.until(board, 0.25)
        self.control(board, part, 0)
        if after:
            self.run(after)

    def v(self, pin):
        return float(self.ask(f'v {pin}'))

    def bits(self, *pins, high=2.5):
        """A number from its bits, lowest first."""
        return sum((self.v(p) > high) << i for i, p in enumerate(pins))

    def show(self, board, part):
        return tuple(map(float, self.ask(f'show {board} {part}').split()))

    def digit(self, board, part):
        packed = int(self.show(board, part)[0])
        lit = ''.join(s for i, s in enumerate('abcdefg') if packed >> 3 * i & 7 > 1)
        return GLYPHS.get(lit, f'[{lit}]')

    def burnt(self):
        return self.ask('burnt')

    def cost(self):
        """{board: (mean ms a tick, worst ms)} since the last call."""
        a = self.ask('cost')
        return {q.split()[0]: tuple(map(float, q.split()[1:])) for q in a.split(';') if q}

    def end(self):
        self.proc.stdin.close()
        self.proc.wait()
