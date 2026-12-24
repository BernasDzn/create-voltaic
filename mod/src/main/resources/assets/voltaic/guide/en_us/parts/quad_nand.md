---
part: QUAD_NAND
summary: Four NAND gates: the output is low only when both inputs are high.
tags: 4000, 7400, nand, gate, logic, universal
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1A: First gate's inputs are 1A and 1B; the others are numbered 2 to 4.
  1Y: First gate's output.
---
The gate every other gate can be made from. Join its two inputs and it is an inverter; follow it with that inverter and it is an AND.

| A | B | Y |
|---|---|---|
| 0 | 0 | 1 |
| 0 | 1 | 1 |
| 1 | 0 | 1 |
| 1 | 1 | 0 |

```demo
supply: 5
part: quad_nand 1,1 right
part: R 8,3 down 330
part: E 8,5 down 3
trace: 8,5 8,4
trace: 8,3 3,3 3,4
trace: 8,2 8,3
trace: 7,6 7,4
trace: 8,6 7,6
trace: 1,0 1,1
trace: 0,4 1,4
trace: 0,6 2,6 2,4
pin: VCC 1,0
pin: GND 7,6
pin: IN 0,4 A
pin: IN 0,6 B
pin: OUT 8,2 Y
goal: Put the LED out | E1.glow < 0.05
solve: A=5 B=5 wait=.05
caption: Click A and B.
```

## Wiring it

- **A latch:** two of them, each one's output into the other's input. A low pulse on either free input sets it or resets it, and it remembers.
- **An alarm:** its output goes high the moment *any* input goes low.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)
