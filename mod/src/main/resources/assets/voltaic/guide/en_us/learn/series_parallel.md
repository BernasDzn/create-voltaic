---
title: In a row or side by side
group: more
order: 1
icon: lamp_bulb_120v_100w
summary: Two lamps in one loop share the push. Two lamps in two loops each get all of it.
tags: series, parallel, string, share, divide
see: principles/power, wiring/wire, parts/pot
---
```rig
block: bat lead_acid_battery[facing=south] 0 0 1 charge=80
block: a incandescent_lamp[facing=up,bulb=120v_100w] 2 0 2
block: b incandescent_lamp[facing=up,bulb=120v_100w] 4 0 2
block: c incandescent_lamp[facing=up,bulb=120v_100w] 2 0 0
block: d incandescent_lamp[facing=up,bulb=120v_100w] 4 0 0
wire: bat.+ a.+
wire: a.- b.+
wire: b.- bat.-
wire: bat.+ c.+
wire: c.+ d.+
wire: d.- c.-
wire: c.- bat.-
read: a.volts | Front lamps, V each
read: c.volts | Back lamps, V each
read: a.amps | Through the front pair
read: c.amps + d.amps | Into the back pair
warm: 3
caption: In front, one after the other. At the back, side by side.
```

**In a row** (series) there is one loop. The same current goes through both, and the 120 V is divided between them. Take one bulb out and the other goes dark.

**Side by side** (parallel) each has a loop of its own. Both get 120 V, and the source gives twice the current. This is how you wire **nearly everything**: + to +, − to −, from one to the next.

So why ever in a row?

- To run small things on a large voltage: two 120 V lamps on a 240 V line.
- To hold a current back, as a resistor does in front of an LED.
- For anything that must stop **everything**: switches, fuses.
