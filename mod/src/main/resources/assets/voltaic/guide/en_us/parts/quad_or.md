---
part: QUAD_OR
summary: Four OR gates: the output is high when either input is high.
tags: 4032, 7432, or, gate, logic, combine
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1A: First gate's inputs are 1A and 1B; the others are numbered 2 to 4.
  1Y: First gate's output.
---
Either will do. Use it where several things may each ask for the same one.

| A | B | Y |
|---|---|---|
| 0 | 0 | 0 |
| 0 | 1 | 1 |
| 1 | 0 | 1 |
| 1 | 1 | 1 |

```demo
supply: 5
part: quad_or 1,1 right
part: R 8,3 down 330
part: E 8,5 down 3
trace: 8,3 3,3 3,4
trace: 8,2 8,3
trace: 8,5 8,4
trace: 0,4 1,4
trace: 0,6 2,6 2,4
trace: 1,0 1,1
trace: 7,6 7,4
trace: 8,6 7,6
pin: VCC 1,0
pin: GND 7,6
pin: IN 0,4 A
pin: IN 0,6 B
pin: OUT 8,2 Y
goal: Light the LED | E1.glow > 0.3
solve: A=5 wait=.05
caption: Click A and B.
```

## Wiring it

Two buttons for one bell, or two sensors for one alarm. Chain gates for more inputs: the output of one into an input of the next.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)
