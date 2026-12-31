---
title: Circuit boards
summary: Draw a circuit, make it, and lay it down. Every transistor on it is simulated.
icon: circuit_card
order: 70
groups:
  design: Designing
  use: Using
  make: Making boards
---
A circuit board is a circuit you design yourself: draw it at the [Drafting Table](item:voltaic:drafting_table), make it into a card, and lay the card on a floor or a wall. It runs on its own fast solver, many steps to each game tick, part by part. There is no list of "gates" or "effects": what you draw is what happens.

```demo
layout: logic/not_gate
toggle: IN1 | Input
read: IN1 | Input
read: OUT1 | Output, V
caption: Two transistors make a NOT gate. Click the input pin to flip it.
```

## From idea to board

1. **Draw** it at the drafting table. It runs live while you draw.
2. **Make** it: at the [Creative PCB Table](item:voltaic:creative_pcb_table) in one click, or in survival on the [fabrication line](guide:boards/fabrication).
3. **Lay** the card down with a right-click and wire its posts.

When a board gets crowded, [draw a chip of your own](guide:boards/chip_sheet) for it. You can make it [from sand](guide:boards/chip_making).

The [Board parts](guide:parts/index) chapter explains every part. [Your first board](guide:learn/first_board) builds one with you.
