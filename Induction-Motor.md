[Machines and lights](Machines-and-lights) › Motors

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-induction_motor.png" alt="Induction Motor" width="320" align="right">

**A plain, sturdy AC motor. Holds just under 128 RPM at 50 Hz, whatever the load.**

Nothing touches its rotor: the field of the winding sweeps past and drags it along. It always turns a little slower than the field, and that **slip** is what makes its torque. More load, more [slip](Glossary#slip).

- 6 kVA in, 4.8 kW at the shaft.
- Its speed comes from the **frequency**, not the voltage. Slow the alternator and every induction motor on the line slows with it.
- It draws five or six times its running current for a few seconds while it starts.
- For any speed you like, take a [Three-Phase Motor](Three-Phase-Motor) with a [Motor Drive](Motor-Drive).
- Past two and a half times its rated load it stalls, and then draws starting current until something gives.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-induction_motor-22.png" alt="The spike when it starts is what trips breakers that are set too low.">

*The spike when it starts is what trips breakers that are set too low.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Start it and stall it

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-induction_motor-22-b.png" alt="The same circuit, solved">

</details>

Its magnetising current makes the [power factor](Power-factor) lag. With several of them on a line, a [Capacitor Bank](Capacitor-Bank) pays for itself.

## Terminals

| Terminal | What it is for |
|---|---|
| **+** | 240 V AC. Red cap. |
| **−** | The other side of the AC. Blue cap. |
| **Earth (frame)** | The iron frame. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-induction_motor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Iron Sheet, 2 × Andesite Alloy, 2 × Copper Sheet, Shaft | Induction Motor |

## See also

| | |
|---|---|
| **[Three-Phase Motor](Three-Phase-Motor)** | Twice the power of the single-phase motor in the same block. Starts smoothly, runs either way. |
| **[Power Transformer](Power-Transformer)** | Trades 2400 V for 240 V and back. AC only. 2 × 2 × 2 blocks, 25 kVA. |
| **[Capacitor Bank](Capacitor-Bank)** | Cancels the lagging current of motors and furnaces on a 2400 V line. |
| **[DC Motor](DC-Motor)** | Turns DC into shaft power. 128 RPM at 120 V, and its speed follows the voltage. |
