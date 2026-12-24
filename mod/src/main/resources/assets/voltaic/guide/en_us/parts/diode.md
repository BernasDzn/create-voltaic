---
part: DIODE
order: 1
summary: A one-way valve for current. With a value set, a zener that holds a voltage.
tags: rectifier, zener, clamp, flyback, one-way
leads:
  A: Anode. Current goes in here.
  K: Cathode, the end with the band. Current comes out here.
see: parts/schottky, parts/bridge, parts/tvs
---
It takes about 0.6 V to open forwards, and then holds that however much flows. Backwards nothing passes.

```demo
supply: 12
part: D 2,0 right
part: R 4,0 right 1k
trace: 0,0 2,0
trace: 3,0 4,0
trace: 5,0 6,0 6,3 0,3
trace: 3,0 3,1
pin: IN 0,0
pin: GND 0,3
pin: OUT 3,1
wave: IN1 sine 1 5
plot: IN1 | In, V
plot: OUT1 | Out, V
speed: 1
span: 3
caption: It cuts off the lower half of a wave, and costs 0.6 V of the upper.
```

## As a zener

Give it a **value** in volts and it breaks down backwards at that voltage and holds it. Put it backwards across a load, behind a resistor from a higher supply, and you have a simple regulator.

```curve
supply: 12
part: D 3,1 up 5.1
part: R 1,0 right 220
trace: 0,0 1,0
trace: 2,0 3,0 5,0
trace: 3,1 3,3 0,3
pin: IN 0,0
pin: GND 0,3
pin: OUT 5,0
x: IN1 0..15 | Supply, V
y: OUT1 | Across the zener, V
series: D1.value = 3.3, 5.1, 9.1 | %s zener
```

## Wiring it

- **Rectifier:** four of them, or a [bridge](guide:parts/bridge), turn AC into DC.
- **Flyback:** across a coil, band towards the +, to catch its kick.
- **Guard:** [in series](term:series) with the supply, so a board wired backwards just stays dark.

Where 0.6 V is too much to lose, use a [Schottky Diode](guide:parts/schottky).
