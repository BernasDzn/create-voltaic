---
title: When the lights go out
icon: lead_acid_battery
group: run
order: 2
summary: The rods fall by themselves. The heat does not stop. How long you have, and how to build so that it doesn't matter.
tags: blackout, decay heat, emergency, battery, backup, interlock, trip, station blackout, automation
see: nuclear/rod_drive, power/battery, power/dynamo, nuclear/reactor_gauge
---
A breaker trips, a wire burns through, the battery is empty. The magnets let go and the rods fall, as they should. But the pumps stand still too, and the fuel is still hot.

```rig
block: r reactor_vessel[facing=south] 0 0 0 heat=330 water=250
block: d0 rod_drive[facing=south] 0 5 0
block: d1 rod_drive[facing=south] 1 5 0
block: d2 rod_drive[facing=south] 0 5 1
block: d3 rod_drive[facing=south] -1 5 0
block: d4 rod_drive[facing=south] 0 5 -1
block: bat creative_dc_source[face=floor,facing=south] -5 0 2 voltage=120
block: sw knife_switch[facing=south,open=false] -3 0 2
block: pump dc_motor[facing=east] 4 0 2
wire: bat.+ sw.line heavy
wire: sw.load pump.armature+ heavy
wire: pump.armature- bat.- heavy
wire: sw.load d2.magnet_a
wire: bat.- d2.magnet_b
wire: d2.magnet_a d0.magnet_a
wire: d2.magnet_b d0.magnet_b
wire: d0.magnet_a d1.magnet_a
wire: d0.magnet_b d1.magnet_b
wire: d0.magnet_a d3.magnet_a
wire: d0.magnet_b d3.magnet_b
wire: d0.magnet_a d4.magnet_a
wire: d0.magnet_b d4.magnet_b
toggle: sw.closed | Current
read: r.heat | Heat
read: r.rods | Rods out
read: r.flow | Pumped
read: r.water | Water
read: r.bars | Pressure
read: r.level | Water in it
read: r.tubes | Hottest tube
plot: r.bars 0..80 | Pressure, bar
span: 300
speed: 10
warm: 2
tall: 260
goal: Cut the current. The rods are in, and yet it heats: wait for 73 bar | r.rods < 1 and r.bars > 72
solve: sw.closed=0 wait=260
caption: Ten times faster than it is. Bring the current back in time and all is well again.
```

## How long you have

The water comes to a boil within a minute or two. At 73 bar the valve opens, and from then on it blows off over the roof. When so much has gone that the fuel stands out of what is left, only steam cools it. How fast that goes depends on what it made before:

| It made | Fuel comes out of the water | Tubes break | Hole in the floor |
|---|---|---|---|
| 330 kW, six engines | after half an hour | hours | |
| 330 kW, from only 21 assemblies | after half an hour | hours | |
| 980 kW, eighteen engines | **after 3 minutes** | 25 minutes | 53 minutes |

And if the pumps stop while the **rods stay out**, because their magnets hang on another battery:

| It made | Fuel comes out of the water | Tubes break | Hole in the floor |
|---|---|---|---|
| 330 kW, six engines | after 13 minutes | hours | |
| 330 kW, from only 21 assemblies | after 9 minutes | over an hour | |
| 980 kW, eighteen engines | **after half a minute** | 15 minutes | 39 minutes |

So put magnets and pumps on **one** bus: when the pumps lose their current, the rods should fall. There is time, but only for someone who knows about it. Put a [buzzer](guide:parts/buzzer) where it sounds when the voltage is **gone**.

## Build so that it doesn't matter

- **Batteries on the pumps' bus.** Two pumps on 120 V take some 18 A each. Three Lead-Acid Batteries last long enough to find the fault.
- **Generators that feed the same bus.** Even the afterglow of 20 kW gives steam for a while. Put a cut-out [Contactor](item:voltaic:contactor) between dynamo and battery, or the battery turns the dynamo.
- **Keep the loads apart.** What you sell outside goes over its own generator and its own breaker. Then a short in the village costs the village its light, and not you your reactor.
- **A second way to turn a pump.** Create doesn't mind who turns the shaft: a water wheel through a clutch, that redstone lets go of when the bus is dead, needs no current at all.
- **Water over it.** A tank that stands higher does not run down by itself in Create, but a pump on a **hand crank** does work, and it is enough: 20 kW boil off less than a bucket a minute.

> [!TIP]
> Try it out, on purpose, on the first day: open the breaker with the reactor at low power, and see what still runs.

## Letting a circuit watch

The [gauges](item:voltaic:reactor_gauge) are made for that. A comparator that looks at *Tubes*, another at *Level*, a relay after them with its contact in the magnets' wire: now the reactor stops before you have understood what is wrong. The [rod keeper](guide:ready/nuclear#the-rod-keeper) works the rods the same way, with two chips and two relays. A [Voltaic-65](guide:computers/index) or a [programmable chip](guide:parts/index) can do the start-up for you, too.
