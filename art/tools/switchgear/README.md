# Switchgear art tools

- `gen_switchgear.py` writes the knife switch, fuse box (+ blown) and fuse item: the `.bbmodel`
  sources in `art/`, the exported JSON models and the 16 px textures. Needs Pillow.
  `python3 art/tools/switchgear/gen_switchgear.py`
- `render.mjs` + `render.html` render the exported JSON to `art/renders/` in headless Chromium.
  `THREE_DIR=<path>/node_modules/three node art/tools/switchgear/render.mjs` (three@0.169.0, Playwright).

Editing in Blockbench directly is fine too; the `.bbmodel` files carry embedded textures and the
texture IDs match the JSON keys, so a Blockbench export reproduces the committed JSON.
If you do, the generator no longer reflects the model, so stop using it for that model.
