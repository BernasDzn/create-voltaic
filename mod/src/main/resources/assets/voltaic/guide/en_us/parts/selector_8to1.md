---
part: SELECTOR_8TO1
summary: Picks one of eight inputs, or stands in for any gate of three inputs.
tags: 4151, 74151, multiplexer, selector, mux, lookup, truth table
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  A: Counts 1.
  B: Counts 2.
  C: Counts 4.
  D0: Appears at Y when the number is 0. D1 to D7 follow.
  Y: The chosen input.
  /W: Its opposite.
  /G: Low switches it on. High holds Y low.
---
C, B and A are a number, and **Y** copies the D input with that number.

So its eight inputs are a truth table you can wire. Tie each to VCC or ground, and it answers any question about three signals.

```demo
supply: 5
part: selector_8to1 0,4 right
part: R 4,8 right 330
part: E 6,8 right 3
trace: 0,1 6,1 6,4
trace: 0,2 5,2 5,4
trace: 0,0 7,0 7,4
trace: 6,8 5,8
trace: 4,8 4,7
trace: 2,7 1,7
trace: 3,7 2,7
trace: 1,4 1,7
trace: 6,7 6,6 3,6 3,7
trace: 7,7 6,7
trace: 7,8 7,7
trace: 8,8 7,8
trace: 0,4 0,7
trace: 2,4 2,3 0,3 0,4
trace: 3,4 2,4
trace: 4,4 3,4
trace: 8,0 8,5 4,5 4,4
pin: VCC 8,0
pin: GND 8,8
pin: IN 0,0 C
pin: IN 0,1 B
pin: IN 0,2 A
goal: Win the vote | E1.glow > 0.3
solve: A=5 B=5 wait=.05
caption: D3, D5, D6 and D7 are on VCC and the rest on ground: the LED lights when at least two of the three inputs are high.
```

## Wiring it

For signals in place of a table, put them on the D leads and a [counter](guide:parts/counter_4bit) on C, B and A: it sends all eight down one wire, one after another.

Logic levels only. For voltages there is the [analog selector](guide:parts/analog_mux).
