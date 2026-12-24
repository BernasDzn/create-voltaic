---
item: dynamo
group: generate
order: 1
summary: Turns shaft power into direct current.
tags: generator, dc
terminals:
  armature+: Positive side of the armature.
  armature-: Negative side.
  field+: Field winding.
  field-: Field winding.
  earth: The frame.
---
Text.

```rig
block: dyn dynamo[facing=south] 0 0 0 rpm=128
block: sw knife_switch 2 0 0
block: lamp incandescent_lamp[facing=up,bulb=120v_60w] 4 0 0
wire: dyn.+ sw.line
wire: sw.load lamp.+
wire: lamp.- dyn.-
slider: dyn.rpm 0..256 = 128 | Shaft speed, RPM
toggle: sw.closed | Knife switch
read: dyn.volts | Dynamo
read: lamp.amps | Lamp current
plot: lamp.volts | Lamp
goal: Light the lamp | lamp.brightness > 0.5
caption: Throw the switch.
```

```curve
block: dyn dynamo[facing=south] 0 0 0 rpm=128
block: load creative_electronic_load[facing=north] 2 0 0 mode=0
wire: dyn.+ load.+
wire: dyn.- load.-
x: load.resistance 100..2 log | Load, Ω
y: dyn.volts | Terminal voltage, V
series: dyn.rpm = 64, 128, 256 | %s
settle: 0.5
steps: 30
```
