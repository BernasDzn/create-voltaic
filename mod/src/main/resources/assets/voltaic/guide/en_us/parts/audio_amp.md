---
part: AUDIO_AMP
summary: A small amplifier that drives a loudspeaker straight from a few millivolts.
tags: 386, audio, speaker, sound, radio, gain, intercom
leads:
  VS: Supply, 5 to 16 V.
  GND: Ground.
  IN+: Signal in.
  IN-: The other input, usually ground.
  OUT: To the speaker, through a big capacitor. It rests at half the supply.
  GAIN1: 10 µF from here to GAIN2 makes the gain 200.
  GAIN2: The other end of that capacitor.
  BYP: 10 µF to ground keeps supply hum out.
---
Two capacitors and a loudspeaker, and there is sound: half a watt or so from 9 V. Its [gain](term:gain) is 20 as it stands, and 200 with a capacitor between its two gain leads.

```demo
supply: 9
part: audio_amp 1,2 right
part: EL 5,3 down 10u
part: S 0,5 up
part: EL 0,3 up 10u
part: EL 5,2 right 220u
part: SP 8,4 left 8
trace: 9,2 6,2
trace: 8,4 8,2
trace: 5,2 4,2
trace: 0,2 1,2
trace: 0,3 0,4
trace: 3,0 3,2
trace: 0,6 3,6 3,5
trace: 0,5 1,5
trace: 5,4 2,4 2,5
trace: 6,4 5,4
trace: 4,5 4,4
trace: 4,7 4,5
trace: 5,3 2,3 2,2
pin: VCC 3,0
pin: GND 4,7
pin: IN 0,6
pin: OUT 9,2
wave: IN1 sine 1k 10m
toggle: S1.set | Gain of 200
plot: IN1 | In, V
plot: OUT1 | Speaker, V
speed: 0.002
span: 0.004
warm: 1
caption: 10 mV at 1 kHz goes in. With the switch closed, the third capacitor joins the gain leads.
```

## Wiring it

- The output rests at **half the supply**, so the speaker goes behind a capacitor of 220 µF or more. Without it, direct current would push the cone out and cook the coil.
- The inputs are happy at ground. A [volume control](guide:parts/pot) in front of IN+ needs nothing else.
- 10 µF from VS to ground, close by, stops it from howling on a long supply wire.

## What kills it

More than 18 V, or driving a speaker of less than 4 Ω hard until it overheats.
