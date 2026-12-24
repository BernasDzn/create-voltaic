---
part: AMMETER
order: 7
summary: A needle that shows the current through it. Goes in series.
tags: meter, panel, needle, gauge, shunt
see: parts/voltmeter, instruments/ammeter
---
Its value is the full scale. Inside is a small shunt, so it costs almost no voltage.

```demo
supply: 12
part: AM 1,0 right 100m
part: R 5,1 down 220
trace: 0,0 1,0
trace: 3,0 5,0 5,1
trace: 5,2 5,4 0,4
pin: VCC 0,0
pin: GND 0,4
slider: R1.value 100..10k log = 220 | Load, Ω
read: AM1.amps | Reading, A
```

Across a supply instead of [in series](term:series) it is a short circuit.
