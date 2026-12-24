---
title: Volts, amps and ohms
group: first
order: 1
icon: multimeter
summary: Three words are enough to understand every circuit in this mod.
tags: voltage, current, resistance, ohm's law, basics, electricity
see: principles/power, parts/resistor, instruments/multimeter
---
Think of a belt that carries items round a loop.

- **Volts** say how hard the source pushes, like the speed of a shaft. A dynamo at 128 RPM pushes with 120 V.
- **Amps** say how much is flowing, like items passing per second.
- **Ohms** say how much something resists the flow.

They hang together in one rule: **amps = volts ÷ ohms**. Push twice as hard and twice as much flows. Resist twice as much and half as much flows.

```demo
supply: 5
part: R 4,1 down 100
trace: 0,0 4,0 4,1
trace: 4,2 4,3 0,3
pin: IN 0,0 PUSH
pin: GND 0,3
slider: PUSH 0..24 = 12 | Push, V
slider: R1.value 10..1k log = 100 | Resistor, Ω
read: R1.amps | Current, A
goal: Get exactly half an amp through it | R1.amps > 0.48 and R1.amps < 0.52
solve: PUSH=20 R1.value=40 wait=0.2
caption: 12 V through 100 Ω is 0.12 A. Now find half an amp.
```

There is one more word, and it is the one that does the work: **watts = volts × amps**. A lamp marked 100 W on 120 V takes a bit less than an amp. Watts become light, motion or heat.

You will see small and large values written short: **m** is a thousandth, **k** a thousand, **M** a million. So 20 mA is 0.02 A, and 4.7 kΩ is 4700 Ω.
