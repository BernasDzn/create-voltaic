[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-schottky.png" alt="Schottky diode" width="320" align="right">

**A diode that wastes half the voltage of an ordinary one, at the price of some leakage.**

A metal contact on silicon conducts from about 0.3 V, where a [silicon diode](Diode) wants 0.7 V. In a 5 V circuit that is worth having. It also stops conducting at once when the voltage turns round.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-schottky-11.png" alt="Both diodes sit behind 10 Ω. Slide up slowly and see which one wakes first.">

*Both diodes sit behind 10 Ω. Slide up slowly and see which one wakes first.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-schottky-34.png" alt="The Schottky's knee comes 0.3 to 0.4 V sooner.">

*The Schottky's knee comes 0.3 to 0.4 V sooner.*

## Wiring it

- **Against a battery put in backwards:** [in series](Glossary#series) with VCC. You lose 0.3 V instead of 0.7 V.
- **Two supplies into one:** a diode from each to the shared line. The higher one carries the load.

## What kills it

More reverse voltage than its value (40 V as it comes). Past that it conducts backwards and heats. Its [leakage](Glossary#leakage), a few microamps, matters only in circuits that count microamps.

## Leads

| Lead | What it is for |
|---|---|
| **A** | Anode. Current goes in here. |
| **K** | Cathode, the end with the band. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-schottky-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Redstone Dust, Gold Nugget, Iron Nugget | 4 × Schottky Diode |

## Used to make

[Solar Charger](Solar-Charger), [Solar Panel](Solar-Panel)
