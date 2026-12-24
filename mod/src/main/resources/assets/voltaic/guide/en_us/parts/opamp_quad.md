---
part: OPAMP_QUAD
summary: Four op-amps that run on one supply and work right down to ground.
tags: 324, operational amplifier, single supply, sensor, preamp
leads:
  VCC: Supply, 3 to 32 V.
  GND: Ground, or a negative supply.
  1IN+: First amplifier's + input. The others are numbered 2 to 4.
  1IN-: First amplifier's - input.
  1OUT: First amplifier's output: from ground to about 1.5 V below VCC.
---
Four of the amplifiers in a [358](guide:parts/opamp). Their inputs accept ground itself, so one battery is enough for sensors that start at zero.

A signal that swings **both** ways needs a middle to swing round. One of the four can make it.

```demo
supply: 9
part: opamp_quad 1,1 right
part: R 4,5 right 100k
part: R 5,7 right 100k
part: EL 1,7 left 10u
part: R 3,7 up 10k
part: R 2,6 left 100k
part: J 3,5 left 3
part: J 8,0 down 5
trace: 3,7 1,7
trace: 6,4 6,3 3,3 3,4
trace: 7,4 6,4
trace: 9,4 7,4
trace: 1,6 1,4
trace: 9,2 1,2 1,4
trace: 0,8 0,7
trace: 4,5 4,4
trace: 0,0 0,5
trace: 3,5 4,5
trace: 5,5 5,4
trace: 5,7 5,5
trace: 8,8 8,5
trace: 8,0 4,0 4,1
trace: 6,7 8,7
trace: 2,6 2,4
trace: 3,6 2,6
pin: VCC 0,0
pin: GND 8,8
pin: IN 0,8
pin: OUT 9,2
pin: OUT 9,4 HALF
wave: IN1 sine 100 0.2
slider: R4.value 10k..220k log = 100k | Feedback, Ω
plot: IN1 | In, V
plot: OUT1 | Out, V
plot: HALF | Middle, V
speed: 0.02
span: 0.04
warm: 1
caption: The second amplifier copies a divider's 4.5 V for the first to swing round. The gain is R4 over R3, and it comes out upside down.
```

## Wiring it

An amplifier you don't use should not be left to wander: join its output to its - input and its + input to ground.

## Good to know

- The output falls to within a few millivolts of ground, but stops 1.5 V short of VCC.
- It gives about 40 mA and is slow, half a volt a microsecond.
