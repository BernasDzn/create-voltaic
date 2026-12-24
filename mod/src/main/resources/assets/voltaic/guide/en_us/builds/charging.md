---
title: A battery that looks after itself
group: power
order: 1
icon: contactor
summary: Charges while the wind blows, and cuts itself off when it doesn't.
tags: battery, charge, relay, contactor, reverse current, cut-out, wind, windmill
see: power/battery, wiring/relay, learn/store
---
A battery wired straight to a dynamo drives it as a motor when the shaft slows down, and is empty by morning. A [Contactor](item:voltaic:contactor) between them stops that. It pulls in by itself once the dynamo is up to voltage.

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=140
block: k contactor[face=wall,facing=south] 2 1 0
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
slider: dyn.rpm 0..160 = 140 | Shaft speed, RPM
read: dyn.volts | Dynamo
read: k.pulled | Contactor in, ?
read: -bat.amps | Into the battery, A
read: lamp.volts | Lamp
goal: Stop the shaft and keep the lamp lit | dyn.rpm < 20 and k.pulled < 1 and lamp.brightness > 0.5
warm: 10
solve: dyn.rpm=0 wait=10
caption: Stop the shaft: the contactor lets go. Start it again, and it pulls in once the dynamo is up to voltage.
```

**What you need:** a dynamo at about 140 RPM, a contactor, a battery, and a fuse of 40 A at the battery's +.

> [!NOTE]
> The contactor lets go only when the voltage on its coil is well down. While the contact is closed the battery feeds that coil too, so with a shaft that slows slowly it may hang on. A [Field Controller](item:voltaic:field_controller) or a switch in the dynamo's field makes it let go for certain.
