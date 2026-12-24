---
part: MAGNITUDE_COMPARATOR
summary: Compares two 4-bit numbers: smaller, equal or greater.
tags: 4085, 7485, compare, equal, greater, less, number
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  A0: Number A, bit counting 1. A1, A2 and A3 count 2, 4 and 8.
  B0: Number B, the same way.
  OUT>: High when A is the greater.
  OUT=: High when they are equal.
  OUT<: High when A is the smaller.
  IN=: From a chip that compared lower bits. Tie it to VCC when there is none.
  IN<: As IN=. Ground when there is none.
  IN>: As IN=. Ground when there is none.
---
Two numbers of four bits go in, and one of three outputs goes high.

```demo
supply: 5
part: magnitude_comparator 2,3 right
part: R 6,7 down 330
part: R 7,7 down 330
part: R 8,7 down 330
part: E 6,9 down 1
part: E 7,9 down 3
part: E 8,9 down 4
part: J 1,7 up 4
part: J 3,1 right 5
part: J 10,2 left 5
part: J 4,2 left 3
trace: 7,9 7,8
trace: 0,0 7,0 7,3
trace: 6,7 6,6
trace: 8,9 8,8
trace: 0,5 9,5 9,3
trace: 6,9 6,8
trace: 2,3 1,3
trace: 1,7 4,7 4,6
trace: 8,0 8,1
trace: 3,1 2,1 2,3
trace: 3,6 2,6
trace: 5,6 5,8 0,8 0,6 2,6
trace: 6,10 5,10 5,8
trace: 7,10 6,10
trace: 8,10 7,10
trace: 9,10 8,10
trace: 9,6 9,10
trace: 5,3 5,2
trace: 10,2 10,6 9,6
trace: 4,3 5,3
trace: 3,3 4,3
trace: 8,7 8,6
trace: 0,4 8,4 8,3
trace: 7,7 7,6
trace: 0,2 1,2
trace: 4,2 4,1 6,1 6,3
pin: VCC 8,0
pin: GND 9,10
pin: IN 0,2 A1
pin: IN 0,4 A0
pin: IN 0,0 B1
pin: IN 0,5 B0
goal: Make them equal, but not zero | E2.glow > 0.3 and A1 > 4
solve: A1=5 B1=5 wait=.05
caption: The two low bits of each number are on pins, A1 A0 and B1 B0. Red: A is greater. Green: equal. Blue: A is smaller.
```

## Wiring it

- **Stop at a number:** a [counter](guide:parts/counter_4bit) on A, four switches on B, and OUT= stops it.
- **More bits:** the three outputs of the chip with the low bits into the three IN leads of the next.

On a single chip, IN= goes to VCC and the other two to ground.
