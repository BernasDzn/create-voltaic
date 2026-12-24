---
item: station_dynamo
group: generate
order: 2
summary: A power station's DC generator, 3 × 3 × 2 blocks. 240 V at 128 RPM, up to 125 A.
tags: generator, dc, multiblock, big, factory
see: power/dynamo, power/voltage_regulator, builds/power_station
terminals:
  armature+: The output, on the terminal board on top. Use heavy cable.
  armature-: The return.
  field+: The field winding. Leave F+ and F− empty and it feeds itself.
  field-: The other end of the field winding.
  earth: The iron frame.
---
One steam engine or big windmill runs a whole factory through it: 30 kW, twelve times a [Dynamo](item:voltaic:dynamo).

## Placing it

Stand where the front should be and click the ground. The machine stands on that block and fills 3 wide, 3 tall and 2 deep, away from you; the space must be empty.

- The shaft goes into the **middle of the front face**, the side you stood on. No other face takes one.
- Aim at any part of the machine to reach its terminals.
- The wrench turns the whole machine a quarter, wires and all. Sneak-wrench picks it up. Breaking one part breaks it all.

```rig
block: dyn station_dynamo[facing=south] 0 0 0 rpm=128
block: a electric_heater[facing=north] 3 0 0
block: b electric_heater[facing=north] 4 0 0
wire: dyn.+ a.+ heavy
wire: a.- b.+ heavy
wire: b.- dyn.- heavy
slider: dyn.rpm 0..160 = 128 | Shaft speed, RPM
read: dyn.volts | Dynamo
read: dyn.amps | Current
read: dyn.watts | Power
plot: dyn.volts 0..240 | Dynamo, V
span: 20
warm: 12
tall: 210
caption: Two 120 V heaters in series share its 240 V. Its big field takes several seconds to build up.
```

## Its field

It works like the small dynamo's: self-excited until F+ or F− is wired, with a [rheostat](term:rheostat) you step by **sneak-right-clicking with an empty hand**, from 192 to 288 V.

> [!WARNING]
> At 125 A only [heavy cable](guide:wiring/wire) survives, and even that only up to 100 A. Run two cables side by side for the full load.
