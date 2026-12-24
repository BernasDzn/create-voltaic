---
part: VFET
order: 9
summary: A power transistor that behaves like a triode valve. Made for audio.
tags: transistor, fet, audio, triode, amplifier, static induction
leads:
  G: Gate. Below the source it closes, a little at a time.
  D: Drain, to the load.
  S: Source.
see: parts/triode, parts/audio_amp
---
Most transistors pass the same current whatever voltage is across them. This one doesn't: like a [Triode](guide:parts/triode) it passes more as the drain voltage rises, and the gate, held **below** the source, holds it back. Its value is μ: how many volts on the drain one volt on the gate is worth.

```curve
supply: 60
part: F 2,2 right 10
trace: 0,2 1,2
trace: 2,1 2,0 4,0
trace: 2,3 2,4 4,4
pin: VCC 4,0
pin: GND 4,4
pin: IN 0,2
x: VCC1.drive 0..60 | Drain to source, V
y: F1.amps | Drain current, A
series: IN1 = 0, -2, -4, -6 | Gate %s
```

It is on with nothing on the gate, so [bias](term:bias) it first and give it the drain voltage after.
