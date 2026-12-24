---
title: Bench supply
group: work
order: 1
icon: power_transformer
summary: 120 V of mains in, five steady voltages out, one of them yours to set.
tags: power supply, bench, regulator, rectifier, transformer, 5 v, 12 v, 3.3 v, adjustable, psu
see: parts/bridge, parts/regulator_adj, principles/ac
---
```machine
file: supply
```

1. Lever down.
2. Take your wires off the posts on the lower board: **+12**, **+5**, **+3.3**, **−5** and **ADJ**, with GND beside them.
3. The knob sets ADJ from 1.25 to 14 volts, and the little meter shows it.

It gives about 200 mA on each. The boards of this chapter run off it, one or two at a time.

## Inside

| Board | Does |
|---|---|
| Plus, minus | a [fuse that heals](guide:parts/polyfuse), a [transformer](guide:parts/transformer), a [bridge](guide:parts/bridge) and 4,400 µF: a rough 17 V either side of ground |
| Regulators | [+12](guide:parts/regulator_12v), [+5](guide:parts/regulator_5v), [+3.3](guide:parts/regulator_3v3) and [−5](guide:parts/regulator_neg5v) |
| Adjust | an [adjustable regulator](guide:parts/regulator_adj), its knob and its meter |

The source inside is 120 V AC at 60 Hz. Swap it for your own mains and it runs off the town.
