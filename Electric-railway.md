[Machines and lights](Machines-and-lights) › Electric railway

**Create trains that start harder, run faster and give power back when they brake.**

An ordinary Create train gathers speed at 3 blocks/s² and stops at 28 blocks/s. Under a live wire, electric motors push as well: with two of them a small train starts half as hard again, runs up to 50 blocks/s, and brakes harder too. Between stations 170 blocks apart it takes 11 seconds instead of 15.

Nothing is lost without power. Where the wire ends or goes dead, it is an ordinary Create train again.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-electric_railway-15.png" alt="catenary_bracket, pantograph, traction_motor, rail_bond">

## The line

The current goes out through the wire over the track and comes back through the rails.

1. Put a Catenary Bracket on a post, a wall or a girder that stands **two blocks** beside the middle of the track, or under a ceiling above it. Its clamp is then over the middle of the track. It should be **1 to 3 blocks above the foot of the pantograph**.
2. Repeat, at most **32 blocks** apart.
3. Join the clamps with Contact Wire. It goes on from the bracket you clicked last, so you can walk along the line.
4. Put a Rail Bond on the ground beside the track. It reaches the nearest rail by itself, and all track joined to that one is joined with it.
5. Bring 240 V DC: one wire to the clamp of any bracket, the other to the rail bond. Either may be +.

## The train

- One Pantograph on the roof, over the middle of the track. It goes up and down by itself.
- One Traction Motor or more, anywhere on the train.
- The pantograph holds on to the roof by itself. Glue the motors on, assemble the train at its station and drive or send it as always.

Sit in the train with Engineer's Goggles on to read the volts, amps and kilowatts, or what is missing.

## What the motors want

| Motor | Needs |
|---|---|
| Each | 240 V and 45 A, up to 72 A for a hard start |
| Works from | 60 V, with less pull |
| At most | 300 V for each motor: 600 V for a train with two |
| Weight | 5 kg a block, 150 kg a bogey |

The controller joins the motors in series to start and side by side to run, as in an old tram. Two motors on 240 V draw up to 35 kW: more than one [Station Dynamo](Station-Dynamo) gives. With one dynamo the volts drop while the train starts, and it pulls less.

## A slow far end

The wire has resistance, so on a long line the volts sag under the train and it gets slower towards the end. Feed the line at **a second bracket** further on, or use more volts.

## Braking pays

When the train brakes its motors turn into dynamos and push current back into the wire: about a quarter of what a short run took. It needs somewhere to go. A [battery](Lead-Acid-Battery) or a second train on the line takes it; with neither, only the brake blocks work.

> **Warning:** The wire is bare and carries the full voltage. A stroke of lightning likes it as well: put a [Surge Arrester](Surge-Arrester) at the feed.

> **Note:** The line sleeps when nobody is near any part of it. Trains out there run on as ordinary ones.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-electric_railway-62.png" alt="Recipes">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × White Terracotta, 3 × Iron Ingot | 4 × Catenary Bracket |
| Crafting | 4 × Copper Ingot, Iron Sheet, Stick | 4 × Contact Wire |
| Crafting | Copper Sheet, [Heavy Copper Cable](Wires), Iron Ingot | Rail Bond |
| Crafting | 3 × Copper Sheet, Iron Ingot, 2 × White Terracotta, Iron Sheet | Pantograph |
| Crafting | 4 × Iron Ingot, 3 × [Medium Copper Cable](Wires), [DC Motor](DC-Motor), Large Cogwheel | Traction Motor |

## See also

| | |
|---|---|
| **[Bullet trains](Bullet-trains)** | How to get a train to 70 blocks a second and more. More motors, more volts, less weight, long straights. |
| **[Station Dynamo](Station-Dynamo)** | A power station's DC generator, 3 × 3 × 2 blocks. 240 V at 128 RPM, up to 125 A. |
| **[Why high voltage carries far](Why-high-voltage-carries-far)** | The same power at ten times the voltage loses a hundredth in the wire. |
