"""A cottage with a television set by the fire, and its aerial on the chimney. It receives studio.py, or any other station."""
from studio import MAST, VOLTS, aerial, both, knobs, shell
from works import Works


def schematic(m):
    s = Works('television', (9, 15, 10))
    shell(s, 0, 1, 8, 7, 4, 'white_terracotta', 'stripped_spruce_log', 'spruce_planks', 'spruce_planks')
    for x in (0, 8):
        for z in (1, 7):
            s.fill(x, 1, z, x, 3, z, 'spruce_log')
    # a roof with its ridge from front to back
    for i in range(5):
        for z in range(1, 8):
            if i < 4:
                s.set(i, 4 + i, z, 'dark_oak_stairs', facing='east', half='bottom', shape='straight', waterlogged=False)
                s.set(8 - i, 4 + i, z, 'dark_oak_stairs', facing='west', half='bottom', shape='straight', waterlogged=False)
            else:
                s.set(4, 8, z, 'dark_oak_slab', type='bottom', waterlogged=False)
        for z in (1, 7):
            for x in range(i + 1, 8 - i):
                s.set(x, 4 + i, z, 'white_terracotta')
    for x in range(1, 8):
        for z in range(2, 7):
            if (x, 4, z) in s.blocks:
                del s.blocks[x, 4, z]
    for z in (1, 7):
        s.set(4, 6, z, 'glass_pane', east=True, west=True, north=False, south=False, waterlogged=False)
    # the chimney, with the wires in it
    for y in range(0, 10):
        for x in (3, 4, 5):
            s.set(x, y, 9, 'bricks')
        s.set(3, y, 8, 'bricks'), s.set(5, y, 8, 'bricks')
    s.set(4, 0, 8, 'bricks')
    s.set(4, 9, 8, 'bricks')
    for y in range(1, 9):
        if y > 3:
            for x in (3, 4, 5):
                if (x, y, 7) not in s.blocks:
                    s.set(x, y, 7, 'bricks')
    s.source('ps', (4, 1, 8), VOLTS, hertz=60, redstone=False)
    s.set(4, 1, 6, 'barrel', facing='north', open=False)
    s.set(4, 2, 7, 'air')
    s.gear('set', 'television_set', (4, 2, 6), {'Knobs': knobs(1)}, facing='north', lit=False)
    aerial(s, 4, 10, 8, 3, 'north')
    # a seat before it
    for x in (3, 4, 5):
        s.set(x, 1, 3, 'spruce_stairs', facing='north', half='bottom', shape='straight', waterlogged=False)
        for z in (4, 5):
            s.set(x, 1, z, 'red_carpet')
    s.fill(1, 1, 6, 2, 2, 6, 'bookshelf')
    s.set(7, 1, 6, 'barrel', facing='up', open=False)
    s.set(7, 2, 6, 'lantern', hanging=False, waterlogged=False)
    s.set(1, 1, 2, 'crafting_table')
    s.set(6, 1, 1, 'air')
    s.door(6, 1, 1, 'south', 'spruce_door')
    for x in (2, 3):
        s.set(x, 2, 1, 'glass_pane', east=True, west=True, north=False, south=False, waterlogged=False)
    s.set(4, 7, 3, 'chain', axis='y', waterlogged=False), s.set(4, 6, 3, 'chain', axis='y', waterlogged=False)
    s.set(4, 5, 3, 'lantern', hanging=True, waterlogged=False)
    s.lay('ps.+', 'set.mains_a'), s.lay('ps.-', 'set.mains_b')
    both(s, 'set.aerial', 'aerial.aerial')
    s.state('set', 'lit', True, 600)
    s.wait(40)
    s.stands('set', 0, 0.7, 100)
    return s
