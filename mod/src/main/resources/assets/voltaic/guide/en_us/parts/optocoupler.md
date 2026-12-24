---
part: OPTOCOUPLER
summary: An LED shining on a transistor across a gap: a signal gets through, no current does.
tags: isolation, opto, photocoupler, ground loop, high voltage, interface
leads:
  A: LED anode.
  K: LED cathode.
  C: Transistor collector.
  E: Transistor emitter.
---
Light the LED on one side and the transistor on the other conducts. Nothing else joins them, so the two sides can sit hundreds of volts apart, or on [grounds](term:ground) that must not meet.

Its value is how much current comes out for each milliamp in: at 100 % they are the same.

```demo
supply: 5
part: R 1,5 right 330
part: OC 3,2 right 100
part: R 4,1 left 330
part: E 2,1 down 3
trace: 3,5 2,5
trace: 2,2 3,2
trace: 4,0 4,1
trace: 0,5 1,5
trace: 2,1 3,1
trace: 5,5 4,5
trace: 4,2 4,5
pin: VCC 4,0
pin: GND 5,5
pin: IN 0,5
slider: OC1.value 20..600 = 100 | Transfer ratio, %
read: OC1.glow * 20m | LED current, A
read: E1.amps | Out, A
caption: Click IN1. The green LED lights through the coupler, not through a wire.
```

## Wiring it

Treat the LED side as an LED: 5 to 10 mA through a resistor. The other side is a switch to ground: load or pull-up on C, E on ground. Give each side a ground of its own when the point is to keep them apart.

## What kills it

About 60 mA through its LED, or 0.3 W in all. Its transistor is a small one: let it switch a [Darlington](guide:parts/darlington) or a [triac](guide:parts/triac), not a motor.
