[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_decoder_2to4.png" alt="Dual 2-to-4 decoder (VT4139)" width="320" align="right">

**Two separate decoders, each turning two bits into one low output out of four.**

| /G | B | A | Low |
|---|---|---|---|
| 0 | 0 | 0 | /Y0 |
| 0 | 0 | 1 | /Y1 |
| 0 | 1 | 0 | /Y2 |
| 0 | 1 | 1 | /Y3 |
| 1 | either | either | none |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_decoder_2to4-21.png" alt="Click B and A to choose, and /G to switch the lot off.">

*Click B and A to choose, and /G to switch the lot off.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the last one

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_decoder_2to4-21-b.png" alt="The same circuit, solved">

</details>

## Wiring it

As its [bigger brother](3-to-8-decoder-VT4138). Use one half to choose between the two others and you have eight outputs.

Tie the enable of a half you don't use to VCC.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1/G** | Low switches the first decoder on. |
| **1A** | Counts 1. |
| **1B** | Counts 2. |
| **1/Y0** | Low when the number is 0. 1/Y1 to 1/Y3 follow. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_decoder_2to4-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Dual 2-to-4 Decoder (VT4139) |
