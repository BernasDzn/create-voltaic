---
item: creative_three_phase_source
block: creative_three_phase_source[face=floor,facing=south]
group: source
order: 3
summary: Three sines a third of a turn apart, with the neutral brought out.
tags: three-phase, star, line, neutral, l1, l2, l3
see: machines/three_phase_motor, principles/ac
terminals:
  l1: Line 1, red.
  l2: Line 2, yellow.
  l3: Line 3, white.
  n: Neutral, blue: the star's middle.
---
The voltage you set is from line to line, 400 V to begin with. Each line is that over √3 from neutral: 231 V. **Phase sequence** swaps L2 and L3.

```rig
block: s creative_three_phase_source[face=floor,facing=south] 0 0 0 line_voltage=208
block: a resistor_bank[facing=south] 2 0 0 ohms=20
block: b resistor_bank[facing=south] 3 0 0 ohms=20
block: c resistor_bank[facing=south] 4 0 0 ohms=20
wire: s.l1 a.line
wire: s.l2 b.line
wire: s.l3 c.line
wire: a.load b.load
wire: b.load c.load
wire: c.load s.n
slider: a.ohms 5..100 = 20 | Resistor on L1, Ω
read: a.amps | L1
read: b.amps | L2
read: c.amps | L3
read: wire6.amps | Neutral
warm: 0.5
caption: With three equal loads the neutral carries nothing. Change one and it does.
```
