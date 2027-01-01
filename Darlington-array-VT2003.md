[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-darlington_array.png" alt="Darlington array (VT2003)" width="320" align="right">

**Seven switches for lamps, relays and steppers, worked straight from logic.**

A logic chip gives a few milliamps. A relay wants fifty. Each of these seven takes the one and switches the other: a high input pulls its output, on the far side of the chip, down to ground.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-darlington_array-13.png" alt="Click the inputs. The lamps hang between 12 V and the outputs.">

*Click the inputs. The lamps hang between 12 V and the outputs.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light all three

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-darlington_array-13-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Load from its supply to the output, up to 0.5 A each. The outputs only pull **down**; they give nothing.

**COM goes to the loads' supply.** When a relay's coil is switched off, its current has to go somewhere, and a diode from each output to COM takes it. Leave COM open and the kick lands on the transistor.

## What kills it

Heat, with several outputs at full current: each drops about a volt. Outputs can be joined, with their inputs, to share a big load.

## Leads

| Lead | What it is for |
|---|---|
| **1B** | First input: 5 V logic, no resistor needed. 2B to 7B are the others. |
| **1C** | First output, opposite its input. Pulls to ground. |
| **COM** | To the loads' supply, for the clamp diodes. |
| **GND** | Ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-darlington_array-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 2 × Darlington Array (VT2003) |
