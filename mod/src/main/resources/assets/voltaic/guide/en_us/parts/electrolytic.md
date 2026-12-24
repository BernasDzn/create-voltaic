---
part: ELECTROLYTIC
summary: A big capacitor in a small can, for smoothing supplies and slow timing. It has a + side.
tags: capacitor, polarised, smoothing, reservoir, ripple, bulk, can
leads:
  +: The side that must stay the more positive one.
  -: The side with the stripe, usually on ground.
---
An electrolytic holds far more charge than a [ceramic capacitor](guide:parts/capacitor) of the same size, so it does the slow jobs: holding a supply steady while the load jumps about, smoothing what a [bridge rectifier](guide:parts/bridge) gives, and setting times of a second or more.

It charges through a resistor along a curve that covers 63 % of the way in one **time constant**, R × C seconds. With 10 kΩ and 100 µF that is one second.

```demo
supply: 5
part: SL 2,3 up
part: R 3,2 right 10k
part: EL 4,3 left 100u
trace: 2,0 2,1
trace: 3,2 2,2
trace: 4,3 4,2
trace: 5,3 4,3
trace: 3,3 2,3
trace: 2,4 2,3
pin: VCC 2,0
pin: GND 2,4
pin: OUT 5,3
toggle: SL1.set | Charge it
slider: EL1.value 10u..1m log = 100u | Capacitance, F
plot: OUT1 | Capacitor, V
read: EL1.amps | Current, A
span: 10
goal: Fill it past 4.5 V | OUT1 > 4.5
solve: SL1.set=1 wait=3
caption: Throw the switch and watch it fill through 10 kΩ. A bigger one takes longer.
```

## Wiring it

The + lead goes to the more positive side. Across a supply, that is VCC to + and ground to the stripe. Put one near anything that takes its current in gulps: a motor driver, a buzzer, an audio amplifier.

## What kills it

- **Backwards.** The oxide inside only blocks one way. Reversed, it conducts, heats, and the vent in the top opens.
- **More than 63 V.** Same end, by another road.
- **Hard ripple.** A small one across a big rectifier warms with every pulse. Use a bigger value.

> [!TIP]
> For fast jobs, such as a clean supply right at a chip, a small ceramic does better. Boards often carry both.
