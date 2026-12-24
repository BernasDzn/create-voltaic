---
item: field_controller
group: control
order: 2
block: field_controller[facing=south]
summary: A lever that swings a generator's field from full reverse to full forward.
tags: ward leonard, hoist, lift, speed control, reversing, drive
see: builds/ward_leonard, power/dynamo, machines/dc_motor
terminals:
  supply+: A steady 120 V, from a battery or a small dynamo.
  supply-: The supply's return.
  field_out+: To the generator's F+.
  field_out-: To the generator's F−.
---
Two potentiometers across the supply make a reversing bridge, so the output runs smoothly from minus to plus the supply voltage. On a dynamo's field that means the dynamo's voltage follows the handle, both ways round.

- **Right-click with an empty hand** to push the handle a notch forward, **sneak-right-click** a notch back. Ten notches each way from off.
- The field follows in about a second: a winding never changes its current at once.
- A **redstone signal** winds the output back towards off. At 15 the drive stops whichever way it was going, so a limit switch or a detector rail can stop a hoist at the top.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: fc field_controller[facing=south] 2 0 0 notch=0
block: dyn dynamo[facing=south] 4 0 0 rpm=128
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 6 0 0
wire: bat.+ fc.supply+ light
wire: bat.- fc.supply- light
wire: fc.field_out+ dyn.field+ light
wire: fc.field_out- dyn.field- light
wire: dyn.+ lamp.+
wire: dyn.- lamp.-
slider: fc.notch -10..10 = 0 | Handle, notches
read: fc.output | Field out
read: dyn.field | Field current
read: dyn.volts | Dynamo
plot: dyn.volts -120..120 | Dynamo, V
span: 12
warm: 1
goal: Make the dynamo run backwards at 60 V or more | dyn.volts < -60
solve: fc.notch=5 wait=5
solve: fc.notch=-8 wait=8
caption: The shaft never changes speed. Only the field does.
```

Its use is the [Ward Leonard drive](guide:builds/ward_leonard): this lever, a dynamo and a DC motor make a hoist that starts, stops and reverses at full torque.
