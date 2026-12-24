---
title: Transmitters
group: basics
order: 2
icon: triode
summary: Spark for noise and history, valves for a clean carrier. Both ready to load at the drafting table.
tags: spark, valve, morse, carrier, key, power
see: radio/receiving, parts/spark_gap, parts/triode
---
| Layout | Supply | What it sends |
|---|---|---|
| **Spark Transmitter** | 900 V DC | about 200 sparks a second, heard as a buzz on anything |
| **Valve Morse Transmitter** | 90 V, and 6.3 V for the heater | a steady carrier while the key is down |
| **Keyed Valve Transmitter** | 90 V and 6.3 V | the same, and IN 1 at 2 V or more keys it too, so another board can send |

- The heater needs a few seconds to warm the valve.
- **Tune the aerial for the most current:** key it, and turn the loading coil until the RF ammeter on the board reads highest. That is when it radiates.
- A redstone signal beside the board closes its telegraph key: a lever, a [Tape Transmitter](guide:radio/tape), a Redstone Link.

> [!NOTE]
> Sparks are heavy to simulate. A spark station is best kept short of a few hundred sparks a second.

## Why a spark buzzes and a valve is silent

A spark set sends bursts, and each burst is a click in the headphones. A valve sends one even wave with nothing on it to hear. A crystal set stays silent on it. A receiver that oscillates by itself, beside it in frequency, hears the **difference** between the two as a whistle.
