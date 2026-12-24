---
title: Power and heat
group: basics
order: 1
icon: electric_heater
summary: Where the watts go, and why twice the current makes four times the heat.
tags: watts, joule, heat, energy, kwh, i squared r, efficiency
see: learn/volts_amps, principles/lines, instruments/watt_hour_meter
---
**Watts are volts times amps.** They say how fast energy moves. A 100 W bulb left on for ten hours uses a kilowatt-hour, which is what a [Watt-Hour Meter](item:voltaic:watt_hour_meter) counts.

In anything that resists, those watts become heat. For a given resistance the current sets how much: **watts = amps × amps × ohms**.

```curve
supply: 5
part: R 2,1 right 10
trace: 0,1 2,1
trace: 3,1 5,1
pin: IN 0,1
pin: GND 5,1
x: IN1 0..20 | Voltage across 10 Ω, V
y: R1.watts | Heat, W
steps: 40
settle: 0.001
caption: Twice the voltage, twice the current, four times the heat.
```

That square is behind most of what goes wrong:

- A lamp on double its voltage gets nearly four times its heat, and burns through.
- A wire carrying double its rated current runs four times as hot above the air around it.
- So the cheapest way to lose less in a wire is to send **less current**, at a [higher voltage](guide:principles/lines).

Everything has its own idea of how hot is too hot, and takes its time getting there. A thin fuse wire answers in a tenth of a second, a cable in a minute, a transformer in an hour.
