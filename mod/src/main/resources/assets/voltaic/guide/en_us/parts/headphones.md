---
part: HEADPHONES
order: 6
summary: Turn a millionth of a watt into something you can hear.
tags: audio, sound, earphones, radio, crystal set
see: parts/crystal, parts/speaker, radio/receiving
---
A nanowatt is loud in them, so a crystal set can drive them with nothing but what its aerial picks up. Heard softly within about 5 blocks of the board. Like an ear, they turn a very loud station down rather than roar.

Their value is their resistance, 2 kΩ as a rule. High is good: it loads a tuned circuit less.

```demo
supply: 5
part: XD 1,0 right
part: C 4,1 down 1n
part: HP 6,1 down 2k
trace: 0,0 1,0
trace: 3,0 6,0 6,1
trace: 4,0 4,1
trace: 4,2 4,4 0,4
trace: 6,3 6,4 4,4
pin: IN 0,0
pin: GND 0,4
wave: IN1 sine 1k 500m
plot: HP1.volts | Headphones, V
speed: 0.001
span: 0.005
caption: The end of every crystal set: a detector, a small capacitor and the headphones.
```

They burn past about 0.4 W.
