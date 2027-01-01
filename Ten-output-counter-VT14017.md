[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-johnson_counter.png" alt="Ten-output counter (VT14017)" width="320" align="right">

**Ten outputs that go high one after another.**

Each [clock](Glossary#clock) moves the high from one output to the next, and after Q9 it starts over. No decoding, no binary: one output, one thing to do.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-johnson_counter-16.png" alt="One resistor is enough for ten LEDs, since only one is lit at a time. RST sends it back to the start.">

*One resistor is enough for ten LEDs, since only one is lit at a time. RST sends it back to the start.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

- **A sequence:** a [timer](Timer-VT555) on the clock, and each output works one step of a machine through a [driver](Darlington-array-VT2003).
- **Fewer steps:** run the output after the last one you want back to RST. With Q4 on RST it goes round in four.
- Join outputs through [diodes](Diode) to make one thing happen on several steps.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **CLK** | Steps as it rises. |
| **/CE** | High stops it. Tie it to ground. |
| **RST** | High sends it back to Q0. |
| **Q0** | High first. Q1 to Q9 follow; they are not in order round the chip. |
| **CO** | One cycle for every ten clocks. To the next one's CLK. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-johnson_counter-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Ten-Output Counter (VT14017) |
