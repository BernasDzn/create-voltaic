[Machines and lights](Machines-and-lights) › Motors

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-three_phase_motor.png" alt="Three-Phase Motor" width="320" align="right">

**Twice the power of the single-phase motor in the same block. Starts smoothly, runs either way.**

Three windings, each a third of a turn from the next, fed by three waves, each a third of a period behind the last. Together they make one field that goes round and round, and the rotor runs after it. The single-phase motor has to make do with a field that only swings to and fro.

- 12 kVA in, **9.6 kW** at the shaft: 9600 SU at 128 RPM.
- 128 RPM at 50 Hz, less a few percent of [slip](Glossary#slip).
- Change any two lines and it runs **the other way**.
- With one line missing its field stands still, and so does the motor.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-three_phase_motor-22.png" alt="Straight on a line it draws five times its running current until it is up to speed.">

*Straight on a line it draws five times its running current until it is up to speed.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

In survival its three phases come from a [Motor Drive](Motor-Drive), which also starts it gently and gives it any speed you like.

## Terminals

| Terminal | What it is for |
|---|---|
| **L1** | First line, red. 240 V between any two lines. |
| **L2** | Second line, yellow. |
| **L3** | Third line, white. |
| **Earth (frame)** | The iron frame. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-three_phase_motor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Iron Sheet, 4 × [Medium Copper Cable](Wires), Shaft | Three-Phase Motor |

## See also

| | |
|---|---|
| **[Motor Drive](Motor-Drive)** | Runs a three-phase motor at any speed, forward and backward, from DC. Brakes it back into the battery. |
| **[Induction Motor](Induction-Motor)** | A plain, sturdy AC motor. Holds just under 128 RPM at 50 Hz, whatever the load. |
| **[Creative Three-Phase Supply](Creative-Three-Phase-Supply)** | Three sines a third of a turn apart, with the neutral brought out. |
