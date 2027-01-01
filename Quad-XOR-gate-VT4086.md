[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_xor.png" alt="Quad XOR gate (VT4086)" width="320" align="right">

**Four exclusive-OR gates: the output is high when the inputs differ.**

It answers whether its two inputs are **different**. Hold one high and it turns the other upside down; hold it low and it lets it by.

| A | B | Y |
|---|---|---|
| 0 | 0 | 0 |
| 0 | 1 | 1 |
| 1 | 0 | 1 |
| 1 | 1 | 0 |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_xor-20.png" alt="Click A and B.">

*Click A and B.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the LED with B high

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_xor-20-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- **Two switches for one lamp**, one at each end of a corridor.
- **Adding:** it is the sum of two bits, and an [AND](Quad-AND-gate-VT4008) is their carry.
- **Invert when told to:** the second input decides.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1A** | First gate's inputs are 1A and 1B; the others are numbered 2 to 4. |
| **1Y** | First gate's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_xor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Quad XOR Gate (VT4086) |
