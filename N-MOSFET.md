[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-nmos.png" alt="N-MOSFET" width="320" align="right">

**A switch worked by voltage. High on the gate closes it to ground.**

The gate is insulated, so nothing flows into it. Lift it a volt or two above the source and a channel opens from drain to source.

Its value says how strong it is, in amps for each volt squared: 1 mA/V² for logic, a hundred times that to drive something.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-nmos-16.png" alt="Nothing below its threshold, then more with every tenth of a volt.">

*Nothing below its threshold, then more with every tenth of a volt.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the LED

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-nmos-16-b.png" alt="The same circuit, solved">

</details>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-nmos-36.png" alt="Up the slope it is a resistor. On the flat it is a current source.">

*Up the slope it is a resistor. On the flat it is a current source.*

## Wiring it

Load between the supply and the drain, source on ground. If what drives the gate can go away (a switch, an open input), put 100 kΩ from gate to ground, or it stays wherever it was.

For a load that must sit on ground, use a [P-MOSFET](P-MOSFET) above it.

## Leads

| Lead | What it is for |
|---|---|
| **G** | Gate. Takes no current, only charge. |
| **D** | Drain, to the load. |
| **S** | Source, usually ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-nmos-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Polished Rose Quartz, Redstone Dust, 3 × Copper Nugget | 4 × N-Channel MOSFET |

## Used to make

[CMOS Wafer](Materials-and-baths), IGBT, [Solar Charger](Solar-Charger)

## See also

| | |
|---|---|
| **[P-MOSFET](P-MOSFET)** | The N-MOSFET upside down. Low on the gate connects the load to the supply. |
| **[NPN transistor](NPN-transistor)** | A small current into the base lets a hundred times as much through the collector. |
| **[How a transistor switches](How-a-transistor-switches)** | A small signal works a large one. As a switch it is fully on or fully off, as an amplifier it is somewhere between. |
