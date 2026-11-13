# Model briefs (Phase 1)

## Rules for every model

- **Format:** Blockbench, "Java Block/Item" format. Save the source as `art/<name>.bbmodel` and export the JSON to `mod/src/main/resources/assets/voltaic/models/block/<name>.json` (items: `models/item/<name>.json`).
- **Textures:** `mod/src/main/resources/assets/voltaic/textures/block/` (items: `textures/item/`). 16 px per block face, matching Create's own texel density and soft shading. Texture references in the JSON use `voltaic:block/<file>`.
- **Art direction: early industrial electrification (1900–1950).** Cast iron in dark green and black enamel, brass and copper terminals, white or brown porcelain insulators, riveted steel, oak, enamel nameplates. It should look at home next to Create's andesite and brass casings.
- **Moving parts** are separate *partial* models at `models/block/<name>/<part>.json`. Code rotates them the way Create does, so leave them out of the static model. Put the pivot at the block centre (8, 8, 8) unless the brief says otherwise.
- **Orientation:** model everything facing NORTH. Code rotates for other facings.
- **Verify rendering:** load each exported JSON with its textures in a small three.js + Playwright script (or similar). Screenshot it from 3 angles and check for broken UVs, missing faces and z-fighting. Commit the screenshots to `art/renders/<name>-*.png`.
- **Don't** edit Java code, blockstates or lang files. Push to your `art/<group>` branch (made from `main`), never to `main`.

## 1. `art/machines`

- **dynamo**: full block. A horizontal shaft runs along the north–south axis; leave a 4×4 px hole through the centre for Create's shaft. Cast-iron frame with feet, field coils, a brass commutator and carbon brush holders. Partial `dynamo/rotor` is the armature and commutator, spinning around the shaft axis.
- **dc_motor**: same layout, with a more compact housing and a terminal box on top. Partial `dc_motor/rotor`.

## 2. `art/wiring`

- **wire_connector**: a porcelain insulator on a steel bracket, about 6×10×6 px, standing on the floor. Code rotates it for walls and ceilings.
- **Items `copper_wire_light`, `copper_wire_medium`, `copper_wire_heavy`**: wire spool items. Thicker gauges look heavier; cloth-insulated look welcome.
- **incandescent_lamp**: an early bulb with a visible filament in a brass socket under a wire cage, about 8×12×8 px, hanging from the ceiling. Also **incandescent_lamp_on**, the lit variant, whose filament and glass textures are bright enough to read as emissive.

## 3. `art/storage`

- **lead_acid_battery**: full block. Glass cell jars with lead plates visible inside an oak crate, brass terminals on top.
- **resistor_bank**: full block. A cast-iron grid resistor in a ventilated steel cage. Also **resistor_bank_hot**, a texture variant with glowing orange elements.

## 4. `art/switchgear`

- **knife_switch**: a slate base with copper jaws, about 12×4×16 px, on the floor. Partial `knife_switch/blade` is the copper blade with a porcelain handle, pivoting at the hinge end. Write the pivot coordinates in `art/renders/knife_switch-NOTES.md`.
- **fuse_box**: full block. A cast-iron box with a hinged door, an enamel label and a visible cartridge fuse. Also **fuse_box_blown** with a scorched fuse.
- **Item `fuse`**: a cartridge fuse.

## 5. `art/instruments`

- **ammeter** and **voltmeter**: a round panel meter on the wall, facing north, about 12×12×4 px. Brass bezel, cream dial marked A or V, black case. Partial `gauge/needle` is a thin black needle pivoting at the dial centre. Write the pivot coordinates in `art/renders/gauge-NOTES.md`.
- **Item `multimeter`**: a handheld 1920s analog test meter.

# Model briefs (Phase 1 additions: heat and multiblocks)

Same rules as above. Multiblock rules on top:

- **Fixed-shape multiblocks** are ONE Blockbench model, anchored on the controller block, whose origin is the controller's (0,0,0) corner. Minecraft allows element coordinates from -16 to 32 on every axis, so a 3-wide build has the controller in the middle (X from -16 to 32). Stay inside that range. The other blocks of the structure are invisible, so the controller's model draws the whole machine.
- Also export a **single-block item model** (`models/item/<name>.json`) that reads as the machine shrunk to one block, for the inventory.
- Renders: screenshot the multiblock with a 1-block grid visible, so its footprint can be checked.

## 6. `art/heater`

- **electric_heater**: about 14×12×14 px, sits under a Create basin or boiler, so its top must be flat at y=12 or y=16 (pick 16 if it can be a full-height block). Cast-iron box with a perforated grille on the sides, ceramic-insulated nichrome coil visible through it, brass terminal posts on the back (south side). Three variants: `electric_heater` (cold, dark coil), `electric_heater_heated` (coil glowing orange) and `electric_heater_superheated` (coil glowing yellow-white). Glow variants use neoforge full-bright on the coil faces only.

## 7. `art/battery-bank`

Batteries placed side by side merge into a bank. The existing **lead_acid_battery** model stays as the block. Add:

- Partials `lead_acid_battery/busbar_east` and `lead_acid_battery/busbar_south`: a flat copper strap (about 1×1 px section) running from this block's terminals to the edge of the block on that side, so two neighbours' straps meet and look bolted together. Match the terminal positions in the existing model (positive red at the west, negative black at the east, on the north side).
- Partial `lead_acid_battery/gauge`: a small enamel state-of-charge plate on the front with a 3-segment indicator; code picks the lit segments, so model the three segments as separate elements named `seg_0`, `seg_1`, `seg_2`.

## 8. `art/station-dynamo`

- **station_dynamo**: fixed multiblock, 3 wide (X) × 3 tall (Y) × 2 deep (Z), facing north. The controller is the middle block of the front (north) face, so the model spans X -16..32, Y -16..32, Z 0..32. Create's shaft enters through the centre of the controller along Z: leave a 4×4 px hole at X 6..10, Y 6..10 on the north face. Look: a large 1910s power-station dynamo, cast-iron yoke in dark green enamel with many field poles, a big brass commutator and brush rocker on the front, a riveted bedplate, and a heavy terminal board with porcelain bushings on top. Partial `station_dynamo/rotor`: the armature and commutator, pivot at (8, 8, 16), spinning about Z.

## 9. `art/refinery`

- **electrolytic_refinery**: fixed multiblock, 3 long (X) × 2 tall (Y) × 2 deep (Z), facing north. Controller is the middle block of the front row, so X -16..32, Y 0..32, Z 0..32. Look: a lead-lined oak tank on brick plinths, filled with blue-green electrolyte (its own texture, slightly translucent is fine but then use the translucent render type), copper bus bars along both long edges, a row of anode and cathode plates hanging from them, and a terminal post with porcelain insulators at the front.
- Partial `electrolytic_refinery/cathodes`: the rack of cathode plates, which code lifts out of the bath when a batch finishes. Pivot irrelevant (translation only); keep it as one group.
