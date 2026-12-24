---
item: synchroscope
block: synchroscope[face=wall,facing=south]
group: panel
order: 5
summary: Shows how far apart two AC lines are, and which one is fast.
tags: synchronise, parallel, alternator, phase, sync
see: builds/synchronising, power/alternator
terminals:
  running+: The running line. The right pair.
  running-: The running line's other wire.
  incoming+: The incoming machine. The left pair.
  incoming-: The incoming machine's other wire.
---
The needle points at the angle between the two voltages. Straight up and still: they are in step. Turning clockwise: the incoming one is fast.

Wire it across the open breaker that will join them. Its comparator peaks at 15 when they are in phase, so comparator into breaker is an **automatic synchroniser**.

```rig
block: a creative_ac_source[face=floor,facing=south] 4 0 0 voltage_rms=240 frequency=50
block: b creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=240 frequency=50.1
block: s synchroscope[face=wall,facing=south] 2 1 0
wall:
wire: a.+ s.running+ light
wire: a.- s.running- light
wire: b.+ s.incoming+ light
wire: b.- s.incoming- light
slider: b.frequency 49.5..50.5 = 50.1 | Incoming frequency, Hz
read: s.angle | Angle
read: s.slip_hz | Difference
caption: Bring the difference to nothing and the needle stands still, wherever it happens to be.
```
