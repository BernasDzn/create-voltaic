[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-comparator_quad.png" alt="Quad comparator (VT339)" width="320" align="right">

**Four comparators in one package, for ladders and windows.**

Four of the comparators in a [393](Dual-comparator-VT393), with outputs that only pull down. Hang them on a chain of resistors and each watches for its own voltage.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-comparator_quad-14.png" alt="Five equal resistors make steps of 1 V. Each LED lights as the input passes its step.">

*Five equal resistors make steps of 1 V. Each LED lights as the input passes its step.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the yellow but not the red

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-comparator_quad-14-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- **A window:** two comparators with their outputs joined, one watching the top limit and one the bottom. The line stays high only while the input lies between them.
- **A level meter:** as above. For ten steps, there is a [chip for it](Bar-graph-driver-VT3914).

Tie the inputs of a comparator you don't use to ground.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 36 V. |
| **GND** | Ground. |
| **1IN+** | First comparator's + input; the others are numbered 2 to 4. |
| **1IN-** | First comparator's - input. |
| **1OUT** | Pulls to ground while IN- is higher than IN+. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-comparator_quad-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 2 × Quad Comparator (VT339) |
