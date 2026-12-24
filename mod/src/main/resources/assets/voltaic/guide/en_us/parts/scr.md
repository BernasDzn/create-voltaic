---
part: SCR
summary: A diode that waits for a pulse on its gate, then stays on until its current stops.
tags: thyristor, latch, crowbar, rectifier, gate, trigger
leads:
  G: Gate. A pulse of a few milliamps fires it.
  A: Anode, to the load.
  K: Cathode, usually ground.
---
A thyristor blocks until its gate gets a small current, its value. From then on it holds itself on, and the gate has no more say. Only when the current through it stops does it let go.

```demo
supply: 12
part: LB 6,1 down 12
part: CR 5,4 right 5m
part: B 5,1 down
part: R 4,2 down 1k
part: B 7,3 down
trace: 5,1 6,1
trace: 6,0 6,1
trace: 7,3 6,3
trace: 5,3 6,3
trace: 4,3 4,4
trace: 7,5 5,5
trace: 7,4 7,5
trace: 4,2 5,2
pin: VCC 6,0
pin: GND 7,5
read: LB1.amps | Lamp current, A
read: CR1.volts | Gate below anode, V
goal: Light the lamp and let go of the button | LB1.glow > 0.7 and B1.set < 0.5
solve: B1.set=1 wait=.2
solve: B1.set=0 wait=1
caption: The left-hand button (B1) fires the gate. The other one (B2) shorts the thyristor, so its own current stops: when you let go, the lamp is out.
```

## Wiring it

Load between the supply and the [anode](term:anode), [cathode](term:cathode) on ground. Fire the gate through a resistor that gives it two or three times its value.

- **On DC** it is a latch: an alarm that stays on, or a crowbar that shorts a supply gone too high so that its fuse blows.
- **On AC** the current stops by itself every half cycle, so it has to be fired again each time. Fire it late and less gets through.

## What kills it

Heat past 8 W: about 8 A at its volt of drop.
