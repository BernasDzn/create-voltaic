# Station dynamo (art/station-dynamo, brief section 8)

| Part | File |
|---|---|
| Static multiblock model | `models/block/station_dynamo.json` |
| Rotor partial (armature + commutator) | `models/block/station_dynamo/rotor.json` |
| Item model | `models/item/station_dynamo.json` (parents the block model, display transforms shrink it to one block) |
| Texture | `textures/block/station_dynamo.png` (256x256 atlas shared by block and rotor) |
| Blockbench sources | `art/station_dynamo.bbmodel`, `art/station_dynamo_rotor.bbmodel` (texture embedded) |

## Geometry

- Fixed multiblock, 3 wide (X) x 3 tall (Y) x 2 deep (Z), facing NORTH. One model anchored on the
  controller (middle block of the north face); every element stays inside X -16..32, Y -16..32, Z 0..32.
- Create's shaft enters the controller along Z through a clear 4x4 hole at X 6..10, Y 6..10, clear
  for the whole controller depth (Z 0..16), so Create's shaft model fits without touching anything.
- Rotor pivot: **(8, 8, 16)**, spinning about the Z axis. The rotor clears every static part at all
  angles (checked by `check_model.py`, see below). It carries its own short shaft stub into the closed
  rear bearing (Z 25.5..30.25).
- Contents: riveted cast-iron bedplate, front and rear pillow-block bearings, an octagonal dark-green
  yoke with black riveted end flanges and cast feet, eight field poles (copper coils + iron pole shoes),
  a brush rocker ring with eight brass brush holders and carbon brushes on the commutator, copper leads
  up the front to a slate terminal board on top with four porcelain bushings (two main terminals at
  the front, two shunt-field terminals behind), a lifting lug and an enamel nameplate on the west side.

## Notes for code

- **No cullface** on any face: the neighbouring cells are the structure's own (invisible) blocks, and
  culling against them would delete faces. Those blocks should be non-occluding (`noOcclusion()`) so
  they don't darken or cull the controller's model.
- `ambientocclusion` is false on the static model, because most faces lie outside the controller's
  cell and vanilla AO would sample the wrong blocks. The rotor partial is rendered by code anyway.
- The controller's render bounding box must cover the whole 3x3x2 volume (the block entity's
  `getRenderBoundingBox`), or the rotor will pop out when the controller cell is off-screen.
- The item model uses the block model with each display transform's scale divided by 3 and a
  translation that re-centres the machine (its centre is half a block behind a normal block's).

## Regenerating and checking

```sh
python3 art/tools/gen_station_dynamo.py
python3 art/tools/check_model.py --bounds -16,32 --pivot 8,8,16 --hole-z 0,16 \
  mod/src/main/resources/assets/voltaic/models/block/station_dynamo.json \
  mod/src/main/resources/assets/voltaic/models/block/station_dynamo/rotor.json
A=mod/src/main/resources/assets/voltaic
THREE_DIR=<path>/node_modules/three ITEM=$A/models/item/station_dynamo.json \
  node art/tools/render_multiblock.mjs art/renders/station_dynamo $A/textures/block/station_dynamo.png \
  $A/models/block/station_dynamo.json $A/models/block/station_dynamo/rotor.json
```

Renders: `-front`, `-iso_nw`, `-iso_se`, `-back` (white lines are the 1-block grid of the 3x3x2
footprint, the yellow box is the controller block, the grey bar stands in for Create's shaft),
`-front_rotor30` (rotor turned 30 degrees), `-partial` (rotor alone) and `-gui` (item model in an
inventory slot, outlined).

The `.bbmodel` files were loaded in web.blockbench.net (Java Block format) and its Java export
matches the committed JSON element for element (positions, rotations, UVs).
