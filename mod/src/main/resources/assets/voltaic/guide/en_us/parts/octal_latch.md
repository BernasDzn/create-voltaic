---
part: OCTAL_LATCH
summary: Eight latches: they follow their inputs, or hold what they last saw.
tags: 4373, 74373, latch, transparent, memory, bus, byte
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  LE: High: outputs follow inputs. Low: they hold.
  /OE: High lets go of the outputs. Tie it to ground if they needn't share.
  D1: First input.
  Q1: First output, next to its input.
---
While **LE** is high it is transparent, a byte of plain wire. When LE falls it keeps what was there and stops listening.

```demo
supply: 5
part: octal_latch 2,3 right
part: RN 4,10 right 330
part: E 5,8 down 3
part: E 6,8 down 3
part: E 7,8 down 3
part: E 8,8 down 3
part: J 5,7 left 4
part: J 1,3 up 3
trace: 6,9 6,10
trace: 8,9 8,10
trace: 0,2 11,2 11,3
trace: 6,8 6,6
trace: 8,8 10,8 10,6
trace: 0,5 4,5 4,6
trace: 7,9 7,10
trace: 7,8 7,6
trace: 0,4 8,4 8,6
trace: 4,10 2,10 2,6
trace: 4,11 4,10
trace: 11,6 13,6 13,11 4,11
trace: 0,0 0,1 12,1 12,5 9,5 9,6
trace: 5,8 3,8 3,6
trace: 5,9 5,10
trace: 0,7 1,7
trace: 5,7 5,6
trace: 2,0 1,0
trace: 1,3 2,3
pin: VCC 2,0
pin: GND 4,11
pin: IN 0,5 D1
pin: IN 0,7 D2
pin: IN 0,4 D3
pin: IN 0,0 D4
pin: IN 0,2 LE
goal: Hold a one while its input is off | E1.glow > 0.3 and D1 < 1
solve: D1=5 LE=5 wait=.05
solve: LE=0 wait=.05
solve: D1=0 wait=.05
caption: Click LE to open it, set some inputs, click LE again to close it. Then change the inputs.
```

## Wiring it

It catches a byte that is only on a bus for a moment, and /OE puts it back on one when it is wanted.

If the inputs change while LE is high, so do the outputs. To take one sample at one moment, use the [flip-flops](guide:parts/octal_flip_flop), which have the same leads.
