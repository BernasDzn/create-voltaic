"""A beacon: a timer on twelve volts blinks a 120 V lamp on top of a tower."""
from jobs import Site
from pcb import Board


def flasher():
    """The timer beats once in two seconds. Its IGBT is in the lamp's way to the battery's minus."""
    b = Board('Beacon flasher', 120, 2)
    b.part('TIMER', {'TRIG': 'c', 'THR': 'c', 'DIS': 'd', 'CTRL': 'v', '/RST': 'vcc', 'OUT': 'beat'})
    b.r('10k', 'vcc', 'd')
    b.r('68k', 'd', 'c')
    b.part('ELECTROLYTIC', ['c', 'gnd'], '22u')
    b.c('10n', 'v', 'gnd')
    b.r('1k', 'beat', 'g')
    b.part('TVS', ['g', 'gnd'], 15)        # should the IGBT burn through, the timer lives
    b.r('100k', 'g', 'gnd')
    b.part('IGBT', {'G': 'g', 'C': 'lamp', 'E': 'gnd'}, 5)
    b.led('green', 'l', 'gnd', at=(4, 4, 0))
    b.r('1k', 'beat', 'l')
    b.label(5, 6, 'BEAT', size=1.6)
    b.outs('lamp')
    b.pin('VCC', 'vcc', 'VCC', volts=12)
    b.pin('GND', 'gnd', 'GND')
    return b


def machine(m):
    m.volts = 12
    m.board('flasher', 'flasher')


def schematic(m):
    s = Site(m, (7, 13, 8), 3, 120)
    s.fill(0, 0, 1, 6, 0, 7, 'base')
    s.fill(2, 0, 0, 4, 0, 0, 'path')
    s.fill(0, 1, 1, 6, 8, 7, 'wall')
    s.fill(1, 1, 2, 5, 8, 6, 'air')
    for x in (0, 6):
        for z in (1, 7):
            s.pole(x, z, 8, 'post')
    s.fill(2, 1, 1, 4, 3, 1, 'air')
    s.set(2, 3, 1, 'stone_brick_stairs', facing='east', half='top', shape='straight', waterlogged=False)
    s.set(4, 3, 1, 'stone_brick_stairs', facing='west', half='top', shape='straight', waterlogged=False)
    for x, y in ((3, 6), (2, 6)):
        s.set(x, y, 1, 'air')
    for y in (5, 6):
        s.set(0, y, 4, 'air')
        s.set(6, y, 4, 'air')
    # the gallery, with a way up
    s.fill(0, 9, 1, 6, 9, 7, 'roof')
    s.set(1, 9, 3, 'air')
    for y in range(1, 10):
        s.set(1, y, 3, 'ladder', facing='east', waterlogged=False)
    for x in range(7):
        for z in range(1, 8):
            if (x in (0, 6)) != (z in (1, 7)) and (x + z) % 5:
                s.set(x, 10, z, 'fence')
    s.set(3, 9, 4, 'air')
    s.pole(3, 5, 2, 'stone', y=10)
    s.bulb('lamp', (3, 12, 5), 'up', '120v_100w')
    s.battery('battery', (4, 1, 6))
    s.fuse('fuse', (4, 3, 6), 5)
    s.board('flasher', m.text('flasher'), (3, 2, 6))
    s.pile('pile', (5, 2, 4), 'west')
    s.notice((2, 2, 6))
    s.tools((2, 1, 6))
    s.post('top', (3, 10, 4), 'north')

    s.lay('battery.+', 'fuse.load')
    s.lay('fuse.line', 'top.+')
    s.lay('top.+', 'lamp.+')
    s.lay('flasher.LAMP', 'top.-')
    s.lay('top.-', 'lamp.-')
    s.lay('battery.-', 'flasher.GND')
    s.lay('pile.+', 'flasher.VCC')
    s.lay('pile.-', 'flasher.GND')

    s.check('flashes', 'light', 'lamp', 0.5, seen=120)
    s.check('dark', 'light', 'lamp', None, 0.05, seen=120)
    s.check('fuse', 'amps', 'fuse', 0.4, 5.0, seen=120)

    s.fault('bulb', ('burn', 'lamp'), fix='use lamp voltaic:lamp_bulb_120v_100w')
    s.fault('fire', ('state', 'fire', {'lit': 'false'}), ('chill', 'pile'), ('blow', 'fuse'),
            fix=['use fire minecraft:flint_and_steel', 'wait 2400', 'use fuse voltaic:fuse'])
    s.fault('supply', ('corrode', 'pile.+ flasher.VCC', 2000.0), fix='rewire pile.+ flasher.VCC')
    s.fault('mast', ('part', 'flasher.LAMP top.-'), fix='rewire flasher.LAMP top.-')
    s.fault('common', ('part', 'battery.- flasher.GND'), fix='rewire battery.- flasher.GND')
    i = m.part('flasher', 'IG')
    s.fault('igbt', ('fail', 'flasher', float(i)), fix=['cut flasher.LAMP top.-', 'wait 30', 'wire flasher.LAMP top.-', 'wait 200', 'broken', f'mend flasher {i}'])     # it fails short: the lamp stays lit
    return s
