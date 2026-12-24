---
title: Why high voltage carries far
group: basics
order: 2
icon: power_transformer
summary: The same power at ten times the voltage loses a hundredth in the wire.
tags: transmission, loss, distance, long, line, voltage drop, 2400
see: power/transformer, wiring/wire, wiring/wire_connector, builds/power_station
---
A wire takes volts from whatever current runs through it. A lamp half a map away gets what is left.

```rig
block: src creative_dc_source[face=floor,facing=south] 0 0 0 voltage=240
block: h electric_heater[facing=south] 4 0 0
wire: src.+ h.+ medium 400m
wire: src.- h.- medium 400m
slider: src.voltage 0..400 = 240 | Sent, V
read: h.volts | Arrives
read: h.watts | Heat at the far end
read: -src.watts | Sent, W
warm: 1
caption: 240 V down 400 m of medium cable and back. A good part of it never arrives.
```

To halve that loss you could double the copper. Or halve the current, and lose a **quarter**. Step the voltage up ten times and the same power needs a tenth of the current, and a hundredth is lost.

```rig
block: src creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=2400 resistance=0.1
block: tr power_transformer[facing=south] 3 0 0
block: h electric_heater[facing=south] 5 0 0
wire: src.+ tr.high+ medium 400m
wire: src.- tr.high- medium 400m
wire: tr.low+ h.+ medium
wire: tr.low- h.- medium
read: src.volts | Sent
read: tr.hv | Arrives
read: -src.watts | Sent, W
read: h.watts | Heat at the far end
read: src.amps | In the line
warm: 1
caption: The same distance and the same cable at 2400 V, with a transformer beside the heater.
```

That is the only reason for transformers, and the reason the world runs on AC: a transformer needs it.

**Rule of thumb.** 120 V for a house, 240 V for a village, 2400 V for anything you would rather take a train to.
