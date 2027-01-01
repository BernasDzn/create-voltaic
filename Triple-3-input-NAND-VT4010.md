[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-triple_nand3.png" alt="Triple 3-input NAND (VT4010)" width="320" align="right">

**Three NAND gates with three inputs each.**

Low only when all three inputs are high. It saves chaining gates when three conditions have to meet.

| A | B | C | Y |
|---|---|---|---|
| 1 | 1 | 1 | 0 |
| any other |  |  | 1 |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-triple_nand3-18.png" alt="Click A, B and C. All of them have to be high.">

*Click A, B and C. All of them have to be high.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Put the LED out

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-triple_nand3-18-b.png" alt="The same circuit, solved">

</details>

## Wiring it

An input you don't need goes to VCC, and the gate is then a two-input one. The first gate's third input and its output are across the chip from the others.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1A** | First gate's inputs start here. |
| **1Y** | First gate's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-triple_nand3-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Triple 3-Input NAND (VT4010) |
