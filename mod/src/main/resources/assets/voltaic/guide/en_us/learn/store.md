---
title: When the wind drops
group: more
order: 3
icon: lead_acid_battery
summary: A battery beside the dynamo, and a relay that keeps it from running backwards.
tags: battery, charge, store, relay, wind, backup
see: power/battery, wiring/relay, power/dynamo
---
Wire a battery **beside** the dynamo, + to + and − to −. While the dynamo pushes harder than the battery, current flows into it. A battery needs a little more than its own 120 V to fill, so give the dynamo about 140 RPM. When the wind drops, it flows out again and the lamp stays lit.

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=140
block: bat lead_acid_battery[facing=south] 3 0 0 charge=60
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 6 0 0
wire: dyn.+ bat.+ medium
wire: dyn.- bat.- medium
wire: bat.+ lamp.+
wire: bat.- lamp.-
slider: dyn.rpm 0..160 = 140 | Shaft speed, RPM
read: -bat.amps | Into the battery, A
read: dyn.amps | Out of the dynamo, A
read: lamp.volts | Lamp
plot: -bat.amps -10..10 | Into the battery, A
span: 20
warm: 5
goal: Find the speed where the battery neither fills nor empties | bat.amps > -1.5 and bat.amps < 1.5
solve: dyn.rpm=132 wait=3
solve: dyn.rpm=131 wait=3
solve: dyn.rpm=130 wait=3
solve: dyn.rpm=129 wait=3
caption: Slow the shaft down and the current turns round: now the battery drives the dynamo as a motor, and empties itself doing it.
```

That last part is the trouble. The cure is a **[Relay](item:voltaic:relay)** with its coil across the dynamo and its contact in the wire between the two. The dynamo's own voltage holds the way to the battery open. No voltage, no way back.
