---
part: SEARCH_COIL
order: 5
summary: A coil that feels iron near the board. The heart of a metal detector.
tags: metal detector, iron, inductance, sensor, coil
see: builds/sensor_boards, principles/resonance
---
Its inductance rises near iron and falls near copper and gold. An iron block right beside it is worth about 2.5 %, and it feels nothing past three blocks.

That is a small change, so nobody measures it directly. Put the coil in an oscillator and it shifts the frequency; compare that with a second oscillator, or let it pull a tuned circuit off its peak.

```demo
supply: 5
part: R 1,0 right 47k
part: C 3,1 down 100n
part: SC 5,1 down 10m
trace: 0,0 1,0
trace: 2,0 7,0
trace: 3,0 3,1
trace: 5,0 5,1
trace: 3,2 3,4 0,4
trace: 5,2 5,4 3,4
pin: IN 0,0
pin: GND 0,4
pin: OUT 7,0
wave: IN1 sine 5033 2
slider: iron 0..1 = 0 | Iron near the coil
plot: OUT1 | Across the coil, V
speed: 0.0005
span: 0.002
warm: 0.02
caption: A coil and a capacitor tuned to the signal. Bring iron near and they are no longer in tune.
```

The ready-made **Metal Detector** in the Load list, group *sensors*, does it properly.
