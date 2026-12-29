---
title: Alternating current
group: ac
order: 1
icon: alternator
summary: It swings to and fro fifty times a second. What the numbers mean when nothing stands still.
tags: ac, alternating, hertz, frequency, rms, peak, phase, sine, three phase
see: power/alternator, principles/power_factor, instruments/oscilloscope
---
A shaft that turns moves a coil round past a magnet, first one way, then the other. So the voltage swings to and fro. An [Alternator](item:voltaic:alternator) at 128 RPM swings 50 times a second: 50 **hertz**.

```demo
supply: 5
part: R 5,1 down 1k
trace: 0,1 5,1
trace: 5,2 5,3 0,3
pin: IN 0,1
pin: GND 0,3
wave: IN1 sine 50 340
slider: IN1.frequency 10..100 = 50 | Frequency, Hz
slider: IN1.amplitude 50..400 = 340 | Peak, V
plot: IN1 | Voltage, V
read: IN1.amplitude / 1.414 | Called, V
speed: 0.02
span: 0.06
caption: 50 Hz, slowed down fifty times. This is what "240 V" looks like.
```

- **"240 V AC"** swings to 340 V either way. The 240 is the steady voltage that would heat a wire just as much: its **RMS**. Meters show that, and all numbers in this guide mean it.
- What doesn't care which way current flows (lamps, heaters) runs on either. A [DC motor](item:voltaic:dc_motor) on AC only hums and heats.
- **Phase** is where in its swing something is. Two machines joined together must swing together: the same speed and the same moment. See [Two alternators on one line](guide:builds/synchronising).

## Three phases

Three coils round the same rotor swing one after another, a third of a turn apart. Taken together their push never dies down, and it runs round in a circle. The rotor of a [Three-Phase Motor](item:voltaic:three_phase_motor) is dragged along by that circle, and a [Motor Drive](item:voltaic:motor_drive) makes the three waves for it, on three wires. A fourth isn't needed: at every moment the three currents add up to nothing.

An [Induction Motor](item:voltaic:induction_motor) has only one phase, on two wires. A capacitor in its foot makes a second one that runs ahead of the first, which is enough for a field that goes round.
