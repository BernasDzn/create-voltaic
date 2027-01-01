[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-analog_mux.png" alt="8-way analog selector (VT14051)" width="320" align="right">

**A selector switch with eight positions, set by three logic levels.**

C, B and A are a number from 0 to 7, and **COM** is joined to the Y lead with that number. It works both ways: eight sensors into one amplifier, or one signal out to eight places.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-analog_mux-18.png" alt="Four voltages from a chain of resistors wait on Y0 to Y3. Click A and B to choose. That makes it a 2-bit converter from digital to analog.">

*Four voltages from a chain of resistors wait on Y0 to Y3. Click A and B to choose. That makes it a 2-bit converter from digital to analog.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Get 6 V out

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-analog_mux-18-b.png" alt="The same circuit, solved">

</details>

## Wiring it

VEE sets how low the signals may go. Put it on ground for signals between 0 V and VCC, or on -5 V and a sound can swing either side of ground while the logic stays between 0 and 5 V.

A closed switch is some tens of ohms, so give COM a light load.

## Leads

| Lead | What it is for |
|---|---|
| **COM** | The lead that gets joined to one of the eight. |
| **Y0** | Joined to COM when C, B, A read 000. Y1 to Y7 follow in binary. |
| **A** | Counts 1. |
| **B** | Counts 2. |
| **C** | Counts 4. |
| **INH** | High opens every switch. Tie it to ground. |
| **VEE** | Bottom of the signal range: ground, or a negative supply. |
| **VCC** | Supply, up to 18 V above VEE. |
| **GND** | Ground of the logic leads. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-analog_mux-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 8-Way Analog Selector (VT14051) |
