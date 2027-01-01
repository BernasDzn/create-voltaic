[Circuit boards](Circuit-boards) › Making boards

**Two and four copper layers, on the same line with a few steps more.**

They hold far more circuit in the same space, and the plating makes for half as many bad joints. The photomask costs one [acetate film](Materials-and-baths) **per layer**.

## Two layers

| | Step | Machine | Add | Out |
|---|---|---|---|---|
| 1 | Laminate | press, **heated** | 2 glass panes, phenolic resin, 2 copper sheets | 2 Double-Sided Laminate |
| 2 | Drill | [CNC Router](CNC-Router) | the photomask | Drilled Panel |
| 3 | Plate | [Electrodes](Electrolytic-Electrodes) on a basin | 100 mB [plating bath](Materials-and-baths) | [Drilled Board](The-fabrication-line) |

Then the [usual line](The-fabrication-line) from the coating step on. Plating takes 2300 coulombs: about 55 seconds at 42 A.

## Four layers

Etch the two inner layers first, press them between two outer foils, then go on as with two.

| | Step | Machine | Add | Out |
|---|---|---|---|---|
| 1 | Coat | press, **heated** | double-sided laminate, dry film photoresist | Laminated Inner Core |
| 2 | Expose | UV unit | the 4-layer photomask | Exposed Inner Core |
| 3 | Develop | mixer | 50 mB developer | Developed Inner Core |
| 4 | Etch | mixer, **heated** | 100 mB etchant | Etched Inner Core |
| 5 | Strip | mixer | 50 mB stripper | Inner Core |
| 6 | Bond | press, **heated** | 2 Bonding Sheets | Multilayer Blank |
| 7 | Drill and plate | CNC router, then electrodes | the **same** photomask, plating bath | [Drilled Board](The-fabrication-line) |

> **Important:** The router only drills a multilayer blank with the mask its core was exposed with. Keep the mask with the batch.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/boards-layered-40.png" alt="Recipes">

| How | Takes | Makes |
|---|---|---|
| Compacting, heated | 2 × Glass Pane, [Phenolic Resin](Materials-and-baths), 2 × Copper Sheet | 2 × Double-Sided Laminate |
| Mixing | Glass Pane, [Phenolic Resin](Materials-and-baths), 2 × Copper Sheet | 2 × Bonding Sheet |
| Compacting, heated | Inner Core, 2 × Bonding Sheet | Multilayer Blank |

## Used to make

[Drilled Board](The-fabrication-line), [Spent Etchant Bucket](Materials-and-baths)

## See also

| | |
|---|---|
| **[Copper, layers and planes](Copper-layers-and-planes)** | What a trace can carry, and how to cross two of them. |
| **[The fabrication line](The-fabrication-line)** | Eleven steps from paper and copper to a tested card, most of them in Create's own machines. |
| **[Electrolytic Electrodes](Electrolytic-Electrodes)** | Plates that turn a Create basin into an electrolytic cell. Two thirds more metal from every ore. |
