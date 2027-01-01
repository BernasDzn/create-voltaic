[Nuclear power](Nuclear-power) › Running it

**The rods fall by themselves. The heat does not stop. How long you have, and how to build so that it doesn't matter.**

A breaker trips, a wire burns through, the battery is empty. The magnets let go and the rods fall, as they should. But the pumps stand still too, and the fuel is still hot.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/nuclear-blackout-12.png" alt="Ten times faster than it is. Bring the current back in time and all is well again.">

*Ten times faster than it is. Bring the current back in time and all is well again.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Cut the current. The rods are in, and yet it heats: wait for 73 bar

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/nuclear-blackout-12-b.png" alt="The same circuit, solved">

</details>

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

So put magnets and pumps on **one** bus: when the pumps lose their current, the rods should fall. There is time, but only for someone who knows about it. Put a [buzzer](Buzzer) where it sounds when the voltage is **gone**.

## Build so that it doesn't matter

- **Batteries on the pumps' bus.** Two pumps on 120 V take some 18 A each. Three Lead-Acid Batteries last long enough to find the fault.
- **Generators that feed the same bus.** Even the afterglow of 20 kW gives steam for a while. Put a cut-out [Contactor](Relay-and-Contactor) between dynamo and battery, or the battery turns the dynamo.
- **Keep the loads apart.** What you sell outside goes over its own generator and its own breaker. Then a short in the village costs the village its light, and not you your reactor.
- **A second way to turn a pump.** Create doesn't mind who turns the shaft: a water wheel through a clutch, that redstone lets go of when the bus is dead, needs no current at all.
- **Water over it.** A tank that stands higher does not run down by itself in Create, but a pump on a **hand crank** does work, and it is enough: 20 kW boil off less than a bucket a minute.

> **Tip:** Try it out, on purpose, on the first day: open the breaker with the reactor at low power, and see what still runs.

## Letting a circuit watch

The [gauges](Reactor-Gauge) are made for that. A comparator that looks at *Tubes*, another at *Level*, a relay after them with its contact in the magnets' wire: now the reactor stops before you have understood what is wrong. The [rod keeper](Nuclear-Power-Station#the-rod-keeper) works the rods the same way, with two chips and two relays. A [Voltaic-65](Computers) or a [programmable chip](Board-parts) can do the start-up for you, too.

## See also

| | |
|---|---|
| **[Control Rod Drive](Control-Rod-Drive)** | A motor that draws a bank of control rods, and a magnet that lets go of them the moment the current is gone. |
| **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
| **[Dynamo](Dynamo)** | A small DC generator. Gives 120 V at 128 RPM and up to 20 A. |
| **[Reactor Gauge](Reactor-Gauge)** | A dial on the vessel whose hand slides along a resistance, so that any circuit can read the reactor. |
