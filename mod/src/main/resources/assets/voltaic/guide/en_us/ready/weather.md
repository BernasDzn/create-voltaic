---
title: Weather station
group: work
order: 2
icon: thermistor
summary: Warmth and daylight as two bars of lamps, and one lamp that says how it is out.
tags: weather, temperature, thermometer, light, daylight, sensor, bar graph, night
see: parts/temp_sensor, parts/bar_driver, boards/index
---
```machine
file: weather
```

Lever down, and it runs. The sensors are on its front, so stand it where you want to know.

| Bar | Shows |
|---|---|
| Warmth | 0 to 45 °C, a lamp for each 4.5 degrees |
| Daylight | from deep night to full sun, in equal *ratios* |

The lamp called WEATHER is blue below 10 °C, red above 30, green between, and off at night. A comparator behind it gives redstone at night: the lamp on the roof is on it.

## Inside

| Board | Does |
|---|---|
| Sensors | a [temperature sensor](guide:parts/temp_sensor) and a [phototransistor](guide:parts/phototransistor), each made larger by a quarter of an [op-amp](guide:parts/opamp_quad) |
| Two bars | a [bar driver](guide:parts/bar_driver): ten comparators and ten lamps |
| Comfort | four [comparators](guide:parts/comparator_quad) and a lamp of [three colours](guide:parts/rgb_led) |

It feels the biome's warmth, and fires and lava within two blocks.
