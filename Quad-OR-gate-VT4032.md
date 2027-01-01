[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_or.png" alt="Quad OR gate (VT4032)" width="320" align="right">

**Four OR gates: the output is high when either input is high.**

Either will do. Use it where several things may each ask for the same one.

| A | B | Y |
|---|---|---|
| 0 | 0 | 0 |
| 0 | 1 | 1 |
| 1 | 0 | 1 |
| 1 | 1 | 1 |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_or-20.png" alt="Click A and B.">

*Click A and B.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the LED

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_or-20-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Two buttons for one bell, or two sensors for one alarm. Chain gates for more inputs: the output of one into an input of the next.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1A** | First gate's inputs are 1A and 1B; the others are numbered 2 to 4. |
| **1Y** | First gate's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_or-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Quad OR Gate (VT4032) |
