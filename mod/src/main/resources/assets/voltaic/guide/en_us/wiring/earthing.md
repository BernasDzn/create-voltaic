---
title: Earthing
item: earth_stake
group: earth
order: 1
summary: Join your network and your machines' frames to the ground, so a fault trips something instead of waiting for you.
tags: ground, earth, stake, frame, fault, shock, neutral, insulation, leakage
see: wiring/earth_leakage_breaker, wiring/lightning, fix/shock
terminals:
  post: The rod. What it touches decides its resistance.
---
A machine's insulation can fail. Rain soaks it a little, standing in water soaks it a lot, and a voltage far beyond its rating flashes it over at once. Its winding then touches its iron frame. What happens next depends on your wiring.

```rig
block: ac creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=240
block: cb circuit_breaker[face=wall,facing=south,open=false] 1 1 0 rating=60 closed=1
block: m induction_motor[facing=south] 4 0 0 load=0.2
block: s1 earth_stake 0 0 1 resistivity=60
block: sw knife_switch[facing=west] 3 0 1
wall:
wire: ac.+ cb.line
wire: cb.load m.+
wire: m.- ac.-
wire: ac.- s1.post light
wire: m.earth sw.line medium
wire: sw.load ac.- medium
toggle: sw.closed | Frame earthed
toggle: m.fault | Broken insulation
toggle: m.touch | Someone touching it
read: m.frame | Frame voltage
read: m.leak | Out of the frame
read: cb.closed | Breaker closed, ?
floor: minecraft:grass_block
warm: 1
goal: Break the motor and have the breaker clear it | cb.tripped > 0
solve: m.fault=1 wait=1
solve: m.fault=0 sw.closed=1 wait=0.5
solve: m.fault=1 wait=3
caption: Break the insulation without the earth wire: the frame sits at mains voltage and nothing trips. Then close the switch first.
```

| The frame is | When the insulation fails |
|---|---|
| not earthed | Nothing trips. The frame waits at the winding's voltage, and whoever touches it is the path to earth. |
| wired to its own stake | A few amps go through the soil. Too little for a fuse, but an [Earth Leakage Breaker](item:voltaic:earth_leakage_breaker) sees it at once. |
| wired back to the earthed neutral | It is a short circuit. The fuse blows. |

## Earth one point of the supply

Wire the − of your dynamo, or one side of your transformer's low winding, to a stake. That carries no current: it only ties your network to the ground's voltage. Leave it out and the *first* fault does nothing, which is safe until there is a second one on the other wire. It also leaves a line in the open to every [thunderstorm](guide:wiring/lightning).

## A good stake

The rod goes down through up to three blocks of diggable ground. Its resistance is that of the soil around it:

- wet clay and marsh mud: a few ohms to tens
- loam: fair
- dry sand and gravel: bad
- rock: thousands of ohms, since it can't go in

Water within 4 blocks helps a lot. Several stakes wired together only add up if they stand a few blocks apart, because close ones share the same soil. A radio's earth uses its stake's real resistance too.

## A shock

Half a milliamp tingles. Past 10 mA of AC you can't let go, and a tenth of an amp for a second can kill. A dry wooden floor insulates you; water does the opposite.

A failed machine stays failed: break it and place it again to rewind it. A soaked one dries out in about ten minutes out of the water.
