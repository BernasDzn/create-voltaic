"""A well's pump: the switch works a contactor, and that switches the motor that turns the pump."""
from jobs import Site


def schematic(m):
    s = Site(m, (9, 6, 9), 2, 60)
    s.ground()
    s.fill(0, 0, 5, 8, 0, 8, 'base')
    s.fill(0, 1, 8, 8, 3, 8, 'wall')
    for x in (0, 8):
        s.fill(x, 1, 6, x, 3, 7, 'wall')
        s.pole(x, 8, 3, 'post')
        s.pole(x, 5, 3)
    s.fill(0, 4, 5, 8, 4, 8, 'roof')
    s.fill(0, 5, 6, 8, 5, 8, 'slab', type='bottom', waterlogged=False)
    # the well, whose water comes back by itself, and the trough it is pumped to
    for x0, x1 in ((6, 8), (0, 2)):
        s.fill(x0, 0, 0, x1, 0, 4, 'stone')
        s.fill(x0, 1, 0, x1, 1, 4, 'stone')
    s.fill(7, 1, 1, 7, 1, 3, 'water', level=0)
    for z in (1, 2, 3):
        s.set(1, 1, z, 'air')
    s.pipe((6, 1, 2), (5, 1, 2), ends=[(7, 1, 2), (4, 1, 2)])
    s.set(4, 1, 2, 'create:mechanical_pump', facing='west', waterlogged=False)
    s.pipe((3, 1, 2), (2, 1, 2), ends=[(4, 1, 2), (1, 1, 2)])
    s.cog((4, 1, 3), 'x')
    s.gear('motor', 'dc_motor', (5, 1, 3), facing='west')
    s.part('cog', (4, 1, 3))
    s.part('pump', (4, 1, 2))
    s.battery('battery', (6, 1, 7))
    s.fuse('fuse', (5, 2, 7), 40)
    s.gear('contactor', 'contactor', (4, 2, 7), face='wall', facing='north')
    s.switch('switch', (2, 2, 7))
    s.notice((7, 2, 7))
    s.tools((1, 1, 7))
    s.bulb('lamp', (4, 3, 6), 'down')
    s.entrance(4)

    s.lay('battery.+', 'fuse.line', gauge='MEDIUM')
    s.lay('fuse.load', 'contactor.line', gauge='MEDIUM')
    s.lay('contactor.load', 'motor.a+', gauge='MEDIUM')
    s.lay('motor.a+', 'motor.f+')
    s.lay('motor.f-', 'motor.a-')
    s.lay('battery.-', 'motor.a-', gauge='MEDIUM')
    s.lay('contactor.line', 'switch.line')
    s.lay('switch.load', 'contactor.+')
    s.lay('contactor.-', 'battery.-')
    s.lay('contactor.load', 'lamp.+')
    s.lay('lamp.-', 'battery.-')

    s.check('pump', 'rpm', 'pump', 60)
    s.check('stops', 'rpm', 'pump', None, 2, seen=1200)
    s.check('lamp', 'light', 'lamp', 0.6)
    s.check('fuse', 'amps', 'fuse', 1.0, 40.0)
    s.after = ['use switch', 'wait 200', 'use switch']

    s.fault('fuse', ('blow', 'fuse'), fix='use fuse voltaic:fuse')
    s.fault('coil', ('part', 'switch.load contactor.+'), fix='rewire switch.load contactor.+')
    s.fault('coil_return', ('part', 'contactor.- battery.-'), fix='rewire contactor.- battery.-')
    s.fault('field', ('part', 'motor.a+ motor.f+'), ('blow', 'fuse'), fix=['rewire motor.a+ motor.f+', 'use fuse voltaic:fuse'])
    s.fault('welded', ('weld', 'contactor'), ('state', 'switch', {'open': 'true'}), fix=['sneak contactor', 'wait 200', 'use switch'])
    s.fault('joint', ('corrode', 'contactor.load motor.a+', 30.0), fix='rewire contactor.load motor.a+')
    s.fault('cog', ('remove', 'cog'), fix='place cog create:cogwheel axis=x')
    return s
