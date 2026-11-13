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
- `gen_ac_machines.py`: regenerates the induction motor (+ rotor partial) and the mercury-arc
  rectifier (`rectifier`, `rectifier_on`). Notes in `art/renders/ac-machines-NOTES.md`.
- `ac_machines/render.mjs`: renderer with cutout and depth-sorted translucent faces, full-bright faces
  and posed partials. Usage at the top of the file.
- `check_model.py`: set `NO_SHAFT=1` for blocks without a shaft.
