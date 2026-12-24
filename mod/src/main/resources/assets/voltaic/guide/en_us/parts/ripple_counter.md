---
part: RIPPLE_COUNTER
summary: Divides a clock by two, twelve times over.
tags: 4040, 14040, counter, divider, binary, frequency, twelve bit
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  CLK: Counts as it falls.
  RST: High sets everything to 0. Tie it to ground.
  Q1: Half the clock's frequency. Each next one is half the one before, down to Q12.
  Q12: The clock divided by 4096.
---
Twelve halvings in a row. A [clock](term:clock) of 16 Hz comes out of Q1 at 8 Hz, of Q5 at one flash every two seconds, and of Q12 once in four minutes.

```demo
supply: 5
part: ripple_counter 2,3 right
part: RN 0,12 right 330
part: E 1,10 down 3
part: E 2,10 down 3
part: E 3,10 down 3
part: E 4,10 down 3
part: E 5,10 down 3
part: E 6,10 down 3
part: E 7,10 down 3
part: E 8,10 down 3
part: J 1,3 up 3
part: J 9,8 down 5
trace: 4,11 4,12
trace: 2,11 2,12
trace: 7,11 7,12
trace: 0,3 0,2 7,2 7,3
trace: 7,10 7,9 8,9 8,6
trace: 1,11 1,12
trace: 4,10 4,6
trace: 3,10 3,6
trace: 2,10 2,9 1,9 1,5 5,5 5,6
trace: 5,11 5,12
trace: 8,10 10,10 10,3 9,3
trace: 0,0 1,0
trace: 1,3 2,3
trace: 1,10 0,10 0,4 5,4 5,3
trace: 6,10 6,8 7,8 7,6
trace: 5,10 5,7 6,7 6,6
trace: 0,1 8,1 8,3
trace: 6,11 6,12
trace: 8,11 8,12
trace: 0,13 9,13
trace: 9,8 9,6
trace: 0,12 0,13
trace: 3,11 3,12
pin: VCC 0,0
pin: GND 0,13
pin: IN 0,1 CLK
pin: IN 0,3 RST
clock: CLK 16
slider: CLK.frequency 2..32 log = 16 | Clock, Hz
caption: Q8 on the left, Q1 on the right. Read as a number, they count to 255.
```

## Wiring it

- **A long delay** from a quick, accurate clock: pick the output that takes as long as you need.
- **A clock for something slow** from one that is fast.

## Good to know

Each stage waits for the one before, so for an instant after each clock the number is not yet right. That is fine for lamps and delays. To compare or decode the count, use the [synchronous one](guide:parts/counter_4bit).

Its outputs are out of order round the chip, and Q1 is by itself in the corner.
