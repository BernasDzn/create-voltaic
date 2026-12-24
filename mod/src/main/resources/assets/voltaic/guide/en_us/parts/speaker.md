---
part: SPEAKER
order: 10
summary: A small loudspeaker, heard about 25 blocks around.
tags: sound, audio, loudspeaker, music
see: parts/audio_amp, parts/headphones, radio/horn_speaker
---
It plays the current that runs through it. Its value is the coil's resistance: 8 Ω is usual. It is rated 2 W, and a fifth of a watt is already loud.

```demo
supply: 9
part: R 1,0 right 100
part: SP 3,1 down 8
trace: 0,0 1,0
trace: 2,0 3,0 3,1
trace: 3,3 3,4 0,4
pin: IN 0,0
pin: GND 0,4
wave: IN1 sine 440 4
plot: SP1.amps | Current, A
speed: 0.002
span: 0.01
read: SP1.volts | Speaker, V
caption: 440 Hz, the A an orchestra tunes to.
```

A logic output or a single small transistor can't drive 8 Ω. Use an [Audio Amplifier](guide:parts/audio_amp), and a capacitor [in series](term:series) if the amplifier rests at half the supply: steady current only heats the coil.
