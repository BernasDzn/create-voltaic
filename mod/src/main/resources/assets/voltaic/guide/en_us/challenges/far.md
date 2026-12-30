---
title: Power from far away
group: power
order: 10
icon: power_transformer
summary: 96 blocks of line, 1 kW at the end of it, 5 % lost.
tags: challenge, transmission, transformer, line, distance, loss, high voltage
see: principles/lines, builds/power_station, power/transformer
---
What a wire keeps for itself grows with the **square** of the current. So either lay thick copper, or send the same power with more volts and fewer amps.

```challenge
id: far
```

- The step counts what lamps, heaters and motors take, 96 blocks or more from the nearest source.
- 1 kW at 120 V is more than 8 A. In light wire, there and back, that loses about an eighth of it.
- At 2400 V the same kilowatt is less than half an amp, and the thinnest wire will do. It takes an [Alternator](item:voltaic:alternator), and a [Power Transformer](item:voltaic:power_transformer) at the far end.
- A wire reaches 24 blocks at most. [Wire Connectors](item:voltaic:wire_connector) carry it on.
- Both ends must be loaded. Stand near either one.

## ? Show me one that works

```rig
block: alt alternator[facing=south] 0 0 0 rpm=128
block: tr power_transformer[facing=south] 5 0 0
block: h electric_heater[facing=south] 8 0 0
wire: alt.line_a tr.high+ light 110m
wire: alt.line_b tr.high- light 110m
wire: tr.low+ h.+ medium
wire: tr.low- h.- medium
read: alt.amps | In the line, A
read: tr.hv | Arrives, V
read: h.watts | Heat, W
warm: 10
caption: 110 m of light wire each way at 2400 V, a transformer, a heater.
```
