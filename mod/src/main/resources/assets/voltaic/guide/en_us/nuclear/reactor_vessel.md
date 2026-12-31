---
item: reactor_vessel
block: reactor_vessel[facing=south]
group: plant
order: 1
zoom: 0.8
summary: Three by three, five high, with room for 45 fuel assemblies. Splits uranium and boils nothing, if all goes well.
tags: reactor, core, criticality, power, fission, pressure, relief valve, neutrons, xenon
see: nuclear/rod_drive, nuclear/heat_exchanger, nuclear/starting, nuclear/fuel
---
It takes 3 x 3 x 5 blocks. A nozzle in the middle of each side at the **foot** lets water in, another **under the lid** lets it out. Any Create pipe fits, and it wants ordinary water.

Right-click it to see its core from above, with all that can be read on it. A Fuel Assembly in the hand goes into the best free place; in the window you choose the place yourself. The lid only comes off when the water is colder than 95 °C and the chain reaction has stopped.

```rig
block: r reactor_vessel[facing=south] 0 0 0 heat=330 water=255
slider: r.rods 0..60 = 25 | Rods out, %
slider: r.asked 0..330 = 330 | Engines take, kW
slider: r.pumped 0..2560 = 2560 | Pumped, kg/s
read: r.heat | Heat
read: r.water | Water
read: r.tubes | Hottest tube
read: r.bars | Pressure
read: r.steam | Into steam
plot: r.heat 0..400 | Heat, kW
span: 240
speed: 8
tall: 230
goal: Let it give no more than 150 kW, without touching the rods | r.heat < 150 and r.rods > 20
solve: r.asked=100 wait=60
caption: A real one of 330 megawatts, eight times faster than it is. Take less steam from it and watch the heat follow by itself.
```

## It holds itself

Set the rods, then ask for less steam. The water comes back warmer, warm water is thinner, and thin water slows fewer neutrons down: the reaction falls off until it makes just what is taken. Ask for more and it climbs again. So **the engines set the power, and the rods only set the temperature** at which that happens. All of this is worked out from the neutrons, piece by piece in 360 pieces of the core. Nothing about it is a rule of the game.

## What the window shows

| | What it means |
|---|---|
| Heat | What the fuel gives off now, with the afterglow. |
| Chain reaction | What the splitting alone gives. From cold it begins with less than a watt and has to grow a millionfold before you feel any of it. |
| Growing by | Powers of ten a minute. 0 is steady, up to 1 is comfortable, over 3 you'd better be quick. |
| Water, hot side | A boiler needs 180 °C and more. Up to 285 °C the valve stays shut. |
| Hottest tube | The steel round the fuel. A few degrees more than the water is healthy. From 800 °C tubes break, from 1200 °C they burn in the steam and make hydrogen. |
| Pumped | What comes back from the pipes. |
| Water level | The yellow line is the top of the fuel. The water must **never** go under it. |

A comparator on it reads its heat, and goggles tell the most important of all this from outside.

## The relief valve

The pipe on the lid opens by itself at 73 bar and lets steam go. You can hold it open in the window or with a **redstone signal** at the lid: that is how you bring down the pressure when the engines take nothing. What goes out as steam is gone, so pump water after it.

## How it ends if it ends badly

| | |
|---|---|
| Tubes over 800 °C | They burst, and what is in the fuel goes out with the steam. [Keep away](guide:nuclear/radiation). |
| Tubes over 1200 °C | They burn. The hydrogen gathers under a roof, and goes off. An open chimney lets it out. |
| Steel over 1400 °C, fuel over 2500 °C | It melts, and eats through the vessel's floor. What is left is Corium. |
| Rods out all at once, all of them | The power doubles many times a second. The fuel turns to vapour, and the vessel bursts. |

> [!DANGER]
> A meltdown breaks blocks. Whoever runs a server can turn that off: `reactorBlasts` in the config.
