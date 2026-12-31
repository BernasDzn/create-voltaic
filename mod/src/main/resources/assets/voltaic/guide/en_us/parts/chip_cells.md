---
title: Gates on a chip
icon: chip_die
group: own
order: 2
summary: The sixteen gates in the drawers of the chip sheet, what each does and how many transistors it takes.
tags: cell, gate, nand, nor, xor, latch, flip-flop, adder, mux, chip, logic, transistor
see: boards/chip_sheet, parts/quad_nand, parts/dual_flip_flop
---
They are only on the [chip sheet](guide:boards/chip_sheet). None is an item, as they are etched together with the rest. They take their supply from the chip's first VCC pad and its GND pad, without a wire.

```demo
sheet: chip
part: cell_xor 5,2 right
part: cell_and 5,7 right
trace: 1,2 5,2
trace: 1,2 1,9 5,9
trace: 3,6 4,6
trace: 4,4 4,7
trace: 4,4 5,4
trace: 4,7 5,7
trace: 7,3 10,3
trace: 7,8 10,8
pin: VCC 8,1
pin: GND 8,10
pin: IN 1,2 A
pin: IN 3,6 B
pin: OUT 10,3 S
pin: OUT 10,8 C
goal: Add one and one | S < 0.5 and C > 4.5
solve: A=5 B=5 wait=0.1
caption: A half adder. S is the sum of A and B, C the carry. Click A and B.
```

| Gate | The output is high when | Transistors |
|---|---|---|
| **NOT** | the input is low | 2 |
| **Buffer** | the input is high; it drives more than the others | 4 |
| **Schmitt NOT** | the input is low; slow and noisy edges come out clean | 10 |
| **NAND**, NAND 3 | not all inputs are high | 4, 6 |
| **NOR**, NOR 3 | no input is high | 4, 6 |
| **AND**, **OR** | both are high, or one is | 6 |
| **XOR** | just one of the two is | 14 |

| Gate | What it does | Transistors |
|---|---|---|
| **Selector** | passes A while S is low, B while S is high | 14 |
| **Three-state buffer** | passes A while EN is high, else lets go of the line | 14 |
| **Pass switch** | joins A and B while EN is high, either way round | 6 |
| **Latch** | Q follows D while EN is high, and stays when it falls | 20 |
| **D flip-flop** | Q takes over D as CLK rises; CLR high makes it 0 | 38 |
| **Adder** | adds A, B and the carry CIN | 28 |

A NAND or a NOR is smaller and quicker than an AND or an OR, which is one of them with a NOT behind it.

> [!TIP]
> **Counting:** the /Q of a flip-flop into its own D halves the clock. **Remembering:** a selector before D, with Q back into its A, holds a bit until S is high. **A beat:** a Schmitt NOT, a resistor from its output to its input, and a capacitor from there to GND.
