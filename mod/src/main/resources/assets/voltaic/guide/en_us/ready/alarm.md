---
title: Burglar alarm
group: door
order: 2
icon: minecraft:bell
summary: A mat at the door and a cash box, each on a loop that trips when it is stepped on, opened or cut.
tags: alarm, burglar, security, siren, strobe, trap, loop, shop, sensor
see: parts/comparator_quad, parts/scr, parts/coin_cell
---
```machine
file: alarm
```

1. Lever down for power.
2. Switch **ARMED** on. All stays quiet.
3. Step on the mat, or open the chest. Its lamp lights and stays lit, the siren sounds, the lamp on the roof flashes.
4. Switch ARMED off to stop it. **TRIPPED** stays lit until you press **CLEAR**, even through a power cut.

## Inside

| Board | Does |
|---|---|
| Zone, two | a resistor beside the sensor, and a [reed](guide:parts/redstone_relay) across it that closes on redstone |
| Loops | four [comparators](guide:parts/comparator_quad). Each loop rests at half the supply. Closed, it falls; cut, it rises. Both trip it |
| Zones | a [thyristor](guide:parts/scr) for each loop holds its lamp from one pulse |
| Siren | a [timer](guide:parts/timer) for the wail and the strobe |
| Memory | a flip-flop that lives off a [coin cell](guide:parts/coin_cell) when the power is gone |

Cutting the wire is no way round it: that is why the resistor sits at the sensor and not in the case.
