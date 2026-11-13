# Induction motor and mercury-arc rectifier (art/ac-machines)

| Model | Static | Partial | Texture | Render type |
|---|---|---|---|---|
| Induction motor | `models/block/induction_motor.json` | `models/block/induction_motor/rotor.json` | `textures/block/induction_motor.png` (128x128 atlas) | `minecraft:cutout` |
| Rectifier (off) | `models/block/rectifier.json` | none | `textures/block/rectifier.png` (64x64 atlas) | `minecraft:translucent` |
| Rectifier (on) | `models/block/rectifier_on.json` | none | `textures/block/rectifier_on.png` (64x64 atlas) | `minecraft:translucent` |

Item models `models/item/induction_motor.json` and `models/item/rectifier.json` just use the block model.
Everything faces NORTH; code rotates for other facings.

## induction_motor

- Squirrel-cage motor in the AC family's grey-blue enamel (the DC machines are green, so the two
  families are easy to tell apart on a shop floor).
- Shaft along z through a clear 4x4 hole at x,y 6..10, same as `dc_motor`, so Create's shaft fits.
- Static: feet and saddles, ribbed frame with cooling ribs running the full length, front end shield
  (cast plate with raised ribs, brass bearing cap and grease cup) with four vent windows on the
  diagonals, stator core with copper end windings, a sheet-steel fan cowl at the back with a slotted
  back plate, terminal box with bolted lid and brass conduit gland on the **east** side, nameplate and
  lifting eye on top.
- **Partial `induction_motor/rotor`**: pivot **(8, 8, 8)**, spins about **z**. It holds the rotor
  end rings (cast aluminium with the copper bar ends), the laminated rotor core and the 8-blade
  cooling fan. The front end ring and its copper bars show through the end-shield vents, and the fan
  shows through the cowl slots, so spinning is visible from both ends.
- The cowl back plate uses alpha-0 slots, which is why the model is `cutout`.
- `art/tools/check_model.py` passes: the rotor clears every static part at all angles, the shaft hole
  is clear, nothing leaves the block, no z-fighting.

## rectifier / rectifier_on

- Mercury-arc rectifier: a glass bulb with four glass anode arms tilted 45 degrees out of its
  shoulder (graphite anodes with copper leads at the ends), a mercury pool cathode at the bottom, a
  condensing dome on top. It stands on a riveted iron plinth (nameplate on top at the front, copper
  cathode bus to the back) with four black corner posts carrying porcelain insulators and brass
  terminals, and a steel band clamping the bulb at its widest point.
- Both variants have exactly the same elements, so a blockstate can swap the model on a `lit`/`on`
  property.
- `rectifier`: clear, pale-green glass; the arc and plasma elements are fully transparent.
- `rectifier_on`: violet-blue glass, a bright arc column from the pool upwards, a plasma glow filling
  the bulb and a glow down each arm. **Only** the glass, plasma, arc and mercury elements are
  full-bright: they set `"shade": false` and
  `"neoforge_data": {"block_light": 15, "sky_light": 15, "ambient_occlusion": false}`. The frame,
  plinth, anodes and band stay normally lit. The block itself still needs a light level in code
  (about 8-10 suits the glow).
- The bulb is built from cells on a shared grid, and faces between two glass cells are left out, so
  no inner walls show through the glass.
- `NO_SHAFT=1 python3 art/tools/check_model.py models/block/rectifier.json` passes.

## Blockbench sources

`art/induction_motor.bbmodel`, `art/induction_motor_rotor.bbmodel`, `art/rectifier.bbmodel`,
`art/rectifier_on.bbmodel` (Java Block/Item format, texture embedded). Each was loaded in
web.blockbench.net and exported again as Java JSON: same element and face counts as the committed
JSON. Blockbench's Java format has no fields for `render_type` or `neoforge_data`; if a model is
re-exported from Blockbench, add those back by hand (or regenerate with the script).

## Regenerating

```sh
python3 art/tools/gen_ac_machines.py      # bbmodels, JSON models, atlases, item models
python3 art/tools/check_model.py <block>/induction_motor.json <block>/induction_motor/rotor.json
NO_SHAFT=1 python3 art/tools/check_model.py <block>/rectifier.json
THREE=<three>/build/three.module.js node art/tools/ac_machines/render.mjs art/renders induction_motor --partial induction_motor/rotor --shaft
THREE=<three>/build/three.module.js node art/tools/ac_machines/render.mjs art/renders rectifier
THREE=<three>/build/three.module.js node art/tools/ac_machines/render.mjs art/renders rectifier_on --dark
```

Renders: `-front` (north face), `-iso_nw`, `-iso_se`, `-back`, `-top`, plus `-partial` and
`-partial_back` (rotor alone) for the motor. The grey bar in the motor renders stands in for Create's
shaft. `rectifier_on` renders on a night background with non-full-bright faces at 30 %, so the glow
reads as it would in the dark. `rectifier_brownbg-iso_nw` is the off variant on a darker background,
because the pale glass almost disappears against the default sky-blue one.
