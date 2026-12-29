"""A television studio: a stage before a camera, the transmitter in the wall beside it with a monitor, and the mast on the roof.

It has no boards. The set that receives it is television.py, or any other.
"""
from works import Works

VOLTS = 120
MAST = 6


def shell(s, x0, z0, x1, z1, top, wall, trim, floor, roof):
    s.fill(x0, 0, z0, x1, 0, z1, floor)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            edge = (x in (x0, x1)) + (z in (z0, z1))
            if edge:
                s.fill(x, 0, z, x, 0, z, trim)
                s.fill(x, 1, z, x, top - 1, z, trim if edge == 2 else wall)
            s.set(x, top, z, trim if edge else roof)


def both(s, a, b, gauge='LIGHT', slack=1.0):
    """Both wires of a pair: a and b say `name.what`."""
    for k in 'ab':
        s.lay(f'{a}_{k}', f'{b}_{k}', gauge=gauge, slack=slack)


def aerial(s, x, y, z, high, facing):
    for k in range(high):
        s.set(x, y + k, z, 'voltaic:aerial_mast')
    s.gear('aerial', 'television_aerial', (x, y + high, z), facing=facing)


def schematic(m):
    s = Works('studio', (13, 6 + MAST + 2, 10))
    shell(s, 0, 1, 12, 9, 5, 'bricks', 'polished_deepslate', 'dark_oak_planks', 'smooth_stone')
    # the wall with the machines in it, and the space behind that
    s.fill(2, 1, 2, 2, 4, 8, 'create:andesite_casing')
    s.set(2, 2, 5, 'air')
    s.gear('sender', 'television_transmitter', (2, 2, 4), {'Channel': 1}, facing='east')
    s.gear('monitor', 'television_set', (2, 2, 6), {'Knobs': knobs(0, volume=0)}, facing='east', lit=False)
    s.source('ps', (1, 2, 2), VOLTS, hertz=60)
    s.set(1, 2, 0, 'lever', face='wall', facing='north', powered=False)
    s.pilot('pilot', (1, 3, 0), 'red', VOLTS)
    # the stage
    for z in range(2, 9):
        s.fill(11, 1, z, 11, 4, z, 'light_blue_concrete' if z % 3 else 'white_concrete')
        s.set(10, 1, z, 'spruce_slab', type='bottom', waterlogged=False)
    s.fill(11, 1, 2, 11, 1, 8, 'blue_concrete')
    for z in (4, 5, 6):
        s.set(9, 1, z, 'dark_oak_planks')
    s.set(9, 2, 6, 'flower_pot')
    s.set(9, 2, 4, 'bell', attachment='floor', facing='east', powered=False)
    s.set(10, 1, 2, 'jukebox', has_record=False)
    s.set(10, 1, 8, 'bookshelf')
    for z in (3, 5, 7):
        s.set(8, 4, z, 'sea_lantern')
    s.set(4, 4, 4, 'lantern', hanging=True, waterlogged=False)
    s.set(5, 1, 5, 'create:andesite_casing')
    s.gear('camera', 'television_camera', (5, 2, 5), {'Yaw': -90.0, 'Pitch': 0.0, 'Lens': 3}, facing='east')
    # the way in, and a window beside it
    s.door(5, 1, 1, 'south', 'dark_oak_door')
    for x in (7, 8, 9):
        for y in (2, 3):
            s.set(x, y, 1, 'glass_pane', east=True, west=True, north=False, south=False, waterlogged=False)
    aerial(s, 1, 6, 5, MAST, 'north')

    s.lay('ps.+', 'sender.mains_a', 'monitor.mains_a', 'camera.mains_a')
    s.lay('ps.-', 'sender.mains_b', 'monitor.mains_b', 'camera.mains_b')
    s.lay('ps.+', 'pilot.+'), s.lay('ps.-', 'pilot.-')
    both(s, 'camera.picture_out', 'sender.picture_in')
    both(s, 'sender.picture_in', 'monitor.picture_in')
    both(s, 'sender.aerial', 'aerial.aerial')

    s.use((1, 2, 0))
    s.wait(20)
    s.state('monitor', 'lit', True, 400)
    s.stands('monitor', 0.95, 1, 200)
    s.use((1, 2, 0))
    s.state('monitor', 'lit', False, 400)
    return s


def knobs(channel, volume=14):
    from nbt import Ints
    return Ints([channel, volume, 10, 10, 10, 10])
