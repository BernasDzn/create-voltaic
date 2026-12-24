---
part: OSCILLATOR_COUNTER
summary: A slow clock on one chip: its own oscillator and fourteen halvings after it.
tags: 4060, 14060, oscillator, counter, timer, divider, clock, long delay
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  RS: The oscillator's input. A resistor ten times the timing one goes here.
  RTC: To the timing resistor.
  CTC: To the timing capacitor.
  RST: High stops it at 0. Tie it to ground to let it run.
  Q4: The oscillator divided by 16. Q5 and on halve it further.
  Q14: The oscillator divided by 16384.
---
A resistor and a small capacitor set a quick oscillator, and the counter after it makes that slow. Minutes come from parts that would give a [timer](guide:parts/timer) milliseconds.

The oscillator runs at about **0.45 / (R × C)**.

```demo
supply: 5
part: oscillator_counter 1,2 right
part: R 7,1 up 27k
part: C 8,1 up 1u
part: R 6,1 up 270k
part: RN 2,8 right 330
part: E 3,6 down 3
part: E 4,6 down 3
part: E 5,6 down 3
part: E 6,6 down 3
trace: 4,6 4,5
trace: 4,7 4,8
trace: 3,6 0,6 0,4 6,4 6,5
trace: 6,6 7,6 7,5
trace: 3,7 3,8
trace: 5,7 5,8
trace: 8,0 7,0
trace: 6,0 7,0
trace: 1,0 1,2
trace: 8,1 8,2
trace: 5,6 5,5
trace: 11,9 11,5 8,5
trace: 2,8 2,9 11,9
trace: 5,2 5,3 8,3 8,5
trace: 6,1 6,2
trace: 7,1 7,2
trace: 6,7 6,8
pin: VCC 1,0
pin: GND 11,9
slider: R1.value 10k..100k log = 27k | Timing resistor, Ω
slider: C1.value 0.47u..4.7u log = 1u | Timing capacitor, F
caption: No clock comes in from outside. Q7 is on the left and Q4 on the right.
```

## Wiring it

Three parts meet at one point: the timing resistor from RTC, the capacitor from CTC, and a resistor ten times bigger from RS.

- With 27 kΩ and 1 µF it runs at 16 Hz: Q4 flashes once a second, and Q14 takes a quarter of an hour.
- **A delay that ends:** an output, through a [diode](guide:parts/diode), back to RS stops the oscillator when that output goes high.

It has no leads for Q1, Q2, Q3 and Q11.
