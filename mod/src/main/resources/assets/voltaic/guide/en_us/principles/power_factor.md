---
title: Power factor
group: ac
order: 2
icon: capacitor_bank
summary: Current that sloshes to and fro without doing any work still heats the wires.
tags: reactive, power factor, pf, lag, capacitor, kvar, magnetising
see: power/capacitor_bank, principles/ac, machines/induction_motor
---
A coil on AC takes current to build up its field, and a hundredth of a second later the field collapses and gives all of it back. On balance nothing is used. But the current was there, twice, in every wire on the way.

Such current **lags** a quarter of a swing behind the voltage. The **power factor** says how much of the current does real work: 1 is all of it, 0 none.

```demo
supply: 5
part: R 4,1 down 100
part: L 7,1 down 300m
trace: 0,1 7,1
trace: 4,2 4,4
trace: 7,2 7,4 0,4
pin: IN 0,1
pin: GND 0,4
wave: IN1 sine 50 100
plot: R1.amps | Through the resistor, A
plot: L1.amps | Through the coil, A
warm: 0.1
speed: 0.02
span: 0.06
caption: The same 100 V on both. The resistor follows the voltage. The coil comes a quarter of a swing later, and its watts add up to nothing.
```

Motors, transformers and arc furnaces all have coils in them, so all of them lag.

A **capacitor** does the same thing the other way round: its current comes a quarter of a swing **early**. Put one beside the motor, and the two pass the sloshing current between themselves. The line, the transformer and the alternator are spared it. That is what a [Capacitor Bank](item:voltaic:capacitor_bank) is for.
