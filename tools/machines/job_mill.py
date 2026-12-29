"""A mill: its water wheel, geared up to 128 RPM, turns a dynamo that charges the battery of the mill's lamp."""
from jobs import Site
from nbt import Float

AXLE = (9, 4, 2)
HEIGHTS = (4, 3, 2, 3, 2, 1)    # of the six shafts


def schematic(m):
    s = Site(m, (13, 9, 11), 3, 120)
    s.fill(0, 0, 0, 12, 0, 10, 'base')
    s.fill(0, 0, 0, 5, 0, 2, 'ground')
    # the race: water falls behind the wheel out of a cistern into a pool
    x, y, z = AXLE
    s.fill(6, 1, 0, 12, 1, 4, 'stone')
    s.fill(7, 1, 1, 11, 1, 3, 'water', level=0)
    s.fill(12, 2, 0, 12, 8, 4, 'stone')
    for q in (0, 4):
        s.fill(10, 6, q, 11, 8, q, 'stone')
        s.fill(11, 2, q, 11, 5, q, 'stone')
    s.fill(10, 6, 1, 10, 8, 3, 'stone')
    s.fill(11, 7, 1, 11, 7, 3, 'water', level=0)
    s.fill(11, 2, 1, 11, 6, 3, 'water', level=8)
    s.set(x, y, z, 'create:large_water_wheel', axis='z', extension=False)
    # from 4 RPM to 128
    s.shaft((x, y, z + 1), (x, y, 8))
    for i, h in enumerate(HEIGHTS):
        if i:
            s.cog((x - i, h, 10 - i), 'z')
        if i < 5:
            s.cog((x - i, h, 9 - i), 'z', large=True)
    s.part('cog', (x - 3, HEIGHTS[3], 7))
    s.part('wheel', AXLE)
    # walls
    s.fill(0, 1, 10, 12, 4, 10, 'wall')
    s.fill(12, 1, 5, 12, 4, 9, 'wall')
    s.fill(0, 1, 7, 0, 3, 9, 'wall')
    s.fill(0, 1, 7, 3, 3, 7, 'wall')
    for p in ((0, 4, 10), (1, 4, 10), (12, 4, 9), (12, 4, 10), (11, 4, 10), (5, 4, 10)):
        s.set(*p, 'air')
    s.set(4, 1, 7, 'post')
    s.set(4, 2, 7, 'post')
    s.set(4, 3, 7, 'post')
    s.gear('dynamo', 'dynamo', (4, 1, 4), {'VoltaicSettings': {'Rheostat': Float(1.2)}}, facing='south')
    s.battery('battery', (2, 1, 6), charge=0.6)
    s.gear('cutout', 'relay', (3, 2, 6), face='wall', facing='north', cut_out=True)
    s.fuse('fuse', (1, 2, 6), 20)
    s.notice((0, 2, 6))
    s.tools((0, 1, 6))
    s.pole(1, 3, 3)
    s.bulb('lamp', (1, 4, 3), 'up')

    s.lay('dynamo.a+', 'dynamo.f+')
    s.lay('dynamo.a-', 'dynamo.f-')
    s.lay('dynamo.a+', 'cutout.line', gauge='MEDIUM')
    s.lay('cutout.line', 'cutout.+')
    s.lay('cutout.-', 'battery.-')
    s.lay('cutout.load', 'fuse.load', gauge='MEDIUM')
    s.lay('fuse.line', 'battery.+', gauge='MEDIUM')
    s.lay('battery.-', 'dynamo.a-', gauge='MEDIUM')
    s.lay('battery.+', 'lamp.+')
    s.lay('battery.-', 'lamp.-')

    s.check('dynamo', 'rpm', 'dynamo', 100)
    s.check('charges', 'charging', 'battery', 0.2)
    s.check('lamp', 'light', 'lamp', 0.6)

    s.fault('cog', ('remove', 'cog'), fix='place cog create:cogwheel axis=z')
    s.fault('field', ('part', 'dynamo.a+ dynamo.f+'), fix='rewire dynamo.a+ dynamo.f+')
    s.fault('field_return', ('corrode', 'dynamo.a- dynamo.f-', 900.0), fix='rewire dynamo.a- dynamo.f-')
    s.fault('coil', ('part', 'cutout.- battery.-'), fix='rewire cutout.- battery.-')
    s.fault('fuse', ('blow', 'fuse'), ('burn', 'lamp'), fix=['use fuse voltaic:fuse', 'use lamp voltaic:lamp_bulb_120v_60w'])
    s.fault('reversed', ('cut', 'dynamo.a+ dynamo.f+'), ('cut', 'dynamo.a- dynamo.f-'), ('join', 'dynamo.a+ dynamo.f-'), ('join', 'dynamo.a- dynamo.f+'),
            fix=['cut dynamo.a+ dynamo.f-', 'cut dynamo.a- dynamo.f+', 'wire dynamo.a+ dynamo.f+', 'wire dynamo.a- dynamo.f-'], weight=1)
    return s
