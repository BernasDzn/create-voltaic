#!/usr/bin/env python3
"""Writes the Ponder scene schematics (vanilla structure NBT, gzipped) for Create: Voltaic.

Run from the repo root:  python3 tools/ponder/gen_schematics.py
Output: mod/src/main/resources/assets/voltaic/ponder/<scene>.nbt
"""
import gzip
import os
import struct

DATA_VERSION = 3955  # Minecraft 1.21.1
OUT = 'mod/src/main/resources/assets/voltaic/ponder'

# --- a minimal NBT writer -------------------------------------------------------
TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND = 3, 8, 9, 10


class Int(int):
    pass


def _name(s):
    b = s.encode('utf-8')
    return struct.pack('>H', len(b)) + b


def _tag_type(v):
    if isinstance(v, dict):
        return TAG_COMPOUND
    if isinstance(v, list):
        return TAG_LIST
    if isinstance(v, str):
        return TAG_STRING
    if isinstance(v, int):
        return TAG_INT
    raise TypeError(v)


def _payload(v):
    t = _tag_type(v)
    if t == TAG_INT:
        return struct.pack('>i', v)
    if t == TAG_STRING:
        return _name(v)
    if t == TAG_LIST:
        inner = _tag_type(v[0]) if v else TAG_COMPOUND
        return struct.pack('>bi', inner, len(v)) + b''.join(_payload(x) for x in v)
    out = b''
    for k, x in v.items():
        out += struct.pack('>b', _tag_type(x)) + _name(k) + _payload(x)
    return out + b'\x00'


def write_nbt(path, root):
    data = struct.pack('>b', TAG_COMPOUND) + _name('') + _payload(root)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with gzip.open(path, 'wb') as f:
        f.write(data)


# --- structures -----------------------------------------------------------------
class Structure:
    def __init__(self, size):
        self.size = size
        self.palette = []
        self.blocks = []

    def set(self, pos, name, **props):
        key = {'Name': name}
        if props:
            key['Properties'] = {k: str(v).lower() for k, v in props.items()}
        if key not in self.palette:
            self.palette.append(key)
        self.blocks.append({'pos': list(pos), 'state': self.palette.index(key)})

    def floor(self, name):
        for x in range(self.size[0]):
            for z in range(self.size[2]):
                self.set((x, 0, z), name)

    def write(self, scene):
        write_nbt(os.path.join(OUT, scene + '.nbt'), {
            'DataVersion': DATA_VERSION,
            'size': list(self.size),
            'palette': self.palette,
            'blocks': self.blocks,
            'entities': [],
        })


def dynamo_circuit():
    s = Structure((5, 3, 5))
    s.floor('minecraft:smooth_stone')
    s.set((4, 1, 2), 'create:creative_motor', facing='west')
    s.set((3, 1, 2), 'voltaic:dynamo', facing='west')
    s.set((2, 1, 2), 'voltaic:knife_switch', facing='west', open='true')
    s.set((1, 2, 2), 'minecraft:dark_oak_planks')
    s.set((1, 1, 2), 'voltaic:incandescent_lamp', light=0, lit='false')
    s.write('dynamo/circuit')


def ac_power():
    # controllers only: machine frames are invisible, and Ponder needs no collision
    s = Structure((9, 4, 5))
    s.floor('minecraft:smooth_stone')
    s.set((8, 1, 2), 'create:andesite_casing')
    s.set((8, 2, 2), 'create:creative_motor', facing='west')
    s.set((7, 2, 2), 'voltaic:alternator', facing='east')
    s.set((3, 1, 1), 'voltaic:power_transformer', facing='north', tap=2, hot='false')
    s.set((1, 1, 2), 'voltaic:induction_motor', facing='west')
    s.set((0, 1, 2), 'create:shaft', axis='x')
    s.write('alternator/ac_power')


if __name__ == '__main__':
    dynamo_circuit()
    ac_power()
    print('wrote', OUT)
