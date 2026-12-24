---
title: A power station and a village
group: power
order: 2
icon: alternator
summary: One big engine, a 2400 V line, and as many villages as you like.
tags: grid, network, alternator, transformer, line, steam engine, distribution
see: power/alternator, power/transformer, power/rectifier, principles/lines
---
**At the station**

1. A steam engine or large water wheels on an [Alternator](item:voltaic:alternator), geared to **128 RPM**: 2400 V, 50 Hz, up to 40 kW.
2. A [Circuit Breaker](item:voltaic:circuit_breaker) right behind it.
3. An [Earth Stake](item:voltaic:earth_stake) on the − side, so that a fault in a machine far away trips something.

**On the way**

Medium cable on [Wire Connectors](item:voltaic:wire_connector), every 24 blocks at most. At 2400 V light wire does too, up to 16 A.

**In the village**

4. A [Power Transformer](item:voltaic:power_transformer): 2400 V in, 240 V out.
5. A breaker for each street.
6. [Induction Motors](item:voltaic:induction_motor) and 240 V lamps straight onto it.
7. A [Mercury-Arc Rectifier](item:voltaic:rectifier) for whatever wants DC, with a battery behind it to ride over a stop.

```rig
block: alt alternator[facing=south] 0 0 0 rpm=128
block: cb circuit_breaker[face=wall,facing=south,open=false] 4 1 0 rating=60 closed=1
block: tr power_transformer[facing=south] 6 0 0
block: m induction_motor[facing=south] 9 0 0 load=0.4
block: a incandescent_lamp[facing=up,bulb=240v_100w] 11 0 0
block: b incandescent_lamp[facing=up,bulb=240v_100w] 13 0 0
wire: alt.line_a cb.line medium
wire: cb.load tr.high+ medium 300m
wire: alt.line_b tr.high- medium 300m
wire: tr.low+ m.+ medium
wire: tr.low- m.- medium
wire: tr.low+ a.+ medium
wire: tr.low- a.- medium
wire: a.+ b.+ medium
wire: a.- b.- medium
tall: 200
slider: m.load 0..1.2 = 0.4 | Load on the motor
slider: tr.tap -2..2 = 0 | Tap
read: alt.volts | Station
read: tr.hv | At the village
read: tr.lv | In the street
read: alt.amps | In the line
warm: 13
caption: 300 m of line lie between the two. Hardly a volt is lost on the way.
```

A second alternator on the same line doubles the power, but the two must be [in step](guide:builds/synchronising) first.
