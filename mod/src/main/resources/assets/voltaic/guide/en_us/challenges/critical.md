---
title: A power station of your own
group: power
order: 10
icon: reactor_vessel
summary: A reactor that runs a generator, and a generator that holds the reactor's rods.
tags: challenge, nuclear, reactor, critical, boiler, steam, station, bootstrap
see: nuclear/index, nuclear/starting, ready/nuclear, nuclear/blackout
---
A power station needs power to start: for its pumps, and for the magnets that hold the rods. A battery gives it that. But from then on it should live on what it makes, or one day the battery is empty, and the lights go out in the worst of places.

```challenge
id: critical
```

- Give the reactor at least 21 [assemblies](item:voltaic:fuel_assembly), water, and a [drive](item:voltaic:rod_drive) on every one of its five places. [Start it slowly](guide:nuclear/starting).
- 100 kW of heat are two levels of a boiler. The boiler wants water at 180 °C and more before it makes any steam.
- Any [dynamo](item:voltaic:dynamo) or [alternator](item:voltaic:alternator) will do for the 2 kW. Turn on something that uses them: a generator with nothing on its wires gives nothing. A battery that charges counts.
- For the third step the magnets must be **on the same wires** as a generator that gives 500 W or more. A dynamo on the battery's bus does it, with a cut-out [contactor](item:voltaic:contactor) between them.
- Keep some distance from the vessel while it runs, or put [concrete](guide:nuclear/radiation) in between.

## ? Show me one that works

The [Nuclear Power Station](guide:ready/nuclear) does all of it. Take away its walls and see how it is wired.

```machine
file: nuclear
room: 13, 1, 2, 35, 9
```
