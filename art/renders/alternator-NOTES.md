# Three-phase alternator (art/alternator, brief section 10)

| Part | File |
|---|---|
| Static multiblock model | `models/block/alternator.json` |
| Rotor partial (pole wheel + slip rings + exciter armature) | `models/block/alternator/rotor.json` |
| Item model | `models/item/alternator.json` (parents the block model, display transforms shrink it to one block) |
| Texture | `textures/block/alternator.png` (256x256 atlas shared by block and rotor) |
| Blockbench sources | `art/alternator.bbmodel`, `art/alternator_rotor.bbmodel` (texture embedded) |
| Generator | `art/tools/gen_alternator.py` |

## Geometry

- Fixed multiblock, 3 wide (X) x 3 tall (Y) x 2 deep (Z), facing NORTH, same footprint and anchor as
  the station dynamo. One model on the controller (middle block of the north face); every element
  stays inside X -16..32, Y -16..32, Z 0..32.
- Create's shaft enters the controller along Z through a clear 4x4 hole at X 6..10, Y 6..10, clear
  for the whole controller depth (Z 0..16). Behind Z 16 the rotor has a solid hub and its own shaft
  stub into the rear bearing.
- Rotor pivot: **(8, 8, 16)**, spinning about Z. The rotor clears every static part at all angles
  (`check_model.py`, below).
- Front to back: outboard pedestal bearing (Z 0.5..2.5); a small four-pole **exciter** dynamo
  overhung on the shaft (commutator, two brass brush holders, grey-blue yoke on an iron foot);
  two **slip rings** on a mica sleeve with brushes hanging from an insulated bar on an iron post;
  copper field leads from the exciter brushes to the slip-ring brush bar; then the **main machine**:
  octagonal grey-blue stator frame with ventilation louvres and black riveted end rings, a 16-sided
  laminated core with the three-phase end turns (phase-coloured tape: red, yellow, blue) at both
  ends, and inside it a **16-pole salient pole wheel** (iron poles, copper field coils, laminated
  pole shoes). Three tall brown-glazed porcelain HV bushings (one per phase, three sheds each,
  twice the height of the station dynamo's LV bushings) on a terminal box on top; a rear end shield
  with three arms; rear pillow-block bearing; riveted black bedplate; cast feet.
- Distinct from the station dynamo: grey-blue enamel instead of green, no commutator on the main
  machine (only the exciter's small one), slip rings instead, open ends showing the pole ring.

## Exception to the texel-density rule

The two rating plates (west and east flanks) read **"3~ 2400 V / 50 Hz"**, which needs a 3x5 pixel
font. Their outward faces only are painted at 4x density (64 px per block); everything else is 16 px
per block. If that looks off in game, set `PLATE_DENSITY = 1` in the generator and the plates fall
back to the generic "lettering" dots.

## Notes for code

- **No cullface** on any face: the neighbouring cells are the structure's own invisible blocks.
  Those blocks should be non-occluding (`noOcclusion()`).
- `ambientocclusion` is false on the static model (most faces lie outside the controller's cell).
- The controller's render bounding box must cover the whole 3x3x2 volume, or the rotor pops out
  when the controller cell is off-screen.
- 16 poles: Minecraft only allows 0, +-22.5 and +-45 degree element rotations, so the pole ring uses
  every allowed angle on the E/W and N/S spokes. The pattern repeats every 22.5 degrees, which the
  rotor's rotation code doesn't need to know about.

## Regenerating and checking

```sh
python3 art/tools/gen_alternator.py
A=mod/src/main/resources/assets/voltaic
python3 art/tools/check_model.py --bounds -16,32 --pivot 8,8,16 --hole-z 0,16 \
  $A/models/block/alternator.json $A/models/block/alternator/rotor.json
THREE_DIR=<path>/node_modules/three ITEM=$A/models/item/alternator.json \
  node art/tools/render_multiblock.mjs art/renders/alternator $A/textures/block/alternator.png \
  $A/models/block/alternator.json $A/models/block/alternator/rotor.json
```

Renders: `-front`, `-iso_nw`, `-iso_se`, `-back` (white lines are the 1-block grid of the 3x3x2
footprint, the yellow box is the controller block, the grey bar stands in for Create's shaft),
`-front_rotor11` (rotor turned 11.25 degrees), `-partial` (rotor alone) and `-gui` (item model in an
inventory slot). `render_multiblock.mjs` and the multiblock flags of `check_model.py` come from the
`art/station-dynamo` branch.

Both `.bbmodel` files were loaded in web.blockbench.net (Java Block format) through Playwright: all
154 static and 106 rotor elements load with the embedded texture and no texture errors, and
Blockbench's own Java export gives the same element count. `-blockbench.png` is that viewport.
