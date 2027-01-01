[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_nand4.png" alt="Dual 4-input NAND (VT4020)" width="320" align="right">

**Two NAND gates with four inputs each.**

Low only when all four inputs are high. Put it on the outputs of a counter and it picks out one number: with [inverters](Hex-inverter-VT4004) where that number has zeros.

| A | B | C | D | Y |
|---|---|---|---|---|
| 1 | 1 | 1 | 1 | 0 |
| any other |  |  |  | 1 |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_nand4-18.png" alt="Click A, B, C and D. All of them have to be high.">

*Click A, B, C and D. All of them have to be high.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Put the LED out

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_nand4-18-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Inputs you don't need go to VCC. The lead in the middle of each input row is not connected.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1A** | First gate's inputs start here. |
| **1Y** | First gate's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_nand4-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Dual 4-Input NAND (VT4020) |
