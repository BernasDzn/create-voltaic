"""Puts the programs in programs/ into the Voltaic-65's program memories and makes those: basic.rom, with games, and factory.rom, whose
first program starts by itself. They end up among the solver's resources.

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
IMAGES = {'factory': ['factory', 'panel'], 'basic': ['snake', 'bricks', 'guess', 'curves', 'maze', 'panel']}


def rom(programs, starts=False):
    """The image, the addresses of its names, a listing and how many bytes are taken. With `starts` the first program runs by itself."""
    with open(os.path.join(HERE, 'programs.s'), 'w') as f:
        f.write('; made by programs.py from programs/*.bas\n')
        for name, data in programs:
            f.write(f'        .byte {len(name)}, "{name.upper()}"\n        .word {len(data)}\n')
            for i in range(0, len(data), 24):
                f.write('        .byte ' + ', '.join(str(b) for b in data[i:i + 24]) + '\n')
    code, names, listing = asm.assemble(f'STARTS = {0 if starts else 255}\n' + asm.source(os.path.join(HERE, 'basic.s')))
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
    return bytes(m[a] for a in heads) + m[names['NAMES']:names['NAMES'] + 8 * (m[names['NVAR']] - 26)] \
        + m[names['REFTAB']:word('REFS')] + m[names['HEAP']:word('HTOP')]


if __name__ == '__main__':
    image, names, _, size = rom([])
    exe = bench()
    print(f'{size} bytes of BASIC')
    for image_name, order in IMAGES.items():
        done = []
        for n in order:
            with open(os.path.join(HERE, 'programs', n + '.bas')) as f:
                done.append((n, typed(exe, image, names, f.read())))
        made, _, listing, whole = rom(done, starts=image_name != 'basic')
        with open(os.path.join(RESOURCES, image_name + '.rom'), 'wb') as f:
            f.write(made)
        print(f'{image_name}: {whole} of 24576 bytes, ' + ', '.join(f'{n} {len(d)}' for n, d in done))
        if len(sys.argv) > 1 and image_name == 'basic':
            with open(sys.argv[1], 'w') as f:
                for pc, data, line, _ in listing:
                    f.write(f'{pc:04X}  {" ".join(f"{b:02X}" for b in data[:8]):24} {line}\n')
