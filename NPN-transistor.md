[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-npn.png" alt="NPN transistor" width="320" align="right">

**A small current into the base lets a hundred times as much through the collector.**

Its value is that [gain](Glossary#gain), hFE. Give it more base current than it needs and it pulls the collector right down, to a tenth of a volt or so: **saturated**, a closed switch. Give it less and it is an amplifier.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-npn-14.png" alt="Compare the two currents as you raise the input.">

*Compare the two currents as you raise the input.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the LED

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-npn-14-b.png" alt="The same circuit, solved">

</details>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-npn-36.png" alt="Past a few tenths of a volt the collector passes what the base says, whatever the voltage.">

*Past a few tenths of a volt the collector passes what the base says, whatever the voltage.*

## Wiring it

**Always a resistor into the base.** Without one the base is a diode straight to ground, and takes whatever you give it. For a switch, aim at a twentieth of the load's current: 1 to 10 kΩ from logic.

## Leads

| Lead | What it is for |
|---|---|
| **B** | Base. About 0.65 V above the emitter when it conducts. |
| **C** | Collector, to the load. |
| **E** | Emitter, usually ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-npn-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Polished Rose Quartz, Redstone Dust, Copper Nugget, Iron Nugget | 4 × NPN Transistor |

## Used to make

[Bipolar Wafer](Materials-and-baths), Darlington Transistor, Phototransistor, Thyristor

## See also

| | |
|---|---|
| **[PNP transistor](PNP-transistor)** | The NPN's mirror. Pull current out of its base and it feeds the load from the supply. |
| **[Darlington transistor](Darlington-transistor)** | Two transistors in one package: a milliamp in, amps out. |
| **[How a transistor switches](How-a-transistor-switches)** | A small signal works a large one. As a switch it is fully on or fully off, as an amplifier it is somewhere between. |
