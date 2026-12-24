---
title: Feedback
group: signals
order: 2
icon: op_amp
summary: Let a machine see what it does. The other way round, let it egg itself on.
tags: control, regulator, loop, oscillator, hysteresis, stable, governor
see: parts/opamp, power/voltage_regulator, builds/sensor_boards
---
**Against itself (negative).** Measure the result, compare it with what you wanted, push the difference back. It corrects whatever goes wrong, even things you never thought of.

- A [Voltage Regulator](item:voltaic:voltage_regulator) looks at a dynamo's voltage and squeezes its field.
- An [op-amp](guide:parts/opamp) looks at a tenth of its own output, and so amplifies exactly ten times.
- A governor looks at a shaft, and brakes it.

Two things can spoil it. Too little push, and it settles near what you wanted but not on it. Too much delay, and it is always correcting what was wrong a moment ago: it swings to and fro, or **hunts**.

**With itself (positive).** Give back the result in step and it grows until something stops it.

- A little: the output sticks to where it is, and a slow or noisy input no longer makes it chatter. That is a [Schmitt trigger](guide:parts/hex_schmitt).
- More: it swings by itself. That is an oscillator, and a radio's [reaction knob](guide:parts/coupler) turned up too far.
- A dynamo starts that way: a little magnetism makes a little voltage, that makes more field, and so on until the iron is full.

```demo
supply: 5
part: hex_schmitt 3,2 right
part: R 5,7 right 47k
part: C 3,7 down 10u
trace: 3,2 3,1 2,1
trace: 1,9 3,9 3,8
trace: 3,8 9,8 9,5
trace: 3,5 3,7
trace: 3,7 5,7
trace: 8,7 6,7
trace: 6,7 6,6 4,6 4,5
pin: VCC 2,1
pin: GND 1,9
pin: OUT 8,7
plot: C1.volts | Capacitor, V
plot: OUT1 | Output, V
slider: R1.value 10k..470k log = 47k | Resistor, Ω
span: 3
caption: Both kinds at once. The gate eggs itself over the edge each time, and the resistor always pulls the capacitor back the other way.
```
