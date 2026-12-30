---
title: Catch the sun
group: power
order: 8
icon: solar_panel
summary: Charge a battery with nothing but daylight.
tags: challenge, solar, panel, sun, battery, charge, day
see: power/solar_panel, power/solar_charger, power/battery
---
No wheel, no fire, no fuel. This one waits for daylight and an open sky.

```challenge
id: sun
```

- Panels put down **side by side** join into a row. One gives 37 V, and a 120 V battery wants more than its own volts to take a charge.
- Wire the two **ends** of the row: + to the battery's +, − to its −.
- A shadow on one cell costs a third of a panel. Goggles show how much a panel loses to shade.
- With a [Solar Charger](item:voltaic:solar_charger) between them any row of two panels or more will do.

## ? Show me one that works

```rig
block: a solar_panel[facing=south,plus=true] 0 0 0
block: b solar_panel[facing=south,plus=true,minus=true] 1 0 0
block: c solar_panel[facing=south,plus=true,minus=true] 2 0 0
block: d solar_panel[facing=south,minus=true] 3 0 0
block: bat lead_acid_battery[facing=south] 5 0 0 charge=50
block: lamp incandescent_lamp[facing=up,bulb=120v_60w] 7 0 0
wire: d.+ bat.+ medium
wire: a.- bat.- medium
wire: bat.+ lamp.+
wire: bat.- lamp.-
slider: a.hour 5..19 = 7 | Time of day, h
read: d.amps | From the panels, A
read: -bat.amps | Into the battery, A
read: lamp.brightness * 100 | Lamp, %
warm: 3
goal: Charge the battery, lamp and all | bat.amps < -1
solve: a.hour=12 wait=3
caption: Four panels for a battery of 120 V.
```
