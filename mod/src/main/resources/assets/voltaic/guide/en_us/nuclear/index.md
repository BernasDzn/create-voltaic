---
title: Nuclear power
summary: A pressurised-water reactor whose pumps, rods and gauges run on your own circuits. Enormous power, as long as the lights stay on.
icon: reactor_vessel
order: 35
tags: nuclear, atomic, reactor, uranium, power plant, fission, station
groups:
  plant: The plant
  run: Running it
  fuel: Fuel
---
One reactor drives a Create boiler of eighteen levels, without a blaze burner in sight, and its fuel lasts for hundreds of hours. What it asks in return is **water that never stops moving**. The pumps that move it hang on your wires, and so do the magnets that hold the control rods.

```machine
file: nuclear
room: 13, 1, 2, 35, 9
```

You can [print this station](guide:ready/nuclear) and start it from its control room.

## What a plant is made of

1. The [Reactor Vessel](item:voltaic:reactor_vessel) with uranium in it heats water.
2. Create's own **pipes and Mechanical Pumps** carry that water out at the top, and back in at the foot.
3. On the way it goes through [Heat Exchangers](item:voltaic:heat_exchanger) under a **Create boiler**. Steam Engines on the boiler turn your generators.
4. [Rod Drives](item:voltaic:rod_drive) on the lid draw the control rods out, to make more heat, and hold them there with a magnet.
5. [Reactor Gauges](item:voltaic:reactor_gauge) bring what happens inside out onto a wire: for a meter, a relay, or a circuit board that runs the whole thing.

## Why the blackout is the danger

A coal fire that is not fed goes out. Uranium that has been running keeps glowing after the last neutron, for what it has split goes on decaying: 6 % of full power in the first moment, 2 % after ten minutes. In a big plant that is enough to boil the water away and melt everything. So the one thing that must never happen is that the pumps stop for long. [What to do about that](guide:nuclear/blackout).

> [!IMPORTANT]
> One watt in the game stands for a kilowatt of the real thing: the reactor whose heat reads 330 kW here is a real one of 330 megawatts, and behaves like it. Things that take a reactor days, such as burning up its fuel, go 72 times faster, as the game's day does.

```cards
pages: nuclear/starting, nuclear/blackout, nuclear/fuel, nuclear/radiation, challenges/critical
```
