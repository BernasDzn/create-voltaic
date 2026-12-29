"""Street lamps: a battery in a shed feeds three lamps over a fuse and a switch."""
from jobs import Site


def schematic(m):
    s = Site(m, (11, 6, 7), 1, 25)
    s.ground()
    s.fill(2, 0, 3, 8, 0, 6, 'base')
    s.fill(2, 1, 6, 8, 3, 6, 'wall')
    for x in (2, 8):
        s.fill(x, 1, 4, x, 3, 5, 'wall')
        s.pole(x, 6, 3, 'post')
        s.pole(x, 3, 3)
    s.fill(2, 4, 3, 8, 4, 6, 'roof')
    s.fill(2, 5, 4, 8, 5, 6, 'slab', type='bottom', waterlogged=False)
    s.battery('battery', (6, 1, 5))
    s.fuse('fuse', (5, 2, 5), 5)
    s.switch('switch', (4, 2, 5))
    s.notice((7, 2, 5))
    s.tools((3, 1, 5))
    s.post('line', (4, 4, 2), 'north')
    s.pole(0, 1, 3)
    s.pole(10, 1, 3)
    s.bulb('left', (10, 4, 1), 'up')
    s.bulb('right', (0, 4, 1), 'up')
    s.bulb('shed', (6, 3, 4), 'down')
    s.entrance(5)

    s.lay('battery.+', 'fuse.line')
    s.lay('fuse.load', 'switch.load')
    s.lay('switch.line', 'line.+')
    s.lay('battery.-', 'line.-')
    for lamp in ('left', 'right', 'shed'):
        s.lay('line.+', f'{lamp}.+')
        s.lay('line.-', f'{lamp}.-')

    for lamp in ('left', 'right', 'shed'):
        s.check(lamp, 'light', lamp, 0.6)
    s.check('fuse', 'amps', 'fuse', 1.0, 5.0)

    s.fault('fuse', ('blow', 'fuse'), fix='use fuse voltaic:fuse')
    s.fault('bulb', ('burn', 'left'), fix='use left voltaic:lamp_bulb_120v_60w')
    s.fault('socket', ('state', 'right', {'bulb': 'none'}), fix='use right voltaic:lamp_bulb_120v_60w', weight=1)
    s.fault('span', ('part', 'line.+ right.+'), fix='rewire line.+ right.+')
    s.fault('return', ('part', 'line.- left.-'), fix='rewire line.- left.-')
    s.fault('joint', ('corrode', 'battery.+ fuse.line', 110.0), fix='rewire battery.+ fuse.line')
    s.fault('cut', ('cut', 'fuse.load switch.load'), fix='wire fuse.load switch.load', weight=1)
    return s
