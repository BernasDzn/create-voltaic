---
title: Resonance
group: ac
order: 3
icon: tuning_coil
summary: A coil and a capacitor hand the same energy back and forth. At their own pace, a tiny push builds up to a large swing.
tags: tuned circuit, lc, tank, frequency, q, filter, ring, radio
see: machines/tesla_coil, parts/coil, parts/varcap, principles/modulation, parts/quartz
---
Push a child on a swing at the right moment, a little each time, and it goes high. A capacitor that empties into a coil, and a coil that fills the capacitor again, are such a swing.

```curve
supply: 5
part: R 1,1 right 10k
part: L 4,1 down 10m
part: C 6,1 down 100n
trace: 0,1 1,1
trace: 2,1 8,1
trace: 4,2 4,4
trace: 6,2 6,4
trace: 0,4 6,4
pin: IN 0,1
pin: GND 0,4
pin: OUT 8,1
wave: IN1 sine 5033 5
x: time 0..0.004 | Time, s
y: OUT1 | Swing, V
series: IN1.frequency = 5033, 5600 | Pushed at %s
steps: 400
caption: Both are pushed equally hard. At its own frequency the swing keeps growing.
```

**Its own frequency** is 1 ÷ (2π × √(L × C)). Four times the coil or four times the capacitor halves it. For 10 mH and 100 nF that is 5033 Hz; for a radio's 250 µH and 250 pF, 640 000.

What it is good for:

- **Picking one out of many.** All stations push on an aerial at once. Only the one at the right pace builds up.
- **Making a steady tone.** Give back a little of what each swing loses and it swings for ever: an oscillator.
- **Keeping one out.** The same pair can swallow a hum or a whistle.

A real swing dies down, for every coil has some resistance. The less, the higher it climbs and the more sharply it picks. A [quartz crystal](guide:parts/quartz) is a swing that hardly dies down at all.
