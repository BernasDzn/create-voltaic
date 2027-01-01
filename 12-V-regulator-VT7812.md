[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_12v.png" alt="12 V regulator (VT7812)" width="320" align="right">

**Turns 14 to 35 V into a steady 12 V.**

The [5 V regulator](5-V-regulator-VT7805)'s bigger brother, for relays, lamps and op-amps on a 24 V line.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_12v-12.png" alt="Below 14 V in, the output sinks along with the input.">

*Below 14 V in, the output sinks along with the input.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Bring the input so low that it lets go of 12 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_12v-12-b.png" alt="The same circuit, solved">

</details>

## Wiring it

As the 5 V one: 10 µF to ground at each side, ground in the middle. It needs 2 V of headroom, so a 12 V battery is **not** enough to make 12 V.

It warms by 15 °C for each watt, and 24 V in at 0.5 A is 6 W: it will cut back.

## Leads

| Lead | What it is for |
|---|---|
| **IN** | 14 to 35 V in. |
| **GND** | Ground. |
| **OUT** | 12 V. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-regulator_12v-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × 12 V Regulator (VT7812) |
