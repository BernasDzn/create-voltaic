---
part: MICROPHONE
order: 4
summary: Carbon grains that squeeze with the sound. It hears the game.
tags: sound, audio, sensor, carbon, voice
see: parts/opamp, parts/speaker, builds/sensor_boards
---
Sound presses the grains together and their resistance follows the wave. Its value is the resistance at rest. It hears the game's own sounds within about 16 blocks, at their pitch, louder when they are closer.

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
