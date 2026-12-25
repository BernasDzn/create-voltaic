"""Voltaic Works: a factory that a Voltaic-65 runs.

Seen from above, west to the left and north, where one comes in, on top:

    control room | switch room | power house and river
    -------------------------------------------------
    warehouse | press | mixer | crusher | refinery

Two belts run the length of the hall, level with the floor. The northern one brings packages from the warehouse to the
cell whose name is on them, the southern one takes home what comes out. One shaft under the floor drives every belt.
"""
from pcb import Board
from schematic import SHIPPED  # noqa: F401
from works import NETWORK, STEP, Works, item  # noqa: F401

F = 3                       # the layer one walks on; under it is room for wires
SUPPLY, RETURN = 19, 25     # the belts (z)
VAULT = (5, 7)              # the warehouse (x)
CELLS = (13, 21, 29, 37)    # the middles of the cells
EAST = 45                   # where the supply belt turns
IRON, DARK, STONE = 'create:industrial_iron_block', 'create:polished_cut_deepslate', 'create:cut_deepslate_bricks'
PANEL, GLASS, WINDOW = 'create:andesite_casing', 'create:framed_glass', 'create:industrial_iron_window'
LIGHT = 'ochre_froglight'

# the link port's channels: 1 to 4 switch the cells, 5 to 8 tell of them
SWITCH, BUSY = 1, 5
RESET = 16                  # closes tripped breakers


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
    s.fill(cx + 4, F - 2, z - 2, cx + 6, F - 1, z + 2, STONE)
    s.fill(cx + 5, F - 1, z - 1, cx + 5, F - 1, z + 1, 'water', level=0)
    s.set(cx + 3, F - 1, z, 'create:mechanical_pump', facing='west', waterlogged=False)
    s.cog((cx + 3, F, z), 'x')
    s.pipe((cx + 4, F - 1, z), ends=[(cx + 3, F - 1, z), (cx + 5, F - 1, z)])
    s.pipe((cx + 1, F + 1, SUPPLY + 2), (cx + 1, F - 1, SUPPLY + 2), (cx + 1, F - 1, z), (cx + 2, F - 1, z),
           ends=[(cx, F + 1, SUPPLY + 2), (cx + 3, F - 1, z)])
    panel(s, 'refinery', cx + 3, SWITCH + 3, 60, ohms=0.5)
    s.lay('refinery switch.load', 'electrodes.+', gauge='HEAVY')
    s.lay('electrodes.-', 'refinery tap.-', gauge='HEAVY')


def floor(s, x0, z0, x1, z1):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            s.set(x, 0, z, STONE)
            if (x, F, z) not in s.blocks and (x, F, z) not in {p for p, _ in s.named.values()}:
                s.set(x, F, z, DARK)


def goods(s):
    """The warehouse, the two belts and the shaft that drives them."""
    a, b = VAULT
    s.fill(a, F + 1, SUPPLY + 1, b, F + 3, SUPPLY + 7, 'create:item_vault', axis='z', large=True)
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
    s.shaft((b + 1, F, SUPPLY + 1), (b + 1, F, RETURN - 2))
    s.shaft((b + 3, F, RETURN - 1), (EAST + 1, F, RETURN - 1))
    # its motor, with half the speed at the shaft
    s.cog((EAST + 1, F, RETURN - 1), 'x', large=True)


def conveyors(s):
    """The motor of the shaft under the floor, geared down by half."""
    x, z = EAST + 1, RETURN - 1
    s.cog((x, F + 1, z - 1), 'x')
    s.gear('conveyor motor', 'dc_motor', (x + 1, F + 1, z - 1), facing='west')


def testbench(s):
    """Creative power, for trying the hall by itself."""
    s.source('mains', (20, 1, 28), 120, redstone=False)
    for name in ('press', 'mixer', 'crusher', 'refinery'):
        pass


def machine(m):
    pass


def schematic(m):
    s = Works('factory', (50, 14, 30))
    for cell, cx in zip((press, mixer, crusher, refinery), CELLS):
        cell(s, cx)
    goods(s)
    conveyors(s)
    s.port['meter'] = (25, F + 1, 4)
    s.connect_links()
    floor(s, 3, 16, EAST + 3, 28)
    return s
