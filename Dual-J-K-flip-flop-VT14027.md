[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_jk.png" alt="Dual J-K flip-flop (VT14027)" width="320" align="right">

**Two flip-flops that can set, reset, hold or change over on each clock.**

Two inputs, four things to do when the [clock](Glossary#clock) rises.

| J | K | Q becomes |
|---|---|---|
| 0 | 0 | what it was |
| 1 | 0 | 1 |
| 0 | 1 | 0 |
| 1 | 1 | the opposite |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_jk-25.png" alt="Set J and K, then press B1.">

*Set J and K, then press B1.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make it change over at each press

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_jk-25-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- **Press on, press off:** J and K to VCC and a clean button on the clock.
- **Halve a frequency:** the same, with a signal on the clock. One after the other, the two divide by four.

Tie SET and RST to ground. They act without waiting for the clock.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **J1** | High on the clock's rise: go to 1. |
| **K1** | High on the clock's rise: go to 0. Both high: change over. |
| **CLK1** | Acts as it rises. |
| **SET1** | High forces Q1 to 1 at once. Tie it to ground. |
| **RST1** | High forces Q1 to 0 at once. Tie it to ground. |
| **Q1** | First flip-flop's output. |
| **/Q1** | Its opposite. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_jk-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Dual J-K Flip-Flop (VT14027) |
