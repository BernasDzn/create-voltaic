---
title: Wires
icon: copper_wire_medium
items: copper_wire_light, copper_wire_medium, copper_wire_heavy
group: wire
order: 1
summary: Three gauges of copper. Each carries so many amps before it glows and burns through.
tags: cable, spool, light, medium, heavy, gauge, ampacity, resistance, burn, melt
see: wiring/wire_cutter, wiring/wire_connector, principles/lines
---
| Spool | Copper | Carries | One ingot makes | For |
|---|---|---|---|---|
| [Light](item:voltaic:copper_wire_light) | 1.5 mm² | 16 A | 16 spools | lamps, relay coils, fields, boards, meters |
| [Medium](item:voltaic:copper_wire_medium) | 6 mm² | 40 A | 4 spools | dynamos and motors, 2400 V lines |
| [Heavy](item:voltaic:copper_wire_heavy) | 25 mm² | 100 A | 1 spool | battery banks, station dynamos, main feeders |

The bare [Contact Wire](item:voltaic:contact_wire), 100 mm² and 400 A, only hangs over [railway tracks](guide:machines/electric_railway). The thick orange [Maglev Cable](item:voltaic:maglev_cable) only joins a power station to a [maglev track](guide:machines/maglev).

## Stringing it

1. Hold a spool and point at a **terminal**, the post itself. It lights up, with its name above your hotbar: **+** red, **−** blue, line and load brass, earth green. The other terminals of the block get a thin outline.
2. Right-click it. A ghost of the wire follows your crosshair and snaps to any terminal you point at: **green** if it fits, **red** if not. Above your hotbar are its length, the spools it takes and what is wrong.
3. Right-click the terminal at the other end. A spool lays 8 m, and one span reaches **24 blocks**.

To give up, right-click the first terminal again, or sneak-right-click the air. To clear a terminal, sneak-right-click it with a spool: every wire on it comes off and drops its copper. For one wire among many, use a [Wire Cutter](item:voltaic:wire_cutter).

> [!NOTE]
> With a spool or a multimeter in hand you never work a switch or a range knob by accident. Use an **empty hand** for those.

## Heat

Copper resists a little, and the longer and thinner the run the more. That costs voltage at the far end and warms the wire, with the **square** of the current: twice the amps, four times the heat. Past 90 °C the insulation is over its rating. Then it glows, smokes, and at about 300 °C it burns through.

```rig
block: src creative_current_source[face=floor,facing=south] 0 0 0 current=5 compliance=200
block: a wire_connector[facing=up] 2 0 0
block: b wire_connector[facing=up] 5 0 0
wire: src.+ a.+ heavy
wire: a.+ b.+ light 24m
wire: b.- a.- heavy
wire: b.+ b.- heavy
wire: a.- src.- heavy
slider: src.current 0..100 = 5 | Current, A
read: src.volts | Volts lost
read: -src.watts | Heat in the wires, W
read: wire2.temperature | Light wire
plot: wire2.temperature | Light wire, °C
span: 30
goal: Burn the light wire through | wire2.burnt > 0
solve: src.current=100 wait=40
caption: 24 m of light wire in the middle, heavy cable everywhere else. Past 16 A it is living on borrowed time.
```

If a wire runs hot, use a thicker gauge, a shorter run, a second wire beside the first, or a [higher voltage](guide:principles/lines).

A server can change the temperature at which wires burn, or turn burning off.
