---
part: DUAL_JK
summary: Two flip-flops that can set, reset, hold or change over on each clock.
tags: 4027, 14027, jk, flip-flop, toggle, divide by two, memory
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  J1: High on the clock's rise: go to 1.
  K1: High on the clock's rise: go to 0. Both high: change over.
  CLK1: Acts as it rises.
  SET1: High forces Q1 to 1 at once. Tie it to ground.
  RST1: High forces Q1 to 0 at once. Tie it to ground.
  Q1: First flip-flop's output.
  /Q1: Its opposite.
---
Two inputs, four things to do when the [clock](term:clock) rises.

| J | K | Q becomes |
|---|---|---|
| 0 | 0 | what it was |
| 1 | 0 | 1 |
| 0 | 1 | 0 |
| 1 | 1 | the opposite |

```demo
supply: 5
part: dual_jk 1,1 right
part: R 1,5 down 330
part: R 2,5 down 330
part: E 1,7 down 3
part: E 2,7 down 1
part: B 9,4 down
part: R 3,6 right 10k
part: J 3,5 right 5
trace: 1,5 1,4
trace: 0,3 5,3 5,4
trace: 1,7 1,6
trace: 4,6 4,4
trace: 4,8 4,6
trace: 2,8 4,8
trace: 1,8 2,8
trace: 7,4 7,5 4,5
trace: 8,4 7,4
trace: 3,6 3,4
trace: 9,5 8,5
trace: 0,1 0,2 6,2 6,4
trace: 2,5 2,4
trace: 1,0 1,1
trace: 9,4 9,0 1,0
trace: 2,7 2,6
pin: VCC 1,0
pin: GND 4,8
pin: IN 0,1 J
pin: IN 0,3 K
goal: Make it change over at each press | J > 4 and K > 4
solve: J=5 K=5 wait=.02
solve: B1.set=1 wait=.05
solve: B1.set=0 wait=.05
caption: Set J and K, then press B1.
```

## Wiring it

- **Press on, press off:** J and K to VCC and a clean button on the clock.
- **Halve a frequency:** the same, with a signal on the clock. One after the other, the two divide by four.

Tie SET and RST to ground. They act without waiting for the clock.
