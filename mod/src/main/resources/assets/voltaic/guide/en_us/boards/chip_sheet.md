---
title: Draw your own chip
group: design
order: 5
summary: The second sheet of the drafting table is for a chip. What you draw on it becomes a part for your boards.
icon: custom_chip
tags: chip, ic, silicon, custom, die, gates, transistor, wafer, integrated, asic
see: parts/chip_cells, boards/chip_making, parts/custom_chip, boards/drafting_table
---
When a board gets crowded, put half of it on a chip. Your chip is one part, with your name on its lid, and it does exactly what the transistors you drew on it do.

At the [Drafting Table](item:voltaic:drafting_table), press **Chip** at the top right. A larger sheet comes up, 32 × 32 points. **Board** turns back. The table keeps both.

```demo
layout: dies/inverter
toggle: A | Input
read: A | Input, V
read: Y | Output, V
goal: Bring the output to 0 V | Y < 0.5 and A > 4
solve: A=5 wait=0.1
caption: The smallest chip there is: two transistors, a NOT gate. It is among the saved layouts, group Chips.
```

## Your first one

1. Press **Chip** and give it a name at the top. The name goes on the lid.
2. Lay a gate from the drawers: click a point, turn it with **R**. The [gates](guide:parts/chip_cells) need no supply wires, they take it from the pads.
3. Put down pads: **VCC**, **GND**, an **Input** for everything that comes in, an **Output** for what goes out. Click a pad with the hand to name it.
4. Join them with metal. There are two layers, keys **1** and **2**, and **V** drops a via from one to the other, as on a [two-layer board](guide:boards/layers).
5. It runs while you draw. Flip the inputs and watch.
6. Press **Board**. Your chip is in the drawers, under *Your chips*. Lay it like any other.

At the bottom right is the package it goes into, the smallest with a lead for each pad: 8, 14, 20 or 28. Pads in the lower half of the sheet go to the lower row of leads, from left to right, and the others to the upper one. Point at a lead to see which pad it is.

## What can go on it

- all the [gates](guide:parts/chip_cells), and single [transistors](guide:parts/nmos), N and P;
- resistors, diodes, and capacitors up to 10 nF, which take a lot of room;
- the ready-made logic chips and amplifiers, and **your own chips**: draw a counter once, then put four of them on the next chip.

Nothing that glows, turns or clicks, and no coils. A chip has room for 4000 transistors, and every one is simulated. The number at the top right tells how many yours has. The fewer, the more of them come out of one [wafer](guide:boards/chip_making).

> [!WARNING]
> Gates are made for 5 V and live to 18. Every input wants something that drives it: an open one drifts, and the gate behind it with it. A resistor of 100k from the input to GND, on the chip, settles that.

## Changing it later

A chip on a board is a copy of what the sheet was then. Click it with the hand:

- **Open chip** puts its circuit back on the chip sheet, whoever's it was;
- the key beside it puts the latest chip of the same name in its place, everywhere on the board.

Save a chip with the disk, like a board. Saved chips are always in the drawers.

## A dice on a chip

```demo
layout: logic/dice_own_chip
read: E1.glow > 0.05 | Middle eye, ?
caption: Hold the button and let go. The chip has 186 transistors: something that swings, three flip-flops that go round through six states, and five gates that make eyes of them.
```

Both the board and the chip are among the saved layouts: *Logic*, and *Chips*. Lay the board on the table and open its chip to see how it is done.
