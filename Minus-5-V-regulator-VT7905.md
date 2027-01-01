[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_neg5v.png" alt="-5 V regulator (VT7905)" width="320" align="right">

**Makes -5 V from a more negative supply.**

For the lower half of a split supply: op-amps that swing either side of ground, and the [analog selector](8-way-analog-selector-VT14051)'s VEE.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_neg5v-12.png" alt="Everything is upside down. The input has to be the more negative side.">

*Everything is upside down. The input has to be the more negative side.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Find where it lets go

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_neg5v-12-b.png" alt="The same circuit, solved">

</details>

## Wiring it

> **Warning:** Its leads are **not** in the same order as the positive ones. Here the middle lead is the input.

A second [transformer](Transformer) and [bridge](Bridge-rectifier) make the negative supply: ground the bridge's + instead of its -. An [electrolytic](Electrolytic-capacitor) on this side has its + on ground.

## Leads

| Lead | What it is for |
|---|---|
| **GND** | Ground. Mind: not in the middle on this one. |
| **IN** | -7 to -35 V in. The middle lead. |
| **OUT** | -5 V. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_neg5v-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × -5 V Regulator (VT7905) |
