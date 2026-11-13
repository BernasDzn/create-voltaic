# Power transformer (art/transformer, brief section 11)

| Part | File |
|---|---|
| Static multiblock model | `models/block/power_transformer.json` |
| Overload variant | `models/block/power_transformer_hot.json` (parents the normal model, swaps texture `#1` only) |
| Tap handle partial | `models/block/power_transformer/tap_handle.json` |
| Item model | `models/item/power_transformer.json` (parents the block model, display transforms shrink it to one block) |
| Textures | `textures/block/power_transformer.png` (128x128 main atlas: tank, fittings, handle), `power_transformer_radiator.png` and `power_transformer_radiator_hot.png` (128x128 radiator atlas, normal and overload) |
| Blockbench sources | `art/power_transformer.bbmodel`, `art/power_transformer_hot.bbmodel`, `art/power_transformer_tap_handle.bbmodel` (textures embedded) |

## Geometry

- Fixed multiblock, 2 wide (X) x 2 tall (Y) x 2 deep (Z), facing NORTH. One model anchored on the
  controller, the bottom-front block at the low-X (west) corner; every element stays inside
  X 0..32, Y 0..32, Z 0..32 (checked by the generator). Note that seen from the front, west is on the
  viewer's right.
- Contents: two black I-beam skid runners and a bolted base flange; a green welded tank (X 7.5..24.5,
  Y 3..22, Z 4..28) with a bolted lid, rear stiffener ribs and four lifting lugs; a corrugated
  pressed-steel radiator bank on each side (ten fins between top and bottom headers, piped into the
  tank); on the lid three short brown-porcelain LV bushings at the front (Z 6.75), three tall white
  HV bushings with four rain sheds each in the middle (Z 14, reaching exactly Y 32), and at the back
  the conservator drum on two saddles, with a Buchholz relay in its feed pipe, an oil sight glass on
  the west end, a filler cap and a silica-gel breather on the east end. On the front: the tap-changer
  housing with a brass position plate and five marks (the last in red), an enamel rating plate, a
  brass drain valve with a red handwheel and a copper earth terminal.

## Tap handle partial

- **Pivot: (12.5, 11.5, 1.75)** in model units (the hub centre on the front of the tank). It rotates
  about the **Z axis**.
- The partial is modelled at **tap position 0**. Code adds `30 * tap` degrees for taps 0..4
  (0, 30, 60, 90, 120 deg), rotating positively about +Z (X towards Y, the same sense as a model
  `"rotation": {"axis": "z", "angle": +a}`), around the pivot. The five dial marks are placed at
  22.5 + 30k degrees from +X, exactly where the lever points at each tap, so position 0 points
  up and to the viewer's left (east) and position 4 up and to the viewer's right.
- The handle clears every static part at all five positions (checked by the generator).
  `-tap.png` shows position 0, `-tap120.png` position 4.

## Hot variant

`power_transformer_hot.json` is only `{"parent": "voltaic:block/power_transformer", "textures": {"1": ...radiator_hot}}`.
The radiator fins and headers are the only elements on texture `#1`, so swapping it scorches just the
radiators: paint darkened to brown-black, blistered and flaking, with an orange heat tint and a wavy
shimmer band that strengthen towards the top header, where the hottest oil collects. Switch the
blockstate (or the rendered model) to it when the transformer is overloaded.

## Notes for code

- **No cullface** on any face: the neighbouring cells are the structure's own (invisible) blocks.
  Those blocks should be non-occluding (`noOcclusion()`), so they don't cull or darken this model.
- `ambientocclusion` is false, because most faces lie outside the controller's cell.
- The controller's render bounding box must cover the whole 2x2x2 volume, or the tap handle partial
  pops out when the controller cell is off-screen.
- The item model halves each vanilla display scale and subtracts `R * S * (8, 8, 8)` from the
  translation, because the machine's centre is half a block off a normal block's centre on every axis.

## Regenerating and checking

```sh
python3 art/tools/gen_transformer.py          # also checks bounds and handle clearance
A=mod/src/main/resources/assets/voltaic
export THREE_DIR=<path>/node_modules/three    # npm i three@0.169.0
ITEM=$A/models/item/power_transformer.json VIEWS=front,iso_nw,iso_se,back,partial,gui,tap \
  node art/tools/render_transformer.mjs art/renders/power_transformer \
  $A/models/block/power_transformer.json $A/models/block/power_transformer/tap_handle.json
VIEWS=tap PARTIAL_ANGLE=120 SUFFIX=120 node art/tools/render_transformer.mjs art/renders/power_transformer \
  $A/models/block/power_transformer.json $A/models/block/power_transformer/tap_handle.json
VIEWS=front,iso_nw,iso_se,back node art/tools/render_transformer.mjs art/renders/power_transformer_hot \
  $A/models/block/power_transformer_hot.json $A/models/block/power_transformer/tap_handle.json
```

Renders: `-front`, `-iso_nw`, `-iso_se`, `-back` (white lines are the 1-block grid of the 2x2x2
footprint, the yellow box is the controller), `power_transformer_hot-*` (same views, overload paint),
`-partial` (tap handle alone), `-tap` / `-tap120` (close-ups at tap 0 and tap 4) and `-gui` (item
model in an inventory slot).

The `.bbmodel` files were loaded in web.blockbench.net (Java Block format) and its Java export matches
the committed JSON element for element (198 static and 5 handle cubes; positions, rotations, UVs and
texture slots). `-blockbench.png` is a screenshot of the static model open in Blockbench.
