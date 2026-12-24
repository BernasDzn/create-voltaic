---
part: PNP
order: 8
summary: The NPN's mirror. Pull current out of its base and it feeds the load from the supply.
tags: transistor, bipolar, bjt, high side, switch, gain
leads:
  B: Base. About 0.65 V below the emitter when it conducts.
  C: Collector, to the load.
  E: Emitter, to the supply.
see: parts/npn, parts/pmos
---
Emitter on the supply, load from the collector to ground. Pull the base down through a resistor and it switches on; leave it at the supply and it is off.

```demo
supply: 5
part: K 3,1 left 100
part: R 4,1 right 10k
part: R 3,2 down 220
part: E 3,4 down 3
trace: 0,0 3,0
trace: 3,3 3,4
trace: 3,5 3,6 0,6
trace: 5,1 6,1
pin: VCC 0,0
pin: GND 0,6
pin: IN 6,1
drive: IN1 = 5
slider: IN1 0..5 = 5 | Input, V
read: R1.amps | Base current, A
read: E1.amps | Collector current, A
goal: Light the LED | E1.glow > 0.4
solve: IN1=0 wait=0.2
caption: At 5 V it is off. Lower the input and it opens.
```

An NPN and a PNP share the work in the output stage of most amplifiers: one pushes, the other pulls.
