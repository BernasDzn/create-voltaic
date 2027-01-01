[Machines to print](Machines-to-print) › The workshop

**A reactor, a boiler with six engines, two lines of 2400 V, and a control room from which to start it.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-nuclear-10.png" alt="Nuclear Power Station, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-nuclear-10-b.png" alt="Nuclear Power Station, opened">

</details>

330 kW of heat, just under 100 kW on the engines' shafts, and everything that cools the reactor runs on the current it makes itself. It is 37 blocks long, 29 deep and 18 high.

## Place it

`/place template voltaic:machines/nuclear`, with the control room to the north. An operator can do that. Or print its schematic. The command brings the water along. A printed station needs it poured into the two basins: into the pool between the pumps and into the tub at the far end of the engine hall. The reactor comes **without fuel**. In creative you need not bring any. Otherwise [make](From-ore-to-fuel) 45 [Fuel Assemblies](From-ore-to-fuel): it also starts with 21.

## Bring it to life

Take the fuel through the engine hall to the reactor, open its window with a right-click and put it in; a shift-click on an empty place puts in all you have. The rest happens in the control room, and signs on the east wall there tell the same story.

1. Switch the breaker **METERS + RODS** on, for without it the meters read nothing. Then **FILL REACTOR** on. Within a quarter of a minute the LEVEL meter goes to 120 V. Switch FILL REACTOR off again, or the rest spills out over the roof.
2. Switch **PUMP A**, **PUMP B** and **BOILER FEED** on, one after another.
3. Switch the knife switch **SCRAM** on. Its lamp comes on: the magnets hold the rods.
4. Push the lever **RODS** forward until RODS OUT shows 15 V, which takes some 12 seconds, and **put it back to the middle**. Nothing reacts yet: a cold core wakes at 25 V.
5. Throw **AUTO** on the rod keeper. It starts the reaction and warms everything up, in about a quarter of an hour. HEAT shows nothing for most of that time. Watch RATE instead: over a quarter of the bus voltage, some 30 V, the reaction is growing.

You have made it when the engines turn, both LINE meters show 2400 V, and HOUSE BUS climbs over 120 V: the batteries are charging.

### Or by hand

It is quicker with the lever, and it is how reactors break. Instead of throwing AUTO at once:

1. Go on with **RODS** from 15 V. Push for a second or two at a time, and wait ten between. Stop when RATE stays at 40 V with the lever in the middle: now the reaction grows by itself.
2. After some minutes HEAT comes up. Lower the rods a bit to hold it at 15 V until WATER shows 65 V.
3. Lever to the middle, and **AUTO** on.

> **Warning:** Never let go of the lever while it points forward. Ten seconds too many break the fuel, and a minute blows up the reactor. If RATE ever goes over 60 V: **SCRAM off**.

> **Note:** The batteries carry all pumps for about an hour. If HOUSE BUS falls under 100 V before the engines turn, switch LIGHTS and PUMP B off, or help them with another source: with flat batteries the pumps stop and the rods fall.

> **Note:** After a SCRAM the rods lie in the core and the drives stand above them, empty. RODS OUT shows 0, whatever you do with the lever, until they have fetched them: AUTO off, for it never goes back for them, SCRAM on, and the lever **all the way back for two minutes**. They stop by themselves at the bottom. Then start as before from step 4.

## The rod keeper

The brass board beside the lever holds the water at what its knob says, between 200 and 280 °C. There is no computer in it, just two comparator chips that look at three gauges:

- **Too cold:** it closes a relay, and all five drives creep outward.
- **Too warm:** the other relay lets them creep in.
- **Growing faster than ten times a minute**, or **too much heat for water this cold:** it waits.
- **Nearly right:** a slow swing on the knob's voltage turns the creeping into nudges, nine seconds apart. The water is a quarter of a minute behind the rods. Without that swing it hunted up and down by twenty degrees.

You want it most in the first half hour. [Xenon](Glossary#xenon) gathers in fresh fuel and swallows neutrons, and with nobody at the rods the station would slowly go cold.

## The building

| Room | There is |
|---|---|
| Control room | the house bus with three batteries, a breaker for everything, the reactor's five meters, SCRAM, the lever and the rod keeper. On the east wall the two lines, each with a breaker and a voltmeter |
| Engine hall | the boiler on eight [heat exchangers](Heat-Exchanger), six Steam Engines, four dynamos, two [alternators](Alternator), and the pumps with their motors |
| Reactor hall | concrete all round, a window in the wall, and the [reactor](Reactor-Vessel) under its rod drives |

## Take the power

Two insulators on the east wall carry **2400 V AC**, up to 40 kVA each. Far away a [transformer](Power-Transformer) makes 120 or 240 V of it. The dynamos feed only the house bus, so nothing that happens on the lines can stop the pumps.

## Try this

- **SCRAM off.** The rods drop, the lamp goes out, and HEAT falls to 6 %. The pumps go on, and the afterglow keeps the water warm.
- Switch **PUMP A** off at full power, and see how the other loop carries on alone.
- Then the real thing, if you dare: open the wire at the batteries. You have about [half an hour](When-the-lights-go-out#how-long-you-have).

## See also

| | |
|---|---|
| **[Nuclear power](Nuclear-power)** | A pressurised-water reactor whose pumps, rods and gauges run on your own circuits. Enormous power, as long as the lights stay on. |
| **[Starting and stopping](Starting-and-stopping)** | From cold water to full steam in ten minutes, and back down without breaking anything. |
| **[When the lights go out](When-the-lights-go-out)** | The rods fall by themselves. The heat does not stop. How long you have, and how to build so that it doesn't matter. |
| **[Power Transformer](Power-Transformer)** | Trades 2400 V for 240 V and back. AC only. 2 × 2 × 2 blocks, 25 kVA. |
