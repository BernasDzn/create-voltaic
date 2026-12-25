# Art tools

- `gen_instruments.py`: regenerates the instrument models (ammeter, voltmeter, gauge needle,
  multimeter), their textures and the `.bbmodel` sources. `python3 art/tools/gen_instruments.py`
  from the repo root. If you edit the models in Blockbench instead, export over the JSON and stop
  using the script for that model.
- `render/`: a small three.js renderer for Java block/item models, used for `art/renders/`.
  It applies Minecraft face shading, per-face UVs, element rotations, texture variables and
  display transforms. Run:
  `npm i three@0.169.0` somewhere, then
  `node art/tools/render/render.mjs <that>/node_modules/three/build art/tools/render/instruments-jobs.json`
  (set `PLAYWRIGHT` to the playwright package path if it is not resolvable).
- `heater/heater.py`: regenerates the electric heater (cold, heated, superheated), its item model,
  the `heater_*` textures and the `.bbmodel` sources. Renders: `node art/tools/render/render.mjs
  <three>/build art/tools/heater/render-jobs.json`. The glow variants mark the coil elements with
  `"shade": false` and `neoforge_data` full-bright; Blockbench drops `neoforge_data` on export.
- `battery_bank/battery_bank.py`: regenerates the battery bank partials (busbars, state-of-charge
  gauge), their textures and `.bbmodel` sources; uses `storage/common.py`. Render with
  `render/battery-bank-jobs.json`. The renderer also takes per-part `offset` and `hide`, and a
  `grid` of block outlines, for multi-block scenes. Notes: `art/renders/battery_bank-NOTES.md`.
- `gen_station_dynamo.py`: regenerates the station dynamo multiblock (model, rotor partial, item model,
  atlas, `.bbmodel` sources). `render_multiblock.mjs` renders multiblocks with a 1-block grid and the
  item GUI view; `check_model.py` takes `--bounds/--pivot/--hole-z` for multiblocks. See
  `art/renders/station_dynamo-NOTES.md`.
- `switchboard/gen_switchboard.py`: circuit breaker (+ tripped, lever partial), synchroscope
  (+ needle partial) and frequency meter. Reuses the meter case from `gen_instruments.py`.
  Renders: `art/tools/render/switchboard-jobs.json` (the renderer now also takes `rotateX`).
- `gen_transformer.py`: regenerates the power transformer multiblock (model, hot variant, tap handle
  partial, item model, both atlases, `.bbmodel` sources). `render_transformer.mjs` renders
  multi-texture multiblocks (resolves texture variables through the parent chain, so variants
  render too). See `art/renders/power_transformer-NOTES.md`.
- `gen_ac_machines.py`: regenerates the induction motor (+ rotor partial) and the mercury-arc
  rectifier (`rectifier`, `rectifier_on`). Notes in `art/renders/ac-machines-NOTES.md`.
- `ac_machines/render.mjs`: renderer with cutout and depth-sorted translucent faces, full-bright faces
  and posed partials. Usage at the top of the file.
- `defight.py`: run it last, after any generator. It moves overlapping faces in one plane 0.03 px apart, so
  they don't shimmer in game; `--check` only lists the models that need it.
- `center_icons.py`: run it last too, after `defight.py`. It draws every item in its inventory slot the way the
  game does and moves it to the middle (`display.gui` of a 3D item, whole pixels of a sprite), and shrinks an icon
  that would spill over the slot. `--check` only lists the ones that are off, `--sheet icons.png` draws them all.
  Needs numpy and Pillow.
- `check_model.py`: set `NO_SHAFT=1` for blocks without a shaft.
- `gen_arc_furnace.py`: the arc furnace multiblock (static model, `electrodes` and `glow`
  partials, item model, atlas, `.bbmodel` sources) plus overlap, z-fighting and electrode-travel
  checks. Renders: `art/tools/render/arc-furnace-jobs.json`.
- `control/gen_control.py`: relay, contactor and solenoid switch, each with an `_on` variant
  (whole static models, no partials), their `control_*` textures and `.bbmodel` sources. It checks
  outline boxes, stud centres and contact gaps itself. Renders: `art/tools/render/control-jobs.json`.
  Notes: `art/renders/control-NOTES.md`.
- `pcb/gen_pcb.py`: card frame (`card_frame`, `card_frame_ok`, `card_frame_burnt`), drafting table, and the
  `blank_circuit_card` / `circuit_card` item textures and models; checks post anchors, card seating and
  board support itself. Renders: `art/tools/render/pcb-jobs.json`. Notes: `art/renders/pcb-NOTES.md`.
- `pcb/gen_pcb_a.py`: PCB line batch A: CNC router (+ gantry, spindle and shaft-stub partials), laminator
  (+ two roller partials), UV exposure unit (closed, open, lit), creative PCB table, and the photomask /
  acetate film / photoresist roll items. Checks travel, roller sweeps, anchors and the board volume itself.
  Renders: `art/tools/render/pcb-a-jobs.json`. Notes: `art/renders/pcb_a-NOTES.md`.
- `capacitor/gen_capacitor_bank.py`: the capacitor bank (`capacitor_bank`, `capacitor_bank_1` .. `_4`, one per
  `steps` value; whole static models), its item model, the `capacitor_*` textures and `.bbmodel` sources. Checks
  anchors, lamp/contactor states and strap runs itself. Renders: `art/tools/render/capacitor-jobs.json`.
  Notes: `art/renders/capacitor_bank-NOTES.md`.
- `mounts/gen_mounts.py`: wall and ceiling variants of the upright blocks (`Placement.UPRIGHT`): `horn_speaker_wall`,
  `horn_speaker_ceiling`, `oscilloscope_wall`, `oscilloscope_ceiling`. Derived from the committed floor models (same
  frame, so posts, mouth and screen stay put; only the stand becomes a bracket). Rerun after changing a floor model.
