---
title: A battery that looks after itself
group: power
order: 1
icon: contactor
summary: Charges while the wind blows, and cuts itself off when it doesn't.
tags: battery, charge, relay, contactor, reverse current, cut-out, wind, windmill
see: power/battery, wiring/relay, learn/store
---
A battery wired straight to a dynamo drives it as a motor when the shaft slows down or stops, and empties itself doing it. A [Contactor](item:voltaic:contactor) between them, set to **Cut-out**, stops that. It pulls in by itself once the dynamo stands above the battery, and lets go as soon as current flows back.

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
read: dyn.volts | Dynamo
read: k.pulled | Contactor in, ?
read: -bat.amps | Into the battery, A
read: lamp.volts | Lamp
goal: Stop the shaft and keep the lamp lit | dyn.rpm < 20 and k.pulled < 1 and lamp.brightness > 0.5
warm: 10
solve: dyn.rpm=0 wait=10
caption: Stop the shaft: the contactor lets go. Start it again, and it pulls in once the dynamo stands above the battery.
```

**What you need:** a dynamo, a contactor, a battery, and a fuse of 40 A at the battery's +. On a single water wheel a [Relay](item:voltaic:relay) will do in the contactor's place.

1. Hold right-click on the **dynamo** and drag its rheostat to 132 V.
2. Hold right-click on the **contactor** and drag it to *Cut-out, lets no current back*.
3. Its coil goes across the dynamo, its **line** to the dynamo's +, its **load** to the battery's +.

> [!NOTE]
> Left at *Normally open* it would hang on: while the contact is closed the battery feeds the coil too, and nothing ever lets go.
