"""A nuclear power station: a reactor in a hall of concrete, two loops of water under a Create boiler, two sets of three Steam Engines with an
alternator and two dynamos each, and a room from where it is all run.

Everything that keeps the reactor cool runs on the house bus, 120 V: batteries, which the dynamos charge. A cannon prints it without fuel, and
with no water in the reactor. From the front (north) one walks into the control room; behind it lies the engine hall, west of that the reactor.
"""
import json

from pcb import Board
from works import OTHER, STEP, Works

# the reactor's middle; everything that is there twice stands the same way north and south of this line
CX, CZ = 6, 18
WEST, EAST, NORTH, SOUTH = 13, 35, 9, 27      # the engine hall's walls: x (the reactor hall's is the west one), z
PANEL, TOP = NORTH, 9                         # the wall with the switches; the engine hall's roof
CONCRETE, DARK, STONE = 'light_gray_concrete', 'create:polished_cut_deepslate', 'create:cut_deepslate_bricks'
IRON, CASING, WINDOW = 'create:industrial_iron_block', 'create:andesite_casing', 'create:industrial_iron_window'
WALK, LIGHT = 'create:polished_cut_andesite', 'ochre_froglight'
TANK = (21, 23)                               # the boiler, from x to x


def keeper():
    """Holds the water's temperature with the rods. All it knows are voltages of slide wires on the same 120 V that feed the board, so what
    matters are shares: it doesn't mind when the bus sags."""
    b = Board('Rod keeper', 120, 4, ('gnd', 'v15'))
    b.part('SLIDE_SWITCH', [None, 'v15', 'on'], at=(3, 4, 0))
    b.label(3, 8, 'AUTO', size=1.1)
    b.part('POT', ['cold', 'set', 'hot'], '10k', at=(10, 4, 0))
    b.label(10, 8, 'WATER', size=1.1)
    for k in range(3):
        b.r('47k', 'vcc', 'v15')
    b.part('TVS', ['v15', 'gnd'], 15)
    # 200 to 280 degrees of the gauge's 350, a tenth of it
    b.r('390k', 'vcc', 'hot')
    b.r('24k', 'cold', 'gnd')
    # a slow swing on top of what the knob says, some six degrees each way in nine seconds: so near the right heat it nudges the rods and waits
    # to see what comes of it, for the water is a quarter of a minute behind them
    b.part('COMPARATOR_DUAL', {'VCC': 'v15', '1IN+': 'turn', '1IN-': 'c', '1OUT': 'beat', '2IN+': 'turn', '2IN-': 'c', '2OUT': 'beat'})
    for to in ('v15', 'gnd', 'beat'):
        b.r('100k', to, 'turn')
    b.r('10k', 'v15', 'beat')
    b.r('130k', 'beat', 'c')
    b.c('47u', 'c', 'gnd')
    b.r('330k', 'c', 'set')
    # the water, and a little under it: between the two it lets the rods be
    b.r('910k', 'water', 'warm')
    b.r('4.7k', 'warm', 'less')
    b.r('100k', 'less', 'gnd')
    # how much heat it may make at this temperature: little in cold water
    b.r('910k', 'water', 'may')
    b.r('39k', 'may', 'gnd')
    b.r('910k', 'heat', 'makes')
    b.r('100k', 'makes', 'gnd')
    # and no faster than a power of ten a minute
    b.r('910k', 'rate', 'grows')
    b.r('100k', 'grows', 'gnd')
    b.r('910k', 'vcc', 'calm')
    b.r('47k', 'calm', 'gnd')
    # any of three can hold the first line down
    b.part('COMPARATOR_QUAD', {'VCC': 'v15', '1IN+': 'set', '1IN-': 'warm', '1OUT': 'draw', '2IN+': 'may', '2IN-': 'makes', '2OUT': 'draw',
                               '3IN+': 'calm', '3IN-': 'grows', '3OUT': 'draw', '4IN+': 'less', '4IN-': 'set', '4OUT': 'lower'})
    for line, coil, colour, x, word in (('draw', 'out', 'green', 3, 'OUT'), ('lower', 'in', 'red', 10, 'IN')):
        b.r('100k', 'on', line)
        b.r('1M', line, 'gnd')
        b.c('1u', line, 'gnd')
        b.part('IGBT', {'G': line, 'C': coil, 'E': 'gnd'}, 5)
        b.d(coil, 'vcc')
        b.led(colour, f'l{coil}', coil, at=(x, 11, 0))
        b.label(x, 14, word, size=1.5)
        b.r('47k', 'vcc', f'l{coil}')
        b.pin('OUT', coil, coil.upper())
    b.ins('water', 'heat', 'rate')
    b.power()
    return b


def machine(m):
    m.volts = 120
    m.board('keeper', 'keeper')


def sign(s, pos, *lines, facing='north', wood='dark_oak'):
    """A sign on the wall behind it."""
    for line in lines:
        # (the game cuts off what is wider than 90 dots)
        wide = sum(2 if c in "i!,.:;|" else 3 if c in "l'" else 4 if c in 'It []' else 5 if c in 'fk<>"(){}*' else 6 for c in line)
        assert wide <= 90, f'"{line}" is {wide} wide, too much for a sign'
    lines = [*lines, '', '', '', ''][:4]
    text = {'messages': [json.dumps(t) for t in lines], 'color': 'white', 'has_glowing_text': True}
    s.set(*pos, f'{wood}_wall_sign', {'id': 'minecraft:sign', 'front_text': text, 'is_waxed': True}, facing=facing, waterlogged=False)


def run(s, *corners, ends, cased=()):
    """A line of pipes: glass ones where it runs straight, which have nothing to do with their neighbours, and Create's own in the corners.
    cased: corners that would take to what stands beside them."""
    s.pipe(*corners, ends=ends)
    for pos, (block, props, _) in list(s.blocks.items()):
        if block == 'create:fluid_pipe':
            way = {k for k in STEP if props[k] == 'true'}
            for a, b, axis in (('west', 'east', 'x'), ('down', 'up', 'y'), ('north', 'south', 'z')):
                if way == {a, b}:
                    s.set(*pos, 'create:glass_fluid_pipe', axis=axis, alt=False, waterlogged=False)
    for pos in cased:
        s.set(*pos, 'create:encased_fluid_pipe', **{k: v == 'true' for k, v in s.blocks[pos][1].items() if k in STEP})


def pump(s, name, pos, toward, side, motor):
    """A Mechanical Pump, a large cogwheel up beside it (side: -1 north, 1 south) that turns it at twice the motor's speed, and the motor east of that.
    motor: how it is called."""
    x, y, z = pos
    s.set(x, y, z, 'create:mechanical_pump', facing=toward, waterlogged=False)
    s.cog((x, y + 1, z + side), 'x', large=True)
    # (with more field than usual, or an unloaded one on a full battery would run away with the cogs: over 256 RPM they break)
    s.gear(motor, 'dc_motor', (x + 1, y + 1, z + side), {'VoltaicSettings': {'Rheostat': 1.2}}, facing='east')
    if (x + 1, y, z + side) not in s.blocks:
        s.set(x + 1, y, z + side, CASING)


def reactor(s):
    for y in range(5):
        for x in range(-1, 2):
            for z in range(-1, 2):
                if (x, y, z) != (0, 1, 0):
                    s.set(CX + x, 1 + y, CZ + z, 'voltaic:reactor_shell', facing='north', ox=x + 1, oy=y, oz=z % 3)
    s.set(CX, 2, CZ, 'voltaic:reactor_vessel', facing='north')
    for name, x, z in (('middle', 0, 0), ('east', 1, 0), ('south', 0, 1), ('west', -1, 0), ('north', 0, -1)):
        s.gear(f'rods {name}', 'rod_drive', (CX + x, 6, CZ + z), facing='east')
    # what is measured on it: name, reading
    for name, reading, y, z in (('water', 'WATER', 3, -1), ('heat', 'HEAT', 3, 1), ('tubes', 'TUBES', 2, -1), ('rate', 'RATE', 2, 1),
                                ('level', 'LEVEL', 2, 0), ('rods', 'RODS', 4, 0)):
        s.gear(f'{name} gauge', 'reactor_gauge', (CX + 2, y, CZ + z), {'id': 'voltaic:reactor_gauge', 'Reading': reading}, face='wall', facing='east')


def water(s):
    """The two loops, the pool that the reactor is filled from, and the boiler with its feed."""
    x0, x1 = TANK
    for side, name in ((-1, 'a'), (1, 'b')):
        out, row = CZ + 2 * side, CZ + side      # beside the reactor, and under the boiler
        px = 16
        # (a pump reaches sixteen blocks each way: one for the way out and one for the way back, on the same cogwheel)
        run(s, (CX, 4, out), (CX + 4, 4, out), (CX + 4, 3, out), (px - 1, 3, out), ends=[(CX, 4, CZ + side), (px, 3, out)])
        run(s, (px + 1, 3, out), (x0 - 1, 3, out), (x0 - 1, 3, row), (x0 - 1, 2, row), ends=[(px, 3, out), (x0, 2, row)], cased=[(x0 - 1, 3, row)])
        s.set(px, 3, out, 'create:mechanical_pump', facing='east', waterlogged=False)
        for x in range(x0, x1 + 1):
            s.set(x, 2, row, 'voltaic:heat_exchanger', axis='x')
        run(s, (x1 + 1, 2, row), (x1 + 1, 1, row), (x0 - 2, 1, row), (x0 - 2, 1, out), (px + 1, 1, out), ends=[(x1, 2, row), (px, 1, out)])
        run(s, (px - 1, 1, out), (CX, 1, out), ends=[(px, 1, out), (CX, 1, CZ + side)])
        pump(s, f'pump {name}', (px, 1, out), 'west', side, f'motor {name}')
    s.fill(x0, 3, CZ - 1, x1, 5, CZ + 1, 'create:fluid_tank', bottom=False, top=False, shape='plain')
    for x in range(x0, x1 + 1):
        s.set(x, 2, CZ, IRON)
    # the pool in the middle between the pumps: what the reactor is filled from, and what cools it when all else fails
    # (out of the middle one of three, which the other two fill again)
    s.fill(15, 1, CZ - 1, 18, 1, CZ + 1, STONE), s.set(19, 1, CZ, STONE)
    s.fill(16, 1, CZ, 18, 1, CZ, 'water', level=0)
    run(s, (15, 1, CZ), (15, 3, CZ), (17, 3, CZ), (17, 2, CZ), ends=[(14, 1, CZ), (17, 1, CZ)])
    pump(s, 'filler', (14, 1, CZ), 'west', -1, 'motor fill')
    run(s, (WEST, 1, CZ), (CX + 2, 1, CZ), ends=[(WEST + 1, 1, CZ), (CX + 1, 1, CZ)])
    # the boiler's feed, out of a tub at the other end: two pumps on one cogwheel, for six engines need more than one gives
    s.fill(31, 1, CZ - 2, 33, 1, CZ + 4, STONE)
    s.fill(32, 1, CZ - 1, 32, 1, CZ + 3, 'water', level=0)
    run(s, (31, 1, CZ), ends=[(32, 1, CZ), (30, 1, CZ)])
    pump(s, 'feed', (30, 1, CZ), 'west', 1, 'motor feed')
    run(s, (29, 1, CZ), (x1 + 2, 1, CZ), (x1 + 2, 4, CZ), (x1 + 1, 4, CZ), ends=[(30, 1, CZ), (x1, 4, CZ)])
    s.set(30, 1, CZ + 2, 'create:mechanical_pump', facing='west', waterlogged=False)
    run(s, (31, 1, CZ + 2), ends=[(32, 1, CZ + 2), (30, 1, CZ + 2)])
    run(s, (29, 1, CZ + 2), (x1 + 2, 1, CZ + 2), (x1 + 2, 5, CZ + 2), (x1 + 2, 5, CZ + 1), (x1 + 1, 5, CZ + 1), ends=[(30, 1, CZ + 2), (x1, 5, CZ + 1)])


def engines(s):
    x0, x1 = TANK
    for side, facing, n in ((-1, 'north', 1), (1, 'south', 2)):
        line, low = CZ + 4 * side, CZ + 5 * side
        for x in range(x0, x1 + 1):
            s.set(x, 3, CZ + 2 * side, 'create:steam_engine', face='wall', facing=facing, waterlogged=False)
            s.set(x, 3, line, 'create:powered_shaft', axis='x', waterlogged=False)
        s.cog((x1 + 1, 3, line), 'x', large=True)
        s.cog((x1 + 1, 2, low), 'x')
        for i, name in enumerate((f'dynamo {n}', f'dynamo {n + 2}')):
            s.gear(name, 'dynamo', (x1 + 2 + i, 2, low), {'VoltaicSettings': {'Rheostat': 1.2}}, facing='east')
        s.set(x1 + 4, 2, low, 'create:speedometer', facing='up', axis_along_first=True)
        s.fill(x1 + 2, 1, low, x1 + 4, 1, low, CASING)
        ax = x1 + 5
        for x in range(-1, 2):
            for y in range(-1, 2):
                for z in range(2):
                    if x or y or z:
                        # (its own right hand is, facing west, the north)
                        s.set(ax + z, 2 + y, low - x, 'voltaic:machine_frame', facing='west', ox=x + 1, oy=y + 1, oz=z)
        s.gear(f'alternator {n}', 'alternator', (ax, 2, low), facing='west')


def schematic(m):
    s = Works('nuclear', (EAST + 2, 18, SOUTH + 2))
    reactor(s)
    water(s)
    engines(s)
    control(s, m)
    halls(s)
    s.signs = {'battery 3.+': ('+120V', 'up'), 'battery 3.-': ('0V', 'down'), 'instruments breaker.load': ('METERS + RODS', 'up')}
    # brought up as a player would: fuel, water, the pumps, the magnets, and then the rods out bit by bit
    core, gauge = s.where((CX, 2, CZ)), {n: f'{n} gauge' for n in ('level', 'heat', 'rate', 'water', 'tubes', 'rods')}
    s.script += [f'give {core} voltaic:fuel_assembly 1'] * 45
    s.use('fill breaker'), s.use('instruments breaker')
    s.reads(gauge['level'], 0.98, 1, 1600)
    s.use('fill breaker')
    for name in ('pump a', 'pump b', 'feed'):
        s.use(f'{name} breaker')
        s.wait(60)
    s.use('scram'), s.wait(20)
    s.tune('lever', 20), s.wait(340)
    # first the heat alone, slowly, for cold water without pressure can't carry much off; then what six engines want
    s.operate('lever', gauge['heat'], gauge['rate'], gauge['water'], 2e5, 190, 9000)
    s.turn_to('keeper', 0, 1)
    # from here the rod keeper has it: up to what six engines want, and there it stays
    s.reads('line 1 volts', 2200, 2600, 4000), s.reads('line 2 volts', 2200, 2600, 1200), s.reads('bus volts', 122, 135, 2400)
    s.wait(1200)
    s.reads(gauge['water'], 228, 252, 5), s.reads(gauge['tubes'], 0, 300, 5), s.reads(gauge['heat'], 2.2e5, 4.2e5, 5)
    s.challenge((CX, 2, CZ), 'critical', 100)
    s.use('scram')
    s.reads(gauge['heat'], 0, 8e4, 200)
    return s


def control(s, m):
    """The room's wall, what hangs on it, and all the wires."""
    z, back = PANEL - 1, PANEL + 1
    # ---- the house bus: three batteries side by side, and the breakers of all that runs on it
    for i in range(3):
        s.gear(f'battery {i + 1}', 'lead_acid_battery', (29 + i, 1, back), {'Charge': 0.95, 'Pending': True}, facing='east')
    names = (('instruments', 'METERS + RODS', 20), ('pump a', 'PUMP A', 40), ('fill', 'FILL REACTOR', 40), ('pump b', 'PUMP B', 40), ('feed', 'BOILER FEED', 40),
             ('lights', 'LIGHTS', 20))
    at = {}
    for i, (name, label, amps) in enumerate(names):
        x = at[name] = 23 + i
        s.gear(f'{name} breaker', 'circuit_breaker', (x, 3, z), {'VoltaicSettings': {'Rating': float(amps)}}, face='wall', facing='north',
               open=name != 'lights', tripped=False, powered=False)
        sign(s, (x, 2, z), '', *label.split(' ', 1))
    s.lay('battery 3.+', *(f'{n[0]} breaker.line' for n in reversed(names)), gauge='HEAVY')
    s.gear('bus volts', 'voltmeter', (30, 3, z), {'VoltaicSettings': {'Range': 200.0}}, face='wall', facing='north')
    sign(s, (30, 2, z), '', 'HOUSE BUS', '120 V')
    s.lay('battery 3.+', 'bus volts.+'), s.lay('battery 3.-', 'bus volts.-')
    # ---- the motors: a resistor behind each breaker lets them start gently, and keeps a pump that has little to do under the 256 RPM at which its
    # cogwheels break, also on a bus of full batteries; the lines run over the hall
    # (from left to right as they fan out to the hall, so that none crosses another)
    far = {'pump a': ('motor a', 17, CZ - 3), 'pump b': ('motor b', 17, CZ + 3), 'fill': ('motor fill', 15, CZ - 1), 'feed': ('motor feed', 31, CZ + 1)}
    for name, (motor, x, mz) in far.items():
        bx = at[name]
        s.gear(f'{name} starter', 'resistor_bank', (bx, 1, back), {'Setting': {'fill': 2.0, 'feed': 0.5}.get(name, 1.0)}, facing='north', hot=False)
        s.post(f'{name} line', (bx, TOP, back), facing='down')
        s.post(f'{name} drop', (x, TOP, mz), facing='down')
        s.lay(f'{name} breaker.load', f'{name} starter.line', gauge='MEDIUM')
        s.lay(f'{name} starter.load', f'{name} line.+', f'{name} drop.+', f'{motor}.a+', gauge='MEDIUM')
        s.lay(f'{name} line.-', f'{name} drop.-', f'{motor}.a-', gauge='MEDIUM')
    s.post('lights line', (at['lights'], TOP, back), facing='down')
    s.lay('battery 3.-', 'lights line.-', gauge='HEAVY')
    s.lay('lights line.-', 'feed line.-', 'pump b line.-', 'fill line.-', 'pump a line.-', gauge='HEAVY')
    s.lay('lights breaker.load', 'lights line.+')
    # ---- the dynamos, each through a contactor that lets nothing back into it
    for n, side, cz, facing in ((1, -1, back, 'south'), (2, 1, SOUTH - 1, 'north')):
        s.gear(f'cut-out {n}', 'contactor', (26, 4, cz), face='wall', facing=facing, powered=False, normally_closed=False, cut_out=True)
        s.lay(f'dynamo {n}.a+', f'cut-out {n}.line', gauge='MEDIUM'), s.lay(f'dynamo {n}.a+', f'cut-out {n}.+')
        s.lay(f'dynamo {n}.a-', f'cut-out {n}.-', gauge='MEDIUM')
        s.lay(f'dynamo {n}.a+', f'dynamo {n + 2}.a+', gauge='MEDIUM'), s.lay(f'dynamo {n}.a-', f'dynamo {n + 2}.a-', gauge='MEDIUM')
    s.lay('cut-out 1.load', 'battery 1.+', gauge='MEDIUM'), s.lay('cut-out 1.-', 'battery 1.-', gauge='MEDIUM')
    s.post('south line', (31, TOP, SOUTH - 1), facing='down'), s.post('north line', (31, TOP, back), facing='down')
    s.lay('cut-out 2.load', 'south line.+', 'north line.+', 'battery 1.+', gauge='MEDIUM')
    s.lay('cut-out 2.-', 'south line.-', 'north line.-', 'battery 1.-', gauge='MEDIUM')
    # ---- the reactor's cables: six of them, through the wall on posts
    for i in range(6):
        s.post(f'cable {i} a', (14 + i, TOP - 2, back), facing='south')
        s.post(f'cable {i} b', (WEST, TOP - 2, 14 + i), facing='east')
        s.post(f'cable {i} c', (CX + 4, TOP - 2, 14 + i), facing='west')
        s.pair(f'cable {i} a', f'cable {i} b', f'cable {i} c')
    supply, first, second, third, hold, drive = (f'cable {i}' for i in range(6))
    s.lay('instruments breaker.load', f'{supply} a.+'), s.lay('pump a line.-', f'{supply} a.-')
    s.lay(f'{supply} c.+', 'tubes gauge.high', 'water gauge.high', 'heat gauge.high', 'rate gauge.high', 'level gauge.high')
    s.lay('heat gauge.high', 'rods gauge.high'), s.lay('heat gauge.low', 'rods gauge.low')
    s.lay(f'{supply} c.-', 'tubes gauge.low', 'water gauge.low', 'heat gauge.low', 'rate gauge.low', 'level gauge.low')
    meters = (('water', first, '+', 14, ('WATER', '120 V = 350 °C')), ('heat', first, '-', 16, ('HEAT', '120 V = 1250 kW')),
              ('tubes', second, '+', 18, ('FUEL', '120 V = 1500 °C', 'above 400:', 'less heat!')), ('rate', second, '-', 20, ('RATE', '30 V: steady', 'over 60 V breaks', 'the fuel')),
              ('level', third, '+', 22, ('LEVEL', '120 V = full')))
    minus = f'{supply} a.-'
    for name, cable, pole, x, label in meters:
        s.gear(f'{name} meter', 'voltmeter', (x, 4, z), {'VoltaicSettings': {'Range': 200.0}}, face='wall', facing='north')
        sign(s, (x, 3, z), *label)
        s.lay(f'{name} gauge.contact', f'{cable} c.{pole}'), s.lay(f'{cable} a.{pole}', f'{name} meter.+')
        s.lay(minus, f'{name} meter.-')
        minus = f'{name} meter.-'
    # beside the lever, where the rods really are, for a drive may be on its way without one
    s.gear('rods meter', 'voltmeter', (17, 2, z), {'VoltaicSettings': {'Range': 200.0}}, face='wall', facing='north')
    sign(s, (17, 1, z), 'RODS OUT', '120 V = all')
    s.lay('rods gauge.contact', f'{third} c.-'), s.lay(f'{third} a.-', 'rods meter.+'), s.lay('rods meter.-', 'heat meter.-')
    # the switch that lets the rods fall, and the lever that moves them
    s.gear('scram', 'knife_switch', (15, 2, z), face='wall', facing='north', open=True)
    s.gear('held', 'led_pilot_light', (15, 5, z), face='wall', facing='north', color='red', supply=120, lit=False)
    sign(s, (15, 1, z), 'SCRAM', 'on: to run', 'off: all rods', 'fall in')
    s.gear('lever', 'field_controller', (18, 1, z), facing='north', handle=2)
    sign(s, (18, 2, z), 'RODS', 'forward: out', 'back: in, first', 'after a SCRAM')
    s.lay(f'{supply} a.+', 'scram.line'), s.lay('scram.load', f'{hold} a.+'), s.lay(f'{supply} a.-', f'{hold} a.-')
    s.lay('scram.load', 'held.+'), s.lay('held.-', f'{supply} a.-')
    s.lay(f'{supply} a.+', 'lever.supply_pos'), s.lay(f'{supply} a.-', 'lever.supply_neg')
    s.lay('lever.field_out_pos', f'{drive} a.+'), s.lay('lever.field_out_neg', f'{drive} a.-')
    for cable, plus, minus in ((hold, 'magnet_a', 'magnet_b'), (drive, 'motor_out', 'motor_in')):
        for pole, end in (('+', plus), ('-', minus)):
            s.lay(f'{cable} c.{pole}', f'rods east.{end}', f'rods middle.{end}', f'rods west.{end}')
            s.lay(f'rods north.{end}', f'rods east.{end}', f'rods south.{end}')
    # ---- the keeper: a board that works the rods by itself, by two relays that pull the motors' line to one side or the other, gently
    s.board('keeper', m.text('keeper'), (20, 2, z), facing='north', cover='brass')
    sign(s, (20, 1, z), 'ROD KEEPER', 'holds water at', '200 to 280 °C')
    # (a resistor for each, so that nothing happens if both should ever be drawn at once)
    for name, x, pole in (('out', 17, '+'), ('in', 19, '-')):
        s.gear(f'crawl {name}', 'resistor_bank', (x, 1, back), {'Setting': 20.0}, facing='north', hot=False)
        s.gear(f'draws {name}', 'relay', (x, 3, back), face='wall', facing='south', powered=False, normally_closed=False, cut_out=False)
        s.lay(f'{supply} a.+', f'draws {name}.+'), s.lay(f'draws {name}.-', f'keeper.{name.upper()}')
        s.lay(f'{supply} a.{pole}', f'draws {name}.line'), s.lay(f'draws {name}.load', f'crawl {name}.line')
        s.lay(f'crawl {name}.load', f'{drive} a.+')
    s.lay(f'{supply} a.+', 'keeper.VCC'), s.lay(f'{supply} a.-', 'keeper.GND')
    for name in ('water', 'heat', 'rate'):
        s.lay(f'{name} meter.+', f'keeper.{name.upper()}')
    # ---- the lines out: a breaker and meters for each alternator on the east wall, an insulator outside
    for n, side in ((1, -1), (2, 1)):
        lz = CZ + 5 * side
        s.gear(f'line {n} breaker', 'circuit_breaker', (EAST - 1, 5, lz), {'VoltaicSettings': {'Rating': 20.0}}, face='wall', facing='west', open=False, tripped=False, powered=False)
        s.gear(f'line {n} volts', 'voltmeter', (EAST - 1, 3, lz), {'VoltaicSettings': {'Range': 4000.0}}, face='wall', facing='west')
        sign(s, (EAST - 1, 2, lz), f'LINE {n}', '2400 V AC', '40 kVA', facing='west')
        s.post(f'line {n}', (EAST + 1, 5, lz), facing='east')
        s.lay(f'alternator {n}.line_a', f'line {n} breaker.line', gauge='MEDIUM'), s.lay(f'line {n} breaker.load', f'line {n}.+', gauge='MEDIUM')
        s.lay(f'alternator {n}.line_b', f'line {n}.-', gauge='MEDIUM')
        s.lay(f'line {n} breaker.line', f'line {n} volts.+'), s.lay(f'alternator {n}.line_b', f'line {n} volts.-')
    # ---- lamps: down the control room, round the hall, and two over the reactor
    room = [(x, 6, 5) for x in (30, 26, 22, 18, 14)]
    hall = [(20, TOP, 12), (14, TOP, 12), (14, TOP, 24), (20, TOP, 24), (28, TOP, 25), (33, TOP, 18)]
    for i, p in enumerate(room + hall):
        s.gear(f'lamp {i}', 'incandescent_lamp', p, facing='down', bulb='120v_100w')
    s.pair('lights line', *(f'lamp {i}' for i in range(len(room))))
    s.pair('lights line', *(f'lamp {i + len(room)}' for i in range(len(hall))))
    for i, (x, lz) in enumerate(((9, 21), (3, 15))):
        s.gear(f'reactor lamp {i}', 'incandescent_lamp', (x, 10, lz), facing='down', bulb='120v_100w')
    s.pair('lamp 7', 'reactor lamp 0', 'reactor lamp 1')


def halls(s):
    taken = set(s.blocks)

    def put(x, y, z, block, **props):
        if (x, y, z) not in taken:
            s.set(x, y, z, block, **props)

    # ---- the reactor's hall: two of concrete all round, and a dome in steps; the relief pipe blows off up its chimney
    x0, x1, z0, z1, high = 0, WEST - 1, CZ - 6, CZ + 6, 10
    vent = CX + 1, CZ + 1
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            deep = min(x - x0, x1 - x, z - z0, z1 - z)
            put(x, 0, z, CONCRETE if deep < 2 else DARK if (x + z) % 2 else STONE)
            if deep < 2:
                for y in range(1, high):
                    put(x, y, z, CONCRETE)
            for step in range(4):
                if deep >= step and (x, z) != vent and (deep < step + 3 or step == 3):
                    put(x, high + step, z, CONCRETE if step or deep else 'gray_concrete')
            if max(abs(x - vent[0]), abs(z - vent[1])) == 1:
                for y in range(high, high + 7):
                    put(x, y, z, 'red_concrete' if y == high + 5 else 'white_concrete' if y >= high + 4 else CONCRETE)
    # in from the store, with a bend, for rays go straight on
    for z in (z0, z0 + 1):
        s.set(3, 1, z, 'air'), s.set(3, 2, z, 'air')
    s.door(3, 1, z0, 'south', 'spruce_door')
    for x in (2, 3, 4):
        for y in (1, 2, 3):
            put(x, y, z0 + 3, CONCRETE)

    # ---- the engine hall
    def wall(cells, top, solid, glass, trim=IRON):
        for i, (x, z) in enumerate(cells):
            post = i % 5 == 0 or i == len(cells) - 1
            for y in range(1, top + 1):
                put(x, y, z, trim if post or y == top else WINDOW if glass and glass[0] <= y <= glass[1] else solid)
            put(x, 0, z, STONE)
    wall([(x, SOUTH) for x in range(WEST, EAST + 1)], TOP, CASING, (3, 6))
    wall([(EAST, z) for z in range(NORTH, SOUTH + 1)], TOP, CASING, (7, 7))
    # (over the meters one sees through into the hall)
    wall([(x, NORTH) for x in range(WEST, EAST + 1)], TOP, CASING, (5, 6))
    for x in range(WEST, EAST + 1):
        for z in range(NORTH, SOUTH + 1):
            edge = x == EAST or z in (NORTH, SOUTH)
            if not edge:
                put(x, 0, z, WALK if z in (11, 12, 24, 25) or x in (26, 27, 34) else DARK)
            put(x, TOP + 1, z, STONE if edge or x == WEST else 'create:framed_glass' if z in (17, 18, 19) and x % 5 != 3 else IRON if x % 5 == 3 else CASING)
    for z in range(NORTH + 1, z0):
        for y in range(1, TOP + 1):
            put(WEST - 1, y, z, CASING if y < TOP else IRON)
        put(WEST - 1, 0, z, STONE), put(WEST - 1, TOP + 1, z, STONE)
    for z in range(z1 + 1, SOUTH + 1):
        for y in range(1, TOP + 1):
            put(WEST - 1, y, z, CASING if y < TOP else IRON)
        put(WEST - 1, 0, z, STONE), put(WEST - 1, TOP + 1, z, STONE)
    for y in range(TOP + 2):
        put(WEST - 1, y, NORTH, IRON if 0 < y <= TOP else STONE)

    # ---- the control room
    front, high = 1, 6
    wall([(x, front) for x in range(WEST, EAST - 1)], high, CASING, (2, 4))
    wall([(WEST - 1, z) for z in range(front, NORTH)], high, CASING, None)
    wall([(EAST - 1, z) for z in range(front, NORTH)], high, CASING, None)
    for x in range(WEST - 1, EAST):
        for z in range(front, NORTH):
            edge = x in (WEST - 1, EAST - 1) or z == front
            if not edge:
                put(x, 0, z, 'black_concrete' if (x + z) % 2 else 'white_concrete')
            put(x, high + 1, z, STONE if edge else CASING)
    # ---- the store beside it, for fuel and what one takes along
    for x in range(WEST - 1):
        for z in range(4, z0):
            edge = x == 0 or z == 4
            for y in range(1, high):
                if edge:
                    put(x, y, z, IRON if y == high - 1 or (x, z) in ((0, 4), (0, z0 - 1)) else WINDOW if z == 4 and y in (2, 3) and x % 4 in (1, 2, 3) else CASING)
            put(x, 0, z, STONE if edge else WALK)
            put(x, high, z, STONE if edge else CASING)
    for x in (7, 8, 9):
        s.set(x, 1, 5, 'barrel', facing='up', open=False)
    for y in (1, 2):
        s.set(WEST - 1, y, 6, 'air')
    s.door(WEST - 1, 1, 6, 'west', 'dark_oak_door')
    s.gear('store lamp', 'incandescent_lamp', (6, high - 1, 8), facing='down', bulb='120v_60w')
    s.pair('lamp 4', 'store lamp')
    sign(s, (3, 3, z0 - 1), 'REACTOR', 'Geiger counter', 'in hand, please')
    # the way in, and on into the hall
    for y in (1, 2):
        s.set(23, y, front, 'air'), s.set(13, y, NORTH, 'air')
    s.door(23, 1, front, 'south', 'dark_oak_door')
    s.door(13, 1, NORTH, 'south', 'dark_oak_door')
    for x in (16, 18, 22, 24):
        s.set(x, 1, 6, 'create:gray_seat', waterlogged=False)
    # how it is started, on the wall to the left of the meters
    for i, lines in enumerate((('1. FUEL', '45 assemblies', 'into the reactor'), ('2. METERS on.', 'FILL REACTOR on', 'until LEVEL is', '120 V, then off'),
                               ('3. PUMP A, B', 'and BOILER FEED', 'on. They stay on!'), ('4. RODS in the', 'middle. SCRAM', 'on: its lamp', 'lights'),
                               ('5. RODS forward', 'until RODS OUT is', '15 V, then back', 'to the middle'),
                               ('6. AUTO on. The', 'keeper does the', 'rest, in about', '15 minutes'), ('7. IF EVER RATE', 'goes over 60 V:', 'SCRAM off!'),
                               ('8. TO STOP', 'SCRAM off. But', 'leave pumps on:', 'it stays hot!'))):
        sign(s, (EAST - 2, 4 - i // 4, 3 + i % 4), *lines, facing='west')
    sign(s, (22, 3, 0), 'VOLTAIC', 'NUCLEAR POWER', 'STATION')
