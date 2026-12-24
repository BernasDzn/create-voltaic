---
item: creative_function_generator
block: creative_function_generator[face=floor,facing=south]
group: source
order: 4
summary: Sine, square, triangle, saw and pulse, from 10 mHz to 20 kHz.
tags: signal generator, waveform, square, clock, pulse
see: instruments/oscilloscope, principles/ac
terminals:
  +: The output, behind the impedance you set.
  -: The return.
---
Set the amplitude (peak), offset, duty, phase and output [impedance](term:impedance). The impedance starts at 50 Ω, as on a real one, so a 50 Ω load halves the amplitude.

```rig
block: gen creative_function_generator[face=floor,facing=south] 0 0 0 wave=0 frequency=50 amplitude=10 impedance=50
block: load creative_electronic_load[face=floor,facing=south] 2 0 0 mode=0 resistance=1000
wire: gen.+ load.+ light
wire: gen.- load.- light
tick: 0.0005
slider: gen.wave 0..4 = 0 | Shape
slider: gen.amplitude 0..20 = 10 | Amplitude, V
slider: gen.offset -10..10 = 0 | Offset, V
slider: gen.duty 0.05..0.95 = 0.5 | Duty
slider: load.resistance 10..1000 log = 1000 | Load, Ω
plot: load.v | At the load, V
speed: 0.02
span: 0.08
caption: Slowed down fifty times. Shape 0 is a sine, then square, triangle, saw and pulse.
```

**A computer's clock:** square, 2 Hz, amplitude 2.5 V, offset 2.5 V swings from 0 to 5 V.

**A blinking lamp:** pulse, 1 Hz, 120 V, impedance 10 mΩ.
