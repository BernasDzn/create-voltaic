[Power](Power) › Generators

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-solar_panel.png" alt="Solar Panel" width="320" align="right">

**200 watts from a clear sky at noon. Put them side by side and they join into a row.**

Light in, DC out, and nothing to turn or feed. It follows the sun in your sky: nothing at night, a little at dawn, most at noon, a fifth of that in the rain.

One panel gives 37 V at its best. Put panels **side by side** and each one joins the next, so their volts add up: four make a row that charges a 120 V battery.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-solar_panel-18.png" alt="Its current follows the light, its voltage hardly does. At night only a trickle leaks back.">

*Its current follows the light, its voltage hardly does. At night only a trickle leaks back.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Bring the row to 600 W

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-solar_panel-18-b.png" alt="The same circuit, solved">

</details>

## A row

- Put a panel down **beside another** and it takes the same direction and tilt, and joins. A row joins by itself up to ten panels, 370 V. **Sneak** to put one down on its own.
- Wire the **+ of one end** and the **− of the other end**. Goggles tell what the row adds up to.
- Rows with equally many panels can share a wire, + to + and − to −: then their amps add up.

## More load, less voltage

A panel is not a battery. It gives up to 5.9 A and not one more, whatever you connect. Ask for less, and it stands at 40 V or so. Ask for more, and its voltage falls down to whatever the load makes of those 5.9 A. In between, at about 34 to 37 V, it gives the most watts.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-solar_panel-51.png" alt="One load suits it best, and which one changes with the light.">

*One load suits it best, and which one changes with the light.*

A battery holds the row near its own voltage, so match the count: **four panels for each 120 V battery** in series. Everything else, long rows, shade, cold mornings, is better left to a [Solar Charger](Solar-Charger), which looks for the best voltage by itself.

## Which way?

Hold right-click on a panel and drag to **tilt its whole row**, towards the side with the terminals. Against a wall it hangs upright.

The sun rises in the east, passes straight overhead and sets in the west. It never stands in the south.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-solar_panel-72.png" alt="Drag the time from dawn to dusk.">

*Drag the time from dawn to dusk.*

- **Flat** gets the most over a whole day.
- **To the east or the west** starts earlier or goes on longer. A row each way gives a steady supply from morning to evening.
- A [Sun Tracker](Sun-Tracker) turns with the sun and gets about a third more.

## Shade

Every block between a panel and the sun throws a shadow on it, other panels included. Leaves let a little through, glass nearly all.

The cells of a panel are in series, in three strips. **One dark cell stops its whole strip.** The row goes on without it, through the bypass diode behind the strip, but loses the strip's volts.

## What to know

- One panel, with a battery and a charger, keeps about **one 60 W lamp** lit day and night.
- **Heat** costs volts, 0.4 % a degree. In a desert a row gives less than on a cold, clear mountain.
- A battery **the wrong way round**, or a far stronger source, burns the bypass diodes. Right-click with a [Schottky Diode](Schottky-diode) to repair it.
- A comparator reads the light on it: 15 is a clear day at noon.
- For AC, put an [Inverter](Inverter) on the battery. Straight on the panels it stops at every cloud, since it can't feel for their best voltage.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-solar_panel-101.png" alt="Recipes">

| How | Takes | Makes |
|---|---|---|
| Crafting | 3 × Glass Pane, 3 × Solar Cell, 2 × Iron Sheet, Schottky Diode | Solar Panel |
| Compacting, heated | 4 × Nether Quartz, Coal, Redstone Dust, [Light Copper Wire](Wires) | 4 × Solar Cell |

## Terminals

| Terminal | What it is for |
|---|---|
| **+** | The row's + is at one end, its − at the other. |
| **−** | The other side. In a row it is strapped to the next panel's +. |

## Used to make

[Sun Tracker](Sun-Tracker)

## See also

| | |
|---|---|
| **[Solar Charger](Solar-Charger)** | Takes the most out of solar panels at any hour, and charges a battery without ever overcharging it. |
| **[Sun Tracker](Sun-Tracker)** | A solar panel that turns with the sun, from morning to evening. |
| **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
| **[Catch the sun](Catch-the-sun)** | Charge a battery with nothing but daylight. |
