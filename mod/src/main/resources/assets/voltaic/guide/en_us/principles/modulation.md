---
title: Putting a voice on a wave
group: signals
order: 3
icon: crystal_detector
summary: How something slow rides on something fast, and how a crystal takes it off again.
tags: modulation, am, carrier, detector, envelope, radio, morse, beat
see: radio/index, parts/crystal, radio/receiving, principles/resonance
---
An aerial that sends out a voice directly would have to be kilometres long. So radio sends a fast, even wave, a **carrier**, hundreds of thousands of swings a second, and lets the voice change its **strength**.

The receiver's tuned circuit picks the [carrier](term:carrier). Its crystal lets only one half through, and a small capacitor smooths over the single swings. What remains is the strength, which was the voice.

```demo
layout: radio/crystal_set
station: 610k 100m tone 500
slider: VC1.set 0..1 = 0.25 | Tuning
plot: VC1.carrier | Strength of the carrier, V
plot: HP1.volts | Headphones, V
speed: 0.002
span: 0.006
warm: 0.05
caption: Above, how strong the carrier is on the tuned circuit. Below, what the headphones get.
```

**Morse** switches the carrier on and off and changes nothing else. A crystal set hears silence either way. A receiver that swings by itself a little beside the station hears the **difference** between the two: a carrier at 610 000 and its own at 610 800 make a whistle of 800 Hz.
