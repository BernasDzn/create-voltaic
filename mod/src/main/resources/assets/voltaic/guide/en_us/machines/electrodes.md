---
item: electrodes
block: electrodes[facing=south]
group: heat
order: 2
summary: Plates that turn a Create basin into an electrolytic cell. Two thirds more metal from every ore.
tags: electrolysis, refining, plating, copper, faraday, refinery
see: boards/layered, power/rectifier
terminals:
  +: Red cap, on the front bar. The copper anodes hang from it.
  -: Blue cap, on the back bar. The iron cathodes.
---
Put it on top of a basin and give it **DC**. What moves the metal is charge: every coulomb carries the same amount, so more amps means faster work. At 120 V a working cell takes about 42 A, or 5 kW. That is more than a dynamo has, so run it off a [battery](item:voltaic:lead_acid_battery) on medium wire or heavier: a board's plating takes less than a fiftieth of its charge.

```rig
block: src creative_dc_source[face=floor,facing=south] 0 0 1 voltage=120
block: basin create:basin 2 0 0
block: el electrodes[facing=south] 2 1 0
wire: src.+ el.+ heavy
wire: src.- el.- heavy
slider: src.voltage 0..140 = 120 | Supply, V
read: el.amps | Current
read: el.volts | Across the plates
caption: With nothing to work on, the plates stand in water and pass almost nothing.
```

| Put in the basin | Get |
|---|---|
| crushed copper, iron, gold or zinc ore + 50 mB water | an ingot and three nuggets, in about 4 s. Copper leaves a nickel nugget every second time, and now and then a gold one. |
| drilled board panel + 100 mB copper plating bath | the same panel with copper through its holes. [Layered boards](guide:boards/layered) need it. |

Funnels, pipes and arms work on the basin as they always do. Heat under it speeds nothing up, but heated recipes still need it.

> [!WARNING]
> On AC each half cycle undoes the last, and nothing gets made. The goggles tell you. Put a [Mercury-Arc Rectifier](item:voltaic:rectifier) in front.
