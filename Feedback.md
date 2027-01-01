[How electricity works](How-electricity-works) › Signals

**Let a machine see what it does. The other way round, let it egg itself on.**

**Against itself (negative).** Measure the result, compare it with what you wanted, push the difference back. It corrects whatever goes wrong, even things you never thought of.

- A [Voltage Regulator](Voltage-Regulator) looks at a dynamo's voltage and squeezes its field.
- An [op-amp](Dual-op-amp-VT358) looks at a tenth of its own output, and so amplifies exactly ten times.
- A governor looks at a shaft, and brakes it.

Two things can spoil it. Too little push, and it settles near what you wanted but not on it. Too much delay, and it is always correcting what was wrong a moment ago: it swings to and fro, or **hunts**.

**With itself (positive).** Give back the result in step and it grows until something stops it.

- A little: the output sticks to where it is, and a slow or noisy input no longer makes it chatter. That is a [Schmitt trigger](Hex-Schmitt-inverter-VT4014).
- More: it swings by itself. That is an oscillator, and a radio's [reaction knob](RF-coupler) turned up too far.
- A dynamo starts that way: a little magnetism makes a little voltage, that makes more field, and so on until the iron is full.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/principles-feedback-24.png" alt="Both kinds at once. The gate eggs itself over the edge each time, and the resistor always pulls the capacitor back the other way.">

*Both kinds at once. The gate eggs itself over the edge each time, and the resistor always pulls the capacitor back the other way.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## See also

| | |
|---|---|
| **[Dual op-amp (VT358)](Dual-op-amp-VT358)** | Two amplifiers that multiply the difference of their inputs by a very large number. |
| **[Voltage Regulator](Voltage-Regulator)** | Holds a generator's voltage steady by itself, whatever the load. |
| **[Boards that notice things](Boards-that-notice-things)** | Heat, dark, noise, speed and iron. Five boards that are ready in the drafting table. |
