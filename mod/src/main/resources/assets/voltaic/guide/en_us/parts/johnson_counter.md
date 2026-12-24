---
part: JOHNSON_COUNTER
summary: Ten outputs that go high one after another.
tags: 4017, 14017, counter, decade, chaser, sequencer, running light, ring
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  CLK: Steps as it rises.
  /CE: High stops it. Tie it to ground.
  RST: High sends it back to Q0.
  Q0: High first. Q1 to Q9 follow; they are not in order round the chip.
  CO: One cycle for every ten clocks. To the next one's CLK.
---
Each clock moves the high from one output to the next, and after Q9 it starts over. No decoding, no binary: one output, one thing to do.

```demo
supply: 5
part: johnson_counter 1,3 right
part: E 4,11 down 1
part: E 5,11 down 2
part: E 6,11 down 3
part: E 7,11 down 4
part: E 8,11 down 5
part: E 9,11 down 1
part: E 10,11 down 2
part: E 11,11 down 3
part: E 12,11 down 4
part: E 13,11 down 5
part: R 13,13 right 330
part: J 4,10 right 5
part: J 9,4 down 5
part: J 3,7 down 4
part: J 5,7 right 3
part: J 10,6 right 4
trace: 7,11 7,6
trace: 1,0 1,3
trace: 11,11 11,5 6,5 6,6
trace: 0,4 2,4 2,3
trace: 9,11 9,10
trace: 4,10 1,10 1,6
trace: 8,11 8,9 9,9
trace: 9,4 7,4 7,3
trace: 5,11 5,9 2,9 2,6
trace: 13,11 13,2 6,2 6,3
trace: 6,11 6,8 4,8 4,6
trace: 4,11 3,11
trace: 3,7 3,6
trace: 10,11 10,7 8,7
trace: 5,7 5,6
trace: 14,13 14,6
trace: 10,6 8,6
trace: 14,15 14,13
trace: 4,3 4,1 14,1 14,6
trace: 12,11 12,3 8,3
trace: 5,12 4,12
trace: 6,12 5,12
trace: 7,12 6,12
trace: 8,12 7,12
trace: 9,12 8,12
trace: 10,12 9,12
trace: 11,12 10,12
trace: 12,12 11,12
trace: 13,12 12,12
trace: 13,13 13,12
trace: 0,5 3,5 3,3
pin: VCC 1,0
pin: GND 14,15
pin: IN 0,5 CLK
pin: IN 0,4 RST
clock: CLK 4
slider: CLK.frequency 1..12 log = 4 | Clock, Hz
caption: One resistor is enough for ten LEDs, since only one is lit at a time. RST sends it back to the start.
```

## Wiring it

- **A sequence:** a [timer](guide:parts/timer) on the clock, and each output works one step of a machine through a [driver](guide:parts/darlington_array).
- **Fewer steps:** run the output after the last one you want back to RST. With Q4 on RST it goes round in four.
- Join outputs through [diodes](guide:parts/diode) to make one thing happen on several steps.
