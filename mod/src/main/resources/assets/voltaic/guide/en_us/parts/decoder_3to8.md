---
part: DECODER_3TO8
summary: Turns a number from 0 to 7 into one low output out of eight.
tags: 4138, 74138, decoder, demultiplexer, address, select, chip select
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  A: Counts 1.
  B: Counts 2.
  C: Counts 4.
  G1: Must be high for any output to go low.
  /G2A: Must be low.
  /G2B: Must be low.
  /Y0: Low when the number is 0. /Y1 to /Y7 follow.
---
C, B and A are a number in binary. The output with that number goes **low**, and the other seven stay high.

| C | B | A | Low |
|---|---|---|---|
| 0 | 0 | 0 | /Y0 |
| 0 | 0 | 1 | /Y1 |
| 0 | 1 | 0 | /Y2 |
| 0 | 1 | 1 | /Y3 |
| 1 | 0 | 0 | /Y4 |
| 1 | 0 | 1 | /Y5 |
| 1 | 1 | 0 | /Y6 |
| 1 | 1 | 1 | /Y7 |

```demo
supply: 5
part: decoder_3to8 1,6 right
part: RN 1,3 right 330
part: E 2,4 down 3
part: E 3,4 down 3
part: E 4,4 down 3
part: E 5,4 down 3
part: E 6,4 down 3
part: E 7,4 down 3
part: E 8,4 down 3
part: E 9,4 down 3
trace: 2,5 2,6
trace: 1,6 1,7 6,7 6,9
trace: 1,3 1,6
trace: 1,0 1,3
trace: 7,4 7,3
trace: 3,4 3,3
trace: 7,5 7,6
trace: 8,5 8,6
trace: 8,4 8,3
trace: 5,4 5,3
trace: 3,5 3,6
trace: 5,9 4,9
trace: 5,10 5,9
trace: 8,9 8,10 5,10
trace: 0,8 3,8 3,9
trace: 9,4 9,3
trace: 6,4 6,3
trace: 0,10 2,10 2,9
trace: 0,9 1,9
trace: 4,4 4,3
trace: 4,5 4,6
trace: 9,5 9,8 7,8 7,9
trace: 2,4 2,3
trace: 5,5 5,6
trace: 6,5 6,6
pin: VCC 1,0
pin: GND 5,10
pin: IN 0,8 C
pin: IN 0,10 B
pin: IN 0,9 A
goal: Light number 5 | C > 4 and B < 1 and A > 4
solve: C=5 A=5 wait=.05
caption: The LEDs hang from VCC, so the low output is the one that lights.
```

## Wiring it

- **To light LEDs:** VCC, resistor, LED, output, as here.
- **To choose one of several chips:** most have an enable that works on a low, and this gives exactly that.
- **For sixteen outputs:** two decoders with a fourth bit on G1 of one and /G2A of the other.

Tie G1 to VCC and both /G2 to ground when you don't need them.
