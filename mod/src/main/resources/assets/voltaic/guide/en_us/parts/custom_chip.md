---
item: custom_chip
group: own
order: 1
summary: A chip you drew yourself, in a ceramic package with its name on the lid.
tags: own, custom, chip, ic, silicon, die, lid
see: boards/chip_sheet, boards/chip_making, parts/chip_cells
---
What it does is up to you: draw it on the [chip sheet](guide:boards/chip_sheet), and [make it](guide:boards/chip_making) from sand, or in one click at the [Creative PCB Table](item:voltaic:creative_pcb_table).

```demo
supply: 5
part: custom_8 1,2 right counter
trace: 1,1 1,2
trace: 2,1 2,2
trace: 3,1 3,2
trace: 4,1 4,2
trace: 1,5 1,6
trace: 2,5 2,6
trace: 3,5 3,6
trace: 4,5 4,6
pin: OUT 1,1 Q0
pin: OUT 2,1 Q1
pin: OUT 3,1 Q2
pin: OUT 4,1 Q3
pin: IN 1,6 CLK
pin: IN 2,6 CLR
pin: VCC 3,6
pin: GND 4,6
clock: CLK 4
plot: Q0 0..5 | Q0, V
plot: Q1 0..5 | Q1, V
plot: Q2 0..5 | Q2, V
span: 4
caption: The counter that comes with the mod, four beats a second. Its 242 transistors are drawn out of gates on a chip sheet.
```

It comes in the smallest package that has a lead for each of its pads: 8, 14, 20 or 28 leads. Point at the item to see which lead is which, and how many transistors are in it.

- Use it on a [Drafting Table](item:voltaic:drafting_table) to put its circuit on the chip sheet. That works with a chip from anybody.
- A board asks for the very chip that was drawn on it. One that only has the same name doesn't go in.
- It takes what its transistors take. Logic lives to 18 V, and a chip that gets too hot burns out, with all that is on it.

Four are ready to use or to take apart, among the saved layouts under *Chips*: an inverter, a counter, an adder and a dice.
