---
title: Things that take their time
group: basics
order: 3
icon: capacitor
summary: A capacitor holds its voltage steady, a coil holds its current steady. Both need time to change their minds.
tags: capacitor, inductor, time constant, rc, charge, delay, store
see: parts/capacitor, parts/inductor, principles/resonance
---
A **capacitor** is a small bucket for charge. Its voltage can't jump: it must be filled or emptied through something. The bigger the bucket and the thinner the pipe, the longer it takes.

**Resistance × capacitance** is that time. After one of them it is two thirds of the way, after five it is as good as there.

```demo
supply: 5
part: SL 1,1 down
part: R 3,2 right 10k
part: C 6,2 down 100u
trace: 1,0 1,1
trace: 1,2 3,2
trace: 4,2 8,2
trace: 6,3 6,5
trace: 1,3 1,5 6,5
pin: VCC 1,0
pin: GND 1,5
pin: OUT 8,2
slider: R1.value 1k..47k log = 10k | Resistor, Ω
toggle: SL1 | Turn the switch over
plot: OUT1 | Capacitor, V
span: 10
goal: Fill it to 4.5 V, then empty it to half a volt again | OUT1 > 0.4 and OUT1 < 0.6 and SL1 > 0
solve: SL1=0 wait=5
solve: SL1=1 wait=2.2
caption: 10 kΩ × 100 µF is one second.
```

A **coil** is a flywheel for current. Its current can't jump: it takes time to get going, and once it goes it won't stop. Open the switch and it pushes on with whatever voltage it needs, hundreds of volts if it must, and jumps the gap as a spark. That is why a [diode](guide:parts/diode) belongs across every relay coil.

Between them they make every delay, every filter, every blinker and every [tuned circuit](guide:principles/resonance).
