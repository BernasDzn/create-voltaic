---
part: MICROPHONE
order: 4
summary: Carbon grains that squeeze with the sound. It hears what the world sounds like, and with a voice chat mod it hears you.
tags: sound, audio, record, footsteps, jukebox, rain, sensor, carbon, voice, talk, simple voice chat
see: ready/recorder, parts/opamp, parts/speaker, builds/sensor_boards
---
Sound presses the grains together and their resistance follows the wave. Its value is the resistance at rest.

1. Feed it a few milliamps through a resistor from the supply.
2. Take the signal off through a [capacitor](guide:parts/capacitor), which leaves the steady part behind.
3. Amplify it: an [op-amp](guide:parts/opamp) or a transistor.

```demo
supply: 5
part: R 3,0 down 470
part: MI 3,3 down
part: C 4,2 right 1u
part: R 6,3 down 100k
trace: 0,0 3,0
trace: 3,1 3,3
trace: 3,2 4,2
trace: 5,2 7,2
trace: 6,2 6,3
trace: 3,4 3,6 0,6
trace: 6,4 6,6 3,6
pin: VCC 0,0
pin: GND 0,6
pin: OUT 7,2 AUDIO
read: MI1.volts | Across it, V
caption: The usual circuit. It is quiet here: lay the board beside a note block to hear it work.
```

It sheds half a watt. Over a watt it burns.

## What it hears

The real sound, as you would hear it standing there: footsteps, creatures, doors, note blocks, a jukebox, rain on the ground around it, thunder, and the loudspeakers of other boards. Closer is louder. Most things carry 16 blocks, a jukebox 64.

It doesn't hear background music, menus, or the speaker on its own board.

You can be far away: your game listens for it as long as the world around it is loaded, whatever your volume sliders say. With nobody in its dimension there is no game to listen, and it hears plain tones instead.

## Your own voice

With the **Simple Voice Chat** mod installed, every microphone also hears the players who talk near it, you too when you play alone. What it hears is the real sound, so the circuit behind it can amplify it, filter it, record it or send it by radio. A voice reaches 24 blocks, a whisper less. While somebody speaks, the microphone turns everything else down to a fifth; when they stop, it all comes back.

Nothing needs setting up. In multiplayer the server needs that mod as well. Muted, you aren't heard.

Try it with the [voice recorder](guide:ready/recorder) or the [intercom](guide:ready/intercom). Talk to somebody far away over the [voice radio](guide:ready/voiceradio).
