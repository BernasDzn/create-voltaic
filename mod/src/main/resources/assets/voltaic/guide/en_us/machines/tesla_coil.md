---
item: tesla_coil
items: secondary_winding, toroid
block: tesla_coil[facing=south]
height: 1
group: tesla
order: 1
summary: Two tuned circuits that turn 240 V into a quarter of a million. Sparks longer than you are tall, and power without wires.
tags: tesla, spark, lightning, resonance, high voltage, mob, trap, wireless, winding, toroid, primary
see: machines/receiving_coil, machines/discharge_tube, principles/resonance, wiring/earthing
terminals:
  line_a: The supply, 240 V AC. It takes 3 to 11 kW.
  line_b: The supply's other side.
  earth: Foot of the winding, green. Wire it to an Earth Stake.
---
Its foot holds a transformer, a capacitor and a wheel of electrodes. Every time two of them pass, the capacitor empties through the flat copper spiral on top. The tall winding in the middle of that spiral rings along, like a bell that is struck, and its volts pile up until the air gives way.

## Building one

1. Place the **Tesla Coil**. It takes 3 x 3 blocks; its front, with the wheel, faces you.
2. Stack **Tesla Windings** on its middle, one to six, and a **Toroid** on top.
3. Bring a **shaft** to the middle of its back.
4. Wire 240 V **AC** to the red and the blue post, with [heavy wire](guide:wiring/wire).
5. Wire the green post to an [Earth Stake](item:voltaic:earth_stake).
6. **Tune it:** hold right-click on the foot and drag.

```rig
block: ac creative_ac_source[face=floor,facing=south] -4 0 0 voltage_rms=240
block: tc tesla_coil[facing=south] 0 0 0 rpm=128 turns=4.4
block: _ secondary_winding 0 1 0
block: _ secondary_winding 0 2 0
block: _ secondary_winding 0 3 0
block: _ toroid 0 4 0
block: shaft create:shaft[axis=z] 0 0 -1
block: stake earth_stake 4 0 0
wire: ac.+ tc.line_a heavy
wire: ac.- tc.line_b heavy
wire: tc.earth stake.post medium
spin: shaft = tc.rpm
slider: tc.turns 3..9 = 4.4 | Primary, turns
slider: tc.rpm 0..256 = 128 | Shaft, RPM
read: tc.tank | Primary, kHz
read: tc.winding | Winding, kHz
read: tc.top | On top, kV
read: tc.spark | Sparks, m
read: tc.watts | Takes, W
tall: 200
floor: minecraft:grass_block
zoom: 0.9
warm: 2
goal: Sparks more than 3 m long | tc.spark > 3
solve: tc.turns=6.3 wait=4
caption: Out of tune the two circuits work against each other. Bring them together and the sparks shoot out.
```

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

[Goggles](item:create:goggles) show both. Set the primary a little **slower** than the winding: sparks are charged air that hangs on the toroid and makes it bigger.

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

> [!DANGER]
> Stay further away than the goggles say its sparks are long, or wear chain mail. A lever on the foot is within reach of the sparks. Use a Redstone Link.

## Without sparks

Click the toroid with an empty hand and its brass point goes down. A smooth ball that size keeps its charge, so nothing jumps, and all the power stays in the ringing. Now it only **sends**: [Gas Tubes](item:voltaic:discharge_tube) glow around it, and a [Receiving Coil](item:voltaic:receiving_coil) gives current a dozen blocks away.

## When it does little

| Goggles say | What to do |
|---|---|
| Out of tune | Drag the primary's turns, as they say. |
| No earth | The winding pushes against the ground. Without a stake the sparks are less than half as long. |
| This is direct current | A transformer doesn't pass DC, and draws far too much of it. Use an [Alternator](item:voltaic:alternator) or an [Inverter](item:voltaic:inverter). |
| No supply | Look at the fuse or breaker: it wants up to 60 amps. |
