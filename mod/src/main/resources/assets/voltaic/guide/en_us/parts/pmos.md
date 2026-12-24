---
part: PMOS
order: 6
summary: The N-MOSFET upside down. Low on the gate connects the load to the supply.
tags: transistor, fet, high side, switch, logic, mosfet
leads:
  G: Gate. Pull it below the source to switch on.
  D: Drain, to the load.
  S: Source, to the supply.
see: parts/nmos, principles/transistors
---
It sits on top: source on the supply, drain to the load. With the gate at the supply it is off; pull the gate down and it conducts.

```demo
supply: 5
part: P 3,1 left 20m
part: R 3,2 down 150
part: E 3,4 down 3
trace: 0,0 3,0
trace: 3,3 3,4
trace: 3,5 3,6 0,6
trace: 4,1 6,1
pin: VCC 0,0
pin: GND 0,6
pin: IN 6,1 GATE
slider: GATE 0..5 = 5 | Gate, V
read: E1.amps | LED current, A
goal: Light the LED | E1.glow > 0.5
solve: GATE=0 wait=0.2
caption: At 5 V it is off, at 0 V it is on.
```

A P and an N with their gates joined and their drains joined make an inverter that draws nothing at rest: one of them is always off. All of [CMOS](term:cmos) logic is built that way.

> [!NOTE]
> The gate must reach the **supply's** voltage to switch it off. A 5 V logic output can't turn off a P-MOSFET that hangs from 12 V. Put an N-MOSFET in between.
