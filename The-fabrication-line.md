[Circuit boards](Circuit-boards) › Making boards

**Eleven steps from paper and copper to a tested card, most of them in Create's own machines.**

A board remembers its design all the way through, so many designs can share one line.

| | Step | Machine | Add | Out |
|---|---|---|---|---|
| 1 | Laminate | press on a **heated** basin | 3 paper, phenolic resin, copper sheet | Copper-Clad Laminate |
| 2 | Plot | drafting table | acetate film, ink sac | [Photomask](Drafting-Table) |
| 3 | Drill | [CNC Router](CNC-Router) | the photomask | Drilled Board |
| 4 | Coat | press on a **heated** basin | [dry film photoresist](Materials-and-baths) | Laminated Board |
| 5 | Expose | [UV Exposure Unit](UV-Exposure-Unit) | the same photomask | Exposed Board |
| 6 | Develop | mixer | 50 mB [developer](Materials-and-baths) | Developed Board |
| 7 | Etch | mixer on a **heated** basin | 100 mB [etchant](Materials-and-baths) | Etched Board, and spent etchant |
| 8 | Strip | mixer | 50 mB [stripper](Materials-and-baths) | Bare Copper Board |
| 9 | Mask | spout | 50 mB [green ink](Materials-and-baths) | Masked Board |
| 10 | Fill | [Assembly Bench](Assembly-Bench) | the parts | Assembled Card |
| 11 | Test | [Test Fixture](Test-Fixture) | nothing | [Circuit Card](Circuit-Card) |

The heat comes from an [Electric Heater](Electric-Heater) or a blaze burner under the basin.

> **Tip:** A second pass under a spout with 25 mB of [white ink](Materials-and-baths) prints the legend, and the assembly bench then works twice as fast.

## Laying out the line

- One basin for each bath: a developer basin, a heated etching basin, a stripper basin, each with its own pipe.
- Funnels put boards and supplies in, and only ever take **finished** boards out. The line can run unattended.
- Etching leaves [spent etchant](Materials-and-baths) in the basin. Pump it away or the basin fills up.
- One photomask makes any number of boards.

> **Warning:** Skip the solder mask and joints can bridge. Work with a cold solder pot and they are bad. The test fixture finds both, and writes them on the card.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/boards-fabrication-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Compacting, heated | 3 × Paper, [Phenolic Resin](Materials-and-baths), Copper Sheet | 2 × Copper-Clad Laminate |
| Electrolysis in a basin, 2.3 kc of charge | [Drilled Panel](Layered-boards), [Copper Plating Bath 100 mB](Materials-and-baths) | Drilled Board |
| Compacting, heated | Drilled Board, [Dry Film Photoresist](Materials-and-baths) | Laminated Board |
| Mixing | Exposed Board, [Developer 50 mB](Materials-and-baths) | Developed Board |
| Mixing, heated | Developed Board, [Ferric Chloride Etchant 100 mB](Materials-and-baths) | Etched Board, [Spent Etchant 100 mB](Materials-and-baths) |
| Mixing | Etched Board, [Resist Stripper 50 mB](Materials-and-baths) | Bare Copper Board |
| Filling by Spout | Masked Board, [White Legend Ink 25 mB](Materials-and-baths) | Masked Board |
| Filling by Spout | Bare Copper Board, [Green Solder Mask Ink 50 mB](Materials-and-baths) | Masked Board |

## Used to make

[Spent Etchant Bucket](Materials-and-baths)

## See also

| | |
|---|---|
| **[Layered boards](Layered-boards)** | Two and four copper layers, on the same line with a few steps more. |
| **[Materials and baths](Materials-and-baths)** | Resin, film, ink, the four chemical baths and the wafers, and what they are made from. |
| **[CNC Router](CNC-Router)** | Drills a board from its photomask. Runs on shaft power. |
