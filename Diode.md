[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-diode.png" alt="Diode" width="320" align="right">

**A one-way valve for current. With a value set, a zener that holds a voltage.**

It takes about 0.6 V to open forwards, and then holds that however much flows. Backwards nothing passes.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-diode-13.png" alt="It cuts off the lower half of a wave, and costs 0.6 V of the upper.">

*It cuts off the lower half of a wave, and costs 0.6 V of the upper.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## As a zener

Give it a **value** in volts and it breaks down backwards at that voltage and holds it. Put it backwards across a load, behind a resistor from a higher supply, and you have a simple regulator.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-diode-36.png" alt="Chart">

## Wiring it

- **Rectifier:** four of them, or a [bridge](Bridge-rectifier), turn AC into DC.
- **Flyback:** across a coil, band towards the +, to catch its kick.
- **Guard:** [in series](Glossary#series) with the supply, so a board wired backwards just stays dark.

Where 0.6 V is too much to lose, use a [Schottky Diode](Schottky-diode).

## Leads

| Lead | What it is for |
|---|---|
| **A** | Anode. Current goes in here. |
| **K** | Cathode, the end with the band. Current comes out here. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-diode-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Redstone Dust, Copper Nugget, Iron Nugget | 4 × Diode |

## Used to make

Bridge Rectifier, Transient Suppressor

## See also

| | |
|---|---|
| **[Schottky diode](Schottky-diode)** | A diode that wastes half the voltage of an ordinary one, at the price of some leakage. |
| **[Bridge rectifier](Bridge-rectifier)** | Four diodes in one block that turn AC into DC. |
| **[Transient suppressor (TVS)](Transient-suppressor-TVS)** | A clamp: does nothing until a spike comes, then holds it to its value. |
