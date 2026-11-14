# Create-style model tools

Read `art/CREATE_STYLE.md` first.

- `style.py`: shared library (palette, texture painters, `Model` builder with world-aligned auto UV,
  `post` / `post_side` terminal posts that return their anchors). Don't change existing behaviour here
  without checking every `gen_*.py`; add new shared textures to `write_shared_textures()`.
- `gen_create_style.py`: batch 0 (DC motor, ammeter, voltmeter, capacitor bank). Copy its pattern:
  one `gen_<group>.py` per batch, `from style import *`, write to `ORIG` (the mod's models/block).
- Batch-specific textures go in `textures/block/style/<group>_*.png`, so batches don't collide.
- Keep partial names, pivots, shaft bores and any renderer-used positions. Where you move a terminal
  post, update `terminalAnchor` / `portAnchor` in the block class (`placement().pixel(state, x, y, z)`).
- Render: get Create's textures for reference rendering only (never commit them):
  `curl -o create.jar https://maven.createmod.net/com/simibubi/create/create-1.21.1/6.0.10-280/create-1.21.1-6.0.10-280-slim.jar && unzip -q create.jar 'assets/create/textures/*' -d createref`
  then `npm i three@0.169.0` somewhere and
  `THREE=<three>/build/three.module.js CREATE_ASSETS=createref/assets node art/tools/create_style/render.mjs <out> <model> --views front,iso_nw,iso_se`
  (`MODEL_ROOT` overrides the models dir; `--partial name/part` poses partials).
