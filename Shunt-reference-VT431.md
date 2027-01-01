[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shunt_reference.png" alt="Shunt reference (VT431)" width="320" align="right">

**An exact 2.5 V, and a Zener you can set with two resistors.**

A [Zener diode](Diode) holds roughly its voltage. This holds exactly the one you ask for: it draws current from K to A until **REF** sits at 2.5 V.

**K = 2.5 × (1 + R2 / R3)**, with R2 from K to REF and R3 from REF to A.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shunt_reference-14.png" alt="12 V feeds it through 1 kΩ. What the load doesn't use, it swallows.">

*12 V feeds it through 1 kΩ. What the load doesn't use, it swallows.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make 7.5 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shunt_reference-14-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- **As a reference:** join REF to K and it holds 2.5 V, for a [comparator](Dual-comparator-VT393) to measure against.
- **As a switch:** REF on a divider, a load on K. It turns on at an exact voltage: a battery alarm in one part.

The resistor above it must bring a milliamp or more even when the load takes its share.

## What kills it

Over 40 V, or more than 0.8 W of heat: 0.1 A at 8 V is already the limit.

## Leads

| Lead | What it is for |
|---|---|
| **REF** | It starts to conduct when this passes 2.5 V. |
| **A** | Anode, to ground. |
| **K** | Cathode, fed through a resistor. Up to 36 V. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shunt_reference-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × Shunt Reference (VT431) |
