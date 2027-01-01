[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-counter_4bit.png" alt="4-bit counter (VT4161)" width="320" align="right">

**Counts from 0 to 15 in binary, and can be loaded, cleared and chained.**

All four bits change together on the [clock](Glossary#clock), so what they say is always a whole number.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-counter_4bit-19.png" alt="The LEDs count 8, 4, 2, 1. COUNT holds it, /CLR sends it home.">

*The LEDs count 8, 4, 2, 1. COUNT holds it, /CLR sends it home.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Stop it at 12

## Wiring it

Tie /CLR, /LOAD, ENP and ENT to VCC and it counts for ever.

- **Count to another number:** a [NAND](Dual-4-input-NAND-VT4020) on the outputs that make the last number, into /LOAD, with A to D on ground. It goes back to 0 at the next clock.
- **Count further:** RCO into the next one's ENT, and the same clock to both.

> **Note:** Counting chips are the heaviest to simulate. Clock them at a few [hertz](Glossary#hertz), a few tens at the most: a board with many of them clocked faster runs in slow motion.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **CLK** | Counts as it rises. |
| **ENP** | Must be high to count. |
| **ENT** | Must be high to count, and for RCO. |
| **/CLR** | Low sets it to 0 at once. |
| **/LOAD** | Low: the next clock takes A to D instead of counting. |
| **A** | To load: counts 1. B, C and D count 2, 4 and 8. |
| **QA** | Counts 1. QB, QC and QD count 2, 4 and 8. |
| **RCO** | High at 15. To the ENT of the next chip. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-counter_4bit-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 4-Bit Counter (VT4161) |
