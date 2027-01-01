[Power](Power) › Storage

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-nickel_iron_battery.png" alt="Nickel-Iron Battery" width="320" align="right">

**Edison's battery. Nothing you do to it ruins it, but it wants 144 V.**

Ninety-five steel cans of nickel and iron plates in potash. Leave it empty for a year, freeze it, short it, forget it: it doesn't mind. It suits a cabin, an outpost, or a bank that a windmill fills when it likes.

It pays for that with its voltage. It takes little below 140 V, so turn the dynamo's rheostat all the way up, to **144 V**.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-nickel_iron_battery-17.png" alt="At 132 V it hardly takes anything. Turn the dynamo up.">

*At 132 V it hardly takes anything. Turn the dynamo up.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Charge it with more than 6 A

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-nickel_iron_battery-17-b.png" alt="The same circuit, solved">

</details>

## Against lead-acid

| | [Lead-Acid](Lead-Acid-Battery) | Nickel-Iron |
|---|---|---|
| Voltage, charge | 120 V, 40 Ah | 114 V, 30 Ah |
| Charge it at | 132 V, 144 V now and then | 144 V |
| Comes back of what you put in | about 83 % | about 70 % |
| At 20 A its voltage falls to | 115 V | 103 V |
| Into a short | 700 A | 300 A |
| Left empty | loses capacity | nothing happens |
| Frost | freezes when flat | down to −30 °C |
| Water | a bucket in many days of hard charging | more: it gasses all the while it charges |

Its voltage swings from 103 to 144 V, so lamps on it burn dim when it works hard and wear faster while it charges. A [Voltage Regulator](Voltage-Regulator) on the dynamo keeps the top down.

## Nickel

[Refining copper](Electrolytic-Electrodes) with the electrodes leaves a **nickel nugget** in every second batch: nickel hides in copper ore. Nine make an ingot. Nickel from other mods works too.

## What to know

- Batteries of this kind strap together into a [bank](Lead-Acid-Battery#a-bank), but not with lead-acid ones.
- It needs water like the other: a bucket, a bottle or a pipe. Dry plates give nothing until they are wet again, and then they are as good as before.
- It never needs new plates.

## Terminals

| Terminal | What it is for |
|---|---|
| **+** | Red cap. Charges when the circuit holds it well above the battery's own voltage, feeds the circuit when it is below. |
| **−** | Blue cap. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-nickel_iron_battery-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × Copper Ingot, [Kelp Ash](Materials-and-baths), 2 × Nickel Ingot, Iron Sheet, 3 × Oak Planks | Nickel-Iron Battery |
| Crafting | 9 × Nickel Nugget | Nickel Ingot |
| Electrolysis in a basin, 167 c of charge | Crushed Raw Copper, Water 50 mB | Copper Ingot, 3 × Copper Nugget, 10% of the time, 50% of the time |
| Crafting, any order | Nickel Ingot | 9 × Nickel Nugget |

## See also

| | |
|---|---|
| **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
| **[Electrolytic Electrodes](Electrolytic-Electrodes)** | Plates that turn a Create basin into an electrolytic cell. Two thirds more metal from every ore. |
| **[Dynamo](Dynamo)** | A small DC generator. Gives 120 V at 128 RPM and up to 20 A. |
