# Dynamo and DC motor (art/machines)

| Model | Static | Rotor partial | Texture |
|---|---|---|---|
| Dynamo | `models/block/dynamo.json` | `models/block/dynamo/rotor.json` | `textures/block/dynamo.png` (128x128 atlas) |
| DC motor | `models/block/dc_motor.json` | `models/block/dc_motor/rotor.json` | `textures/block/dc_motor.png` (128x128 atlas) |

- Both face NORTH. The shaft runs north-south (z axis) through a clear 4x4 hole at x,y 6..10, so Create's shaft model (6,6,0 to 10,10,16) fits without touching anything.
- Rotor pivot: block centre (8, 8, 8), spinning around the z axis. Each rotor is the armature plus brass commutator; it is left out of the static model.
- The rotor clears every static part at all angles (checked by `art/tools/check_model.py`).
- Static models use `parent: block/block` for display transforms. Partials have no parent.
- Blockbench sources: `art/dynamo.bbmodel`, `art/dynamo_rotor.bbmodel`, `art/dc_motor.bbmodel`, `art/dc_motor_rotor.bbmodel` (texture embedded). They load in Blockbench (checked in web.blockbench.net) and its Java export matches the committed JSON.

## Regenerating

```sh
python3 art/tools/gen_machines.py                 # writes bbmodels, JSON models and atlases
python3 art/tools/check_model.py <block.json> <rotor.json>
THREE_DIR=<path>/node_modules/three node art/tools/render.mjs art/renders/<name> <tex.png> <block.json> <rotor.json>
```

Renders: `<name>-front` (north face), `-iso_nw`, `-iso_se`, `-top`, and `-partial` (rotor alone). The grey bar is a stand-in for Create's shaft.
