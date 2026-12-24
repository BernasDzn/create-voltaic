---
title: Turn something
group: more
order: 4
icon: dc_motor
summary: Electricity in, shaft out, somewhere far from the water wheel.
tags: motor, transmission, distance, stress
see: machines/dc_motor, principles/motors, principles/lines
---
A [DC Motor](item:voltaic:dc_motor) is a dynamo the other way round. Feed it 120 V and its shaft turns at about 128 RPM, wherever you put it.

```rig
block: src creative_dc_source[face=floor,facing=south] 0 0 0 voltage=120
block: am ammeter[face=wall,facing=south] 2 1 0
block: m dc_motor[facing=south] 4 0 0 load=0
block: cog create:cogwheel[axis=z] 4 0 1
wall:
wire: src.+ am.line medium
wire: am.load m.armature+ medium
wire: src.- m.armature- medium
spin: cog = m.rpm
slider: m.load 0..1.2 = 0 | Load on the shaft
read: m.rpm | Speed
read: am.reading | Current, A
warm: 4
goal: Give it its full load | am.reading > 20
solve: m.load=1 wait=5
caption: The harder the shaft works, the more current it takes. The speed hardly changes.
```

It takes what it needs. Nothing on the shaft, a few amps. A mill on the shaft, twenty or more.

> [!NOTE]
> At the instant you switch on, the motor stands still and takes a great gulp of current. A fuse that is only just large enough will blow then. Go one size up, or let it start unloaded.

## How far?

Every metre of wire takes a little of the push. Within a few dozen blocks, a thicker wire is all you need. Across the map, use [2400 V AC](guide:principles/lines).
