[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-register.png" alt="4-bit register (VT4173)" width="320" align="right">

**Four bits of memory that take a new value only when told.**

With **EN** high, each rise of the [clock](Glossary#clock) copies D to Q. With EN low the clock may run on, and nothing changes. So one clock can serve a whole computer, and each register listens only when it is spoken to.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-register-18.png" alt="The clock ticks once a second. Set the D inputs and EN, and watch when the lights follow.">

*The clock ticks once a second. Set the D inputs and EN, and watch when the lights follow.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Store a one in the first bit, then stop listening

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-register-18-b.png" alt="The same circuit, solved">

</details>

> **Note:** The clock needs a clean edge. A button bounces, and each bounce counts: put a [Schmitt trigger](Hex-Schmitt-inverter-VT4014) between.

## Leads

| Lead | What it is for |
|---|---|
| **D1** | First bit in; D2 to D4 likewise. |
| **Q1** | First bit out; Q2 to Q4 likewise. |
| **CLK** | Each rise is a moment to load. |
| **EN** | High: load at the next rise. Low: keep what is there. |
| **CLR** | High clears all four at once. |
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-register-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 4-Bit Register (VT4173) |

## See also

| | |
|---|---|
| **[4-bit shift register (VT4194)](4-bit-shift-register-VT4194)** | Four bits in a row that step along at each clock. |
| **[Dual D flip-flop (VT4074)](Dual-D-flip-flop-VT4074)** | Two one-bit memories. At each rise of its clock, Q takes what D is. |
| **[Octal flip-flop (VT4374)](Octal-flip-flop-VT4374)** | Eight flip-flops: they take their inputs at the instant the clock rises. |
| **[The Voltaic-4 computer](The-Voltaic-4-computer)** | Four boards make a four-bit computer that you can program with sixteen bytes. |
