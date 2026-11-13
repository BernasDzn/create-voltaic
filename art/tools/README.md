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
- `gen_station_dynamo.py`: regenerates the station dynamo multiblock (model, rotor partial, item model,
  atlas, `.bbmodel` sources). `render_multiblock.mjs` renders multiblocks with a 1-block grid and the
  item GUI view; `check_model.py` takes `--bounds/--pivot/--hole-z` for multiblocks. See
  `art/renders/station_dynamo-NOTES.md`.
