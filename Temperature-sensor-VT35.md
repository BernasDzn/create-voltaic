[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-temp_sensor.png" alt="Temperature sensor (VT35)" width="320" align="right">

**A thermometer: 10 millivolts for every degree Celsius.**

Nothing to trim and nothing to work out. The voltage on **OUT** is the temperature, 0.01 V to the degree.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-temp_sensor-12.png" alt="Warm the air and read the voltage.">

*Warm the air and read the voltage.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

Supply on VS, ground on GND, and OUT to a meter, a [comparator](Dual-comparator-VT393) or a [level meter](Bar-graph-driver-VT3914). With a comparator and a [potentiometer](Potentiometer) it is a thermostat.

On a placed board it feels the air round the board: the climate, and any fire, lava or heater close by.

## Good to know

A [thermistor](Thermistor-NTC) is cheaper and changes more from one degree to the next, but along a curve. This one is straight. It can't read below freezing without a negative supply to pull its output down.

## Leads

| Lead | What it is for |
|---|---|
| **VS** | Supply, 4 to 30 V. |
| **OUT** | 10 mV a degree: 0.20 V at 20 °C. |
| **GND** | Ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-temp_sensor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × Temperature Sensor (VT35) |
