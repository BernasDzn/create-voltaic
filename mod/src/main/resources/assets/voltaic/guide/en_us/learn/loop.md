---
title: A circuit is a loop
group: first
order: 2
icon: knife_switch
summary: Out of the plus, through the thing you want to run, back into the minus. Break the loop anywhere and it stops.
tags: circuit, switch, plus, minus, terminals, wire
see: wiring/wire, wiring/knife_switch, learn/first_lamp
---
A shaft pushes in one direction and that is that. Electricity has to come **back**. So everything has at least two terminals, red **+** and blue **−**, and every circuit needs at least two wires.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: sw knife_switch[facing=east] 2 0 0
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 4 0 0
wire: bat.+ sw.line
wire: sw.load lamp.+
wire: lamp.- bat.-
toggle: sw.closed | Knife switch
read: lamp.amps | Current round the loop
goal: Close the loop | lamp.brightness > 0.5
solve: sw.closed=1 wait=2
caption: Click the switch. The dots are the current, going round.
```

- The current is **the same everywhere** in one loop. It doesn't get used up in the lamp; what is used up is the push.
- So it makes no difference to the lamp whether the switch sits before or after it. Put it in the **+** wire all the same: then the lamp is dead when the switch is open, and safe to touch.
- A switch, a fuse and an ammeter sit **in** a wire. They have no + and −, only a **line** and a **load** side.
