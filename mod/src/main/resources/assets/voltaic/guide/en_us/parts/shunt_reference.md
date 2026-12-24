---
part: SHUNT_REFERENCE
summary: An exact 2.5 V, and a Zener you can set with two resistors.
tags: 431, tl431, reference, zener, shunt, regulator, precise
leads:
  REF: It starts to conduct when this passes 2.5 V.
  A: Anode, to ground.
  K: Cathode, fed through a resistor. Up to 36 V.
---
A [Zener diode](guide:parts/diode) holds roughly its voltage. This holds exactly the one you ask for: it draws current from K to A until **REF** sits at 2.5 V.

**K = 2.5 × (1 + R2 / R3)**, with R2 from K to REF and R3 from REF to A.

```demo
supply: 12
part: R 5,0 down 1k
part: shunt_reference 3,3 right
part: R 4,1 left 10k
part: R 3,4 right 10k
trace: 4,4 4,3
trace: 4,5 4,4
trace: 3,4 3,3
trace: 3,1 3,3
trace: 4,0 5,0
trace: 6,1 5,1
trace: 4,1 5,1
trace: 5,3 5,1
pin: VCC 4,0
pin: GND 4,5
pin: OUT 6,1
slider: R2.value 1k..30k log = 10k | R2, Ω
read: OUT1 | K, V
read: U4311.amps | Through it, A
goal: Make 7.5 V | OUT1 > 7.4 and OUT1 < 7.6
solve: R2.value=20k wait=.2
caption: 12 V feeds it through 1 kΩ. What the load doesn't use, it swallows.
```

## Wiring it

- **As a reference:** join REF to K and it holds 2.5 V, for a [comparator](guide:parts/comparator_dual) to measure against.
- **As a switch:** REF on a divider, a load on K. It turns on at an exact voltage: a battery alarm in one part.

The resistor above it must bring a milliamp or more even when the load takes its share.

## What kills it

Over 40 V, or more than 0.8 W of heat: 0.1 A at 8 V is already the limit.
