---
part: THERMISTOR
order: 1
summary: Its resistance falls as it warms. Half a thermometer.
tags: temperature, ntc, heat, sensor, thermometer
see: parts/temp_sensor, parts/opamp, builds/sensor_boards
---
Its value is its resistance at 25 °C. It roughly halves with every 17 °C.

It feels the air where the board stands: the biome, day and night, rain, and fires, lava, furnaces, burners, heaters, ice and snow within two blocks. It follows with a lag of about ten seconds.

```demo
supply: 5
part: R 3,0 down 10k
part: TH 3,3 down 10k
trace: 0,0 3,0
trace: 3,1 3,3
trace: 3,4 3,6 0,6
trace: 3,2 5,2
pin: VCC 0,0
pin: GND 0,6
pin: OUT 5,2
slider: temperature -20..120 = 20 | Air, °C
read: OUT1 | Output, V
plot: OUT1 | Output, V
span: 40
goal: Bring the output under 1 V | OUT1 < 1
solve: temperature=110 wait=60
caption: Warmer air, lower output. Swap the two parts for the opposite.
```

```curve
supply: 5
part: R 3,0 down 10k
part: TH 3,3 down 10k
trace: 0,0 3,0
trace: 3,1 3,3
trace: 3,4 3,6 0,6
trace: 3,2 5,2
pin: VCC 0,0
pin: GND 0,6
pin: OUT 5,2
x: temperature -20..150 | Air, °C
y: OUT1 | Output, V
steps: 30
settle: 40
caption: Steepest where the two resistances are equal, so choose the fixed one to match it at the temperature you care about.
```

## What kills it

Its own heat. A few milliamps warm it, which spoils the reading; a lot takes it past 300 °C and it fails open.
