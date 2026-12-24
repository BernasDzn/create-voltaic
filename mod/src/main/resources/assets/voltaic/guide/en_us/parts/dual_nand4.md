---
part: DUAL_NAND4
summary: Two NAND gates with four inputs each.
tags: 4020, 7420, nand, four input, gate, logic, decode
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1A: First gate's inputs start here.
  1Y: First gate's output.
---
Low only when all four inputs are high. Put it on the outputs of a counter and it picks out one number: with [inverters](guide:parts/hex_inverter) where that number has zeros.

| A | B | C | D | Y |
|---|---|---|---|---|
| 1 | 1 | 1 | 1 | 0 |
| any other |  |  |  | 1 |

```demo
supply: 5
part: dual_nand4 1,0 right
part: R 8,3 down 330
part: E 8,5 down 3
trace: 0,2 0,3 1,3
trace: 8,5 8,4
trace: 7,7 7,3
trace: 8,6 7,6
trace: 0,4 2,4 2,3
trace: 0,0 1,0
trace: 0,7 5,7 5,3
trace: 0,5 4,5 4,3
trace: 8,2 6,2 6,3
trace: 8,3 8,2
pin: VCC 0,0
pin: GND 7,7
pin: IN 0,2 A
pin: IN 0,4 B
pin: IN 0,5 C
pin: IN 0,7 D
pin: OUT 8,2 Y
goal: Put the LED out | E1.glow < 0.05
solve: A=5 B=5 C=5 D=5 wait=.05
caption: Click A, B, C and D. All of them have to be high.
```

## Wiring it

Inputs you don't need go to VCC. The lead in the middle of each input row is not connected.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)
