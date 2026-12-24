---
part: HEX_INVERTER
summary: Six inverters: each output is the opposite of its input.
tags: 4004, 7404, not, inverter, gate, logic
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1A: First inverter's input; the others are numbered 2 to 6.
  1Y: First inverter's output.
---
High in, low out, and the other way round.

| A | Y |
|---|---|
| 0 | 1 |
| 1 | 0 |

```demo
supply: 5
part: hex_inverter 1,0 right
part: R 3,4 down 330
part: R 4,4 down 330
part: E 3,6 down 3
part: E 4,6 down 2
trace: 7,7 7,3
trace: 4,7 7,7
trace: 3,7 4,7
trace: 3,3 2,3
trace: 3,4 3,3
trace: 4,6 4,5
trace: 3,6 3,5
trace: 4,4 4,3
trace: 0,3 1,3
trace: 0,0 1,0
pin: VCC 0,0
pin: GND 7,7
pin: IN 0,3 A
goal: Light the yellow one | E2.glow > 0.3
solve: A=5 wait=.05
caption: Click A. The second inverter turns the first one's answer round again.
```

## Wiring it

- Turns an active-low signal, such as the output of a [decoder](guide:parts/decoder_3to8), into an active-high one.
- Two in a row clean up and strengthen a tired signal.

For slow or noisy inputs use the [Schmitt inverter](guide:parts/hex_schmitt). It has the same leads.

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)
