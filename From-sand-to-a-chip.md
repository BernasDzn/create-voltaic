[Circuit boards](Circuit-boards) › Making boards

**Melt sand into silicon, slice it into wafers, and etch your own circuit on them, in Create's machines.**

You need what the [fabrication line](The-fabrication-line) for boards has, and an [Arc Furnace](Electric-Arc-Furnace) for the silicon.

## The silicon

| | Step | Machine | Add | Out |
|---|---|---|---|---|
| 1 | Mix | crafting | 2 sand, coal or charcoal | 2 Silica Charge |
| 2 | Melt | [Arc Furnace](Electric-Arc-Furnace) | nothing | Raw Silicon |
| 3 | Grow | mixer on a **heated** basin | 4 raw silicon, redstone | Silicon Boule |
| 4 | Slice | mechanical saw | nothing | 8 Silicon Wafers |

The coal takes the oxygen out of the sand, at 30 kJ a piece. A wafer is also what the ready-made [CMOS](Materials-and-baths) and [bipolar](Materials-and-baths) wafers can be made from.

## Your circuit on it

Draw the chip on the [chip sheet](Draw-your-own-chip) and press **Plot mask**. The wafer remembers the design from the exposure on, and one mask makes any number of wafers.

| | Step | Machine | Add | Out |
|---|---|---|---|---|
| 1 | Coat | press on a **heated** basin | [dry film photoresist](Materials-and-baths) | Coated Wafer |
| 2 | Expose | [UV Exposure Unit](UV-Exposure-Unit) | the photomask | Exposed Wafer |
| 3 | Etch | mixer on a **heated** basin | 50 mB [developer](Materials-and-baths), 50 mB [etchant](Materials-and-baths) | Etched Wafer, and spent etchant |
| 4 | Dope | mixer on a **heated** basin | bone meal, redstone | Doped Wafer |
| 5 | Metal | [Electrodes](Electrolytic-Electrodes) on a basin | 50 mB [plating bath](Materials-and-baths) | Finished Wafer |
| 6 | Dice | mechanical saw | nothing | 1 to 16 Chip Dies |
| 7 | Package | press on a **heated** basin | phenolic resin, copper nugget, gold nugget | [Custom Chip](Custom-Chip) |

Bone meal brings the phosphorus that makes silicon N, and redstone does for what makes it P. The metal takes 2300 coulombs, about 55 seconds at 42 A.

How many dies a wafer gives depends on how much is on them: sixteen of a few gates, one of the largest. The drafting table tells you before you begin.

> **Tip:** In creative, the [Creative PCB Table](Circuit-Card) hands you the finished chip in one click.

Then the chip is a part like the others: the [Assembly Bench](Assembly-Bench) takes it for every board that has it, and only the very chip that was drawn there.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/boards-chip_making-47.png" alt="Recipes">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | 2 × Sand, Coal | 2 × Silica Charge |
| Mixing, heated | 4 × Raw Silicon, Redstone Dust | Silicon Boule |
| Sawing | Silicon Boule | 8 × Silicon Wafer |
| Compacting, heated | Silicon Wafer, [Dry Film Photoresist](Materials-and-baths) | Coated Wafer |
| Mixing, heated | Exposed Wafer, [Developer 50 mB](Materials-and-baths), [Ferric Chloride Etchant 50 mB](Materials-and-baths) | Etched Wafer, [Spent Etchant 50 mB](Materials-and-baths) |
| Mixing, heated | Etched Wafer, Bone Meal, Redstone Dust | Doped Wafer |
| Electrolysis in a basin, 2.3 kc of charge | Doped Wafer, [Copper Plating Bath 50 mB](Materials-and-baths) | Finished Wafer |
| Sawing | Finished Wafer | Chip Die |
| Compacting, heated | Chip Die, [Phenolic Resin](Materials-and-baths), Copper Nugget, Gold Nugget | [Custom Chip](Custom-Chip) |

## Used to make

[Bipolar Wafer](Materials-and-baths), [CMOS Wafer](Materials-and-baths), [Custom Chip](Custom-Chip), [Spent Etchant Bucket](Materials-and-baths)

## See also

| | |
|---|---|
| **[Draw your own chip](Draw-your-own-chip)** | The second sheet of the drafting table is for a chip. What you draw on it becomes a part for your boards. |
| **[The fabrication line](The-fabrication-line)** | Eleven steps from paper and copper to a tested card, most of them in Create's own machines. |
| **[Electric Arc Furnace](Electric-Arc-Furnace)** | Smelts two items a second on 2400 V AC, and melts old iron and gold gear back into metal. 3 × 2 × 2 blocks. |
| **[Electrolytic Electrodes](Electrolytic-Electrodes)** | Plates that turn a Create basin into an electrolytic cell. Two thirds more metal from every ore. |
