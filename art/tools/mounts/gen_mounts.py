"""Wall and ceiling variants of upright blocks (Placement.UPRIGHT): the horn speaker and the
oscilloscope. Each variant is derived from the committed floor model: it keeps every element in
the same place (so terminal posts, the horn mouth and the scope screen don't move) and swaps the
floor stand for a bracket. Run from the repo root: python3 art/tools/mounts/gen_mounts.py
"""
import copy
import json
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(__file__), '..', 'create_style'))
from style import auto_uv, clamp_uv  # noqa: E402

MODELS = 'mod/src/main/resources/assets/voltaic/models/block'
FACES = ('north', 'south', 'east', 'west', 'up', 'down')
IRON = 'create:block/industrial_iron_block'


def load(name):
    with open(os.path.join(MODELS, name + '.json')) as fh:
        return json.load(fh)


def box(name, f, t, tex, faces=FACES):
    el = {'name': name, 'from': list(f), 'to': list(t), 'faces': {}}
    for fc in faces:
        el['faces'][fc] = {'uv': [round(v, 4) for v in clamp_uv(auto_uv(fc, f, t))], 'texture': '#' + tex}
    return el


def variant(base, name, drop, add, open_down=()):
    """base minus elements whose name starts with any of drop, plus add; the elements named in
    open_down get a down face (the stand under them is gone)."""
    m = copy.deepcopy(load(base))
    m['elements'] = [e for e in m['elements'] if not any(e.get('name', '').startswith(d) for d in drop)]
    for e in m['elements']:
        if e.get('name') in open_down and 'down' not in e['faces']:
            up = e['faces']['up']
            e['faces']['down'] = {'uv': list(up['uv']), 'texture': up['texture']}
    m['textures'].setdefault('iron', IRON)
    m['elements'] += add
    m.pop('display', None)
    with open(os.path.join(MODELS, name + '.json'), 'w') as fh:
        json.dump(m, fh, indent=2)
        fh.write('\n')
    check(name, m)


def check(name, m):
    for e in m['elements']:
        f, t = e['from'], e['to']
        assert all(-16 <= v <= 32 for v in f + t), (name, e.get('name'))
        assert all(t[i] >= f[i] for i in range(3)), (name, e.get('name'))
        for fc, face in e['faces'].items():
            assert face['texture'][1:] in m['textures'], (name, e.get('name'), fc)
    print('ok', name, len(m['elements']), 'elements')


def horn():
    stand = ('base', 'saddle')
    # wall: the base plate and saddle go; an iron mounting plate behind the driver, bolted to the
    # wall, takes the magnet's place, so the horn points straight out of the wall
    variant('horn_speaker', 'horn_speaker_wall', stand + ('magnet',), [
        box('wall_plate', (4, 3, 15.5), (12, 11, 16), 'iron'),
        box('wall_bolt_top', (7.25, 11, 15), (8.75, 12, 16), 'iron', ('north', 'east', 'west', 'up', 'down')),
        box('wall_bolt_bottom', (7.25, 2, 15), (8.75, 3, 16), 'iron', ('north', 'east', 'west', 'up', 'down')),
    ], open_down=('driver',))
    # ceiling: hung on a rod from a ceiling rose, clear of the two posts on the casing top
    variant('horn_speaker', 'horn_speaker_ceiling', stand, [
        box('hanger_rod', (7.25, 13, 11.5), (8.75, 15.5, 13), 'iron', ('north', 'south', 'east', 'west')),
        box('ceiling_rose', (6, 15.5, 10), (10, 16, 14.5), 'iron'),
    ], open_down=('driver',))


def scope():
    # wall: hangs from a wall hook by its carry handle, its back resting on the wall
    variant('oscilloscope', 'oscilloscope_wall', (), [
        box('hook_plate', (6.5, 12.5, 15.5), (9.5, 16, 16), 'iron'),
        box('hook_arm', (7.5, 15, 8.5), (8.5, 16, 15.5), 'iron', ('east', 'west', 'up', 'down', 'north')),
        box('hook_tip', (7.5, 13.5, 7.5), (8.5, 16, 8.5), 'iron'),
    ])
    # ceiling: a hook round the handle bar on a rod from a ceiling rose
    variant('oscilloscope', 'oscilloscope_ceiling', (), [
        box('hook_front', (7.5, 13.5, 7.75), (8.5, 15, 8.5), 'iron'),
        box('hook_bottom', (7.5, 13.5, 8.5), (8.5, 14, 10.25), 'iron', ('east', 'west', 'down', 'south')),
        box('hook_rod', (7.5, 15, 8.5), (8.5, 15.5, 9.5), 'iron', ('north', 'south', 'east', 'west')),
        box('ceiling_rose', (6.5, 15.5, 7.5), (9.5, 16, 10.5), 'iron'),
    ])


if __name__ == '__main__':
    horn()
    scope()
