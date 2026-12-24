---
part: QUAD_XOR
summary: Four exclusive-OR gates: the output is high when the inputs differ.
tags: 4086, 7486, xor, exclusive or, parity, gate, logic
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1A: First gate's inputs are 1A and 1B; the others are numbered 2 to 4.
  1Y: First gate's output.
---
It answers whether its two inputs are **different**. Hold one high and it turns the other upside down; hold it low and it lets it by.

| A | B | Y |
|---|---|---|
| 0 | 0 | 0 |
| 0 | 1 | 1 |
| 1 | 0 | 1 |
| 1 | 1 | 0 |

```demo
supply: 5
part: quad_xor 1,1 right
part: R 3,5 right 330
part: E 5,5 right 3
trace: 3,5 3,4
trace: 8,3 3,3 3,4
trace: 0,6 2,6 2,4
trace: 7,6 7,4
trace: 6,5 7,5
trace: 1,0 1,1
trace: 5,5 4,5
trace: 0,4 1,4
pin: VCC 1,0
pin: GND 7,6
pin: IN 0,4 A
pin: IN 0,6 B
pin: OUT 8,3 Y
goal: Light the LED with B high | E1.glow > 0.3 and B > 4
solve: B=5 wait=.05
caption: Click A and B.
```

## Wiring it

- **Two switches for one lamp**, one at each end of a corridor.
- **Adding:** it is the sum of two bits, and an [AND](guide:parts/quad_and) is their carry.
- **Invert when told to:** the second input decides.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)
