---
item: discharge_tube
block: discharge_tube[axis=y,glow=6,colour=light_blue]
group: tesla
order: 3
summary: A lamp with no wires at all. It glows by itself near a running Tesla coil, on a wall or in your hand.
tags: tesla, light, neon, fluorescent, tube, wireless, colour, dye
see: machines/tesla_coil, machines/receiving_coil, machines/lamp
---
A glass tube with a little gas in it. Round a [Tesla Coil](item:voltaic:tesla_coil) the air itself has hundreds of volts on every metre, first one way, then the other, tens of thousands of times a second. That is enough to pull the gas apart and push it to and fro, and it glows.

```rig
block: ac creative_ac_source[face=floor,facing=south] -4 0 0 voltage_rms=240
block: tc tesla_coil[facing=south] 0 0 0 rpm=128 turns=6.3
block: _ secondary_winding 0 1 0
block: _ secondary_winding 0 2 0
block: _ secondary_winding 0 3 0
block: _ toroid 0 4 0
block: stake earth_stake 4 0 0
block: _ discharge_tube[axis=y,colour=red] 3 0 -2
block: _ discharge_tube[axis=y,colour=yellow] 4 0 -2
block: _ discharge_tube[axis=y,colour=lime] 5 0 -2
block: _ discharge_tube[axis=y,colour=cyan] 6 0 -2
block: _ discharge_tube[axis=y,colour=blue] 7 0 -2
wire: ac.+ tc.line_a heavy
wire: ac.- tc.line_b heavy
wire: tc.earth stake.post medium
slider: tc.turns 3..9 = 6.3 | Primary, turns
slider: tc.rpm 0..256 = 128 | Shaft, RPM
read: tc.top | On top, kV
tall: 170
floor: minecraft:grass_block
warm: 2
caption: The tubes are joined to nothing. Detune the coil and they go out, the furthest first.
```

- It reaches **light level 14** within a few blocks of a coil and still glows some fifteen blocks away. A taller coil reaches further.
- **A dye** on the tube gives its glass a coating that glows in that colour. Without one it is violet blue. A broken tube keeps its colour.
- It lies along the side you put it on. A **wrench** turns it.
- **In your hand** it glows as well: walk round a coil with one and you see where its field is.
- It works with the coil's point up or down.

It takes no notice of the coil's sparks and never wears out.
