---
title: Blow a fuse
group: first
order: 5
icon: fuse
summary: One short circuit, on purpose, and nothing burns.
tags: challenge, fuse, short circuit, blow, protect, cartridge
see: wiring/fuse_box, learn/short_circuit, wiring/circuit_breaker
---
A short circuit is a wire from + to − with nothing in between. A [Fuse Box](item:voltaic:fuse_box) right behind the source makes sure that it costs a cartridge and not a line.

```challenge
id: fuse
```

1. Put the fuse box into the + wire and light a lamp through it.
2. Hold right-click on it and drag it to a small rating: 2 or 5 A.
3. Behind the fuse, join + to − with a wire, or better, with a [Knife Switch](item:voltaic:knife_switch).
4. Take the short away again **first**, then right-click the box with a [Cartridge Fuse](item:voltaic:fuse).

> [!TIP]
> Use a battery. A dynamo's own field dies on a short, its voltage collapses, and there may be too little current left to blow anything.

## ? Show me one that works

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: fuse fuse_box[face=wall,facing=south] 2 1 0 rating=5
block: sw knife_switch[facing=east] 4 0 0
block: lamp incandescent_lamp[facing=up,bulb=120v_60w] 6 0 0
wall:
wire: bat.+ fuse.line medium
wire: fuse.load lamp.+
wire: lamp.- bat.-
wire: fuse.load sw.line medium
wire: sw.load bat.- medium
toggle: sw.closed | Short circuit
read: fuse.amps | Fuse
read: fuse.blown | Blown, ?
read: lamp.brightness * 100 | Lamp, %
warm: 3
goal: Blow it | fuse.blown > 0
solve: sw.closed=1 wait=3
caption: The switch joins + to − behind the fuse.
```
