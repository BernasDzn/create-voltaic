---
item: watt_hour_meter
block: watt_hour_meter[face=floor,facing=south]
group: panel
order: 4
summary: Counts the energy that passes, in kilowatt-hours. The disc's speed shows the power at a glance.
tags: energy, kwh, billing, thomson, disc, register, dial
see: create/displays
terminals:
  line+: From the supply. The left pair is the supply's.
  line-: The supply's return.
  load+: To what you want to measure. The right pair is the load's.
  load-: The load's return.
---
Two coils carry the load's current, a small [armature](term:armature) takes a little of the line's voltage, and the push between them is the true power at every instant. So it reads right on DC, on AC, at any power factor. The disc turns once for every 4 Wh.

```rig
block: ac creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=240
block: m watt_hour_meter[face=floor,facing=south] 2 0 0
block: load creative_electronic_load[face=floor,facing=south] 4 0 0 mode=0 resistance=20
wire: ac.+ m.line+
wire: ac.- m.line-
wire: m.load+ load.+
wire: m.load- load.-
slider: load.resistance 5..500 log = 20 | Load, Ω
read: m.watts | Power
read: m.kwh | Register
read: m.speed | Disc
caption: Halve the load's ohms and the disc turns twice as fast.
```

**Reading it.** Five dials, from thousands on the left to tenths (the red ring) on the right. Neighbouring pointers turn opposite ways, as on a real one. Take the figure each pointer has last passed. Or right-click with an empty hand, or look with goggles.

- It hangs **upright only**: on a floor, a wall, or a rod from the ceiling.
- Below about 12 W the disc doesn't start.
- Power flowing back turns it backwards and the dials run down, so it can show what a battery bank gave back.
- A comparator pulses for each whole kilowatt-hour: count it, or send it off with a Redstone Link.
