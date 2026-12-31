"""Puts the programs in programs/ into the Voltaic-65's program memories and makes those: basic.rom, with games, factory.rom, outpost.rom
and relay.rom, whose first program starts by itself, terminal.rom, which runs what a store has for it, and store.rom, which is one.
They end up among the solver's resources.

    python3 tools/computer/programs.py [listing]

A program is kept as the computer's memory has it once it has been typed in, so LOAD only copies. It is typed into sim65 here,
which is built when it isn't there. The code of BASIC stands before the programs, so its addresses don't move.
"""
import os
import subprocess
import sys

import asm

HERE = os.path.dirname(os.path.abspath(__file__))
RESOURCES = os.path.join(HERE, '../../solver/src/main/resources/io/github/bernasdzn/voltaic/solver/board')
OUT = os.path.join(RESOURCES, 'basic.rom')
IMAGES = {'factory': ['factory'], 'outpost': ['outpost'], 'relay': ['relay'], 'terminal': [], 'basic': ['snake', 'bricks', 'guess', 'curves', 'maze', 'panel', 'radio']}

BARE = ('factory',)


def rom(programs, starts=False, relays=False, bare=False, terminal=False):
    """The image, the addresses of its names, a listing and how many bytes are taken. With `starts` the first program runs by itself.
    `relays` has station 0 hand on what it hears; a `bare` one knows nothing of radio cards or stores, which leaves more room for its program."""
    with open(os.path.join(HERE, 'programs.s'), 'w') as f:
        f.write('; made by programs.py from programs/*.bas\n')
        for name, data in programs:
            f.write(f'        .byte {len(name)}, "{name.upper()}"\n        .word {len(data)}\n')
            for i in range(0, len(data), 24):
                f.write('        .byte ' + ', '.join(str(b) for b in data[i:i + 24]) + '\n')
    code, names, listing = asm.assemble(f'STARTS = {1 if terminal else 0 if starts else 255}\nRELAYS = {int(relays)}\nRADIO = {int(not bare)}\nWIRED = {int(bare)}\nSTORE = {int(not bare)}\nNOSTORE = {int(bare)}\n' + asm.source(os.path.join(HERE, 'basic.s')))
    image = bytearray([255] * 32768)
    for at, b in code.items():
        image[at - 0x8000] = b
    return image, names, listing, len(code)


def bench():
    exe = '/tmp/voltaic-sim65'
    source = os.path.join(HERE, 'sim65.cpp')
    if not os.path.exists(exe) or os.path.getmtime(exe) < os.path.getmtime(source):
        subprocess.run(['g++', '-O2', '-std=c++17', '-o', exe, source], check=True)
    return exe


def typed(exe, image, names, text):
    """The memory after the text has been typed in, as LOAD wants it."""
    with open('/tmp/voltaic.rom', 'wb') as f:
        f.write(image)
    r = subprocess.run([exe, '/tmp/voltaic.rom', '-c', '96', '-r', '64', '-d', '/tmp/voltaic.mem'], input=text, capture_output=True, text=True)
    if '<- WHAT?' in r.stdout or 'OUT OF' in r.stdout:
        raise SystemExit(r.stdout)
    with open('/tmp/voltaic.mem', 'rb') as f:
        m = f.read()

    def word(n):
        return m[names[n]] | m[names[n] + 1] << 8
    heads = [names['NVAR'], names['REFS'], names['REFS'] + 1, names['HTOP'], names['HTOP'] + 1, names['HEADB'], names['HEADB'] + 1,
             names['RUNJ'] + 1, names['RUNJ'] + 2]
    return bytes(m[a] for a in heads), m[names['NAMES']:names['NAMES'] + 8 * (m[names['NVAR']] - 26)], \
        m[names['REFTAB']:word('REFS')], m[names['HEAP']:word('HTOP')]


def packed(data, piece):
    """The data as `unpack` in basic_run.s wants it. The more bytes a `piece` counts for, the fewer there are, and the sooner it is done."""
    n = len(data)
    before, came = {}, [()] * n                 # where else what begins here has stood before: far back, and near
    for i in range(n - 2):
        near = far = (0, 0)
        for j in reversed(before.setdefault(data[i:i + 3], [])[-500:]):
            most = min(66, n - i, i - j)        # (they mustn't overlap)
            size = next((k for k in range(3, most) if data[j + k] != data[i + k]), most)
            if size > 2 and i - j <= 256:
                near = max(near, (min(size, 65), j - i))
            if size > 2:
                far = max(far, (size, j - i))
        before[data[i:i + 3]].append(i)
        came[i] = near, far
    cost, step = [0] * (n + 1), [None] * n      # the cheapest way to go on from here
    for i in range(n - 1, -1, -1):
        ways = [(piece + 1 + k + cost[i + k], k, 0) for k in range(1, min(127, n - i) + 1)]
        for (size, back), more in zip(came[i], (2, 3)):
            ways += [(piece + more + cost[i + k], k, back if more == 2 else back - 65536) for k in range(3, size + 1)]
        cost[i], *step[i] = min(ways)
    out, i = bytearray(), 0
    while i < n:
        k, back = step[i]
        if not back:
            out += bytes([k]) + data[i:i + k]
        elif back >= -256:
            out += bytes([k + 126, -back & 255])
        else:
            back = -back - 65536
            out += bytes([k + 189, back & 255, back >> 8])
        i += k
    return bytes(out) + b'\0'


if __name__ == '__main__':
    exe = bench()
    _, _, _, size = rom([])
    print(f'{size} bytes of BASIC')
    for image_name, order in IMAGES.items():
        how = dict(relays=image_name == 'relay', bare=image_name in BARE, terminal=image_name == 'terminal')
        empty, names, _, _ = rom([], **how)
        parts = []
        for n in order:
            with open(os.path.join(HERE, 'programs', n + '.bas')) as f:
                parts.append(typed(exe, empty, names, f.read()))
        # as fast as there is room for
        for piece in (99, 20, 10, 6, 4, 3, 2, 1, 0):
            done = [(n, heads + b''.join(packed(p, piece) for p in rest)) for n, (heads, *rest) in zip(order, parts)]
            if names['programs'] + sum(len(n) + 3 + len(d) for n, d in done) < names['AUTO']:
                break
        made, _, listing, whole = rom(done, starts=bool(order) and image_name != 'basic', **how)
        with open(os.path.join(RESOURCES, image_name + '.rom'), 'wb') as f:
            f.write(made)
        print(f'{image_name}: {whole} of 24576 bytes, ' + ', '.join(f'{n} {sum(map(len, p))} in {len(d)}' for (n, d), p in zip(done, parts)), f'({piece})')
        if len(sys.argv) > 1 and image_name == 'basic':
            with open(sys.argv[1], 'w') as f:
                for pc, data, line, _ in listing:
                    f.write(f'{pc:04X}  {" ".join(f"{b:02X}" for b in data[:8]):24} {line}\n')
    code, _, _ = asm.assemble(asm.source(os.path.join(HERE, 'store.s')))
    with open(os.path.join(RESOURCES, 'store.rom'), 'wb') as f:
        f.write(bytes(code.get(at, 255) for at in range(0x8000, 0x10000)))
    print(f'store: {len(code)} bytes')
