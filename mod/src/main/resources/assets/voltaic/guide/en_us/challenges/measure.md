---
title: Read it yourself
group: first
order: 4
icon: multimeter
summary: Volts across a lamp, and the few that a wire takes.
tags: challenge, multimeter, meter, leads, probe, volts, voltage drop
see: instruments/multimeter, learn/measure, principles/lines
---
A voltage is always **between two points**. The [Multimeter](item:voltaic:multimeter) has a lead for each: right-click a post with it for the black lead, then another for the red one.

```challenge
id: measure
```

- With black on **−** and red on **+** it reads positive. Swapped, the same with a minus.
- For the second one, clip a lead on **each end of the same wire**, say the dynamo's + and the lamp's +. You would expect nothing. A real wire has a little resistance, and takes a little of the push.
- At least 0.2 A has to run in that wire. A 60 W lamp takes 0.5 A.
- Keep the meter in your hand while you read it.

## ? Show me one that works

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 4 0 0
wire: bat.+ lamp.+ light 40m
wire: lamp.- bat.- light 40m
labels:
read: lamp.volts | Across the lamp
read: lamp.amps | In the wires
read: (bat.volts - lamp.volts) / 2 | Along one wire
warm: 2
caption: With 40 m of light wire each way, every one of them keeps about half a volt.
```
