[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_nand.png" alt="Quad NAND gate (VT4000)" width="320" align="right">

**Four NAND gates: the output is low only when both inputs are high.**

The gate every other gate can be made from. Join its two inputs and it is an inverter; follow it with that inverter and it is an AND.

| A | B | Y |
|---|---|---|
| 0 | 0 | 1 |
| 0 | 1 | 1 |
| 1 | 0 | 1 |
| 1 | 1 | 0 |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_nand-20.png" alt="Click A and B.">

*Click A and B.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Put the LED out

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_nand-20-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- **A latch:** two of them, each one's output into the other's input. A low pulse on either free input sets it or resets it, and it remembers.
- **An alarm:** its output goes high the moment *any* input goes low.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1A** | First gate's inputs are 1A and 1B; the others are numbered 2 to 4. |
| **1Y** | First gate's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_nand-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Quad NAND Gate (VT4000) |
