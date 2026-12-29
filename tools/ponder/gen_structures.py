#!/usr/bin/env python3
"""Writes the Ponder scene structures (mod/src/main/resources/assets/voltaic/ponder/**.nbt).

Each scene is a base plate plus the blocks listed below, at the positions the scene code in
VoltaicPonderScenes uses. Edit a layout here and rerun; the scene code only shows sections.
Usage: python3 tools/ponder/gen_structures.py
"""
import gzip, io, os, struct

OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'mod', 'src', 'main', 'resources', 'assets', 'voltaic', 'ponder')
DATA_VERSION = 3955  # 1.21.1
PLATE = 'minecraft:smooth_stone'

# ---- minimal NBT writer ----
def _s(b, s):
    e = s.encode('utf-8'); b.write(struct.pack('>H', len(e))); b.write(e)
def _payload(b, v):
    t = _tag(v)
    if t == 3: b.write(struct.pack('>i', v))
    elif t == 8: _s(b, v)
    elif t == 11:
        b.write(struct.pack('>i', len(v)))
        for x in v: b.write(struct.pack('>i', x))
    elif t == 9:
        et = _tag(v[0]) if v else 0
        b.write(bytes([et])); b.write(struct.pack('>i', len(v)))
        for x in v: _payload(b, x)
    elif t == 10:
        for k, x in v.items():
            b.write(bytes([_tag(x)])); _s(b, k); _payload(b, x)
        b.write(b'\0')
class IntArray(list):
    pass
def _tag(v):
    if isinstance(v, bool): raise TypeError
    if isinstance(v, IntArray): return 11
    if isinstance(v, int): return 3
    if isinstance(v, str): return 8
    if isinstance(v, list): return 9
    if isinstance(v, dict): return 10
    raise TypeError(v)
def write_nbt(path, root):
    b = io.BytesIO(); b.write(b'\x0a'); _s(b, ''); _payload(b, root)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if os.path.exists(path):
        with gzip.open(path, 'rb') as f:
            if f.read() == b.getvalue():
                return  # gzip stamps the time in: leave an unchanged file as it is
    with gzip.open(path, 'wb') as f: f.write(b.getvalue())

def parse(spec):
    """'voltaic:dynamo[facing=west]' -> palette entry"""
    if '[' in spec:
        name, props = spec[:-1].split('[', 1)
        p = dict(kv.split('=') for kv in props.split(','))
        return {'Name': name, 'Properties': p}
    return {'Name': spec}

def structure(name, size, blocks):
    """size = (x, y, z); blocks = {(x, y, z): 'id[props]'}; layer 0 is the plate unless overridden."""
    sx, sy, sz = size
    world = {}
    for x in range(sx):
        for z in range(sz):
            world[(x, 0, z)] = PLATE
    world.update(blocks)
    palette, index, out = [], {}, []
    for pos in sorted(world, key=lambda p: (p[1], p[2], p[0])):
        spec = world[pos]
        nbt = None
        if isinstance(spec, tuple):
            spec, nbt = spec
        if spec not in index:
            index[spec] = len(palette); palette.append(parse(spec))
        entry = {'pos': list(pos), 'state': index[spec]}
        if nbt is not None:
            entry['nbt'] = nbt
        out.append(entry)
    write_nbt(os.path.join(OUT, name + '.nbt'),
              {'size': [sx, sy, sz], 'palette': palette, 'blocks': out, 'entities': [], 'DataVersion': DATA_VERSION})
    print('wrote', name, size, len(blocks), 'blocks')

def arm(*points):
    """A mechanical arm with interaction points: (dx, dy, dz, type, mode)."""
    return (C + 'mechanical_arm', {'id': C + 'mechanical_arm', 'InteractionPoints': [
        {'Type': t, 'Pos': IntArray([dx, dy, dz]), 'Mode': m} for dx, dy, dz, t, m in points]})

V = 'voltaic:'
C = 'create:'

SCENES = {}
def scene(name, size):
    def deco(fn):
        SCENES[name] = (size, fn())
        return fn
    return deco

@scene('dynamo/circuit', (5, 3, 5))
def _():
    return {(4, 1, 2): C + 'creative_motor[facing=west]', (3, 1, 2): V + 'dynamo[facing=west]',
            (2, 1, 2): V + 'knife_switch[face=floor,facing=west]', (1, 1, 2): V + 'incandescent_lamp[facing=up,bulb=120v_60w]'}

@scene('wiring/terminals', (7, 4, 5))
def _():
    return {(1, 1, 2): V + 'lead_acid_battery[facing=south]',
            (3, 1, 1): 'minecraft:andesite_wall', (3, 2, 1): V + 'wire_connector[facing=up]',
            (5, 1, 2): V + 'incandescent_lamp[facing=up,bulb=120v_60w]'}

@scene('battery/bank', (5, 3, 6))
def _():
    return {(4, 1, 1): C + 'creative_motor[facing=west]', (3, 1, 1): V + 'dynamo[facing=west]',
            (1, 1, 2): V + 'lead_acid_battery[facing=north]', (1, 1, 3): V + 'lead_acid_battery[facing=north]',
            (1, 1, 4): V + 'lead_acid_battery[facing=north]',
            (0, 1, 3): 'minecraft:comparator[facing=east]', (3, 1, 4): V + 'incandescent_lamp[facing=up,bulb=120v_60w]'}

@scene('battery/care', (5, 3, 5))
def _():
    return {(4, 1, 1): C + 'creative_motor[facing=west]', (3, 1, 1): V + 'dynamo[facing=west]',
            (1, 1, 1): V + 'lead_acid_battery[facing=north]', (1, 1, 3): V + 'nickel_iron_battery[facing=north]'}

@scene('protection/fuse_box', (7, 3, 5))
def _():
    return {(6, 1, 2): C + 'creative_motor[facing=west]', (5, 1, 2): V + 'dynamo[facing=west]',
            (3, 1, 2): V + 'fuse_box[face=floor,facing=north]',
            (1, 1, 2): V + 'dc_motor[facing=west]', (0, 1, 2): C + 'shaft[axis=x]',
            (3, 1, 0): C + 'depot', (4, 1, 1): C + 'cogwheel[axis=y]',
            (3, 1, 1): arm((0, 0, -1, 'create:depot', 'TAKE'), (0, 0, 1, 'voltaic:machine', 'DEPOSIT'))}

@scene('protection/circuit_breaker', (5, 3, 5))
def _():
    return {(4, 1, 2): C + 'creative_motor[facing=west]', (3, 1, 2): V + 'dynamo[facing=west]',
            (2, 1, 2): V + 'circuit_breaker[face=floor,facing=north]', (2, 1, 3): 'minecraft:stone_button[face=floor,facing=north]',
            (0, 1, 2): V + 'incandescent_lamp[facing=up,bulb=120v_60w]', (2, 1, 1): 'minecraft:comparator[facing=south]',
            (2, 1, 0): 'minecraft:redstone_lamp'}

@scene('control/resistor_bank', (6, 3, 5))
def _():
    return {(5, 1, 2): C + 'creative_motor[facing=west]', (4, 1, 2): V + 'dynamo[facing=west]',
            (2, 1, 2): V + 'resistor_bank[facing=south]', (2, 1, 3): 'minecraft:lever[face=floor,facing=south]',
            (0, 1, 1): V + 'dc_motor[facing=north]', (0, 1, 0): C + 'shaft[axis=z]'}

@scene('control/relay', (7, 3, 6))
def _():
    return {(1, 1, 1): V + 'lead_acid_battery[facing=south]', (3, 1, 1): V + 'solenoid_switch[face=floor,facing=south]',
            (3, 1, 0): 'minecraft:lever[face=floor,facing=north]',
            (5, 1, 2): V + 'relay[face=floor,facing=west]', (5, 1, 4): V + 'contactor[face=floor,facing=west]',
            (1, 1, 4): V + 'lead_acid_battery[facing=north]', (3, 1, 4): V + 'incandescent_lamp[facing=up,bulb=120v_60w]'}

@scene('loads/dc_motor', (5, 3, 5))
def _():
    return {(4, 1, 1): V + 'lead_acid_battery[facing=west]', (4, 1, 2): V + 'lead_acid_battery[facing=west]',
            (2, 1, 2): V + 'dc_motor[facing=west]', (1, 1, 2): C + 'shaft[axis=x]', (0, 1, 2): C + 'encased_fan[facing=west]'}

@scene('loads/electric_heater', (5, 5, 5))
def _():
    return {(4, 1, 2): C + 'creative_motor[facing=west]', (3, 1, 2): V + 'dynamo[facing=west]',
            (1, 1, 2): V + 'electric_heater[facing=south]', (1, 2, 2): C + 'basin',
            (1, 4, 2): C + 'mechanical_mixer', (1, 4, 3): C + 'cogwheel[axis=y]'}

@scene('generation/thermopile', (7, 4, 5))
def _():
    return {(3, 1, 2): 'minecraft:campfire[lit=true,signal_fire=false,waterlogged=false,facing=north]',
            (3, 2, 2): V + 'thermopile[facing=north,series=false,burnt=false]',
            (1, 1, 2): V + 'incandescent_lamp[facing=up,bulb=12v_10w]',
            (5, 1, 2): 'minecraft:andesite', (5, 2, 2): C + 'encased_fan[facing=west]',
            (6, 2, 2): C + 'creative_motor[facing=west]'}

@scene('machines/electrodes', (7, 4, 5))
def _():
    return {(3, 1, 2): 'minecraft:andesite', (3, 2, 2): C + 'basin[facing=west]', (3, 3, 2): V + 'electrodes[facing=south]',
            (2, 1, 2): C + 'depot', (6, 1, 1): V + 'lead_acid_battery[facing=west]',
            (6, 1, 2): V + 'lead_acid_battery[facing=west]', (6, 1, 3): V + 'lead_acid_battery[facing=west]'}

@scene('generation/station_dynamo', (7, 5, 6))
def _():
    return {(3, 2, 2): V + 'station_dynamo[facing=south]', (3, 2, 3): C + 'shaft[axis=z]', (3, 2, 4): C + 'creative_motor[facing=north]',
            (3, 1, 3): 'minecraft:andesite', (3, 1, 4): 'minecraft:andesite',
            (1, 1, 5): V + 'electric_heater[facing=south]', (5, 1, 5): V + 'electric_heater[facing=south]'}

@scene('ac/synchroscope', (9, 5, 9))
def _():
    return {(2, 2, 2): V + 'alternator[facing=south]', (2, 2, 3): C + 'creative_motor[facing=north]', (2, 1, 3): 'minecraft:andesite',
            (6, 2, 2): V + 'alternator[facing=south]', (6, 2, 3): C + 'creative_motor[facing=north]', (6, 1, 3): 'minecraft:andesite',
            (4, 1, 6): V + 'synchroscope[face=floor,facing=north]', (6, 1, 6): V + 'circuit_breaker[face=floor,facing=north]',
            (2, 1, 6): V + 'frequency_meter[face=floor,facing=north]'}

@scene('ac/rectifier', (9, 3, 6))
def _():
    return {(1, 1, 2): V + 'power_transformer[facing=north]', (4, 1, 2): V + 'rectifier[facing=north]',
            (7, 1, 2): V + 'incandescent_lamp[facing=up,bulb=120v_60w]', (4, 1, 4): V + 'capacitor_bank[facing=north]'}

@scene('ac/arc_furnace', (7, 4, 6))
def _():
    return {(3, 1, 2): V + 'arc_furnace[facing=south]', (1, 1, 5): V + 'power_transformer[facing=south]',
            (5, 1, 5): V + 'capacitor_bank[facing=south]', (3, 3, 2): C + 'andesite_funnel[facing=up]'}

@scene('instruments/meters', (7, 3, 5))
def _():
    return {(6, 1, 2): C + 'creative_motor[facing=west]', (5, 1, 2): V + 'dynamo[facing=west]',
            (3, 1, 2): V + 'ammeter[face=floor,facing=north]', (1, 1, 2): V + 'incandescent_lamp[facing=up,bulb=120v_60w]',
            (1, 1, 4): V + 'voltmeter[face=floor,facing=north]',
            (5, 2, 2): C + 'display_link[facing=up]', (5, 1, 0): C + 'nixie_tube[facing=south]', (4, 1, 0): C + 'nixie_tube[facing=south]'}

@scene('instruments/oscilloscope', (6, 3, 5))
def _():
    return {(5, 1, 2): C + 'creative_motor[facing=west]', (4, 1, 2): V + 'dynamo[facing=west]',
            (1, 1, 2): V + 'oscilloscope[facing=north]', (3, 1, 4): V + 'incandescent_lamp[facing=up,bulb=120v_60w]'}

@scene('pcb/circuit_board', (7, 3, 6))
def _():
    return {(1, 1, 1): V + 'drafting_table[facing=north]', (3, 1, 1): V + 'creative_pcb_table[facing=north]',
            (3, 1, 4): V + 'circuit_board[face=floor,facing=north]', (5, 1, 4): V + 'lead_acid_battery[facing=west]',
            (1, 1, 4): V + 'incandescent_lamp[facing=up,bulb=120v_60w]', (3, 1, 3): V + 'solenoid_switch[face=floor,facing=south]',
            (4, 1, 3): 'minecraft:lever[face=floor,facing=south]'}

@scene('pcb/fab_line', (9, 5, 7))
def _():
    return {(7, 1, 2): V + 'cnc_router[facing=north]',
            (5, 1, 2): V + 'electric_heater[facing=north]', (5, 2, 2): C + 'basin', (5, 4, 2): C + 'mechanical_press[facing=north]',
            (3, 1, 2): V + 'uv_exposure_unit[facing=north]',
            (1, 1, 2): V + 'electric_heater[facing=north]', (1, 2, 2): C + 'basin', (1, 4, 2): C + 'mechanical_mixer',
            (7, 1, 5): C + 'depot', (7, 3, 5): C + 'spout',
            (5, 1, 5): V + 'assembly_bench[facing=north]', (3, 1, 5): V + 'test_fixture[facing=south]'}

@scene('radio/aerial', (8, 6, 6))
def _():
    m = {(2, 1, 2): V + 'circuit_board[face=floor,facing=north]',
         (2, 1, 4): V + 'earth_stake'}
    for y in range(1, 4):
        m[(6, y, 2)] = V + 'aerial_mast'
    m[(6, 4, 2)] = V + 'aerial_insulator'
    return m

@scene('radio/loop_aerial', (7, 4, 5))
def _():
    return {(1, 1, 2): V + 'circuit_board[face=floor,facing=north]',
            (4, 1, 2): V + 'loop_aerial[facing=south]'}

@scene('radio/horn_speaker', (7, 3, 5))
def _():
    return {(1, 1, 2): V + 'creative_function_generator[face=floor,facing=north]',
            (4, 1, 2): V + 'horn_speaker[facing=north]'}

@scene('control/voltage_regulator', (7, 3, 6))
def _():
    return {(6, 1, 1): C + 'creative_motor[facing=west]', (5, 1, 1): V + 'dynamo[facing=west]',
            (4, 1, 4): V + 'voltage_regulator[face=floor,facing=north]', (2, 1, 1): V + 'incandescent_lamp[facing=up,bulb=120v_60w]',
            (1, 1, 4): V + 'electric_heater[facing=south]'}

@scene('control/ward_leonard', (8, 3, 7))
def _():
    return {(7, 1, 1): C + 'creative_motor[facing=west]', (6, 1, 1): V + 'dynamo[facing=west]',
            (6, 1, 5): V + 'lead_acid_battery[facing=south]', (4, 1, 5): V + 'field_controller[facing=north,handle=2]',
            (2, 1, 1): V + 'dc_motor[facing=west]', (1, 1, 1): C + 'shaft[axis=x]', (0, 1, 1): C + 'encased_fan[facing=west]'}

@scene('protection/earthing', (8, 3, 7))
def _():
    return {(7, 1, 2): C + 'creative_motor[facing=west]', (6, 1, 2): V + 'dynamo[facing=west]', (6, 1, 5): V + 'earth_stake',
            (4, 1, 3): V + 'earth_leakage_breaker[face=floor,facing=north,open=true,tripped=false]',
            (1, 1, 2): V + 'dc_motor[facing=west]', (0, 1, 2): C + 'shaft[axis=x]', (1, 1, 5): V + 'earth_stake'}

@scene('protection/lightning', (9, 6, 7))
def _():
    wood = 'minecraft:stripped_spruce_log'
    return {(8, 1, 2): C + 'creative_motor[facing=west]', (7, 1, 2): V + 'dynamo[facing=west]', (7, 1, 4): V + 'earth_stake',
            (5, 1, 2): wood, (5, 2, 2): wood, (5, 3, 2): V + 'wire_connector[facing=up]',
            (2, 1, 2): V + 'electric_heater[facing=north]', (1, 1, 2): 'create:andesite_casing',
            (1, 1, 1): V + 'surge_arrester[face=wall,facing=north,spent=false]', (0, 1, 3): V + 'earth_stake',
            (4, 1, 5): wood, (4, 2, 5): wood, (4, 3, 5): 'minecraft:lightning_rod[facing=up]', (2, 1, 5): V + 'earth_stake'}

@scene('machines/electromagnet', (7, 4, 5))
def _():
    return {(3, 1, 2): C + 'depot', (3, 2, 2): V + 'electromagnet[facing=down]',
            (2, 2, 2): C + 'andesite_funnel[facing=west,extracting=true]', (2, 1, 2): C + 'depot',
            (5, 1, 3): V + 'knife_switch[face=floor,facing=west]', (6, 1, 1): V + 'lead_acid_battery[facing=west]'}

@scene('machines/lifting_magnet', (7, 7, 6))
def _():
    return {(3, 1, 2): 'minecraft:iron_block', (3, 5, 2): C + 'rope_pulley[axis=x]', (4, 5, 2): C + 'creative_motor[facing=west]',
            (3, 4, 2): V + 'lifting_magnet[facing=down,magnetized=false]',
            (6, 1, 4): V + 'lead_acid_battery[facing=west]', (4, 1, 4): V + 'knife_switch[face=floor,facing=south]',
            (2, 1, 4): V + 'knife_switch[face=floor,facing=south]'}

@scene('instruments/watt_hour_meter', (7, 3, 5))
def _():
    return {(6, 1, 2): C + 'creative_motor[facing=west]', (5, 1, 2): V + 'dynamo[facing=west]',
            (3, 1, 2): V + 'watt_hour_meter[face=floor,facing=north]', (1, 1, 2): V + 'electric_heater[facing=south]',
            (3, 1, 3): 'minecraft:comparator[facing=north]', (3, 1, 4): 'minecraft:redstone_lamp'}

@scene('radio/morse_tape', (7, 3, 5))
def _():
    m = {(1, 1, 2): V + 'tape_transmitter[facing=north]', (1, 1, 3): C + 'creative_motor[facing=north]',
         (5, 1, 2): V + 'morse_register[facing=north]'}
    for x in (2, 3, 4):
        m[(x, 1, 2)] = 'minecraft:redstone_wire[east=side,west=side,north=none,south=none,power=0]'
    return m

if __name__ == '__main__':
    for name, (size, blocks) in SCENES.items():
        structure(name, size, blocks)
