"""A grid control room: a mimic board in the wall, the cabinet that drives it, and behind them the plant it watches.

It has no circuit boards. Two dynamos and a battery feed three streets of a small town through breakers, each with an outstation; one pair
of light wires goes from one to the next and to the cabinet.
"""
from nbt import Float
from works import Works

# the plant stands behind the wall that the board hangs in
WALL, BACK = 5, 9
BOARD = (3, 10, 2, 5)

# what the cabinet last told its board, read off one that ran (/data get block ... Picture): previews of the schematic show it, the game never does
UNITS = (('Workshop', 'circuit_breaker', 1, 2, 1), ('Homes', 'circuit_breaker', 1, 3, 3), ('Dynamo 2', 'dynamo', 4, -1, 0),
         ('Street', 'circuit_breaker', 1, 5, 2), ('Dynamo 2 breaker', 'circuit_breaker', 1, 4, 0), ('Battery', 'lead_acid_battery', 1, -1, 0),
         ('Dynamo 1 breaker', 'circuit_breaker', 1, 6, 0), ('Dynamo 1', 'dynamo', 6, -1, 0))
NEWS = bytes.fromhex(
    '6b00000017430fd52e42f32d5e420290673c9651d93f0d000042fc000042f000000111055799579950367e007e0051007e007e00457fe00000000000021105579c'
    '579c3eb57e007e0051007e007e00434c200000000000031300579c7e004d0c7e007e004d007e007e004519a000007500a0041105579757973eb27e007e0051007e'
    '007e00434b400000000000051105579b579cccdc7e007e0053807e007e00c513e00000000000061400d79b7e0038697e0037f455007e007e004282600000000000'
    '071105579d579dcc8b7e007e0053807e007e00c50a600000000000081300579d7e004cb57e007e004d007e007e00450f6000008100a0')


def picture():
    units = []
    for i, (name, block, a, b, gives) in enumerate(UNITS, 1):
        turns = {'Least': 96.0, 'By': 0.3, 'Unit': 'V'} if block == 'dynamo' else {'Least': 0.0, 'By': 0.0, 'Unit': ''}
        units.append({'N': i, 'Name': name, 'Block': 'voltaic:' + block, 'A': a, 'B': b, 'Between': b >= 0, 'Gives': gives, 'Shares': block == 'dynamo',
                      'Hand': 0, 'Knob': turns})
    return {'Units': units, 'News': NEWS}


def shell(s, w, d, top):
    s.fill(0, 0, 1, w - 1, 0, d - 1, 'smooth_stone')
    for x in range(w):
        for z in range(1, d):
            edge = (x in (0, w - 1)) + (z in (1, d - 1))
            if edge:
                s.set(x, 0, z, 'polished_deepslate')
                s.fill(x, 1, z, x, top - 1, z, 'polished_deepslate' if edge == 2 else 'bricks')
            s.set(x, top, z, 'polished_deepslate' if edge else 'smooth_stone')


def station(s, name, pos, label, arm='back', face='floor', facing='north', **given):
    s.gear(name, 'outstation', pos, {'Label': {'Name': label, **given}}, face=face, facing=facing, arm=arm, lit=False)


def schematic(m):
    w, d, top = 14, 10, 7
    s = Works('control_room', (w, top + 2, d))
    shell(s, w, d, top)
    # the room: the board and its cabinet in the wall, a desk, the way in and windows
    s.fill(1, 1, WALL, w - 2, top - 1, WALL, 'create:andesite_casing')
    x0, x1, y0, y1 = BOARD
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            s.set(x, y, WALL, 'voltaic:mimic_board', facing='north', left=x == x1, right=x == x0, top=y == y1, bottom=y == y0)
    s.set(6, 1, WALL, 'air')
    s.gear('cabinet', 'control_cabinet', (6, 1, WALL), {'Sharing': True, 'Shedding': True, 'Hold': Float(126), 'Picture': picture()}, facing='north', lamp='off')
    s.set(1, 1, WALL, 'air'), s.set(1, 2, WALL, 'air')
    s.door(1, 1, WALL, 'south', 'spruce_door')
    s.door(w - 3, 1, 1, 'south', 'dark_oak_door')
    for x in range(2, 10):
        for y in (2, 3, 4, 5):
            s.set(x, y, 1, 'glass_pane', east=True, west=True, north=False, south=False, waterlogged=False)
    s.set(6, 1, 3, 'create:brown_seat', waterlogged=False)
    # the plant: two dynamos, a battery, and on the wall over them a breaker for every machine and every street
    for i, (x, speed) in enumerate(((1, 128), (4, 130)), 1):
        s.set(x, 1, 7, 'create:creative_motor', {'id': 'create:creative_motor', 'ScrollValue': speed}, facing='east')
        s.gear(f'dynamo{i}', 'dynamo', (x + 1, 1, 7), facing='east')
        station(s, f'dynamo{i} station', (x + 1, 2, 7), f'Dynamo {i}', Shares=True)
    s.gear('battery', 'lead_acid_battery', (7, 1, 7), facing='north')
    station(s, 'battery station', (7, 2, 7), 'Battery')
    streets = (('homes', 'Homes', 8, 3), ('street', 'Street', 10, 2), ('workshop', 'Workshop', 12, 1))
    for name, label, x, gives in (('gate1', 'Dynamo 1 breaker', 2, 0), ('gate2', 'Dynamo 2 breaker', 5, 0), *streets):
        s.gear(name, 'circuit_breaker', (x, 4, BACK - 1), {'VoltaicSettings': {'Rating': 60.0 if gives == 0 else 40.0}},
               face='wall', facing='north', open=False, tripped=False, powered=False)
        station(s, f'{name} station', (x - 1, 4, BACK - 1), label, 'left', 'wall', **({'Gives': gives} if gives else {}))
    # what the three streets need
    s.gear('heater1', 'electric_heater', (10, 1, BACK - 1), facing='north')
    s.gear('heater2', 'electric_heater', (12, 1, BACK - 1), facing='north')
    # Homes are the lamps of the room itself, Street those on the edge of the roof; their wires go over the roof
    s.gear('homes1', 'incandescent_lamp', (7, top - 1, 3), facing='down', bulb='120v_100w')
    s.gear('homes2', 'incandescent_lamp', (6, top - 1, 3), facing='down', bulb='120v_100w')
    s.gear('street1', 'incandescent_lamp', (11, top + 1, 1), facing='up', bulb='120v_100w')
    s.gear('street2', 'incandescent_lamp', (2, top + 1, 1), facing='up', bulb='120v_100w')
    for name, x, z in (('homes', 7, 7), ('street', 10, 7), ('room', 6, 3)):
        s.post(f'{name} post', (x, top + 1, z))

    # the bus, along the tops of the breakers, and the return
    for i in (1, 2):
        s.lay(f'dynamo{i}.a+', f'gate{i}.load', gauge='HEAVY')
    s.lay('gate1.line', 'gate2.line', 'homes.line', 'street.line', 'workshop.line', gauge='HEAVY')
    s.lay('battery.+', 'gate2.line', gauge='HEAVY')
    s.lay('dynamo1.a-', 'dynamo2.a-', 'battery.-', gauge='HEAVY')
    s.lay('battery.-', 'heater1.-', 'heater2.-', gauge='HEAVY')
    s.lay('workshop.load', 'heater2.+', gauge='MEDIUM')
    s.lay('heater2.+', 'heater1.+', gauge='MEDIUM')
    for street in ('homes', 'street'):
        s.lay(f'{street}.load', f'{street} post.+'), s.lay('battery.-', f'{street} post.-')
    s.pair('homes post', 'room post', 'homes2', 'homes1')
    s.pair('street post', 'street1', 'street2')
    # each station's lead, for volts
    s.lay('dynamo1.a-', 'gate1 station.volts_lead'), s.lay('dynamo2.a-', 'gate2 station.volts_lead')
    s.lay('battery.-', 'homes station.volts_lead'), s.lay('heater1.-', 'street station.volts_lead'), s.lay('heater2.-', 'workshop station.volts_lead')
    # the cabinet's supply, and the pair of light wires that goes round
    s.lay('battery.+', 'cabinet.supply_pos'), s.lay('battery.-', 'cabinet.supply_neg')
    round_ = ['cabinet', 'battery station', 'homes station', 'street station', 'workshop station']
    for k in 'ab':
        s.lay(*(f'{n}.control_{k}' for n in round_))
        s.lay(*(f'{n}.control_{k}' for n in ('battery station', 'dynamo2 station', 'gate2 station')))
        s.lay(*(f'{n}.control_{k}' for n in ('dynamo2 station', 'dynamo1 station', 'gate1 station')))
    # its circuit: a frame for each machine and each street, with the outstations that belong to it
    s.signs = {'battery.+': ('+120V', 'up'), 'battery.-': ('0V', 'down'), 'cabinet.control_a': ('a', 'up'), 'cabinet.control_b': ('b', 'down')}
    s.beside = [(f'{n} station', n) for n in ('dynamo1', 'dynamo2', 'battery', 'gate1', 'gate2', 'homes', 'street', 'workshop')]
    s.wait(200)
    return s
