---
title: Night light
group: think
order: 13
icon: photocell
summary: Off by day, on by night, and nobody throws a switch.
tags: challenge, night, dark, daylight, sensor, photocell, automatic, street lamp
see: builds/sensor_boards, parts/photocell, parts/npn
---
A [Photocell](guide:parts/photocell) has a high resistance in the dark and a low one in the light. With a resistor above it, that becomes a voltage, and a transistor can act on it.

```challenge
id: dusk
```

- Show it the light first, then the dark, and don't touch its knobs in between. Wait for dusk, or put a roof over it: it wants a quarter of the light or less.
- Keep its own lamp a few blocks off. A sensor that sees its lamp puts it out again, and on again.
- To switch a street lamp, let the board drive a [Relay](item:voltaic:relay), or a [Redstone Relay](guide:parts/redstone_relay) on the board.
- The **Daylight Switch** among the drafting table's saved layouts has a knob for how dark is dark.

## ? Show me one that works

```demo
supply: 12
light: 300
part: R 2,0 down 100k
part: LD 2,5 down 20k
part: R 6,0 down 1k
part: E 6,2 down 2
part: Q 6,5 right 100
trace: 0,0 2,0 6,0
trace: 2,1 2,5 5,5
trace: 2,6 2,8
trace: 6,1 6,2
trace: 6,3 6,4
trace: 6,6 6,8 2,8 0,8
pin: VCC 0,0
pin: GND 0,8
slider: light 0.1..10k log = 300 | Light, lux
read: E1.amps | LED, A
read: LD1.volts | At the base, V
goal: Make it night | E1.amps > 0.005 and light < 5
solve: light=1 wait=15
caption: In the light the photocell pulls the base down, and the transistor stays off.
```
