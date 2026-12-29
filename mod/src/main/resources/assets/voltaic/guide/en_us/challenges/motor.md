---
title: Send work down a wire
group: power
order: 6
icon: dc_motor
summary: Turn a machine where no shaft reaches.
tags: challenge, motor, transmission, drive, machine
see: learn/motor, machines/dc_motor, machines/induction_motor
---
Shafts and belts go round corners badly and across rivers not at all. Two wires do both.

```challenge
id: motor
```

- A [DC Motor](item:voltaic:dc_motor) on 120 V turns at about 128 RPM. With alternating current, use an [Induction Motor](item:voltaic:induction_motor).
- Put a millstone, a press, a mixer or a fan on its shaft. A bare motor does no work, and takes hardly any current.
- What the machine takes in SU, the generator needs in watts, and some more for the losses.
- A dynamo turned by that same motor doesn't count. (It doesn't work, either.)

## ? Show me one that works

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=140
block: m dc_motor[facing=south] 5 0 0 load=0.3
block: fan create:encased_fan[facing=south] 5 0 1
wire: dyn.+ m.armature+ medium 20m
wire: dyn.- m.armature- medium 20m
slider: m.load 0..0.8 = 0.3 | Load on the shaft
read: m.rpm | Motor
read: m.amps | Current
read: dyn.volts | Dynamo
warm: 10
caption: 20 m of medium wire lie between the two.
```
