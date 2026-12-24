---
part: SHIFT_REGISTER
order: 3
summary: Four bits in a row that step along at each clock.
tags: serial, parallel, chip, logic, shift, ring, data
leads:
  SER: What goes into the first place at the next rise.
  P1: Loaded into the first place while LOAD is high; P2 to P4 likewise.
  LOAD: High: take P1 to P4 at the next rise instead of shifting.
  CLK: Each rise is one step.
  CLR: High clears all four at once.
  Q1: First place; Q2 to Q4 follow.
  Q4: Last place, and the way on to the next chip's SER.
  VCC: Supply, 3 to 15 V.
  GND: Ground.
see: parts/shift_register_8, parts/serial_in_register, parts/register, radio/data
---
Join **Q4 back to SER** and a pattern runs round for ever.

```demo
supply: 5
part: SR 2,5 right
part: RN 1,2 right 330
part: E 3,4 up 3
part: E 4,4 up 3
part: E 5,4 up 3
part: E 6,4 up 3
trace: 3,8 3,9 1,9 1,4
trace: 1,5 2,5
trace: 3,4 3,5
trace: 4,4 4,5
trace: 5,5 5,4
trace: 6,5 6,4
trace: 6,5 6,6 2,6 2,8
trace: 3,3 3,2
trace: 4,2 4,3
trace: 5,2 5,3
trace: 6,2 6,3
trace: 5,8 4,8
trace: 5,8 6,8
trace: 6,8 6,7 8,7 8,8
trace: 7,7 7,5
trace: 7,5 7,3 11,3
trace: 10,3 10,1 1,1 1,2
trace: 7,10 7,8
trace: 8,4 8,5
pin: VCC 1,4
pin: GND 11,3
pin: IN 7,10 LOAD
pin: IN 8,4 CLK
clock: CLK 3
goal: Set the light running | LOAD < 1 and E1.glow + E2.glow + E3.glow + E4.glow > 0.2
solve: LOAD=5 wait=0.5
solve: LOAD=0 wait=0.5
caption: LOAD puts a one in the first place. Let it go and the one runs round.
```

It turns a word into a train of bits on one wire, and the other way round. The [data link](guide:radio/data) sends its words that way.
