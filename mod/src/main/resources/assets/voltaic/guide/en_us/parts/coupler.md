---
part: COUPLER
order: 3
summary: Two coils, one turning inside the other. The knob sets how much one feels of the other.
tags: transformer, reaction, regeneration, feedback, tickler, variocoupler
leads:
  1: First coil.
  2: First coil's other end.
  3: Second coil.
  4: Second coil's other end. Swap 3 and 4 to turn the feedback round.
see: parts/coil, parts/triode, radio/receiving
---
Its value is the inductance of each coil. The knob goes from 2 % to 90 % coupling.

In a valve set it is the **reaction**: a little of what the valve gives out is fed back in, in step, and amplified again. Just before it feeds itself, the set is at its most sensitive. Beyond, it oscillates, and is a transmitter.

```demo
layout: radio/valve_morse_transmitter
warm: 8
slider: CP1.set 0..1 = 0.02 | Reaction
toggle: KY1 | Hold the key
read: VC1.carrier | Carrier on the tuned circuit, V
read: aerial.amps | In the aerial, A
read: carrier | Frequency
goal: Make it oscillate | VC1.carrier > 10
solve: KY1=1 CP1.set=0.3 wait=1
caption: The same circuit is a receiver and a transmitter. Hold the key and turn up the reaction.
```
