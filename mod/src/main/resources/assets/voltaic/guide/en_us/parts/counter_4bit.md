---
part: COUNTER_4BIT
summary: Counts from 0 to 15 in binary, and can be loaded, cleared and chained.
tags: 4161, 74161, counter, binary, synchronous, preset, divider
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  CLK: Counts as it rises.
  ENP: Must be high to count.
  ENT: Must be high to count, and for RCO.
  /CLR: Low sets it to 0 at once.
  /LOAD: Low: the next clock takes A to D instead of counting.
  A: To load: counts 1. B, C and D count 2, 4 and 8.
  QA: Counts 1. QB, QC and QD count 2, 4 and 8.
  RCO: High at 15. To the ENT of the next chip.
---
All four bits change together on the [clock](term:clock), so what they say is always a whole number.

```demo
supply: 5
part: counter_4bit 1,5 right
part: R 10,3 down 330
part: R 11,3 down 330
part: R 12,3 down 330
part: R 13,3 down 330
part: E 10,5 down 3
part: E 11,5 down 3
part: E 12,5 down 3
part: E 13,5 down 3
trace: 4,8 3,8
trace: 5,8 4,8
trace: 6,8 5,8
trace: 6,10 6,8
trace: 8,8 8,9 6,9
trace: 10,6 10,8 8,8
trace: 11,6 10,6
trace: 12,6 11,6
trace: 13,6 12,6
trace: 11,3 11,2 5,2 5,5
trace: 11,5 11,4
trace: 12,3 12,1 4,1 4,5
trace: 10,3 6,3 6,5
trace: 0,9 2,9 2,8
trace: 10,5 10,4
trace: 13,3 13,0 3,0 3,5
trace: 13,5 13,4
trace: 1,5 1,6 8,6 8,5
trace: 1,0 1,5
trace: 0,8 1,8
trace: 12,5 12,4
trace: 7,5 7,4 9,4 9,7 7,7 7,8
trace: 0,6 0,7 7,7
pin: VCC 1,0
pin: GND 6,10
pin: IN 0,9 CLK
pin: IN 0,6 COUNT
pin: IN 0,8 /CLR
clock: CLK 2
drive: COUNT = 5
drive: /CLR = 5
slider: CLK.frequency 0.5..8 log = 2 | Clock, Hz
goal: Stop it at 12 | E1.glow > 0.3 and E2.glow > 0.3 and E3.glow < 0.05 and E4.glow < 0.05 and COUNT < 1
solve: wait=4.7
solve: COUNT=0 wait=.5
caption: The LEDs count 8, 4, 2, 1. COUNT holds it, /CLR sends it home.
```

## Wiring it

Tie /CLR, /LOAD, ENP and ENT to VCC and it counts for ever.

- **Count to another number:** a [NAND](guide:parts/dual_nand4) on the outputs that make the last number, into /LOAD, with A to D on ground. It goes back to 0 at the next clock.
- **Count further:** RCO into the next one's ENT, and the same clock to both.

> [!NOTE]
> Counting chips are the heaviest to simulate. Clock them at a few [hertz](term:hertz), a few tens at the most: a board with many of them clocked faster runs in slow motion.
