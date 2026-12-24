"""A pattern machine for note blocks: four instruments, eight steps each, set by the switches on the front.

A selector on each track looks at one switch after another; a comparator behind the track
rings its note block.
"""
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')
#          name, pattern, note block's instrument, its note, the block under it that makes the instrument
TRACKS = (('drum', 'x...x.x.', 'basedrum', 6, 'stone'), ('snare', '..x...x.', 'snare', 10, 'sand'),
          ('hat', 'x.xxx.xx', 'hat', 14, 'sea_lantern'), ('bell', 'x..x..x.', 'bell', 9, 'gold_block'))


def track():
    b = Board('Beats track', 5, 4, FOUR)
    for i in range(8):
        b.part('SLIDE_SWITCH', ['vcc', f's{i}', None], at=(1 + 2 * i, 5, 3))
    for i in range(8):
        b.r('10k', f's{i}', 'gnd')
    b.part('ANALOG_MUX', {'COM': 'hit', 'A': 'a', 'B': 'b', 'C': 'c', 'INH': 'rest', **{f'Y{i}': f's{i}' for i in range(8)}},
           area=(0, 6, 15, 15))
    b.r('22k', 'hit', 'gnd')
    b.outs('hit')
    b.ins('a', 'b', 'c', 'rest')
    b.power()
    return b


def tempo():
    """RUN, and the timer behind the knob: from one step a second to five."""
    b = Board('Beats tempo', 5, 2)
    b.part('POT', ['x', 'c', 'c'], '100k', at=(6, 5, 0))
    b.label(8, 10, 'TEMPO', size=1.9)
    b.part('SLIDE_SWITCH', [None, 'run', 'vcc'], at=(6, 13, 0))
    b.label(2, 13, 'STOP', size=1.3)
    b.label(13, 13, 'RUN', size=1.3)
    b.r('10k', 'run', 'gnd')
    b.part('TIMER', {'TRIG': 'c', 'THR': 'c', 'DIS': 'd', 'CTRL': 'v', '/RST': 'run', 'OUT': 'beat'})
    b.r('10k', 'vcc', 'd')
    b.r('22k', 'd', 'x')
    b.part('ELECTROLYTIC', ['c', 'gnd'], '4.7u')
    b.c('10n', 'v', 'gnd')
    b.outs('beat', 'run')
    b.power()
    return b


def steps():
    """Counts the rests between the beats, and shows which step is next to sound."""
    b = Board('Beats steps', 5, 4, FOUR)
    b.part('COUNTER_4BIT', {'CLK': 'rest', '/CLR': 'run', '/LOAD': 'vcc', 'ENP': 'vcc', 'ENT': 'vcc', 'QA': 'a', 'QB': 'b', 'QC': 'c',
                            'QD': None, 'RCO': None})
    b.part('DECODER_3TO8', {'A': 'a', 'B': 'b', 'C': 'c', '/G2A': 'gnd', '/G2B': 'gnd', 'G1': 'run', **{f'/Y{i}': f'y{i}' for i in range(8)}})
    b.part('HEX_INVERTER', {'1A': 'beat', '1Y': 'rest', '2Y': None, '3Y': None, '4Y': None, '5Y': None, '6Y': None})
    for i in range(8):
        b.led('green' if i % 4 else 'red', 'on', f'y{i}', at=(1 + 2 * i, 3, 1))
    b.r('220', 'vcc', 'on')
    b.label(8, 8, 'STEP', size=2)
    b.outs('a', 'b', 'c', 'rest')
    b.ins('beat', 'run')
    b.power()
    return b


def machine(m):
    for name, pattern, *_ in TRACKS:
        m.board(name, 'track', [(8, 9, 0, 2.2, name.upper())], {i: 0 if c == 'x' else 1 for i, c in enumerate(pattern)})
    m.board('tempo', 'tempo')
    m.board('steps', 'steps')
    names = [t[0] for t in TRACKS]
    for i in 'ABC':
        m.net(f'steps.{i}', *(f'{n}.{i}' for n in names))
    m.net('tempo.BEAT', 'steps.BEAT')
    m.net('steps.REST', *(f'{n}.REST' for n in names))
    m.net('tempo.RUN', 'steps.RUN')
    m.spare(*(f'{n}.HIT' for n in names))


def schematic(m):
    """The note blocks stand in the back wall, open to the sky, each on the block that gives it its voice.

    One long row, with something else between any two tracks: a comparator powers its note block through
    and through, and that would ring a second one beside it.
    """
    s = Schematic.cased('beats', m, (('drum', 'tempo', 'snare', 'steps', 'hat', '', 'bell', '*'), ('',) * 7 + ('|',)), 'copper',
                        'create:copper_casing')
    at = {}
    for name, pattern, voice, note, under in TRACKS:
        x, y, _ = s.named[name][0]
        s.comparator(s.cell((x, y, 2)), 'north')
        s.set(*s.cell((x, y - 1, 2)), 'create:copper_casing')
        at[name] = (x, y, 3)
        s.set(x, y, 3, 'note_block', instrument=voice, note=note, powered=False)
        s.set(x, y - 1, 3, under)
        s.set(x, y + 1, 3, 'air')
    s.stow(m)
    run = m.part('tempo', 'SL')
    s.use(s.lever)
    s.wait(40)
    s.turn_to('tempo', run, 1)
    for sounding, silent in (('drum', 'snare'), ('snare', 'drum'), ('bell', 'snare'), ('drum', 'snare'), ('snare', None)):
        s.state(at[sounding], 'powered', True, 60)
        if silent:
            s.state(at[silent], 'powered', False, 1)
        s.state(at[sounding], 'powered', False, 60)
    s.turn_to('tempo', run, 0)
    s.wait(80)
    s.state(at['drum'], 'powered', False, 1)
    return s
