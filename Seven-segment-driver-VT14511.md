[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-segment_driver.png" alt="Seven-segment driver (VT14511)" width="320" align="right">

**Takes a digit in binary and lights the right bars of a seven-segment display.**

D, C, B and A are a digit from 0 to 9. It works out which of the seven bars that needs and drives them, for displays with a **common cathode** such as the [one here](Seven-segment-display).

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-segment_driver-19.png" alt="Click the inputs. D counts 8, C 4, B 2 and A 1. Above 9 it goes dark.">

*Click the inputs. D counts 8, C 4, B 2 and A 1. Above 9 it goes dark.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Show a 7

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-segment_driver-19-b.png" alt="The same circuit, solved">

</details>

## Wiring it

A resistor of about 330 Ω between each output and its bar. /LT and /BL to VCC, LE to ground.

Feed it from a [decade counter](Decade-counter-VT4090) and it counts for you. To freeze the display while the count runs on, raise LE.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **A** | Counts 1. |
| **B** | Counts 2. |
| **C** | Counts 4. |
| **D** | Counts 8. |
| **LE** | High holds the digit whatever the inputs do. Ground to follow them. |
| **/BL** | Low blanks the display. |
| **/LT** | Low lights every bar, to test it. |
| **a** | To bar a. The others are b to g. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-segment_driver-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Seven-Segment Driver (VT14511) |
