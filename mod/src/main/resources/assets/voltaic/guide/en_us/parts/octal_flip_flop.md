---
part: OCTAL_FLIP_FLOP
summary: Eight flip-flops: they take their inputs at the instant the clock rises.
tags: 4374, 74374, register, flip-flop, d type, memory, bus, byte
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  CLK: The outputs take the inputs as this rises, and only then.
  /OE: High lets go of the outputs. Tie it to ground if they needn't share.
  D1: First input.
  Q1: First output, next to its input.
---
A byte of memory. The outputs change at one moment only, when **CLK** goes from low to high, and hold until the next time.

```demo
supply: 5
part: octal_flip_flop 1,1 right
part: RN 3,9 right 330
part: E 4,7 down 3
part: E 5,7 down 3
part: E 6,7 down 3
part: E 7,7 down 3
part: B 9,0 right
part: R 11,1 down 10k
part: J 4,6 left 4
part: J 3,5 left 3
trace: 1,0 1,1
trace: 9,0 1,0
trace: 7,8 7,9
trace: 0,2 8,2 8,4
trace: 11,1 10,1
trace: 10,0 10,1
trace: 5,7 5,4
trace: 7,7 9,7 9,4
trace: 3,9 1,9 1,4
trace: 12,10 3,10 3,9
trace: 10,4 12,4 12,10
trace: 11,2 11,4
trace: 6,8 6,9
trace: 4,8 4,9
trace: 0,3 7,3 7,4
trace: 4,7 2,7 2,4
trace: 5,8 5,9
trace: 0,7 0,6
trace: 4,6 4,4
trace: 0,4 0,5
trace: 3,5 3,4
trace: 6,7 6,4
pin: VCC 1,0
pin: GND 12,10
pin: IN 0,4 D1
pin: IN 0,7 D2
pin: IN 0,3 D3
pin: IN 0,2 D4
goal: Store a one, then take its input away | E1.glow > 0.3 and D1 < 1
solve: D1=5 wait=.02
solve: B1.set=1 wait=.05
solve: B1.set=0 wait=.05
solve: D1=0 wait=.05
caption: Set the inputs, then press B1. Nothing you do to them matters until you press it again.
```

## Wiring it

This is what makes a machine keep step: put one between each stage and the next, all on one [clock](term:clock), and every stage has until the next tick to work out its answer.

The [latch](guide:parts/octal_latch) has the same leads but follows its inputs for as long as LE is high. For a clock enable as well, see the [4-bit register](guide:parts/register).
