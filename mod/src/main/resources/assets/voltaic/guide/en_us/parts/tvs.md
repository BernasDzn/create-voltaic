---
part: TVS
summary: A clamp: does nothing until a spike comes, then holds it to its value.
tags: suppressor, clamp, surge, spike, zener, protection
---
A TVS sits across a line and stays out of the way. When the voltage passes its value, in either direction, it conducts as hard as it has to and holds the line there.

```demo
supply: 12
part: R 1,2 right 1k
part: TV 3,2 down 15
trace: 3,2 2,2
trace: 4,2 3,2
trace: 0,2 1,2
trace: 3,4 3,3
pin: IN 0,2
pin: OUT 4,2
pin: GND 3,4
wave: IN1 sine 50 40
slider: TV1.value 5..40 = 15 | Clamps at, V
plot: IN1 | Coming in, V
plot: OUT1 | Behind the TVS, V
speed: 0.04
span: 0.08
caption: 40 V peaks arrive through 1 kΩ. Whatever is above the clamp is taken off, both ways.
```

## Wiring it

From the line to ground, either way round, close to where the trouble comes in. Choose a value a little above the highest voltage the line has in normal use.

It needs something in front to take the rest of the voltage: a resistor, or the wire and source themselves.

## What kills it

It is made for spikes. Holding a steady overvoltage it sheds 1.5 W; past about 2 W it fails short within seconds, which at least protects what is behind it. For that job, put a [fuse](guide:parts/fuse) in front.
