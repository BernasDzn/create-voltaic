[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_flip_flop.png" alt="Octal flip-flop (VT4374)" width="320" align="right">

**Eight flip-flops: they take their inputs at the instant the clock rises.**

A byte of memory. The outputs change at one moment only, when **CLK** goes from low to high, and hold until the next time.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_flip_flop-15.png" alt="Set the inputs, then press B1. Nothing you do to them matters until you press it again.">

*Set the inputs, then press B1. Nothing you do to them matters until you press it again.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Store a one, then take its input away

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_flip_flop-15-b.png" alt="The same circuit, solved">

</details>

## Wiring it

This is what makes a machine keep step: put one between each stage and the next, all on one [clock](Glossary#clock), and every stage has until the next tick to work out its answer.

The [latch](Octal-latch-VT4373) has the same leads but follows its inputs for as long as LE is high. For a clock enable as well, see the [4-bit register](4-bit-register-VT4173).

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **CLK** | The outputs take the inputs as this rises, and only then. |
| **/OE** | High lets go of the outputs. Tie it to ground if they needn't share. |
| **D1** | First input. |
| **Q1** | First output, next to its input. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_flip_flop-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Octal Flip-Flop (VT4374) |
