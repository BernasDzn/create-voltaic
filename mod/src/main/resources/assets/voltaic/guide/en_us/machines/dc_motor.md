---
item: dc_motor
block: dc_motor[facing=south]
group: motion
order: 1
summary: Turns DC into shaft power. 128 RPM at 120 V, and its speed follows the voltage.
tags: motor, shaft, stress, shunt, armature, field weakening
see: builds/ward_leonard, power/field_controller, machines/induction_motor
terminals:
  armature+: The supply. Swap + and − of the armature alone to reverse it.
  armature-: The supply's return.
  field+: The field winding. Leave F+ and F− empty and it feeds itself.
  field-: The field's other end.
  earth: The iron frame.
---
Current follows load. Light on stress, it takes a couple of amps; at its full 2.4 kW, 20 A; held still, twenty times that. Put a fuse in front of it.

```rig
block: src creative_dc_source[face=floor,facing=south] 0 0 0 voltage=120
block: m dc_motor[facing=south] 3 0 0 load=0.2
block: shaft create:cogwheel[axis=z] 3 0 1
wire: src.+ m.armature+
wire: src.- m.armature-
spin: shaft = m.rpm
slider: src.voltage 0..240 = 120 | Supply, V
slider: m.load 0..1.5 = 0.2 | Load on the shaft
slider: m.rheostat 0.8..1.2 = 1 | Field rheostat
read: m.rpm | Speed
read: m.amps | Armature current
read: m.field | Field current
plot: m.rpm 0..140 | Speed, RPM
span: 10
warm: 3
goal: Run it at 160 RPM without raising the voltage past 130 V | m.rpm > 155 and src.voltage < 130
solve: src.voltage=128 m.rheostat=0.8 m.load=0 wait=8
caption: Load it and the speed drops a little while the current climbs.
```

## Changing its speed

| How | What you get |
|---|---|
| Supply voltage | Speed in proportion. The best way, with a [Ward Leonard drive](guide:builds/ward_leonard) in front. |
| Field rheostat | **Sneak-right-click with an empty hand**, 80 to 120 %. A weaker field runs it *faster*, with less torque per amp. |
| Resistor bank in the + wire | Slower, and the speed then sags with every bit of load. |

> [!WARNING]
> On AC it only hums and heats. Put a [Mercury-Arc Rectifier](item:voltaic:rectifier) in front.
