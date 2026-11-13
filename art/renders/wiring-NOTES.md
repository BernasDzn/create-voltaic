# art/wiring notes

All models face NORTH, coordinates in model pixels (0..16).
Regenerate everything with `python3 art/tools/wiring/gen_wiring.py`; re-render the
screenshots with `node art/tools/wiring/render.mjs art/renders block/wire_connector ...`
(needs `THREE=<path to three/build/three.module.js>`; Playwright's Chromium is used).
Renders: `front`, `back`, `below`, `top` and a `close` view per model; the grey
wireframe is the 16 px block outline.

## wire_connector (block)
- Pin insulator: enamelled steel base plate 6x1x6 with brass bolts, galvanised pin,
  white glazed porcelain with two skirts and a copper tie wire in the neck groove. 6x10x6 total.
- **Wire attachment point:** the tie-wire groove, (8, 8.5, 8). Use the cap top (8, 10, 8)
  if a point on the surface is easier.
- Floor-standing; code rotates it for walls and ceilings. Opaque, default (solid) render type.

## copper_wire_light / _medium / _heavy (items)
- 3D spool item models (not flat sprites), oak spools with nailed flanges and a loose wire end.
  - light: small spool, bare enamelled copper, fine 1-px turns.
  - medium: standard spool, red-brown braided cotton insulation, 2-px turns.
  - heavy: big drum with 2-px flanges, black tarred cloth cable, 3-px turns.
- `display` transforms are set for gui, ground, fixed, head and both hands.

## incandescent_lamp / incandescent_lamp_on (block)
- Pendant: brass ceiling canopy (y 15-16, so it sits flush on the ceiling), brass stem,
  ribbed socket and collar, pear-shaped glass bulb with a loop filament on a glass stem,
  black iron wire guard 8 px wide. 8x12x8 total (y 4..16).
- Both models declare `"render_type": "minecraft:translucent"` (the glass has partial alpha).
  If the block registers its own render type, use translucent.
- `_on` uses `textures/block/incandescent_lamp_on.png`; its glass and filament elements set
  `"shade": false` and `"neoforge_data": {"block_light": 15, "sky_light": 15}`, so they render
  full-bright even in the dark. The block itself still needs a light level in code.
- Same element layout in both, so a blockstate can just swap the model on the `lit` property.

## Blockbench sources
`art/<name>.bbmodel` (Java Block/Item format, texture embedded, 64x64 atlas at
1 texel per model pixel; the filament planes are 4x denser for detail).
