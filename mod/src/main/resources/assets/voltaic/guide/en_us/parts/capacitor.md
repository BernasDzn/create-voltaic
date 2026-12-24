---
part: CAPACITOR
order: 2
summary: Stores charge. Blocks steady current and lets changes through.
tags: farad, filter, decoupling, coupling, timing, smooth
see: principles/capacitors, parts/electrolytic, parts/resistor
---
Current flows into it only while its voltage changes: **I = C × dV/dt**. Through a resistor it fills to 63 % in one **time constant**, R × C, and is as good as full after five.

```demo
supply: 9
part: S 1,0 right
part: R 3,0 right 10k
part: C 5,1 down 100u
trace: 0,0 1,0
trace: 2,0 3,0
trace: 4,0 5,0 5,1
trace: 5,2 5,4 0,4
trace: 5,0 7,0
part: R 6,1 down 47k
trace: 6,0 6,1
trace: 6,2 6,4 5,4
pin: VCC 0,0
pin: GND 0,4
pin: OUT 7,0
toggle: S1 | Switch
slider: C1.value 10u..1m log = 100u | Capacitor, F
read: OUT1 | Capacitor, V
plot: OUT1 | Capacitor, V
span: 12
goal: Fill it past 7 V | OUT1 > 7
solve: S1=1 wait=8
caption: Close the switch and it fills through 10 kΩ. Open it and it empties through 47 kΩ.
```

## Wiring it

Either way round.

- **Smoothing:** from a supply to ground, it holds the voltage up through short gaps.
- **Coupling:** [in series](term:series), it passes a signal and stops the DC under it.
- **Timing:** with a resistor, it makes a delay, a [clock](term:clock) or a filter.

For more than a few microfarads, an [Electrolytic Capacitor](guide:parts/electrolytic) is smaller, and cares which way round it goes.
