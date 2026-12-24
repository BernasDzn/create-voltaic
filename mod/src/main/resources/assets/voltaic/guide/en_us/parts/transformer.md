---
part: TRANSFORMER
summary: A small iron-cored transformer that changes an AC voltage and keeps two circuits apart.
tags: mains, ac, isolation, step-down, turns ratio, winding
leads:
  P1: Start of the primary (the dot).
  P2: End of the primary.
  S1: Start of the secondary (the dot), in step with P1.
  S2: End of the secondary.
---
Two windings on one iron core. The voltage on the secondary is the primary's divided by the part's value, its **turns ratio**: 10 makes 12 V out of 120 V. Current goes the other way, and no metal joins the two sides.

```demo
supply: 12
part: XF 1,2 right 2
part: R 5,2 down 1k
trace: 4,4 1,4
trace: 5,4 4,4
trace: 5,3 5,4
trace: 5,2 4,2
trace: 6,2 5,2
trace: 0,2 1,2
pin: IN 0,2
pin: OUT 6,2
pin: GND 5,4
wave: IN1 sine 50 12
slider: XF1.value 0.5..10 log = 2 | Turns ratio, :1
plot: IN1 | Primary, V
plot: OUT1 | Secondary, V
speed: 0.04
span: 0.08
caption: 50 Hz into the primary, 1 kΩ on the secondary. Below 1 it steps up.
```

## Wiring it

AC on P1 and P2, the load on S1 and S2. The ratio works backwards too. For a DC supply, follow it with a [bridge rectifier](guide:parts/bridge) and an [electrolytic](guide:parts/electrolytic).

It is a 5 VA part: good for 0.4 A at 12 V, with a volt or so lost in the windings on the way.

## What kills it

- **Direct current.** A steady voltage doesn't change, so nothing comes out, and only the primary's 120 Ω of wire limits the current. It cooks.
- **Too many volts or too few hertz.** The core fills with flux a little above 240 V at 50 Hz, and the primary then draws far more than its share.
- **A shorted secondary.**
