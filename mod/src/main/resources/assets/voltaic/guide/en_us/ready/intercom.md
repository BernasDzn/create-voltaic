---
title: Gatehouse with an intercom
group: door
order: 3
icon: horn_speaker
summary: Call from outside, talk through the wall, and let the caller in from inside.
tags: intercom, doorbell, door, speaker, microphone, talk, gate, sound, amplifier
see: parts/microphone, parts/audio_amp, parts/speaker
---
```machine
file: intercom
```

1. The lever is inside. Down, and the lamp under it lights.
2. Outside, **CALL** sounds the buzzer inside and lights its lamp.
3. Talk at one side, if you have [Simple Voice Chat](guide:parts/microphone#your-own-voice), or make any other sound there, and it comes out of the other side's speaker. **VOL** sets how loud.
4. Inside, **OPEN** lets the caller in: the door stands open for some five seconds.

## Inside

| Board | Does |
|---|---|
| Station, one a side | a [carbon microphone](guide:parts/microphone), a [JFET op-amp](guide:parts/opamp_jfet) that makes ten times more of it, and an [audio amplifier](guide:parts/audio_amp) with the speaker |
| Gate, lodge | the keys, the buzzer, and a [Darlington](guide:parts/darlington) that a capacitor holds on while the door is open |

What travels between the sides is the sound itself, 8,000 times a second, and not a message that there was one.

The microphone's supply goes through 330 ohms and a big capacitor. Without them the loudspeaker's current shakes the supply, the microphone hears that, and the thing howls.
