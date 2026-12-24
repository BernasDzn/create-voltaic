---
part: INDUCTOR
order: 3
summary: A coil. Its current can't change in an instant, and it will make any voltage it takes to have it so.
tags: henry, coil, choke, filter, flyback, kick
see: principles/magnetism, parts/diode, parts/coil
---
The capacitor's mirror image: **V = L × dI/dt**. Put a voltage across it and the current climbs steadily; take the voltage away and the current wants to go on.

```demo
supply: 12
part: S 1,0 right
part: L 3,1 down 10
part: R 3,3 down 100
part: D 5,2 up
trace: 0,0 1,0
trace: 2,0 3,0 3,1
trace: 3,2 3,3
trace: 3,4 3,6 0,6
trace: 5,6 5,2
trace: 5,1 5,0 3,0
trace: 5,6 3,6
pin: VCC 0,0
pin: GND 0,6
toggle: S1 | Switch
read: L1.amps | Coil current, A
read: D1.amps | Through the diode, A
plot: L1.amps | Coil current, A
span: 2
goal: Build the current up, then switch off and catch it in the diode | D1.amps > 20m
solve: S1=1 wait=0.5
solve: S1=0 wait=0.05
caption: Open the switch and the current carries on, round through the diode, until it dies away.
```

## The kick

Open a switch in a coil's circuit and the current has nowhere to go. The voltage shoots up until it finds a way: an arc across the switch, or through your transistor. Give it a way: a [diode](guide:parts/diode) across the coil, pointing back at the supply. Relays, motors, buzzers and electromagnets are all coils.
