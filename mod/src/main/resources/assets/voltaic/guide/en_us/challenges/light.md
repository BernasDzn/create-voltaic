---
title: Light a lamp
group: first
order: 1
icon: incandescent_lamp
summary: A source, a lamp, and a wire each way.
tags: challenge, lamp, first, start, dynamo
see: learn/first_lamp, learn/loop, machines/lamp
---
Current only runs round a loop: out of the source's **+**, through the lamp, and back into its **−**.

```challenge
id: light
```

- A [Dynamo](item:voltaic:dynamo) on a shaft at 128 RPM makes 120 V. Under 80 RPM it makes next to nothing.
- A lamp socket is empty until you put a bulb in.
- Volts but no current? One of the two wires is missing.
- Current but hardly any light? Not enough volts for that bulb.

## ? Show me one that works

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=128
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 3 0 0
wire: dyn.+ lamp.+
wire: lamp.- dyn.-
read: dyn.volts | Dynamo
read: lamp.amps | Current
read: lamp.brightness * 100 | Brightness, %
warm: 8
caption: 128 RPM on the shaft, a 120 V bulb, two light wires.
```
