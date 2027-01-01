[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-parallel_load_register.png" alt="Parallel-in shift register (VT4165)" width="320" align="right">

**Eight inputs down one wire: loads them all at once, then sends them out one by one.**

The [595](8-bit-latched-shift-register-VT4595) the other way round. A low on **/LD** takes a picture of the eight inputs, and each [clock](Glossary#clock) then moves it one place to the way out. H is there at once and A comes last.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-parallel_load_register-19.png" alt="The inputs are wired to 1 1 0 0 1 0 1 0, A to H. Press B1 to load them and watch them come out backwards, two a second.">

*The inputs are wired to 1 1 0 0 1 0 1 0, A to H. Press B1 to load them and watch them come out backwards, two a second.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

Eight switches with [pull-ups](Resistor-network) on A to H. Pulse /LD, read QH, clock, read again.

More inputs: QH of one into SER of the next, with their clocks and loads joined.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **/LD** | Low takes A to H in. High lets them shift. |
| **CLK** | Each rise shifts one place toward QH. |
| **INH** | High stops the clock. Tie it to ground. |
| **A** | Input that comes out last. B to H follow. |
| **H** | Input that comes out first. |
| **SER** | What fills in from behind: the QH of another chip, or ground. |
| **QH** | The bits, one after another. |
| **/QH** | Their opposite. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-parallel_load_register-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Parallel-In Shift Register (VT4165) |
