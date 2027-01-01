[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bar_driver.png" alt="Bar graph driver (VT3914)" width="320" align="right">

**Drives ten LEDs as a level meter, one step for each tenth of its range.**

Ten comparators sit on a chain of ten equal resistors between **RLO** and **RHI**. As SIG climbs, it passes them one by one.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bar_driver-18.png" alt="RHI is on the 1.25 V reference, so each step is 0.125 V.">

*RHI is on the 1.25 V reference, so each step is 0.125 V.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light all ten

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bar_driver-18-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- **No resistors for the LEDs.** The outputs are current sinks: each LED gets about ten times the current drawn from REF. With 1.2 kΩ from REF to ground that is 10 mA.
- **Another range:** put RHI on whatever voltage should light the last LED, up to 1.5 V below V+.
- For a battery meter, divide the battery's voltage down to SIG and lift RLO to where "empty" should be.

## What kills it

Heat. Ten LEDs in bar mode at 10 mA with 9 V on the chip make 0.6 W; its package sheds 1.4 W. Feed the LEDs from a lower voltage than the chip if you need more.

## Leads

| Lead | What it is for |
|---|---|
| **V+** | Supply, 3 to 25 V. |
| **V-** | Ground. |
| **SIG** | The level to show. |
| **RLO** | Bottom of the range, often ground. |
| **RHI** | Top of the range, often REF. |
| **REF** | 1.25 V above ADJ. The current you draw from it sets the LEDs'. |
| **ADJ** | Foot of the reference, usually ground. |
| **MODE** | Open: one dot. To V+: a whole bar. |
| **L1** | First LED's cathode. L10 is the last. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bar_driver-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 2 × Bar Graph Driver (VT3914) |
