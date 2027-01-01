[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-phototransistor.png" alt="Phototransistor" width="320" align="right">

**A transistor with a window: light is its base current.**

Light frees a little current in the base, and the transistor multiplies it a few hundred times. A [photodiode](Photodiode) gives microamps in full light. This gives milliamps, enough to work a logic input with one resistor.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-phototransistor-11.png" alt="10 kΩ from the emitter to ground turns the current into a voltage.">

*10 kΩ from the emitter to ground turns the current into a voltage.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Find the light that brings the output to half

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-phototransistor-11-b.png" alt="The same circuit, solved">

</details>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-phototransistor-31.png" alt="The resistor sets how much light it takes. More ohms, more sensitive.">

*The resistor sets how much light it takes. More ohms, more sensitive.*

## Wiring it

Collector to VCC and a resistor from emitter to ground gives a voltage that **rises** with light. The other way about, resistor on top and emitter on ground, it falls.

For a clean on and off, follow it with a [comparator](Dual-comparator-VT393) or a [Schmitt inverter](Hex-Schmitt-inverter-VT4014). On a placed board it sees the light at the board: sky, lamps and the shadow of whoever leans over it.

## Leads

| Lead | What it is for |
|---|---|
| **C** | Collector, the more positive side. |
| **E** | Emitter, the longer way to ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-phototransistor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | NPN Transistor, Glass Pane | Phototransistor |

## Used to make

Optocoupler
