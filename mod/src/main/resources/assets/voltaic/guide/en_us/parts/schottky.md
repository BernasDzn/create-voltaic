---
part: SCHOTTKY
summary: A diode that wastes half the voltage of an ordinary one, at the price of some leakage.
tags: diode, low drop, barrier, reverse protection, or-ing
leads:
  A: Anode. Current goes in here.
  K: Cathode, the end with the band.
---
A metal contact on silicon conducts from about 0.3 V, where a [silicon diode](guide:parts/diode) wants 0.7 V. In a 5 V circuit that is worth having. It also stops conducting at once when the voltage turns round.

```demo
supply: 5
part: R 0,2 down 10
part: SK 1,3 down 40
part: R 1,2 right 10
part: D 2,3 down
trace: 1,2 0,2
trace: 0,1 0,2
trace: 2,4 1,4
trace: 3,4 2,4
trace: 2,3 2,2
trace: 1,3 0,3
pin: IN 0,1
pin: GND 3,4
drive: IN1 = 1
slider: IN1 0..1.5 = 1 | Input, V
read: SK1.volts | Across the Schottky, V
read: D1.volts | Across the silicon diode, V
read: SK1.amps | Schottky, A
read: D1.amps | Silicon, A
caption: Both diodes sit behind 10 Ω. Slide up slowly and see which one wakes first.
```

```curve
supply: 5
part: R 0,2 down 10
part: SK 1,3 down 40
part: R 1,2 right 10
part: D 2,3 down
trace: 1,2 0,2
trace: 0,1 0,2
trace: 2,4 1,4
trace: 3,4 2,4
trace: 2,3 2,2
trace: 1,3 0,3
pin: IN 0,1
pin: GND 3,4
drive: IN1 = 1
x: IN1 0..1.5 | Input, V
y: SK1.amps | Schottky, A
y: D1.amps | Silicon, A
caption: The Schottky's knee comes 0.3 to 0.4 V sooner.
```

## Wiring it

- **Against a battery put in backwards:** [in series](term:series) with VCC. You lose 0.3 V instead of 0.7 V.
- **Two supplies into one:** a diode from each to the shared line. The higher one carries the load.

## What kills it

More reverse voltage than its value (40 V as it comes). Past that it conducts backwards and heats. Its [leakage](term:leakage), a few microamps, matters only in circuits that count microamps.
