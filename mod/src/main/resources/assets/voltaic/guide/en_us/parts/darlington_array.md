---
part: DARLINGTON_ARRAY
summary: Seven switches for lamps, relays and steppers, worked straight from logic.
tags: 2003, uln2003, driver, relay, stepper, solenoid, lamp, inductive
leads:
  1B: First input: 5 V logic, no resistor needed. 2B to 7B are the others.
  1C: First output, opposite its input. Pulls to ground.
  COM: To the loads' supply, for the clamp diodes.
  GND: Ground.
---
A logic chip gives a few milliamps. A relay wants fifty. Each of these seven takes the one and switches the other: a high input pulls its output, on the far side of the chip, down to ground.

```demo
supply: 12
part: darlington_array 1,3 right
part: LB 0,0 down 12
part: LB 2,0 down 12
part: LB 4,0 down 12
trace: 2,2 2,3
trace: 0,5 0,6 1,6
trace: 0,7 2,7 2,6
trace: 4,2 3,2 3,3
trace: 0,2 0,3 1,3
trace: 8,0 8,3
trace: 4,0 8,0
trace: 2,0 4,0
trace: 0,0 2,0
trace: 8,8 8,6
trace: 0,8 3,8 3,6
pin: IN 0,5
pin: IN 0,7
pin: IN 0,8
pin: VCC 8,0
pin: GND 8,8
read: LB1.amps | First lamp, A
goal: Light all three | LB1.glow > 0.5 and LB2.glow > 0.5 and LB3.glow > 0.5
solve: IN1=5 IN2=5 IN3=5 wait=1
caption: Click the inputs. The lamps hang between 12 V and the outputs.
```

## Wiring it

Load from its supply to the output, up to 0.5 A each. The outputs only pull **down**; they give nothing.

**COM goes to the loads' supply.** When a relay's coil is switched off, its current has to go somewhere, and a diode from each output to COM takes it. Leave COM open and the kick lands on the transistor.

## What kills it

Heat, with several outputs at full current: each drops about a volt. Outputs can be joined, with their inputs, to share a big load.
