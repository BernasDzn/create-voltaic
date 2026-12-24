---
part: FERRITE
summary: A bead that lets direct current through and turns radio frequency into heat.
tags: bead, choke, noise, rf, interference, filter
---
To direct current and to anything slow, a ferrite bead is a piece of wire. To radio frequency it is a resistor, and what it takes from the signal it warms away. That makes it the easy cure for a supply that carries hiss from one half of a board into the other.

Its value is its [impedance](term:impedance) at 100 MHz. Lower down it is less, in step with the frequency.

```demo
supply: 5
part: FB 1,3 right 600
part: R 3,3 down 50
trace: 0,3 1,3
trace: 4,4 3,4
trace: 3,3 2,3
trace: 4,3 3,3
pin: IN 0,3
pin: OUT 4,3
pin: GND 4,4
wave: IN1 sine 10M 1 behind 50
slider: FB1.value 10..5k log = 600 | Bead at 100 MHz, Ω
plot: IN1 | In, V
plot: OUT1 | Out, V
speed: 3e-8
span: 4e-7
caption: Ten million cycles a second into 50 Ω. A bigger bead leaves less of it. Time runs slowed down thirty million times.
```

## Wiring it

In series with the supply of whatever is noisy, or whatever is easily disturbed, with a [capacitor](guide:parts/capacitor) to ground on the quiet side. Either way round.

## Good to know

A bead does nothing for hum or for a slow ripple. For those use a real [inductor](guide:parts/inductor), or an [electrolytic](guide:parts/electrolytic).
