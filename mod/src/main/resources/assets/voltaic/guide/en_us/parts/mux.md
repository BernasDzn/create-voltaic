---
part: MUX
order: 6
summary: Four two-way switches worked by one signal.
tags: multiplexer, selector, 2-to-1, chip, logic, data
leads:
  SEL: Low passes the A inputs, high the B inputs.
  A1: First switch's input for SEL low; A2 to A4 likewise.
  B1: First switch's input for SEL high; B2 to B4 likewise.
  Y1: First switch's output; Y2 to Y4 likewise.
  VCC: Supply, 3 to 15 V.
  GND: Ground.
see: parts/selector_8to1, parts/analog_mux, parts/register
---
Each output shows its A or its B. It is how a computer chooses where its next number comes from.

```demo
supply: 5
part: MX 0,2 right
part: R 3,7 down 330
part: E 3,9 down 3
trace: 0,1 0,2
trace: 0,8 0,5
trace: 1,5 1,8
trace: 2,8 2,5
trace: 5,7 3,7
trace: 3,7 3,5
trace: 3,9 3,8
trace: 3,10 7,10
trace: 7,10 7,5
pin: VCC 0,1
pin: GND 7,10
pin: IN 0,8 SEL
pin: IN 1,8 A
pin: IN 2,8 B
pin: OUT 5,7
clock: A 1
clock: B 4
goal: Let the fast one through | SEL > 4
solve: SEL=5 wait=0.5
caption: A blinks slowly, B quickly. SEL chooses which one the LED follows.
```

Tie the inputs you don't use to ground. (The demo leaves them out, to keep the drawing clear.)
