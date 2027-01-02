---
title: Wiring and protection
summary: String wires, switch and protect them, and keep a broken machine from hurting anyone.
icon: copper_wire_medium
order: 40
groups:
  wire: Wires
  switch: Switches
  protect: Protection
  earth: Earthing
---
Each wire is **one conductor** between two terminals. A circuit is a loop, so everything needs at least two: one out, one back.

- **Sources and loads** have **+** and **−**. Machines with two circuits have two pairs.
- **Inline devices** (switches, fuses, breakers, the ammeter, the resistor bank) have **line** and **load**. They go *into one wire*, normally the + one.
- A terminal takes any number of wires, and everything on one terminal is joined.
- Create's **wrench** turns what you have put down, and its wires stay on their terminals. What hangs on a wall, a lamp and a wire connector turn on the spot, a quarter for each click, so their terminals can face the way the wires run. Sneak-click picks a block up.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: fuse fuse_box[face=wall,facing=south] 1 1 0 rating=5
block: sw knife_switch[facing=east] 2 0 0
block: lamp incandescent_lamp[facing=up,bulb=120v_60w] 4 0 0
wall:
wire: bat.+ fuse.line
wire: fuse.load sw.line
wire: sw.load lamp.+
wire: lamp.- bat.-
toggle: sw.closed | Knife switch
read: lamp.amps | Current
caption: The pattern of nearly every circuit: source, protection, switch, load, and a wire back.
```
