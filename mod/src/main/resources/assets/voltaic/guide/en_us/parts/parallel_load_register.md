---
part: PARALLEL_LOAD_REGISTER
summary: Eight inputs down one wire: loads them all at once, then sends them out one by one.
tags: 4165, 74165, shift register, parallel in, serial out, inputs, buttons
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  /LD: Low takes A to H in. High lets them shift.
  CLK: Each rise shifts one place toward QH.
  INH: High stops the clock. Tie it to ground.
  A: Input that comes out last. B to H follow.
  H: Input that comes out first.
  SER: What fills in from behind: the QH of another chip, or ground.
  QH: The bits, one after another.
  /QH: Their opposite.
---
The [595](guide:parts/shift_register_8) the other way round. A low on **/LD** takes a picture of the eight inputs, and each [clock](term:clock) then moves it one place to the way out. H is there at once and A comes last.

```demo
supply: 5
part: parallel_load_register 1,1 right
part: R 9,2 down 330
part: E 9,4 down 3
part: B 6,6 left
part: R 3,6 up 10k
trace: 3,6 1,6 1,4
trace: 5,6 3,6
trace: 4,1 4,4
trace: 3,1 4,1
trace: 2,1 3,1
trace: 6,4 6,3 4,3
trace: 6,6 6,4
trace: 6,7 6,6
trace: 9,5 6,5
trace: 8,4 8,5
trace: 7,1 7,3 6,3
trace: 0,3 2,3 2,4
trace: 9,1 8,1
trace: 9,2 9,1
trace: 9,4 9,3
trace: 3,5 3,4
trace: 5,4 5,5 3,5
trace: 1,1 1,2 3,2 3,4
trace: 5,0 1,0 1,1
trace: 5,1 5,0
trace: 6,1 5,1
pin: VCC 5,0
pin: GND 6,7
pin: IN 0,3 CLK
pin: OUT 9,1 QH
clock: CLK 2
plot: QH | QH, V
span: 6
read: CLK | Clock, V
caption: The inputs are wired to 1 1 0 0 1 0 1 0, A to H. Press B1 to load them and watch them come out backwards, two a second.
```

## Wiring it

Eight switches with [pull-ups](guide:parts/resistor_network) on A to H. Pulse /LD, read QH, clock, read again.

More inputs: QH of one into SER of the next, with their clocks and loads joined.
