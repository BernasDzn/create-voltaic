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

# Model briefs (Phase 2: AC)

Same rules as Phase 1, including the multiblock rules above. Phase 2 is the AC era (1910–1930): the same
cast iron and enamel, plus oil-cooled tanks with radiator fins, slate switchboards, and porcelain
high-voltage bushings that are visibly taller than the low-voltage ones.

## 10. `art/alternator`

- **alternator**: fixed multiblock, 3 wide (X) × 3 tall (Y) × 2 deep (Z), facing north, controller in the
  middle of the front face, exactly like the station dynamo (X -16..32, Y -16..32, Z 0..32; 4×4 px shaft
  hole at X 6..10, Y 6..10 through the controller). Look: a salient-pole three-phase alternator with a
  separate small exciter dynamo on the front end of the shaft, a ring of many field poles, three
  porcelain bushings on top (one per phase) plus a nameplate reading "3~ 2400 V 50 Hz". Visually distinct
  from the station dynamo: grey-blue enamel instead of green, no commutator, slip rings instead.
- Partial `alternator/rotor`: the pole wheel, slip rings and exciter armature, pivot (8, 8, 16), about Z.

## 11. `art/transformer`

- **power_transformer**: fixed multiblock, 2 wide (X) × 2 tall (Y) × 2 deep (Z), facing north. The
  controller is the bottom-front-left block, so the model spans X 0..32, Y 0..32, Z 0..32 (models
  can't go above Y 32, so the bushings must fit on the lid within that height). Look: an oil-filled steel tank with
  corrugated radiator fins on both sides, a conservator drum, three tall high-voltage bushings and three
  short low-voltage bushings on the lid, a tap-changer handle on the front and an enamel rating plate.
- Partial `power_transformer/tap_handle`: the tap-changer handle, pivot at its hub, rotates about Z
  (code sets one of 5 positions, 0° to 120°). Write the pivot in the NOTES file.
- Variant **power_transformer_hot**: same model, radiator fins tinted with a heat shimmer / darker paint
  scorching, for overload (texture change only).

## 12. `art/ac-machines`

- **induction_motor**: full block, like `dc_motor` (shaft through along Z, 4×4 px hole) but a squirrel-cage
  motor: ribbed cast-iron frame (fins along the length), cooling fan cowl at the back, terminal box on the
  side, no commutator. Partial `induction_motor/rotor` (the fan and the visible rotor end), pivot (8,8,8), about Z.
- **rectifier**: full block. A mercury-arc rectifier: a glass bulb with arms on a steel frame, bluish glow
  inside. Two variants: **rectifier** (dark) and **rectifier_on** (glowing violet-blue arc, full-bright on
  the glass interior only).

## 13. `art/switchboard`

- **circuit_breaker**: full block, wall or floor panel. A slate panel with a large lever-operated air
  circuit breaker, arc chutes on top, a trip coil and a red/green flag window. Partial
  `circuit_breaker/lever` with its pivot noted (rotates about X, closed = 0°, open/tripped = 60° down).
  Variant `circuit_breaker_tripped` only changes the flag texture to red.
- **synchroscope**: like the ammeter/voltmeter (same case geometry and pivot rules), but the dial is a full
  circle with "FAST" and "SLOW" arrows and a single mark at 12 o'clock. Its needle partial
  `synchroscope/needle` spins a full 360°, pivot at the dial centre.
- **frequency_meter**: same case as the ammeter; dial marked 45–55 Hz. Reuses `gauge/needle`.

## 14. `art/arc-furnace`

- **arc_furnace**: fixed multiblock, 3 wide (X) × 2 tall (Y) × 2 deep (Z), facing north. The controller
  is the bottom-middle-front block, so the model spans X -16..32, Y 0..32, Z 0..32. The electrodes may
  rise above Y 32 only in their partial, which code draws separately. Look: a refractory-lined steel
  shell with a tilting spout at the front, a domed water-cooled roof, three graphite electrodes through
  the roof held by copper clamp arms on a mast, and thick flexible cables.
- Partial `arc_furnace/electrodes`: the three electrodes and clamp arms, translated along Y by code
  (they lower into the melt while working).
- Partial `arc_furnace/glow`: a full-bright orange-white glow plane under the roof, only drawn while
  working.

## 15. `art/control`

Three wall-mounted control devices. Placeholder models (plain boxes) are on the
`claude/project-thread-3np0xi` branch; replace them, keeping the file names, the outline
boxes and the stud positions below, since code anchors cables there. All three hang on a
wall: the back face (Z 16) sits against the wall, the front faces north. Each has a
second variant `<name>_on` for the energised state (no partials, no renderer).

- **relay**: a small control relay of the 1910s–30s, under a glass cover on a slate plate.
  Outline X 2–14, Y 1–15, Z 8–16. Visible: a copper-wound coil on an iron yoke, a hinged iron
  armature above it, a springy copper contact blade, two brass fixed contacts. Studs (copper or
  brass terminal nuts): coil pair at the bottom near (6.5, 2) and (9.5, 2), line at (3.75, 14)
  and load at (12.25, 14), all at Z ≈ 12–14. `relay_on`: armature pulled down onto the core and
  the blade touching the fixed contacts; `relay`: armature tilted up ~20°, blade apart. The
  glass may use cutout rendering (`"render_type": "minecraft:cutout"`).
- **contactor**: a heavy contactor, nearly full block on a slate panel. Outline X 1–15, Y 0–16,
  Z 6–16. Cast-iron frame, a big coil, a moving contact carrier with two copper bridges, and a
  slate arc chute on top. Studs: line (3.75, 15), load (12.25, 15) on top, coil (8, 1) at the
  bottom, Z ≈ 11–14. `contactor_on`: the carrier pulled ~1.5 px back towards the panel and the
  bridges closed onto the fixed contacts.
- **solenoid_switch**: a small switch on a slate plate, thrown by a solenoid plunger. Outline
  X 4–12, Y 2–14, Z 11–16. A copper-wound solenoid with an iron plunger above it carrying a
  copper blade; brass fixed contact. Studs: line (8, 13.25) on top, load (8, 3) at the bottom,
  Z ≈ 12–14. `solenoid_switch_on`: plunger and blade 1.5 px lower, blade on the contact.

## 16. `art/pcb`

Same rules. The board track's blocks and items (code writes against these ids).

- **card_frame**: horizontal FACING, front to the placer. A cast-iron rack about 10 px tall holding one
  upright circuit card in a top slot. Variants by blockstate `card`: `card_frame` (none),
  `card_frame_ok` (green-brown phenolic card with copper traces), `card_frame_burnt` (scorched black).
  Brass binding posts at the cable anchors: signal ports 1-4 on the front at (3, 4, 0), (6, 4, 0),
  (10, 4, 0), (13, 4, 0); power port on the back at (8, 4, 16), with a red and a black post.
- **drafting_table**: horizontal FACING, one block. Cast-iron legs, tilted wooden drawing board with
  graph paper and a brass parallel rule, a small etching tray and an inkwell.
- **Items** `blank_circuit_card` (copper-clad phenolic, plain copper face) and `circuit_card` (etched
  traces, a few components): 16x16 `item/generated` textures.

## 17. `art/pcb-a` (PCB fabrication line, batch A)

Same rules. Ids, shafts and anchors from the PCB line art spec:

- **cnc_router**: cast-iron bed with a gantry and drill spindle. Shaft at the back centre (8, 8, 16).
  Bed top flat at y 9 over x 3..13, z 3..13 (a renderer draws the board there). Spindle as its own
  model `cnc_router_spindle` (it moves).
- **laminator**: two heated steel rollers in a frame, a roll of film on top. Shaft (8, 8, 16); power
  posts on the back at (12, 3, 16).
- **uv_exposure_unit**: low box, hinged glass lid, mercury lamp inside with a slight violet glow. Power
  posts (8, 3, 16). Models `uv_exposure_unit` (closed) and `uv_exposure_unit_open`.
- **creative_pcb_table**: same shape as drafting_table, creative purple and gold trim.
- Items: `photomask` (dark film with clear traces), `acetate_film` (clear sheet), `photoresist_roll`
  (blue-green film roll).
