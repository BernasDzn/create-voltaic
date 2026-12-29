---
title: Light without wind
group: power
order: 7
icon: lead_acid_battery
summary: Fill a battery, stop the mill, and keep the light.
tags: challenge, battery, charge, store, wind, relay, backup
see: learn/store, builds/charging, power/battery
---
Wind drops and rivers can be stopped with a lever. A battery beside the generator carries on, as long as it isn't busy turning the generator.

```challenge
id: store
```

- To fill a 120 V battery the dynamo must stand above it: hold right-click on the **dynamo** and drag its rheostat to 132 V.
- Stop the shaft: a clutch, a gearshift with redstone, or just take the shaft away.
- The second step asks for **less than 0.1 A** in the generator. Joined straight to a dynamo at rest, the battery drives it as a motor and empties itself doing so. A switch between the two will do. A [Relay](item:voltaic:relay) set to *Cut-out* does it by itself.
- Then the lamp has to stay lit for 20 seconds.

## ? Show me one that works

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=128 rheostat=1.1
block: k contactor[face=wall,facing=south,cut_out=true] 2 1 0
block: bat lead_acid_battery[facing=south] 4 0 0 charge=50
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 7 0 0
wall:
wire: dyn.+ k.coil+ light
wire: dyn.- k.coil- light
wire: dyn.+ k.line medium
wire: k.load bat.+ medium
wire: dyn.- bat.- medium
wire: bat.+ lamp.+
wire: bat.- lamp.-
slider: dyn.rpm 0..160 = 128 | Shaft speed, RPM
read: -bat.amps | Into the battery, A
read: dyn.amps | Out of the dynamo, A
read: lamp.brightness * 100 | Lamp, %
warm: 10
goal: Stop the shaft | dyn.rpm < 5 and lamp.brightness > 0.8 and dyn.amps > -0.1
solve: dyn.rpm=0 wait=10
caption: The contactor's coil is across the dynamo. When the dynamo dies, it lets go.
```
