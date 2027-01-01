[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shift_register.png" alt="4-bit shift register (VT4194)" width="320" align="right">

**Four bits in a row that step along at each clock.**

Join **Q4 back to SER** and a pattern runs round for ever.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shift_register-20.png" alt="LOAD puts a one in the first place. Let it go and the one runs round.">

*LOAD puts a one in the first place. Let it go and the one runs round.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Set the light running

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shift_register-20-b.png" alt="The same circuit, solved">

</details>

It turns a word into a train of bits on one wire, and the other way round. The [data link](Data-over-the-air) sends its words that way.

## Leads

| Lead | What it is for |
|---|---|
| **SER** | What goes into the first place at the next rise. |
| **P1** | Loaded into the first place while LOAD is high; P2 to P4 likewise. |
| **LOAD** | High: take P1 to P4 at the next rise instead of shifting. |
| **CLK** | Each rise is one step. |
| **CLR** | High clears all four at once. |
| **Q1** | First place; Q2 to Q4 follow. |
| **Q4** | Last place, and the way on to the next chip's SER. |
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shift_register-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 4-Bit Shift Register (VT4194) |

## See also

| | |
|---|---|
| **[8-bit latched shift register (VT4595)](8-bit-latched-shift-register-VT4595)** | Eight outputs from three wires: send the bits one by one, then show them all at once. |
| **[8-bit shift register (VT4164)](8-bit-shift-register-VT4164)** | An eight-bit shift register with every bit on a lead. |
| **[4-bit register (VT4173)](4-bit-register-VT4173)** | Four bits of memory that take a new value only when told. |
| **[Data over the air](Data-over-the-air)** | Send four-bit words from one board to another, by radio. |
