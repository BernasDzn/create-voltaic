---
title: A board that decides
group: boards
order: 2
icon: n_mosfet
summary: A transistor is a switch that a voltage works. Add a sensor, and the lamp knows when it is dark.
tags: transistor, mosfet, sensor, photocell, dusk, automatic, threshold
see: parts/nmos, parts/photocell, builds/sensor_boards
---
A [MOSFET](guide:parts/nmos) has three legs. Current goes from **D** to **S**, but only while the third one, **G**, is a few volts up. The gate itself takes nothing. So something very weak can switch something strong.

```demo
supply: 5
part: R 3,0 down 150
part: E 3,2 down 3
part: N 3,5 right
part: R 1,1 down 47k
part: LD 1,5 down
trace: 3,0 1,0
trace: 1,0 1,1
trace: 3,1 3,2
trace: 3,4 3,3
trace: 2,5 1,5
trace: 1,5 1,2
trace: 1,6 3,6
trace: 3,6 3,9 5,9
pin: VCC 1,0
pin: GND 5,9
light: 300
slider: light 0.1..2000 log = 300 | Light on the board, lux
read: LD1.volts | Gate, V
goal: Make it switch on at dusk | E1.glow > 0.2
solve: light=0.3 wait=6
caption: A night light. In the dark the photocell stops pulling the gate down.
```

The resistor and the [photocell](guide:parts/photocell) share the 5 V, like two lamps in a row. In daylight the photocell is the smaller of the two and the gate stays low. In the dark it becomes the larger, and the gate rises.

Swap the photocell for a [thermistor](guide:parts/thermistor) and it is a thermostat. Swap the LED for a [relay](guide:parts/relay) and it switches a machine.
