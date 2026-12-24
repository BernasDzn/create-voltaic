---
title: A motor is a generator
group: fields
order: 2
icon: dc_motor
summary: Why a motor takes little when it runs free, much when it works, and far too much when it stands still.
tags: motor, back emf, generator, torque, stall, start, inrush
see: machines/dc_motor, power/dynamo, builds/ward_leonard
---
Turn a dynamo and it makes a voltage. Feed a motor and it turns, and since it turns it also makes a voltage, **against** the one you feed it. Only the difference drives current through its wire.

- **Running free**, it makes nearly as much as it gets. Hardly any current flows.
- **Under load** it slows a little. The difference grows, the current with it, and the current is what makes the torque.
- **Standing still** it makes nothing. The whole 120 V falls on a fraction of an ohm.

```rig
block: src creative_dc_source[face=floor,facing=south] 0 0 0 voltage=120
block: sw knife_switch[facing=east] 2 0 0
block: m dc_motor[facing=south] 4 0 0 load=0.5
block: cog create:cogwheel[axis=z] 4 0 1
wire: src.+ sw.line
wire: sw.load m.armature+
wire: src.- m.armature-
spin: cog = m.rpm
toggle: sw.closed | Switch on
slider: m.load 0..1.2 = 0.5 | Load on the shaft
plot: m.amps | Armature current, A
plot: m.rpm | Speed, RPM
span: 6
goal: Get it up to speed and working | m.rpm > 100 and m.amps > 8
solve: sw.closed=1 wait=4
caption: Watch the first half second: a great gulp of current, which dies away as the motor gets up to speed.
```

Drive a motor's shaft faster than it wants to go and the difference changes sign. It gives current back: it brakes, and the energy goes into the battery. A cart going down a hill can fill it.
