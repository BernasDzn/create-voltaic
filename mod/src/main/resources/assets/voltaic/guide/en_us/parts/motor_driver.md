---
part: MOTOR_DRIVER
summary: Two H-bridges: run two motors forwards, backwards or not at all.
tags: 293, l293, h-bridge, motor, driver, reverse, polarity, half bridge
leads:
  VCC1: Supply of its logic, 5 V.
  VCC2: Supply of the motors, up to 36 V.
  EN12: High switches the first pair of outputs on.
  1A: High makes 1Y high, low makes it low.
  1Y: First output, 0.6 A.
  2A: Input of the second output.
  2Y: Second output.
  EN34: The same for outputs 3 and 4.
  GND: Four ground leads. They also carry the heat away.
---
Each output can pull up to the motor supply or down to ground. Put a load **between** two of them and the inputs decide which way the current flows.

| A | B | Between the outputs |
|---|---|---|
| high | low | Forwards |
| low | high | Backwards |
| same | same | Nothing, and a motor brakes |

EN low lets both go, and a motor coasts.

```demo
supply: 5
part: motor_driver 1,0 right
part: LB 4,4 right 12
part: R 3,4 down 1k
part: E 5,6 right 3
part: E 6,5 left 1
trace: 0,5 2,5 2,3
trace: 5,5 3,5
trace: 5,6 5,5
trace: 6,4 6,3
trace: 6,5 6,4
trace: 6,6 6,5
trace: 0,0 1,0
trace: 0,7 7,7 7,3
trace: 3,4 3,3
trace: 4,4 3,4
trace: 0,3 1,3
trace: 0,9 8,9 8,3
trace: 5,3 4,3
trace: 4,0 4,3
trace: 5,0 4,0
trace: 9,9 9,2 4,2
pin: VCC 0,0
pin: GND 9,9
pin: IN 0,3 EN
pin: IN 0,5 A
pin: IN 0,7 B
pin: IN 0,9 MOTOR
drive: MOTOR = 12
drive: EN = 5
drive: A = 5
read: LB1.amps | Through the load, A
goal: Turn it round | E2.glow > 0.2
solve: A=0 B=5 wait=.5
caption: Click A and B. The lamp lights either way, and the two LEDs show which. MOTOR feeds the load 12 V while the logic runs on 5 V.
```

## Wiring it

VCC1 is for its own logic and VCC2 for the load. They can be the same 5 V, but then little is left for the load: a bridge drops about 2.5 V, half at each end.

Clamp diodes for a motor's coil are inside.

## What kills it

More than 0.6 A for long at each output.
