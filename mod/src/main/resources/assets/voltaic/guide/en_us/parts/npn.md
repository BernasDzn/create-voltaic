---
part: NPN
order: 7
summary: A small current into the base lets a hundred times as much through the collector.
tags: transistor, bipolar, bjt, amplifier, switch, gain, beta
leads:
  B: Base. About 0.65 V above the emitter when it conducts.
  C: Collector, to the load.
  E: Emitter, usually ground.
see: parts/pnp, parts/darlington, principles/transistors
---
Its value is that [gain](term:gain), hFE. Give it more base current than it needs and it pulls the collector right down, to a tenth of a volt or so: **saturated**, a closed switch. Give it less and it is an amplifier.

```demo
supply: 5
part: R 3,0 down 220
part: E 3,2 down 3
part: Q 3,5 right 100
part: R 1,5 right 10k
trace: 3,0 5,0
trace: 3,1 3,2
trace: 3,3 3,4
trace: 3,6 5,6
trace: 0,5 1,5
pin: VCC 5,0
pin: GND 5,6
pin: IN 0,5
slider: IN1 0..5 = 0 | Input, V
read: R2.amps | Base current, A
read: E1.amps | Collector current, A
goal: Light the LED | E1.glow > 0.4
solve: IN1=5 wait=0.2
caption: Compare the two currents as you raise the input.
```

```curve
supply: 5
part: Q 2,2 right 100
part: R 0,2 right 100k
trace: 2,1 2,0 4,0
trace: 2,3 2,4 4,4
pin: VCC 4,0
pin: GND 4,4
pin: IN 0,2
x: VCC1.drive 0..10 | Collector to emitter, V
y: Q1.amps | Collector current, A
series: IN1 = 1.65, 2.65, 3.65, 4.65 | Input %s
caption: Past a few tenths of a volt the collector passes what the base says, whatever the voltage.
```

## Wiring it

**Always a resistor into the base.** Without one the base is a diode straight to ground, and takes whatever you give it. For a switch, aim at a twentieth of the load's current: 1 to 10 kΩ from logic.
