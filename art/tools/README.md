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
- `battery_bank/battery_bank.py`: regenerates the battery bank partials (busbars, state-of-charge
  gauge), their textures and `.bbmodel` sources; uses `storage/common.py`. Render with
  `render/battery-bank-jobs.json`. The renderer also takes per-part `offset` and `hide`, and a
  `grid` of block outlines, for multi-block scenes. Notes: `art/renders/battery_bank-NOTES.md`.
