[Machines and lights](Machines-and-lights) › Tesla coils

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-tesla_coil.png" alt="Tesla Coil" width="320" align="right">

**Two tuned circuits that turn 240 V into a quarter of a million. Sparks longer than you are tall, and power without wires.**

Its foot holds a transformer, a capacitor and a wheel of electrodes. Every time two of them pass, the capacitor empties through the flat copper spiral on top. The tall winding in the middle of that spiral rings along, like a bell that is struck, and its volts pile up until the air gives way.

## Building one

1. Place the **Tesla Coil**. It takes 3 x 3 blocks; its front, with the wheel, faces you.
2. Stack **Tesla Windings** on its middle, one to six, and a **Toroid** on top.
3. Bring a **shaft** to the middle of its back.
4. Wire 240 V **AC** to the red and the blue post, with [heavy wire](Wires).
5. Wire the green post to an [Earth Stake](Earthing).
6. **Tune it:** hold right-click on the foot and drag.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-tesla_coil-27.png" alt="Out of tune the two circuits work against each other. Bring them together and the sparks shoot out.">

*Out of tune the two circuits work against each other. Bring them together and the sparks shoot out.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Sparks more than 3 m long

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-tesla_coil-27-b.png" alt="The same circuit, solved">

</details>

## Tuning

The spiral and the capacitor have one pace, the winding and its toroid another. Only when they agree does all the energy of a spark climb to the top. The taller the winding, the slower it rings, and the more turns of the spiral it wants:

| Windings | Rings at | Primary | Sparks at 256 RPM | Its own rail |
|---|---|---|---|---|
| 1 | 93 kHz | 3.1 turns | 4.5 blocks | 3.3 blocks away |
| 2 | 60 kHz | 4.8 | 4.1 | 4.3 |
| 3 | 47 kHz | 6.3 | 3.8 | 5.3 |
| 4 | 38 kHz | 7.6 | 3.6 | 6.3 |
| 5 | 33 kHz | 8.8 | 5.3 | 7.3 |
| 6 | 29 kHz | 10 | 3.3 | 8.3 |

Goggles show both. Set the primary a little **slower** than the winding: sparks are charged air that hangs on the toroid and makes it bigger.

The brass ring round the spiral is a strike rail. A coil of one winding has the longest sparks, but sends many of them over the toroid's edge down to its own rail. **From two windings on** they are free to go elsewhere, and the higher the toroid, the further what it sends reaches.

## Speed is power

The shaft sets how often it fires: 1.6 sparks a second for each RPM. You hear it, too, as a note that climbs with the shaft.

| Shaft | Sparks a second | Takes |
|---|---|---|
| 64 RPM | 102 | 3.4 kW |
| 128 RPM | 205 | 6.2 kW |
| 256 RPM | 410 | 11 kW |

A **redstone signal** on any part of the foot stops it.

## What the sparks do

They go for whatever is near, the nearest first and living things above all.

- **Mobs and people** within reach are slowed and hurt, badly. To guard a place, build it **low**: from one or two windings the sparks reach the ground around the coil, from four they pass overhead.
- **A full suit of metal armour**, chain mail best of all, leads the spark round the body: you can stand in the middle of it and not feel a thing. Leather and diamond don't.
- **Lightning rods** give a redstone pulse when one hits them.
- It lights up the place around it as long as it sparks.

> **Danger:** Stay further away than the goggles say its sparks are long, or wear chain mail. A lever on the foot is within reach of the sparks. Use a Redstone Link.

## Without sparks

Click the toroid with an empty hand and its brass point goes down. A smooth ball that size keeps its charge, so nothing jumps, and all the power stays in the ringing. Now it only **sends**: [Gas Tubes](Gas-Tube) glow around it, and a [Receiving Coil](Receiving-Coil) gives current a dozen blocks away.

## When it does little

| Goggles say | What to do |
|---|---|
| Out of tune | Drag the primary's turns, as they say. |
| No earth | The winding pushes against the ground. Without a stake the sparks are less than half as long. |
| This is direct current | A transformer doesn't pass DC, and draws far too much of it. Use an [Alternator](Alternator) or an [Inverter](Inverter). |
| No supply | Look at the fuse or breaker: it wants up to 60 amps. |

## Terminals

| Terminal | What it is for |
|---|---|
| **line A** | The supply, 240 V AC. It takes 3 to 11 kW. |
| **line B** | The supply's other side. |
| **Earth (frame)** | Foot of the winding, green. Wire it to an Earth Stake. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-tesla_coil-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × Copper Sheet, [Heavy Copper Cable](Wires), [Capacitor Bank](Capacitor-Bank), [Power Transformer](Power-Transformer), [Mercury-Arc Rectifier](Mercury-Arc-Rectifier), 2 × Brass Casing, Spark Gap | Tesla Coil |
| Crafting | 6 × [Light Copper Wire](Wires), 3 × Paper | 2 × Tesla Winding |
| Crafting | 8 × Iron Sheet, Brass Sheet | Toroid |

## See also

| | |
|---|---|
| **[Receiving Coil](Receiving-Coil)** | The other half of a Tesla coil. Catches what it sends and gives 120 V DC, with no wire between them. |
| **[Gas Tube](Gas-Tube)** | A lamp with no wires at all. It glows by itself near a running Tesla coil, on a wall or in your hand. |
| **[Resonance](Resonance)** | A coil and a capacitor hand the same energy back and forth. At their own pace, a tiny push builds up to a large swing. |
| **[Earthing](Earthing)** | Join your network and your machines' frames to the ground, so a fault trips something instead of waiting for you. |
