# Voltaic × Create style guide

Goal: every Voltaic block looks like it shipped with Create and stands up to a close look: a solid machine in
Minecraft's own pixels, not a thin model with flat colours. Redone from the ground up on 2026-12-25.

All machine models are painted by the scripts in `art/tools/kit/` (see its README). Change a machine there,
not in the JSON: the next run would undo it. The placed circuit boards have their own scripts and rules: section 7.

## 1. Pixels
- **One texel per model pixel**, everywhere, as in vanilla and Create. Sizes are whole pixels. Only a scale or a
  key's symbol too fine to read may use more, and it says so (`density=`).
- **Colours come from ramps**, nine tones to a material, and shading is a step along the ramp. Shadows shift in
  hue as in hand-made Minecraft textures; they never go grey, and there is no pure black.
- **Light from the top left.** Lit edge on the top and left, dark edge on the bottom and right, a quiet body between.
- **Parts sit on each other.** The kit darkens the texels round every joint and under every overhang.
- No noise for its own sake. A surface has a reason for each mark: a rivet, a seam, a louvre, a grain, a winding.
- Everything in `textures/block/machine/` is painted for Voltaic. Create's textures are a reference and are never copied.
  A model may name one by its location (particles do).

## 2. A casing for each tier
| Tier | Look | Blocks |
|---|---|---|
| Andesite: basic DC gear | andesite frame, spruce panels | dynamo, DC motor, fuse box, resistor bank, heater, telegraph gear, tape recorder |
| Brass: precision and control | brass frame, dark wood panels | meters, relay, breakers, regulators, oscilloscope, PCB workshop |
| Copper: storage and AC | copper frame and fins | battery, capacitor bank, rectifier, induction motor, alternator, refinery, thermopile |
| Iron: heavy machines | blue-black iron, rivets, skids | station dynamo, transformer, arc furnace, magnets |
| Violet: creative only | violet frame, black panels | creative sources, creative PCB table |

## 3. Shape
- **Mass first.** A foot or skid, a body, something on top. A frame is 2 to 3 px thick, a panel sits 1 px in,
  a machine reaches the edges of its block. Nothing hangs in the air; nothing is thinner than 1 px.
- **Show the working part** through an opening: windings, cells, contacts, coils, glass.
- Round things are drums of stacked boxes (`shapes.drum`), not a square with round paint.
- Shaft bores are 5 to 6 px round Create's 4 px shaft. Moving parts keep their pivots, or the renderer changes with them.
- What glows has `light=`. The game doesn't shade it, or a lamp would be dull on some walls, so the kit paints the shading:
  sides and underside darker than the front. Use `lens` with a `LIT_…` colour. A lamp of one flat colour looks cut out of paper.

## 4. Wire posts
- A cap 3×3×1 px (2×2×1 where there are many) on a 2×2×1 brass stem, on an insulating strip or a porcelain collar.
- **Red +, blue −, bare brass for line and load, green for earth**; yellow and white for L2 and L3. The cap has the colour the
  terminal is marked with while one holds a spool.
- The post points along one axis, up or straight sideways, with a pixel of air round it and 2 px between + and −.
- The middle of the cap's outer face is the block's `terminalAnchor`. The kit names each cap `terminal_` and its sign;
  `python3 anchors.py` in the kit lists them all, and the GameTest `terminalsSitOnPosts` compares every block
  state with its model.

## 5. After any change to a model
1. Run its script in `art/tools/kit/`.
2. `python3 art/tools/defight.py`, then `python3 art/tools/center_icons.py`.
3. If a post, a pivot or an outline moved, change the block or its renderer too, then
   `./gradlew :mod:runGameTestServer -Pvoltaic.gametests=terminalsSitOnPosts,mountsOnFloorWallAndCeiling`.

## 6. Item icons
- 16×16, chunky, lit from the top left, like Create's own items (electron tube, precision mechanism).
- **No flat black ink line.** Each silhouette edge is a darker shade of the material it bounds
  (brass gets a dark brass edge, paper a dark tan one, glass a slate one). `art/tools/create_style/item_outline.py`
  does this: `rim(im)` edges a freshly painted icon, `create_outline(im, inks)` converts an icon drawn with ink.
  The PCB/radio/logic part generators run `create_outline` before saving, so reruns stay on-style.
- Hand-placed icons live as pixel maps in `gen_item_redraws.py`; copy that pattern for new ones.
- Flat fills, no per-texel noise; material palettes come from `create_style/style.py` (ANDESITE, BRASS, COPPER, PORCELAIN, BAKELITE).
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

## 8. Menus
A menu is the front of the machine it belongs to, seen from close by, not a grey window. The player should know from
the menu alone which block they are standing at.
- The plate and its case are painted from the ramps of the machines (`art/tools/kit/paint.py`): brass in dark wood
  for the oscilloscope and the perforator, violet in woven black for what is creative only, dark boards in spruce for
  the drafting table. One plate, two bolts, four corner pieces; no second frame inside the first.
- Controls are what a hand would find there: keys that go down, knobs that turn, a lamp, a tube, trays. A value is a
  seven-bar figure in a dark window, amber for volts, blue for amps, red for watts, and the unlit bars show faintly.
- Everything that can be changed can be dragged, scrolled over and typed, and one says so when it is hovered over.
  Words go in the hover text; on the plate there is a name or an icon and nothing more.
- Cream keys are the one thing the menu is for (Plot mask, Write, Autoset): one to a menu, or two.
- Menus are laid out in pixels of their own and drawn at a whole number of screen pixels each, so a texel is square
  and sharp at any GUI scale. They must work from 854 x 480 up.
- The sheet of the drafting table is a drawing, not graph paper: hairlines that hardly show, no dots at the points.
  Traces are one even width with rounded bends and T joints, and a pad stands only where a part is soldered. Copper
  gets brighter with voltage. Lines are drawn with `Nib`, in half pixels, so they sit dead on the middle of a point.
- What reads something while the player walks about (the multimeter) is a small instrument in the corner of the
  screen, never lines in the chat. Show what the circuit does, never what it costs to work that out.

Sprites: `python3 art/tools/gui/gen_panels.py` (icons are drawn as text in `icons.txt`). Code: `client/gui`, where
`PanelScreen` holds the controls; a menu draws itself afresh each frame in `draw()`.
