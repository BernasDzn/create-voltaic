---
title: Power
summary: Make electricity from a turning shaft, store it, hold its voltage steady and carry it far.
icon: dynamo
order: 30
groups:
  generate: Generators
  store: Storage
  control: Holding the voltage
  convert: Changing it
  room: Control room
---
Every network needs a source. A [Dynamo](item:voltaic:dynamo) on a water wheel lights a lamp and fills a battery, on a windmill it runs a workshop; a [Station Dynamo](item:voltaic:station_dynamo) or an [Alternator](item:voltaic:alternator) on a steam engine runs a factory. Where there is no shaft, a [Thermopile](item:voltaic:thermopile) on a campfire gives the few watts that a radio or a logic board needs, and [Solar Panels](item:voltaic:solar_panel) turn a roof into a power station.

## Voltages you will meet

| Voltage | Who makes it | Who uses it |
|---|---|---|
| 12 V or 24 V DC | thermopile | circuit boards, 12 V bulbs |
| 37 V DC for each panel | solar panels | solar charger, batteries |
| 120 V DC | dynamo, battery, solar charger, rectifier, inverter that charges | lamps, DC motor, heater, electrodes, relays, board machines |
| 240 V DC | station dynamo | a factory's main bus, 240 V lamps |
| 240 V AC, 50 Hz | inverter, low side of a transformer | induction motor, rectifier, 240 V lamps |
| 2400 V AC, 50 Hz | alternator | long lines, arc furnace, capacitor bank |

Machines are built for one voltage. On much less they run weak, on much more they overheat and burn.

> [!IMPORTANT]
> Voltage follows shaft speed. Dynamos and alternators give their rated voltage at **128 RPM**, half of it at 64. Gear the shaft to 128 before you blame the wiring.

## DC or AC?

**DC** is simple. Batteries store it and there is nothing to synchronise. It suits anything within a few dozen blocks.

**AC** can be stepped up to 2400 V by a transformer, and at ten times the voltage the same power needs a tenth of the current. Use it to cross the map. A [Mercury-Arc Rectifier](item:voltaic:rectifier) turns it back into DC at the far end. [Why high voltage carries far](guide:principles/lines) lets you try it.
