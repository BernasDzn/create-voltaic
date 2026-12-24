---
part: QUAD_AND
summary: Four AND gates: the output is high only when both inputs are high.
tags: 4008, 7408, and, gate, logic, enable
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1A: First gate's inputs are 1A and 1B; the others are numbered 2 to 4.
  1Y: First gate's output.
---
Both, or nothing. Give one input a signal and the other a permission, and the signal passes only while it is allowed.

| A | B | Y |
|---|---|---|
| 0 | 0 | 0 |
| 0 | 1 | 0 |
| 1 | 0 | 0 |
| 1 | 1 | 1 |

```demo
supply: 5
part: quad_and 1,1 right
part: R 8,3 down 330
part: E 8,5 down 3
trace: 1,0 1,1
trace: 0,4 1,4
trace: 8,5 8,4
trace: 8,3 3,3 3,4
trace: 8,2 8,3
trace: 7,6 7,4
trace: 8,6 7,6
trace: 0,6 2,6 2,4
pin: VCC 1,0
pin: GND 7,6
pin: IN 0,4 A
pin: IN 0,6 B
pin: OUT 8,2 Y
goal: Light the LED | E1.glow > 0.3
solve: A=5 B=5 wait=.05
caption: Click A and B.
```

## Wiring it

One input as the signal and one as an enable stops a [clock](term:clock), holds back a relay, or makes a machine wait until its guard is closed.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)
