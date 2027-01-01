[Instruments](Instruments) › On the panel

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/instruments-watt_hour_meter.png" alt="Watt-Hour Meter" width="320" align="right">

**Counts the energy that passes, in kilowatt-hours. The disc's speed shows the power at a glance.**

Two coils carry the load's current, a small [armature](Glossary#armature) takes a little of the line's voltage, and the push between them is the true power at every instant. So it reads right on DC, on AC, at any power factor. The disc turns once for every 4 Wh.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/instruments-watt_hour_meter-17.png" alt="Halve the load's ohms and the disc turns twice as fast.">

*Halve the load's ohms and the disc turns twice as fast.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

**Reading it.** Five dials, from thousands on the left to tenths (the red ring) on the right. Neighbouring pointers turn opposite ways, as on a real one. Take the figure each pointer has last passed. Or right-click with an empty hand, or look with goggles.

- It hangs **upright only**: on a floor, a wall, or a rod from the ceiling.
- Below about 12 W the disc doesn't start.
- Power flowing back turns it backwards and the dials run down, so it can show what a battery bank gave back.
- A comparator pulses for each whole kilowatt-hour: count it, or send it off with a Redstone Link.

## Terminals

| Terminal | What it is for |
|---|---|
| **Line +** | From the supply. The left pair is the supply's. |
| **Line −** | The supply's return. |
| **Load +** | To what you want to measure. The right pair is the load's. |
| **Load −** | The load's return. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/instruments-watt_hour_meter-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × Iron Sheet, Glass Pane, 2 × Copper Sheet, Precision Mechanism, Brass Casing | Watt-Hour Meter |

## See also

| | |
|---|---|
| **[Display Links](Display-Links)** | Put any voltage, current, power or charge up on a display board. |
