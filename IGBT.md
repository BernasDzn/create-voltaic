[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-igbt.png" alt="IGBT" width="320" align="right">

**A power switch with the easy gate of a MOSFET and the stomach of a big transistor.**

Give its gate enough volts and it conducts. Its value is the gate voltage where that starts, 5 V as it comes, and a few volts more opens it fully. Once on, it drops about a volt whatever the current, and that is what makes it the choice for tens of volts and several amps.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-igbt-12.png" alt="Nothing until 5 V, and all of it soon after. The gate itself draws nothing.">

*Nothing until 5 V, and all of it soon after. The gate itself draws nothing.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the 48 V lamp

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-igbt-12-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Load between the supply and the collector, emitter on ground. Drive the gate with 10 to 15 V. A resistor of 10 kΩ from gate to emitter keeps it shut while nothing drives it: a gate left open keeps whatever charge it had.

## Good to know

Below a few volts of supply its fixed drop is a waste, and an [N-MOSFET](N-MOSFET) does better.

## What kills it

Heat past 8 W. A gate held just above its threshold leaves it half open, which is the quickest way there.

## Leads

| Lead | What it is for |
|---|---|
| **G** | Gate. Voltage opens it; it draws no steady current. |
| **C** | Collector, to the load. |
| **E** | Emitter, usually ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-igbt-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | N-Channel MOSFET, PNP Transistor, Iron Sheet | IGBT |

## Used to make

[Inverter](Inverter), [Maglev Power Station](Maglev-trains), [Motor Drive](Motor-Drive)
