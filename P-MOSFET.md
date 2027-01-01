[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-pmos.png" alt="P-MOSFET" width="320" align="right">

**The N-MOSFET upside down. Low on the gate connects the load to the supply.**

It sits on top: source on the supply, drain to the load. With the gate at the supply it is off; pull the gate down and it conducts.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-pmos-14.png" alt="At 5 V it is off, at 0 V it is on.">

*At 5 V it is off, at 0 V it is on.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the LED

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-pmos-14-b.png" alt="The same circuit, solved">

</details>

A P and an N with their gates joined and their drains joined make an inverter that draws nothing at rest: one of them is always off. All of [CMOS](Glossary#cmos) logic is built that way.

> **Note:** The gate must reach the **supply's** voltage to switch it off. A 5 V logic output can't turn off a P-MOSFET that hangs from 12 V. Put an N-MOSFET in between.

## Leads

| Lead | What it is for |
|---|---|
| **G** | Gate. Pull it below the source to switch on. |
| **D** | Drain, to the load. |
| **S** | Source, to the supply. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-pmos-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Polished Rose Quartz, Glowstone Dust, 3 × Copper Nugget | 4 × P-Channel MOSFET |

## Used to make

[CMOS Wafer](Materials-and-baths)

## See also

| | |
|---|---|
| **[N-MOSFET](N-MOSFET)** | A switch worked by voltage. High on the gate closes it to ground. |
| **[How a transistor switches](How-a-transistor-switches)** | A small signal works a large one. As a switch it is fully on or fully off, as an amplifier it is somewhere between. |
