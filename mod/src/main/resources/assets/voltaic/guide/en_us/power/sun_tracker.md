---
item: sun_tracker
block: sun_tracker[facing=south]
group: generate
order: 8
summary: A solar panel that turns with the sun, from morning to evening.
tags: sun, solar, tracking, axle, motor, photocell, pv, light
see: power/solar_panel, power/solar_charger
terminals:
  +: As on a solar panel.
  -: As on a solar panel.
---
The same panel on an axle. Two photocells on it look a little to either side, and a small motor turns it until both see the same. The motor lives on the panel's own light: no shaft, no redstone.

It earns its keep in the morning and in the evening, when a flat panel sees the sun from the side. Over a clear day it gets **about a third more**.

```rig
block: t sun_tracker[facing=east] 0 0 0
block: f solar_panel[facing=south] 2 0 0
slider: t.hour 5..19 = 12 | Time of day, h
slider: t.rain 0..1 = 0 | Rain
read: t.light | Tracker, W/m²
read: f.light | Flat panel, W/m²
read: t.turned | Turned east, °
plot: t.light 0..1000 | Tracker, W/m²
span: 6
goal: Get twice as much as the flat one | t.light > 2 * f.light and t.light > 300
solve: t.hour=7.2 wait=8
caption: Here it turns in seconds. In the world it has all day.
```

- Its axle must run **north to south**, so it wants its terminals to the east or the west. It is put down that way by itself.
- Trackers beside one another join into a row, like panels. Leave **two blocks free** between rows from east to west, or each throws its shadow on the next one when the sun is low.
- Under clouds all of the sky is equally bright, so it lies flat.
- It turns 60° either way. At night it stays where it is, and swings round at dawn.
