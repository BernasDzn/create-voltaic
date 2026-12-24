---
part: QUAD_SCHMITT_NAND
summary: Four NAND gates that ignore noise on their inputs.
tags: 4132, 74132, schmitt, nand, hysteresis, gated oscillator, debounce
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1A: First gate's inputs are 1A and 1B; the others are numbered 2 to 4.
  1Y: First gate's output.
---
The logic of a [NAND](guide:parts/quad_nand) with the patience of a [Schmitt trigger](guide:parts/hex_schmitt): low only when both inputs are high, and no dithering on slow edges.

The second input makes an oscillator you can switch.

| A | B | Y |
|---|---|---|
| 0 | 0 | 1 |
| 0 | 1 | 1 |
| 1 | 0 | 1 |
| 1 | 1 | 0 |

```demo
supply: 5
part: quad_schmitt_nand 1,1 right
part: R 3,5 left 47k
part: EL 8,3 down 10u
part: R 6,5 right 330
part: E 8,5 right 1
trace: 4,4 3,4
trace: 3,5 3,4
trace: 5,4 4,4
trace: 6,5 6,4
trace: 2,5 2,4
trace: 8,3 2,3 2,4
trace: 9,3 8,3
trace: 8,5 7,5
trace: 1,0 1,1
trace: 0,4 1,4
trace: 8,4 7,4
trace: 9,5 9,4 8,4
trace: 9,7 9,5
pin: VCC 1,0
pin: GND 9,7
pin: IN 0,4 EN
pin: OUT 9,3 CAP
drive: EN = 5
slider: R1.value 10k..220k log = 47k | Resistor, Ω
plot: CAP | Capacitor, V
span: 3
goal: Stop the blinking | EN < 1
solve: EN=0 wait=.5
caption: It blinks while EN is high. Click EN to stop it.
```

## Wiring it

Its leads match the ordinary NAND's, so it can take its place anywhere.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)
