"""Has the Voltaic-65's BASIC work out expressions made up at random, as numbers and as conditions, and compares with Python.

    python3 tools/computer/check_basic.py [how many programs] [seed]

Then it runs the programs in check/ and compares what they print with the .txt beside each. It all runs in sim65 (see there), on
the program memory that programs.py made last. Run it after changing basic.s.
"""
import glob
import os
import random
import re
import subprocess
import sys

import programs

VALUES = [0, 1, 2, 3, 5, 7, 8, 10, 15, 16, 100, 127, 128, 255, 256, 1000, 4095, 32767, -1, -2, -3, -8, -100, -256, -32767, -32768]
LEVEL = {'OR': 1, 'XOR': 1, 'AND': 2, '=': 4, '<>': 4, '<': 4, '>': 4, '<=': 4, '>=': 4, '+': 5, '-': 5, '*': 6, '/': 6, 'MOD': 6}
UNARY, NOT, PLAIN = 7, 3, 9


def wrap(n):
    return (n + 32768) % 65536 - 32768


def reckon(op, a, b):
    if op in ('/', 'MOD'):
        if b == 0:
            raise ZeroDivisionError
        q = abs(a) // abs(b) * (1 if (a < 0) == (b < 0) else -1)
        return wrap(q) if op == '/' else a % abs(b) # (as one wants it to go round a screen: never below 0)
    return {'+': lambda: wrap(a + b), '-': lambda: wrap(a - b), '*': lambda: wrap(a * b),
            'AND': lambda: a & b, 'OR': lambda: a | b, 'XOR': lambda: a ^ b,
            '=': lambda: -(a == b), '<>': lambda: -(a != b), '<': lambda: -(a < b), '>': lambda: -(a > b),
            '<=': lambda: -(a <= b), '>=': lambda: -(a >= b)}[op]()


def expression(r, names, depth):
    """Its text, its value and how tightly it holds together."""
    kind = r.random()
    if depth == 0 or kind < 0.15:
        if r.random() < 0.6:
            name = r.choice(list(names))
            return name, names[name], PLAIN
        n = r.choice([v for v in VALUES if v >= 0])
        return (str(n) if r.random() < 0.8 else f'${n:X}'), n, PLAIN
    if kind < 0.2:
        text, v, level = expression(r, names, depth - 1)
        return '-' + (text if level > UNARY else f'({text})'), wrap(-v), UNARY
    if kind < 0.25:
        text, v, level = expression(r, names, depth - 1)
        return 'NOT ' + (text if level > NOT else f'({text})'), ~v, NOT
    op = r.choice(list(LEVEL) + ['AND'] * 3)
    a, x, la = expression(r, names, depth - 1)
    b, y, lb = expression(r, names, depth - 1)
    if la < LEVEL[op] or r.random() < 0.1:
        a = f'({a})'
    if lb <= LEVEL[op] or r.random() < 0.1:
        b = f'({b})'
    space = ' ' if op.isalpha() or r.random() < 0.3 else ''
    return a + space + op + space + b, reckon(op, x, y), LEVEL[op]


def program(r):
    names = {n: r.choice(VALUES) for n in ('A', 'B', 'C', 'D', 'SCORE')}
    lines = [f'{n}={v if v > -32768 else "-32767-1"}' for n, v in names.items()]
    wanted = []
    while len(wanted) < 24:
        try:
            text, v, _ = expression(r, names, r.randint(1, 4))
        except ZeroDivisionError:
            continue
        if len(text) > 70:
            continue
        how = r.randrange(3)
        n = len(wanted)
        if how == 0:
            lines.append(f'PRINT "#{n} ";{text}')
            wanted.append((text, str(v)))
        elif how == 1:
            lines.append(f'IF {text} THEN PRINT "#{n} T" ELSE PRINT "#{n} F"')
            wanted.append((text, 'T' if v else 'F'))
        else:
            lines.append(f'IF {text} THEN {len(lines) * 10 + 30}')
            lines.append(f'PRINT "#{n} F":GOTO {len(lines) * 10 + 30}')
            lines.append(f'PRINT "#{n} T"')
            wanted.append((text, 'T' if v else 'F'))
    lines.append('END')
    return names, [f'{(i + 1) * 10} {line}' for i, line in enumerate(lines)], wanted


def run(exe, lines):
    """What the program prints, a line at a time."""
    out = subprocess.run([exe, programs.OUT, '-c', '96', '-r', '64'], input='\n'.join(lines) + '\ncls\nrun\n', capture_output=True, text=True).stdout
    said = re.findall(r'^ *\d+\|(.*?) *$', out, re.M)
    return said[2:said.index('READY.', 2)] if 'READY.' in said[2:] else said


def main():
    count = int(sys.argv[1]) if len(sys.argv) > 1 else 100
    seed = int(sys.argv[2]) if len(sys.argv) > 2 else 1
    exe, wrong, whole = programs.bench(), 0, 0
    for k in range(count):
        names, lines, wanted = program(random.Random(seed * 100003 + k))
        out = run(exe, lines)
        said = dict(re.findall(r'^#(\d+) (\S+)', '\n'.join(out), re.M))
        for n, (text, value) in enumerate(wanted):
            whole += 1
            if said.get(str(n)) != value:
                wrong += 1
                if wrong <= 20:
                    print(f'{text} is {value}, not {said.get(str(n))}, with {names}')
        if len(said) != len(wanted) and wrong <= 20:
            print('\n'.join(out))
    print(f'{whole} expressions, {wrong} wrong')
    for path in sorted(glob.glob(os.path.join(programs.HERE, 'check', '*.bas'))):
        with open(path) as f, open(path[:-4] + '.txt') as g:
            said, wanted = run(exe, f.read().strip().split('\n')), g.read().strip().split('\n')
        same = said == wanted
        wrong += not same
        print(os.path.basename(path), 'as it should be' if same else 'WRONG:\n' + '\n'.join(said))
    sys.exit(wrong > 0)


if __name__ == '__main__':
    main()
