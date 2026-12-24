---
part: HEX_SCHMITT
summary: Six inverters that ignore noise: they switch at one voltage going up and at another coming down.
tags: 4014, 7414, schmitt, trigger, hysteresis, debounce, oscillator, inverter
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1A: First inverter's input; the others are numbered 2 to 6.
  1Y: First inverter's output.
---
An ordinary gate that gets a slow or shaky input switches back and forth while it passes the middle. This one waits until the input is well past, and then won't change its mind until it has come well back. In between, it stays as it was.

That gap makes the shortest oscillator there is: one resistor, one capacitor and one gate.

```demo
supply: 5
part: hex_schmitt 3,0 right
part: R 5,4 down 47k
part: EL 3,5 left 10u
part: R 6,4 right 330
part: E 8,4 right 1
trace: 6,4 6,3
trace: 9,5 6,5 6,4
trace: 5,3 4,3
trace: 5,4 5,3
trace: 8,4 7,4
trace: 2,0 3,0
trace: 9,4 9,3
trace: 2,5 2,2 9,2 9,3
trace: 2,7 2,5
trace: 3,5 3,3
trace: 5,5 3,5
trace: 9,7 5,7 5,5
pin: VCC 2,0
pin: GND 2,7
pin: OUT 9,5
pin: OUT 9,7 CAP
slider: R1.value 10k..470k log = 47k | Resistor, Ω
plot: CAP | Capacitor, V
plot: OUT1 | Output, V
span: 3
caption: The capacitor chases the output, and each time it gets there the output turns round. The two turning points are the gate's thresholds.
```

## Wiring it

- **A button without bounce:** 10 kΩ to VCC, the [button](guide:parts/button) to ground, 0.1 µF across it, and into the gate.
- **A light or heat switch:** a [photocell](guide:parts/photocell) and a resistor as a divider, straight into the gate.
- **A clock** for counters, as above. For a steadier one use a [timer](guide:parts/timer).

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)
