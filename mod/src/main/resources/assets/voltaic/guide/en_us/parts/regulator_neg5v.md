---
part: REGULATOR_NEG5V
summary: Makes -5 V from a more negative supply.
tags: 7905, regulator, negative, supply, split, op-amp
leads:
  GND: Ground. Mind: not in the middle on this one.
  IN: -7 to -35 V in. The middle lead.
  OUT: -5 V.
---
For the lower half of a split supply: op-amps that swing either side of ground, and the [analog selector](guide:parts/analog_mux)'s VEE.

```demo
supply: 9
part: regulator_neg5v 2,5 up
part: EL 4,4 up 10u
part: R 3,3 down 50
trace: 3,5 2,5
trace: 3,4 3,5
trace: 4,4 3,4
trace: 0,4 2,4
trace: 3,3 2,3
trace: 4,3 3,3
trace: 5,3 4,3
pin: IN 0,4
pin: OUT 5,3
pin: GND 3,5
drive: IN1 = -9
slider: IN1 -30..0 = -9 | Input, V
slider: R1.value 10..1k log = 50 | Load, Ω
read: OUT1 | Output, V
read: U79051.glow * 100 | Chip, °C
goal: Find where it lets go | IN1 < -3 and OUT1 > -4.5
solve: IN1=-5 wait=.5
caption: Everything is upside down. The input has to be the more negative side.
```

## Wiring it

> [!WARNING]
> Its leads are **not** in the same order as the positive ones. Here the middle lead is the input.

A second [transformer](guide:parts/transformer) and [bridge](guide:parts/bridge) make the negative supply: ground the bridge's + instead of its -. An [electrolytic](guide:parts/electrolytic) on this side has its + on ground.
