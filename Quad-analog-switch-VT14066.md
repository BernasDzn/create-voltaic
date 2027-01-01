[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-analog_switch.png" alt="Quad analog switch (VT14066)" width="320" align="right">

**Four switches with no moving parts, each closed by a logic level.**

A [relay](Relay) for signals. While its control is high, a switch joins its two sides through about 50 Ω, and whatever is on one appears on the other, in either direction.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-analog_switch-14.png" alt="Click ON. The wave gets through only while the control is high.">

*Click ON. The wave gets through only while the control is high.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Let the signal through

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-analog_switch-14-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Signals must stay **between GND and VCC**. A sound that swings both ways has to be lifted to the middle first, as this one is.

- Mute or choose between sounds.
- Bring a resistor or a capacitor in and out of a circuit with a logic signal.
- Catch a voltage: a switch and a capacitor hold it until you look.

## Good to know

A control left open is neither on nor off. Tie the ones you don't use to ground. To pick one of eight, there is the [analog selector](8-way-analog-selector-VT14051).

## What kills it

It carries signals, not power: ten milliamps or so, and heat past 0.6 W.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 18 V. |
| **GND** | Ground. |
| **1A** | One side of the first switch; the others are numbered 2 to 4. |
| **1B** | The other side. Signals pass either way. |
| **1C** | High closes the first switch. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-analog_switch-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Quad Analog Switch (VT14066) |
