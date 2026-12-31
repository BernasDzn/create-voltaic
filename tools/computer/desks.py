"""Fills the drum that the machine `network` (tools/machines/network.py) comes with: the programs in desks/, typed in at a desk each and
saved to a store as a player does it, and a game.

    python3 tools/computer/desks.py [seconds]      with seconds, also shows both desks at work for so long
"""
import os
import subprocess
import sys

import programs

HERE = os.path.dirname(os.path.abspath(__file__))
DRUM = os.path.join(HERE, 'desks/drum.bin')
FILES = [('desk2', 'desks/desk2.bas'), ('desk3', 'desks/desk3.bas'), ('snake', 'programs/snake.bas'), ('guess', 'programs/guess.bas')]


def run(me, others, *extra):
    image = lambda name: os.path.join(programs.RESOURCES, name + '.rom')
    with_ = ','.join(f'{image(name)}:{keys}:{station}' for station, name, keys in others)
    r = subprocess.run([programs.bench(), image(me[1]), '-c', '48', '-r', '32', '-y', str(me[0]), '-N', with_, '-D', DRUM, *extra],
                       input=me[2], capture_output=True, text=True, timeout=600)
    return r.stdout


if __name__ == '__main__':
    if len(sys.argv) < 2:
        with open(DRUM, 'wb') as f:
            f.write(bytes(32768))
        for name, path in FILES:
            with open(os.path.join(HERE, path)) as f:
                said = run((2 if name != 'desk3' else 3, 'basic', f.read() + f'save "{name}",1\nfiles 1\n'), [(1, 'store', '-')])
            if '<- WHAT?' in said or 'OUT OF' in said or name.upper() not in said.split('FILES 1')[-1]:
                raise SystemExit(said)
        print(said.split('+---')[1])
    else:
        n = str(6000 * int(sys.argv[1]))
        keep = open(DRUM, 'rb').read()
        for me, other in ((2, 3), (3, 2)):
            shot = f'/tmp/desk{me}.screen'
            print(run((me, 'terminal', ''), [(1, 'store', '-'), (other, 'terminal', '-')], '-n', n, '-g', '125', '-s', shot))
            subprocess.run([sys.executable, os.path.join(HERE, 'picture.py'), shot, f'/tmp/desk{me}.png', '48', '32'], check=True)
        with open(DRUM, 'wb') as f:
            f.write(keep)
