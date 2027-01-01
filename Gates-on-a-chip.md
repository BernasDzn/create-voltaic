[Board parts](Board-parts) › Your own chips

**The sixteen gates in the drawers of the chip sheet, what each does and how many transistors it takes.**

They are only on the [chip sheet](Draw-your-own-chip). None is an item, as they are etched together with the rest. They take their supply from the chip's first VCC pad and its GND pad, without a wire.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-chip_cells-12.png" alt="A half adder. S is the sum of A and B, C the carry. Click A and B.">

*A half adder. S is the sum of A and B, C the carry. Click A and B.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Add one and one

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-chip_cells-12-b.png" alt="The same circuit, solved">

</details>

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

> **Tip:** **Counting:** the /Q of a flip-flop into its own D halves the clock. **Remembering:** a selector before D, with Q back into its A, holds a bit until S is high. **A beat:** a Schmitt NOT, a resistor from its output to its input, and a capacitor from there to GND.

## See also

| | |
|---|---|
| **[Draw your own chip](Draw-your-own-chip)** | The second sheet of the drafting table is for a chip. What you draw on it becomes a part for your boards. |
| **[Quad NAND gate (VT4000)](Quad-NAND-gate-VT4000)** | Four NAND gates: the output is low only when both inputs are high. |
| **[Dual D flip-flop (VT4074)](Dual-D-flip-flop-VT4074)** | Two one-bit memories. At each rise of its clock, Q takes what D is. |
