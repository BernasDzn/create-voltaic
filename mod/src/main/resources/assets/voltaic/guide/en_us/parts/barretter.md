---
part: BARRETTER
order: 5
summary: Iron wire in hydrogen. Passes nearly the same current whatever the voltage.
tags: iron, hydrogen, constant current, ballast, series
see: parts/regulator, parts/bulb
---
Iron's resistance climbs steeply as it warms towards red heat. More voltage makes it hotter, and hotter holds the current back. Its value is the current it settles at.

```curve
supply: 5
part: BA 2,0 right 0.3
trace: 2,0 0,0
trace: 6,0 4,0
pin: IN 0,0
pin: GND 6,0
x: IN1 0..20 | Voltage across it, V
y: BA1.amps | Current, A
steps: 40
settle: 3
caption: In the flat part it holds its current over a wide range of voltage.
```

Put it [in series](term:series) with a row of valve heaters and they get the same current on a flat battery as on a full one. It takes a moment to warm up, so it does nothing against a quick jump.
