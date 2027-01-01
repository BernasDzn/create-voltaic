[Machines and lights](Machines-and-lights) › Electric railway

**The motor is in the track. Trains without wheels, wires or motors, up to 150 blocks a second.**

A bullet train carries its motors and takes its current from a wire. A maglev train carries **only magnets**. The motor is unrolled along the track: a Maglev Power Station sends current through a Track Connector into the coils under the train, and the train runs along with it.

- **Nothing to hang up.** No contact wire, no posts, no rail bond, no pantograph, no motors. The power goes into the track at one place and reaches 2048 blocks each way.
- **Faster.** It floats, so only the air holds it back, and there is less on it that stands in the wind.
- **Faster through bends.** The guideway holds the train on both sides: 30 blocks/s, where a train on wheels takes 20.

| 3 carriages, stop to stop | Ordinary | Bullet train, 170 kW | Maglev, 235 kW | Maglev, two stations |
|---|---|---|---|---|
| 1000 blocks | 45 s | 31 s | 29 s | 28 s |
| 3000 blocks | 115 s | 62 s | 56 s | 49 s |
| 10000 blocks | 365 s | 157 s | 122 s | 103 s |

It pays on **long ways**. Between two halls of a factory an [electric railway](Electric-railway) does as well and costs less copper.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-maglev-25.png" alt="maglev_power_station, maglev_track">

## The guideway

1. Lay Maglev Track just like Create's train track: bends, slopes and crossings as well. Trains on wheels find no way over it, nor maglev trains over ordinary track.
2. Put a Maglev Track Connector on the ground beside it, **two blocks from the middle** of the track. It turns to the track and lays its shoe on the coils.
3. Put a Maglev Power Station wherever there is room, and join the socket at its back to the connector with Maglev Cable, up to 32 blocks.
4. Bring the station DC, **100 to 2500 V**, to the two terminals on top. Either may be +.
5. Hold right-click on the station and drag to set **the most current that it takes** from the line, 100 A to begin with: what a heavy wire carries for good.

Its lamp lights when its capacitors are full. Look at it with Engineer's Goggles on to see what it takes and how far off its train is, and at the connector for the volts, amps and hertz that go into the track.

The cable can go on from one connector to the next: to a second track, or to a farther place on the same one. No other wire fits the socket, and the cable fits nothing else.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-maglev-41.png" alt="Recipes">

| How | Takes | Makes |
|---|---|---|
| Recipe Sequence, deploy medium copper cable, deploy iron nugget, process in press | Stone Slab, [Medium Copper Cable](Wires), Iron Nugget | Maglev Track |
| Crafting | 4 × Iron Sheet, 3 × IGBT, [Capacitor Bank](Capacitor-Bank), [Heavy Copper Cable](Wires) | Maglev Power Station |
| Crafting | Brass Sheet, Maglev Cable, Andesite Casing | Maglev Track Connector |
| Crafting | 3 × [Heavy Copper Cable](Wires), 2 × Dried Kelp, Iron Sheet | 2 × Maglev Cable |

## The train

Build it as always at a Train Station on maglev track: Train Casing used on the track becomes a **maglev bogey**. Glue, controls, assembly, schedules and signals are Create's.

A bogey is 100 kg, a block 5 kg. More bogeys carry more magnets, and the train pulls away harder. In the driver's seat the goggles show the kilowatts and the distance to the station, or what is missing.

## Volts are speed

The station takes 100 A or what you set. What that is worth depends on the volts:

| Line | Power at 100 A | 3 carriages, 3000 blocks |
|---|---|---|
| 240 V | 23 kW | 112 s, hardly better than without |
| 1200 V | 117 kW | 66 s |
| 2400 V | 235 kW | 56 s |

[Station Dynamos](Station-Dynamo) in series add up their volts. A weak supply does no harm: the station takes what the line can give, before its volts drop by a third.

## Several stations

- **They help each other.** Every station within reach drives the train, and their power adds up. This is the way to more speed once the wires are full.
- **One train each.** The current in the coils has to keep step with *its* train. With two trains under way each has the station nearest to it, and needs one of its own. A train without one runs on as an ordinary Create train.
- **Farther is weaker.** The cable in the track has resistance and inductance. On a long line put a station about every 2000 blocks.

> **Note:** Without power nothing is lost: on its skids it is an ordinary Create train with 28 blocks/s. The same holds for trains in land that nobody has loaded.

## Braking

A braking train is a generator, and the station sends what it makes back to the line, up to the current that you set. A [battery](Lead-Acid-Battery) or another station's train can take it. What nobody takes the station burns in its brake resistor.

> **Tip:** The limit is 150 blocks/s, unless the server sets another. With a short view distance the land appears late at such speeds.

## See also

| | |
|---|---|
| **[Bullet trains](Bullet-trains)** | How to get a train to 70 blocks a second and more. More motors, more volts, less weight, long straights. |
| **[Electric railway](Electric-railway)** | Create trains that start harder, run faster and give power back when they brake. |
| **[Station Dynamo](Station-Dynamo)** | A power station's DC generator, 3 × 3 × 2 blocks. 240 V at 128 RPM, up to 125 A. |
| **[Why high voltage carries far](Why-high-voltage-carries-far)** | The same power at ten times the voltage loses a hundredth in the wire. |
