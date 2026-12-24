---
part: TEMP_SENSOR
summary: A thermometer: 10 millivolts for every degree Celsius.
tags: lm35, temperature, celsius, sensor, thermostat, heat
leads:
  VS: Supply, 4 to 30 V.
  OUT: 10 mV a degree: 0.20 V at 20 °C.
  GND: Ground.
---
Nothing to trim and nothing to work out. The voltage on **OUT** is the temperature, 0.01 V to the degree.

```demo
supply: 5
part: temp_sensor 3,1 down
part: R 2,2 down 100k
trace: 3,0 3,1
trace: 2,2 3,2
trace: 5,2 3,2
trace: 3,4 3,3
trace: 2,3 3,3
pin: VCC 3,0
pin: GND 3,4
pin: OUT 5,2
temperature: 20
slider: temperature 0..100 = 20 | Air, °C
read: OUT1 | Output, V
read: OUT1 * 100 | That is, °C
caption: Warm the air and read the voltage.
```

## Wiring it

Supply on VS, ground on GND, and OUT to a meter, a [comparator](guide:parts/comparator_dual) or a [level meter](guide:parts/bar_driver). With a comparator and a [potentiometer](guide:parts/pot) it is a thermostat.

On a placed board it feels the air round the board: the climate, and any fire, lava or heater close by.

## Good to know

A [thermistor](guide:parts/thermistor) is cheaper and changes more from one degree to the next, but along a curve. This one is straight. It can't read below freezing without a negative supply to pull its output down.
