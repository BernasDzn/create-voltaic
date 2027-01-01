[Machines and lights](Machines-and-lights) › Lights

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-lamp.png" alt="Lamp Socket" width="320" align="right">

**A socket and five bulbs. A real filament that glows, dims and wears out.**

The socket comes empty. **Right-click it with a bulb** to screw it in, with an empty hand to take it out.

| Bulb | Light | For |
|---|---|---|
| 12 V 10 W | 120 lm, level 5 | low-voltage circuits; ten in series on 120 V |
| 120 V 60 W | 860 lm, level 14 | ordinary lighting |
| 120 V 100 W | 1690 lm, level 15 | brighter, and still full light on a line that sags |
| 240 V 60 W | 710 lm, level 13 | 240 V mains and the station dynamo's bus |
| 240 V 100 W | 1340 lm, level 15 | brighter lighting on 240 V |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-lamp-24.png" alt="Raise the voltage in one go and watch the current jump, then settle as the filament heats.">

*Raise the voltage in one go and watch the current jump, then settle as the filament heats.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Burn it out

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-lamp-24-b.png" alt="The same circuit, solved">

</details>

## Cold and hot

A cold filament has a fourteenth of its hot resistance, so a lamp draws a surge when you switch it on, and it fades out when you switch it off. Its light follows its temperature: on low voltage it glows a dim orange.

## Life

A bulb lasts 1000 in-game hours at its rated voltage, about 14 hours of play. Life falls with the **thirteenth power** of the voltage, as real bulbs' does:

| Voltage | Life |
|---|---|
| 10 % under | nearly four times as long, 30 % less light |
| rated | 1000 h |
| 10 % over | 300 h |
| 20 % over | 100 h |
| double | seconds |

A bulb you take out keeps its wear. A Burnt-out Bulb goes back into copper and iron nuggets in the crushing wheels.

## Terminals

| Terminal | What it is for |
|---|---|
| **+** | Red post. A filament works either way round, and on AC. |
| **−** | Blue post. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-lamp-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Iron Nugget, 2 × Copper Ingot, Andesite Alloy, Iron Bars | Lamp Socket |
| Crafting | Glass Pane, Iron Nugget, Copper Nugget | 2 × Light Bulb (12 V 10 W) |
| Crafting | 3 × Glass Pane, Iron Nugget, Copper Nugget | 2 × Light Bulb (120 V 60 W) |
| Crafting | 5 × Glass Pane, Iron Nugget, Copper Nugget | 2 × Light Bulb (120 V 100 W) |
| Crafting | 3 × Glass Pane, 3 × Iron Nugget, Copper Nugget | 2 × Light Bulb (240 V 60 W) |
| Crafting | 5 × Glass Pane, 3 × Iron Nugget, Copper Nugget | 2 × Light Bulb (240 V 100 W) |

## Used to make

[UV Exposure Unit](UV-Exposure-Unit)

## See also

| | |
|---|---|
| **[LED Pilot Light](LED-Pilot-Light)** | A small panel light that comes on and goes off instantly, on DC either way round or on AC. |
| **[Voltage Regulator](Voltage-Regulator)** | Holds a generator's voltage steady by itself, whatever the load. |
