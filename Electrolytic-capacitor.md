[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-electrolytic.png" alt="Electrolytic capacitor" width="320" align="right">

**A big capacitor in a small can, for smoothing supplies and slow timing. It has a + side.**

An electrolytic holds far more charge than a [ceramic capacitor](Capacitor) of the same size, so it does the slow jobs: holding a supply steady while the load jumps about, smoothing what a [bridge rectifier](Bridge-rectifier) gives, and setting times of a second or more.

It charges through a resistor along a curve that covers 63 % of the way in one **time constant**, R × C seconds. With 10 kΩ and 100 µF that is one second.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-electrolytic-13.png" alt="Throw the switch and watch it fill through 10 kΩ. A bigger one takes longer.">

*Throw the switch and watch it fill through 10 kΩ. A bigger one takes longer.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Fill it past 4.5 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-electrolytic-13-b.png" alt="The same circuit, solved">

</details>

## Wiring it

The + lead goes to the more positive side. Across a supply, that is VCC to + and ground to the stripe. Put one near anything that takes its current in gulps: a motor driver, a buzzer, an audio amplifier.

## What kills it

- **Backwards.** The oxide inside only blocks one way. Reversed, it conducts, heats, and the vent in the top opens.
- **More than 63 V.** Same end, by another road.
- **Hard ripple.** A small one across a big rectifier warms with every pulse. Use a bigger value.

> **Tip:** For fast jobs, such as a clean supply right at a chip, a small ceramic does better. Boards often carry both.

## Leads

| Lead | What it is for |
|---|---|
| **+** | The side that must stay the more positive one. |
| **-** | The side with the stripe, usually on ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-electrolytic-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Iron Sheet, 2 × Paper, Dried Kelp | 2 × Electrolytic Capacitor |

## Used to make

[Inverter](Inverter), [Motor Drive](Motor-Drive), [Receiving Coil](Receiving-Coil), [Solar Charger](Solar-Charger)
