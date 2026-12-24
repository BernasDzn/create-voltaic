---
part: RESISTOR
summary: Limits current. The part you will use most.
tags: ohm, divider, pull-up, limit
---
A resistor lets through a current in step with the voltage across it: **I = V / R**. Put 5 V across 1 kΩ and 5 mA flows.

What it doesn't pass on it turns into heat, **P = V × I**.

## Wiring it

Either way round. The two uses you will meet everywhere:

- **In series** with an [LED](guide:parts/led) or a transistor's base, to set the current.
- **As a divider**: two in a row across a supply give a voltage between them.

```demo
supply: 9
part: R 7,3 down 10k
part: R 7,9 down 10k
trace: 1,1 7,1 7,3
trace: 7,4 7,9
trace: 7,7 14,7
trace: 7,10 7,14 1,14
pin: VCC 1,1
pin: GND 1,14
pin: OUT 14,7
slider: R2.value 1k..100k log = 10k | Lower resistor, Ω
read: OUT1 | Output, V
read: R1.amps | Current, A
solve: R2.value=20k wait=0.5
goal: Bring the output to 6 V | OUT1 > 5.9 and OUT1 < 6.1
caption: Two resistors share 9 V in proportion to their values.
```

```curve
supply: 9
part: R 7,3 down 10k
part: R 7,9 down 10k
trace: 1,1 7,1 7,3
trace: 7,4 7,9
trace: 7,7 14,7
trace: 7,10 7,14 1,14
pin: VCC 1,1
pin: GND 1,14
pin: OUT 14,7
x: R2.value 100..1M log | Lower resistor, Ω
y: OUT1 | Output, V
series: R1.value = 1k, 10k, 100k | Upper %s
caption: The output climbs as the lower resistor grows.
```
