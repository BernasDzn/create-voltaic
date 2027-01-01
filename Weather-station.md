[Machines to print](Machines-to-print) › The workshop

**Warmth and daylight as two bars of lamps, and one lamp that says how it is out.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-weather-10.png" alt="Weather station, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-weather-10-b.png" alt="Weather station, opened">

</details>

Lever down, and it runs. The sensors are on its front, so stand it where you want to know.

| Bar | Shows |
|---|---|
| Warmth | 0 to 45 °C, a lamp for each 4.5 degrees |
| Daylight | from deep night to full sun, in equal *ratios* |

The lamp called WEATHER is blue below 10 °C, red above 30, green between, and off at night. A comparator behind it gives redstone at night: the lamp on the roof is on it.

## Inside

| Board | Does |
|---|---|
| Sensors | a [temperature sensor](Temperature-sensor-VT35) and a [phototransistor](Phototransistor), each made larger by a quarter of an [op-amp](Quad-op-amp-VT324) |
| Two bars | a [bar driver](Bar-graph-driver-VT3914): ten comparators and ten lamps |
| Comfort | four [comparators](Quad-comparator-VT339) and a lamp of [three colours](RGB-LED) |

It feels the biome's warmth, and fires and lava within two blocks.

## See also

| | |
|---|---|
| **[Temperature sensor (VT35)](Temperature-sensor-VT35)** | A thermometer: 10 millivolts for every degree Celsius. |
| **[Bar graph driver (VT3914)](Bar-graph-driver-VT3914)** | Drives ten LEDs as a level meter, one step for each tenth of its range. |
| **[Circuit boards](Circuit-boards)** | Draw a circuit, make it, and lay it down. Every transistor on it is simulated. |
