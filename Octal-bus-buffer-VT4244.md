[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_buffer.png" alt="Octal bus buffer (VT4244)" width="320" align="right">

**Eight buffers in two groups of four, each group with its own enable.**

Half a byte or a whole one, put on a bus or taken off it with one signal. Each output follows its input while its group's /OE is low and lets go while it is high.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_buffer-15.png" alt="Click the inputs to set a pattern, then click /OE to take it away.">

*Click the inputs to set a pattern, then click /OE to take it away.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light all four

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_buffer-15-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Tie the two enables together for a byte. Its inputs and outputs take turns along both sides, with every output opposite its input.

It also makes a signal stronger: to feed many boards from one, put this in between.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1/OE** | Low switches the first four on: 1Y1 to 1Y4. |
| **2/OE** | The same for the second four. |
| **1A1** | Input of 1Y1, straight across the chip from it. |
| **1Y1** | First output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_buffer-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Octal Bus Buffer (VT4244) |
