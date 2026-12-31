---
title: From sand to a chip
group: make
order: 6
summary: Melt sand into silicon, slice it into wafers, and etch your own circuit on them, in Create's machines.
icon: chip_wafer
items: silica_charge, raw_silicon, silicon_boule, silicon_wafer, coated_wafer, exposed_wafer, etched_wafer, doped_wafer, chip_wafer, chip_die
tags: silicon, wafer, sand, chip, ic, die, etch, dope, survival, saw, fab
see: boards/chip_sheet, boards/fabrication, machines/arc_furnace, machines/electrodes
---
You need what the [fabrication line](guide:boards/fabrication) for boards has, and an [Arc Furnace](item:voltaic:arc_furnace) for the silicon.

## The silicon

| | Step | Machine | Add | Out |
|---|---|---|---|---|
| 1 | Mix | crafting | 2 sand, coal or charcoal | 2 [Silica Charge](item:voltaic:silica_charge) |
| 2 | Melt | [Arc Furnace](item:voltaic:arc_furnace) | nothing | [Raw Silicon](item:voltaic:raw_silicon) |
| 3 | Grow | mixer on a **heated** basin | 4 raw silicon, redstone | [Silicon Boule](item:voltaic:silicon_boule) |
| 4 | Slice | mechanical saw | nothing | 8 [Silicon Wafers](item:voltaic:silicon_wafer) |

The coal takes the oxygen out of the sand, at 30 kJ a piece. A wafer is also what the ready-made [CMOS](item:voltaic:cmos_wafer) and [bipolar](item:voltaic:bipolar_wafer) wafers can be made from.

## Your circuit on it

Draw the chip on the [chip sheet](guide:boards/chip_sheet) and press **Plot mask**. The wafer remembers the design from the exposure on, and one mask makes any number of wafers.

| | Step | Machine | Add | Out |
|---|---|---|---|---|
| 1 | Coat | press on a **heated** basin | [dry film photoresist](item:voltaic:photoresist_roll) | [Coated Wafer](item:voltaic:coated_wafer) |
| 2 | Expose | [UV Exposure Unit](item:voltaic:uv_exposure_unit) | the photomask | [Exposed Wafer](item:voltaic:exposed_wafer) |
| 3 | Etch | mixer on a **heated** basin | 50 mB [developer](item:voltaic:developer_bucket), 50 mB [etchant](item:voltaic:etchant_bucket) | [Etched Wafer](item:voltaic:etched_wafer), and spent etchant |
| 4 | Dope | mixer on a **heated** basin | bone meal, redstone | [Doped Wafer](item:voltaic:doped_wafer) |
| 5 | Metal | [Electrodes](item:voltaic:electrodes) on a basin | 50 mB [plating bath](item:voltaic:plating_bath_bucket) | [Finished Wafer](item:voltaic:chip_wafer) |
| 6 | Dice | mechanical saw | nothing | 1 to 16 [Chip Dies](item:voltaic:chip_die) |
| 7 | Package | press on a **heated** basin | phenolic resin, copper nugget, gold nugget | [Custom Chip](item:voltaic:custom_chip) |

Bone meal brings the phosphorus that makes silicon N, and redstone does for what makes it P. The metal takes 2300 coulombs, about 55 seconds at 42 A.

How many dies a wafer gives depends on how much is on them: some fifteen of a few gates, one of the largest. The drafting table tells you before you begin.

> [!TIP]
> In creative, the [Creative PCB Table](item:voltaic:creative_pcb_table) hands you the finished chip in one click.

Then the chip is a part like the others: the [Assembly Bench](item:voltaic:assembly_bench) takes it for every board that has it, and only the very chip that was drawn there.

```recipe
item: silica_charge, silicon_boule, silicon_wafer, coated_wafer, etched_wafer, doped_wafer, chip_wafer, chip_die, custom_chip
```
