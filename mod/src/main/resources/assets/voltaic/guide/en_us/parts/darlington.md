---
part: DARLINGTON
summary: Two transistors in one package: a milliamp in, amps out.
tags: transistor, npn, power, switch, lamp, motor, gain
leads:
  B: Base. Needs about 1.3 V before anything happens.
  C: Collector, to the load.
  E: Emitter, usually ground.
---
The first transistor's current feeds the second one's base, so their gains multiply. With a [gain](term:gain) of 2000 the few milliamps of a logic output or a sensor switch a lamp, a relay or a motor.

```demo
supply: 12
part: R 1,4 right 10k
part: DQ 4,4 right 2k
part: LB 4,0 down 12
trace: 3,4 2,4
trace: 5,5 4,5
trace: 4,2 4,3
trace: 5,0 4,0
trace: 0,4 1,4
pin: VCC 5,0
pin: GND 5,5
pin: IN 0,4
slider: IN1 0..5 = 0 | Input, V
read: R1.amps | Base current, A
read: LB1.amps | Lamp current, A
goal: Light the lamp | LB1.glow > 0.5
solve: IN1=5 wait=1
caption: Compare the two currents once the lamp is on.
```

## Wiring it

Load between VCC and the collector, emitter on ground, and a resistor of 1 to 10 kΩ into the base. A diode inside runs from emitter to collector, but a coil still wants a diode of its own across it.

## Good to know

- Two junctions stand between base and emitter, so it takes 1.3 V to start where an [NPN](guide:parts/npn) takes 0.65 V.
- It never pulls all the way down. Expect 0.7 to 1 V left across it when it is on, and heat to match.

## What kills it

Heat. The package sheds 8 W. Half on, with volts across it and amps through it, is the hard place; fully on or fully off is easy.
