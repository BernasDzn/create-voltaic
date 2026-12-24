---
part: DUAL_FLIP_FLOP
order: 2
summary: Two one-bit memories. At each rise of its clock, Q takes what D is.
tags: d flip-flop, toggle, divider, memory, clock, chip, logic
leads:
  D1: What Q1 takes at the next rise.
  CLK1: The first one's clock.
  Q1: Its output.
  /Q1: The opposite of its output.
  CLR1: High makes Q1 low at once. To ground if you don't need it.
  D2: The second one's leads work the same way.
  VCC: Supply, 3 to 15 V.
  GND: Ground.
see: parts/register, parts/dual_jk, parts/counter_4bit
---
It looks at D for an instant and then doesn't care. Join **/Q to D** and each rise turns it over: a button that is on, off, on, off, or a [clock](term:clock) divided by two.

```demo
supply: 5
part: FF 1,3 right
part: B 1,8 up
part: R 3,9 down 10k
part: R 9,6 down 330
part: E 9,8 down 3
trace: 0,3 1,3
trace: 0,3 0,7 1,7
trace: 3,6 3,9
trace: 3,8 1,8
trace: 6,6 6,5 2,5 2,6
trace: 11,6 9,6
trace: 9,6 8,6 8,7 5,7 5,6
trace: 9,7 9,8
trace: 1,6 1,4 2,4 2,3
trace: 2,3 3,3
trace: 3,3 4,3
trace: 4,3 4,4 7,4 7,6
trace: 7,5 12,5 12,9 9,9
trace: 9,9 9,11
trace: 9,10 3,10
pin: VCC 0,3
pin: GND 9,11
pin: OUT 11,6
goal: Switch the LED on and let go | E1.glow > 0.3 and B1 < 1
solve: B1=1 wait=0.2
solve: B1=0 wait=0.2
caption: One press on, one press off. The unused half has its inputs tied to ground.
```
