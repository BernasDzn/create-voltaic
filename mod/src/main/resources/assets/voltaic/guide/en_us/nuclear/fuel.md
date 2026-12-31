---
title: From ore to fuel
item: fuel_assembly
items: uranium_ore, deepslate_uranium_ore, raw_uranium, yellowcake, enriched_uranium, fuel_pellets
group: fuel
order: 1
summary: Uranium ore, yellowcake, a magnet that sorts atoms, pellets, tubes. All of it on Create's machines and yours.
tags: uranium, ore, enrichment, yellowcake, pellets, calutron, fuel, assembly, spent
see: nuclear/reactor_vessel, machines/electrodes, machines/electromagnet, nuclear/geiger_counter
---
Uranium lies between bedrock and height 32, in small nests. A [Geiger Counter](item:voltaic:geiger_counter) hears it before you see it. It takes an iron pickaxe.

1. **Crush** raw uranium in Create's Crushing Wheels.
2. **Yellowcake:** mix three of it with Soda Ash and 500 mB of water in a **heated** basin.
3. **Enrich it:** three yellowcake in a basin under [Electrodes](item:voltaic:electrodes), with an [Electromagnet](item:voltaic:electromagnet) right beside the basin.
4. **Pellets:** press the enriched uranium in a **superheated** basin. One gives three.
5. **Assembly:** five pellets and four iron sheets.

```recipe
item: yellowcake, enriched_uranium, fuel_pellets, fuel_assembly
```

## The magnet that sorts atoms

Of all uranium only one atom in 140 splits easily, and it differs from the rest by a hundredth of its weight. In a strong field both fly in circles, the light one in a slightly smaller circle, and so they can be caught apart. This is how the first of it was made, with magnets as big as houses.

The basin does it as long as the magnet beside it has **0.3 tesla** or more, on any side. It takes 2400 coulombs, a minute at 40 amps. The electrodes and the magnet both want [heavy current](item:voltaic:lead_acid_battery): here a station of your own pays for itself before it runs.

## How much you need

| Assemblies | |
|---|---|
| 10, in a cluster in the middle | the least that keep a reaction going, with all rods out and in cold water |
| 21 | carry six engines, for half as long |
| 45 | the full core. Its heat is spread over more tubes, so it carries all eighteen |

A full core gives 330 kW for **some 500 hours**. The assembly's bar shows what is left, and so does the window under *Fuel left*. Those in the middle go first: every so often put them outside, and the fresh ones in the middle.

As it burns, uranium also turns into plutonium, which splits as well. By the end about half of the heat comes from that.

> [!DANGER]
> Fresh assemblies are harmless in the hand. Those that have run are not, for hours after. Let the reactor stand a while before you open it, put them into a chest behind concrete, and don't carry them in your pockets.
