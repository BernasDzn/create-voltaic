---
part: OCTAL_BUFFER
summary: Eight buffers in two groups of four, each group with its own enable.
tags: 4244, 74244, tri-state, three-state, buffer, bus, driver, eight
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1/OE: Low switches the first four on: 1Y1 to 1Y4.
  2/OE: The same for the second four.
  1A1: Input of 1Y1, straight across the chip from it.
  1Y1: First output.
---
Half a byte or a whole one, put on a bus or taken off it with one signal. Each output follows its input while its group's /OE is low and lets go while it is high.

```demo
supply: 5
part: octal_buffer 1,5 right
part: RN 3,1 right 330
part: E 4,3 up 3
part: E 5,3 up 3
part: E 6,3 up 3
part: E 7,3 up 3
trace: 0,8 1,8
trace: 0,7 2,7 2,8
trace: 6,2 6,1
trace: 7,3 9,3 9,5
trace: 0,6 4,6 4,8
trace: 5,2 5,1
trace: 1,0 1,5
trace: 6,3 6,4 7,4 7,5
trace: 4,2 4,1
trace: 0,10 8,10 8,8
trace: 10,10 10,8
trace: 3,1 3,0 12,0 12,8 10,8
trace: 7,2 7,1
trace: 5,3 5,5
trace: 0,9 6,9 6,8
trace: 4,3 3,3 3,5
pin: VCC 1,0
pin: GND 10,10
pin: IN 0,8 /OE
pin: IN 0,7 A1
pin: IN 0,6 A2
pin: IN 0,9 A3
pin: IN 0,10 A4
goal: Light all four | E1.glow > 0.3 and E2.glow > 0.3 and E3.glow > 0.3 and E4.glow > 0.3
solve: A1=5 A2=5 A3=5 A4=5 wait=.05
caption: Click the inputs to set a pattern, then click /OE to take it away.
```

## Wiring it

Tie the two enables together for a byte. Its inputs and outputs take turns along both sides, with every output opposite its input.

It also makes a signal stronger: to feed many boards from one, put this in between.
