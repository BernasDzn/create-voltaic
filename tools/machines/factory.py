"""Voltaic Works: a factory that a Voltaic-65 runs.

Seen from above, west to the left and north, where one comes in, on top:

    control room | switch room | power house and river
    -------------------------------------------------
    warehouse | press | mixer | crusher | refinery

Two belts run the length of the hall, level with the floor. The northern one brings packages from the warehouse to the
cell whose name is on them, the southern one takes home what comes out. One shaft under the floor drives every belt.
"""
import voltaic65
from voltaic65 import KEYS, NET, PORT, SCREEN, clock, join, lamps_data, lamps_high, lamps_low, memory, plaque, processor, regulators  # noqa: F401
from works import NETWORK, Works, item

F = 3                       # the layer one walks on; under it is room for wires
SUPPLY, RETURN = 19, 25     # the belts (z)
VAULT = (5, 7)              # the warehouse (x)
COUNTER = 10
CELLS = (13, 21, 29, 37)    # the middles of the cells
EAST = 45                   # where the supply belt turns
IRON, DARK, STONE = 'create:industrial_iron_block', 'create:polished_cut_deepslate', 'create:cut_deepslate_bricks'
PANEL, GLASS, WINDOW = 'create:andesite_casing', 'create:framed_glass', 'create:industrial_iron_window'
STOCK = {'raw_iron': 5, 'raw_copper': 5, 'create:raw_zinc': 4, 'charcoal': 4}     # stacks that are there from the start
LIGHT, WALK = 'ochre_froglight', 'create:polished_cut_andesite'

# the link port's channels: 1 to 4 switch the cells, 5 to 8 tell of them
SWITCH, BUSY = 1, 5
STATION = 4                 # its number on a cable
LAMPS, FIELD = 9, 10        # the lamps of the hall; how much field the steam dynamo gets
RESET = 16                  # closes tripped breakers
# the lines of the meter port after the cells' amperes
HOUSE_V, HYDRO_A, BATTERY_A, CHARGE, STEAM_V, STEAM_A, STEAM_RPM, LOW_V, LOW_A = 5, 6, 7, 8, 9, 10, 11, 12, 13


def panel(s, name, x, channel, amps, ohms=5, z=SUPPLY + 1):
    """A cell's switchgear on its own piece of wall: the breaker, under it the switch that a link throws, and beside that the
    resistor bank that lets motors start gently, on the same link: the stronger the signal, the less of it is in the way."""
    s.fill(x, F + 1, z + 1, x + 2, F + 3, z + 1, PANEL)
    s.gear(f'{name} breaker', 'circuit_breaker', (x, F + 2, z), {'VoltaicSettings': {'Rating': float(amps)}}, face='wall', facing='north', open=False, tripped=False)
    s.gear(f'{name} switch', 'solenoid_switch', (x, F + 1, z), face='wall', facing='north', powered=False)
    s.link((x + 1, F + 1, z), channel, hears=True)
    s.link((x + 1, F + 2, z), RESET, hears=True)
    s.gear(f'{name} starter', 'resistor_bank', (x + 2, F + 1, z), {'Setting': float(ohms)}, facing='north', hot=False)
    s.shows((x, F + 3, z), channel, 'voltaic:current', facing='up')
    s.lay(f'{name} breaker.load', f'{name} switch.line', gauge='MEDIUM')
    s.post(f'{name} tap', (x + 1, F - 2, z + 1))
    s.lay(f'{name} tap.+', f'{name} breaker.line', gauge='MEDIUM')


def press(s, cx):
    s.funnel((cx, F + 1, SUPPLY), 'north', address='PRESS')
    s.packager((cx, F + 1, SUPPLY + 1), 'south')
    s.store((cx, F + 1, SUPPLY + 2), 'south')
    s.busy((cx - 1, F + 1, SUPPLY + 2), 'east', BUSY, (cx - 2, F + 1, SUPPLY + 2))
    s.funnel((cx, F + 1, SUPPLY + 3), 'south', shape='retracted')
    s.belt((cx, F, SUPPLY + 3), (cx, F, RETURN - 1))
    s.set(cx, F + 2, SUPPLY + 4, 'create:mechanical_press', facing='east')
    s.set(cx + 1, F + 1, SUPPLY + 4, PANEL)
    s.gear('press motor', 'dc_motor', (cx + 1, F + 2, SUPPLY + 4), facing='west')
    panel(s, 'press', cx + 3, SWITCH, 40)
    s.lay('press switch.load', 'press starter.line', gauge='MEDIUM')
    s.lay('press starter.load', 'press motor.a+', gauge='MEDIUM')
    s.lay('press switch.load', 'press motor.f+')
    s.lay('press motor.f-', 'press motor.a-')
    s.lay('press motor.a-', 'press tap.-', gauge='MEDIUM')


def mixer(s, cx):
    s.funnel((cx, F + 1, SUPPLY), 'north', address='MIXER')
    s.packager((cx, F + 1, SUPPLY + 1), 'south')
    s.set(cx, F + 1, SUPPLY + 2, 'create:basin', facing='south')
    s.busy((cx - 1, F + 1, SUPPLY + 2), 'east', BUSY + 1, (cx - 2, F + 1, SUPPLY + 2))
    s.gear('heater', 'electric_heater', (cx, F, SUPPLY + 2), facing='south')
    s.set(cx, F + 3, SUPPLY + 2, 'create:mechanical_mixer')
    s.set(cx + 1, F + 1, SUPPLY + 2, PANEL)
    s.gear('mixer motor', 'dc_motor', (cx + 1, F + 2, SUPPLY + 2), facing='up')
    s.cog((cx + 1, F + 3, SUPPLY + 2), 'y')
    s.belt((cx, F, SUPPLY + 3), (cx, F, RETURN - 1))
    panel(s, 'mixer', cx + 3, SWITCH + 1, 60)
    s.lay('mixer switch.load', 'mixer starter.line', gauge='MEDIUM')
    s.lay('mixer starter.load', 'mixer motor.a+', gauge='MEDIUM')
    s.lay('mixer switch.load', 'mixer motor.f+')
    s.lay('mixer switch.load', 'heater.+', gauge='MEDIUM')
    s.lay('mixer motor.f-', 'mixer motor.a-')
    s.lay('mixer motor.a-', 'heater.-', 'mixer tap.-', gauge='MEDIUM')


def crusher(s, cx):
    """A wheel to a motor: turned over by its armature's wires, the second one goes the other way."""
    s.funnel((cx, F + 1, SUPPLY), 'north', address='CRUSHER')
    s.packager((cx, F + 1, SUPPLY + 1), 'up')
    s.store((cx, F + 2, SUPPLY + 1), 'up')
    s.fill(cx - 2, F + 1, SUPPLY + 1, cx - 1, F + 1, SUPPLY + 1, PANEL)
    s.busy((cx - 1, F + 2, SUPPLY + 1), 'east', BUSY + 2, (cx - 2, F + 2, SUPPLY + 1))
    s.set(cx, F + 2, SUPPLY + 2, 'create:andesite_funnel', facing='south', extracting=True, powered=False, waterlogged=False)
    s.belt((cx, F, SUPPLY + 2), (cx, F, RETURN - 1))
    panel(s, 'crusher', cx + 3, SWITCH + 2, 60, ohms=2.5)
    for side, name in ((-1, 'left'), (1, 'right')):
        s.set(cx + side, F + 1, SUPPLY + 2, 'create:crushing_wheel', axis='z')
        s.set(cx + side, F, SUPPLY + 2, 'air')
        s.gear(f'{name} motor', 'dc_motor', (cx + side, F + 1, SUPPLY + 3), facing='north')
        plus, minus = ('a+', 'a-') if side < 0 else ('a-', 'a+')
        s.lay('crusher starter.load', f'{name} motor.{plus}', gauge='MEDIUM')
        s.lay(f'{name} motor.{minus}', 'crusher tap.-', gauge='MEDIUM')
        s.lay('crusher switch.load', f'{name} motor.f+')
        s.lay(f'{name} motor.f-', 'crusher tap.-')
    s.lay('crusher switch.load', 'crusher starter.line', gauge='MEDIUM')


def refinery(s, cx):
    s.funnel((cx, F + 1, SUPPLY), 'north', address='REFINERY')
    s.packager((cx, F + 1, SUPPLY + 1), 'south')
    s.set(cx, F + 1, SUPPLY + 2, 'create:basin', facing='south')
    s.busy((cx - 1, F + 1, SUPPLY + 2), 'east', BUSY + 3, (cx - 2, F + 1, SUPPLY + 2))
    s.gear('electrodes', 'electrodes', (cx, F + 2, SUPPLY + 2), facing='north')
    s.belt((cx, F, SUPPLY + 3), (cx, F, RETURN - 1))
    # water, from a trough under the floor that fills itself, by a pump on the conveyors' shaft
    z = RETURN - 1
    s.trough((cx + 5, F - 1, z))
    s.set(cx + 3, F - 1, z, 'create:mechanical_pump', facing='west', waterlogged=False)
    s.cog((cx + 3, F, z), 'x')
    s.pipe((cx + 4, F - 1, z), ends=[(cx + 3, F - 1, z), (cx + 5, F - 1, z)])
    s.pipe((cx + 1, F + 1, SUPPLY + 2), (cx + 1, F - 1, SUPPLY + 2), (cx + 1, F - 1, z), (cx + 2, F - 1, z),
           ends=[(cx, F + 1, SUPPLY + 2), (cx + 3, F - 1, z)])
    panel(s, 'refinery', cx + 3, SWITCH + 3, 60, ohms=0.5)
    s.lay('refinery switch.load', 'electrodes.+', gauge='HEAVY')
    s.lay('electrodes.-', 'refinery tap.-', gauge='HEAVY')


def goods(s):
    """The warehouse, the two belts and the shaft that drives them."""
    a, b = VAULT
    s.fill(a, F + 1, SUPPLY + 1, b, F + 3, SUPPLY + 7, 'create:item_vault', axis='z', large=True)
    stacks = [name for name, n in STOCK.items() for _ in range(n)]
    s.set(a, F + 1, SUPPLY + 1, 'create:item_vault', {
        'id': 'create:item_vault', 'Uninitialized': True, 'Size': 1, 'Length': 1,
        'Inventory': {'Size': 20, 'Items': [{'Slot': i, **item(name, 64)} for i, name in enumerate(stacks)]},
    }, axis='z', large=True)
    # what one brings goes in by hand here, and what one asks the computer for comes to the counter
    s.set(a + 1, F + 2, SUPPLY, 'create:andesite_funnel', facing='north', extracting=False, powered=False, waterlogged=False)
    s.funnel((COUNTER, F + 1, SUPPLY), 'north', address='COUNTER')
    s.packager((COUNTER, F + 1, SUPPLY + 1), 'south')
    s.store((COUNTER, F + 1, SUPPLY + 2))
    s.set(b + 1, F + 1, SUPPLY + 1, 'create:packager', facing='east', linked=True, powered=False)
    s.set(b + 1, F + 2, SUPPLY + 1, 'create:stock_link', {'id': 'create:packager_link', 'Freq': NETWORK}, face='floor', facing='north', powered=False,
          waterlogged=False)
    s.funnel((b + 1, F + 1, SUPPLY), 'north', shape='pushing')
    s.funnel((b + 1, F + 1, RETURN), 'east', shape='retracted', brass=True)
    half = 26
    s.belt((b + 1, F, SUPPLY), (half - 1, F, SUPPLY))
    s.belt((half, F, SUPPLY), (EAST - 1, F, SUPPLY))
    s.belt((EAST, F, SUPPLY), (EAST, F, RETURN - 1))
    s.belt((EAST, F, RETURN), (half, F, RETURN))
    s.belt((half - 1, F, RETURN), (b + 1, F, RETURN))
    for z in (SUPPLY - 1, RETURN + 1):
        s.set(half - 1, F, z, 'create:encased_chain_drive', axis='z', part='start', axis_along_first=True)
        s.set(half, F, z, 'create:encased_chain_drive', axis='z', part='end', axis_along_first=True)
    # (the gears turn the shaft's motion round for the two long belts, one each way, the first of them for both)
    for x in (b + 1, b + 2):
        s.set(x, F, RETURN - 1, 'create:gearbox', axis='y')
    s.shaft((b + 1, F, SUPPLY + 1), (b + 1, F, RETURN - 2), cased=True)
    s.shaft((b + 3, F, RETURN - 1), (EAST + 1, F, RETURN - 1), cased=True)
    # its motor, with half the speed at the shaft
    s.cog((EAST + 1, F, RETURN - 1), 'x', large=True)


def conveyors(s):
    """The motor of the shaft under the floor, geared down by half."""
    x, z = EAST + 1, RETURN - 1
    s.cog((x, F + 1, z - 1), 'x')
    s.gear('conveyor motor', 'dc_motor', (x + 1, F + 1, z - 1), facing='west')


WHEEL = 65                  # the axle of the water wheels (x), over the river
BOARDS = 10                 # where the switchboards hang (z), their wall behind them


def board(s, x0, x1):
    """A piece of the switchboards' wall."""
    s.fill(x0, F + 1, BOARDS + 1, x1, F + 4, BOARDS + 1, PANEL)


def breaker(s, name, x, amps, meter=None, reads='voltaic:current'):
    s.gear(name, 'circuit_breaker', (x, F + 2, BOARDS), {'VoltaicSettings': {'Rating': float(amps)}}, face='wall', facing='north', open=False, tripped=False)
    if meter:
        s.shows((x, F + 3, BOARDS), meter, reads, facing='up')


def voltmeter(s, name, x, meter):
    s.gear(name, 'voltmeter', (x, F + 2, BOARDS), face='wall', facing='north')
    s.shows((x, F + 3, BOARDS), meter, 'voltaic:voltage', facing='up')


def river(s):
    """Six wheels in a mill race: water runs down a wall behind them, out of a flume above."""
    x, y = WHEEL, F + 3
    z0, z1 = 9, 21
    s.fill(x - 3, 0, z0, x + 3, F - 1, z1, STONE)
    s.fill(x - 3, F, z0, x + 3, F, z1, STONE)
    s.fill(x - 2, F, z0 + 1, x + 2, F, z1 - 1, 'water', level=0)
    s.fill(x + 3, F + 1, z0, x + 3, y + 3, z1, STONE)
    s.fill(x + 1, y + 3, z0, x + 2, y + 3, z1, STONE)
    s.fill(x + 2, y + 3, z0 + 1, x + 2, y + 3, z1 - 1, 'water', level=0)
    s.fill(x + 2, F + 1, z0 + 1, x + 2, y + 2, z1 - 1, 'water', level=8)
    for z in (12, 13, 14, 16, 17, 18):
        s.set(x, y, z, 'create:large_water_wheel', axis='z', extension=(x, y, z - 1) in s.blocks and s.blocks[x, y, z - 1][0].endswith('wheel'))
    s.shaft((x, y, 11), (x, y, 19))
    # down to the floor
    for i, part in enumerate(('start', 'middle', 'end')):
        s.set(x, F + 1 + i, 10, 'create:encased_chain_drive', axis='z', part=part, axis_along_first=False)


def hydro(s):
    """The dynamo of the house, 120 V, and a slow one whose field the first one feeds: that gives the computer its volts."""
    y = F + 1
    s.shaft((WHEEL, y, 9), (WHEEL, y, 6))
    for name, z, rpm in (('hydro dynamo', 8, 128), ('low dynamo', 5, 12)):
        s.set(WHEEL, y, z, 'create:rotation_speed_controller', {'id': 'create:rotation_speed_controller', 'ScrollValue': rpm}, axis='z')
        s.cog((WHEEL, y + 1, z), 'x', large=True)
        s.shaft((WHEEL - 3, y + 1, z), (WHEEL - 1, y + 1, z))
        s.set(WHEEL - 4, y, z, IRON)
        s.gear(name, 'dynamo', (WHEEL - 4, y + 1, z), {'VoltaicSettings': {'Rheostat': 1.2}} if z == 8 else None, facing='east')
    # it joins the others once it has built up its voltage; the resistor keeps the current within what the wheels can turn
    board(s, 46, 52)
    s.gear('charger', 'resistor_bank', (60, F + 1, BOARDS), {'Setting': 0.8}, facing='north', hot=False)
    x = 51
    s.gear('hydro contactor', 'contactor', (x, F + 1, BOARDS), face='wall', facing='north')
    breaker(s, 'hydro breaker', x, 40, HYDRO_A)
    s.post('hydro', (56, 1, 7))
    s.lay('hydro dynamo.a+', 'hydro.+', 'charger.line', gauge='MEDIUM')
    s.lay('charger.load', 'hydro contactor.line', gauge='MEDIUM')
    s.lay('hydro dynamo.a-', 'hydro.-', 'house east.-', gauge='MEDIUM')
    s.lay('charger.line', 'hydro contactor.+')
    s.lay('hydro contactor.-', 'house east.-')
    s.lay('hydro contactor.load', 'hydro breaker.line', gauge='MEDIUM')
    s.lay('hydro breaker.load', 'house east.+', gauge='MEDIUM')
    s.pair('low dynamo.f*', 'hydro')
    s.shows((WHEEL - 4, y + 2, 5), LOW_V, 'voltaic:voltage', facing='up')
    s.shows((WHEEL - 4, y + 1, 4), LOW_A, 'voltaic:current', facing='north')


def house(s):
    """What always runs: the batteries' board, and the feeders of the belts and the lamps."""
    board(s, 37, 45)
    s.post('house east', (50, 1, 12))
    s.post('house', (40, 1, 12))
    s.post('house west', (29, 1, 14))
    s.pair('house east', 'house', 'house west', 'press tap', gauge='HEAVY')
    for i in range(4):
        s.gear(f'battery {i}', 'lead_acid_battery', (38 + i, F + 1, 8), facing='east')
    breaker(s, 'battery breaker', 40, 100, BATTERY_A)
    s.lay('battery 2.+', 'battery breaker.line', gauge='HEAVY')
    s.lay('battery breaker.load', 'house.+', gauge='HEAVY')
    s.lay('battery 2.-', 'house.-', gauge='HEAVY')
    s.shows((37, F + 1, 8), CHARGE, 'voltaic:battery_charge', facing='west', Mode=0)
    voltmeter(s, 'house volts', 42, HOUSE_V)
    s.pair('house volts', 'house')
    s.link((39, F + 2, BOARDS), RESET, hears=True)
    # the belts, whose motor starts by itself: once it turns, the contactor pulls in, and a powered neighbour has no ohms left
    breaker(s, 'belt breaker', 49, 40)
    s.gear('belt contactor', 'contactor', (47, F + 1, BOARDS), face='wall', facing='north')
    s.link((50, F + 2, BOARDS), RESET, hears=True)
    s.gear('ballast', 'resistor_bank', (48, F + 1, BOARDS), {'Setting': 2.0}, facing='north', hot=False)
    s.post('belts', (48, 1, 20))
    s.lay('house east.+', 'belt breaker.line', gauge='MEDIUM')
    s.lay('belt breaker.load', 'ballast.line', gauge='MEDIUM')
    s.lay('ballast.load', 'belts.+', 'conveyor motor.a+', gauge='MEDIUM')
    s.lay('ballast.line', 'conveyor motor.f+')
    s.lay('house east.-', 'belts.-', 'conveyor motor.a-', gauge='MEDIUM')
    s.lay('conveyor motor.f-', 'conveyor motor.a-')
    s.lay('ballast.load', 'belt contactor.+')
    s.lay('belt contactor.-', 'house.-')


def lamps(s):
    """The hall's lamps, two rows under the roof, which the computer switches."""
    x = 44
    breaker(s, 'lamp breaker', x, 15)
    s.gear('lamp switch', 'solenoid_switch', (x, F + 1, BOARDS), face='wall', facing='north', powered=False)
    s.link((x + 1, F + 1, BOARDS), LAMPS, hears=True)
    s.link((x + 1, F + 2, BOARDS), RESET, hears=True)
    s.post('lamps', (x + 2, TOP, BOARDS), facing='down')
    s.lay('house.+', 'lamp breaker.line')
    s.lay('lamp breaker.load', 'lamp switch.line')
    s.lay('lamp switch.load', 'lamps.+')
    s.lay('house.-', 'lamps.-')
    for z in (18, 26):
        row = [f'lamp {x} {z}' for x in range(41, 10, -6)]
        for name in row:
            _, x, z = name.split()
            s.gear(name, 'incandescent_lamp', (int(x), TOP, int(z)), facing='down', bulb='120v_60w')
        s.pair('lamps', *row)


def steam(s):
    """A boiler that burns what is ordered for BOILER, one engine, and the big dynamo, whose field the computer sets."""
    bx, bz = 52, 21
    for x in (bx, bx + 1):
        for z in (bz, bz + 1):
            s.fill(x, F + 2, z, x, F + 4, z, 'create:fluid_tank', bottom=False, top=False, shape='plain')
            s.set(x, F + 1, z, IRON)
    s.set(bx, F + 1, bz + 1, 'create:blaze_burner', facing='west', blaze='smouldering')
    s.set(bx + 2, F + 3, bz, 'create:steam_engine', face='wall', facing='east', waterlogged=False)
    ex, dz = bx + 4, 15
    s.set(ex, F + 3, bz, 'create:powered_shaft', axis='z', waterlogged=False)
    s.shaft((ex, F + 3, bz - 1), axis='z')
    s.cog((ex, F + 3, bz - 2), 'z', large=True)
    s.cog((ex + 1, F + 2, bz - 2), 'z')
    s.shaft((ex + 1, F + 2, dz + 3), axis='z')
    s.set(ex + 1, F + 2, dz + 2, 'create:speedometer', facing='up', axis_along_first=False)
    s.shows((ex + 2, F + 2, dz + 2), STEAM_RPM, 'create:kinetic_speed', facing='east')
    for x in range(-1, 2):
        for y in range(-1, 2):
            for z in range(2):
                if x or y or z:
                    s.set(ex + 1 - x, F + 2 + y, dz + 1 - z, 'voltaic:machine_frame', facing='south', ox=x + 1, oy=y + 1, oz=z)
    s.gear('steam dynamo', 'station_dynamo', (ex + 1, F + 2, dz + 1), facing='south')
    # its coal: from the belt to a depot, from there by an arm
    s.funnel((EAST, F + 1, SUPPLY + 2), 'west', address='BOILER')
    s.packager((EAST + 1, F + 1, SUPPLY + 2), 'east')
    s.set(EAST + 2, F + 1, SUPPLY + 2, 'create:depot', waterlogged=False)
    z = RETURN - 1
    s.shaft((EAST + 2, F, z), (EAST + 3, F, z))
    s.set(EAST + 4, F, z, 'create:gearbox', axis='z')
    s.cog((EAST + 4, F + 1, z), 'y')
    arm = (EAST + 5, F + 1, z)

    def point(kind, mode, pos):
        return {'Type': kind, 'Pos': {'X': pos[0] - arm[0], 'Y': pos[1] - arm[1], 'Z': pos[2] - arm[2]}, 'Mode': mode}
    s.set(*arm, 'create:mechanical_arm', {
        'id': 'create:mechanical_arm', 'InteractionPoints': [point('create:depot', 'TAKE', (EAST + 2, F + 1, SUPPLY + 2)),
                                                             point('create:blaze_burner', 'DEPOSIT', (bx, F + 1, bz + 1))],
    }, ceiling=False)
    # its water
    s.trough((EAST + 1, F - 1, z))
    s.pipe((EAST + 2, F - 1, z), ends=[(EAST + 1, F - 1, z), (EAST + 3, F - 1, z)])
    s.set(EAST + 3, F - 1, z, 'create:mechanical_pump', facing='east', waterlogged=False)
    s.cog((EAST + 3, F, z), 'x')
    s.pipe((EAST + 4, F - 1, z), (bx - 1, F - 1, z), (bx - 1, F - 1, bz), (bx - 1, F + 2, bz), ends=[(EAST + 3, F - 1, z), (bx, F + 2, bz)])
    # its switchboard
    board(s, 53, 60)
    breaker(s, 'works breaker', 58, 100, STEAM_A)
    breaker(s, 'refinery feeder', 56, 60)
    s.link((57, F + 2, BOARDS), RESET, hears=True)
    voltmeter(s, 'steam volts', 55, STEAM_V)
    s.gear('exciter', 'resistor_bank', (53, F + 1, BOARDS), {'Setting': 100.0}, facing='north', hot=False)
    s.link((54, F + 1, BOARDS), FIELD, hears=True)
    s.post('steam', (57, 1, 12))
    s.post('works east', (48, 1, 18))
    s.post('refinery east', (49, 1, 17))
    s.lay('steam dynamo.a+', 'steam.+', 'works breaker.line', gauge='HEAVY')
    s.lay('works breaker.line', 'refinery feeder.line', gauge='HEAVY')
    s.lay('steam dynamo.a-', 'steam.-', 'works east.-', 'crusher tap.-', 'mixer tap.-', gauge='HEAVY')
    s.lay('works breaker.load', 'works east.+', 'crusher tap.+', 'mixer tap.+', gauge='HEAVY')
    s.lay('refinery feeder.load', 'refinery east.+', 'refinery tap.+', gauge='HEAVY')
    s.lay('steam.-', 'refinery east.-', 'refinery tap.-', gauge='HEAVY')
    s.pair('steam volts', 'steam')
    s.lay('house east.+', 'exciter.line')
    s.lay('exciter.load', 'steam dynamo.f+')
    s.lay('steam dynamo.f-', 'steam.-', 'house east.-')


# ---- the computer ----
#
# Five cabinets along the north wall, each three cards wide and two high, their backs all backplane. The bus runs under a glass
# floor to the desk and up to the screen, over the windows through which one looks at the cells.

BAYS = (16, 20, 24, 28, 32)     # the middles of the cabinets
CARDS = 6                       # where the cards hang (z), the backplanes behind them
TRUNK = 8                       # the bus under the floor
DESK, FRONT = 12, 16            # the keyboard, and the wall with the screen (z)


def program():
    return voltaic65.program('FACTORY')


def slot(bay, column, row):
    """A cabinet's place for a card: column 0 to 2 from the left, row 0 the upper one."""
    return bay + column - 1, F + 3 - row, CARDS


def plate(s, title, under, pos, facing):
    s.board(f'{title} plate {pos}', plaque((6 if under else 7, 2.4, title), *([(10, 1.4, under)] if under else [])), pos, facing=facing, cover='brass')


def on_bus(s, name, pos, wires, first=0):
    """What is plugged into the bus at `pos` and is no board: its wires get numbers from `first` on."""
    known = s.named.get(name, (pos, {}))[1]
    s.named[name] = pos, {**{w: (i + first, (0.5, 0.5, 0.5)) for i, w in enumerate(wires)}, **known}


def cabinet(s, bay, title, under='', ports=False):
    for x in range(bay - 2, bay + 3):
        post = abs(x - bay) == 2
        for y in range(F + 1, F + 6):
            niche = y in (F + 2, F + 3) and not post
            if not niche:
                s.set(x, y, CARDS, IRON if post else PANEL)
            s.set(x, y, CARDS - 1, 'voltaic:backplane' if niche and not ports else 'voltaic:bus_duct' if niche and y == F + 2
                  else LIGHT if y == F + 1 and abs(x - bay) == 1 else IRON)
        if not post:
            s.set(x, F + 5, CARDS, WINDOW)
            s.set(x, F + 5, CARDS - 1, LIGHT)
    s.set(bay, F + 1, CARDS, WINDOW)
    plate(s, title, under, (bay, F + 4, CARDS + 1), 'south')


def bus(s):
    ducts = [(x, F - 1, TRUNK) for x in range(BAYS[0], BAYS[-1] + 1)]
    for x in BAYS:
        ducts += [(x, F - 1, z) for z in (CARDS - 1, CARDS, CARDS + 1)] + [(x, F, CARDS - 1), (x, F + 1, CARDS - 1)]
    x = BAYS[2]
    ducts += [(x, F - 1, z) for z in range(TRUNK + 1, DESK + 1)] + [(x, F, DESK), (x, F + 1, DESK)]
    ducts += [(x + 1, F - 1, DESK)] + [(x + 2, F - 1, z) for z in range(DESK, FRONT + 1)] + [(x + 2, y, FRONT) for y in range(F, F + 5)]
    for x, y, z in ducts:
        s.set(x, y, z, 'voltaic:bus_duct')
        if y == F - 1 and CARDS < z < FRONT:
            s.set(x, y - 1, z, 'sea_lantern')
            if (x, F, z) not in ducts:
                s.set(x, F, z, GLASS)


def computer(s, m):
    power, brain, store, free, ports = BAYS
    cabinet(s, power, 'POWER', '5 VOLTS')
    cabinet(s, brain, 'PROCESSOR', 'VT65C02')
    cabinet(s, store, 'MEMORY', '32 + 24 KB')
    cabinet(s, free, 'FREE SLOTS')
    cabinet(s, ports, 'FACTORY', 'PORTS', ports=True)
    for name, *at in (('raw left', power, 0, 0), ('raw right', power, 2, 0), ('high', brain, 0, 0), ('low', brain, 1, 0), ('data', brain, 2, 0),
                      ('clock', brain, 0, 1), ('processor', brain, 1, 1), ('memory', store, 0, 0), ('program', store, 2, 0)):
        s.board(name, m.text(name), slot(*at), facing='south', controls=m.controls[name])
    for column, (name, nbt) in enumerate((('meter', None), ('link', {'Filter': item(s.family), 'FilterAmount': 64, 'UpTo': True}), ('stock', {'Freq': NETWORK}))):
        s.port[name] = slot(ports, column, 1)
        s.set(*s.port[name], f'voltaic:{name}_port', {'id': f'voltaic:{name}_port', **nbt} if nbt else None, facing='south')
        s.named[name] = s.port[name], {w: (i, (0.5, 0.5, 0.5)) for i, w in enumerate(PORT)}
        plate(s, {'meter': 'METERS', 'link': 'LINKS', 'stock': 'STOCK'}[name], '', slot(ports, column, 0), 'south')
    # the way to other computers: a cable from its port goes out through the wall, to two insulators beside the steps
    s.gear('net', 'network_port', slot(free, 1, 1), {'Station': STATION}, facing='south')
    on_bus(s, 'net', slot(free, 1, 1), NET, 2)
    plate(s, 'CABLE', f'STATION {STATION}', slot(free, 1, 0), 'south')
    s.post('cable', (free, F + 2, NORTH_WALL - 1), facing='north')
    s.lay('net.line_a', 'cable.+')
    s.lay('net.line_b', 'cable.-')
    plate(s, 'CABLE', '', (free, F + 3, NORTH_WALL - 1), 'north')
    bus(s)
    # its volts come from the slow dynamo, through a switch, to the two cards that make five of them
    s.gear('main', 'knife_switch', slot(power, 1, 0), face='wall', facing='south', open=False)
    s.post('raw', slot(power, 1, 1))
    for i, x in enumerate((50, 34)):
        s.post(f'low {i}', (x, 1, 6))
    s.lay('low dynamo.a+', 'low 0.+', 'low 1.+', 'raw.+', 'main.line', gauge='HEAVY')
    s.lay('low dynamo.a-', 'low 0.-', 'low 1.-', 'raw.-', gauge='HEAVY')
    s.lay('main.load', 'raw left.RAW', gauge='MEDIUM')      # (the other one has it from the backplane, like all that they have in common)
    s.lay('raw.-', 'raw left.GND', gauge='MEDIUM')
    # the desk and the screen
    x = BAYS[2]
    for i in range(-2, 3):
        if i:
            s.set(x + i, F + 1, DESK, PANEL)
    s.device('keys', 'voltaic:keyboard', (x, F + 2, DESK), terminals={w: i for i, w in enumerate(KEYS)}, facing='north')
    s.set(x, F + 1, DESK - 1, 'create:red_seat', waterlogged=False)
    x0, x1, y0, y1 = x - 2, x + 1, F + 4, F + 6
    for i in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            s.set(i, y, FRONT, 'voltaic:led_screen', facing='north', top=y == y1, bottom=y == y0, left=i == x1, right=i == x0)
    s.named['screen'] = (x, y0, FRONT), {w: (i, (0.5, 0.5, 0.5)) for i, w in enumerate(SCREEN)}


# ---- the building ----

WEST_WALL, EAST_WALL, NORTH_WALL, SOUTH_WALL = 2, 62, 3, 28
DOOR = 5
TOP = F + 7                     # of the walls


def shell(s):
    """Walls with a post at every sixth block and windows between them, a roof with skylights, and rooms to the north."""
    taken = set(s.blocks) | {p for p, _ in s.named.values()}

    def put(x, y, z, block, **props):
        if (x, y, z) not in taken:
            s.set(x, y, z, block, **props)

    def wall(cells, posts, glass=(F + 3, F + 5), solid=PANEL):
        for i, (x, z) in enumerate(cells):
            post = i % 6 == posts or i in (0, len(cells) - 1)
            for y in range(F + 1, TOP + 1):
                put(x, y, z, IRON if post or y == TOP else WINDOW if glass and glass[0] <= y <= glass[1] and 0 < (i - posts) % 6 < 6 and (i - posts) % 6 in (2, 3, 4)
                    else solid)
            for y in range(F + 1):
                put(x, y, z, STONE)

    north = [(x, NORTH_WALL) for x in range(WEST_WALL, EAST_WALL + 1)]
    south = [(x, SOUTH_WALL) for x in range(WEST_WALL, EAST_WALL + 1)]
    west = [(WEST_WALL, z) for z in range(NORTH_WALL, SOUTH_WALL + 1)]
    east = [(EAST_WALL, z) for z in range(NORTH_WALL, SOUTH_WALL + 1)]
    # the way in, in the middle of its bay, with steps up to it
    for x in range(DOOR - 1, DOOR + 2):
        for y in range(F + 1, F + 6):
            if y < F + 4:
                taken.add((x, y, NORTH_WALL))
            else:
                put(x, y, NORTH_WALL, PANEL)
                taken.add((x, y, NORTH_WALL))
        for z in range(3):
            s.set(x, z + 1, z, 'create:cut_deepslate_brick_stairs', facing='south', half='bottom', shape='straight', waterlogged=False)
            if z:
                s.fill(x, 0, z, x, z, z, STONE)
            else:
                s.set(x, 0, z, STONE)
    for cells in (north, south, west, east):
        wall(cells, 0)
    # between the rooms and the cells: windows under the screen, a way through from the lobby and from the switch room
    for x in range(6, 9):
        for y in range(F + 1, F + 4):
            taken.add((x, y, FRONT))
            taken.add((x + 37, y, FRONT))
    for x in range(WEST_WALL + 1, 47):
        for y in range(F + 1, TOP + 1):
            view = 14 < x < 34 and y in (F + 2, F + 3)
            put(x, y, FRONT, GLASS if view else IRON if y == TOP or x in (5, 9, 12, 36, 42, 46) else PANEL)
    # between lobby, control room and switch room
    for x in (12, 36):
        for z in range(NORTH_WALL + 1, FRONT):
            for y in range(F + 1, TOP + 1):
                if not (z in (12, 13, 14) and y < F + 4):
                    put(x, y, z, IRON if y == TOP or z in (11, 15) else PANEL)
    # floor and roof
    for x in range(WEST_WALL, EAST_WALL + 1):
        for z in range(NORTH_WALL, SOUTH_WALL + 1):
            put(x, 0, z, STONE)
            walk = z in (17, 18, 26, 27) or z < FRONT and x < 36
            edge = x in (WEST_WALL, EAST_WALL) or z in (NORTH_WALL, SOUTH_WALL)
            if not edge:
                put(x, F, z, WALK if walk else DARK)
            sky = not edge and x % 6 not in (2,) and (z in (21, 22, 23) or z in (10, 11, 12) and 12 < x < 36)
            put(x, TOP + 1, z, GLASS if sky else LIGHT if not edge and x % 6 == 5 and (z in (6, 14) or x > 47 and z in (18, 26)) else STONE)
    for x in range(WEST_WALL, EAST_WALL + 1):
        for z in range(NORTH_WALL, SOUTH_WALL + 1):
            if x in (WEST_WALL, EAST_WALL) or z in (NORTH_WALL, SOUTH_WALL):
                put(x, TOP + 2, z, 'create:cut_deepslate_brick_slab', type='bottom', waterlogged=False)
    # what the wheels drive stands on a terrace with a rail round it
    x0, x1, z0, z1 = EAST_WALL + 1, WHEEL + 3, 3, 8
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(F + 1):
                put(x, y, z, STONE)
            if x == x1 or z == z0:
                put(x, F + 1, z, 'iron_bars', north=x == x1 and z > z0, south=x == x1, east=z == z0 and x < x1, west=z == z0, waterlogged=False)
    # the chimney, over the boiler
    cx, cz = 52, 21
    for x in range(cx - 1, cx + 3):
        for z in range(cz - 1, cz + 3):
            ring = x in (cx - 1, cx + 2) or z in (cz - 1, cz + 2)
            for y in range(TOP + 1, TOP + 8):
                if ring:
                    s.set(x, y, z, 'bricks')
                elif y == TOP + 6:
                    s.set(x, y, z, 'campfire', facing='north', lit=True, signal_fire=False, waterlogged=False)
                elif y == TOP + 5:
                    s.set(x, y, z, 'bricks')
                else:
                    s.blocks.pop((x, y, z), None)
    for x in (cx, cx + 1):
        for z in (cz, cz + 1):
            s.fill(x, F + 5, z, x, TOP, z, 'create:copper_casing')
    for name, x in zip(('PRESS', 'MIXER', 'CRUSHER', 'REFINERY'), CELLS):
        plate(s, name, '', (x, F + 5, FRONT + 1), 'south')
    s.board('name plate', plaque((5, 2.4, 'VOLTAIC'), (10, 2.4, 'WORKS')), (DOOR, F + 5, NORTH_WALL - 1), facing='north', cover='brass')
    for name, x in (('BATTERY', 40), ('HOUSE', 42), ('LAMPS', 44), ('BELTS', 49), ('RIVER', 51), ('STEAM', 55), ('REFINERY', 56), ('WORKS', 58)):
        plate(s, name, '', (x, F + 4, BOARDS), 'north')
    plate(s, 'WAREHOUSE', '', (5, F + 5, FRONT + 1), 'south')
    plate(s, 'COUNTER', '', (COUNTER, F + 5, FRONT + 1), 'south')


def machine(m):
    for name, drawing in (('raw left', 'regulators'), ('raw right', 'regulators'), ('clock', 'clock'), ('high', 'lamps_high'), ('low', 'lamps_low'),
                          ('data', 'lamps_data'), ('processor', 'processor'), ('memory', 'memory'), ('program', 'program')):
        m.board(name, drawing)
    m.controls['clock'] = {m.part('clock', 'T'): 0.8}
    m.bus(*m.boards, screen=SCREEN, keys=KEYS, meter=PORT, link=PORT, stock=PORT, net=NET)
    m.spare('raw left.RAW', 'raw right.RAW')


def schematic(m):
    s = Works('factory', (70, TOP + 9, 30))
    for cell, cx in zip((press, mixer, crusher, refinery), CELLS):
        cell(s, cx)
    goods(s)
    conveyors(s)
    river(s)
    house(s)
    lamps(s)
    hydro(s)
    steam(s)
    computer(s, m)
    s.connect_links()
    s.signs = {'battery breaker.load': ('+120V', 'up'), 'battery 2.-': ('0V', 'down'), 'works breaker.load': ('WORKS', 'up'),
               'refinery feeder.load': ('FEEDER', 'up')}
    s.beside = [('house volts', 'battery breaker'), ('steam volts', 'steam dynamo')]
    shell(s)
    join(s)

    # nobody touches it, and it goes to work with what is brought (a cannon prints the warehouse empty)
    hatch = f'{VAULT[0] + 1} {F + 2} {SUPPLY}'
    s.script += [f'give {hatch} minecraft:charcoal 64', f'give {hatch} minecraft:raw_iron 64']
    s.says('screen', 'VOLTAIC WORKS', 2400)
    s.says('screen', 'RAW IRON TO THE CRUSHER', 2400)
    s.says('screen', 'CRUSHED RAW IRON TO THE REFINERY', 3000)
    s.script.append(f'type {s.where("keys")} t')
    s.says('screen', 'CRUSHED RAW IRON TO THE COUNTER', 400)
    return s
