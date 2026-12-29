---
title: Electric railway
icon: pantograph
items: pantograph, traction_motor, catenary_bracket, rail_bond, contact_wire
group: rail
order: 1
summary: Create trains that start harder, run faster and give power back when they brake.
tags: train, track, rail, overhead line, catenary, tram, locomotive, pantograph, traction, regenerative, speed
see: machines/bullet_trains, power/station_dynamo, principles/lines
---
An ordinary Create train gathers speed at 3 blocks/s² and stops at 28 blocks/s. Under a live wire, electric motors push as well: with two of them a small train starts half as hard again, runs up to 50 blocks/s, and brakes harder too. Between stations 170 blocks apart it takes 11 seconds instead of 15.

Nothing is lost without power. Where the wire ends or goes dead, it is an ordinary Create train again.

```view
block: catenary_bracket[facing=south], pantograph[facing=east], traction_motor[facing=south], rail_bond[facing=south,far=false]
```

## The line

The current goes out through the wire over the track and comes back through the rails.

1. Put a [Catenary Bracket](item:voltaic:catenary_bracket) on a post, a wall or a girder that stands **two blocks** beside the middle of the track, or under a ceiling above it. Its clamp is then over the middle of the track. It should be **1 to 3 blocks above the foot of the pantograph**.
2. Repeat, at most **32 blocks** apart.
3. Join the clamps with [Contact Wire](item:voltaic:contact_wire). It goes on from the bracket you clicked last, so you can walk along the line.
4. Put a [Rail Bond](item:voltaic:rail_bond) on the ground beside the track. It reaches the nearest rail by itself, and all track joined to that one is joined with it.
5. Bring 240 V DC: one wire to the clamp of any bracket, the other to the rail bond. Either may be +.

## The train

- One [Pantograph](item:voltaic:pantograph) on the roof, over the middle of the track. It goes up and down by itself.
- One [Traction Motor](item:voltaic:traction_motor) or more, anywhere on the train.
- The pantograph holds on to the roof by itself. Glue the motors on, assemble the train at its station and drive or send it as always.

Sit in the train with [Engineer's Goggles](item:create:goggles) on to read the volts, amps and kilowatts, or what is missing.

## What the motors want

| Motor | Needs |
|---|---|
| Each | 240 V and 45 A, up to 72 A for a hard start |
| Works from | 60 V, with less pull |
| At most | 300 V for each motor: 600 V for a train with two |
| Weight | 5 kg a block, 150 kg a bogey |

The controller joins the motors in series to start and side by side to run, as in an old tram. Two motors on 240 V draw up to 35 kW: more than one [Station Dynamo](item:voltaic:station_dynamo) gives. With one dynamo the volts drop while the train starts, and it pulls less.

## A slow far end

The wire has resistance, so on a long line the volts sag under the train and it gets slower towards the end. Feed the line at **a second bracket** further on, or use more volts.

## Braking pays

When the train brakes its motors turn into dynamos and push current back into the wire: about a quarter of what a short run took. It needs somewhere to go. A [battery](item:voltaic:lead_acid_battery) or a second train on the line takes it; with neither, only the brake blocks work.

> [!WARNING]
> The wire is bare and carries the full voltage. A stroke of lightning likes it as well: put a [Surge Arrester](item:voltaic:surge_arrester) at the feed.

> [!NOTE]
> The line sleeps when nobody is near any part of it. Trains out there run on as ordinary ones.

```recipe
item: catenary_bracket, contact_wire, rail_bond, pantograph, traction_motor
```
