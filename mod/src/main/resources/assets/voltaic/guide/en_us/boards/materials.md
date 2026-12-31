---
title: Materials and baths
group: make
order: 7
summary: Resin, film, ink, the four chemical baths and the wafers, and what they are made from.
icon: phenolic_resin
items: phenolic_resin, kelp_ash, soda_ash, acetate_film, photoresist_roll, developer_bucket, etchant_bucket, stripper_bucket, spent_etchant_bucket, green_mask_ink_bucket, white_legend_ink_bucket, plating_bath_bucket, cmos_wafer, bipolar_wafer
tags: chemistry, fluid, bucket, resin, film, ink, etchant, developer
see: boards/fabrication
---
All of them are ordinary recipes, most of them Create's mixing, compacting and smelting. The baths and inks are fluids you can pipe, bucket and tank.

| Bath | For |
|---|---|
| [Developer](item:voltaic:developer_bucket) | washes away the resist the light did not reach |
| [Ferric chloride etchant](item:voltaic:etchant_bucket) | eats the copper that is left bare |
| [Resist stripper](item:voltaic:stripper_bucket) | takes the rest of the resist off |
| [Copper plating bath](item:voltaic:plating_bath_bucket) | lines drilled holes with copper, under the electrodes |

Every ready-made chip starts as a wafer: a [CMOS Wafer](item:voltaic:cmos_wafer) for logic, a [Bipolar Wafer](item:voltaic:bipolar_wafer) for amplifiers, regulators and drivers. For a chip that you draw yourself, see [From sand to a chip](guide:boards/chip_making).

```recipe
item: phenolic_resin, kelp_ash, soda_ash, acetate_film, photoresist_roll, developer_bucket, etchant_bucket, stripper_bucket, green_mask_ink_bucket, white_legend_ink_bucket, plating_bath_bucket, cmos_wafer, bipolar_wafer
```
