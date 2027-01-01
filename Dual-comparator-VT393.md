[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-comparator_dual.png" alt="Dual comparator (VT393)" width="320" align="right">

**Two comparators that answer one question: which input is higher?**

An [op-amp](Dual-op-amp-VT358) tries to make its inputs equal. A comparator just says which is higher, and says it in a microsecond or so.

Its output **only pulls down**. With IN+ the higher it lets go, and something else has to pull the line up: a resistor, or the load itself.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-comparator_dual-16.png" alt="The LED lights while the input is above the threshold.">

*The LED lights while the input is above the threshold.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the LED with less than 2 V in

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-comparator_dual-16-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Put a reference on one input (a divider or a [potentiometer](Potentiometer)) and the sensor on the other. For a logic signal, add 10 kΩ from the output to that logic's supply. It need not be the comparator's own, so this is also a way to step from 12 V down to 5 V.

Join outputs freely: any one of them can pull the line down.

## Good to know

A signal that creeps past the threshold makes the output chatter. A resistor of a megohm or so from OUT back to IN+ shifts the threshold a little each time it switches, and that stops it.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 36 V. |
| **GND** | Ground. |
| **1IN+** | First comparator's + input. |
| **1IN-** | First comparator's - input. |
| **1OUT** | Pulls to ground while IN- is higher than IN+. Otherwise it lets go. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-comparator_dual-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × Dual Comparator (VT393) |
