"""The quarter turns of blocks that can be turned on the spot with a wrench.

    python3 turns.py

A blockstate file turns a model about X, then about Y. That is enough on a floor or a ceiling, but not for a block that
is turned on its wall, so there each turn has a small model of its own: the plain one with a `transform`. This writes
those models (`_turn1` to `_turn3`) and the blockstate files that use them. Run it after a family has written a new
blockstate file or a model with a new name; it starts from the unturned variants and can be run again at any time.

The turns are the same as in util/Placement.java; the GameTest terminalsSitOnPosts holds the two against each other.
"""
import json
import os

ASSETS = os.environ.get('KIT_ASSETS') or os.path.join(os.path.dirname(__file__), '../../../mod/src/main/resources/assets/voltaic')
CARDINAL = {'north': 0, 'east': 90, 'south': 180, 'west': 270}

# hang flat on a wall. Modelled on the wall: turned about Z; modelled lying on the floor: about Y
ON_WALL = ('ammeter', 'voltmeter', 'frequency_meter', 'synchroscope', 'reactor_gauge', 'circuit_breaker', 'earth_leakage_breaker',
           'fuse_box', 'relay', 'contactor', 'solenoid_switch', 'surge_arrester', 'voltage_regulator', 'outstation',
           'led_pilot_light', 'creative_dc_source', 'creative_ac_source', 'creative_current_source', 'creative_three_phase_source',
           'creative_electronic_load', 'creative_rf_generator', 'creative_function_generator')
ON_FLOOR = ('knife_switch', 'circuit_board')
HALF = ('led_pilot_light',)  # the same again after half a turn


def read(path):
    with open(os.path.join(ASSETS, path)) as f:
        return json.load(f)


def write(path, what):
    f = os.path.join(ASSETS, path)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    with open(f, 'w') as out:
        json.dump(what, out, indent=2)
        out.write('\n')


def turned(model, axis, turn):
    """The name of `model` turned clockwise as one looks at its front (about Z) or from above (about Y)."""
    if not turn:
        return model
    name = f'{model}_turn{turn}'
    write(f'models/{name.split(":")[1]}.json', {
        'parent': model, 'transform': {'origin': 'center', 'rotation': {axis: 90 * turn if axis == 'z' else -90 * turn}}})
    return name


def rotated(model, x, y):
    return {'model': model, **({'x': x} if x % 360 else {}), **({'y': y % 360} if y % 360 else {})}


def surface(name, axis):
    path, turns = f'blockstates/{name}.json', 2 if name in HALF else 4
    d = read(path)
    multi = 'multipart' in d
    states = [(p['when'], p['apply']) for p in d['multipart']] if multi else \
        [(dict(q.split('=') for q in k.split(',')), v) for k, v in d['variants'].items()]
    out = []
    for when, v in states:
        if when.get('turn', '0') != '0':
            continue
        when = {k: q for k, q in when.items() if k != 'turn'}
        if when['face'] != 'wall':
            out.append((when, v))
            continue
        for t in range(turns):
            out.append(({**when, 'turn': str(t)}, {**v, 'model': turned(v['model'], axis, t)}))
    write(path, {'multipart': [{'when': w, 'apply': v} for w, v in out]} if multi else
          {'variants': {','.join(f'{k}={q}' for k, q in w.items()): v for w, v in out}})


def anywhere(model, hangs, up=None):
    """(facing, turn, variant) of a block that goes on all six faces; `up`: a model of its own for pointing up."""
    for t in range(4):
        for facing in ('down', 'up'):
            if facing == 'up' and up:
                yield facing, t, rotated(up, 0, 90 * t)
            elif (facing == 'down') == hangs:
                yield facing, t, rotated(model, 0, 90 * t)
            else:  # upside down, clockwise is the other way
                yield facing, t, rotated(model, 180, -90 * t)
        for facing, y in CARDINAL.items():
            yield facing, t, rotated(turned(model, 'y', t), 90, y + (180 if hangs else 0))


def wire_connector():
    write('blockstates/wire_connector.json', {'variants': {
        f'facing={f},turn={t}': v for f, t, v in anywhere('voltaic:block/wire_connector', False)}})


def magnets():
    for name, states in (('electromagnet', {'burnt=false': '', 'burnt=true': '_burnt'}),
                         ('lifting_magnet', {f'burnt={b},magnetized={m}': ('_on' if m == 'true' else '') + ('_burnt' if b == 'true' else '')
                                             for b in ('false', 'true') for m in ('false', 'true')})):
        write(f'blockstates/{name}.json', {'variants': {
            f'facing={f},turn={t},{key}': v for key, end in states.items()
            for f, t, v in anywhere(f'voltaic:block/{name}{end}', True, f'voltaic:block/{name}_floor{end}')}})


def lamp():
    """Socket, filament and glass in one model for each bulb and glow. As the parts of a multipart file, the game would
    keep a list of all parts of all bulbs for each of the thousands of states."""
    out = {f'facing={f},turn={t},bulb=none': v for f, t, v in anywhere('voltaic:block/incandescent_lamp', True)}
    for size, bulbs in (('small', ('12v_10w',)), ('standard', ('120v_60w', '240v_60w')), ('large', ('120v_100w', '240v_100w'))):
        for glow in ('cold', 'dim', 'lit', 'burnt'):
            name = f'block/lamp/{size}_{glow}'
            write(f'models/{name}.json', {
                'parent': 'minecraft:block/block', 'loader': 'neoforge:composite', 'textures': {'particle': 'create:block/andesite_casing'},
                'children': {'socket': {'parent': 'voltaic:block/incandescent_lamp'},
                             'filament': {'parent': f'voltaic:block/bulb_{size}_filament_{glow}'},
                             'glass': {'parent': f'voltaic:block/bulb_{size}_glass_{glow}'}}})
            for f, t, v in anywhere('voltaic:' + name, True):
                for bulb in bulbs:
                    out[f'facing={f},turn={t},bulb={bulb},filament={glow}'] = v
    write('blockstates/incandescent_lamp.json', {'variants': out})


if __name__ == '__main__':
    for n in ON_WALL:
        surface(n, 'z')
    for n in ON_FLOOR:
        surface(n, 'y')
    wire_connector()
    magnets()
    lamp()
