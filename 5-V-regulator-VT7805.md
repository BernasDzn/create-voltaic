[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_5v.png" alt="5 V regulator (VT7805)" width="320" align="right">

**Turns anything from 7 to 35 V into a steady 5 V.**

Three leads, and logic chips have their 5 V whatever the battery does. It compares its output with a reference made inside and opens or closes a transistor between IN and OUT until they agree.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_5v-12.png" alt="Raise the input and the load together, and watch the temperature.">

*Raise the input and the load together, and watch the temperature.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Overheat it until it cuts back

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_5v-12-b.png" alt="The same circuit, solved">

</details>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_5v-38.png" alt="It needs about 2 V more than it gives.">

*It needs about 2 V more than it gives.*

## Wiring it

IN and OUT each want a capacitor to ground close by: 10 µF does. Ground is the middle lead.

## Good to know

**It burns off the difference.** 0.5 A from 12 V down to 5 V is 3.5 W of heat, and the chip warms by 15 °C for each watt. At about 165 °C it cuts back until it has cooled, so an overloaded one flickers rather than dies. It also holds a short to about 2 A.

**Two side by side don't share by themselves.** A warm one gives a few hundredths of a volt more than a cold one. So the warmest takes all of the load and gets warmer still. Put a [resistor](Resistor) of 0.22 Ω behind each output, and they carry the same.

## What kills it

More than 40 V across it. Then it shorts, and the input arrives at everything behind it.

## Leads

| Lead | What it is for |
|---|---|
| **IN** | 7 to 35 V in. |
| **GND** | Ground. |
| **OUT** | 5 V, up to about 2 A if it can stay cool. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_5v-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × 5 V Regulator (VT7805) |
