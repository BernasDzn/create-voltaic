---
title: Two lamps, one out
group: first
order: 3
icon: lamp_bulb_120v_60w
summary: A house where one dead bulb leaves the rest alight.
tags: challenge, parallel, series, two lamps
see: learn/series_parallel, learn/volts_amps
---
There are two ways to join two lamps to one source. In one of them each lamp has a loop of its own, and one going out is nothing to the other.

```challenge
id: both
```

- One after the other, in the same loop, they share the volts: both dim, and out together.
- Side by side, each gets all of the volts.
- Put one out however you like: a switch, a cut wire, or take its bulb.
- Two 60 W lamps want 120 W. One water wheel on a dynamo has about 180.

## ? Show me one that works

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=128
block: a incandescent_lamp[facing=up,bulb=120v_60w] 3 0 0
block: sw knife_switch[facing=east] 5 0 0
block: b incandescent_lamp[facing=up,bulb=120v_60w] 7 0 0
wire: dyn.+ a.+
wire: dyn.- a.-
wire: a.+ sw.line
wire: sw.load b.+
wire: b.- a.-
toggle: sw.closed | Second lamp
read: a.brightness * 100 | First, %
read: b.brightness * 100 | Second, %
warm: 8
goal: Light both | a.brightness > 0.8 and b.brightness > 0.8
solve: sw.closed=1 wait=3
caption: The second lamp's wires begin at the first one's posts. The first never notices its switch.
```
