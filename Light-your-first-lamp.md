[Lessons](Lessons) › The first hour

**The same loop in the world, from a water wheel.**

## What to make

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/learn-first_lamp-12.png" alt="Recipes">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Copper Ingot, 2 × Iron Ingot, 2 × Shaft, Andesite Casing | [Dynamo](Dynamo) |
| Crafting | Iron Nugget, 2 × Copper Ingot, Andesite Alloy, Iron Bars | [Lamp Socket](Lamp-Socket) |
| Crafting | 5 × Glass Pane, Iron Nugget, Copper Nugget | 2 × [Light Bulb (120 V 100 W)](Lamp-Socket) |
| Crafting | Copper Ingot, Stick | 16 × [Light Copper Wire](Wires) |

One copper ingot makes 16 spools of light wire. Every wire takes a spool of its own, and a lamp takes two wires. A [Knife Switch](Knife-Switch) is worth having too.

## Put it together

1. **Turn a shaft at 128 RPM.** A water wheel is slow, so gear it up: each large cog driving a small one doubles the speed. A [Dynamo](Dynamo) makes 120 V at 128 RPM and next to nothing below 80. Which way it turns makes no difference.
2. **Set the dynamo down** with its shaft end on yours.
3. **Set the lamp socket down** and put the bulb in with a right-click.
4. **String the wires.** Hold the spool and point at the dynamo's red post, its **+**: it lights up. Right-click it, then point at the lamp's **+** and right-click that. Do the same from **−** to **−**.
5. It glows. The dynamo needs a few seconds to build up.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/learn-first_lamp-29.png" alt="This is what a shaft that is too slow looks like. Speed it up.">

*This is what a shaft that is too slow looks like. Speed it up.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Get the lamp to full brightness

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/learn-first_lamp-29-b.png" alt="The same circuit, solved">

</details>

## How much will it run?

**1 SU of stress is 1 watt.** A dynamo takes about 70 for its own field and hands on the rest:

| On the shaft | Gives | Runs |
|---|---|---|
| Water Wheel | 256 SU | one 100 W lamp |
| Large Water Wheel | 512 SU | four of them |
| Windmill with 32 sails | 2048 SU | a [heater](Electric-Heater) turned half down, and the lamps |

Ask for more and nothing breaks: the dynamo slips on its shaft, the voltage sags and the lamps go dim. Goggles on the dynamo say so. For a heavy load now and then, put a [battery](When-the-wind-drops) beside it.

## Wrong wire?

Hold a [Wire Cutter](Wire-Cutter) and aim anywhere along the wire: it lights up. Right-click and the copper comes back to you.

> **Warning:** At 256 RPM the dynamo gives twice its voltage, and four times the heat in the bulb. It will be bright, and short.

## See also

| | |
|---|---|
| **[Dynamo](Dynamo)** | A small DC generator. Gives 120 V at 128 RPM and up to 20 A. |
| **[Lamp Socket](Lamp-Socket)** | A socket and five bulbs. A real filament that glows, dims and wears out. |
| **[Wires](Wires)** | Three gauges of copper. Each carries so many amps before it glows and burns through. |
