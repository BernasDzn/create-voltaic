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
