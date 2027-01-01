[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-magnitude_comparator.png" alt="4-bit magnitude comparator (VT4085)" width="320" align="right">

**Compares two 4-bit numbers: smaller, equal or greater.**

Two numbers of four bits go in, and one of three outputs goes high.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-magnitude_comparator-19.png" alt="The two low bits of each number are on pins, A1 A0 and B1 B0. Red: A is greater. Green: equal. Blue: A is smaller.">

*The two low bits of each number are on pins, A1 A0 and B1 B0. Red: A is greater. Green: equal. Blue: A is smaller.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make them equal, but not zero

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-magnitude_comparator-19-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- **Stop at a number:** a [counter](4-bit-counter-VT4161) on A, four switches on B, and OUT= stops it.
- **More bits:** the three outputs of the chip with the low bits into the three IN leads of the next.

On a single chip, IN= goes to VCC and the other two to ground.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **A0** | Number A, bit counting 1. A1, A2 and A3 count 2, 4 and 8. |
| **B0** | Number B, the same way. |
| **OUT>** | High when A is the greater. |
| **OUT=** | High when they are equal. |
| **OUT<** | High when A is the smaller. |
| **IN=** | From a chip that compared lower bits. Tie it to VCC when there is none. |
| **IN<** | As IN=. Ground when there is none. |
| **IN>** | As IN=. Ground when there is none. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-magnitude_comparator-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 4-Bit Magnitude Comparator (VT4085) |
