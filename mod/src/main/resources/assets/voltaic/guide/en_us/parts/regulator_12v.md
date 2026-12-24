---
part: REGULATOR_12V
summary: Turns 14 to 35 V into a steady 12 V.
tags: 7812, regulator, supply, voltage, linear, 12 volts
leads:
  IN: 14 to 35 V in.
  GND: Ground.
  OUT: 12 V.
---
The [5 V regulator](guide:parts/regulator_5v)'s bigger brother, for relays, lamps and op-amps on a 24 V line.

```demo
supply: 15
part: regulator_12v 1,2 right
part: EL 3,3 left 10u
part: R 3,4 left 120
trace: 3,3 3,2
trace: 3,4 3,3
trace: 5,4 3,4
trace: 2,3 2,2
trace: 2,4 2,3
trace: 2,5 2,4
trace: 0,2 1,2
pin: IN 0,2
pin: OUT 5,4
pin: GND 2,5
drive: IN1 = 18
slider: IN1 0..35 = 18 | Input, V
slider: R1.value 10..1k log = 120 | Load, Ω
read: OUT1 | Output, V
read: U78121.glow * 100 | Chip, °C
goal: Bring the input so low that it lets go of 12 V | IN1 > 8 and OUT1 < 11.5
solve: IN1=12 wait=.5
caption: Below 14 V in, the output sinks along with the input.
```

## Wiring it

As the 5 V one: 10 µF to ground at each side, ground in the middle. It needs 2 V of headroom, so a 12 V battery is **not** enough to make 12 V.

It warms by 15 °C for each watt, and 24 V in at 0.5 A is 6 W: it will cut back.
