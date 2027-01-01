[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-selector_8to1.png" alt="8-to-1 selector (VT4151)" width="320" align="right">

**Picks one of eight inputs, or stands in for any gate of three inputs.**

C, B and A are a number, and **Y** copies the D input with that number.

So its eight inputs are a truth table you can wire. Tie each to VCC or ground, and it answers any question about three signals.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-selector_8to1-20.png" alt="D3, D5, D6 and D7 are on VCC and the rest on ground: the LED lights when at least two of the three inputs are high.">

*D3, D5, D6 and D7 are on VCC and the rest on ground: the LED lights when at least two of the three inputs are high.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Win the vote

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-selector_8to1-20-b.png" alt="The same circuit, solved">

</details>

## Wiring it

For signals in place of a table, put them on the D leads and a [counter](4-bit-counter-VT4161) on C, B and A: it sends all eight down one wire, one after another.

Logic levels only. For voltages there is the [analog selector](8-way-analog-selector-VT14051).

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **A** | Counts 1. |
| **B** | Counts 2. |
| **C** | Counts 4. |
| **D0** | Appears at Y when the number is 0. D1 to D7 follow. |
| **Y** | The chosen input. |
| **/W** | Its opposite. |
| **/G** | Low switches it on. High holds Y low. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-selector_8to1-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 8-to-1 Selector (VT4151) |
