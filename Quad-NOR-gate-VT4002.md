[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_nor.png" alt="Quad NOR gate (VT4002)" width="320" align="right">

**Four NOR gates: the output is high only when both inputs are low.**

It is high only when nothing is happening. Any input that goes high pulls it low.

| A | B | Y |
|---|---|---|
| 0 | 0 | 1 |
| 0 | 1 | 0 |
| 1 | 0 | 0 |
| 1 | 1 | 0 |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_nor-20.png" alt="Click A and B.">

*Click A and B.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Put the LED out

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_nor-20-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- **A latch** that sets and resets on **high** pulses: two gates, each one's output into the other's input.
- Its leads are laid out differently from the other two-input gates: the output comes first, then the inputs.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1A** | First gate's inputs are 1A and 1B; the others are numbered 2 to 4. |
| **1Y** | First gate's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_nor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Quad NOR Gate (VT4002) |
