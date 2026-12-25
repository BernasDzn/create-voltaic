# Voltaic × Create style guide

Goal: every Voltaic block should look like it shipped with Create, while still reading as electrical gear.
This replaces the earlier "early industrial, green cast iron" direction.

## 1. Borrow Create's materials, don't copy them
- Casings and plain metals are **referenced** from Create by resource location, never copied into Voltaic:
  `create:block/andesite_casing`, `create:block/brass_casing`, `create:block/copper_casing`,
  `create:block/brass_block`, `create:block/industrial_iron_block`, `create:block/railway_casing_side`.
  Create is a required dependency, so these always exist, and resource packs that retexture Create retexture Voltaic too.
- UVs are world-aligned (Blockbench auto UV), the way Create maps its casings: a 2 px slab shows the casing's
  frame band, a hole cut through a plate keeps the pattern continuous.

## 2. One casing per tier
| Tier | Casing | Blocks |
|---|---|---|
| Andesite: basic DC gear | `andesite_casing` | dynamo, DC motor, knife switch, fuse box, resistor bank, heater, wire connector |
| Brass: precision and control | `brass_casing`, `brass_block` trim | ammeter, voltmeter, frequency meter, synchroscope, relay, contactor, solenoid switch, circuit breaker, oscilloscope, PCB machines and logic |
| Copper: storage and AC power | `copper_casing` | battery, capacitor bank, rectifier, induction motor, alternator, refinery |
| Industrial iron: heavy multiblocks | `industrial_iron_block` + `railway_casing_side` | station dynamo, power transformer, arc furnace |

## 3. Voltaic's own textures are only the electrical bits
Kept in `textures/block/style/`, painted from a palette sampled from Create's casings
(see the constants in `art/tools/create_style/gen_create_style.py`):
copper windings (`coil`), porcelain, bakelite, capacitor cans, cream meter dials, step lamps, terminals.
Shading like Create: flat fill, 1 px light top-left edge, 1 px dark bottom-right edge, no pure black, no fine noise.

## 4. Shape language
- Full-block machines are a casing shell (2–3 px frame, plinth or lid slabs) with the working part
  (windings, cans, cells, coils) visible through openings, like Create's encased fan or mechanical press.
- Shaft bores are 5×5 px (0.5 px around Create's 4×4 shaft). Moving partials and their pivots stay as they are.
- Wall gear (meters) is a brass-casing back panel with a 1 px brass bezel and corner bolts, like Create's gauges.

## 5. Terminals (shared with every block)
- 2×2 px brass stem, then a 2.5×2.5×0.75 px cap: **red = +**, **dark blue-black = −** (matches the spool highlight).
- Floor machines: posts on top. Wall gear: posts leave the case sideways. + always sits at the lower model X, matching ElectricalBlock's default.
- The cap's outer centre is the block's `terminalAnchor`. The generator prints anchors for each model.

## 6. Item icons
- 16×16, chunky, lit from the top left, like Create's own items (electron tube, precision mechanism).
- **No flat black ink line.** Each silhouette edge is a darker shade of the material it bounds
  (brass gets a dark brass edge, paper a dark tan one, glass a slate one). `art/tools/create_style/item_outline.py`
  does this: `rim(im)` edges a freshly painted icon, `create_outline(im, inks)` converts an icon drawn with ink.
  The PCB/radio/logic part generators run `create_outline` before saving, so reruns stay on-style.
- Hand-placed icons live as pixel maps in `gen_item_redraws.py`; copy that pattern for new ones.
- Flat fills, no per-texel noise; material palettes come from `style.py` (ANDESITE, BRASS, COPPER, PORCELAIN, BAKELITE).
- **Centered in the slot**, 3D icons too. Choose a `gui` rotation and scale, leave the translation at 0, and run
  `python3 art/tools/center_icons.py` after changing any model or icon: it measures the picture and centers it.

## 7. Circuit boards
Placed boards and the parts on them are drawn at four texels to a model pixel, a quarter of a pixel each. Parts are a
pixel or two across, so at the density of a block they would be flat swatches. Everything else keeps them a part of
the world round them:
- The bare mask has blotches a model pixel wide, as large as the texels of the block next to it. Nothing smaller than
  that is only noise: each finer texel is an edge, a mark or a shadow.
- Five tones a material, from light to dark, the hue turning with them (green goes to blue in the shade, brass to red).
  Light from the drawing's top left. No pure black, no pure white but in glints.
- The mask is a dark blue-green (`#2f604b`), the copper under it a lighter green of the same family, the laminate brown
  paper (`#9d7446`); layered boards have straw-coloured glass. Icons of boards use the same colours.
- A part is recognised by its shape first (a can, a DIL package, a barrel on two legs), then by the one mark its icon
  has too: a chip's number and the stripe of its family, a resistor's rings, which are its real value.
- A covered board is a plate of the machines' metals in a raised frame at the density of blocks; only what a hand or
  an eye needs comes through it.
- What lights is drawn by itself, bright in the dark, with a pool of light on the board round it.

How they are made and looked at: `art/tools/board/README.md`.
