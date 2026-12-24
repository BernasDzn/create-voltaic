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
**Right-click** to open it. Pick a tool on the left (type to search), then work on the grid.

| To | Do |
|---|---|
| lay a trace or a two-lead part | drag between two points |
| lay a transistor or chip | click a point; scroll or press **R** to turn it |
| remove anything | right-click it |
| move a part, label or pin | the **Move** tool: pick it up, drop it |
| work a switch or an input | the **Interact** tool, or click it with any tool that would do nothing there |
| turn a knob | the **Interact** tool: drag it |
| undo, redo | **Ctrl+Z**, **Ctrl+Y** |
| set a part's value | the Value box: `4.7k`, `100n`, `2u2` |

Nets are tinted by their voltage, and dots crawl where current flows. A part that burns out burns out here first, for free.

## Pins

Pins are where wires from the world go on. Put them anywhere, up to 32: **VCC** (red), **GND** (black), **IN** (blue), **OUT** (yellow). Each becomes a post at that spot on the finished board.

- Voltages are measured from the first GND pin, so a board needs one.
- Click a pin with the Move or Interact tool to **name** it, up to 12 characters: `CLK`, `SEND`. The name shows on the finished board.
- A VCC pin can have its own supply voltage, in the small box beside its name.

## Supply

Set the board's supply voltage at the top. 12 V to begin with, 120 V to run straight off a battery or dynamo, 5 V for logic. Below 80 % of it the board browns out, and **above one and a half times it burns out**.

## Saving

**Save** keeps the layout on your computer as a `.pcb` file in the `pcb_layouts` folder of your game folder. **Load** lists yours, then the ones that come with the mod: radio, logic, computer and sensor boards. They all work as they are, and they are good to take apart.

Right-click the table with a card, a board or a mask to copy its design onto it.

**Plot mask** prints the design on a [Photomask](item:voltaic:photomask) for the fabrication line, for one acetate film a layer and an ink sac.
