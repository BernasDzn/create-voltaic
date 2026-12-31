---
item: receiving_coil
block: receiving_coil[facing=south]
group: tesla
order: 2
summary: The other half of a Tesla coil. Catches what it sends and gives 120 V DC, with no wire between them.
tags: tesla, wireless, power, resonance, receiver, charger
see: machines/tesla_coil, machines/discharge_tube, principles/resonance, power/battery
terminals:
  +: Red post, up to about 130 V DC.
  -: Blue post.
  earth: At the back. Wire it to an Earth Stake.
---
Two bells of the same pitch: strike one, and the other starts to hum. Put **as many windings** on it as the sending coil has, and a toroid, and it rings along with it. The thick copper turns at its foot take the power off, a rectifier makes direct current of it.

```rig
block: ac creative_ac_source[face=floor,facing=south] -8 0 0 voltage_rms=240
block: tc tesla_coil[facing=south] -4 0 0 rpm=128 turns=4
block: _ secondary_winding -4 1 0
block: _ secondary_winding -4 2 0
block: _ secondary_winding -4 3 0
block: _ toroid[point=false] -4 4 0
block: s1 earth_stake -1 0 1
block: rx receiving_coil[facing=south] 4 0 0
block: _ secondary_winding 4 1 0
block: _ secondary_winding 4 2 0
block: _ secondary_winding 4 3 0
block: _ toroid[point=false] 4 4 0
block: s2 earth_stake 3 0 -1
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 6 0 1
wire: ac.+ tc.line_a heavy
wire: ac.- tc.line_b heavy
wire: tc.earth s1.post medium
wire: rx.earth s2.post medium
wire: rx.+ lamp.+ medium
wire: rx.- lamp.- medium
slider: tc.turns 3..9 = 4 | Primary, turns
slider: rx.ratio 0..5 = 0 | Step of the tap
read: tc.top | Sender's top, kV
read: rx.volts | Received, V
read: rx.watts | Received, W
tall: 170
yaw: -14
pitch: 16
floor: minecraft:grass_block
warm: 3
goal: Light the lamp without a wire | rx.watts > 70
solve: tc.turns=5.9 wait=5
caption: Nothing joins the two but the air and the ground. Turn the primary until both ring alike.
```

## How much

A coil of three windings at 128 RPM, its point down, and a load of 60 ohms:

| Apart | Best tap | Gives |
|---|---|---|
| 4 blocks | 40 to 1 | 390 W |
| 8 blocks | 40 to 1 | 380 W |
| 16 blocks | 12 to 1 | 360 W |
| 24 blocks | 5 to 1 | 240 W |
| 32 blocks | 5 to 1 | 50 W |

That is a few percent of what the sender takes. The rest warms wires and earth. It is for places a wire can't go: a lamp on an island, a battery that fills by itself, something that moves.

**The tap** steps the volts down. Hold right-click on the foot and drag: near the sender choose more, far away less.

- Up to four receivers share what one coil sends, within 48 blocks.
- A sender that **sparks** loses its power to the air and sends far less. Put its point down.
- A receiver with another number of windings than the sender catches next to nothing. Two pairs of different height can work side by side.
- Give it a stake of its own.

> [!TIP]
> A [battery](guide:power/battery) on it evens out what comes in, and takes over when the sender stops.
