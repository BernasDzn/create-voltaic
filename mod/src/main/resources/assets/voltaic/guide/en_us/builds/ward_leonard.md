---
title: A drive with a handle
group: motion
order: 1
icon: field_controller
summary: From full speed ahead through standstill to full speed back, with full torque at every point. The Ward Leonard drive.
tags: ward leonard, hoist, lift, elevator, speed control, reverse, crane
see: power/field_controller, machines/dc_motor, power/dynamo, principles/motors
---
A motor's speed follows its voltage. So give it a dynamo of its own, and turn that dynamo's **field** up and down. The field takes a hundredth of the power, and a handle can steer it. Mine hoists, great lifts and rolling mills ran this way for half a century.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: fc field_controller[facing=south] 2 0 0 notch=0
block: _ create:creative_motor[facing=south] 4 0 -1
block: gen dynamo[facing=south] 4 0 0 rpm=128
block: m dc_motor[facing=south] 7 0 0 load=0.4
block: cog create:cogwheel[axis=z] 7 0 1
wire: bat.+ fc.supply+ light
wire: bat.- fc.supply- light
wire: fc.field_out+ gen.field+ light
wire: fc.field_out- gen.field- light
wire: gen.+ m.armature+ medium
wire: gen.- m.armature- medium
wire: bat.+ m.field+ light
wire: bat.- m.field- light
spin: cog = m.rpm
slider: fc.notch -10..10 = 0 | Handle, notches
slider: m.load 0..1 = 0.4 | Load on the shaft
read: gen.volts | Dynamo
read: m.amps | Armature current
plot: m.rpm -60..60 | Motor, RPM
span: 15
warm: 2
goal: Run it backwards at 60 RPM or more | m.rpm < -60
solve: fc.notch=-8 wait=12
caption: The dynamo's shaft never changes speed. Push the handle over and wait a moment for the field.
```

1. The generator: a [Dynamo](item:voltaic:dynamo) on a steady shaft, its field F+ and F− on the [Field Controller](item:voltaic:field_controller)'s field out.
2. A battery on the controller's supply.
3. The dynamo's + and − straight to the [armature](term:armature) of a [DC Motor](item:voltaic:dc_motor).
4. The motor's own field on the **battery**, so that it stays full at every speed.

> [!IMPORTANT]
> Leave the motor's field on its own links and at low voltage its field is weak as well. It then takes a great deal of current for very little torque.

A redstone signal winds the handle back to off, in either direction. So a detector at the top of the shaft stops the lift by itself.
