---
part: OPAMP_SINGLE
summary: The classic op-amp, for a split supply, with leads to trim its offset.
tags: 741, operational amplifier, gain, analog, split supply
leads:
  V+: Positive supply, up to 22 V above ground.
  V-: Negative supply, as far below.
  IN+: Pushes OUT up as it rises.
  IN-: Pushes OUT down as it rises. Feedback comes back here.
  OUT: Output, about 25 mA at most.
  NUL1: Offset trim: a 10 kΩ potentiometer between NUL1 and NUL2, its wiper on V-.
  NUL2: The other end of the trim.
  NC: Not connected.
---
It amplifies the difference between its inputs some hundred thousand times. Feed part of the output back to **IN-** and it settles where the two inputs are equal, so the resistors alone decide the [gain](term:gain).

```demo
supply: 12
part: opamp_single 1,0 right
part: R 5,3 down 10k
part: R 5,1 down 40k
trace: 5,2 2,2 2,3
trace: 5,3 5,2
trace: 0,3 0,4 3,4 3,3
trace: 0,5 4,5 4,3
trace: 5,1 3,1 3,0
trace: 7,1 5,1
trace: 5,5 5,4
trace: 0,0 0,1 2,1 2,0
pin: VCC 0,0
pin: GND 5,5
pin: IN 0,3
pin: IN 0,5 MINUS
pin: OUT 7,1
drive: IN1 = 0.5
drive: MINUS = -12
slider: IN1 -2..2 = 0.5 | Input, V
slider: R2.value 10k..100k log = 40k | R2, Ω
read: OUT1 | Output, V
goal: Make a gain of 3 | R2.value > 19k and R2.value < 21k
solve: R2.value=20k wait=.1
caption: Gain is 1 + R2 / R1, with 10 kΩ for R1. The output stops about a volt short of the supplies, at +12 V and -12 V.
```

## Wiring it

It is made for **two supplies**, one above and one below ground, and its output can't reach within a volt or so of either. On one supply, use the [358](guide:parts/opamp) or the [324](guide:parts/opamp_quad), which work down to ground.

> [!TIP]
> An op-amp with no feedback is a comparator, and a slow one. Use a real [comparator](guide:parts/comparator_dual).

## Good to know

Its output moves half a volt a microsecond at best. For anything faster take the [072](guide:parts/opamp_jfet).
