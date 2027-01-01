[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-processor.png" alt="8-Bit processor (VT65C02)" width="320" align="right">

**An 8-bit processor with the instructions of the 65C02, the kind that home computers of the eighties had.**

It does one thing over and over: put out an **address**, and read or write the byte there. Everything else in a computer is what answers at which address.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-processor-21.png" alt="The oldest trick to see one alive. The data lines are wired to the byte $EA, 'do nothing', so that is what it reads wherever it looks. Click /RES to let it go: the lamps count the addresses up, one for every two beats, A0 on the left.">

*The oldest trick to see one alive. The data lines are wired to the byte $EA, "do nothing", so that is what it reads wherever it looks. Click /RES to let it go: the lamps count the addresses up, one for every two beats, A0 on the left.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Let it run

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-processor-21-b.png" alt="The same circuit, solved">

</details>

## A cycle

| PHI2 | On the bus |
|---|---|
| low | the address and R/W settle, and nobody drives the data |
| high | whoever lives at that address answers, or takes the byte |
| falls | the byte is taken |

## Starting

When /RES goes high it reads the two bytes at $FFFC and $FFFD and goes on at the address they make. So there has to be memory that never forgets up there: an [EPROM](32-KB-EPROM-VT27256). /IRQ goes by way of $FFFE, /NMI by way of $FFFA.

It knows all instructions of the 65C02, `STZ`, `BRA`, `PHX`, `WAI` and `STP` among them, but for the four that set and test single bits (`RMB`, `SMB`, `BBR`, `BBS`). `WAI` stops it until an interrupt, and while it waits it costs next to nothing.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 5 V. |
| **GND** | Ground. |
| **A0** | Address: ones. A15 counts 32,768. |
| **D0** | The byte's ones, in and out. D7 counts 128. |
| **R/W** | High while it reads, low while it writes. |
| **PHI2** | The clock. One cycle on the bus for each beat. |
| **SYNC** | High while it fetches an instruction. |
| **/IRQ** | Low asks it to stop what it does and look. Tie it high through 10 kΩ. |
| **/NMI** | Falling, the same, and it can't refuse. Tie it high through 10 kΩ. |
| **/RES** | Low holds it still. Let go, and it starts from the beginning. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-processor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 8-Bit Processor (VT65C02) |

## See also

| | |
|---|---|
| **[Computers](Computers)** | A home computer with a screen and a keyboard, programmed in BASIC. It plays games, and it can run your factory. |
| **[Building your own](Building-your-own)** | What a computer needs at the least, where everything is, and how to add a board of your own. |
| **[32 KB RAM (VT62256)](32-KB-RAM-VT62256)** | 32 kilobytes that you can write and read as often as you like, for as long as there is power. |
| **[32 KB EPROM (VT27256)](32-KB-EPROM-VT27256)** | 32 kilobytes of program that stay without power. It comes with the Voltaic-65's BASIC in it. |
