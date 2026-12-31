---
item: arc_furnace
block: arc_furnace[facing=south]
group: heat
order: 3
summary: Smelts two items a second on 2400 V AC, and melts old iron and gold gear back into metal. 3 × 2 × 2 blocks.
tags: smelting, blasting, recycling, steel, arc, multiblock, furnace
see: power/alternator, power/capacitor_bank
terminals:
  +: 2400 V AC, at the foot of the masts. Red cap.
  -: The other side. Blue cap.
  earth: The shell.
---
It takes anything with a blasting recipe, and iron or gold tools, armour and horse armour, which come back as most of their metal. No fuel: 30 kW of arc. It also melts a [Silica Charge](item:voltaic:silica_charge) into [silicon](guide:boards/chip_making).

**Right-click with ore or gear** to load it, with an empty hand to take the metal. Funnels and arms work on any part of it.

It goes on the ground with its spout facing you, and fills three blocks wide, two high and two deep. The wrench turns it if there is room.

```rig
block: alt alternator[facing=south] 0 0 0 rpm=128
block: arc arc_furnace[facing=south] 5 0 0
wire: alt.line_a arc.+ medium
wire: alt.line_b arc.- medium
toggle: arc.melting | Something to melt
read: alt.watts | Alternator output
read: arc.amps | Furnace current
read: alt.volts | Line
plot: arc.amps 0..10 | Furnace current, A
span: 6
warm: 8
tall: 210
caption: The arc wanders, and the current with it. Lamps on the same line flicker.
```

Its power factor is about 0.75. A [Capacitor Bank](item:voltaic:capacitor_bank) beside it takes a quarter of the current off the line and the alternator.
