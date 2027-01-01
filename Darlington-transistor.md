[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-darlington.png" alt="Darlington transistor" width="320" align="right">

**Two transistors in one package: a milliamp in, amps out.**

The first transistor's current feeds the second one's base, so their gains multiply. With a [gain](Glossary#gain) of 2000 the few milliamps of a logic output or a sensor switch a lamp, a relay or a motor.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-darlington-12.png" alt="Compare the two currents once the lamp is on.">

*Compare the two currents once the lamp is on.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the lamp

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-darlington-12-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Load between VCC and the collector, emitter on ground, and a resistor of 1 to 10 kΩ into the base. A diode inside runs from emitter to collector, but a coil still wants a diode of its own across it.

## Good to know

- Two junctions stand between base and emitter, so it takes 1.3 V to start where an [NPN](NPN-transistor) takes 0.65 V.
- It never pulls all the way down. Expect 0.7 to 1 V left across it when it is on, and heat to match.

## What kills it

Heat. The package sheds 8 W. Half on, with volts across it and amps through it, is the hard place; fully on or fully off is easy.

## Leads

| Lead | What it is for |
|---|---|
| **B** | Base. Needs about 1.3 V before anything happens. |
| **C** | Collector, to the load. |
| **E** | Emitter, usually ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-darlington-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | 2 × NPN Transistor, Iron Sheet | Darlington Transistor |
