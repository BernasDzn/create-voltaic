[Circuit boards](Circuit-boards) › Designing

**What a trace can carry, and how to cross two of them.**

## What a trace carries

Board copper is a thin foil, 0.6 mm wide. It warms with the square of its current, and melts open at 1085 °C.

| Current | A plain trace |
|---|---|
| 2 A | 35 °C, for ever |
| 5 A | 170 °C |
| 8 A | melts in a minute and a half |
| 20 A | melts in seconds |

Lay a second trace beside the first, or on the other side, and each carries half. Plated copper on layered boards is nearly twice as thick.

## Layers

The buttons at the top right of the table choose **1**, **2** or **4** copper layers and which one you draw on (keys **1** to **4**). Parts and pins go through all of them; traces belong to one.

- A **via** joins every layer at its point. Press **V** while you drag a trace: it drops a via and you carry on underneath.
- Hover over a point to ring everything it is joined to, on any layer.
- On one layer, hop over a trace with a [Jumper](Jumper).

## Planes

On a 4-layer board an inner layer can be a **plane**: a solid sheet, usually ground or the supply. It carries a lot and stays cool. Holes pass through it without touching, unless you join them with a [plane tie](Plane-tie).

## See also

| | |
|---|---|
| **[Layered boards](Layered-boards)** | Two and four copper layers, on the same line with a few steps more. |
| **[Drafting Table](Drafting-Table)** | The drawing board, 16 × 16 points. The circuit runs live while you draw it. |
