---
part: IGBT
summary: A power switch with the easy gate of a MOSFET and the stomach of a big transistor.
tags: transistor, power, switch, high voltage, inverter, gate
leads:
  G: Gate. Voltage opens it; it draws no steady current.
  C: Collector, to the load.
  E: Emitter, usually ground.
---
Give its gate enough volts and it conducts. Its value is the gate voltage where that starts, 5 V as it comes, and a few volts more opens it fully. Once on, it drops about a volt whatever the current, and that is what makes it the choice for tens of volts and several amps.

```demo
supply: 48
part: IG 2,3 right 5
part: R 0,4 right 10k
part: LB 4,1 left 48
trace: 4,0 4,1
trace: 2,5 2,4
trace: 1,4 2,4
trace: 2,1 2,2
trace: 0,3 1,3
trace: 0,4 0,3
pin: VCC 4,0
pin: GND 2,5
pin: IN 0,3
slider: IN1 0..12 = 0 | Gate, V
read: LB1.amps | Lamp current, A
goal: Light the 48 V lamp | LB1.glow > 0.8
solve: IN1=12 wait=1
caption: Nothing until 5 V, and all of it soon after. The gate itself draws nothing.
```

## Wiring it

Load between the supply and the collector, emitter on ground. Drive the gate with 10 to 15 V. A resistor of 10 kΩ from gate to emitter keeps it shut while nothing drives it: a gate left open keeps whatever charge it had.

## Good to know

Below a few volts of supply its fixed drop is a waste, and an [N-MOSFET](guide:parts/nmos) does better.

## What kills it

Heat past 8 W. A gate held just above its threshold leaves it half open, which is the quickest way there.
