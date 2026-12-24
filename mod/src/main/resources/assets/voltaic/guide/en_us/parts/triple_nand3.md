---
part: TRIPLE_NAND3
summary: Three NAND gates with three inputs each.
tags: 4010, 7410, nand, three input, gate, logic
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1A: First gate's inputs start here.
  1Y: First gate's output.
---
Low only when all three inputs are high. It saves chaining gates when three conditions have to meet.

| A | B | C | Y |
|---|---|---|---|
| 1 | 1 | 1 | 0 |
| any other |  |  | 1 |

```demo
supply: 5
part: triple_nand3 1,2 right
part: R 8,2 down 330
part: E 8,4 down 3
trace: 0,3 2,3 2,2
trace: 1,0 1,2
trace: 0,7 2,7 2,5
trace: 8,5 7,5
trace: 8,7 8,5
trace: 0,5 1,5
trace: 8,4 8,3
trace: 8,1 3,1 3,2
trace: 8,2 8,1
pin: VCC 1,0
pin: GND 8,7
pin: IN 0,5 A
pin: IN 0,7 B
pin: IN 0,3 C
pin: OUT 8,1 Y
goal: Put the LED out | E1.glow < 0.05
solve: A=5 B=5 C=5 wait=.05
caption: Click A, B and C. All of them have to be high.
```

## Wiring it

An input you don't need goes to VCC, and the gate is then a two-input one. The first gate's third input and its output are across the chip from the others.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)
