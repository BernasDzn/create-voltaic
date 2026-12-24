---
item: electric_heater
block: electric_heater[facing=south]
group: heat
order: 1
summary: Heats a basin like a blaze burner. 2 kW for heated, 8 kW for superheated.
tags: heat, basin, blaze burner, mixing, superheated
see: machines/electrodes, boards/fabrication
terminals:
  +: At the back, under the hood. A heater works either way round, and on AC.
  -: The other stud.
  earth: The case.
---
Put it straight under a Create basin. The basin takes it for a blaze burner, so every heated and superheated recipe runs on electricity. It doesn't heat boilers.

**Sneak-right-click with an empty hand** to switch between heated and superheated.

```rig
block: src creative_dc_source[face=floor,facing=south] 0 0 1 voltage=120
block: h electric_heater[facing=north] 2 0 0
block: basin create:basin 2 1 0
wire: src.+ h.+ heavy
wire: src.- h.- heavy
slider: src.voltage 0..140 = 120 | Supply, V
read: h.watts | Power
read: h.warmth | Warmth, %
caption: Below about 70 % of its power it isn't hot enough for the recipe. A sagging line stops the mixer.
```

| Setting | At 120 V | Feed it with |
|---|---|---|
| Heated | 17 A | a dynamo, medium cable |
| Superheated | 67 A | a station dynamo or a battery bank, heavy cable |

It is also the handiest dummy load for trying out a generator.
