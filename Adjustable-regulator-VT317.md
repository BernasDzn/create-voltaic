[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_adj.png" alt="Adjustable regulator (VT317)" width="320" align="right">

**A regulator you set with two resistors, from 1.25 V up.**

It holds **1.25 V between OUT and ADJ**, and that is all it does. The current that makes through the upper resistor runs on through the lower one and lifts ADJ, so

**OUT = 1.25 × (1 + R2 / R1)**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_adj-14.png" alt="15 V in, 240 Ω for R1, 100 Ω for a load.">

*15 V in, 240 Ω for R1, 100 Ω for a load.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Set it to 9 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_adj-14-b.png" alt="The same circuit, solved">

</details>

## Wiring it

R1, 240 Ω, goes from OUT to ADJ close to the chip, R2 from ADJ to ground. A [potentiometer](Potentiometer) for R2 makes a bench supply.

**As a current source:** one resistor from OUT to ADJ and the load after it. It passes 1.25 / R whatever the load: 62 Ω gives 20 mA for a string of LEDs.

## Good to know

It needs a few milliamps of load to regulate, which 240 Ω already takes care of. Heat works as in the [5 V regulator](5-V-regulator-VT7805).

## Leads

| Lead | What it is for |
|---|---|
| **ADJ** | The reference's foot: OUT stays 1.25 V above it. |
| **OUT** | The output. The middle lead. |
| **IN** | The input, 2 V or more above the output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_adj-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × Adjustable Regulator (VT317) |
