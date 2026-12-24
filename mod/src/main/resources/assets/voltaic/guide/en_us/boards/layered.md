---
title: Layered boards
group: make
order: 6
summary: Two and four copper layers, on the same line with a few steps more.
icon: multilayer_blank
items: double_sided_laminate, drilled_panel, laminated_core, exposed_core, developed_core, etched_core, inner_core, multilayer_blank, bonding_sheet
tags: multilayer, double-sided, plated, through-hole, core, inner
see: boards/layers, boards/fabrication, machines/electrodes
---
They hold far more circuit in the same space, and the plating makes for half as many bad joints. The photomask costs one [acetate film](item:voltaic:acetate_film) **per layer**.

## Two layers

| | Step | Machine | Add | Out |
|---|---|---|---|---|
| 1 | Laminate | press, **heated** | 2 glass panes, phenolic resin, 2 copper sheets | 2 [Double-Sided Laminate](item:voltaic:double_sided_laminate) |
| 2 | Drill | [CNC Router](item:voltaic:cnc_router) | the photomask | [Drilled Panel](item:voltaic:drilled_panel) |
| 3 | Plate | [Electrodes](item:voltaic:electrodes) on a basin | 100 mB [plating bath](item:voltaic:plating_bath_bucket) | [Drilled Board](item:voltaic:drilled_board) |

Then the [usual line](guide:boards/fabrication) from the coating step on. Plating takes 2300 coulombs: about 55 seconds at 42 A.

## Four layers

Etch the two inner layers first, press them between two outer foils, then go on as with two.

| | Step | Machine | Add | Out |
|---|---|---|---|---|
| 1 | Coat | press, **heated** | double-sided laminate, dry film photoresist | [Laminated Inner Core](item:voltaic:laminated_core) |
| 2 | Expose | UV unit | the 4-layer photomask | [Exposed Inner Core](item:voltaic:exposed_core) |
| 3 | Develop | mixer | 50 mB developer | [Developed Inner Core](item:voltaic:developed_core) |
| 4 | Etch | mixer, **heated** | 100 mB etchant | [Etched Inner Core](item:voltaic:etched_core) |
| 5 | Strip | mixer | 50 mB stripper | [Inner Core](item:voltaic:inner_core) |
| 6 | Bond | press, **heated** | 2 [Bonding Sheets](item:voltaic:bonding_sheet) | [Multilayer Blank](item:voltaic:multilayer_blank) |
| 7 | Drill and plate | CNC router, then electrodes | the **same** photomask, plating bath | [Drilled Board](item:voltaic:drilled_board) |

> [!IMPORTANT]
> The router only drills a multilayer blank with the mask its core was exposed with. Keep the mask with the batch.

```recipe
item: double_sided_laminate, bonding_sheet, multilayer_blank
```
