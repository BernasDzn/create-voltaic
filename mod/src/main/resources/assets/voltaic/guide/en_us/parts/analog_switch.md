---
part: ANALOG_SWITCH
summary: Four switches with no moving parts, each closed by a logic level.
tags: 4066, bilateral, gate, signal, chopper, mute, sample
leads:
  VCC: Supply, 3 to 18 V.
  GND: Ground.
  1A: One side of the first switch; the others are numbered 2 to 4.
  1B: The other side. Signals pass either way.
  1C: High closes the first switch.
---
A [relay](guide:parts/relay) for signals. While its control is high, a switch joins its two sides through about 50 Ω, and whatever is on one appears on the other, in either direction.

```demo
supply: 9
part: analog_switch 1,1 right
part: R 8,6 left 10k
part: R 7,0 right 100k
part: J 3,5 right 5
trace: 7,6 7,4
trace: 7,7 7,6
trace: 8,0 8,4 7,4
trace: 0,2 2,2 2,1
trace: 7,0 2,0 2,1
trace: 1,0 1,1
trace: 0,4 1,4
trace: 8,6 8,5
trace: 3,5 2,5 2,4
trace: 8,7 8,6
pin: VCC 1,0
pin: GND 7,7
pin: IN 0,4 SIGNAL
pin: IN 0,2 ON
pin: OUT 8,7
wave: SIGNAL sine 2 2 offset 4.5
plot: SIGNAL | Signal, V
plot: OUT1 | Out, V
span: 2
goal: Let the signal through | ON > 8
solve: ON=9 wait=.2
caption: Click ON. The wave gets through only while the control is high.
```

## Wiring it

Signals must stay **between GND and VCC**. A sound that swings both ways has to be lifted to the middle first, as this one is.

- Mute or choose between sounds.
- Bring a resistor or a capacitor in and out of a circuit with a logic signal.
- Catch a voltage: a switch and a capacitor hold it until you look.

## Good to know

A control left open is neither on nor off. Tie the ones you don't use to ground. To pick one of eight, there is the [analog selector](guide:parts/analog_mux).

## What kills it

It carries signals, not power: ten milliamps or so, and heat past 0.6 W.
