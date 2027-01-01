[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-oscillator_counter.png" alt="14-stage counter and oscillator (VT14060)" width="320" align="right">

**A slow clock on one chip: its own oscillator and fourteen halvings after it.**

A resistor and a small capacitor set a quick oscillator, and the counter after it makes that slow. Minutes come from parts that would give a [timer](Timer-VT555) milliseconds.

The oscillator runs at about **0.45 / (R × C)**.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-oscillator_counter-19.png" alt="No clock comes in from outside. Q7 is on the left and Q4 on the right.">

*No clock comes in from outside. Q7 is on the left and Q4 on the right.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

Three parts meet at one point: the timing resistor from RTC, the capacitor from CTC, and a resistor ten times bigger from RS.

- With 27 kΩ and 1 µF it runs at 16 Hz: Q4 flashes once a second, and Q14 takes a quarter of an hour.
- **A delay that ends:** an output, through a [diode](Diode), back to RS stops the oscillator when that output goes high.

It has no leads for Q1, Q2, Q3 and Q11.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **RS** | The oscillator's input. A resistor ten times the timing one goes here. |
| **RTC** | To the timing resistor. |
| **CTC** | To the timing capacitor. |
| **RST** | High stops it at 0. Tie it to ground to let it run. |
| **Q4** | The oscillator divided by 16. Q5 and on halve it further. |
| **Q14** | The oscillator divided by 16384. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-oscillator_counter-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 14-Stage Counter and Oscillator (VT14060) |
