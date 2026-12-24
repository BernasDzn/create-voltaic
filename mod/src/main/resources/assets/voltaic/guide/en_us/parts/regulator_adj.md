---
part: REGULATOR_ADJ
summary: A regulator you set with two resistors, from 1.25 V up.
tags: 317, lm317, regulator, adjustable, variable, current source
leads:
  ADJ: The reference's foot: OUT stays 1.25 V above it.
  OUT: The output. The middle lead.
  IN: The input, 2 V or more above the output.
---
It holds **1.25 V between OUT and ADJ**, and that is all it does. The current that makes through the upper resistor runs on through the lower one and lifts ADJ, so

**OUT = 1.25 × (1 + R2 / R1)**

```demo
supply: 15
part: regulator_adj 3,3 left
part: R 4,2 down 240
part: R 4,4 right 1.2k
part: EL 5,2 down 10u
part: R 6,2 down 100
trace: 4,2 2,2 2,3
trace: 5,2 4,2
trace: 6,2 5,2
trace: 7,2 6,2
trace: 5,5 5,4
trace: 5,3 5,4
trace: 6,3 5,3
trace: 4,3 3,3
trace: 4,4 4,3
trace: 0,3 1,3
pin: IN 0,3
pin: OUT 7,2
pin: GND 5,5
drive: IN1 = 15
slider: R2.value 100..2.4k log = 1.2k | R2, Ω
read: OUT1 | Output, V
read: U3171.glow * 100 | Chip, °C
goal: Set it to 9 V | OUT1 > 8.8 and OUT1 < 9.2
solve: R2.value=1488 wait=.5
caption: 15 V in, 240 Ω for R1, 100 Ω for a load.
```

## Wiring it

R1, 240 Ω, goes from OUT to ADJ close to the chip, R2 from ADJ to ground. A [potentiometer](guide:parts/pot) for R2 makes a bench supply.

**As a current source:** one resistor from OUT to ADJ and the load after it. It passes 1.25 / R whatever the load: 62 Ω gives 20 mA for a string of LEDs.

## Good to know

It needs a few milliamps of load to regulate, which 240 Ω already takes care of. Heat works as in the [5 V regulator](guide:parts/regulator_5v).
