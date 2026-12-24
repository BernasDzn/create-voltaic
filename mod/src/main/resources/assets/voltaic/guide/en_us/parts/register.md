---
part: REGISTER
order: 4
summary: Four bits of memory that take a new value only when told.
tags: d flip-flop, memory, latch, storage, clock, enable, chip, logic
leads:
  D1: First bit in; D2 to D4 likewise.
  Q1: First bit out; Q2 to Q4 likewise.
  CLK: Each rise is a moment to load.
  EN: High: load at the next rise. Low: keep what is there.
  CLR: High clears all four at once.
  VCC: Supply, 3 to 15 V.
  GND: Ground.
see: parts/shift_register, parts/dual_flip_flop, parts/octal_flip_flop, builds/voltaic4
---
With **EN** high, each rise of the [clock](term:clock) copies D to Q. With EN low the clock may run on, and nothing changes. So one clock can serve a whole computer, and each register listens only when it is spoken to.

```demo
supply: 5
part: RG 0,5 right
part: RN 0,2 right 330
part: E 1,4 up 3
part: E 2,4 up 3
part: E 3,4 up 3
part: E 4,4 up 3
trace: 0,4 0,5
trace: 1,5 1,4
trace: 2,4 2,5
trace: 3,5 3,4
trace: 4,5 4,4
trace: 1,3 1,2
trace: 2,3 2,2
trace: 3,2 3,3
trace: 4,3 4,2
trace: 0,2 0,1 9,1 9,2
trace: 9,2 9,4 5,4 5,5
trace: 5,5 5,7 6,7 6,8
trace: 1,10 1,8
trace: 2,10 2,8
trace: 3,8 3,10
trace: 4,10 4,8
trace: 5,8 5,10
trace: 6,5 9,5
pin: VCC 0,4
pin: GND 9,2
pin: IN 1,10 D1
pin: IN 2,10 D2
pin: IN 3,10 D3
pin: IN 4,10 D4
pin: IN 5,10 EN
pin: IN 9,5 CLK
clock: CLK 1
goal: Store a one in the first bit, then stop listening | E1.glow > 0.2 and D1 < 1 and EN < 1
solve: EN=5 D1=5 wait=1.5
solve: EN=0 wait=0.1
solve: D1=0 wait=1.5
caption: The clock ticks once a second. Set the D inputs and EN, and watch when the lights follow.
```

> [!NOTE]
> The clock needs a clean edge. A button bounces, and each bounce counts: put a [Schmitt trigger](guide:parts/hex_schmitt) between.
