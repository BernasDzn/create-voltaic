[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_latch.png" alt="Octal latch (VT4373)" width="320" align="right">

**Eight latches: they follow their inputs, or hold what they last saw.**

While **LE** is high it is transparent, a byte of plain wire. When LE falls it keeps what was there and stops listening.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_latch-15.png" alt="Click LE to open it, set some inputs, click LE again to close it. Then change the inputs.">

*Click LE to open it, set some inputs, click LE again to close it. Then change the inputs.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Hold a one while its input is off

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_latch-15-b.png" alt="The same circuit, solved">

</details>

## Wiring it

It catches a byte that is only on a bus for a moment, and /OE puts it back on one when it is wanted.

If the inputs change while LE is high, so do the outputs. To take one sample at one moment, use the [flip-flops](Octal-flip-flop-VT4374), which have the same leads.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **LE** | High: outputs follow inputs. Low: they hold. |
| **/OE** | High lets go of the outputs. Tie it to ground if they needn't share. |
| **D1** | First input. |
| **Q1** | First output, next to its input. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-octal_latch-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Octal Latch (VT4373) |
