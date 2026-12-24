---
title: Shorts and fuses
group: more
order: 2
icon: fuse_box
summary: What happens when current finds a way round without doing any work, and the small thing that saves you.
tags: short, fuse, fire, burn, protection, breaker
see: wiring/fuse_box, wiring/circuit_breaker, wiring/wire
---
Amps are volts divided by ohms. A wire straight from + to − is hardly any ohms at all. So a battery sends hundreds of amps through it, and the wire glows, smokes and burns through.

A **fuse** is a piece of wire that you choose to burn first.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: fuse fuse_box[face=wall,facing=south] 2 1 0 rating=20
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 4 0 0
block: sw knife_switch[facing=south] 5 0 1
wall:
wire: bat.+ fuse.line medium
wire: fuse.load lamp.+ medium
wire: lamp.- bat.- medium
wire: lamp.+ sw.line medium
wire: sw.load lamp.- medium
toggle: sw.closed | Somebody drops a wrench across the lamp
read: fuse.amps | Current
goal: Make a short and see the fuse go | fuse.blown > 0
solve: sw.closed=1 wait=2
caption: The switch in front is the wrench. Click the fuse afterwards to put in a new one.
```

- Put a [Fuse Box](item:voltaic:fuse_box) or a [Circuit Breaker](item:voltaic:circuit_breaker) right behind **every** battery and generator.
- Choose it for the **wire**, not for the machine: 16 A for light wire, 40 A for medium, 100 A for heavy.
- A blown fuse is a message. Find the short before you put in the next one.
