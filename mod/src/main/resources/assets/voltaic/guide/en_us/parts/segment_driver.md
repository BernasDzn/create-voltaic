---
part: SEGMENT_DRIVER
summary: Takes a digit in binary and lights the right bars of a seven-segment display.
tags: 4511, 14511, bcd, seven segment, display, decoder, latch, driver
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  A: Counts 1.
  B: Counts 2.
  C: Counts 4.
  D: Counts 8.
  LE: High holds the digit whatever the inputs do. Ground to follow them.
  /BL: Low blanks the display.
  /LT: Low lights every bar, to test it.
  a: To bar a. The others are b to g.
---
D, C, B and A are a digit from 0 to 9. It works out which of the seven bars that needs and drives them, for displays with a **common cathode** such as the [one here](guide:parts/seven_segment).

```demo
supply: 5
part: segment_driver 1,8 right
part: SS 10,2 right 1
part: R 5,3 right 330
part: R 5,4 right 330
part: R 8,6 right 330
part: R 10,9 right 330
part: R 8,7 right 330
part: R 8,1 right 330
part: R 3,3 up 330
trace: 8,7 8,8
trace: 6,4 14,4 14,2
trace: 3,2 10,2
trace: 0,9 0,10 2,10 2,11
trace: 10,9 7,9 7,8
trace: 4,11 3,11
trace: 1,8 1,9 3,9 3,11
trace: 1,0 1,8
trace: 0,11 1,11
trace: 5,4 5,8
trace: 8,6 6,6 6,8
trace: 3,3 3,8
trace: 9,6 13,6 13,7
trace: 5,3 4,3 4,8
trace: 8,1 2,1 2,8
trace: 9,1 11,1 11,2
trace: 11,9 11,7
trace: 0,12 6,12 6,11
trace: 9,7 10,7
trace: 0,13 7,13 7,11
trace: 6,3 13,3 13,2
trace: 8,11 8,10 5,10 5,11
trace: 8,13 8,11
trace: 12,7 12,10 8,10
trace: 12,2 12,1 15,1 15,8 12,8
pin: VCC 1,0
pin: GND 8,13
pin: IN 0,12 D
pin: IN 0,9 C
pin: IN 0,11 B
pin: IN 0,13 A
goal: Show a 7 | A > 4 and B > 4 and C > 4 and D < 1
solve: A=5 B=5 C=5 wait=.05
caption: Click the inputs. D counts 8, C 4, B 2 and A 1. Above 9 it goes dark.
```

## Wiring it

A resistor of about 330 Ω between each output and its bar. /LT and /BL to VCC, LE to ground.

Feed it from a [decade counter](guide:parts/decade_counter) and it counts for you. To freeze the display while the count runs on, raise LE.
