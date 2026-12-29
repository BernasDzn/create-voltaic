---
item: dynamo
group: generate
order: 1
summary: A small DC generator. Gives 120 V at 128 RPM and up to 20 A.
tags: generator, dc, armature, field, shunt, self-excited, rheostat
see: power/station_dynamo, power/voltage_regulator, power/battery
terminals:
  armature+: The output. Wire it to + of whatever you feed.
  armature-: The other side of the output, back from the load's −.
  field+: The field winding. Leave F+ and F− empty and the dynamo feeds its own field.
  field-: The other end of the field winding.
  earth: The iron frame. Wire it to earth so that a failed winding trips something.
---
Turn its shaft and it makes DC. What you draw from it comes back as stress on the shaft, **1 SU for every watt** and about 70 for its own field. A water wheel lights one 100 W lamp; the full 2.4 kW takes a windmill or a steam engine. [What runs what](guide:learn/first_lamp#how-much-will-it-run).

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=128
block: sw knife_switch[facing=east] 2 0 0
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 4 0 0
wire: dyn.+ sw.line
wire: sw.load lamp.+
wire: lamp.- dyn.-
toggle: sw.closed | Knife switch
slider: dyn.rpm 0..256 = 128 | Shaft speed, RPM
read: dyn.volts | Dynamo
read: lamp.amps | Lamp current
plot: dyn.volts 0..120 | Dynamo, V
warm: 4
goal: Light the lamp | lamp.brightness > 0.5
goal: Stop the shaft until the dynamo dies, then bring it back | dyn.rpm > 100 and dyn.volts > 100 and lamp.brightness > 0.5
solve: sw.closed=1 wait=2
solve: dyn.rpm=40 wait=8
solve: dyn.rpm=128 wait=8
caption: Throw the switch, then slow the shaft. Below about 80 RPM the field lets go and the voltage collapses.
```

## It excites itself

A dynamo needs a magnetic field to make a voltage, and a voltage to make its field. It starts from the trace of magnetism left in its iron: a volt or two drives a little field current, that makes more voltage, and in a second or two it has built up.

- Below about **80 RPM** the field never catches, and the dynamo gives a volt or two.
- **Hold right-click on it and drag** to set its field [rheostat](term:rheostat), from 96 to 144 V at 128 RPM.
- Which way the shaft turns makes no difference. + stays +.
- Ask for more than the shaft has and it **slips**: the voltage sags until the load takes no more than there is. The shaft itself keeps turning.
- Under load the voltage sags a little anyway: the [armature](term:armature) drops some volts, and the lower voltage weakens the field too.

```curve
block: dyn dynamo[facing=south] 0 0 0 rpm=128
block: load creative_electronic_load[facing=south] 2 0 0 mode=0
wire: dyn.+ load.+ heavy
wire: dyn.- load.- heavy
x: load.resistance 100..0.5 log | Load, Ω
y: dyn.volts | Terminal voltage, V
series: dyn.rpm = 96, 128, 160 | %s
settle: 6
steps: 24
caption: Heavier loads are to the right. The voltage falls, then the field lets go altogether.
```

## Feeding the field yourself

Wire anything to F+ or F− and the links come off: the field now takes only what you give it. That is how a [Voltage Regulator](item:voltaic:voltage_regulator) holds the output steady, how a dynamo that turns far too slowly to excite itself still makes a few steady volts (at 12 RPM, with its field on a 120 V line, about 12 V for [circuit boards](guide:learn/first_board#power-for-it)), and how a [Field Controller](item:voltaic:field_controller) turns a dynamo and a motor into a [Ward Leonard drive](guide:builds/ward_leonard).
