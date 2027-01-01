[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-motor_driver.png" alt="Motor driver (VT293)" width="320" align="right">

**Two H-bridges: run two motors forwards, backwards or not at all.**

Each output can pull up to the motor supply or down to ground. Put a load **between** two of them and the inputs decide which way the current flows.

| A | B | Between the outputs |
|---|---|---|
| high | low | Forwards |
| low | high | Backwards |
| same | same | Nothing, and a motor brakes |

EN low lets both go, and a motor coasts.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-motor_driver-26.png" alt="Click A and B. The lamp lights either way, and the two LEDs show which. MOTOR feeds the load 12 V while the logic runs on 5 V.">

*Click A and B. The lamp lights either way, and the two LEDs show which. MOTOR feeds the load 12 V while the logic runs on 5 V.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Turn it round

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-motor_driver-26-b.png" alt="The same circuit, solved">

</details>

## Wiring it

VCC1 is for its own logic and VCC2 for the load. They can be the same 5 V, but then little is left for the load: a bridge drops about 2.5 V, half at each end.

Clamp diodes for a motor's coil are inside.

## What kills it

More than 0.6 A for long at each output.

## Leads

| Lead | What it is for |
|---|---|
| **VCC1** | Supply of its logic, 5 V. |
| **VCC2** | Supply of the motors, up to 36 V. |
| **EN12** | High switches the first pair of outputs on. |
| **1A** | High makes 1Y high, low makes it low. |
| **1Y** | First output, 0.6 A. |
| **2A** | Input of the second output. |
| **2Y** | Second output. |
| **EN34** | The same for outputs 3 and 4. |
| **GND** | Four ground leads. They also carry the heat away. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-motor_driver-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 2 × Motor Driver (VT293) |
