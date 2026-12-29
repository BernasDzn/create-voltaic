---
title: It is dim, slow or weak
group: world
order: 2
icon: voltmeter
summary: The voltage at the machine is lower than you think.
tags: dim, slow, weak, voltage drop, low, brownout
see: principles/lines, power/voltage_regulator, wiring/wire
---
Measure at the **machine**, not at the source, while it is running.

| At the source | At the machine | It is |
|---|---|---|
| low | low | the shaft too slow, or the source too small for the load |
| right | low | the wire: too thin, too long. Use a thicker one, or [more volts](guide:principles/lines) |
| right | right | the machine: too much on its shaft, or not built for this voltage |

**The dynamo's goggles say it is slipping.** The load asks for more than the shaft has: 1 W takes 1 SU, and a water wheel has 256. Put more behind the shaft, take something off, or let a [battery](guide:learn/store) carry the peaks.

**It dims when something else starts.** Motors gulp when they start, and a dynamo's own field sags with its voltage. A battery beside it carries the gulp, and a [Voltage Regulator](item:voltaic:voltage_regulator) holds the field.

**The battery reads 120 V and yet nothing runs.** An empty battery still shows its voltage until you ask it for current. Look at its charge.

**AC and everything is a little weak:** motors draw a current that does no work. A [Capacitor Bank](item:voltaic:capacitor_bank) near them [takes it off the line](guide:principles/power_factor).
