---
part: REGULATOR
order: 4
summary: A glow lamp that keeps the same voltage across itself. A violet reference for valve sets.
tags: vr tube, gas, stabiliser, reference, glow, shunt
leads:
  A: Anode, through a resistor to the supply.
  K: Cathode.
see: parts/shunt_reference, parts/neon, parts/barretter
---
From about 5 to 40 mA it stays at its rated voltage. Whatever the load doesn't take, it takes. So the resistor before it must pass more than the load ever needs.

It has to strike first, and that takes about a third more than its rating.

```curve
supply: 5
part: R 2,1 right 4.7k
part: VR 5,1 down 150
part: R 7,1 down 22k
trace: 2,1 0,1
trace: 5,1 3,1
trace: 5,1 7,1
trace: 7,1 9,1
trace: 7,2 5,2
trace: 5,2 5,3 0,3
pin: IN 0,1
pin: GND 0,3
pin: OUT 9,1
x: IN1 0..350 | Supply, V
y: OUT1 | Across the tube, V
steps: 70
settle: 0.01
caption: The voltage follows the supply until the gas strikes. After that it hardly moves.
```
