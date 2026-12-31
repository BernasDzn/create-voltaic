---
title: Nuclear Power Station
group: work
order: 11
icon: reactor_vessel
summary: A reactor, a boiler with six engines, two lines of 2400 V, and a control room from which to start it.
tags: nuclear, reactor, power plant, steam, control room, rods, turbine, alternator, high voltage, big, hall, rod keeper
see: nuclear/index, nuclear/starting, nuclear/blackout, power/transformer
---
```machine
file: nuclear
room: 13, 1, 2, 35, 9
yaw: 24
```

330 kW of heat, just under 100 kW on the engines' shafts, and everything that cools the reactor runs on the current it makes itself. It is 37 blocks long, 29 deep and 18 high.

## Place it

`/place template voltaic:machines/nuclear`, with the control room to the north. An operator can do that. Or print its schematic. Then pour water into the two basins: into the pool between the pumps and into the tub at the far end of the engine hall. The reactor comes **without fuel**. In creative take 45 [Fuel Assemblies](item:voltaic:fuel_assembly) from the menu. Otherwise [make them](guide:nuclear/fuel): it also starts with 21.

## Bring it to life

Take the fuel through the engine hall to the reactor, open its window with a right-click and put it in. The rest happens in the control room, and signs on the east wall there tell the same story.

1. Close the breakers **REACTOR** and **FILL REACTOR**. Within a quarter of a minute the LEVEL meter goes to 120 V. Open FILL REACTOR again.
2. Close **PUMP A**, **PUMP B** and **BOILER FEED**, one after another.
3. Close the knife switch **SCRAM**. Its lamp comes on: the magnets hold the rods.
4. Push the lever **RODS** forward. Pull it back to the middle when RATE goes over 30 V: now the reaction grows by itself.
5. Let HEAT come up to 15 V, and keep it there with the lever until WATER shows 65 V. That takes some minutes.
6. Lever to the middle, and throw **AUTO** on the rod keeper. It does the rest.

You have made it when the engines turn, both LINE meters show 2400 V, and HOUSE BUS climbs over 120 V: the batteries are charging.

> [!TIP]
> In a hurry to see it? AUTO also works from cold water, with nobody at the lever. It only takes its time.

## The rod keeper

The brass board beside the lever holds the water at what its knob says, between 200 and 280 °C. There is no computer in it, just two comparator chips that look at three gauges:

- **Too cold:** it closes a relay, and all five drives creep outward.
- **Too warm:** the other relay lets them creep in.
- **Growing faster than ten times a minute**, or **too much heat for water this cold:** it waits.
- **Nearly right:** a slow swing on the knob's voltage turns the creeping into nudges, nine seconds apart. The water is a quarter of a minute behind the rods. Without that swing it hunted up and down by twenty degrees.

You want it most in the first half hour. [Xenon](guide:glossary/index#xenon) gathers in fresh fuel and swallows neutrons, and with nobody at the rods the station would slowly go cold.

## The building

| Room | There is |
|---|---|
| Control room | the house bus with three batteries, a breaker for everything, the reactor's five meters, SCRAM, the lever and the rod keeper. On the east wall the two lines, each with a breaker and a voltmeter |
| Engine hall | the boiler on eight [heat exchangers](item:voltaic:heat_exchanger), six Steam Engines, four dynamos, two [alternators](item:voltaic:alternator), and the pumps with their motors |
| Reactor hall | concrete all round, a window in the wall, and the [reactor](item:voltaic:reactor_vessel) under its rod drives |

## Take the power

Two insulators on the east wall carry **2400 V AC**, up to 40 kVA each. Far away a [transformer](item:voltaic:power_transformer) makes 120 or 240 V of it. The dynamos feed only the house bus, so nothing that happens on the lines can stop the pumps.

## Try this

- **Open SCRAM.** The rods drop, the lamp goes out, and HEAT falls to 6 %. The pumps go on, and the afterglow keeps the water warm.
- Open **PUMP A** at full power, and see how the other loop carries on alone.
- Then the real thing, if you dare: open the wire at the batteries. You have about [half an hour](guide:nuclear/blackout#how-long-you-have).
