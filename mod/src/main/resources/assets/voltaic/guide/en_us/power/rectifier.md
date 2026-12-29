---
item: rectifier
group: convert
order: 2
block: rectifier[facing=south]
summary: Turns 240 V AC into 120 V DC, up to 10 kW, one way only.
tags: ac, dc, mercury arc, converter, charger
see: power/inverter, power/transformer, power/battery
terminals:
  ac_a: AC in, 240 V: the front pair of posts.
  ac_b: AC in, the other side.
  dc+: DC out, 120 V: the back pair of posts.
  dc-: DC out, the return.
  earth: The steel tank under the bulb.
---
The bridge from an AC grid to batteries, DC motors and electrodes. An arc in mercury vapour only conducts one way, so it passes current out and never back: a battery on the DC side can't feed the grid. The bulb glows violet while it works.

```rig
block: ac creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=240
block: rec rectifier[facing=south] 2 0 0
block: h electric_heater[facing=north] 4 0 0
wire: ac.+ rec.ac_a
wire: ac.- rec.ac_b
wire: rec.dc+ h.+
wire: rec.dc- h.-
slider: ac.voltage_rms 0..260 = 240 | AC in, V
read: rec.volts | AC side
read: rec.out.volts | DC side
read: rec.out.amps | DC current
plot: rec.out.volts | DC side, V
span: 0.1
speed: 0.02
warm: 0.5
caption: Slowed down fifty times. The DC side carries a ripple at twice the supply's frequency.
```

For the way back, from DC to AC, there is the [Inverter](item:voltaic:inverter), which also charges with volts that you set.

The two sides are separate circuits, joined only by the arc. Earth each side on its own if you want it earthed.
