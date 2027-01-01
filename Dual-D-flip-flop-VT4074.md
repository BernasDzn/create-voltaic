[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_flip_flop.png" alt="Dual D flip-flop (VT4074)" width="320" align="right">

**Two one-bit memories. At each rise of its clock, Q takes what D is.**

It looks at D for an instant and then doesn't care. Join **/Q to D** and each rise turns it over: a button that is on, off, on, off, or a [clock](Glossary#clock) divided by two.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_flip_flop-19.png" alt="One press on, one press off. The unused half has its inputs tied to ground.">

*One press on, one press off. The unused half has its inputs tied to ground.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Switch the LED on and let go

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_flip_flop-19-b.png" alt="The same circuit, solved">

</details>

## Leads

| Lead | What it is for |
|---|---|
| **D1** | What Q1 takes at the next rise. |
| **CLK1** | The first one's clock. |
| **Q1** | Its output. |
| **/Q1** | The opposite of its output. |
| **CLR1** | High makes Q1 low at once. To ground if you don't need it. |
| **D2** | The second one's leads work the same way. |
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_flip_flop-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Dual D Flip-Flop (VT4074) |

## See also

| | |
|---|---|
| **[4-bit register (VT4173)](4-bit-register-VT4173)** | Four bits of memory that take a new value only when told. |
| **[Dual J-K flip-flop (VT14027)](Dual-J-K-flip-flop-VT14027)** | Two flip-flops that can set, reset, hold or change over on each clock. |
| **[4-bit counter (VT4161)](4-bit-counter-VT4161)** | Counts from 0 to 15 in binary, and can be loaded, cleared and chained. |
