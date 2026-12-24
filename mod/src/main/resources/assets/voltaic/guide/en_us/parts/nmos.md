---
part: NMOS
order: 5
summary: A switch worked by voltage. High on the gate closes it to ground.
tags: transistor, fet, switch, logic, gate, mosfet
leads:
  G: Gate. Takes no current, only charge.
  D: Drain, to the load.
  S: Source, usually ground.
see: parts/pmos, parts/npn, principles/transistors
---
The gate is insulated, so nothing flows into it. Lift it a volt or two above the source and a channel opens from drain to source.

Its value says how strong it is, in amps for each volt squared: 1 mA/V² for logic, a hundred times that to drive something.

```demo
supply: 5
part: R 3,0 down 150
part: E 3,2 down 3
part: N 3,5 right 20m
trace: 3,0 5,0
trace: 3,1 3,2
trace: 3,3 3,4
trace: 3,6 5,6
trace: 0,5 2,5
pin: VCC 5,0
pin: GND 5,6
pin: IN 0,5 GATE
slider: GATE 0..5 = 0 | Gate, V
read: E1.amps | LED current, A
goal: Light the LED | E1.glow > 0.5
solve: GATE=5 wait=0.2
caption: Nothing below its threshold, then more with every tenth of a volt.
```

```curve
supply: 5
part: N 2,2 right 20m
trace: 0,2 1,2
trace: 2,1 2,0 4,0
trace: 2,3 2,4 4,4
pin: VCC 4,0
pin: GND 4,4
pin: IN 0,2
x: VCC1.drive 0..12 | Drain to source, V
y: N1.amps | Drain current, A
series: IN1 = 2, 3, 4, 5 | Gate %s
caption: Up the slope it is a resistor. On the flat it is a current source.
```

## Wiring it

Load between the supply and the drain, source on ground. If what drives the gate can go away (a switch, an open input), put 100 kΩ from gate to ground, or it stays wherever it was.

For a load that must sit on ground, use a [P-MOSFET](guide:parts/pmos) above it.
