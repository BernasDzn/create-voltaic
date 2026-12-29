"""An old line on poles from a battery hut to a watch hut, whose lamp it feeds."""
from jobs import Site

POLES = (9, 15, 21)


def hut(s, x0, x1):
    s.fill(x0, 0, 1, x1, 0, 6, 'base')
    s.fill(x0, 1, 6, x1, 3, 6, 'wall')
    for x in (x0, x1):
        s.fill(x, 1, 3, x, 3, 5, 'wall')
        s.pole(x, 6, 3, 'post')
        s.pole(x, 2, 3)
    s.fill(x0, 4, 2, x1, 4, 6, 'roof')
    s.fill(x0, 5, 3, x1, 5, 6, 'slab', type='bottom', waterlogged=False)


def schematic(m):
    s = Site(m, (31, 7, 7), 2, 60)
    hut(s, 0, 6)
    hut(s, 24, 30)
    # what wind and thieves have left of them
    for p in ((30, 3, 4), (30, 3, 5), (29, 3, 6), (24, 3, 3), (0, 3, 3), (0, 2, 3), (0, 3, 4)):
        s.set(*p, 'air')
    for p in ((0, 5, 6), (1, 5, 6), (30, 5, 3), (30, 5, 4), (30, 5, 5), (29, 5, 6), (30, 5, 6), (30, 4, 5), (30, 4, 6)):
        s.set(*p, 'air')
    s.battery('battery', (2, 1, 5))
    s.fuse('fuse', (3, 2, 5), 5)
    s.switch('switch', (4, 2, 5))
    s.notice((1, 2, 5))
    s.tools((5, 1, 5))
    s.post('hut', (5, 4, 1), 'north')
    for i, x in enumerate(POLES):
        s.set(x, 0, 1, 'stone')
        s.pole(x, 1, 3)
        s.set(x, 4, 1, 'slab', type='top', waterlogged=False)
        s.post(f'pole{i + 1}', (x, 5, 1))
    s.post('far', (25, 4, 1), 'north')
    s.bulb('lamp', (27, 3, 3), 'down', '120v_100w')
    s.bulb('porch', (4, 3, 3), 'down')
    s.gear('meter', 'voltmeter', (27, 2, 5), {'VoltaicSettings': {'Range': 200.0}}, face='wall', facing='north')
    s.set(26, 1, 5, 'crafting_table')

    s.lay('battery.+', 'fuse.line')
    s.lay('fuse.load', 'switch.load')
    s.lay('switch.line', 'hut.+')
    s.lay('battery.-', 'hut.-')
    s.pair('hut', 'porch')
    s.pair('hut', 'pole1', 'pole2', 'pole3', 'far')
    s.pair('far', 'lamp')
    s.pair('far', 'meter')

    s.check('lamp', 'light', 'lamp', 0.6)
    s.check('volts', 'volts', 'meter', 108.0)
    s.check('porch', 'light', 'porch', 0.6)
    s.check('fuse', 'amps', 'fuse', 0.8, 5.0)

    s.fault('span', ('part', 'pole1.+ pole2.+'), fix='rewire pole1.+ pole2.+')
    s.fault('return', ('part', 'pole2.- pole3.-'), fix='rewire pole2.- pole3.-')
    s.fault('joint', ('corrode', 'pole3.+ far.+', 90.0), fix='rewire pole3.+ far.+')
    s.fault('fallen', ('cut', 'hut.- pole1.-'), fix='wire hut.- pole1.-')
    s.fault('short', ('blow', 'fuse'), ('join', 'pole2.+ pole2.-'), fix=['cut pole2.+ pole2.-', 'use fuse voltaic:fuse'])
    s.fault('bulb', ('burn', 'lamp'), ('corrode', 'hut.+ pole1.+', 60.0),
            fix=['rewire hut.+ pole1.+', 'use lamp voltaic:lamp_bulb_120v_100w'], weight=1)
    return s
