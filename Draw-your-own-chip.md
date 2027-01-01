[Circuit boards](Circuit-boards) › Designing

**The second sheet of the drafting table is for a chip. What you draw on it becomes a part for your boards.**

When a board gets crowded, put half of it on a chip. Your chip is one part, with your name on its lid, and it does exactly what the transistors you drew on it do.

At the [Drafting Table](Drafting-Table), press **Chip** at the top right. A larger sheet comes up, 32 × 32 points. **Board** turns back. The table keeps both.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/boards-chip_sheet-14.png" alt="The smallest chip there is: two transistors, a NOT gate. It is among the saved layouts, group Chips.">

*The smallest chip there is: two transistors, a NOT gate. It is among the saved layouts, group Chips.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Bring the output to 0 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/boards-chip_sheet-14-b.png" alt="The same circuit, solved">

</details>

## Your first one

1. Press **Chip** and give it a name at the top. The name goes on the lid.
2. Lay a gate from the drawers: click a point, turn it with **R**. The [gates](Gates-on-a-chip) need no supply wires, they take it from the pads.
3. Put down pads: **VCC**, **GND**, an **Input** for everything that comes in, an **Output** for what goes out. Click a pad with the hand to name it.
4. Join them with metal. There are two layers, keys **1** and **2**, and **V** drops a via from one to the other, as on a [two-layer board](Copper-layers-and-planes).
5. It runs while you draw. Flip the inputs and watch.
6. Press **Board**. Your chip is in the drawers, under *Your chips*. Lay it like any other.

At the bottom right is the package it goes into, the smallest with a lead for each pad: 8, 14, 20 or 28. Pads in the lower half of the sheet go to the lower row of leads, from left to right, and the others to the upper one. Point at a lead to see which pad it is.

## What can go on it

- all the [gates](Gates-on-a-chip), and single [transistors](N-MOSFET), N and P;
- resistors, diodes, and capacitors up to 10 nF, which take a lot of room;
- the ready-made logic chips and amplifiers, and **your own chips**: draw a counter once, then put four of them on the next chip.

Nothing that glows, turns or clicks, and no coils. A chip has room for 4000 transistors, and every one is simulated. The number at the top right tells how many yours has. The fewer, the more of them come out of one [wafer](From-sand-to-a-chip).

> **Warning:** Gates are made for 5 V and live to 18. Every input wants something that drives it: an open one drifts, and the gate behind it with it. A resistor of 100k from the input to GND, on the chip, settles that.

## Changing it later

A chip on a board is a copy of what the sheet was then. Click it with the hand:

- **Open chip** puts its circuit back on the chip sheet, whoever's it was;
- the key beside it puts the latest chip of the same name in its place, everywhere on the board.

Save a chip with the disk, like a board. Saved chips are always in the drawers.

## A dice on a chip

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/boards-chip_sheet-57.png" alt="Hold the button and let go. The chip has 186 transistors: something that swings, three flip-flops that go round through six states, and five gates that make eyes of them.">

*Hold the button and let go. The chip has 186 transistors: something that swings, three flip-flops that go round through six states, and five gates that make eyes of them.*

Both the board and the chip are among the saved layouts: *Logic*, and *Chips*. Lay the board on the table and open its chip to see how it is done.

## See also

| | |
|---|---|
| **[Gates on a chip](Gates-on-a-chip)** | The sixteen gates in the drawers of the chip sheet, what each does and how many transistors it takes. |
| **[From sand to a chip](From-sand-to-a-chip)** | Melt sand into silicon, slice it into wafers, and etch your own circuit on them, in Create's machines. |
| **[Custom Chip](Custom-Chip)** | A chip you drew yourself, in a ceramic package with its name on the lid. |
| **[Drafting Table](Drafting-Table)** | The drawing board, 16 × 16 points. The circuit runs live while you draw it. |
