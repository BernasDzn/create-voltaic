---
title: Maglev trains
icon: maglev_track
items: maglev_track, maglev_power_station, maglev_track_connector, maglev_cable
group: rail
order: 3
summary: The motor is in the track. Trains without wheels, wires or motors, up to 150 blocks a second.
tags: maglev, magnet, levitation, train, fast, speed, guideway, linear motor, transrapid, scmaglev, power station, inverter, bogey
see: machines/bullet_trains, machines/electric_railway, power/station_dynamo, principles/lines
---
A bullet train carries its motors and takes its current from a wire. A maglev train carries **only magnets**. The motor is unrolled along the track: a [Maglev Power Station](item:voltaic:maglev_power_station) sends current through a [Track Connector](item:voltaic:maglev_track_connector) into the coils under the train, and the train runs along with it.

- **Nothing to hang up.** No contact wire, no posts, no rail bond, no pantograph, no motors. The power goes into the track at one place and reaches 2048 blocks each way.
- **Faster.** It floats, so only the air holds it back, and there is less on it that stands in the wind.
- **Faster through bends.** The guideway holds the train on both sides: 30 blocks/s, where a train on wheels takes 20.

| 3 carriages, stop to stop | Ordinary | Bullet train, 170 kW | Maglev, 235 kW | Maglev, two stations |
|---|---|---|---|---|
| 1000 blocks | 45 s | 31 s | 29 s | 28 s |
| 3000 blocks | 115 s | 62 s | 56 s | 49 s |
| 10000 blocks | 365 s | 157 s | 122 s | 103 s |

It pays on **long ways**. Between two halls of a factory an [electric railway](guide:machines/electric_railway) does as well and costs less copper.

```view
block: maglev_power_station[facing=south,lit=true], maglev_track[shape=xo]
```

## The guideway

1. Lay [Maglev Track](item:voltaic:maglev_track) just like Create's train track: bends, slopes and crossings as well. Trains on wheels find no way over it, nor maglev trains over ordinary track.
2. Put a [Maglev Track Connector](item:voltaic:maglev_track_connector) on the ground beside it, **two blocks from the middle** of the track. It turns to the track and lays its shoe on the coils.
3. Put a [Maglev Power Station](item:voltaic:maglev_power_station) wherever there is room, and join the socket at its back to the connector with [Maglev Cable](item:voltaic:maglev_cable), up to 32 blocks.
4. Bring the station DC, **100 to 2500 V**, to the two terminals on top. Either may be +.
5. Hold right-click on the station and drag to set **the most current that it takes** from the line, 100 A to begin with: what a heavy wire carries for good.

Its lamp lights when its capacitors are full. Look at it with [Engineer's Goggles](item:create:goggles) on to see what it takes and how far off its train is, and at the connector for the volts, amps and hertz that go into the track.

The cable can go on from one connector to the next: to a second track, or to a farther place on the same one. No other wire fits the socket, and the cable fits nothing else.

```recipe
item: maglev_track, maglev_power_station, maglev_track_connector, maglev_cable
```

## The train

Build it as always at a [Train Station](item:create:track_station) on maglev track: [Train Casing](item:create:railway_casing) used on the track becomes a **maglev bogey**. Glue, controls, assembly, schedules and signals are Create's.

A bogey is 100 kg, a block 5 kg. More bogeys carry more magnets, and the train pulls away harder. In the driver's seat the goggles show the kilowatts and the distance to the station, or what is missing.

## Volts are speed

The station takes 100 A or what you set. What that is worth depends on the volts:

| Line | Power at 100 A | 3 carriages, 3000 blocks |
|---|---|---|
| 240 V | 23 kW | 112 s, hardly better than without |
| 1200 V | 117 kW | 66 s |
| 2400 V | 235 kW | 56 s |

[Station Dynamos](item:voltaic:station_dynamo) in series add up their volts. A weak supply does no harm: the station takes what the line can give, before its volts drop by a third.

## Several stations

- **They help each other.** Every station within reach drives the train, and their power adds up. This is the way to more speed once the wires are full.
- **One train each.** The current in the coils has to keep step with *its* train. With two trains under way each has the station nearest to it, and needs one of its own. A train without one runs on as an ordinary Create train.
- **Farther is weaker.** The cable in the track has resistance and inductance. On a long line put a station about every 2000 blocks.

> [!NOTE]
> Without power nothing is lost: on its skids it is an ordinary Create train with 28 blocks/s. The same holds for trains in land that nobody has loaded.

## Braking

A braking train is a generator, and the station sends what it makes back to the line, up to the current that you set. A [battery](item:voltaic:lead_acid_battery) or another station's train can take it. What nobody takes the station burns in its brake resistor.

> [!TIP]
> The limit is 150 blocks/s, unless the server sets another. With a short view distance the land appears late at such speeds.
