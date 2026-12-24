---
part: DECADE_COUNTER
summary: Counts from 0 to 9 and starts again.
tags: 4090, 7490, counter, decade, bcd, divide by ten, digit
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  CKA: Clock of the divide-by-two, which is QA. Counts as it falls.
  CKB: Clock of the divide-by-five. Join it to QA to count to ten.
  R01: With R02 high as well: go to 0.
  R02: See R01.
  R91: With R92 high as well: go to 9.
  R92: See R91.
  QA: Counts 1. QB, QC and QD count 2, 4 and 8.
---
A counter that thinks in tens. It is really two: one divides by two, the other by five. Join **QA to CKB** and they count a digit together.

```demo
supply: 5
part: decade_counter 1,3 right
part: R 8,5 down 330
part: R 9,5 down 330
part: R 10,5 down 330
part: R 11,5 down 330
part: E 8,7 down 3
part: E 9,7 down 3
part: E 10,7 down 3
part: E 11,7 down 3
part: J 8,1 down 3
part: J 0,2 right 2
part: J 5,7 left 5
trace: 7,6 6,6
trace: 7,8 7,6
trace: 8,8 7,8
trace: 9,8 8,8
trace: 10,8 9,8
trace: 11,8 10,8
trace: 5,3 5,4 6,4 6,6
trace: 11,7 11,6
trace: 3,6 2,6
trace: 0,8 2,8 2,6
trace: 10,5 10,2 6,2 6,3
trace: 8,5 8,4
trace: 8,1 4,1 4,3
trace: 9,5 9,3 7,3
trace: 8,7 8,6
trace: 0,1 1,1 1,3
trace: 3,3 3,4 1,4 1,6
trace: 11,5 11,0 3,0 3,3
trace: 9,7 9,6
trace: 10,7 10,6
trace: 2,0 2,2
trace: 0,2 0,7
trace: 5,7 5,6
pin: VCC 2,0
pin: GND 7,8
pin: IN 0,1 CLK
pin: IN 0,8 RESET
clock: CLK 2
slider: CLK.frequency 0.5..8 log = 2 | Clock, Hz
goal: Hold it at zero | RESET > 4
solve: RESET=5 wait=.1
caption: The LEDs count 8, 4, 2, 1 and never pass 9. RESET holds it at 0.
```

## Wiring it

> [!WARNING]
> Its supply is not in the corners. VCC is the fifth lead and GND the tenth.

- Tie R01 and R02 to ground to let it count, and R91 and R92 as well.
- Its outputs go straight into a [segment driver](guide:parts/segment_driver) for a digit you can read.
- **Tens:** QD of one into CKA of the next. QD falls when 9 turns to 0, which is just when the next digit should step.
