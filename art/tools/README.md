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
