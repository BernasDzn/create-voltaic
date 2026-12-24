---
part: CRYSTAL
order: 4
summary: A lump of galena and a thin wire. Turns a radio wave into sound, without any supply.
tags: detector, diode, galena, cat's whisker, rectifier, crystal set
leads:
  A: To the tuned circuit.
  K: To the headphones.
see: parts/headphones, parts/schottky, radio/receiving
---
A radio wave swings up and down a million times a second, equally far both ways, so on average the headphones would feel nothing. The crystal lets one half through better than the other. What is left goes up and down with the strength of the wave, and that is the sound.

It does this at a few millivolts, where an ordinary diode is still shut.

```demo
layout: radio/crystal_set
station: 610k 60m tone 440
slider: VC1.set 0..1 = 0.6 | Tuning
read: VC1.carrier | Carrier on the tuned circuit, V
plot: HP1.volts | Headphones, V
speed: 0.01
span: 0.01
goal: Tune in the station | VC1.carrier > 0.15
solve: VC1.set=0.22 wait=0.05
solve: VC1.set=0.22 wait=0.0105
solve: VC1.set=0.22 wait=0.0105
solve: VC1.set=0.22 wait=0.0105
solve: VC1.set=0.22 wait=0.0105
caption: The Crystal Set from the drafting table's ready-made layouts, with a station sending a tone at 610 kHz. Everything you hear comes out of the aerial.
```
