[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-eprom.png" alt="32 KB EPROM (VT27256)" width="320" align="right">

**32 kilobytes of program that stay without power. It comes with the Voltaic-65's BASIC in it.**

Memory that a computer can start from. Under the little window is the chip itself.

Its text in the drafting table names the program in it. There are six: `BASIC`, everything the [Voltaic-65](The-Voltaic-65-computer) knows, with its games, and the same with another program in place of the games, which starts by itself: `FACTORY` for the [Voltaic Works](The-Voltaic-Works), `OUTPOST` for the [outpost](The-outpost), and `RELAY` for the [relay](Relay-for-computers). `TERMINAL` is BASIC that fetches its program over a [cable](Computers-on-a-cable), and `STORE` is the computer that has it there. With no name, or another one, it is erased, and every byte of it is 255. For a table of your own, take the small [PROM](16x8-PROM-VT7416) and write its sixteen bytes yourself.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-eprom-20.png" alt="The last sixteen bytes of BASIC, D7 to D3 above and D0 to D2 below. The processor begins by reading addresses 12 and 13 here: 0 and 160, which make $A000. That is where BASIC starts. Where every lamp is lit, nothing was ever written.">

*The last sixteen bytes of BASIC, D7 to D3 above and D0 to D2 below. The processor begins by reading addresses 12 and 13 here: 0 and 160, which make $A000. That is where BASIC starts. Where every lamp is lit, nothing was ever written.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Look at address 13

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-eprom-20-b.png" alt="The same circuit, solved">

</details>

## Wiring it

**/CE** goes low while the address is one of its own, **/OE** while the [processor](8-Bit-processor-VT65C02) reads. A processor starts from an address at the very top, so this is what belongs up there.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 5 V. |
| **GND** | Ground. |
| **VPP** | Only for burning one. Tie it to the supply. |
| **A0** | Address: ones. A14 counts 16,384. |
| **D0** | The byte's ones. D7 counts 128. |
| **/CE** | Low chooses the chip. |
| **/OE** | Low lets it put the byte out. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-eprom-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 32 KB EPROM (VT27256) |

## See also

| | |
|---|---|
| **[BASIC](BASIC)** | The language of the Voltaic-65: every word it knows, and what it says when something is wrong. |
| **[16x8 PROM (VT7416)](16x8-PROM-VT7416)** | Sixteen bytes that you write in the drafting table. Set an address, read a byte. |
| **[8-Bit processor (VT65C02)](8-Bit-processor-VT65C02)** | An 8-bit processor with the instructions of the 65C02, the kind that home computers of the eighties had. |
