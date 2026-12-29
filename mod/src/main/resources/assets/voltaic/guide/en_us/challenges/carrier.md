---
title: On the air
group: air
order: 14
icon: triode
summary: A valve, a mast, and a few millionths of a watt that leave for good.
tags: challenge, radio, transmitter, aerial, earth, mast, valve, carrier
see: radio/transmitting, radio/aerials, wiring/earthing
---
A current that turns round half a million times a second lets go of its wire. Give it a tall wire to leave by, and good ground to push against.

```challenge
id: carrier
```

1. Load **Valve Morse Transmitter** from the drafting table's saved layouts, group *Radio*, and make the board.
2. Stack [Aerial Masts](item:voltaic:aerial_mast), six or more, cap them with an [Aerial Insulator](item:voltaic:aerial_insulator), and wire the board's **AERIAL** pin up to it.
3. Drive an [Earth Stake](item:voltaic:earth_stake) into clay, mud or wet ground, and wire **EARTH** to it. In dry sand it reads far too many ohms.
4. Give it 90 V and 6.3 V. The heater wants a few seconds.
5. Hold the key, and turn the tuning capacitor down. The higher the frequency, the more a mast of that height radiates. Too far, and the valve stops.

> [!TIP]
> A lever beside the board holds the key for you.

## ? Show me one that works

```demo
layout: radio/valve_morse_transmitter
warm: 8
toggle: KY1 | Hold the key
slider: VC1.set 0..1 = 0.5 | Tuning
slider: CP1.set 0..1 = 0.5 | Reaction
read: aerial.amps | In the aerial, A
read: aerial.watts | Radiated, W
read: carrier | Frequency
goal: Radiate 100 µW | aerial.watts > 0.0001
solve: KY1=1 wait=2
solve: VC1.set=0.2 wait=1
solve: VC1.set=0.1 wait=1
caption: On a mast with a good earth. It sounds like nothing. It is heard two thousand blocks away.
```
