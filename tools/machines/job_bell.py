"""An alarm bell: a thermopile on a campfire feeds a board with a button, and that one a board with a buzzer."""
from jobs import Site
from pcb import Board


def call():
    """The button by the door, and a lamp that shows that there is power."""
    b = Board('Alarm bell call', 12, 1)
    b.part('BUTTON', ['vcc', 'ring'], at=(7, 10, 0))
    b.label(8, 13, 'ALARM', size=2)
    b.r('10k', 'ring', 'gnd')
    b.led('green', 'l', 'gnd', at=(7, 4, 0))
    b.r('1k', 'vcc', 'l')
    b.label(8, 6, 'POWER', size=1.6)
    b.outs('ring')
    b.power()
    return b


def bell():
    """As long as RING is high the timer beats, and its transistor gives the buzzer current in time with it."""
    b = Board('Alarm bell', 12, 2)
    b.part('TIMER', {'TRIG': 'c', 'THR': 'c', 'DIS': 'd', 'CTRL': 'v', '/RST': 'ring', 'OUT': 'beat'})
    b.r('10k', 'vcc', 'd')
    b.r('22k', 'd', 'c')
    b.part('ELECTROLYTIC', ['c', 'gnd'], '4.7u')
    b.c('10n', 'v', 'gnd')
    b.r('47k', 'ring', 'gnd')
    b.part('NPN', {'B': 'b', 'C': 'coil', 'E': 'gnd'}, 200)
    b.r('2.2k', 'beat', 'b')
    b.part('BUZZER', ['vcc', 'coil'], 12, at=(3, 4, 0))
    b.d('coil', 'vcc')
    b.led('red', 'l', 'coil', at=(11, 4, 0))
    b.r('1k', 'vcc', 'l')
    b.ins('ring')
    b.power()
    return b


def machine(m):
    m.volts = 12
    m.board('call', 'call')
    m.board('bell', 'bell')


def schematic(m):
    s = Site(m, (7, 6, 7), 2, 60)
    s.ground()
    s.fill(0, 0, 2, 6, 0, 6, 'base')
    s.fill(0, 1, 6, 6, 3, 6, 'wall')
    for x in (0, 6):
        s.pole(x, 6, 3, 'post')
        s.pole(x, 2, 3)
    s.fill(0, 4, 2, 6, 4, 6, 'roof')
    s.fill(0, 5, 3, 6, 5, 6, 'slab', type='bottom', waterlogged=False)
    s.pile('pile', (5, 2, 4), 'north')
    s.board('call', m.text('call'), (3, 2, 5))
    s.board('bell', m.text('bell'), (2, 3, 5))
    s.notice((1, 2, 5))
    s.tools((1, 1, 5))
    s.entrance(3)

    s.lay('pile.+', 'call.VCC')
    s.lay('pile.-', 'call.GND')
    s.lay('call.VCC', 'bell.VCC')
    s.lay('call.GND', 'bell.GND')
    s.lay('call.RING', 'bell.RING')

    buzzer, button = m.part('bell', 'BZ'), m.part('call', 'B')
    s.check('rings', 'shows', 'bell', 0.3, seen=200, index=buzzer)
    s.check('quiet', 'shows', 'bell', None, 0.02, seen=60, index=buzzer)
    s.after = ['wait 50', f'press call {button}', 'wait 10', f'press call {button}', 'wait 10', f'press call {button}']

    s.fault('fire', ('state', 'fire', {'lit': 'false'}), ('chill', 'pile'), fix=['use fire minecraft:flint_and_steel', 'wait 2400'])
    s.fault('supply', ('part', 'pile.+ call.VCC'), fix='rewire pile.+ call.VCC')
    s.fault('line', ('part', 'call.RING bell.RING'), fix='rewire call.RING bell.RING')
    s.fault('joint', ('corrode', 'call.GND bell.GND', 1500.0), fix='rewire call.GND bell.GND')
    s.fault('buzzer', ('fail', 'bell', float(buzzer)), fix=f'mend bell {buzzer}')
    s.fault('bypassed', ('cut', 'call.RING bell.RING'), ('join', 'call.VCC bell.RING'), fix=['cut call.VCC bell.RING', 'wait 200', 'broken', 'wire call.RING bell.RING'], weight=1)
    return s
