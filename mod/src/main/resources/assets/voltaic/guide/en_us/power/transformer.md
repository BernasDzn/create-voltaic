---
item: power_transformer
group: convert
order: 1
block: power_transformer[facing=south]
summary: Trades 2400 V for 240 V and back. AC only. 2 × 2 × 2 blocks, 25 kVA.
tags: ac, step down, step up, tap, bushings, saturation, oil
see: power/alternator, power/rectifier, principles/magnetism, principles/lines
terminals:
  high+: High side, 2400 V: the tall bushings at the back.
  high-: The other high-side bushing.
  low+: Low side, 240 V: the short bushings at the front.
  low-: The other low-side bushing. Earth it to make a neutral.
  earth: The tank.
---
Two windings share one iron core. The ten-to-one ratio of their turns is the ratio of their voltages, whichever side you feed.

It faces you when placed: the block you click becomes its front right corner, and it fills one block further left and one further away.

```rig
block: ac creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=2400 resistance=1
block: tr power_transformer[facing=south] 3 0 0
block: h electric_heater[facing=north] 5 0 0
wire: ac.+ tr.high+
wire: ac.- tr.high-
wire: tr.low+ h.+
wire: tr.low- h.-
slider: tr.tap -2..2 = 0 | Tap
slider: ac.voltage_rms 0..2600 = 1200 | High side, V
read: tr.hv | High side
read: tr.lv | Low side
read: tr.hv_amps | High side current
read: tr.lv_amps | Low side current
warm: 0.5
caption: A tenth of the voltage, ten times the current: the power is the same on both sides.
```

- **Right-click with an empty hand** to move the tap up 5 %, **sneak-right-click** to move it down, from −10 % to +10 %. Use it to make up for what a long line loses.
- Overloaded, its oil heats. Goggles say so before anything fails.

> [!DANGER]
> Never connect it to DC. Only a *changing* field links the windings. On DC the core saturates, and nothing but the wire's own resistance holds the current back until a fuse goes, or the wire does.
