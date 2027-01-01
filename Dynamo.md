[Power](Power) › Generators

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-dynamo.png" alt="Dynamo" width="320" align="right">

**A small DC generator. Gives 120 V at 128 RPM and up to 20 A.**

Turn its shaft and it makes DC. What you draw from it comes back as stress on the shaft, **1 SU for every watt** and about 70 for its own field. A water wheel lights one 100 W lamp; the full 2.4 kW takes a windmill or a steam engine. [What runs what](Light-your-first-lamp#how-much-will-it-run).

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-dynamo-17.png" alt="Throw the switch, then slow the shaft. Below about 80 RPM the field lets go and the voltage collapses.">

*Throw the switch, then slow the shaft. Below about 80 RPM the field lets go and the voltage collapses.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the lamp
- [ ] **Try:** Stop the shaft until the dynamo dies, then bring it back

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-dynamo-17-b.png" alt="The same circuit, solved">

</details>

## It excites itself

A dynamo needs a magnetic field to make a voltage, and a voltage to make its field. It starts from the trace of magnetism left in its iron: a volt or two drives a little field current, that makes more voltage, and in a second or two it has built up.

- Below about **80 RPM** the field never catches, and the dynamo gives a volt or two.
- **Hold right-click on it and drag** to set its field [rheostat](Glossary#rheostat), from 96 to 144 V at 128 RPM.
- Which way the shaft turns makes no difference. + stays +.
- Ask for more than the shaft has and it **slips**: the voltage sags until the load takes no more than there is. The shaft itself keeps turning.
- Under load the voltage sags a little anyway: the [armature](Glossary#armature) drops some volts, and the lower voltage weakens the field too.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-dynamo-49.png" alt="Heavier loads are to the right. The voltage falls, then the field lets go altogether.">

*Heavier loads are to the right. The voltage falls, then the field lets go altogether.*

## Feeding the field yourself

Wire anything to F+ or F− and the links come off: the field now takes only what you give it. That is how a [Voltage Regulator](Voltage-Regulator) holds the output steady, how a dynamo that turns far too slowly to excite itself still makes a few steady volts (at 12 RPM, with its field on a 120 V line, about 12 V for [circuit boards](Your-first-circuit-board#power-for-it)), and how a [Field Controller](Field-Controller) turns a dynamo and a motor into a [Ward Leonard drive](A-drive-with-a-handle).

## Terminals

| Terminal | What it is for |
|---|---|
| **armature +** | The output. Wire it to + of whatever you feed. |
| **armature −** | The other side of the output, back from the load's −. |
| **field F+** | The field winding. Leave F+ and F− empty and the dynamo feeds its own field. |
| **field F−** | The other end of the field winding. |
| **Earth (frame)** | The iron frame. Wire it to earth so that a failed winding trips something. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-dynamo-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Copper Ingot, 2 × Iron Ingot, 2 × Shaft, Andesite Casing | Dynamo |

## Used to make

[Station Dynamo](Station-Dynamo)

## See also

| | |
|---|---|
| **[Station Dynamo](Station-Dynamo)** | A power station's DC generator, 3 × 3 × 2 blocks. 240 V at 128 RPM, up to 125 A. |
| **[Voltage Regulator](Voltage-Regulator)** | Holds a generator's voltage steady by itself, whatever the load. |
| **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
