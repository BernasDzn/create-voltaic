---
title: The fabrication line
group: make
order: 1
summary: Eleven steps from paper and copper to a tested card, most of them in Create's own machines.
icon: etched_board
items: blank_circuit_card, drilled_board, laminated_board, exposed_board, developed_board, etched_board, bare_board, masked_board, assembled_card
tags: survival, make, pcb, factory, etch, laminate
see: boards/layered, boards/materials, boards/cnc_router
---
A board remembers its design all the way through, so many designs can share one line.

| | Step | Machine | Add | Out |
|---|---|---|---|---|
| 1 | Laminate | press on a **heated** basin | 3 paper, phenolic resin, copper sheet | [Copper-Clad Laminate](item:voltaic:blank_circuit_card) |
| 2 | Plot | drafting table | acetate film, ink sac | [Photomask](item:voltaic:photomask) |
| 3 | Drill | [CNC Router](item:voltaic:cnc_router) | the photomask | [Drilled Board](item:voltaic:drilled_board) |
| 4 | Coat | press on a **heated** basin | [dry film photoresist](item:voltaic:photoresist_roll) | [Laminated Board](item:voltaic:laminated_board) |
| 5 | Expose | [UV Exposure Unit](item:voltaic:uv_exposure_unit) | the same photomask | [Exposed Board](item:voltaic:exposed_board) |
| 6 | Develop | mixer | 50 mB [developer](item:voltaic:developer_bucket) | [Developed Board](item:voltaic:developed_board) |
| 7 | Etch | mixer on a **heated** basin | 100 mB [etchant](item:voltaic:etchant_bucket) | [Etched Board](item:voltaic:etched_board), and spent etchant |
| 8 | Strip | mixer | 50 mB [stripper](item:voltaic:stripper_bucket) | [Bare Copper Board](item:voltaic:bare_board) |
| 9 | Mask | spout | 50 mB [green ink](item:voltaic:green_mask_ink_bucket) | [Masked Board](item:voltaic:masked_board) |
| 10 | Fill | [Assembly Bench](item:voltaic:assembly_bench) | the parts | [Assembled Card](item:voltaic:assembled_card) |
| 11 | Test | [Test Fixture](item:voltaic:test_fixture) | nothing | [Circuit Card](item:voltaic:circuit_card) |

The heat comes from an [Electric Heater](item:voltaic:electric_heater) or a blaze burner under the basin.

> [!TIP]
> A second pass under a spout with 25 mB of [white ink](item:voltaic:white_legend_ink_bucket) prints the legend, and the assembly bench then works twice as fast.

## Laying out the line

- One basin for each bath: a developer basin, a heated etching basin, a stripper basin, each with its own pipe.
- Funnels put boards and supplies in, and only ever take **finished** boards out. The line can run unattended.
- Etching leaves [spent etchant](item:voltaic:spent_etchant_bucket) in the basin. Pump it away or the basin fills up.
- One photomask makes any number of boards.

> [!WARNING]
> Skip the solder mask and joints can bridge. Work with a cold solder pot and they are bad. The test fixture finds both, and writes them on the card.
