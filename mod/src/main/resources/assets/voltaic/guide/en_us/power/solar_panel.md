---
item: solar_panel
block: solar_panel[facing=south,tilt=1]
items: solar_cell
group: generate
order: 7
summary: 200 watts from a clear sky at noon. Put them side by side and they join into a row.
tags: sun, light, photovoltaic, pv, renewable, day, night, shade, weather, rain, roof, string, bypass diode, cell
see: power/solar_charger, power/sun_tracker, power/battery, challenges/sun
terminals:
  +: The row's + is at one end, its − at the other.
  -: The other side. In a row it is strapped to the next panel's +.
---
Light in, DC out, and nothing to turn or feed. It follows the sun in your sky: nothing at night, a little at dawn, most at noon, a fifth of that in the rain.

One panel gives 37 V at its best. Put panels **side by side** and each one joins the next, so their volts add up: four make a row that charges a 120 V battery.

```rig
block: a solar_panel[facing=south,plus=true] 0 0 0
block: b solar_panel[facing=south,plus=true,minus=true] 1 0 0
block: c solar_panel[facing=south,plus=true,minus=true] 2 0 0
block: d solar_panel[facing=south,minus=true] 3 0 0
block: bat lead_acid_battery[facing=south] 5 0 0 charge=40
wire: d.+ bat.+ medium
wire: a.- bat.- medium
slider: a.hour 4..20 = 9 | Time of day, h
slider: a.rain 0..1 = 0 | Rain
slider: b.shade 0..100 = 0 | Shade on one, %
read: a.light | Light, W/m²
read: d.amps | Into the battery, A
read: a.watts + b.watts + c.watts + d.watts | The row gives, W
read: a.could + b.could + c.could + d.could | It could give, W
plot: d.amps 0..6 | Into the battery, A
warm: 2
span: 8
goal: Bring the row to 600 W | a.watts + b.watts + c.watts + d.watts > 600
solve: a.hour=12 wait=3
caption: Its current follows the light, its voltage hardly does. At night only a trickle leaks back.
```

## A row

- Put a panel down **beside another** and it takes the same direction and tilt, and joins. A row joins by itself up to ten panels, 370 V. **Sneak** to put one down on its own.
- Wire the **+ of one end** and the **− of the other end**. Goggles tell what the row adds up to.
- Rows with equally many panels can share a wire, + to + and − to −: then their amps add up.

## More load, less voltage

A panel is not a battery. It gives up to 5.9 A and not one more, whatever you connect. Ask for less, and it stands at 40 V or so. Ask for more, and its voltage falls down to whatever the load makes of those 5.9 A. In between, at about 34 to 37 V, it gives the most watts.

```curve
block: pv solar_panel[facing=south] 0 0 0
block: load creative_electronic_load[facing=south] 2 0 0 mode=0 resistance=6
wire: pv.+ load.+ medium
wire: pv.- load.- medium
x: load.resistance 1..100 log | Load, Ω
y: pv.watts | Panel gives, W
series: pv.hour = 12, 9, 7 | At %s o'clock
settle: 0.3
steps: 40
caption: One load suits it best, and which one changes with the light.
```

A battery holds the row near its own voltage, so match the count: **four panels for each 120 V battery** in series. Everything else, long rows, shade, cold mornings, is better left to a [Solar Charger](item:voltaic:solar_charger), which looks for the best voltage by itself.

## Which way?

Hold right-click on a panel and drag to **tilt its whole row**, towards the side with the terminals. Against a wall it hangs upright.

The sun rises in the east, passes straight overhead and sets in the west. It never stands in the south.

```rig
block: e solar_panel[facing=east,tilt=2] 4 0 0
block: f solar_panel[facing=south] 2 0 0
block: w solar_panel[facing=west,tilt=2] 0 0 0
slider: f.hour 5..19 = 8 | Time of day, h
read: e.light | Tilted east, W/m²
read: f.light | Flat, W/m²
read: w.light | Tilted west, W/m²
caption: Drag the time from dawn to dusk.
```

- **Flat** gets the most over a whole day.
- **To the east or the west** starts earlier or goes on longer. A row each way gives a steady supply from morning to evening.
- A [Sun Tracker](item:voltaic:sun_tracker) turns with the sun and gets about a third more.

## Shade

Every block between a panel and the sun throws a shadow on it, other panels included. Leaves let a little through, glass nearly all.

The cells of a panel are in series, in three strips. **One dark cell stops its whole strip.** The row goes on without it, through the bypass diode behind the strip, but loses the strip's volts.

## What to know

- One panel, with a battery and a charger, keeps about **one 60 W lamp** lit day and night.
- **Heat** costs volts, 0.4 % a degree. In a desert a row gives less than on a cold, clear mountain.
- A battery **the wrong way round**, or a far stronger source, burns the bypass diodes. Right-click with a [Schottky Diode](guide:parts/schottky) to repair it.
- A comparator reads the light on it: 15 is a clear day at noon.
- For AC, put an [Inverter](item:voltaic:inverter) on the battery. Straight on the panels it stops at every cloud, since it can't feel for their best voltage.

```recipe
item: solar_panel, solar_cell
```
