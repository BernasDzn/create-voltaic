---
part: QUAD_NOR
summary: Four NOR gates: the output is high only when both inputs are low.
tags: 4002, 7402, nor, gate, logic
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1A: First gate's inputs are 1A and 1B; the others are numbered 2 to 4.
  1Y: First gate's output.
---
It is high only when nothing is happening. Any input that goes high pulls it low.

| A | B | Y |
|---|---|---|
| 0 | 0 | 1 |
| 0 | 1 | 0 |
| 1 | 0 | 0 |
| 1 | 1 | 0 |

```demo
supply: 5
part: quad_nor 0,1 right
part: R 7,3 down 330
part: E 7,5 down 3
trace: 7,5 7,4
trace: 0,0 0,1
trace: 0,5 1,5 1,4
trace: 6,6 6,4
trace: 7,6 6,6
trace: 7,3 0,3 0,4
trace: 8,3 7,3
trace: 0,6 2,6 2,4
pin: VCC 0,0
pin: GND 6,6
pin: IN 0,5 A
pin: IN 0,6 B
pin: OUT 8,3 Y
goal: Put the LED out | E1.glow < 0.05
solve: A=5 wait=.05
caption: Click A and B.
```

## Wiring it

- **A latch** that sets and resets on **high** pulses: two gates, each one's output into the other's input.
- Its leads are laid out differently from the other two-input gates: the output comes first, then the inputs.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)
