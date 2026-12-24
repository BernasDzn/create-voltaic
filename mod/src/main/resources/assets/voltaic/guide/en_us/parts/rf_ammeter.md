---
part: RF_AMMETER
order: 7
summary: Reads the current in an aerial by how warm it makes a wire.
tags: hot wire, thermocouple, meter, aerial, tuning
see: parts/coil, radio/transmitting
---
An ordinary needle can't follow a million swings a second, and shows zero. This one heats a wire with the current, and heat doesn't care which way it flows. It answers slowly, as a hot wire does.

Its value is the full scale. Pick one near what you expect: twice the rating burns it out.

```demo
supply: 5
part: TC 2,0 right 1m
part: RA 5,2 down 100m
trace: 2,0 0,0
trace: 5,2 5,0 4,0
trace: 0,5 6,5
trace: 5,5 5,4
pin: AERIAL 0,0
pin: EARTH 0,5
pin: GND 6,5
station: 500k 1.5
slider: TC1.set 0..1 = 0.1 | Loading coil
read: aerial.amps | In the aerial, A
goal: Tune the aerial | aerial.amps > 0.02
solve: TC1.set=0.35 wait=0.1
solve: TC1.set=0.38 wait=0.1
solve: TC1.set=0.4 wait=0.1
solve: TC1.set=0.42 wait=0.1
caption: Aerial, coil and earth in one line. At one setting of the coil the current leaps up: there the aerial is in tune.
```
