[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-hex_inverter.png" alt="Hex inverter (VT4004)" width="320" align="right">

**Six inverters: each output is the opposite of its input.**

High in, low out, and the other way round.

| A | Y |
|---|---|
| 0 | 1 |
| 1 | 0 |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-hex_inverter-18.png" alt="Click A. The second inverter turns the first one's answer round again.">

*Click A. The second inverter turns the first one's answer round again.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the yellow one

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-hex_inverter-18-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- Turns an active-low signal, such as the output of a [decoder](3-to-8-decoder-VT4138), into an active-high one.
- Two in a row clean up and strengthen a tired signal.

For slow or noisy inputs use the [Schmitt inverter](Hex-Schmitt-inverter-VT4014). It has the same leads.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1A** | First inverter's input; the others are numbered 2 to 6. |
| **1Y** | First inverter's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-hex_inverter-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Hex Inverter (VT4004) |
