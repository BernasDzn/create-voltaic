[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_schmitt_nand.png" alt="Quad Schmitt NAND (VT4132)" width="320" align="right">

**Four NAND gates that ignore noise on their inputs.**

The logic of a [NAND](Quad-NAND-gate-VT4000) with the patience of a [Schmitt trigger](Hex-Schmitt-inverter-VT4014): low only when both inputs are high, and no dithering on slow edges.

The second input makes an oscillator you can switch.

| A | B | Y |
|---|---|---|
| 0 | 0 | 1 |
| 0 | 1 | 1 |
| 1 | 0 | 1 |
| 1 | 1 | 0 |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_schmitt_nand-22.png" alt="It blinks while EN is high. Click EN to stop it.">

*It blinks while EN is high. Click EN to stop it.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Stop the blinking

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_schmitt_nand-22-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Its leads match the ordinary NAND's, so it can take its place anywhere.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1A** | First gate's inputs are 1A and 1B; the others are numbered 2 to 4. |
| **1Y** | First gate's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_schmitt_nand-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Quad Schmitt NAND (VT4132) |
