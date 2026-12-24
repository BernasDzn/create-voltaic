---
part: COMPARATOR_QUAD
summary: Four comparators in one package, for ladders and windows.
tags: 339, compare, threshold, level meter, window, open collector
leads:
  VCC: Supply, 3 to 36 V.
  GND: Ground.
  1IN+: First comparator's + input; the others are numbered 2 to 4.
  1IN-: First comparator's - input.
  1OUT: Pulls to ground while IN- is higher than IN+.
---
Four of the comparators in a [393](guide:parts/comparator_dual), with outputs that only pull down. Hang them on a chain of resistors and each watches for its own voltage.

```demo
supply: 5
part: comparator_quad 4,3 right
part: R 9,8 right 10k
part: R 10,7 left 10k
part: R 10,2 right 10k
part: R 8,2 right 10k
part: R 9,0 left 10k
part: R 0,8 down 330
part: R 1,8 down 330
part: R 2,8 down 330
part: R 3,8 down 330
part: E 0,11 up 3
part: E 1,11 up 3
part: E 2,11 up 2
part: E 3,11 up 1
part: J 3,2 down 5
part: J 2,3 down 4
part: J 6,1 right 5
part: J 8,9 right 5
trace: 8,2 7,2 7,3
trace: 8,0 8,2
trace: 8,3 8,4 7,4 7,6
trace: 10,3 10,4 8,4
trace: 9,6 9,4
trace: 0,4 7,4
trace: 9,2 9,3
trace: 10,2 9,2
trace: 10,7 10,6
trace: 11,2 11,6 10,6
trace: 3,8 3,7
trace: 3,2 5,2 5,3
trace: 9,7 8,7 8,6
trace: 9,8 9,7
trace: 2,10 2,9
trace: 1,8 1,6 4,6
trace: 0,8 0,5 5,5 5,6
trace: 0,10 0,9
trace: 2,8 2,7
trace: 2,3 4,3
trace: 10,8 12,8 12,1 11,1
trace: 6,1 6,3
trace: 10,11 10,8
trace: 1,10 1,9
trace: 3,10 3,9
trace: 3,11 6,11 6,6
trace: 2,11 3,11
trace: 1,11 2,11
trace: 0,11 1,11
trace: 13,0 13,9
trace: 8,9 6,9
trace: 9,0 13,0
pin: VCC 13,0
pin: GND 10,11
pin: IN 0,4
drive: IN1 = 2.5
slider: IN1 0..5 = 2.5 | Input, V
goal: Light the yellow but not the red | E3.glow > 0.3 and E4.glow < 0.02
solve: IN1=3.5 wait=.1
caption: Five equal resistors make steps of 1 V. Each LED lights as the input passes its step.
```

## Wiring it

- **A window:** two comparators with their outputs joined, one watching the top limit and one the bottom. The line stays high only while the input lies between them.
- **A level meter:** as above. For ten steps, there is a [chip for it](guide:parts/bar_driver).

Tie the inputs of a comparator you don't use to ground.
