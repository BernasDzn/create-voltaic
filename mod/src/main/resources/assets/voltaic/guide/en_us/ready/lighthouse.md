---
title: Lighthouse
group: show
order: 4
icon: minecraft:sea_lantern
summary: Comes on by itself at dusk and flashes a pattern you set with eight switches.
tags: lighthouse, light, dusk, daylight sensor, flash, beacon, harbour, night
see: parts/phototransistor, parts/opamp_single, parts/igbt
---
```machine
file: lighthouse
```

1. Set the pattern: eight switches, eight beats. Up is light.
2. Lever down. The rest is up to the sun.
3. **DUSK** sets how dark it has to be. Right down, it burns by day too.

The eye on the front board needs to see the sky.

## Inside

| Board | Does |
|---|---|
| Eye | a [phototransistor](guide:parts/phototransistor). A diode after it makes the voltage follow the *logarithm* of the light, so that dusk and noon fit on one knob. An [op-amp](guide:parts/opamp_single) compares |
| Beats, two | four switches each |
| Pattern | a timer, a [ripple counter](guide:parts/ripple_counter) and a [selector](guide:parts/selector_8to1) that looks at one switch after another |
| Drive, two | an [optocoupler](guide:parts/optocoupler) and an [IGBT](guide:parts/igbt) for each 100 W lamp at 120 V |

Nothing joins the 12 V side to the 120 V side but light in the optocouplers.
