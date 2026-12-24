---
part: TRIODE
order: 1
summary: The first amplifier: a hot wire, a plate and a grid between them that holds the current back.
tags: valve, vacuum tube, amplifier, anode, plate, grid, cathode, heater
leads:
  A: Anode (plate). To a high voltage through the load.
  G: Grid. Keep it a few volts below the cathode.
  K: Cathode.
  H: Heater, 6.3 V between the two. Either way round.
see: parts/pentode, parts/vfet, parts/coupler
---
The heater warms the [cathode](term:cathode) until it gives off electrons, which takes some seconds. A high voltage on the [anode](term:anode) pulls them over. The grid, negative, pushes them back, and takes no current to do so.

Its value is **μ**: a volt on the grid does as much as μ volts on the anode.

```demo
supply: 120
part: R 5,1 down 47k
part: TR 5,5 right 20
part: R 5,8 down 1.5k
part: EL 7,8 down 22u
part: R 2,6 down 470k
trace: 5,0 5,1
trace: 5,4 5,2
trace: 5,3 8,3
trace: 4,5 1,5
trace: 2,5 2,6
trace: 5,6 5,8
trace: 5,8 7,8
trace: 9,5 6,5
trace: 2,7 2,11 1,11
trace: 2,9 5,9
trace: 5,9 7,9
trace: 7,9 8,9 8,6 6,6
pin: VCC 5,0
pin: GND 1,11
pin: IN 1,5
pin: IN 9,5 HEATER
pin: OUT 8,3
drive: HEATER = 6.3
wave: IN1 sine 1k 200m
warm: 12 quiet
plot: IN1 | Grid, V
plot: OUT1 | Anode, V
speed: 0.0005
span: 0.002
caption: A fifth of a volt on the grid is several volts on the anode, upside down. The resistor under the cathode keeps the grid negative.
```

```curve
supply: 5
part: TR 3,3 right 20
trace: 3,0 3,2
trace: 2,3 0,3
trace: 6,5 4,5 4,4
trace: 4,4 3,4
trace: 4,5 1,5
trace: 4,3 6,3
pin: IN 3,0 A
pin: IN 0,3 G
pin: IN 1,5 K
pin: IN 6,3 HEATER
pin: GND 6,5
drive: HEATER = 6.3
warm: 12
x: A 0..200 | Anode, V
y: -A.amps*1000 | Anode current, mA
series: G = 0, -2, -4, -6 | Grid %s V
steps: 40
settle: 0.02
```

## What kills it

Twice its anode dissipation for a few seconds: the plate glows, then it is gone. No heater, no current, and nothing broken.
