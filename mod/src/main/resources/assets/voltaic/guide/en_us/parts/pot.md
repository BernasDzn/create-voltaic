---
part: POT
order: 3
summary: A knob. A resistor with a sliding tap.
tags: potentiometer, knob, volume, dial, trimmer, variable
leads:
  1: One end of the track.
  W: The wiper. It slides from lead 1 to lead 2 as you turn.
  2: The other end.
see: parts/resistor
---
Wire its ends across a supply and the wiper gives any voltage in between. Use the wiper and one end alone and it is an adjustable resistor.

**Hold right-click on it and drag**, on the placed board, to turn it. The slider shows the resistance up to the wiper.

```demo
supply: 5
part: T 3,1 down 10k
trace: 0,0 3,0 3,1
trace: 3,2 5,2
trace: 3,3 3,4 0,4
pin: VCC 0,0
pin: GND 0,4
pin: OUT 5,2
slider: T1.set 0..1 = 0.5 | Knob
read: OUT1 | Output, V
goal: Set the output to 1 V | OUT1 > 0.9 and OUT1 < 1.1
solve: T1.set=0.2 wait=0.2
solve: T1.set=0.8 wait=0.2
caption: Drag it to turn it.
```

What you load the wiper with pulls the voltage down. Keep the load ten times the potentiometer's own resistance, or put an [op-amp](guide:parts/opamp) follower behind it.
