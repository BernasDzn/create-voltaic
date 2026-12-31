---
item: drafting_table
items: photomask
block: drafting_table[facing=south]
group: design
order: 1
summary: The drawing board, 16 × 16 points. The circuit runs live while you draw it.
tags: design, editor, draw, pcb, trace, layout, save, load, supply, pin
see: boards/layers, boards/circuit_board, parts/index
---
**Right-click** to open it. The parts are in the drawers on the left: type to search, click a heading to fold it. The tools stand beside the sheet.

| To | Do |
|---|---|
| lay a trace or a two-lead part | drag between two points |
| lay a transistor or chip | click a point; scroll or press **R** to turn it |
| remove anything | right-click it, or drag over it with the **Erase** tool |
| move a part, label or pin | the **Move** tool: drag it |
| work a switch, a button, an input | click it with the **hand** |
| turn a knob | drag it with the **hand** |
| set a part's value | click it with the **hand**, then the figure in the tray on the right: `4.7k`, `100n`, `2u2`, or scroll over it |
| undo, redo | **Ctrl+Z**, **Ctrl+Y** |

Copper runs from brown at ground to bright yellow at the supply, and blue below ground. Beads of light move through the parts that carry current. Point at a part or a trace for its volts and amps: everything joined to that trace lights up with it. A part that burns out burns out here first, for free.

## Pins

Pins are where wires from the world go on. Put them anywhere, up to 32: **VCC** (red), **GND** (black), **IN** (blue), **OUT** (yellow). Each becomes a post at that spot on the finished board.

- Voltages are measured from the first GND pin, so a board needs one.
- Click a pin with the hand to **name** it, up to 12 characters: `CLK`, `SEND`. The name shows on the finished board.
- A VCC pin can have its own supply voltage, under its name.
- The list at the right shows every pin: what an output gives, and a key to switch each input.

## Supply

Set the board's supply voltage at the top. 12 V to begin with, 120 V to run straight off a battery or dynamo, 5 V for logic. Below 80 % of it the board browns out, and **above one and a half times it burns out**.

## A chip of your own

**Chip**, at the top right, turns to a second sheet, where you [draw your own chip](guide:boards/chip_sheet). It joins the drawers of the board as soon as it works.

## Saving

The **disk** (or **Ctrl+S**) keeps the layout on your computer under the board's name, as a `.pcb` file in the `pcb_layouts` folder of your game folder. The **folder** above it opens the saved layouts with a picture of each: yours, then the ones that come with the mod, for power, logic, radio, computers and sensors, and every board inside the [machines to print](guide:ready). They all work as they are, and they are good to take apart.

Right-click the table with a card, a board or a mask to copy its design onto it.

**Plot mask** prints the design on a [Photomask](item:voltaic:photomask) for the fabrication line, for one acetate film a layer and an ink sac.
