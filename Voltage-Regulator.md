[Power](Power) › Holding the voltage

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-voltage_regulator.png" alt="Voltage Regulator" width="320" align="right">

**Holds a generator's voltage steady by itself, whatever the load.**

A coil across the output pulls on a spring. The spring squeezes a stack of carbon discs in the generator's field circuit. Voltage too high: the coil pulls harder, the stack loosens, its resistance climbs from 4 towards 240 Ω, the field weakens, and the voltage comes back.

It holds a machine within a percent or two from no load to full load, so the lamps no longer dim when a motor starts.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-voltage_regulator-19.png" alt="Switch the heater on. The voltage dips, the pile tightens, and it comes back.">

*Switch the heater on. The voltage dips, the pile tightens, and it comes back.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Keep 120 V with the heater on

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-voltage_regulator-19-b.png" alt="The same circuit, solved">

</details>

## Wiring the pile

| Machine | Pile circuit |
|---|---|
| Dynamo | dynamo + → pile → F+, and F− → dynamo −. It still excites itself, through the pile. |
| Alternator | battery + → pile → F+, and F− → battery −. |

**Hold right-click on it and drag** to set the voltage it holds: 24 V to 3000 V in steps. On AC it reads the [RMS](Glossary#rms) voltage.

> **Note:** It can only weaken or restore the field. If the shaft is too slow for the voltage you ask for, the pile is squeezed fully tight and the machine gives what it can. Turn the shaft a little faster than the voltage needs, or its rheostat up to 132 V.

## Terminals

| Terminal | What it is for |
|---|---|
| **sense +** | Across the voltage it should hold: the generator's output, or the far end of a long line. |
| **sense −** | The other side of that voltage. |
| **pile (to the field)** | The carbon pile, in series with the generator's field. |
| **pile (to the field)** | The pile's other end. Either way round. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-voltage_regulator-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Brass Sheet, [Light Copper Wire](Wires), 2 × Coal, Brass Casing, Iron Sheet | Voltage Regulator |

## See also

| | |
|---|---|
| **[Dynamo](Dynamo)** | A small DC generator. Gives 120 V at 128 RPM and up to 20 A. |
| **[Alternator](Alternator)** | Makes 2400 V AC at 50 Hz, up to 40 kVA. 3 × 3 × 2 blocks. |
| **[Field Controller](Field-Controller)** | A lever that swings a generator's field from full reverse to full forward. |
