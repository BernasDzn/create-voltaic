---
title: Put a switch on it
group: first
order: 2
icon: knife_switch
summary: Break the loop, and close it again.
tags: challenge, switch, knife switch, off
see: wiring/knife_switch, learn/loop
---
A [Knife Switch](item:voltaic:knife_switch) goes **into** one of the lamp's two wires. Open, it leaves a gap, and nothing runs anywhere in that loop.

```challenge
id: switch
```

- Cut one wire to the lamp, and join both ends to the switch: **line** on the one side, **load** on the other.
- Right-click the switch to throw it.
- The lamp stays lit with the switch open? Then it still has another way round the switch.
- All of the supply's volts now stand across the open blades. The step shows them.

> [!WARNING]
> Across + and −, beside the lamp, a switch is a short circuit.

## ? Show me one that works

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=128
block: sw knife_switch[facing=east] 2 0 0
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 4 0 0
wire: dyn.+ sw.line
wire: sw.load lamp.+
wire: lamp.- dyn.-
toggle: sw.closed | Knife switch
read: lamp.amps | Lamp
read: sw.volts | Across the switch
warm: 8
goal: Light it | lamp.brightness > 0.8
solve: sw.closed=1 wait=3
caption: The switch sits in the + wire.
```
