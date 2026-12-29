---
title: When the wind drops
group: more
order: 3
icon: lead_acid_battery
summary: A battery beside the dynamo, and a relay that keeps it from running backwards.
tags: battery, charge, store, relay, wind, backup
see: power/battery, wiring/relay, power/dynamo
---
Wire a battery **beside** the dynamo, + to + and − to −. While the dynamo pushes harder than the battery, current flows into it. When the wind drops, it flows out again and the lamp stays lit.

A battery needs a little more than its own 120 V to fill. So turn the dynamo up: **hold right-click on it and drag** its rheostat to 132 V. (A [nickel-iron](item:voltaic:nickel_iron_battery) one wants 144 V.) Even one water wheel fills it that way, slowly, and the battery can then run a heater that the wheel never could.

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=128 rheostat=1.1
block: bat lead_acid_battery[facing=south] 3 0 0 charge=60
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 6 0 0
wire: dyn.+ bat.+ medium
wire: dyn.- bat.- medium
wire: bat.+ lamp.+
wire: bat.- lamp.-
slider: dyn.rheostat 0.8..1.2 = 1.1 | Dynamo rheostat
slider: dyn.rpm 0..160 = 128 | Shaft speed, RPM
read: -bat.amps | Into the battery, A
read: dyn.amps | Out of the dynamo, A
read: lamp.volts | Lamp
plot: -bat.amps -10..10 | Into the battery, A
span: 20
warm: 5
goal: Find the setting where the battery neither fills nor empties | bat.amps > -1.5 and bat.amps < 1.5
solve: dyn.rheostat=1.06 wait=4
solve: dyn.rheostat=1.04 wait=4
solve: dyn.rheostat=1.02 wait=4
solve: dyn.rheostat=1.0 wait=4
caption: Turn it down, or slow the shaft, and the current turns round: now the battery drives the dynamo as a motor, and empties itself doing it.
```

That last part is the trouble. The cure is a **[Relay](item:voltaic:relay)** with its coil across the dynamo and its contact in the + wire between the two, line towards the dynamo. Hold right-click on it and drag it to **Cut-out**: it closes when the dynamo stands above the battery, and opens as soon as current comes back. [Try the whole thing](guide:builds/charging).
