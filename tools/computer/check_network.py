"""Has computers on a cable talk to each other and to a store in sim65, and looks at what they say in the end.

    python3 tools/computer/check_network.py

Run it after changing basic_net.s or store.s, once programs.py has made the program memories. The chip of the port has a check of its
own (check/net.cpp), and NetworkPortTest and StoreTest in the solver have all of it with the real chips.
"""
import os
import re
import subprocess
import sys

import programs

IMAGE = lambda name: os.path.join(programs.RESOURCES, name + '.rom')
DRUM = '/tmp/voltaic.drum'


def screens(me, others, extra=()):
    """What each of the computers has on its screen in the end, from the first station on. `me` and `others`: station, image, keys."""
    with_keys = []
    for station, image, keys in others:
        path = f'/tmp/voltaic.keys{station}'
        with open(path, 'w') as f:
            f.write(keys)
        with_keys.append(f'{IMAGE(image)}:{path}:{station}')
    r = subprocess.run([programs.bench(), IMAGE(me[1]), '-c', '64', '-r', '64', '-y', str(me[0]), '-N', ','.join(with_keys), '-D', DRUM, *extra],
                       input=me[2], capture_output=True, text=True, timeout=300)
    said = {}
    for part in r.stdout.split('+---')[1:]:
        rows = re.findall(r'^ *\d+\|(.*?) *$', part, re.M)
        said[len(said)] = '\n'.join(rows)
    return '\n=====\n'.join(said.values())


wrong = 0


def check(what, said, *wanted, never=()):
    global wrong
    missing = [w for w in wanted if w not in said] + ['no ' + n for n in never if n in said]
    wrong += bool(missing)
    print(what + ': ' + ('as it should be' if not missing else f'WRONG, {missing}\n{said}'))


def new_drum():
    with open(DRUM, 'wb') as f:
        f.write(bytes(32768))


STORE = (1, 'store', '')
LONG = lambda word, n: ''.join(f'{i * 10} print "{word} {i} abcdefghijklmnopqrstuvwxyz"\n' for i in range(1, n + 1))

new_drum()
check('messages and shared readings', screens(
    (2, 'basic', 'ask 3:print "A";sent;shared(1);"/";shared(32)\nsend 3,"hello there":print "B";sent\nask 9:print "C";sent\nsend 9,"x":print "D";sent\n'),
    [(3, 'basic', 'cls:share 1,1234:share 32,-5\nwait 200:print heard$;" ";from\n')]),
    'A11234/-5', 'B1', 'C0', 'D0', 'hello there 2')
check('programs and lines', screens(
    (2, 'basic', LONG('two', 30) + 'save "two",1\nnew\nload "two",1\nrun\n10 print "short"\nsave "desk4",1\nkeep 96,"last"\nprint kept$(96);kept$(1);sent\nfiles 1\nload "three",1\n'),
    [STORE]), 'two 30 abc', 'last1', 'THERE IS NO SUCH FILE', 'FROM 2', 'DESK4', 'STORE 1', '101 BLOCKS FREE')
check('they are still there later, and one of the same name makes way', screens(
    (2, 'basic', 'print kept$(96)\nload "two",1\nnew\n10 print "other"\nsave "two",1\nkill "none",1\nkill "desk4",1\nfiles 1\nnew\nload "two",1\nrun\n'),
    [STORE]), 'last', 'TWO      16 BYTES', '\nother\n', 'THERE IS NO SUCH FILE', 'BLOCKS FREE', never=('DESK4    ',))
both = lambda n, w: (n, 'basic', LONG(w, 60) + f'save "{w}",1\nnew\nload "{w}",1\nlist 590-\nfiles 1\n')
check('two at the same time', screens(both(2, 'left'), [STORE, both(3, 'right')]), 'left 60 abc', 'right 60 abc', 'DONE', never=('NO ANSWER', 'NO SUCH'))
check('with every eighth frame lost', screens(
    (2, 'basic', 'load "left",1\nsave "again",1\nnew\nload "again",1\nlist 590-\nkeep 5,"five"\nprint kept$(5)\n'), [STORE], ('-b', '8')),
    'left 60 abc', '\nfive\n', never=('NO ANSWER',))
check('a drum that stands still', screens((2, 'basic', 'load "left",1\nkeep 1,"x":print "K";sent\n1 rem\nsave "x",1\n'), [STORE], ('-R', '5')),
      'TURN THE DRUM', 'ITS DRUM STANDS STILL', 'K0')
check('nobody there', screens((2, 'basic', 'load "left",7\n1 rem\nsave "x",7\nfiles 7\n'), [STORE]), 'NO ANSWER. TRY AGAIN')
check('a terminal that has nothing yet', screens((4, 'terminal', ''), [STORE]), 'WAITING FOR THE STORE', 'THERE IS NO SUCH FILE', 'READY.')
check('it is given something', screens((4, 'terminal', '10 print "I am four"\nsave "*",1\n'), [STORE]), 'DONE', 'SAVES DESK4')
check('and runs it from then on', screens((4, 'terminal', ''), [STORE]), 'I am four', '4 LOADS DESK4')
new_drum()
check('a full drum', screens(
    (2, 'basic', LONG('big', 170) + ''.join(f'save "big{i}",1\n' for i in range(4)) + 'files 1\nkill "big0",1\nsave "big3",1\nfiles 1\n'), [STORE]),
    'ITS DRUM IS FULL', 'BIG3')
sys.exit(wrong > 0)
