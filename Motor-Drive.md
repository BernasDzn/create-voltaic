[Machines and lights](Machines-and-lights) › Motors

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-motor_drive.png" alt="Motor Drive" width="320" align="right">

**Runs a three-phase motor at any speed, forward and backward, from DC. Brakes it back into the battery.**

An AC motor turns as fast as its supply's frequency lets it. So this cabinet makes its own: three phases of whatever frequency you want, from standstill to 100 Hz, that is from 0 to **256 RPM**.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-motor_drive-19.png" alt="Volts and hertz rise together up to 50 Hz, so that the motor's iron stays just as magnetized at every speed.">

*Volts and hertz rise together up to 50 Hz, so that the motor's iron stays just as magnetized at every speed.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Run it backward at half speed

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-motor_drive-19-b.png" alt="The same circuit, solved">

</details>

Hold right-click on it and drag to set the speed. Stop is in the middle, backward to the left.

## What it gives you

- **Any speed from the motor itself.** No gearboxes and no speed controller, and the motor holds what you set, loaded or not. The drive feels the load in the current and makes up for the slip.
- **Full torque from a standstill**, without the starting current: it goes up in two seconds or so and never draws more than one and a half times its rating.
- **It brakes into the battery.** Turn it down and the turning mass drives the motor, which makes power, and the drive puts it back into the DC side. If nothing there takes it, a resistor in the cabinet burns it.
- **Backward** without a clutch or a gearshift.

Above 128 RPM the volts have nowhere left to go. The motor keeps its power, 9.6 kW, and its torque sinks as it goes faster.

## Redstone

- A signal **winds the speed down**, as on a [Field Controller](Field-Controller): at 15 the motor stops, at 7 or 8 it runs at half speed.
- A signal on its **right side**, the one with the two arrows, turns the motor the other way. It slows down, stops and goes up again by itself.

So a lift needs a drive, one lever for up and down and one contact at each end that stops it. A comparator reads the load.

## Wiring it

Three wires to the motor, in any order: change two of them and it runs the other way. Several motors can hang on one drive and all run together, as long as they need no more than its 12 kVA. They must be three-phase ones: a plain [Induction Motor](Induction-Motor) wants its 50 Hz.

It takes DC only. From an AC line, put a [Rectifier](Mercury-Arc-Rectifier) before it. At full load it draws about 90 amps at 120 V, but only 23 from four batteries in series.

The window shows the motor's speed, or why it stopped: `OL` too much load, `HOT` too much for too long, `LO` a supply that can't keep up, `HI` too many volts. It tries again by itself.

## Terminals

| Terminal | What it is for |
|---|---|
| **DC +** | DC in, 100 to 2500 V. On the reader's left, red. |
| **DC −** | DC in, the return. |
| **L1** | To the motor. On the reader's right, red. |
| **L2** | To the motor, yellow. |
| **L3** | To the motor, white. |
| **Earth (frame)** | The steel cabinet. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-motor_drive-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 6 × IGBT, Electrolytic Capacitor, Brass Sheet, Iron Sheet | Motor Drive |

## See also

| | |
|---|---|
| **[Three-Phase Motor](Three-Phase-Motor)** | Twice the power of the single-phase motor in the same block. Starts smoothly, runs either way. |
| **[Inverter](Inverter)** | Turns DC into 240 V AC, 10 kVA, and charges the battery back from the AC when you ask it to. |
| **[Field Controller](Field-Controller)** | A lever that swings a generator's field from full reverse to full forward. |
| **[A drive with a handle](A-drive-with-a-handle)** | From full speed ahead through standstill to full speed back, with full torque at every point. The Ward Leonard drive. |
