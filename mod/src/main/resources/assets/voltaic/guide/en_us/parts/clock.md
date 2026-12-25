---
part: CLOCK
order: 4
summary: A steady square wave of any speed from kilohertz up. One resistor sets it.
tags: 1799, oscillator, clock, frequency, square wave, computer, phi2
see: parts/timer, parts/quartz, parts/ripple_counter
leads:
  VCC: Supply, 5 V.
  GND: Ground.
  SET: A resistor from here to ground sets the speed.
  OUT: The square wave.
---
The frequency is 200,000,000 divided by the ohms at **SET**: 20 kΩ gives 10 kHz.

```demo
supply: 5
part: clock 2,1 right
part: R 4,2 left 20k
trace: 4,2 4,1
trace: 2,0 2,1
trace: 3,2 3,1
trace: 3,4 3,2
trace: 5,0 5,1
pin: VCC 2,0
pin: GND 3,4
pin: OUT 5,0
slider: R1.value 10k..60k log = 20k | Resistor, Ω
plot: OUT1 0..5 | Output, V
speed: 0.0002
span: 0.0005
caption: Half a millisecond across. Twice the resistance, half the speed.
```

## Wiring it

Put a [potentiometer](guide:parts/pot) in series with a fixed resistor for a knob. The [Voltaic-65](guide:ready/voltaic65) has 10 kΩ and 47 kΩ, so its knob goes from 3,500 beats a second to 20,000.

> [!NOTE]
> Every beat of a clock is worked out, with all it sets off. A computer at 20 kHz takes about twice the work of one at 10.

For less than a kilohertz, use a [timer](guide:parts/timer), or divide it with a [counter](guide:parts/ripple_counter).
