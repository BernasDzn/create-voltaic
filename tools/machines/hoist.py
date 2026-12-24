"""A goods hoist with UP, STOP and DOWN.

Its motor reverses by its field: an H-bridge sends the field's current one way or the other, a contactor
feeds the armature. A comparator closes the contactor only once the field has built up, and a second one
stops the hoist by itself after a trip's time.
"""
from packing import drive  # noqa: F401  (the same board closes this motor's contactor)
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')
MOTOR_VOLTS = 32  # field and armature both, for near the motor's rated speed; the bridge takes 36


def desk():
    b = Board('Hoist desk', 12, 2)
    for y, word, line in ((2, 'UP', 'up'), (8, 'STOP', 'stop'), (13, 'DOWN', 'down')):
        b.part('BUTTON', ['vcc', line], at=(4, y, 0))
        b.label(4, y, word)
        b.r('10k', line, 'gnd')
    for y, colour, line in ((2, 'green', 'rises'), (13, 'yellow', 'sinks')):
        b.led(colour, line + '2', 'gnd', at=(12, y, 0))
        b.r('1k', line, line + '2')
    b.outs('up', 'stop', 'down')
    b.ins('rises', 'sinks')
    b.power()
    return b


def logic():
    """Two latches, each cleared by the other's key. Pressing any key opens the contactor until the field has settled."""
    b = Board('Hoist logic', 12, 4, FOUR)
    b.part('QUAD_NOR', {'1A': 'up', '1B': 'rises', '1Y': 'nr', '2A': 'nr', '2B': 'offr', '2Y': 'rises',
                        '3A': 'down', '3B': 'sinks', '3Y': 'ns', '4A': 'ns', '4B': 'offs', '4Y': 'sinks'})
    b.part('QUAD_XOR', {'1A': 'rises', '1B': 'sinks', '1Y': 'runs', **{f'{i}{c}': 'gnd' for i in (2, 3, 4) for c in 'AB'},
                        **{f'{i}Y': None for i in (2, 3, 4)}})
    b.part('COMPARATOR_DUAL', {'1IN+': 'trip', '1IN-': 'most', '1OUT': 'halt', '2IN+': 'field', '2IN-': 'most', '2OUT': 'go'})
    b.r('10k', 'vcc', 'most')
    b.r('22k', 'most', 'gnd')
    for line, key in (('offr', 'down'), ('offs', 'up')):
        b.d(key, line)
        b.d('halt', line)
        b.d('stop', line)
        b.r('10k', line, 'gnd')
    b.r('2.2k', 'vcc', 'halt')
    b.r('2.2k', 'vcc', 'go')
    b.r('100k', 'runs', 'trip')
    b.part('ELECTROLYTIC', ['trip', 'gnd'], '68u')
    b.d('trip', 'runs')
    b.r('100k', 'runs', 'field')
    b.part('ELECTROLYTIC', ['field', 'gnd'], '4.7u')
    b.d('field', 'runs')
    b.part('NPN', {'B': 'key', 'C': 'field', 'E': 'gnd'}, 200)
    for line in ('up', 'down'):
        b.r('22k', line, 'key')
    b.ins('up', 'stop', 'down')
    b.outs('rises', 'sinks', 'go')
    b.power()
    return b


def field():
    b = Board('Hoist field', 12, 2)
    b.part('MOTOR_DRIVER', {'VCC1': 'vcc', 'VCC2': 'v32', 'EN12': 'vcc', '1A': 'rises', '2A': 'sinks', '1Y': 'a', '2Y': 'b',
                            '3Y': None, '4Y': None})
    b.ins('rises', 'sinks')
    b.pin('VCC', 'v32', 'V32', volts=MOTOR_VOLTS)
    b.outs('a', 'b')
    b.power()
    return b


def machine(m):
    m.volts = 12
    for n in ('desk', 'logic', 'field', 'drive'):
        m.board(n, n)
    for line in ('UP', 'STOP', 'DOWN'):
        m.net(f'desk.{line}', f'logic.{line}')
    for line in ('RISES', 'SINKS'):
        m.net(f'logic.{line}', f'desk.{line}', f'field.{line}')
    m.net('logic.GO', 'drive.ON')
    m.other('mains', 120)
    m.other('power', MOTOR_VOLTS)
    m.rails['vcc'].remove('drive.VCC')
    m.low('mains.-', 'power.-')
    m.load('coil', 480)
    m.net('mains.+', 'drive.VCC', 'coil.+')
    m.net('drive.COIL', 'coil.-')
    m.net('power.+', 'field.V32')
    m.load('winding', 200)
    m.net('field.A', 'winding.+')
    m.net('field.B', 'winding.-')


def schematic(m):
    """The desk at the foot of a tall case, and beside it the hoist: a platform on a rope between four posts, the motor in the house on top."""
    case, trim = 'create:andesite_casing', 'create:industrial_iron_block'
    s = Schematic.cased('hoist', m, (('desk', '*'), ('', '|')), 'andesite', case, trim=trim, at=(5, 0, 0), size=(9, 12, 5))
    s.cabinet(5, 4, 1, 8, 11, 3, wall=case, trim=trim)  # a shaft for the wires, up to the house
    for x in (0, 4):
        for z in (0, 4):
            s.fill(x, 0, z, x, 7, z, 'create:metal_girder', axis='y', bottom=True, top=True, x=False, z=False, waterlogged=False)
    s.cabinet(0, 8, 0, 4, 11, 4, wall=case, trim=trim, window='create:framed_glass')
    s.set(2, 9, 2, 'create:rope_pulley', axis='x')
    s.device('motor', 'voltaic:dc_motor', (3, 9, 2), facing='west', terminals={'a+': 0, 'a-': 1, 'f+': 2, 'f-': 3})
    # up, its eye in the floor: no cannon prints rope. A chassis holds on to its neighbours
    s.fill(1, 7, 1, 3, 7, 3, 'create:linear_chassis', axis='y', sticky_top=False, sticky_bottom=False)
    s.set(2, 8, 2, 'create:linear_chassis', axis='y', sticky_top=False, sticky_bottom=False)
    # the works beside the motor
    s.source('mains', (1, 9, 3), 120, redstone=False)
    s.source('power', (1, 9, 1), MOTOR_VOLTS, redstone=False)
    s.source('armature', (2, 9, 3), MOTOR_VOLTS, redstone=False, ohms=0.4)  # soft: 80 A at most as it reverses
    s.device('coil', 'voltaic:contactor', (3, 10, 3), face='wall', facing='north', powered=False, normally_closed=False,
             terminals={'+': 0, '-': 1, 'line': 2, 'load': 4})
    s.board('drive', m.text('drive'), (2, 10, 3))
    s.board('field', m.text('field'), (1, 10, 3))
    s.board('logic', m.text('logic'), (6, 10, 2))
    del m.loads['winding']
    s.named['winding'] = (s.named['motor'][0], {'+': s.named['motor'][1]['f+'], '-': s.named['motor'][1]['f-']})
    s.wire_machine(m)
    s.net('ps.+', 'pilot.+')
    s.net('ps.-', 'pilot.-')
    s.net('armature.+', 'coil.line', gauge='MEDIUM')
    s.net('coil.load', 'motor.a+', gauge='MEDIUM')
    s.net('motor.a-', 'armature.-', 'power.-', gauge='MEDIUM')

    def platform(y, ticks=200):
        s.block((1, y, 1), 'create:linear_chassis', ticks)
        s.block((3, y, 3), 'create:linear_chassis', 5)
    s.use(s.lever)
    s.wait(40)
    s.key('desk', 'DOWN')
    s.wait(5)
    s.level('desk.SINKS', 10, 13, 10)
    s.block((1, 7, 1), 'air', 60)
    platform(0)
    s.level('desk.SINKS', -1, 1, 200)  # it stops by itself
    s.key('desk', 'UP')
    s.block((1, 0, 1), 'air', 60)
    platform(7)
    s.key('desk', 'DOWN')
    s.block((1, 7, 1), 'air', 60)
    s.wait(20)
    s.key('desk', 'STOP')
    s.level('desk.SINKS', -1, 1, 10)
    return s
